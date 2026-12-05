package com.haoze.nexus.audio

import android.util.Log
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.security.SecureRandom

/**
 * 与电脑端控制端口之间的连接协商。请求通过临时 UDP socket 发送，
 * 每 1.5 秒重传一次直至超时，桌面端会按设备去重。
 */
class PcConnector {

    @Volatile private var activeSocket: DatagramSocket? = null

    /** 取消阻塞中的握手，防止旧重连任务稍后覆盖新连接。 */
    fun cancel() {
        activeSocket?.close()
        activeSocket = null
    }

    sealed interface ConnectResult {
        /** 对端同意，responderId 为电脑的设备标识。 */
        data class Accepted(val responderId: String, val nonce: Long, val verifiedHost: String = "") : ConnectResult
        data object Denied : ConnectResult
        data object Timeout : ConnectResult
    }

    fun request(
        pc: PcDevice,
        selfId: String,
        selfName: String,
        mode: AudioMode = ConnectionBus.mode.value,
        timeoutMs: Long = TransportTiming.HANDSHAKE_TIMEOUT_MS,
        manageState: Boolean = true,
    ): ConnectResult {
        if (manageState) {
            ConnectionBus.transition(pc.deviceId, ConnectionEvent.CONNECT)
        }
        val nonce = SecureRandom().nextLong().let { if (it == 0L) 1L else it }
        val payload = try {
            ConnControl(
                ConnControl.KIND_REQUEST,
                selfId,
                selfName,
                nonce = nonce,
                mode = mode.wire,
            ).encode()
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "invalid identity for connect request", e)
            if (manageState) {
                ConnectionBus.transition(pc.deviceId, ConnectionEvent.HANDSHAKE_TIMEOUT)
            }
            return ConnectResult.Timeout
        }
        DatagramSocket().use { socket ->
            activeSocket = socket
            try {
                socket.soTimeout = 200
                val target = InetSocketAddress(pc.host, pc.port)
                val started = System.nanoTime()
                var nextRetransmitNs = 0L
                val promptIndicationDelayNs = TransportTiming.PROMPT_INDICATION_DELAY_MS * 1_000_000L
                var promptIndicated = false
                val buf = ByteArray(128)
                while (System.nanoTime() - started < timeoutMs * 1_000_000L) {
                    val elapsed = System.nanoTime() - started
                    if (manageState && !promptIndicated && elapsed >= promptIndicationDelayNs) {
                        if (ConnectionBus.stateOf(pc.deviceId).value == ConnectionState.CONNECTING) {
                            ConnectionBus.transition(pc.deviceId, ConnectionEvent.REQUEST_RECEIVED)
                        }
                        promptIndicated = true
                    }
                    if (elapsed >= nextRetransmitNs) {
                        runCatching { socket.send(DatagramPacket(payload, payload.size, target)) }
                        nextRetransmitNs = elapsed + RETRANSMIT_INTERVAL_MS * 1_000_000L
                    }
                    val datagram = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(datagram)
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (e: SocketException) {
                        if (socket.isClosed) return ConnectResult.Timeout
                        throw e
                    }
                    val msg = ConnControl.decode(buf, datagram.length) ?: continue
                    if (msg.kind == ConnControl.KIND_RESPONSE) {
                        if (msg.nonce != nonce) continue
                        if (msg.deviceId != pc.deviceId) continue
                        val verifiedHost = datagram.address?.hostAddress ?: pc.host
                        return if (msg.allow) {
                            if (manageState) {
                                ConnectionBus.transition(pc.deviceId, ConnectionEvent.AUTHORIZED)
                            }
                            ConnectResult.Accepted(msg.deviceId, nonce, verifiedHost)
                        } else {
                            if (manageState) {
                                ConnectionBus.transition(pc.deviceId, ConnectionEvent.DENIED)
                            }
                            ConnectResult.Denied
                        }
                    }
                }
                if (manageState) {
                    ConnectionBus.transition(pc.deviceId, ConnectionEvent.HANDSHAKE_TIMEOUT)
                }
                return ConnectResult.Timeout
            } finally {
                if (activeSocket === socket) activeSocket = null
            }
        }
    }

    private companion object {
        const val TAG = "NexusPcConnector"
        const val RETRANSMIT_INTERVAL_MS = 1500
    }
}
