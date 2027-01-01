package com.voiceagent.os.core.agent

import android.content.Context
import org.json.JSONArray

object UserProfileStore {
    private const val PREFS = "aura_user_profiles"
    private const val KEY_PROFILES = "profiles_json"
    private const val KEY_ACTIVE = "active_profile"

    fun getActiveProfile(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE, "Default") ?: "Default"
    }

    fun setActiveProfile(context: Context, name: String) {
        val clean = name.trim().ifBlank { "Default" }
        val list = getProfiles(context).toMutableList()
        if (list.none { it.equals(clean, ignoreCase = true) }) {
            list.add(clean)
            saveProfiles(context, list)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACTIVE, clean)
            .apply()
    }

    fun getProfiles(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, "[\"Default\"]") ?: "[\"Default\"]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray().put("Default"))
        val list = (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotBlank) }
        return if (list.isEmpty()) listOf("Default") else list
    }

    private fun saveProfiles(context: Context, list: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROFILES, JSONArray(list).toString())
            .apply()
    }
}
