package com.voiceagent.os

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.voiceagent.os.core.agent.ActivityLogStore
import com.voiceagent.os.core.agent.AgentOrchestrator
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.agent.MacroStore
import com.voiceagent.os.core.agent.PendingConfirmation
import com.voiceagent.os.core.agent.VisualAiClient
import com.voiceagent.os.core.communication.CallStateReceiver
import com.voiceagent.os.core.permissions.PermissionManager
import com.voiceagent.os.core.studio.AppStudioManager
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.update.AuraUpdateChecker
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
    private var pendingVisionPrompt = "Describe what you see in this image concisely."
    private var launchCameraAction: (() -> Unit)? = null

    private val logs = mutableStateListOf(
        AgentLogEntry(
            id = 1L,
            speaker = "AURA AI",
            text = "Hello! I am AURA AI (${ToolRegistry.count()} tools ready). Speak, type, or use the camera button for Visual AI."
        )
    )

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.voiceagent.os.core.i18n.AuraLanguageManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        ActivityLogStore.ensureLoaded(this)
        MacroStore.ensureLoaded(this)
        AppStudioManager.refresh(this)

        voiceManager = VoiceManager(
            context = this,
            onTranscriptReady = { spokenText ->
                if (voiceManager.isWakeWordEnabled.value) {
                    val lower = spokenText.lowercase()
                    val customKey = voiceManager.settings.value.assistantName
                        .trim().split(" ").firstOrNull().orEmpty().lowercase()
                        .ifBlank { "aura" }

                    val sleeping = lower.contains("bye $customKey") ||
                        lower.contains("bye aura") ||
                        lower.contains("बाय औरा") ||
                        lower.contains("sleep $customKey") ||
                        lower.contains("सो जाओ")

                    if (sleeping) {
                        voiceManager.toggleWakeWord()
                        voiceManager.speak("ठीक है, मैं स्लीप मोड में जा रही हूँ।")
                        appendLog("System", "Wake Word स्लीप मोड में चला गया।")
                        return@VoiceManager
                    }

                    val woken = lower.contains(customKey) ||
                        lower.contains("aura") ||
                        lower.contains("औरा")
                    if (woken) {
                        val cleaned = spokenText
                            .replace(
                                Regex("(?i)(hey|ok|हे|ओके)?\\s*(${Regex.escape(customKey)}|aura|औरा)[,:\\s]*"),
                                ""
                            )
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

        CallStateReceiver.onIncomingCallAnnounce = { spoken ->
            runOnUiThread {
                appendLog("Call", spoken)
                voiceManager.speak(spoken)
            }
        }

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
                    selectedTabState.intValue = 2 // Studio tab in 5-tab Maya HUD
                }
            },
            onOpenWhiteboard = {
                runOnUiThread {
                    appendLog("Whiteboard", "इंटरैक्टिव व्हाइटबोर्ड खुल गया है।")
                }
            },
            onRunCommand = { cmd ->
                runOnUiThread {
                    handleUserCommand(cmd)
                }
            },
            onSettingsChanged = { updated ->
                runOnUiThread {
                    voiceManager.updateSettings(updated)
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

        val openTabExtra = intent?.getIntExtra("open_tab", -1) ?: -1
        if (openTabExtra in 0..4) {
            selectedTabState.intValue = openTabExtra
        }

        setContent {
            val voiceSettings by voiceManager.settings.collectAsState()
            val liveLanguage by voiceManager.language.collectAsState()
            val activeAppLang = remember(liveLanguage) {
                com.voiceagent.os.core.i18n.AuraAppLanguage.fromTag(liveLanguage.tag)
            }
            val activeStrings = remember(activeAppLang) {
                com.voiceagent.os.core.i18n.AuraLanguageManager.stringsFor(activeAppLang)
            }
            val layoutDir = if (activeAppLang.isRtl) {
                androidx.compose.ui.unit.LayoutDirection.Rtl
            } else {
                androidx.compose.ui.unit.LayoutDirection.Ltr
            }
            val characterTheme = remember(voiceSettings.characterThemeId) {
                AuraCharacterTheme.fromId(voiceSettings.characterThemeId)
            }
            androidx.compose.runtime.CompositionLocalProvider(
                com.voiceagent.os.core.i18n.LocalAuraStrings provides activeStrings,
                androidx.compose.ui.platform.LocalLayoutDirection provides layoutDir
            ) {
            VoiceAgentTheme(characterTheme = characterTheme) {
                var showSplash by remember { mutableStateOf(true) }
                var pinUnlocked by remember {
                    mutableStateOf(!com.voiceagent.os.core.settings.AuraPreferencesStore.load(this@MainActivity).pinLockEnabled)
                }
                val licenseState by com.voiceagent.os.core.license.AuraLicenseManager.state.collectAsState()
                LaunchedEffect(Unit) {
                    val savedAppLang = com.voiceagent.os.core.i18n.AuraLanguageManager.getActiveLanguage(this@MainActivity)
                    voiceManager.setLanguage(com.voiceagent.os.core.voice.VoiceLanguage.fromTag(savedAppLang.tag))
                    val str = com.voiceagent.os.core.i18n.AuraLanguageManager.stringsFor(savedAppLang)
                    if (logs.size == 1 && logs[0].id == 1L) {
                        logs[0] = logs[0].copy(
                            text = String.format(str.welcomeMessage, voiceSettings.assistantName.ifBlank { "AURA AI" }, ToolRegistry.count())
                        )
                    }
                    com.voiceagent.os.core.license.AuraLicenseManager.refreshStatus(this@MainActivity)
                    com.voiceagent.os.core.license.AuraLicenseManager.syncLicenseFromGitHub(this@MainActivity, silent = true)
                }
                val gateLifecycle = LocalLifecycleOwner.current
                DisposableEffect(gateLifecycle) {
                    val obs = LifecycleEventObserver { _, ev ->
                        if (ev == Lifecycle.Event.ON_RESUME) {
                            com.voiceagent.os.core.license.AuraLicenseManager.refreshStatus(this@MainActivity)
                        }
                    }
                    gateLifecycle.lifecycle.addObserver(obs)
                    onDispose { gateLifecycle.lifecycle.removeObserver(obs) }
                }

                if (showSplash) {
                    AuraSplashScreen(
                        assistantName = voiceSettings.assistantName,
                        characterTheme = characterTheme,
                        useAnimeArtwork = voiceSettings.useAnimeArtwork,
                        onFinished = { showSplash = false }
                    )
                    return@VoiceAgentTheme
                }
                if (!licenseState.isUnlocked) {
                    com.voiceagent.os.ui.screens.AuraLicenseGateScreen(
                        licenseState = licenseState,
                        onStateChanged = {
                            com.voiceagent.os.core.license.AuraLicenseManager.refreshStatus(this@MainActivity)
                        }
                    )
                    return@VoiceAgentTheme
                }
                if (!pinUnlocked) {
                    com.voiceagent.os.ui.screens.AuraPinLockGate(
                        onUnlocked = { pinUnlocked = true }
                    )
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
                            appendLog(voiceSettings.assistantName, reply)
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

                val speakingText by voiceManager.speakingText.collectAsState()
                val speechRate by voiceManager.speechRate.collectAsState()
                AgentHomeScreen(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTabState.intValue = it },
                    agentState = agentState,
                    partialTranscript = partialTranscript,
                    rmsLevel = rmsLevel,
                    speakingText = speakingText,
                    speechRate = speechRate,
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
                        appendLog("System", "Voice mode: $mode")
                    },
                    onToggleWakeWord = {
                        voiceManager.toggleWakeWord()
                        val status = if (voiceManager.isWakeWordEnabled.value) {
                            "ON (Hey/Bye ${voiceSettings.assistantName})"
                        } else {
                            "OFF"
                        }
                        appendLog("System", "Wake Word: $status")
                    },
                    onToggleLanguage = {
                        val next = when (language) {
                            VoiceLanguage.ENGLISH_US -> VoiceLanguage.HINDI
                            VoiceLanguage.HINDI -> VoiceLanguage.GUJARATI
                            VoiceLanguage.GUJARATI -> VoiceLanguage.ARABIC
                            VoiceLanguage.ARABIC -> VoiceLanguage.SPANISH
                            else -> VoiceLanguage.ENGLISH_US
                        }
                        com.voiceagent.os.core.i18n.AuraLanguageManager.setAppLanguageTag(this@MainActivity, next.tag)
                        voiceManager.setLanguage(next)
                        appendLog("System", "Language switched: ${next.label}")
                    },
                    onLaunchCameraVision = {
                        pendingVisionPrompt = "Describe what you see in this image concisely."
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
                            "${newSettings.assistantName} • ${voiceManager.activeBrainLabel()} • ${voiceManager.activeTtsLabel()}"
                        appendLog("System", "Settings saved: $summary")
                    },
                    onTestProVoice = {
                        val s = voiceManager.settings.value
                        val greeting = com.voiceagent.os.core.i18n.AuraLanguageManager.stringsFor(activeAppLang).welcomeMessage
                        voiceManager.speak(String.format(greeting, s.assistantName, ToolRegistry.count()))
                    },
                    onRequestPermissions = { permissions ->
                        permissionLauncher.launch(permissions.toTypedArray())
                    },
                    onOpenSpecialPermission = { special ->
                        PermissionManager.openSpecialPermissionSettings(this, special)
                    },
                    onSpeakLesson = { text ->
                        voiceManager.speak(text)
                    },
                    onSelectLanguage = { lang ->
                        voiceManager.setLanguage(lang)
                        appendLog("System", "Language updated: ${lang.label}")
                    },
                    onSpeakTypingEcho = { word ->
                        voiceManager.speakTypingEcho(word)
                    }
                )

                val updateState by AuraUpdateChecker.state.collectAsState()
                LaunchedEffect(Unit) {
                    if (com.voiceagent.os.core.settings.AuraPreferencesStore.load(this@MainActivity).backgroundUpdateCheck) {
                        AuraUpdateChecker.checkForUpdate(silent = true)
                    }
                }
                val updateInfo = updateState.availableUpdate
                if (updateState.showDialog && updateInfo != null) {
                    AlertDialog(
                        onDismissRequest = {
                            if (!updateState.downloading) AuraUpdateChecker.dismissDialog()
                        },
                        title = {
                            Text("नया अपडेट उपलब्ध: AURA AI v${updateInfo.versionName}")
                        },
                        text = {
                            Column {
                                Text(updateInfo.notes)
                                if (updateState.downloading) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { updateState.downloadProgress / 100f },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("डाउनलोड हो रहा है: ${updateState.downloadProgress}%")
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                enabled = !updateState.downloading,
                                onClick = {
                                    lifecycleScope.launch {
                                        val res = AuraUpdateChecker.downloadAndInstallUpdate(this@MainActivity)
                                        res.onSuccess { msg -> appendLog("Update", msg) }
                                        res.onFailure { err -> appendLog("Update", "अपडेट त्रुटि: ${err.localizedMessage}") }
                                    }
                                }
                            ) {
                                Text(if (updateState.downloading) "डाउनलोड..." else "अभी अपडेट करें")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                enabled = !updateState.downloading,
                                onClick = { AuraUpdateChecker.dismissDialog() }
                            ) {
                                Text("Later")
                            }
                        }
                    )
                }
            }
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
            val reply = result?.message ?: "Tool '$toolName' not found."
            appendLog("Agent", reply)
            voiceManager.setIdle()
            voiceManager.speak(reply)
        }
    }

    private fun handleUserCommand(text: String) {
        appendLog("You", text)
        val lower = text.trim().lowercase()
        if (lower.contains("driving mode band") || lower.contains("driving mode off") || lower.contains("ड्राइविंग मोड बंद")) {
            com.voiceagent.os.core.settings.AuraPreferencesStore.setDrivingMode(this, false)
            val msg = "Driving mode turned off. All incoming calls will now ring normally."
            appendLog("System", msg)
            voiceManager.speak(msg)
            return
        }
        if (lower.contains("driving mode chalu") || lower.contains("driving mode on") || lower.contains("ड्राइविंग मोड चालू")) {
            com.voiceagent.os.core.settings.AuraPreferencesStore.setDrivingMode(this, true)
            val msg = "Driving mode enabled (auto-off after 60 minutes)."
            appendLog("System", msg)
            voiceManager.speak(msg)
            return
        }
        lifecycleScope.launch {
            orchestrator.processUserMessage(text, voiceManager.settings.value)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        val openTab = intent.getIntExtra("open_tab", -1)
        if (openTab in 0..4) {
            selectedTabState.intValue = openTab
        }
        if (intent.getBooleanExtra("start_listening", false)) {
            voiceManager.startListening()
        }
    }

    override fun onDestroy() {
        CallStateReceiver.onIncomingCallAnnounce = null
        voiceManager.destroy()
        super.onDestroy()
    }
}
