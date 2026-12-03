package com.haoze.nexus.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HidRetryPolicyTest {

    @Test
    fun delayGrowsExponentiallyAndCapsAtMaximum() {
        val policy = HidRetryPolicy(
            maxAttempts = 5,
            initialDelayMs = 100,
            maxDelayMs = 1_000,
            jitterRatio = 0.0,
        )

        assertEquals(100, policy.delayMillis(1, 0.0))
        assertEquals(200, policy.delayMillis(2, 0.0))
        assertEquals(400, policy.delayMillis(3, 0.0))
        assertEquals(800, policy.delayMillis(4, 0.0))
        assertEquals(1_000, policy.delayMillis(5, 0.0))
    }

    @Test
    fun jitterStaysWithinConfiguredBand() {
        val policy = HidRetryPolicy(
            maxAttempts = 3,
            initialDelayMs = 1_000,
            maxDelayMs = 1_000,
            jitterRatio = 0.25,
        )

        assertEquals(750, policy.delayMillis(1, -1.0))
        assertEquals(1_000, policy.delayMillis(1, 0.0))
        assertEquals(1_250, policy.delayMillis(1, 1.0))
    }

    @Test
    fun onlySynchronousRejectionsSuggestIncompatibleFirmware() {
        assertTrue(HidFailure.REGISTRATION_REJECTED.indicatesLikelyDeviceIncompatibility())
        assertTrue(HidFailure.BINDING_REJECTED.indicatesLikelyDeviceIncompatibility())
        assertFalse(HidFailure.REGISTRATION_TIMEOUT.indicatesLikelyDeviceIncompatibility())
        assertFalse(HidFailure.BINDING_TIMEOUT.indicatesLikelyDeviceIncompatibility())
        assertFalse(HidFailure.TEARDOWN_FAILED.indicatesLikelyDeviceIncompatibility())
    }

    @Test
    fun previouslyRegisteredFirmwareIsNeverDiagnosedAsIncompatible() {
        assertTrue(
            shouldDiagnoseHidIncompatibility(
                failure = HidFailure.REGISTRATION_REJECTED,
                previouslyRegistered = false,
            ),
        )
        assertFalse(
            shouldDiagnoseHidIncompatibility(
                failure = HidFailure.REGISTRATION_REJECTED,
                previouslyRegistered = true,
            ),
        )
    }
}
