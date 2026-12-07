package com.haoze.nexus.audio

import android.annotation.SuppressLint
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.ServiceCompat

@SuppressLint("InlinedApi")
internal fun Service.updateAudioForegroundTypes(
    mode: AudioMode,
    notificationManager: AudioReceiverNotificationManager,
) {
    val allowMic = mode.isMicrophone && AudioPermissions.hasRecordAudioPermission(this)
    if (!startWithTypes(allowMic, notificationManager) && allowMic) {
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
