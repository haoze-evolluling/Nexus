package com.haoze.nexus.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class AudioSettingsSyncTest {
    private data class Sent(val bytes: ByteArray, val address: InetAddress, val port: Int)

    private val address = InetAddress.getLoopbackAddress()
    private val settings = AudioSettings(128, 10, 100, "phone-1")

    @Test
    fun sendsOnlyNewLocalVersions() {
        val sent = mutableListOf<Sent>()
        val sync = AudioSettingsSync { bytes, target, port -> sent += Sent(bytes, target, port) }
        val pc = ActivePc("pc-1", "PC", address, 12345)
        sync.onLocalSettings(pc, settings)
        assertEquals(0, sent.size)
        sync.setAdvertised(true)
        sync.onLocalSettings(pc, settings)
        sync.onLocalSettings(pc, settings)
        assertEquals(1, sent.size)
        assertEquals(settings.toControl(), SettingsControl.decode(sent[0].bytes, sent[0].bytes.size))

        val updated = settings.copy(updatedAtMs = 101)
        sync.onLocalSettings(pc.copy(port = 0), updated)
        assertEquals(2, sent.size)
        assertEquals(address, sent[1].address)
        assertEquals(pc.port, sent[1].port)
        assertEquals(updated.toControl(), SettingsControl.decode(sent[1].bytes, sent[1].bytes.size))
        sync.onLocalSettings(pc.copy(port = 0), updated)
        assertEquals(2, sent.size)

        val newest = settings.copy(updatedAtMs = 102)
        sync.onLocalSettings(pc, newest)
        assertEquals(3, sent.size)
        assertEquals(newest.toControl(), SettingsControl.decode(sent[2].bytes, sent[2].bytes.size))
    }

    @Test
    fun doesNotSendWithoutKnownEndpoint() {
        val sent = mutableListOf<Sent>()
        val sync = AudioSettingsSync { bytes, target, port -> sent += Sent(bytes, target, port) }
        val pc = ActivePc("pc-1", "PC", address, 0)
        sync.setAdvertised(true)

        sync.onLocalSettings(null, settings)
        sync.onLocalSettings(pc, settings)
        sync.onLocalSettings(pc, settings.copy(updatedAtMs = 101))

        assertEquals(0, sent.size)
    }

    @Test
    fun learnsHeartbeatEndpointAndDoesNotResendRepeatedVersion() {
        val sent = mutableListOf<Sent>()
        val sync = AudioSettingsSync { bytes, target, port -> sent += Sent(bytes, target, port) }
        val pc = ActivePc("pc-1", "PC", address, 0)
        sync.setAdvertised(true)
        sync.onLocalSettings(pc, settings)
        assertEquals(0, sent.size)

        sync.onLocalSettings(pc, settings, address, 12345)
        sync.onLocalSettings(pc, settings, address, 12345)
        sync.onLocalSettings(pc, settings)
        assertEquals(1, sent.size)
        assertEquals(address, sent[0].address)
        assertEquals(12345, sent[0].port)
        assertEquals(settings.toControl(), SettingsControl.decode(sent[0].bytes, sent[0].bytes.size))

        val updated = settings.copy(updatedAtMs = 101)
        sync.onLocalSettings(pc, updated)
        assertEquals(2, sent.size)
        assertEquals(address, sent[1].address)
        assertEquals(12345, sent[1].port)
        assertEquals(updated.toControl(), SettingsControl.decode(sent[1].bytes, sent[1].bytes.size))
    }

    @Test
    fun resendsSameVersionWhenEndpointChanges() {
        val sent = mutableListOf<Sent>()
        val sync = AudioSettingsSync { bytes, target, port -> sent += Sent(bytes, target, port) }
        val pc = ActivePc("pc-1", "PC", address, 0)
        val newAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 2))
        sync.setAdvertised(true)

        sync.onLocalSettings(pc, settings, address, 12345)
        sync.onLocalSettings(pc, settings, address, 12346)
        assertEquals(2, sent.size)
        assertEquals(address, sent[1].address)
        assertEquals(12346, sent[1].port)

        sync.onLocalSettings(pc, settings, newAddress, 12346)
        sync.onLocalSettings(pc, settings, newAddress, 12346)
        assertEquals(3, sent.size)
        assertEquals(newAddress, sent[2].address)
        assertEquals(12346, sent[2].port)
        sent.forEach {
            assertEquals(settings.toControl(), SettingsControl.decode(it.bytes, it.bytes.size))
        }
    }

    @Test
    fun resetDiscardsCachedEndpointAndAllowsSameVersionToBeSentAgain() {
        val sent = mutableListOf<Sent>()
        val sync = AudioSettingsSync { bytes, target, port -> sent += Sent(bytes, target, port) }
        val pc = ActivePc("pc-1", "PC", address, 0)
        sync.setAdvertised(true)
        sync.onLocalSettings(pc, settings, address, 12345)
        assertEquals(1, sent.size)

        sync.resetConnection()
        sync.onLocalSettings(null, settings)
        sync.onLocalSettings(pc, settings)
        assertEquals(1, sent.size)

        sync.onLocalSettings(pc, settings, address, 23456)
        assertEquals(2, sent.size)
        assertEquals(address, sent[1].address)
        assertEquals(23456, sent[1].port)
        assertEquals(settings.toControl(), SettingsControl.decode(sent[1].bytes, sent[1].bytes.size))
    }

    @Test
    fun echoesRemoteVersionAndResetsAfterDisconnect() {
        val sent = mutableListOf<Sent>()
        val sync = AudioSettingsSync { bytes, target, port -> sent += Sent(bytes, target, port) }
        val pc = ActivePc("pc-1", "PC", address, 12345)
        val control = SettingsControl(192, 20, 200, "pc-1")
        sync.onRemoteSettings(control, address, 12345)
        assertEquals(1, sent.size)
        assertEquals(control, SettingsControl.decode(sent[0].bytes, sent[0].bytes.size))
        // A local write of the same settings must not change the version author.
        sync.onLocalSettings(pc, control.toAudioSettings())
        assertEquals(1, sent.size)
        sync.resetConnection()
        sync.onRemoteSettings(control, address, 12345)
        assertEquals(2, sent.size)
    }

    @Test
    fun sendsRedundantPacketsOverUdp() {
        val receiver = DatagramSocket(0, address)
        receiver.soTimeout = 1000
        val sender = DatagramSocket()
        val settings = AudioSettings(96, 20, 300, "phone-1")
        sender.sendAudioSettings(
            SettingsControl(settings.initialBitrateKbps, settings.frameMs, settings.updatedAtMs, settings.settingsDeviceId).encode(),
            address,
            receiver.localPort,
        )
        repeat(3) {
            val packet = DatagramPacket(ByteArray(40), 40)
            receiver.receive(packet)
            assertEquals(settings.toControl(), SettingsControl.decode(packet.data, packet.length))
        }
        sender.close()
        receiver.close()
    }
}
