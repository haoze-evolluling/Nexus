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

/** 滚轮报文发送节流间隔，约 120Hz。 */
private const val THROTTLE_INTERVAL_MS = 8L

/**
 * 单个位移报文允许的最大幅度。
 *
 * Windows 的指针加速（mouclass.sys）按**单个报文内的位移**查表放大，
 * 默认阈值只有 6/10：一次塞进几十甚至 127 的位移会被放大 2–4 倍，
 * 表现就是"手指稍微一动，光标就飞到屏幕角落"。把位移拆成小报文后，
 * 主机侧加速度接近 1:1；Android 主机则只是把同样总量的位移累加，手感不变。
 */
private const val MAX_MOVE_PER_REPORT = 32

/** 一次触摸事件最多补发的位移报文数，避免向蓝牙链路瞬时灌入过多报文。 */
private const val MAX_REPORTS_PER_EVENT = 3

/** 累积位移的安全上限，防止异常事件造成无限累积。 */
private const val MAX_PENDING_MOVE = 1024f

/** 单指/三指轻点判定的位移与时长上限。 */
private const val TAP_MAX_DISTANCE = 20f
private const val TAP_MAX_DURATION_MS = 200L

/** 双指轻点判定的时长与位移上限。 */
private const val TWO_FINGER_TAP_TIMEOUT_MS = 300L
private const val TWO_FINGER_TAP_MAX_DISTANCE = 50f

/** 滚动结束后忽略单指事件的冷却时间。 */
private const val SCROLL_COOLDOWN_MS = 100L

/**
 * 触控板手势：单指移动/轻点、双指滚动/轻点、三指轻点，
 * 以及 Bluke 风格的"轻点后再次轻点并拖动"。
 *
 * 单击延迟 [TouchpadTapDragGesture.SINGLE_CLICK_DELAY_MS] 发送，
 * 让第二次落点有机会把单击升级为拖拽或双击。
 */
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

    /**
     * 把累积位移按 [MAX_MOVE_PER_REPORT] 拆成小报文发送，余量留到后续事件继续发送。
     * 使用逐事件位移 + 亚像素余量，既不会丢移动，也不会产生单包大位移。
     */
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

    // 对应 MotionEvent.ACTION_DOWN
    fun handleDown(change: PointerInputChange) {
        val now = SystemClock.uptimeMillis()
        // 新手势开始：丢弃上一次手势尚未发完的余量，避免落点不同造成跳变。
        pendingMoveX = 0f
        pendingMoveY = 0f
        // 滚动冷却期内忽略本次触摸：不初始化任何状态。
        if (now - scrollEndTime < SCROLL_COOLDOWN_MS) return
        startX = change.position.x
        startY = change.position.y
        startTime = now
        isScrollMode = false
        completedNormally = false
        suppressNextSingleUp = false
        tapDrag.down(change.position.x, change.position.y)
    }

    // 对应 MotionEvent.ACTION_POINTER_DOWN
    fun handlePointerDown(changes: List<PointerInputChange>) {
        // 多指手势优先：取消待触发的单击或已进入的拖拽。
        tapDrag.cancel()
        // 切换为滚动/三指手势后不再沿用单指移动的余量。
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

    // 对应 MotionEvent.ACTION_MOVE
    fun handleMove(changes: List<PointerInputChange>) {
        val pointerCount = changes.size
        val now = SystemClock.uptimeMillis()

        if (isScrollMode && pointerCount >= 2) {
            // 滚轮报文保持节流，避免主机侧滚动过密。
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
            // 只取本次事件自身的位移，不再用"上次发送位置"做差：
            // 节流/跳帧时做差会把多帧位移合并成一个大报文，正是 Windows
            // 指针加速把小滑动放大成"光标飞向角落"的根源。
            val delta = changes[0].positionChange()
            val factor = (sensitivity() / 5f) * (cursorSpeed / 5f)
            pendingMoveX = (pendingMoveX + delta.x * factor)
                .coerceIn(-MAX_PENDING_MOVE, MAX_PENDING_MOVE)
            pendingMoveY = (pendingMoveY + delta.y * factor)
                .coerceIn(-MAX_PENDING_MOVE, MAX_PENDING_MOVE)
            flushPendingMove()
        }
    }

    // 对应 MotionEvent.ACTION_POINTER_UP
    fun handlePointerUp(changes: List<PointerInputChange>) {
        if (changes.size != 2) return
        isScrollMode = false
        // 双指手势结束后剩余手指抬起时，不应再触发一次单指左键。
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

    // 对应 MotionEvent.ACTION_UP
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
                // 第二次轻点：移动过则松开拖拽，否则视为双击。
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

    // 对应 MotionEvent.ACTION_CANCEL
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
                    // 变更已被消费 = 系统合成的取消事件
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
        // 手势处理被取消（如断开连接）时，确保松开拖拽中的左键。
        if (!completedNormally) tapDrag.cancel()
    }
}
