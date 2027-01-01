package com.voiceagent.os.core.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

class FindContactTool : AgentTool {
    override val name = "find_contact"
    override val description = "Searches phone contacts by name and returns matching phone numbers."
    override val category = ToolCategory.COMMUNICATION
    override val parameters = listOf(
        ToolParameter("name", "string", "Contact name to search", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["name"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "खोजने के लिए नाम बताएं।")
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return ToolResult(false, "कॉन्टैक्ट्स पढ़ने की अनुमति नहीं मिली है।")
        }

        val matches = mutableListOf<String>()
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$query%"),
            null
        )
        cursor?.use {
            while (it.moveToNext() && matches.size < 5) {
                matches.add("${it.getString(0)}: ${it.getString(1)}")
            }
        }
        return if (matches.isEmpty()) {
            ToolResult(false, "कॉन्टैक्ट '$query' नहीं मिला।")
        } else {
            ToolResult(true, "मिले हुए कॉन्टैक्ट्स: ${matches.joinToString("; ")}")
        }
    }
}

class DialNumberTool : AgentTool {
    override val name = "dial_number"
    override val description = "Opens the phone dialer with a given number without immediately calling."
    override val category = ToolCategory.COMMUNICATION
    override val parameters = listOf(
        ToolParameter("number", "string", "Phone number to dial", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val num = (params["number"] as? String).orEmpty().trim()
        if (num.isBlank()) return ToolResult(false, "डायल करने के लिए नंबर बताएं।")
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(num)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ToolResult(true, "डायलर में $num भर दिया गया है।")
    }
}

class SendEmailTool : AgentTool {
    override val name = "send_email"
    override val description = "Opens email app with recipient, subject, and body pre-filled."
    override val category = ToolCategory.COMMUNICATION
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("to", "string", "Recipient email address", required = false),
        ToolParameter("subject", "string", "Email subject", required = true),
        ToolParameter("body", "string", "Email body text", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val to = (params["to"] as? String).orEmpty().trim()
        val subject = (params["subject"] as? String).orEmpty()
        val body = (params["body"] as? String).orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(to)}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ToolResult(true, "ईमेल ऐप तैयार करके खोल दिया गया है।")
        } catch (e: Exception) {
            ToolResult(false, "ईमेल ऐप नहीं खुला: ${e.localizedMessage}")
        }
    }
}

class AddCalendarEventTool : AgentTool {
    override val name = "add_calendar_event"
    override val description = "Opens Calendar to create an event with title and optional description."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("title", "string", "Event title", required = true),
        ToolParameter("description", "string", "Event notes", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val title = (params["title"] as? String).orEmpty().ifBlank { "VoiceAgent Event" }
        val desc = (params["description"] as? String).orEmpty()
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, desc)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ToolResult(true, "कैलेंडर में '$title' इवेंट तैयार किया गया है।")
    }
}

private object QuickNotesStore {
    private const val PREFS = "voiceagent_notes"
    private const val KEY = "notes_json"

    fun load(context: Context): MutableList<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return MutableList(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }.toMutableList()
    }

    fun save(context: Context, notes: List<String>) {
        val arr = JSONArray(notes)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}

class CreateQuickNoteTool : AgentTool {
    override val name = "create_quick_note"
    override val description = "Saves a quick text note inside VoiceAgent OS."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("note", "string", "Note text to save", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val note = (params["note"] as? String).orEmpty().trim()
        if (note.isBlank()) return ToolResult(false, "नोट में लिखने के लिए कुछ बताएं।")
        val notes = QuickNotesStore.load(context)
        notes.add(0, note)
        QuickNotesStore.save(context, notes)
        return ToolResult(true, "नोट सेव हो गया है: \"$note\"")
    }
}

class ListQuickNotesTool : AgentTool {
    override val name = "list_notes"
    override val description = "Reads all saved quick notes."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val notes = QuickNotesStore.load(context)
        return if (notes.isEmpty()) {
            ToolResult(true, "अभी कोई नोट सेव नहीं है।")
        } else {
            val formatted = notes.take(8).mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString(" | ")
            ToolResult(true, "आपके नोट्स (${notes.size}): $formatted")
        }
    }
}

class DeleteQuickNoteTool : AgentTool {
    override val name = "delete_note"
    override val description = "Deletes a saved note by 1-based index or clears all notes."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("index", "integer", "1-based note index (or 0 to clear all)", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val idx = (params["index"] as? Number)?.toInt() ?: return ToolResult(false, "नोट नंबर बताएं।")
        val notes = QuickNotesStore.load(context)
        if (idx == 0) {
            QuickNotesStore.save(context, emptyList())
            return ToolResult(true, "सभी नोट्स डिलीट कर दिए गए हैं।")
        }
        val zeroIdx = idx - 1
        if (zeroIdx !in notes.indices) {
            return ToolResult(false, "नोट #$idx नहीं मिला।")
        }
        val removed = notes.removeAt(zeroIdx)
        QuickNotesStore.save(context, notes)
        return ToolResult(true, "नोट '$removed' डिलीट हो गया।")
    }
}

class ShareTextTool : AgentTool {
    override val name = "share_text"
    override val description = "Opens Android Share Sheet to share any text or message to another app."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("text", "string", "Text to share", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val text = (params["text"] as? String).orEmpty().trim()
        if (text.isBlank()) return ToolResult(false, "शेयर करने के लिए टेक्स्ट बताएं।")
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val chooser = Intent.createChooser(sendIntent, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        return ToolResult(true, "शेयर मेनू खोल दिया गया है।")
    }
}
