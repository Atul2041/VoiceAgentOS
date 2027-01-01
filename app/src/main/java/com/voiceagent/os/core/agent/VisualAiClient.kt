package com.voiceagent.os.core.agent

import android.graphics.Bitmap
import android.util.Base64
import com.voiceagent.os.core.voice.VoiceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

object VisualAiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeBitmap(
        bitmap: Bitmap,
        prompt: String,
        settings: VoiceSettings
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

            when {
                settings.geminiApiKey.isNotBlank() -> callGeminiVision(
                    b64 = b64,
                    prompt = prompt,
                    apiKey = settings.geminiApiKey.trim()
                )
                settings.openAiApiKey.isNotBlank() -> callOpenAiVision(
                    b64 = b64,
                    prompt = prompt,
                    apiKey = settings.openAiApiKey.trim()
                )
                else -> throw IllegalStateException(
                    "Visual AI (कैमरा विज़न) के लिए Pro AI में Google Gemini या OpenAI API Key डालें।"
                )
            }
        }
    }

    private fun callGeminiVision(b64: String, prompt: String, apiKey: String): String {
        val parts = JSONArray()
            .put(JSONObject().put("text", "$prompt (Answer concisely in Hindi/Hinglish unless asked in English.)"))
            .put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", b64)
                )
            )
        val payload = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", parts))
        )
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("Gemini Vision (${resp.code}): ${raw.take(120)}")
            return JSONObject(raw)
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()
        }
    }

    private fun callOpenAiVision(b64: String, prompt: String, apiKey: String): String {
        val contentArr = JSONArray()
            .put(JSONObject().put("type", "text").put("text", "$prompt (Answer concisely in Hindi/Hinglish.)"))
            .put(
                JSONObject()
                    .put("type", "image_url")
                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
            )
        val payload = JSONObject()
            .put("model", "gpt-4o-mini")
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", contentArr))
            )
            .put("max_tokens", 500)

        val req = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("OpenAI Vision (${resp.code}): ${raw.take(120)}")
            return JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        }
    }
}
