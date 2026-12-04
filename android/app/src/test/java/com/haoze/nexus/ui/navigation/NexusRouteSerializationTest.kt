package com.haoze.nexus.ui.navigation

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusRouteSerializationTest {

    @Test
    fun allRoutesRoundTripThroughJson() {
        // 自动枚举全部路由，新增路由无需同步维护测试清单。
        val routes = NexusRoute::class.sealedSubclasses.map { routeClass ->
            requireNotNull(routeClass.objectInstance) {
                "路由需声明为 data object 才能被自动枚举：${routeClass.qualifiedName}"
            }
        }
        assertTrue(routes.isNotEmpty())

        val serializer = ListSerializer(NexusRoute.serializer())
        val encoded = Json.encodeToString(serializer, routes)
        val decoded = Json.decodeFromString(serializer, encoded)

        assertEquals(routes, decoded)
    }
}
