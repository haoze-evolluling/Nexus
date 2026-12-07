package com.haoze.nexus.audio

import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.ArrayBlockingQueue
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.min

class SynchronizedPlayer(
    private var track: AudioTrack,
    private val trackFactory: (() -> AudioTrack)? = null,
    val latencyBudgetNs: Long = 150_000_000L,
    private val nowNs: () -> Long = System::nanoTime,
) {
    class Frame(val pcm: ByteArray, val tsNs: Long)

    private val queue = ArrayBlockingQueue<Frame>(QUEUE_CAPACITY)

    @Volatile private var closed = false
    @Volatile private var mapToLocal: ((Long) -> Long?)? = null
    private var worker: Thread? = null

    private var latenessEmaNs = 0.0
    private var playbackRate = NOMINAL_RATE
    private var nextRateCheckNs = 0L
    var droppedLateFrames = 0L
        private set

    @Volatile var playedFrames = 0L
        private set

    fun start() {
        if (worker != null) return
        worker = thread(name = "nexus-player") { runLoop() }
    }

    fun setClock(fn: (Long) -> Long?) {
        mapToLocal = fn
    }

    fun offer(pcm: ByteArray, tsNs: Long): Boolean = queue.offer(Frame(pcm, tsNs))

    fun backlogFrames(): Int = queue.size

    fun close() {
        closed = true
        worker?.interrupt()
    }

    fun resetForSession() {
        queue.clear()
        playedFrames = 0L
        latenessEmaNs = 0.0
        playbackRate = NOMINAL_RATE
        nextRateCheckNs = 0L
        runCatching {
            track.pause()
            track.flush()
            track.play()
        }.onFailure { Log.w(TAG, "AudioTrack reset failed", it) }
    }

    private fun runLoop() {
        while (!closed && !Thread.currentThread().isInterrupted) {
            val head = queue.peek()
            if (head == null) {
                sleepQuiet(5)
                continue
            }
            val mapper = mapToLocal
            if (mapper == null) {
                sleepQuiet(20)
                continue
            }
            val target = mapper(head.tsNs)
            if (target == null) {
                sleepQuiet(20)
                continue
            }
            val waitNs = target + latencyBudgetNs - nowNs()
            if (waitNs > WAIT_GRANULARITY_NS) {
                val sleepMs = (min(waitNs / 2, 20_000_000L) / 1_000_000L) + 1
                sleepQuiet(sleepMs)
                continue
            }
            queue.poll()
            if (waitNs < -LATE_DROP_NS) {
                droppedLateFrames++
                continue
            }
            val lateness = (-waitNs).coerceIn(-LATE_DROP_NS, LATE_DROP_NS)
            latenessEmaNs = latenessEmaNs * EMA_ALPHA + lateness * (1 - EMA_ALPHA)
            adjustRateIfNeeded()
            val written = track.write(head.pcm, 0, head.pcm.size, AudioTrack.WRITE_BLOCKING)
            if (written < 0) {
                Log.e(TAG, "AudioTrack.write failed result=$written state=${track.state} playState=${track.playState}")
                val factory = trackFactory
                if (written == AudioTrack.ERROR_DEAD_OBJECT && factory != null) {
                    val old = track
                    val replacement = runCatching { factory.invoke() }.getOrNull()
                    if (replacement != null) {
                        track = replacement
                        runCatching { old.release() }
                        Log.i(TAG, "AudioTrack recreated after dead object")
                        continue
                    }
                }
                break
            }
            playedFrames++
        }
    }

    private fun adjustRateIfNeeded() {
        val now = nowNs()
        if (now < nextRateCheckNs) return
        nextRateCheckNs = now + RATE_CHECK_INTERVAL_NS
        val ema = latenessEmaNs.toLong()
        when {
            ema > LATE_THRESHOLD_NS && playbackRate < MAX_RATE -> {
                playbackRate += RATE_STEP_HZ
                applyRate()
            }
            ema < -LATE_THRESHOLD_NS && playbackRate > MIN_RATE -> {
                playbackRate -= RATE_STEP_HZ
                applyRate()
            }
            abs(ema) < RESET_THRESHOLD_NS && playbackRate != NOMINAL_RATE -> {
                playbackRate = NOMINAL_RATE
                applyRate()
            }
        }
    }

    private fun applyRate() {
        runCatching { track.playbackRate = playbackRate }
    }

    private fun sleepQuiet(ms: Long) {
        runCatching { Thread.sleep(ms) }
    }

    private companion object {
        const val TAG = "NexusPlayer"
        const val QUEUE_CAPACITY = 256
        const val NOMINAL_RATE = 48000
        const val RATE_STEP_HZ = 24
        const val MAX_RATE = 48096
        const val MIN_RATE = 47904
        const val WAIT_GRANULARITY_NS = 250_000L
        const val LATE_DROP_NS = 150_000_000L
        const val LATE_THRESHOLD_NS = 30_000_000L
        const val RESET_THRESHOLD_NS = 10_000_000L
        const val RATE_CHECK_INTERVAL_NS = 3_000_000_000L
        const val EMA_ALPHA = 0.95
    }
}

