package com.haoze.nexus.bluetooth

import kotlin.experimental.and
import kotlin.experimental.or

@JvmInline
value class MouseReport(
    val bytes: ByteArray = ByteArray(6)
) {

    init {
        bytes[0] = ID.toByte()
    }

    var leftButton: Boolean
        get() = bytes[1] and 0x01 != 0.toByte()
        set(value) {
            bytes[1] = if (value)
                bytes[1] or 0x01
            else
                bytes[1] and 0xFE.toByte()
        }

    var rightButton: Boolean
        get() = bytes[1] and 0x02 != 0.toByte()
        set(value) {
            bytes[1] = if (value)
                bytes[1] or 0x02
            else
                bytes[1] and 0xFD.toByte()
        }

    var middleButton: Boolean
        get() = bytes[1] and 0x04 != 0.toByte()
        set(value) {
            bytes[1] = if (value)
                bytes[1] or 0x04
            else
                bytes[1] and 0xFB.toByte()
        }

    var deltaX: Byte
        get() = bytes[2]
        set(value) { bytes[2] = value }

    var deltaY: Byte
        get() = bytes[3]
        set(value) { bytes[3] = value }

    var wheel: Byte
        get() = bytes[4]
        set(value) { bytes[4] = value }

    var horizontalWheel: Byte
        get() = bytes[5]
        set(value) { bytes[5] = value }

    fun reset() {
        bytes[1] = 0
        bytes[2] = 0
        bytes[3] = 0
        bytes[4] = 0
        bytes[5] = 0
    }

    companion object {
        const val ID = 2

        const val BUTTON_LEFT = 0
        const val BUTTON_RIGHT = 1
        const val BUTTON_MIDDLE = 2
    }
}
