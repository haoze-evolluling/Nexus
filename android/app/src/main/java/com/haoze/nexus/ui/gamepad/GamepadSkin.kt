package com.haoze.nexus.ui.gamepad

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 手柄 3D 控件皮肤：所有层次均从当前 [MaterialTheme.colorScheme] 派生，
 * 深浅主题共用一套语义，几何尺寸与触摸逻辑保持不变。
 */
@Immutable
data class GamepadSkin(
    /** 按键凹槽底面。 */
    val well: Color,
    /** 凹槽最深处 / 渐变暗端。 */
    val wellDark: Color,
    /** 凹槽渐变亮端。 */
    val wellLight: Color,
    /** 键帽静止表面。 */
    val face: Color,
    /** 键帽按下表面。 */
    val facePressed: Color,
    /** 键帽侧壁。 */
    val edge: Color,
    /** 立体渐变亮端。 */
    val ridgeLight: Color,
    /** 立体渐变暗端。 */
    val ridgeDark: Color,
    /** 高光/描边基准色（onSurface）。 */
    val highlight: Color,
    /** 阴影基准色。 */
    val shadow: Color,
    /** 激活态（L3/R3 等）强调色。 */
    val accent: Color,
    /** 激活态内容色。 */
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
