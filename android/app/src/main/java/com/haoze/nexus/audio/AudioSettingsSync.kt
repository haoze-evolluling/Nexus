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
    private var lastAddress: InetAddress? = null
    private var lastPort = 0

    /**
     * Publishes the local version. The explicit [address]/[port] let the
     * heartbeat path repair the peer endpoint while [ActivePc.port] is still 0
     * (phone-initiated connections learn the desktop's sender socket there).
     * A packet is only resent after the version or the endpoint changes.
     */
    @Synchronized
    fun onLocalSettings(
        pc: ActivePc?,
        settings: AudioSettings,
        address: InetAddress? = null,
        port: Int = 0,
    ) {
        val pcPort = pc?.port ?: 0
        val targetAddress = when {
            address != null -> address
            pcPort != 0 -> pc?.address
            lastAddress != null -> lastAddress
            else -> pc?.address
        }
        val targetPort = when {
            address != null -> port
            pcPort != 0 -> pcPort
            else -> lastPort
        }
        if (settings != current) {
            current = settings
            lastSent = null
        }
        if (targetAddress != lastAddress || targetPort != lastPort) {
            lastAddress = targetAddress
            lastPort = targetPort
            lastSent = null
        }
        if (!advertised || targetAddress == null || targetPort == 0 || settings == lastSent) return
        send(settings, targetAddress, targetPort)
        lastSent = settings
    }

    /**
     * Accepts a peer version only when it is newer than ours, then echoes the
     * version that won so out-of-order/stale packets cannot roll us back.
     */
    @Synchronized
    fun onRemoteSettings(control: SettingsControl, address: InetAddress, port: Int) {
        val incoming = control.toAudioSettings()
        if (incoming.updatedAtMs == 0L) return
        val existing = current
        when {
            existing == null || compareAudioSettings(incoming, existing) > 0 -> {
                current = incoming
                lastSent = incoming
                lastAddress = address
                lastPort = port
                send(incoming, address, port)
            }
            existing != incoming -> {
                lastSent = existing
                lastAddress = address
                lastPort = port
                send(existing, address, port)
            }
        }
    }

    @Synchronized
    fun setAdvertised(value: Boolean) {
        advertised = value
    }

    @Synchronized
    fun resetConnection() {
        current = null
        lastSent = null
        lastAddress = null
        lastPort = 0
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
