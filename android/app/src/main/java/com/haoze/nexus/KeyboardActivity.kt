package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import com.haoze.nexus.sound.KeyboardSoundSynthesizer
import com.haoze.nexus.ui.design.theme.NexusTheme
import com.haoze.nexus.ui.keyboard.KeyboardScreen

class KeyboardActivity : InputActivity() {

    private val soundSynthesizer: KeyboardSoundSynthesizer by lazy { KeyboardSoundSynthesizer(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()

        setContent {
            NexusTheme {
                KeyboardScreen(
                    isConnected = isConnectedState,
                    connectedDeviceName = connectedDeviceNameState,
                    canReconnect = bluetoothViewModel.hasLastConnectedDevice(),
                    soundSynthesizer = soundSynthesizer,
                    onExit = ::finish,
                    onOpenTouchpad = ::openTouchpad,
                    onReconnect = ::reconnectLastDevice,
                    sendKey = ::sendKeyToHost
                )
            }
        }
    }

    override fun onDestroy() {
        soundSynthesizer.release()
        super.onDestroy()
    }
}
