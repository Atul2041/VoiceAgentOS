package com.voiceagent.os.core.pc

import android.content.Context
import com.voiceagent.os.core.voice.VoiceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

object PcLinkClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun baseUrl(settings: VoiceSettings): String {
        val raw = settings.pcLinkUrl.trim().trimEnd('/')
        if (raw.isBlank()) return ""
        return if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "http://$raw"
    }

    fun isConfigured(settings: VoiceSettings): Boolean = baseUrl(settings).isNotBlank()

    suspend fun checkStatus(settings: VoiceSettings): Result<String> = withContext(Dispatchers.IO) {
        val base = baseUrl(settings)
        if (base.isBlank()) return@withContext Result.failure(IllegalStateException("PC Link URL सेट नहीं है।"))
        runCatching {
            val req = Request.Builder()
                .url("$base/status")
                .header("X-AURA-Token", settings.pcLinkToken.trim())
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: $body")
                val json = JSONObject(body)
                val host = json.optString("hostname", "PC")
                val cpu = json.optDouble("cpu_pct", 0.0).toInt()
                val ram = json.optDouble("ram_pct", 0.0).toInt()
                val disk = json.optDouble("disk_pct", 0.0).toInt()
                val bat = if (json.has("battery_pct") && !json.isNull("battery_pct")) {
                    " • बैटरी ${json.optInt("battery_pct")}%"
                } else ""
                "PC कनेक्टेड ($host): CPU $cpu% • RAM $ram% • Disk $disk%$bat"
            }
        }
    }

    suspend fun executeAction(
        settings: VoiceSettings,
        action: String,
        params: JSONObject = JSONObject()
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = baseUrl(settings)
        if (base.isBlank()) return@withContext Result.failure(IllegalStateException("PC Link URL सेट नहीं है।"))
        runCatching {
            val payload = JSONObject()
                .put("action", action)
                .put("params", params)
                .toString()
            val req = Request.Builder()
                .url("$base/action")
                .header("X-AURA-Token", settings.pcLinkToken.trim())
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: $body")
                val json = JSONObject(body)
                if (!json.optBoolean("ok", true)) {
                    throw IllegalStateException(json.optString("message", "PC action failed"))
                }
                json.optString("message", "PC एक्शन पूरा हुआ।")
            }
        }
    }

    suspend fun synthesizeEdgeTts(
        context: Context,
        text: String,
        settings: VoiceSettings
    ): Result<File> = withContext(Dispatchers.IO) {
        val base = baseUrl(settings)
        if (base.isBlank()) return@withContext Result.failure(IllegalStateException("PC Link URL सेट नहीं है।"))
        runCatching {
            val payload = JSONObject()
                .put("text", text)
                .put("voice", settings.pcEdgeVoice.ifBlank { "hi-IN-SwaraNeural" })
                .toString()
            val req = Request.Builder()
                .url("$base/tts")
                .header("X-AURA-Token", settings.pcLinkToken.trim())
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty().take(160)
                    throw IllegalStateException("Edge-TTS HTTP ${resp.code}: $err")
                }
                val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty TTS audio")
                val outFile = File(context.cacheDir, "tts_edge_${UUID.randomUUID()}.mp3")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }
}
