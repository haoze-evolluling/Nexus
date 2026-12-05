package com.haoze.nexus.ui.compose

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import com.haoze.nexus.ui.design.theme.NexusThemeHolder
import com.haoze.nexus.ui.design.theme.ThemeColorStyle as DesignThemeColorStyle

fun getThemeModeIndex(context: Context): Int = ThemeController.nightModeIndex

fun setThemeModeIndex(context: Context, index: Int) {
    ThemeController.setNightModeIndex(context, index)
}

fun getThemeColorStyle(context: Context): ThemeColorStyle =
    ThemeColorStyle.fromStorageValue(
        context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE).getString("theme_color_style", null)
    )

fun setThemeColorStyle(context: Context, style: ThemeColorStyle) {
    context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        .edit { putString("theme_color_style", style.storageValue) }

    // 同步新版主题状态，旧设置页修改后立即生效
    val designStyle = DesignThemeColorStyle.fromStorageValue(style.storageValue)
    NexusThemeHolder.config.seedColor = designStyle.lightPrimary.toArgb()
    NexusThemeHolder.config.useDynamicColor = designStyle == DesignThemeColorStyle.SYSTEM
}
