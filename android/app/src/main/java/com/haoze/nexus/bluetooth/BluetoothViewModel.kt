package com.haoze.nexus.bluetooth

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/**
 * ViewModel that manages the BluetoothHidService lifecycle and exposes
 * connection state, senders, and device info as observable LiveData.
 *
 * This eliminates the need for Fragments to reach through Activity → Service
 * chains, and ensures state survives configuration changes.
 */
class BluetoothViewModel(application: Application) : AndroidViewModel(application) {

    // ---- Observable state ----

    private val _connectionState = MutableLiveData(false)
    val connectionState: LiveData<Boolean> = _connectionState

    private val _connectedDeviceName = MutableLiveData<String?>()
    val connectedDeviceName: LiveData<String?> = _connectedDeviceName

    private val _keyboardSender = MutableLiveData<KeyboardSender?>()
    val keyboardSender: LiveData<KeyboardSender?> = _keyboardSender

    private val _mouseSender = MutableLiveData<MouseSender?>()
    val mouseSender: LiveData<MouseSender?> = _mouseSender

    private val _tvRemoteSender = MutableLiveData<TvRemoteSender?>()
    val tvRemoteSender: LiveData<TvRemoteSender?> = _tvRemoteSender

    private val _gamepadSender = MutableLiveData<GamepadSender?>()
    val gamepadSender: LiveData<GamepadSender?> = _gamepadSender

    private val _registrationState = MutableLiveData(true)
    val registrationState: LiveData<Boolean> = _registrationState

    private val _hidSupported = MutableLiveData(true)
    val hidSupported: LiveData<Boolean> = _hidSupported

    private val _registrationFailed = MutableLiveData(false)
    val registrationFailed: LiveData<Boolean> = _registrationFailed

    private val _inputProfile = MutableLiveData(HidProfile.DEFAULT)
    val inputProfile: LiveData<HidProfile> = _inputProfile

    private val _sendError = MutableLiveData<String>()
    val sendError: LiveData<String> = _sendError

    private val _connectionFailure = MutableLiveData<String?>()
    val connectionFailure: LiveData<String?> = _connectionFailure

    private val _profileSwitching = MutableLiveData(false)
    val profileSwitching: LiveData<Boolean> = _profileSwitching

    // ---- Service binding ----

    // 仅在绑定期间持有，解除绑定后于 onCleared 中置空
    @SuppressLint("StaticFieldLeak")
    private var hidService: BluetoothHidService? = null
    private var isBound = false
    private val connectionStateListener: (Boolean, String?) -> Unit = ::updateConnectionState
    private val registrationStateListener: (Boolean) -> Unit = { _registrationState.postValue(it) }
    private val hidSupportedListener: (Boolean) -> Unit = { _hidSupported.postValue(it) }
    private val registrationFailedListener: () -> Unit = { _registrationFailed.postValue(true) }
    private val sendErrorListener: (String) -> Unit = { _sendError.postValue(it) }
    private val profileListener: (HidProfile) -> Unit = { _inputProfile.postValue(it) }
    private val profileSwitchingListener: (Boolean) -> Unit = { _profileSwitching.postValue(it) }
    private val connectionFailureListener: (String) -> Unit = { _connectionFailure.postValue(it) }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as BluetoothHidService.LocalBinder
            hidService = binder.getService()
            isBound = true
            setupServiceCallbacks()
            val svc = hidService ?: return
            _hidSupported.postValue(svc.isHidSupported())
            _registrationState.postValue(svc.isRegistered())
            _inputProfile.postValue(svc.getInputProfile())
            updateConnectionState(svc.isConnected(), svc.getConnectedDeviceName())
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            hidService = null
            isBound = false
            _connectionState.value = false
            _keyboardSender.value = null
            _mouseSender.value = null
            _tvRemoteSender.value = null
            _gamepadSender.value = null
            _profileSwitching.value = false
        }
    }

    /**
     * Start and bind to the BluetoothHidService.
     * Call this once from Activity.onCreate().
     */
    fun startAndBindService() {
        val context = getApplication<Application>()
        val intent = Intent(context, BluetoothHidService::class.java)
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
        context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun setupServiceCallbacks() {
        hidService?.addOnConnectionStateChangedListener(connectionStateListener)
        hidService?.addOnRegistrationStateChangedListener(registrationStateListener)
        hidService?.addOnHidSupportedListener(hidSupportedListener)
        hidService?.addOnRegistrationFailedListener(registrationFailedListener)
        hidService?.addOnSendErrorListener(sendErrorListener)
        hidService?.addOnProfileChangedListener(profileListener)
        hidService?.addOnProfileSwitchingListener(profileSwitchingListener)
        hidService?.addOnConnectionFailureListener(connectionFailureListener)
    }

    private fun updateConnectionState(isConnected: Boolean, deviceName: String?) {
        if (isConnected) {
            _connectionFailure.postValue(null)
            _connectionState.postValue(true)
            _connectedDeviceName.postValue(deviceName)
            _keyboardSender.postValue(hidService?.getKeyboardSender())
            _mouseSender.postValue(hidService?.getMouseSender())
            _tvRemoteSender.postValue(hidService?.getTvRemoteSender())
            _gamepadSender.postValue(hidService?.getGamepadSender())
        } else {
            _connectionState.postValue(false)
            _connectedDeviceName.postValue(null)
            _keyboardSender.postValue(null)
            _mouseSender.postValue(null)
            _tvRemoteSender.postValue(null)
            _gamepadSender.postValue(null)
        }
    }

    // ---- Public API ----

    fun isConnected(): Boolean = hidService?.isConnected() == true

    fun getConnectedDeviceName(): String? = hidService?.getConnectedDeviceName()

    fun getConnectedDeviceAddress(): String? = hidService?.getConnectedDeviceAddress()

    fun getLastConnectedDeviceAddress(): String? = hidService?.getLastConnectedDeviceAddress()

    fun hasLastConnectedDevice(): Boolean = hidService?.hasLastConnectedDevice() == true

    fun getKeyboardSenderDirect(): KeyboardSender? = hidService?.getKeyboardSender()
    fun getTvRemoteSenderDirect(): TvRemoteSender? = hidService?.getTvRemoteSender()
    fun getGamepadSenderDirect(): GamepadSender? = hidService?.getGamepadSender()

    fun connectToDevice(address: String): Boolean {
        return hidService?.connectToDevice(address) == true
    }

    fun disconnect() {
        hidService?.disconnect()
    }

    fun releaseAllInputs() {
        hidService?.releaseAllInputs()
    }

    fun clearConnectionFailure() {
        _connectionFailure.value = null
    }

    /**
     * 切换对外呈现的 HID 身份（游戏手柄 ⇄ 键鼠组合）。
     * @return true 表示已触发切换；false 表示服务尚未就绪或已是目标身份。
     */
    fun setInputProfile(profile: HidProfile): Boolean =
        hidService?.setInputProfile(profile) ?: false

    fun dismissConnectionNotification() {
        hidService?.dismissConnectionNotification()
    }

    fun hasBluetoothSupport(): Boolean {
        val context = getApplication<Application>()
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
    }

    fun isBluetoothEnabled(): Boolean {
        val context = getApplication<Application>()
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        return adapter?.isEnabled == true
    }

    // ---- Lifecycle ----

    override fun onCleared() {
        hidService?.removeOnConnectionStateChangedListener(connectionStateListener)
        hidService?.removeOnRegistrationStateChangedListener(registrationStateListener)
        hidService?.removeOnHidSupportedListener(hidSupportedListener)
        hidService?.removeOnRegistrationFailedListener(registrationFailedListener)
        hidService?.removeOnSendErrorListener(sendErrorListener)
        hidService?.removeOnProfileChangedListener(profileListener)
        hidService?.removeOnProfileSwitchingListener(profileSwitchingListener)
        hidService?.removeOnConnectionFailureListener(connectionFailureListener)
        if (isBound) {
            getApplication<Application>().unbindService(serviceConnection)
            isBound = false
        }
        hidService = null
    }
}
