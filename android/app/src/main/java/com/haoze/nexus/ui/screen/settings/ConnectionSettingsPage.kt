package com.haoze.nexus.ui.screen.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.R
import com.haoze.nexus.bluetooth.HidProfile
import com.haoze.nexus.ui.data.rememberBooleanPref
import com.haoze.nexus.ui.data.writeBooleanPref
import com.haoze.nexus.ui.design.component.rememberConfirmDialog
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget
import com.haoze.nexus.ui.design.settings.SettingsSwitchWidget

/** 设备与连接：HID 设备类型、自动连接与连接相关行为。 */
@Composable
fun ConnectionSettingsPage(
    inputProfile: HidProfile,
    onInputProfileChanged: (HidProfile) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val resources = LocalResources.current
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
        title = stringResource(R.string.settings_sub_connection_title),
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
                                    title = resources.getString(
                                        R.string.settings_device_type_switch_title
                                    ),
                                    content = resources.getString(
                                        R.string.settings_device_type_switch_confirm
                                    ),
                                    confirm = resources.getString(R.string.dialog_confirm)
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
                                title = resources.getString(R.string.settings_device_type_repair_guide),
                                content = resources.getString(
                                    R.string.settings_device_type_repair_guide_content
                                ),
                                confirm = resources.getString(R.string.dialog_confirm)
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
