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
        sync.onLocalSettings(pc.copy(port = 0), settings.copy(updatedAtMs = 101))
        assertEquals(1, sent.size)
        assertEquals(settings.toControl(), SettingsControl.decode(sent[0].bytes, sent[0].bytes.size))
        sync.onLocalSettings(pc, settings.copy(updatedAtMs = 102))
        assertEquals(2, sent.size)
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
