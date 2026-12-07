package com.haoze.nexus.audio

class ClockSyncEstimator(
    private val windowSize: Int = 8,
    private val maxSampleAgeNs: Long = 30_000_000_000L,
    private val nowNs: () -> Long = System::nanoTime,
) {
    private class Sample(val offset: Long, val rttNs: Long, val atNs: Long)

    private val samples = ArrayDeque<Sample>()
    private var referenceOffset: Long? = null

    fun onExchange(t1: Long, t2: Long, t3: Long, t4: Long) {
        val rtt = (t4 - t1) - (t3 - t2)
        if (rtt < 0) return
        val offset = ((t2 - t1) + (t3 - t4)) / 2
        val now = nowNs()
        synchronized(samples) {
            if (referenceOffset == null) referenceOffset = offset
            samples.addLast(Sample(offset, rtt, now))
            while (samples.size > windowSize) samples.removeFirst()
        }
    }

    val hasEstimate: Boolean
        get() = synchronized(samples) { pruneLocked(); samples.isNotEmpty() }

    val hasStableEstimate: Boolean
        get() = synchronized(samples) { pruneLocked(); samples.size >= STABLE_SAMPLES }

    fun mapToLocal(streamNs: Long): Long? {
        synchronized(samples) {
            return streamNs - (medianOffsetNsLocked() ?: return null)
        }
    }

    fun medianOffsetMs(): Long? = synchronized(samples) {
        medianOffsetNsLocked()?.div(1_000_000)
    }

    fun relativeOffsetMs(): Long? = synchronized(samples) {
        val reference = referenceOffset ?: return null
        val median = medianOffsetNsLocked() ?: return null
        (median - reference) / 1_000_000
    }

    fun lastRttMs(): Long? = synchronized(samples) {
        pruneLocked()
        samples.lastOrNull()?.rttNs?.div(1_000_000)
    }

    fun reset() = synchronized(samples) {
        samples.clear()
        referenceOffset = null
    }

    private fun medianOffsetNsLocked(): Long? {
        pruneLocked()
        if (samples.isEmpty()) return null
        return samples.map { it.offset }.sorted().let { it[it.size / 2] }
    }

    private fun pruneLocked() {
        val now = nowNs()
        while (samples.isNotEmpty() && now - samples.first().atNs > maxSampleAgeNs) {
            samples.removeFirst()
        }
        if (samples.isEmpty()) referenceOffset = null
    }

    private companion object {
        const val STABLE_SAMPLES = 4
    }
}

