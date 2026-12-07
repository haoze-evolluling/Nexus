package com.haoze.nexus.audio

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
