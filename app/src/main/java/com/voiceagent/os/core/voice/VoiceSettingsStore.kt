package com.voiceagent.os.core.voice

import android.content.Context

enum class SttEngineMode(val label: String) {
    AUTO("Auto (Groq Whisper / Native)"),
    GROQ_WHISPER("Groq Whisper v3 Turbo"),
    NATIVE("Android Native STT")
}

enum class TtsEngineMode(val label: String) {
    AUTO("Auto (ElevenLabs / OpenAI / Native)"),
    ELEVENLABS("ElevenLabs Flash v2.5"),
    OPENAI_HD("OpenAI HD TTS"),
    NATIVE("Android Native TTS")
}

data class VoiceSettings(
    val groqApiKey: String = "",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "EXAVITQu4vr4xnSDxMaL",
    val openAiApiKey: String = "",
    val sttMode: SttEngineMode = SttEngineMode.AUTO,
    val ttsMode: TtsEngineMode = TtsEngineMode.AUTO
)

object VoiceSettingsStore {
    private const val PREFS_NAME = "voice_agent_pro_prefs"
    private const val KEY_GROQ = "groq_api_key"
    private const val KEY_ELEVEN = "elevenlabs_api_key"
    private const val KEY_ELEVEN_VOICE = "elevenlabs_voice_id"
    private const val KEY_OPENAI = "openai_api_key"
    private const val KEY_STT_MODE = "stt_mode"
    private const val KEY_TTS_MODE = "tts_mode"

    fun load(context: Context): VoiceSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sttName = prefs.getString(KEY_STT_MODE, SttEngineMode.AUTO.name) ?: SttEngineMode.AUTO.name
        val ttsName = prefs.getString(KEY_TTS_MODE, TtsEngineMode.AUTO.name) ?: TtsEngineMode.AUTO.name

        return VoiceSettings(
            groqApiKey = prefs.getString(KEY_GROQ, "") ?: "",
            elevenLabsApiKey = prefs.getString(KEY_ELEVEN, "") ?: "",
            elevenLabsVoiceId = prefs.getString(KEY_ELEVEN_VOICE, "EXAVITQu4vr4xnSDxMaL")
                ?: "EXAVITQu4vr4xnSDxMaL",
            openAiApiKey = prefs.getString(KEY_OPENAI, "") ?: "",
            sttMode = runCatching { SttEngineMode.valueOf(sttName) }.getOrDefault(SttEngineMode.AUTO),
            ttsMode = runCatching { TtsEngineMode.valueOf(ttsName) }.getOrDefault(TtsEngineMode.AUTO)
        )
    }

    fun save(context: Context, settings: VoiceSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_GROQ, settings.groqApiKey.trim())
            .putString(KEY_ELEVEN, settings.elevenLabsApiKey.trim())
            .putString(KEY_ELEVEN_VOICE, settings.elevenLabsVoiceId.trim().ifBlank { "EXAVITQu4vr4xnSDxMaL" })
            .putString(KEY_OPENAI, settings.openAiApiKey.trim())
            .putString(KEY_STT_MODE, settings.sttMode.name)
            .putString(KEY_TTS_MODE, settings.ttsMode.name)
            .apply()
    }
}
