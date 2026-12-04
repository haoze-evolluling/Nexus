package com.haoze.nexus.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Android → PC microphone uplink. Audio reuses the NX01 header with mono Opus
 * and [FLAG_UPLINK]; NXMU control announces start/stop so the PC can react
 * before the first audio frame arrives.
 */
object MicUplinkPacket {
    const val SAMPLE_RATE = 48_000
    const val CHANNELS = 1
    const val FRAME_MS = 20
    const val BITRATE = 48_000

    private const val HEADER_SIZE = 40
    private const val MAGIC = "NX01"
    private const val CONTROL_MAGIC = "NXMU"
    private const val CONTROL_SIZE = 32
    private const val START = 1
    private const val STOP = 2

    private const val FLAG_FEC = 1
    private const val FLAG_DTX = 1 shl 1
    private const val FLAG_UPLINK = 1 shl 2

    fun encodeAudio(
        session: Long,
        sequence: Long,
        timestampNs: Long,
        opus: ByteArray,
    ): ByteArray {
        require(opus.size <= 0xffff) { "mic frame too large" }
        return ByteBuffer.allocate(HEADER_SIZE + opus.size).order(ByteOrder.BIG_ENDIAN).apply {
            put(MAGIC.toByteArray())
            put(NexusProtocol.version.toByte())
            put(NexusProtocol.codecOpus.toByte())
            putInt(SAMPLE_RATE)
            put(CHANNELS.toByte())
            put(0)
            putInt(BITRATE)
            putInt(session.toInt())
            putInt(sequence.toInt())
            putShort(opus.size.toShort())
            putShort(FRAME_MS.toShort())
            put((FLAG_FEC or FLAG_DTX or FLAG_UPLINK).toByte())
            put(byteArrayOf(0, 0, 0))
            putLong(timestampNs)
            put(opus)
        }.array()
    }

    fun encodeStart(session: Long): ByteArray = encodeControl(START, session)

    fun encodeStop(session: Long): ByteArray = encodeControl(STOP, session)

    private fun encodeControl(kind: Int, session: Long): ByteArray =
        ByteBuffer.allocate(CONTROL_SIZE).order(ByteOrder.BIG_ENDIAN).apply {
            put(CONTROL_MAGIC.toByteArray())
            put(NexusProtocol.version.toByte())
            put(kind.toByte())
            putShort(0)
            putInt(session.toInt())
            putInt(BITRATE)
            putShort(FRAME_MS.toShort())
            put(CHANNELS.toByte())
            put(ByteArray(13))
        }.array()
}
