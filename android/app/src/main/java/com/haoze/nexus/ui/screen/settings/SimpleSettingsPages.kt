package com.haoze.nexus.ui.screen.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.SportsEsports
import androidx.compose.material.icons.twotone.TouchApp
import androidx.compose.material.icons.twotone.Translate
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.haoze.nexus.bluetooth.GAMEPAD_OUTPUT_MODE_PREFERENCE
import com.haoze.nexus.bluetooth.GamepadOutputMode
import com.haoze.nexus.bluetooth.HidProfile
import com.haoze.nexus.ui.AppLanguageManager
import com.haoze.nexus.ui.AppLanguageMode
import com.haoze.nexus.ui.data.readStringPref
import com.haoze.nexus.ui.data.rememberBooleanPref
import com.haoze.nexus.ui.data.rememberIntPref
import com.haoze.nexus.ui.data.writeBooleanPref
import com.haoze.nexus.ui.data.writeIntPref
import com.haoze.nexus.ui.data.writeStringPref
import com.haoze.nexus.ui.keyboard.KEYBOARD_CHARACTER_LAYOUT_PREFERENCE
import com.haoze.nexus.ui.keyboard.KeyboardCharacterLayout
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.component.rememberConfirmDialog
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget
import com.haoze.nexus.ui.design.settings.SettingsSwitchWidget

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSubScaffold(
    title: String,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    NexusPageScaffold(
        title = title,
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
            content()
        }
    }
}

@Composable
fun InputSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    val sensitivity = rememberIntPref("touchpad_sensitivity", 5)
    val cursorSpeed = rememberIntPref("cursor_speed", 5)
    val naturalScroll = rememberBooleanPref("scroll_direction_natural", false)
    var characterLayout by remember {
        mutableStateOf(
            KeyboardCharacterLayout.fromPreference(
                readStringPref(context, KEYBOARD_CHARACTER_LAYOUT_PREFERENCE, null)
            )
        )
    }
    var gamepadOutputMode by remember {
        mutableStateOf(
            GamepadOutputMode.fromPreference(
                readStringPref(context, GAMEPAD_OUTPUT_MODE_PREFERENCE, null)
            )
        )
    }

    SettingsSubScaffold(
        title = stringResource(R.string.settings_section_input),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_character_layout)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.Keyboard,
                        title = stringResource(R.string.settings_character_layout),
                        description = stringResource(
                            R.string.settings_character_layout_subtitle,
                            characterLayout.hostLayoutName
                        ),
                        items = KeyboardCharacterLayout.entries.map { it.displayName },
                        selectedIndex = KeyboardCharacterLayout.entries.indexOf(characterLayout),
                        onSelectedIndexChange = { index ->
                            val selected = KeyboardCharacterLayout.entries[index]
                            characterLayout = selected
                            writeStringPref(
                                context,
                                KEYBOARD_CHARACTER_LAYOUT_PREFERENCE,
                                selected.preferenceValue
                            )
                        }
                    )
                }
            }
        }
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_gamepad_output)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.SportsEsports,
                        title = stringResource(R.string.settings_gamepad_output_mode),
                        description = stringResource(R.string.settings_gamepad_output_mode_subtitle),
                        items = listOf(
                            stringResource(R.string.settings_gamepad_output_native),
                            stringResource(R.string.settings_gamepad_output_android),
                            stringResource(R.string.settings_gamepad_output_web)
                        ),
                        itemDescriptions = listOf(
                            stringResource(R.string.settings_gamepad_output_native_desc),
                            stringResource(R.string.settings_gamepad_output_android_desc),
                            stringResource(R.string.settings_gamepad_output_web_desc)
                        ),
                        selectedIndex = GamepadOutputMode.entries.indexOf(gamepadOutputMode),
                        onSelectedIndexChange = { index ->
                            val selected = GamepadOutputMode.entries[index]
                            gamepadOutputMode = selected
                            writeStringPref(
                                context,
                                GAMEPAD_OUTPUT_MODE_PREFERENCE,
                                selected.preferenceValue
                            )
                        }
                    )
                }
            }
        }
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_pointer_scroll)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.TouchApp,
                        title = stringResource(R.string.settings_touchpad_sensitivity),
                        description = stringResource(R.string.settings_touchpad_sensitivity_subtitle),
                        range = 1..10,
                        selectedIndex = (sensitivity.value - 1).coerceIn(0, 9),
                        onSelectedIndexChange = {
                            sensitivity.value = it + 1
                            writeIntPref(context, "touchpad_sensitivity", it + 1)
                        }
                    )
                }
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.TouchApp,
                        title = stringResource(R.string.settings_cursor_speed),
                        description = stringResource(R.string.settings_cursor_speed_subtitle),
                        range = 1..10,
                        selectedIndex = (cursorSpeed.value - 1).coerceIn(0, 9),
                        onSelectedIndexChange = {
                            cursorSpeed.value = it + 1
                            writeIntPref(context, "cursor_speed", it + 1)
                        }
                    )
                }
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.TouchApp,
                        title = stringResource(R.string.settings_scroll_direction_natural),
                        checked = naturalScroll.value,
                        onCheckedChange = {
                            naturalScroll.value = it
                            writeBooleanPref(context, "scroll_direction_natural", it)
                        }
                    )
                }
            }
        }
    }
}


@Composable
fun ConnectionSettingsPage(
    inputProfile: HidProfile,
    onInputProfileChanged: (HidProfile) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val autoConnect = rememberBooleanPref("auto_connect_on_launch", true)
    val autoReconnect = rememberBooleanPref("auto_reconnect_on_disconnect", true)
    val keepScreenOn = rememberBooleanPref("keep_screen_on", true)
    val notifications = rememberBooleanPref("connection_notifications", true)
    var pendingProfile by remember { mutableStateOf<HidProfile?>(null) }
    val switchConfirm = rememberConfirmDialog(onConfirm = {
        pendingProfile?.let(onInputProfileChanged)
        pendingProfile = null
    })
    val repairGuide = rememberConfirmDialog(onConfirm = {})

    SettingsSubScaffold(
        title = stringResource(R.string.settings_section_connection),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_device_type)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.Bluetooth,
                        title = stringResource(R.string.settings_group_device_type),
                        items = listOf(
                            stringResource(R.string.settings_device_type_keyboard_mouse),
                            stringResource(R.string.settings_device_type_gamepad)
                        ),
                        selectedIndex = if (inputProfile == HidProfile.GAMEPAD) 1 else 0,
                        onSelectedIndexChange = { index ->
                            val target =
                                if (index == 1) HidProfile.GAMEPAD else HidProfile.KEYBOARD_MOUSE
                            if (target != inputProfile) {
                                pendingProfile = target
                                switchConfirm.showConfirm(
                                    title = context.getString(
                                        R.string.settings_device_type_switch_title
                                    ),
                                    content = context.getString(
                                        R.string.settings_device_type_switch_confirm
                                    ),
                                    confirm = context.getString(R.string.dialog_confirm)
                                )
                            }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.settings_device_type_switch_note_title),
                        description = stringResource(R.string.settings_device_type_switch_note),
                        onClick = {}
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Refresh,
                        title = stringResource(R.string.settings_device_type_repair_guide),
                        description = stringResource(R.string.settings_device_type_repair_guide_desc),
                        onClick = {
                            repairGuide.showConfirm(
                                title = context.getString(R.string.settings_device_type_repair_guide),
                                content = context.getString(
                                    R.string.settings_device_type_repair_guide_content
                                ),
                                confirm = context.getString(R.string.dialog_confirm)
                            )
                        }
                    )
                }
            }
        }
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_connection_behavior)) {
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.Bluetooth,
                        title = stringResource(R.string.settings_auto_connect_launch),
                        description = stringResource(R.string.settings_auto_connect_launch_subtitle),
                        checked = autoConnect.value,
                        onCheckedChange = {
                            autoConnect.value = it
                            writeBooleanPref(context, "auto_connect_on_launch", it)
                        }
                    )
                }
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.Refresh,
                        title = stringResource(R.string.settings_auto_reconnect),
                        description = stringResource(R.string.settings_auto_reconnect_subtitle),
                        checked = autoReconnect.value,
                        onCheckedChange = {
                            autoReconnect.value = it
                            writeBooleanPref(context, "auto_reconnect_on_disconnect", it)
                        }
                    )
                }
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.Settings,
                        title = stringResource(R.string.settings_keep_screen_on),
                        description = stringResource(R.string.settings_keep_screen_on_subtitle),
                        checked = keepScreenOn.value,
                        onCheckedChange = {
                            keepScreenOn.value = it
                            writeBooleanPref(context, "keep_screen_on", it)
                        }
                    )
                }
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.Info,
                        title = stringResource(R.string.settings_connection_notifications),
                        description = stringResource(R.string.settings_connection_notifications_subtitle),
                        checked = notifications.value,
                        onCheckedChange = {
                            notifications.value = it
                            writeBooleanPref(context, "connection_notifications", it)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    val mode = AppLanguageManager.getMode(context)

    SettingsSubScaffold(
        title = stringResource(R.string.language_settings),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.language_settings)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.Translate,
                        title = stringResource(R.string.language_settings),
                        description = stringResource(R.string.language_settings_summary),
                        items = listOf(
                            stringResource(R.string.language_follow_system),
                            stringResource(R.string.language_chinese),
                            stringResource(R.string.language_english)
                        ),
                        selectedIndex = when (mode) {
                            AppLanguageMode.SYSTEM -> 0
                            AppLanguageMode.CHINESE -> 1
                            AppLanguageMode.ENGLISH -> 2
                        },
                        onSelectedIndexChange = { index ->
                            val selected = when (index) {
                                1 -> AppLanguageMode.CHINESE
                                2 -> AppLanguageMode.ENGLISH
                                else -> AppLanguageMode.SYSTEM
                            }
                            AppLanguageManager.setMode(context, selected)
                            (context as? android.app.Activity)?.recreate()
                        }
                    )
                }
            }
        }
    }
}

