package com.ldlywt.note.utils

import android.content.Context
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ldlywt.note.App
import com.ldlywt.note.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private const val THEME_PREFERENCES = "THEME_PREFERENCES"
private val Context.themePreferences by preferencesDataStore(name = THEME_PREFERENCES)


object SettingsPreferences {
    enum class ThemeMode(@StringRes val resId: Int) {
        LIGHT(R.string.light_mode), DARK(R.string.dark_mode), SYSTEM(R.string.use_device_theme),
    }

    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FONT_SCALE = intPreferencesKey("font_scale")
        val INTRO_GENERATED = booleanPreferencesKey("intro_generated")

        const val DEFAULT_AI_BASE_URL = "https://api.deepseek.com/v1"
        const val DEFAULT_AI_MODEL = "deepseek-chat"
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_AUTO_ON_OPEN = booleanPreferencesKey("ai_auto_on_open")
        val AI_LAST_CHECK_DATE = stringPreferencesKey("ai_last_check_date")
        val AI_TIMEOUT_SECONDS = intPreferencesKey("ai_timeout_seconds")
    }

    /** Available text scale percentages applied to the whole app. */
    val fontScaleOptions = listOf(85, 100, 115, 130)


    private val themePreferences = App.instance.themePreferences

    val themeMode = themePreferences.getEnum(PreferencesKeys.THEME_MODE, ThemeMode.SYSTEM)
    val dynamicColor = themePreferences.getBoolean(PreferencesKeys.DYNAMIC_COLOR, false)

    /** Text scale in percent, e.g. 100 means the system font scale. */
    val fontScale = themePreferences.getInt(PreferencesKeys.FONT_SCALE, 100)

    /** Whether the first-launch sample note has already been created. */
    val introGenerated = themePreferences.getBoolean(PreferencesKeys.INTRO_GENERATED, false)

    val aiBaseUrl = themePreferences.getString(PreferencesKeys.AI_BASE_URL, PreferencesKeys.DEFAULT_AI_BASE_URL)
    val aiApiKey = themePreferences.getString(PreferencesKeys.AI_API_KEY, "")
    val aiModel = themePreferences.getString(PreferencesKeys.AI_MODEL, PreferencesKeys.DEFAULT_AI_MODEL)
    val aiAutoOnOpen = themePreferences.getBoolean(PreferencesKeys.AI_AUTO_ON_OPEN, true)
    val aiLastCheckDate = themePreferences.getString(PreferencesKeys.AI_LAST_CHECK_DATE, "")
    val aiTimeoutSeconds = themePreferences.getInt(PreferencesKeys.AI_TIMEOUT_SECONDS, 120)

    val defaultAiBaseUrl = PreferencesKeys.DEFAULT_AI_BASE_URL
    val defaultAiModel = PreferencesKeys.DEFAULT_AI_MODEL

    private suspend fun <T> updatePreference(key: Preferences.Key<T>, value: T) {
        themePreferences.edit { preferences ->
            preferences[key] = value
        }
    }

    fun applyAppCompatThemeMode(themeMode: ThemeMode) {
        val appCompatMode = when (themeMode) {
            ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(appCompatMode)
    }

    suspend fun changeThemeMode(themeMode: ThemeMode) {
        updatePreference(PreferencesKeys.THEME_MODE, themeMode.name)
        withContext(Dispatchers.Main) {
            applyAppCompatThemeMode(themeMode)
        }
    }


    suspend fun changeDynamicColor(dynamicTheme: Boolean) {
        updatePreference(PreferencesKeys.DYNAMIC_COLOR, dynamicTheme)
    }

    suspend fun changeFontScale(scalePercent: Int) {
        updatePreference(PreferencesKeys.FONT_SCALE, scalePercent)
    }

    suspend fun changeIntroGenerated(generated: Boolean) {
        updatePreference(PreferencesKeys.INTRO_GENERATED, generated)
    }

    suspend fun changeAiBaseUrl(value: String) {
        updatePreference(PreferencesKeys.AI_BASE_URL, value)
    }

    suspend fun changeAiApiKey(value: String) {
        updatePreference(PreferencesKeys.AI_API_KEY, value)
    }

    suspend fun changeAiModel(value: String) {
        updatePreference(PreferencesKeys.AI_MODEL, value)
    }

    suspend fun changeAiAutoOnOpen(enabled: Boolean) {
        updatePreference(PreferencesKeys.AI_AUTO_ON_OPEN, enabled)
    }

    suspend fun changeAiLastCheckDate(value: String) {
        updatePreference(PreferencesKeys.AI_LAST_CHECK_DATE, value)
    }

    suspend fun changeAiTimeoutSeconds(value: Int) {
        updatePreference(PreferencesKeys.AI_TIMEOUT_SECONDS, value)
    }
}


inline fun <reified T : Enum<T>> DataStore<Preferences>.getEnum(key: Preferences.Key<String>, defaultValue: T): Flow<T> {
    return this.data.map { preferences ->
        preferences[key]?.let {
            try {
                enumValueOf<T>(it)
            } catch (e: IllegalArgumentException) {
                defaultValue
            }
        } ?: defaultValue
    }
}


fun DataStore<Preferences>.getBoolean(key: Preferences.Key<Boolean>, defaultValue: Boolean): Flow<Boolean> {
    return this.data.map { preferences ->
        preferences[key] ?: defaultValue
    }
}

fun DataStore<Preferences>.getInt(key: Preferences.Key<Int>, defaultValue: Int): Flow<Int> {
    return this.data.map { preferences ->
        preferences[key] ?: defaultValue
    }
}

fun DataStore<Preferences>.getString(key: Preferences.Key<String>, defaultValue: String?): Flow<String?> {
    return this.data.map { preferences ->
        preferences[key] ?: defaultValue
    }
}

