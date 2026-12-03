package com.haoze.nexus.bluetooth

import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.haoze.nexus.R

/**
 * Foreground service that manages Bluetooth HID device registration and connection.
 * Acts as the entry point and lifecycle manager, delegating state and communication
 * to [HidConnectionCoordinator], [HidEventManager], and [HidSenderHolder].
 */
class BluetoothHidService : Service() {

    companion object {
        private const val TAG = "BluetoothHidService"
        private const val HID_PROXY_TIMEOUT_MS = 8_000L
        private const val MAX_PROXY_ATTEMPTS = 3
        private const val PROXY_RETRY_DELAY_MS = 600L
    }

    // ---- Binder ----

    private val binder = LocalBinder()

    inner class LocalBinder : Binder() {
        fun getService(): BluetoothHidService = this@BluetoothHidService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    // ---- Sub-components ----

    private val notificationManager by lazy { HidNotificationManager(this) }
    private val hidPreferences by lazy { HidPreferences(this) }
    private val reconnectManager = HidReconnectManager()
    private val eventManager = HidEventManager()
    private val senderHolder = HidSenderHolder { eventManager.notifySendError(it) }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var isShuttingDown = false
    private var isHidSupportedState: Boolean? = null
    private var proxyAttempt = 0
    private var proxyGeneration = 0
    private var proxyTimeout: Runnable? = null

    private val coordinator by lazy {
        HidConnectionCoordinator(
            context = this,
            mainHandler = mainHandler,
            notificationManager = notificationManager,
            hidPreferences = hidPreferences,
            reconnectManager = reconnectManager,
            eventManager = eventManager,
            senderHolder = senderHolder,
            bluetoothAdapterProvider = { bluetoothAdapter },
            isShuttingDownProvider = { isShuttingDown }
        )
    }

    // ---- Bluetooth state receiver ----

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                when (btState) {
                    BluetoothAdapter.STATE_ON -> {
                        Log.d(TAG, "Bluetooth turned on, re-initializing HID")
                        coordinator.resetToUnregistered()
                        isHidSupportedState = null
                        mainHandler.postDelayed({ initializeHidDevice() }, 1000)
                    }
                    BluetoothAdapter.STATE_OFF -> {
                        Log.d(TAG, "Bluetooth turned off")
                        coordinator.resetToUnregistered()
                        eventManager.notifyConnectionStateChanged(false, null)
                        notificationManager.updateForegroundNotification(getString(R.string.notification_waiting))
                    }
                }
            }
        }
    }

    // ---- Lifecycle ----

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")

        bluetoothAdapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter
        if (bluetoothAdapter == null) {
            Log.e(TAG, "Bluetooth not supported")
            stopSelf()
            return
        }

        coordinator.activeProfile = hidPreferences.getStoredHidProfile()
        Log.d(TAG, "Active HID profile: ${coordinator.activeProfile}")

        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        registerReceiver(bluetoothStateReceiver, filter)

        notificationManager.createNotificationChannels()
        startForeground(
            HidNotificationManager.NOTIFICATION_ID,
            notificationManager.createForegroundNotification(getString(R.string.notification_waiting))
        )
        initializeHidDevice()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "Service started")
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Service destroyed")
        isShuttingDown = true
        coordinator.shutdown()
        mainHandler.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(bluetoothStateReceiver)
        } catch (e: Exception) {
            Log.w(TAG, "Receiver already unregistered")
        }
        eventManager.clear()
    }

    // ---- Listeners registration ----

    fun addOnConnectionStateChangedListener(listener: (Boolean, String?) -> Unit) {
        eventManager.addOnConnectionStateChangedListener(listener)
    }

    fun removeOnConnectionStateChangedListener(listener: (Boolean, String?) -> Unit) {
        eventManager.removeOnConnectionStateChangedListener(listener)
    }

    fun addOnRegistrationStateChangedListener(listener: (Boolean) -> Unit) {
        eventManager.addOnRegistrationStateChangedListener(listener)
    }

    fun removeOnRegistrationStateChangedListener(listener: (Boolean) -> Unit) {
        eventManager.removeOnRegistrationStateChangedListener(listener)
    }

    fun addOnSendErrorListener(listener: (String) -> Unit) {
        eventManager.addOnSendErrorListener(listener)
    }

    fun removeOnSendErrorListener(listener: (String) -> Unit) {
        eventManager.removeOnSendErrorListener(listener)
    }

    fun addOnProfileChangedListener(listener: (HidProfile) -> Unit) {
        eventManager.addOnProfileChangedListener(listener)
    }

    fun removeOnProfileChangedListener(listener: (HidProfile) -> Unit) {
        eventManager.removeOnProfileChangedListener(listener)
    }

    fun addOnConnectionFailureListener(listener: (String) -> Unit) {
        eventManager.addOnConnectionFailureListener(listener)
    }

    fun removeOnConnectionFailureListener(listener: (String) -> Unit) {
        eventManager.removeOnConnectionFailureListener(listener)
    }

    fun addOnProfileSwitchingListener(listener: (Boolean) -> Unit) {
        eventManager.addOnProfileSwitchingListener(listener)
    }

    fun removeOnProfileSwitchingListener(listener: (Boolean) -> Unit) {
        eventManager.removeOnProfileSwitchingListener(listener)
    }

    fun addOnHidSupportedListener(listener: (Boolean) -> Unit) {
        eventManager.addOnHidSupportedListener(listener)
    }

    fun removeOnHidSupportedListener(listener: (Boolean) -> Unit) {
        eventManager.removeOnHidSupportedListener(listener)
    }

    fun addOnRegistrationFailedListener(listener: () -> Unit) {
        eventManager.addOnRegistrationFailedListener(listener)
    }

    fun removeOnRegistrationFailedListener(listener: () -> Unit) {
        eventManager.removeOnRegistrationFailedListener(listener)
    }

    // ---- Public API ----

    fun getHidDevice(): BluetoothHidDevice? = coordinator.hidDevice
    fun getConnectedDevice(): BluetoothDevice? = coordinator.getConnectedDevice()
    fun getKeyboardSender(): KeyboardSender? = senderHolder.keyboardSender
    fun getMouseSender(): MouseSender? = senderHolder.mouseSender
    fun getTvRemoteSender(): TvRemoteSender? = senderHolder.tvRemoteSender
    fun getGamepadSender(): GamepadSender? = senderHolder.gamepadSender
    fun isConnected(): Boolean = coordinator.isConnected()
    fun isRegistered(): Boolean = coordinator.isRegistered()
    // 未知不等于不支持：代理尚未就绪时不要误报，失败路径会显式通知 false。
    fun isHidSupported(): Boolean = isHidSupportedState ?: true
    fun hasLastConnectedDevice(): Boolean = coordinator.hasLastConnectedDevice()

    /** 输入页面离开时释放仍按下的键、鼠标按键和摇杆。 */
    fun releaseAllInputs() = coordinator.releaseAllInputs()

    fun getConnectedDeviceName(): String? = coordinator.getConnectedDeviceName()
    fun getConnectedDeviceAddress(): String? = coordinator.getConnectedDeviceAddress()

    /** 当前对外呈现的 HID 身份。 */
    fun getInputProfile(): HidProfile = coordinator.activeProfile

    /**
     * 切换对外呈现的 HID 身份（键鼠组合 ⇄ 游戏手柄）。
     */
    fun setInputProfile(profile: HidProfile): Boolean = coordinator.setInputProfile(profile)

    fun getLastConnectedDeviceAddress(): String? = coordinator.getLastDeviceAddress()

    fun disconnect() {
        coordinator.disconnect()
    }

    fun connectToDevice(address: String): Boolean = coordinator.connectToDevice(address)

    fun dismissConnectionNotification() {
        notificationManager.dismissConnectionNotification()
    }

    // ---- HID proxy initialization ----

    private fun initializeHidDevice() {
        Log.d(TAG, "Initializing HID device")

        val adapter = bluetoothAdapter
        if (adapter == null) {
            Log.e(TAG, "BluetoothAdapter is null")
            isHidSupportedState = false
            eventManager.notifyHidSupported(false)
            eventManager.notifyRegistrationStateChanged(false)
            return
        }
        if (!adapter.isEnabled) {
            Log.d(TAG, "Bluetooth is disabled. Awaiting Bluetooth state change to STATE_ON.")
            return
        }
        proxyAttempt = 0
        bindHidProxy()
    }

    private fun bindHidProxy() {
        if (isShuttingDown) return
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled || coordinator.hidDevice != null) return
        if (proxyAttempt >= MAX_PROXY_ATTEMPTS) {
            onProxyUnavailable(rejected = false)
            return
        }

        proxyAttempt++
        val attempt = proxyAttempt
        val generation = ++proxyGeneration
        val timeout = Runnable {
            if (generation != proxyGeneration) return@Runnable
            proxyTimeout = null
            Log.e(TAG, "getProfileProxy timed out (attempt $attempt/$MAX_PROXY_ATTEMPTS)")
            if (attempt < MAX_PROXY_ATTEMPTS) {
                mainHandler.postDelayed({ bindHidProxy() }, PROXY_RETRY_DELAY_MS * attempt)
            } else {
                onProxyUnavailable(rejected = false)
            }
        }
        proxyTimeout = timeout
        mainHandler.postDelayed(timeout, HID_PROXY_TIMEOUT_MS)

        val initiated = try {
            adapter.getProfileProxy(this, createProxyListener(generation), BluetoothProfile.HID_DEVICE)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get HID profile proxy: ${e.message}", e)
            false
        }
        if (!initiated) {
            mainHandler.removeCallbacks(timeout)
            proxyTimeout = null
            proxyGeneration++
            if (attempt < MAX_PROXY_ATTEMPTS) {
                mainHandler.postDelayed({ bindHidProxy() }, PROXY_RETRY_DELAY_MS * attempt)
            } else {
                onProxyUnavailable(rejected = true)
            }
        }
    }

    private fun createProxyListener(generation: Int) = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (generation != proxyGeneration) {
                runCatching { bluetoothAdapter?.closeProfileProxy(profile, proxy) }
                return
            }
            proxyTimeout?.let { mainHandler.removeCallbacks(it) }
            proxyTimeout = null
            if (profile != BluetoothProfile.HID_DEVICE) return

            coordinator.hidDevice = proxy as BluetoothHidDevice
            Log.d(TAG, "HID device proxy obtained (attempt $proxyAttempt)")
            isHidSupportedState = true
            eventManager.notifyHidSupported(true)
            coordinator.registerHidDevice()
            coordinator.setDiscoverable()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (generation != proxyGeneration || profile != BluetoothProfile.HID_DEVICE) return
            Log.w(TAG, "HID device proxy disconnected")
            coordinator.resetToUnregistered()
            if (!isShuttingDown && bluetoothAdapter?.isEnabled == true) {
                mainHandler.postDelayed({ initializeHidDevice() }, 1_000L)
            }
        }
    }

    /**
     * 代理绑定连续失败。
     *
     * 只有“系统明确拒绝 getProfileProxy”且当前固件从未成功注册过时，才把
     * “不支持 HID”结论抛给 UI；回调超时和曾经成功过的设备都保持不确定，
     * 避免一次蓝牙栈异常就把设备永久判死。
     */
    private fun onProxyUnavailable(rejected: Boolean) {
        if (isShuttingDown) return
        Log.e(TAG, "Bluetooth HID profile unavailable (rejected=$rejected)")
        if (rejected && !hidPreferences.hasRegisteredOnCurrentFirmware()) {
            isHidSupportedState = false
            eventManager.notifyHidSupported(false)
        }
        eventManager.notifyRegistrationStateChanged(false)
        eventManager.notifyRegistrationFailed()
        notificationManager.updateForegroundNotification(getString(R.string.notification_waiting))
    }
}
