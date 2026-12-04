package com.haoze.nexus.ui.design.theme

import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import com.haoze.nexus.ui.design.motion.NexusNavAnimationStyle
import com.haoze.nexus.ui.design.motion.PredictiveBackExitDirection
import com.haoze.nexus.ui.design.motion.predictiveBackExitDirectionFromStorage
import com.haoze.nexus.ui.design.motion.storageValue
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec

/**
 * 主题配置读写。
 *
 * 兼容策略：旧键 `theme_mode_index` / `theme_color_style` 继续作为权威来源读出并写回；
 * 新键仅在用户调整对应设置时写入，载入时不会删除或改写旧键。
 */
class ThemeRepository(private val prefs: ThemePrefs) {

    fun loadInto(config: ThemeConfig, cardConfig: CardConfig) {
        config.forceDarkMode = forceDarkModeForModeIndex(
            prefs.getInt(KEY_THEME_MODE_INDEX, MODE_SYSTEM)
        )

        val style = ThemeColorStyle.fromStorageValue(
            prefs.getString(KEY_THEME_COLOR_STYLE, null)
        )
        val styleSeed = style.lightPrimary.toArgb()
        config.seedColor = if (prefs.contains(KEY_SEED_COLOR)) {
            prefs.getInt(KEY_SEED_COLOR, styleSeed)
        } else {
            styleSeed
        }
        config.useDynamicColor = prefs.getBoolean(
            KEY_USE_DYNAMIC_COLOR,
            style == ThemeColorStyle.SYSTEM
        )
        config.dynamicPaletteStyle = runCatching {
            PaletteStyle.valueOf(prefs.getString(KEY_PALETTE_STYLE, null) ?: PaletteStyle.TonalSpot.name)
        }.getOrDefault(PaletteStyle.TonalSpot)
        config.dynamicColorSpec = runCatching {
            ColorSpec.SpecVersion.valueOf(
                prefs.getString(KEY_COLOR_SPEC, null) ?: ColorSpec.SpecVersion.SPEC_2021.name
            )
        }.getOrDefault(ColorSpec.SpecVersion.SPEC_2021)

        config.customBackgroundUri = prefs.getString(KEY_CUSTOM_BACKGROUND_URI, null)?.let(Uri::parse)
        config.backgroundDim = prefs.getFloat(KEY_BACKGROUND_DIM, 0f)
        config.isUseBackgroundSeedColor = prefs.getBoolean(KEY_USE_BACKGROUND_SEED, false)
        config.isHighContrastMode = prefs.getBoolean(KEY_HIGH_CONTRAST, false)
        config.useBuiltinMonoFont = prefs.getBoolean(KEY_BUILTIN_MONO, false)
        config.bottomBarStyle = NexusBottomBarStyle.fromOrdinal(
            prefs.getInt(KEY_BOTTOM_BAR_STYLE, NexusBottomBarStyle.FLOATING.ordinal)
        )
        config.navAnimationStyle = NexusNavAnimationStyle.fromStorageValue(
            prefs.getString(KEY_NAV_ANIMATION, null)
        )
        config.navExitDirection = predictiveBackExitDirectionFromStorage(
            prefs.getString(KEY_NAV_EXIT_DIRECTION, null)
        )
        config.navSwipeDismiss = prefs.getBoolean(KEY_NAV_SWIPE_DISMISS, true)

        cardConfig.cardAlpha = prefs.getFloat(KEY_CARD_ALPHA, 1f)
        cardConfig.isCustomBackgroundEnabled = prefs.getBoolean(KEY_CARD_CUSTOM_BACKGROUND, false)
        cardConfig.isShadowEnabled = prefs.getBoolean(KEY_CARD_SHADOW, true)
    }

    fun applyThemeMode(config: ThemeConfig, index: Int) {
        prefs.putInt(KEY_THEME_MODE_INDEX, index)
        config.forceDarkMode = forceDarkModeForModeIndex(index)
    }

    fun applyColorStyle(config: ThemeConfig, style: ThemeColorStyle) {
        prefs.putString(KEY_THEME_COLOR_STYLE, style.storageValue)
        // 选择预设色时清除自定义种子，避免下次启动被覆盖
        prefs.remove(KEY_SEED_COLOR)
        config.seedColor = style.lightPrimary.toArgb()
        config.useDynamicColor = style == ThemeColorStyle.SYSTEM
    }

    fun applySeedColor(config: ThemeConfig, argb: Int) {
        prefs.putInt(KEY_SEED_COLOR, argb)
        config.seedColor = argb
    }

    fun applyDynamicColor(config: ThemeConfig, enabled: Boolean) {
        prefs.putBoolean(KEY_USE_DYNAMIC_COLOR, enabled)
        config.useDynamicColor = enabled
    }

    fun applyPaletteStyle(config: ThemeConfig, style: PaletteStyle) {
        prefs.putString(KEY_PALETTE_STYLE, style.name)
        config.dynamicPaletteStyle = style
    }

    fun applyColorSpec(config: ThemeConfig, spec: ColorSpec.SpecVersion) {
        prefs.putString(KEY_COLOR_SPEC, spec.name)
        config.dynamicColorSpec = spec
    }

    fun applyHighContrast(config: ThemeConfig, enabled: Boolean) {
        prefs.putBoolean(KEY_HIGH_CONTRAST, enabled)
        config.isHighContrastMode = enabled
    }

    fun applyBuiltinMonoFont(config: ThemeConfig, enabled: Boolean) {
        prefs.putBoolean(KEY_BUILTIN_MONO, enabled)
        config.useBuiltinMonoFont = enabled
    }

    fun applyCustomBackground(config: ThemeConfig, cardConfig: CardConfig, uri: Uri?) {
        prefs.putString(KEY_CUSTOM_BACKGROUND_URI, uri?.toString())
        config.customBackgroundUri = uri
        cardConfig.isCustomBackgroundEnabled = uri != null
        prefs.putBoolean(KEY_CARD_CUSTOM_BACKGROUND, uri != null)
    }

    fun applyBackgroundDim(config: ThemeConfig, dim: Float) {
        prefs.putFloat(KEY_BACKGROUND_DIM, dim)
        config.backgroundDim = dim
    }

    fun applyUseBackgroundSeed(config: ThemeConfig, enabled: Boolean) {
        prefs.putBoolean(KEY_USE_BACKGROUND_SEED, enabled)
        config.isUseBackgroundSeedColor = enabled
    }

    fun applyBottomBarStyle(config: ThemeConfig, style: NexusBottomBarStyle) {
        prefs.putInt(KEY_BOTTOM_BAR_STYLE, style.ordinal)
        config.bottomBarStyle = style
    }

    fun applyNavAnimationStyle(config: ThemeConfig, style: NexusNavAnimationStyle) {
        prefs.putString(KEY_NAV_ANIMATION, style.storageValue)
        config.navAnimationStyle = style
    }

    fun applyNavExitDirection(config: ThemeConfig, direction: PredictiveBackExitDirection) {
        prefs.putString(KEY_NAV_EXIT_DIRECTION, direction.storageValue())
        config.navExitDirection = direction
    }

    fun applyNavSwipeDismiss(config: ThemeConfig, enabled: Boolean) {
        prefs.putBoolean(KEY_NAV_SWIPE_DISMISS, enabled)
        config.navSwipeDismiss = enabled
    }

    fun applyCardAlpha(cardConfig: CardConfig, alpha: Float) {
        prefs.putFloat(KEY_CARD_ALPHA, alpha)
        cardConfig.cardAlpha = alpha
    }

    companion object {
        const val KEY_THEME_MODE_INDEX = "theme_mode_index"
        const val KEY_THEME_COLOR_STYLE = "theme_color_style"
        const val KEY_SEED_COLOR = "theme_seed_color_argb"
        const val KEY_USE_DYNAMIC_COLOR = "theme_use_dynamic_color"
        const val KEY_PALETTE_STYLE = "theme_palette_style"
        const val KEY_COLOR_SPEC = "theme_dynamic_color_spec"
        const val KEY_CUSTOM_BACKGROUND_URI = "theme_custom_background_uri"
        const val KEY_BACKGROUND_DIM = "theme_background_dim"
        const val KEY_USE_BACKGROUND_SEED = "theme_use_background_seed"
        const val KEY_HIGH_CONTRAST = "theme_high_contrast"
        const val KEY_BUILTIN_MONO = "theme_use_builtin_mono"
        const val KEY_BOTTOM_BAR_STYLE = "theme_bottom_bar_style"
        const val KEY_NAV_ANIMATION = "nav_transition_animation"
        const val KEY_NAV_EXIT_DIRECTION = "nav_transition_exit_direction"
        const val KEY_NAV_SWIPE_DISMISS = "nav_swipe_dismiss"
        const val KEY_CARD_ALPHA = "card_alpha"
        const val KEY_CARD_CUSTOM_BACKGROUND = "card_custom_background_enabled"
        const val KEY_CARD_SHADOW = "card_shadow_enabled"

        const val MODE_SYSTEM = 0
        const val MODE_LIGHT = 1
        const val MODE_DARK = 2

        internal fun forceDarkModeForModeIndex(index: Int): Boolean? = when (index) {
            MODE_LIGHT -> false
            MODE_DARK -> true
            else -> null
        }
    }
}
