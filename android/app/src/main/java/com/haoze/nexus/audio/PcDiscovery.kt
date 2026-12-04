package com.haoze.nexus.audio

import android.content.Context
import android.net.nsd.DiscoveryRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 局域网内一台可连接的 Nexus 电脑。 */
data class PcDevice(
    val deviceId: String,
    val name: String,
    val host: String,
    val port: Int,
    val seenAtMs: Long = System.currentTimeMillis(),
)

/** 局域网内可用于 Nexus 时钟校准的另一台 Android 设备。 */
data class AndroidDevice(
    val deviceId: String,
    val name: String,
    val host: String,
    val port: Int,
    val seenAtMs: Long = System.currentTimeMillis(),
)

/**
 * 浏览局域网中的 Nexus 电脑（role=pc），通过 StateFlow 发布设备列表。
 * NsdManager 同一时刻只允许一个 resolve，因此用队列串行解析。
 */
class PcDiscovery(private val context: Context) {
    private companion object {
        const val TAG = "NexusPcDiscovery"
        const val SERVICE_TYPE = "_nexus._udp."
    }

    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val callbackExecutor = context.mainExecutor
    private val _devices = MutableStateFlow<List<PcDevice>>(emptyList())
    val devices: StateFlow<List<PcDevice>> = _devices
    private val _androidDevices = MutableStateFlow<List<AndroidDevice>>(emptyList())
    val androidDevices: StateFlow<List<AndroidDevice>> = _androidDevices

    private var listener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun start() {
        if (listener != null) return
        // 未授权时不要发起发现：API 37 会因此弹出系统“选择要连接的设备”选择器。
        if (!AudioPermissions.hasLocalNetworkPermission(context)) {
            Log.i(TAG, "local network permission not granted; discovery skipped")
            return
        }
        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "discovery start failed: $errorCode")
                listener = null
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "discovery stop failed: $errorCode")
                listener = null
            }
            override fun onDiscoveryStopped(serviceType: String) { listener = null }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val id = serviceInfo.attributes?.get("device_id")?.decodeToString() ?: return
                upsert { list -> list.filterNot { it.deviceId == id } }
                _androidDevices.value = _androidDevices.value.filterNot { it.deviceId == id }
            }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("nexus")) return
                enqueueResolve(serviceInfo)
            }
        }
        listener = discoveryListener
        try {
            if (Build.VERSION.SDK_INT >= 37) {
                // FLAG_NO_PICKER：没有权限时直接失败，而不是静默弹出系统设备选择器。
                val request = DiscoveryRequest.Builder(SERVICE_TYPE)
                    .setFlags(DiscoveryRequest.FLAG_NO_PICKER)
                    .build()
                nsd.discoverServices(request, callbackExecutor, discoveryListener)
            } else {
                nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException starting service discovery (missing local network permission?): ${e.message}", e)
            listener = null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start service discovery: ${e.message}", e)
            listener = null
        }
    }

    fun stop() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
    }

    private fun enqueueResolve(info: NsdServiceInfo) {
        synchronized(resolveQueue) {
            resolveQueue.addLast(info)
            if (resolving) return
            resolving = true
        }
        // NSD callbacks share one thread on some builds; never block it.
        kotlin.concurrent.thread(name = "nexus-nsd-resolve") { drainResolveQueue() }
    }

    private fun drainResolveQueue() {
        while (true) {
            val next = synchronized(resolveQueue) {
                if (resolveQueue.isEmpty()) {
                    resolving = false
                    return
                }
                resolveQueue.removeFirst()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                resolveServiceInfo(next)
            } else {
                resolveServiceLegacy(next)
            }
        }
    }

    /** API 34+：用回调式解析替换已弃用的 resolveService，并在拿到结果后注销回调。 */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resolveServiceInfo(info: NsdServiceInfo) {
        val latch = java.util.concurrent.CountDownLatch(1)
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                Log.w(TAG, "resolve failed for ${info.serviceName}: $errorCode")
                latch.countDown()
            }
            override fun onServiceInfoCallbackUnregistered() {}
            override fun onServiceLost() {
                runCatching { nsd.unregisterServiceInfoCallback(this) }
                latch.countDown()
            }
            override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                onPcResolved(serviceInfo)
                runCatching { nsd.unregisterServiceInfoCallback(this) }
                latch.countDown()
            }
        }
        try {
            nsd.registerServiceInfoCallback(info, callbackExecutor, callback)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve service ${info.serviceName}: ${e.message}", e)
            latch.countDown()
        }
        latch.await()
    }

    /** API 28–33 回退路径，旧版系统没有回调式解析接口。 */
    @Suppress("DEPRECATION")
    private fun resolveServiceLegacy(info: NsdServiceInfo) {
        val latch = java.util.concurrent.CountDownLatch(1)
        try {
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.w(TAG, "resolve failed for ${serviceInfo.serviceName}: $errorCode")
                    latch.countDown()
                }
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    onPcResolved(serviceInfo)
                    latch.countDown()
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve service ${info.serviceName}: ${e.message}", e)
            latch.countDown()
        }
        latch.await()
    }

    private fun onPcResolved(info: NsdServiceInfo) {
        val attrs = info.attributes ?: return
        val role = attrs["role"]?.decodeToString() ?: return
        val deviceId = attrs["device_id"]?.decodeToString() ?: return
        val host = resolveHost(info) ?: return
        val name = info.serviceName.removePrefix("Nexus-").ifBlank { deviceId.take(8) }
        val mode = AudioMode.fromPreference(attrs["mode"]?.decodeToString())
        if (role == "speaker") {
            // 麦克风模式的设备不参与扬声器校准，避免把它当成另一只音箱。
            if (mode.isMicrophone) return
            val device = AndroidDevice(deviceId, name, host, info.port)
            _androidDevices.value = (_androidDevices.value.filterNot { it.deviceId == deviceId } + device).sortedBy { it.name.lowercase() }
            return
        }
        if (role != "pc") return
        val device = PcDevice(deviceId = deviceId, name = name, host = host, port = info.port)
        upsert { list -> (list.filterNot { it.deviceId == deviceId } + device).sortedBy { it.name.lowercase() } }
    }

    private fun resolveHost(info: NsdServiceInfo): String? {
        val candidates: List<Inet4Address> = if (Build.VERSION.SDK_INT >= 34) {
            info.hostAddresses.filterNot { it.isLoopbackAddress }.filterIsInstance<Inet4Address>()
        } else {
            @Suppress("DEPRECATION")
            val host = info.host
            if (host is Inet4Address && !host.isLoopbackAddress) {
                listOf(host)
            } else {
                val candidateHost = host?.hostAddress ?: info.serviceName
                runCatching {
                    InetAddress.getAllByName(candidateHost).filterNot { it.isLoopbackAddress }.filterIsInstance<Inet4Address>()
                }.getOrNull() ?: emptyList()
            }
        }
        if (candidates.isNotEmpty()) {
            return (findBestSubnetMatch(candidates) ?: candidates.first()).hostAddress
        }
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 34) {
            info.hostAddresses.firstOrNull { !it.isLoopbackAddress }?.hostAddress
        } else {
            info.host?.hostAddress
        }
    }

    private fun findBestSubnetMatch(candidates: List<Inet4Address>): Inet4Address? {
        val localIps = runCatching {
            NetworkInterface.getNetworkInterfaces()?.asSequence()
                ?.filter { !it.isLoopback && it.isUp }
                ?.flatMap { it.inetAddresses.asSequence() }
                ?.filterIsInstance<Inet4Address>()
                ?.filterNot { it.isLoopbackAddress }
                ?.map { it.address }
                ?.toList()
        }.getOrNull() ?: emptyList()

        if (localIps.isEmpty()) return null

        for (prefixBytes in 3 downTo 2) {
            for (local in localIps) {
                val match = candidates.firstOrNull { candidate ->
                    val address = candidate.address
                    address.size == 4 && local.size == 4 &&
                        (0 until prefixBytes).all { address[it] == local[it] }
                }
                if (match != null) return match
            }
        }
        return null
    }

    private fun upsert(transform: (List<PcDevice>) -> List<PcDevice>) {
        _devices.value = transform(_devices.value)
    }
}
