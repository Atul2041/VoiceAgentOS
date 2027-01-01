package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.agent.ActivityCategory
import com.voiceagent.os.core.agent.ActivityLogStore
import com.voiceagent.os.core.pc.PcLinkClient
import com.voiceagent.os.core.voice.VoiceSettingsStore
import org.json.JSONObject

class PcStatusTool : AgentTool {
    override val name = "pc_status"
    override val description = "Checks live CPU, RAM, Disk, and battery status of the paired Windows PC."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val settings = VoiceSettingsStore.load(context)
        val res = PcLinkClient.checkStatus(settings)
        return res.fold(
            onSuccess = {
                ActivityLogStore.record(context, ActivityCategory.SYSTEM, "PC Status", it)
                ToolResult(true, it)
            },
            onFailure = { ToolResult(false, "PC कनेक्ट नहीं है: ${it.localizedMessage}") }
        )
    }
}

class PcOpenAppTool : AgentTool {
    override val name = "pc_open_app"
    override val description = "Opens an application or URL on the paired Windows PC (e.g. chrome, notepad, calc, code)."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("target", "string", "App name or URL to open on PC", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val target = (params["target"] as? String).orEmpty().trim()
        if (target.isBlank()) return ToolResult(false, "कौन-सा ऐप खोलना है बताएं।")
        val res = PcLinkClient.executeAction(
            VoiceSettingsStore.load(context),
            "open_app",
            JSONObject().put("target", target)
        )
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, "PC ऐप त्रुटि: ${it.localizedMessage}") }
        )
    }
}

class PcTypeTextTool : AgentTool {
    override val name = "pc_type_text"
    override val description = "Types text at the current cursor position on the paired Windows PC."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("text", "string", "Text to type on PC", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val text = (params["text"] as? String).orEmpty()
        if (text.isBlank()) return ToolResult(false, "टाइप करने के लिए टेक्स्ट बताएं।")
        val res = PcLinkClient.executeAction(
            VoiceSettingsStore.load(context),
            "type_text",
            JSONObject().put("text", text)
        )
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, "PC टाइप त्रुटि: ${it.localizedMessage}") }
        )
    }
}

class PcMediaControlTool : AgentTool {
    override val name = "pc_media_control"
    override val description = "Controls volume/media on the paired Windows PC (volume_up, volume_down, mute, play_pause)."
    override val category = ToolCategory.MEDIA
    override val parameters = listOf(
        ToolParameter(
            "command",
            "string",
            "One of: volume_up, volume_down, mute, play_pause",
            required = true,
            enumValues = listOf("volume_up", "volume_down", "mute", "play_pause")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val cmd = (params["command"] as? String).orEmpty().trim()
        val res = PcLinkClient.executeAction(
            VoiceSettingsStore.load(context),
            "media",
            JSONObject().put("command", cmd)
        )
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, "PC मीडिया त्रुटि: ${it.localizedMessage}") }
        )
    }
}

class PcLockScreenTool : AgentTool {
    override val name = "pc_lock_screen"
    override val description = "Locks the paired Windows PC screen."
    override val category = ToolCategory.SYSTEM
    override val requiresConfirmation = true

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val res = PcLinkClient.executeAction(VoiceSettingsStore.load(context), "lock_screen")
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, "PC लॉक त्रुटि: ${it.localizedMessage}") }
        )
    }
}

class PcRunCommandTool : AgentTool {
    override val name = "pc_run_command"
    override val description = "Runs a shell command on the paired Windows PC (requires user confirmation)."
    override val category = ToolCategory.AUTOMATION
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("command", "string", "Windows cmd/PowerShell command", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val cmd = (params["command"] as? String).orEmpty().trim()
        if (cmd.isBlank()) return ToolResult(false, "कमांड खाली है।")
        val res = PcLinkClient.executeAction(
            VoiceSettingsStore.load(context),
            "run_cmd",
            JSONObject().put("command", cmd)
        )
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, "PC कमांड त्रुटि: ${it.localizedMessage}") }
        )
    }
}
