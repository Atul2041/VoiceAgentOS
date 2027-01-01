package com.voiceagent.os.core.agent

import android.content.Context
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.VoiceSettings

data class PendingConfirmation(
    val toolName: String,
    val args: Map<String, Any?>,
    val summary: String
)

class AgentOrchestrator(
    private val context: Context,
    private val onLog: (speaker: String, text: String) -> Unit,
    private val onSpeak: (String) -> Unit,
    private val onThinking: () -> Unit,
    private val onIdle: () -> Unit,
    private val onNeedConfirmation: (PendingConfirmation) -> Unit
) {
    private val history = mutableListOf<ChatTurn>()
    private var pendingDecision: PendingConfirmation? = null

    suspend fun processUserMessage(userText: String, settings: VoiceSettings) {
        history.add(ChatTurn(role = "user", content = userText))

        if (!AiBrainClient.hasAnyBrainKey(settings)) {
            runLocalFallback(userText)
            return
        }

        onThinking()
        runBrainLoop(settings, maxSteps = 4)
    }

    suspend fun confirmPendingAction(approved: Boolean, settings: VoiceSettings) {
        val pending = pendingDecision ?: return
        pendingDecision = null

        if (!approved) {
            val cancelMsg = "ठीक है, मैंने यह काम रद्द कर दिया है।"
            history.add(ChatTurn(role = "assistant", content = cancelMsg))
            onLog("Agent", cancelMsg)
            onIdle()
            onSpeak(cancelMsg)
            return
        }

        onThinking()
        val tool = ToolRegistry.getTool(pending.toolName)
        val result = tool?.execute(context, pending.args)
        val resultText = result?.message ?: "टूल नहीं मिला।"
        onLog("Tool • ${pending.toolName}", resultText)
        history.add(ChatTurn(role = "tool", content = resultText, toolName = pending.toolName))

        if (AiBrainClient.hasAnyBrainKey(settings)) {
            runBrainLoop(settings, maxSteps = 2)
        } else {
            onIdle()
            onSpeak(resultText)
        }
    }

    private suspend fun runBrainLoop(settings: VoiceSettings, maxSteps: Int) {
        repeat(maxSteps) {
            val decisionResult = AiBrainClient.think(history, settings)
            if (decisionResult.isFailure) {
                val err = decisionResult.exceptionOrNull()?.localizedMessage ?: "AI Brain error"
                onLog("System", "AI Brain Fallback: $err")
                val lastUser = history.lastOrNull { it.role == "user" }?.content.orEmpty()
                runLocalFallback(lastUser)
                return
            }

            when (val decision = decisionResult.getOrThrow()) {
                is BrainDecision.Reply -> {
                    history.add(ChatTurn(role = "assistant", content = decision.text))
                    onLog("Agent", decision.text)
                    onIdle()
                    onSpeak(decision.text)
                    return
                }
                is BrainDecision.CallTool -> {
                    val tool = ToolRegistry.getTool(decision.toolName)
                    if (tool == null) {
                        history.add(
                            ChatTurn(
                                role = "tool",
                                content = "Tool '${decision.toolName}' not found.",
                                toolName = decision.toolName
                            )
                        )
                    } else if (tool.requiresConfirmation) {
                        val summary = "क्या आप '${tool.name}' चलाना चाहते हैं? (${decision.args})"
                        val confirmation = PendingConfirmation(tool.name, decision.args, summary)
                        pendingDecision = confirmation
                        onIdle()
                        onSpeak("कृपया स्क्रीन पर कन्फर्म करें।")
                        onNeedConfirmation(confirmation)
                        return
                    } else {
                        val result = tool.execute(context, decision.args)
                        onLog("Tool • ${tool.name}", result.message)
                        history.add(
                            ChatTurn(
                                role = "tool",
                                content = result.message,
                                toolName = tool.name
                            )
                        )
                    }
                }
            }
        }
        onIdle()
    }

    private suspend fun runLocalFallback(text: String) {
        val lower = text.lowercase()
        val (toolName, params) = when {
            (lower.contains("torch") || lower.contains("flash") || lower.contains("टॉर्च")) &&
                (lower.contains("off") || lower.contains("बंद")) ->
                "toggle_torch" to mapOf("enable" to false)

            lower.contains("torch") || lower.contains("flash") || lower.contains("टॉर्च") ->
                "toggle_torch" to mapOf("enable" to true)

            lower.contains("battery") || lower.contains("बैटरी") ->
                "get_battery_info" to emptyMap()

            lower.contains("time") || lower.contains("date") || lower.contains("समय") || lower.contains("तारीख") ->
                "get_current_time_date" to emptyMap()

            lower.contains("camera") || lower.contains("कैमरा") ->
                "open_camera" to emptyMap()

            (lower.contains("volume") || lower.contains("वॉल्यूम")) &&
                (lower.contains("down") || lower.contains("कम")) ->
                "adjust_volume" to mapOf("direction" to "down")

            lower.contains("volume") || lower.contains("वॉल्यूम") ->
                "adjust_volume" to mapOf("direction" to "up")

            lower.contains("youtube") || lower.contains("यूट्यूब") ->
                "open_app" to mapOf("app_name" to "YouTube")

            lower.contains("whatsapp") || lower.contains("व्हाट्सएप") ->
                "open_app" to mapOf("app_name" to "WhatsApp")

            lower.contains("chrome") || lower.contains("क्रोम") ->
                "open_app" to mapOf("app_name" to "Chrome")

            lower.contains("device") || lower.contains("डिवाइस") ->
                "get_device_info" to emptyMap()

            lower.contains("perm") || lower.contains("अनुमति") ->
                "check_permissions_status" to emptyMap()

            else -> null to emptyMap()
        }

        if (toolName != null) {
            val tool = ToolRegistry.getTool(toolName)
            if (tool != null) {
                val res = tool.execute(context, params)
                onLog("Agent", res.message)
                onIdle()
                onSpeak(res.message)
                return
            }
        }

        val reply = "मैंने सुना: \"$text\"। Pro AI सेटिंग्स में Gemini या Groq की API Key डालें ताकि मैं हर काम खुद समझकर कर सकूँ!"
        onLog("Agent", reply)
        onIdle()
        onSpeak(reply)
    }
}
