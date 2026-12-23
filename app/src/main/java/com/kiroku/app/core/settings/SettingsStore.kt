package com.kiroku.app.core.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppSettings(
    val showAdultTitles: Boolean = false,
)

interface SettingsStore {
    val current: StateFlow<AppSettings>

    fun setShowAdultTitles(show: Boolean)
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
            ),
        )

    override val current: StateFlow<AppSettings> = state.asStateFlow()

    override fun setShowAdultTitles(show: Boolean) {
        preferences.edit { putBoolean(SHOW_ADULT_TITLES, show) }
        state.update { it.copy(showAdultTitles = show) }
    }

    private companion object {
        const val FILE_NAME = "settings"
        const val SHOW_ADULT_TITLES = "show_adult_titles"
    }
}
