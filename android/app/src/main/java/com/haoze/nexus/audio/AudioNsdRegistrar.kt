package com.haoze.nexus.audio

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log

class AudioNsdRegistrar(private val context: Context) {

    companion object {
        private const val TAG = "AudioNsdRegistrar"
    }

    private var nsd: NsdManager? = null
    private var registration: NsdManager.RegistrationListener? = null
    private var pending: Pair<AudioSettings, AudioMode>? = null

    fun register(settings: AudioSettings, mode: AudioMode = AudioMode.SPEAKER) {
        if (registration != null) return
        if (!AudioPermissions.hasLocalNetworkPermission(context)) {
            Log.w(TAG, "skip advertising: local network permission not granted")
            return
        }

        nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val friendly = DeviceIdentity.friendlyName(LocaleManager.wrap(context))
        val info = NsdServiceInfo().apply {
            serviceName = "Nexus-$friendly"
            serviceType = "_nexus._udp."
            port = NexusProtocol.port
            setAttribute("role", "speaker")
            setAttribute("mode", mode.preference)
            setAttribute("device_id", settings.deviceId)
            setAttribute("codec", "opus")
            setAttribute("sample_rate", NexusProtocol.sampleRate.toString())
            setAttribute("channels", NexusProtocol.channels.toString())
            setAttribute("bitrate", (settings.initialBitrateKbps * 1000).toString())
            setAttribute("frame_ms", NexusProtocol.supportedFrameMilliseconds.joinToString(","))
            setAttribute("current_frame_ms", settings.frameMs.toString())
            setAttribute("settings_updated_at", settings.updatedAtMs.toString())
            setAttribute("settings_device_id", settings.settingsDeviceId)
        }

        registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {
                Log.i(TAG, "advertising ${i.serviceName}")
            }

            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) {
                Log.e(TAG, "NSD registration failed: $e")
                registration = null
            }

            override fun onServiceUnregistered(i: NsdServiceInfo) {
                registration = null
                pending?.let { (settings, mode) ->
                    pending = null
                    register(settings, mode)
                }
            }

            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {
                Log.e(TAG, "NSD unregistration failed: $e")
            }
        }

        try {
            nsd?.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException registering NSD service (missing local network permission?): ${e.message}", e)
            registration = null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register NSD service: ${e.message}", e)
            registration = null
        }
    }

    fun update(settings: AudioSettings, mode: AudioMode) {
        val active = registration
        if (active == null) {
            register(settings, mode)
            return
        }
        pending = settings to mode
        try {
            nsd?.unregisterService(active)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to re-register NSD service: ${e.message}")
            pending = null
            registration = null
            register(settings, mode)
        }
    }

    fun unregister() {
        pending = null
        registration?.let {
            try {
                nsd?.unregisterService(it)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to unregister NSD service: ${e.message}")
            }
        }
        registration = null
        nsd = null
    }
}
