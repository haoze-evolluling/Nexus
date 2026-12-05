package com.haoze.nexus.audio

import android.annotation.SuppressLint
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val VALID_BITRATES = setOf(64, 96, 128, 192)

data class AudioSettings(
    val initialBitrateKbps: Int = 128,
    val frameMs: Int = 10,
    val updatedAtMs: Long = 0L,
    val deviceId: String = "",
    val settingsDeviceId: String = deviceId,
)

private val Context.settingsDataStore by preferencesDataStore(name = "nexus_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val bitrate = intPreferencesKey("opus_bitrate_kbps")
        val frameMs = intPreferencesKey("audio_frame_ms")
        val updatedAtMs = longPreferencesKey("settings_updated_at_ms")
        val versionDeviceId = stringPreferencesKey("settings_version_device_id")
        val mode = stringPreferencesKey("audio_mode")
    }

    val settings: Flow<AudioSettings> = context.settingsDataStore.data.map { prefs ->
        val bitrate = (prefs[Keys.bitrate] ?: 128).takeIf { it in VALID_BITRATES } ?: 128
        val frame = (prefs[Keys.frameMs] ?: 10).takeIf { it == 10 || it == 20 } ?: 10
        val localId = defaultDeviceId(context)
        AudioSettings(
            bitrate,
            frame,
            prefs[Keys.updatedAtMs] ?: 0L,
            localId,
            prefs[Keys.versionDeviceId] ?: localId,
        )
    }

    /** Mode is local-only and never accepted from a peer settings packet. */
    val mode: Flow<AudioMode> = context.settingsDataStore.data.map { prefs ->
        AudioMode.fromPreference(prefs[Keys.mode])
    }

    suspend fun setMode(mode: AudioMode) {
        context.settingsDataStore.edit { it[Keys.mode] = mode.preference }
    }

    suspend fun setInitialBitrate(kbps: Int) = update(kbps, settingsSnapshot().frameMs)
    suspend fun setFrameMs(frameMs: Int) = update(settingsSnapshot().initialBitrateKbps, frameMs)

    suspend fun resetToDefaults() {
        context.settingsDataStore.edit { it.clear() }
    }

    suspend fun applyIfNewer(incoming: AudioSettings): Boolean {
        // Reject malformed packets before they reach DataStore; otherwise the
        // stored value and the reported version would disagree.
        if (incoming.settingsDeviceId.isEmpty() || incoming.settingsDeviceId.length > 16) return false
        if (incoming.updatedAtMs <= 0L) return false
        if (incoming.initialBitrateKbps !in VALID_BITRATES) return false
        if (incoming.frameMs != 10 && incoming.frameMs != 20) return false
        val current = settingsSnapshot()
        if (compareAudioSettings(incoming, current) <= 0) return false
        context.settingsDataStore.edit {
            it[Keys.bitrate] = incoming.initialBitrateKbps
            it[Keys.frameMs] = incoming.frameMs
            it[Keys.updatedAtMs] = incoming.updatedAtMs
            it[Keys.versionDeviceId] = incoming.settingsDeviceId
        }
        return true
    }

    private suspend fun settingsSnapshot() = settings.first()

    private suspend fun update(kbps: Int, frameMs: Int) {
        require(kbps in VALID_BITRATES)
        require(frameMs == 10 || frameMs == 20)
        val localId = defaultDeviceId(context)
        context.settingsDataStore.edit {
            it[Keys.bitrate] = kbps
            it[Keys.frameMs] = frameMs
            it[Keys.updatedAtMs] = maxOf(System.currentTimeMillis(), (it[Keys.updatedAtMs] ?: 0L) + 1)
            it[Keys.versionDeviceId] = localId
        }
    }
}

fun AudioSettings.toControl() =
    SettingsControl(initialBitrateKbps, frameMs, updatedAtMs, settingsDeviceId)

fun SettingsControl.toAudioSettings() =
    AudioSettings(bitrateKbps, frameMs, updatedAtMs, settingsDeviceId = deviceId)

internal fun compareAudioSettings(a: AudioSettings, b: AudioSettings): Int =
    compareValuesBy(a, b, { it.updatedAtMs }, { it.settingsDeviceId })

@SuppressLint("HardwareIds")
private fun defaultDeviceId(context: Context): String =
    android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "android"
