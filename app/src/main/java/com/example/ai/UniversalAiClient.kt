package com.example.ai

import com.example.BuildConfig
import com.example.data.AiProviderType
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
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

        when (config.provider) {
            AiProviderType.GEMINI -> {
                callGemini(apiKey, model, systemPrompt, history, userMessage)
            }
            AiProviderType.OPENAI,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI -> {
                callOpenAiCompatible(baseUrl, apiKey, model, systemPrompt, history, userMessage, config.provider)
            }
            AiProviderType.CLAUDE_COMPATIBLE -> {
                callClaudeCompatible(baseUrl, apiKey, model, systemPrompt, history, userMessage)
            }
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
        // System message
        val systemObj = JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
        }
        messagesArray.put(systemObj)

        // History
        history.forEach { (role, content) ->
            val msgObj = JSONObject().apply {
                put("role", if (role == "user") "user" else "assistant")
                put("content", content)
            }
            messagesArray.put(msgObj)
        }

        // Current user message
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
