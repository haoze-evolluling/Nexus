package com.haoze.nexus.ui.audio

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.haoze.nexus.R
import com.haoze.nexus.audio.AudioMicUplinkManager
import com.haoze.nexus.audio.AudioMode
import com.haoze.nexus.audio.AudioPermissions
import com.haoze.nexus.audio.AudioReceiverService
import com.haoze.nexus.audio.CalibrationPhase
import com.haoze.nexus.audio.ConnectionBus
import com.haoze.nexus.audio.ConnectionState
import com.haoze.nexus.audio.MicUplinkBus
import com.haoze.nexus.audio.PcConnector
import com.haoze.nexus.audio.PcDevice
import com.haoze.nexus.audio.PcDiscovery
import com.haoze.nexus.audio.PeerCalibrationState
import com.haoze.nexus.audio.SettingsRepository
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun AudioReceiverScreen(
    discovery: PcDiscovery,
    connector: PcConnector,
    selfId: String,
    selfName: String,
    receiverRunning: Boolean,
    localNetworkGranted: Boolean = true,
    onRequestLocalNetwork: () -> Unit = {},
    onConnect: (PcDevice) -> Unit,
    onDisconnect: (PcDevice) -> Unit,
    onBack: () -> Unit,
    showBackIcon: Boolean = true,
    contentBottomPadding: androidx.compose.ui.unit.Dp = 0.dp
) {
    val devices by discovery.devices.collectAsState()
    val androidDevices by discovery.androidDevices.collectAsState()
    val activePc by ConnectionBus.activePc.collectAsState()
    val authPrompt by ConnectionBus.authPrompt.collectAsState()
    val calibration by ConnectionBus.calibration.collectAsState()
    val reconnectProgress by ConnectionBus.reconnectProgress.collectAsState()
    val peerCalibration by ConnectionBus.peerCalibration.collectAsState()
    val mode by ConnectionBus.mode.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        ConnectionBus.mode.value = SettingsRepository(context.applicationContext).mode.first()
    }

    // 麦克风权限申请与前台服务动作放在页面内部，避免不同宿主
    // （主壳层 / 独立 Activity）漏接回调导致开关点了没有反应。
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            MicUplinkBus.errorRes.value = null
            if (ConnectionBus.activePc.value != null) sendMicAction(context, true)
        } else {
            MicUplinkBus.errorRes.value = R.string.mic_uplink_permission_denied
        }
    }
    val onModeSelect: (AudioMode) -> Unit = { next ->
        if (activePc == null) {
            MicUplinkBus.errorRes.value = null
            ConnectionBus.mode.value = next
            scope.launch { SettingsRepository(context.applicationContext).setMode(next) }
            if (next.isMicrophone) {
                if (!AudioPermissions.hasRecordAudioPermission(context)) {
                    micPermissionLauncher.launch(AudioPermissions.PERMISSION_RECORD_AUDIO)
                }
            } else {
                sendMicAction(context, false)
            }
        }
    }

    LaunchedEffect(Unit) {
        ConnectionBus.messages.collect { msg ->
            scope.launch { snackbar.showSnackbar(resources.getString(msg.resId, *msg.args)) }
        }
    }

    NexusPageScaffold(
        title = stringResource(R.string.home_audio_stream_title),
        onBack = if (showBackIcon) onBack else null,
        snackbarBottomPadding = contentBottomPadding,
        snackbarHostState = snackbar
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                AudioModeCard(
                    mode = mode,
                    enabled = activePc == null,
                    onSelect = onModeSelect,
                )
                val calib = calibration
                AnimatedVisibility(
                    visible = calib != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    if (calib != null) {
                        CalibrationPanel(state = calib, done = calib.phase == CalibrationPhase.DONE)
                    }
                }
                val visibleAndroidDevices = androidDevices.filter { it.deviceId != selfId }
                if (!localNetworkGranted) {
                    LocalNetworkPermissionCard(
                        Modifier.weight(1f).padding(bottom = contentBottomPadding),
                        onGrant = onRequestLocalNetwork,
                    )
                } else if (devices.isEmpty() && visibleAndroidDevices.isEmpty()) {
                    EmptyDevices(Modifier.weight(1f).padding(bottom = contentBottomPadding))
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize().navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp + contentBottomPadding),
                    ) {
                        if (devices.isNotEmpty()) item {
                            Row(
                                Modifier.padding(start = 20.dp, top = 4.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.nearby_pcs), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(
                                    pluralStringResource(R.plurals.device_count, devices.size, devices.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 20.dp),
                                )
                            }
                        }
                        items(devices, key = { it.deviceId }) { pc ->
                            val stateFlow = remember(pc.deviceId) { ConnectionBus.stateOf(pc.deviceId) }
                            val rawState by stateFlow.collectAsState()
                            val effective = if (activePc?.deviceId == pc.deviceId) ConnectionState.CONNECTED else rawState
                            val progress = reconnectProgress[pc.deviceId]
                            PcCard(
                                pc = pc,
                                state = effective,
                                reconnectProgress = progress,
                                onConnect = { onConnect(pc) },
                                onDisconnect = { onDisconnect(pc) },
                            )
                        }
                        if (activePc != null && mode.isMicrophone) {
                            item {
                                val micActive by MicUplinkBus.active.collectAsState()
                                val micError by MicUplinkBus.errorRes.collectAsState()
                                MicModeCard(
                                    active = micActive,
                                    connected = true,
                                    errorRes = micError,
                                    needsPermission = !AudioPermissions.hasRecordAudioPermission(context),
                                    onGrantPermission = {
                                        micPermissionLauncher.launch(AudioPermissions.PERMISSION_RECORD_AUDIO)
                                    },
                                    onRetry = { sendMicAction(context, true) },
                                )
                            }
                        }
                        if (visibleAndroidDevices.isNotEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.nearby_android_devices),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 2.dp),
                                )
                            }
                            items(visibleAndroidDevices, key = { it.deviceId }) { device ->
                                AndroidDeviceCard(device, peerCalibration[device.deviceId] ?: PeerCalibrationState(), activePc != null) {
                                    ConnectionBus.peerCalibrationRequests.add(device)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    authPrompt?.let { prompt ->
        PcAuthDialog(
            prompt = prompt,
            onRespond = { allow, remember ->
                ConnectionBus.decisions.add(Triple(prompt.requestId, allow, remember))
            },
        )
    }
}

private fun sendMicAction(context: Context, enabled: Boolean) {
    val action = if (enabled) {
        AudioMicUplinkManager.ACTION_MIC_ON
    } else {
        AudioMicUplinkManager.ACTION_MIC_OFF
    }
    ContextCompat.startForegroundService(
        context,
        Intent(context, AudioReceiverService::class.java).setAction(action)
    )
}
