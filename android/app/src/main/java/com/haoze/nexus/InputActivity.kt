package com.haoze.nexus

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haoze.nexus.bluetooth.BluetoothViewModel

/**
 * 输入类页面（键盘/触控板/手柄）宿主基类：横屏、全出血绘制，
 * 内容由子类通过 setContent 构建的 Compose 界面填充。
 */
abstract class InputActivity : AppLocalizedActivity() {

    protected val bluetoothViewModel: BluetoothViewModel by viewModels()

    /** 连接状态供各输入页的 Compose 界面共享。 */
    protected var isConnectedState by mutableStateOf(false)
        private set
    protected var connectedDeviceNameState by mutableStateOf<String?>(null)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (!bluetoothViewModel.hasBluetoothSupport()) {
            Toast.makeText(this, R.string.toast_bluetooth_not_supported, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        bluetoothViewModel.startAndBindService()
        bluetoothViewModel.connectionState.observe(this) { isConnectedState = it }
        bluetoothViewModel.connectedDeviceName.observe(this) { connectedDeviceNameState = it }
        bluetoothViewModel.connectionFailure.observe(this) { message ->
            if (message != null) {
                Toast.makeText(
                    this,
                    getString(R.string.toast_connection_failed, message),
                    Toast.LENGTH_SHORT,
                ).show()
                bluetoothViewModel.clearConnectionFailure()
            }
        }
    }

    override fun onPause() {
        // 离开输入页时先释放按键/拖拽/摇杆，避免主机侧保留最后状态。
        bluetoothViewModel.releaseAllInputs()
        super.onPause()
    }

    fun openKeyboard() = openInput(KeyboardActivity::class.java)

    fun openTouchpad() = openInput(TouchpadActivity::class.java)

    private fun openInput(target: Class<out InputActivity>) {
        if (javaClass == target) return
        startActivity(Intent(this, target))
        finish()
    }

    // 未连接时同样保持键音与按键反馈，发送端会自行忽略。
    protected fun sendKeyToHost(keyCode: Int, isPress: Boolean) {
        bluetoothViewModel.getKeyboardSenderDirect()?.sendKey(keyCode, isPress)
    }

    protected fun reconnectLastDevice() {
        bluetoothViewModel.getLastConnectedDeviceAddress()?.let { address ->
            Thread { bluetoothViewModel.connectToDevice(address) }.start()
        }
    }

    protected fun hideSystemBars() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.hide(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
                )
                window.insetsController?.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    )
            }
        } catch (_: Exception) {
        }
    }
}
