package com.kiroku.app.core.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppSettings(
    val showAdultTitles: Boolean = false,
    val chapterAlerts: Boolean = true,
    // Off means Kiroku's own colours. Android offers the others since version 12.
    val wallpaperColors: Boolean = true,
)

interface SettingsStore {
    val current: StateFlow<AppSettings>

    fun setShowAdultTitles(show: Boolean)

    fun setChapterAlerts(enabled: Boolean)

    fun setWallpaperColors(enabled: Boolean)
}

/**
 * Settings live in shared preferences because they must be known before the
 * first screen is drawn. A store that loads later would show a hidden title for
 * a moment. Nothing secret belongs here.
 */
class PreferencesSettingsStore(
    context: Context,
) : SettingsStore {
    private val preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    private val state =
        MutableStateFlow(
            AppSettings(
                showAdultTitles = preferences.getBoolean(SHOW_ADULT_TITLES, false),
                chapterAlerts = preferences.getBoolean(CHAPTER_ALERTS, true),
                wallpaperColors = preferences.getBoolean(WALLPAPER_COLORS, true),
            ),
        )

    override val current: StateFlow<AppSettings> = state.asStateFlow()

    override fun setShowAdultTitles(show: Boolean) {
        preferences.edit { putBoolean(SHOW_ADULT_TITLES, show) }
        state.update { it.copy(showAdultTitles = show) }
    }

    override fun setChapterAlerts(enabled: Boolean) {
        preferences.edit { putBoolean(CHAPTER_ALERTS, enabled) }
        state.update { it.copy(chapterAlerts = enabled) }
    }

    override fun setWallpaperColors(enabled: Boolean) {
        preferences.edit { putBoolean(WALLPAPER_COLORS, enabled) }
        state.update { it.copy(wallpaperColors = enabled) }
    }

    private companion object {
        const val FILE_NAME = "settings"
        const val SHOW_ADULT_TITLES = "show_adult_titles"
        const val CHAPTER_ALERTS = "chapter_alerts"
        const val WALLPAPER_COLORS = "wallpaper_colors"
    }
}
