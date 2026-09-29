package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.BuildConfig
import com.example.data.AiProviderType
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AiRequestConfig(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val apiKey: String = "",
    val baseUrl: String = "",
    val modelName: String = ""
) {
    fun getEffectiveApiKey(): String {
        return if (apiKey.isNotBlank()) apiKey else {
            if (provider == AiProviderType.GEMINI) {
                try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }
            } else ""
        }
    }

    fun getEffectiveBaseUrl(): String {
        return if (baseUrl.isNotBlank()) baseUrl.trimEnd('/') else provider.defaultBaseUrl.trimEnd('/')
    }

    fun getEffectiveModel(): String {
        return if (modelName.isNotBlank()) modelName else provider.defaultModel
    }
}

object UniversalAiClient {

    /**
     * Sends a chat prompt to the configured AI provider and returns the raw response text.
     */
    suspend fun generateChatResponse(
        config: AiRequestConfig,
        systemPrompt: String,
        history: List<Pair<String, String>>, // list of (role, text) where role is "user" or "assistant"
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = config.getEffectiveApiKey()
        val baseUrl = config.getEffectiveBaseUrl()
        val model = config.getEffectiveModel()
        val turns = ChatTurns.normalize(history, userMessage)

        when (config.provider) {
            AiProviderType.GEMINI -> {
                callGemini(apiKey, model, systemPrompt, turns, userMessage)
            }
            AiProviderType.OPENAI,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI -> {
                callOpenAiCompatible(baseUrl, apiKey, model, systemPrompt, turns, userMessage, config.provider)
            }
            AiProviderType.CLAUDE_COMPATIBLE -> {
                callClaudeCompatible(baseUrl, apiKey, model, systemPrompt, turns, userMessage)
            }
        }
    }

    /**
     * Audio Transcription using model gemini-3.5-transcribe or Gemini Audio API.
     */
    suspend fun transcribeAudioWithGemini(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp3",
        apiKey: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val key = if (apiKey.isNotBlank()) apiKey else try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }
            if (key.isBlank()) {
                return@withContext Result.failure(IllegalStateException("کلید API گوگل جیمینای تنظیم نشده است."))
            }

            val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
            val model = "gemini-3.5-transcribe"
            val endpointUrl = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

            val url = URL(endpointUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                // Key goes in a header, not the URL: URLs end up in proxy and server logs.
                setRequestProperty("x-goog-api-key", key)
                doOutput = true
                connectTimeout = 30000
                readTimeout = 45000
            }

            val requestBody = JSONObject().apply {
                val contents = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val parts = JSONArray().apply {
                            val textPart = JSONObject().apply {
                                put("text", "لطفاً این فایل صوتی را به صورت دقیق و کامل به زبان فارسی/انگلیسی پیاده‌سازی (Transcribe) و متن آن را بازگردانید.")
                            }
                            val inlineDataPart = JSONObject().apply {
                                val inlineData = JSONObject().apply {
                                    put("mimeType", mimeType)
                                    put("data", base64Audio)
                                }
                                put("inlineData", inlineData)
                            }
                            put(textPart)
                            put(inlineDataPart)
                        }
                        put("parts", parts)
                    }
                    put(contentObj)
                }
                put("contents", contents)
            }

            OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val responseText = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
                val jsonResp = JSONObject(responseText)
                val candidates = jsonResp.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val cand = candidates.getJSONObject(0)
                    val contentObj = cand.optJSONObject("content")
                    val parts = contentObj?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        val transcribedText = parts.getJSONObject(0).optString("text")
                        return@withContext Result.success(transcribedText)
                    }
                }
                Result.failure(Exception("متنی از پیاده‌سازی صوتی دریافت نشد."))
            } else {
                // Fallback to gemini-3.5-flash for audio processing if gemini-3.5-transcribe is not yet active
                val fallbackModel = "gemini-3.5-flash"
                val genModel = GenerativeModel(modelName = fallbackModel, apiKey = key)
                val inputContent = content {
                    blob(mimeType, audioBytes)
                    text("لطفاً این فایل صوتی را به صورت دقیق به متن تبدیل نموده و بازگردانید.")
                }
                val response = genModel.generateContent(inputContent)
                val text = response.text
                if (!text.isNullOrBlank()) {
                    Result.success(text)
                } else {
                    Result.failure(Exception("خطا در تبدیل فایل صوتی ($responseCode)"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Create & Edit Images using model gemini-3.1-flash-image-preview.
     */
    suspend fun generateOrEditImageWithGemini(
        prompt: String,
        inputImage: Bitmap? = null,
        apiKey: String = ""
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val key = if (apiKey.isNotBlank()) apiKey else try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }
            if (key.isBlank()) {
                return@withContext Result.failure(IllegalStateException("کلید API گوگل جیمینای تنظیم نشده است."))
            }

            val modelName = "gemini-3.1-flash-image-preview"
            val endpointUrl = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent"

            val url = URL(endpointUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                // Key goes in a header, not the URL: URLs end up in proxy and server logs.
                setRequestProperty("x-goog-api-key", key)
                doOutput = true
                connectTimeout = 40000
                readTimeout = 60000
            }

            val parts = JSONArray()
            parts.put(JSONObject().apply { put("text", prompt) })

            if (inputImage != null) {
                val stream = ByteArrayOutputStream()
                inputImage.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                val base64Img = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                parts.put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", base64Img)
                    })
                })
            }

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply { put("parts", parts) })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().apply {
                        put("TEXT")
                        put("IMAGE")
                    })
                    put("imageConfig", JSONObject().apply {
                        put("aspectRatio", "1:1")
                        put("imageSize", "1K")
                    })
                })
            }

            OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val responseText = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
                val jsonResp = JSONObject(responseText)
                val candidates = jsonResp.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val cand = candidates.getJSONObject(0)
                    val contentObj = cand.optJSONObject("content")
                    val responseParts = contentObj?.optJSONArray("parts")
                    if (responseParts != null) {
                        for (i in 0 until responseParts.length()) {
                            val part = responseParts.getJSONObject(i)
                            val inlineData = part.optJSONObject("inlineData")
                            if (inlineData != null) {
                                val b64Data = inlineData.optString("data")
                                val imgBytes = Base64.decode(b64Data, Base64.DEFAULT)
                                val bitmap = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
                                if (bitmap != null) {
                                    return@withContext Result.success(bitmap)
                                }
                            }
                        }
                    }
                }
            }
            Result.failure(Exception("تصویری از مدل تولید نشد ($responseCode)"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Live Voice Conversation using model gemini-2.5-flash-native-audio-preview-12-2025.
     */
    suspend fun liveVoiceConversation(
        userVoiceTextOrPrompt: String,
        apiKey: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val key = if (apiKey.isNotBlank()) apiKey else try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }
            if (key.isBlank()) {
                return@withContext Result.failure(IllegalStateException("کلید API گوگل جیمینای تنظیم نشده است."))
            }

            val liveModel = GenerativeModel(
                modelName = "gemini-2.5-flash-native-audio-preview-12-2025",
                apiKey = key
            )

            val systemInstruction = "شما همکار زنده صوتی کاربر در برنامه GMTask هستید. به‌صورت گفتاری، صمیمی، بسیار انگیزشی و شمرده پاسخ دهید."
            val response = liveModel.generateContent("$systemInstruction\n\nگفتگوی زنده کاربر: $userVoiceTextOrPrompt")
            val replyText = response.text
            if (!replyText.isNullOrBlank()) {
                Result.success(replyText)
            } else {
                Result.failure(Exception("پاسخ صوتی زنده دریافت نشد."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Tests connectivity with the specified AI provider and credentials.
     */
    suspend fun testConnection(config: AiRequestConfig): Result<String> = withContext(Dispatchers.IO) {
        try {
            val reply = generateChatResponse(
                config = config,
                systemPrompt = "You are a connectivity test assistant. Respond in one short sentence: 'اتصال هوش مصنوعی با موفقیت برقرار شد.'",
                history = emptyList(),
                userMessage = "تست اتصال"
            )
            if (reply.isNotBlank()) {
                Result.success(reply.take(120))
            } else {
                Result.failure(Exception("پاسخی از سرور هوش مصنوعی دریافت نشد."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun callGemini(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String
    ): String {
        if (apiKey.isBlank()) {
            throw IllegalStateException("کلید API گوگل جیمینای تنظیم نشده است.")
        }
        val genModel = GenerativeModel(
            modelName = if (modelName.isNotBlank()) modelName else "gemini-3.5-flash",
            apiKey = apiKey
        )

        val fullPrompt = buildString {
            appendLine(systemPrompt)
            if (history.isNotEmpty()) {
                appendLine("\n--- تاریخچه مکالمه اخیر ---")
                history.forEach { (role, content) ->
                    val name = if (role == "user") "کاربر" else "دستیار"
                    appendLine("$name: $content")
                }
            }
            appendLine("\nکاربر: $userMessage")
            appendLine("دستیار GMTask:")
        }

        val response = genModel.generateContent(fullPrompt)
        return response.text ?: ""
    }

    private fun callOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        provider: AiProviderType
    ): String {
        if (apiKey.isBlank()) {
            throw IllegalStateException("کلید API برای ${provider.displayNameFa} وارد نشده است.")
        }

        val endpointUrl = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }

        val url = URL(endpointUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
            if (provider == AiProviderType.OPENROUTER) {
                setRequestProperty("HTTP-Referer", "https://gmtask.ai")
                setRequestProperty("X-Title", "GMTask")
            }
            doOutput = true
            connectTimeout = 30000
            readTimeout = 45000
        }

        val messagesArray = JSONArray()
        val systemObj = JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
        }
        messagesArray.put(systemObj)

        history.forEach { (role, content) ->
            val msgObj = JSONObject().apply {
                put("role", if (role == "user") "user" else "assistant")
                put("content", content)
            }
            messagesArray.put(msgObj)
        }

        val userObj = JSONObject().apply {
            put("role", "user")
            put("content", userMessage)
        }
        messagesArray.put(userObj)

        val requestBody = JSONObject().apply {
            put("model", model)
            put("messages", messagesArray)
            put("temperature", 0.7)
        }

        OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
            writer.write(requestBody.toString())
            writer.flush()
        }

        val responseCode = conn.responseCode
        if (responseCode in 200..299) {
            val responseText = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
            val jsonResp = JSONObject(responseText)
            val choices = jsonResp.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val firstChoice = choices.getJSONObject(0)
                val message = firstChoice.optJSONObject("message")
                return message?.optString("content") ?: ""
            }
            return ""
        } else {
            val errorText = try {
                BufferedReader(InputStreamReader(conn.errorStream ?: conn.inputStream, "UTF-8")).use { it.readText() }
            } catch (e: Exception) {
                "HTTP $responseCode"
            }
            throw IllegalStateException("خطا در ارتباط با سرور هوش مصنوعی ($responseCode): $errorText")
        }
    }

    private fun callClaudeCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String
    ): String {
        if (apiKey.isBlank()) {
            throw IllegalStateException("کلید API برای Anthropic Claude وارد نشده است.")
        }

        val endpointUrl = if (baseUrl.endsWith("/messages")) baseUrl else "$baseUrl/messages"
        val url = URL(endpointUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-api-key", apiKey)
            setRequestProperty("anthropic-version", "2023-06-01")
            doOutput = true
            connectTimeout = 30000
            readTimeout = 45000
        }

        val messagesArray = JSONArray()
        history.forEach { (role, content) ->
            val msgObj = JSONObject().apply {
                put("role", if (role == "user") "user" else "assistant")
                put("content", content)
            }
            messagesArray.put(msgObj)
        }
        val userObj = JSONObject().apply {
            put("role", "user")
            put("content", userMessage)
        }
        messagesArray.put(userObj)

        val requestBody = JSONObject().apply {
            put("model", model)
            put("system", systemPrompt)
            put("max_tokens", 4000)
            put("messages", messagesArray)
        }

        OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
            writer.write(requestBody.toString())
            writer.flush()
        }

        val responseCode = conn.responseCode
        if (responseCode in 200..299) {
            val responseText = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
            val jsonResp = JSONObject(responseText)
            val contentArray = jsonResp.optJSONArray("content")
            if (contentArray != null && contentArray.length() > 0) {
                val sb = StringBuilder()
                for (i in 0 until contentArray.length()) {
                    val block = contentArray.getJSONObject(i)
                    if (block.optString("type") == "text") {
                        sb.append(block.optString("text"))
                    }
                }
                return sb.toString()
            }
            return ""
        } else {
            val errorText = try {
                BufferedReader(InputStreamReader(conn.errorStream ?: conn.inputStream, "UTF-8")).use { it.readText() }
            } catch (e: Exception) {
                "HTTP $responseCode"
            }
            throw IllegalStateException("خطا در ارتباط با سرور کلود ($responseCode): $errorText")
        }
    }
}

