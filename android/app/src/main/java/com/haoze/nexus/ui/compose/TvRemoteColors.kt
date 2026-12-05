package com.haoze.nexus.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal data class TvRemoteColors(
    val surface: Color,
    val controlSurface: Color,
    val controlSurfaceHigh: Color = controlSurface,
    val outlineVariant: Color,
    val primary: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color = error,
    val dpadBorder: Color
) {
    val pressedStateLayer: Color
        get() = primary.copy(alpha = 0.14f)
}

@Composable
internal fun rememberTvRemoteColors(): TvRemoteColors {
    val colorScheme = androidx.compose.material3.MaterialTheme.colorScheme
    return androidx.compose.runtime.remember(colorScheme) {
        TvRemoteColors(
            surface = colorScheme.surfaceContainerLow,
            controlSurface = colorScheme.surfaceContainer,
            controlSurfaceHigh = colorScheme.surfaceContainerHigh,
            outlineVariant = colorScheme.outlineVariant,
            primary = colorScheme.primary,
            onSurface = colorScheme.onSurface,
            onSurfaceVariant = colorScheme.onSurfaceVariant,
            primaryContainer = colorScheme.primaryContainer,
            onPrimaryContainer = colorScheme.onPrimaryContainer,
            secondaryContainer = colorScheme.secondaryContainer,
            onSecondaryContainer = colorScheme.onSecondaryContainer,
            tertiaryContainer = colorScheme.tertiaryContainer,
            onTertiaryContainer = colorScheme.onTertiaryContainer,
            error = colorScheme.error,
            errorContainer = colorScheme.errorContainer,
            onErrorContainer = colorScheme.onErrorContainer,
            dpadBorder = colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    }
}
