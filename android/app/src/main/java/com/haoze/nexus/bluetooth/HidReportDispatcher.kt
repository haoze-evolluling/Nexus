package com.haoze.nexus.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.os.Process
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicLong

interface HidReportSink {
    fun send(reportId: Int, payload: ByteArray, label: String)
}

internal fun HidReportSink.sendReport(reportId: Int, label: String, report: ByteArray) {
    send(reportId, report.copyOfRange(1, report.size), label)
}

internal fun interface HidReportEmitter {
    fun emit(hid: BluetoothHidDevice, host: BluetoothDevice, reportId: Int, payload: ByteArray): Boolean
}

@SuppressLint("MissingPermission")
internal class HidReportDispatcher(
    private val onSendError: (String) -> Unit,
    private val executor: Executor = newReportExecutor(),
    private val emitter: HidReportEmitter = HidReportEmitter { hid, host, reportId, payload ->
        hid.sendReport(host, reportId, payload)
    },
) : HidReportSink {

    private data class Target(
        val hid: BluetoothHidDevice,
        val host: BluetoothDevice,
        val epoch: Long,
    )

    private val epoch = AtomicLong()
    private val lock = Any()

    @Volatile
    private var target: Target? = null

    fun attach(hid: BluetoothHidDevice, host: BluetoothDevice) {
        synchronized(lock) {
            target = Target(hid, host, epoch.incrementAndGet())
        }
    }

    fun detach() {
        synchronized(lock) {
            epoch.incrementAndGet()
            target = null
        }
    }

    override fun send(reportId: Int, payload: ByteArray, label: String) {
        val current = synchronized(lock) { target } ?: return
        try {
            executor.execute {
                val stale = synchronized(lock) {
                    target !== current || current.epoch != epoch.get()
                }
                if (stale) return@execute
                val accepted = runCatching {
                    emitter.emit(current.hid, current.host, reportId, payload)
                }.getOrDefault(false)
                if (!accepted) onSendError("$label report send failed")
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    fun shutdown() {
        detach()
        (executor as? ExecutorService)?.shutdownNow()
    }

    internal companion object {
        private fun newReportExecutor(): Executor = Executors.newSingleThreadExecutor { runnable ->
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_FOREGROUND)
                runnable.run()
            }, "hid-report-sender")
        }
    }
}

internal object HidReportLabels {
    const val KEYBOARD = "Keyboard"
    const val MOUSE = "Mouse"
    const val GAMEPAD = "Gamepad"
    const val CONSUMER = "Consumer"
}
