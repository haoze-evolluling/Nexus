package com.haoze.nexus.ui.touchpad

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.haoze.nexus.R
import com.haoze.nexus.bluetooth.MouseSender
import com.haoze.nexus.ui.component.animation.rememberScreenEntranceTransition
import com.haoze.nexus.ui.component.animation.screenEntranceBottomBar
import com.haoze.nexus.ui.component.animation.screenEntranceCenter
import com.haoze.nexus.ui.component.animation.screenEntranceMain
import com.haoze.nexus.util.performKeyClick
import kotlin.math.roundToInt

private const val PREFS_NAME = "settings_prefs"
private const val KEY_SENSITIVITY = "touchpad_sensitivity"
private const val KEY_CURSOR_SPEED = "cursor_speed"
private const val KEY_SCROLL_DIRECTION_NATURAL = "scroll_direction_natural"

@Composable
fun TouchpadScreen(
    isConnected: Boolean,
    onExit: () -> Unit,
    onOpenKeyboard: () -> Unit,
    getMouseSender: () -> MouseSender?
) {
    val context = LocalContext.current
    val hapticView = LocalView.current
    val gestureScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val entranceState = rememberScreenEntranceTransition()

    var sensitivity by remember {
        mutableIntStateOf(prefs.getInt(KEY_SENSITIVITY, 5).coerceIn(1, 10))
    }
    val cursorSpeed = remember { prefs.getInt(KEY_CURSOR_SPEED, 5) }
    val naturalScrolling = remember { prefs.getBoolean(KEY_SCROLL_DIRECTION_NATURAL, false) }

    val colorScheme = MaterialTheme.colorScheme
    val panelShape = RoundedCornerShape(12.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.surfaceContainerLowest)
            .safeDrawingPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .padding(start = 6.dp, top = 6.dp, end = 12.dp, bottom = 36.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .screenEntranceMain(entranceState)
                    .padding(start = 2.dp, end = 14.dp, bottom = 60.dp)
                    .clip(panelShape)
                    .background(
                        colorScheme.surfaceContainerLow.copy(
                            alpha = if (isConnected) 0.72f else 0.45f
                        )
                    )
                    .border(
                        1.dp,
                        if (isConnected) colorScheme.outlineVariant else colorScheme.outlineVariant.copy(alpha = 0.4f),
                        panelShape
                    )
                    .touchpadGestures(
                        enabled = isConnected,
                        sensitivity = { sensitivity },
                        cursorSpeed = cursorSpeed,
                        naturalScrolling = naturalScrolling,
                        getMouseSender = getMouseSender,
                        hapticView = hapticView,
                        gestureScope = gestureScope,
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!isConnected) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .screenEntranceCenter(entranceState)
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mouse,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(R.string.touchpad_not_connected_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .screenEntranceBottomBar(entranceState),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TouchpadPanelButton(
                    text = stringResource(R.string.tab_claude),
                    enabled = true,
                    hapticView = hapticView,
                    onClick = onExit
                )
                TouchpadPanelButton(
                    text = stringResource(R.string.tab_keyboard),
                    enabled = true,
                    hapticView = hapticView,
                    onClick = onOpenKeyboard
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.touchpad_sensitivity),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                val sensitivityState = rememberSliderState(
                    value = sensitivity.toFloat(),
                    steps = 8,
                    trackRange = 1f..10f
                )
                Slider(
                    state = sensitivityState,
                    onValueChange = { value ->
                        sensitivity = value.roundToInt().coerceIn(1, 10)
                        prefs.edit { putInt(KEY_SENSITIVITY, sensitivity) }
                    },
                    modifier = Modifier.width(160.dp)
                )
            }
        }
    }
}

@Composable
private fun TouchpadPanelButton(
    text: String,
    enabled: Boolean = true,
    hapticView: android.view.View,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(200.dp)
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled
            ) {
                hapticView.performKeyClick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
    }
}
