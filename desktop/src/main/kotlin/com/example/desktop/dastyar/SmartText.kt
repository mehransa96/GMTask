package com.example.desktop.dastyar

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * «هوش‌یار متن»: rewrites a piece of text with Claude (Anthropic Messages API) using the user's
 * own API key. The key is kept in the encrypted [com.example.desktop.security.SecretStore].
 */
object SmartText {
    enum class Mode(val id: String, val title: String, val instruction: String) {
        FIX("fix", "اصلاح نگارش", "غلط‌های املایی، نشانه‌گذاری و جمله‌بندی متن زیر را اصلاح کن. لحن و معنی را حفظ کن."),
        FORMAL("formal", "رسمی‌نویسی", "متن زیر را به فارسی رسمی و حرفه‌ای بازنویسی کن، بدون تغییر مفهوم."),
        SUMMARY("summary", "خلاصه", "نسخه‌ای کوتاه، روشن و دقیق از متن زیر بنویس."),
        TRANSLATE("translate", "ترجمه", "اگر متن زیر فارسی است آن را به انگلیسی روان ترجمه کن؛ در غیر این صورت به فارسی روان ترجمه کن."),
        REPLY("reply", "نوشتن پاسخ", "برای پیام زیر یک پاسخ مناسب، مؤدبانه و کوتاه به همان زبان پیام بنویس.");
    }

    const val DEFAULT_MODEL = "claude-sonnet-5-5"
    const val ENDPOINT = "https://api.anthropic.com/v1/messages"
    private const val SYSTEM = "You are a careful Persian/English writing assistant. Output only the resulting text, with no preamble, quotes or explanations."

    /** The request body; separate from the HTTP call so it can be tested. */
    fun requestBody(mode: Mode, text: String, extra: String?, model: String?): JSONObject {
        val instruction = mode.instruction + (if (!extra.isNullOrBlank()) "\nدرخواست تکمیلی: ${extra.trim()}" else "")
        return JSONObject()
            .put("model", model?.takeIf { it.isNotBlank() }?.trim() ?: DEFAULT_MODEL)
            .put("max_tokens", 2048)
            .put("system", SYSTEM)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "$instruction\n\n<text>\n$text\n</text>")))
    }

    /** Joins the text blocks of a Messages API response, or throws with the API's own message. */
    fun parseResponse(status: Int, body: String): String {
        val json = runCatching { JSONObject(body) }.getOrNull()
        if (status !in 200..299) {
            val msg = json?.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            throw IllegalStateException(msg ?: "خطای سرور ($status)")
        }
        val content = json?.optJSONArray("content") ?: throw IllegalStateException("پاسخ نامعتبر از سرور")
        return (0 until content.length()).map { content.getJSONObject(it) }
            .filter { it.optString("type") == "text" }
            .joinToString("") { it.optString("text") }
            .trim()
    }

    private val client by lazy { HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build() }

    /** Blocking call; run off the UI thread. */
    fun process(apiKey: String?, model: String?, mode: Mode, text: String, extra: String? = null): String {
        if (apiKey.isNullOrBlank()) throw IllegalStateException("ابتدا کلید API را در همین صفحه وارد کنید")
        if (text.isBlank()) throw IllegalStateException("ابتدا متن را وارد یا در برنامه دیگری انتخاب کنید")
        val request = HttpRequest.newBuilder(URI(ENDPOINT))
            .timeout(Duration.ofSeconds(90))
            .header("content-type", "application/json")
            .header("x-api-key", apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .POST(HttpRequest.BodyPublishers.ofString(requestBody(mode, text, extra, model).toString()))
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        return parseResponse(response.statusCode(), response.body())
    }
}
