package com.haoze.nexus.ui.screen.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Devices
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Timer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.R
import com.haoze.nexus.audio.AudioSettings
import com.haoze.nexus.audio.PcTrustRepository
import com.haoze.nexus.audio.SettingsRepository
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget
import kotlinx.coroutines.launch

private val AudioBitrates = listOf(64, 96, 128, 192)

/**
 * 无线音频设置：码率、帧长与已授权电脑。
 *
 * 原先散落在无线音频页的设置弹窗统一收拢到这里，功能页只保留连接与播放。
 */
@Composable
fun AudioSettingsPage(
    repository: SettingsRepository,
    trustRepository: PcTrustRepository,
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val scope = rememberCoroutineScope()
    val settings by repository.settings.collectAsState(initial = AudioSettings())
    val trustedPcs by trustRepository.trusted.collectAsState(initial = emptyMap())

    val bitrateDescriptions = listOf(
        null,
        null,
        stringResource(R.string.bitrate_recommended),
        null
    )
    val frameDescriptions = listOf(
        stringResource(R.string.frame_10_note),
        stringResource(R.string.frame_20_note)
    )

    SettingsSubScaffold(
        title = stringResource(R.string.home_audio_stream_title),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_audio_quality)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.settings_bitrate_title),
                        description = stringResource(R.string.settings_bitrate_desc),
                        items = AudioBitrates.map { "$it kbps" },
                        itemDescriptions = bitrateDescriptions,
                        selectedIndex = AudioBitrates.indexOf(settings.initialBitrateKbps).coerceAtLeast(0),
                        onSelectedIndexChange = { index ->
                            scope.launch { repository.setInitialBitrate(AudioBitrates[index]) }
                        }
                    )
                }
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.Timer,
                        title = stringResource(R.string.settings_frame_title),
                        description = stringResource(R.string.settings_frame_desc),
                        items = listOf("10 ms", "20 ms"),
                        itemDescriptions = frameDescriptions,
                        selectedIndex = if (settings.frameMs == 20) 1 else 0,
                        onSelectedIndexChange = { index ->
                            scope.launch { repository.setFrameMs(if (index == 0) 10 else 20) }
                        }
                    )
                }
            }
        }

        item {
            SegmentedColumn(title = stringResource(R.string.settings_trusted_title)) {
                if (trustedPcs.isEmpty()) {
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Devices,
                            title = stringResource(R.string.settings_trusted_empty)
                        )
                    }
                } else {
                    trustedPcs.entries.sortedBy { it.value.lowercase() }.forEach { (id, name) ->
                        item(key = id) {
                            SettingsBaseWidget(
                                icon = Icons.TwoTone.Devices,
                                title = name.ifBlank { id.take(12) },
                                description = id.take(16),
                                trailingContent = {
                                    TextButton(
                                        onClick = {
                                            scope.launch { trustRepository.untrust(id) }
                                        }
                                    ) {
                                        Text(stringResource(R.string.btn_remove))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
