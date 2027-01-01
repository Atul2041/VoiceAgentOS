package com.voiceagent.os.core.studio

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File

data class GeneratedApp(
    val id: String,
    val title: String,
    val htmlFile: File,
    val updatedAt: Long
)

object AppStudioManager {

    private val _apps = MutableStateFlow<List<GeneratedApp>>(emptyList())
    val apps: StateFlow<List<GeneratedApp>> = _apps.asStateFlow()

    private val _activeApp = MutableStateFlow<GeneratedApp?>(null)
    val activeApp: StateFlow<GeneratedApp?> = _activeApp.asStateFlow()

    private fun rootDir(context: Context): File =
        File(context.filesDir, "generated_apps").apply { mkdirs() }

    fun refresh(context: Context) {
        val dir = rootDir(context)
        val list = dir.listFiles()?.mapNotNull { appDir ->
            if (!appDir.isDirectory) return@mapNotNull null
            val html = File(appDir, "index.html")
            if (!html.exists()) return@mapNotNull null
            val metaFile = File(appDir, "meta.json")
            val title = if (metaFile.exists()) {
                runCatching { JSONObject(metaFile.readText()).optString("title", appDir.name) }
                    .getOrDefault(appDir.name)
            } else {
                appDir.name
            }
            GeneratedApp(
                id = appDir.name,
                title = title,
                htmlFile = html,
                updatedAt = html.lastModified()
            )
        }?.sortedByDescending { it.updatedAt }.orEmpty()
        _apps.value = list
    }

    fun saveApp(context: Context, appName: String, title: String, htmlCode: String): GeneratedApp {
        val slug = appName.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
            .trim('_')
            .ifBlank { "app_${System.currentTimeMillis()}" }

        val appDir = File(rootDir(context), slug).apply { mkdirs() }
        val htmlFile = File(appDir, "index.html")
        htmlFile.writeText(htmlCode)

        val metaFile = File(appDir, "meta.json")
        metaFile.writeText(
            JSONObject()
                .put("id", slug)
                .put("title", title.ifBlank { slug })
                .toString()
        )

        refresh(context)
        val created = GeneratedApp(slug, title.ifBlank { slug }, htmlFile, htmlFile.lastModified())
        _activeApp.value = created
        return created
    }

    fun openApp(context: Context, query: String): GeneratedApp? {
        refresh(context)
        val match = _apps.value.firstOrNull {
            it.id.equals(query, ignoreCase = true) ||
                it.title.contains(query, ignoreCase = true)
        }
        if (match != null) {
            _activeApp.value = match
        }
        return match
    }

    fun setActiveApp(app: GeneratedApp?) {
        _activeApp.value = app
    }

    fun deleteApp(context: Context, appId: String): Boolean {
        val appDir = File(rootDir(context), appId)
        val deleted = if (appDir.exists()) appDir.deleteRecursively() else false
        if (_activeApp.value?.id == appId) {
            _activeApp.value = null
        }
        refresh(context)
        return deleted
    }
}
