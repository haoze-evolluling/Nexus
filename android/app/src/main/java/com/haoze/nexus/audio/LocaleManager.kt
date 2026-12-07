package com.haoze.nexus.audio

import android.content.Context
import com.haoze.nexus.ui.AppLanguageManager
import com.haoze.nexus.ui.AppLanguageMode

enum class AppLanguage(val storageValue: String, val tag: String?) {
    SYSTEM(AppLanguageMode.SYSTEM.storageValue, null),
    ZH(AppLanguageMode.CHINESE.storageValue, "zh"),
    EN(AppLanguageMode.ENGLISH.storageValue, "en");

    companion object {
        fun fromStorage(value: String?): AppLanguage = entries.firstOrNull { it.storageValue == value } ?: SYSTEM

        fun fromMode(mode: AppLanguageMode): AppLanguage = when (mode) {
            AppLanguageMode.SYSTEM -> SYSTEM
            AppLanguageMode.CHINESE -> ZH
            AppLanguageMode.ENGLISH -> EN
        }
    }

    fun toMode(): AppLanguageMode = when (this) {
        SYSTEM -> AppLanguageMode.SYSTEM
        ZH -> AppLanguageMode.CHINESE
        EN -> AppLanguageMode.ENGLISH
    }
}

object LocaleManager {
    fun current(context: Context): AppLanguage =
        AppLanguage.fromMode(AppLanguageManager.getMode(context))

    fun set(context: Context, language: AppLanguage) {
        AppLanguageManager.setMode(context, language.toMode())
    }

    fun wrap(context: Context): Context = AppLanguageManager.wrap(context)
}
