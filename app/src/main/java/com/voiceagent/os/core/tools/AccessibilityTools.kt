package com.voiceagent.os.core.tools

import android.accessibilityservice.AccessibilityService
import android.content.Context
import com.voiceagent.os.core.accessibility.AgentAccessibilityService

private fun requireService(): AgentAccessibilityService? = AgentAccessibilityService.instance

private const val NOT_ENABLED_MSG =
    "Accessibility Service चालू नहीं है। कृपया 'अनुमति केंद्र' में जाकर AURA AI की Accessibility चालू करें।"

class ReadScreenTool : AgentTool {
    override val name = "read_screen"
    override val description = "Reads visible buttons, inputs, and text currently on the phone screen."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val elements = svc.readScreenText()
        return if (elements.isEmpty()) {
            ToolResult(true, "स्क्रीन पर कोई पढ़ने योग्य टेक्स्ट नहीं मिला।")
        } else {
            ToolResult(true, "स्क्रीन पर दिख रहा है: ${elements.joinToString(" | ")}")
        }
    }
}

class TapScreenTextTool : AgentTool {
    override val name = "tap_screen_text"
    override val description = "Finds a button or text on the current screen and taps it."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("text", "string", "Visible button or label text to tap", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val text = (params["text"] as? String).orEmpty().trim()
        if (text.isBlank()) return ToolResult(false, "टैप करने के लिए बटन का नाम बताएं।")
        val ok = svc.tapByText(text)
        return if (ok) {
            ToolResult(true, "'$text' पर टैप कर दिया गया है।")
        } else {
            ToolResult(false, "स्क्रीन पर '$text' नहीं मिला।")
        }
    }
}

class TypeOnScreenTool : AgentTool {
    override val name = "type_on_screen"
    override val description = "Types text into the active or specified input field on screen."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("text", "string", "Text to type", required = true),
        ToolParameter("target_field", "string", "Optional label/hint of the input box", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val text = (params["text"] as? String).orEmpty()
        val targetField = params["target_field"] as? String
        val ok = svc.typeText(text, targetField)
        return if (ok) {
            ToolResult(true, "स्क्रीन पर \"$text\" टाइप कर दिया गया है।")
        } else {
            ToolResult(false, "स्क्रीन पर कोई टाइप करने वाला बॉक्स नहीं मिला।")
        }
    }
}

class ScrollScreenTool : AgentTool {
    override val name = "scroll_screen"
    override val description = "Scrolls the current screen up or down."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("direction", "string", "up or down", required = true, enumValues = listOf("up", "down"))
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val dir = (params["direction"] as? String)?.lowercase() ?: "down"
        val ok = svc.scrollScreen(dir)
        return if (ok) {
            ToolResult(true, if (dir == "up") "स्क्रीन ऊपर स्क्रॉल की गई।" else "स्क्रीन नीचे स्क्रॉल की गई।")
        } else {
            ToolResult(false, "स्क्रॉल नहीं हो सका।")
        }
    }
}

class PressBackTool : AgentTool {
    override val name = "press_back"
    override val description = "Presses the Android system Back button."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        return ToolResult(true, "Back बटन दबाया गया।")
    }
}

class PressHomeTool : AgentTool {
    override val name = "press_home"
    override val description = "Presses the Android system Home button."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        return ToolResult(true, "Home स्क्रीन पर आ गए हैं।")
    }
}

class OpenRecentsTool : AgentTool {
    override val name = "open_recents"
    override val description = "Opens the Android Recent Apps switcher."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
        return ToolResult(true, "रीसेंट ऐप्स खोले गए।")
    }
}

class OpenNotificationsPanelTool : AgentTool {
    override val name = "open_notifications_panel"
    override val description = "Pulls down the Android notification shade."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        return ToolResult(true, "नोटिफिकेशन पैनल खोला गया।")
    }
}

class TakeScreenshotTool : AgentTool {
    override val name = "take_screenshot"
    override val description = "Takes a screenshot of the current phone screen."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val ok = svc.takeScreenshotAction()
        return if (ok) {
            ToolResult(true, "स्क्रीनशॉट ले लिया गया है।")
        } else {
            ToolResult(false, "इस Android वर्ज़न पर ऑटो-स्क्रीनशॉट समर्थित नहीं है।")
        }
    }
}

class TapCoordinatesTool : AgentTool {
    override val name = "tap_coordinates"
    override val description = "Taps an exact (x, y) coordinate on screen obtained from read_screen."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("x", "integer", "X pixel coordinate", required = true),
        ToolParameter("y", "integer", "Y pixel coordinate", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val x = (params["x"] as? Number)?.toFloat() ?: return ToolResult(false, "X कोऑर्डिनेट बताएं।")
        val y = (params["y"] as? Number)?.toFloat() ?: return ToolResult(false, "Y कोऑर्डिनेट बताएं।")
        val ok = svc.tapAt(x, y)
        return if (ok) ToolResult(true, "स्क्रीन पर (${x.toInt()}, ${y.toInt()}) पर टैप किया गया।")
        else ToolResult(false, "टैप नहीं हो सका।")
    }
}

class SwipeScreenTool : AgentTool {
    override val name = "swipe_screen"
    override val description = "Swipes on screen from (start_x, start_y) to (end_x, end_y)."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("start_x", "integer", "Start X coordinate", required = true),
        ToolParameter("start_y", "integer", "Start Y coordinate", required = true),
        ToolParameter("end_x", "integer", "End X coordinate", required = true),
        ToolParameter("end_y", "integer", "End Y coordinate", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val sx = (params["start_x"] as? Number)?.toFloat() ?: 500f
        val sy = (params["start_y"] as? Number)?.toFloat() ?: 1200f
        val ex = (params["end_x"] as? Number)?.toFloat() ?: 500f
        val ey = (params["end_y"] as? Number)?.toFloat() ?: 400f
        val ok = svc.swipe(sx, sy, ex, ey)
        return if (ok) ToolResult(true, "स्क्रीन स्वाइप की गई।") else ToolResult(false, "स्वाइप नहीं हो सका।")
    }
}

class LongPressTextTool : AgentTool {
    override val name = "long_press_text"
    override val description = "Finds a visible element by text and performs a long press on it."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("text", "string", "Visible label or text to long-press", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val text = (params["text"] as? String).orEmpty().trim()
        if (text.isBlank()) return ToolResult(false, "टेक्स्ट बताएं।")
        val ok = svc.longPressByText(text)
        return if (ok) ToolResult(true, "'$text' पर लॉन्ग-प्रेस किया गया।")
        else ToolResult(false, "'$text' नहीं मिला।")
    }
}

class OpenQuickSettingsTool : AgentTool {
    override val name = "open_quick_settings"
    override val description = "Opens Android Quick Settings tiles panel."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        return ToolResult(true, "Quick Settings पैनल खोला गया।")
    }
}

class LockScreenTool : AgentTool {
    override val name = "lock_screen"
    override val description = "Locks the phone screen immediately."
    override val category = ToolCategory.AUTOMATION
    override val requiresConfirmation = true

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val svc = requireService() ?: return ToolResult(false, NOT_ENABLED_MSG)
        val ok = svc.lockScreenAction()
        return if (ok) ToolResult(true, "स्क्रीन लॉक कर दी गई है।")
        else ToolResult(false, "स्क्रीन लॉक नहीं हो सकी।")
    }
}
