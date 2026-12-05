package com.haoze.nexus.audio

import android.content.Context
import com.haoze.nexus.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.InetAddress

/**
 * Manages exponential backoff auto-reconnection attempts to a disconnected PC.
 */
class AudioAutoReconnectManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val getSelfId: () -> String,
    private val isStopRequested: () -> Boolean
) {
    private var reconnectJob: Job? = null
    @Volatile private var activeConnector: PcConnector? = null

    fun startAutoReconnect(pc: PcDevice) {
        reconnectJob?.cancel()
        activeConnector?.cancel()
        val connector = PcConnector()
        activeConnector = connector
        reconnectJob = scope.launch {
            val delays = TransportTiming.RECONNECT_BACKOFF_DELAYS_MS
            val maxAttempts = delays.size
            val selfId = getSelfId()
            val selfName = DeviceIdentity.friendlyName(context)

            try {
                for (attempt in 1..maxAttempts) {
                    if (!isActive || isStopRequested()) break
                    ConnectionBus.setReconnectProgress(pc.deviceId, attempt, maxAttempts)
                    ConnectionBus.notify(R.string.msg_reconnecting, pc.name)
                    delay(delays[attempt - 1])
                    if (!isActive || isStopRequested()) break

                    if (ConnectionBus.stateOf(pc.deviceId).value != ConnectionState.RECONNECTING) break

                    val result = connector.request(pc, selfId, selfName, timeoutMs = 4_000L, manageState = false)
                    if (!isActive || isStopRequested()) return@launch
                    if (result is PcConnector.ConnectResult.Accepted) {
                        if (ConnectionBus.stateOf(pc.deviceId).value != ConnectionState.RECONNECTING) return@launch
                        val actualHost = result.verifiedHost.ifEmpty { pc.host }
                        ConnectionBus.queuedSender = ActivePc(
                            pc.deviceId,
                            pc.name,
                            InetAddress.getByName(actualHost),
                            nonce = result.nonce
                        )
                        ConnectionBus.clearReconnectProgress(pc.deviceId)
                        ConnectionBus.transition(pc.deviceId, ConnectionEvent.AUTHORIZED)
                        ConnectionBus.notify(R.string.msg_reconnected, pc.name)
                        return@launch
                    } else if (result is PcConnector.ConnectResult.Denied) {
                        ConnectionBus.clearReconnectProgress(pc.deviceId)
                        ConnectionBus.transition(pc.deviceId, ConnectionEvent.DENIED)
                        return@launch
                    }
                }
                if (!isActive || isStopRequested()) return@launch
                ConnectionBus.clearReconnectProgress(pc.deviceId)
                ConnectionBus.transition(pc.deviceId, ConnectionEvent.HANDSHAKE_TIMEOUT)
                ConnectionBus.notify(R.string.msg_reconnect_failed, pc.name)
            } finally {
                if (activeConnector === connector) activeConnector = null
            }
        }
    }

    fun cancelAutoReconnect(deviceId: String) {
        reconnectJob?.cancel()
        reconnectJob = null
        activeConnector?.cancel()
        activeConnector = null
        ConnectionBus.clearReconnectProgress(deviceId)
    }

    fun cancelAll() {
        reconnectJob?.cancel()
        reconnectJob = null
        activeConnector?.cancel()
        activeConnector = null
    }
}
