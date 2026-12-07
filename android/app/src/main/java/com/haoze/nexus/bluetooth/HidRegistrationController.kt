package com.haoze.nexus.bluetooth

import kotlin.random.Random

internal interface HidRegistrationFacade {
    val isRegistered: Boolean
    val isReady: Boolean

    fun register(attemptId: Int): Boolean

    fun unregister(): Boolean
}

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

    fun isCurrentAttempt(attemptId: Int): Boolean = attemptId == generation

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
                markRegistered()
            } else {
                scheduleRegisterAfterBackoff()
            }

            Phase.BACKOFF -> if (registered) markRegistered()

            Phase.REGISTERED -> if (!registered) {
                phase = Phase.IDLE
                lastFailure = HidFailure.REGISTRATION_TIMEOUT
                listener.onRegistrationLost()
                scheduleLossRecovery()
            }

            Phase.FAILED -> if (registered) {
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
