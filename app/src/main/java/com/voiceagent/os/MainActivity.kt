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
import com.voiceagent.os.core.permissions.PermissionManager
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.AgentLogEntry
import com.voiceagent.os.core.voice.AgentState
import com.voiceagent.os.core.voice.VoiceLanguage
import com.voiceagent.os.core.voice.VoiceManager
import com.voiceagent.os.ui.screens.AgentHomeScreen
import com.voiceagent.os.ui.theme.VoiceAgentTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var voiceManager: VoiceManager
    private lateinit var orchestrator: AgentOrchestrator
    private var pendingConfirmationState = mutableStateOf<PendingConfirmation?>(null)

    private val logs = mutableStateListOf(
        AgentLogEntry(
            id = 1L,
            speaker = "Agent",
            text = "नमस्ते! Phase 3 (Pro AI Brain + Voice + 15 टूल्स) तैयार है। माइक दबाकर कुछ भी बोलें — जैसे 'YouTube खोलो', '5 मिनट का टाइमर लगाओ', या 'बैटरी बताओ'।"
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        voiceManager = VoiceManager(
            context = this,
            onTranscriptReady = { spokenText ->
                handleUserCommand(spokenText)
            },
            onVoiceError = { errorMsg ->
                appendLog("System", errorMsg)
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
                val agentState by voiceManager.agentState.collectAsState()
                val partialTranscript by voiceManager.partialTranscript.collectAsState()
                val rmsLevel by voiceManager.rmsLevel.collectAsState()
                val isMuted by voiceManager.isMuted.collectAsState()
                val language by voiceManager.language.collectAsState()
                val voiceSettings by voiceManager.settings.collectAsState()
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
                    agentState = agentState,
                    partialTranscript = partialTranscript,
                    rmsLevel = rmsLevel,
                    isMuted = isMuted,
                    language = language,
                    activeEngineLabel = activeEngineLabel,
                    voiceSettings = voiceSettings,
                    pendingConfirmation = pendingConfirmation,
                    logs = logs,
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
                    onToggleLanguage = {
                        val next = if (language == VoiceLanguage.HINDI) {
                            VoiceLanguage.ENGLISH
                        } else {
                            VoiceLanguage.HINDI
                        }
                        voiceManager.setLanguage(next)
                        appendLog("System", "भाषा बदली गई: ${next.label}")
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
                    onSaveVoiceSettings = { newSettings ->
                        voiceManager.updateSettings(newSettings)
                        val summary =
                            "${voiceManager.activeBrainLabel()} • ${voiceManager.activeSttLabel()} • ${voiceManager.activeTtsLabel()}"
                        appendLog("System", "Pro AI & Voice सेटिंग्स सेव हुईं: $summary")
                    },
                    onTestProVoice = {
                        voiceManager.speak("नमस्ते भाई! VoiceAgent OS का प्रोफ़ेशनल एआई और वॉइस इंजन अब पूरी तरह तैयार है।")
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

    override fun onDestroy() {
        voiceManager.destroy()
        super.onDestroy()
    }
}
