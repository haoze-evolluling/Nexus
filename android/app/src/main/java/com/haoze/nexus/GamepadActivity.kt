package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import com.haoze.nexus.ui.design.theme.NexusTheme
import com.haoze.nexus.ui.gamepad.GamepadScreen

/**
 * Bluke 手柄页宿主：横屏全出血（与键盘/触控板一致），
 * 手柄报文经 GamepadSender 直发 HID，顶栏模式按钮切回键盘。
 */
class GamepadActivity : InputActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()

        setContent {
            NexusTheme {
                GamepadScreen(
                    isConnected = isConnectedState,
                    deviceName = connectedDeviceNameState,
                    onExit = ::finish,
                    onOpenKeyboard = ::openKeyboard,
                    sendGamepadReport = { mask, dpad, lx, ly, rx, ry, mode ->
                        bluetoothViewModel.getGamepadSenderDirect()
                            ?.sendGamepadReport(mask, dpad, lx, ly, rx, ry, mode)
                    }
                )
            }
        }
    }
}
