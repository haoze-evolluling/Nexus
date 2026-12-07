package com.haoze.nexus.audio

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import java.net.InetAddress
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ConcurrentHashMap

data class ActivePc(
    val deviceId: String,
    val name: String,
    var address: InetAddress,
    var port: Int = 0,
    var nonce: Long = 0L,
)

data class PcAuthPrompt(
    val requestId: String,
    val deviceId: String,
    val name: String,
    val host: String,
    val createdAtMs: Long,
)

enum class CalibrationPhase { DETECT, CALCULATE, SYNC, DONE }

class UiMessage(val resId: Int, val args: Array<out Any>)

data class CalibrationState(
    val pcName: String,
    val phase: CalibrationPhase,
    val offsetMs: Long? = null,
    val rttMs: Long? = null,
)

enum class PeerCalibrationPhase { IDLE, REQUESTING, MEASURING, WAITING_TARGET, COMPLETE, FAILED }

data class PeerCalibrationState(
    val phase: PeerCalibrationPhase = PeerCalibrationPhase.IDLE,
    val offsetMs: Long? = null,
    val rttMs: Long? = null,
)

internal fun acceptsPeerCalibrationRequest(requestPcId: String, activePcId: String, activeOperation: Long): Boolean =
    requestPcId == activePcId && activeOperation == 0L

object ConnectionBus {
    val activePc = MutableStateFlow<ActivePc?>(null)
    val authPrompt = MutableStateFlow<PcAuthPrompt?>(null)

    val mode = MutableStateFlow(AudioMode.SPEAKER)

    val calibration = MutableStateFlow<CalibrationState?>(null)
    val peerCalibration = MutableStateFlow<Map<String, PeerCalibrationState>>(emptyMap())
    val peerCalibrationRequests = ConcurrentLinkedQueue<AndroidDevice>()
    val states = ConcurrentHashMap<String, MutableStateFlow<ConnectionState>>()
    val reconnectProgress = MutableStateFlow<Map<String, Pair<Int, Int>>>(emptyMap())
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)

    @Volatile
    var queuedSender: ActivePc? = null

    val decisions = ConcurrentLinkedQueue<Triple<String, Boolean, Boolean>>()

    val localDisconnects = ConcurrentLinkedQueue<String>()

    fun notify(resId: Int, vararg args: Any) {
        messages.tryEmit(UiMessage(resId, args))
    }

    fun stateOf(deviceId: String): MutableStateFlow<ConnectionState> =
        states.getOrPut(deviceId) {
            MutableStateFlow(if (activePc.value?.deviceId == deviceId) ConnectionState.CONNECTED else ConnectionState.IDLE)
        }

    fun setReconnectProgress(deviceId: String, attempt: Int, maxAttempts: Int) {
        reconnectProgress.value = reconnectProgress.value + (deviceId to (attempt to maxAttempts))
    }

    fun clearReconnectProgress(deviceId: String) {
        reconnectProgress.value = reconnectProgress.value - deviceId
    }

    fun transition(deviceId: String, event: ConnectionEvent): ConnectionState {
        val flow = stateOf(deviceId)
        synchronized(flow) {
            val next = nextConnectionState(flow.value, event)
            flow.value = next
            if (next != ConnectionState.RECONNECTING) {
                clearReconnectProgress(deviceId)
            }
            return next
        }
    }
}

