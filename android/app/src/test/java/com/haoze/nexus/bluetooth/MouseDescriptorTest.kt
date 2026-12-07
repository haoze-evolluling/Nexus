package com.haoze.nexus.bluetooth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MouseDescriptorTest {

    @Test
    fun mouseTlcUsesLogicalCollectionsForWheelAndPan() {
        val descriptor = DescriptorCollection.KEYBOARD_MOUSE

        assertContainsSequence(
            descriptor,
            intArrayOf(0x09, 0x02, 0xA1, 0x01, 0x09, 0x02, 0xA1, 0x02, 0x85, 0x02, 0x09, 0x01, 0xA1, 0x00),
        )
        assertContainsSequence(
            descriptor,
            intArrayOf(0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x03, 0x81, 0x02),
        )
        assertContainsSequence(
            descriptor,
            intArrayOf(0x09, 0x30, 0x09, 0x31, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x02, 0x81, 0x06),
        )
        assertContainsSequence(descriptor, intArrayOf(0xA1, 0x02, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F))
        assertContainsSequence(descriptor, intArrayOf(0xA1, 0x02, 0x05, 0x0C, 0x0A, 0x38, 0x02))
    }

    @Test
    fun mouseReportCarriesFiveBytePayload() {
        val report = MouseReport()
        report.deltaX = 1.toByte()
        report.deltaY = (-1).toByte()
        report.wheel = 2.toByte()
        report.horizontalWheel = (-2).toByte()

        assertTrue(report.bytes.size == 6)
        assertTrue(report.bytes[0].toInt() == MouseReport.ID)
        assertTrue(report.bytes[2].toInt() == 1)
        assertTrue(report.bytes[3].toInt() == -1)
        assertTrue(report.bytes[4].toInt() == 2)
        assertTrue(report.bytes[5].toInt() == -2)
        assertFalse(report.bytes.copyOfRange(1, report.bytes.size).all { it.toInt() == 0 })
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
