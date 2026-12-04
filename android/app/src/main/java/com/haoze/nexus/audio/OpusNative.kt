package com.haoze.nexus.audio

object OpusNative {
    /** libopus application 常量：语音场景启用高通与语音调优。 */
    const val APPLICATION_VOIP = 2048
    const val APPLICATION_AUDIO = 2049

    init { System.loadLibrary("nexus_native") }
    external fun createEncoder(
        sampleRate: Int,
        channels: Int,
        bitrate: Int,
        application: Int = APPLICATION_VOIP,
    ): Long
    external fun encode(handle: Long, pcm16le: ByteArray, frameSamples: Int, channels: Int): ByteArray?
    external fun setEncoderBitrate(handle: Long, bitrate: Int): Boolean
    external fun destroyEncoder(handle: Long)
    external fun createDecoder(sampleRate: Int, channels: Int): Long
    external fun decode(handle: Long, opusFrame: ByteArray, decodeFec: Boolean): ByteArray?
    external fun decodePlc(handle: Long, frameSamples: Int): ByteArray?
    external fun destroyDecoder(handle: Long)
}

