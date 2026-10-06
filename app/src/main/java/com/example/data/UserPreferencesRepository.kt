package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The single DataStore file for UI/app preferences ("settings_pref"). DataStore allows exactly
 * one delegate per file name per process, so every consumer must go through this definition.
 */
internal val Context.settingsDataStore by preferencesDataStore(name = "settings_pref")

/**
 * Typed access to user preferences. Previously the keys and defaults were declared inside
 * TaskViewModel, which made them impossible to share with other screens without duplication.
 */
class UserPreferencesRepository(private val context: Context) {

    private val data: Flow<Preferences> get() = context.settingsDataStore.data

    private fun <T> pref(key: Preferences.Key<T>, default: T): Flow<T> =
        data.map { it[key] ?: default }.distinctUntilChanged()

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.settingsDataStore.edit { it[key] = value }
    }

    val darkTheme: Flow<Boolean> = pref(KEY_DARK_THEME, false)

    /** Light/dark choice; users of the old dark switch keep their setting (see [ThemeMode.resolve]). */
    val themeMode: Flow<ThemeMode> =
        data.map { ThemeMode.resolve(it[KEY_THEME_MODE], it[KEY_DARK_THEME]) }.distinctUntilChanged()
    val themePreset: Flow<ThemePreset> = data.map { ThemePreset.fromId(it[KEY_THEME_PRESET]) }.distinctUntilChanged()
    val twoColumnLayout: Flow<Boolean> = pref(KEY_TWO_COLUMN, false)
    /** Persian digits (۱۲۳) instead of the default Latin ones (123) everywhere on screen. */
    val persianDigits: Flow<Boolean> = pref(KEY_PERSIAN_DIGITS, false)
    val fontScale: Flow<Float> = pref(KEY_FONT_SCALE, 1.0f)
    val biometricLockEnabled: Flow<Boolean> = pref(KEY_BIOMETRIC_LOCK, false)
    val autoLockTimeoutMinutes: Flow<Int> = pref(KEY_AUTO_LOCK_TIMEOUT, 0)
    val secureScreen: Flow<Boolean> = pref(KEY_SECURE_SCREEN, false)
    val soundEffects: Flow<Boolean> = pref(KEY_SOUND_EFFECT, true)
    val noteColumnCount: Flow<Int> = pref(KEY_NOTE_COLUMN_COUNT, 2)
    val noteSortOrder: Flow<String> = pref(KEY_NOTE_SORT, "UPDATED")
    /** Tasks to finish per day, shown in the report (see [com.example.util.DailyGoal]). */
    val dailyGoal: Flow<Int> = pref(KEY_DAILY_GOAL, com.example.util.DailyGoal.DEFAULT)
    val firstLaunchAuthDone: Flow<Boolean> = pref(KEY_FIRST_LAUNCH_AUTH_DONE, true)

    val recentVoiceCommands: Flow<List<RecentVoiceCommand>> =
        data.map { RecentVoiceCommands.decode(it[KEY_RECENT_VOICE_COMMANDS]) }.distinctUntilChanged()

    suspend fun setDarkTheme(enabled: Boolean) = setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit {
            it[KEY_THEME_MODE] = mode.id
            it[KEY_DARK_THEME] = mode == ThemeMode.DARK // kept for older builds after a downgrade
        }
    }
    suspend fun setThemePreset(preset: ThemePreset) = set(KEY_THEME_PRESET, preset.id)
    suspend fun setTwoColumnLayout(enabled: Boolean) = set(KEY_TWO_COLUMN, enabled)
    suspend fun setPersianDigits(enabled: Boolean) = set(KEY_PERSIAN_DIGITS, enabled)
    suspend fun setFontScale(scale: Float) = set(KEY_FONT_SCALE, scale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE))
    suspend fun setBiometricLockEnabled(enabled: Boolean) = set(KEY_BIOMETRIC_LOCK, enabled)
    suspend fun setAutoLockTimeoutMinutes(minutes: Int) = set(KEY_AUTO_LOCK_TIMEOUT, minutes.coerceAtLeast(0))
    suspend fun setSecureScreen(enabled: Boolean) = set(KEY_SECURE_SCREEN, enabled)
    suspend fun setSoundEffects(enabled: Boolean) = set(KEY_SOUND_EFFECT, enabled)
    suspend fun setNoteColumnCount(count: Int) = set(KEY_NOTE_COLUMN_COUNT, count.coerceIn(1, 3))
    suspend fun setNoteSortOrder(order: String) = set(KEY_NOTE_SORT, order)
    suspend fun setDailyGoal(goal: Int) = set(KEY_DAILY_GOAL, goal.coerceIn(com.example.util.DailyGoal.RANGE))
    suspend fun setFirstLaunchAuthDone(done: Boolean) = set(KEY_FIRST_LAUNCH_AUTH_DONE, done)

    suspend fun isBiometricLockEnabledNow(): Boolean = biometricLockEnabled.first()
    suspend fun autoLockTimeoutMinutesNow(): Int = autoLockTimeoutMinutes.first()
    suspend fun soundEffectsEnabledNow(): Boolean = soundEffects.first()

    suspend fun recordVoiceCommand(text: String, categoryHint: String?, nowMillis: Long = System.currentTimeMillis()) {
        updateVoiceCommands { RecentVoiceCommands.recordUsage(it, text, categoryHint, nowMillis) }
    }

    suspend fun removeVoiceCommand(id: String) {
        updateVoiceCommands { list -> list.filterNot { it.id == id } }
    }

    suspend fun clearVoiceCommands() {
        updateVoiceCommands { emptyList() }
    }

    private suspend fun updateVoiceCommands(transform: (List<RecentVoiceCommand>) -> List<RecentVoiceCommand>) {
        context.settingsDataStore.edit { prefs ->
            val current = RecentVoiceCommands.decode(prefs[KEY_RECENT_VOICE_COMMANDS])
            prefs[KEY_RECENT_VOICE_COMMANDS] = RecentVoiceCommand.listToJsonString(transform(current))
        }
    }

    companion object {
        const val MIN_FONT_SCALE = 0.8f
        const val MAX_FONT_SCALE = 1.6f

        private val KEY_DARK_THEME = booleanPreferencesKey("pref_dark_theme")
        private val KEY_THEME_MODE = stringPreferencesKey("pref_theme_mode")
        private val KEY_THEME_PRESET = stringPreferencesKey("pref_theme_preset")
        private val KEY_TWO_COLUMN = booleanPreferencesKey("pref_two_column")
        private val KEY_FONT_SCALE = floatPreferencesKey("pref_font_scale")
        private val KEY_BIOMETRIC_LOCK = booleanPreferencesKey("pref_biometric_lock")
        private val KEY_AUTO_LOCK_TIMEOUT = intPreferencesKey("pref_auto_lock_timeout_minutes")
        private val KEY_SECURE_SCREEN = booleanPreferencesKey("pref_secure_screen")
        private val KEY_SOUND_EFFECT = booleanPreferencesKey("pref_sound_effect")
        private val KEY_RECENT_VOICE_COMMANDS = stringPreferencesKey("pref_recent_voice_commands_json")
        private val KEY_NOTE_COLUMN_COUNT = intPreferencesKey("pref_note_column_count")
        private val KEY_NOTE_SORT = stringPreferencesKey("pref_note_sort")
        private val KEY_DAILY_GOAL = intPreferencesKey("pref_daily_goal")
        private val KEY_PERSIAN_DIGITS = booleanPreferencesKey("pref_persian_digits")
        private val KEY_FIRST_LAUNCH_AUTH_DONE = booleanPreferencesKey("pref_first_launch_auth_done")
    }
}
