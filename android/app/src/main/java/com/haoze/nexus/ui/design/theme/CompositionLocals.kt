package com.haoze.nexus.ui.design.theme

import androidx.compose.runtime.compositionLocalOf

/** 当前主题配置；预览时使用默认实例。 */
val LocalThemeConfig = compositionLocalOf { ThemeConfig() }

/** 卡片透明度/背景配置。 */
val LocalCardConfig = compositionLocalOf { CardConfig() }

/** 背景图加载状态与取色结果。 */
val LocalBackgroundRenderState = compositionLocalOf { BackgroundRenderState() }
