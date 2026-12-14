package com.example.util

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ReleaseCheck {
    private const val ENDPOINT = "https://api.github.com/repos/mehransa96/GMTask/releases/latest"
    private val stable = Regex("""v?([0-9]{1,9})\.([0-9]{1,9})\.([0-9]{1,9})""")

    fun latest(current: String, windows: Boolean): String? {
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        return try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 7000
            connection.readTimeout = 7000
            connection.setRequestProperty("User-Agent", "GMTask")
            check(connection.responseCode == 200)
            val bytes = connection.inputStream.use { checkNotNull(BoundedRead.readAtMost(it, 512 * 1024)) }
            available(JSONObject(bytes.decodeToString()), current, windows)
        } finally {
            connection.disconnect()
        }
    }

    internal fun available(json: JSONObject, current: String, windows: Boolean): String? {
        if (json.getBoolean("draft") || json.getBoolean("prerelease")) return null
        val tag = json.getString("tag_name")
        if (!tag.startsWith("v")) return null
        val next = stable.matchEntire(tag)?.groupValues ?: return null
        val installed = requireNotNull(stable.matchEntire(current)).groupValues
        val part = (1..3).firstOrNull { next[it].toInt() != installed[it].toInt() } ?: return null
        if (next[part].toInt() < installed[part].toInt()) return null
        val names = if (windows) listOf("windows.exe", "windows.msi", "windows-portable.zip")
            .map { "GMTask-$tag-$it" } else listOf("GMTask-$tag.apk")
        val assets = json.getJSONArray("assets")
        return tag.takeIf {
            (0 until assets.length()).any { index ->
                val file = assets.getJSONObject(index)
                file.optString("state") == "uploaded" && file.optLong("size") > 0 && file.optString("name") in names
            }
        }
    }
}
