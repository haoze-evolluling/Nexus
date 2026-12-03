package com.haoze.nexus.ui.compose

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val AVATAR_DIRECTORY = "recognition_avatars"
private const val AVATAR_BASE_URL =
    "https://raw.githubusercontent.com/haoze-evolluling/Nexus/main/avatars/"
private const val MAX_AVATAR_BYTES = 1_024 * 1_024L

sealed interface RecognitionAvatarState {
    data object Loading : RecognitionAvatarState
    data class Available(val file: File) : RecognitionAvatarState
    data object Failed : RecognitionAvatarState
}

/** Persists acknowledgement avatars outside the APK and shares concurrent downloads by file name. */
object RecognitionAvatarRepository {
    private val downloadMutex = Mutex()

    fun cachedAvatar(context: Context, avatarFileName: String): File? {
        val file = avatarDirectory(context).resolve(avatarFileName)
        return file.takeIf(::isValidImage)
    }

    suspend fun loadAvatar(context: Context, avatarFileName: String): File? =
        withContext(Dispatchers.IO) {
            validateAvatarFileName(avatarFileName)
            cachedAvatar(context, avatarFileName)?.let { return@withContext it }

            downloadMutex.withLock {
                cachedAvatar(context, avatarFileName)?.let { return@withLock it }
                downloadAvatar(context, avatarFileName)
            }
        }

    private fun downloadAvatar(context: Context, avatarFileName: String): File? {
        val directory = avatarDirectory(context)
        if (!directory.exists() && !directory.mkdirs()) return null

        val destination = directory.resolve(avatarFileName)
        val temporary = directory.resolve("..download")
        temporary.delete()

        return try {
            val url = URL(AVATAR_BASE_URL + avatarFileName)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }

            try {
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) throw IOException("HTTP ")

                connection.inputStream.use { input ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var totalBytes = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            totalBytes += count
                            if (totalBytes > MAX_AVATAR_BYTES) {
                                throw IOException("头像文件过大")
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (!isValidImage(temporary)) throw IOException("头像文件无效")
            replaceAtomically(destination, temporary)
            destination
        } catch (_: IOException) {
            null
        } finally {
            temporary.delete()
        }
    }

    /** 删除已缓存的致谢头像，下次展示时重新下载。 */
    fun clearCache(context: Context): Boolean {
        val directory = avatarDirectory(context)
        return !directory.exists() || directory.deleteRecursively()
    }

    private fun avatarDirectory(context: Context): File = File(context.filesDir, AVATAR_DIRECTORY)

    private fun replaceAtomically(destination: File, source: File) {
        val atomicFile = AtomicFile(destination)
        val output = atomicFile.startWrite()
        try {
            source.inputStream().use { input -> input.copyTo(output) }
            atomicFile.finishWrite(output)
        } catch (error: IOException) {
            atomicFile.failWrite(output)
            throw error
        }
    }

    private fun isValidImage(file: File): Boolean {
        if (!file.isFile || file.length() == 0L) return false
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth > 0 && options.outHeight > 0
    }

    private fun validateAvatarFileName(avatarFileName: String) {
        require(avatarFileName.matches(Regex("[a-z0-9_]+_avatar\\.jpg"))) {
            "头像文件名无效"
        }
    }
}
