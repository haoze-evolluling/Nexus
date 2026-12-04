package com.haoze.nexus.ui.audio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.audio.AudioMode

/**
 * 扬声器 / 麦克风模式选择。两种模式使用同一条连接协议，但只启用一条
 * 音频管线：扬声器模式接收电脑声音，麦克风模式把手机麦克风回传电脑。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioModeCard(
    mode: AudioMode,
    enabled: Boolean,
    onSelect: (AudioMode) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                stringResource(R.string.audio_mode_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                AudioMode.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = mode == item,
                        onClick = { if (enabled) onSelect(item) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = AudioMode.entries.size,
                        ),
                        label = {
                            Text(
                                stringResource(
                                    if (item.isMicrophone) {
                                        R.string.audio_mode_microphone
                                    } else {
                                        R.string.audio_mode_speaker
                                    }
                                )
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    if (mode.isMicrophone) {
                        R.string.audio_mode_microphone_desc
                    } else {
                        R.string.audio_mode_speaker_desc
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!enabled) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.audio_mode_connected_locked),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
