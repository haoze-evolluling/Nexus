package com.haoze.nexus.ui.screen.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Devices
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.SportsEsports
import androidx.compose.material.icons.twotone.Terminal
import androidx.compose.material.icons.twotone.TouchApp
import androidx.compose.material.icons.twotone.Tv
import androidx.compose.material.icons.twotone.VerticalSplit
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsJumpPageWidget

/**
 * 首页：仅承载功能入口，不放置任何设置项。
 *
 * 设备选择与设置入口作为顶栏动作保留，页面内容严格按功能分组：
 * 输入控制、遥控与串流、快捷工具。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomePage(
    onShowDeviceList: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onOpenTouchpad: () -> Unit,
    onOpenCombo: () -> Unit,
    onOpenGamepad: () -> Unit,
    onOpenTvRemote: () -> Unit,
    onOpenAudioReceiver: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenSettings: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    NexusPageScaffold(
        title = stringResource(R.string.app_name),
        actions = {
            IconButton(onClick = onShowDeviceList) {
                Icon(
                    imageVector = Icons.TwoTone.Devices,
                    contentDescription = stringResource(R.string.home_select_device)
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.TwoTone.Settings,
                    contentDescription = stringResource(R.string.home_settings_title)
                )
            }
        },
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                SegmentedColumn(title = stringResource(R.string.home_input_controls)) {
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Keyboard,
                            title = stringResource(R.string.home_keyboard_title),
                            description = stringResource(R.string.peripheral_keyboard_subtitle),
                            onClick = { onOpenKeyboard() }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.TouchApp,
                            title = stringResource(R.string.home_touchpad_title),
                            description = stringResource(R.string.peripheral_touchpad_subtitle),
                            onClick = { onOpenTouchpad() }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.VerticalSplit,
                            title = stringResource(R.string.home_combo_title),
                            description = stringResource(R.string.home_combo_subtitle),
                            onClick = { onOpenCombo() }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.SportsEsports,
                            title = stringResource(R.string.home_gamepad_title),
                            description = stringResource(R.string.peripheral_gamepad_subtitle),
                            onClick = { onOpenGamepad() }
                        )
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.home_group_remote)) {
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Tv,
                            title = stringResource(R.string.home_tvremote_title),
                            description = stringResource(R.string.peripheral_tvremote_subtitle),
                            onClick = { onOpenTvRemote() }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.GraphicEq,
                            title = stringResource(R.string.home_audio_stream_title),
                            description = stringResource(R.string.home_audio_stream_desc),
                            onClick = { onOpenAudioReceiver() }
                        )
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.home_group_tools)) {
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Terminal,
                            title = stringResource(R.string.home_agent_title),
                            description = stringResource(R.string.home_agent_subtitle),
                            onClick = { onOpenAgent() }
                        )
                    }
                }
            }
        }
    }
}
