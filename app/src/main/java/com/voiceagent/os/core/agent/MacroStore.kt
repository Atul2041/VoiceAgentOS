package com.voiceagent.os.core.agent

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class SavedMacro(
    val id: String,
    val name: String,
    val steps: List<String>,
    val createdAt: Long = System.currentTimeMillis()
)

object MacroStore {
    private const val PREFS_NAME = "aura_macros_prefs"
    private const val KEY_MACROS = "macros_json"

    private val _macros = MutableStateFlow<List<SavedMacro>>(emptyList())
    val macros: StateFlow<List<SavedMacro>> = _macros.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingName = MutableStateFlow("")
    val recordingName: StateFlow<String> = _recordingName.asStateFlow()

    private val _recordingSteps = MutableStateFlow<List<String>>(emptyList())
    val recordingSteps: StateFlow<List<String>> = _recordingSteps.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_MACROS, "[]") ?: "[]"
            val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val stepsArr = o.optJSONArray("steps") ?: JSONArray()
                    val steps = (0 until stepsArr.length()).mapNotNull { j ->
                        stepsArr.optString(j).takeIf { it.isNotBlank() }
                    }
                    add(
                        SavedMacro(
                            id = o.optString("id", "m_${i}"),
                            name = o.optString("name", "Macro"),
                            steps = steps,
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            _macros.value = list
            loaded = true
        }
    }

    fun startRecording(name: String) {
        _recordingName.value = name.trim().ifBlank { "New Macro" }
        _recordingSteps.value = emptyList()
        _isRecording.value = true
    }

    fun recordStepIfActive(stepCommand: String) {
        if (!_isRecording.value) return
        val clean = stepCommand.trim()
        if (clean.isBlank()) return
        val lower = clean.lowercase()
        // Never record the stop command itself
        if (lower.contains("stop macro") || lower.contains("मैक्रो बंद") || lower.contains("रिकॉर्डिंग बंद")) {
            return
        }
        _recordingSteps.value = _recordingSteps.value + clean
    }

    fun stopAndSaveRecording(context: Context, overrideName: String? = null): SavedMacro? {
        if (!_isRecording.value) return null
        val name = overrideName?.trim()?.takeIf { it.isNotBlank() } ?: _recordingName.value
        val steps = _recordingSteps.value
        _isRecording.value = false
        _recordingName.value = ""
        _recordingSteps.value = emptyList()
        if (steps.isEmpty()) return null
        return saveMacro(context, name, steps)
    }

    fun cancelRecording() {
        _isRecording.value = false
        _recordingName.value = ""
        _recordingSteps.value = emptyList()
    }

    fun saveMacro(context: Context, name: String, steps: List<String>): SavedMacro {
        ensureLoaded(context)
        val cleanName = name.trim().ifBlank { "Macro" }
        val cleanSteps = steps.map { it.trim() }.filter { it.isNotBlank() }
        val macro = SavedMacro(
            id = "macro_${System.currentTimeMillis()}",
            name = cleanName,
            steps = cleanSteps
        )
        val updated = listOf(macro) + _macros.value.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        _macros.value = updated
        persist(context, updated)
        return macro
    }

    fun findMacro(context: Context, query: String): SavedMacro? {
        ensureLoaded(context)
        val q = query.trim()
        return _macros.value.firstOrNull { it.name.equals(q, ignoreCase = true) }
            ?: _macros.value.firstOrNull { it.name.contains(q, ignoreCase = true) }
    }

    fun deleteMacro(context: Context, id: String) {
        ensureLoaded(context)
        val updated = _macros.value.filterNot { it.id == id || it.name.equals(id, ignoreCase = true) }
        _macros.value = updated
        persist(context, updated)
    }

    private fun persist(context: Context, list: List<SavedMacro>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("createdAt", m.createdAt)
                    .put("steps", JSONArray(m.steps))
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MACROS, arr.toString())
            .apply()
    }
}
