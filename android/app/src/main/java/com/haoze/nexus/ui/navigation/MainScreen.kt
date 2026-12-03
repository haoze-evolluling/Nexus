package com.haoze.nexus.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.ui.audio.AudioReceiverScreen
import com.haoze.nexus.ui.compose.BottomBarDestination
import com.haoze.nexus.ui.compose.TvRemoteScreen
import com.haoze.nexus.ui.design.component.LocalBlurState
import com.haoze.nexus.ui.design.component.LocalHandlePageChange
import com.haoze.nexus.ui.design.component.LocalPagerPage
import com.haoze.nexus.ui.design.component.LocalPagerState
import com.haoze.nexus.ui.design.component.LocalPortraitState
import com.haoze.nexus.ui.design.component.LocalSelectedPage
import com.haoze.nexus.ui.design.component.LocalSnackbarHost
import com.haoze.nexus.ui.design.component.blurSource
import com.haoze.nexus.ui.design.component.rememberMaterial3BlurBackdrop
import com.haoze.nexus.ui.design.motion.nexusNavTransition
import com.haoze.nexus.ui.design.motion.rememberNexusNavEffects
import com.haoze.nexus.ui.design.motion.rememberSwipeBackDirection
import com.haoze.nexus.ui.design.theme.NexusThemeHolder
import com.haoze.nexus.ui.screen.agent.AgentPage
import com.haoze.nexus.ui.screen.device.DeviceListPage
import com.haoze.nexus.ui.screen.home.HomePage
import com.haoze.nexus.ui.screen.settings.AboutInfoSettingsPage
import com.haoze.nexus.ui.screen.settings.AboutSettingsPage
import com.haoze.nexus.ui.screen.settings.AboutSupportSettingsPage
import com.haoze.nexus.ui.screen.settings.AppearanceBackgroundPage
import com.haoze.nexus.ui.screen.settings.AppearanceMotionPage
import com.haoze.nexus.ui.screen.settings.AppearanceSettingsPage
import com.haoze.nexus.ui.screen.settings.AudioSettingsPage
import com.haoze.nexus.ui.screen.settings.BottomBarSettingsPage
import com.haoze.nexus.ui.screen.settings.ConnectionAudioSettingsPage
import com.haoze.nexus.ui.screen.settings.ConnectionSettingsPage
import com.haoze.nexus.ui.screen.settings.DataManagementSettingsPage
import com.haoze.nexus.ui.screen.settings.FeedbackSettingsPage
import com.haoze.nexus.ui.screen.settings.GeneralSettingsPage
import com.haoze.nexus.ui.screen.settings.InputFeedbackSettingsPage
import com.haoze.nexus.ui.screen.settings.InputGamepadSettingsPage
import com.haoze.nexus.ui.screen.settings.InputKeyboardSettingsPage
import com.haoze.nexus.ui.screen.settings.InputPointerSettingsPage
import com.haoze.nexus.ui.screen.settings.LanguageSettingsPage
import com.haoze.nexus.ui.screen.settings.SettingsPage
import com.haoze.nexus.ui.screen.settings.SponsorListSettingsPage
import com.haoze.nexus.ui.screen.settings.SponsorSettingsPage
import com.haoze.nexus.ui.screen.settings.ThemeSettingsPage
import kotlinx.coroutines.launch

private val BottomContentPadding = 120.dp

@Composable
fun NexusMainScreen(
    state: NexusAppState,
    actions: NexusAppActions,
    modifier: Modifier = Modifier
) {
    val items = state.bottomBarItems
    val navigator = rememberNexusNavigator()
    val pagerState = rememberPagerState(initialPage = 0) { items.size.coerceAtLeast(1) }
    val scope = rememberCoroutineScope()
    val snackbarHosts = remember(items.size) { List(items.size) { SnackbarHostState() } }

    val themeConfig = NexusThemeHolder.config
    val transition = remember(themeConfig.navAnimationStyle, themeConfig.navExitDirection) {
        nexusNavTransition(themeConfig.navAnimationStyle, themeConfig.navExitDirection)
    }
    val navEffects = rememberNexusNavEffects(themeConfig.navAnimationStyle)
    val swipeDismiss = rememberSwipeBackDirection(themeConfig.navSwipeDismiss)

    fun selectPage(index: Int) {
        if (navigator.current == NexusRoute.DeviceList) actions.onDismissDeviceList()
        navigator.popToMain()
        if (index in items.indices) {
            scope.launch { pagerState.animateScrollToPage(index) }
        }
    }

    fun openDeviceList() {
        actions.onShowDeviceList()
        navigator.push(NexusRoute.DeviceList)
    }

    fun openDestination(
        destination: BottomBarDestination,
        fallback: () -> Unit
    ) {
        val index = items.indexOf(destination)
        if (index >= 0) selectPage(index) else fallback()
    }

    // 系统返回、预测性返回与侧滑返回共用同一出口，保证设备列表状态同步。
    fun navigateBack() {
        if (navigator.current == NexusRoute.DeviceList) actions.onDismissDeviceList()
        navigator.pop()
    }

    val currentPage = pagerState.currentPage

    // 连接成功或业务层关闭设备列表时，自动退回主界面；旋转重建时也可恢复页面。
    LaunchedEffect(state.deviceListVisible) {
        if (state.deviceListVisible) {
            if (navigator.current != NexusRoute.DeviceList) {
                navigator.push(NexusRoute.DeviceList)
            }
        } else if (navigator.current == NexusRoute.DeviceList) {
            navigator.pop()
        }
    }

    BackHandler(enabled = !navigator.canPop && currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    val blurBackdrop = rememberMaterial3BlurBackdrop(enableBlur = true)
    val subPageBottomPadding =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp

    CompositionLocalProvider(
        LocalNavigator provides navigator,
        LocalPagerState provides pagerState,
        LocalSelectedPage provides currentPage,
        LocalHandlePageChange provides { selectPage(it) },
        LocalPortraitState provides true,
        LocalBlurState provides blurBackdrop
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            NexusNavHost(
                navigator = navigator,
                transition = transition,
                effects = navEffects,
                modifier = Modifier.fillMaxSize(),
                swipeDismiss = swipeDismiss,
                onBack = ::navigateBack
            ) { hostModifier, route ->
                if (route == NexusRoute.Main) {
                    Box(Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize().blurSource(),
                            beyondViewportPageCount = (items.size - 1).coerceAtLeast(1)
                        ) { page ->
                            val destination = items.getOrNull(page)
                            if (destination != null) {
                                CompositionLocalProvider(
                                    LocalSnackbarHost provides snackbarHosts.getOrElse(page) { SnackbarHostState() },
                                    LocalPagerPage provides page
                                ) {
                                    when (destination) {
                                        BottomBarDestination.HOME -> HomePage(
                                            onShowDeviceList = ::openDeviceList,
                                            onOpenKeyboard = actions.onOpenKeyboard,
                                            onOpenTouchpad = actions.onOpenTouchpad,
                                            onOpenCombo = actions.onOpenCombo,
                                            onOpenGamepad = actions.onOpenGamepad,
                                            onOpenTvRemote = {
                                                openDestination(BottomBarDestination.TV_REMOTE) {
                                                    navigator.push(NexusRoute.TvRemote)
                                                }
                                            },
                                            onOpenAudioReceiver = {
                                                openDestination(BottomBarDestination.AUDIO_RECEIVER, actions.onOpenAudioReceiver)
                                            },
                                            onOpenAgent = {
                                                openDestination(BottomBarDestination.AGENT) {
                                                    navigator.push(NexusRoute.Agent)
                                                }
                                            },
                                            onOpenSettings = {
                                                openDestination(BottomBarDestination.SETTINGS) {
                                                    navigator.push(NexusRoute.SettingsRoot)
                                                }
                                            },
                                            bottomPadding = BottomContentPadding
                                        )

                                        BottomBarDestination.AUDIO_RECEIVER -> AudioReceiverScreen(
                                            discovery = state.audioDiscovery,
                                            connector = state.audioConnector,
                                            selfId = state.audioSelfId,
                                            selfName = state.audioSelfName,
                                            receiverRunning = state.audioReceiverRunning,
                                            localNetworkGranted = state.localNetworkGranted,
                                            onRequestLocalNetwork = actions.onRequestLocalNetwork,
                                            onConnect = actions.onAudioConnect,
                                            onDisconnect = actions.onAudioDisconnect,
                                            onBack = {},
                                            showBackIcon = false,
                                            contentBottomPadding = BottomContentPadding
                                        )

                                        BottomBarDestination.AGENT -> AgentPage(
                                            isConnected = state.isConnected,
                                            connectedDeviceName = state.connectedDeviceName,
                                            onBack = {},
                                            onCoreCommand = actions.onCoreCommand,
                                            onMacroClick = actions.onMacroClick,
                                            showBackIcon = false,
                                            contentBottomPadding = BottomContentPadding
                                        )

                                        BottomBarDestination.TV_REMOTE -> TvRemoteScreen(
                                            enabled = state.isConnected,
                                            onBack = {},
                                            onAction = actions.onTvRemoteAction,
                                            showBackIcon = false,
                                            contentBottomPadding = BottomContentPadding
                                        )

                                        BottomBarDestination.SETTINGS -> SettingsPage(
                                            onNavigate = { navigator.push(it) },
                                            bottomPadding = BottomContentPadding
                                        )
                                    }
                                }
                            }
                        }
                        MainNavigationBar(
                            destinations = items,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                } else {
                    NexusSubRoute(
                        route = route,
                        state = state,
                        actions = actions,
                        navigator = navigator,
                        bottomPadding = subPageBottomPadding,
                        modifier = hostModifier
                    )
                }
            }
        }
    }
}

@Composable
private fun NexusSubRoute(
    route: NexusRoute,
    state: NexusAppState,
    actions: NexusAppActions,
    navigator: NexusNavigator,
    bottomPadding: Dp,
    modifier: Modifier
) {
    val back: () -> Unit = { navigator.pop() }
    when (route) {
        NexusRoute.Main -> Unit
        NexusRoute.SettingsRoot -> SettingsPage(
            onNavigate = { navigator.push(it) },
            bottomPadding = bottomPadding,
            onBack = back,
            modifier = modifier
        )

        // 外观
        NexusRoute.Appearance -> AppearanceSettingsPage(
            onNavigate = { navigator.push(it) },
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.Theme -> ThemeSettingsPage(
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.AppearanceBackground -> AppearanceBackgroundPage(
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.AppearanceMotion -> AppearanceMotionPage(
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.BottomBar -> BottomBarSettingsPage(onBack = back, bottomPadding = bottomPadding)

        // 输入与反馈
        NexusRoute.InputFeedback -> InputFeedbackSettingsPage(
            onNavigate = { navigator.push(it) },
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.InputKeyboard -> InputKeyboardSettingsPage(onBack = back, bottomPadding = bottomPadding)
        NexusRoute.InputPointer -> InputPointerSettingsPage(onBack = back, bottomPadding = bottomPadding)
        NexusRoute.InputGamepad -> InputGamepadSettingsPage(onBack = back, bottomPadding = bottomPadding)
        NexusRoute.Feedback -> FeedbackSettingsPage(onBack = back, bottomPadding = bottomPadding)

        // 连接与音频
        NexusRoute.ConnectionAudio -> ConnectionAudioSettingsPage(
            onNavigate = { navigator.push(it) },
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.Connection -> ConnectionSettingsPage(
            inputProfile = state.inputProfile,
            onInputProfileChanged = actions.onInputProfileChanged,
            onBack = back,
            bottomPadding = bottomPadding
        )

        NexusRoute.Audio -> AudioSettingsPage(
            repository = state.audioRepository,
            trustRepository = state.audioTrustRepository,
            onBack = back,
            bottomPadding = bottomPadding
        )

        // 通用
        NexusRoute.General -> GeneralSettingsPage(
            onNavigate = { navigator.push(it) },
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.Language -> LanguageSettingsPage(onBack = back, bottomPadding = bottomPadding)
        NexusRoute.DataManagement -> DataManagementSettingsPage(
            onBack = back,
            bottomPadding = bottomPadding
        )

        // 关于
        NexusRoute.About -> AboutSettingsPage(
            onNavigate = { navigator.push(it) },
            onBack = back,
            bottomPadding = bottomPadding,
            modifier = modifier
        )

        NexusRoute.AboutInfo -> AboutInfoSettingsPage(onBack = back, bottomPadding = bottomPadding)
        NexusRoute.AboutSupport -> AboutSupportSettingsPage(
            onNavigate = { navigator.push(it) },
            onBack = back,
            bottomPadding = bottomPadding
        )

        NexusRoute.Sponsor -> SponsorSettingsPage(
            onBack = back,
            bottomPadding = bottomPadding
        )
        NexusRoute.SponsorList -> SponsorListSettingsPage(
            onBack = back,
            bottomPadding = bottomPadding
        )
        NexusRoute.Agent -> AgentPage(
            isConnected = state.isConnected,
            connectedDeviceName = state.connectedDeviceName,
            onBack = back,
            onCoreCommand = actions.onCoreCommand,
            onMacroClick = actions.onMacroClick,
            showBackIcon = true,
            contentBottomPadding = bottomPadding
        )
        NexusRoute.TvRemote -> TvRemoteScreen(
            enabled = state.isConnected,
            onBack = back,
            onAction = actions.onTvRemoteAction,
            showBackIcon = true,
            contentBottomPadding = bottomPadding
        )
        NexusRoute.DeviceList -> DeviceListPage(
            devices = state.pairedDevices,
            permissionDenied = state.deviceListPermissionDenied,
            connectingAddress = state.connectingDeviceAddress,
            connectedAddress = state.connectedDeviceAddress,
            lastConnectedAddress = state.lastConnectedDeviceAddress,
            onBack = {
                actions.onDismissDeviceList()
                navigator.pop()
            },
            onDeviceSelected = actions.onDeviceSelected,
            onDisconnect = actions.onDisconnectDevice,
            onConnectionTimeout = actions.onConnectionTimeout,
            bottomPadding = bottomPadding,
            modifier = modifier
        )
    }
}
