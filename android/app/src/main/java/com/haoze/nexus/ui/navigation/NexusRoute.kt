package com.haoze.nexus.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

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
    data object AppearanceBackground : NexusRoute

    @Serializable
    data object AppearanceMotion : NexusRoute

    @Serializable
    data object BottomBar : NexusRoute

    @Serializable
    data object InputFeedback : NexusRoute

    @Serializable
    data object InputKeyboard : NexusRoute

    @Serializable
    data object InputPointer : NexusRoute

    @Serializable
    data object InputGamepad : NexusRoute

    @Serializable
    data object Feedback : NexusRoute

    @Serializable
    data object ConnectionAudio : NexusRoute

    @Serializable
    data object Connection : NexusRoute

    @Serializable
    data object Audio : NexusRoute

    @Serializable
    data object General : NexusRoute

    @Serializable
    data object Language : NexusRoute

    @Serializable
    data object DataManagement : NexusRoute

    @Serializable
    data object About : NexusRoute

    @Serializable
    data object AboutInfo : NexusRoute

    @Serializable
    data object AboutSupport : NexusRoute

    @Serializable
    data object Sponsor : NexusRoute

    @Serializable
    data object SponsorList : NexusRoute

    @Serializable
    data object Agent : NexusRoute

    @Serializable
    data object TvRemote : NexusRoute

    @Serializable
    data object DeviceList : NexusRoute
}
