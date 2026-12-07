package com.haoze.nexus.bluetooth

class GamepadReport(
    val bytes: ByteArray = ByteArray(SIZE)
) {

    init {
        bytes[0] = ID.toByte()
    }

    var buttonMask: Int
        get() = (bytes[1].toInt() and 0xFF) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            ((bytes[3].toInt() and 0x07) shl 16)
        set(value) {
            bytes[1] = (value and 0xFF).toByte()
            bytes[2] = ((value shr 8) and 0xFF).toByte()
            bytes[3] = ((value shr 16) and 0x07).toByte()
        }

    var hatSwitch: Int
        get() = bytes[4].toInt() and 0x0F
        set(value) {
            bytes[4] = (value and 0x0F).toByte()
        }

    var leftX: Int
        get() = readAxis(5)
        set(value) { writeAxis(5, value) }

    var leftY: Int
        get() = readAxis(7)
        set(value) { writeAxis(7, value) }

    var rightX: Int
        get() = readAxis(9)
        set(value) { writeAxis(9, value) }

    var rightY: Int
        get() = readAxis(11)
        set(value) { writeAxis(11, value) }

    var rightXMirror: Int
        get() = readAxis(13)
        set(value) { writeAxis(13, value) }

    private fun readAxis(offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun writeAxis(offset: Int, value: Int) {
        val clamped = value.coerceIn(0, AXIS_MAX)
        bytes[offset] = (clamped and 0xFF).toByte()
        bytes[offset + 1] = ((clamped shr 8) and 0xFF).toByte()
    }

    fun reset() {
        buttonMask = 0
        hatSwitch = HAT_NEUTRAL
        leftX = AXIS_CENTER
        leftY = AXIS_CENTER
        rightX = AXIS_CENTER
        rightY = AXIS_CENTER
        rightXMirror = AXIS_CENTER
    }

    companion object {
        const val ID = 4

        const val SIZE = 15

        const val BUTTON_COUNT = 19

        const val HAT_NEUTRAL = 0x0F

        const val AXIS_CENTER = 32768

        const val AXIS_MAX = 65535

        const val BUTTON_LT = 8
        const val BUTTON_RT = 9
    }
}
