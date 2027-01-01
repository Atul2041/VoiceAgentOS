package com.voiceagent.os.core.agent

import android.content.Context
import org.json.JSONArray

object AgentMemoryStore {
    private const val PREFS = "aura_ai_memory"
    private const val KEY_FACTS = "facts_json"

    fun getFacts(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FACTS, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until arr.length())
            .map { arr.optString(it).trim() }
            .filter { it.isNotBlank() }
    }

    fun addFact(context: Context, fact: String): Boolean {
        val clean = fact.trim()
        if (clean.isBlank()) return false
        val list = getFacts(context).toMutableList()
        if (list.any { it.equals(clean, ignoreCase = true) }) return true
        list.add(0, clean)
        while (list.size > 30) {
            list.removeAt(list.size - 1)
        }
        save(context, list)
        return true
    }

    fun removeFact(context: Context, indexZeroBased: Int): String? {
        val list = getFacts(context).toMutableList()
        if (indexZeroBased !in list.indices) return null
        val removed = list.removeAt(indexZeroBased)
        save(context, list)
        return removed
    }

    fun clearAll(context: Context) {
        save(context, emptyList())
    }

    private fun save(context: Context, list: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_FACTS, JSONArray(list).toString())
            .apply()
    }
}
