package com.haoze.nexus.ui.screen.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.TouchApp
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
 * 设置页：只承载一级分类入口，不放置任何具体设置项。
 *
 * 五个一级分类按功能域划分，每个分类进入独立页面后再列出二级子分类。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsPage(
    onNavigate: (NexusRoute) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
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
                            title = stringResource(R.string.settings_category_appearance),
                            description = stringResource(
                                R.string.settings_category_summary_appearance
                            ),
                            onClick = { onNavigate(NexusRoute.Appearance) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.TouchApp,
                            title = stringResource(R.string.settings_category_input_feedback),
                            description = stringResource(
                                R.string.settings_category_summary_input_feedback
                            ),
                            onClick = { onNavigate(NexusRoute.InputFeedback) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Bluetooth,
                            title = stringResource(R.string.settings_category_connection_audio),
                            description = stringResource(
                                R.string.settings_category_summary_connection_audio
                            ),
                            onClick = { onNavigate(NexusRoute.ConnectionAudio) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Settings,
                            title = stringResource(R.string.settings_category_general),
                            description = stringResource(
                                R.string.settings_category_summary_general
                            ),
                            onClick = { onNavigate(NexusRoute.General) }
                        )
                    }
                    item {
                        SettingsJumpPageWidget(
                            icon = Icons.TwoTone.Info,
                            title = stringResource(R.string.settings_category_about),
                            description = stringResource(R.string.settings_category_summary_about),
                            onClick = { onNavigate(NexusRoute.About) }
                        )
                    }
                }
            }
        }
    }
}
