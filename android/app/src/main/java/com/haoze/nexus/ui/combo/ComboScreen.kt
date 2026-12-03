package com.haoze.nexus.ui.combo

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoze.nexus.R
import com.haoze.nexus.bluetooth.MouseSender
import com.haoze.nexus.sound.KeyboardSoundSynthesizer
import com.haoze.nexus.ui.component.animation.rememberScreenEntranceTransition
import com.haoze.nexus.ui.component.animation.screenEntranceBottomBar
import com.haoze.nexus.ui.component.animation.screenEntranceMain
import com.haoze.nexus.ui.component.animation.screenEntranceTopBar
import com.haoze.nexus.ui.touchpad.touchpadGestures
import com.haoze.nexus.util.performKeyClick

private const val COMBO_PREFS_NAME = "settings_prefs"
private const val COMBO_KEY_SENSITIVITY = "touchpad_sensitivity"
private const val COMBO_KEY_CURSOR_SPEED = "cursor_speed"
private const val COMBO_KEY_NATURAL_SCROLL = "scroll_direction_natural"
private const val COMBO_KEY_HAPTICS = "haptic_feedback"
private const val COMBO_KEY_SOUND = "key_sound_enabled"

private val ConnectedColor = Color(0xFF34C759)
private val DisconnectedColor = Color(0xFFFF9800)

/**
 * 竖屏组合模式：上方触控板、下方手机输入法风格键盘，两者可同时操作。
 *
 * 触控板手势、灵敏度与滚动方向沿用触控板页面的偏好设置；
 * 键盘通过 HID 按下/释放语义发送，未连接时仍保留本地键音与触感。
 */
@Composable
fun ComboScreen(
    isConnected: Boolean,
    connectedDeviceName: String?,
    canReconnect: Boolean,
    soundSynthesizer: KeyboardSoundSynthesizer,
    onExit: () -> Unit,
    onReconnect: () -> Unit,
    sendKey: (Int, Boolean) -> Unit,
    getMouseSender: () -> MouseSender?,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val gestureScope = rememberCoroutineScope()
    val entranceState = rememberScreenEntranceTransition()
    val prefs = remember {
        context.getSharedPreferences(COMBO_PREFS_NAME, Context.MODE_PRIVATE)
    }
    val sensitivity = remember {
        prefs.getInt(COMBO_KEY_SENSITIVITY, 5).coerceIn(1, 10)
    }
    val cursorSpeed = remember { prefs.getInt(COMBO_KEY_CURSOR_SPEED, 5) }
    val naturalScrolling = remember { prefs.getBoolean(COMBO_KEY_NATURAL_SCROLL, false) }
    val hapticsEnabled = remember { prefs.getBoolean(COMBO_KEY_HAPTICS, true) }
    val keySoundEnabled = remember { prefs.getBoolean(COMBO_KEY_SOUND, true) }

    LaunchedEffect(keySoundEnabled) {
        soundSynthesizer.setMute(!keySoundEnabled)
    }

    val scheme = MaterialTheme.colorScheme
    val panelShape = RoundedCornerShape(14.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surfaceContainerLowest)
            .safeDrawingPadding()
    ) {
        // 10 列按键的可用宽度决定键高，保证竖屏下键盘紧凑且可点按
        val keyHeight = ((maxWidth - 12.dp) / 10f * 1.12f).coerceIn(40.dp, 52.dp)

        Column(modifier = Modifier.fillMaxSize()) {
            ComboTopBar(
                modifier = Modifier.screenEntranceTopBar(entranceState),
                isConnected = isConnected,
                connectedDeviceName = connectedDeviceName,
                canReconnect = canReconnect,
                onExit = onExit,
                onReconnect = onReconnect,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 6.dp)
                    .screenEntranceMain(entranceState)
                    .clip(panelShape)
                    .background(
                        scheme.surfaceContainerLow.copy(
                            alpha = if (isConnected) 0.72f else 0.45f
                        )
                    )
                    .border(
                        1.dp,
                        if (isConnected) {
                            scheme.outlineVariant
                        } else {
                            scheme.outlineVariant.copy(alpha = 0.4f)
                        },
                        panelShape,
                    )
                    .touchpadGestures(
                        enabled = isConnected,
                        sensitivity = { sensitivity },
                        cursorSpeed = cursorSpeed,
                        naturalScrolling = naturalScrolling,
                        getMouseSender = getMouseSender,
                        hapticView = view,
                        gestureScope = gestureScope,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!isConnected) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mouse,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = stringResource(R.string.touchpad_not_connected_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            PhoneKeyboardView(
                keyHeight = keyHeight,
                modifier = Modifier
                    .screenEntranceBottomBar(entranceState)
                    .padding(bottom = 8.dp),
                onKeyEvent = sendKey,
                onPressFeedback = { code ->
                    if (hapticsEnabled) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_PRESS)
                    }
                    soundSynthesizer.playPress(code)
                },
                onReleaseFeedback = { code -> soundSynthesizer.playRelease(code) },
            )
        }
    }
}

@Composable
private fun ComboTopBar(
    modifier: Modifier = Modifier,
    isConnected: Boolean,
    connectedDeviceName: String?,
    canReconnect: Boolean,
    onExit: () -> Unit,
    onReconnect: () -> Unit,
) {
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val statusColor = if (isConnected) ConnectedColor else DisconnectedColor

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ComboPill(onClick = onExit) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.keyboard_exit),
                color = scheme.onSurface,
                fontSize = 12.sp,
            )
        }

        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(statusColor),
        )

        Text(
            text = connectedDeviceName ?: "No Host",
            color = scheme.onSurface,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = if (isConnected) "[connected]" else "[offline]",
            color = scheme.onSurfaceVariant,
            fontSize = 10.sp,
        )

        if (!isConnected && canReconnect) {
            ComboPill(onClick = {
                view.performKeyClick()
                onReconnect()
            }) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.keyboard_reconnect),
                    color = scheme.onSurface,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun ComboPill(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(scheme.surfaceContainerHigh)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
