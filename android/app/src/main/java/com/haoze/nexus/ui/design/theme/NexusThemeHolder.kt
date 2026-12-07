package com.haoze.nexus.ui.design.theme

import android.content.Context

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
