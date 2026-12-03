package com.haoze.nexus.ui.navigation

/** 主壳层内部的子页面路由（不含底栏页签）。 */
sealed interface NexusRoute {
    data object Main : NexusRoute
    data object SettingsRoot : NexusRoute
    data object Appearance : NexusRoute
    data object Theme : NexusRoute
    data object Input : NexusRoute
    data object Feedback : NexusRoute
    data object Connection : NexusRoute
    data object Audio : NexusRoute
    data object Language : NexusRoute
    data object DataManagement : NexusRoute
    data object About : NexusRoute
    data object Sponsor : NexusRoute
    data object SponsorList : NexusRoute
    data object BottomBar : NexusRoute
    data object Agent : NexusRoute
    data object TvRemote : NexusRoute
    data object DeviceList : NexusRoute
}
