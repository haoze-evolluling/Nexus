package com.haoze.nexus.bluetooth

import kotlin.math.min

internal data class HidRetryPolicy(
    val maxAttempts: Int = 3,
    val initialDelayMs: Long = 300L,
    val maxDelayMs: Long = 2_000L,
    val jitterRatio: Double = 0.25,
) {
    init {
        require(maxAttempts > 0) { "maxAttempts must be positive" }
        require(initialDelayMs >= 0L) { "initialDelayMs must not be negative" }
        require(maxDelayMs >= initialDelayMs) { "maxDelayMs must not be smaller than initialDelayMs" }
        require(jitterRatio in 0.0..1.0) { "jitterRatio must be in 0..1" }
    }

    fun delayMillis(attempt: Int, jitter: Double): Long {
        require(attempt > 0) { "attempt must be positive" }
        require(jitter in -1.0..1.0) { "jitter must be in -1..1" }
        val multiplier = 1L shl min(attempt - 1, 30)
        val exponential = min(maxDelayMs, initialDelayMs * multiplier)
        return (exponential * (1.0 + jitterRatio * jitter)).toLong().coerceAtLeast(0L)
    }
}

internal enum class HidFailure {
    BINDING_REJECTED,
    BINDING_TIMEOUT,
    REGISTRATION_REJECTED,
    REGISTRATION_TIMEOUT,
    TEARDOWN_FAILED,
}

internal fun HidFailure.indicatesLikelyDeviceIncompatibility(): Boolean =
    this == HidFailure.BINDING_REJECTED || this == HidFailure.REGISTRATION_REJECTED

internal fun shouldDiagnoseHidIncompatibility(
    failure: HidFailure,
    previouslyRegistered: Boolean,
): Boolean = !previouslyRegistered && failure.indicatesLikelyDeviceIncompatibility()
