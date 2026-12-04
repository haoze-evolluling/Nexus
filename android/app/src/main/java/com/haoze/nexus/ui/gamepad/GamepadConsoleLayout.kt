package com.haoze.nexus.ui.gamepad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haoze.nexus.ui.component.animation.ScreenEntranceState
import com.haoze.nexus.ui.component.animation.screenEntranceCenter
import com.haoze.nexus.ui.component.animation.screenEntranceLeftWing
import com.haoze.nexus.ui.component.animation.screenEntranceRightWing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 手柄机身布局变体。
 * [XBOX] 左摇杆在十字键上方（偏置布局）；[PLAYSTATION] 十字键在左摇杆上方（对称布局）。
 * 两者仅左列顺序、个别间距与键面风格不同，其余骨架共用。
 */
internal enum class GamepadLayoutStyle { XBOX, PLAYSTATION }

@Composable
internal fun GamepadConsoleLayout(
    style: GamepadLayoutStyle,
    isEditMode: Boolean,
    config: ConsoleConfig,
    layout: GamepadLayoutState,
    buttonMask: Int,
    entranceState: ScreenEntranceState,
    scope: CoroutineScope,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit,
    onMoveLeftStick: (Float, Float) -> Unit,
    onMoveRightStick: (Float, Float) -> Unit,
    onDpadChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isXbox = style == GamepadLayoutStyle.XBOX

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left column: XBOX = stick above dpad, PlayStation = dpad above stick
        Column(
            modifier = Modifier
                .weight(0.3f)
                .fillMaxHeight()
                .screenEntranceLeftWing(entranceState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(if (isXbox) 38.dp else 26.dp))
            if (isXbox) {
                LeftStickControl(isEditMode, layout, buttonMask, scope, pressButton, releaseButton, onMoveLeftStick)
                Spacer(Modifier.height(16.dp))
                DpadControl(isEditMode, layout, true, onDpadChange)
            } else {
                DpadControl(isEditMode, layout, false, onDpadChange)
                Spacer(Modifier.height(16.dp))
                LeftStickControl(isEditMode, layout, buttonMask, scope, pressButton, releaseButton, onMoveLeftStick)
            }
        }

        // Center column: triggers/bumpers, logo, center buttons
        Column(
            modifier = Modifier
                .weight(0.4f)
                .fillMaxHeight()
                .screenEntranceCenter(entranceState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(if (isXbox) 14.dp else 16.dp))
            TriggerBumperRow(
                isEditMode = isEditMode,
                config = config,
                layout = layout,
                modifier = if (isXbox) {
                    Modifier.fillMaxWidth(0.95f)
                } else {
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                },
                pressButton = pressButton,
                releaseButton = releaseButton
            )

            Spacer(Modifier.height(if (isXbox) 12.dp else 14.dp))
            GuideControl(isEditMode, config, layout, pressButton, releaseButton)
            Spacer(Modifier.height(12.dp))
            SelectStartControls(isEditMode, config, layout, pressButton, releaseButton)
            Spacer(Modifier.weight(1f))
        }

        // Right column: face buttons above right stick
        Column(
            modifier = Modifier
                .weight(0.3f)
                .fillMaxHeight()
                .screenEntranceRightWing(entranceState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(16.dp))
            FaceButtonsControl(isEditMode, config, layout, isXbox, pressButton, releaseButton)
            Spacer(Modifier.height(6.dp))
            RightStickControl(isEditMode, layout, buttonMask, scope, pressButton, releaseButton, onMoveRightStick)
            if (isXbox) Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LeftStickControl(
    isEditMode: Boolean,
    layout: GamepadLayoutState,
    buttonMask: Int,
    scope: CoroutineScope,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit,
    onMove: (Float, Float) -> Unit
) {
    EditableComponentWrapper(
        isEditMode = isEditMode,
        offsetX = layout.leftStickOffsetX,
        offsetY = layout.leftStickOffsetY,
        scale = layout.leftStickScale,
        onOffsetChange = { x, y ->
            layout.leftStickOffsetX = x
            layout.leftStickOffsetY = y
            layout.saveOffset("left_stick", x, y)
        },
        onScaleChange = { s ->
            layout.leftStickScale = s
            layout.saveScale("left_stick", s)
        }
    ) {
        GamepadAnalogStick(
            label = "L",
            isClicked = (buttonMask and (1 shl GamepadButton.L3)) != 0,
            isHeld = (buttonMask and (1 shl GamepadButton.L3)) != 0,
            onMove = onMove,
            onStickClick = {
                scope.launch {
                    pressButton(GamepadButton.L3)
                    delay(100L.milliseconds)
                    releaseButton(GamepadButton.L3)
                }
            },
            onToggleHold = { hold ->
                if (hold) pressButton(GamepadButton.L3) else releaseButton(GamepadButton.L3)
            }
        )
    }
}

@Composable
private fun RightStickControl(
    isEditMode: Boolean,
    layout: GamepadLayoutState,
    buttonMask: Int,
    scope: CoroutineScope,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit,
    onMove: (Float, Float) -> Unit
) {
    EditableComponentWrapper(
        isEditMode = isEditMode,
        offsetX = layout.rightStickOffsetX,
        offsetY = layout.rightStickOffsetY,
        scale = layout.rightStickScale,
        onOffsetChange = { x, y ->
            layout.rightStickOffsetX = x
            layout.rightStickOffsetY = y
            layout.saveOffset("right_stick", x, y)
        },
        onScaleChange = { s ->
            layout.rightStickScale = s
            layout.saveScale("right_stick", s)
        }
    ) {
        GamepadAnalogStick(
            label = "R",
            isClicked = (buttonMask and (1 shl GamepadButton.R3)) != 0,
            isHeld = (buttonMask and (1 shl GamepadButton.R3)) != 0,
            onMove = onMove,
            onStickClick = {
                scope.launch {
                    pressButton(GamepadButton.R3)
                    delay(100L.milliseconds)
                    releaseButton(GamepadButton.R3)
                }
            },
            onToggleHold = { hold ->
                if (hold) pressButton(GamepadButton.R3) else releaseButton(GamepadButton.R3)
            }
        )
    }
}

@Composable
private fun DpadControl(
    isEditMode: Boolean,
    layout: GamepadLayoutState,
    isXboxStyle: Boolean,
    onDpadChange: (Int) -> Unit
) {
    EditableComponentWrapper(
        isEditMode = isEditMode,
        offsetX = layout.dpadOffsetX,
        offsetY = layout.dpadOffsetY,
        scale = layout.dpadScale,
        onOffsetChange = { x, y ->
            layout.dpadOffsetX = x
            layout.dpadOffsetY = y
            layout.saveOffset("dpad", x, y)
        },
        onScaleChange = { s ->
            layout.dpadScale = s
            layout.saveScale("dpad", s)
        }
    ) {
        GamepadDpad(
            isXboxStyle = isXboxStyle,
            onDpadChange = onDpadChange
        )
    }
}

@Composable
private fun TriggerBumperRow(
    isEditMode: Boolean,
    config: ConsoleConfig,
    layout: GamepadLayoutState,
    modifier: Modifier,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        // Left stack: trigger above bumper
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EditableComponentWrapper(
                isEditMode = isEditMode,
                offsetX = layout.leftTriggerOffsetX,
                offsetY = layout.leftTriggerOffsetY,
                scale = layout.leftTriggerScale,
                onOffsetChange = { x, y ->
                    layout.leftTriggerOffsetX = x
                    layout.leftTriggerOffsetY = y
                    layout.saveOffset("left_trigger", x, y)
                },
                onScaleChange = { s ->
                    layout.leftTriggerScale = s
                    layout.saveScale("left_trigger", s)
                }
            ) {
                GamepadTriggerButton(config.leftTrigger, true, pressButton, releaseButton)
            }
            Spacer(Modifier.height(4.dp))
            EditableComponentWrapper(
                isEditMode = isEditMode,
                offsetX = layout.leftBumperOffsetX,
                offsetY = layout.leftBumperOffsetY,
                scale = layout.leftBumperScale,
                onOffsetChange = { x, y ->
                    layout.leftBumperOffsetX = x
                    layout.leftBumperOffsetY = y
                    layout.saveOffset("left_bumper", x, y)
                },
                onScaleChange = { s ->
                    layout.leftBumperScale = s
                    layout.saveScale("left_bumper", s)
                }
            ) {
                GamepadBumperButton(config.leftBumper, true, pressButton, releaseButton)
            }
        }

        // Right stack: trigger above bumper
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EditableComponentWrapper(
                isEditMode = isEditMode,
                offsetX = layout.rightTriggerOffsetX,
                offsetY = layout.rightTriggerOffsetY,
                scale = layout.rightTriggerScale,
                onOffsetChange = { x, y ->
                    layout.rightTriggerOffsetX = x
                    layout.rightTriggerOffsetY = y
                    layout.saveOffset("right_trigger", x, y)
                },
                onScaleChange = { s ->
                    layout.rightTriggerScale = s
                    layout.saveScale("right_trigger", s)
                }
            ) {
                GamepadTriggerButton(config.rightTrigger, false, pressButton, releaseButton)
            }
            Spacer(Modifier.height(4.dp))
            EditableComponentWrapper(
                isEditMode = isEditMode,
                offsetX = layout.rightBumperOffsetX,
                offsetY = layout.rightBumperOffsetY,
                scale = layout.rightBumperScale,
                onOffsetChange = { x, y ->
                    layout.rightBumperOffsetX = x
                    layout.rightBumperOffsetY = y
                    layout.saveOffset("right_bumper", x, y)
                },
                onScaleChange = { s ->
                    layout.rightBumperScale = s
                    layout.saveScale("right_bumper", s)
                }
            ) {
                GamepadBumperButton(config.rightBumper, false, pressButton, releaseButton)
            }
        }
    }
}

@Composable
private fun GuideControl(
    isEditMode: Boolean,
    config: ConsoleConfig,
    layout: GamepadLayoutState,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit
) {
    EditableComponentWrapper(
        isEditMode = isEditMode,
        offsetX = layout.guideOffsetX,
        offsetY = layout.guideOffsetY,
        scale = layout.guideScale,
        onOffsetChange = { x, y ->
            layout.guideOffsetX = x
            layout.guideOffsetY = y
            layout.saveOffset("guide", x, y)
        },
        onScaleChange = { s ->
            layout.guideScale = s
            layout.saveScale("guide", s)
        }
    ) {
        GamepadLogoButton(config.guideButton, pressButton, releaseButton)
    }
}

@Composable
private fun SelectStartControls(
    isEditMode: Boolean,
    config: ConsoleConfig,
    layout: GamepadLayoutState,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(0.75f),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditableComponentWrapper(
            isEditMode = isEditMode,
            offsetX = layout.selectOffsetX,
            offsetY = layout.selectOffsetY,
            scale = layout.selectScale,
            onOffsetChange = { x, y ->
                layout.selectOffsetX = x
                layout.selectOffsetY = y
                layout.saveOffset("select", x, y)
            },
            onScaleChange = { s ->
                layout.selectScale = s
                layout.saveScale("select", s)
            }
        ) {
            GamepadCenterButton(config.selectButton, pressButton, releaseButton)
        }
        EditableComponentWrapper(
            isEditMode = isEditMode,
            offsetX = layout.startOffsetX,
            offsetY = layout.startOffsetY,
            scale = layout.startScale,
            onOffsetChange = { x, y ->
                layout.startOffsetX = x
                layout.startOffsetY = y
                layout.saveOffset("start", x, y)
            },
            onScaleChange = { s ->
                layout.startScale = s
                layout.saveScale("start", s)
            }
        ) {
            GamepadCenterButton(config.startButton, pressButton, releaseButton)
        }
    }
}

@Composable
private fun FaceButtonsControl(
    isEditMode: Boolean,
    config: ConsoleConfig,
    layout: GamepadLayoutState,
    isXboxStyle: Boolean,
    pressButton: (Int) -> Unit,
    releaseButton: (Int) -> Unit
) {
    EditableComponentWrapper(
        isEditMode = isEditMode,
        offsetX = layout.faceButtonsOffsetX,
        offsetY = layout.faceButtonsOffsetY,
        scale = layout.faceButtonsScale,
        onOffsetChange = { x, y ->
            layout.faceButtonsOffsetX = x
            layout.faceButtonsOffsetY = y
            layout.saveOffset("face_buttons", x, y)
        },
        onScaleChange = { s ->
            layout.faceButtonsScale = s
            layout.saveScale("face_buttons", s)
        }
    ) {
        FaceButtonsDiamond(
            config = config,
            isXboxStyle = isXboxStyle,
            onPress = pressButton,
            onRelease = releaseButton
        )
    }
}

private fun GamepadLayoutState.saveOffset(name: String, x: Float, y: Float) {
    saveLayoutPref("${config.id}_${name}_x", x)
    saveLayoutPref("${config.id}_${name}_y", y)
}

private fun GamepadLayoutState.saveScale(name: String, scale: Float) {
    saveLayoutPref("${config.id}_${name}_scale", scale)
}
