package com.haoze.nexus.ui.navigation

import android.bluetooth.BluetoothDevice
import com.haoze.nexus.audio.PcConnector
import com.haoze.nexus.audio.PcDiscovery
import com.haoze.nexus.audio.PcTrustRepository
import com.haoze.nexus.audio.SettingsRepository
import com.haoze.nexus.bluetooth.HidProfile
import com.haoze.nexus.macro.Macro
import com.haoze.nexus.ui.compose.BottomBarDestination
import com.haoze.nexus.ui.compose.CoreCommand
import com.haoze.nexus.ui.compose.TvRemoteAction

/** 主壳层渲染所需的状态。 */
data class NexusAppState(
    val isConnected: Boolean,
    val connectedDeviceName: String?,
    val inputProfile: HidProfile,
    val bottomBarItems: List<BottomBarDestination>,
    val audioDiscovery: PcDiscovery,
    val audioConnector: PcConnector,
    val audioRepository: SettingsRepository,
    val audioTrustRepository: PcTrustRepository,
    val audioSelfId: String,
    val audioSelfName: String,
    val audioReceiverRunning: Boolean,
    val localNetworkGranted: Boolean,
    val pairedDevices: List<BluetoothDevice>,
    val deviceListPermissionDenied: Boolean,
    val deviceListVisible: Boolean,
    val connectingDeviceAddress: String?,
    val connectedDeviceAddress: String?,
    val lastConnectedDeviceAddress: String?,
)

/** 主壳层向业务层回传的动作。 */
data class NexusAppActions(
    val onInputProfileChanged: (HidProfile) -> Unit,
    val onShowDeviceList: () -> Unit,
    val onDismissDeviceList: () -> Unit,
    val onDeviceSelected: (BluetoothDevice) -> Unit,
    val onDisconnectDevice: () -> Unit,
    val onConnectionTimeout: () -> Unit,
    val onOpenKeyboard: () -> Unit,
    val onOpenTouchpad: () -> Unit,
    val onOpenGamepad: () -> Unit,
    val onOpenAudioReceiver: () -> Unit,
    val onCoreCommand: (CoreCommand) -> Unit,
    val onMacroClick: (Macro) -> Unit,
    val onTvRemoteAction: (TvRemoteAction) -> Unit,
    val onRequestLocalNetwork: () -> Unit,
    val onAudioConnect: (com.haoze.nexus.audio.PcDevice) -> Unit,
    val onAudioDisconnect: (com.haoze.nexus.audio.PcDevice) -> Unit,
    val onResetMacros: () -> Unit,
)
