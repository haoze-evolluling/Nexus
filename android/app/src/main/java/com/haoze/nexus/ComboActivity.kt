package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haoze.nexus.sound.KeyboardSoundSynthesizer
import com.haoze.nexus.ui.combo.ComboScreen
import com.haoze.nexus.ui.design.theme.NexusTheme

/**
 * 竖屏组合页宿主：上方触控板、下方手机输入法风格键盘。
 * 触控板手势经 MouseSender 直发 HID，键盘按键经 KeyboardSender 发送。
 */
class ComboActivity : InputActivity() {

    private val soundSynthesizer: KeyboardSoundSynthesizer by lazy { KeyboardSoundSynthesizer(this) }

    private var isConnectedState by mutableStateOf(false)
    private var connectedDeviceNameState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()

        bluetoothViewModel.connectionState.observe(this) { isConnectedState = it }
        bluetoothViewModel.connectedDeviceName.observe(this) { connectedDeviceNameState = it }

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

    // 未连接时同样保持键音与按键反馈，发送端会自行忽略
    private fun sendKeyToHost(keyCode: Int, isPress: Boolean) {
        bluetoothViewModel.getKeyboardSenderDirect()?.sendKey(keyCode, isPress)
    }

    private fun reconnectLastDevice() {
        bluetoothViewModel.getLastConnectedDeviceAddress()?.let { address ->
            Thread { bluetoothViewModel.connectToDevice(address) }.start()
        }
    }

    override fun onDestroy() {
        soundSynthesizer.release()
        super.onDestroy()
    }
}
