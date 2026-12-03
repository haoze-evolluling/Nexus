package com.haoze.nexus.ui.design.theme

import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeRepositoryTest {

    private class FakeThemePrefs : ThemePrefs {
        val values = mutableMapOf<String, Any>()

        override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
            values[key] as? Boolean ?: defaultValue

        override fun getInt(key: String, defaultValue: Int): Int =
            values[key] as? Int ?: defaultValue

        override fun getFloat(key: String, defaultValue: Float): Float =
            values[key] as? Float ?: defaultValue

        override fun getString(key: String, defaultValue: String?): String? =
            values[key] as? String ?: defaultValue

        override fun contains(key: String): Boolean = values.containsKey(key)

        override fun putBoolean(key: String, value: Boolean) {
            values[key] = value
        }

        override fun putInt(key: String, value: Int) {
            values[key] = value
        }

        override fun putFloat(key: String, value: Float) {
            values[key] = value
        }

        override fun putString(key: String, value: String?) {
            if (value == null) values.remove(key) else values[key] = value
        }

        override fun remove(key: String) {
            values.remove(key)
        }
    }

    private fun load(prefs: FakeThemePrefs): Pair<ThemeConfig, CardConfig> {
        val config = ThemeConfig()
        val cardConfig = CardConfig()
        ThemeRepository(prefs).loadInto(config, cardConfig)
        return config to cardConfig
    }

    @Test
    fun legacyModeIndexMapsToForceDarkMode() {
        val prefs = FakeThemePrefs()
        prefs.putInt(ThemeRepository.KEY_THEME_MODE_INDEX, ThemeRepository.MODE_LIGHT)
        assertFalse(load(prefs).first.forceDarkMode!!)

        prefs.putInt(ThemeRepository.KEY_THEME_MODE_INDEX, ThemeRepository.MODE_DARK)
        assertTrue(load(prefs).first.forceDarkMode!!)

        prefs.putInt(ThemeRepository.KEY_THEME_MODE_INDEX, ThemeRepository.MODE_SYSTEM)
        assertNull(load(prefs).first.forceDarkMode)
    }

    @Test
    fun legacyColorStyleMapsToSeedColor() {
        val prefs = FakeThemePrefs()
        prefs.putString(ThemeRepository.KEY_THEME_COLOR_STYLE, ThemeColorStyle.BLUE.storageValue)
        val config = load(prefs).first

        assertEquals(ThemeColorStyle.BLUE.lightPrimary.toArgb(), config.seedColor)
        assertFalse(config.useDynamicColor)
    }

    @Test
    fun legacyRedValueFallsBackToPink() {
        val prefs = FakeThemePrefs()
        prefs.putString(ThemeRepository.KEY_THEME_COLOR_STYLE, "red")

        assertEquals(
            ThemeColorStyle.PINK.lightPrimary.toArgb(),
            load(prefs).first.seedColor
        )
    }

    @Test
    fun newSeedOverridesLegacyStyle() {
        val prefs = FakeThemePrefs()
        prefs.putString(ThemeRepository.KEY_THEME_COLOR_STYLE, ThemeColorStyle.BLUE.storageValue)
        prefs.putInt(ThemeRepository.KEY_SEED_COLOR, 0x11223344)

        assertEquals(0x11223344, load(prefs).first.seedColor)
    }

    @Test
    fun loadingDoesNotRemoveLegacyKeys() {
        val prefs = FakeThemePrefs()
        prefs.putInt(ThemeRepository.KEY_THEME_MODE_INDEX, ThemeRepository.MODE_DARK)
        prefs.putString(ThemeRepository.KEY_THEME_COLOR_STYLE, ThemeColorStyle.GREEN.storageValue)

        load(prefs)

        assertTrue(prefs.contains(ThemeRepository.KEY_THEME_MODE_INDEX))
        assertTrue(prefs.contains(ThemeRepository.KEY_THEME_COLOR_STYLE))
    }

    @Test
    fun dynamicColorDefaultsToSystemStyleOnly() {
        val systemPrefs = FakeThemePrefs()
        systemPrefs.putString(
            ThemeRepository.KEY_THEME_COLOR_STYLE,
            ThemeColorStyle.SYSTEM.storageValue
        )
        assertTrue(load(systemPrefs).first.useDynamicColor)

        val coloredPrefs = FakeThemePrefs()
        coloredPrefs.putString(
            ThemeRepository.KEY_THEME_COLOR_STYLE,
            ThemeColorStyle.AMBER.storageValue
        )
        assertFalse(load(coloredPrefs).first.useDynamicColor)
    }

    @Test
    fun applyingColorStyleClearsCustomSeed() {
        val prefs = FakeThemePrefs()
        prefs.putInt(ThemeRepository.KEY_SEED_COLOR, 0x11223344)
        val config = ThemeConfig().apply { seedColor = 0x11223344 }

        ThemeRepository(prefs).applyColorStyle(config, ThemeColorStyle.ORANGE)

        assertFalse(prefs.contains(ThemeRepository.KEY_SEED_COLOR))
        assertEquals(ThemeColorStyle.ORANGE.lightPrimary.toArgb(), config.seedColor)
    }

    @Test
    fun settingsRoundTripThroughRepository() {
        val prefs = FakeThemePrefs()
        val repository = ThemeRepository(prefs)
        val config = ThemeConfig()
        val cardConfig = CardConfig()

        repository.applyThemeMode(config, ThemeRepository.MODE_DARK)
        repository.applyBackgroundDim(config, 0.4f)
        repository.applyHighContrast(config, true)
        repository.applyUseBackgroundSeed(config, true)
        repository.applyBuiltinMonoFont(config, true)
        repository.applyPaletteStyle(config, PaletteStyle.Vibrant)
        repository.applyColorSpec(config, ColorSpec.SpecVersion.SPEC_2025)
        repository.applyBottomBarStyle(config, NexusBottomBarStyle.MATERIAL3_EXPRESSIVE)
        repository.applyCardAlpha(cardConfig, 0.6f)

        val reloadedConfig = ThemeConfig()
        val reloadedCards = CardConfig()
        repository.loadInto(reloadedConfig, reloadedCards)

        assertEquals(true, reloadedConfig.forceDarkMode)
        assertEquals(0.4f, reloadedConfig.backgroundDim, 0.0001f)
        assertTrue(reloadedConfig.isHighContrastMode)
        assertTrue(reloadedConfig.isUseBackgroundSeedColor)
        assertTrue(reloadedConfig.useBuiltinMonoFont)
        assertEquals(PaletteStyle.Vibrant, reloadedConfig.dynamicPaletteStyle)
        assertEquals(ColorSpec.SpecVersion.SPEC_2025, reloadedConfig.dynamicColorSpec)
        assertEquals(NexusBottomBarStyle.MATERIAL3_EXPRESSIVE, reloadedConfig.bottomBarStyle)
        assertEquals(0.6f, reloadedCards.cardAlpha, 0.0001f)
    }

    @Test
    fun invalidPaletteStyleFallsBackToTonalSpot() {
        val prefs = FakeThemePrefs()
        prefs.putString(ThemeRepository.KEY_PALETTE_STYLE, "NotAStyle")
        prefs.putString(ThemeRepository.KEY_COLOR_SPEC, "NotASpec")

        val config = load(prefs).first

        assertEquals(PaletteStyle.TonalSpot, config.dynamicPaletteStyle)
        assertEquals(ColorSpec.SpecVersion.SPEC_2021, config.dynamicColorSpec)
    }
}
