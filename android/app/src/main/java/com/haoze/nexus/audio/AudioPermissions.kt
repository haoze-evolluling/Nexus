package com.haoze.nexus.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Manages required runtime permissions for the audio receiver and local network discovery.
 *
 * Android 17 (API 37) 起访问局域网需要 ACCESS_LOCAL_NETWORK，申请该权限会触发系统
 * 本地网络授权界面。因此只在用户明确使用无线音频功能时申请，绝不能在冷启动时
 * 自动请求，否则启动就会被系统弹窗阻塞。
 */
object AudioPermissions {
    const val PERMISSION_ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

    fun isLocalNetworkPermissionSupported(): Boolean = Build.VERSION.SDK_INT >= 37

    fun hasLocalNetworkPermission(context: Context): Boolean =
        !isLocalNetworkPermissionSupported() ||
            ContextCompat.checkSelfPermission(context, PERMISSION_ACCESS_LOCAL_NETWORK) ==
            PackageManager.PERMISSION_GRANTED

    /** 用户明确请求局域网权限时使用的请求数组；旧系统上为空。 */
    fun getLocalNetworkPermissionRequest(): Array<String> =
        if (isLocalNetworkPermissionSupported()) arrayOf(PERMISSION_ACCESS_LOCAL_NETWORK) else emptyArray()

    const val PERMISSION_RECORD_AUDIO = Manifest.permission.RECORD_AUDIO

    fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION_RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
}
