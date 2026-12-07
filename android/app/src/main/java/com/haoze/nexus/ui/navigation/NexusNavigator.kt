package com.haoze.nexus.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

class NexusNavigator(val backStack: NavBackStack) {

    val current: NexusRoute
        get() = backStack.lastOrNull() as? NexusRoute ?: NexusRoute.Main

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

@Composable
fun rememberNexusNavigator(): NexusNavigator {
    val backStack = rememberNavBackStack<NexusRoute>(NexusRoute.Main)
    return remember(backStack) { NexusNavigator(backStack) }
}

val LocalNavigator = staticCompositionLocalOf<NexusNavigator> {
    error("NexusNavigator is not provided")
}
