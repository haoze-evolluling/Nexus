package com.haoze.nexus.ui.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit

/** 与业务设置共用的 `settings_prefs`。 */
object SettingsPrefs {
    const val NAME = "settings_prefs"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
}

/** 读取布尔设置并在本地切换后写回。 */
@Composable
fun rememberBooleanPref(
    key: String,
    defaultValue: Boolean
): MutableState<Boolean> {
    val context = LocalContext.current
    val prefs = remember { SettingsPrefs.get(context) }
    return remember(key) {
        mutableStateOf(prefs.getBoolean(key, defaultValue))
    }
}

/** 读取整型设置。 */
@Composable
fun rememberIntPref(
    key: String,
    defaultValue: Int
): MutableState<Int> {
    val context = LocalContext.current
    val prefs = remember { SettingsPrefs.get(context) }
    return remember(key) {
        mutableIntStateOf(prefs.getInt(key, defaultValue))
    }
}

fun writeBooleanPref(context: Context, key: String, value: Boolean) {
    SettingsPrefs.get(context).edit { putBoolean(key, value) }
}

fun readBooleanPref(context: Context, key: String, defaultValue: Boolean): Boolean =
    SettingsPrefs.get(context).getBoolean(key, defaultValue)

fun readIntPref(context: Context, key: String, defaultValue: Int): Int =
    SettingsPrefs.get(context).getInt(key, defaultValue)

fun writeIntPref(context: Context, key: String, value: Int) {
    SettingsPrefs.get(context).edit { putInt(key, value) }
}

fun readStringPref(context: Context, key: String, defaultValue: String?): String? =
    SettingsPrefs.get(context).getString(key, defaultValue)

fun writeStringPref(context: Context, key: String, value: String) {
    SettingsPrefs.get(context).edit { putString(key, value) }
}
