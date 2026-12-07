package com.haoze.nexus.audio

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class AudioSettingsSync(
    private val send: (ByteArray, InetAddress, Int) -> Unit,
) {
    private var advertised = false
    private var current: AudioSettings? = null
    private var lastSent: AudioSettings? = null
    private var lastAddress: InetAddress? = null
    private var lastPort = 0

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

    @Synchronized
    fun onRemoteSettings(control: SettingsControl, address: InetAddress, port: Int) {
        val incoming = control.toAudioSettings()
        if (incoming.updatedAtMs == 0L) return
        val existing = current
        val winningSettings = when {
            existing == null || compareAudioSettings(incoming, existing) > 0 -> {
                current = incoming
                incoming
            }
            existing != incoming -> existing
            else -> return
        }
        lastSent = winningSettings
        lastAddress = address
        lastPort = port
        send(winningSettings, address, port)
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
        val bytes = settings.toControl().encode()
        send(bytes, address, port)
    }
}

fun DatagramSocket?.sendAudioSettings(bytes: ByteArray, address: InetAddress, port: Int) {
    if (this == null) return
    repeat(3) {
        runCatching { send(DatagramPacket(bytes, bytes.size, address, port)) }
    }
}
