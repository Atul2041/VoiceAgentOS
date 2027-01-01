package com.voiceagent.os.core.tools

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import com.voiceagent.os.core.notifications.AuraNotificationListener
import com.voiceagent.os.core.overlay.FloatingOverlayService
import com.voiceagent.os.core.studio.AppStudioManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class ToggleFloatingOrbTool : AgentTool {
    override val name = "toggle_floating_orb"
    override val description = "Turns the floating AURA bubble ON or OFF over other apps."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("enable", "boolean", "true to show floating orb, false to hide", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val enable = (params["enable"] as? Boolean) ?: true
        if (!enable) {
            FloatingOverlayService.stop(context)
            return ToolResult(true, "फ़्लोटिंग AURA बबल बंद कर दिया गया है।")
        }
        if (!Settings.canDrawOverlays(context)) {
            return ToolResult(false, "कृपया 'अनुमति केंद्र' में जाकर Floating Overlay की अनुमति दें।")
        }
        val started = FloatingOverlayService.start(context)
        return if (started) {
            ToolResult(true, "फ़्लोटिंग AURA बबल चालू हो गया है — अब यह हर ऐप के ऊपर दिखेगा!")
        } else {
            ToolResult(false, "फ़्लोटिंग बबल शुरू नहीं हो सका।")
        }
    }
}

class ReadNotificationsTool : AgentTool {
    override val name = "read_notifications"
    override val description = "Reads recent incoming notifications captured on the phone."
    override val category = ToolCategory.COMMUNICATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        if (!AuraNotificationListener.isConnected) {
            return ToolResult(
                false,
                "Notification Reader चालू नहीं है। कृपया 'अनुमति केंद्र' में जाकर Notification Reader ऑन करें।"
            )
        }
        val items = AuraNotificationListener.getRecent(8)
        if (items.isEmpty()) {
            return ToolResult(true, "अभी कोई नया नोटिफिकेशन नहीं आया है।")
        }
        val summary = items.joinToString(" | ") { "${it.app} (${it.time}): ${it.title} - ${it.text}" }
        return ToolResult(true, "नए नोटिफिकेशन (${items.size}): $summary")
    }
}

class RunRoutineTool : AgentTool {
    override val name = "run_routine"
    override val description = "Runs a multi-step smart automation routine: morning, night, meeting, or driving."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter(
            "routine",
            "string",
            "Routine name",
            required = true,
            enumValues = listOf("morning", "night", "meeting", "driving")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val routine = (params["routine"] as? String)?.lowercase() ?: "morning"
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        return when (routine) {
            "night" -> {
                runCatching { am.ringerMode = AudioManager.RINGER_MODE_VIBRATE }
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * 0.2).toInt(), 0)
                ToggleTorchTool().execute(context, mapOf("enable" to false))
                ToolResult(true, "Night Mode सक्रिय: फ़ोन वाइब्रेट पर, वॉल्यूम 20% और टॉर्च बंद कर दी गई है। शुभ रात्रि!")
            }
            "meeting" -> {
                runCatching { am.ringerMode = AudioManager.RINGER_MODE_VIBRATE }
                am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                ToolResult(true, "Meeting Mode सक्रिय: फ़ोन वाइब्रेट पर और मीडिया वॉल्यूम 0% कर दिया गया है।")
            }
            "driving" -> {
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * 0.85).toInt(), 0)
                val mapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(mapsIntent) }
                ToolResult(true, "Driving Mode सक्रिय: वॉल्यूम 85% और Google Maps खोल दिया गया है। सुरक्षित ड्राइव करें!")
            }
            else -> {
                runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }
                val battery = GetBatteryInfoTool().execute(context, emptyMap()).message
                val time = GetDateTimeTool().execute(context, emptyMap()).message
                ToolResult(true, "Good Morning! $time $battery")
            }
        }
    }
}

class ReadDeviceSensorsTool : AgentTool {
    override val name = "read_device_sensors"
    override val description = "Reads live ambient light (lux) and accelerometer sensor values."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val lightLux = readSingleSensor(sm, Sensor.TYPE_LIGHT)
        val accel = readSingleSensor(sm, Sensor.TYPE_ACCELEROMETER)

        val lightText = if (lightLux != null) "${lightLux[0].toInt()} lux" else "उपलब्ध नहीं"
        val accelText = if (accel != null && accel.size >= 3) {
            String.format("X=%.1f, Y=%.1f, Z=%.1f", accel[0], accel[1], accel[2])
        } else {
            "उपलब्ध नहीं"
        }
        return ToolResult(true, "सेंसर डेटा — रोशनी (Light): $lightText | मोशन (Accel): $accelText")
    }

    private suspend fun readSingleSensor(sm: SensorManager, type: Int): FloatArray? {
        val sensor = sm.getDefaultSensor(type) ?: return null
        return withTimeoutOrNull(700L) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        sm.unregisterListener(this)
                        if (cont.isActive) cont.resume(event?.values?.clone())
                    }
                    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
                }
                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                cont.invokeOnCancellation { sm.unregisterListener(listener) }
            }
        }
    }
}

class TorchSosTool : AgentTool {
    override val name = "torch_sos"
    override val description = "Flashes the phone torch in an emergency SOS signal pattern."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ToolResult(false, "फ़्लैशलाइट उपलब्ध नहीं है।")

            val pattern = listOf(150L, 150L, 150L, 450L, 450L, 450L, 150L, 150L, 150L)
            for (ms in pattern) {
                cm.setTorchMode(id, true)
                delay(ms)
                cm.setTorchMode(id, false)
                delay(120L)
            }
            ToolResult(true, "SOS फ़्लैशलाइट सिग्नल पूरा हुआ।")
        } catch (e: Exception) {
            ToolResult(false, "SOS त्रुटि: ${e.localizedMessage}")
        }
    }
}

class CalculateMathTool : AgentTool {
    override val name = "calculate_math"
    override val description = "Evaluates arithmetic math expressions like (25 * 4) + 18 / 2."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("expression", "string", "Math expression to evaluate", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val expr = (params["expression"] as? String).orEmpty().trim()
        if (expr.isBlank()) return ToolResult(false, "कृपया गणित का सवाल बताएं।")
        return try {
            val value = evalExpr(expr)
            val display = if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.4f", value)
            ToolResult(true, "$expr का उत्तर $display है।", mapOf("result" to display))
        } catch (_: Exception) {
            ToolResult(false, "मैं '$expr' को हल नहीं कर सका।")
        }
    }

    private fun evalExpr(str: String): Double {
        return object : Any() {
            var pos = -1
            var ch = 0
            fun nextChar() { ch = if (++pos < str.length) str[pos].code else -1 }
            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) { nextChar(); return true }
                return false
            }
            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < str.length) throw RuntimeException("Unexpected")
                return x
            }
            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    x = when {
                        eat('+'.code) -> x + parseTerm()
                        eat('-'.code) -> x - parseTerm()
                        else -> return x
                    }
                }
            }
            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    x = when {
                        eat('*'.code) -> x * parseFactor()
                        eat('/'.code) -> x / parseFactor()
                        else -> return x
                    }
                }
            }
            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                var x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    eat(')'.code)
                } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                    while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                    x = str.substring(startPos, pos).toDouble()
                } else {
                    throw RuntimeException("Unexpected")
                }
                return x
            }
        }.parse()
    }
}

class GenerateQrCodeTool(
    private val onOpenStudio: () -> Unit
) : AgentTool {
    override val name = "generate_qr_code"
    override val description = "Generates a scannable QR Code card in App Studio for any text, URL, or UPI link."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("content", "string", "Text, URL, or UPI ID to encode in QR", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val content = (params["content"] as? String).orEmpty().trim()
        if (content.isBlank()) return ToolResult(false, "QR कोड बनाने के लिए टेक्स्ट या लिंक बताएं।")
        val encoded = Uri.encode(content)
        val html = """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{margin:0;background:#0b1120;color:#fff;font-family:sans-serif;display:flex;justify-content:center;align-items:center;height:100vh}.card{background:#131c31;padding:24px;border-radius:20px;text-align:center;max-width:320px;width:88%;box-shadow:0 10px 30px rgba(0,0,0,.5)}img{background:#fff;padding:12px;border-radius:14px;width:220px;height:220px}p{color:#38bdf8;word-break:break-all;font-size:14px}</style></head><body><div class="card"><h3>AURA QR Code</h3><img src="https://api.qrserver.com/v1/create-qr-code/?size=240x240&data=$encoded"><p>$content</p></div></body></html>"""
        AppStudioManager.saveApp(context, "aura_qr_code", "AURA QR Code", html)
        onOpenStudio()
        return ToolResult(true, "'$content' का QR कोड App Studio में तैयार कर दिया गया है!")
    }
}
