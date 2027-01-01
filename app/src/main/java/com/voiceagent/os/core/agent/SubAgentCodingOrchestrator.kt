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
        .readTimeout(90, TimeUnit.SECONDS)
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
            onProgress("Sub-Agent 1 (Architect): ऐप की संरचना और फीचर्स प्लान कर रहा है...")
            val blueprint = callRawLlm(
                settings = settings,
                system = "You are a Senior Software Architect. Output a concise technical blueprint (UI layout, state variables, interactive functions, edge cases) for a single-file mobile HTML5+CSS3+JS app. Be brief and precise.",
                user = "App request: $userIdea"
            ).getOrThrow()

            // Sub-Agent 2: Coder
            onProgress("Sub-Agent 2 (Coder): पूरा HTML5/CSS3/JS कोड लिख रहा है...")
            val rawCode = callRawLlm(
                settings = settings,
                system = "You are an Expert Frontend Mobile Developer. Write a COMPLETE, self-contained, offline-ready single-file HTML5+CSS3+JS app. Use dark futuristic UI (#0b1120 background, #38bdf8 accent), touch-friendly buttons, zero external CDNs. Output ONLY raw HTML starting with <!DOCTYPE html> and ending with </html>. No markdown fences.",
                user = "Build '$appTitle' based on this blueprint:\n$blueprint\n\nOriginal request: $userIdea"
            ).getOrThrow()

            val cleanedCode = stripMarkdownFences(rawCode)

            // Sub-Agent 3: Reviewer & Fixer
            onProgress("Sub-Agent 3 (Reviewer): कोड की गलतियाँ और बटन टेस्ट कर रहा है...")
            val reviewedRaw = callRawLlm(
                settings = settings,
                system = "You are a Senior QA & Code Reviewer. Inspect the HTML5+JS code for any syntax errors, unclosed tags, broken event listeners, or mobile layout issues. Fix them if any, and output ONLY the final complete HTML starting with <!DOCTYPE html>.",
                user = cleanedCode
            ).getOrElse { cleanedCode }

            val finalHtml = stripMarkdownFences(reviewedRaw)
                .takeIf { it.contains("<html", ignoreCase = true) }
                ?: cleanedCode

            val saved = AppStudioManager.saveApp(context, appSlug, appTitle, finalHtml)
            "‘${saved.title}’ 3-सब-एजेंट पाइपलाइन (Architect → Coder → Reviewer) से सफलतापूर्वक बन गया है!"
        }
    }

    private fun stripMarkdownFences(text: String): String {
        var s = text.trim()
        if (s.startsWith("```")) {
            val firstNewline = s.indexOf('\n')
            if (firstNewline != -1) s = s.substring(firstNewline + 1)
        }
        if (s.endsWith("```")) {
            s = s.substring(0, s.length - 3)
        }
        return s.trim()
    }

    private fun callRawLlm(
        settings: VoiceSettings,
        system: String,
        user: String
    ): Result<String> = runCatching {
        val provider = when (settings.llmMode) {
            LlmProviderMode.DEEPSEEK -> if (settings.deepSeekApiKey.isNotBlank()) LlmProviderMode.DEEPSEEK else null
            LlmProviderMode.GEMINI -> if (settings.geminiApiKey.isNotBlank()) LlmProviderMode.GEMINI else null
            LlmProviderMode.GROQ -> if (settings.groqApiKey.isNotBlank()) LlmProviderMode.GROQ else null
            LlmProviderMode.OPENAI -> if (settings.openAiApiKey.isNotBlank()) LlmProviderMode.OPENAI else null
            LlmProviderMode.AUTO -> when {
                settings.deepSeekApiKey.isNotBlank() -> LlmProviderMode.DEEPSEEK
                settings.geminiApiKey.isNotBlank() -> LlmProviderMode.GEMINI
                settings.groqApiKey.isNotBlank() -> LlmProviderMode.GROQ
                settings.openAiApiKey.isNotBlank() -> LlmProviderMode.OPENAI
                else -> null
            }
        } ?: throw IllegalStateException("कोई AI Brain API Key सेव नहीं है।")

        if (provider == LlmProviderMode.GEMINI) {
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
                .put("generationConfig", JSONObject().put("temperature", 0.25).put("maxOutputTokens", 8192))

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
                .put("max_tokens", 4096)

            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $key")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("API (${resp.code}): ${raw.take(120)}")
                JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
            }
        }
    }
}
