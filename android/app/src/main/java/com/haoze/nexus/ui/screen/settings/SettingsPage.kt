package com.haoze.nexus.ui.screen.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.Storage
import androidx.compose.material.icons.twotone.TouchApp
import androidx.compose.material.icons.twotone.Translate
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import com.haoze.nexus.ui.navigation.NexusRoute

/**
 * 设置页：只承载设置分类入口，不放置任何功能入口。
 *
 * 每个分类进入独立子页，避免与首页功能入口重复，也避免把所有设置堆在根页。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    bottomPadding: Dp,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    NexusPageScaffold(
        title = stringResource(R.string.home_settings_title),
        onBack = onBack,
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
                SegmentedColumn {
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Palette,
                            title = stringResource(R.string.settings_section_appearance_title),
                            description = stringResource(R.string.settings_summary_appearance),
                            onClick = { onNavigate(NexusRoute.Appearance) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.TouchApp,
                            title = stringResource(R.string.settings_section_input_title),
                            description = stringResource(R.string.settings_summary_input),
                            onClick = { onNavigate(NexusRoute.Input) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Keyboard,
                            title = stringResource(R.string.settings_section_feedback_title),
                            description = stringResource(R.string.settings_summary_feedback),
                            onClick = { onNavigate(NexusRoute.Feedback) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Bluetooth,
                            title = stringResource(R.string.settings_section_connection_title),
                            description = stringResource(R.string.settings_summary_connection),
                            onClick = { onNavigate(NexusRoute.Connection) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.GraphicEq,
                            title = stringResource(R.string.home_audio_stream_title),
                            description = stringResource(R.string.settings_summary_audio),
                            onClick = { onNavigate(NexusRoute.Audio) }
                        )
                    }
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
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Info,
                            title = stringResource(R.string.settings_category_about),
                            description = stringResource(R.string.settings_summary_about),
                            onClick = { onNavigate(NexusRoute.About) }
                        )
                    }
                }
            }
        }
    }
}
