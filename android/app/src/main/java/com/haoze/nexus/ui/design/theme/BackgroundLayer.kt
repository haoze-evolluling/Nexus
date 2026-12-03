package com.haoze.nexus.ui.design.theme

import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用背景层：默认 surfaceContainer，存在自定义背景时绘制裁切图片并叠加暗化。
 * 同时从背景图提取种子色供动态取色使用。
 *
 * 导航页面各自绘制一份该背景以实现图层不透明；这些副本传
 * [extractSeed] = false，避免重复取色。
 */
@Composable
fun BackgroundLayer(
    config: ThemeConfig,
    renderState: BackgroundRenderState,
    extractSeed: Boolean = true
) {
    val context = LocalContext.current
    val uri = config.customBackgroundUri

    if (extractSeed) {
        LaunchedEffect(uri) {
            renderState.imageLoaded = false
            renderState.seedColor = 0
            if (uri == null) return@LaunchedEffect

            val request = ImageRequest.Builder(context)
                .data(uri)
                .size(64, 64)
                .allowHardware(false)
                .build()
            val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
            val bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                ?: return@LaunchedEffect

            val seed = withContext(Dispatchers.Default) {
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val quantized = QuantizerCelebi.quantize(pixels, 96)
                Score.score(quantized).firstOrNull() ?: 0
            }
            renderState.seedColor = seed
            renderState.imageLoaded = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(-2f)
            .background(MaterialTheme.colorScheme.surfaceContainer)
    )

    if (uri != null) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(uri)
                .crossfade(true)
                .allowHardware(false)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(-1f)
        )
        if (config.backgroundDim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(-1f)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainer.copy(
                            alpha = config.backgroundDim.coerceIn(0f, 1f)
                        )
                    )
            )
        }
    }
}

/** 无背景图时的纯色兜底，供预览或首帧使用。 */
val DefaultBackgroundColor: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainer
