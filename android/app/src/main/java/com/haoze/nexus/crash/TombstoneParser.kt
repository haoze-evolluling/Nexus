package com.haoze.nexus.crash

import java.io.ByteArrayOutputStream
import java.io.InputStream

object TombstoneParser {

    fun parse(stream: InputStream): String {
        val bytes = runCatching {
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var read: Int
            var total = 0
            val maxBytes = 1024 * 1024
            while (stream.read(buffer).also { read = it } != -1) {
                out.write(buffer, 0, read)
                total += read
                if (total >= maxBytes) break
            }
            out.toByteArray()
        }.getOrNull() ?: return "(Unable to read trace stream)"

        return parse(bytes)
    }

    fun parse(bytes: ByteArray): String {
        if (bytes.isEmpty()) return "(Empty tombstone trace)"

        if (TombstoneWireReader.isLikelyProtobuf(bytes)) {
            return runCatching {
                val result = TombstoneProtobufDecoder.parse(bytes)
                if (result.signalNumber > 0 || result.signalName.isNotBlank() ||
                    result.abortMessage.isNotBlank() || result.buildFingerprint.isNotBlank() ||
                    result.threads.isNotEmpty()
                ) {
                    result.format()
                } else {
                    TombstoneTextSanitizer.fallbackExtractText(bytes)
                }
            }.getOrElse {
                TombstoneTextSanitizer.fallbackExtractText(bytes)
            }
        }

        return TombstoneTextSanitizer.sanitizePlainTextTombstone(bytes)
    }
}
