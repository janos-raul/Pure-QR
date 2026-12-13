package com.pureqr.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pureqr.app.data.SettingsDataStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

/** How sharp the camera image is that the scanner looks at. More pixels read smaller and thinner codes but need more power. */
enum class ScanResolution(val label: String, val width: Int, val height: Int, val description: String) {
    STANDARD("Standard (HD)", 1280, 720, "Fast and light. Works on every phone."),
    HIGH("High (Full HD)", 1920, 1080, "Reads small and thin codes better, especially from a distance."),
    MAXIMUM("Maximum (4K)", 3840, 2160, "For tiny or very thin codes. Slower, and the phone may warm up.")
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsDataStore = SettingsDataStore(application)

    val themeMode: StateFlow<ThemeMode> = settingsDataStore.themeMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThemeMode.SYSTEM
        )

    // Eager, so the right value is ready before the scanner opens
    val scanResolution: StateFlow<ScanResolution> = settingsDataStore.scanResolution
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ScanResolution.STANDARD
        )

    fun setScanResolution(resolution: ScanResolution) {
        viewModelScope.launch {
            settingsDataStore.saveScanResolution(resolution)
        }
    }

    // Eager, so the first frame already has the right colors
    val wallpaperColors: StateFlow<Boolean> = settingsDataStore.wallpaperColors
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    fun setWallpaperColors(on: Boolean) {
        viewModelScope.launch {
            settingsDataStore.saveWallpaperColors(on)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsDataStore.saveThemeMode(mode)
        }
    }
}
