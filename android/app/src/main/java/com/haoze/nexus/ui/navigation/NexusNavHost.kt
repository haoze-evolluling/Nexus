package com.haoze.nexus.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haoze.nexus.ui.design.theme.BackgroundLayer
import com.haoze.nexus.ui.design.theme.LocalBackgroundRenderState
import com.haoze.nexus.ui.design.theme.LocalThemeConfig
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
        nexusEntry<NexusRoute.Main>(NavSwipeDirection.None, backdrop = false, content)
        nexusEntry<NexusRoute.SettingsRoot>(swipeDismiss, backdrop = true, content)

        // 外观
        nexusEntry<NexusRoute.Appearance>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.Theme>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.AppearanceBackground>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.AppearanceMotion>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.BottomBar>(swipeDismiss, backdrop = true, content)

        // 输入与反馈
        nexusEntry<NexusRoute.InputFeedback>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.InputKeyboard>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.InputPointer>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.InputGamepad>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.Feedback>(swipeDismiss, backdrop = true, content)

        // 连接与音频
        nexusEntry<NexusRoute.ConnectionAudio>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.Connection>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.Audio>(swipeDismiss, backdrop = true, content)

        // 通用
        nexusEntry<NexusRoute.General>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.Language>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.DataManagement>(swipeDismiss, backdrop = true, content)

        // 关于
        nexusEntry<NexusRoute.About>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.AboutInfo>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.AboutSupport>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.Sponsor>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.SponsorList>(swipeDismiss, backdrop = true, content)

        nexusEntry<NexusRoute.Agent>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.TvRemote>(swipeDismiss, backdrop = true, content)
        nexusEntry<NexusRoute.DeviceList>(swipeDismiss, backdrop = true, content)
    }
}

private inline fun <reified T : NexusRoute> NavEntryBuilder.nexusEntry(
    swipeDismiss: NavSwipeDirection,
    backdrop: Boolean,
    noinline content: @Composable (Modifier, NexusRoute) -> Unit
) {
    entry<T>(swipeDismiss = swipeDismiss) { route ->
        if (backdrop) {
            NexusEntryBackdrop {
                content(Modifier, route)
            }
        } else {
            content(Modifier, route)
        }
    }
}

/**
 * 子页面自绘与主题一致的背景，保证 NavDisplay 叠层时顶层页面不透明，
 * 避免下层页面内容透过透明 Scaffold 显示。
 */
@Composable
private fun NexusEntryBackdrop(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        BackgroundLayer(
            config = LocalThemeConfig.current,
            renderState = LocalBackgroundRenderState.current,
            extractSeed = false
        )
        content()
    }
}
