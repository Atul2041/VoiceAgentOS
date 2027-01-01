package com.voiceagent.os.core.agent

import android.content.Context
import com.voiceagent.os.core.studio.AppStudioManager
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

object SubAgentCodingOrchestrator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(110, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun buildAppWithSubAgents(
        context: Context,
        userIdea: String,
        appSlug: String,
        appTitle: String,
        settings: VoiceSettings,
        onProgress: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            // Sub-Agent 1: Architect
            onProgress("Sub-Agent 1 (Architect): '$appTitle' का आर्किटेक्चर प्लान कर रहा है...")
            val blueprint = callRawLlm(
                settings = settings,
                system = """
                    You are a Senior Software Architect.
                    Design a concise, exact technical specification for the user's requested app.
                    - Follow the user's EXACT request. Never change the app concept.
                    - List: 1) Screen layout & components, 2) State variables, 3) Exact JS functions & user interactions.
                    - Keep it under 250 words.
                """.trimIndent(),
                user = "User wants: $userIdea\nApp Title: $appTitle",
                maxTokens = 1024
            ).getOrThrow()

            // Sub-Agent 2: Coder
            onProgress("Sub-Agent 2 (Coder): पूरा HTML5/CSS3/JS कोड लिख रहा है...")
            val rawCode = callRawLlm(
                settings = settings,
                system = """
                    You are an Expert Mobile Web Developer.
                    Build a COMPLETE, working, self-contained single-file HTML5+CSS3+JS app that fulfills the user's request 100%.
                    Rules:
                    - Must work completely offline (NO external CDNs, NO external fonts, NO external scripts).
                    - Mobile-first responsive layout (width=device-width, initial-scale=1.0), dark sleek UI (#0b1120 background, #131c31 cards, #38bdf8 primary accent, #f1f5f9 text).
                    - Every button and interactive feature must be wired with working JavaScript.
                    - Output ONLY raw HTML starting with <!DOCTYPE html> and ending with </html>. Do NOT include explanations or markdown.
                """.trimIndent(),
                user = "Exact User Request: $userIdea\nTitle: $appTitle\n\nArchitect Blueprint:\n$blueprint",
                maxTokens = 8192
            ).getOrThrow()

            val coderHtml = extractValidHtml(rawCode)
                ?: throw IllegalStateException("Coder पूरा HTML कोड नहीं बना सका, कृपया दोबारा प्रयास करें।")

            // Sub-Agent 3: Reviewer & Fixer
            onProgress("Sub-Agent 3 (Reviewer): कोड की गलतियाँ और बटन टेस्ट कर रहा है...")
            val reviewedRaw = callRawLlm(
                settings = settings,
                system = """
                    You are a Senior QA & Code Reviewer.
                    Check the HTML5+CSS3+JS code for any syntax errors, missing closing tags, broken event handlers, or unreadable colors.
                    Fix any bugs while keeping ALL features from the user request intact.
                    Output ONLY the complete raw HTML starting with <!DOCTYPE html> and ending with </html>.
                """.trimIndent(),
                user = "User Request: $userIdea\n\nCode to review:\n$coderHtml",
                maxTokens = 8192
            ).getOrNull()

            val reviewedHtml = reviewedRaw?.let { extractValidHtml(it) }
            val finalHtml = injectErrorBoundary(reviewedHtml ?: coderHtml)

            val saved = AppStudioManager.saveApp(context, appSlug, appTitle, finalHtml)
            "‘${saved.title}’ 3-सब-एजेंट पाइपलाइन (Architect → Coder → Reviewer) से तैयार हो गया है!"
        }
    }

    private fun extractValidHtml(raw: String): String? {
        var s = raw.trim()
        // Strip markdown fences if present anywhere
        val htmlFenceIdx = s.indexOf("```html", ignoreCase = true)
        if (htmlFenceIdx != -1) {
            s = s.substring(htmlFenceIdx + 7)
        } else if (s.startsWith("```")) {
            val nl = s.indexOf('\n')
            if (nl != -1) s = s.substring(nl + 1)
        }
        val endFence = s.lastIndexOf("```")
        if (endFence != -1) {
            s = s.substring(0, endFence)
        }
        s = s.trim()

        // Extract strictly from <!DOCTYPE or <html to </html>
        val startIdx = listOf(
            s.indexOf("<!DOCTYPE", ignoreCase = true),
            s.indexOf("<html", ignoreCase = true)
        ).filter { it >= 0 }.minOrNull() ?: return null

        val endIdx = s.lastIndexOf("</html>", ignoreCase = true)
        val extracted = if (endIdx > startIdx) {
            s.substring(startIdx, endIdx + 7)
        } else {
            return null
        }

        val lower = extracted.lowercase()
        if (!lower.contains("<body") || !lower.contains("</body>")) return null
        if (lower.contains("<script") && !lower.contains("</script>")) return null
        return extracted
    }

    private fun injectErrorBoundary(html: String): String {
        val guardScript = """<script>window.onerror=function(m,s,l){var d=document.createElement('div');d.style.cssText='position:fixed;bottom:8px;left:8px;right:8px;background:#7f1d1d;color:#fecaca;padding:8px 12px;border-radius:8px;font-size:12px;z-index:9999';d.textContent='JS Error: '+m+' (L'+l+')';document.body&&document.body.appendChild(d);};</script>"""
        val bodyIdx = html.indexOf("<body", ignoreCase = true)
        if (bodyIdx == -1) return html
        val bodyCloseBracket = html.indexOf(">", bodyIdx)
        if (bodyCloseBracket == -1) return html
        return html.substring(0, bodyCloseBracket + 1) + guardScript + html.substring(bodyCloseBracket + 1)
    }

    private fun callRawLlm(
        settings: VoiceSettings,
        system: String,
        user: String,
        maxTokens: Int
    ): Result<String> = runCatching {
        val provider = when (settings.llmMode) {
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
        } ?: throw IllegalStateException("कोई AI Brain API Key सेव नहीं है।")

        if (provider == LlmProviderMode.CLAUDE) {
            val payload = JSONObject()
                .put("model", settings.claudeModel.trim().ifBlank { "claude-haiku-5-5" })
                .put("max_tokens", maxTokens)
                .put(
                    "system",
                    JSONArray().put(
                        JSONObject()
                            .put("type", "text")
                            .put("text", system)
                            .put("cache_control", JSONObject().put("type", "ephemeral"))
                    )
                )
                .put(
                    "messages",
                    JSONArray().put(JSONObject().put("role", "user").put("content", user))
                )
            val req = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .header("x-api-key", settings.claudeApiKey.trim())
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("Claude (${resp.code}): ${raw.take(140)}")
                val content = JSONObject(raw).getJSONArray("content")
                buildString {
                    for (i in 0 until content.length()) {
                        val b = content.getJSONObject(i)
                        if (b.optString("type") == "text") append(b.optString("text"))
                    }
                }
            }
        } else if (provider == LlmProviderMode.GEMINI) {
            val payload = JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", user)))
                    )
                )
                .put("generationConfig", JSONObject().put("temperature", 0.25).put("maxOutputTokens", maxTokens))

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${settings.geminiApiKey.trim()}")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("Gemini (${resp.code}): ${raw.take(120)}")
                val parts = JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                parts.getJSONObject(0).getString("text")
            }
        } else {
            val (url, key, model) = when (provider) {
                LlmProviderMode.DEEPSEEK -> Triple("https://api.deepseek.com/chat/completions", settings.deepSeekApiKey.trim(), "deepseek-chat")
                LlmProviderMode.OPENROUTER -> Triple("https://openrouter.ai/api/v1/chat/completions", settings.openRouterApiKey.trim(), "openrouter/free")
                LlmProviderMode.CUSTOM_LOCAL -> Triple(
                    settings.customLlmUrl.trim().let { raw ->
                        if (raw.endsWith("/chat/completions")) raw else "${raw.trimEnd('/')}/chat/completions"
                    },
                    "",
                    settings.customLlmModel.trim().ifBlank { "qwen2.5:7b" }
                )
                LlmProviderMode.GROQ -> Triple("https://api.groq.com/openai/v1/chat/completions", settings.groqApiKey.trim(), "llama-3.3-70b-versatile")
                else -> Triple("https://api.openai.com/v1/chat/completions", settings.openAiApiKey.trim(), "gpt-4o-mini")
            }

            val payload = JSONObject()
                .put("model", model)
                .put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", system))
                        .put(JSONObject().put("role", "user").put("content", user))
                )
                .put("temperature", 0.25)
                .put("max_tokens", maxTokens)

            val reqBuilder = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
            if (key.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $key")
            }
            val req = reqBuilder.build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("API (${resp.code}): ${raw.take(120)}")
                JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
            }
        }
    }
}
