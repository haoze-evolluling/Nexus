package com.haoze.nexus.ui.audio

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.haoze.nexus.R
import com.haoze.nexus.audio.ActivePc
import com.haoze.nexus.audio.AudioMicUplinkManager
import com.haoze.nexus.audio.AudioPermissions
import com.haoze.nexus.audio.AudioReceiverService
import com.haoze.nexus.audio.ConnectionBus
import com.haoze.nexus.audio.ConnectionEvent
import com.haoze.nexus.audio.DeviceIdentity
import com.haoze.nexus.audio.LocaleManager
import com.haoze.nexus.audio.MicUplinkBus
import com.haoze.nexus.audio.PcConnector
import com.haoze.nexus.audio.PcDevice
import com.haoze.nexus.audio.PcDiscovery
import com.haoze.nexus.audio.PcTrustRepository
import com.haoze.nexus.audio.SettingsRepository
import com.haoze.nexus.ui.design.theme.NexusTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AudioReceiverActivity : com.haoze.nexus.AppLocalizedActivity() {
    private val audioPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        localNetworkGranted = AudioPermissions.hasLocalNetworkPermission(this)
        if (localNetworkGranted) {
            startReceiver()
            discovery.start()
        } else {
            Toast.makeText(this, R.string.toast_local_network_denied, Toast.LENGTH_SHORT).show()
        }
    }
    private val recordAudioLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            sendMicAction(true)
        } else {
            MicUplinkBus.errorRes.value = R.string.mic_uplink_permission_denied
            Toast.makeText(this, R.string.mic_uplink_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }
    private val discovery by lazy { PcDiscovery(this) }
    private val connector = PcConnector()
    private val repository by lazy { SettingsRepository(applicationContext) }
    private val trustRepository by lazy { PcTrustRepository(applicationContext) }
    private var selfId by mutableStateOf("")
    private val selfName: String by lazy { DeviceIdentity.friendlyName(applicationContext) }
    private var receiverRunning by mutableStateOf(false)
    private var localNetworkGranted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        localNetworkGranted = AudioPermissions.hasLocalNetworkPermission(this)
        lifecycleScope.launch(Dispatchers.IO) { selfId = repository.settings.first().deviceId }
        setContent {
            NexusTheme {
                AudioReceiverScreen(
                    discovery = discovery,
                    connector = connector,
                    selfId = selfId,
                    selfName = selfName,
                    receiverRunning = receiverRunning,
                    localNetworkGranted = localNetworkGranted,
                    onRequestLocalNetwork = ::requestLocalNetwork,
                    onConnect = ::connectToPc,
                    onDisconnect = ::disconnectFromPc,
                    onMicToggle = ::toggleMic,
                    onBack = { finish() }
                )
            }
        }
        ensureReceiverRunning()
    }

    override fun onStart() {
        super.onStart()
        discovery.start()
    }

    override fun onStop() {
        super.onStop()
        discovery.stop()
    }

    private fun ensureReceiverRunning() {
        if (!localNetworkGranted) return
        startReceiver()
    }

    private fun requestLocalNetwork() {
        val request = AudioPermissions.getLocalNetworkPermissionRequest()
        if (request.isEmpty()) {
            localNetworkGranted = true
            startReceiver()
            return
        }
        audioPermissionsLauncher.launch(request)
    }

    private fun startReceiver() {
        ContextCompat.startForegroundService(this, Intent(this, AudioReceiverService::class.java))
        receiverRunning = true
    }

    private fun connectToPc(pc: PcDevice) {
        if (selfId.isEmpty()) return
        ensureReceiverRunning()
        val requestId = selfId
        lifecycleScope.launch(Dispatchers.IO) {
            val result = connector.request(pc, requestId, selfName)
            if (result is PcConnector.ConnectResult.Accepted) {
                runCatching {
                    val actualHost = result.verifiedHost.ifEmpty { pc.host }
                    ConnectionBus.queuedSender = ActivePc(pc.deviceId, pc.name, java.net.InetAddress.getByName(actualHost), nonce = result.nonce)
                    trustRepository.trust(pc.deviceId, pc.name)
                }
            } else if (result is PcConnector.ConnectResult.Denied) {
                ConnectionBus.notify(R.string.pc_denied)
            } else if (result is PcConnector.ConnectResult.Timeout) {
                ConnectionBus.notify(R.string.pc_connect_failed, pc.name)
            }
        }
    }

    private fun disconnectFromPc(pc: PcDevice) {
        if (selfId.isEmpty()) return
        ConnectionBus.transition(pc.deviceId, ConnectionEvent.LOCAL_DISCONNECT)
        ConnectionBus.localDisconnects.add(pc.deviceId)
    }

    private fun toggleMic(enabled: Boolean) {
        MicUplinkBus.errorRes.value = null
        if (!enabled) {
            sendMicAction(false)
        } else if (AudioPermissions.hasRecordAudioPermission(this)) {
            sendMicAction(true)
        } else {
            recordAudioLauncher.launch(AudioPermissions.PERMISSION_RECORD_AUDIO)
        }
    }

    private fun sendMicAction(enabled: Boolean) {
        val action = if (enabled) {
            AudioMicUplinkManager.ACTION_MIC_ON
        } else {
            AudioMicUplinkManager.ACTION_MIC_OFF
        }
        ContextCompat.startForegroundService(
            this,
            Intent(this, AudioReceiverService::class.java).setAction(action)
        )
    }
}
