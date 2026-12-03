package com.haoze.nexus.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadOutputModeTest {

    @Test
    fun nativeModeUsesHatSwitchAndRzForRightStick() {
        val report = buildGamepadReport(
            buttonMask = (1 shl GamepadReport.BUTTON_LT),
            dpadMask = 0x09,
            leftX = 0f,
            leftY = 0f,
            rightX = 1f,
            rightY = -1f,
            mode = GamepadOutputMode.NATIVE_HAT,
        )

        assertEquals(1, report.hatSwitch)
        assertEquals(GamepadReport.AXIS_CENTER, report.leftX)
        assertEquals(GamepadReport.AXIS_MAX, report.rightX)
        assertEquals(1, report.rightY)
        assertEquals(GamepadReport.AXIS_MAX, report.rightXMirror)
        assertTrue(report.buttonMask and (1 shl GamepadReport.BUTTON_LT) != 0)
    }

    @Test
    fun webModeMapsDpadToButtonsAndNeutralHat() {
        val report = buildGamepadReport(
            buttonMask = 1 shl 16,
            dpadMask = 0x01,
            leftX = 0f,
            leftY = 0f,
            rightX = 0f,
            rightY = 0f,
            mode = GamepadOutputMode.WEB_BUTTONS,
        )

        assertEquals(GamepadReport.HAT_NEUTRAL, report.hatSwitch)
        // GUIDE 位于 bit 16，D-Pad 只覆盖 bit 12–15。
        assertTrue(report.buttonMask and (1 shl 16) != 0)
        assertTrue(report.buttonMask and (1 shl 12) != 0)
    }

    @Test
    fun webModeKeepsGuideWhenDpadIsNeutral() {
        val report = buildGamepadReport(
            buttonMask = 1 shl 16,
            dpadMask = 0,
            leftX = 0f,
            leftY = 0f,
            rightX = 0f,
            rightY = 0f,
            mode = GamepadOutputMode.WEB_BUTTONS,
        )

        assertEquals(1 shl 16, report.buttonMask)
        assertEquals(GamepadReport.HAT_NEUTRAL, report.hatSwitch)
    }

    @Test
    fun androidModeMirrorsRightStickAndMovesGuideToModeBit() {
        val report = buildGamepadReport(
            buttonMask = 1 shl 16,
            dpadMask = 0,
            leftX = 0f,
            leftY = 0f,
            rightX = 1f,
            rightY = -1f,
            mode = GamepadOutputMode.ANDROID,
        )

        assertEquals(1 shl 12, report.buttonMask)
        assertEquals(GamepadReport.AXIS_MAX, report.rightX)
        assertEquals(1, report.rightY)
        assertEquals(GamepadReport.AXIS_MAX, report.rightXMirror)
    }

    @Test
    fun webModeUsesStandardRightStickWithoutChangingDpadButtons() {
        val report = buildGamepadReport(
            buttonMask = 0,
            dpadMask = 0,
            leftX = 0f,
            leftY = 0f,
            rightX = -1f,
            rightY = 1f,
            mode = GamepadOutputMode.WEB_BUTTONS,
        )

        assertEquals(1, report.rightX)
        assertEquals(GamepadReport.AXIS_MAX, report.rightY)
        assertEquals(1, report.rightXMirror)
        assertEquals(0, report.buttonMask)
    }

    @Test
    fun dpadMaskMapsToAllEightHatDirections() {
        assertEquals(0, dpadMaskToHatSwitch(0x01))
        assertEquals(1, dpadMaskToHatSwitch(0x09))
        assertEquals(2, dpadMaskToHatSwitch(0x08))
        assertEquals(3, dpadMaskToHatSwitch(0x0A))
        assertEquals(4, dpadMaskToHatSwitch(0x02))
        assertEquals(5, dpadMaskToHatSwitch(0x06))
        assertEquals(6, dpadMaskToHatSwitch(0x04))
        assertEquals(7, dpadMaskToHatSwitch(0x05))
        assertEquals(GamepadReport.HAT_NEUTRAL, dpadMaskToHatSwitch(0))
    }

    @Test
    fun reportSupportsNineteenButtonsAndFifteenBytes() {
        val report = GamepadReport()
        report.buttonMask = 0x7FFFF

        assertEquals(0x7FFFF, report.buttonMask)
        assertEquals(15, report.bytes.size)
        assertEquals(GamepadReport.ID, report.bytes[0].toInt())
    }

    @Test
    fun outputModePreferenceRoundTrips() {
        assertEquals(
            GamepadOutputMode.ANDROID,
            GamepadOutputMode.fromPreference("android"),
        )
        assertEquals(
            GamepadOutputMode.NATIVE_HAT,
            GamepadOutputMode.fromPreference(null),
        )
        assertEquals(GamepadOutputMode.WEB_BUTTONS, GamepadOutputMode.ANDROID.next())
    }
}
