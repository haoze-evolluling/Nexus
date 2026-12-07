package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import com.haoze.nexus.ui.design.theme.NexusTheme
import com.haoze.nexus.ui.touchpad.TouchpadScreen

class TouchpadActivity : InputActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            NexusTheme {
                TouchpadScreen(
                    isConnected = isConnectedState,
                    onExit = ::finish,
                    onOpenKeyboard = ::openKeyboard,
                    getMouseSender = { bluetoothViewModel.mouseSender.value }
                )
            }
        }
    }
}
