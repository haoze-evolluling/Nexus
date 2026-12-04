package com.haoze.nexus.ui.compose

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.haoze.nexus.ui.design.theme.NexusThemeHolder
import com.haoze.nexus.ui.design.theme.ThemeRepository

object ThemeController {
    private const val PREFS_NAME = "settings_prefs"

    var nightModeIndex by mutableIntStateOf(ThemeRepository.MODE_SYSTEM)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        nightModeIndex = prefs.getInt(
            ThemeRepository.KEY_THEME_MODE_INDEX,
            ThemeRepository.MODE_SYSTEM
        )
        NexusThemeHolder.config.forceDarkMode =
            ThemeRepository.forceDarkModeForModeIndex(nightModeIndex)
    }

    fun setNightModeIndex(context: Context, index: Int) {
        nightModeIndex = index
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putInt(ThemeRepository.KEY_THEME_MODE_INDEX, index) }
        NexusThemeHolder.config.forceDarkMode = ThemeRepository.forceDarkModeForModeIndex(index)
    }
}
