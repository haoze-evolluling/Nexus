package com.haoze.nexus.bluetooth

import kotlin.math.min

/**
 * 带抖动的指数退避策略。
 *
 * 抖动用于避开同一时刻多个失败事务的同步重试，避免它们再次撞在同一个固件状态上。
 */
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

/**
 * 只有"同步命令被持续拒绝"才是 Android 能提供的、指向固件不支持 HID Device 角色的可靠信号。
 * 回调超时可能只是 OEM 蓝牙栈延迟或漏回调，不能据此把设备永久判死。
 */
internal fun HidFailure.indicatesLikelyDeviceIncompatibility(): Boolean =
    this == HidFailure.BINDING_REJECTED || this == HidFailure.REGISTRATION_REJECTED

internal fun shouldDiagnoseHidIncompatibility(
    failure: HidFailure,
    previouslyRegistered: Boolean,
): Boolean = !previouslyRegistered && failure.indicatesLikelyDeviceIncompatibility()
