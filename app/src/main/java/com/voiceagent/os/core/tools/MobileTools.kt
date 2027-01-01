package com.voiceagent.os.core.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GetDateTimeTool : AgentTool {
    override val name = "get_current_time_date"
    override val description = "Returns current local time, day of week, and date."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateFmt = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("hi", "IN")).format(now)
        return ToolResult(
            success = true,
            message = "अभी समय $timeFmt है, और आज $dateFmt है।",
            data = mapOf("time" to timeFmt, "date" to dateFmt)
        )
    }
}

class OpenAppTool : AgentTool {
    override val name = "open_app"
    override val description = "Opens an installed mobile app by name (e.g. YouTube, WhatsApp, Chrome, Maps, Settings, Calculator)."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Name of the app to open", required = true)
    )

    private val knownPackages = mapOf(
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "chrome" to "com.android.chrome",
        "maps" to "com.google.android.apps.maps",
        "gmail" to "com.google.android.gm",
        "instagram" to "com.instagram.android",
        "telegram" to "org.telegram.messenger",
        "spotify" to "com.spotify.music",
        "calculator" to "com.google.android.calculator",
        "calendar" to "com.google.android.calendar",
        "play store" to "com.android.vending"
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["app_name"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "कृपया ऐप का नाम बताएं।")

        val lower = query.lowercase()
        if (lower.contains("setting")) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return ToolResult(true, "Settings खोल दी गई है।")
        }

        val pm = context.packageManager
        val matchedPkg = knownPackages.entries.firstOrNull { lower.contains(it.key) }?.value
            ?: pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .firstOrNull { appInfo ->
                    pm.getApplicationLabel(appInfo).toString().contains(query, ignoreCase = true)
                }?.packageName

        if (matchedPkg != null) {
            val launchIntent = pm.getLaunchIntentForPackage(matchedPkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return ToolResult(true, "$query खोल दिया गया है।")
            }
        }
        return ToolResult(false, "ऐप '$query' फ़ोन में नहीं मिला।")
    }
}

class SearchWebTool : AgentTool {
    override val name = "search_web"
    override val description = "Searches Google or opens a website URL in the browser."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("query", "string", "Search query or URL", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["query"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "कृपया खोजने के लिए कुछ बताएं।")

        val url = if (query.startsWith("http://") || query.startsWith("https://")) {
            query
        } else {
            "https://www.google.com/search?q=${Uri.encode(query)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ToolResult(true, "ब्राउज़र में '$query' खोला गया है।")
    }
}

class SetAlarmTool : AgentTool {
    override val name = "set_alarm"
    override val description = "Sets an alarm on the phone for a specific hour and minute (24-hour format)."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("hour", "integer", "Hour in 24-hour format (0-23)", required = true),
        ToolParameter("minute", "integer", "Minute (0-59)", required = true),
        ToolParameter("label", "string", "Optional alarm label", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val hour = (params["hour"] as? Number)?.toInt() ?: return ToolResult(false, "सही समय (hour) बताएं।")
        val minute = (params["minute"] as? Number)?.toInt() ?: 0
        val label = (params["label"] as? String) ?: "VoiceAgent Alarm"

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ToolResult(true, "${hour}:${minute.toString().padStart(2, '0')} का अलार्म लगा दिया गया है।")
        } catch (e: Exception) {
            ToolResult(false, "अलार्म सेट नहीं हो सका: ${e.localizedMessage}")
        }
    }
}

class SetTimerTool : AgentTool {
    override val name = "set_timer"
    override val description = "Starts a countdown timer for a given number of seconds."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("seconds", "integer", "Duration in seconds", required = true),
        ToolParameter("label", "string", "Optional timer label", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val seconds = (params["seconds"] as? Number)?.toInt() ?: return ToolResult(false, "टाइमर के सेकंड बताएं।")
        val label = (params["label"] as? String) ?: "VoiceAgent Timer"
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ToolResult(true, "$seconds सेकंड का टाइमर शुरू कर दिया गया है।")
        } catch (e: Exception) {
            ToolResult(false, "टाइमर शुरू नहीं हो सका: ${e.localizedMessage}")
        }
    }
}

class OpenCameraTool : AgentTool {
    override val name = "open_camera"
    override val description = "Opens the phone camera app."
    override val category = ToolCategory.MEDIA

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ToolResult(true, "कैमरा खोल दिया गया है।")
        } catch (e: Exception) {
            ToolResult(false, "कैमरा नहीं खुल सका: ${e.localizedMessage}")
        }
    }
}

class MakeCallTool : AgentTool {
    override val name = "make_call"
    override val description = "Calls a phone number or contact name."
    override val category = ToolCategory.COMMUNICATION
    override val requiresConfirmation: Boolean = true
    override val parameters = listOf(
        ToolParameter("target", "string", "Contact name or phone number to call", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val target = (params["target"] as? String).orEmpty().trim()
        if (target.isBlank()) return ToolResult(false, "कॉल करने के लिए नाम या नंबर बताएं।")

        val phoneNumber = if (target.any { it.isDigit() } && target.count { it.isDigit() } >= 5) {
            target
        } else {
            findContactPhone(context, target) ?: return ToolResult(false, "कॉन्टैक्ट '$target' का नंबर नहीं मिला।")
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(phoneNumber)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ToolResult(true, "$target ($phoneNumber) पर कॉल लगाया जा रहा है।")
    }

    private fun findContactPhone(context: Context, name: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        )
        cursor?.use {
            if (it.moveToFirst()) {
                return it.getString(1)
            }
        }
        return null
    }
}

class ComposeMessageTool : AgentTool {
    override val name = "compose_message"
    override val description = "Opens SMS or WhatsApp compose screen with a pre-filled message."
    override val category = ToolCategory.COMMUNICATION
    override val requiresConfirmation: Boolean = true
    override val parameters = listOf(
        ToolParameter("recipient", "string", "Phone number or recipient", required = false),
        ToolParameter("message", "string", "Message text to compose", required = true),
        ToolParameter("channel", "string", "sms or whatsapp", required = false, enumValues = listOf("sms", "whatsapp"))
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val message = (params["message"] as? String).orEmpty().trim()
        val recipient = (params["recipient"] as? String).orEmpty().trim()
        val channel = (params["channel"] as? String)?.lowercase() ?: "sms"

        return if (channel == "whatsapp") {
            val cleanDigits = recipient.filter { it.isDigit() }
            val url = if (cleanDigits.isNotBlank()) {
                "https://wa.me/$cleanDigits?text=${Uri.encode(message)}"
            } else {
                "https://wa.me/?text=${Uri.encode(message)}"
            }
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ToolResult(true, "WhatsApp मैसेज तैयार करके खोल दिया गया है।")
        } else {
            val uri = Uri.parse("smsto:${Uri.encode(recipient)}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ToolResult(true, "SMS ऐप में मैसेज तैयार करके खोल दिया गया है।")
        }
    }
}

class SetRingerModeTool : AgentTool {
    override val name = "set_ringer_mode"
    override val description = "Changes phone ringer mode to normal or vibrate."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("mode", "string", "normal or vibrate", required = true, enumValues = listOf("normal", "vibrate"))
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val mode = (params["mode"] as? String)?.lowercase() ?: "normal"
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return try {
            audioManager.ringerMode = if (mode == "vibrate") {
                AudioManager.RINGER_MODE_VIBRATE
            } else {
                AudioManager.RINGER_MODE_NORMAL
            }
            ToolResult(
                true,
                if (mode == "vibrate") "फ़ोन वाइब्रेट मोड पर कर दिया गया है।" else "फ़ोन नॉर्मल रिंगर मोड पर कर दिया गया है।"
            )
        } catch (e: Exception) {
            ToolResult(false, "रिंगर मोड बदलने में त्रुटि: ${e.localizedMessage}")
        }
    }
}

class OpenSystemSettingsTool : AgentTool {
    override val name = "open_system_settings"
    override val description = "Opens specific Android settings pages like wifi, bluetooth, display, sound, or battery."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter(
            "section",
            "string",
            "Settings section: wifi, bluetooth, display, sound, battery, or general",
            required = true,
            enumValues = listOf("wifi", "bluetooth", "display", "sound", "battery", "general")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val section = (params["section"] as? String)?.lowercase() ?: "general"
        val action = when (section) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            else -> Settings.ACTION_SETTINGS
        }
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ToolResult(true, "$section सेटिंग्स खोल दी गई हैं।")
    }
}
