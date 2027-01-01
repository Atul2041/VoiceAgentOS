package com.voiceagent.os.core.tools

import android.content.Context
import android.os.Build
import com.voiceagent.os.core.permissions.PermissionManager
import org.json.JSONArray
import org.json.JSONObject

enum class ToolCategory {
    SYSTEM,
    COMMUNICATION,
    MEDIA,
    UTILITY,
    AUTOMATION
}

data class ToolParameter(
    val name: String,
    val type: String, // "string", "boolean", "integer"
    val description: String,
    val required: Boolean = false,
    val enumValues: List<String> = emptyList()
)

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
    val parameters: List<ToolParameter>
        get() = emptyList()

    suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult
}

fun AgentTool.toOpenAiToolJson(): JSONObject {
    val props = JSONObject()
    val requiredArr = JSONArray()
    for (p in parameters) {
        val pObj = JSONObject()
            .put("type", p.type)
            .put("description", p.description)
        if (p.enumValues.isNotEmpty()) {
            pObj.put("enum", JSONArray(p.enumValues))
        }
        props.put(p.name, pObj)
        if (p.required) {
            requiredArr.put(p.name)
        }
    }
    val paramsObj = JSONObject()
        .put("type", "object")
        .put("properties", props)
    if (requiredArr.length() > 0) {
        paramsObj.put("required", requiredArr)
    }

    return JSONObject()
        .put("type", "function")
        .put(
            "function",
            JSONObject()
                .put("name", name)
                .put("description", description)
                .put("parameters", paramsObj)
        )
}

fun AgentTool.toGeminiFunctionJson(): JSONObject {
    val props = JSONObject()
    val requiredArr = JSONArray()
    for (p in parameters) {
        val pObj = JSONObject()
            .put("type", p.type.uppercase())
            .put("description", p.description)
        if (p.enumValues.isNotEmpty()) {
            pObj.put("enum", JSONArray(p.enumValues))
        }
        props.put(p.name, pObj)
        if (p.required) {
            requiredArr.put(p.name)
        }
    }
    val obj = JSONObject()
        .put("name", name)
        .put("description", description)
    if (parameters.isNotEmpty()) {
        val paramsObj = JSONObject()
            .put("type", "OBJECT")
            .put("properties", props)
        if (requiredArr.length() > 0) {
            paramsObj.put("required", requiredArr)
        }
        obj.put("parameters", paramsObj)
    }
    return obj
}

class GetDeviceInfoTool : AgentTool {
    override val name: String = "get_device_info"
    override val description: String = "Returns device manufacturer, model, Android version, and SDK."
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
        register(GetDateTimeTool())
        register(OpenAppTool())
        register(SearchWebTool())
        register(SetAlarmTool())
        register(SetTimerTool())
        register(OpenCameraTool())
        register(MakeCallTool())
        register(ComposeMessageTool())
        register(SetRingerModeTool())
        register(OpenSystemSettingsTool())
        // Phase 4 Core Mobile Tools
        register(GetStorageInfoTool())
        register(GetRamInfoTool())
        register(GetNetworkStatusTool())
        register(GetClipboardTextTool())
        register(SetClipboardTextTool())
        register(VibratePhoneTool())
        register(ListInstalledAppsTool())
        register(MediaControlTool())
        register(SetVolumePercentTool())
        register(PlayYouTubeSearchTool())
        register(OpenMapsNavigationTool())
        register(SearchNearbyPlacesTool())
        register(FindContactTool())
        register(DialNumberTool())
        register(SendEmailTool())
        register(AddCalendarEventTool())
        register(CreateQuickNoteTool())
        register(ListQuickNotesTool())
        register(DeleteQuickNoteTool())
        register(ShareTextTool())
        // App Studio Tools
        register(ListGeneratedAppsTool())
        register(DeleteGeneratedAppTool())
        // Phase 5 Accessibility UI Automation Tools
        register(ReadScreenTool())
        register(TapScreenTextTool())
        register(TypeOnScreenTool())
        register(ScrollScreenTool())
        register(PressBackTool())
        register(PressHomeTool())
        register(OpenRecentsTool())
        register(OpenNotificationsPanelTool())
        register(TakeScreenshotTool())
        register(TapCoordinatesTool())
        register(SwipeScreenTool())
        register(LongPressTextTool())
        register(OpenQuickSettingsTool())
        register(LockScreenTool())
        // Phase 6 Advanced AI, Overlay, Notifications, Routines & Sensors
        register(ToggleFloatingOrbTool())
        register(ReadNotificationsTool())
        register(RunRoutineTool())
        register(ReadDeviceSensorsTool())
        register(TorchSosTool())
        register(CalculateMathTool())
        // Phase 7 Persistent Memory Tools
        register(RememberFactTool())
        register(RecallFactsTool())
        register(ClearMemoryTool())
        // Maya AI & Hunter AI Open-Source Upgrades (SMS, Shortcuts, RAG)
        register(ReadSmsTool())
        register(SendSmsDirectTool())
        register(CreateShortcutTool())
        register(ListShortcutsTool())
        register(DeleteShortcutTool())
        register(SaveKnowledgeDocTool())
        register(SearchKnowledgeTool())
        register(ListKnowledgeDocsTool())
        // Ported from Maya-ai-automation-android (SystemController & AppController)
        register(OpenWifiPanelTool())
        register(OpenLocationSettingsTool())
        register(OpenDndSettingsTool())
        register(OpenAirplaneSettingsTool())
        register(OpenMobileDataSettingsTool())
        register(OpenAppInfoTool())
        register(OpenInPlayStoreTool())
        register(UninstallAppTool())
        register(CheckRootStatusTool())
        // Roadmap Expansion: Multi-User, Smart Home, Plugins, Cloud Backup
        register(SwitchUserProfileTool())
        register(ListUserProfilesTool())
        register(RegisterSmartDeviceTool())
        register(ControlSmartDeviceTool())
        register(RegisterPluginTool())
        register(RunPluginTool())
        register(ListPluginsTool())
        register(ExportCloudBackupTool())
        // Maya AI Parity Expansion (104 tools total)
        register(DeepResearchTool())
        register(StartMacroRecordingTool())
        register(StopMacroRecordingTool())
        register(ListMacrosTool())
        register(DeleteMacroTool())
        register(GetActivityLogTool())
        register(GetLiveNetworkSpeedTool())
        // Free Windows PC Companion Link (110 tools total)
        register(PcStatusTool())
        register(PcOpenAppTool())
        register(PcTypeTextTool())
        register(PcMediaControlTool())
        register(PcLockScreenTool())
        register(PcRunCommandTool())
        // Termux Dev Kit + Self-Evolving Brain Skills (117 tools total)
        register(TermuxCheckSetupTool())
        register(TermuxRunCommandTool())
        register(TermuxExportProjectTool())
        register(SaveBrainLessonTool())
        register(RecallBrainLessonsTool())
        register(CreateCodingSkillTool())
        register(ListCodingSkillsTool())
        // Super-Brain Parallel Multitasking Core (121 tools total)
        register(RunParallelTasksTool())
        register(RunPhoneWorkflowTool())
        register(ListActiveTasksTool())
        register(CancelAllTasksTool())
        // Quantum-Inspired Fault-Tolerant Brain Telemetry (124 tools total)
        register(GetQuantumBrainStatusTool())
        register(RunBrainSelfHealTool())
        register(QuantumAnnealDecisionTool())
        // GitHub Actions Cloud APK Builder (127 tools total)
        register(GitHubSetupBuilderRepoTool())
        register(GitHubBuildApkTool())
        register(GitHubCheckApkStatusTool())
    }

    fun registerAppStudioCallbacks(
        onProgress: (String) -> Unit = {},
        onLaunchCameraVision: (String) -> Unit = {},
        onOpenStudio: () -> Unit,
        onOpenWhiteboard: () -> Unit = {},
        onRunCommand: (String) -> Unit = {},
        onSettingsChanged: (com.voiceagent.os.core.voice.VoiceSettings) -> Unit = {}
    ) {
        register(BuildAppWithSubAgentsTool(onProgress = onProgress, onAppBuilt = onOpenStudio))
        register(BuildMiniAppTool(onAppBuilt = onOpenStudio))
        register(OpenGeneratedAppTool(onAppOpened = onOpenStudio))
        register(GenerateQrCodeTool(onOpenStudio = onOpenStudio))
        register(GhostCreatorScriptTool(onOpenStudio = onOpenStudio))
        register(AnalyzeCameraTool(onLaunchCameraVision = onLaunchCameraVision))
        register(TeachOnWhiteboardTool(onOpenWhiteboard = onOpenWhiteboard))
        register(RunMacroTool(onRunCommand = onRunCommand))
        register(ToggleWhatsAppAutoReplyTool(onSettingsChanged = onSettingsChanged))
        register(ToggleCallAnnouncerTool(onSettingsChanged = onSettingsChanged))
        register(SwitchCharacterThemeTool(onSettingsChanged = onSettingsChanged))
        register(SwitchPersonalityTool(onSettingsChanged = onSettingsChanged))
    }

    fun register(tool: AgentTool) {
        tools[tool.name] = tool
    }

    fun getAllTools(): List<AgentTool> = tools.values.toList()

    fun getTool(name: String): AgentTool? = tools[name]

    fun count(): Int = tools.size

    fun toOpenAiToolsArray(): JSONArray = JSONArray().apply {
        tools.values.forEach { put(it.toOpenAiToolJson()) }
    }

    fun toGeminiFunctionsArray(): JSONArray = JSONArray().apply {
        tools.values.forEach { put(it.toGeminiFunctionJson()) }
    }

    /**
     * Converts tools to Anthropic Messages API format with `cache_control: ephemeral`
     * on the last tool so all 110 tool definitions are cached across turns (~90% input savings).
     */
    fun toAnthropicToolsArray(): JSONArray = JSONArray().apply {
        val list = tools.values.toList()
        list.forEachIndexed { idx, tool ->
            val props = JSONObject()
            val requiredArr = JSONArray()
            for (p in tool.parameters) {
                val pObj = JSONObject()
                    .put("type", p.type)
                    .put("description", p.description)
                if (p.enumValues.isNotEmpty()) {
                    pObj.put("enum", JSONArray(p.enumValues))
                }
                props.put(p.name, pObj)
                if (p.required) requiredArr.put(p.name)
            }
            val schema = JSONObject()
                .put("type", "object")
                .put("properties", props)
            if (requiredArr.length() > 0) schema.put("required", requiredArr)

            val toolObj = JSONObject()
                .put("name", tool.name)
                .put("description", tool.description)
                .put("input_schema", schema)
            if (idx == list.lastIndex) {
                toolObj.put("cache_control", JSONObject().put("type", "ephemeral"))
            }
            put(toolObj)
        }
    }
}
