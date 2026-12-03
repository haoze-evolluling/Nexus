package com.haoze.nexus.ui.design.theme

import android.content.Context

/**
 * 主题单例持有者，替代 BakaSU 中的 Koin 注入。
 * 在 [com.haoze.nexus.NexusApplication] 中初始化。
 */
object NexusThemeHolder {

    val config = ThemeConfig()
    val cardConfig = CardConfig()

    var repository: ThemeRepository? = null
        private set

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = context.applicationContext
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val repo = ThemeRepository(SharedPrefsThemePrefs(prefs))
        repository = repo
        repo.loadInto(config, cardConfig)
    }
}
