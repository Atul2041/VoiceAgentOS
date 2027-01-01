package com.voiceagent.os.core.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class RagDocument(
    val title: String,
    val content: String
)

object AuraRagStore {
    private const val PREFS = "aura_rag_knowledge"
    private const val KEY = "docs_json"

    fun listDocs(context: Context): List<RagDocument> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = obj.optString("title").trim()
            val content = obj.optString("content").trim()
            if (title.isNotBlank() && content.isNotBlank()) RagDocument(title, content) else null
        }
    }

    fun saveDoc(context: Context, title: String, content: String) {
        val t = title.trim()
        val c = content.trim()
        if (t.isBlank() || c.isBlank()) return
        val list = listDocs(context).filterNot { it.title.equals(t, ignoreCase = true) }.toMutableList()
        list.add(0, RagDocument(t, c))
        while (list.size > 40) list.removeAt(list.size - 1)
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("title", it.title).put("content", it.content)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }

    fun deleteDoc(context: Context, title: String) {
        val list = listDocs(context).filterNot { it.title.equals(title.trim(), ignoreCase = true) }
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("title", it.title).put("content", it.content)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }

    fun searchRelevant(context: Context, query: String, limit: Int = 3): List<RagDocument> {
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }.toSet()
        if (tokens.isEmpty()) return emptyList()

        return listDocs(context)
            .map { doc ->
                val haystack = "${doc.title} ${doc.content}".lowercase()
                val score = tokens.count { haystack.contains(it) }
                doc to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }
}
