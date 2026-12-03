package com.haoze.nexus.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf

/** 轻量子页面返回栈，首项固定为 [NexusRoute.Main]。 */
class NexusNavigator(initial: NexusRoute = NexusRoute.Main) {

    val backStack = mutableStateListOf(initial)

    val current: NexusRoute get() = backStack.last()

    val canPop: Boolean get() = backStack.size > 1

    fun push(route: NexusRoute) {
        if (route == NexusRoute.Main) {
            popToMain()
            return
        }
        if (backStack.lastOrNull() == route) return
        backStack.add(route)
    }

    fun pop(): Boolean {
        if (!canPop) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun popToMain() {
        while (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<NexusNavigator> {
    error("NexusNavigator is not provided")
}
