package com.haoze.nexus.ui.design.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.materialkolor.dynamicColorScheme

/**
 * 由 material-kolor 根据种子色生成完整 ColorScheme。
 *
 * - API 31+ 且开启动态取色：使用系统强调色。
 * - 开启「从背景取色」且有背景种子：使用背景种子。
 * - 其余情况：使用用户选择的种子色（API 28~30 亦走此分支）。
 */
@Composable
fun rememberNexusColorScheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    config: ThemeConfig,
    backgroundSeed: Int = 0
): ColorScheme {
    val seed: Color = when {
        dynamicColor && config.isUseBackgroundSeedColor && backgroundSeed != 0 ->
            Color(backgroundSeed)

        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            colorResource(id = android.R.color.system_accent1_500)

        else -> Color(config.seedColor)
    }

    return remember(seed, darkTheme, config.dynamicPaletteStyle, config.dynamicColorSpec) {
        dynamicColorScheme(
            seedColor = seed,
            isDark = darkTheme,
            style = config.dynamicPaletteStyle,
            specVersion = config.dynamicColorSpec
        )
    }
}
