package com.haoze.nexus.bluetooth

import android.bluetooth.BluetoothDevice

sealed class HidState {
    object Unregistered : HidState()

    object Registering : HidState()

    data class Registered(
        val lastDeviceAddress: String? = null,
        val lastDeviceName: String? = null
    ) : HidState()

    data class Connected(
        val device: BluetoothDevice,
        val deviceName: String?
    ) : HidState()
}
