package com.haoze.nexus.bluetooth

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice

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

    fun releaseAllInputs() {
        keyboardSender?.releaseAll()
        mouseSender?.releaseAll()
        gamepadSender?.releaseAll()
    }

    fun clear() {
        dispatcher.detach()
        clearSenders()
    }

    fun shutdown() {
        dispatcher.shutdown()
        clearSenders()
    }

    private fun clearSenders() {
        keyboardSender = null
        mouseSender = null
        tvRemoteSender = null
        gamepadSender = null
    }
}
