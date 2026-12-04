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

/** 发送器只负责组装报文，实际传输统一交给 [HidReportDispatcher]。 */
interface HidReportSink {
    fun send(reportId: Int, payload: ByteArray, label: String)
}

/**
 * 发送含 Report ID 首字节的完整 HID 报文。
 * Android 的 sendReport 会自行前置 Report ID，这里统一剥掉第 0 字节。
 */
internal fun HidReportSink.sendReport(reportId: Int, label: String, report: ByteArray) {
    send(reportId, report.copyOfRange(1, report.size), label)
}

internal fun interface HidReportEmitter {
    fun emit(hid: BluetoothHidDevice, host: BluetoothDevice, reportId: Int, payload: ByteArray): Boolean
}

/**
 * 串行化的 HID 报告发送器。
 *
 * Android 的 sendReport 是异步 Binder 调用，但从多个线程同时下发会让主机的报告顺序错乱。
 * 这里固定单线程按提交顺序发送，并用 epoch 标记当前链路：
 * 断开、切换身份或服务销毁时调用 [detach]，已在队列里的旧报告会被直接丢弃，
 * 避免"断开后仍把按键/摇杆状态发给旧主机"。
 */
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
            // 服务销毁与入队之间存在竞态，丢弃即可。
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
