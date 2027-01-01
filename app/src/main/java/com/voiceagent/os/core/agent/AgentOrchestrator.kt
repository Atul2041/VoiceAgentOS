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
        MacroStore.recordStepIfActive(userText)
        ActivityLogStore.record(context, ActivityCategory.VOICE, "Command", userText)
        val shortcut = CustomShortcutsStore.matchShortcut(context, userText)
        val resolvedText = if (shortcut != null) {
            onLog("Shortcut", "‘${shortcut.trigger}’ → ${shortcut.actionCommand}")
            shortcut.actionCommand
        } else {
            userText
        }
        history.add(ChatTurn(role = "user", content = resolvedText))

        if (!AiBrainClient.hasAnyBrainKey(settings)) {
            runLocalFallback(resolvedText)
            return
        }

        onThinking()
        runBrainLoop(settings, maxSteps = 8)
    }

    suspend fun confirmPendingAction(approved: Boolean, settings: VoiceSettings) {
        val pending = pendingDecision ?: return
        pendingDecision = null

        if (!approved) {
            val cancelMsg = "ठीक है, मैंने यह काम रद्द कर दिया है।"
            history.add(ChatTurn(role = "assistant", content = cancelMsg))
            onLog("Agent", cancelMsg)
            ActivityLogStore.record(context, ActivityCategory.TOOL, "Cancelled: ${pending.toolName}", cancelMsg, false)
            onIdle()
            onSpeak(cancelMsg)
            return
        }

        onThinking()
        val tool = ToolRegistry.getTool(pending.toolName)
        val result = if (tool != null) {
            QuantumBrainEngine.executeResilient(
                label = "confirm:${tool.name}",
                timeoutMs = toolTimeoutMs(tool.name),
                maxRetries = 0,
                onTimeoutFallback = { com.voiceagent.os.core.tools.ToolResult(false, "'${tool.name}' टाइमआउट हो गया, ऐप सुरक्षित है।") },
                onErrorFallback = { com.voiceagent.os.core.tools.ToolResult(false, "त्रुटि: ${it.localizedMessage}") }
            ) {
                tool.execute(context, pending.args)
            }
        } else null
        val resultText = result?.message ?: "टूल नहीं मिला।"
        ActivityLogStore.record(context, ActivityCategory.TOOL, pending.toolName, resultText, result?.success == true)
        onLog("Tool • ${pending.toolName}", resultText)
        history.add(ChatTurn(role = "tool", content = resultText, toolName = pending.toolName))

        if (AiBrainClient.hasAnyBrainKey(settings)) {
            runBrainLoop(settings, maxSteps = 4)
        } else {
            onIdle()
            onSpeak(resultText)
        }
    }

    private fun toolTimeoutMs(toolName: String): Long = when (toolName) {
        "build_app_with_subagents", "deep_research", "termux_run_command", "run_phone_workflow" -> 180_000L
        else -> 25_000L
    }

    private suspend fun runBrainLoop(settings: VoiceSettings, maxSteps: Int) {
        val seenCalls = mutableMapOf<String, Int>()
        val latestUserText = history.lastOrNull { it.role == "user" }?.content.orEmpty()

        repeat(maxSteps) {
            val decisionResult = AiBrainClient.thinkWithFailover(
                context = context,
                history = history,
                settings = settings,
                onFailover = { from, to, reason ->
                    onLog("Q-Brain", "Auto-Failover: ${from.name} → ${to.name} ($reason)")
                }
            )
            if (decisionResult.isFailure) {
                val err = decisionResult.exceptionOrNull()?.localizedMessage ?: "AI Brain error"
                ActivityLogStore.record(context, ActivityCategory.SYSTEM, "Brain Error", err, false)
                // Layer 3 Self-Healing: attempt deterministic offline local tool before giving up
                val localHandled = tryLocalFallbackSilent(latestUserText)
                if (localHandled) {
                    QuantumBrainEngine.recordHealed("Offline fallback handled command")
                    return
                }
                val cleanErr = "सभी AI प्रोवाइडर अभी अनुपलब्ध हैं ($err)। मैंने ऑफलाइन मोड तैयार रखा है।"
                onLog("Q-Brain", cleanErr)
                onIdle()
                onSpeak("इंटरनेट या AI कनेक्शन में दिक्कत आई है, कृपया दोबारा प्रयास करें।")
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
                    val callSig = "${decision.toolName}:${decision.args.toSortedMap()}"
                    val repeatCount = (seenCalls[callSig] ?: 0) + 1
                    seenCalls[callSig] = repeatCount
                    if (repeatCount > 2) {
                        QuantumBrainEngine.recordLoopBroken(decision.toolName)
                        val loopMsg = "'${decision.toolName}' बार-बार दोहराया जा रहा था, इसलिए लूप सुरक्षित रूप से रोक दिया गया।"
                        ActivityLogStore.record(context, ActivityCategory.SYSTEM, "Loop Broken", loopMsg, true)
                        onLog("Q-Brain", loopMsg)
                        onIdle()
                        onSpeak("एक ही कमांड बार-बार चल रहा था, इसलिए मैंने उसे रोक दिया।")
                        return
                    }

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
                        val timeoutMs = toolTimeoutMs(tool.name)
                        val result = QuantumBrainEngine.executeResilient(
                            label = tool.name,
                            timeoutMs = timeoutMs,
                            maxRetries = if (timeoutMs >= 180_000L) 0 else 1,
                            baseBackoffMs = 300L,
                            onTimeoutFallback = {
                                com.voiceagent.os.core.tools.ToolResult(
                                    false,
                                    "'${tool.name}' ${timeoutMs / 1000}s में पूरा नहीं हुआ; हैंग रोकने के लिए सुरक्षित रूप से रोका गया।"
                                )
                            },
                            onErrorFallback = { t ->
                                com.voiceagent.os.core.tools.ToolResult(false, "त्रुटि रोकी गई: ${t.localizedMessage}")
                            }
                        ) {
                            tool.execute(context, decision.args)
                        }
                        val cat = if (tool.name == "build_app_with_subagents" || tool.name == "build_mini_app") {
                            ActivityCategory.CODE
                        } else {
                            ActivityCategory.TOOL
                        }
                        ActivityLogStore.record(context, cat, tool.name, result.message, result.success)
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
        val maxStepMsg = "अधिकतम स्टेप्स ($maxSteps) पूरे हो गए; टास्क सुरक्षित रूप से विराम पर है।"
        onLog("Q-Brain", maxStepMsg)
        onIdle()
        onSpeak("कार्य के चरण पूरे हुए, परिणाम स्क्रीन पर हैं।")
    }

    private suspend fun tryLocalFallbackSilent(text: String): Boolean {
        val before = history.size
        val matched = matchLocalTool(text) ?: return false
        val tool = ToolRegistry.getTool(matched.first) ?: return false
        val res = QuantumBrainEngine.executeResilient(
            label = "offline:${tool.name}",
            timeoutMs = 20_000L,
            maxRetries = 0,
            onTimeoutFallback = { com.voiceagent.os.core.tools.ToolResult(false, "ऑफलाइन टूल टाइमआउट") },
            onErrorFallback = { com.voiceagent.os.core.tools.ToolResult(false, "ऑफलाइन त्रुटि: ${it.localizedMessage}") }
        ) {
            tool.execute(context, matched.second)
        }
        onLog("AURA Offline", res.message)
        onIdle()
        onSpeak(res.message)
        return before >= 0
    }

    private suspend fun runLocalFallback(text: String) {
        val matched = matchLocalTool(text)
        if (matched != null) {
            val tool = ToolRegistry.getTool(matched.first)
            if (tool != null) {
                val res = QuantumBrainEngine.executeResilient(
                    label = "local:${tool.name}",
                    timeoutMs = 20_000L,
                    maxRetries = 0,
                    onTimeoutFallback = { com.voiceagent.os.core.tools.ToolResult(false, "टूल टाइमआउट") },
                    onErrorFallback = { com.voiceagent.os.core.tools.ToolResult(false, "त्रुटि: ${it.localizedMessage}") }
                ) { tool.execute(context, matched.second) }
                onLog("AURA AI", res.message)
                onIdle()
                onSpeak(res.message)
                return
            }
        }
        val reply = "कृपया Pro AI सेटिंग्स में DeepSeek या कोई AI Brain API Key सेव करें।"
        onLog("AURA AI", reply)
        onIdle()
        onSpeak(reply)
    }

    private fun matchLocalTool(text: String): Pair<String, Map<String, Any?>>? {
        val lower = text.lowercase()
        val (toolName, params) = when {
            (lower.contains("calculator") || lower.contains("कैलकुलेटर")) &&
                (lower.contains("build") || lower.contains("create") || lower.contains("बना")) ->
                "build_mini_app" to mapOf(
                    "app_name" to "aura_calculator",
                    "title" to "AURA Calculator",
                    "html_code" to OFFLINE_CALC_HTML
                )

            (lower.contains("torch") || lower.contains("flash") || lower.contains("टॉर्च")) &&
                (lower.contains("off") || lower.contains("बंद")) ->
                "toggle_torch" to mapOf("enable" to false)

            lower.contains("torch") || lower.contains("flash") || lower.contains("टॉर्च") ->
                "toggle_torch" to mapOf("enable" to true)

            lower.contains("battery") || lower.contains("बैटरी") ->
                "get_battery_info" to emptyMap()

            lower.contains("storage") || lower.contains("स्टोरेज") ->
                "get_storage_info" to emptyMap()

            lower.contains("ram") || lower.contains("मेमोरी") ->
                "get_ram_info" to emptyMap()

            lower.contains("time") || lower.contains("date") || lower.contains("समय") || lower.contains("तारीख") ->
                "get_current_time_date" to emptyMap()

            lower.contains("camera") || lower.contains("कैमरा") ->
                "open_camera" to emptyMap()

            lower.contains("screenshot") || lower.contains("स्क्रीनशॉट") ->
                "take_screenshot" to emptyMap()

            lower.contains("read screen") || lower.contains("स्क्रीन पढ़") ->
                "read_screen" to emptyMap()

            lower.contains("scroll down") || lower.contains("नीचे स्क्रॉल") ->
                "scroll_screen" to mapOf("direction" to "down")

            lower.contains("scroll up") || lower.contains("ऊपर स्क्रॉल") ->
                "scroll_screen" to mapOf("direction" to "up")

            lower.contains("back") || lower.contains("पीछे") ->
                "press_back" to emptyMap()

            lower.contains("home") || lower.contains("होम") ->
                "press_home" to emptyMap()

            (lower.contains("volume") || lower.contains("वॉल्यूम")) &&
                (lower.contains("down") || lower.contains("कम")) ->
                "adjust_volume" to mapOf("direction" to "down")

            lower.contains("volume") || lower.contains("वॉल्यूम") ->
                "adjust_volume" to mapOf("direction" to "up")

            lower.contains("floating") || lower.contains("बबल") || lower.contains("फ्लोटिंग") ->
                "toggle_floating_orb" to mapOf("enable" to (!lower.contains("off") && !lower.contains("बंद")))

            lower.contains("notification") || lower.contains("नोटिफिकेशन") ->
                "read_notifications" to emptyMap()

            lower.contains("morning") || lower.contains("सुबह") ->
                "run_routine" to mapOf("routine" to "morning")

            lower.contains("night") || lower.contains("sleep") || lower.contains("रात") ->
                "run_routine" to mapOf("routine" to "night")

            lower.contains("meeting") || lower.contains("मीटिंग") ->
                "run_routine" to mapOf("routine" to "meeting")

            lower.contains("driving") || lower.contains("ड्राइव") ->
                "run_routine" to mapOf("routine" to "driving")

            lower.contains("sms") || lower.contains("मैसेज पढ़") ->
                "read_sms" to mapOf("limit" to 5)

            lower.contains("shortcut") || lower.contains("शॉर्टकट") ->
                "list_shortcuts" to emptyMap()

            lower.contains("memory") || lower.contains("मेमोरी") || lower.contains("क्या याद") ->
                "recall_facts" to emptyMap()

            lower.contains("sensor") || lower.contains("सेंसर") ->
                "read_device_sensors" to emptyMap()

            lower.contains("sos") ->
                "torch_sos" to emptyMap()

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

            lower.contains("quantum") || lower.contains("coherence") || lower.contains("क्वांटम") ->
                "get_quantum_brain_status" to emptyMap()

            lower.contains("self heal") || lower.contains("self-heal") || lower.contains("हील") || lower.contains("repair") ->
                "run_brain_self_heal" to emptyMap()

            lower.contains("active task") || lower.contains("टास्क") ->
                "list_active_tasks" to emptyMap()

            else -> null to emptyMap()
        }

        return toolName?.let { it to params }
    }

    companion object {
        private const val OFFLINE_CALC_HTML = """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{margin:0;background:#0b1120;color:#fff;font-family:sans-serif;display:flex;justify-content:center;align-items:center;height:100vh}.calc{width:92%;max-width:340px;background:#131c31;padding:18px;border-radius:20px;box-shadow:0 10px 30px rgba(0,0,0,.5)}#disp{width:100%;box-sizing:border-box;background:#0b1120;color:#38bdf8;border:none;border-radius:12px;padding:16px;font-size:28px;text-align:right;margin-bottom:14px}.grid{display:grid;grid-template-columns:repeat(4,1fr);gap:10px}button{padding:16px;font-size:20px;border:none;border-radius:14px;background:#1e293b;color:#fff;font-weight:bold}button.op{background:#38bdf8;color:#06202e}button.eq{background:#34d399;color:#06202e;grid-column:span 2}</style></head><body><div class="calc"><input id="disp" readonly value="0"><div class="grid"><button onclick="clr()">C</button><button onclick="add('/')">/</button><button onclick="add('*')">×</button><button onclick="back()">⌫</button><button onclick="add('7')">7</button><button onclick="add('8')">8</button><button onclick="add('9')">9</button><button class="op" onclick="add('-')">-</button><button onclick="add('4')">4</button><button onclick="add('5')">5</button><button onclick="add('6')">6</button><button class="op" onclick="add('+')">+</button><button onclick="add('1')">1</button><button onclick="add('2')">2</button><button onclick="add('3')">3</button><button onclick="add('.')">.</button><button onclick="add('0')">0</button><button class="eq" onclick="eq()">=</button></div></div><script>let d=document.getElementById('disp');function add(v){d.value=d.value==='0'?v:d.value+v}function clr(){d.value='0'}function back(){d.value=d.value.length>1?d.value.slice(0,-1):'0'}function eq(){try{d.value=eval(d.value)}catch{d.value='Error'}}</script></body></html>"""
    }
}
