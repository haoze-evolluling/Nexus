package com.haoze.nexus.ui.gamepad

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GamepadSkin(
    val well: Color,
    val wellDark: Color,
    val wellLight: Color,
    val face: Color,
    val facePressed: Color,
    val edge: Color,
    val ridgeLight: Color,
    val ridgeDark: Color,
    val highlight: Color,
    val shadow: Color,
    val accent: Color,
    val onAccent: Color,
)

val LocalGamepadSkin = staticCompositionLocalOf<GamepadSkin> {
    error("GamepadSkin is not provided")
}

@Composable
fun rememberGamepadSkin(): GamepadSkin {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme) {
        val base = scheme.surfaceContainer
        GamepadSkin(
            well = base.gpDarker(0.10f),
            wellDark = base.gpDarker(0.20f),
            wellLight = base.gpLighter(0.04f),
            face = base.gpLighter(0.06f),
            facePressed = base.gpDarker(0.06f),
            edge = base.gpDarker(0.16f),
            ridgeLight = base.gpLighter(0.10f),
            ridgeDark = base.gpDarker(0.10f),
            highlight = scheme.onSurface,
            shadow = Color.Black,
            accent = scheme.primaryContainer,
            onAccent = scheme.onPrimaryContainer,
        )
    }
}
