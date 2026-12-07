package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import com.haoze.nexus.ui.design.theme.NexusTheme
import com.haoze.nexus.ui.gamepad.GamepadScreen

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
