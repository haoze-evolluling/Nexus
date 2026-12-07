package com.haoze.nexus.bluetooth

const val GAMEPAD_OUTPUT_MODE_PREFERENCE = "gamepad_output_mode"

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

internal fun dpadMaskToButtonMask(mask: Int): Int = (mask and 0x0F) shl 12

private val androidButtonIndices = intArrayOf(0, 1, 3, 4, 6, 7, 8, 9, 10, 11, 13, 14)

internal fun androidGamepadButtonMask(buttonMask: Int): Int {
    var encoded = 0
    androidButtonIndices.forEachIndexed { source, destination ->
        if (buttonMask and (1 shl source) != 0) encoded = encoded or (1 shl destination)
    }
    if (buttonMask and (1 shl 16) != 0) encoded = encoded or (1 shl 12)
    return encoded or (buttonMask and ((1 shl 17) or (1 shl 18)))
}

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
    report.rightXMirror = axisToUnsigned(rightX)
    return report
}

private fun axisToUnsigned(value: Float): Int =
    (value.coerceIn(-1f, 1f) * 32767f + GamepadReport.AXIS_CENTER).toInt()
        .coerceIn(0, GamepadReport.AXIS_MAX)
