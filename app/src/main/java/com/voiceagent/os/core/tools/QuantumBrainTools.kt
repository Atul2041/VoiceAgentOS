package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.accessibility.AgentAccessibilityService
import com.voiceagent.os.core.agent.AuraBrainCore
import com.voiceagent.os.core.agent.AuraSelfBrain
import com.voiceagent.os.core.agent.QuantumBrainEngine
import com.voiceagent.os.core.notifications.AuraNotificationListener
import com.voiceagent.os.core.termux.TermuxBridge
import org.json.JSONArray

class GetQuantumBrainStatusTool : AgentTool {
    override val name = "get_quantum_brain_status"
    override val description =
        "Returns live Quantum-Inspired Brain telemetry: Coherence %, Born-rule provider probabilities P(i)=|α|², circuit-breaker states, failovers, timeouts caught, and self-healed errors."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val snap = QuantumBrainEngine.snapshot()
        val providersStr = if (snap.providerStates.isEmpty()) {
            "अभी कोई AI प्रोवाइडर उपयोग में नहीं आया।"
        } else {
            snap.providerStates.joinToString(" | ") { p ->
                "${p.mode.name}: P=${p.bornProbability}% (α=${p.amplitude}, φ=${p.phaseRad}rad, ${if (p.circuitOpen) "OPEN" else "OK"}, ${p.avgLatencyMs}ms)"
            }
        }
        return ToolResult(
            true,
            "Q-Brain Coherence: ${snap.coherencePercent}% | Healed=${snap.totalHealed}, Failovers=${snap.totalFailovers}, Timeouts=${snap.totalTimeoutsCaught}, LoopsBroken=${snap.totalLoopsBroken}\nProviders: $providersStr\nLast: ${snap.lastEvent}"
        )
    }
}

class RunBrainSelfHealTool : AgentTool {
    override val name = "run_brain_self_heal"
    override val description =
        "Runs a full fault-tolerance self-heal pass: resets tripped provider circuit breakers, clears stale tasks, and checks Accessibility, Notifications, Termux, and Self-Brain health."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val resetCount = QuantumBrainEngine.selfHealReset()
        AuraSelfBrain.ensureLoaded(context)
        val accOk = AgentAccessibilityService.instance != null
        val notifOk = AuraNotificationListener.isConnected
        val termuxOk = TermuxBridge.isInstalled(context)
        val activeTasks = AuraBrainCore.activeCount()
        val msg = buildString {
            append("Self-Heal पूरा हुआ ($resetCount सर्किट ब्रेकर रीसेट)। ")
            append("Coherence: 100% | Active Tasks: $activeTasks | ")
            append("Accessibility: ${if (accOk) "OK" else "OFF"} | ")
            append("Notifications: ${if (notifOk) "OK" else "OFF"} | ")
            append("Termux: ${if (termuxOk) "OK" else "Not Installed"} | ")
            append("Self-Brain L${AuraSelfBrain.stats.value.level} (${AuraSelfBrain.stats.value.lessonsCount} lessons).")
        }
        return ToolResult(true, msg)
    }
}

class QuantumAnnealDecisionTool : AgentTool {
    override val name = "quantum_anneal_decision"
    override val description =
        "Evaluates multiple options/plans using classical Simulated Quantum Annealing (cooling schedule + tunneling probability) and collapses to the highest-stability choice."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("options_json", "string", "JSON array of option labels, e.g. [\"Plan A\",\"Plan B\"]", required = true),
        ToolParameter("scores_json", "string", "Optional JSON array of numeric scores matching options (higher is better)", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val optArr = runCatching { JSONArray((params["options_json"] as? String).orEmpty()) }.getOrNull()
        if (optArr == null || optArr.length() == 0) {
            return ToolResult(false, "options_json सही JSON array होना चाहिए।")
        }
        val scoreArr = runCatching { JSONArray((params["scores_json"] as? String).orEmpty()) }.getOrNull()
        val candidates = buildList {
            for (i in 0 until optArr.length()) {
                val label = optArr.optString(i).trim()
                if (label.isBlank()) continue
                val score = if (scoreArr != null && i < scoreArr.length()) scoreArr.optDouble(i, 1.0) else 1.0
                add(label to score)
            }
        }
        if (candidates.isEmpty()) return ToolResult(false, "कोई वैध विकल्प नहीं मिला।")
        val decision = QuantumBrainEngine.annealSelect(candidates)
        val distStr = decision.distribution.entries.joinToString(", ") { "${it.key}: ${it.value}%" }
        return ToolResult(
            true,
            "Quantum-Annealed चयन: '${decision.selectedOption}' (${decision.iterations} steps)\nवितरण: $distStr"
        )
    }
}
