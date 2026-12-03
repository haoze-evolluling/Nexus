package com.haoze.nexus.bluetooth

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice

/**
 * Holds and manages the lifecycle of HID input senders (keyboard, mouse, TV remote, gamepad).
 *
 * Senders are active only while connected to a host device. All report transmission is
 * serialized through one [HidReportDispatcher]; detaching the dispatcher invalidates
 * reports that were queued for a connection that has already ended.
 */
class HidSenderHolder(
    onSendError: (String) -> Unit,
) {
    private val dispatcher = HidReportDispatcher(onSendError)

    @Volatile
    var keyboardSender: KeyboardSender? = null
        private set

    @Volatile
    var mouseSender: MouseSender? = null
        private set

    @Volatile
    var tvRemoteSender: TvRemoteSender? = null
        private set

    @Volatile
    var gamepadSender: GamepadSender? = null
        private set

    fun attachSenders(
        hidDevice: BluetoothHidDevice,
        device: BluetoothDevice,
    ) {
        dispatcher.attach(hidDevice, device)
        val kb = KeyboardSender(dispatcher)
        keyboardSender = kb
        mouseSender = MouseSender(dispatcher)
        tvRemoteSender = TvRemoteSender(dispatcher, kb)
        gamepadSender = GamepadSender(dispatcher)
    }

    /** 页面退出或连接断开时释放可能仍处于按下状态的输入。 */
    fun releaseAllInputs() {
        keyboardSender?.releaseAll()
        mouseSender?.releaseAll()
        gamepadSender?.releaseAll()
    }

    fun clear() {
        dispatcher.detach()
        keyboardSender = null
        mouseSender = null
        tvRemoteSender = null
        gamepadSender = null
    }

    fun shutdown() {
        dispatcher.shutdown()
        keyboardSender = null
        mouseSender = null
        tvRemoteSender = null
        gamepadSender = null
    }
}
