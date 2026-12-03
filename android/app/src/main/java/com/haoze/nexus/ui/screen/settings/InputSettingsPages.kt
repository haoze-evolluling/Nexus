package com.haoze.nexus.ui.screen.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.SportsEsports
import androidx.compose.material.icons.twotone.TouchApp
import androidx.compose.material.icons.twotone.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.R
import com.haoze.nexus.bluetooth.GAMEPAD_OUTPUT_MODE_PREFERENCE
import com.haoze.nexus.bluetooth.GamepadOutputMode
import com.haoze.nexus.ui.data.readStringPref
import com.haoze.nexus.ui.data.rememberBooleanPref
import com.haoze.nexus.ui.data.rememberIntPref
import com.haoze.nexus.ui.data.writeBooleanPref
import com.haoze.nexus.ui.data.writeIntPref
import com.haoze.nexus.ui.data.writeStringPref
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget
import com.haoze.nexus.ui.design.settings.SettingsSwitchWidget
import com.haoze.nexus.ui.keyboard.KEYBOARD_CHARACTER_LAYOUT_PREFERENCE
import com.haoze.nexus.ui.keyboard.KeyboardCharacterLayout

/** 键盘：字符布局。 */
@Composable
fun InputKeyboardSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    var characterLayout by remember {
        mutableStateOf(
            KeyboardCharacterLayout.fromPreference(
                readStringPref(context, KEYBOARD_CHARACTER_LAYOUT_PREFERENCE, null)
            )
        )
    }

    SettingsSubScaffold(
        title = stringResource(R.string.settings_sub_keyboard_title),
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
    }
}

/** 指针与滚动：移动灵敏度、光标速度与自然滚动。 */
@Composable
fun InputPointerSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    val sensitivity = rememberIntPref("touchpad_sensitivity", 5)
    val cursorSpeed = rememberIntPref("cursor_speed", 5)
    val naturalScroll = rememberBooleanPref("scroll_direction_natural", false)

    SettingsSubScaffold(
        title = stringResource(R.string.settings_sub_pointer_title),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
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

/** 手柄：输出模式与振动反馈。 */
@Composable
fun InputGamepadSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    val vibration = rememberBooleanPref("gamepad_vibration_enabled", true)
    var gamepadOutputMode by remember {
        mutableStateOf(
            GamepadOutputMode.fromPreference(
                readStringPref(context, GAMEPAD_OUTPUT_MODE_PREFERENCE, null)
            )
        )
    }

    SettingsSubScaffold(
        title = stringResource(R.string.settings_sub_gamepad_title),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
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
            SegmentedColumn(title = stringResource(R.string.settings_group_feedback)) {
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.Vibration,
                        title = stringResource(R.string.settings_gamepad_vibration),
                        description = stringResource(R.string.settings_gamepad_vibration_subtitle),
                        checked = vibration.value,
                        onCheckedChange = {
                            vibration.value = it
                            writeBooleanPref(context, "gamepad_vibration_enabled", it)
                        }
                    )
                }
            }
        }
    }
}
