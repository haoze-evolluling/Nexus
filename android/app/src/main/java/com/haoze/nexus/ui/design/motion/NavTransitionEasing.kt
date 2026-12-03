// 动效算法移植自 BakaSU（GPL-3.0-only）。
package com.haoze.nexus.ui.design.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import kotlin.math.roundToInt

/**
 * BakaSU 导航动效使用的缓动曲线：起步迅速、尾段极缓，
 * 由两段三次贝塞尔在 0.166 处拼接而成。
 */
internal val FastOutExtraSlowIn: Easing = run {
    val knotX = 0.166666f
    val knotY = 0.4f
    val first = CubicBezierEasing(0.05f / knotX, 0f, 0.133333f / knotX, 0.06f / knotY)
    val second = CubicBezierEasing(
        (0.208333f - knotX) / (1f - knotX),
        (0.82f - knotY) / (1f - knotY),
        (0.25f - knotX) / (1f - knotX),
        (1f - knotY) / (1f - knotY),
    )
    Easing { fraction ->
        if (fraction < knotX) {
            knotY * first.transform(fraction / knotX)
        } else {
            knotY + (1f - knotY) * second.transform((fraction - knotX) / (1f - knotX))
        }
    }
}

/** 返回手势的跟手曲线。 */
internal val BackGestureEasing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

internal fun topProgress(depth: Float): Float = (1f + depth).coerceIn(0f, 1f)

internal fun coverProgress(depth: Float): Float = depth.coerceIn(0f, 1f)

/** 把缩放吸附到整像素，避免圆角页面的抗锯齿边缘在移动时闪烁。 */
internal fun snapScaleToPixelExtent(scale: Float, extent: Float): Float =
    if (extent > 0f) (scale * extent).roundToInt() / extent else scale

/** 把位移吸附到整像素边缘，保持缩放轴心处的视觉位置不变。 */
internal fun snapTranslationToPixelEdge(
    translation: Float,
    scale: Float,
    extent: Float,
    pivotFraction: Float = 0.5f,
): Float {
    if (extent <= 0f) return translation
    val scaledEdgeOffset = extent * pivotFraction * (1f - scale)
    return (translation + scaledEdgeOffset).roundToInt() - scaledEdgeOffset
}
