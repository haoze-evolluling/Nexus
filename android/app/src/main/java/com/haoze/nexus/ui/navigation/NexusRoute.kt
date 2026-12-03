package com.haoze.nexus.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * 主壳层内部的子页面路由（不含底栏页签）。
 *
 * 全部路由均为 [NavKey]，由 miuix NavDisplay 驱动的返回栈持久化与预测性返回使用。
 */
@Serializable
sealed interface NexusRoute : NavKey {
    @Serializable
    data object Main : NexusRoute

    @Serializable
    data object SettingsRoot : NexusRoute

    @Serializable
    data object Appearance : NexusRoute

    @Serializable
    data object Theme : NexusRoute

    @Serializable
    data object Input : NexusRoute

    @Serializable
    data object Feedback : NexusRoute

    @Serializable
    data object Connection : NexusRoute

    @Serializable
    data object Audio : NexusRoute

    @Serializable
    data object Language : NexusRoute

    @Serializable
    data object DataManagement : NexusRoute

    @Serializable
    data object About : NexusRoute

    @Serializable
    data object Sponsor : NexusRoute

    @Serializable
    data object SponsorList : NexusRoute

    @Serializable
    data object BottomBar : NexusRoute

    @Serializable
    data object Agent : NexusRoute

    @Serializable
    data object TvRemote : NexusRoute

    @Serializable
    data object DeviceList : NexusRoute
}
