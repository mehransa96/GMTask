package com.example.googlesync

import com.example.calendar.JalaliCalendar
import com.example.data.NoteEntity
import com.example.util.BoundedRead
import com.example.util.NoteTools
import com.example.util.Tags
import org.json.JSONObject
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId

/** Parse one user-selected Takeout JSON as an unsaved draft. Never follow attachment paths. */
object KeepTransfer {
    fun draft(stream: InputStream, zone: ZoneId = ZoneId.systemDefault()): NoteEntity {
        val bytes = requireNotNull(BoundedRead.readAtMost(stream, 2 * 1024 * 1024))
        val json = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
        require(!json.optBoolean("isTrashed"))
        val title = json.opt("title") as? String ?: ""
        val list = json.optJSONArray("listContent")
        val body = if (list != null) {
            (0 until list.length()).joinToString("\n") {
                val item = list.getJSONObject(it)
                (if (item.optBoolean("isChecked")) "- [x] " else "- [ ] ") + item.getString("text")
            }
        } else json.opt("textContent") as? String ?: ""
        require((list != null || json.has("textContent")) && (title.isNotBlank() || body.isNotBlank()))
        require(body.length <= NoteTools.MAX_CONTENT_CHARS && title.length <= 512)
        val labels = json.optJSONArray("labels")
        val tags = (0 until (labels?.length() ?: 0)).map { labels!!.getJSONObject(it).getString("name") }
        val date = json.optLong("createdTimestampUsec").takeIf { it > 0 }?.let {
            Instant.ofEpochMilli(it / 1000).atZone(zone).toLocalDate()
        }
        return NoteEntity(title = title, content = body, tags = Tags.format(tags), isPinned = json.optBoolean("isPinned"),
            dateJalali = (date?.let { JalaliCalendar.fromLocalDate(it) } ?: JalaliCalendar.now()).formatNumeric(false))
    }
}
