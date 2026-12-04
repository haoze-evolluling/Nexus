package com.haoze.nexus.audio

import android.annotation.SuppressLint
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.ServiceCompat

/**
 * 前台服务类型必须覆盖当前实际用途：麦克风采集从 Android 14 起要求
 * microphone 类型，否则系统会拒绝后台录音。扬声器模式只声明媒体播放，
 * 避免未连接时也占用麦克风权限。
 */
@SuppressLint("InlinedApi")
internal fun Service.updateAudioForegroundTypes(
    mode: AudioMode,
    notificationManager: AudioReceiverNotificationManager,
) {
    val allowMic = mode.isMicrophone && AudioPermissions.hasRecordAudioPermission(this)
    if (!startWithTypes(allowMic, notificationManager) && allowMic) {
        // 麦克风类型被系统拒绝时至少保持媒体播放类型，避免服务被回收。
        startWithTypes(false, notificationManager)
    }
}

@SuppressLint("InlinedApi")
private fun Service.startWithTypes(
    allowMic: Boolean,
    notificationManager: AudioReceiverNotificationManager,
): Boolean = runCatching {
    val types = if (allowMic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
    } else {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
    }
    ServiceCompat.startForeground(
        this,
        AudioReceiverNotificationManager.FOREGROUND_NOTIFICATION_ID,
        notificationManager.createForegroundNotification(ConnectionBus.activePc.value?.name),
        types,
    )
    true
}.getOrElse {
    Log.e("NexusReceiver", "failed to update foreground types (mic=$allowMic)", it)
    false
}
