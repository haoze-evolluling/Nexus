package com.haoze.nexus

import android.os.Bundle
import androidx.activity.compose.setContent
import com.haoze.nexus.ui.design.theme.NexusTheme
import com.haoze.nexus.ui.touchpad.TouchpadScreen

/**
 * 触控板页宿主：Compose 实现的 TouchpadScreen，
 * 连接状态变化时同步启用手势与按钮，鼠标报文经 MouseSender 直发 HID。
 */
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
