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

    // 外观：主题与色彩、背景与质感、界面与动效、底栏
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

    // 输入与反馈：键盘、指针与滚动、手柄、触感与音效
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

    // 连接与音频：设备与连接、无线音频
    @Serializable
    data object ConnectionAudio : NexusRoute

    @Serializable
    data object Connection : NexusRoute

    @Serializable
    data object Audio : NexusRoute

    // 通用：语言、数据管理
    @Serializable
    data object General : NexusRoute

    @Serializable
    data object Language : NexusRoute

    @Serializable
    data object DataManagement : NexusRoute

    // 关于：应用信息、支持与致谢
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
