package com.haoze.nexus.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ConnectionProtocolTest {

    @Test
    fun testConnControlRoundTrip() {
        val original = ConnControl(
            kind = ConnControl.KIND_REQUEST,
            deviceId = "android-device-123",
            name = "Pixel Phone",
            nonce = 9876543210L
        )
        val encoded = original.encode()
        val decoded = ConnControl.decode(encoded, encoded.size)

        assertNotNull(decoded)
        assertEquals(ConnControl.KIND_REQUEST, decoded?.kind)
        assertEquals("android-device-123", decoded?.deviceId)
        assertEquals("Pixel Phone", decoded?.name)
        assertEquals(9876543210L, decoded?.nonce)
    }

    @Test
    fun testConnControlResponseRoundTrip() {
        val original = ConnControl(
            kind = ConnControl.KIND_RESPONSE,
            deviceId = "pc-uuid-42",
            allow = true,
            nonce = 123456789L
        )
        val encoded = original.encode()
        val decoded = ConnControl.decode(encoded, encoded.size)

        assertNotNull(decoded)
        assertEquals(ConnControl.KIND_RESPONSE, decoded?.kind)
        assertEquals("pc-uuid-42", decoded?.deviceId)
        assertTrue(decoded?.allow == true)
        assertEquals(123456789L, decoded?.nonce)
    }

    @Test
    fun testConnControlRejectsLegacyAndMissingNonce() {
        val nonce = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(12345L).array()
        val id = "device".toByteArray(Charsets.UTF_8)
        val name = "name".toByteArray(Charsets.UTF_8)

        val legacy = "SVCR".toByteArray(Charsets.UTF_8) + byteArrayOf(4, 1, 0, 0) + nonce + id + byteArrayOf(0) + name
        assertNull("Legacy SVCR magic must be rejected", ConnControl.decode(legacy, legacy.size))

        val noNonce = "NXCR".toByteArray(Charsets.UTF_8) + byteArrayOf(4, 1, 0, 0) + id + byteArrayOf(0) + name
        assertNull("Missing nonce datagram must be rejected", ConnControl.decode(noNonce, noNonce.size))
    }

    @Test
    fun testPacketsRejectLegacySvMagic() {
        val legacySettings = "SVCS".toByteArray() + byteArrayOf(4, 1, 0, 0) + ByteArray(32)
        assertNull("Legacy SVCS must be rejected", SettingsControl.decode(legacySettings, legacySettings.size))

        val legacyTimeSync = "SVTS".toByteArray() + byteArrayOf(4, 1, 0, 0) + ByteArray(32)
        assertNull("Legacy SVTS must be rejected", TimeSyncControl.decode(legacyTimeSync, legacyTimeSync.size))

        val legacyHeartbeat = "SVHB".toByteArray() + byteArrayOf(4, 1, 0, 0) + ByteArray(24)
        assertNull("Legacy SVHB must be rejected", HeartbeatControl.decode(legacyHeartbeat, legacyHeartbeat.size))

        val legacyCalibration = "SVAC".toByteArray() + byteArrayOf(4, 1, 0, 0) + ByteArray(40)
        assertNull("Legacy SVAC must be rejected", PeerCalibrationControl.decode(legacyCalibration, legacyCalibration.size))

        val legacyVoice = "SV01".toByteArray() + byteArrayOf(4, 1) + ByteArray(34)
        assertNull("Legacy SV01 must be rejected", NexusProtocol.decode(legacyVoice, legacyVoice.size))
    }

    @Test
    fun testSettingsControlSupportsLegacyAndSession() {
        val current = SettingsControl(192, 20, 1234L, "phone-1", 0x1234L)
        assertEquals(current, SettingsControl.decode(current.encode(), 40))
        val legacy = current.encode().also {
            it[5] = 1
            it[6] = 0
            it[7] = 0
        }
        assertEquals(0L, SettingsControl.decode(legacy, 40)?.session)
    }

    @Test
    fun testStateTransitionsOnDisconnect() {
        assertEquals(ConnectionState.IDLE, nextConnectionState(ConnectionState.CONNECTED, ConnectionEvent.LOCAL_DISCONNECT))
        assertEquals(ConnectionState.IDLE, nextConnectionState(ConnectionState.CONNECTED, ConnectionEvent.REMOTE_BYE))

        assertEquals(ConnectionState.RECONNECTING, nextConnectionState(ConnectionState.CONNECTED, ConnectionEvent.HEARTBEAT_TIMEOUT))

        assertEquals(ConnectionState.CONNECTED, nextConnectionState(ConnectionState.RECONNECTING, ConnectionEvent.AUTHORIZED))

        assertEquals(ConnectionState.FAILED, nextConnectionState(ConnectionState.RECONNECTING, ConnectionEvent.HANDSHAKE_TIMEOUT))
        assertEquals(ConnectionState.FAILED, nextConnectionState(ConnectionState.RECONNECTING, ConnectionEvent.DENIED))

        assertEquals(ConnectionState.IDLE, nextConnectionState(ConnectionState.RECONNECTING, ConnectionEvent.LOCAL_DISCONNECT))
    }
}
