package com.haoze.nexus.bluetooth

import kotlin.random.Random

/**
 * 注册事务需要的最小框架接口，便于用纯 JVM 测试替身驱动状态机。
 */
internal interface HidRegistrationFacade {
    val isRegistered: Boolean
    val isReady: Boolean

    /** 发起 registerApp；回调对象必须携带 [attemptId]，供过期回调隔离。 */
    fun register(attemptId: Int): Boolean

    fun unregister(): Boolean
}

/**
 * 串行化的 HID 应用注册事务。
 *
 * 关键约束：
 * 1. 注册前先注销旧应用并等待确认，避免 Android 蓝牙栈里残留的注册让 registerApp 静默失败。
 * 2. 每次 registerApp 都创建新的回调对象并携带 attemptId，旧回调一律丢弃。
 * 3. 命令被拒绝与回调超时分开处理：前者可以判定固件不支持，后者只能继续重试。
 * 4. 所有状态变更都在调度器线程执行，回调线程只负责投递事件。
 */
internal class HidRegistrationController(
    private val facade: HidRegistrationFacade,
    private val scheduler: HidScheduler,
    private val listener: Listener,
    private val retryPolicy: HidRetryPolicy = HidRetryPolicy(),
    private val callbackTimeoutMs: Long = REGISTRATION_CALLBACK_TIMEOUT_MS,
    private val unregisterTimeoutMs: Long = UNREGISTER_TIMEOUT_MS,
    private val settleDelayMs: Long = STALE_REGISTRATION_SETTLE_MS,
    private val lossRecoveryDelayMs: Long = LOSS_RECOVERY_DELAY_MS,
    private val jitter: () -> Double = { Random.nextDouble(-1.0, 1.0) },
) {
    internal interface Listener {
        fun onRegistering(attempt: Int)
        fun onRegistered(attempt: Int)
        fun onFailed(failure: HidFailure, attempts: Int)
        fun onRegistrationLost()
    }

    private enum class Phase {
        IDLE,
        CLEANING,
        REGISTERING,
        WAITING,
        REGISTERED,
        RETRYING,
        BACKOFF,
        FAILED,
    }

    private val timeoutToken = Any()
    private val retryToken = Any()
    private val settleToken = Any()
    private val lossToken = Any()

    private var phase = Phase.IDLE
    private var attempt = 0

    @Volatile
    private var generation = 0

    @Volatile
    private var stopped = false
    private var lastFailure: HidFailure? = null
    private var registrationPending = false

    fun start(forceReset: Boolean) = scheduler.post {
        stopped = false
        cancelTimers()
        attempt = 0
        lastFailure = null
        registrationPending = false
        if (!forceReset && facade.isRegistered) {
            phase = Phase.REGISTERED
            listener.onRegistered(attempt)
            return@post
        }
        beginCleanup()
    }

    fun stop() = scheduler.post {
        stopped = true
        generation++
        cancelTimers()
        phase = Phase.IDLE
    }

    /** 供连接回调判断自己是否仍属于当前注册尝试。 */
    fun isCurrentAttempt(attemptId: Int): Boolean = attemptId == generation

    /** 注册回调统一从这里进入；attemptId 与当前注册对象不匹配的回调会被丢弃。 */
    fun onCallback(attemptId: Int, registered: Boolean) = scheduler.post {
        if (stopped || attemptId != generation) return@post
        registrationPending = false
        when (phase) {
            Phase.CLEANING -> if (!registered) {
                scheduler.cancel(timeoutToken)
                settleThenRegister()
            }

            Phase.WAITING -> if (registered) {
                markRegistered()
            } else {
                scheduler.cancel(timeoutToken)
                lastFailure = HidFailure.REGISTRATION_REJECTED
                scheduleRetry()
            }

            Phase.RETRYING -> if (registered) {
                // 命令虽被拒绝，但固件仍可能补发成功回调；接受真实的注册结果。
                markRegistered()
            } else {
                scheduleRegisterAfterBackoff()
            }

            // 已经排好下一次注册，重复的旧回调不应再排一个。
            Phase.BACKOFF -> if (registered) markRegistered()

            Phase.REGISTERED -> if (!registered) {
                phase = Phase.IDLE
                lastFailure = HidFailure.REGISTRATION_TIMEOUT
                listener.onRegistrationLost()
                scheduleLossRecovery()
            }

            Phase.FAILED -> if (registered) {
                // 超时后迟到的成功回调：不把已经可用的注册误判为失败。
                markRegistered()
            }

            Phase.IDLE, Phase.REGISTERING -> Unit
        }
    }

    private fun markRegistered() {
        cancelTimers()
        phase = Phase.REGISTERED
        registrationPending = false
        lastFailure = null
        listener.onRegistered(attempt)
    }

    private fun beginCleanup() {
        if (!facade.isReady) {
            fail(HidFailure.BINDING_TIMEOUT)
            return
        }
        if (!facade.isRegistered) {
            // 本地状态未注册也可能残留旧的栈内注册；先发一次注销再注册，代价极低。
            runCatching { facade.unregister() }
            settleThenRegister()
            return
        }

        phase = Phase.CLEANING
        val current = generation
        runCatching { facade.unregister() }
        if (!facade.isRegistered) {
            settleThenRegister()
            return
        }
        if (current == 0) {
            // 没有已知的回调对象可等（例如服务重建后仍残留注册），直接进入注册尝试。
            settleThenRegister()
            return
        }
        scheduler.postDelayed(unregisterTimeoutMs, timeoutToken) {
            if (phase != Phase.CLEANING || generation != current) return@postDelayed
            if (facade.isRegistered) {
                fail(HidFailure.TEARDOWN_FAILED)
            } else {
                settleThenRegister()
            }
        }
    }

    private fun settleThenRegister() {
        phase = Phase.BACKOFF
        scheduler.postDelayed(settleDelayMs, settleToken) {
            if (phase == Phase.BACKOFF && !stopped) registerAttempt()
        }
    }

    private fun registerAttempt() {
        if (stopped) return
        if (!facade.isReady) {
            fail(HidFailure.BINDING_TIMEOUT)
            return
        }

        attempt++
        generation++
        val current = generation
        phase = Phase.REGISTERING
        listener.onRegistering(attempt)

        val accepted = runCatching { facade.register(current) }.getOrDefault(false)
        if (!accepted) {
            registrationPending = false
            lastFailure = HidFailure.REGISTRATION_REJECTED
            scheduleRetry()
            return
        }
        if (phase != Phase.REGISTERING || generation != current) return
        registrationPending = true
        phase = Phase.WAITING
        scheduler.postDelayed(callbackTimeoutMs, timeoutToken) {
            if (phase != Phase.WAITING || generation != current) return@postDelayed
            lastFailure = HidFailure.REGISTRATION_TIMEOUT
            scheduleRetry()
        }
    }

    private fun scheduleRetry() {
        scheduler.cancel(timeoutToken)
        if (attempt >= retryPolicy.maxAttempts) {
            fail(lastFailure ?: HidFailure.REGISTRATION_REJECTED)
            return
        }

        phase = Phase.RETRYING
        // 上一次 registerApp 已被接受但回调超时，栈里可能仍是已注册状态；
        // 此时必须给注销确认留出时间，不能因为本地状态是 Registering 就立即重注册。
        val waitForUnregister = registrationPending || facade.isRegistered
        runCatching { facade.unregister() }
        if (!waitForUnregister && !facade.isRegistered) {
            scheduleRegisterAfterBackoff()
            return
        }
        scheduler.postDelayed(unregisterTimeoutMs, timeoutToken) {
            if (phase == Phase.RETRYING) scheduleRegisterAfterBackoff()
        }
    }

    private fun scheduleRegisterAfterBackoff() {
        scheduler.cancel(timeoutToken)
        phase = Phase.BACKOFF
        scheduler.postDelayed(retryPolicy.delayMillis(attempt, jitter()), retryToken) {
            if (phase == Phase.BACKOFF && !stopped) registerAttempt()
        }
    }

    private fun scheduleLossRecovery() {
        scheduler.postDelayed(lossRecoveryDelayMs, lossToken) {
            if (!stopped && phase == Phase.IDLE) {
                attempt = 0
                beginCleanup()
            }
        }
    }

    private fun fail(failure: HidFailure) {
        cancelTimers()
        phase = Phase.FAILED
        registrationPending = false
        listener.onFailed(failure, attempt)
    }

    private fun cancelTimers() {
        scheduler.cancel(timeoutToken)
        scheduler.cancel(retryToken)
        scheduler.cancel(settleToken)
        scheduler.cancel(lossToken)
    }

    internal companion object {
        const val REGISTRATION_CALLBACK_TIMEOUT_MS = 8_000L
        const val UNREGISTER_TIMEOUT_MS = 3_000L
        const val STALE_REGISTRATION_SETTLE_MS = 300L
        const val LOSS_RECOVERY_DELAY_MS = 500L
    }
}
