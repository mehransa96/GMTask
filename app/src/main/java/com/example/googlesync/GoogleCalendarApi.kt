package com.example.googlesync

import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/** Blocking Calendar v3 transport. Persist the cursor together with the changes in one transaction. */
class GoogleCalendarApi(private val http: GoogleHttp, private val accessToken: () -> String) {
    // Preserve date vs dateTime, time zones, recurrence exceptions and sparse cancellation records.
    data class Changes(val events: List<JSONObject>, val nextSyncToken: String, val fullSnapshot: Boolean)

    fun changes(calendar: String, cursor: String? = null): Changes {
        require(calendar.isNotBlank())
        val token = cursor?.takeIf { it.isNotBlank() }
        return try {
            readPages(calendar, token)
        } catch (e: GoogleApiException) {
            if (token == null || e.status != 410) throw e
            // The cursor expired. Discard any partial delta, never the user's local rows.
            readPages(calendar, null)
        }
    }

    private fun readPages(calendar: String, cursor: String?): Changes {
        val events = mutableListOf<JSONObject>()
        val seen = mutableSetOf<String>()
        var page: String? = null
        while (true) {
            val url = buildString {
                append(endpoint(calendar)).append("?showDeleted=true&maxResults=250")
                cursor?.let { append("&syncToken=").append(enc(it)) }
                page?.let { append("&pageToken=").append(enc(it)) }
            }
            val result = JSONObject(request("GET", url))
            if (result.has("items")) result.getJSONArray("items").let { items ->
                for (index in 0 until items.length()) {
                    val event = items.getJSONObject(index)
                    if (event.optString("id").isBlank()) throw IOException("Missing event ID")
                    events.add(event)
                }
            }
            page = result.nextPage()
            if (page == null) {
                val next = (result.opt("nextSyncToken") as? String)?.takeIf { it.isNotBlank() }
                    ?: throw IOException("Missing Calendar cursor")
                return Changes(events, next, cursor == null)
            }
            if (!seen.add(page) || seen.size >= 100) throw IOException("Incomplete Calendar pagination")
        }
    }

    fun window(start: java.time.Instant, end: java.time.Instant): List<JSONObject> {
        require(start < end)
        val events = mutableListOf<JSONObject>()
        val seen = mutableSetOf<String>()
        var page: String? = null
        do {
            val url = endpoint("primary") + "?singleEvents=true&showDeleted=false&maxResults=250" +
                "&timeMin=" + enc(start.toString()) + "&timeMax=" + enc(end.toString()) +
                "&fields=" + enc("nextPageToken,items(id,summary,etag,status,start,end,organizer(self),recurringEventId,eventType,locked,attendees(self),attendeesOmitted)") +
                (page?.let { "&pageToken=" + enc(it) } ?: "")
            val json = JSONObject(request("GET", url))
            if (json.has("items")) json.getJSONArray("items").let { items ->
                for (i in 0 until items.length()) {
                    val event = items.getJSONObject(i)
                    if (event.optString("status") != "cancelled") events.add(event)
                }
            }
            page = json.nextPage()
            if (events.size > 3000 || (page != null && (!seen.add(page) || seen.size > 20))) {
                throw IOException("Calendar window incomplete")
            }
        } while (page != null)
        return events
    }

    fun insert(calendar: String, event: JSONObject): JSONObject =
        JSONObject(request("POST", endpoint(calendar), event.toString()))

    fun patch(calendar: String, id: String, etag: String, fields: JSONObject): JSONObject =
        JSONObject(request("PATCH", eventUrl(calendar, id), fields.toString(), etag))

    fun delete(calendar: String, id: String, etag: String) {
        request("DELETE", eventUrl(calendar, id), etag = etag)
    }

    private fun request(method: String, url: String, body: String? = null, etag: String? = null): String {
        val headers = if (etag == null) emptyMap() else {
            require(etag.isNotBlank() && etag != "*")
            mapOf("If-Match" to etag)
        }
        val response = http.send(method, url, accessToken(), body, headers)
        if (response.status !in 200..299) throw GoogleApiException.from(response)
        return response.body
    }

    private fun endpoint(calendar: String): String {
        require(calendar.isNotBlank())
        return "https://www.googleapis.com/calendar/v3/calendars/${enc(calendar)}/events"
    }

    private fun eventUrl(calendar: String, id: String): String {
        require(id.isNotBlank())
        return "${endpoint(calendar)}/${enc(id)}"
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
