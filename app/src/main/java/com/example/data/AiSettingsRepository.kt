package com.example.data

import com.example.ai.AiModels

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiRequestConfig
import com.example.security.SecretCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * API keys live in their own DataStore file, encrypted with a Keystore key ([SecretCipher]).
 * That file is excluded from cloud backup / device transfer (see res/xml/backup_rules.xml).
 */
private val Context.secureAiStore by preferencesDataStore(name = "secure_ai_prefs")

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

    private val apiKeyPrefKeys by lazy {
        listOf(KEY_GEMINI_API_KEY, KEY_OPENAI_API_KEY, KEY_OPENROUTER_API_KEY, KEY_CLAUDE_API_KEY, KEY_CUSTOM_API_KEY)
    }

    private fun Preferences.secret(key: Preferences.Key<String>): String =
        this[key]?.let { SecretCipher.decrypt(it) } ?: ""

    private fun MutablePreferences.putSecret(key: Preferences.Key<String>, value: String) {
        if (value.isBlank()) remove(key) else this[key] = SecretCipher.encrypt(value)
    }

    private suspend fun saveApiKey(key: Preferences.Key<String>, value: String) {
        context.secureAiStore.edit { it.putSecret(key, value) }
        // Drop any plaintext copy written by older versions.
        context.settingsDataStore.edit { it.remove(key) }
    }

    /**
     * One-time migration: moves plaintext API keys written by earlier versions into the
     * encrypted store. Safe to call repeatedly.
     */
    suspend fun migrateLegacyPlaintextKeys() {
        val legacy = context.settingsDataStore.data.first()
        val toMigrate = apiKeyPrefKeys.mapNotNull { key -> legacy[key]?.let { Pair(key, it) } }
        if (toMigrate.isEmpty()) return
        context.secureAiStore.edit { secure ->
            toMigrate.forEach { (key, value) -> if (secure[key] == null) secure.putSecret(key, value) }
        }
        context.settingsDataStore.edit { prefs -> toMigrate.forEach { (key, _) -> prefs.remove(key) } }
    }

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

    val allAiSettingsFlow: Flow<AllAiSettings> = combine(context.settingsDataStore.data, context.secureAiStore.data) { prefs, secure ->
        val providerStr = prefs[KEY_AI_PROVIDER] ?: AiProviderType.GEMINI.name
        val provider = try {
            AiProviderType.valueOf(providerStr)
        } catch (e: Exception) {
            AiProviderType.GEMINI
        }

        val gemini = ProviderStoredSettings(
            apiKey = secure.secret(KEY_GEMINI_API_KEY).ifBlank { prefs[KEY_GEMINI_API_KEY] ?: "" },
            baseUrl = AiProviderType.GEMINI.defaultBaseUrl,
            modelName = AiModels.resolve(AiProviderType.GEMINI, prefs[KEY_GEMINI_MODEL])
        )
        val openAi = ProviderStoredSettings(
            apiKey = secure.secret(KEY_OPENAI_API_KEY).ifBlank { prefs[KEY_OPENAI_API_KEY] ?: "" },
            baseUrl = prefs[KEY_OPENAI_BASE_URL] ?: AiProviderType.OPENAI.defaultBaseUrl,
            modelName = AiModels.resolve(AiProviderType.OPENAI, prefs[KEY_OPENAI_MODEL])
        )
        val openRouter = ProviderStoredSettings(
            apiKey = secure.secret(KEY_OPENROUTER_API_KEY).ifBlank { prefs[KEY_OPENROUTER_API_KEY] ?: "" },
            baseUrl = AiProviderType.OPENROUTER.defaultBaseUrl,
            modelName = AiModels.resolve(AiProviderType.OPENROUTER, prefs[KEY_OPENROUTER_MODEL])
        )
        val claude = ProviderStoredSettings(
            apiKey = secure.secret(KEY_CLAUDE_API_KEY).ifBlank { prefs[KEY_CLAUDE_API_KEY] ?: "" },
            baseUrl = prefs[KEY_CLAUDE_BASE_URL] ?: AiProviderType.CLAUDE_COMPATIBLE.defaultBaseUrl,
            modelName = AiModels.resolve(AiProviderType.CLAUDE_COMPATIBLE, prefs[KEY_CLAUDE_MODEL])
        )
        val custom = ProviderStoredSettings(
            apiKey = secure.secret(KEY_CUSTOM_API_KEY).ifBlank { prefs[KEY_CUSTOM_API_KEY] ?: "" },
            baseUrl = prefs[KEY_CUSTOM_BASE_URL] ?: AiProviderType.CUSTOM_OPENAI.defaultBaseUrl,
            modelName = AiModels.resolve(AiProviderType.CUSTOM_OPENAI, prefs[KEY_CUSTOM_MODEL])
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
        context.settingsDataStore.edit { it[KEY_AI_PROVIDER] = provider.name }
    }

    suspend fun saveGeminiConfig(apiKey: String, model: String) {
        saveApiKey(KEY_GEMINI_API_KEY, apiKey)
        context.settingsDataStore.edit { it[KEY_GEMINI_MODEL] = model }
    }

    suspend fun saveOpenAiConfig(apiKey: String, baseUrl: String, model: String) {
        saveApiKey(KEY_OPENAI_API_KEY, apiKey)
        context.settingsDataStore.edit {
            it[KEY_OPENAI_BASE_URL] = baseUrl
            it[KEY_OPENAI_MODEL] = model
        }
    }

    suspend fun saveOpenRouterConfig(apiKey: String, model: String) {
        saveApiKey(KEY_OPENROUTER_API_KEY, apiKey)
        context.settingsDataStore.edit { it[KEY_OPENROUTER_MODEL] = model }
    }

    suspend fun saveClaudeConfig(apiKey: String, baseUrl: String, model: String) {
        saveApiKey(KEY_CLAUDE_API_KEY, apiKey)
        context.settingsDataStore.edit {
            it[KEY_CLAUDE_BASE_URL] = baseUrl
            it[KEY_CLAUDE_MODEL] = model
        }
    }

    suspend fun saveCustomConfig(apiKey: String, baseUrl: String, model: String) {
        saveApiKey(KEY_CUSTOM_API_KEY, apiKey)
        context.settingsDataStore.edit {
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
        val apiKeyPref = when (provider) {
            AiProviderType.GEMINI -> KEY_GEMINI_API_KEY
            AiProviderType.OPENAI -> KEY_OPENAI_API_KEY
            AiProviderType.OPENROUTER -> KEY_OPENROUTER_API_KEY
            AiProviderType.CLAUDE_COMPATIBLE -> KEY_CLAUDE_API_KEY
            AiProviderType.CUSTOM_OPENAI -> KEY_CUSTOM_API_KEY
        }
        saveApiKey(apiKeyPref, apiKey)
        context.settingsDataStore.edit { prefs ->
            if (setAsActive) {
                prefs[KEY_AI_PROVIDER] = provider.name
            }
            when (provider) {
                AiProviderType.GEMINI -> {
                    prefs[KEY_GEMINI_MODEL] = model
                }
                AiProviderType.OPENAI -> {
                    prefs[KEY_OPENAI_BASE_URL] = baseUrl
                    prefs[KEY_OPENAI_MODEL] = model
                }
                AiProviderType.OPENROUTER -> {
                    prefs[KEY_OPENROUTER_MODEL] = model
                }
                AiProviderType.CLAUDE_COMPATIBLE -> {
                    prefs[KEY_CLAUDE_BASE_URL] = baseUrl
                    prefs[KEY_CLAUDE_MODEL] = model
                }
                AiProviderType.CUSTOM_OPENAI -> {
                    prefs[KEY_CUSTOM_BASE_URL] = baseUrl
                    prefs[KEY_CUSTOM_MODEL] = model
                }
            }
        }
    }
}

