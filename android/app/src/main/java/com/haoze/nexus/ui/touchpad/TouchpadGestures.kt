package com.haoze.nexus.ui.touchpad

import android.os.SystemClock
import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.haoze.nexus.bluetooth.MouseReport
import com.haoze.nexus.bluetooth.MouseSender
import com.haoze.nexus.util.performKeyClick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val THROTTLE_INTERVAL_MS = 8L

private const val MAX_MOVE_PER_REPORT = 32

private const val MAX_REPORTS_PER_EVENT = 3

private const val MAX_PENDING_MOVE = 1024f

private const val TAP_MAX_DISTANCE = 20f
private const val TAP_MAX_DURATION_MS = 200L

private const val TWO_FINGER_TAP_TIMEOUT_MS = 300L
private const val TWO_FINGER_TAP_MAX_DISTANCE = 50f

private const val SCROLL_COOLDOWN_MS = 100L

internal fun Modifier.touchpadGestures(
    enabled: Boolean,
    sensitivity: () -> Int,
    cursorSpeed: Int,
    naturalScrolling: Boolean,
    getMouseSender: () -> MouseSender?,
    hapticView: View,
    gestureScope: CoroutineScope,
): Modifier = pointerInput(enabled, cursorSpeed, naturalScrolling) {
    if (!enabled) return@pointerInput

    var startX = 0f
    var startY = 0f
    var startTime = 0L
    var isScrollMode = false
    var scrollEndTime = 0L
    var lastTwoFingerX = 0f
    var lastTwoFingerY = 0f
    var isTwoFingerGesture = false
    var twoFingerStartTime = 0L
    val twoFingerStartX = floatArrayOf(0f, 0f)
    val twoFingerStartY = floatArrayOf(0f, 0f)
    var isThreeFingerGesture = false
    var threeFingerStartTime = 0L
    var threeFingerStartX = 0f
    var threeFingerStartY = 0f
    var lastSendTime = 0L
    var pendingMoveX = 0f
    var pendingMoveY = 0f
    var completedNormally = false
    var suppressNextSingleUp = false

    val tapDrag = TouchpadTapDragGesture(
        sendButton = { pressed ->
            getMouseSender()?.sendMouseMoveWithButtons(0, 0, leftButton = pressed == 1)
        },
        click = { getMouseSender()?.sendMouseClick(MouseReport.BUTTON_LEFT) },
        vibrate = { hapticView.performKeyClick() },
        schedule = { delayMs, action ->
            val job = gestureScope.launch {
                delay(delayMs)
                action()
            }
            TapDragCancellable { job.cancel() }
        },
        now = { SystemClock.uptimeMillis() },
    )

    fun sendTapDragMove(moveX: Int, moveY: Int): Boolean {
        val dragging = tapDrag.move()
        getMouseSender()?.let { sender ->
            if (dragging) {
                sender.sendMouseMoveWithButtons(moveX, moveY, leftButton = true)
            } else {
                sender.sendMouseMove(moveX, moveY)
            }
        }
        return dragging
    }

    fun flushPendingMove() {
        var reports = 0
        while (reports < MAX_REPORTS_PER_EVENT) {
            val moveX = pendingMoveX.roundToInt().coerceIn(-MAX_MOVE_PER_REPORT, MAX_MOVE_PER_REPORT)
            val moveY = pendingMoveY.roundToInt().coerceIn(-MAX_MOVE_PER_REPORT, MAX_MOVE_PER_REPORT)
            if (moveX == 0 && moveY == 0) break
            pendingMoveX -= moveX
            pendingMoveY -= moveY
            sendTapDragMove(moveX, moveY)
            reports++
        }
    }

    fun handleDown(change: PointerInputChange) {
        val now = SystemClock.uptimeMillis()
        pendingMoveX = 0f
        pendingMoveY = 0f
        if (now - scrollEndTime < SCROLL_COOLDOWN_MS) return
        startX = change.position.x
        startY = change.position.y
        startTime = now
        isScrollMode = false
        completedNormally = false
        suppressNextSingleUp = false
        tapDrag.down(change.position.x, change.position.y)
    }

    fun handlePointerDown(changes: List<PointerInputChange>) {
        tapDrag.cancel()
        pendingMoveX = 0f
        pendingMoveY = 0f
        when (changes.size) {
            2 -> {
                isScrollMode = true
                hapticView.performKeyClick()
                val a = changes[0]
                val b = changes[1]
                lastTwoFingerX = (a.position.x + b.position.x) / 2f
                lastTwoFingerY = (a.position.y + b.position.y) / 2f
                isTwoFingerGesture = true
                twoFingerStartTime = SystemClock.uptimeMillis()
                twoFingerStartX[0] = a.position.x
                twoFingerStartY[0] = a.position.y
                twoFingerStartX[1] = b.position.x
                twoFingerStartY[1] = b.position.y
            }
            3 -> {
                isScrollMode = false
                isThreeFingerGesture = true
                threeFingerStartTime = SystemClock.uptimeMillis()
                threeFingerStartX = changes[0].position.x
                threeFingerStartY = changes[0].position.y
            }
        }
    }

    fun handleMove(changes: List<PointerInputChange>) {
        val pointerCount = changes.size
        val now = SystemClock.uptimeMillis()

        if (isScrollMode && pointerCount >= 2) {
            if (now - lastSendTime < THROTTLE_INTERVAL_MS) return
            val currentX = (changes[0].position.x + changes[1].position.x) / 2f
            val currentY = (changes[0].position.y + changes[1].position.y) / 2f
            val dx = currentX - lastTwoFingerX
            val dy = currentY - lastTwoFingerY

            val scrollDy = if (naturalScrolling) -dy else dy
            val vScrollAmount = (scrollDy * sensitivity() / 50).toInt().coerceIn(-5, 5)
            val hScrollAmount = (-dx * sensitivity() / 50).toInt().coerceIn(-5, 5)

            if (vScrollAmount != 0 || hScrollAmount != 0) {
                getMouseSender()?.sendMouseScroll(vScrollAmount, hScrollAmount)
                lastTwoFingerX = currentX
                lastTwoFingerY = currentY
                lastSendTime = now
            }
        } else if (!isScrollMode && pointerCount == 1 && changes[0].pressed &&
            now - scrollEndTime >= SCROLL_COOLDOWN_MS
        ) {
            val delta = changes[0].positionChange()
            val factor = (sensitivity() / 5f) * (cursorSpeed / 5f)
            pendingMoveX = (pendingMoveX + delta.x * factor)
                .coerceIn(-MAX_PENDING_MOVE, MAX_PENDING_MOVE)
            pendingMoveY = (pendingMoveY + delta.y * factor)
                .coerceIn(-MAX_PENDING_MOVE, MAX_PENDING_MOVE)
            flushPendingMove()
        }
    }

    fun handlePointerUp(changes: List<PointerInputChange>) {
        if (changes.size != 2) return
        isScrollMode = false
        suppressNextSingleUp = true
        scrollEndTime = SystemClock.uptimeMillis()

        var isTap = false
        if (isTwoFingerGesture) {
            val duration = SystemClock.uptimeMillis() - twoFingerStartTime
            val dx = changes[0].position.x - twoFingerStartX[0]
            val dy = changes[0].position.y - twoFingerStartY[0]
            if (isSingleFingerTap(
                    durationMs = duration,
                    dx = dx,
                    dy = dy,
                    maxDurationMs = TWO_FINGER_TAP_TIMEOUT_MS,
                    maxDistance = TWO_FINGER_TAP_MAX_DISTANCE,
                )
            ) {
                isTap = true
                getMouseSender()?.sendMouseClick(MouseReport.BUTTON_RIGHT)
                hapticView.performKeyClick()
            }
        }
        if (!isTap) hapticView.performKeyClick()
        isTwoFingerGesture = false
    }

    fun handleUp(change: PointerInputChange) {
        completedNormally = true

        if (isThreeFingerGesture) {
            val duration = SystemClock.uptimeMillis() - threeFingerStartTime
            val dx = change.position.x - threeFingerStartX
            val dy = change.position.y - threeFingerStartY
            if (isSingleFingerTap(
                    durationMs = duration,
                    dx = dx,
                    dy = dy,
                    maxDurationMs = TAP_MAX_DURATION_MS,
                    maxDistance = TAP_MAX_DISTANCE,
                )
            ) {
                getMouseSender()?.sendMouseClick(MouseReport.BUTTON_MIDDLE)
                hapticView.performKeyClick()
            }
            isThreeFingerGesture = false
        } else if (suppressNextSingleUp) {
            suppressNextSingleUp = false
        } else if (!isScrollMode) {
            if (tapDrag.isArmed) {
                tapDrag.release()
            } else if (isSingleFingerTap(
                    durationMs = SystemClock.uptimeMillis() - startTime,
                    dx = change.position.x - startX,
                    dy = change.position.y - startY,
                    maxDurationMs = TAP_MAX_DURATION_MS,
                    maxDistance = TAP_MAX_DISTANCE,
                )
            ) {
                tapDrag.queueClick(change.position.x, change.position.y)
                hapticView.performKeyClick()
            }
        }
        isScrollMode = false
        isTwoFingerGesture = false
    }

    fun handleCancel() {
        tapDrag.cancel()
        pendingMoveX = 0f
        pendingMoveY = 0f
        isScrollMode = false
        isThreeFingerGesture = false
        isTwoFingerGesture = false
    }

    try {
        awaitEachGesture {
            handleDown(awaitFirstDown(requireUnconsumed = false))

            while (true) {
                val event = awaitPointerEvent()
                val changes = event.changes
                when {
                    changes.any { it.isConsumed } -> handleCancel()
                    changes.size == 1 && changes[0].changedToUp() -> handleUp(changes[0])
                    changes.any { it.changedToUp() } -> handlePointerUp(changes)
                    changes.any { it.changedToDown() } -> handlePointerDown(changes)
                    else -> handleMove(changes)
                }
                if (changes.none { it.pressed }) break
            }
        }
    } finally {
        if (!completedNormally) tapDrag.cancel()
    }
}
