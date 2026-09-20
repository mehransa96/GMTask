package com.example.ui.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentOption
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentOption: AccentOption = AccentOption.EMERALD,
    val fontScale: FontScaleOption = FontScaleOption.STANDARD,
    val persianDigitsEnabled: Boolean = false,
    val encryptionPassphrase: String = "TaskYarSecureKey@2026",
    val lastCloudSync: Long = 0L,
    val isCloudSyncEnabled: Boolean = true,
    val isRealtimeSyncEnabled: Boolean = true,
    val syncId: String = "TY-DEFAULT"
)

class PreferencesManager(private val context: Context) {

    companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_OPTION = stringPreferencesKey("accent_option")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val PERSIAN_DIGITS_ENABLED = booleanPreferencesKey("persian_digits_enabled")
        val ENCRYPTION_PASSPHRASE = stringPreferencesKey("encryption_passphrase")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val REALTIME_SYNC_ENABLED = booleanPreferencesKey("realtime_sync_enabled")
        val SYNC_ID = stringPreferencesKey("sync_id")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val themeModeName = preferences[THEME_MODE] ?: ThemeMode.SYSTEM.name
            val themeMode = try { ThemeMode.valueOf(themeModeName) } catch (e: Exception) { ThemeMode.SYSTEM }

            val accentName = preferences[ACCENT_OPTION] ?: AccentOption.EMERALD.name
            val accentOption = try { AccentOption.valueOf(accentName) } catch (e: Exception) { AccentOption.EMERALD }

            val fontScaleName = preferences[FONT_SCALE] ?: FontScaleOption.STANDARD.name
            val fontScale = try { FontScaleOption.valueOf(fontScaleName) } catch (e: Exception) { FontScaleOption.STANDARD }

            val persianDigits = preferences[PERSIAN_DIGITS_ENABLED] ?: false
            val passphrase = preferences[ENCRYPTION_PASSPHRASE] ?: "TaskYarSecureKey@2026"
            val lastSync = preferences[LAST_CLOUD_SYNC] ?: 0L
            val cloudSync = preferences[CLOUD_SYNC_ENABLED] ?: true
            val realtimeSync = preferences[REALTIME_SYNC_ENABLED] ?: true
            val syncId = preferences[SYNC_ID] ?: "TY-DEFAULT"

            UserPreferences(
                themeMode = themeMode,
                accentOption = accentOption,
                fontScale = fontScale,
                persianDigitsEnabled = persianDigits,
                encryptionPassphrase = passphrase,
                lastCloudSync = lastSync,
                isCloudSyncEnabled = cloudSync,
                isRealtimeSyncEnabled = realtimeSync,
                syncId = syncId
            )
        }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE] = themeMode.name
        }
    }

    suspend fun updateAccentOption(accentOption: AccentOption) {
        context.dataStore.edit { preferences ->
            preferences[ACCENT_OPTION] = accentOption.name
        }
    }

    suspend fun updateFontScale(fontScale: FontScaleOption) {
        context.dataStore.edit { preferences ->
            preferences[FONT_SCALE] = fontScale.name
        }
    }

    suspend fun updatePersianDigits(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PERSIAN_DIGITS_ENABLED] = enabled
        }
    }

    suspend fun updateEncryptionPassphrase(passphrase: String) {
        context.dataStore.edit { preferences ->
            preferences[ENCRYPTION_PASSPHRASE] = passphrase
        }
    }

    suspend fun updateLastCloudSync(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[LAST_CLOUD_SYNC] = timestamp
        }
    }

    suspend fun updateCloudSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[CLOUD_SYNC_ENABLED] = enabled
        }
    }

    suspend fun updateRealtimeSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[REALTIME_SYNC_ENABLED] = enabled
        }
    }

    suspend fun updateSyncId(syncId: String) {
        context.dataStore.edit { preferences ->
            preferences[SYNC_ID] = syncId.trim().uppercase().ifEmpty { "TY-DEFAULT" }
        }
    }
}
