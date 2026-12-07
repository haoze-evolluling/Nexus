package com.haoze.nexus.bluetooth

import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings

enum class HidProfile(val storageKey: String) {

    KEYBOARD_MOUSE("keyboard_mouse"),

    GAMEPAD("gamepad");

    fun buildSdpSettings(appName: String): BluetoothHidDeviceAppSdpSettings = when (this) {
        KEYBOARD_MOUSE -> BluetoothHidDeviceAppSdpSettings(
            "$appName Combo",
            "$appName Bluetooth HID Combo",
            appName,
            BluetoothHidDevice.SUBCLASS1_COMBO,
            DescriptorCollection.KEYBOARD_MOUSE
        )

        GAMEPAD -> BluetoothHidDeviceAppSdpSettings(
            "$appName Gamepad",
            "$appName Bluetooth HID Game Controller",
            appName,
            SUBCLASS_GAMEPAD,
            DescriptorCollection.GAMEPAD
        )
    }

    companion object {
        val DEFAULT: HidProfile = KEYBOARD_MOUSE

        private const val SUBCLASS_GAMEPAD: Byte = 0x08

        fun fromStorageKey(key: String?): HidProfile =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT
    }
}
