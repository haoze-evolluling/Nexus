package com.haoze.nexus.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.haoze.nexus.R
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** 接收循环写入、麦克风线程读取的上行目标（电脑发送 socket 的地址与端口）。 */
class MicUplinkTransport {
    @Volatile private var socket: DatagramSocket? = null
    @Volatile private var target: InetSocketAddress? = null
    private val generationCounter = AtomicInteger(0)

    val generation: Int get() = generationCounter.get()

    fun attach(socket: DatagramSocket?) {
        this.socket = socket
        generationCounter.incrementAndGet()
    }

    fun detach() {
        socket = null
        target = null
        generationCounter.incrementAndGet()
    }

    fun update(address: InetAddress, port: Int) {
        if (port <= 0) return
        val next = InetSocketAddress(address, port)
        if (target == next) return
        target = next
        generationCounter.incrementAndGet()
    }

    fun clearTarget() {
        target = null
        generationCounter.incrementAndGet()
    }

    fun hasTarget(): Boolean = socket != null && target != null

    fun send(bytes: ByteArray): Boolean {
        val socket = this.socket ?: return false
        val target = this.target ?: return false
        return try {
            socket.send(DatagramPacket(bytes, bytes.size, target.address, target.port))
            true
        } catch (e: Exception) {
            false
        }
    }
}

/**
 * Captures the phone microphone, encodes 20 ms mono Opus frames with the
 * already-vendored native encoder and sends them back on the active session's
 * UDP socket. AEC/NS are requested best-effort; the UI still advises
 * headphones because media playback is not always part of the AEC reference.
 */
class AudioMicUplink(
    private val context: Context,
    private val transport: MicUplinkTransport,
    private val onStopped: () -> Unit,
) {
    private companion object {
        const val TAG = "NexusMicUplink"
        const val SAMPLE_RATE = 48_000
        const val FRAME_SAMPLES = 960
        const val BYTES_PER_SAMPLE = 2
    }

    @Volatile private var running = false
    private val finished = AtomicBoolean(false)
    private var record: AudioRecord? = null
    private var encoderHandle = 0L
    private var worker: Thread? = null
    private var aec: AcousticEchoCanceler? = null
    private var noise: NoiseSuppressor? = null
    private var gain: AutomaticGainControl? = null

    private val sessionId = SecureRandom().nextLong().and(0xffffffffL).let { if (it == 0L) 1L else it }

    fun start(): Boolean {
        if (running) return true
        finished.set(false)
        val handle = OpusNative.createEncoder(
            SAMPLE_RATE,
            MicUplinkPacket.CHANNELS,
            MicUplinkPacket.BITRATE,
            OpusNative.APPLICATION_VOIP,
        )
        if (handle == 0L) {
            fail(R.string.mic_uplink_start_failed)
            return false
        }
        val recorder = createRecord() ?: run {
            OpusNative.destroyEncoder(handle)
            fail(R.string.mic_uplink_start_failed)
            return false
        }
        encoderHandle = handle
        record = recorder
        enableEffects(recorder)
        val started = runCatching { recorder.startRecording() }.isSuccess &&
            recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING
        if (!started) {
            finish()
            fail(R.string.mic_uplink_start_failed)
            return false
        }
        running = true
        MicUplinkBus.errorRes.value = null
        MicUplinkBus.active.value = true
        worker = thread(name = "nexus-mic-uplink", priority = Process.THREAD_PRIORITY_AUDIO) {
            loop(recorder)
        }
        return true
    }

    fun stop() {
        if (!running && record == null) return
        running = false
        runCatching { record?.stop() }
        val current = worker
        if (current != null && current != Thread.currentThread()) {
            runCatching { current.join(1_500) }
        }
        finish()
    }

    private fun createRecord(): AudioRecord? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = maxOf(minBuffer, FRAME_SAMPLES * BYTES_PER_SAMPLE * 8)
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) {
            val recorder = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            }.getOrNull()
            if (recorder != null && recorder.state == AudioRecord.STATE_INITIALIZED) {
                return recorder
            }
            recorder?.release()
        }
        return null
    }

    private fun enableEffects(recorder: AudioRecord) {
        aec = runCatching {
            AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                enabled = AcousticEchoCanceler.isAvailable()
            }
        }.getOrNull()
        noise = runCatching {
            NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                enabled = NoiseSuppressor.isAvailable()
            }
        }.getOrNull()
        // 没有电脑端 AGC 处理链时，手机侧自动增益能让小声说话也保持可用；
        // 部分机型没有该效果，失败不影响采集。
        gain = runCatching {
            AutomaticGainControl.create(recorder.audioSessionId)?.apply {
                enabled = AutomaticGainControl.isAvailable()
            }
        }.getOrNull()
    }

    private fun loop(recorder: AudioRecord) {
        val samples = ShortArray(FRAME_SAMPLES)
        var sequence = 0L
        var sentGeneration = -1
        var filled = 0
        var lastDataMs = SystemClock.elapsedRealtime()
        try {
            while (running) {
                // 非阻塞读取让停止操作不被 AudioRecord 的原生阻塞拖住；没有
                // 数据时短暂休眠，并用 5 秒无数据判定采集卡死。
                val read = recorder.read(
                    samples,
                    filled,
                    FRAME_SAMPLES - filled,
                    AudioRecord.READ_NON_BLOCKING,
                )
                if (read < 0) {
                    if (running) MicUplinkBus.errorRes.value = R.string.mic_uplink_failed
                    break
                }
                if (read == 0) {
                    if (SystemClock.elapsedRealtime() - lastDataMs > 5_000) {
                        if (running) MicUplinkBus.errorRes.value = R.string.mic_uplink_failed
                        break
                    }
                    Thread.sleep(2)
                    continue
                }
                lastDataMs = SystemClock.elapsedRealtime()
                filled += read
                if (filled < FRAME_SAMPLES) continue
                filled = 0
                if (!transport.hasTarget()) {
                    sentGeneration = -1
                    continue
                }
                val generation = transport.generation
                if (generation != sentGeneration) {
                    repeat(2) { transport.send(MicUplinkPacket.encodeStart(sessionId)) }
                    sentGeneration = generation
                }
                val opus = OpusNative.encode(
                    encoderHandle,
                    pcm16le(samples),
                    FRAME_SAMPLES,
                    MicUplinkPacket.CHANNELS,
                ) ?: continue
                val packet = MicUplinkPacket.encodeAudio(
                    sessionId,
                    sequence++,
                    System.nanoTime(),
                    opus,
                )
                transport.send(packet)
            }
        } catch (e: Exception) {
            if (running) Log.w(TAG, "microphone uplink stopped unexpectedly", e)
        } finally {
            if (transport.hasTarget()) {
                repeat(2) { transport.send(MicUplinkPacket.encodeStop(sessionId)) }
            }
            finish()
        }
    }

    private fun pcm16le(samples: ShortArray): ByteArray {
        val out = ByteArray(samples.size * BYTES_PER_SAMPLE)
        var index = 0
        for (sample in samples) {
            val value = sample.toInt()
            out[index++] = value.toByte()
            out[index++] = (value shr 8).toByte()
        }
        return out
    }

    private fun finish() {
        if (!finished.compareAndSet(false, true)) return
        running = false
        aec?.release()
        aec = null
        noise?.release()
        noise = null
        gain?.release()
        gain = null
        runCatching { record?.stop() }
        runCatching { record?.release() }
        record = null
        if (encoderHandle != 0L) {
            OpusNative.destroyEncoder(encoderHandle)
            encoderHandle = 0L
        }
        MicUplinkBus.active.value = false
        onStopped()
    }

    private fun fail(resId: Int) {
        MicUplinkBus.errorRes.value = resId
        MicUplinkBus.active.value = false
    }
}

/**
 * Owns the capture instance plus the microphone foreground-service type and a
 * partial wake lock. The receive loop feeds it the PC sender endpoint.
 */
class AudioMicUplinkManager(
    private val context: Context,
    val transport: MicUplinkTransport,
    private val onForegroundChanged: (Boolean) -> Unit,
) {
    companion object {
        const val ACTION_MIC_ON = "com.haoze.nexus.audio.action.MIC_ON"
        const val ACTION_MIC_OFF = "com.haoze.nexus.audio.action.MIC_OFF"
        private const val TAG = "NexusMicManager"
    }

    private val lock = Any()

    /**
     * Serialises start/stop so a rapid toggle cannot leave capture running
     * after the manager has already forgotten about it. The lock is held while
     * joining the capture thread, but the completion callback only needs
     * [lock], so there is no lock-order cycle.
     */
    private val operations = Any()
    private var uplink: AudioMicUplink? = null
    private var wakeLock: PowerManager.WakeLock? = null

    fun start(): Boolean = synchronized(operations) {
        synchronized(lock) {
            if (uplink != null) return true
        }
        if (!AudioPermissions.hasRecordAudioPermission(context)) {
            MicUplinkBus.errorRes.value = R.string.mic_uplink_permission_required
            return false
        }
        val powerManager = context.getSystemService(PowerManager::class.java)
        val lockHandle = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Nexus:microphone",
        ).apply {
            setReferenceCounted(false)
            // 会话结束时一定会释放；超时只是兜底，避免服务异常退出后长期耗电。
            acquire(8 * 60 * 60 * 1000L)
        }
        synchronized(lock) { wakeLock = lockHandle }
        val foregroundReady = runCatching { onForegroundChanged(true) }.isSuccess
        if (!foregroundReady) {
            releaseWakeLock()
            MicUplinkBus.errorRes.value = R.string.mic_uplink_start_failed
            return false
        }
        val next = AudioMicUplink(context, transport) { handleStopped() }
        synchronized(lock) { uplink = next }
        if (!next.start()) {
            synchronized(lock) { if (uplink === next) uplink = null }
            releaseWakeLock()
            runCatching { onForegroundChanged(false) }
            return false
        }
        Log.i(TAG, "microphone uplink started")
        true
    }

    fun stop() = synchronized(operations) {
        val current = synchronized(lock) {
            val value = uplink
            uplink = null
            value
        }
        current?.stop()
        releaseWakeLock()
        runCatching { onForegroundChanged(false) }
        MicUplinkBus.active.value = false
    }

    fun onSessionReset() {
        stop()
        transport.clearTarget()
    }

    fun isActive(): Boolean = synchronized(lock) { uplink != null } && MicUplinkBus.active.value

    private fun handleStopped() {
        val present = synchronized(lock) {
            val value = uplink != null
            uplink = null
            value
        }
        if (!present) return
        releaseWakeLock()
        runCatching { onForegroundChanged(false) }
        MicUplinkBus.active.value = false
    }

    private fun releaseWakeLock() {
        val handle = synchronized(lock) {
            val value = wakeLock
            wakeLock = null
            value
        }
        runCatching {
            if (handle?.isHeld == true) handle.release()
        }
    }
}
