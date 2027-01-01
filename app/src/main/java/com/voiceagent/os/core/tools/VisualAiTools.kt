package com.voiceagent.os.core.tools

import android.content.Context
import java.io.File

class AnalyzeCameraTool(
    private val onLaunchCameraVision: (String) -> Unit
) : AgentTool {
    override val name = "analyze_camera_image"
    override val description =
        "Opens the camera to capture a photo and analyze what is in front of the user using Visual AI."
    override val category = ToolCategory.MEDIA
    override val parameters = listOf(
        ToolParameter("question", "string", "What to inspect or read from the camera photo", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val question = (params["question"] as? String).orEmpty()
            .ifBlank { "इस फ़ोटो में क्या दिख रहा है, संक्षेप में बताएं।" }
        onLaunchCameraVision(question)
        return ToolResult(true, "Visual AI कैमरा खोला जा रहा है — फ़ोटो खींचते ही विश्लेषण करूँगा।")
    }
}

class CheckRootStatusTool : AgentTool {
    override val name = "check_root_status"
    override val description = "Checks whether the Android device has optional root (su) access."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val paths = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su")
        val hasSu = paths.any { File(it).exists() }
        return if (hasSu) {
            ToolResult(true, "डिवाइस पर Root (su) बाइनरी उपलब्ध है।")
        } else {
            ToolResult(true, "यह फ़ोन Non-Rooted (सामान्य सुरक्षित मोड) में है।")
        }
    }
}
