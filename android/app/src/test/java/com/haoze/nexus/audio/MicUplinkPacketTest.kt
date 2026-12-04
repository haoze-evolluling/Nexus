package com.haoze.nexus.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MicUplinkPacketTest {

    @Test
    fun audioFrameMatchesUplinkHeader() {
        val opus = byteArrayOf(1, 2, 3, 4, 5)
        val packet = MicUplinkPacket.encodeAudio(
            session = 0x01020304L,
            sequence = 42L,
            timestampNs = 99L,
            opus = opus,
        )
        val buffer = ByteBuffer.wrap(packet).order(ByteOrder.BIG_ENDIAN)

        assertEquals("NX01", packet.copyOfRange(0, 4).decodeToString())
        assertEquals(NexusProtocol.version, packet[4].toInt())
        assertEquals(NexusProtocol.codecOpus, packet[5].toInt())
        assertEquals(MicUplinkPacket.SAMPLE_RATE, buffer.getInt(6))
        assertEquals(MicUplinkPacket.CHANNELS, packet[10].toInt())
        assertEquals(MicUplinkPacket.BITRATE, buffer.getInt(12))
        assertEquals(0x01020304, buffer.getInt(16))
        assertEquals(42, buffer.getInt(20))
        assertEquals(opus.size, buffer.getShort(24).toInt())
        assertEquals(MicUplinkPacket.FRAME_MS, buffer.getShort(26).toInt())
        assertTrue(packet[28].toInt() and 4 != 0)
        assertEquals(99L, buffer.getLong(32))
        assertEquals(40 + opus.size, packet.size)
        assertTrue(packet.copyOfRange(40, packet.size).contentEquals(opus))
    }

    @Test
    fun controlAnnouncesSession() {
        val start = MicUplinkPacket.encodeStart(0x01020304L)
        assertEquals(32, start.size)
        assertEquals("NXMU", start.copyOfRange(0, 4).decodeToString())
        assertEquals(NexusProtocol.version, start[4].toInt())
        assertEquals(1, start[5].toInt())
        assertEquals(0x01020304, ByteBuffer.wrap(start).order(ByteOrder.BIG_ENDIAN).getInt(8))

        val stop = MicUplinkPacket.encodeStop(0x01020304L)
        assertEquals(2, stop[5].toInt())
    }
}
