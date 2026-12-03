package com.haoze.nexus.ui.design.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * Nexus 主题入口：Material3 Expressive + material-kolor 动态取色 + 背景层。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NexusTheme(
    darkTheme: Boolean? = null,
    dynamicColor: Boolean? = null,
    content: @Composable () -> Unit
) {
    val config = NexusThemeHolder.config
    val cardConfig = NexusThemeHolder.cardConfig
    val backgroundRenderState = remember { BackgroundRenderState() }
    val resolvedDarkTheme = darkTheme ?: isInDarkTheme(config.forceDarkMode)
    val resolvedDynamicColor = dynamicColor ?: config.useDynamicColor
    val colorScheme = rememberNexusColorScheme(
        darkTheme = resolvedDarkTheme,
        dynamicColor = resolvedDynamicColor,
        config = config,
        backgroundSeed = backgroundRenderState.seedColor
    )

    SystemBarController(resolvedDarkTheme)

    CompositionLocalProvider(
        LocalThemeConfig provides config,
        LocalCardConfig provides cardConfig,
        LocalBackgroundRenderState provides backgroundRenderState
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = nexusTypography(config)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                BackgroundLayer(config = config, renderState = backgroundRenderState)
                content()
            }
        }
    }
}

@Composable
@ReadOnlyComposable
fun isInDarkTheme(themeMode: Boolean?): Boolean = when (themeMode) {
    true -> true
    false -> false
    null -> isSystemInDarkTheme()
}
