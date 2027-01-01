package com.voiceagent.os.core.tools

import android.content.Context
import android.net.TrafficStats
import com.voiceagent.os.core.agent.ActivityCategory
import com.voiceagent.os.core.agent.ActivityLogStore
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.agent.AuraPersonality
import com.voiceagent.os.core.agent.MacroStore
import com.voiceagent.os.core.agent.WhiteboardState
import com.voiceagent.os.core.voice.VoiceSettings
import com.voiceagent.os.core.voice.VoiceSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private val researchHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

class DeepResearchTool : AgentTool {
    override val name = "deep_research"
    override val description =
        "Performs real web research using DuckDuckGo Instant Answer and Wikipedia REST APIs and returns cited facts and links."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("query", "string", "Topic or question to research", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["query"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "रिसर्च के लिए विषय बताएं।")

        return withContext(Dispatchers.IO) {
            val findings = mutableListOf<String>()
            val encoded = URLEncoder.encode(query, "UTF-8")

            // 1) Wikipedia REST Summary (reliable, structured, fast)
            runCatching {
                val wikiUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/${encoded.replace("+", "%20")}"
                val req = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "AURA-AI-Android/2.0")
                    .build()
                researchHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val extract = json.optString("extract").trim()
                        val pageUrl = json.optJSONObject("content_urls")
                            ?.optJSONObject("desktop")
                            ?.optString("page")
                            .orEmpty()
                        if (extract.isNotBlank()) {
                            findings.add("Wikipedia: ${extract.take(550)}" + if (pageUrl.isNotBlank()) " ($pageUrl)" else "")
                        }
                    }
                }
            }

            // 2) DuckDuckGo Instant Answer API
            runCatching {
                val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
                val req = Request.Builder()
                    .url(ddgUrl)
                    .header("User-Agent", "AURA-AI-Android/2.0")
                    .build()
                researchHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val abs = json.optString("AbstractText").trim()
                        val src = json.optString("AbstractURL").trim()
                        if (abs.isNotBlank()) {
                            findings.add("DuckDuckGo: ${abs.take(450)}" + if (src.isNotBlank()) " ($src)" else "")
                        } else {
                            val rel = json.optJSONArray("RelatedTopics")
                            if (rel != null) {
                                val bullets = mutableListOf<String>()
                                for (i in 0 until minOf(rel.length(), 4)) {
                                    val txt = rel.optJSONObject(i)?.optString("Text")?.trim().orEmpty()
                                    if (txt.isNotBlank()) bullets.add(txt.take(140))
                                }
                                if (bullets.isNotEmpty()) {
                                    findings.add("Related: ${bullets.joinToString(" | ")}")
                                }
                            }
                        }
                    }
                }
            }

            ActivityLogStore.record(
                context = context,
                category = ActivityCategory.RESEARCH,
                title = "Deep Research: $query",
                detail = if (findings.isNotEmpty()) findings.first().take(180) else "No instant hits found",
                success = findings.isNotEmpty()
            )

            if (findings.isEmpty()) {
                ToolResult(
                    success = false,
                    message = "'$query' पर तुरंत जानकारी नहीं मिली। आप ब्राउज़र खोज के लिए 'search_web' चला सकते हैं।"
                )
            } else {
                ToolResult(
                    success = true,
                    message = "रिसर्च परिणाम ('$query'):\n${findings.joinToString("\n")}"
                )
            }
        }
    }
}

class TeachOnWhiteboardTool(
    private val onOpenWhiteboard: () -> Unit
) : AgentTool {
    override val name = "teach_on_whiteboard"
    override val description =
        "Opens the full-screen interactive AURA Whiteboard to visually teach a concept with a formula, diagram, and step-by-step explanation."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("title", "string", "Lesson title (e.g. Pythagoras Theorem)", required = true),
        ToolParameter("formula", "string", "Main formula or key takeaway", required = false),
        ToolParameter(
            "diagram_type",
            "string",
            "Diagram style: triangle, flow, cycle, or bullets",
            required = false,
            enumValues = listOf("triangle", "flow", "cycle", "bullets")
        ),
        ToolParameter("steps_pipe_separated", "string", "Step-by-step explanation lines separated by |", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val title = (params["title"] as? String).orEmpty().trim()
        val formula = (params["formula"] as? String).orEmpty().trim()
        val diagramType = (params["diagram_type"] as? String).orEmpty().trim().ifBlank { "flow" }
        val stepsRaw = (params["steps_pipe_separated"] as? String).orEmpty()
        val steps = stepsRaw.split("|", "\n").map { it.trim() }.filter { it.isNotBlank() }

        WhiteboardState.present(
            title = title.ifBlank { "AURA Lesson" },
            formula = formula,
            diagramType = diagramType,
            steps = steps
        )
        ActivityLogStore.record(
            context,
            ActivityCategory.CODE,
            "Whiteboard: $title",
            "${steps.size} steps • diagram=$diagramType"
        )
        onOpenWhiteboard()
        return ToolResult(true, "Whiteboard पर '$title' खोल दिया गया है।")
    }
}

class StartMacroRecordingTool : AgentTool {
    override val name = "start_macro_recording"
    override val description = "Starts recording a teach-by-doing multi-step voice macro."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("macro_name", "string", "Name for this macro (e.g. morning setup)", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["macro_name"] as? String).orEmpty().trim().ifBlank { "My Macro" }
        MacroStore.startRecording(name)
        ActivityLogStore.record(context, ActivityCategory.MACRO, "Recording Started", name)
        return ToolResult(true, "मैक्रो '$name' की रिकॉर्डिंग शुरू हो गई है। अब अपने कमांड बोलें और पूरा होने पर 'स्टॉप मैक्रो' कहें।")
    }
}

class StopMacroRecordingTool : AgentTool {
    override val name = "stop_macro_recording"
    override val description = "Stops recording and saves the captured multi-step macro."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("macro_name", "string", "Optional override name", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val overrideName = (params["macro_name"] as? String)?.trim()?.takeIf { it.isNotBlank() }
        val saved = MacroStore.stopAndSaveRecording(context, overrideName)
            ?: return ToolResult(false, "कोई मैक्रो स्टेप रिकॉर्ड नहीं हुआ था।")
        ActivityLogStore.record(context, ActivityCategory.MACRO, "Macro Saved: ${saved.name}", "${saved.steps.size} steps")
        return ToolResult(true, "मैक्रो '${saved.name}' (${saved.steps.size} स्टेप्स) सेव हो गया है।")
    }
}

class RunMacroTool(
    private val onRunCommand: (String) -> Unit
) : AgentTool {
    override val name = "run_macro"
    override val description = "Replays a saved multi-step teach-by-doing macro by name."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("macro_name", "string", "Name of the saved macro", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["macro_name"] as? String).orEmpty().trim()
        val macro = MacroStore.findMacro(context, name)
            ?: return ToolResult(false, "मैक्रो '$name' नहीं मिला।")
        ActivityLogStore.record(
            context,
            ActivityCategory.MACRO,
            "Macro Run: ${macro.name}",
            macro.steps.joinToString(" → ")
        )
        macro.steps.forEach { step ->
            onRunCommand(step)
            delay(450L)
        }
        return ToolResult(true, "मैक्रो '${macro.name}' के ${macro.steps.size} स्टेप्स चलाए जा रहे हैं।")
    }
}

class ListMacrosTool : AgentTool {
    override val name = "list_macros"
    override val description = "Lists all saved teach-by-doing macros."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        MacroStore.ensureLoaded(context)
        val all = MacroStore.macros.value
        return if (all.isEmpty()) {
            ToolResult(true, "अभी कोई मैक्रो सेव नहीं है।")
        } else {
            ToolResult(true, "सेव किए गए मैक्रो (${all.size}): ${all.joinToString(" | ") { "${it.name} (${it.steps.size} स्टेप्स)" }}")
        }
    }
}

class DeleteMacroTool : AgentTool {
    override val name = "delete_macro"
    override val description = "Deletes a saved macro by name or id."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("macro_name", "string", "Macro name to delete", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["macro_name"] as? String).orEmpty().trim()
        MacroStore.deleteMacro(context, name)
        return ToolResult(true, "मैक्रो '$name' हटाने का अनुरोध पूरा हुआ।")
    }
}

class ToggleWhatsAppAutoReplyTool(
    private val onSettingsChanged: (VoiceSettings) -> Unit
) : AgentTool {
    override val name = "toggle_whatsapp_autoreply"
    override val description =
        "Enables or disables automatic WhatsApp / WhatsApp Business reply when busy, optionally updating the reply message."
    override val category = ToolCategory.COMMUNICATION
    override val parameters = listOf(
        ToolParameter("enable", "boolean", "true to enable, false to disable", required = true),
        ToolParameter("message", "string", "Optional custom reply text", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val enable = (params["enable"] as? Boolean) ?: true
        val msg = (params["message"] as? String)?.trim().orEmpty()
        val cur = VoiceSettingsStore.load(context)
        val updated = cur.copy(
            autoReplyEnabled = enable,
            autoReplyMessage = msg.ifBlank { cur.autoReplyMessage }
        )
        VoiceSettingsStore.save(context, updated)
        onSettingsChanged(updated)
        return ToolResult(
            true,
            if (enable) "WhatsApp ऑटो-रिप्लाई चालू है।" else "WhatsApp ऑटो-रिप्लाई बंद कर दिया गया है।"
        )
    }
}

class ToggleCallAnnouncerTool(
    private val onSettingsChanged: (VoiceSettings) -> Unit
) : AgentTool {
    override val name = "toggle_call_announcer"
    override val description = "Enables or disables announcing incoming caller names by voice."
    override val category = ToolCategory.COMMUNICATION
    override val parameters = listOf(
        ToolParameter("enable", "boolean", "true to enable, false to disable", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val enable = (params["enable"] as? Boolean) ?: true
        val updated = VoiceSettingsStore.load(context).copy(callAnnouncerEnabled = enable)
        VoiceSettingsStore.save(context, updated)
        onSettingsChanged(updated)
        return ToolResult(
            true,
            if (enable) "इनकमिंग कॉल वॉयस अनाउंसर चालू कर दिया गया है।" else "कॉल अनाउंसर बंद कर दिया गया है।"
        )
    }
}

class SwitchCharacterThemeTool(
    private val onSettingsChanged: (VoiceSettings) -> Unit
) : AgentTool {
    override val name = "switch_character_theme"
    override val description = "Switches AURA's character theme skin (studio, green, violet, jarvis, venom)."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter(
            "theme",
            "string",
            "Theme id: studio, green, violet, jarvis, venom",
            required = true,
            enumValues = listOf("studio", "green", "violet", "jarvis", "venom")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val theme = AuraCharacterTheme.fromId(params["theme"] as? String)
        val updated = VoiceSettingsStore.load(context).copy(characterThemeId = theme.id)
        VoiceSettingsStore.save(context, updated)
        onSettingsChanged(updated)
        return ToolResult(true, "कैरेक्टर थीम '${theme.label}' सक्रिय हो गई है।")
    }
}

class SwitchPersonalityTool(
    private val onSettingsChanged: (VoiceSettings) -> Unit
) : AgentTool {
    override val name = "switch_personality"
    override val description = "Switches AURA's personality & voice tone (professional, friendly, venom)."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter(
            "personality",
            "string",
            "Personality: professional, friendly, venom",
            required = true,
            enumValues = listOf("professional", "friendly", "venom")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val p = AuraPersonality.fromId(params["personality"] as? String)
        val updated = VoiceSettingsStore.load(context).copy(personalityId = p.id)
        VoiceSettingsStore.save(context, updated)
        onSettingsChanged(updated)
        return ToolResult(true, "पर्सनालिटी मोड '${p.label}' सेट कर दिया गया है।")
    }
}

class GetActivityLogTool : AgentTool {
    override val name = "get_activity_log"
    override val description = "Returns recent AURA AI activity log entries (tools, calls, notifications, macros)."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("limit", "integer", "Number of recent entries (default 6)", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        ActivityLogStore.ensureLoaded(context)
        val limit = ((params["limit"] as? Number)?.toInt() ?: 6).coerceIn(1, 20)
        val recent = ActivityLogStore.entries.value.take(limit)
        if (recent.isEmpty()) return ToolResult(true, "अभी कोई हालिया गतिविधि दर्ज नहीं है।")
        val summary = recent.joinToString(" | ") { "[${it.category.label}] ${it.title}: ${it.detail.take(60)}" }
        return ToolResult(true, "ताज़ा गतिविधि (${recent.size}): $summary")
    }
}

class GetLiveNetworkSpeedTool : AgentTool {
    override val name = "get_live_network_speed"
    override val description = "Measures current device network download/upload speed in KB/s using TrafficStats."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val rx1 = TrafficStats.getTotalRxBytes()
        val tx1 = TrafficStats.getTotalTxBytes()
        delay(800L)
        val rx2 = TrafficStats.getTotalRxBytes()
        val tx2 = TrafficStats.getTotalTxBytes()
        val downKbps = ((rx2 - rx1).coerceAtLeast(0L) / 1024.0 / 0.8).toInt()
        val upKbps = ((tx2 - tx1).coerceAtLeast(0L) / 1024.0 / 0.8).toInt()
        return ToolResult(true, "लाइव नेटवर्क स्पीड: डाउनलोड ${downKbps} KB/s • अपलोड ${upKbps} KB/s")
    }
}
