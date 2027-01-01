package com.voiceagent.os.core.tools

import android.content.Context
import android.os.Build
import com.voiceagent.os.core.permissions.PermissionManager

enum class ToolCategory {
    SYSTEM,
    COMMUNICATION,
    MEDIA,
    UTILITY,
    AUTOMATION
}

data class ToolResult(
    val success: Boolean,
    val message: String,
    val data: Map<String, Any?> = emptyMap()
)

interface AgentTool {
    val name: String
    val description: String
    val category: ToolCategory
    val requiresConfirmation: Boolean
        get() = false

    suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult
}

class GetDeviceInfoTool : AgentTool {
    override val name: String = "get_device_info"
    override val description: String = "Returns basic device model, Android version, and SDK info."
    override val category: ToolCategory = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val info = mapOf(
            "manufacturer" to Build.MANUFACTURER,
            "model" to Build.MODEL,
            "android_version" to Build.VERSION.RELEASE,
            "sdk_int" to Build.VERSION.SDK_INT
        )
        return ToolResult(
            success = true,
            message = "डिवाइस: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})",
            data = info
        )
    }
}

class CheckPermissionsTool : AgentTool {
    override val name: String = "check_permissions_status"
    override val description: String = "Checks how many permission groups are currently granted."
    override val category: ToolCategory = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val snapshot = PermissionManager.getSnapshot(context)
        return ToolResult(
            success = true,
            message = "अनुमति स्थिति: ${snapshot.grantedCount}/${snapshot.totalCount} ग्रुप तैयार हैं।",
            data = mapOf(
                "granted" to snapshot.grantedCount,
                "total" to snapshot.totalCount
            )
        )
    }
}

object ToolRegistry {
    private val tools = linkedMapOf<String, AgentTool>()

    init {
        register(GetDeviceInfoTool())
        register(CheckPermissionsTool())
        register(ToggleTorchTool())
        register(AdjustVolumeTool())
        register(GetBatteryInfoTool())
    }

    fun register(tool: AgentTool) {
        tools[tool.name] = tool
    }

    fun getAllTools(): List<AgentTool> = tools.values.toList()

    fun getTool(name: String): AgentTool? = tools[name]

    fun count(): Int = tools.size
}
