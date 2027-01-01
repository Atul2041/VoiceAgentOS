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
    val updatedAt: Long,
    val projectType: String = "web" // "web", "python", "kotlin", "kotlin_android", "java"
)

object AppStudioManager {

    private val _apps = MutableStateFlow<List<GeneratedApp>>(emptyList())
    val apps: StateFlow<List<GeneratedApp>> = _apps.asStateFlow()

    private val _activeApp = MutableStateFlow<GeneratedApp?>(null)
    val activeApp: StateFlow<GeneratedApp?> = _activeApp.asStateFlow()

    private fun rootDir(context: Context): File =
        File(context.filesDir, "generated_apps").apply { mkdirs() }

    fun sanitizeSlug(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "app_${System.currentTimeMillis()}" }

    fun projectDir(context: Context, slug: String): File =
        File(rootDir(context), sanitizeSlug(slug)).apply { mkdirs() }

    fun refresh(context: Context) {
        val dir = rootDir(context)
        val list = dir.listFiles()?.mapNotNull { appDir ->
            if (!appDir.isDirectory) return@mapNotNull null
            val projectFiles = appDir.walkTopDown().filter { it.isFile && it.name != "meta.json" }.toList()
            if (projectFiles.isEmpty()) return@mapNotNull null

            val metaFile = File(appDir, "meta.json")
            val meta = if (metaFile.exists()) {
                runCatching { JSONObject(metaFile.readText()) }.getOrDefault(JSONObject())
            } else JSONObject()

            val title = meta.optString("title", appDir.name).ifBlank { appDir.name }
            val detectedType = meta.optString("projectType", "").ifBlank {
                when {
                    projectFiles.any { it.name == "index.html" } -> "web"
                    projectFiles.any { it.name.endsWith(".py") } -> "python"
                    projectFiles.any { it.name == "AndroidManifest.xml" } -> "kotlin_android"
                    projectFiles.any { it.name.endsWith(".kt") } -> "kotlin"
                    projectFiles.any { it.name.endsWith(".java") } -> "java"
                    else -> "web"
                }
            }
            val entryFile = File(appDir, "index.html").takeIf { it.exists() }
                ?: projectFiles.firstOrNull {
                    it.name == "main.py" || it.name == "MainActivity.kt" || it.name == "Main.java" || it.name == "Main.kt"
                }
                ?: projectFiles.first()

            GeneratedApp(
                id = appDir.name,
                title = title,
                htmlFile = entryFile,
                updatedAt = projectFiles.maxOfOrNull { it.lastModified() } ?: appDir.lastModified(),
                projectType = detectedType
            )
        }?.sortedByDescending { it.updatedAt }.orEmpty()
        _apps.value = list
    }

    fun listProjectFiles(context: Context, slug: String): List<String> {
        val dir = projectDir(context, slug)
        return dir.walkTopDown()
            .filter { it.isFile && it.name != "meta.json" }
            .map { it.relativeTo(dir).path.replace('\\', '/') }
            .sorted()
            .toList()
    }

    fun readProjectFile(context: Context, slug: String, relativePath: String): String? {
        val safeFile = resolveSafeFile(projectDir(context, slug), relativePath) ?: return null
        return if (safeFile.exists() && safeFile.isFile) safeFile.readText() else null
    }

    fun writeProjectFile(context: Context, slug: String, relativePath: String, content: String): File? {
        val safeFile = resolveSafeFile(projectDir(context, slug), relativePath) ?: return null
        safeFile.parentFile?.mkdirs()
        safeFile.writeText(content)
        return safeFile
    }

    fun updateMetaTitle(context: Context, slug: String, title: String, projectType: String? = null) {
        val clean = sanitizeSlug(slug)
        val metaFile = File(projectDir(context, clean), "meta.json")
        val existing = if (metaFile.exists()) {
            runCatching { JSONObject(metaFile.readText()) }.getOrDefault(JSONObject())
        } else JSONObject()
        val resolvedType = projectType?.takeIf { it.isNotBlank() }
            ?: existing.optString("projectType", "web").ifBlank { "web" }
        metaFile.writeText(
            JSONObject()
                .put("id", clean)
                .put("title", title.ifBlank { clean })
                .put("projectType", resolvedType)
                .toString()
        )
    }

    private fun resolveSafeFile(baseDir: File, relativePath: String): File? {
        val clean = relativePath.trim().trimStart('/', '\\')
        if (clean.isBlank() || clean.contains("..")) return null
        val target = File(baseDir, clean).canonicalFile
        val baseCanon = baseDir.canonicalFile
        return if (target.path.startsWith(baseCanon.path)) target else null
    }

    fun buildBundledHtml(context: Context, slug: String): String {
        val dir = projectDir(context, slug)
        val indexFile = File(dir, "index.html")
        if (!indexFile.exists()) return ""
        var html = indexFile.readText()

        val cssRegex = Regex("""<link[^>]*rel=["']stylesheet["'][^>]*href=["']([^"']+)["'][^>]*/?>""", RegexOption.IGNORE_CASE)
        html = cssRegex.replace(html) { match ->
            val href = match.groupValues[1]
            if (href.startsWith("http", true) || href.startsWith("data:", true)) return@replace match.value
            val cssFile = resolveSafeFile(dir, href)
            if (cssFile != null && cssFile.exists()) "<style>\n${cssFile.readText()}\n</style>" else match.value
        }

        val jsRegex = Regex("""<script[^>]*src=["']([^"']+)["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
        html = jsRegex.replace(html) { match ->
            val src = match.groupValues[1]
            if (src.startsWith("http", true) || src.startsWith("data:", true)) return@replace match.value
            val jsFile = resolveSafeFile(dir, src)
            if (jsFile != null && jsFile.exists()) "<script>\n${jsFile.readText()}\n</script>" else match.value
        }

        if (!html.contains("window.__auraErrBound")) {
            val guard = """<script>window.__auraErrBound=1;window.onerror=function(m,s,l){var d=document.getElementById('__aura_err');if(!d){d=document.createElement('div');d.id='__aura_err';d.style.cssText='position:fixed;bottom:8px;left:8px;right:8px;background:#7f1d1d;color:#fecaca;padding:8px 12px;border-radius:8px;font-size:12px;font-family:monospace;z-index:99999';document.body&&document.body.appendChild(d);}d.textContent='Error: '+m+' (L'+l+')';console.error('AURA_RUNTIME: '+m+' at line '+l);};</script>"""
            val bodyIdx = html.indexOf("<body", ignoreCase = true)
            if (bodyIdx != -1) {
                val close = html.indexOf(">", bodyIdx)
                if (close != -1) html = html.substring(0, close + 1) + guard + html.substring(close + 1)
            }
        }
        return html
    }

    fun saveApp(context: Context, appName: String, title: String, htmlCode: String): GeneratedApp {
        val slug = sanitizeSlug(appName)
        val appDir = projectDir(context, slug)
        val htmlFile = File(appDir, "index.html")
        htmlFile.writeText(htmlCode)
        updateMetaTitle(context, slug, title.ifBlank { slug }, "web")
        refresh(context)
        val created = GeneratedApp(slug, title.ifBlank { slug }, htmlFile, htmlFile.lastModified(), "web")
        _activeApp.value = created
        return created
    }

    fun openApp(context: Context, query: String): GeneratedApp? {
        refresh(context)
        val match = _apps.value.firstOrNull {
            it.id.equals(query, ignoreCase = true) ||
                it.title.contains(query, ignoreCase = true)
        }
        if (match != null) _activeApp.value = match
        return match
    }

    fun setActiveApp(app: GeneratedApp?) {
        _activeApp.value = app
    }

    fun deleteApp(context: Context, appId: String): Boolean {
        val appDir = File(rootDir(context), appId)
        val deleted = if (appDir.exists()) appDir.deleteRecursively() else false
        if (_activeApp.value?.id == appId) _activeApp.value = null
        refresh(context)
        return deleted
    }
}
