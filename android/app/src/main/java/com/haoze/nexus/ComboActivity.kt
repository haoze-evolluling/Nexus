package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import com.haoze.nexus.sound.KeyboardSoundSynthesizer
import com.haoze.nexus.ui.combo.ComboScreen
import com.haoze.nexus.ui.design.theme.NexusTheme

class ComboActivity : InputActivity() {

    private val soundSynthesizer: KeyboardSoundSynthesizer by lazy { KeyboardSoundSynthesizer(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()

        setContent {
            NexusTheme {
                ComboScreen(
                    isConnected = isConnectedState,
                    connectedDeviceName = connectedDeviceNameState,
                    canReconnect = bluetoothViewModel.hasLastConnectedDevice(),
                    soundSynthesizer = soundSynthesizer,
                    onExit = ::finish,
                    onReconnect = ::reconnectLastDevice,
                    sendKey = ::sendKeyToHost,
                    getMouseSender = { bluetoothViewModel.mouseSender.value },
                )
            }
        }
    }

    override fun onDestroy() {
        soundSynthesizer.release()
        super.onDestroy()
    }
}
