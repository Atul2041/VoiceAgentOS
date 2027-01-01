package com.voiceagent.os

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.voiceagent.os.core.agent.AgentOrchestrator
import com.voiceagent.os.core.agent.PendingConfirmation
import com.voiceagent.os.core.agent.VisualAiClient
import com.voiceagent.os.core.permissions.PermissionManager
import com.voiceagent.os.core.studio.AppStudioManager
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.AgentLogEntry
import com.voiceagent.os.core.voice.AgentState
import com.voiceagent.os.core.voice.VoiceLanguage
import com.voiceagent.os.core.voice.VoiceManager
import com.voiceagent.os.ui.components.AuraSplashScreen
import com.voiceagent.os.ui.screens.AgentHomeScreen
import com.voiceagent.os.ui.theme.VoiceAgentTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var voiceManager: VoiceManager
    private lateinit var orchestrator: AgentOrchestrator
    private var pendingConfirmationState = mutableStateOf<PendingConfirmation?>(null)
    private var selectedTabState = mutableIntStateOf(0)
    private var pendingVisionPrompt = "इस फ़ोटो में क्या दिख रहा है, संक्षेप में बताएं।"
    private var launchCameraAction: (() -> Unit)? = null

    private val logs = mutableStateListOf(
        AgentLogEntry(
            id = 1L,
            speaker = "AURA AI",
            text = "नमस्ते! मैं AURA AI हूँ। बोलें, टाइप करें या कैमरा बटन से Visual AI चलाएँ।"
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        AppStudioManager.refresh(this)
        ToolRegistry.registerAppStudioCallbacks(
            onProgress = { msg ->
                runOnUiThread {
                    appendLog("Dev Sub-Agent", msg)
                }
            },
            onLaunchCameraVision = { question ->
                pendingVisionPrompt = question
                runOnUiThread {
                    launchCameraAction?.invoke()
                }
            },
            onOpenStudio = {
                runOnUiThread {
                    selectedTabState.intValue = 1
                }
            }
        )

        voiceManager = VoiceManager(
            context = this,
            onTranscriptReady = { spokenText ->
                if (voiceManager.isWakeWordEnabled.value) {
                    val lower = spokenText.lowercase()
                    val woken = lower.contains("aura") || lower.contains("औरा")
                    if (woken) {
                        val cleaned = spokenText
                            .replace(Regex("(?i)(hey|ok|हे|ओके)?\\s*(aura|औरा)[,:\\s]*"), "")
                            .trim()
                        if (cleaned.isNotBlank()) {
                            handleUserCommand(cleaned)
                        } else {
                            voiceManager.speak("हाँ, बोलिए।")
                            voiceManager.startListening()
                        }
                    } else {
                        voiceManager.startListening()
                    }
                } else {
                    handleUserCommand(spokenText)
                }
            },
            onVoiceError = { errorMsg ->
                if (voiceManager.isWakeWordEnabled.value) {
                    voiceManager.startListening()
                } else {
                    appendLog("System", errorMsg)
                }
            }
        )

        orchestrator = AgentOrchestrator(
            context = this,
            onLog = { speaker, text -> appendLog(speaker, text) },
            onSpeak = { text -> voiceManager.speak(text) },
            onThinking = { voiceManager.setThinking() },
            onIdle = { voiceManager.setIdle() },
            onNeedConfirmation = { confirmation ->
                pendingConfirmationState.value = confirmation
            }
        )

        setContent {
            VoiceAgentTheme {
                var showSplash by remember { mutableStateOf(true) }
                if (showSplash) {
                    AuraSplashScreen(onFinished = { showSplash = false })
                    return@VoiceAgentTheme
                }
                val selectedTab by selectedTabState
                val agentState by voiceManager.agentState.collectAsState()
                val partialTranscript by voiceManager.partialTranscript.collectAsState()
                val rmsLevel by voiceManager.rmsLevel.collectAsState()
                val isMuted by voiceManager.isMuted.collectAsState()
                val isHandsFree by voiceManager.isHandsFree.collectAsState()
                val isWakeWordEnabled by voiceManager.isWakeWordEnabled.collectAsState()
                val language by voiceManager.language.collectAsState()
                val voiceSettings by voiceManager.settings.collectAsState()
                val generatedApps by AppStudioManager.apps.collectAsState()
                val activeApp by AppStudioManager.activeApp.collectAsState()
                val pendingConfirmation by pendingConfirmationState
                val activeEngineLabel =
                    "${voiceManager.activeBrainLabel()} • ${voiceManager.activeSttLabel()} • ${voiceManager.activeTtsLabel()}"

                var permissionSnapshot by remember {
                    mutableStateOf(PermissionManager.getSnapshot(this))
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    permissionSnapshot = PermissionManager.getSnapshot(this)
                }

                val cameraVisionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.TakePicturePreview()
                ) { bitmap ->
                    if (bitmap != null) {
                        appendLog("You", "[Visual AI फ़ोटो]")
                        lifecycleScope.launch {
                            voiceManager.setThinking()
                            val res = VisualAiClient.analyzeBitmap(
                                bitmap = bitmap,
                                prompt = pendingVisionPrompt,
                                settings = voiceManager.settings.value
                            )
                            val reply = res.getOrElse { "Visual AI त्रुटि: ${it.localizedMessage}" }
                            appendLog("AURA AI", reply)
                            voiceManager.setIdle()
                            voiceManager.speak(reply)
                        }
                    }
                }
                launchCameraAction = {
                    val hasCam = ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasCam) {
                        cameraVisionLauncher.launch(null)
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                    }
                }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    permissionSnapshot = PermissionManager.getSnapshot(this)
                    if (granted) {
                        voiceManager.startListening()
                    } else {
                        appendLog("System", "बोलने के लिए माइक्रोफ़ोन की अनुमति आवश्यक है।")
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            permissionSnapshot = PermissionManager.getSnapshot(this@MainActivity)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                AgentHomeScreen(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTabState.intValue = it },
                    agentState = agentState,
                    partialTranscript = partialTranscript,
                    rmsLevel = rmsLevel,
                    isMuted = isMuted,
                    isHandsFree = isHandsFree,
                    isWakeWordEnabled = isWakeWordEnabled,
                    language = language,
                    activeEngineLabel = activeEngineLabel,
                    voiceSettings = voiceSettings,
                    pendingConfirmation = pendingConfirmation,
                    logs = logs,
                    generatedApps = generatedApps,
                    activeApp = activeApp,
                    permissionSnapshot = permissionSnapshot,
                    onOrbClick = {
                        if (agentState == AgentState.LISTENING) {
                            voiceManager.stopListening()
                        } else {
                            val hasMic = ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                voiceManager.startListening()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onStopSpeaking = { voiceManager.stopSpeaking() },
                    onToggleMute = { voiceManager.toggleMute() },
                    onToggleHandsFree = {
                        voiceManager.toggleHandsFree()
                        val mode = if (voiceManager.isHandsFree.value) "Auto (Hands-Free)" else "Tap"
                        appendLog("System", "वॉइस मोड: $mode")
                    },
                    onToggleWakeWord = {
                        voiceManager.toggleWakeWord()
                        val status = if (voiceManager.isWakeWordEnabled.value) "ON (Hey AURA)" else "OFF"
                        appendLog("System", "Wake Word: $status")
                    },
                    onToggleLanguage = {
                        val next = if (language == VoiceLanguage.HINDI) {
                            VoiceLanguage.ENGLISH
                        } else {
                            VoiceLanguage.HINDI
                        }
                        voiceManager.setLanguage(next)
                        appendLog("System", "भाषा बदली गई: ${next.label}")
                    },
                    onLaunchCameraVision = {
                        pendingVisionPrompt = "इस फ़ोटो में क्या दिख रहा है, संक्षेप में बताएं।"
                        launchCameraAction?.invoke()
                    },
                    onRunTool = { toolName, params ->
                        executeToolAndSpeak(toolName, params)
                    },
                    onSendCommand = { text ->
                        handleUserCommand(text)
                    },
                    onConfirmAction = { approved ->
                        pendingConfirmationState.value = null
                        lifecycleScope.launch {
                            orchestrator.confirmPendingAction(approved, voiceManager.settings.value)
                        }
                    },
                    onSelectGeneratedApp = { app ->
                        AppStudioManager.setActiveApp(app)
                    },
                    onCloseActiveApp = {
                        AppStudioManager.setActiveApp(null)
                    },
                    onDeleteGeneratedApp = { app ->
                        AppStudioManager.deleteApp(this, app.id)
                    },
                    onSaveVoiceSettings = { newSettings ->
                        voiceManager.updateSettings(newSettings)
                        val summary =
                            "${voiceManager.activeBrainLabel()} • ${voiceManager.activeSttLabel()} • ${voiceManager.activeTtsLabel()}"
                        appendLog("System", "Pro AI & Voice सेटिंग्स सेव हुईं: $summary")
                    },
                    onTestProVoice = {
                        voiceManager.speak("नमस्ते भाई! VoiceAgent OS अब 35 से ज़्यादा टूल्स और Self-Coding App Studio के साथ पूरी तरह तैयार है।")
                    },
                    onRequestPermissions = { permissions ->
                        permissionLauncher.launch(permissions.toTypedArray())
                    },
                    onOpenSpecialPermission = { special ->
                        PermissionManager.openSpecialPermissionSettings(this, special)
                    }
                )
            }
        }
    }

    private fun appendLog(speaker: String, text: String) {
        logs.add(0, AgentLogEntry(id = System.nanoTime(), speaker = speaker, text = text))
    }

    private fun executeToolAndSpeak(toolName: String, params: Map<String, Any?>) {
        lifecycleScope.launch {
            voiceManager.setThinking()
            val tool = ToolRegistry.getTool(toolName)
            val result = tool?.execute(this@MainActivity, params)
            val reply = result?.message ?: "टूल '$toolName' नहीं मिला।"
            appendLog("Agent", reply)
            voiceManager.setIdle()
            voiceManager.speak(reply)
        }
    }

    private fun handleUserCommand(text: String) {
        appendLog("You", text)
        lifecycleScope.launch {
            orchestrator.processUserMessage(text, voiceManager.settings.value)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("start_listening", false)) {
            voiceManager.startListening()
        }
    }

    override fun onDestroy() {
        voiceManager.destroy()
        super.onDestroy()
    }
}
