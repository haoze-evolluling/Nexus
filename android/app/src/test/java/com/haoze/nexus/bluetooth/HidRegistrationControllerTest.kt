package com.haoze.nexus.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HidRegistrationControllerTest {

    private class FakeFacade : HidRegistrationFacade {
        override var isRegistered: Boolean = false
        override var isReady: Boolean = true
        var registerAccepted: Boolean = true
        var unregisterAccepted: Boolean = true
        var registerCalls: Int = 0
        var unregisterCalls: Int = 0
        var lastAttemptId: Int = -1
        var successfulAttemptId: Int = -1

        override fun register(attemptId: Int): Boolean {
            registerCalls++
            lastAttemptId = attemptId
            return registerAccepted
        }

        override fun unregister(): Boolean {
            unregisterCalls++
            return unregisterAccepted
        }

        fun confirmRegistered() {
            isRegistered = true
            successfulAttemptId = lastAttemptId
        }

        fun confirmUnregistered() {
            isRegistered = false
        }
    }

    private class RecordingListener : HidRegistrationController.Listener {
        val registeredAttempts = mutableListOf<Int>()
        val failures = mutableListOf<Pair<HidFailure, Int>>()
        var registeringCount = 0
        var lostCount = 0

        override fun onRegistering(attempt: Int) {
            registeringCount++
        }

        override fun onRegistered(attempt: Int) {
            registeredAttempts += attempt
        }

        override fun onFailed(failure: HidFailure, attempts: Int) {
            failures += failure to attempts
        }

        override fun onRegistrationLost() {
            lostCount++
        }
    }

    private fun controller(
        facade: FakeFacade,
        scheduler: ManualHidScheduler,
        listener: RecordingListener,
    ) = HidRegistrationController(
        facade = facade,
        scheduler = scheduler,
        listener = listener,
    )

    @Test
    fun alreadyRegisteredEmitsWithoutCommands() {
        val facade = FakeFacade().apply { isRegistered = true }
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()

        controller(facade, scheduler, listener).start(forceReset = false)

        assertEquals(listOf(0), listener.registeredAttempts)
        assertEquals(0, facade.registerCalls)
        assertEquals(0, facade.unregisterCalls)
    }

    @Test
    fun forceResetUnregistersAndWaitsBeforeRegistering() {
        val facade = FakeFacade()
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()
        val controller = controller(facade, scheduler, listener)

        controller.start(forceReset = false)
        scheduler.advanceBy(300)
        facade.confirmRegistered()
        controller.onCallback(facade.lastAttemptId, true)
        assertEquals(1, listener.registeredAttempts.size)

        val unregisterCallsBeforeReset = facade.unregisterCalls
        controller.start(forceReset = true)
        assertEquals(unregisterCallsBeforeReset + 1, facade.unregisterCalls)
        assertEquals(1, facade.registerCalls)

        facade.confirmUnregistered()
        controller.onCallback(facade.successfulAttemptId, false)
        scheduler.advanceBy(300)

        assertEquals(2, facade.registerCalls)
        assertTrue(facade.lastAttemptId != facade.successfulAttemptId)
    }

    @Test
    fun rejectedRegistrationRetriesUntilExhausted() {
        val facade = FakeFacade().apply { registerAccepted = false }
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()

        controller(facade, scheduler, listener).start(forceReset = false)
        scheduler.advanceBy(20_000)

        assertEquals(3, facade.registerCalls)
        assertEquals(listOf(HidFailure.REGISTRATION_REJECTED to 3), listener.failures)
    }

    @Test
    fun timeoutRetriesThenFailsWithoutCallingDeviceUnsupported() {
        val facade = FakeFacade()
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()

        controller(facade, scheduler, listener).start(forceReset = false)
        scheduler.advanceBy(60_000)

        assertEquals(3, facade.registerCalls)
        assertEquals(listOf(HidFailure.REGISTRATION_TIMEOUT to 3), listener.failures)
        assertTrue(listener.registeredAttempts.isEmpty())
    }

    @Test
    fun staleCallbackFromOlderAttemptIsIgnored() {
        val facade = FakeFacade()
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()
        val controller = controller(facade, scheduler, listener)

        controller.start(forceReset = false)
        scheduler.advanceBy(300)
        val firstAttempt = facade.lastAttemptId

        scheduler.advanceBy(20_000)
        assertTrue(facade.registerCalls >= 2)
        val secondAttempt = facade.lastAttemptId

        controller.onCallback(firstAttempt, true)
        assertTrue(listener.registeredAttempts.isEmpty())

        controller.onCallback(secondAttempt, true)
        assertEquals(listOf(secondAttempt), listener.registeredAttempts)
    }

    @Test
    fun unregisterTimeoutFailsTeardown() {
        val facade = FakeFacade()
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()
        val controller = controller(facade, scheduler, listener)

        controller.start(forceReset = false)
        scheduler.advanceBy(300)
        facade.confirmRegistered()
        controller.onCallback(facade.lastAttemptId, true)

        // 注销命令被接受但固件没有回调，且状态仍显示已注册。
        facade.unregisterAccepted = true
        controller.start(forceReset = true)
        scheduler.advanceBy(3_000)

        assertEquals(listOf(HidFailure.TEARDOWN_FAILED to 0), listener.failures)
    }

    @Test
    fun registrationLossTriggersRecovery() {
        val facade = FakeFacade()
        val scheduler = ManualHidScheduler()
        val listener = RecordingListener()
        val controller = controller(facade, scheduler, listener)

        controller.start(forceReset = false)
        scheduler.advanceBy(300)
        facade.confirmRegistered()
        controller.onCallback(facade.lastAttemptId, true)

        facade.confirmUnregistered()
        controller.onCallback(facade.lastAttemptId, false)
        assertEquals(1, listener.lostCount)

        scheduler.advanceBy(1_000)
        assertTrue(facade.registerCalls >= 2)
    }
}
