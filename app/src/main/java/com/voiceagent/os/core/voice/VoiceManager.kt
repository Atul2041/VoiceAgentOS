package com.voiceagent.os.core.voice

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

enum class VoiceLanguage(val tag: String, val label: String) {
    ENGLISH_US("en-US", "English (US)"),
    ENGLISH("en-IN", "English (India)"),
    SPANISH("es-ES", "Español (Spanish)"),
    FRENCH("fr-FR", "Français (French)"),
    GERMAN("de-DE", "Deutsch (German)"),
    ARABIC("ar-SA", "العربية (Arabic)"),
    CHINESE("zh-CN", "中文 (Chinese)"),
    JAPANESE("ja-JP", "日本語 (Japanese)"),
    KOREAN("ko-KR", "한국어 (Korean)"),
    RUSSIAN("ru-RU", "Русский (Russian)"),
    PORTUGUESE("pt-BR", "Português (Portuguese)"),
    ITALIAN("it-IT", "Italiano (Italian)"),
    TURKISH("tr-TR", "Türkçe (Turkish)"),
    INDONESIAN("id-ID", "Bahasa Indonesia"),
    HINDI("hi-IN", "हिन्दी / Hinglish (Hindi)"),
    GUJARATI("gu-IN", "ગુજરાતી (Gujarati)"),
    MARATHI("mr-IN", "मराठी (Marathi)"),
    BENGALI("bn-IN", "বাংলা (Bengali)"),
    TAMIL("ta-IN", "தமிழ் (Tamil)"),
    TELUGU("te-IN", "తెలుగు (Telugu)"),
    KANNADA("kn-IN", "ಕನ್ನಡ (Kannada)"),
    MALAYALAM("ml-IN", "മലയാളം (Malayalam)"),
    PUNJABI("pa-IN", "ਪੰਜਾਬੀ (Punjabi)"),
    ODIA("or-IN", "ଓଡ଼ିଆ (Odia)"),
    ASSAMESE("as-IN", "অসমীয়া (Assamese)"),
    URDU("ur-IN", "اردو (Urdu)"),
    SANSKRIT("sa-IN", "संस्कृतम् (Sanskrit)"),
    NEPALI("ne-NP", "नेपाली (Nepali)"),
    KONKANI("kok-IN", "कोंकणी (Konkani)"),
    MAITHILI("mai-IN", "मैथिली (Maithili)"),
    SINDHI("sd-IN", "سنڌي (Sindhi)"),
    KASHMIRI("ks-IN", "کٲشُر (Kashmiri)"),
    DOGRI("doi-IN", "डोगरी (Dogri)"),
    MANIPURI("mni-IN", "মৈতৈলোন্ (Manipuri)"),
    BODO("brx-IN", "बड़ो (Bodo)"),
    SANTALI("sat-IN", "ᱥᱟᱱᱛᱟᱲᱤ (Santali)");

    companion object {
        fun fromTag(tag: String): VoiceLanguage {
            val resolved = com.voiceagent.os.core.i18n.AuraAppLanguage.fromTag(tag).tag
            return entries.firstOrNull { it.tag.equals(resolved, ignoreCase = true) }
                ?: entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
                ?: ENGLISH_US
        }
    }
}

class VoiceManager(
    private val context: Context,
    private val onTranscriptReady: (String) -> Unit,
    private val onVoiceError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var audioVisualizer: android.media.audiofx.Visualizer? = null

    private val proRecorder = ProAudioRecorder(context.applicationContext)
    private var amplitudeJob: Job? = null
    private var ttsJob: Job? = null
    private var isProRecording = false

    private val _agentState = MutableStateFlow(AgentState.IDLE)
    val agentState: StateFlow<AgentState> = _agentState.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _speakingText = MutableStateFlow("")
    val speakingText: StateFlow<String> = _speakingText.asStateFlow()

    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isHandsFree = MutableStateFlow(false)
    val isHandsFree: StateFlow<Boolean> = _isHandsFree.asStateFlow()

    private val _isWakeWordEnabled = MutableStateFlow(false)
    val isWakeWordEnabled: StateFlow<Boolean> = _isWakeWordEnabled.asStateFlow()

    private val _language = MutableStateFlow(VoiceLanguage.ENGLISH_US)
    val language: StateFlow<VoiceLanguage> = _language.asStateFlow()

    private val _settings = MutableStateFlow(VoiceSettingsStore.load(context.applicationContext))
    val settings: StateFlow<VoiceSettings> = _settings.asStateFlow()

    init {
        runCatching {
            val cutoff = System.currentTimeMillis() - 3600_000L
            context.cacheDir.listFiles()?.forEach { file ->
                if ((file.name.startsWith("voice_cmd_") || file.name.startsWith("tts_")) &&
                    file.lastModified() < cutoff
                ) {
                    file.delete()
                }
            }
        }
        tts = TextToSpeech(context.applicationContext, this)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _agentState.value = AgentState.SPEAKING
            }

            override fun onDone(utteranceId: String?) {
                if (_agentState.value == AgentState.SPEAKING) {
                    _rmsLevel.value = 0f
                    _speakingText.value = ""
                    _agentState.value = AgentState.IDLE
                    if (_isHandsFree.value && !_isMuted.value) {
                        mainHandler.postDelayed({ startListening() }, 350L)
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (_agentState.value == AgentState.SPEAKING) {
                    _rmsLevel.value = 0f
                    _speakingText.value = ""
                    _agentState.value = AgentState.IDLE
                }
            }
        })
    }

    fun toggleHandsFree() {
        _isHandsFree.value = !_isHandsFree.value
    }

    fun toggleWakeWord() {
        _isWakeWordEnabled.value = !_isWakeWordEnabled.value
        if (_isWakeWordEnabled.value && _agentState.value == AgentState.IDLE) {
            startNativeListening()
        } else if (!_isWakeWordEnabled.value && _agentState.value == AgentState.LISTENING) {
            stopListening()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsLanguage(_language.value)
        }
    }

    fun updateSettings(newSettings: VoiceSettings) {
        VoiceSettingsStore.save(context.applicationContext, newSettings)
        _settings.value = VoiceSettingsStore.load(context.applicationContext)
    }

    fun activeBrainLabel(): String {
        val s = _settings.value
        val claudeShort = when {
            s.claudeModel.contains("haiku", true) -> "Claude Haiku 5.5"
            s.claudeModel.contains("opus", true) -> "Claude Opus 5.6"
            else -> "Claude Sonnet 5.6"
        }
        return when {
            s.llmMode == LlmProviderMode.CLAUDE && s.claudeApiKey.isNotBlank() -> claudeShort
            s.llmMode == LlmProviderMode.DEEPSEEK && s.deepSeekApiKey.isNotBlank() -> "DeepSeek V3"
            s.llmMode == LlmProviderMode.OPENROUTER && s.openRouterApiKey.isNotBlank() -> "OpenRouter Free"
            s.llmMode == LlmProviderMode.CUSTOM_LOCAL && s.customLlmUrl.isNotBlank() -> "Ollama Local"
            s.llmMode == LlmProviderMode.GEMINI && s.geminiApiKey.isNotBlank() -> "Gemini 2.5"
            s.llmMode == LlmProviderMode.GROQ && s.groqApiKey.isNotBlank() -> "Groq Llama 3.3"
            s.llmMode == LlmProviderMode.OPENAI && s.openAiApiKey.isNotBlank() -> "GPT-4o Mini"
            s.llmMode == LlmProviderMode.AUTO && s.claudeApiKey.isNotBlank() -> claudeShort
            s.llmMode == LlmProviderMode.AUTO && s.deepSeekApiKey.isNotBlank() -> "DeepSeek V3"
            s.llmMode == LlmProviderMode.AUTO && s.openRouterApiKey.isNotBlank() -> "OpenRouter Free"
            s.llmMode == LlmProviderMode.AUTO && s.geminiApiKey.isNotBlank() -> "Gemini 2.5"
            s.llmMode == LlmProviderMode.AUTO && s.groqApiKey.isNotBlank() -> "Groq Llama 3.3"
            s.llmMode == LlmProviderMode.AUTO && s.customLlmUrl.isNotBlank() -> "Ollama Local"
            s.llmMode == LlmProviderMode.AUTO && s.openAiApiKey.isNotBlank() -> "GPT-4o Mini"
            else -> "Local Brain"
        }
    }

    fun activeSttLabel(): String {
        val s = _settings.value
        return when {
            s.sttMode == SttEngineMode.NATIVE -> "Native STT"
            s.sttMode == SttEngineMode.SELF_HOSTED_WHISPER && s.openSttUrl.isNotBlank() -> "Open Whisper"
            s.sttMode == SttEngineMode.GROQ_WHISPER && s.groqApiKey.isNotBlank() -> "Groq Whisper v3"
            s.sttMode == SttEngineMode.AUTO && s.openSttUrl.isNotBlank() -> "Open Whisper"
            s.sttMode == SttEngineMode.AUTO && s.groqApiKey.isNotBlank() -> "Groq Whisper v3"
            else -> "Native STT"
        }
    }

    fun activeTtsLabel(): String {
        val s = _settings.value
        return when {
            s.ttsMode == TtsEngineMode.NATIVE -> "Neural TTS"
            s.ttsMode == TtsEngineMode.OPEN_SOURCE_TTS && s.openTtsUrl.isNotBlank() -> "Open TTS (Kokoro)"
            s.ttsMode == TtsEngineMode.PC_EDGE_TTS && s.pcLinkUrl.isNotBlank() -> "Edge-TTS (PC)"
            s.ttsMode == TtsEngineMode.OMNIVOICE && s.omniVoiceUrl.isNotBlank() -> "OmniVoice"
            s.ttsMode == TtsEngineMode.CARTESIA && s.cartesiaApiKey.isNotBlank() -> "Cartesia Sonic"
            s.ttsMode == TtsEngineMode.ELEVENLABS && s.elevenLabsApiKey.isNotBlank() -> "ElevenLabs HD"
            s.ttsMode == TtsEngineMode.OPENAI_HD && s.openAiApiKey.isNotBlank() -> "OpenAI HD"
            s.ttsMode == TtsEngineMode.AUTO && s.openTtsUrl.isNotBlank() -> "Open TTS (Kokoro)"
            s.ttsMode == TtsEngineMode.AUTO && s.pcLinkUrl.isNotBlank() -> "Edge-TTS (PC)"
            s.ttsMode == TtsEngineMode.AUTO && s.cartesiaApiKey.isNotBlank() -> "Cartesia Sonic"
            s.ttsMode == TtsEngineMode.AUTO && s.elevenLabsApiKey.isNotBlank() -> "ElevenLabs HD"
            s.ttsMode == TtsEngineMode.AUTO && s.openAiApiKey.isNotBlank() -> "OpenAI HD"
            s.ttsMode == TtsEngineMode.AUTO && s.omniVoiceUrl.isNotBlank() -> "OmniVoice"
            else -> "Neural TTS"
        }
    }

    private fun shouldUseProStt(): Boolean {
        val s = _settings.value
        if (s.sttMode == SttEngineMode.NATIVE) return false
        return s.openSttUrl.isNotBlank() || s.groqApiKey.isNotBlank()
    }

    private fun shouldUseGroqStt(): Boolean = shouldUseProStt()

    /**
     * Picks the highest-quality neural/network voice installed on the phone for the selected
     * language (preferring warm female/natural voices over robotic compact voices).
     */
    private fun applyTtsLanguage(lang: VoiceLanguage) {
        val locale = Locale.forLanguageTag(lang.tag)
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.forLanguageTag("en-US"))
        }
        runCatching {
            val engine = tts ?: return@runCatching
            val voices = engine.voices ?: return@runCatching
            val targetBase = locale.language.lowercase(Locale.ROOT)
            val best = voices
                .filter { v ->
                    v.locale.language.equals(targetBase, ignoreCase = true)
                }
                .maxByOrNull { v ->
                    var score = v.quality
                    if (v.locale.country.equals(locale.country, ignoreCase = true)) score += 120
                    if (v.isNetworkConnectionRequired) score += 90 // usually Google Neural / WaveNet
                    val nm = v.name.lowercase(Locale.ROOT)
                    if (nm.contains("network") || nm.contains("neural") || nm.contains("wavenet")) score += 80
                    if (nm.contains("female") || nm.contains("hie") || nm.contains("guf") || nm.contains("sfg") || nm.contains("end")) score += 35
                    if (nm.contains("local")) score += 15
                    score
                }
            if (best != null) {
                engine.voice = best
            }
        }
    }

    fun setLanguage(lang: VoiceLanguage) {
        _language.value = lang
        if (ttsReady) {
            applyTtsLanguage(lang)
        }
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
        if (_isMuted.value) {
            stopSpeaking()
        }
    }

    fun startListening() {
        stopSpeaking()
        if (shouldUseProStt()) {
            startProRecording()
        } else {
            startNativeListening()
        }
    }

    fun stopListening() {
        if (isProRecording) {
            stopProRecordingAndTranscribe()
        } else {
            mainHandler.post {
                speechRecognizer?.stopListening()
                if (_agentState.value == AgentState.LISTENING) {
                    _agentState.value = AgentState.IDLE
                }
                _rmsLevel.value = 0f
            }
        }
    }

    private fun startProRecording() {
        try {
            proRecorder.startRecording()
            isProRecording = true
            _agentState.value = AgentState.LISTENING
            _partialTranscript.value = "Listening with Whisper Pro Mic..."
            amplitudeJob?.cancel()
            amplitudeJob = scope.launch {
                val startedAt = System.currentTimeMillis()
                while (isActive && isProRecording) {
                    _rmsLevel.value = proRecorder.getNormalizedAmplitude()
                    if (System.currentTimeMillis() - startedAt > 15000L) {
                        stopProRecordingAndTranscribe()
                        break
                    }
                    delay(65)
                }
            }
        } catch (e: Exception) {
            isProRecording = false
            _agentState.value = AgentState.IDLE
            onVoiceError("Pro Mic error: ${e.localizedMessage}")
        }
    }

    private fun stopProRecordingAndTranscribe() {
        isProRecording = false
        amplitudeJob?.cancel()
        _rmsLevel.value = 0f
        _partialTranscript.value = ""

        val audioFile = proRecorder.stopAndGetFile()
        if (audioFile == null) {
            _agentState.value = AgentState.IDLE
            onVoiceError("No audio captured.")
            return
        }

        val s = _settings.value
        val useSelfHosted = (s.sttMode == SttEngineMode.SELF_HOSTED_WHISPER || s.sttMode == SttEngineMode.AUTO) &&
            s.openSttUrl.isNotBlank()
        val langTag = _language.value.tag
        _agentState.value = AgentState.THINKING

        scope.launch {
            val result = if (useSelfHosted) {
                ProVoiceClients.transcribeWithSelfHostedWhisper(audioFile, s.openSttUrl, langTag)
            } else {
                ProVoiceClients.transcribeWithGroqWhisper(audioFile, s.groqApiKey, langTag)
            }
            runCatching { audioFile.delete() }
            result.onSuccess { transcript ->
                if (transcript.isNotBlank()) {
                    onTranscriptReady(transcript)
                } else {
                    _agentState.value = AgentState.IDLE
                    onVoiceError("Could not hear clearly. Please try again.")
                }
            }.onFailure { err ->
                _agentState.value = AgentState.IDLE
                onVoiceError(err.localizedMessage ?: "Groq STT त्रुटि।")
            }
        }
    }

    private fun startNativeListening() {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onVoiceError("इस फ़ोन में Speech Recognition उपलब्ध नहीं है।")
                return@post
            }

            _partialTranscript.value = ""
            _rmsLevel.value = 0f

            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createListener())
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, _language.value.tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _agentState.value = AgentState.LISTENING
            speechRecognizer?.startListening(intent)
        }
    }

    private fun releaseVisualizer() {
        runCatching {
            audioVisualizer?.enabled = false
            audioVisualizer?.release()
        }
        audioVisualizer = null
    }

    private fun attachVisualizer(audioSessionId: Int) {
        releaseVisualizer()
        runCatching {
            val viz = android.media.audiofx.Visualizer(audioSessionId)
            val range = android.media.audiofx.Visualizer.getCaptureSizeRange()
            viz.captureSize = range[0].coerceAtLeast(128)
            viz.setDataCaptureListener(
                object : android.media.audiofx.Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: android.media.audiofx.Visualizer?, waveform: ByteArray?, samplingRate: Int) {
                        if (waveform == null || waveform.isEmpty() || _agentState.value != AgentState.SPEAKING) return
                        var sum = 0.0
                        for (b in waveform) {
                            val centered = (b.toInt() and 0xFF) - 128
                            sum += (centered * centered)
                        }
                        val rms = kotlin.math.sqrt(sum / waveform.size) / 64.0
                        _rmsLevel.value = rms.toFloat().coerceIn(0f, 1f)
                    }

                    override fun onFftDataCapture(v: android.media.audiofx.Visualizer?, fft: ByteArray?, samplingRate: Int) {}
                },
                android.media.audiofx.Visualizer.getMaxCaptureRate() / 2,
                true,
                false
            )
            viz.enabled = true
            audioVisualizer = viz
        }
    }

    fun speak(text: String) {
        if (_isMuted.value || text.isBlank()) return
        val s = _settings.value
        val p = com.voiceagent.os.core.agent.AuraPersonality.fromId(s.personalityId)
        _speakingText.value = text
        _speechRate.value = p.ttsRate

        val useOpenTts = (s.ttsMode == TtsEngineMode.OPEN_SOURCE_TTS || s.ttsMode == TtsEngineMode.AUTO) &&
            s.openTtsUrl.isNotBlank()
        if (useOpenTts) {
            ttsJob?.cancel()
            ttsJob = scope.launch {
                _agentState.value = AgentState.SPEAKING
                val res = ProVoiceClients.synthesizeWithOpenSourceTts(
                    context = context.applicationContext,
                    text = text,
                    serverUrl = s.openTtsUrl,
                    voiceName = s.openTtsVoice,
                    languageCode = _language.value.tag
                )
                res.onSuccess { file ->
                    playAudioFile(file)
                }.onFailure { err ->
                    onVoiceError("Open TTS Fallback → Neural TTS (${err.localizedMessage})")
                    speakNative(text)
                }
            }
            return
        }

        val usePcEdge = (s.ttsMode == TtsEngineMode.PC_EDGE_TTS || s.ttsMode == TtsEngineMode.AUTO) &&
            com.voiceagent.os.core.pc.PcLinkClient.isConfigured(s)
        if (usePcEdge) {
            ttsJob?.cancel()
            ttsJob = scope.launch {
                _agentState.value = AgentState.SPEAKING
                val res = com.voiceagent.os.core.pc.PcLinkClient.synthesizeEdgeTts(
                    context = context.applicationContext,
                    text = text,
                    settings = s
                )
                res.onSuccess { file ->
                    playAudioFile(file)
                }.onFailure { err ->
                    onVoiceError("PC Edge-TTS Fallback → Native TTS (${err.localizedMessage})")
                    speakNative(text)
                }
            }
            return
        }

        val useOmni = (s.ttsMode == TtsEngineMode.OMNIVOICE ||
            (s.ttsMode == TtsEngineMode.AUTO &&
                s.cartesiaApiKey.isBlank() &&
                s.elevenLabsApiKey.isBlank() &&
                s.openAiApiKey.isBlank())) &&
            s.omniVoiceUrl.isNotBlank()

        if (useOmni) {
            ttsJob?.cancel()
            ttsJob = scope.launch {
                _agentState.value = AgentState.SPEAKING
                val res = ProVoiceClients.synthesizeWithOmniVoice(
                    context = context.applicationContext,
                    text = text,
                    serverUrl = s.omniVoiceUrl,
                    languageCode = _language.value.tag
                )
                res.onSuccess { file ->
                    playAudioFile(file)
                }.onFailure { err ->
                    onVoiceError("OmniVoice Fallback → Native TTS (${err.localizedMessage})")
                    speakNative(text)
                }
            }
            return
        }

        val useCartesia = (s.ttsMode == TtsEngineMode.CARTESIA || s.ttsMode == TtsEngineMode.AUTO) &&
            s.cartesiaApiKey.isNotBlank()
        val useEleven = !useCartesia &&
            (s.ttsMode == TtsEngineMode.ELEVENLABS || s.ttsMode == TtsEngineMode.AUTO) &&
            s.elevenLabsApiKey.isNotBlank()
        val useOpenAi = !useCartesia && !useEleven &&
            (s.ttsMode == TtsEngineMode.OPENAI_HD || s.ttsMode == TtsEngineMode.AUTO) &&
            s.openAiApiKey.isNotBlank()

        if (useCartesia) {
            ttsJob?.cancel()
            ttsJob = scope.launch {
                _agentState.value = AgentState.SPEAKING
                val res = ProVoiceClients.synthesizeWithCartesia(
                    context = context.applicationContext,
                    text = text,
                    apiKey = s.cartesiaApiKey,
                    voiceId = s.cartesiaVoiceId,
                    languageCode = _language.value.tag
                )
                res.onSuccess { file ->
                    playAudioFile(file)
                }.onFailure { err ->
                    onVoiceError("Cartesia Fallback → Native TTS (${err.localizedMessage})")
                    speakNative(text)
                }
            }
            return
        }

        if (useEleven) {
            ttsJob?.cancel()
            ttsJob = scope.launch {
                _agentState.value = AgentState.SPEAKING
                val res = ProVoiceClients.synthesizeWithElevenLabs(
                    context = context.applicationContext,
                    text = text,
                    apiKey = s.elevenLabsApiKey,
                    voiceId = s.elevenLabsVoiceId
                )
                res.onSuccess { file ->
                    playAudioFile(file)
                }.onFailure { err ->
                    onVoiceError("ElevenLabs Fallback → Native TTS (${err.localizedMessage})")
                    speakNative(text)
                }
            }
            return
        }

        if (useOpenAi) {
            ttsJob?.cancel()
            ttsJob = scope.launch {
                _agentState.value = AgentState.SPEAKING
                val res = ProVoiceClients.synthesizeWithOpenAi(
                    context = context.applicationContext,
                    text = text,
                    apiKey = s.openAiApiKey
                )
                res.onSuccess { file ->
                    playAudioFile(file)
                }.onFailure { err ->
                    onVoiceError("OpenAI TTS Fallback → Native TTS (${err.localizedMessage})")
                    speakNative(text)
                }
            }
            return
        }

        speakNative(text)
    }

    private fun playAudioFile(file: File) {
        mainHandler.post {
            runCatching {
                releaseVisualizer()
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        releaseVisualizer()
                        it.release()
                        mediaPlayer = null
                        runCatching { file.delete() }
                        _rmsLevel.value = 0f
                        _speakingText.value = ""
                        if (_agentState.value == AgentState.SPEAKING) {
                            _agentState.value = AgentState.IDLE
                            if (_isHandsFree.value && !_isMuted.value) {
                                mainHandler.postDelayed({ startListening() }, 350L)
                            }
                        }
                    }
                    setOnErrorListener { mp, _, _ ->
                        releaseVisualizer()
                        mp.release()
                        mediaPlayer = null
                        runCatching { file.delete() }
                        _rmsLevel.value = 0f
                        _speakingText.value = ""
                        _agentState.value = AgentState.IDLE
                        true
                    }
                    prepare()
                    attachVisualizer(audioSessionId)
                    start()
                    _agentState.value = AgentState.SPEAKING
                }
            }.onFailure {
                releaseVisualizer()
                _rmsLevel.value = 0f
                _speakingText.value = ""
                _agentState.value = AgentState.IDLE
            }
        }
    }

    private fun speakNative(text: String) {
        if (!ttsReady) {
            _speakingText.value = ""
            _agentState.value = AgentState.IDLE
            return
        }
        val p = com.voiceagent.os.core.agent.AuraPersonality.fromId(_settings.value.personalityId)
        _speakingText.value = text
        _speechRate.value = p.ttsRate
        mainHandler.post {
            tts?.setPitch(p.ttsPitch)
            tts?.setSpeechRate(p.ttsRate)
            val utteranceId = UUID.randomUUID().toString()
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun speakTypingEcho(word: String) {
        if (_isMuted.value || !ttsReady || word.isBlank() || _agentState.value == AgentState.SPEAKING) return
        mainHandler.post {
            tts?.speak(word.take(40), TextToSpeech.QUEUE_FLUSH, null, "echo_${UUID.randomUUID()}")
        }
    }

    fun stopSpeaking() {
        ttsJob?.cancel()
        ttsJob = null
        mainHandler.post {
            releaseVisualizer()
            tts?.stop()
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
            _rmsLevel.value = 0f
            _speakingText.value = ""
            if (_agentState.value == AgentState.SPEAKING) {
                _agentState.value = AgentState.IDLE
            }
        }
    }

    fun setThinking() {
        _agentState.value = AgentState.THINKING
    }

    fun setIdle() {
        _agentState.value = AgentState.IDLE
    }

    private fun createListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _agentState.value = AgentState.LISTENING
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            _rmsLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _rmsLevel.value = 0f
        }

        override fun onError(error: Int) {
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            _agentState.value = AgentState.IDLE
            val msg = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "आवाज़ साफ़ समझ नहीं आई, कृपया फिर से बोलें।"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "कोई आवाज़ नहीं सुनी गई।"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "माइक्रोफ़ोन की अनुमति दें।"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "इंटरनेट कनेक्शन जांचें।"
                else -> "वॉइस एरर ($error) — कृपया दोबारा प्रयास करें।"
            }
            onVoiceError(msg)
        }

        override fun onResults(results: Bundle?) {
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull().orEmpty().trim()
            if (text.isNotBlank()) {
                onTranscriptReady(text)
            } else {
                _agentState.value = AgentState.IDLE
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (partial.isNotBlank()) {
                _partialTranscript.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun destroy() {
        amplitudeJob?.cancel()
        scope.cancel()
        mainHandler.post {
            releaseVisualizer()
            speechRecognizer?.destroy()
            speechRecognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }
}
