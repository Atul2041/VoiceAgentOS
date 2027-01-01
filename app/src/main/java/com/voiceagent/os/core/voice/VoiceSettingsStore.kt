package com.voiceagent.os.core.voice

import android.content.Context

enum class SttEngineMode(val label: String) {
    AUTO("Auto (Groq Whisper / Native)"),
    GROQ_WHISPER("Groq Whisper v3 Turbo"),
    NATIVE("Android Native STT")
}

enum class TtsEngineMode(val label: String) {
    AUTO("Auto (Cartesia / ElevenLabs / OpenAI / Native)"),
    OMNIVOICE("OmniVoice Server (Clone)"),
    CARTESIA("Cartesia Sonic TTS"),
    ELEVENLABS("ElevenLabs Flash v2.5"),
    OPENAI_HD("OpenAI HD TTS"),
    NATIVE("Android Native TTS")
}

enum class LlmProviderMode(val label: String) {
    AUTO("Auto (Gemini / DeepSeek / Groq / OpenAI)"),
    GEMINI("Google Gemini 2.5 Flash"),
    DEEPSEEK("DeepSeek V3"),
    GROQ("Groq Llama 3.3 70B"),
    OPENAI("OpenAI GPT-4o Mini")
}

data class VoiceSettings(
    val groqApiKey: String = "",
    val geminiApiKey: String = "",
    val deepSeekApiKey: String = "",
    val cartesiaApiKey: String = "",
    val cartesiaVoiceId: String = "f786b574-daa5-4673-aa0c-cbe3e8534c02",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "EXAVITQu4vr4xnSDxMaL",
    val openAiApiKey: String = "",
    val omniVoiceUrl: String = "",
    val sttMode: SttEngineMode = SttEngineMode.AUTO,
    val ttsMode: TtsEngineMode = TtsEngineMode.AUTO,
    val llmMode: LlmProviderMode = LlmProviderMode.AUTO,
    val autoStartOnBoot: Boolean = false
)

object VoiceSettingsStore {
    private const val PREFS_NAME = "voice_agent_pro_prefs"
    private const val KEY_GROQ = "groq_api_key"
    private const val KEY_GEMINI = "gemini_api_key"
    private const val KEY_DEEPSEEK = "deepseek_api_key"
    private const val KEY_CARTESIA = "cartesia_api_key"
    private const val KEY_CARTESIA_VOICE = "cartesia_voice_id"
    private const val KEY_ELEVEN = "elevenlabs_api_key"
    private const val KEY_ELEVEN_VOICE = "elevenlabs_voice_id"
    private const val KEY_OPENAI = "openai_api_key"
    private const val KEY_OMNIVOICE_URL = "omnivoice_url"
    private const val KEY_STT_MODE = "stt_mode"
    private const val KEY_TTS_MODE = "tts_mode"
    private const val KEY_LLM_MODE = "llm_mode"
    private const val KEY_BOOT_AUTO = "auto_start_on_boot"

    fun load(context: Context): VoiceSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sttName = prefs.getString(KEY_STT_MODE, SttEngineMode.AUTO.name) ?: SttEngineMode.AUTO.name
        val ttsName = prefs.getString(KEY_TTS_MODE, TtsEngineMode.AUTO.name) ?: TtsEngineMode.AUTO.name
        val llmName = prefs.getString(KEY_LLM_MODE, LlmProviderMode.AUTO.name) ?: LlmProviderMode.AUTO.name

        return VoiceSettings(
            groqApiKey = prefs.getString(KEY_GROQ, "") ?: "",
            geminiApiKey = prefs.getString(KEY_GEMINI, "") ?: "",
            deepSeekApiKey = prefs.getString(KEY_DEEPSEEK, "") ?: "",
            cartesiaApiKey = prefs.getString(KEY_CARTESIA, "") ?: "",
            cartesiaVoiceId = prefs.getString(KEY_CARTESIA_VOICE, "f786b574-daa5-4673-aa0c-cbe3e8534c02")
                ?: "f786b574-daa5-4673-aa0c-cbe3e8534c02",
            elevenLabsApiKey = prefs.getString(KEY_ELEVEN, "") ?: "",
            elevenLabsVoiceId = prefs.getString(KEY_ELEVEN_VOICE, "EXAVITQu4vr4xnSDxMaL")
                ?: "EXAVITQu4vr4xnSDxMaL",
            openAiApiKey = prefs.getString(KEY_OPENAI, "") ?: "",
            omniVoiceUrl = prefs.getString(KEY_OMNIVOICE_URL, "") ?: "",
            sttMode = runCatching { SttEngineMode.valueOf(sttName) }.getOrDefault(SttEngineMode.AUTO),
            ttsMode = runCatching { TtsEngineMode.valueOf(ttsName) }.getOrDefault(TtsEngineMode.AUTO),
            llmMode = runCatching { LlmProviderMode.valueOf(llmName) }.getOrDefault(LlmProviderMode.AUTO),
            autoStartOnBoot = prefs.getBoolean(KEY_BOOT_AUTO, false)
        )
    }

    fun save(context: Context, settings: VoiceSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_GROQ, settings.groqApiKey.trim())
            .putString(KEY_GEMINI, settings.geminiApiKey.trim())
            .putString(KEY_DEEPSEEK, settings.deepSeekApiKey.trim())
            .putString(KEY_CARTESIA, settings.cartesiaApiKey.trim())
            .putString(
                KEY_CARTESIA_VOICE,
                settings.cartesiaVoiceId.trim().ifBlank { "f786b574-daa5-4673-aa0c-cbe3e8534c02" }
            )
            .putString(KEY_ELEVEN, settings.elevenLabsApiKey.trim())
            .putString(KEY_ELEVEN_VOICE, settings.elevenLabsVoiceId.trim().ifBlank { "EXAVITQu4vr4xnSDxMaL" })
            .putString(KEY_OPENAI, settings.openAiApiKey.trim())
            .putString(KEY_OMNIVOICE_URL, settings.omniVoiceUrl.trim().trimEnd('/'))
            .putString(KEY_STT_MODE, settings.sttMode.name)
            .putString(KEY_TTS_MODE, settings.ttsMode.name)
            .putString(KEY_LLM_MODE, settings.llmMode.name)
            .putBoolean(KEY_BOOT_AUTO, settings.autoStartOnBoot)
            .apply()
    }
}
