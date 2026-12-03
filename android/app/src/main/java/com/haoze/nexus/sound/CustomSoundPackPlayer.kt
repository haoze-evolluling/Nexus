package com.haoze.nexus.sound

import android.media.SoundPool
import java.io.File
import kotlin.random.Random

/**
 * 把导入的 Mechvibes 音效包装进共享的 [SoundPool]。
 *
 * 由 [KeyboardSoundSynthesizer] 在后台线程调用 [load]，
 * 主线程只负责播放；自定义音效激活时内置合成音效不会被加载。
 */
internal class CustomSoundPackPlayer {
    private var pool: SoundPool? = null

    @Volatile
    private var active = false
    private val loadedIds = mutableListOf<Int>()
    private var defaultPress = emptyList<Int>()
    private var defaultRelease = emptyList<Int>()
    private var press = emptyMap<Int, List<Int>>()
    private var release = emptyMap<Int, List<Int>>()

    fun attach(soundPool: SoundPool) {
        pool = soundPool
    }

    @Synchronized
    fun load(pack: CustomSoundPack?) {
        unloadLocked()
        active = false
        val soundPool = pool ?: return
        if (pack == null) return

        defaultPress = loadFiles(soundPool, pack.defaultPressFiles)
        defaultRelease = loadFiles(soundPool, pack.defaultReleaseFiles)
        press = pack.pressFiles.mapValues { (_, files) -> loadFiles(soundPool, files) }
            .filterValues { it.isNotEmpty() }
        release = pack.releaseFiles.mapValues { (_, files) -> loadFiles(soundPool, files) }
            .filterValues { it.isNotEmpty() }
        active = defaultPress.isNotEmpty() || press.isNotEmpty()
    }

    @Synchronized
    fun unload() {
        unloadLocked()
        active = false
    }

    /** @return true 表示自定义音效包正在接管播放（即使该键没有专属音效）。 */
    @Synchronized
    fun playPress(hidCode: Int): Boolean {
        if (!active) return false
        val keyCode = mechvibesKeyCodeForHid(hidCode)
        val candidates = keyCode?.let { press[it] } ?: defaultPress
        play(candidates.randomOrNull() ?: defaultPress.randomOrNull(), if (hidCode == 0x2C) 1f else 0.8f)
        return true
    }

    @Synchronized
    fun playRelease(hidCode: Int): Boolean {
        if (!active) return false
        val keyCode = mechvibesKeyCodeForHid(hidCode)
        val candidates = keyCode?.let { release[it] } ?: defaultRelease
        play(candidates.randomOrNull() ?: defaultRelease.randomOrNull(), if (hidCode == 0x2C) 0.9f else 0.8f)
        return true
    }

    private fun loadFiles(soundPool: SoundPool, files: List<File>): List<Int> =
        files.mapNotNull { file ->
            val id = runCatching { soundPool.load(file.absolutePath, 1) }.getOrDefault(0)
            if (id > 0) loadedIds += id
            id.takeIf { it > 0 }
        }

    private fun play(soundId: Int?, volume: Float) {
        val id = soundId ?: return
        pool?.play(id, volume, volume, 1, 0, 1.0f)
    }

    private fun unloadLocked() {
        val soundPool = pool ?: return
        loadedIds.forEach { id -> runCatching { soundPool.unload(id) } }
        loadedIds.clear()
        defaultPress = emptyList()
        defaultRelease = emptyList()
        press = emptyMap()
        release = emptyMap()
    }
}
