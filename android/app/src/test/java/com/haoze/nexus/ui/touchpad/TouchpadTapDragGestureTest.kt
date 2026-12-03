package com.haoze.nexus.ui.touchpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchpadTapDragGestureTest {

    private class Harness {
        var time = 0L
        val buttons = mutableListOf<Int>()
        val vibrations = mutableListOf<Long>()
        var clicks = 0
        private val jobs = mutableListOf<Job>()

        private class Job(val due: Long, val action: () -> Unit)

        val gesture = TouchpadTapDragGesture(
            sendButton = { buttons += it },
            click = { clicks++ },
            vibrate = { vibrations += it },
            schedule = { delayMs, action ->
                val job = Job(time + delayMs, action)
                jobs += job
                TapDragCancellable { jobs.remove(job) }
            },
            now = { time },
        )

        fun advance(ms: Long) {
            time += ms
            while (true) {
                val job = jobs.firstOrNull { it.due <= time } ?: break
                jobs.remove(job)
                job.action()
            }
        }
    }

    @Test
    fun singleTapClicksOnlyAfterDelay() {
        val harness = Harness()
        harness.gesture.down(10f, 10f)
        harness.gesture.queueClick(10f, 10f)

        harness.advance(179)
        assertEquals(0, harness.clicks)

        harness.advance(1)
        assertEquals(1, harness.clicks)
    }

    @Test
    fun nearbySecondTapUpgradesToDrag() {
        val harness = Harness()
        harness.gesture.down(10f, 10f)
        harness.gesture.queueClick(10f, 10f)
        harness.advance(90)

        harness.gesture.down(20f, 20f)
        assertTrue(harness.gesture.isArmed)
        assertEquals(0, harness.clicks)

        assertTrue(harness.gesture.move())
        assertTrue(harness.gesture.move())
        assertEquals(listOf(1), harness.buttons)

        assertTrue(harness.gesture.release())
        assertEquals(listOf(1, 0), harness.buttons)
        assertEquals(0, harness.clicks)
    }

    @Test
    fun secondTapWithoutMovementBecomesDoubleClick() {
        val harness = Harness()
        harness.gesture.down(10f, 10f)
        harness.gesture.queueClick(10f, 10f)
        harness.advance(50)

        harness.gesture.down(12f, 12f)
        assertTrue(harness.gesture.release())
        assertEquals(2, harness.clicks)
        assertEquals(listOf(15L, 20L), harness.vibrations)
    }

    @Test
    fun unrelatedLandingFlushesPendingSingleClick() {
        val harness = Harness()
        harness.gesture.down(10f, 10f)
        harness.gesture.queueClick(10f, 10f)
        harness.advance(90)

        harness.gesture.down(300f, 300f)
        assertEquals(1, harness.clicks)
        assertFalse(harness.gesture.isArmed)
    }

    @Test
    fun cancelReleasesHeldDragButton() {
        val harness = Harness()
        harness.gesture.down(10f, 10f)
        harness.gesture.queueClick(10f, 10f)
        harness.advance(20)

        harness.gesture.down(10f, 10f)
        assertTrue(harness.gesture.move())
        harness.gesture.cancel()

        assertEquals(listOf(1, 0), harness.buttons)
        assertFalse(harness.gesture.isArmed)
    }

    @Test
    fun secondTapWindowAndDistanceBoundaries() {
        assertTrue(isSecondTap(180, 9_999f))
        assertFalse(isSecondTap(181, 9_999f))
        assertFalse(isSecondTap(10, 10_000f))
        assertFalse(isSecondTap(-1, 0f))
        assertTrue(isSecondTap(0, 0f))
    }

    @Test
    fun singleFingerTapRequiresShortAndNearby() {
        assertTrue(isSingleFingerTap(199, 19f, 0f, 200, 20f))
        assertFalse(isSingleFingerTap(200, 0f, 0f, 200, 20f))
        assertFalse(isSingleFingerTap(100, 20f, 0f, 200, 20f))
    }
}
