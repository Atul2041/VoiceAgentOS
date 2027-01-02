package com.voiceagent.os.core.voice

import android.content.Context

enum class SttEngineMode(val label: String) {
    AUTO("Auto (Open Whisper / Groq / Native)"),
    SELF_HOSTED_WHISPER("Open Whisper (Faster-Whisper / Whisper.cpp)"),
    GROQ_WHISPER("Groq Whisper v3 Turbo"),
    NATIVE("Android Native STT")
}

enum class TtsEngineMode(val label: String) {
    AUTO("Auto (Open TTS / PC Edge-TTS / Cartesia / Native)"),
    OPEN_SOURCE_TTS("Open TTS (Kokoro-82M / Chatterbox / Piper)"),
    PC_EDGE_TTS("Edge-TTS (PC Link • FREE)"),
    OMNIVOICE("OmniVoice Server (Clone)"),
    CARTESIA("Cartesia Sonic TTS"),
    ELEVENLABS("ElevenLabs Flash v2.5"),
    OPENAI_HD("OpenAI HD TTS"),
    NATIVE("Android Neural TTS")
}

enum class LlmProviderMode(val label: String) {
    AUTO("Auto (Claude / DeepSeek / OpenRouter)"),
    CLAUDE("Claude (Anthropic • Prompt Cache)"),
    DEEPSEEK("DeepSeek V3"),
    OPENROUTER("OpenRouter (FREE)"),
    CUSTOM_LOCAL("Ollama / Local PC"),
    GEMINI("Google Gemini 2.5"),
    GROQ("Groq Llama 3.3"),
    OPENAI("GPT-4o Mini")
}

data class VoiceSettings(
    val groqApiKey: String = "",
    val geminiApiKey: String = "",
    val deepSeekApiKey: String = "",
    val claudeApiKey: String = "",
    val claudeModel: String = "claude-haiku-5-5",
    val openRouterApiKey: String = "",
    val customLlmUrl: String = "",
    val customLlmModel: String = "qwen2.5:7b",
    val cartesiaApiKey: String = "",
    val cartesiaVoiceId: String = "f786b574-daa5-4673-aa0c-cbe3e8534c02",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "EXAVITQu4vr4xnSDxMaL",
    val openAiApiKey: String = "",
    val omniVoiceUrl: String = "",
    val openTtsUrl: String = "",
    val openTtsVoice: String = "af_heart",
    val openSttUrl: String = "",
    val pcLinkUrl: String = "",
    val pcLinkToken: String = "",
    val pcEdgeVoice: String = "hi-IN-SwaraNeural",
    val useAnimeArtwork: Boolean = true,
    val use3DAvatar: Boolean = true,
    val customVrmStamp: Long = 0L,
    val sttMode: SttEngineMode = SttEngineMode.AUTO,
    val ttsMode: TtsEngineMode = TtsEngineMode.AUTO,
    val llmMode: LlmProviderMode = LlmProviderMode.AUTO,
    val autoStartOnBoot: Boolean = false,
    val assistantName: String = "AURA AI",
    val characterThemeId: String = "saree",
    val personalityId: String = "professional",
    val autoReplyEnabled: Boolean = false,
    val autoReplyMessage: String = "I am currently busy — AURA AI has noted your message. I will reply shortly.",
    val callAnnouncerEnabled: Boolean = false,
    val githubToken: String = "",
    val githubRepo: String = "",
    val githubRepoPrivate: Boolean = false
)

object VoiceSettingsStore {
    private const val PREFS_NAME = "voice_agent_pro_prefs"
    private const val KEY_GROQ = "groq_api_key"
    private const val KEY_GEMINI = "gemini_api_key"
    private const val KEY_DEEPSEEK = "deepseek_api_key"
    private const val KEY_CLAUDE = "claude_api_key"
    private const val KEY_CLAUDE_MODEL = "claude_model"
    private const val KEY_OPENROUTER = "openrouter_api_key"
    private const val KEY_CUSTOM_LLM_URL = "custom_llm_url"
    private const val KEY_CUSTOM_LLM_MODEL = "custom_llm_model"
    private const val KEY_CARTESIA = "cartesia_api_key"
    private const val KEY_CARTESIA_VOICE = "cartesia_voice_id"
    private const val KEY_ELEVEN = "elevenlabs_api_key"
    private const val KEY_ELEVEN_VOICE = "elevenlabs_voice_id"
    private const val KEY_OPENAI = "openai_api_key"
    private const val KEY_OMNIVOICE_URL = "omnivoice_url"
    private const val KEY_OPEN_TTS_URL = "open_tts_url"
    private const val KEY_OPEN_TTS_VOICE = "open_tts_voice"
    private const val KEY_OPEN_STT_URL = "open_stt_url"
    private const val KEY_PC_LINK_URL = "pc_link_url"
    private const val KEY_PC_LINK_TOKEN = "pc_link_token"
    private const val KEY_PC_EDGE_VOICE = "pc_edge_voice"
    private const val KEY_ANIME_ART = "use_anime_artwork"
    private const val KEY_USE_3D_AVATAR = "use_3d_avatar_v1"
    private const val KEY_CUSTOM_VRM_STAMP = "custom_vrm_stamp"
    private const val KEY_STT_MODE = "stt_mode"
    private const val KEY_TTS_MODE = "tts_mode"
    private const val KEY_LLM_MODE = "llm_mode"
    private const val KEY_BOOT_AUTO = "auto_start_on_boot"
    private const val KEY_ASSISTANT_NAME = "assistant_name"
    private const val KEY_CHARACTER_THEME = "character_theme_id"
    private const val KEY_PERSONALITY = "personality_id"
    private const val KEY_AUTO_REPLY = "whatsapp_auto_reply_enabled"
    private const val KEY_AUTO_REPLY_MSG = "whatsapp_auto_reply_msg"
    private const val KEY_CALL_ANNOUNCER = "call_announcer_enabled"
    private const val KEY_GH_TOKEN = "github_builder_token"
    private const val KEY_GH_REPO = "github_builder_repo"
    private const val KEY_GH_PRIVATE = "github_builder_private"

    fun load(context: Context): VoiceSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sttName = prefs.getString(KEY_STT_MODE, SttEngineMode.AUTO.name) ?: SttEngineMode.AUTO.name
        val ttsName = prefs.getString(KEY_TTS_MODE, TtsEngineMode.AUTO.name) ?: TtsEngineMode.AUTO.name
        val llmName = prefs.getString(KEY_LLM_MODE, LlmProviderMode.AUTO.name) ?: LlmProviderMode.AUTO.name

        return VoiceSettings(
            groqApiKey = prefs.getString(KEY_GROQ, "") ?: "",
            geminiApiKey = prefs.getString(KEY_GEMINI, "") ?: "",
            deepSeekApiKey = prefs.getString(KEY_DEEPSEEK, "") ?: "",
            claudeApiKey = prefs.getString(KEY_CLAUDE, "") ?: "",
            claudeModel = prefs.getString(KEY_CLAUDE_MODEL, "claude-haiku-5-5")?.ifBlank { "claude-haiku-5-5" } ?: "claude-haiku-5-5",
            openRouterApiKey = prefs.getString(KEY_OPENROUTER, "") ?: "",
            customLlmUrl = prefs.getString(KEY_CUSTOM_LLM_URL, "") ?: "",
            customLlmModel = prefs.getString(KEY_CUSTOM_LLM_MODEL, "qwen2.5:7b")?.ifBlank { "qwen2.5:7b" } ?: "qwen2.5:7b",
            cartesiaApiKey = prefs.getString(KEY_CARTESIA, "") ?: "",
            cartesiaVoiceId = prefs.getString(KEY_CARTESIA_VOICE, "f786b574-daa5-4673-aa0c-cbe3e8534c02")
                ?: "f786b574-daa5-4673-aa0c-cbe3e8534c02",
            elevenLabsApiKey = prefs.getString(KEY_ELEVEN, "") ?: "",
            elevenLabsVoiceId = prefs.getString(KEY_ELEVEN_VOICE, "EXAVITQu4vr4xnSDxMaL")
                ?: "EXAVITQu4vr4xnSDxMaL",
            openAiApiKey = prefs.getString(KEY_OPENAI, "") ?: "",
            omniVoiceUrl = prefs.getString(KEY_OMNIVOICE_URL, "") ?: "",
            openTtsUrl = prefs.getString(KEY_OPEN_TTS_URL, "") ?: "",
            openTtsVoice = prefs.getString(KEY_OPEN_TTS_VOICE, "af_heart")?.ifBlank { "af_heart" } ?: "af_heart",
            openSttUrl = prefs.getString(KEY_OPEN_STT_URL, "") ?: "",
            pcLinkUrl = prefs.getString(KEY_PC_LINK_URL, "") ?: "",
            pcLinkToken = prefs.getString(KEY_PC_LINK_TOKEN, "") ?: "",
            pcEdgeVoice = prefs.getString(KEY_PC_EDGE_VOICE, "hi-IN-SwaraNeural")?.ifBlank { "hi-IN-SwaraNeural" } ?: "hi-IN-SwaraNeural",
            useAnimeArtwork = prefs.getBoolean(KEY_ANIME_ART, true),
            use3DAvatar = prefs.getBoolean(KEY_USE_3D_AVATAR, true),
            customVrmStamp = prefs.getLong(KEY_CUSTOM_VRM_STAMP, 0L),
            sttMode = runCatching { SttEngineMode.valueOf(sttName) }.getOrDefault(SttEngineMode.AUTO),
            ttsMode = runCatching { TtsEngineMode.valueOf(ttsName) }.getOrDefault(TtsEngineMode.AUTO),
            llmMode = runCatching { LlmProviderMode.valueOf(llmName) }.getOrDefault(LlmProviderMode.AUTO),
            autoStartOnBoot = prefs.getBoolean(KEY_BOOT_AUTO, false),
            assistantName = prefs.getString(KEY_ASSISTANT_NAME, "AURA AI")?.ifBlank { "AURA AI" } ?: "AURA AI",
            characterThemeId = prefs.getString(KEY_CHARACTER_THEME, "saree") ?: "saree",
            personalityId = prefs.getString(KEY_PERSONALITY, "professional") ?: "professional",
            autoReplyEnabled = prefs.getBoolean(KEY_AUTO_REPLY, false),
            autoReplyMessage = prefs.getString(
                KEY_AUTO_REPLY_MSG,
                "I am currently busy — AURA AI has noted your message. I will reply shortly."
            ) ?: "I am currently busy — AURA AI has noted your message. I will reply shortly.",
            callAnnouncerEnabled = prefs.getBoolean(KEY_CALL_ANNOUNCER, false),
            githubToken = prefs.getString(KEY_GH_TOKEN, "") ?: "",
            githubRepo = prefs.getString(KEY_GH_REPO, "") ?: "",
            githubRepoPrivate = prefs.getBoolean(KEY_GH_PRIVATE, false)
        )
    }

    fun save(context: Context, settings: VoiceSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_GROQ, settings.groqApiKey.trim())
            .putString(KEY_GEMINI, settings.geminiApiKey.trim())
            .putString(KEY_DEEPSEEK, settings.deepSeekApiKey.trim())
            .putString(KEY_CLAUDE, settings.claudeApiKey.trim())
            .putString(KEY_CLAUDE_MODEL, settings.claudeModel.trim().ifBlank { "claude-haiku-5-5" })
            .putString(KEY_OPENROUTER, settings.openRouterApiKey.trim())
            .putString(KEY_CUSTOM_LLM_URL, settings.customLlmUrl.trim().trimEnd('/'))
            .putString(KEY_CUSTOM_LLM_MODEL, settings.customLlmModel.trim().ifBlank { "qwen2.5:7b" })
            .putString(KEY_CARTESIA, settings.cartesiaApiKey.trim())
            .putString(
                KEY_CARTESIA_VOICE,
                settings.cartesiaVoiceId.trim().ifBlank { "f786b574-daa5-4673-aa0c-cbe3e8534c02" }
            )
            .putString(KEY_ELEVEN, settings.elevenLabsApiKey.trim())
            .putString(KEY_ELEVEN_VOICE, settings.elevenLabsVoiceId.trim().ifBlank { "EXAVITQu4vr4xnSDxMaL" })
            .putString(KEY_OPENAI, settings.openAiApiKey.trim())
            .putString(KEY_OMNIVOICE_URL, settings.omniVoiceUrl.trim().trimEnd('/'))
            .putString(KEY_OPEN_TTS_URL, settings.openTtsUrl.trim().trimEnd('/'))
            .putString(KEY_OPEN_TTS_VOICE, settings.openTtsVoice.trim().ifBlank { "af_heart" })
            .putString(KEY_OPEN_STT_URL, settings.openSttUrl.trim().trimEnd('/'))
            .putString(KEY_PC_LINK_URL, settings.pcLinkUrl.trim().trimEnd('/'))
            .putString(KEY_PC_LINK_TOKEN, settings.pcLinkToken.trim())
            .putString(KEY_PC_EDGE_VOICE, settings.pcEdgeVoice.trim().ifBlank { "hi-IN-SwaraNeural" })
            .putBoolean(KEY_ANIME_ART, settings.useAnimeArtwork)
            .putBoolean(KEY_USE_3D_AVATAR, settings.use3DAvatar)
            .putLong(KEY_CUSTOM_VRM_STAMP, settings.customVrmStamp)
            .putString(KEY_STT_MODE, settings.sttMode.name)
            .putString(KEY_TTS_MODE, settings.ttsMode.name)
            .putString(KEY_LLM_MODE, settings.llmMode.name)
            .putBoolean(KEY_BOOT_AUTO, settings.autoStartOnBoot)
            .putString(KEY_ASSISTANT_NAME, settings.assistantName.trim().ifBlank { "AURA AI" })
            .putString(KEY_CHARACTER_THEME, settings.characterThemeId.trim().ifBlank { "studio" })
            .putString(KEY_PERSONALITY, settings.personalityId.trim().ifBlank { "professional" })
            .putBoolean(KEY_AUTO_REPLY, settings.autoReplyEnabled)
            .putString(KEY_AUTO_REPLY_MSG, settings.autoReplyMessage.trim())
            .putBoolean(KEY_CALL_ANNOUNCER, settings.callAnnouncerEnabled)
            .putString(KEY_GH_TOKEN, settings.githubToken.trim())
            .putString(KEY_GH_REPO, settings.githubRepo.trim())
            .putBoolean(KEY_GH_PRIVATE, settings.githubRepoPrivate)
            .apply()
    }
}
