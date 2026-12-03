package com.haoze.nexus.ui.touchpad

import kotlin.math.sqrt

/** 可取消的延迟任务，生产环境由协程 Job 适配，测试环境可直接记录。 */
internal fun interface TapDragCancellable {
    fun cancel()
}

/**
 * 轻点后拖拽状态机，对应 Bluke 的 TouchpadTapDragGesture。
 *
 * 单指轻点不再立即点击，而是延迟 [singleClickDelayMs] 后发送左键单击；
 * 在这段时间内、落点相近的第二次按下会取消单击并进入拖拽，
 * 抬起时发送左键释放；若第二次按下没有移动，则视为双击。
 */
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
        // 与第一次轻点无关的新落点不能吞掉尚未触发的单击。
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

    /** 在发送位移报文前调用，保证左键按下先于第一段拖拽位移到达主机。 */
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
        /** 保留 Bluke 的单击等待时长，给第二次轻点留出判定窗口。 */
        const val SINGLE_CLICK_DELAY_MS = 180L

        /** 第二次轻点允许的落点偏差（100px）。 */
        const val SECOND_TAP_DISTANCE_SQUARED = 10_000f
    }
}

/** 纯判定逻辑，便于 JVM 单测覆盖边界值。 */
internal fun isSecondTap(
    elapsedMs: Long,
    distanceSquared: Float,
    windowMs: Long = TouchpadTapDragGesture.SINGLE_CLICK_DELAY_MS,
    maxDistanceSquared: Float = TouchpadTapDragGesture.SECOND_TAP_DISTANCE_SQUARED,
): Boolean {
    if (elapsedMs < 0 || elapsedMs > windowMs) return false
    return distanceSquared >= 0f && distanceSquared < maxDistanceSquared
}

/** 单指轻点判定：位移与时长同时受限。 */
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
