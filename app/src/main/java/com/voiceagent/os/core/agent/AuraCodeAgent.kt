package com.voiceagent.os.core.agent

import android.content.Context
import com.voiceagent.os.core.studio.AppStudioManager
import com.voiceagent.os.core.studio.GeneratedApp
import com.voiceagent.os.core.voice.LlmProviderMode
import com.voiceagent.os.core.voice.VoiceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CodeAgentEvent(
    val id: Long,
    val tag: String, // "TASK", "PLAN", "READ", "WRITE", "EDIT", "CHECK", "DONE", "ERROR", "ENGINE"
    val message: String
)

/**
 * Claude Code-style autonomous coding agent that runs natively inside AURA AI Android.
 * Uses free/cheap providers (OpenRouter Free, DeepSeek V3, Gemini 2.5, Groq, Ollama Local)
 * with NO Anthropic login, NO Node.js, and NO PC required.
 */
object AuraCodeAgent {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(110, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val _events = MutableStateFlow<List<CodeAgentEvent>>(emptyList())
    val events: StateFlow<List<CodeAgentEvent>> = _events.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _lastError = MutableStateFlow("")
    val lastError: StateFlow<String> = _lastError.asStateFlow()

    fun clearLogs() {
        _events.value = emptyList()
    }

    fun reportRuntimeError(error: String) {
        _lastError.value = error.take(300)
    }

    fun clearRuntimeError() {
        _lastError.value = ""
    }

    private fun emit(tag: String, msg: String, onProgress: (String) -> Unit) {
        val evt = CodeAgentEvent(System.nanoTime(), tag, msg)
        _events.value = (_events.value + evt).takeLast(80)
        onProgress("[$tag] $msg")
    }

    private fun codeToolsJson(): JSONArray = JSONArray().apply {
        put(toolDef("list_files", "List all files inside the active project workspace.", JSONObject()))
        put(
            toolDef(
                "read_file",
                "Read the exact contents of a file in the project workspace before editing.",
                JSONObject().put("path", prop("string", "Relative file path, e.g. index.html, style.css, app.js")),
                listOf("path")
            )
        )
        put(
            toolDef(
                "write_file",
                "Create or completely overwrite a file inside the project workspace.",
                JSONObject()
                    .put("path", prop("string", "Relative path like index.html, style.css, app.js"))
                    .put("content", prop("string", "Complete file content (offline-only, no external CDNs)")),
                listOf("path", "content")
            )
        )
        put(
            toolDef(
                "edit_file",
                "Apply a targeted exact search-and-replace edit to an existing file (like Claude Code Edit).",
                JSONObject()
                    .put("path", prop("string", "Relative path"))
                    .put("old_text", prop("string", "Exact substring currently in the file"))
                    .put("new_text", prop("string", "Replacement text")),
                listOf("path", "old_text", "new_text")
            )
        )
        put(
            toolDef(
                "check_project",
                "Validate HTML tags, JS brace/paren balance, and local asset links. Call before finishing!",
                JSONObject()
            )
        )
        put(
            toolDef(
                "finish_project",
                "Finalize, save metadata title, bundle, and open the live app preview. Call ONLY after check_project passes.",
                JSONObject()
                    .put("title", prop("string", "Human-readable app title"))
                    .put("summary", prop("string", "Brief Hindi/English summary of what you built or changed"))
                    .put("lesson", prop("string", "Optional concise technical lesson learned to remember for future runs")),
                listOf("title", "summary")
            )
        )
        put(
            toolDef(
                "save_lesson",
                "Save a permanent coding lesson into AURA Self-Brain so future runs avoid repeating mistakes.",
                JSONObject()
                    .put("topic", prop("string", "Short topic"))
                    .put("lesson", prop("string", "Rule or fix learned"))
                    .put("language", prop("string", "web, python, kotlin, java, or all")),
                listOf("topic", "lesson")
            )
        )
        put(
            toolDef(
                "create_skill",
                "Author or upgrade a reusable versioned coding skill in AURA Self-Brain.",
                JSONObject()
                    .put("name", prop("string", "Skill name"))
                    .put("language", prop("string", "web, python, kotlin, java, or all"))
                    .put("instructions", prop("string", "Reusable coding rules/patterns")),
                listOf("name", "language", "instructions")
            )
        )
        put(
            toolDef(
                "export_to_termux",
                "Export all project files into Downloads/AURAProjects/<slug>/ with run_in_termux.sh for running in Termux.",
                JSONObject()
            )
        )
    }

    private fun prop(type: String, desc: String): JSONObject =
        JSONObject().put("type", type).put("description", desc)

    private fun toolDef(name: String, desc: String, properties: JSONObject, required: List<String> = emptyList()): JSONObject {
        val params = JSONObject().put("type", "object").put("properties", properties)
        if (required.isNotEmpty()) params.put("required", JSONArray(required))
        return JSONObject()
            .put("type", "function")
            .put("function", JSONObject().put("name", name).put("description", desc).put("parameters", params))
    }

    /**
     * Resolves an ordered fallback list of configured cheap/free providers:
     * Honors user's explicit selection first, otherwise tries OpenRouter Free -> DeepSeek V3 -> Gemini -> Groq -> Ollama -> OpenAI.
     */
    private fun resolveProvider(settings: VoiceSettings): Pair<LlmProviderMode, String>? {
        val claudeName = when {
            settings.claudeModel.contains("haiku", true) -> "Claude Haiku 5.5 (Cache)"
            settings.claudeModel.contains("opus", true) -> "Claude Opus 5.6 (Cache)"
            else -> "Claude Sonnet 5.6 (Cache)"
        }
        val explicit = when (settings.llmMode) {
            LlmProviderMode.CLAUDE -> if (settings.claudeApiKey.isNotBlank()) LlmProviderMode.CLAUDE to claudeName else null
            LlmProviderMode.OPENROUTER -> if (settings.openRouterApiKey.isNotBlank()) LlmProviderMode.OPENROUTER to "OpenRouter (FREE)" else null
            LlmProviderMode.DEEPSEEK -> if (settings.deepSeekApiKey.isNotBlank()) LlmProviderMode.DEEPSEEK to "DeepSeek V3" else null
            LlmProviderMode.GEMINI -> if (settings.geminiApiKey.isNotBlank()) LlmProviderMode.GEMINI to "Gemini 2.5" else null
            LlmProviderMode.GROQ -> if (settings.groqApiKey.isNotBlank()) LlmProviderMode.GROQ to "Groq Llama 3.3" else null
            LlmProviderMode.CUSTOM_LOCAL -> if (settings.customLlmUrl.isNotBlank()) LlmProviderMode.CUSTOM_LOCAL to "Ollama Local (${settings.customLlmModel})" else null
            LlmProviderMode.OPENAI -> if (settings.openAiApiKey.isNotBlank()) LlmProviderMode.OPENAI to "GPT-4o Mini" else null
            LlmProviderMode.AUTO -> null
        }
        if (explicit != null) return explicit
        return when {
            settings.claudeApiKey.isNotBlank() -> LlmProviderMode.CLAUDE to claudeName
            settings.deepSeekApiKey.isNotBlank() -> LlmProviderMode.DEEPSEEK to "DeepSeek V3"
            settings.openRouterApiKey.isNotBlank() -> LlmProviderMode.OPENROUTER to "OpenRouter (FREE)"
            settings.geminiApiKey.isNotBlank() -> LlmProviderMode.GEMINI to "Gemini 2.5"
            settings.groqApiKey.isNotBlank() -> LlmProviderMode.GROQ to "Groq Llama 3.3"
            settings.customLlmUrl.isNotBlank() -> LlmProviderMode.CUSTOM_LOCAL to "Ollama Local (${settings.customLlmModel})"
            settings.openAiApiKey.isNotBlank() -> LlmProviderMode.OPENAI to "GPT-4o Mini"
            else -> null
        }
    }

    private fun anthropicCodeToolsJson(): JSONArray = JSONArray().apply {
        val openAiArr = codeToolsJson()
        for (i in 0 until openAiArr.length()) {
            val fn = openAiArr.getJSONObject(i).getJSONObject("function")
            val obj = JSONObject()
                .put("name", fn.getString("name"))
                .put("description", fn.getString("description"))
                .put("input_schema", fn.getJSONObject("parameters"))
            if (i == openAiArr.length() - 1) {
                obj.put("cache_control", JSONObject().put("type", "ephemeral"))
            }
            put(obj)
        }
    }

    suspend fun runTask(
        context: Context,
        prompt: String,
        appSlug: String,
        appTitle: String,
        settings: VoiceSettings,
        projectType: String = "web",
        onProgress: (String) -> Unit = {},
        onAppReady: (GeneratedApp) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        if (_isRunning.value) {
            return@withContext Result.failure(IllegalStateException("AURA Code पहले से एक टास्क चला रहा है।"))
        }
        _isRunning.value = true
        try {
            val cleanType = projectType.trim().lowercase().ifBlank { "web" }
            val slug = AppStudioManager.sanitizeSlug(appSlug)
            val resolved = resolveProvider(settings)
                ?: return@withContext Result.failure(
                    IllegalStateException("Settings में Claude API Key, OpenRouter (FREE), DeepSeek V3, Gemini, Groq, या Ollama URL जोड़ें।")
                )
            val (provider, engineLabel) = resolved
            emit("ENGINE", "Engine: $engineLabel • Stack: ${cleanType.uppercase()} • Project: $slug", onProgress)
            emit("TASK", prompt, onProgress)

            val existingFiles = AppStudioManager.listProjectFiles(context, slug)
            val learningBlock = AuraSelfBrain.buildLearningContext(context, prompt, cleanType)
            val stackGuide = when (cleanType) {
                "python" -> "Build a complete Python 3 project with `main.py`, optional `requirements.txt`, and `README.md` with Termux command (`python3 main.py`). Prefer stdlib when possible."
                "java" -> "Build a complete Java 17 project with `Main.java` (and any helper `.java` files) plus `README.md` with Termux command (`javac *.java && java Main`)."
                "kotlin" -> "Build a complete Kotlin project with `Main.kt` (and helper `.kt` files) plus `README.md` with Termux command (`kotlinc Main.kt -include-runtime -d app.jar && java -jar app.jar`)."
                "kotlin_android" -> "Build a complete Android Kotlin Jetpack Compose Gradle project: `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/example/app/MainActivity.kt`, `app/src/main/res/values/strings.xml`, and `README.md`."
                else -> "Build a sleek dark mobile-first offline HTML5+CSS3+JS app (`index.html`, optional `style.css` + `app.js`). NO external CDNs, NO Google Fonts links, NO remote images."
            }

            val systemPrompt = """
                You are AURA Code, an autonomous Maya/Claude Code-style software engineer running inside Android.
                You build and iteratively edit complete projects in workspace `$slug` (Stack: ${cleanType.uppercase()}).
                
                STACK RULES:
                - $stackGuide
                
                WORKFLOW:
                1. If modifying an existing project, call `list_files` and `read_file` first.
                2. For small changes, ALWAYS prefer `edit_file` over rewriting full files (saves tokens & cost).
                3. ALWAYS call `check_project` after writing/editing; fix any reported syntax or missing-file issue immediately.
                4. When `check_project` passes, call `finish_project` with a concise title, Hindi summary, and a technical `lesson` learned so AURA's Self-Brain improves for next time!
                5. You can also call `create_skill` when you invent a great reusable architecture pattern.
                $learningBlock
            """.trimIndent()

            // Dedicated Anthropic Claude Messages API loop with ephemeral Prompt Caching (~90% input savings!)
            if (provider == LlmProviderMode.CLAUDE) {
                return@withContext runAnthropicLoop(
                    context = context,
                    slug = slug,
                    appTitle = appTitle,
                    projectType = cleanType,
                    prompt = prompt,
                    existingFiles = existingFiles,
                    systemPrompt = systemPrompt,
                    settings = settings,
                    onProgress = onProgress,
                    onAppReady = onAppReady
                )
            }

            // Fallback straight to SubAgent pipeline for Gemini (web apps)
            if (provider == LlmProviderMode.GEMINI && cleanType == "web") {
                emit("PLAN", "Gemini pipeline से प्रोजेक्ट बना रहा हूँ...", onProgress)
                val res = SubAgentCodingOrchestrator.buildAppWithSubAgents(
                    context = context,
                    userIdea = prompt,
                    appSlug = slug,
                    appTitle = appTitle,
                    settings = settings,
                    onProgress = { emit("PLAN", it, onProgress) }
                )
                return@withContext res.onSuccess {
                    AuraSelfBrain.recordBuildSuccess(context, isFix = prompt.contains("fix", true))
                    val app = AppStudioManager.openApp(context, slug)
                    if (app != null) onAppReady(app)
                    emit("DONE", it, onProgress)
                }
            }

            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(
                    JSONObject().put("role", "user").put(
                        "content",
                        buildString {
                            append("Project slug: $slug\nRequested Title: $appTitle\n")
                            append("Existing files: ${if (existingFiles.isEmpty()) "(empty — new project)" else existingFiles.joinToString(", ")}\n")
                            if (_lastError.value.isNotBlank()) {
                                append("Last runtime WebView error: ${_lastError.value}\n")
                            }
                            append("\nUser Request: $prompt")
                        }
                    )
                )
            }

            val tools = codeToolsJson()
            var finishedSummary: String? = null
            var lastTitle = appTitle

            val maxTurns = 10
            for (turn in 1..maxTurns) {
                val respMsg = callOpenAiToolLoop(provider, settings, messages, tools).getOrElse { err ->
                    emit("ERROR", err.localizedMessage ?: "LLM error", onProgress)
                    return@withContext Result.failure(err)
                }
                messages.put(respMsg)

                val toolCalls = respMsg.optJSONArray("tool_calls")
                val textContent = if (respMsg.isNull("content")) "" else respMsg.optString("content", "").trim()
                if (toolCalls == null || toolCalls.length() == 0) {
                    if (textContent.isNotBlank()) emit("PLAN", textContent.take(180), onProgress)
                    // If model finished writing index.html already, accept gracefully
                    if (AppStudioManager.readProjectFile(context, slug, "index.html") != null) {
                        finishedSummary = textContent.ifBlank { "'$lastTitle' तैयार हो गया है!" }
                        break
                    }
                    messages.put(
                        JSONObject().put("role", "user")
                            .put("content", "Please proceed using write_file/edit_file, then check_project, then finish_project.")
                    )
                    continue
                }

                for (i in 0 until toolCalls.length()) {
                    val tc = toolCalls.getJSONObject(i)
                    val tcId = tc.optString("id", "call_${turn}_$i")
                    val fn = tc.getJSONObject("function")
                    val fnName = fn.getString("name")
                    val args = runCatching { JSONObject(fn.optString("arguments", "{}")) }.getOrDefault(JSONObject())

                    val toolResult = executeCodeTool(context, slug, fnName, args, onProgress) { t, s ->
                        lastTitle = t.ifBlank { lastTitle }
                        finishedSummary = s
                    }
                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", tcId)
                            .put("content", toolResult)
                    )
                }
                if (finishedSummary != null) break
            }

            // Ensure at least one source file exists (index.html for web, any source file for Python/Java/Kotlin)
            val allFiles = AppStudioManager.listProjectFiles(context, slug)
            val validReady = if (cleanType == "web") {
                !AppStudioManager.readProjectFile(context, slug, "index.html").isNullOrBlank()
            } else {
                allFiles.isNotEmpty()
            }
            if (!validReady) {
                val msg = "AURA Code प्रोजेक्ट फ़ाइलें नहीं बना पाया। कृपया दोबारा प्रयास करें।"
                emit("ERROR", msg, onProgress)
                return@withContext Result.failure(IllegalStateException(msg))
            }
            AppStudioManager.updateMetaTitle(context, slug, lastTitle.ifBlank { appTitle }, cleanType)
            AppStudioManager.refresh(context)
            AuraSelfBrain.recordBuildSuccess(context, isFix = prompt.contains("fix", true))
            clearRuntimeError()
            val savedApp = AppStudioManager.openApp(context, slug)
            if (savedApp != null) onAppReady(savedApp)

            val finalMsg = finishedSummary ?: "'$lastTitle' (${cleanType.uppercase()}) तैयार और सेव हो गया है!"
            emit("DONE", finalMsg, onProgress)
            ActivityLogStore.record(context, ActivityCategory.CODE, "AURA Code: $lastTitle", finalMsg)
            Result.success(finalMsg)
        } finally {
            _isRunning.value = false
        }
    }

    private fun executeCodeTool(
        context: Context,
        slug: String,
        name: String,
        args: JSONObject,
        onProgress: (String) -> Unit,
        onFinish: (String, String) -> Unit
    ): String {
        return when (name) {
            "list_files" -> {
                val files = AppStudioManager.listProjectFiles(context, slug)
                emit("READ", "list_files → ${if (files.isEmpty()) "(empty)" else files.joinToString(", ")}", onProgress)
                if (files.isEmpty()) "Workspace is empty." else files.joinToString("\n")
            }
            "read_file" -> {
                val path = args.optString("path").trim()
                val content = AppStudioManager.readProjectFile(context, slug, path)
                emit("READ", "$path (${content?.length ?: 0} chars)", onProgress)
                content ?: "ERROR: File '$path' not found."
            }
            "write_file" -> {
                val path = args.optString("path").trim().ifBlank { "index.html" }
                val content = args.optString("content")
                val file = AppStudioManager.writeProjectFile(context, slug, path, content)
                if (file != null) {
                    emit("WRITE", "$path (${content.lines().size} lines)", onProgress)
                    "OK: Wrote '$path' (${content.length} chars)."
                } else {
                    "ERROR: Invalid path '$path'."
                }
            }
            "edit_file" -> {
                val path = args.optString("path").trim()
                val oldText = args.optString("old_text")
                val newText = args.optString("new_text")
                val existing = AppStudioManager.readProjectFile(context, slug, path)
                    ?: return "ERROR: File '$path' does not exist."
                if (oldText.isBlank() || !existing.contains(oldText)) {
                    emit("EDIT", "Miss in $path", onProgress)
                    return "ERROR: old_text not found exactly in '$path'. Call read_file first."
                }
                val updated = existing.replaceFirst(oldText, newText)
                AppStudioManager.writeProjectFile(context, slug, path, updated)
                emit("EDIT", "$path (patched)", onProgress)
                "OK: Patched '$path' successfully."
            }
            "check_project" -> {
                val report = validateProject(context, slug)
                emit("CHECK", report.lines().firstOrNull() ?: report, onProgress)
                report
            }
            "save_lesson" -> {
                val topic = args.optString("topic", "Coding").trim()
                val lesson = args.optString("lesson").trim()
                val lang = args.optString("language", "all").trim()
                if (lesson.isBlank()) return "ERROR: empty lesson"
                AuraSelfBrain.addLesson(context, topic, lesson, lang)
                emit("BRAIN", "Learned: $topic ($lang)", onProgress)
                "OK: Saved lesson to AURA Self-Brain (Lv.${AuraSelfBrain.stats.value.level})."
            }
            "create_skill" -> {
                val skillName = args.optString("name").trim()
                val lang = args.optString("language", "all").trim()
                val inst = args.optString("instructions").trim()
                if (skillName.isBlank() || inst.isBlank()) return "ERROR: name/instructions required"
                val sk = AuraSelfBrain.saveOrUpgradeSkill(context, skillName, lang, inst)
                emit("BRAIN", "Skill authored: ${sk.name} v${sk.version}", onProgress)
                "OK: Saved skill '${sk.name}' v${sk.version}."
            }
            "export_to_termux" -> {
                val files = AppStudioManager.listProjectFiles(context, slug)
                val guessedType = when {
                    files.any { it.endsWith(".py") } -> "python"
                    files.any { it.endsWith("AndroidManifest.xml") } -> "kotlin_android"
                    files.any { it.endsWith(".kt") } -> "kotlin"
                    files.any { it.endsWith(".java") } -> "java"
                    else -> "web"
                }
                val res = com.voiceagent.os.core.termux.TermuxBridge.exportProjectToDownloads(context, slug, guessedType)
                val msg = res.getOrElse { "ERROR: ${it.localizedMessage}" }
                emit("TERMUX", msg.take(120), onProgress)
                msg
            }
            "finish_project" -> {
                val title = args.optString("title").trim().ifBlank { slug }
                val summary = args.optString("summary").trim().ifBlank { "'$title' तैयार है!" }
                val lesson = args.optString("lesson").trim()
                if (lesson.isNotBlank()) {
                    val files = AppStudioManager.listProjectFiles(context, slug)
                    val lang = when {
                        files.any { it.endsWith(".py") } -> "python"
                        files.any { it.endsWith(".kt") } -> "kotlin"
                        files.any { it.endsWith(".java") } -> "java"
                        else -> "web"
                    }
                    AuraSelfBrain.addLesson(context, title, lesson, lang)
                    emit("BRAIN", "Auto-learned lesson for '$title'", onProgress)
                }
                onFinish(title, summary)
                "OK: Project marked finished."
            }
            else -> "ERROR: Unknown tool '$name'."
        }
    }

    private fun validateProject(context: Context, slug: String): String {
        val issues = mutableListOf<String>()
        val files = AppStudioManager.listProjectFiles(context, slug)
        if (files.isEmpty()) return "FAIL: Workspace is empty."

        // HTML / Web validation
        val html = AppStudioManager.readProjectFile(context, slug, "index.html")
        if (html != null) {
            val lower = html.lowercase()
            if (!lower.contains("<html") || !lower.contains("</html>")) issues.add("index.html missing <html>/</html> tags")
            if (!lower.contains("<body") || !lower.contains("</body>")) issues.add("index.html missing <body>/</body> tags")
            if (lower.contains("<script") && !lower.contains("</script>")) issues.add("index.html unclosed <script> tag")
            if (lower.contains("<style") && !lower.contains("</style>")) issues.add("index.html unclosed <style> tag")
            val refRegex = Regex("""(?:src|href)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            refRegex.findAll(html).forEach { m ->
                val ref = m.groupValues[1]
                if (!ref.startsWith("http", true) && !ref.startsWith("data:", true) && !ref.startsWith("#")) {
                    if (!files.contains(ref.trimStart('/', '.'))) issues.add("Referenced local file '$ref' not found")
                }
            }
            val inlineScriptRegex = Regex("""<script(?![^>]*src=)[^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            inlineScriptRegex.findAll(html).forEachIndexed { idx, m ->
                val js = m.groupValues[1]
                if (js.count { it == '{' } != js.count { it == '}' }) issues.add("Inline script #$idx has unbalanced braces")
            }
        }

        // JS / Kotlin / Java brace & paren checks
        files.filter { it.endsWith(".js", true) || it.endsWith(".kt", true) || it.endsWith(".java", true) }.forEach { path ->
            val src = AppStudioManager.readProjectFile(context, slug, path).orEmpty()
            val ob = src.count { it == '{' }; val cb = src.count { it == '}' }
            if (ob != cb) issues.add("$path unbalanced braces ({:$ob vs }:$cb)")
            val op = src.count { it == '(' }; val cp = src.count { it == ')' }
            if (op != cp) issues.add("$path unbalanced parens (:$op vs ):$cp)")
        }

        // Python bracket & triple-quote checks
        files.filter { it.endsWith(".py", true) }.forEach { path ->
            val py = AppStudioManager.readProjectFile(context, slug, path).orEmpty()
            if (py.count { it == '(' } != py.count { it == ')' }) issues.add("$path unbalanced parentheses")
            if (py.count { it == '[' } != py.count { it == ']' }) issues.add("$path unbalanced brackets")
            if (py.count { it == '{' } != py.count { it == '}' }) issues.add("$path unbalanced braces")
            val tripleDouble = py.windowed(3).count { it == "\"\"\"" }
            if (tripleDouble % 2 != 0) issues.add("$path unclosed triple-double-quote string")
        }

        return if (issues.isEmpty()) {
            "PASS: 0 issues across ${files.size} file(s)."
        } else {
            "FAIL (${issues.size} issues):\n- ${issues.joinToString("\n- ")}"
        }
    }

    private fun callOpenAiToolLoop(
        provider: LlmProviderMode,
        settings: VoiceSettings,
        messages: JSONArray,
        tools: JSONArray
    ): Result<JSONObject> = runCatching {
        val (url, apiKey, model) = when (provider) {
            LlmProviderMode.DEEPSEEK -> Triple(
                "https://api.deepseek.com/chat/completions",
                settings.deepSeekApiKey.trim(),
                "deepseek-chat"
            )
            LlmProviderMode.OPENROUTER -> Triple(
                "https://openrouter.ai/api/v1/chat/completions",
                settings.openRouterApiKey.trim(),
                "openrouter/free"
            )
            LlmProviderMode.CUSTOM_LOCAL -> Triple(
                settings.customLlmUrl.trim().let { raw ->
                    if (raw.endsWith("/chat/completions")) raw else "${raw.trimEnd('/')}/chat/completions"
                },
                "",
                settings.customLlmModel.trim().ifBlank { "qwen2.5:7b" }
            )
            LlmProviderMode.GROQ -> Triple(
                "https://api.groq.com/openai/v1/chat/completions",
                settings.groqApiKey.trim(),
                "llama-3.3-70b-versatile"
            )
            else -> Triple(
                "https://api.openai.com/v1/chat/completions",
                settings.openAiApiKey.trim(),
                "gpt-4o-mini"
            )
        }

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("tools", tools)
            .put("tool_choice", "auto")
            .put("temperature", 0.2)
            .put("max_tokens", 8192)

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("API (${resp.code}): ${raw.take(180)}")
            }
            JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
        }
    }

    /**
     * Dedicated Anthropic Claude Messages API agentic tool loop with:
     * - Ephemeral Prompt Caching on tool schemas + static system prompt (0.1x read price = ~90% input savings!)
     * - Incremental conversation cache breakpoint on latest tool_result turn
     * - Generous 16,384 output token ceiling so multi-file apps never truncate
     * - Live [CACHE] savings telemetry in AURA Code Terminal
     */
    private fun runAnthropicLoop(
        context: Context,
        slug: String,
        appTitle: String,
        projectType: String = "web",
        prompt: String,
        existingFiles: List<String>,
        systemPrompt: String,
        settings: VoiceSettings,
        onProgress: (String) -> Unit,
        onAppReady: (GeneratedApp) -> Unit
    ): Result<String> {
        val model = settings.claudeModel.trim().ifBlank { "claude-haiku-5-5" }
        val apiKey = settings.claudeApiKey.trim()
        val cachedTools = anthropicCodeToolsJson()
        val cachedSystem = JSONArray().put(
            JSONObject()
                .put("type", "text")
                .put("text", systemPrompt)
                .put("cache_control", JSONObject().put("type", "ephemeral"))
        )

        val messages = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "content",
                        buildString {
                            append("Project slug: $slug\nRequested Title: $appTitle\n")
                            append("Existing files: ${if (existingFiles.isEmpty()) "(empty — new project)" else existingFiles.joinToString(", ")}\n")
                            if (_lastError.value.isNotBlank()) {
                                append("Last runtime WebView error: ${_lastError.value}\n")
                            }
                            append("\nUser Request: $prompt")
                        }
                    )
            )
        }

        var finishedSummary: String? = null
        var lastTitle = appTitle
        var totalCacheRead = 0
        var totalOutput = 0

        for (turn in 1..12) {
            val payload = JSONObject()
                .put("model", model)
                .put("max_tokens", 16384)
                .put("system", cachedSystem)
                .put("tools", cachedTools)
                .put("messages", messages)

            val req = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val respJson = runCatching {
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Claude API (${resp.code}): ${raw.take(200)}")
                    }
                    JSONObject(raw)
                }
            }.getOrElse { err ->
                emit("ERROR", err.localizedMessage ?: "Claude API error", onProgress)
                return Result.failure(err)
            }

            // Log live prompt cache & token usage savings
            respJson.optJSONObject("usage")?.let { u ->
                val inTok = u.optInt("input_tokens", 0)
                val cacheCreate = u.optInt("cache_creation_input_tokens", 0)
                val cacheRead = u.optInt("cache_read_input_tokens", 0)
                val outTok = u.optInt("output_tokens", 0)
                totalCacheRead += cacheRead
                totalOutput += outTok
                val cacheInfo = if (cacheRead > 0) "cached=$cacheRead (90% saved!)" else "write=$cacheCreate"
                emit("CACHE", "in=$inTok | $cacheInfo | out=$outTok", onProgress)
            }

            val contentArr = respJson.getJSONArray("content")
            messages.put(JSONObject().put("role", "assistant").put("content", contentArr))

            val toolResults = JSONArray()
            var hasToolUse = false
            val textBuf = StringBuilder()

            for (i in 0 until contentArr.length()) {
                val block = contentArr.getJSONObject(i)
                when (block.optString("type")) {
                    "text" -> textBuf.append(block.optString("text"))
                    "tool_use" -> {
                        hasToolUse = true
                        val toolId = block.getString("id")
                        val fnName = block.getString("name")
                        val args = block.optJSONObject("input") ?: JSONObject()
                        val resStr = executeCodeTool(context, slug, fnName, args, onProgress) { t, s ->
                            lastTitle = t.ifBlank { lastTitle }
                            finishedSummary = s
                        }
                        toolResults.put(
                            JSONObject()
                                .put("type", "tool_result")
                                .put("tool_use_id", toolId)
                                .put("content", resStr)
                        )
                    }
                }
            }

            if (!hasToolUse) {
                val txt = textBuf.toString().trim()
                if (txt.isNotBlank()) emit("PLAN", txt.take(180), onProgress)
                if (AppStudioManager.listProjectFiles(context, slug).isNotEmpty()) {
                    finishedSummary = txt.ifBlank { "'$lastTitle' तैयार हो गया है!" }
                    break
                }
                messages.put(
                    JSONObject().put("role", "user")
                        .put("content", "Please create project files with write_file/edit_file, call check_project, then call finish_project.")
                )
            } else {
                // Add incremental cache breakpoint on the latest tool result block so next turn reuses prior context at 0.1x cost!
                if (toolResults.length() > 0) {
                    val lastBlock = toolResults.getJSONObject(toolResults.length() - 1)
                    lastBlock.put("cache_control", JSONObject().put("type", "ephemeral"))
                }
                messages.put(JSONObject().put("role", "user").put("content", toolResults))
            }

            if (finishedSummary != null) break
        }

        val allFiles = AppStudioManager.listProjectFiles(context, slug)
        val validReady = if (projectType == "web") {
            !AppStudioManager.readProjectFile(context, slug, "index.html").isNullOrBlank()
        } else {
            allFiles.isNotEmpty()
        }
        if (!validReady) {
            val msg = "Claude प्रोजेक्ट फ़ाइलें नहीं बना पाया। कृपया दोबारा प्रयास करें।"
            emit("ERROR", msg, onProgress)
            return Result.failure(IllegalStateException(msg))
        }
        AppStudioManager.updateMetaTitle(context, slug, lastTitle.ifBlank { appTitle }, projectType)
        AppStudioManager.refresh(context)
        AuraSelfBrain.recordBuildSuccess(context, isFix = prompt.contains("fix", true))
        clearRuntimeError()
        val savedApp = AppStudioManager.openApp(context, slug)
        if (savedApp != null) onAppReady(savedApp)

        val finalMsg = (finishedSummary ?: "'$lastTitle' (${projectType.uppercase()}) Claude से तैयार हो गया!") +
            "\n(Total cached reads: $totalCacheRead tok • output: $totalOutput tok)"
        emit("DONE", finalMsg, onProgress)
        ActivityLogStore.record(context, ActivityCategory.CODE, "Claude Code: $lastTitle", finalMsg)
        return Result.success(finalMsg)
    }
}
