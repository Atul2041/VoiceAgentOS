package com.voiceagent.os.core.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class VoiceShortcut(
    val trigger: String,
    val actionCommand: String
)

object CustomShortcutsStore {
    private const val PREFS = "aura_custom_shortcuts"
    private const val KEY = "shortcuts_json"

    fun loadAll(context: Context): List<VoiceShortcut> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val t = obj.optString("trigger").trim()
            val a = obj.optString("action").trim()
            if (t.isNotBlank() && a.isNotBlank()) VoiceShortcut(t, a) else null
        }
    }

    fun addShortcut(context: Context, trigger: String, actionCommand: String) {
        val t = trigger.trim()
        val a = actionCommand.trim()
        if (t.isBlank() || a.isBlank()) return
        val list = loadAll(context).filterNot { it.trigger.equals(t, ignoreCase = true) }.toMutableList()
        list.add(0, VoiceShortcut(t, a))
        save(context, list)
    }

    fun removeShortcut(context: Context, trigger: String): Boolean {
        val list = loadAll(context)
        val filtered = list.filterNot { it.trigger.equals(trigger.trim(), ignoreCase = true) }
        save(context, filtered)
        return filtered.size < list.size
    }

    fun matchShortcut(context: Context, userInput: String): VoiceShortcut? {
        val lower = userInput.trim().lowercase()
        return loadAll(context).firstOrNull { lower == it.trigger.lowercase() || lower.contains(it.trigger.lowercase()) }
    }

    private fun save(context: Context, list: List<VoiceShortcut>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("trigger", it.trigger).put("action", it.actionCommand))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}
