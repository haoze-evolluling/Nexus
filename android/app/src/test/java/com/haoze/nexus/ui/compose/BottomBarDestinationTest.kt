package com.haoze.nexus.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Test

class BottomBarDestinationTest {

    @Test
    fun nullOrBlankJsonFallsBackToDefaults() {
        assertEquals(BottomBarDestination.DEFAULT_DESTINATIONS, BottomBarDestination.parseJsonList(null))
        assertEquals(BottomBarDestination.DEFAULT_DESTINATIONS, BottomBarDestination.parseJsonList("   "))
    }

    @Test
    fun malformedJsonFallsBackToDefaults() {
        assertEquals(BottomBarDestination.DEFAULT_DESTINATIONS, BottomBarDestination.parseJsonList("not json"))
    }

    @Test
    fun unknownIdsAreIgnoredAndDuplicatesRemoved() {
        val parsed = BottomBarDestination.parseJsonList(
            "[\"home\",\"agent\",\"agent\",\"unknown\",\"settings\"]"
        )

        assertEquals(
            listOf(BottomBarDestination.HOME, BottomBarDestination.AGENT, BottomBarDestination.SETTINGS),
            parsed
        )
    }

    @Test
    fun fewerThanMinimumFallsBackToDefaults() {
        assertEquals(
            BottomBarDestination.DEFAULT_DESTINATIONS,
            BottomBarDestination.parseJsonList("[\"home\"]")
        )
    }

    @Test
    fun moreThanMaximumIsTruncated() {
        val parsed = BottomBarDestination.parseJsonList(
            "[\"home\",\"agent\",\"tv_remote\",\"settings\",\"audio_receiver\"]"
        )

        assertEquals(BottomBarDestination.MAX_COUNT, parsed.size)
        assertEquals(
            listOf(
                BottomBarDestination.HOME,
                BottomBarDestination.AGENT,
                BottomBarDestination.TV_REMOTE,
                BottomBarDestination.SETTINGS
            ),
            parsed
        )
    }

    @Test
    fun serializationDeduplicatesAndRoundTrips() {
        val serialized = BottomBarDestination.toJsonList(
            listOf(
                BottomBarDestination.HOME,
                BottomBarDestination.AGENT,
                BottomBarDestination.AGENT
            )
        )

        assertEquals(
            listOf(BottomBarDestination.HOME, BottomBarDestination.AGENT),
            BottomBarDestination.parseJsonList(serialized)
        )
    }

    @Test
    fun serializationBelowMinimumFallsBackToDefaults() {
        val serialized = BottomBarDestination.toJsonList(listOf(BottomBarDestination.AGENT))

        assertEquals(
            BottomBarDestination.DEFAULT_DESTINATIONS,
            BottomBarDestination.parseJsonList(serialized)
        )
    }
}
