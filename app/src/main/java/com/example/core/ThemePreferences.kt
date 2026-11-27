package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CircleThemeAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.themeDataStore by preferencesDataStore(name = "circle_theme_prefs")

data class ThemePreferenceState(
    val darkMode: Boolean = true,
    val accent: CircleThemeAccent = CircleThemeAccent.MIDNIGHT_INDIGO,
    val reducedMotion: Boolean = false
)

class ThemePreferences(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keyAccent = stringPreferencesKey("theme_accent")
    private val keyReducedMotion = booleanPreferencesKey("reduced_motion")

    val themeFlow: Flow<ThemePreferenceState> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else emit(emptyPreferences())
        }
        .map { prefs ->
            val accent = CircleThemeAccent.fromStored(prefs[keyAccent])
            ThemePreferenceState(
                darkMode = prefs[keyDarkMode] ?: true,
                accent = accent,
                reducedMotion = prefs[keyReducedMotion] ?: false
            )
        }

    suspend fun setDarkMode(enabled: Boolean) {
        runCatching {
            context.themeDataStore.edit { it[keyDarkMode] = enabled }
        }
    }

    suspend fun setAccent(accent: CircleThemeAccent) {
        runCatching {
            context.themeDataStore.edit { it[keyAccent] = accent.name }
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        runCatching {
            context.themeDataStore.edit { it[keyReducedMotion] = enabled }
        }
    }
}
