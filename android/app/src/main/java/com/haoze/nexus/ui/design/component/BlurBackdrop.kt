package com.haoze.nexus.ui.design.component

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.haoze.nexus.ui.design.theme.LocalThemeConfig
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 当前页面的背景捕获层，供底部悬浮栏做磨砂/折射采样。
 * 未提供时（低版本系统或未启用）底栏自动退化为非模糊样式。
 */
val LocalBlurState = compositionLocalOf<LayerBackdrop?> { null }

/**
 * 将当前节点绘制内容捕获到 [LocalBlurState] 提供的 backdrop 中。
 */
@Composable
fun Modifier.blurSource(): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    return LocalBlurState.current?.let { this.then(Modifier.layerBackdrop(it)) } ?: this
}

/**
 * 创建 Material3 风格的背景捕获层：先绘制主题底色与暗化，再绘制内容。
 * 参考项目在每页分别创建，这里统一使用主题背景色，页面内容由 blurSource 捕获。
 */
@Composable
fun rememberMaterial3BlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    val backgroundColor = MaterialTheme.colorScheme.surfaceContainer
    val dim = LocalThemeConfig.current.backgroundDim
    return rememberLayerBackdrop {
        drawRect(backgroundColor)
        drawRect(color = backgroundColor.copy(alpha = dim.coerceIn(0f, 1f)))
        drawContent()
    }
}
