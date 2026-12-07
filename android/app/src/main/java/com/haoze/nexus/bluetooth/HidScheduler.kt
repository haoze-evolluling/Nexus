package com.haoze.nexus.bluetooth

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

internal interface HidScheduler {
    fun now(): Long

    fun isOnSchedulerThread(): Boolean

    fun post(action: () -> Unit)

    fun postDelayed(delayMs: Long, token: Any, action: () -> Unit)

    fun cancel(token: Any)
}

internal class HandlerHidScheduler(private val handler: Handler) : HidScheduler {

    private val pending = HashMap<Any, Runnable>()

    override fun now(): Long = SystemClock.elapsedRealtime()

    override fun isOnSchedulerThread(): Boolean = Looper.myLooper() == handler.looper

    override fun post(action: () -> Unit) {
        if (isOnSchedulerThread()) {
            action()
        } else {
            handler.post(action)
        }
    }

    override fun postDelayed(delayMs: Long, token: Any, action: () -> Unit) {
        val runnable = Runnable {
            synchronized(pending) { pending.remove(token) }
            action()
        }
        synchronized(pending) {
            pending.remove(token)?.let { handler.removeCallbacks(it) }
            pending[token] = runnable
        }
        handler.postDelayed(runnable, delayMs.coerceAtLeast(0L))
    }

    override fun cancel(token: Any) {
        synchronized(pending) {
            pending.remove(token)?.let { handler.removeCallbacks(it) }
        }
    }
}
