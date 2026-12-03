package com.haoze.nexus.ui.compose

import android.app.Activity
import android.bluetooth.BluetoothDevice
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.audio.PcConnector
import com.haoze.nexus.audio.PcDiscovery
import com.haoze.nexus.audio.PcTrustRepository
import com.haoze.nexus.audio.SettingsRepository
import com.haoze.nexus.bluetooth.HidProfile
import com.haoze.nexus.macro.Macro
import com.haoze.nexus.macro.MacroRepository
import com.haoze.nexus.ui.navigation.NexusAppActions
import com.haoze.nexus.ui.navigation.NexusAppState
import com.haoze.nexus.ui.navigation.NexusMainScreen

/**
 * 主界面入口。保留原有参数契约，内部委托给新的 BakaSU 风格主壳层。
 */
@Composable
fun NexusApp(
    isConnected: Boolean,
    connectedDeviceName: String?,
    bottomBarItems: List<BottomBarDestination>,
    inputProfile: HidProfile,
    profileSwitching: Boolean,
    onInputProfileChanged: (HidProfile) -> Unit,
    onOpenKeyboard: () -> Unit,
    onOpenTouchpad: () -> Unit,
    onOpenGamepad: () -> Unit,
    onOpenAudioReceiver: () -> Unit,
    onShowDeviceList: () -> Unit,
    showDeviceList: Boolean,
    pairedDevices: List<BluetoothDevice>,
    deviceListPermissionDenied: Boolean,
    connectingDeviceAddress: String?,
    connectedDeviceAddress: String?,
    lastConnectedDeviceAddress: String?,
    onDismissDeviceList: () -> Unit,
    onConnectDevice: (BluetoothDevice) -> Unit,
    onDisconnectDevice: () -> Unit,
    onConnectionTimeout: () -> Unit,
    // Audio receiver
    audioDiscovery: PcDiscovery,
    audioConnector: PcConnector,
    audioRepository: SettingsRepository,
    audioTrustRepository: PcTrustRepository,
    audioSelfId: String,
    audioSelfName: String,
    audioReceiverRunning: Boolean,
    localNetworkGranted: Boolean,
    onRequestLocalNetwork: () -> Unit,
    onAudioConnect: (com.haoze.nexus.audio.PcDevice) -> Unit,
    onAudioDisconnect: (com.haoze.nexus.audio.PcDevice) -> Unit,
    // Core command & Macros
    onCoreCommand: (CoreCommand) -> Unit,
    onMacroClick: (Macro) -> Unit,
    onTvRemoteAction: (TvRemoteAction) -> Unit
) {
    val context = LocalContext.current
    val macroRepository = remember { MacroRepository(context) }
    var showConnectionTimeout by remember { mutableStateOf(false) }

    val state = NexusAppState(
        isConnected = isConnected,
        connectedDeviceName = connectedDeviceName,
        inputProfile = inputProfile,
        bottomBarItems = bottomBarItems,
        audioDiscovery = audioDiscovery,
        audioConnector = audioConnector,
        audioRepository = audioRepository,
        audioTrustRepository = audioTrustRepository,
        audioSelfId = audioSelfId,
        audioSelfName = audioSelfName,
        audioReceiverRunning = audioReceiverRunning,
        localNetworkGranted = localNetworkGranted,
        pairedDevices = pairedDevices,
        deviceListPermissionDenied = deviceListPermissionDenied,
        deviceListVisible = showDeviceList,
        connectingDeviceAddress = connectingDeviceAddress,
        connectedDeviceAddress = connectedDeviceAddress,
        lastConnectedDeviceAddress = lastConnectedDeviceAddress
    )

    val actions = NexusAppActions(
        onInputProfileChanged = onInputProfileChanged,
        onShowDeviceList = onShowDeviceList,
        onDismissDeviceList = onDismissDeviceList,
        onDeviceSelected = onConnectDevice,
        onDisconnectDevice = onDisconnectDevice,
        onConnectionTimeout = {
            onConnectionTimeout()
            onDismissDeviceList()
            showConnectionTimeout = true
        },
        onOpenKeyboard = onOpenKeyboard,
        onOpenTouchpad = onOpenTouchpad,
        onOpenGamepad = onOpenGamepad,
        onOpenAudioReceiver = onOpenAudioReceiver,
        onCoreCommand = onCoreCommand,
        onMacroClick = onMacroClick,
        onTvRemoteAction = onTvRemoteAction,
        onRequestLocalNetwork = onRequestLocalNetwork,
        onAudioConnect = onAudioConnect,
        onAudioDisconnect = onAudioDisconnect,
        onResetMacros = {
            macroRepository.resetToDefaults()
            (context as? Activity)?.recreate()
        }
    )

    NexusMainScreen(state = state, actions = actions)

    if (showConnectionTimeout) {
        ConnectionTimeoutAlertDialog(onDismiss = { showConnectionTimeout = false })
    }

    if (profileSwitching) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            icon = {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .size(28.dp),
                    strokeWidth = 3.dp
                )
            },
            title = { Text(stringResource(R.string.profile_switching_title)) },
            text = { Text(stringResource(R.string.profile_switching_message)) }
        )
    }
}
