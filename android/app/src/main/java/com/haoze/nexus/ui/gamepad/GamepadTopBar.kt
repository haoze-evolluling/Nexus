package com.haoze.nexus.ui.gamepad

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoze.nexus.R
import com.haoze.nexus.ui.component.animation.ScreenEntranceState
import com.haoze.nexus.ui.component.animation.screenEntranceTopBar

@Composable
internal fun GamepadTopBar(
    entranceState: ScreenEntranceState,
    isConnected: Boolean,
    deviceName: String?,
    isEditMode: Boolean,
    isModified: Boolean,
    currentConsoleName: String,
    outputModeLabel: String,
    isVibrationEnabled: Boolean,
    onExit: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onResetDefaults: () -> Unit,
    onToggleEditMode: () -> Unit,
    onCycleConsole: () -> Unit,
    onCycleOutputMode: () -> Unit,
    onToggleVibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .screenEntranceTopBar(entranceState)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.86f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Close
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    .clickable { onExit() }
                    .padding(horizontal = 8.dp)
                    .testTag("exit_gamepad_btn"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Close, stringResource(R.string.gamepad_close), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(10.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.gamepad_close), color = MaterialTheme.colorScheme.onSurface, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // Mode cycle
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    .clickable { onOpenKeyboard() }
                    .padding(horizontal = 8.dp)
                    .testTag("gamepad_mode_cycle_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.SportsEsports, stringResource(R.string.gamepad_switch_mode), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(11.dp))
                Text(stringResource(R.string.gamepad_mode), color = MaterialTheme.colorScheme.onSurface, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // Connection status
            Box(Modifier.size(6.dp).clip(CircleShape).background(if (isConnected) Color(0xFF39FF14) else Color(0xFFFF9800)))
            Text(deviceName ?: stringResource(R.string.gamepad_no_host), color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif)
            Text(
                if (isConnected) {
                    stringResource(R.string.gamepad_connected)
                } else {
                    stringResource(R.string.gamepad_offline)
                },
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 9.sp,
                fontFamily = FontFamily.SansSerif
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Reset Defaults (only shown when edit mode is active and there are layout changes)
            if (isEditMode && isModified) {
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f))
                        .clickable { onResetDefaults() }
                        .padding(horizontal = 8.dp)
                        .testTag("reset_layout_defaults_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Refresh, stringResource(R.string.gamepad_reset_defaults), tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(11.dp))
                    Text(stringResource(R.string.gamepad_reset_defaults), color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Edit Layout toggle
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    .clickable { onToggleEditMode() }
                    .padding(horizontal = 8.dp)
                    .testTag("edit_layout_toggle_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isEditMode) Icons.Default.Check else Icons.Default.Edit,
                    contentDescription = stringResource(R.string.gamepad_edit_layout),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (isEditMode) {
                        stringResource(R.string.gamepad_done)
                    } else {
                        stringResource(R.string.gamepad_edit_layout)
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // D-Pad output mode selector
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    .clickable { onCycleOutputMode() }
                    .padding(horizontal = 8.dp)
                    .testTag("gamepad_output_mode_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.SportsEsports, stringResource(R.string.gamepad_output_mode), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(11.dp))
                Text(outputModeLabel, color = MaterialTheme.colorScheme.onSurface, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // Console layout selector
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    .clickable { onCycleConsole() }
                    .padding(horizontal = 8.dp)
                    .testTag("console_selector_pill"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.SportsEsports, stringResource(R.string.gamepad_consoles), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(4.dp))
                Text(currentConsoleName, color = MaterialTheme.colorScheme.onSurface, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // Vibration toggle
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                    .clickable { onToggleVibration() }
                    .testTag("vibration_gamepad_toggle"),
                contentAlignment = Alignment.Center
            ) {
                if (isVibrationEnabled) {
                    Icon(Icons.Default.Vibration, stringResource(R.string.gamepad_haptics), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(12.dp))
                } else {
                    Icon(painterResource(R.drawable.ic_vibration_off), stringResource(R.string.gamepad_haptics), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}
