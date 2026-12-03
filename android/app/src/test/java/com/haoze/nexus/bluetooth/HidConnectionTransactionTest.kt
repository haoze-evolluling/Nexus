package com.haoze.nexus.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HidConnectionTransactionTest {

    private class FakeLinkFacade(
        private val scheduler: ManualHidScheduler,
    ) : HidConnectionFacade {
        val states = mutableMapOf<String, HostLinkState>()
        override var isRegistered: Boolean = true
        var connectAccepted: Boolean = true
        var connectDelayMs: Long? = 100L
        var completeDisconnect: Boolean = true
        var connectCalls: Int = 0
        var disconnectCalls: Int = 0

        override fun state(address: String): HostLinkState =
            states[address] ?: HostLinkState.DISCONNECTED

        override fun busyAddresses(): List<String> =
            states.filterValues { it != HostLinkState.DISCONNECTED }.keys.toList()

        override fun connect(address: String): Boolean {
            connectCalls++
            if (!connectAccepted) return false
            states[address] = HostLinkState.CONNECTING
            connectDelayMs?.let { delay ->
                scheduler.postDelayed(delay, "connect-$address-$connectCalls") {
                    states[address] = HostLinkState.CONNECTED
                }
            }
            return true
        }

        override fun disconnect(address: String): Boolean {
            disconnectCalls++
            states[address] = HostLinkState.DISCONNECTING
            scheduler.postDelayed(50, "disconnect-$address") {
                if (completeDisconnect) states[address] = HostLinkState.DISCONNECTED
            }
            return true
        }
    }

    private fun request(
        transaction: HidConnectionTransaction,
        address: String,
        requireFresh: Boolean = false,
        allowHostSwitch: Boolean = true,
        isAutomatic: Boolean = false,
    ): MutableList<HidConnectionResult> {
        val results = mutableListOf<HidConnectionResult>()
        transaction.requestConnect(
            HidConnectRequest(
                address = address,
                requireFreshConnection = requireFresh,
                allowHostSwitch = allowHostSwitch,
                isAutomatic = isAutomatic,
                onResult = { results += it },
            ),
        )
        return results
    }

    @Test
    fun alreadyConnectedCompletesWithoutIssuingConnect() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply {
            states["A"] = HostLinkState.CONNECTED
        }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "A")

        assertEquals(listOf(HidConnectionResult.CONNECTED), results)
        assertEquals(0, facade.connectCalls)
    }

    @Test
    fun waitsForRealConnectedState() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply { connectDelayMs = 150 }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "A")
        scheduler.advanceBy(300)

        assertEquals(listOf(HidConnectionResult.CONNECTED), results)
        assertEquals(1, facade.connectCalls)
    }

    @Test
    fun rejectedCommandRetriesThenFails() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply { connectAccepted = false }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "A")
        scheduler.advanceBy(5_000)

        assertEquals(listOf(HidConnectionResult.COMMAND_REJECTED), results)
        assertEquals(2, facade.connectCalls)
    }

    @Test
    fun missingCallbackTimesOutAfterRetries() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply { connectDelayMs = null }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "A")
        scheduler.advanceBy(25_000)

        assertEquals(listOf(HidConnectionResult.TIMED_OUT), results)
        // 第二次尝试加入现有 CONNECTING 握手，不应重复下发 connect。
        assertEquals(1, facade.connectCalls)
    }

    @Test
    fun freshConnectionDisconnectsPreviousHostFirst() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply {
            states["A"] = HostLinkState.CONNECTED
        }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "B", requireFresh = true)
        scheduler.advanceBy(500)

        assertEquals(listOf(HidConnectionResult.CONNECTED), results)
        assertEquals(1, facade.disconnectCalls)
        assertEquals(HostLinkState.DISCONNECTED, facade.state("A"))
        assertEquals(1, facade.connectCalls)
    }

    @Test
    fun hostSwitchCanBeRefused() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply {
            states["A"] = HostLinkState.CONNECTED
        }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "B", allowHostSwitch = false)

        assertEquals(listOf(HidConnectionResult.HOST_ALREADY_CONNECTED), results)
        assertEquals(0, facade.connectCalls)
    }

    @Test
    fun unregisteredHidRejectsConnect() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply { isRegistered = false }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val results = request(transaction, "A")

        assertEquals(listOf(HidConnectionResult.NOT_REGISTERED), results)
        assertEquals(0, facade.connectCalls)
    }

    @Test
    fun disconnectAllReportsTimeoutWhenHostStaysConnected() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply {
            states["A"] = HostLinkState.CONNECTED
            completeDisconnect = false
        }
        val transaction = HidConnectionTransaction(facade, scheduler)

        var result: Boolean? = null
        transaction.requestDisconnectAll { result = it }
        scheduler.advanceBy(4_000)

        assertFalse(result ?: true)
        assertEquals(1, facade.disconnectCalls)
    }

    @Test
    fun manualRequestSupersedesActiveAutomaticAttempt() {
        val scheduler = ManualHidScheduler()
        val facade = FakeLinkFacade(scheduler).apply { connectDelayMs = null }
        val transaction = HidConnectionTransaction(facade, scheduler)

        val automaticResults = request(transaction, "A", isAutomatic = true)
        val manualResults = request(transaction, "B")
        scheduler.advanceBy(100)

        assertEquals(listOf(HidConnectionResult.CANCELLED), automaticResults)
        assertTrue(manualResults.isEmpty())
        assertEquals(2, facade.connectCalls)
        assertEquals(HostLinkState.CONNECTING, facade.state("B"))
    }
}
