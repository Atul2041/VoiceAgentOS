package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.agent.AuraBrainCore
import org.json.JSONArray
import org.json.JSONObject

private fun parseToolSpecList(jsonArrayStr: String): List<Pair<String, Map<String, Any?>>> {
    val arr = runCatching { JSONArray(jsonArrayStr) }.getOrNull() ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("tool").ifBlank { obj.optString("name") }.trim()
            if (name.isBlank()) continue
            val argsObj = obj.optJSONObject("args") ?: obj.optJSONObject("params") ?: JSONObject()
            val map = mutableMapOf<String, Any?>()
            argsObj.keys().forEach { k -> map[k] = argsObj.opt(k) }
            add(name to map)
        }
    }
}

class RunParallelTasksTool : AgentTool {
    override val name = "run_parallel_tasks"
    override val description =
        "Super-Brain Multitasking: Executes multiple independent phone/research/utility tools SIMULTANEOUSLY in parallel. Pass tasks_json as a JSON array like [{\"tool\":\"toggle_torch\",\"args\":{\"enable\":true}},{\"tool\":\"get_battery_info\",\"args\":{}}]."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("tasks_json", "string", "JSON array of {tool, args} objects to run in parallel", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val raw = (params["tasks_json"] as? String).orEmpty().trim()
        val specs = parseToolSpecList(raw)
        if (specs.isEmpty()) return ToolResult(false, "tasks_json सही JSON array होना चाहिए।")
        val results = AuraBrainCore.executeParallelTools(context, specs)
        return ToolResult(true, "एक साथ ${specs.size} काम पूरे हुए:\n${results.joinToString("\n")}")
    }
}

class RunPhoneWorkflowTool : AgentTool {
    override val name = "run_phone_workflow"
    override val description =
        "Autonomous Screen + Phone Workflow: Chains multiple ordered actions (e.g. open_app -> read_screen -> tap_screen_text -> type_on_screen) with a short delay between steps."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("workflow_name", "string", "Short workflow title", required = true),
        ToolParameter("steps_json", "string", "Ordered JSON array of {tool, args} objects", required = true),
        ToolParameter("delay_ms", "integer", "Delay between steps in ms (default 800)", required = false),
        ToolParameter("continue_on_error", "boolean", "If true, continue workflow steps even if one step fails", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val wfName = (params["workflow_name"] as? String).orEmpty().ifBlank { "Automation" }
        val steps = parseToolSpecList((params["steps_json"] as? String).orEmpty())
        val delayMs = ((params["delay_ms"] as? Number)?.toLong() ?: 800L).coerceIn(150L, 4000L)
        val continueOnErr = params["continue_on_error"] as? Boolean ?: false
        if (steps.isEmpty()) return ToolResult(false, "steps_json खाली या अमान्य है।")
        val logs = AuraBrainCore.executeWorkflow(context, wfName, steps, delayMs, continueOnErr)
        return ToolResult(true, "वर्कफ़्लो '$wfName' परिणाम:\n${logs.joinToString("\n")}")
    }
}

class ListActiveTasksTool : AgentTool {
    override val name = "list_active_tasks"
    override val description = "Lists active and recent background multitasking jobs inside AURA Brain Core."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val list = AuraBrainCore.tasks.value.take(8)
        if (list.isEmpty()) return ToolResult(true, "Brain Core में अभी कोई बैकग्राउंड काम नहीं चल रहा है।")
        val summary = list.joinToString(" | ") { "[${it.status.label}] ${it.title}" }
        return ToolResult(true, "Brain Core टास्क्स (${AuraBrainCore.activeCount()} सक्रिय): $summary")
    }
}

class CancelAllTasksTool : AgentTool {
    override val name = "cancel_all_tasks"
    override val description = "Cancels all currently running background tasks in AURA Brain Core."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val active = AuraBrainCore.activeCount()
        AuraBrainCore.cancelAll()
        return ToolResult(true, if (active > 0) "$active सक्रिय बैकग्राउंड टास्क रोक दिए गए।" else "कोई सक्रिय टास्क नहीं था।")
    }
}
