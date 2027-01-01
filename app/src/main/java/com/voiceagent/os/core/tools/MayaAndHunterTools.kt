package com.voiceagent.os.core.tools

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.voiceagent.os.core.agent.AuraRagStore
import com.voiceagent.os.core.agent.CustomShortcutsStore

class ReadSmsTool : AgentTool {
    override val name = "read_sms"
    override val description = "Reads the latest incoming SMS messages from the phone inbox."
    override val category = ToolCategory.COMMUNICATION
    override val parameters = listOf(
        ToolParameter("limit", "integer", "Number of recent SMS to read (default 5)", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return ToolResult(false, "SMS पढ़ने की अनुमति नहीं मिली है। कृपया 'अनुमति केंद्र' में जाकर अनुमति दें।")
        }
        val limit = ((params["limit"] as? Number)?.toInt() ?: 5).coerceIn(1, 15)
        val list = mutableListOf<String>()
        val cursor = context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            arrayOf("address", "body"),
            null,
            null,
            "date DESC"
        )
        cursor?.use {
            while (it.moveToNext() && list.size < limit) {
                val sender = it.getString(0) ?: "Unknown"
                val body = it.getString(1)?.replace("\n", " ")?.take(120) ?: ""
                list.add("$sender: $body")
            }
        }
        return if (list.isEmpty()) {
            ToolResult(true, "इनबॉक्स में कोई नया SMS नहीं मिला।")
        } else {
            ToolResult(true, "ताज़ा SMS (${list.size}): ${list.joinToString(" | ")}")
        }
    }
}

class SendSmsDirectTool : AgentTool {
    override val name = "send_sms_direct"
    override val description = "Sends an SMS message directly to a phone number."
    override val category = ToolCategory.COMMUNICATION
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("phone_number", "string", "Recipient phone number", required = true),
        ToolParameter("message", "string", "SMS text message", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return ToolResult(false, "SMS भेजने की अनुमति नहीं मिली है। कृपया 'अनुमति केंद्र' में जाकर अनुमति दें।")
        }
        val phone = (params["phone_number"] as? String).orEmpty().trim()
        val msg = (params["message"] as? String).orEmpty().trim()
        if (phone.isBlank() || msg.isBlank()) {
            return ToolResult(false, "नंबर और मैसेज दोनों बताएं।")
        }
        return try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(msg)
            smsManager.sendMultipartTextMessage(phone, null, parts, null, null)
            ToolResult(true, "$phone पर SMS सफलतापूर्वक भेज दिया गया है।")
        } catch (e: Exception) {
            ToolResult(false, "SMS भेजने में त्रुटि: ${e.localizedMessage}")
        }
    }
}

class CreateShortcutTool : AgentTool {
    override val name = "create_shortcut"
    override val description = "Creates a custom voice shortcut that maps a trigger phrase to a full command."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("trigger", "string", "Short voice trigger phrase", required = true),
        ToolParameter("action_command", "string", "Command to execute when triggered", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val trigger = (params["trigger"] as? String).orEmpty().trim()
        val action = (params["action_command"] as? String).orEmpty().trim()
        if (trigger.isBlank() || action.isBlank()) {
            return ToolResult(false, "शॉर्टकट नाम और कमांड दोनों बताएं।")
        }
        CustomShortcutsStore.addShortcut(context, trigger, action)
        return ToolResult(true, "कस्टम शॉर्टकट सेव हो गया: '$trigger' → '$action'")
    }
}

class ListShortcutsTool : AgentTool {
    override val name = "list_shortcuts"
    override val description = "Lists all saved custom voice shortcuts."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val list = CustomShortcutsStore.loadAll(context)
        return if (list.isEmpty()) {
            ToolResult(true, "अभी कोई कस्टम वॉइस शॉर्टकट नहीं बना है।")
        } else {
            ToolResult(true, "शॉर्टकट्स (${list.size}): ${list.joinToString(" | ") { "${it.trigger} → ${it.actionCommand}" }}")
        }
    }
}

class DeleteShortcutTool : AgentTool {
    override val name = "delete_shortcut"
    override val description = "Deletes a custom voice shortcut by its trigger phrase."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("trigger", "string", "Trigger phrase to delete", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val trigger = (params["trigger"] as? String).orEmpty().trim()
        val ok = CustomShortcutsStore.removeShortcut(context, trigger)
        return if (ok) ToolResult(true, "शॉर्टकट '$trigger' हटा दिया गया।")
        else ToolResult(false, "शॉर्टकट '$trigger' नहीं मिला।")
    }
}

class SaveKnowledgeDocTool : AgentTool {
    override val name = "save_knowledge_doc"
    override val description = "Saves a document, script, or reference note into AURA RAG knowledge base."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("title", "string", "Document title", required = true),
        ToolParameter("content", "string", "Document text content", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val title = (params["title"] as? String).orEmpty().trim()
        val content = (params["content"] as? String).orEmpty().trim()
        if (title.isBlank() || content.isBlank()) return ToolResult(false, "टाइटल और जानकारी दोनों बताएं।")
        AuraRagStore.saveDoc(context, title, content)
        return ToolResult(true, "ज्ञान आधार (RAG) में '$title' सेव कर दिया गया है।")
    }
}

class SearchKnowledgeTool : AgentTool {
    override val name = "search_knowledge"
    override val description = "Searches AURA RAG knowledge base for saved documents and answers."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("query", "string", "Search query", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["query"] as? String).orEmpty().trim()
        val hits = AuraRagStore.searchRelevant(context, query)
        return if (hits.isEmpty()) {
            ToolResult(true, "'$query' से जुड़ी कोई जानकारी RAG में नहीं मिली।")
        } else {
            val out = hits.joinToString(" | ") { "[${it.title}]: ${it.content}" }
            ToolResult(true, "RAG से मिली जानकारी: $out")
        }
    }
}

class ListKnowledgeDocsTool : AgentTool {
    override val name = "list_knowledge_docs"
    override val description = "Lists all document titles stored in AURA RAG knowledge base."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val docs = AuraRagStore.listDocs(context)
        return if (docs.isEmpty()) {
            ToolResult(true, "RAG ज्ञान आधार अभी खाली है।")
        } else {
            ToolResult(true, "RAG डॉक्यूमेंट्स (${docs.size}): ${docs.joinToString(", ") { it.title }}")
        }
    }
}
