package com.haoze.nexus.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CustomSoundPackHelpersTest {

    @Test
    fun archivePathNormalizesSeparatorsAndKeepsRelativePaths() {
        assertEquals("audio/space.wav", validatedArchivePath("\\audio\\space.wav"))
        assertEquals("audio/space.wav", validatedArchivePath("/audio/space.wav"))
    }

    @Test
    fun archivePathRejectsTraversalAndDriveLetters() {
        assertThrows(IllegalArgumentException::class.java) {
            validatedArchivePath("../secret.wav")
        }
        assertThrows(IllegalArgumentException::class.java) {
            validatedArchivePath("audio/../../secret.wav")
        }
        assertThrows(IllegalArgumentException::class.java) {
            validatedArchivePath("C:\\secret.wav")
        }
    }

    @Test
    fun numberRangeExpandsInclusiveBounds() {
        assertEquals(
            listOf("press_1.wav", "press_2.wav", "press_3.wav"),
            expandNumberRange("press_{1-3}.wav"),
        )
        assertEquals(listOf("plain.wav"), expandNumberRange("plain.wav"))
    }

    @Test
    fun numberRangeRejectsExcessiveSpan() {
        assertThrows(IllegalArgumentException::class.java) {
            expandNumberRange("press_{1-100}.wav")
        }
    }

    @Test
    fun mechvibesCodesMatchHidUsage() {
        assertEquals(30, mechvibesKeyCodeForHid(0x04))
        assertEquals(57, mechvibesKeyCodeForHid(0x2C))
        assertEquals(59, mechvibesKeyCodeForHid(0x3A))
        assertEquals(29, mechvibesKeyCodeForHid(0xE0))
        assertEquals(null, mechvibesKeyCodeForHid(0x00))
    }

    @Test
    fun wavHeaderDescribesPcmSlices() {
        val pcm = ByteArray(8) { it.toByte() }
        val wav = pcm16WavBytes(
            pcm = pcm,
            offset = 0,
            length = pcm.size,
            sampleRate = 48_000,
            channelCount = 2,
        )
        val buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)

        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals(48_000, buffer.getInt(24))
        assertEquals(2, buffer.getShort(22).toInt())
        assertEquals(8, buffer.getInt(40))
        assertEquals(52, wav.size)
    }
}
