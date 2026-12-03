package com.haoze.nexus.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition

/**
 * 主壳层导航宿主：使用 miuix NavDisplay 渲染返回栈，
 * 统一获得预测性返回、侧滑返回、圆角裁切与遮罩效果。
 */
@Composable
fun NexusNavHost(
    navigator: NexusNavigator,
    transition: NavTransition,
    effects: NavDisplayEffects,
    modifier: Modifier = Modifier,
    swipeDismiss: NavSwipeDirection = NavSwipeDirection.None,
    onBack: () -> Unit = { navigator.pop() },
    content: @Composable (Modifier, NexusRoute) -> Unit
) {
    NavDisplay(
        backStack = navigator.backStack,
        modifier = modifier,
        onBack = onBack,
        transition = transition,
        effects = effects,
    ) {
        nexusEntry<NexusRoute.Main>(NavSwipeDirection.None, content)
        nexusEntry<NexusRoute.SettingsRoot>(swipeDismiss, content)
        nexusEntry<NexusRoute.Appearance>(swipeDismiss, content)
        nexusEntry<NexusRoute.Theme>(swipeDismiss, content)
        nexusEntry<NexusRoute.Input>(swipeDismiss, content)
        nexusEntry<NexusRoute.Feedback>(swipeDismiss, content)
        nexusEntry<NexusRoute.Connection>(swipeDismiss, content)
        nexusEntry<NexusRoute.Audio>(swipeDismiss, content)
        nexusEntry<NexusRoute.Language>(swipeDismiss, content)
        nexusEntry<NexusRoute.DataManagement>(swipeDismiss, content)
        nexusEntry<NexusRoute.About>(swipeDismiss, content)
        nexusEntry<NexusRoute.Sponsor>(swipeDismiss, content)
        nexusEntry<NexusRoute.SponsorList>(swipeDismiss, content)
        nexusEntry<NexusRoute.BottomBar>(swipeDismiss, content)
        nexusEntry<NexusRoute.Agent>(swipeDismiss, content)
        nexusEntry<NexusRoute.TvRemote>(swipeDismiss, content)
        nexusEntry<NexusRoute.DeviceList>(swipeDismiss, content)
    }
}

private inline fun <reified T : NexusRoute> NavEntryBuilder.nexusEntry(
    swipeDismiss: NavSwipeDirection,
    noinline content: @Composable (Modifier, NexusRoute) -> Unit
) {
    entry<T>(swipeDismiss = swipeDismiss) { route ->
        content(Modifier, route)
    }
}
