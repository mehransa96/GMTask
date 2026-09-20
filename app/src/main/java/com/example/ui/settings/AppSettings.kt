package com.example.ui.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.theme.AccentOption
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class AppSettings(context: Context) {
    private val appContext = context.applicationContext
    val preferencesManager: PreferencesManager = PreferencesManager(appContext)

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("taskyar_settings", Context.MODE_PRIVATE)

    val userPreferencesFlow: Flow<UserPreferences> = preferencesManager.userPreferencesFlow

    init {
        // One-time migration from SharedPreferences to DataStore if needed
        migrateFromSharedPreferencesIfNeeded()
    }

    private fun migrateFromSharedPreferencesIfNeeded() {
        val migrated = prefs.getBoolean("migrated_to_datastore", false)
        if (!migrated) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    preferencesManager.updateThemeMode(themeMode)
                    preferencesManager.updateAccentOption(accentOption)
                    preferencesManager.updateFontScale(fontScale)
                    preferencesManager.updatePersianDigits(persianDigitsEnabled)
                    preferencesManager.updateEncryptionPassphrase(encryptionPassphrase)
                    preferencesManager.updateLastCloudSync(lastCloudSync)
                    preferencesManager.updateCloudSyncEnabled(isCloudSyncEnabled)
                    preferencesManager.updateRealtimeSyncEnabled(isRealtimeSyncEnabled)
                    preferencesManager.updateSyncId(syncId)
                    prefs.edit().putBoolean("migrated_to_datastore", true).apply()
                } catch (e: Exception) {
                    // Fail-safe
                }
            }
        }
    }

    var themeMode: ThemeMode
        get() {
            val name = prefs.getString("theme_mode", ThemeMode.SYSTEM.name)
            return try { ThemeMode.valueOf(name!!) } catch (e: Exception) { ThemeMode.SYSTEM }
        }
        set(value) {
            prefs.edit().putString("theme_mode", value.name).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateThemeMode(value)
            }
        }

    var accentOption: AccentOption
        get() {
            val name = prefs.getString("accent_option", AccentOption.EMERALD.name)
            return try { AccentOption.valueOf(name!!) } catch (e: Exception) { AccentOption.EMERALD }
        }
        set(value) {
            prefs.edit().putString("accent_option", value.name).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateAccentOption(value)
            }
        }

    var fontScale: FontScaleOption
        get() {
            val name = prefs.getString("font_scale", FontScaleOption.STANDARD.name)
            return try { FontScaleOption.valueOf(name!!) } catch (e: Exception) { FontScaleOption.STANDARD }
        }
        set(value) {
            prefs.edit().putString("font_scale", value.name).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateFontScale(value)
            }
        }

    var persianDigitsEnabled: Boolean
        get() = prefs.getBoolean("persian_digits", false)
        set(value) {
            prefs.edit().putBoolean("persian_digits", value).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updatePersianDigits(value)
            }
        }

    var encryptionPassphrase: String
        get() = prefs.getString("enc_passphrase", "TaskYarSecureKey@2026") ?: "TaskYarSecureKey@2026"
        set(value) {
            prefs.edit().putString("enc_passphrase", value).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateEncryptionPassphrase(value)
            }
        }

    var lastCloudSync: Long
        get() = prefs.getLong("last_cloud_sync", 0L)
        set(value) {
            prefs.edit().putLong("last_cloud_sync", value).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateLastCloudSync(value)
            }
        }

    var isCloudSyncEnabled: Boolean
        get() = prefs.getBoolean("cloud_sync_enabled", true)
        set(value) {
            prefs.edit().putBoolean("cloud_sync_enabled", value).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateCloudSyncEnabled(value)
            }
        }

    var isRealtimeSyncEnabled: Boolean
        get() = prefs.getBoolean("realtime_sync_enabled", true)
        set(value) {
            prefs.edit().putBoolean("realtime_sync_enabled", value).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateRealtimeSyncEnabled(value)
            }
        }

    var syncId: String
        get() {
            var id = prefs.getString("cloud_sync_id", null)
            if (id.isNullOrBlank()) {
                val generated = "TY-" + java.util.UUID.randomUUID().toString().take(8).uppercase()
                prefs.edit().putString("cloud_sync_id", generated).apply()
                id = generated
            }
            return id
        }
        set(value) {
            val sanitized = value.trim().uppercase()
            val finalId = sanitized.ifEmpty { "TY-DEFAULT" }
            prefs.edit().putString("cloud_sync_id", finalId).apply()
            CoroutineScope(Dispatchers.IO).launch {
                preferencesManager.updateSyncId(finalId)
            }
        }
}
