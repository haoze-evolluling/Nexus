package com.haoze.nexus.ui.design.theme

import android.content.SharedPreferences
import androidx.core.content.edit

/** 主题持久化的最小抽象，便于单元测试注入内存实现。 */
interface ThemePrefs {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun getInt(key: String, defaultValue: Int): Int
    fun getFloat(key: String, defaultValue: Float): Float
    fun getString(key: String, defaultValue: String?): String?
    fun contains(key: String): Boolean

    fun putBoolean(key: String, value: Boolean)
    fun putInt(key: String, value: Int)
    fun putFloat(key: String, value: Float)
    fun putString(key: String, value: String?)
    fun remove(key: String)
}

/** 基于 `settings_prefs` 的 [ThemePrefs] 实现，与旧版设置共用同一个文件。 */
class SharedPrefsThemePrefs(
    private val prefs: SharedPreferences
) : ThemePrefs {

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Int =
        prefs.getInt(key, defaultValue)

    override fun getFloat(key: String, defaultValue: Float): Float =
        prefs.getFloat(key, defaultValue)

    override fun getString(key: String, defaultValue: String?): String? =
        prefs.getString(key, defaultValue)

    override fun contains(key: String): Boolean = prefs.contains(key)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit { putBoolean(key, value) }
    }

    override fun putInt(key: String, value: Int) {
        prefs.edit { putInt(key, value) }
    }

    override fun putFloat(key: String, value: Float) {
        prefs.edit { putFloat(key, value) }
    }

    override fun putString(key: String, value: String?) {
        prefs.edit { putString(key, value) }
    }

    override fun remove(key: String) {
        prefs.edit { remove(key) }
    }
}
