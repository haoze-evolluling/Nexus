package com.haoze.nexus.ui.design.theme

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haoze.nexus.ui.design.motion.NexusNavAnimationStyle
import com.haoze.nexus.ui.design.motion.PredictiveBackExitDirection
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec

@Stable
class ThemeConfig {

    var customBackgroundUri by mutableStateOf<Uri?>(null)
    var backgroundDim by mutableFloatStateOf(0f)

    var forceDarkMode by mutableStateOf<Boolean?>(null)

    var seedColor by mutableIntStateOf(DEFAULT_SEED_COLOR)
    var useDynamicColor by mutableStateOf(true)
    var useBuiltinMonoFont by mutableStateOf(false)
    var dynamicColorSpec by mutableStateOf(ColorSpec.SpecVersion.SPEC_2021)
    var dynamicPaletteStyle by mutableStateOf(PaletteStyle.TonalSpot)

    var isHighContrastMode by mutableStateOf(false)
    var isUseBackgroundSeedColor by mutableStateOf(false)
    var bottomBarStyle by mutableStateOf(NexusBottomBarStyle.FLOATING)

    var navAnimationStyle by mutableStateOf(NexusNavAnimationStyle.SCALE)
    var navExitDirection by mutableStateOf(PredictiveBackExitDirection.FOLLOW_GESTURE)
    var navSwipeDismiss by mutableStateOf(true)

    var backgroundImageLoaded by mutableStateOf(false)
    var isThemeChanging by mutableStateOf(false)

    companion object {
        const val DEFAULT_SEED_COLOR: Int = 0xFF6750A4.toInt()
    }
}

enum class NexusBottomBarStyle {
    MATERIAL3_EXPRESSIVE,
    FLOATING;

    companion object {
        fun fromOrdinal(ordinal: Int): NexusBottomBarStyle =
            entries.getOrElse(ordinal) { FLOATING }
    }
}

@Stable
class CardConfig {
    var cardAlpha by mutableFloatStateOf(1f)
    var isCustomBackgroundEnabled by mutableStateOf(false)
    var isShadowEnabled by mutableStateOf(true)
}
