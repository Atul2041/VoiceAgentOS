package com.voiceagent.os.core.agent

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ActivityCategory(val label: String) {
    VOICE("Voice"),
    TOOL("Tools"),
    CALL("Calls"),
    NOTIF("Notifs"),
    MACRO("Macros"),
    CODE("Code"),
    RESEARCH("Research"),
    SYSTEM("System")
}

data class ActivityEntry(
    val id: Long,
    val time: String,
    val category: ActivityCategory,
    val title: String,
    val detail: String,
    val success: Boolean = true
)

object ActivityLogStore {
    private const val PREFS_NAME = "aura_activity_log"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 120

    private val _entries = MutableStateFlow<List<ActivityEntry>>(emptyList())
    val entries: StateFlow<List<ActivityEntry>> = _entries.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES, "[]") ?: "[]"
            val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cat = runCatching {
                        ActivityCategory.valueOf(o.optString("category", ActivityCategory.SYSTEM.name))
                    }.getOrDefault(ActivityCategory.SYSTEM)
                    add(
                        ActivityEntry(
                            id = o.optLong("id", System.nanoTime() + i),
                            time = o.optString("time", ""),
                            category = cat,
                            title = o.optString("title", ""),
                            detail = o.optString("detail", ""),
                            success = o.optBoolean("success", true)
                        )
                    )
                }
            }
            _entries.value = list
            loaded = true
        }
    }

    fun record(
        context: Context,
        category: ActivityCategory,
        title: String,
        detail: String,
        success: Boolean = true
    ) {
        ensureLoaded(context)
        val time = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date())
        val entry = ActivityEntry(
            id = System.nanoTime(),
            time = time,
            category = category,
            title = title.take(80),
            detail = detail.take(260),
            success = success
        )
        val updated = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
        _entries.value = updated
        persist(context, updated)
    }

    fun clear(context: Context) {
        _entries.value = emptyList()
        loaded = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENTRIES)
            .apply()
    }

    private fun persist(context: Context, list: List<ActivityEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("time", e.time)
                    .put("category", e.category.name)
                    .put("title", e.title)
                    .put("detail", e.detail)
                    .put("success", e.success)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, arr.toString())
            .apply()
    }
}
