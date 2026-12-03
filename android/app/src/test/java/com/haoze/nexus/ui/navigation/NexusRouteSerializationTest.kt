package com.haoze.nexus.ui.navigation

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class NexusRouteSerializationTest {

    @Test
    fun allRoutesRoundTripThroughJson() {
        val routes = listOf(
            NexusRoute.Main,
            NexusRoute.SettingsRoot,
            NexusRoute.Appearance,
            NexusRoute.Theme,
            NexusRoute.Input,
            NexusRoute.Feedback,
            NexusRoute.Connection,
            NexusRoute.Audio,
            NexusRoute.Language,
            NexusRoute.DataManagement,
            NexusRoute.About,
            NexusRoute.Sponsor,
            NexusRoute.SponsorList,
            NexusRoute.BottomBar,
            NexusRoute.Agent,
            NexusRoute.TvRemote,
            NexusRoute.DeviceList,
        )

        val serializer = ListSerializer(NexusRoute.serializer())
        val encoded = Json.encodeToString(serializer, routes)
        val decoded = Json.decodeFromString(serializer, encoded)

        assertEquals(routes, decoded)
    }
}
