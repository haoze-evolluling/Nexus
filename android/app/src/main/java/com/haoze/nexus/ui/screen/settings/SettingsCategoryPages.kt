package com.haoze.nexus.ui.screen.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Animation
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.Favorite
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Image
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.SportsEsports
import androidx.compose.material.icons.twotone.Storage
import androidx.compose.material.icons.twotone.TouchApp
import androidx.compose.material.icons.twotone.Translate
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material.icons.twotone.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsJumpPageWidget
import com.haoze.nexus.ui.navigation.NexusRoute

/**
 * 五个一级分类页：只列出二级子分类入口，具体设置项放在各自子页面。
 */

@Composable
fun AppearanceSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    SettingsSubScaffold(
        title = stringResource(R.string.settings_category_appearance),
        onBack = onBack,
        bottomPadding = bottomPadding,
        modifier = modifier
    ) {
        item {
            SegmentedColumn {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Palette,
                        title = stringResource(R.string.settings_sub_theme_title),
                        description = stringResource(R.string.settings_sub_theme_summary),
                        onClick = { onNavigate(NexusRoute.Theme) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Image,
                        title = stringResource(R.string.settings_sub_background_title),
                        description = stringResource(R.string.settings_sub_background_summary),
                        onClick = { onNavigate(NexusRoute.AppearanceBackground) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Animation,
                        title = stringResource(R.string.settings_sub_motion_title),
                        description = stringResource(R.string.settings_sub_motion_summary),
                        onClick = { onNavigate(NexusRoute.AppearanceMotion) }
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

@Composable
fun InputFeedbackSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    SettingsSubScaffold(
        title = stringResource(R.string.settings_category_input_feedback),
        onBack = onBack,
        bottomPadding = bottomPadding,
        modifier = modifier
    ) {
        item {
            SegmentedColumn {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Keyboard,
                        title = stringResource(R.string.settings_sub_keyboard_title),
                        description = stringResource(R.string.settings_sub_keyboard_summary),
                        onClick = { onNavigate(NexusRoute.InputKeyboard) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.TouchApp,
                        title = stringResource(R.string.settings_sub_pointer_title),
                        description = stringResource(R.string.settings_sub_pointer_summary),
                        onClick = { onNavigate(NexusRoute.InputPointer) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.SportsEsports,
                        title = stringResource(R.string.settings_sub_gamepad_title),
                        description = stringResource(R.string.settings_sub_gamepad_summary),
                        onClick = { onNavigate(NexusRoute.InputGamepad) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Vibration,
                        title = stringResource(R.string.settings_sub_feedback_title),
                        description = stringResource(R.string.settings_sub_feedback_summary),
                        onClick = { onNavigate(NexusRoute.Feedback) }
                    )
                }
            }
        }
    }
}

@Composable
fun ConnectionAudioSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    SettingsSubScaffold(
        title = stringResource(R.string.settings_category_connection_audio),
        onBack = onBack,
        bottomPadding = bottomPadding,
        modifier = modifier
    ) {
        item {
            SegmentedColumn {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Bluetooth,
                        title = stringResource(R.string.settings_sub_connection_title),
                        description = stringResource(R.string.settings_sub_connection_summary),
                        onClick = { onNavigate(NexusRoute.Connection) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.settings_sub_audio_title),
                        description = stringResource(R.string.settings_sub_audio_summary),
                        onClick = { onNavigate(NexusRoute.Audio) }
                    )
                }
            }
        }
    }
}

@Composable
fun GeneralSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    SettingsSubScaffold(
        title = stringResource(R.string.settings_category_general),
        onBack = onBack,
        bottomPadding = bottomPadding,
        modifier = modifier
    ) {
        item {
            SegmentedColumn {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Translate,
                        title = stringResource(R.string.language_settings),
                        description = stringResource(R.string.language_settings_summary),
                        onClick = { onNavigate(NexusRoute.Language) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Storage,
                        title = stringResource(R.string.settings_section_data),
                        description = stringResource(R.string.settings_summary_data),
                        onClick = { onNavigate(NexusRoute.DataManagement) }
                    )
                }
            }
        }
    }
}

@Composable
fun AboutSettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    SettingsSubScaffold(
        title = stringResource(R.string.settings_category_about),
        onBack = onBack,
        bottomPadding = bottomPadding,
        modifier = modifier
    ) {
        item {
            SegmentedColumn {
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.settings_sub_app_info_title),
                        description = stringResource(R.string.settings_sub_app_info_summary),
                        onClick = { onNavigate(NexusRoute.AboutInfo) }
                    )
                }
                item {
                    SettingsJumpPageWidget(
                        icon = Icons.TwoTone.Favorite,
                        title = stringResource(R.string.settings_sub_support_title),
                        description = stringResource(R.string.settings_sub_support_summary),
                        onClick = { onNavigate(NexusRoute.AboutSupport) }
                    )
                }
            }
        }
    }
}
