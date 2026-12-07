package com.haoze.nexus.bluetooth

import android.os.Handler
import android.util.Log

class HidReconnectManager {

    companion object {
        private const val TAG = "HidReconnectManager"
        const val MAX_RECONNECT_RETRIES = 5
        const val RECONNECT_BASE_DELAY_MS = 2_000L
        const val RECONNECT_MAX_DELAY_MS = 30_000L
        private const val RECONNECT_THROTTLE_MS = 2_000L
    }

    var reconnectRetryCount: Int = 0
        private set

    @Volatile
    var lastReconnectAttempt: Long = 0
        private set

    fun resetReconnect() {
        reconnectRetryCount = 0
        lastReconnectAttempt = 0
    }

    fun decrementReconnectRetryCount() {
        reconnectRetryCount = maxOf(0, reconnectRetryCount - 1)
    }

    fun scheduleReconnect(
        handler: Handler,
        address: String,
        onReconnect: () -> Unit
    ): Boolean {
        if (reconnectRetryCount >= MAX_RECONNECT_RETRIES) {
            Log.w(TAG, "Reconnect retries exhausted ($MAX_RECONNECT_RETRIES) for $address")
            return false
        }

        val delay = minOf(
            RECONNECT_BASE_DELAY_MS * (1L shl reconnectRetryCount),
            RECONNECT_MAX_DELAY_MS
        )
        reconnectRetryCount++
        Log.d(TAG, "Scheduling reconnect attempt $reconnectRetryCount/$MAX_RECONNECT_RETRIES to $address in ${delay}ms")
        handler.postDelayed(onReconnect, delay)
        return true
    }

    fun checkAndRecordReconnectAttempt(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastReconnectAttempt < RECONNECT_THROTTLE_MS) return false
        lastReconnectAttempt = now
        return true
    }
}
