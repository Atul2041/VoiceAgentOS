package com.voiceagent.os.core.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

private fun findPackageByName(context: Context, query: String): String? {
    val pm = context.packageManager
    val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
    return apps.firstOrNull { pm.getApplicationLabel(it).toString().equals(query, ignoreCase = true) }?.packageName
        ?: apps.firstOrNull { pm.getApplicationLabel(it).toString().contains(query, ignoreCase = true) }?.packageName
}

class OpenWifiPanelTool : AgentTool {
    override val name = "open_wifi_panel"
    override val description = "Opens Android quick Wi-Fi toggle panel directly over the app."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ToolResult(true, "Wi-Fi कंट्रोल पैनल खोल दिया गया है।")
    }
}

class OpenLocationSettingsTool : AgentTool {
    override val name = "open_location_settings"
    override val description = "Opens device GPS / Location settings."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ToolResult(true, "Location (GPS) सेटिंग्स खोल दी गई हैं।")
    }
}

class OpenDndSettingsTool : AgentTool {
    override val name = "open_dnd_settings"
    override val description = "Opens Do Not Disturb (DND) policy settings."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return ToolResult(true, "Do Not Disturb सेटिंग्स खोल दी गई हैं।")
    }
}

class OpenAirplaneSettingsTool : AgentTool {
    override val name = "open_airplane_settings"
    override val description = "Opens Airplane Mode settings."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ToolResult(true, "Airplane Mode सेटिंग्स खोल दी गई हैं।")
    }
}

class OpenMobileDataSettingsTool : AgentTool {
    override val name = "open_mobile_data_settings"
    override val description = "Opens Mobile Data & Network settings."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        context.startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ToolResult(true, "Mobile Data सेटिंग्स खोल दी गई हैं।")
    }
}

class OpenAppInfoTool : AgentTool {
    override val name = "open_app_info"
    override val description = "Opens Android App Info (storage, cache, permissions) for an installed app."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Name of the installed app", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["app_name"] as? String).orEmpty().trim()
        val pkg = findPackageByName(context, query)
            ?: return ToolResult(false, "ऐप '$query' नहीं मिला।")
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$pkg")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ToolResult(true, "$query की App Info सेटिंग्स खोल दी गई हैं।")
    }
}

class OpenInPlayStoreTool : AgentTool {
    override val name = "open_in_play_store"
    override val description = "Searches or opens an app page on Google Play Store."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("query", "string", "App name to search on Play Store", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["query"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "Play Store पर खोजने के लिए ऐप का नाम बताएं।")
        val pkg = findPackageByName(context, query)
        val uri = if (pkg != null) {
            Uri.parse("market://details?id=$pkg")
        } else {
            Uri.parse("market://search?q=${Uri.encode(query)}")
        }
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ToolResult(true, "Play Store पर '$query' खोला गया है।")
        } catch (_: Exception) {
            val web = Uri.parse("https://play.google.com/store/search?q=${Uri.encode(query)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, web).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ToolResult(true, "ब्राउज़र में Play Store खोला गया है।")
        }
    }
}

class UninstallAppTool : AgentTool {
    override val name = "uninstall_app"
    override val description = "Opens the Android uninstall confirmation dialog for an installed app."
    override val category = ToolCategory.SYSTEM
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Name of the app to uninstall", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["app_name"] as? String).orEmpty().trim()
        val pkg = findPackageByName(context, query)
            ?: return ToolResult(false, "ऐप '$query' नहीं मिला।")
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$pkg")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ToolResult(true, "$query को अनइंस्टॉल करने का विकल्प खोल दिया गया है।")
    }
}
