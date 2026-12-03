package com.haoze.nexus.ui.design.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions

/** 全局页面过渡动画风格，与 BakaSU 的预测性返回动画选项一一对应。 */
enum class NexusNavAnimationStyle(val storageValue: String) {
    SCALE("scale"),
    AOSP("aosp"),
    MIUIX("miuix"),
    CLASSIC("ksu_classic"),
    NONE("none");

    companion object {
        fun fromStorageValue(value: String?): NexusNavAnimationStyle =
            entries.firstOrNull { it.storageValue == value } ?: SCALE
    }
}

/** 缩放返回动画的退出方向。 */
fun predictiveBackExitDirectionFromStorage(value: String?): PredictiveBackExitDirection =
    when (value) {
        "always_right" -> PredictiveBackExitDirection.ALWAYS_RIGHT
        "always_left" -> PredictiveBackExitDirection.ALWAYS_LEFT
        else -> PredictiveBackExitDirection.FOLLOW_GESTURE
    }

fun PredictiveBackExitDirection.storageValue(): String = when (this) {
    PredictiveBackExitDirection.FOLLOW_GESTURE -> "follow_gesture"
    PredictiveBackExitDirection.ALWAYS_RIGHT -> "always_right"
    PredictiveBackExitDirection.ALWAYS_LEFT -> "always_left"
}

/** 按用户选择构建导航过渡。 */
fun nexusNavTransition(
    style: NexusNavAnimationStyle,
    exitDirection: PredictiveBackExitDirection,
): NavTransition = when (style) {
    NexusNavAnimationStyle.SCALE -> scaleNavTransition(exitDirection)
    NexusNavAnimationStyle.AOSP -> AospNavTransition
    NexusNavAnimationStyle.MIUIX -> NavTransitions.MiuixDefault
    NexusNavAnimationStyle.CLASSIC -> ClassicNavTransition
    NexusNavAnimationStyle.NONE -> NoPredictiveBackTransition
}

/**
 * 统一的导航层视觉效果：动画期间裁切圆角并压暗底层页面。
 *
 * 与 BakaSU 不同，这里不填充 [NavDisplayEffects.backdropColor]：
 * Nexus 的背景图由主题层绘制在导航宿主之外，透视出来才是正确的自定义背景。
 */
@Composable
fun rememberNexusNavEffects(style: NexusNavAnimationStyle): NavDisplayEffects {
    val systemRadius = rememberNavSystemCornerRadius()
    val roundAllCorners = style == NexusNavAnimationStyle.AOSP ||
        style == NexusNavAnimationStyle.SCALE ||
        style == NexusNavAnimationStyle.CLASSIC
    return remember(systemRadius, roundAllCorners) {
        NavDisplayEffects(
            enableCornerClip = true,
            cornerClipRadius = if (roundAllCorners && systemRadius <= 0.dp) 32.dp else systemRadius,
            cornerClipMode = if (roundAllCorners) NavCornerClipMode.All else NavCornerClipMode.Leading,
            dimAmount = 0.5f,
            blockInputDuringTransition = true,
        )
    }
}

/** 侧滑返回方向：LTR 为左到右，RTL 反之。 */
@Composable
fun rememberSwipeBackDirection(enabled: Boolean): NavSwipeDirection {
    if (!enabled) return NavSwipeDirection.None
    return when (LocalLayoutDirection.current) {
        LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
        LayoutDirection.Ltr -> NavSwipeDirection.LeftToRight
    }
}
