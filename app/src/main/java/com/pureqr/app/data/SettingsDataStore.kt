package com.pureqr.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pureqr.app.viewmodel.ScanResolution
import com.pureqr.app.viewmodel.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val scanResolutionKey = stringPreferencesKey("scan_resolution")
    private val wallpaperColorsKey = booleanPreferencesKey("wallpaper_colors")

    /** Android 12+: color the app from the wallpaper instead of Indigo Night. Off unless chosen. */
    val wallpaperColors: Flow<Boolean> = context.dataStore.data.map { it[wallpaperColorsKey] ?: false }

    suspend fun saveWallpaperColors(on: Boolean) {
        context.dataStore.edit { it[wallpaperColorsKey] = on }
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val name = preferences[themeKey] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(name)
        } catch (e: Exception) {
            ThemeMode.SYSTEM
        }
    }

    val scanResolution: Flow<ScanResolution> = context.dataStore.data.map { preferences ->
        runCatching { ScanResolution.valueOf(preferences[scanResolutionKey] ?: ScanResolution.STANDARD.name) }
            .getOrDefault(ScanResolution.STANDARD)
    }

    suspend fun saveScanResolution(resolution: ScanResolution) {
        context.dataStore.edit { preferences ->
            preferences[scanResolutionKey] = resolution.name
        }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[themeKey] = mode.name
        }
    }
}
