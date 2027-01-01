package com.voiceagent.os.core.tools

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

class GetStorageInfoTool : AgentTool {
    override val name = "get_storage_info"
    override val description = "Returns free and total internal phone storage in GB."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val freeStr = String.format("%.1f", freeGb)
        val totalStr = String.format("%.1f", totalGb)
        return ToolResult(
            true,
            "फ़ोन में $freeStr GB स्टोरेज खाली है (कुल $totalStr GB में से)।",
            mapOf("free_gb" to freeStr, "total_gb" to totalStr)
        )
    }
}

class GetRamInfoTool : AgentTool {
    override val name = "get_ram_info"
    override val description = "Returns available and total device RAM in MB/GB."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val availMb = mi.availMem / (1024L * 1024L)
        val totalMb = mi.totalMem / (1024L * 1024L)
        return ToolResult(
            true,
            "RAM: $availMb MB खाली है (कुल $totalMb MB में से)।",
            mapOf("available_mb" to availMb, "total_mb" to totalMb)
        )
    }
}

class GetNetworkStatusTool : AgentTool {
    override val name = "get_network_status"
    override val description = "Checks Wi-Fi, Mobile Data, and Airplane Mode status."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val airplane = Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.AIRPLANE_MODE_ON,
            0
        ) != 0

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val status = when {
            airplane -> "Airplane Mode चालू है"
            caps == null -> "इंटरनेट बंद है (Offline)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi से कनेक्टेड है"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data से कनेक्टेड है"
            else -> "नेटवर्क कनेक्टेड है"
        }
        return ToolResult(true, "नेटवर्क स्थिति: $status।")
    }
}

class GetClipboardTextTool : AgentTool {
    override val name = "get_clipboard_text"
    override val description = "Reads the latest text copied to the phone clipboard."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        return if (text.isBlank()) {
            ToolResult(true, "क्लिपबोर्ड अभी खाली है।")
        } else {
            ToolResult(true, "क्लिपबोर्ड में लिखा है: $text", mapOf("text" to text))
        }
    }
}

class SetClipboardTextTool : AgentTool {
    override val name = "set_clipboard_text"
    override val description = "Copies any given text to the phone clipboard."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("text", "string", "Text to copy to clipboard", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val text = (params["text"] as? String).orEmpty()
        if (text.isBlank()) return ToolResult(false, "कॉपी करने के लिए टेक्स्ट बताएं।")
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("VoiceAgent", text))
        return ToolResult(true, "टेक्स्ट क्लिपबोर्ड पर कॉपी हो गया है।")
    }
}

class VibratePhoneTool : AgentTool {
    override val name = "vibrate_phone"
    override val description = "Vibrates the phone for a given duration in milliseconds."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("duration_ms", "integer", "Vibration duration in ms (default 400)", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val ms = ((params["duration_ms"] as? Number)?.toLong() ?: 400L).coerceIn(100L, 2000L)
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        return ToolResult(true, "फ़ोन $ms मिलीसेकंड के लिए वाइब्रेट हुआ।")
    }
}

class ListInstalledAppsTool : AgentTool {
    override val name = "get_installed_apps"
    override val description = "Returns the count and sample list of launchable apps installed on the phone."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.loadLabel(pm).toString() }
            .distinct()
            .sorted()
        val preview = apps.take(12).joinToString(", ")
        return ToolResult(
            true,
            "फ़ोन में कुल ${apps.size} ऐप्स हैं। कुछ प्रमुख ऐप्स: $preview।",
            mapOf("count" to apps.size, "apps" to apps)
        )
    }
}
