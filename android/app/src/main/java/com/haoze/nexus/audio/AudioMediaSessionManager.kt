package com.haoze.nexus.audio

import android.content.Context
import android.media.session.MediaSession
import android.media.session.PlaybackState

/**
 * Manages the Android [MediaSession] lifecycle and playback state for lock screen controls.
 */
class AudioMediaSessionManager(private val context: Context, private val tag: String) {

    private var mediaSession: MediaSession? = null
    private var playing: Boolean? = null

    fun ensureMediaSession() {
        if (mediaSession != null) return
        mediaSession = MediaSession(context, tag).also { session ->
            session.isActive = true
            session.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE)
                    .setState(PlaybackState.STATE_PAUSED, 0L, 0f)
                    .build()
            )
        }
        playing = false
    }

    /**
     * 播放状态只在真正变化时下发。接收循环每收到一个音频包都会调用这里，
     * 重复 setPlaybackState 会让系统媒体服务持续回调并刷屏，既耗电也会
     * 抢占接收线程的调度时间。
     */
    fun updatePlaybackState(playing: Boolean) {
        val session = mediaSession ?: return
        if (this.playing == playing) return
        this.playing = playing
        val state = if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE)
                .setState(state, 0L, if (playing) 1f else 0f)
                .build()
        )
    }

    fun release() {
        mediaSession?.release()
        mediaSession = null
        playing = null
    }
}
