package com.haoze.nexus.ui.touchpad

import kotlin.math.sqrt

internal fun interface TapDragCancellable {
    fun cancel()
}

internal class TouchpadTapDragGesture(
    private val sendButton: (Int) -> Unit,
    private val click: () -> Unit,
    private val vibrate: (Long) -> Unit,
    private val schedule: (delayMs: Long, action: () -> Unit) -> TapDragCancellable,
    private val now: () -> Long,
    private val singleClickDelayMs: Long = SINGLE_CLICK_DELAY_MS,
    private val secondTapDistanceSquared: Float = SECOND_TAP_DISTANCE_SQUARED,
) {
    private var pendingClick: TapDragCancellable? = null
    private var lastReleaseTime: Long? = null
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false

    var isArmed = false
        private set

    fun down(x: Float, y: Float) {
        val time = now()
        val release = lastReleaseTime
        val dx = x - lastX
        val dy = y - lastY
        val secondTap = release != null &&
            isSecondTap(time - release, dx * dx + dy * dy, singleClickDelayMs, secondTapDistanceSquared)

        cancelPendingClick()
        lastReleaseTime = null
        if (release != null && !secondTap) click()
        isArmed = secondTap
        moved = false
        if (secondTap) vibrate(15)
    }

    fun queueClick(x: Float, y: Float) {
        cancelPendingClick()
        lastReleaseTime = now()
        lastX = x
        lastY = y
        pendingClick = schedule(singleClickDelayMs) {
            pendingClick = null
            lastReleaseTime = null
            click()
        }
    }

    fun move(): Boolean {
        if (!isArmed) return false
        if (!moved) {
            sendButton(1)
            moved = true
        }
        return true
    }

    fun release(): Boolean {
        if (!isArmed) return false
        if (moved) {
            sendButton(0)
            vibrate(15)
        } else {
            click()
            click()
            vibrate(20)
        }
        isArmed = false
        moved = false
        return true
    }

    fun cancel() {
        cancelPendingClick()
        lastReleaseTime = null
        if (moved) sendButton(0)
        isArmed = false
        moved = false
    }

    private fun cancelPendingClick() {
        pendingClick?.cancel()
        pendingClick = null
    }

    internal companion object {
        const val SINGLE_CLICK_DELAY_MS = 180L

        const val SECOND_TAP_DISTANCE_SQUARED = 10_000f
    }
}

internal fun isSecondTap(
    elapsedMs: Long,
    distanceSquared: Float,
    windowMs: Long = TouchpadTapDragGesture.SINGLE_CLICK_DELAY_MS,
    maxDistanceSquared: Float = TouchpadTapDragGesture.SECOND_TAP_DISTANCE_SQUARED,
): Boolean {
    if (elapsedMs < 0 || elapsedMs > windowMs) return false
    return distanceSquared >= 0f && distanceSquared < maxDistanceSquared
}

internal fun isSingleFingerTap(
    durationMs: Long,
    dx: Float,
    dy: Float,
    maxDurationMs: Long,
    maxDistance: Float,
): Boolean {
    if (durationMs < 0 || durationMs >= maxDurationMs) return false
    return sqrt(dx * dx + dy * dy) < maxDistance
}
