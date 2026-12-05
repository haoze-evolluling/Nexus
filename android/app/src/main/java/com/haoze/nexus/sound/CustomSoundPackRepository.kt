package com.haoze.nexus.sound

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** 当前选中的导入音效包 id；为空表示使用内置合成音效。 */
const val CUSTOM_SOUND_PACK_PREFERENCE = "custom_sound_pack_id"

const val SETTINGS_PREFERENCES_NAME = "settings_prefs"

data class CustomSoundPack(
    val id: String,
    val name: String,
    val directory: File,
    val defaultPressFiles: List<File>,
    val defaultReleaseFiles: List<File>,
    val pressFiles: Map<Int, List<File>>,
    val releaseFiles: Map<Int, List<File>>,
)

sealed interface SoundPackImportResult {
    data class Success(val pack: CustomSoundPack) : SoundPackImportResult
    data class Duplicate(val pack: CustomSoundPack) : SoundPackImportResult
    data class Failure(val message: String) : SoundPackImportResult
}

/**
 * Mechvibes V2 音效包仓库：负责 ZIP 安全解压、config.json 解析、
 * 单文件音频精灵转换，以及 `filesDir/soundpacks` 下的安装/删除。
 */
class CustomSoundPackRepository(
    private val context: Context,
) {
    private val audioSpriteConverter: AudioSpriteConverter = AndroidAudioSpriteConverter()

    private companion object {
        const val MAX_ARCHIVE_ENTRIES = 512
        const val MAX_UNCOMPRESSED_BYTES = 64L * 1024L * 1024L
        const val MAX_ENTRY_BYTES = 16L * 1024L * 1024L
        val AUDIO_EXTENSIONS = setOf("mp3", "ogg", "wav", "m4a", "aac", "flac")
    }

    private val packsDirectory = File(context.filesDir, "soundpacks")
    private val preferences = context.getSharedPreferences(
        SETTINGS_PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun selectedPackId(): String? =
        preferences.getString(CUSTOM_SOUND_PACK_PREFERENCE, null)

    fun select(packId: String?) {
        preferences.edit {
            if (packId == null) remove(CUSTOM_SOUND_PACK_PREFERENCE)
            else putString(CUSTOM_SOUND_PACK_PREFERENCE, packId)
        }
    }

    fun selectedPack(): CustomSoundPack? {
        val selectedId = selectedPackId() ?: return null
        return findPack(selectedId) ?: run {
            select(null)
            null
        }
    }

    fun listPacks(): List<CustomSoundPack> = packsDirectory.listFiles()
        .orEmpty()
        .filter { it.isDirectory }
        .mapNotNull { directory -> runCatching { parsePack(directory) }.getOrNull() }
        .sortedBy { it.name.lowercase() }

    fun findPack(id: String): CustomSoundPack? {
        val directory = File(packsDirectory, safePackId(id))
        if (!directory.isDirectory) return null
        return runCatching { parsePack(directory) }.getOrNull()
    }

    fun deletePack(id: String): Boolean {
        val pack = findPack(id) ?: return false
        val wasSelected = selectedPackId() == pack.id
        val deleted = pack.directory.deleteRecursively()
        if (deleted && wasSelected) select(null)
        return deleted
    }

    /** 删除全部导入的音效包，并恢复使用内置合成音效。 */
    fun deleteAllPacks(): Boolean {
        val allDeleted = packsDirectory.listFiles().orEmpty().all { it.deleteRecursively() }
        select(null)
        return allDeleted
    }

    fun importZip(input: InputStream): SoundPackImportResult {
        packsDirectory.mkdirs()
        val staging = File(packsDirectory, ".import-${System.nanoTime()}")
        return try {
            staging.mkdirs()
            extractZip(input, staging)
            val configFile = staging.walkTopDown()
                .firstOrNull { it.isFile && it.name.equals("config.json", ignoreCase = true) }
                ?: return SoundPackImportResult.Failure("压缩包中没有 config.json 文件。")
                    .also { staging.deleteRecursively() }
            val root = configFile.parentFile ?: staging
            val parsed = preparePack(root)
            findPack(parsed.id)?.let { existing ->
                staging.deleteRecursively()
                return SoundPackImportResult.Duplicate(existing)
            }
            val destination = File(packsDirectory, safePackId(parsed.id))
            if (!root.renameTo(destination)) {
                root.copyRecursively(destination, overwrite = true)
            }
            staging.deleteRecursively()
            val installed = parsePack(destination)
            select(installed.id)
            SoundPackImportResult.Success(installed)
        } catch (error: UnsupportedSoundPackException) {
            staging.deleteRecursively()
            SoundPackImportResult.Failure(error.message ?: "不支持的音效包。")
        } catch (error: Exception) {
            staging.deleteRecursively()
            SoundPackImportResult.Failure(error.message ?: "无法导入该音效包。")
        }
    }

    private fun preparePack(root: File): CustomSoundPack {
        val configFile = File(root, "config.json")
        require(configFile.isFile) { "音效包的 config.json 必须位于压缩包根目录。" }
        val config = JSONObject(configFile.readText())
        if (config.optString("key_define_type") == "single") {
            convertAudioSpritePack(root, configFile, config)
        }
        return parsePack(root)
    }

    private fun convertAudioSpritePack(root: File, configFile: File, config: JSONObject) {
        val sourceFiles = resolveAudioPattern(root, config.optString("sound"))
        require(sourceFiles.size == 1) { "音频精灵音效包必须只引用一个音频文件。" }
        val definitions = config.optJSONObject("defines")
            ?: error("音频精灵音效包没有按键定义。")
        val slices = definitions.keys().asSequence().mapNotNull { key ->
            val range = definitions.optJSONArray(key) ?: return@mapNotNull null
            if (range.length() < 2) return@mapNotNull null
            AudioSpriteSlice(
                key = key,
                startMillis = range.optLong(0, -1),
                durationMillis = range.optLong(1, -1),
            )
        }.toList()
        require(slices.isNotEmpty()) { "音频精灵音效包没有有效的按键区间。" }

        val generatedDirectory = File(root, ".nexus-samples")
        val converted = audioSpriteConverter.convert(sourceFiles.single(), generatedDirectory, slices)
        require(converted.isNotEmpty()) { "没有成功转换出任何音频片段。" }
        val convertedDefinitions = JSONObject()
        converted.forEach { (key, file) ->
            convertedDefinitions.put(key, file.relativeTo(root).invariantSeparatorsPath)
        }
        val defaultFile = converted["30"] ?: converted.values.first()
        if (!File(root, "config.original.json").exists()) {
            File(root, "config.original.json").writeText(config.toString(2))
        }
        config.put("key_define_type", "multi")
        config.put("sound", defaultFile.relativeTo(root).invariantSeparatorsPath)
        config.put("soundup", "")
        config.put("defines", convertedDefinitions)
        config.put("version", 2)
        configFile.writeText(config.toString(2))
    }

    private fun extractZip(input: InputStream, destination: File) {
        var entryCount = 0
        var totalBytes = 0L
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                require(entryCount <= MAX_ARCHIVE_ENTRIES) { "压缩包内文件过多。" }
                val relativePath = validatedArchivePath(entry.name)
                if (relativePath.isEmpty()) continue
                val output = File(destination, relativePath)
                val destinationPath = destination.canonicalPath + File.separator
                require(output.canonicalPath.startsWith(destinationPath)) {
                    "音效包包含不安全的路径。"
                }
                if (entry.isDirectory) {
                    output.mkdirs()
                } else {
                    output.parentFile?.mkdirs()
                    output.outputStream().buffered().use { target ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var entryBytes = 0L
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            entryBytes += count
                            totalBytes += count
                            require(entryBytes <= MAX_ENTRY_BYTES) { "音效包内单个文件过大。" }
                            require(totalBytes <= MAX_UNCOMPRESSED_BYTES) { "音效包体积过大。" }
                            target.write(buffer, 0, count)
                        }
                    }
                }
                zip.closeEntry()
            }
        }
    }

    private fun parsePack(root: File): CustomSoundPack {
        val configFile = File(root, "config.json")
        require(configFile.isFile) { "音效包的 config.json 必须位于压缩包根目录。" }
        val config = JSONObject(configFile.readText())
        val type = config.optString("key_define_type")
        if (type == "single") {
            throw UnsupportedSoundPackException("音频精灵音效包尚未转换为低延迟格式。")
        }
        require(type == "multi") { "仅支持 Mechvibes V2 多文件音效包。" }

        val name = config.optString("name").trim().ifEmpty { "导入的音效包" }
        val configuredId = config.optString("id").trim()
        val id = safePackId(configuredId.ifEmpty { stableId(name, configFile.readText()) })
        val defaultPress = resolveAudioPattern(root, config.optString("sound"))
        val defaultRelease = resolveAudioPattern(root, config.optString("soundup"))
        val press = mutableMapOf<Int, List<File>>()
        val release = mutableMapOf<Int, List<File>>()
        val definitions = config.optJSONObject("defines") ?: JSONObject()
        definitions.keys().forEach { rawKey ->
            val isRelease = rawKey.endsWith("-up")
            val keyCode = rawKey.removeSuffix("-up").toIntOrNull() ?: return@forEach
            val files = resolveAudioPattern(root, definitions.optString(rawKey))
            if (files.isNotEmpty()) {
                if (isRelease) release[keyCode] = files else press[keyCode] = files
            }
        }
        require(defaultPress.isNotEmpty() || press.isNotEmpty()) {
            "音效包没有任何可播放的按下音效。"
        }
        return CustomSoundPack(
            id = id,
            name = name,
            directory = root,
            defaultPressFiles = defaultPress,
            defaultReleaseFiles = defaultRelease,
            pressFiles = press,
            releaseFiles = release,
        )
    }

    private fun resolveAudioPattern(root: File, pattern: String): List<File> {
        if (pattern.isBlank()) return emptyList()
        val candidates = expandNumberRange(pattern)
        return candidates.mapNotNull { relativePath ->
            val safePath = runCatching { validatedArchivePath(relativePath) }.getOrNull()
                ?: return@mapNotNull null
            val file = File(root, safePath)
            val rootPath = root.canonicalPath + File.separator
            val supported = file.extension.lowercase() in AUDIO_EXTENSIONS
            file.takeIf { supported && it.isFile && it.canonicalPath.startsWith(rootPath) }
        }
    }

    private fun stableId(name: String, config: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$name\n$config".toByteArray())
            .take(8)
            .joinToString("") { byte -> "%02x".format(byte) }
        return "pack-$digest"
    }

    private fun safePackId(value: String): String = value
        .lowercase()
        .replace(Regex("[^a-z0-9._-]+"), "-")
        .trim('-', '.')
        .take(80)
        .ifEmpty { "imported-pack" }
}

internal fun validatedArchivePath(path: String): String {
    val normalized = path.replace('\\', '/').trimStart('/')
    require(normalized.isNotBlank()) { "音效包包含空路径。" }
    require(!Regex("^[A-Za-z]:").containsMatchIn(normalized)) { "音效包包含不安全的路径。" }
    require(normalized.split('/').none { it == ".." }) { "音效包包含不安全的路径。" }
    return normalized
}

internal fun expandNumberRange(pattern: String): List<String> {
    val match = Regex("\\{(-?\\d+)-(-?\\d+)\\}").find(pattern) ?: return listOf(pattern)
    val start = match.groupValues[1].toInt()
    val end = match.groupValues[2].toInt()
    require(end >= start && end - start <= 64) { "音频文件范围无效或过大。" }
    return (start..end).map { value -> pattern.replaceRange(match.range, value.toString()) }
}

private class UnsupportedSoundPackException(message: String) : IllegalArgumentException(message)

private val MECHVIBES_LETTER_KEY_CODES = intArrayOf(
    30, 48, 46, 32, 18, 33, 34, 35, 23, 36, 37, 38, 50,
    49, 24, 25, 16, 19, 31, 20, 22, 47, 17, 45, 21, 44,
)

/**
 * HID Usage 键码与 Mechvibes 键盘事件码的对应关系。
 * Mechvibes 使用 Windows 虚拟键码/扫描码组合，音效包 defines 以它们为键。
 */
internal fun mechvibesKeyCodeForHid(hidCode: Int): Int? = when (hidCode) {
    in 0x04..0x1d -> MECHVIBES_LETTER_KEY_CODES[hidCode - 0x04]

    in 0x1e..0x26 -> hidCode - 0x1c
    0x27 -> 11
    0x28 -> 28
    0x29 -> 1
    0x2a -> 14
    0x2b -> 15
    0x2c -> 57
    0x2d -> 12
    0x2e -> 13
    0x2f -> 26
    0x30 -> 27
    0x31 -> 43
    0x33 -> 39
    0x34 -> 40
    0x35 -> 41
    0x36 -> 51
    0x37 -> 52
    0x38 -> 53
    0x39 -> 58
    in 0x3a..0x43 -> 59 + (hidCode - 0x3a)
    0x44 -> 87
    0x45 -> 88
    0x46 -> 3639
    0x47 -> 70
    0x48 -> 3653
    0x49 -> 3666
    0x4a -> 3655
    0x4b -> 3657
    0x4c -> 3667
    0x4d -> 3663
    0x4e -> 3665
    0x4f -> 57421
    0x50 -> 57419
    0x51 -> 57424
    0x52 -> 57416
    0x53 -> 69
    0xe0 -> 29
    0xe1 -> 42
    0xe2 -> 56
    0xe3 -> 3675
    0xe4 -> 3613
    0xe5 -> 54
    0xe6 -> 3640
    0xe7 -> 3676
    else -> null
}
