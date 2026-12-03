package com.haoze.nexus.ui.screen.settings

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Brightness4
import androidx.compose.material.icons.twotone.DarkMode
import androidx.compose.material.icons.twotone.Image
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.compose.ThemeColorStyle as LegacyThemeColorStyle
import com.haoze.nexus.ui.compose.getThemeColorStyle
import com.haoze.nexus.ui.compose.setThemeColorStyle
import com.haoze.nexus.ui.compose.setThemeModeIndex
import com.haoze.nexus.ui.compose.getThemeModeIndex
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget
import com.haoze.nexus.ui.design.settings.SettingsDropdownWidget
import com.haoze.nexus.ui.design.settings.SettingsJumpPageWidget
import com.haoze.nexus.ui.design.settings.SettingsSwitchWidget
import com.haoze.nexus.ui.design.theme.NexusBottomBarStyle
import com.haoze.nexus.ui.design.theme.NexusThemeHolder
import com.haoze.nexus.ui.design.theme.ThemeColorStyle
import com.haoze.nexus.ui.navigation.NexusRoute
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppearanceSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var modeIndex by remember { mutableStateOf(getThemeModeIndex(context)) }

    NexusPageScaffold(
        title = stringResource(R.string.settings_section_appearance_title),
        onBack = onBack,
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                SegmentedColumn(title = stringResource(R.string.settings_group_theme)) {
                    item {
                        SettingsChooseWidget(
                            icon = Icons.TwoTone.DarkMode,
                            title = stringResource(R.string.settings_theme_mode),
                            items = listOf(
                                stringResource(R.string.settings_theme_system),
                                stringResource(R.string.settings_theme_light),
                                stringResource(R.string.settings_theme_dark)
                            ),
                            selectedIndex = modeIndex,
                            onSelectedIndexChange = { index ->
                                modeIndex = index
                                setThemeModeIndex(context, index)
                            }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Palette,
                            title = stringResource(R.string.settings_group_theme_color),
                            description = stringResource(R.string.settings_theme_color_system_summary),
                            onClick = { onNavigate(NexusRoute.Theme) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Tune,
                            title = stringResource(R.string.bottom_bar_customization),
                            description = stringResource(R.string.bottom_bar_customization_subtitle),
                            onClick = { onNavigate(NexusRoute.BottomBar) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemeSettingsPage(
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = NexusThemeHolder.config
    val repository = NexusThemeHolder.repository
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var colorStyle by remember {
        mutableStateOf(
            ThemeColorStyle.fromStorageValue(getThemeColorStyle(context).storageValue)
        )
    }
    var dynamicColor by remember { mutableStateOf(config.useDynamicColor) }
    var highContrast by remember { mutableStateOf(config.isHighContrastMode) }
    var backgroundDim by remember { mutableFloatStateOf(config.backgroundDim) }
    var bottomBarStyle by remember { mutableStateOf(config.bottomBarStyle) }
    var paletteStyle by remember { mutableStateOf(config.dynamicPaletteStyle) }
    var colorSpec by remember { mutableStateOf(config.dynamicColorSpec) }
    var useBackgroundSeed by remember { mutableStateOf(config.isUseBackgroundSeedColor) }
    var cardAlpha by remember { mutableFloatStateOf(NexusThemeHolder.cardConfig.cardAlpha) }

    val pickBackground = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            repository?.applyCustomBackground(config, NexusThemeHolder.cardConfig, uri)
        }
    }

    NexusPageScaffold(
        title = stringResource(R.string.settings_group_theme_color),
        onBack = onBack,
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                SegmentedColumn(title = stringResource(R.string.settings_group_theme_color)) {
                    item {
                        SettingsChooseWidget(
                            icon = Icons.TwoTone.Palette,
                            title = stringResource(R.string.settings_theme_color),
                            items = ThemeColorStyle.entries.map { stringResource(it.titleRes) },
                            selectedIndex = ThemeColorStyle.entries.indexOf(colorStyle),
                            enabled = !dynamicColor,
                            onSelectedIndexChange = { index ->
                                colorStyle = ThemeColorStyle.entries[index]
                                setThemeColorStyle(
                                    context,
                                    LegacyThemeColorStyle.fromStorageValue(colorStyle.storageValue)
                                )
                            }
                        )
                    }
                    item {
                        SettingsSwitchWidget(
                            icon = Icons.TwoTone.Palette,
                            title = stringResource(R.string.settings_theme_dynamic_color),
                            description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                stringResource(R.string.settings_theme_dynamic_color_desc)
                            } else {
                                stringResource(R.string.settings_theme_dynamic_color_unsupported)
                            },
                            enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                            checked = dynamicColor,
                            onCheckedChange = {
                                dynamicColor = it
                                repository?.applyDynamicColor(config, it)
                            }
                        )
                    }
                    item {
                        SettingsDropdownWidget(
                            icon = Icons.TwoTone.Palette,
                            title = stringResource(R.string.settings_theme_palette_style),
                            description = stringResource(R.string.settings_theme_palette_style_desc),
                            choice = PaletteStyle.entries.indexOf(paletteStyle),
                            data = PaletteStyle.entries.map { paletteStyleLabel(it) },
                            onChoiceChange = { index ->
                                paletteStyle = PaletteStyle.entries[index]
                                repository?.applyPaletteStyle(config, paletteStyle)
                            }
                        )
                    }
                    item {
                        SettingsDropdownWidget(
                            icon = Icons.TwoTone.Tune,
                            title = stringResource(R.string.settings_theme_color_spec),
                            description = stringResource(R.string.settings_theme_color_spec_desc),
                            choice = ColorSpec.SpecVersion.entries.indexOf(colorSpec),
                            data = ColorSpec.SpecVersion.entries.map { colorSpecLabel(it) },
                            onChoiceChange = { index ->
                                colorSpec = ColorSpec.SpecVersion.entries[index]
                                repository?.applyColorSpec(config, colorSpec)
                            }
                        )
                    }
                    item {
                        SettingsSwitchWidget(
                            icon = Icons.TwoTone.Image,
                            title = stringResource(R.string.settings_theme_use_background_seed),
                            description = stringResource(R.string.settings_theme_use_background_seed_desc),
                            enabled = dynamicColor && config.customBackgroundUri != null,
                            checked = useBackgroundSeed,
                            onCheckedChange = {
                                useBackgroundSeed = it
                                repository?.applyUseBackgroundSeed(config, it)
                            }
                        )
                    }
                    item {
                        SettingsSwitchWidget(
                            icon = Icons.TwoTone.DarkMode,
                            title = stringResource(R.string.settings_theme_high_contrast),
                            description = stringResource(R.string.settings_theme_high_contrast_desc),
                            checked = highContrast,
                            onCheckedChange = {
                                highContrast = it
                                repository?.applyHighContrast(config, it)
                            }
                        )
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.settings_background_group)) {
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Image,
                            title = stringResource(R.string.settings_background_choose),
                            onClick = { pickBackground.launch(arrayOf("image/*")) }
                        )
                    }
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Image,
                            title = stringResource(R.string.settings_background_clear),
                            enabled = config.customBackgroundUri != null,
                            onClick = {
                                repository?.applyCustomBackground(config, NexusThemeHolder.cardConfig, null)
                            }
                        )
                    }
                    item {
                        SettingsChooseWidget(
                            icon = Icons.TwoTone.Brightness4,
                            title = stringResource(R.string.settings_background_dim),
                            range = 0..10,
                            selectedIndex = (backgroundDim * 10).toInt().coerceIn(0, 10),
                            onSelectedIndexChange = { index ->
                                backgroundDim = index / 10f
                                repository?.applyBackgroundDim(config, backgroundDim)
                            }
                        )
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.settings_group_effects)) {
                    item {
                        SettingsChooseWidget(
                            icon = Icons.TwoTone.Tune,
                            title = stringResource(R.string.settings_card_alpha),
                            description = stringResource(R.string.settings_card_alpha_desc),
                            items = (3..10).map { stringResource(R.string.settings_card_alpha_value, it * 10) },
                            selectedIndex = ((cardAlpha * 10).roundToInt() - 3).coerceIn(0, 7),
                            onSelectedIndexChange = { index ->
                                cardAlpha = (index + 3) / 10f
                                repository?.applyCardAlpha(NexusThemeHolder.cardConfig, cardAlpha)
                            }
                        )
                    }
                    item {
                        SettingsChooseWidget(
                            icon = Icons.TwoTone.Tune,
                            title = stringResource(R.string.settings_bottom_bar_style),
                            items = listOf(
                                stringResource(R.string.settings_bottom_bar_style_standard),
                                stringResource(R.string.settings_bottom_bar_style_floating)
                            ),
                            selectedIndex = bottomBarStyle.ordinal,
                            onSelectedIndexChange = { index ->
                                bottomBarStyle = NexusBottomBarStyle.fromOrdinal(index)
                                repository?.applyBottomBarStyle(config, bottomBarStyle)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun paletteStyleLabel(style: PaletteStyle): String = stringResource(
    when (style) {
        PaletteStyle.TonalSpot -> R.string.settings_palette_tonal_spot
        PaletteStyle.Neutral -> R.string.settings_palette_neutral
        PaletteStyle.Vibrant -> R.string.settings_palette_vibrant
        PaletteStyle.Expressive -> R.string.settings_palette_expressive
        PaletteStyle.Rainbow -> R.string.settings_palette_rainbow
        PaletteStyle.FruitSalad -> R.string.settings_palette_fruit_salad
        PaletteStyle.Monochrome -> R.string.settings_palette_monochrome
        PaletteStyle.Fidelity -> R.string.settings_palette_fidelity
        PaletteStyle.Content -> R.string.settings_palette_content
    }
)

@Composable
private fun colorSpecLabel(spec: ColorSpec.SpecVersion): String = stringResource(
    when (spec) {
        ColorSpec.SpecVersion.SPEC_2021 -> R.string.settings_color_spec_2021
        ColorSpec.SpecVersion.SPEC_2025 -> R.string.settings_color_spec_2025
    }
)
