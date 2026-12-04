package com.haoze.nexus.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.util.Log
import com.haoze.nexus.R
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Coordinates Bluetooth HID lifecycle: serialized registration, serialized connection
 * transactions, callback generation isolation, sender attachment, and recovery.
 */
class HidConnectionCoordinator(
    private val context: Context,
    private val mainHandler: Handler,
    private val notificationManager: HidNotificationManager,
    private val hidPreferences: HidPreferences,
    private val reconnectManager: HidReconnectManager,
    private val eventManager: HidEventManager,
    private val senderHolder: HidSenderHolder,
    private val bluetoothAdapterProvider: () -> BluetoothAdapter?,
    private val isShuttingDownProvider: () -> Boolean,
) {
    companion object {
        private const val TAG = "BluetoothHidService"
    }

    @Volatile
    var hidDevice: BluetoothHidDevice? = null

    @Volatile
    var state: HidState = HidState.Unregistered
        set(value) {
            Log.d(TAG, "State: ${field::class.simpleName} → ${value::class.simpleName}")
            field = value
        }

    @Volatile
    var userInitiatedDisconnect: Boolean = false

    @Volatile
    var activeProfile: HidProfile = HidProfile.DEFAULT

    @Volatile
    private var profileSwitchPending = false

    private val scheduler = HandlerHidScheduler(mainHandler)
    private val profileSwitchTimeoutToken = Any()
    private val callbackExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hid-registration-callback")
    }

    private val connectionFacade = object : HidConnectionFacade {
        override fun state(address: String): HostLinkState = linkState(address)
        override fun busyAddresses(): List<String> = busyLinkAddresses()
        override val isRegistered: Boolean
            get() = this@HidConnectionCoordinator.isRegistered()
        override fun connect(address: String): Boolean = sendConnect(address)
        override fun disconnect(address: String): Boolean = sendDisconnect(address)
    }

    private val registrationFacade = object : HidRegistrationFacade {
        override val isRegistered: Boolean
            get() = this@HidConnectionCoordinator.isRegistered()
        override val isReady: Boolean
            get() = hidDevice != null && bluetoothAdapterProvider()?.isEnabled == true &&
                !isShuttingDownProvider()
        @SuppressLint("MissingPermission")
        override fun register(attemptId: Int): Boolean {
            val hd = hidDevice ?: return false
            val settings = activeProfile.buildSdpSettings(context.getString(R.string.app_name))
            val callback = createHidCallback(attemptId)
            return runCatching {
                hd.registerApp(settings, null, null, callbackExecutor, callback)
            }.getOrDefault(false)
        }
        @SuppressLint("MissingPermission")
        override fun unregister(): Boolean {
            val hd = hidDevice ?: return false
            return runCatching { hd.unregisterApp() }.getOrDefault(false)
        }
    }

    private var connectionTransaction = createConnectionTransaction()

    private val registrationController: HidRegistrationController by lazy {
        HidRegistrationController(
            facade = registrationFacade,
            scheduler = scheduler,
            listener = object : HidRegistrationController.Listener {
                override fun onRegistering(attempt: Int) {
                    if (state !is HidState.Connected) state = HidState.Registering
                }

                override fun onRegistered(attempt: Int) {
                    finishProfileSwitch()
                    // 主机可能先于注册回调完成连接；此时不能把 Connected 覆盖回 Registered。
                    val alreadyConnected = state is HidState.Connected
                    if (!alreadyConnected) {
                        state = HidState.Registered(
                            lastDeviceAddress = hidPreferences.getLastDeviceAddress(),
                            lastDeviceName = hidPreferences.getLastDeviceName(),
                        )
                    }
                    hidPreferences.markRegisteredOnCurrentFirmware()
                    notificationManager.updateForegroundNotification(
                        context.getString(R.string.notification_waiting),
                    )
                    eventManager.notifyRegistrationStateChanged(true)
                    eventManager.notifyHidSupported(true)
                    if (!alreadyConnected && hidPreferences.isAutoConnectOnLaunchEnabled()) {
                        val lastAddr = hidPreferences.getLastDeviceAddress()
                        if (lastAddr != null) tryConnectToLastDevice()
                    }
                }

                override fun onFailed(failure: HidFailure, attempts: Int) {
                    Log.w(TAG, "HID registration failed: $failure after $attempts attempt(s)")
                    finishProfileSwitch()
                    state = HidState.Unregistered
                    eventManager.notifyRegistrationStateChanged(false)
                    if (shouldDiagnoseHidIncompatibility(
                            failure = failure,
                            previouslyRegistered = hidPreferences.hasRegisteredOnCurrentFirmware(),
                        )
                    ) {
                        eventManager.notifyHidSupported(false)
                    }
                    eventManager.notifyRegistrationFailed()
                }

                override fun onRegistrationLost() {
                    Log.w(TAG, "HID registration lost; attempting recovery")
                    finishProfileSwitch()
                    state = HidState.Unregistered
                    senderHolder.clear()
                    eventManager.notifyConnectionStateChanged(false, null)
                    eventManager.notifyRegistrationStateChanged(false)
                }
            },
        )
    }

    fun isConnected(): Boolean = state is HidState.Connected

    fun isRegistered(): Boolean = state is HidState.Registered || state is HidState.Connected

    fun getConnectedDevice(): BluetoothDevice? = (state as? HidState.Connected)?.device

    fun getConnectedDeviceName(): String? = (state as? HidState.Connected)?.deviceName

    fun getConnectedDeviceAddress(): String? = (state as? HidState.Connected)?.device?.address

    fun getLastDeviceAddress(): String? = hidPreferences.getLastDeviceAddress()

    fun hasLastConnectedDevice(): Boolean = getLastDeviceAddress() != null

    fun setDiscoverable() {
        HidDevicePolicyHelper.setDiscoverable(bluetoothAdapterProvider())
    }

    fun setInputProfile(profile: HidProfile): Boolean {
        if (profile == activeProfile) return false
        activeProfile = profile
        hidPreferences.saveHidProfile(profile)
        eventManager.notifyProfileChanged(profile)
        profileSwitchPending = true
        eventManager.notifyProfileSwitching(true)
        scheduler.postDelayed(15_000L, profileSwitchTimeoutToken) { finishProfileSwitch() }
        Log.d(TAG, "Switching HID profile: $profile")

        if (hidDevice == null) {
            finishProfileSwitch()
            return true
        }

        userInitiatedDisconnect = true
        senderHolder.clear()
        connectionTransaction.requestDisconnectAll { success ->
            if (!success) {
                eventManager.notifyConnectionFailure(
                    context.getString(R.string.connection_failed_disconnect),
                )
                finishProfileSwitch()
                return@requestDisconnectAll
            }
            handleDisconnected()
            userInitiatedDisconnect = false
            registerHidDevice(forceReset = true)
        }
        return true
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        senderHolder.clear()
        connectionTransaction.requestDisconnectAll { success ->
            if (success) {
                handleDisconnected()
            } else {
                eventManager.notifyConnectionFailure(
                    context.getString(R.string.connection_failed_disconnect),
                )
            }
            setDiscoverable()
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String): Boolean {
        if (hidDevice == null) return false
        val adapter = bluetoothAdapterProvider() ?: return false
        if (!isRegistered()) {
            Log.w(TAG, "Cannot connect: HID not registered")
            return false
        }
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return false

        userInitiatedDisconnect = state is HidState.Connected &&
            (state as? HidState.Connected)?.device?.address != address
        hidPreferences.saveLastConnectedDevice(address, device.name)
        reconnectManager.resetReconnect()
        setDiscoverable()

        Log.d(TAG, "Requesting HID connect to ${device.name} ($address)")
        connectionTransaction.requestConnect(
            HidConnectRequest(
                address = address,
                allowHostSwitch = true,
                onResult = { result ->
                    when (result) {
                        HidConnectionResult.CONNECTED -> resolveConnectedHost(address)
                        HidConnectionResult.CANCELLED -> Unit
                        else -> {
                            userInitiatedDisconnect = false
                            eventManager.notifyConnectionFailure(resultMessage(result))
                        }
                    }
                },
            ),
        )
        return true
    }

    fun registerHidDevice(forceReset: Boolean = false) {
        if (hidDevice == null || isShuttingDownProvider()) return
        if (!forceReset && (isRegistered() || state is HidState.Registering)) return
        registrationController.start(forceReset)
    }

    fun scheduleReconnect() {
        val address = getLastDeviceAddress() ?: return
        reconnectManager.scheduleReconnect(mainHandler, address) {
            if (hidDevice == null || state is HidState.Connected ||
                userInitiatedDisconnect || !isRegistered()
            ) {
                return@scheduleReconnect
            }
            tryConnectToLastDevice()
        }
    }

    @SuppressLint("MissingPermission")
    fun tryConnectToLastDevice(): Boolean {
        val address = hidPreferences.getLastDeviceAddress() ?: return false
        if (hidDevice == null) return false
        if (state is HidState.Connected) return true
        if (!isRegistered()) {
            Log.w(TAG, "Cannot reconnect: HID not registered yet")
            reconnectManager.decrementReconnectRetryCount()
            scheduleReconnect()
            return false
        }
        if (!reconnectManager.checkAndRecordReconnectAttempt()) return false

        val adapter = bluetoothAdapterProvider() ?: return false
        val device = adapter.bondedDevices?.find { it.address == address } ?: run {
            Log.w(TAG, "Last device ($address) not found in bonded devices")
            return false
        }
        if (userInitiatedDisconnect) return false

        Log.d(TAG, "Requesting HID reconnect to ${device.name} ($address)")
        connectionTransaction.requestConnect(
            HidConnectRequest(
                address = address,
                allowHostSwitch = false,
                isAutomatic = true,
                onResult = { result ->
                    if (result != HidConnectionResult.CONNECTED &&
                        result != HidConnectionResult.CANCELLED &&
                        !userInitiatedDisconnect
                    ) {
                        scheduleReconnect()
                    }
                },
            ),
        )
        return true
    }

    private fun createConnectionTransaction() = HidConnectionTransaction(
        facade = connectionFacade,
        scheduler = scheduler,
    )

    @SuppressLint("MissingPermission")
    private fun linkState(address: String): HostLinkState {
        val hd = hidDevice ?: return HostLinkState.DISCONNECTED
        val adapter = bluetoothAdapterProvider() ?: return HostLinkState.DISCONNECTED
        val state = runCatching {
            hd.getConnectionState(adapter.getRemoteDevice(address))
        }.getOrDefault(BluetoothProfile.STATE_DISCONNECTED)
        return when (state) {
            BluetoothProfile.STATE_CONNECTED -> HostLinkState.CONNECTED
            BluetoothProfile.STATE_CONNECTING -> HostLinkState.CONNECTING
            BluetoothProfile.STATE_DISCONNECTING -> HostLinkState.DISCONNECTING
            else -> HostLinkState.DISCONNECTED
        }
    }

    @SuppressLint("MissingPermission")
    private fun busyLinkAddresses(): List<String> {
        val hd = hidDevice ?: return emptyList()
        return runCatching {
            hd.getDevicesMatchingConnectionStates(
                intArrayOf(
                    BluetoothProfile.STATE_CONNECTED,
                    BluetoothProfile.STATE_CONNECTING,
                    BluetoothProfile.STATE_DISCONNECTING,
                ),
            )
        }.getOrDefault(emptyList()).map { it.address }
    }

    @SuppressLint("MissingPermission")
    private fun sendConnect(address: String): Boolean {
        val hd = hidDevice ?: return false
        val adapter = bluetoothAdapterProvider() ?: return false
        return runCatching { hd.connect(adapter.getRemoteDevice(address)) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun sendDisconnect(address: String): Boolean {
        val hd = hidDevice ?: return false
        val adapter = bluetoothAdapterProvider() ?: return false
        return runCatching { hd.disconnect(adapter.getRemoteDevice(address)) }.getOrDefault(false)
    }

    private fun resolveConnectedHost(address: String) {
        if (linkState(address) != HostLinkState.CONNECTED) return
        val adapter = bluetoothAdapterProvider() ?: return
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        handleConnected(device)
    }

    @SuppressLint("MissingPermission")
    private fun handleConnected(device: BluetoothDevice) {
        if (isShuttingDownProvider()) return
        val current = state
        if (current is HidState.Connected && current.device.address == device.address) return
        val hd = hidDevice ?: return

        val name = runCatching { device.name }.getOrNull()
        state = HidState.Connected(device, name)
        userInitiatedDisconnect = false
        reconnectManager.resetReconnect()
        hidPreferences.saveLastConnectedDevice(device.address, name)
        senderHolder.attachSenders(hd, device)
        HidDevicePolicyHelper.setConnectionPolicy(hd, device)

        notificationManager.showConnectionNotification(
            context.getString(R.string.notification_connected, name ?: ""),
            hidPreferences.isConnectionNotificationsEnabled(),
        )
        notificationManager.updateForegroundNotification(
            context.getString(R.string.notification_connected, name ?: ""),
        )
        eventManager.notifyConnectionStateChanged(true, name)
    }

    private fun handleDisconnected(device: BluetoothDevice? = null) {
        val current = state as? HidState.Connected
        // 切换主机时，旧主机的 DISCONNECTED 回调可能晚于新主机的 CONNECTED 到达。
        if (device != null && current != null && current.device.address != device.address) return
        val wasConnected = current != null
        if (wasConnected) {
            state = HidState.Registered(
                lastDeviceAddress = hidPreferences.getLastDeviceAddress(),
                lastDeviceName = hidPreferences.getLastDeviceName(),
            )
        }
        senderHolder.clear()
        if (!wasConnected) return

        notificationManager.showConnectionNotification(
            context.getString(R.string.notification_disconnected),
            hidPreferences.isConnectionNotificationsEnabled(),
        )
        notificationManager.updateForegroundNotification(
            context.getString(R.string.notification_waiting),
        )
        eventManager.notifyConnectionStateChanged(false, null)
        setDiscoverable()
        if (!userInitiatedDisconnect && hidPreferences.isAutoReconnectOnDisconnectEnabled()) {
            scheduleReconnect()
        }
        userInitiatedDisconnect = false
    }

    private fun createHidCallback(attemptId: Int) = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            super.onAppStatusChanged(pluggedDevice, registered)
            Log.d(TAG, "HID registration callback: registered=$registered attempt=$attemptId")
            registrationController.onCallback(attemptId, registered)
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, connState: Int) {
            super.onConnectionStateChanged(device, connState)
            if (!registrationController.isCurrentAttempt(attemptId)) {
                Log.d(TAG, "Ignoring stale connection callback attempt=$attemptId")
                return
            }
            scheduler.post {
                if (isShuttingDownProvider()) return@post
                when (connState) {
                    BluetoothProfile.STATE_CONNECTED -> handleConnected(device)
                    BluetoothProfile.STATE_DISCONNECTED -> handleDisconnected(device)
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            super.onGetReport(device, type, id, bufferSize)
            if (!registrationController.isCurrentAttempt(attemptId)) return
            hidDevice?.let { hd ->
                HidDevicePolicyHelper.sendReportReply(hd, device, type, id)
            }
        }
    }

    fun releaseAllInputs() {
        senderHolder.releaseAllInputs()
    }

    fun resetToUnregistered() = scheduler.post {
        finishProfileSwitch()
        registrationController.stop()
        connectionTransaction.shutdown()
        connectionTransaction = createConnectionTransaction()
        senderHolder.clear()
        state = HidState.Unregistered
        reconnectManager.resetReconnect()

        val hd = hidDevice
        hidDevice = null
        if (hd != null) {
            runCatching {
                bluetoothAdapterProvider()?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hd)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun shutdown() {
        finishProfileSwitch()
        registrationController.stop()
        connectionTransaction.shutdown()
        senderHolder.shutdown()
        callbackExecutor.shutdownNow()
        state = HidState.Unregistered

        val hd = hidDevice
        hidDevice = null
        if (hd != null) {
            runCatching { hd.unregisterApp() }
            runCatching {
                bluetoothAdapterProvider()?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hd)
            }
        }
    }

    private fun finishProfileSwitch() {
        scheduler.cancel(profileSwitchTimeoutToken)
        if (!profileSwitchPending) return
        profileSwitchPending = false
        eventManager.notifyProfileSwitching(false)
    }

    private fun resultMessage(result: HidConnectionResult): String = context.getString(
        when (result) {
            HidConnectionResult.COMMAND_REJECTED -> R.string.connection_failed_rejected
            HidConnectionResult.TIMED_OUT -> R.string.connection_failed_timeout
            HidConnectionResult.DISCONNECT_TIMED_OUT -> R.string.connection_failed_disconnect
            HidConnectionResult.HOST_ALREADY_CONNECTED -> R.string.connection_failed_busy
            HidConnectionResult.NOT_REGISTERED -> R.string.connection_failed_not_registered
            HidConnectionResult.CONNECTED, HidConnectionResult.CANCELLED ->
                R.string.connection_failed_timeout
        },
    )
}
