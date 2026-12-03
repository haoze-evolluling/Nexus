package com.haoze.nexus.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadDescriptorTest {

    @Test
    fun keyboardProfileKeepsKeyboardAsFirstTopLevelCollection() {
        val descriptor = DescriptorCollection.KEYBOARD_MOUSE
        assertEquals(0x05, descriptor[0].toInt() and 0xFF)
        assertEquals(0x01, descriptor[1].toInt() and 0xFF)
        assertEquals(0x09, descriptor[2].toInt() and 0xFF)
        assertEquals(0x06, descriptor[3].toInt() and 0xFF)
    }

    @Test
    fun gamepadProfilePutsGamepadFirst() {
        val descriptor = DescriptorCollection.GAMEPAD
        assertEquals(0x05, descriptor[0].toInt() and 0xFF)
        assertEquals(0x01, descriptor[1].toInt() and 0xFF)
        assertEquals(0x09, descriptor[2].toInt() and 0xFF)
        assertEquals(0x05, descriptor[3].toInt() and 0xFF)
        assertNotEquals(
            DescriptorCollection.KEYBOARD_MOUSE.toList(),
            descriptor.toList(),
        )
    }

    @Test
    fun gamepadDescriptorDeclaresNineteenButtonsAndFiveAxes() {
        val descriptor = DescriptorCollection.GAMEPAD
        assertContainsSequence(descriptor, intArrayOf(0x29, 0x13))
        assertContainsSequence(descriptor, intArrayOf(0x95, 0x13))
        assertContainsSequence(descriptor, intArrayOf(0x95, 0x05))
        assertContainsSequence(descriptor, intArrayOf(0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35, 0x09, 0x33))
        assertContainsSequence(descriptor, intArrayOf(0x85, 0x04))
    }

    @Test
    fun reportMatchesDescriptorLayout() {
        assertEquals(19, GamepadReport.BUTTON_COUNT)
        assertEquals(15, GamepadReport.SIZE)
        assertEquals(0x0F, GamepadReport.HAT_NEUTRAL)
        val report = GamepadReport()
        report.hatSwitch = GamepadReport.HAT_NEUTRAL
        assertEquals(0x0F, report.bytes[4].toInt() and 0xFF)
    }

    private fun assertContainsSequence(bytes: ByteArray, sequence: IntArray) {
        val target = sequence.map { it.toByte() }
        assertTrue(
            "descriptor does not contain ${sequence.joinToString { "%02X".format(it) }}",
            (0..bytes.size - target.size).any { start ->
                target.indices.all { offset -> bytes[start + offset] == target[offset] }
            },
        )
    }
}
