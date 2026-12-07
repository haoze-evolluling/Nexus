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

val LocalBlurState = compositionLocalOf<LayerBackdrop?> { null }

@Composable
fun Modifier.blurSource(): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    return LocalBlurState.current?.let { this.then(Modifier.layerBackdrop(it)) } ?: this
}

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
