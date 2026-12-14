package com.example.googlesync

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.UUID
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/** A per-account local projection. Only titles and dates enter the cache, never guest task data. */
data class CalendarEntry(
    val id: String, val title: String, val first: LocalDate, val last: LocalDate,
    val time: String, val etag: String, val editable: Boolean,
    val pending: String? = null, val conflict: Boolean = false, val startUtc: String? = null
) {
    override fun toString() = "CalendarEntry(redacted)"
    fun json() = JSONObject().put("id", id).put("title", title).put("first", first.toString())
        .put("last", last.toString()).put("time", time).put("etag", etag).put("edit", editable)
        .put("startUtc", startUtc).put("pending", pending).put("conflict", conflict)

    companion object {
        fun load(o: JSONObject) = CalendarEntry(o.getString("id"), o.getString("title"),
            LocalDate.parse(o.getString("first")), LocalDate.parse(o.getString("last")),
            o.getString("time"), o.getString("etag"), o.getBoolean("edit"),
            o.opt("pending") as? String, o.getBoolean("conflict"), o.opt("startUtc") as? String)

        fun remote(o: JSONObject, zone: ZoneId): CalendarEntry {
            val start = o.getJSONObject("start")
            val end = o.getJSONObject("end")
            val timed = start.has("dateTime")
            val local = if (timed) OffsetDateTime.parse(start.getString("dateTime")).atZoneSameInstant(zone) else null
            val first = local?.toLocalDate() ?: LocalDate.parse(start.getString("date"))
            val last = if (timed) OffsetDateTime.parse(end.getString("dateTime")).atZoneSameInstant(zone)
                .minusNanos(1).toLocalDate().coerceAtLeast(first) else LocalDate.parse(end.getString("date")).minusDays(1)
            require(last >= first)
            val editable = o.optJSONObject("organizer")?.optBoolean("self") == true &&
                !o.has("recurringEventId") && !o.has("recurrence") && !o.optBoolean("locked") &&
                o.optString("eventType", "default") == "default" && !o.has("attendees") && !o.optBoolean("attendeesOmitted")
            return CalendarEntry(o.getString("id").also { require(it.isNotBlank()) }, o.optString("summary"),
                first, last, local?.toLocalTime()?.toString()?.take(5).orEmpty(),
                o.getString("etag").also { require(it.isNotBlank()) }, editable)
        }
    }
}

class CalendarBook(val entries: List<CalendarEntry> = emptyList()) {
    fun encode(): String {
        val array = JSONArray()
        entries.forEach { array.put(it.json()) }
        return array.toString().also { if (it.toByteArray().size > 850_000) throw IOException("Calendar cache limit") }
    }

    fun edit(day: LocalDate, entry: CalendarEntry?, title: String, time: String = "", zone: ZoneId = ZoneId.systemDefault()): CalendarBook {
        require(title.isNotBlank() && title.length <= 512)
        if (entry == null) {
            val id = UUID.randomUUID().toString().replace("-", "")
            val start = time.takeIf { it.isNotBlank() }?.let {
                val local = day.atTime(java.time.LocalTime.parse(it))
                require(zone.rules.getValidOffsets(local).isNotEmpty())
                local.atZone(zone).toInstant().toString()
            }
            return CalendarBook(entries + CalendarEntry(id, "", day, day, time, "", true, title.trim(), startUtc = start))
        }
        require(entry in entries && entry.editable && !entry.conflict)
        return CalendarBook(entries.map { if (it == entry) it.copy(pending = title.trim()) else it })
    }

    fun resolve(entry: CalendarEntry, keepLocal: Boolean): CalendarBook {
        require(entry in entries && entry.conflict)
        val rest = entries - entry
        if (!entry.editable) return if (keepLocal) CalendarBook(rest + entry.copy(pending = null, conflict = false))
            .edit(entry.first, null, requireNotNull(entry.pending)) else CalendarBook(rest + entry.copy(pending = null, conflict = false))
        return CalendarBook(rest + entry.copy(conflict = false, pending = if (keepLocal) entry.pending else null))
    }

    companion object {
        fun key(subject: String) = "calendar.primary.$subject"
        fun decode(raw: String?): CalendarBook {
            val a = JSONArray(raw ?: "[]")
            return CalendarBook(List(a.length()) { CalendarEntry.load(a.getJSONObject(it)) })
        }
    }
}

/** A complete bounded window expands recurring events, including exceptions, on Google's servers.
 * A failed page never replaces the persisted snapshot. Stable insertion IDs make retries safe. */
class CalendarRound(private val http: GoogleHttp, private val token: String) {
    suspend fun run(subject: String, book: CalendarBook, active: suspend () -> Boolean,
                    today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): CalendarBook {
        check(GoogleTaskRound(http, token).account().subject == subject)
        val api = GoogleCalendarApi(http) { token }
        val remote = api.window(today.minusDays(30).atStartOfDay(zone).toInstant(),
            today.plusDays(181).atStartOfDay(zone).toInstant()).associate {
            val event = CalendarEntry.remote(it, zone)
            event.id to event
        }.toMutableMap()
        for (draft in book.entries) {
            val desired = draft.pending ?: continue
            coroutineContext.ensureActive()
            check(active())
            val current = remote[draft.id]
            if (current?.title == desired) continue
            if (current == null && (draft.etag.isNotEmpty() || draft.conflict)) {
                remote[draft.id] = draft.copy(conflict = true, editable = false)
                continue
            }
            if (current != null && (!current.editable || draft.etag != current.etag || draft.conflict)) {
                remote[draft.id] = current.copy(pending = desired, conflict = true)
                continue
            }
            val body = JSONObject().put("summary", desired)
            try {
                val saved = if (current == null) {
                    require(draft.id.matches(Regex("[a-f0-9]{32}")))
                    if (draft.startUtc == null) {
                        body.put("start", JSONObject().put("date", draft.first.toString()))
                            .put("end", JSONObject().put("date", draft.first.plusDays(1).toString()))
                    } else {
                        val start = java.time.Instant.parse(draft.startUtc)
                        body.put("start", JSONObject().put("dateTime", start.toString()))
                            .put("end", JSONObject().put("dateTime", start.plusSeconds(3600).toString()))
                    }
                    api.insert("primary", body.put("id", draft.id))
                } else api.patch("primary", draft.id, current.etag, body)
                val result = CalendarEntry.remote(saved, zone)
                check(result.id == draft.id)
                remote[draft.id] = result
            } catch (e: GoogleApiException) {
                if (e.status !in listOf(404, 409, 412)) throw e
                remote[draft.id] = draft.copy(conflict = true, editable = false)
            }
        }
        return CalendarBook(remote.values.toList())
    }
}
