package com.haoze.nexus.audio

/**
 * 无线音频的两种独立用途。同一时刻只启用一种，避免扬声器模式在后台
 * 持有麦克风、麦克风模式又白白创建播放器。
 *
 * [wire] 用于 NXCR 连接请求；[preference] 用于 mDNS TXT 与本地持久化。
 */
enum class AudioMode(val wire: Int, val preference: String) {
    SPEAKER(0, "speaker"),
    MICROPHONE(1, "microphone");

    val isMicrophone: Boolean get() = this == MICROPHONE

    companion object {
        fun fromWire(value: Int): AudioMode = if (value == MICROPHONE.wire) MICROPHONE else SPEAKER

        fun fromPreference(value: String?): AudioMode =
            if (value.equals("microphone", ignoreCase = true) || value.equals("mic", ignoreCase = true)) {
                MICROPHONE
            } else {
                SPEAKER
            }
    }
}
