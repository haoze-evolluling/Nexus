package com.haoze.nexus.sound

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal data class AudioSpriteSlice(
    val key: String,
    val startMillis: Long,
    val durationMillis: Long,
)

internal fun interface AudioSpriteConverter {
    fun convert(source: File, outputDirectory: File, slices: List<AudioSpriteSlice>): Map<String, File>
}

/**
 * 把 Mechvibes 单文件音频精灵按 config.json 的时间区间切成独立 WAV，
 * 这样 SoundPool 可以低延迟地按按键直接播放，而不必每次拖动播放头。
 */
internal class AndroidAudioSpriteConverter : AudioSpriteConverter {
    private data class DecodedPcm(
        val bytes: ByteArray,
        val sampleRate: Int,
        val channelCount: Int,
    )

    override fun convert(
        source: File,
        outputDirectory: File,
        slices: List<AudioSpriteSlice>,
    ): Map<String, File> {
        require(slices.isNotEmpty()) { "音效包没有可用的按键区间。" }
        val decoded = decodeToPcm16(source)
        outputDirectory.mkdirs()
        val bytesPerFrame = decoded.channelCount * 2
        val totalFrames = decoded.bytes.size / bytesPerFrame
        val convertedByRange = mutableMapOf<Pair<Long, Long>, File>()

        return slices.associate { slice ->
            require(slice.startMillis >= 0 && slice.durationMillis > 0) {
                "按键 ${slice.key} 的音频区间无效。"
            }
            val range = slice.startMillis to slice.durationMillis
            val file = convertedByRange.getOrPut(range) {
                val startFrame = (slice.startMillis * decoded.sampleRate / 1_000L)
                    .coerceIn(0, totalFrames.toLong())
                    .toInt()
                val requestedFrames = (slice.durationMillis * decoded.sampleRate / 1_000L)
                    .coerceAtLeast(1)
                    .toInt()
                val frameCount = requestedFrames.coerceAtMost(totalFrames - startFrame)
                require(frameCount > 0) { "按键 ${slice.key} 的音频区间超出源文件。" }
                val output = File(outputDirectory, "slice_${startFrame}_$frameCount.wav")
                output.writeBytes(
                    pcm16WavBytes(
                        pcm = decoded.bytes,
                        offset = startFrame * bytesPerFrame,
                        length = frameCount * bytesPerFrame,
                        sampleRate = decoded.sampleRate,
                        channelCount = decoded.channelCount,
                    )
                )
                output
            }
            slice.key to file
        }
    }

    private fun decodeToPcm16(source: File): DecodedPcm {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            } ?: error("音频精灵文件没有音频轨道。")
            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: error("音频轨道缺少 MIME 类型。")
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val output = ByteArrayOutputStream()
            val bufferInfo = MediaCodec.BufferInfo()
            var inputEnded = false
            var outputEnded = false
            var outputFormat = inputFormat
            while (!outputEnded) {
                if (!inputEnded) {
                    val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_MICROS)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                            ?: error("音频解码器没有返回输入缓冲区。")
                        inputBuffer.clear()
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputEnded = true
                        } else {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                sampleSize,
                                extractor.sampleTime,
                                0,
                            )
                            extractor.advance()
                        }
                    }
                }

                when (val outputIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_MICROS)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = codec.outputFormat
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    else -> if (outputIndex >= 0) {
                        if (bufferInfo.size > 0 &&
                            bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                        ) {
                            val outputBuffer = codec.getOutputBuffer(outputIndex)
                                ?: error("音频解码器没有返回输出缓冲区。")
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = ByteArray(bufferInfo.size)
                            outputBuffer.get(chunk)
                            output.write(chunk)
                            require(output.size() <= MAX_DECODED_BYTES) {
                                "解码后的音效包超过 64 MiB 安全上限。"
                            }
                        }
                        outputEnded =
                            bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        codec.releaseOutputBuffer(outputIndex, false)
                    }
                }
            }

            val sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val pcmEncoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
            val pcm16 = when (pcmEncoding) {
                AudioFormat.ENCODING_PCM_16BIT -> output.toByteArray()
                AudioFormat.ENCODING_PCM_FLOAT -> floatPcmTo16Bit(output.toByteArray())
                else -> error("不支持的 PCM 编码：$pcmEncoding")
            }
            require(pcm16.isNotEmpty()) { "音频精灵没有解码出任何采样。" }
            return DecodedPcm(pcm16, sampleRate, channelCount)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    private fun floatPcmTo16Bit(bytes: ByteArray): ByteArray {
        val input = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
        val output = ByteBuffer.allocate((bytes.size / 4) * 2).order(ByteOrder.LITTLE_ENDIAN)
        while (input.remaining() >= 4) {
            val sample = input.float.coerceIn(-1f, 1f)
            output.putShort((sample * Short.MAX_VALUE).toInt().toShort())
        }
        return output.array()
    }

    private companion object {
        const val CODEC_TIMEOUT_MICROS = 10_000L
        const val MAX_DECODED_BYTES = 64 * 1024 * 1024
    }
}

/** 将 PCM16 片段包装成标准 RIFF/WAVE 字节，便于 SoundPool 直接加载。 */
internal fun pcm16WavBytes(
    pcm: ByteArray,
    offset: Int,
    length: Int,
    sampleRate: Int,
    channelCount: Int,
): ByteArray {
    require(offset >= 0 && length >= 0 && offset + length <= pcm.size)
    require(sampleRate > 0 && channelCount > 0)
    val byteRate = sampleRate * channelCount * 2
    val output = ByteArrayOutputStream(44 + length)
    fun writeAscii(value: String) = output.write(value.toByteArray(Charsets.US_ASCII))
    fun writeInt(value: Int) = output.write(
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()
    )
    fun writeShort(value: Int) = output.write(
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort()).array()
    )

    writeAscii("RIFF")
    writeInt(36 + length)
    writeAscii("WAVE")
    writeAscii("fmt ")
    writeInt(16)
    writeShort(1)
    writeShort(channelCount)
    writeInt(sampleRate)
    writeInt(byteRate)
    writeShort(channelCount * 2)
    writeShort(16)
    writeAscii("data")
    writeInt(length)
    output.write(pcm, offset, length)
    return output.toByteArray()
}
