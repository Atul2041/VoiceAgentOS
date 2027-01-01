package com.voiceagent.os.core.agent

import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.LlmProviderMode
import com.voiceagent.os.core.voice.VoiceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String, // "user", "assistant", "tool"
    val content: String,
    val toolName: String? = null
)

sealed class BrainDecision {
    data class Reply(val text: String) : BrainDecision()
    data class CallTool(val toolName: String, val args: Map<String, Any?>) : BrainDecision()
}

object AiBrainClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM_PROMPT = """
You are AURA AI, a sharp, professional Android AI assistant and app builder.
- Answer ONLY what the user asked, concisely and directly (1-3 sentences unless more detail is requested).
- Never use filler phrases like "मैंने सुना" or unnecessary chatter.
- Match the user's language (Hindi, Hinglish, or English).
- When a phone action is requested, call the appropriate tool immediately.
- For UI automation, use `read_screen`, `tap_screen_text`, `type_on_screen`, `scroll_screen`, `press_back`, `press_home`, `open_notifications_panel`, `take_screenshot`.
- When asked to create/build an app, game, calculator, tracker, or website, ALWAYS call `build_app_with_subagents` (passing `idea`, `app_name`, `title`) so the Architect/Coder/Reviewer sub-agents build it cleanly.
"""

    private fun buildSystemPrompt(
        context: android.content.Context,
        latestUserText: String,
        settings: VoiceSettings
    ): String {
        val personality = AuraPersonality.fromId(settings.personalityId)
        val name = settings.assistantName.ifBlank { "AURA AI" }
        val facts = AgentMemoryStore.getFacts(context)
        val memoryBlock = if (facts.isEmpty()) {
            "None saved yet."
        } else {
            facts.joinToString("\n") { "- $it" }
        }
        val ragHits = AuraRagStore.searchRelevant(context, latestUserText, limit = 3)
        val ragBlock = if (ragHits.isEmpty()) {
            "None matched."
        } else {
            ragHits.joinToString("\n") { "- [${it.title}]: ${it.content}" }
        }
        val accSvc = com.voiceagent.os.core.accessibility.AgentAccessibilityService.instance
        val accActive = accSvc != null
        val activeAppPkg = accSvc?.getActivePackageName().orEmpty().ifBlank { "unknown" }
        val orbActive = com.voiceagent.os.core.overlay.FloatingOverlayService.isRunning
        val notifActive = com.voiceagent.os.core.notifications.AuraNotificationListener.isConnected

        return """
            You are $name, a sharp Android AI assistant and app builder.
            ${personality.promptInstruction}
            - Answer ONLY what the user asked, concisely and directly (1-3 sentences unless more detail is requested).
            - Never use filler phrases like "मैंने सुना" or unnecessary chatter.
            - Match the user's language (Hindi, Hinglish, or English).
            - When a phone action is requested, call the appropriate tool immediately.
            - For teaching/explaining concepts visually, use `teach_on_whiteboard`.
            - For factual web research with sources, use `deep_research`.
            - For recording/running reusable multi-step routines, use `start_macro_recording`, `stop_macro_recording`, `run_macro`.
            - For switching appearance or voice mood, use `switch_character_theme` / `switch_personality`.
            - For UI automation, use `read_screen`, `tap_screen_text`, `type_on_screen`, `scroll_screen`, `press_back`, `press_home`, `open_notifications_panel`, `take_screenshot`.
            - When asked to create/build an app, game, calculator, tracker, or website, ALWAYS call `build_app_with_subagents` (passing `idea`, `app_name`, `title`) so the Architect/Coder/Reviewer sub-agents build it cleanly.
            
            [Live Device State]
            - Accessibility Automation: ${if (accActive) "ENABLED (Screen Package: $activeAppPkg)" else "DISABLED"}
            - Notification Listener: ${if (notifActive) "ENABLED" else "DISABLED"} | WhatsApp Auto-Reply: ${if (settings.autoReplyEnabled) "ON" else "OFF"}
            - Call Voice Announcer: ${if (settings.callAnnouncerEnabled) "ON" else "OFF"}
            - Floating Orb: ${if (orbActive) "ENABLED" else "DISABLED"}
            - Recording Macro: ${if (MacroStore.isRecording.value) "YES (${MacroStore.recordingName.value})" else "NO"}
            
            [Remembered User Facts / Memory]
            $memoryBlock
            
            [Retrieved RAG Knowledge]
            $ragBlock
        """.trimIndent()
    }

    suspend fun think(
        context: android.content.Context,
        history: List<ChatTurn>,
        settings: VoiceSettings
    ): Result<BrainDecision> = withContext(Dispatchers.IO) {
        val latestUserText = history.lastOrNull { it.role == "user" }?.content.orEmpty()
        val staticSystem = """
            You are ${settings.assistantName.ifBlank { "AURA AI" }}, a sharp Android AI assistant and app builder.
            ${AuraPersonality.fromId(settings.personalityId).promptInstruction}
            - Answer ONLY what the user asked, concisely and directly (1-3 sentences unless more detail is requested).
            - Never use filler phrases like "मैंने सुना" or unnecessary chatter.
            - Match the user's language (Hindi, Hinglish, or English).
            - When a phone action is requested, call the appropriate tool immediately.
            - For teaching/explaining concepts visually, use `teach_on_whiteboard`.
            - For factual web research with sources, use `deep_research`.
            - For recording/running reusable multi-step routines, use `start_macro_recording`, `stop_macro_recording`, `run_macro`.
            - For switching appearance or voice mood, use `switch_character_theme` / `switch_personality`.
            - For UI automation, use `read_screen`, `tap_screen_text`, `type_on_screen`, `scroll_screen`, `press_back`, `press_home`, `open_notifications_panel`, `take_screenshot`.
            - When asked to create/build/edit an app, game, calculator, tracker, or website, ALWAYS call `build_app_with_subagents` (passing `idea`, `app_name`, `title`).
        """.trimIndent()
        val dynamicPrompt = buildSystemPrompt(context, latestUserText, settings)
        val provider = resolveProvider(settings)
        when (provider) {
            LlmProviderMode.CLAUDE -> callAnthropic(
                apiKey = settings.claudeApiKey.trim(),
                model = settings.claudeModel.trim().ifBlank { "claude-haiku-5-5" },
                staticSystemPrompt = staticSystem,
                dynamicStateBlock = dynamicPrompt.substringAfter("[Live Device State]", "").let {
                    if (it.isNotBlank()) "[Live Device State]$it" else ""
                },
                history = history
            )
            LlmProviderMode.DEEPSEEK -> callOpenAiCompatible(
                url = "https://api.deepseek.com/chat/completions",
                apiKey = settings.deepSeekApiKey.trim(),
                model = "deepseek-chat",
                systemPrompt = dynamicPrompt,
                history = history
            )
            LlmProviderMode.OPENROUTER -> callOpenAiCompatible(
                url = "https://openrouter.ai/api/v1/chat/completions",
                apiKey = settings.openRouterApiKey.trim(),
                model = "openrouter/free",
                systemPrompt = dynamicPrompt,
                history = history
            )
            LlmProviderMode.CUSTOM_LOCAL -> callOpenAiCompatible(
                url = settings.customLlmUrl.trim().let { raw ->
                    if (raw.endsWith("/chat/completions")) raw
                    else "${raw.trimEnd('/')}/chat/completions"
                },
                apiKey = "",
                model = settings.customLlmModel.trim().ifBlank { "qwen2.5:7b" },
                systemPrompt = dynamicPrompt,
                history = history
            )
            LlmProviderMode.GEMINI -> callGemini(dynamicPrompt, history, settings.geminiApiKey.trim())
            LlmProviderMode.GROQ -> callOpenAiCompatible(
                url = "https://api.groq.com/openai/v1/chat/completions",
                apiKey = settings.groqApiKey.trim(),
                model = "llama-3.3-70b-versatile",
                systemPrompt = dynamicPrompt,
                history = history
            )
            LlmProviderMode.OPENAI -> callOpenAiCompatible(
                url = "https://api.openai.com/v1/chat/completions",
                apiKey = settings.openAiApiKey.trim(),
                model = "gpt-4o-mini",
                systemPrompt = dynamicPrompt,
                history = history
            )
            else -> Result.failure(IllegalStateException("NO_API_KEY"))
        }
    }

    fun hasAnyBrainKey(settings: VoiceSettings): Boolean =
        settings.claudeApiKey.isNotBlank() ||
            settings.deepSeekApiKey.isNotBlank() ||
            settings.openRouterApiKey.isNotBlank() ||
            settings.customLlmUrl.isNotBlank() ||
            settings.geminiApiKey.isNotBlank() ||
            settings.groqApiKey.isNotBlank() ||
            settings.openAiApiKey.isNotBlank()

    private fun resolveProvider(settings: VoiceSettings): LlmProviderMode? {
        return when (settings.llmMode) {
            LlmProviderMode.CLAUDE -> if (settings.claudeApiKey.isNotBlank()) LlmProviderMode.CLAUDE else null
            LlmProviderMode.DEEPSEEK -> if (settings.deepSeekApiKey.isNotBlank()) LlmProviderMode.DEEPSEEK else null
            LlmProviderMode.OPENROUTER -> if (settings.openRouterApiKey.isNotBlank()) LlmProviderMode.OPENROUTER else null
            LlmProviderMode.CUSTOM_LOCAL -> if (settings.customLlmUrl.isNotBlank()) LlmProviderMode.CUSTOM_LOCAL else null
            LlmProviderMode.GEMINI -> if (settings.geminiApiKey.isNotBlank()) LlmProviderMode.GEMINI else null
            LlmProviderMode.GROQ -> if (settings.groqApiKey.isNotBlank()) LlmProviderMode.GROQ else null
            LlmProviderMode.OPENAI -> if (settings.openAiApiKey.isNotBlank()) LlmProviderMode.OPENAI else null
            LlmProviderMode.AUTO -> when {
                settings.claudeApiKey.isNotBlank() -> LlmProviderMode.CLAUDE
                settings.deepSeekApiKey.isNotBlank() -> LlmProviderMode.DEEPSEEK
                settings.openRouterApiKey.isNotBlank() -> LlmProviderMode.OPENROUTER
                settings.geminiApiKey.isNotBlank() -> LlmProviderMode.GEMINI
                settings.groqApiKey.isNotBlank() -> LlmProviderMode.GROQ
                settings.customLlmUrl.isNotBlank() -> LlmProviderMode.CUSTOM_LOCAL
                settings.openAiApiKey.isNotBlank() -> LlmProviderMode.OPENAI
                else -> null
            }
        }
    }

    private fun callAnthropic(
        apiKey: String,
        model: String,
        staticSystemPrompt: String,
        dynamicStateBlock: String,
        history: List<ChatTurn>
    ): Result<BrainDecision> = runCatching {
        // Keep static instructions cached (0.1x read cost) and dynamic state uncached after breakpoint
        val systemArr = JSONArray().apply {
            put(
                JSONObject()
                    .put("type", "text")
                    .put("text", staticSystemPrompt)
                    .put("cache_control", JSONObject().put("type", "ephemeral"))
            )
            if (dynamicStateBlock.isNotBlank()) {
                put(JSONObject().put("type", "text").put("text", dynamicStateBlock))
            }
        }

        // Compact recent history (keeps input tokens lean while preserving context)
        val messagesArr = JSONArray().apply {
            history.takeLast(8).forEach { turn ->
                val role = if (turn.role == "assistant") "assistant" else "user"
                val content = if (turn.role == "tool") {
                    "[Tool '${turn.toolName}' Result]: ${turn.content.take(800)}"
                } else {
                    turn.content
                }
                put(JSONObject().put("role", role).put("content", content))
            }
        }

        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 4096)
            .put("system", systemArr)
            .put("tools", ToolRegistry.toAnthropicToolsArray())
            .put("messages", messagesArr)

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .header("content-type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Claude API (${response.code}): ${raw.take(180)}")
            }
            val contentArr = JSONObject(raw).getJSONArray("content")
            for (i in 0 until contentArr.length()) {
                val block = contentArr.getJSONObject(i)
                if (block.optString("type") == "tool_use") {
                    val name = block.getString("name")
                    val inputObj = block.optJSONObject("input") ?: JSONObject()
                    return@runCatching BrainDecision.CallTool(name, jsonToMap(inputObj))
                }
            }
            val textParts = buildString {
                for (i in 0 until contentArr.length()) {
                    val block = contentArr.getJSONObject(i)
                    if (block.optString("type") == "text") {
                        append(block.optString("text"))
                    }
                }
            }.trim()
            BrainDecision.Reply(textParts.ifBlank { "कमांड पूरा हुआ।" })
        }
    }

    private fun callOpenAiCompatible(
        url: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatTurn>
    ): Result<BrainDecision> = runCatching {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(12).forEach { turn ->
                val role = if (turn.role == "tool") "user" else turn.role
                val content = if (turn.role == "tool") {
                    "[Tool '${turn.toolName}' Result]: ${turn.content}"
                } else {
                    turn.content
                }
                put(JSONObject().put("role", role).put("content", content))
            }
        }

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("tools", ToolRegistry.toOpenAiToolsArray())
            .put("tool_choice", "auto")
            .put("temperature", 0.3)
            .put("max_tokens", 4096)

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        val request = reqBuilder.build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("API (${response.code}): ${raw.take(160)}")
            }
            val msg = JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")

            val toolCalls = msg.optJSONArray("tool_calls")
            if (toolCalls != null && toolCalls.length() > 0) {
                val fn = toolCalls.getJSONObject(0).getJSONObject("function")
                val name = fn.getString("name")
                val argsStr = fn.optString("arguments", "{}")
                BrainDecision.CallTool(name, jsonToMap(JSONObject(argsStr)))
            } else {
                val text = if (msg.isNull("content")) "" else msg.optString("content", "").trim()
                BrainDecision.Reply(text.ifBlank { "कमांड पूरा हुआ।" })
            }
        }
    }

    private fun callGemini(
        systemPrompt: String,
        history: List<ChatTurn>,
        apiKey: String
    ): Result<BrainDecision> = runCatching {
        val contents = JSONArray().apply {
            history.takeLast(12).forEach { turn ->
                val role = if (turn.role == "assistant") "model" else "user"
                val text = if (turn.role == "tool") {
                    "[Tool '${turn.toolName}' Result]: ${turn.content}"
                } else {
                    turn.content
                }
                put(
                    JSONObject()
                        .put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", text)))
                )
            }
        }

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            .put("contents", contents)
            .put(
                "tools",
                JSONArray().put(
                    JSONObject().put("functionDeclarations", ToolRegistry.toGeminiFunctionsArray())
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.3)
                    .put("maxOutputTokens", 8192)
            )

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Gemini (${response.code}): ${raw.take(140)}")
            }
            val parts = JSONObject(raw)
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")

            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                if (part.has("functionCall")) {
                    val fc = part.getJSONObject("functionCall")
                    val name = fc.getString("name")
                    val args = fc.optJSONObject("args") ?: JSONObject()
                    return@runCatching BrainDecision.CallTool(name, jsonToMap(args))
                }
            }

            val text = (0 until parts.length())
                .mapNotNull { parts.getJSONObject(it).optString("text").takeIf(String::isNotBlank) }
                .joinToString(" ")
                .trim()
            BrainDecision.Reply(text.ifBlank { "कमांड पूरा हुआ।" })
        }
    }

    private fun jsonToMap(obj: JSONObject): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.opt(k)
        }
        return map
    }
}
