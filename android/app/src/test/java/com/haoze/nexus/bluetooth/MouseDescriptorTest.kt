package com.haoze.nexus.bluetooth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 鼠标描述符结构守卫。
 *
 * Windows 的 HID 解析远比 Android 严格：按键/XY 必须留在 Pointer 物理集合内，
 * 滚轮与 AC Pan 需要各自独立的 Logical Collection。报文长度必须保持 5 字节
 * （按键 1 + X 1 + Y 1 + 滚轮 1 + AC Pan 1），与 [MouseReport] 严格对应。
 */
class MouseDescriptorTest {

    @Test
    fun mouseTlcUsesLogicalCollectionsForWheelAndPan() {
        val descriptor = DescriptorCollection.KEYBOARD_MOUSE

        // Application → Logical(Usage Mouse) → Report ID 2 → Physical(Usage Pointer)
        assertContainsSequence(
            descriptor,
            intArrayOf(0x09, 0x02, 0xA1, 0x01, 0x09, 0x02, 0xA1, 0x02, 0x85, 0x02, 0x09, 0x01, 0xA1, 0x00),
        )
        // 按键 3 位 + 5 位填充
        assertContainsSequence(
            descriptor,
            intArrayOf(0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x03, 0x81, 0x02),
        )
        // X / Y 相对位移
        assertContainsSequence(
            descriptor,
            intArrayOf(0x09, 0x30, 0x09, 0x31, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x02, 0x81, 0x06),
        )
        // 垂直滚轮独立 Logical Collection
        assertContainsSequence(descriptor, intArrayOf(0xA1, 0x02, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F))
        // AC Pan 独立 Logical Collection（Consumer 页）
        assertContainsSequence(descriptor, intArrayOf(0xA1, 0x02, 0x05, 0x0C, 0x0A, 0x38, 0x02))
    }

    @Test
    fun mouseReportCarriesFiveBytePayload() {
        // Report ID + 5 字节载荷（不含 ID）。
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
