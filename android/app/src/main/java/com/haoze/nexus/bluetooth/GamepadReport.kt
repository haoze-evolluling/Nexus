package com.haoze.nexus.bluetooth

/**
 * Wrapper around a 15-byte HID gamepad report.
 *
 * 报文布局与 [DescriptorCollection] 的 19 键 / 5 轴手柄描述符严格对应：
 * ```
 * [0]      Report ID = 4
 * [1..3]   19 个按键位，小端（bit 0..18）
 * [4]      Hat Switch：低 4 位有效（0..7，0x0F = 中位）
 * [5..6]   X   - 左摇杆 X
 * [7..8]   Y   - 左摇杆 Y
 * [9..10]  Z   - 右摇杆 X
 * [11..12] Rz  - 右摇杆 Y
 * [13..14] Rx  - 右摇杆 X 的兼容镜像，始终与 Z 一致
 * ```
 * 摇杆为无符号 16 位（0..65535，32768 = 中位）。
 * LT/RT 只作为数字按键位上报，不再占用模拟扳机轴。
 * Report ID = 4（1 = 键盘，2 = 鼠标，3 = 消费者控制）。
 */
class GamepadReport(
    val bytes: ByteArray = ByteArray(SIZE) { 0 }
) {

    init {
        bytes[0] = ID.toByte()
    }

    /** 19 button bits packed into 3 bytes, little-endian (bit index 0..18). */
    var buttonMask: Int
        get() = (bytes[1].toInt() and 0xFF) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            ((bytes[3].toInt() and 0x07) shl 16)
        set(value) {
            bytes[1] = (value and 0xFF).toByte()
            bytes[2] = ((value shr 8) and 0xFF).toByte()
            bytes[3] = ((value shr 16) and 0x07).toByte()
        }

    /**
     * Hat switch value (0 = Up, 1 = Up-Right, 2 = Right, 3 = Down-Right,
     * 4 = Down, 5 = Down-Left, 6 = Left, 7 = Up-Left).
     * 0x0F 落在描述符声明的 Logical Range 0..7 之外，即 Null State。
     */
    var hatSwitch: Int
        get() = bytes[4].toInt() and 0x0F
        set(value) {
            bytes[4] = (value and 0x0F).toByte()
        }

    /** 左摇杆 X → Usage(X)。 */
    var leftX: Int
        get() = readAxis(5)
        set(value) { writeAxis(5, value) }

    /** 左摇杆 Y → Usage(Y)。 */
    var leftY: Int
        get() = readAxis(7)
        set(value) { writeAxis(7, value) }

    /** 右摇杆 X → Usage(Z)。 */
    var rightX: Int
        get() = readAxis(9)
        set(value) { writeAxis(9, value) }

    /** 右摇杆 Y → Usage(Rz)，供标准游戏手柄映射读取。 */
    var rightY: Int
        get() = readAxis(11)
        set(value) { writeAxis(11, value) }

    /** 右摇杆 X 的兼容镜像 → Usage(Rx)，始终与 Z 一致。 */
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

    /**
     * Reset all fields except Report ID to center state
     * (buttons released, hat null, sticks centered).
     */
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
        /** Report ID = 4 for gamepad in both descriptors */
        const val ID = 4

        /** 完整报文长度（含 Report ID 字节）。 */
        const val SIZE = 15

        /** 19 个按键位。 */
        const val BUTTON_COUNT = 19

        /** Hat Switch 中位（Null State）。 */
        const val HAT_NEUTRAL = 0x0F

        /** Axis neutral value (stick centered) */
        const val AXIS_CENTER = 32768

        /** 16 位轴上限 */
        const val AXIS_MAX = 65535

        // 按钮位与 UI 侧的 GamepadButton 常量一致
        const val BUTTON_LT = 8
        const val BUTTON_RT = 9
    }
}
