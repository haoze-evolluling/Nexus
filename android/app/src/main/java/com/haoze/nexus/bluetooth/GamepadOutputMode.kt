package com.haoze.nexus.bluetooth

/** 手柄 D-Pad 与右摇杆的输出模式，偏好键与设置页、手柄顶栏共用。 */
const val GAMEPAD_OUTPUT_MODE_PREFERENCE = "gamepad_output_mode"

/**
 * 三种输出模式共用 Bluke 验证过的 19 键 / 5 轴描述符，切换时不需要重新注册或重新配对。
 *
 * - [NATIVE_HAT]：Windows / Linux 桌面游戏，D-Pad 走 HID Hat Switch。
 * - [ANDROID]：按键位重排为 Android Generic.kl 偏移。
 * 所有模式的右摇杆 X 同时输出到 Z/Rx、Y 输出到 Rz，兼容 Z/Rz 与 Rx/Rz 映射。
 * - [WEB_BUTTONS]：浏览器 Gamepad API 习惯，D-Pad 映射到按键 12–15，Hat 保持 Null。
 *
 * Web 模式的 D-Pad 位会覆盖同位置的 L3/R3；GUIDE 位于 bit 16，不受影响。
 */
enum class GamepadOutputMode(
    val preferenceValue: String,
    val label: String,
    val description: String,
) {
    NATIVE_HAT("native_hat", "Native", "Windows/Linux · standard HID hat"),
    ANDROID("android", "Android", "Android games · Z/Rz right stick"),
    WEB_BUTTONS("web_buttons", "Web", "Browser games · D-pad as buttons 12–15");

    fun next(): GamepadOutputMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromPreference(value: String?): GamepadOutputMode =
            entries.firstOrNull { it.preferenceValue == value } ?: NATIVE_HAT
    }
}

/** D-Pad 四位掩码（1=上、2=下、4=左、8=右）转 Bluke Hat Switch 值 0..7。 */
internal fun dpadMaskToHatSwitch(mask: Int): Int = when (mask and 0x0F) {
    0x01 -> 0
    0x09 -> 1
    0x08 -> 2
    0x0A -> 3
    0x02 -> 4
    0x06 -> 5
    0x04 -> 6
    0x05 -> 7
    else -> GamepadReport.HAT_NEUTRAL
}

/** 浏览器映射：上/下/左/右 → 按键位 12/13/14/15。 */
internal fun dpadMaskToButtonMask(mask: Int): Int = (mask and 0x0F) shl 12

// Canonical UI button indices -> Linux BTN_GAMEPAD offsets consumed by Android Generic.kl.
private val androidButtonIndices = intArrayOf(0, 1, 3, 4, 6, 7, 8, 9, 10, 11, 13, 14)

/** Android 模式按键重排：GUIDE 从 bit 16 移到 bit 12（BTN_MODE）。 */
internal fun androidGamepadButtonMask(buttonMask: Int): Int {
    var encoded = 0
    androidButtonIndices.forEachIndexed { source, destination ->
        if (buttonMask and (1 shl source) != 0) encoded = encoded or (1 shl destination)
    }
    if (buttonMask and (1 shl 16) != 0) encoded = encoded or (1 shl 12)
    // SHARE / TOUCHPAD 保留原位置，不伪造 Android 系统动作。
    return encoded or (buttonMask and ((1 shl 17) or (1 shl 18)))
}

/**
 * 按当前模式构建完整手柄报文。
 *
 * 所有按钮位沿用 Bluke 的 canonical 顺序（A=0、B=1、X=3、Y=4、LB=6、RB=7、
 * LT=8、RT=9、SELECT=10、START=11、L3=13、R3=14、GUIDE=16、SHARE=17、TOUCHPAD=18）。
 */
internal fun buildGamepadReport(
    buttonMask: Int,
    dpadMask: Int,
    leftX: Float,
    leftY: Float,
    rightX: Float,
    rightY: Float,
    mode: GamepadOutputMode = GamepadOutputMode.NATIVE_HAT,
): GamepadReport {
    val report = GamepadReport()
    report.buttonMask = when (mode) {
        GamepadOutputMode.NATIVE_HAT -> buttonMask
        GamepadOutputMode.ANDROID -> androidGamepadButtonMask(buttonMask)
        GamepadOutputMode.WEB_BUTTONS -> {
            // 只在 D-Pad 实际按下时覆盖对应按键位，避免误清 L3/R3。
            val dpadButtons = dpadMaskToButtonMask(dpadMask)
            (buttonMask and dpadButtons.inv()) or dpadButtons
        }
    }
    report.hatSwitch = when (mode) {
        GamepadOutputMode.NATIVE_HAT, GamepadOutputMode.ANDROID ->
            dpadMaskToHatSwitch(dpadMask)

        GamepadOutputMode.WEB_BUTTONS -> GamepadReport.HAT_NEUTRAL
    }

    report.leftX = axisToUnsigned(leftX)
    report.leftY = axisToUnsigned(leftY)
    report.rightX = axisToUnsigned(rightX)
    report.rightY = axisToUnsigned(rightY)
    // 映射软件可能使用 Z/Rz 或 Rx/Rz；X 同时输出，不能在桌面模式将 Rx 固定为中位。
    report.rightXMirror = axisToUnsigned(rightX)
    return report
}

private fun axisToUnsigned(value: Float): Int =
    (value.coerceIn(-1f, 1f) * 32767f + GamepadReport.AXIS_CENTER).toInt()
        .coerceIn(0, GamepadReport.AXIS_MAX)
