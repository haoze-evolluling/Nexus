package com.haoze.nexus.macro

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

class MacroRepository(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "macro_prefs"
        private const val KEY_MACROS = "macros"
    }

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getAllMacros(): List<Macro> {
        val storedMacros = loadMacrosFromStorage()

        if (storedMacros.isEmpty()) {
            val presets = PresetMacros.getPresets(context)
            saveMacrosToStorage(presets)
            return presets
        }

        val presets = PresetMacros.getPresets(context)
        val customs = storedMacros.filter { !it.isPreset }

        return presets + customs
    }

    fun addCustomMacro(label: String, description: String, command: String, sendEnter: Boolean = false): Macro {
        val macro = Macro(label = label, command = command, description = description, isPreset = false, sortOrder = 1000, sendEnter = sendEnter)
        val macros = getAllMacros().toMutableList()
        macros.add(macro)
        saveMacrosToStorage(macros)
        return macro
    }

    fun updateCustomMacro(id: String, label: String, description: String, command: String, sendEnter: Boolean = false): Boolean {
        val macros = getAllMacros().toMutableList()
        val index = macros.indexOfFirst { it.id == id && !it.isPreset }

        if (index == -1) return false

        macros[index] = macros[index].copy(label = label, description = description, command = command, sendEnter = sendEnter)
        saveMacrosToStorage(macros)
        return true
    }

    fun deleteCustomMacro(id: String): Boolean {
        val macros = getAllMacros().toMutableList()
        val removed = macros.removeAll { it.id == id && !it.isPreset }

        if (removed) {
            saveMacrosToStorage(macros)
        }

        return removed
    }

    private fun loadMacrosFromStorage(): List<Macro> {
        val jsonString = prefs.getString(KEY_MACROS, null) ?: return emptyList()

        return try {
            val jsonArray = JSONArray(jsonString)
            (0 until jsonArray.length()).map { i ->
                val obj = jsonArray.getJSONObject(i)
                Macro(
                    id = obj.getString("id"),
                    label = obj.getString("label"),
                    command = obj.getString("command"),
                    description = obj.optString("description", ""),
                    isPreset = obj.getBoolean("isPreset"),
                    sortOrder = obj.getInt("sortOrder"),
                    sendEnter = obj.optBoolean("sendEnter", false)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveMacrosToStorage(macros: List<Macro>) {
        val jsonArray = JSONArray()
        macros.forEach { macro ->
            val obj = JSONObject().apply {
                put("id", macro.id)
                put("label", macro.label)
                put("command", macro.command)
                put("description", macro.description)
                put("isPreset", macro.isPreset)
                put("sortOrder", macro.sortOrder)
                put("sendEnter", macro.sendEnter)
            }
            jsonArray.put(obj)
        }

        prefs.edit {
            putString(KEY_MACROS, jsonArray.toString())
        }
    }

    fun resetToDefaults() {
        val presets = PresetMacros.getPresets(context)
        saveMacrosToStorage(presets)
    }
}