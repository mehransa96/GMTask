package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.ai.AiRequestConfig
import com.example.ui.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ProviderStoredSettings(
    val apiKey: String = "",
    val baseUrl: String = "",
    val modelName: String = ""
)

data class AllAiSettings(
    val activeProvider: AiProviderType = AiProviderType.GEMINI,
    val gemini: ProviderStoredSettings = ProviderStoredSettings(baseUrl = AiProviderType.GEMINI.defaultBaseUrl, modelName = AiProviderType.GEMINI.defaultModel),
    val openAi: ProviderStoredSettings = ProviderStoredSettings(baseUrl = AiProviderType.OPENAI.defaultBaseUrl, modelName = AiProviderType.OPENAI.defaultModel),
    val openRouter: ProviderStoredSettings = ProviderStoredSettings(baseUrl = AiProviderType.OPENROUTER.defaultBaseUrl, modelName = AiProviderType.OPENROUTER.defaultModel),
    val claude: ProviderStoredSettings = ProviderStoredSettings(baseUrl = AiProviderType.CLAUDE_COMPATIBLE.defaultBaseUrl, modelName = AiProviderType.CLAUDE_COMPATIBLE.defaultModel),
    val custom: ProviderStoredSettings = ProviderStoredSettings(baseUrl = AiProviderType.CUSTOM_OPENAI.defaultBaseUrl, modelName = AiProviderType.CUSTOM_OPENAI.defaultModel)
) {
    fun getSettingsFor(provider: AiProviderType): ProviderStoredSettings {
        return when (provider) {
            AiProviderType.GEMINI -> gemini
            AiProviderType.OPENAI -> openAi
            AiProviderType.OPENROUTER -> openRouter
            AiProviderType.CLAUDE_COMPATIBLE -> claude
            AiProviderType.CUSTOM_OPENAI -> custom
        }
    }
}

class AiSettingsRepository(private val context: Context) {

    private val KEY_AI_PROVIDER = stringPreferencesKey("ai_pref_provider")
    private val KEY_GEMINI_API_KEY = stringPreferencesKey("ai_pref_gemini_api_key")
    private val KEY_GEMINI_MODEL = stringPreferencesKey("ai_pref_gemini_model")

    private val KEY_OPENAI_API_KEY = stringPreferencesKey("ai_pref_openai_api_key")
    private val KEY_OPENAI_BASE_URL = stringPreferencesKey("ai_pref_openai_base_url")
    private val KEY_OPENAI_MODEL = stringPreferencesKey("ai_pref_openai_model")

    private val KEY_OPENROUTER_API_KEY = stringPreferencesKey("ai_pref_openrouter_api_key")
    private val KEY_OPENROUTER_MODEL = stringPreferencesKey("ai_pref_openrouter_model")

    private val KEY_CLAUDE_API_KEY = stringPreferencesKey("ai_pref_claude_api_key")
    private val KEY_CLAUDE_BASE_URL = stringPreferencesKey("ai_pref_claude_base_url")
    private val KEY_CLAUDE_MODEL = stringPreferencesKey("ai_pref_claude_model")

    private val KEY_CUSTOM_API_KEY = stringPreferencesKey("ai_pref_custom_api_key")
    private val KEY_CUSTOM_BASE_URL = stringPreferencesKey("ai_pref_custom_base_url")
    private val KEY_CUSTOM_MODEL = stringPreferencesKey("ai_pref_custom_model")

    val allAiSettingsFlow: Flow<AllAiSettings> = context.dataStore.data.map { prefs ->
        val providerStr = prefs[KEY_AI_PROVIDER] ?: AiProviderType.GEMINI.name
        val provider = try {
            AiProviderType.valueOf(providerStr)
        } catch (e: Exception) {
            AiProviderType.GEMINI
        }

        val gemini = ProviderStoredSettings(
            apiKey = prefs[KEY_GEMINI_API_KEY] ?: "",
            baseUrl = AiProviderType.GEMINI.defaultBaseUrl,
            modelName = prefs[KEY_GEMINI_MODEL] ?: AiProviderType.GEMINI.defaultModel
        )
        val openAi = ProviderStoredSettings(
            apiKey = prefs[KEY_OPENAI_API_KEY] ?: "",
            baseUrl = prefs[KEY_OPENAI_BASE_URL] ?: AiProviderType.OPENAI.defaultBaseUrl,
            modelName = prefs[KEY_OPENAI_MODEL] ?: AiProviderType.OPENAI.defaultModel
        )
        val openRouter = ProviderStoredSettings(
            apiKey = prefs[KEY_OPENROUTER_API_KEY] ?: "",
            baseUrl = AiProviderType.OPENROUTER.defaultBaseUrl,
            modelName = prefs[KEY_OPENROUTER_MODEL] ?: AiProviderType.OPENROUTER.defaultModel
        )
        val claude = ProviderStoredSettings(
            apiKey = prefs[KEY_CLAUDE_API_KEY] ?: "",
            baseUrl = prefs[KEY_CLAUDE_BASE_URL] ?: AiProviderType.CLAUDE_COMPATIBLE.defaultBaseUrl,
            modelName = prefs[KEY_CLAUDE_MODEL] ?: AiProviderType.CLAUDE_COMPATIBLE.defaultModel
        )
        val custom = ProviderStoredSettings(
            apiKey = prefs[KEY_CUSTOM_API_KEY] ?: "",
            baseUrl = prefs[KEY_CUSTOM_BASE_URL] ?: AiProviderType.CUSTOM_OPENAI.defaultBaseUrl,
            modelName = prefs[KEY_CUSTOM_MODEL] ?: AiProviderType.CUSTOM_OPENAI.defaultModel
        )

        AllAiSettings(
            activeProvider = provider,
            gemini = gemini,
            openAi = openAi,
            openRouter = openRouter,
            claude = claude,
            custom = custom
        )
    }

    val aiConfigFlow: Flow<AiRequestConfig> = allAiSettingsFlow.map { all ->
        val active = all.activeProvider
        val current = all.getSettingsFor(active)
        AiRequestConfig(
            provider = active,
            apiKey = current.apiKey,
            baseUrl = current.baseUrl.ifBlank { active.defaultBaseUrl },
            modelName = current.modelName.ifBlank { active.defaultModel }
        )
    }

    suspend fun saveProvider(provider: AiProviderType) {
        context.dataStore.edit { it[KEY_AI_PROVIDER] = provider.name }
    }

    suspend fun saveGeminiConfig(apiKey: String, model: String) {
        context.dataStore.edit {
            it[KEY_GEMINI_API_KEY] = apiKey
            it[KEY_GEMINI_MODEL] = model
        }
    }

    suspend fun saveOpenAiConfig(apiKey: String, baseUrl: String, model: String) {
        context.dataStore.edit {
            it[KEY_OPENAI_API_KEY] = apiKey
            it[KEY_OPENAI_BASE_URL] = baseUrl
            it[KEY_OPENAI_MODEL] = model
        }
    }

    suspend fun saveOpenRouterConfig(apiKey: String, model: String) {
        context.dataStore.edit {
            it[KEY_OPENROUTER_API_KEY] = apiKey
            it[KEY_OPENROUTER_MODEL] = model
        }
    }

    suspend fun saveClaudeConfig(apiKey: String, baseUrl: String, model: String) {
        context.dataStore.edit {
            it[KEY_CLAUDE_API_KEY] = apiKey
            it[KEY_CLAUDE_BASE_URL] = baseUrl
            it[KEY_CLAUDE_MODEL] = model
        }
    }

    suspend fun saveCustomConfig(apiKey: String, baseUrl: String, model: String) {
        context.dataStore.edit {
            it[KEY_CUSTOM_API_KEY] = apiKey
            it[KEY_CUSTOM_BASE_URL] = baseUrl
            it[KEY_CUSTOM_MODEL] = model
        }
    }

    suspend fun saveProviderSettings(
        provider: AiProviderType,
        apiKey: String,
        baseUrl: String,
        model: String,
        setAsActive: Boolean = true
    ) {
        context.dataStore.edit { prefs ->
            if (setAsActive) {
                prefs[KEY_AI_PROVIDER] = provider.name
            }
            when (provider) {
                AiProviderType.GEMINI -> {
                    prefs[KEY_GEMINI_API_KEY] = apiKey
                    prefs[KEY_GEMINI_MODEL] = model
                }
                AiProviderType.OPENAI -> {
                    prefs[KEY_OPENAI_API_KEY] = apiKey
                    prefs[KEY_OPENAI_BASE_URL] = baseUrl
                    prefs[KEY_OPENAI_MODEL] = model
                }
                AiProviderType.OPENROUTER -> {
                    prefs[KEY_OPENROUTER_API_KEY] = apiKey
                    prefs[KEY_OPENROUTER_MODEL] = model
                }
                AiProviderType.CLAUDE_COMPATIBLE -> {
                    prefs[KEY_CLAUDE_API_KEY] = apiKey
                    prefs[KEY_CLAUDE_BASE_URL] = baseUrl
                    prefs[KEY_CLAUDE_MODEL] = model
                }
                AiProviderType.CUSTOM_OPENAI -> {
                    prefs[KEY_CUSTOM_API_KEY] = apiKey
                    prefs[KEY_CUSTOM_BASE_URL] = baseUrl
                    prefs[KEY_CUSTOM_MODEL] = model
                }
            }
        }
    }
}

