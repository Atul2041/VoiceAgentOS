package com.voiceagent.os.core.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object ProVoiceClients {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun transcribeWithGroqWhisper(
        audioFile: File,
        apiKey: String,
        languageCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val langIso = languageCode.substringBefore("-").lowercase().ifBlank { "en" }
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    audioFile.name,
                    audioFile.asRequestBody("audio/mp4".toMediaType())
                )
                .addFormDataPart("model", "whisper-large-v3-turbo")
                .addFormDataPart("language", langIso)
                .addFormDataPart("response_format", "json")
                .build()

            val request = Request.Builder()
                .url("https://api.groq.com/openai/v1/audio/transcriptions")
                .header("Authorization", "Bearer $apiKey")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Groq STT (${response.code}): ${extractError(raw)}")
                }
                JSONObject(raw).optString("text").trim()
            }
        }
    }

    /**
     * Open-Source Self-Hosted STT (Faster-Whisper / Whisper.cpp / Speaches / LocalAI).
     * Expects an OpenAI-compatible POST /v1/audio/transcriptions endpoint.
     */
    suspend fun transcribeWithSelfHostedWhisper(
        audioFile: File,
        serverUrl: String,
        languageCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = serverUrl.trim().trimEnd('/')
            require(base.startsWith("http://") || base.startsWith("https://")) { "Invalid STT server URL" }
            val endpoint = if (base.endsWith("/audio/transcriptions")) base else "$base/v1/audio/transcriptions"
            val langIso = languageCode.substringBefore("-").lowercase().ifBlank { "en" }
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    audioFile.name,
                    audioFile.asRequestBody("audio/mp4".toMediaType())
                )
                .addFormDataPart("model", "whisper-1")
                .addFormDataPart("language", langIso)
                .addFormDataPart("response_format", "json")
                .build()

            val request = Request.Builder()
                .url(endpoint)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Open Whisper STT (${response.code}): ${extractError(raw)}")
                }
                JSONObject(raw).optString("text").trim()
            }
        }
    }

    /**
     * Open-Source Self-Hosted TTS (Kokoro-82M FastAPI / Chatterbox MIT / VoxCPM2 / Piper / Sherpa-ONNX HTTP).
     * Expects an OpenAI-compatible POST /v1/audio/speech endpoint returning audio/mpeg or audio/wav.
     */
    suspend fun synthesizeWithOpenSourceTts(
        context: Context,
        text: String,
        serverUrl: String,
        voiceName: String,
        languageCode: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val base = serverUrl.trim().trimEnd('/')
            require(base.startsWith("http://") || base.startsWith("https://")) { "Invalid Open TTS URL" }
            val endpoint = if (base.endsWith("/audio/speech")) base else "$base/v1/audio/speech"
            val voice = voiceName.trim().ifBlank {
                if (languageCode.startsWith("hi", true)) "hf_alpha" else "af_heart"
            }
            val payload = JSONObject()
                .put("model", "kokoro")
                .put("input", text)
                .put("voice", voice)
                .put("response_format", "mp3")

            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IllegalStateException("Open TTS (${response.code}): ${extractError(err)}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IllegalStateException("Empty audio from Open TTS server")
                val ext = if (response.header("Content-Type")?.contains("wav", true) == true) "wav" else "mp3"
                val outFile = File(context.cacheDir, "tts_open_${System.currentTimeMillis()}.$ext")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    suspend fun synthesizeWithElevenLabs(
        context: Context,
        text: String,
        apiKey: String,
        voiceId: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("text", text)
                .put("model_id", "eleven_flash_v2_5")
                .put(
                    "voice_settings",
                    JSONObject()
                        .put("stability", 0.45)
                        .put("similarity_boost", 0.8)
                )

            val request = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                .header("xi-api-key", apiKey)
                .header("Accept", "audio/mpeg")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IllegalStateException("ElevenLabs (${response.code}): ${extractError(err)}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IllegalStateException("Empty audio from ElevenLabs")
                val outFile = File(context.cacheDir, "tts_eleven_${System.currentTimeMillis()}.mp3")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    suspend fun synthesizeWithOpenAi(
        context: Context,
        text: String,
        apiKey: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("model", "gpt-4o-mini-tts")
                .put("input", text)
                .put("voice", "coral")

            val request = Request.Builder()
                .url("https://api.openai.com/v1/audio/speech")
                .header("Authorization", "Bearer $apiKey")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IllegalStateException("OpenAI TTS (${response.code}): ${extractError(err)}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IllegalStateException("Empty audio from OpenAI TTS")
                val outFile = File(context.cacheDir, "tts_openai_${System.currentTimeMillis()}.mp3")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    suspend fun synthesizeWithCartesia(
        context: Context,
        text: String,
        apiKey: String,
        voiceId: String,
        languageCode: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val langIso = languageCode.substringBefore("-").lowercase().ifBlank { "en" }
            val payload = JSONObject()
                .put("model_id", "sonic-2")
                .put("transcript", text)
                .put(
                    "voice",
                    JSONObject()
                        .put("mode", "id")
                        .put("id", voiceId)
                )
                .put(
                    "output_format",
                    JSONObject()
                        .put("container", "mp3")
                        .put("bit_rate", 128000)
                        .put("sample_rate", 44100)
                )
                .put("language", langIso)

            val request = Request.Builder()
                .url("https://api.cartesia.ai/tts/bytes")
                .header("X-API-Key", apiKey)
                .header("Cartesia-Version", "2024-06-10")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IllegalStateException("Cartesia (${response.code}): ${extractError(err)}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IllegalStateException("Empty audio from Cartesia")
                val outFile = File(context.cacheDir, "tts_cartesia_${System.currentTimeMillis()}.mp3")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    suspend fun synthesizeWithOmniVoice(
        context: Context,
        text: String,
        serverUrl: String,
        languageCode: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val langName = com.voiceagent.os.core.i18n.AuraAppLanguage.fromTag(languageCode).label
            val payload = JSONObject()
                .put("text", text)
                .put("language", langName)

            val request = Request.Builder()
                .url("${serverUrl.trimEnd('/')}/api/tts")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IllegalStateException("OmniVoice (${response.code}): ${extractError(err)}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IllegalStateException("Empty audio from OmniVoice")
                val outFile = File(context.cacheDir, "tts_omni_${System.currentTimeMillis()}.wav")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    private fun extractError(raw: String): String {
        return runCatching {
            val json = JSONObject(raw)
            json.optJSONObject("error")?.optString("message")
                ?: json.optString("detail").ifBlank { raw.take(120) }
        }.getOrDefault(raw.take(120))
    }
}
