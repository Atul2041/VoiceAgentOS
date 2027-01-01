package com.voiceagent.os.core.tools

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager

class ToggleTorchTool : AgentTool {
    override val name: String = "toggle_torch"
    override val description: String = "Turns the device flashlight/torch ON or OFF."
    override val category: ToolCategory = ToolCategory.UTILITY
    override val parameters: List<ToolParameter> = listOf(
        ToolParameter(
            name = "enable",
            type = "boolean",
            description = "true to turn ON flashlight, false to turn OFF",
            required = true
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val turnOn = (params["enable"] as? Boolean) ?: true
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                ToolResult(false, "इस डिवाइस में फ़्लैशलाइट उपलब्ध नहीं है।")
            } else {
                cameraManager.setTorchMode(cameraId, turnOn)
                ToolResult(
                    true,
                    if (turnOn) "टॉर्च चालू कर दी गई है।" else "टॉर्च बंद कर दी गई है।"
                )
            }
        } catch (e: Exception) {
            ToolResult(false, "टॉर्च कंट्रोल करने में त्रुटि: ${e.localizedMessage}")
        }
    }
}

class AdjustVolumeTool : AgentTool {
    override val name: String = "adjust_volume"
    override val description: String = "Increases, decreases, or mutes media volume."
    override val category: ToolCategory = ToolCategory.MEDIA
    override val parameters: List<ToolParameter> = listOf(
        ToolParameter(
            name = "direction",
            type = "string",
            description = "Volume action: up, down, or mute",
            required = true,
            enumValues = listOf("up", "down", "mute")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val direction = (params["direction"] as? String) ?: "up"
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val flag = when (direction.lowercase()) {
                "down" -> AudioManager.ADJUST_LOWER
                "mute" -> AudioManager.ADJUST_MUTE
                else -> AudioManager.ADJUST_RAISE
            }
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                flag,
                AudioManager.FLAG_SHOW_UI
            )
            val msg = when (direction.lowercase()) {
                "down" -> "मीडिया वॉल्यूम कम कर दिया गया है।"
                "mute" -> "मीडिया वॉल्यूम म्यूट कर दिया गया है।"
                else -> "मीडिया वॉल्यूम बढ़ा दिया गया है।"
            }
            ToolResult(true, msg)
        } catch (e: Exception) {
            ToolResult(false, "वॉल्यूम बदलने में त्रुटि: ${e.localizedMessage}")
        }
    }
}

class GetBatteryInfoTool : AgentTool {
    override val name: String = "get_battery_info"
    override val description: String = "Returns current battery percentage and charging status."
    override val category: ToolCategory = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1

        val msg = if (pct >= 0) {
            val chargeText = if (isCharging) "और फ़ोन चार्ज हो रहा है" else "और चार्जिंग पर नहीं है"
            "बैटरी अभी $pct प्रतिशत है $chargeText।"
        } else {
            "बैटरी की जानकारी नहीं मिल सकी।"
        }
        return ToolResult(
            success = pct >= 0,
            message = msg,
            data = mapOf("percent" to pct, "charging" to isCharging)
        )
    }
}
