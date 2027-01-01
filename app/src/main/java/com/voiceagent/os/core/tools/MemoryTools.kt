package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.agent.AgentMemoryStore

class RememberFactTool : AgentTool {
    override val name = "remember_fact"
    override val description = "Saves an important personal fact, preference, or detail about the user into long-term memory."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("fact", "string", "Fact to remember about the user", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val fact = (params["fact"] as? String).orEmpty().trim()
        if (fact.isBlank()) return ToolResult(false, "याद रखने के लिए बात बताएं।")
        AgentMemoryStore.addFact(context, fact)
        return ToolResult(true, "मैंने याद रख लिया है: \"$fact\"")
    }
}

class RecallFactsTool : AgentTool {
    override val name = "recall_facts"
    override val description = "Retrieves all facts remembered about the user from long-term memory."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val facts = AgentMemoryStore.getFacts(context)
        return if (facts.isEmpty()) {
            ToolResult(true, "मेरी मेमोरी में अभी कोई जानकारी सेव नहीं है।")
        } else {
            val formatted = facts.mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString(" | ")
            ToolResult(true, "मुझे याद है (${facts.size}): $formatted")
        }
    }
}

class ClearMemoryTool : AgentTool {
    override val name = "clear_memory"
    override val description = "Clears all saved long-term user memory facts."
    override val category = ToolCategory.UTILITY
    override val requiresConfirmation = true

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        AgentMemoryStore.clearAll(context)
        return ToolResult(true, "AURA AI की पूरी लॉन्ग-टर्म मेमोरी साफ़ कर दी गई है।")
    }
}
