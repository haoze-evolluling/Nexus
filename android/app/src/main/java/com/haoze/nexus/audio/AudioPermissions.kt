package com.haoze.nexus.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object AudioPermissions {
    const val PERMISSION_ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

    fun isLocalNetworkPermissionSupported(): Boolean = Build.VERSION.SDK_INT >= 37

    fun hasLocalNetworkPermission(context: Context): Boolean =
        !isLocalNetworkPermissionSupported() ||
            ContextCompat.checkSelfPermission(context, PERMISSION_ACCESS_LOCAL_NETWORK) ==
            PackageManager.PERMISSION_GRANTED

    fun getLocalNetworkPermissionRequest(): Array<String> =
        if (isLocalNetworkPermissionSupported()) arrayOf(PERMISSION_ACCESS_LOCAL_NETWORK) else emptyArray()

    const val PERMISSION_RECORD_AUDIO = Manifest.permission.RECORD_AUDIO

    fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION_RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
}
