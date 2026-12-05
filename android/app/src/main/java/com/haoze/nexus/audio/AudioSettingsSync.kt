package com.haoze.nexus.audio

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** Coordinates one connected PC's version without changing local device identity. */
class AudioSettingsSync(
    private val send: (ByteArray, InetAddress, Int) -> Unit,
) {
    private var advertised = false
    private var current: AudioSettings? = null
    private var lastSent: AudioSettings? = null

    fun onLocalSettings(pc: ActivePc?, settings: AudioSettings) {
        if (settings != current) {
            current = settings
            lastSent = null
        }
        if (!advertised || pc == null || pc.port == 0 || settings == lastSent) return
        send(settings, pc.address, pc.port)
        lastSent = settings
    }

    fun onRemoteSettings(control: SettingsControl, address: InetAddress, port: Int) {
        val incoming = control.toAudioSettings()
        if (incoming == current) return
        current = incoming
        send(incoming, address, port)
        lastSent = incoming
    }

    fun setAdvertised(value: Boolean) {
        advertised = value
    }

    fun resetConnection() {
        current = null
        lastSent = null
    }

    private fun send(settings: AudioSettings, address: InetAddress, port: Int) {
        if (settings.updatedAtMs == 0L) return
        val bytes = SettingsControl(
            settings.initialBitrateKbps,
            settings.frameMs,
            settings.updatedAtMs,
            settings.settingsDeviceId,
        ).encode()
        send(bytes, address, port)
    }
}

fun DatagramSocket?.sendAudioSettings(bytes: ByteArray, address: InetAddress, port: Int) {
    if (this == null) return
    // UDP delivery is best-effort; duplicate versions are harmless.
    repeat(3) {
        runCatching { send(DatagramPacket(bytes, bytes.size, address, port)) }
    }
}
