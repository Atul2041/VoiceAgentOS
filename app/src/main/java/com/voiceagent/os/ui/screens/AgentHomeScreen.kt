package com.voiceagent.os.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.agent.AuraPersonality
import com.voiceagent.os.core.agent.PendingConfirmation
import com.voiceagent.os.core.agent.WhiteboardState
import com.voiceagent.os.core.permissions.PermissionGroup
import com.voiceagent.os.core.permissions.PermissionManager
import com.voiceagent.os.core.permissions.PermissionSnapshot
import com.voiceagent.os.core.permissions.SpecialPermission
import com.voiceagent.os.core.studio.GeneratedApp
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.AgentLogEntry
import com.voiceagent.os.core.voice.AgentState
import com.voiceagent.os.core.voice.LlmProviderMode
import com.voiceagent.os.core.voice.SttEngineMode
import com.voiceagent.os.core.voice.TtsEngineMode
import com.voiceagent.os.core.voice.VoiceLanguage
import com.voiceagent.os.core.voice.VoiceSettings
import com.voiceagent.os.ui.components.AuraCharacterView
import com.voiceagent.os.ui.components.MayaAudioWaveform
import com.voiceagent.os.ui.components.MayaHudBackground
import com.voiceagent.os.ui.components.MayaHudTelemetryBar
import com.voiceagent.os.ui.components.MayaServiceStatusStrip
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentHomeScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    agentState: AgentState,
    partialTranscript: String,
    rmsLevel: Float,
    speakingText: String = "",
    speechRate: Float = 1.0f,
    isMuted: Boolean,
    isHandsFree: Boolean,
    isWakeWordEnabled: Boolean,
    language: VoiceLanguage,
    activeEngineLabel: String,
    voiceSettings: VoiceSettings,
    pendingConfirmation: PendingConfirmation?,
    logs: List<AgentLogEntry>,
    generatedApps: List<GeneratedApp>,
    activeApp: GeneratedApp?,
    permissionSnapshot: PermissionSnapshot,
    onOrbClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleLanguage: () -> Unit,
    onLaunchCameraVision: () -> Unit,
    onRunTool: (String, Map<String, Any?>) -> Unit,
    onSendCommand: (String) -> Unit,
    onConfirmAction: (Boolean) -> Unit,
    onSelectGeneratedApp: (GeneratedApp) -> Unit,
    onCloseActiveApp: () -> Unit,
    onDeleteGeneratedApp: (GeneratedApp) -> Unit,
    onSaveVoiceSettings: (VoiceSettings) -> Unit,
    onTestProVoice: () -> Unit,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenSpecialPermission: (SpecialPermission) -> Unit,
    onSpeakLesson: (String) -> Unit = {},
    onSelectLanguage: (VoiceLanguage) -> Unit = {},
    onSpeakTypingEcho: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    var commandInput by remember { mutableStateOf("") }
    var settingsSubTab by remember { mutableIntStateOf(0) }
    var showClassicVoiceEngine by remember { mutableStateOf(false) }
    var showPersonaGallery by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf<com.voiceagent.os.ui.components.AuraDrawerDestination?>(null) }
    var browserUrl by remember { mutableStateOf("https://www.google.com") }
    var showPrivacy by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var requestedStudioSubTab by remember { mutableIntStateOf(-1) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val whiteboardOpen by WhiteboardState.isOpen.collectAsState()
    val characterTheme = remember(voiceSettings.characterThemeId) {
        AuraCharacterTheme.fromId(voiceSettings.characterThemeId)
    }
    val personality = remember(voiceSettings.personalityId) {
        AuraPersonality.fromId(voiceSettings.personalityId)
    }
    val assistantName = voiceSettings.assistantName.ifBlank { "AURA AI" }
    val hubPrefs = remember(selectedTab, showPersonaGallery, activePanel) {
        com.voiceagent.os.core.settings.AuraPreferencesStore.load(ctx)
    }
    val speakTypingOn = remember(selectedTab, activePanel) {
        com.voiceagent.os.core.i18n.AuraLanguageManager.isSpeakWhileTyping(ctx)
    }
    val liveCaptionsOn = remember(selectedTab, activePanel) {
        com.voiceagent.os.core.i18n.AuraLanguageManager.isLiveCaptionsEnabled(ctx)
    }
    val writeListenOn = remember(selectedTab, activePanel) {
        com.voiceagent.os.core.i18n.AuraLanguageManager.isWriteWhileSpeakingEnabled(ctx)
    }

    if (showPrivacy) {
        AuraPrivacyDialog(onDismiss = { showPrivacy = false })
    }
    if (showAbout) {
        AuraAboutDialog(onDismiss = { showAbout = false })
    }

    if (showPersonaGallery) {
        AuraPersonaGalleryScreen(
            activeTheme = characterTheme,
            use3DAvatar = voiceSettings.use3DAvatar,
            customVrmStamp = voiceSettings.customVrmStamp,
            onToggle3DAvatar = { enabled ->
                onSaveVoiceSettings(voiceSettings.copy(use3DAvatar = enabled))
            },
            onCustomVrmChanged = { stamp ->
                onSaveVoiceSettings(voiceSettings.copy(customVrmStamp = stamp, use3DAvatar = true))
            },
            onApplyTheme = { newTheme ->
                onSaveVoiceSettings(voiceSettings.copy(characterThemeId = newTheme.id))
                showPersonaGallery = false
            },
            onBack = { showPersonaGallery = false }
        )
        return
    }

    if (whiteboardOpen) {
        MayaWhiteboardOverlay(
            onClose = { WhiteboardState.close() },
            onSpeakLesson = onSpeakLesson
        )
        return
    }

    when (activePanel) {
        com.voiceagent.os.ui.components.AuraDrawerDestination.MARKETS -> {
            AuraMarketsScreen(
                onAskAura = { q ->
                    activePanel = null
                    onSelectTab(5)
                    onSendCommand(q)
                },
                onOpenUrl = { url ->
                    browserUrl = url
                    activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.BROWSER
                },
                onBack = { activePanel = null }
            )
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.MARKETING -> {
            AuraMarketingScreen(
                onRunPrompt = { p ->
                    activePanel = null
                    onSelectTab(5)
                    onSendCommand(p)
                },
                onBack = { activePanel = null }
            )
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.DOCUMENTS -> {
            AuraDocumentsScreen(onBack = { activePanel = null })
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.MY_PICTURES -> {
            AuraPicturesScreen(
                onLaunchCameraVision = {
                    activePanel = null
                    onLaunchCameraVision()
                },
                onBack = { activePanel = null }
            )
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.GAMES -> {
            AuraGamesScreen(
                onBuildCustomGame = {
                    activePanel = null
                    requestedStudioSubTab = 0
                    onSelectTab(2)
                },
                onBack = { activePanel = null }
            )
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.BROWSER -> {
            AuraBrowserScreen(
                initialUrl = browserUrl,
                onBack = { activePanel = null }
            )
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.RULES -> {
            AuraRulesScreen(onBack = { activePanel = null })
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.STUDY_MODE -> {
            AuraStudyModeScreen(
                onRequestPermissions = onRequestPermissions,
                onOpenSpecialPermission = onOpenSpecialPermission,
                onOpenNotifications = {
                    activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.NOTIFICATIONS
                },
                onOpenWhiteboard = {
                    WhiteboardState.present(
                        title = "Pythagoras Theorem",
                        formula = "a² + b² = c²",
                        diagramType = "triangle",
                        steps = listOf(
                            "समकोण त्रिभुज (Right Triangle) में एक कोण 90° होता है।",
                            "सबसे लंबी भुजा कर्ण (c) होती है।",
                            "a² + b² = c² (जैसे 3² + 4² = 25 → c = 5)।"
                        )
                    )
                },
                onBack = { activePanel = null }
            )
            return
        }
        com.voiceagent.os.ui.components.AuraDrawerDestination.NOTIFICATIONS -> {
            AuraNotificationsScreen(
                voiceSettings = voiceSettings,
                onSaveSettings = onSaveVoiceSettings,
                onBack = { activePanel = null }
            )
            return
        }
        else -> Unit
    }

    if (pendingConfirmation != null) {
        AlertDialog(
            onDismissRequest = { onConfirmAction(false) },
            title = { Text(com.voiceagent.os.core.i18n.LocalAuraStrings.current.confirmAction) },
            text = { Text(pendingConfirmation.summary) },
            confirmButton = {
                Button(onClick = { onConfirmAction(true) }) {
                    Text(com.voiceagent.os.core.i18n.LocalAuraStrings.current.yesProceed)
                }
            },
            dismissButton = {
                TextButton(onClick = { onConfirmAction(false) }) {
                    Text(com.voiceagent.os.core.i18n.LocalAuraStrings.current.cancel)
                }
            }
        )
    }

    val activeDrawerDest = when {
        showPersonaGallery -> com.voiceagent.os.ui.components.AuraDrawerDestination.PERSONA
        activePanel != null -> activePanel!!
        selectedTab == 0 -> com.voiceagent.os.ui.components.AuraDrawerDestination.HOME
        selectedTab == 1 -> com.voiceagent.os.ui.components.AuraDrawerDestination.AURA_HOME
        selectedTab == 2 -> com.voiceagent.os.ui.components.AuraDrawerDestination.CODING
        selectedTab == 3 -> com.voiceagent.os.ui.components.AuraDrawerDestination.PC_PHONE
        selectedTab == 4 && settingsSubTab == 1 -> com.voiceagent.os.ui.components.AuraDrawerDestination.ACCESSIBILITY
        selectedTab == 4 -> com.voiceagent.os.ui.components.AuraDrawerDestination.SETTINGS
        else -> com.voiceagent.os.ui.components.AuraDrawerDestination.HOME
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            com.voiceagent.os.ui.components.AuraDrawerContent(
                assistantName = assistantName,
                activeDestination = activeDrawerDest,
                onSelect = { dest ->
                    scope.launch { drawerState.close() }
                    when (dest) {
                        com.voiceagent.os.ui.components.AuraDrawerDestination.HOME -> {
                            activePanel = null; onSelectTab(0)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.AURA_HOME -> {
                            activePanel = null; onSelectTab(1)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.PERSONA -> {
                            activePanel = null; showPersonaGallery = true
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.STUDY_MODE -> {
                            activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.STUDY_MODE
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.CODING -> {
                            activePanel = null; requestedStudioSubTab = 0; onSelectTab(2)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.TERMINAL -> {
                            activePanel = null; requestedStudioSubTab = 1; onSelectTab(2)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.ACCESSIBILITY -> {
                            activePanel = null; settingsSubTab = 1; onSelectTab(4)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.SETTINGS -> {
                            activePanel = null; settingsSubTab = 0; showClassicVoiceEngine = false; onSelectTab(4)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.PC_PHONE -> {
                            activePanel = null; onSelectTab(3)
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.PRIVACY -> {
                            showPrivacy = true
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.ABOUT -> {
                            showAbout = true
                        }
                        com.voiceagent.os.ui.components.AuraDrawerDestination.UPGRADE -> {
                            scope.launch {
                                com.voiceagent.os.core.update.AuraUpdateChecker.checkForUpdate(silent = false)
                            }
                            activePanel = null; settingsSubTab = 0; showClassicVoiceEngine = true; onSelectTab(4)
                        }
                        else -> activePanel = dest
                    }
                }
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (selectedTab == 0) {
                AuraMoonlightHome(
                    assistantName = assistantName,
                    characterTheme = characterTheme,
                    personality = personality,
                    agentState = agentState,
                    partialTranscript = partialTranscript,
                    rmsLevel = rmsLevel,
                    speakingText = speakingText,
                    speechRate = speechRate,
                    use3DAvatar = voiceSettings.use3DAvatar,
                    customVrmStamp = voiceSettings.customVrmStamp,
                    batterySaver = hubPrefs.batterySaverEnabled,
                    speakWhileTyping = speakTypingOn,
                    liveCaptionsEnabled = liveCaptionsOn,
                    writeWhileSpeakingEnabled = writeListenOn,
                    isMuted = isMuted,
                    logs = logs,
                    commandInput = commandInput,
                    onCommandInputChange = { commandInput = it },
                    onSendCommand = { text ->
                        if (text.isNotBlank()) {
                            onSendCommand(text)
                            commandInput = ""
                        }
                    },
                    onSpeakTypingEcho = onSpeakTypingEcho,
                    onOpenMenu = { scope.launch { drawerState.open() } },
                    onOpenPersonaGallery = { showPersonaGallery = true },
                    onOpenWhiteboard = {
                        activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.STUDY_MODE
                    },
                    onOpenActivity = { onSelectTab(1) },
                    onOpenChatTab = { onSelectTab(5) },
                    onToggleMute = onToggleMute,
                    onLaunchCameraVision = onLaunchCameraVision,
                    onRunTool = onRunTool
                )
            } else {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Menu",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = assistantName,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "${personality.label} • $activeEngineLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            actions = {
                                FilterChip(
                                    selected = isHandsFree,
                                    onClick = onToggleHandsFree,
                                    label = {
                                        Text(
                                            text = if (isHandsFree) "Auto" else "Tap",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                FilterChip(
                                    selected = true,
                                    onClick = onToggleLanguage,
                                    label = {
                                        Text(
                                            text = when (language) {
                                                VoiceLanguage.HINDI -> "हिंदी"
                                                VoiceLanguage.GUJARATI -> "ગુજ"
                                                else -> language.tag.take(2).uppercase()
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                                IconButton(onClick = onToggleMute) {
                                    Icon(
                                        imageVector = if (isMuted) {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = if (isMuted) "Unmute" else "Mute",
                                        tint = if (isMuted) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    }
                ) { innerPadding ->
                    val tabModifier = Modifier
                        .padding(innerPadding)
                        .padding(bottom = 86.dp)
                    when (selectedTab) {
                        1 -> MayaActivityTab(
                            modifier = tabModifier,
                            onRunRoutine = { routine -> onRunTool("run_routine", mapOf("routine" to routine)) },
                            onRunMacro = { macroName -> onRunTool("run_macro", mapOf("macro_name" to macroName)) }
                        )
                        2 -> Column(modifier = tabModifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        WhiteboardState.present(
                                            title = "AURA Interactive Whiteboard",
                                            formula = "Voice → Plan → Visual",
                                            diagramType = "flow",
                                            steps = listOf(
                                                "बोलें: 'व्हाइटबोर्ड पर फोटोसिंथेसिस समझाओ' या 'पाइथागोरस समझाओ'।",
                                                "AURA डायग्राम, फ़ॉर्मूला और स्टेप्स यहाँ दिखाएगी।",
                                                "ऊपर स्पीकर बटन से पूरा पाठ सुनें।"
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Whiteboard")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSelectTab(5)
                                        onSendCommand("Ghost Creator से AI पर 30 सेकंड की Shorts स्क्रिप्ट बनाओ")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Ghost Creator")
                                }
                            }
                            AppStudioTab(
                                modifier = Modifier.weight(1f),
                                apps = generatedApps,
                                activeApp = activeApp,
                                onSelectApp = onSelectGeneratedApp,
                                onCloseActiveApp = onCloseActiveApp,
                                onDeleteApp = onDeleteGeneratedApp,
                                requestedSubTab = requestedStudioSubTab,
                                onSubTabConsumed = { requestedStudioSubTab = -1 }
                            )
                        }
                        3 -> MayaHubTab(
                            modifier = tabModifier,
                            voiceSettings = voiceSettings,
                            onSaveSettings = onSaveVoiceSettings,
                            onRunTool = onRunTool
                        )
                        5 -> AuraChatHistoryTab(
                            logs = logs,
                            commandInput = commandInput,
                            onCommandInputChange = { commandInput = it },
                            onSendCommand = { text ->
                                if (text.isNotBlank()) {
                                    onSendCommand(text)
                                    commandInput = ""
                                }
                            },
                            onLaunchCameraVision = onLaunchCameraVision,
                            modifier = tabModifier
                        )
                        else -> Column(modifier = tabModifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = settingsSubTab == 0,
                                    onClick = {
                                        settingsSubTab = 0
                                        showClassicVoiceEngine = false
                                    },
                                    label = { Text("Settings Hub") },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = settingsSubTab == 1,
                                    onClick = { settingsSubTab = 1 },
                                    label = { Text("Permissions (${permissionSnapshot.grantedCount}/${permissionSnapshot.totalCount})") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (settingsSubTab == 0) {
                                if (!showClassicVoiceEngine) {
                                    AuraSettingsHubScreen(
                                        voiceSettings = voiceSettings,
                                        currentLanguage = language,
                                        isWakeWordEnabled = isWakeWordEnabled,
                                        permissionCountLabel = "${permissionSnapshot.grantedCount}/${permissionSnapshot.totalCount}",
                                        onSaveVoiceSettings = onSaveVoiceSettings,
                                        onSelectLanguage = onSelectLanguage,
                                        onToggleWakeWord = onToggleWakeWord,
                                        onOpenVoiceEngine = { showClassicVoiceEngine = true },
                                        onOpenPermissions = { settingsSubTab = 1 },
                                        onOpenPersonaGallery = { showPersonaGallery = true },
                                        onOpenStudyMode = { activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.STUDY_MODE },
                                        onOpenNotifications = { activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.NOTIFICATIONS },
                                        onOpenRules = { activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.RULES },
                                        onOpenCodingStudio = { requestedStudioSubTab = 0; onSelectTab(2) },
                                        onOpenMarketing = { activePanel = com.voiceagent.os.ui.components.AuraDrawerDestination.MARKETING },
                                        onOpenPcHub = { onSelectTab(3) },
                                        onOpenPrivacyDialog = { showPrivacy = true },
                                        onRequestPermissions = onRequestPermissions,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    TextButton(
                                        onClick = { showClassicVoiceEngine = false },
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text("← Back to Settings Hub")
                                    }
                                    ProVoiceSettingsTab(
                                        modifier = Modifier.weight(1f),
                                        currentSettings = voiceSettings,
                                        onSave = onSaveVoiceSettings,
                                        onTestVoice = onTestProVoice
                                    )
                                }
                            } else {
                                PermissionCenterTab(
                                    modifier = Modifier.weight(1f),
                                    snapshot = permissionSnapshot,
                                    onRequestAllRuntime = {
                                        onRequestPermissions(PermissionManager.getAllRuntimePermissions())
                                    },
                                    onRequestGroup = { group ->
                                        onRequestPermissions(group.permissions)
                                    },
                                    onOpenSpecial = onOpenSpecialPermission
                                )
                            }
                        }
                    }
                }
            }

            // Floating Frosted Pill Bottom Navigation Bar with Glowing Golden Center Mic Orb
            AuraFloatingBottomBar(
                selectedTab = selectedTab,
                agentState = agentState,
                onSelectTab = onSelectTab,
                onMicClick = onOrbClick,
                onStopSpeaking = onStopSpeaking,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun AgentConsoleTab(
    modifier: Modifier = Modifier,
    agentState: AgentState,
    partialTranscript: String,
    rmsLevel: Float,
    commandInput: String,
    logs: List<AgentLogEntry>,
    characterTheme: AuraCharacterTheme,
    assistantName: String,
    isWakeWordEnabled: Boolean,
    autoReplyEnabled: Boolean,
    useAnimeArtwork: Boolean,
    onCommandInputChange: (String) -> Unit,
    onOrbClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onRunTool: (String, Map<String, Any?>) -> Unit,
    onLaunchCameraVision: () -> Unit,
    onSendCommand: (String) -> Unit
) {
    val micScale by animateFloatAsState(
        targetValue = if (agentState == AgentState.LISTENING) 1.08f + (rmsLevel * 0.22f) else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "jarvisMicScale"
    )

    val statusColor = when (agentState) {
        AgentState.LISTENING -> Color(0xFF34D399)
        AgentState.THINKING -> Color(0xFFFBBF24)
        AgentState.SPEAKING -> characterTheme.secondaryColor
        AgentState.IDLE -> MaterialTheme.colorScheme.primary
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var ramUsedPct by remember { mutableStateOf(0.45f) }
    var batteryPct by remember { mutableStateOf(80) }
    var storageUsedPct by remember { mutableStateOf(0.4f) }
    var netKbps by remember { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        var prevBytes = android.net.TrafficStats.getTotalRxBytes() + android.net.TrafficStats.getTotalTxBytes()
        var prevTime = System.currentTimeMillis()
        while (true) {
            runCatching {
                val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                val mi = android.app.ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                if (mi.totalMem > 0) {
                    ramUsedPct = 1f - (mi.availMem.toFloat() / mi.totalMem.toFloat())
                }
                val batIntent = context.registerReceiver(
                    null,
                    android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
                )
                val lvl = batIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scl = batIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (lvl >= 0 && scl > 0) batteryPct = (lvl * 100) / scl

                val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
                if (stat.blockCountLong > 0) {
                    storageUsedPct = 1f - (stat.availableBlocksLong.toFloat() / stat.blockCountLong.toFloat())
                }

                val nowBytes = android.net.TrafficStats.getTotalRxBytes() + android.net.TrafficStats.getTotalTxBytes()
                val nowTime = System.currentTimeMillis()
                val dtSec = ((nowTime - prevTime) / 1000.0).coerceAtLeast(0.5)
                if (prevBytes >= 0 && nowBytes >= prevBytes) {
                    netKbps = (((nowBytes - prevBytes) / 1024.0) / dtSec).toInt()
                }
                prevBytes = nowBytes
                prevTime = nowTime
            }
            kotlinx.coroutines.delay(3000L)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MayaHudBackground(characterTheme = characterTheme)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Maya-UI 4-Metric Live Telemetry Strip (RAM, BAT, STR, NET)
            MayaHudTelemetryBar(
                ramUsedPct = ramUsedPct,
                batteryPct = batteryPct,
                storageUsedPct = storageUsedPct,
                netKbps = netKbps,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(5.dp))

            // Service Status LED Strip
            MayaServiceStatusStrip(
                accActive = com.voiceagent.os.core.accessibility.AgentAccessibilityService.instance != null,
                notifActive = com.voiceagent.os.core.notifications.AuraNotificationListener.isConnected,
                orbActive = com.voiceagent.os.core.overlay.FloatingOverlayService.isRunning,
                wakeActive = isWakeWordEnabled,
                autoReplyActive = autoReplyEnabled
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Center Dynamic Holographic Character (5 selectable themes)
            AuraCharacterView(
                agentState = agentState,
                rmsLevel = rmsLevel,
                characterTheme = characterTheme,
                useAnimeArtwork = useAnimeArtwork,
                modifier = Modifier.size(144.dp)
            )

            // Maya-UI Neon Audio Spectrum Waveform
            MayaAudioWaveform(
                agentState = agentState,
                rmsLevel = rmsLevel,
                characterTheme = characterTheme,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(24.dp)
            )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (partialTranscript.isNotBlank()) "“$partialTranscript”" else agentState.label,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = false,
                    onClick = { onSendCommand("मेरे लिए कैलकुलेटर बनाओ") },
                    label = { Text("कैलकुलेटर बनाओ") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("toggle_torch", mapOf("enable" to true)) },
                    label = { Text("टॉर्च ON") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("get_battery_info", emptyMap()) },
                    label = { Text("बैटरी") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("take_screenshot", emptyMap()) },
                    label = { Text("स्क्रीनशॉट") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("read_screen", emptyMap()) },
                    label = { Text("स्क्रीन पढ़ो") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("get_storage_info", emptyMap()) },
                    label = { Text("स्टोरेज") }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(logs, key = { it.id }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (entry.speaker == "You") {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = entry.speaker,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onLaunchCameraVision,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = "Visual AI Camera",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            OutlinedTextField(
                value = commandInput,
                onValueChange = onCommandInputChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("AURA से कुछ भी कहें...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = { onSendCommand(commandInput) },
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom-Center Jarvis Mic Dock
        Box(
            modifier = Modifier
                .padding(bottom = 12.dp)
                .size(72.dp)
                .scale(micScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            statusColor.copy(alpha = 0.9f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        )
                    )
                )
                .border(width = 2.dp, color = statusColor, shape = CircleShape)
                .clickable(
                    onClick = {
                        if (agentState == AgentState.SPEAKING) onStopSpeaking() else onOrbClick()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (agentState) {
                    AgentState.SPEAKING -> Icons.Default.Stop
                    AgentState.LISTENING -> Icons.Default.GraphicEq
                    else -> Icons.Default.Mic
                },
                contentDescription = "Jarvis Mic",
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
    }
    }
}

@Composable
private fun PermissionCenterTab(
    modifier: Modifier = Modifier,
    snapshot: PermissionSnapshot,
    onRequestAllRuntime: () -> Unit,
    onRequestGroup: (PermissionGroup) -> Unit,
    onOpenSpecial: (SpecialPermission) -> Unit
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Button(
                onClick = onRequestAllRuntime,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("सभी मुख्य Runtime अनुमतियाँ एक साथ दें")
            }
        }

        item {
            Text(
                text = "Runtime अनुमतियाँ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(PermissionGroup.entries) { group ->
            val granted = snapshot.runtimeGroups[group] == true
            PermissionCard(
                title = group.title,
                description = group.description,
                granted = granted,
                actionLabel = if (granted) "सक्रिय" else "अनुमति दें",
                onAction = { if (!granted) onRequestGroup(group) }
            )
        }

        item {
            Text(
                text = "विशेष सिस्टम अनुमतियाँ (Settings)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(SpecialPermission.entries) { special ->
            val granted = snapshot.specialPermissions[special] == true
            PermissionCard(
                title = special.title,
                description = special.description,
                granted = granted,
                actionLabel = if (granted) "सक्रिय" else "Settings खोलें",
                onAction = { onOpenSpecial(special) }
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.tertiary else Color(0xFFFBBF24),
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (granted) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                },
                modifier = Modifier.clickable(onClick = onAction)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!granted) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (granted) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProVoiceSettingsTab(
    modifier: Modifier = Modifier,
    currentSettings: VoiceSettings,
    onSave: (VoiceSettings) -> Unit,
    onTestVoice: () -> Unit
) {
    var geminiKey by remember(currentSettings) { mutableStateOf(currentSettings.geminiApiKey) }
    var deepSeekKey by remember(currentSettings) { mutableStateOf(currentSettings.deepSeekApiKey) }
    var claudeKey by remember(currentSettings) { mutableStateOf(currentSettings.claudeApiKey) }
    var claudeModel by remember(currentSettings) { mutableStateOf(currentSettings.claudeModel) }
    var groqKey by remember(currentSettings) { mutableStateOf(currentSettings.groqApiKey) }
    var cartesiaKey by remember(currentSettings) { mutableStateOf(currentSettings.cartesiaApiKey) }
    var cartesiaVoiceId by remember(currentSettings) { mutableStateOf(currentSettings.cartesiaVoiceId) }
    var elevenKey by remember(currentSettings) { mutableStateOf(currentSettings.elevenLabsApiKey) }
    var elevenVoiceId by remember(currentSettings) { mutableStateOf(currentSettings.elevenLabsVoiceId) }
    var openAiKey by remember(currentSettings) { mutableStateOf(currentSettings.openAiApiKey) }
    var omniVoiceUrl by remember(currentSettings) { mutableStateOf(currentSettings.omniVoiceUrl) }
    var llmMode by remember(currentSettings) { mutableStateOf(currentSettings.llmMode) }
    var sttMode by remember(currentSettings) { mutableStateOf(currentSettings.sttMode) }
    var ttsMode by remember(currentSettings) { mutableStateOf(currentSettings.ttsMode) }
    var autoBoot by remember(currentSettings) { mutableStateOf(currentSettings.autoStartOnBoot) }
    var assistantName by remember(currentSettings) { mutableStateOf(currentSettings.assistantName) }
    var characterThemeId by remember(currentSettings) { mutableStateOf(currentSettings.characterThemeId) }
    var personalityId by remember(currentSettings) { mutableStateOf(currentSettings.personalityId) }
    var openRouterKey by remember(currentSettings) { mutableStateOf(currentSettings.openRouterApiKey) }
    var customLlmUrl by remember(currentSettings) { mutableStateOf(currentSettings.customLlmUrl) }
    var customLlmModel by remember(currentSettings) { mutableStateOf(currentSettings.customLlmModel) }
    var useAnimeArtwork by remember(currentSettings) { mutableStateOf(currentSettings.useAnimeArtwork) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "0. कैरेक्टर, पर्सनालिटी और नाम",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it },
                        label = { Text("असिस्टेंट का नाम (जैसे AURA AI)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "कैरेक्टर थीम (Character Skin):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AuraCharacterTheme.entries) { theme ->
                            FilterChip(
                                selected = characterThemeId == theme.id,
                                onClick = {
                                    characterThemeId = theme.id
                                    onSave(currentSettings.copy(characterThemeId = theme.id))
                                },
                                label = { Text(theme.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "पर्सनालिटी मोड (Voice & Tone):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AuraPersonality.entries) { p ->
                            FilterChip(
                                selected = personalityId == p.id,
                                onClick = {
                                    personalityId = p.id
                                    onSave(currentSettings.copy(personalityId = p.id))
                                },
                                label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3D / Anime Character Portrait", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("बंद करने पर Vector Hologram HUD दिखेगा", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(
                            checked = useAnimeArtwork,
                            onCheckedChange = {
                                useAnimeArtwork = it
                                onSave(currentSettings.copy(useAnimeArtwork = it))
                            }
                        )
                    }
                }
            }
        }

        item {
            val activeBrain = when {
                llmMode == LlmProviderMode.CLAUDE && claudeKey.isNotBlank() -> "$claudeModel (Cache) ✓"
                llmMode == LlmProviderMode.DEEPSEEK && deepSeekKey.isNotBlank() -> "DeepSeek V3 ✓"
                llmMode == LlmProviderMode.OPENROUTER && openRouterKey.isNotBlank() -> "OpenRouter (FREE) ✓"
                llmMode == LlmProviderMode.CUSTOM_LOCAL && customLlmUrl.isNotBlank() -> "Ollama Local ($customLlmModel) ✓"
                llmMode == LlmProviderMode.GEMINI && geminiKey.isNotBlank() -> "Gemini 2.5 ✓"
                llmMode == LlmProviderMode.GROQ && groqKey.isNotBlank() -> "Groq Llama 3.3 ✓"
                llmMode == LlmProviderMode.OPENAI && openAiKey.isNotBlank() -> "GPT-4o Mini ✓"
                llmMode == LlmProviderMode.AUTO && claudeKey.isNotBlank() -> "$claudeModel (Auto • Cache) ✓"
                llmMode == LlmProviderMode.AUTO && deepSeekKey.isNotBlank() -> "DeepSeek V3 (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && openRouterKey.isNotBlank() -> "OpenRouter Free (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && geminiKey.isNotBlank() -> "Gemini 2.5 (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && groqKey.isNotBlank() -> "Groq Llama 3.3 (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && customLlmUrl.isNotBlank() -> "Ollama Local (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && openAiKey.isNotBlank() -> "GPT-4o Mini (Auto) ✓"
                else -> "कोई Brain API Key नहीं"
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "सक्रिय ब्रेन: $activeBrain",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "1. AI Brain API Keys (Claude Prompt Cache / DeepSeek / FREE)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Claude Haiku 5.5 + Prompt Caching (~90% सस्ता इनपुट) सबसे ज़्यादा टोकन बचाता है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = claudeKey,
                        onValueChange = { claudeKey = it },
                        label = { Text("Anthropic Claude API Key (sk-ant-...) — Prompt Cache") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val claudeModels = listOf(
                            "claude-haiku-5-5" to "Haiku 5.5 ($0.10/M • सबसे सस्ता)",
                            "claude-sonnet-5-6" to "Sonnet 5.6 (Pro Coding)",
                            "claude-opus-5-6" to "Opus 5.6 (Max)"
                        )
                        items(claudeModels) { (id, label) ->
                            FilterChip(
                                selected = claudeModel == id,
                                onClick = {
                                    claudeModel = id
                                    onSave(currentSettings.copy(claudeApiKey = claudeKey, claudeModel = id))
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deepSeekKey,
                        onValueChange = { deepSeekKey = it },
                        label = { Text("DeepSeek API Key (sk-...)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = openRouterKey,
                        onValueChange = { openRouterKey = it },
                        label = { Text("OpenRouter API Key (sk-or-... • FREE openrouter/free)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customLlmUrl,
                        onValueChange = { customLlmUrl = it },
                        label = { Text("Ollama / Local PC URL (http://192.168.1.12:11434/v1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customLlmModel,
                        onValueChange = { customLlmModel = it },
                        label = { Text("Local Model Name (e.g. qwen2.5:7b)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Google Gemini API Key (AIza...)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = groqKey,
                        onValueChange = { groqKey = it },
                        label = { Text("Groq API Key (gsk_... — Brain & Whisper STT)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = openAiKey,
                        onValueChange = { openAiKey = it },
                        label = { Text("OpenAI API Key (sk-... — Brain & HD TTS)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LlmProviderMode.entries) { mode ->
                            FilterChip(
                                selected = llmMode == mode,
                                onClick = { llmMode = mode },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "2. Voice Engine (सुनना STT और बोलना TTS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "STT (सुनने का इंजन — Groq Key ऊपर डालें):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SttEngineMode.entries) { mode ->
                            FilterChip(
                                selected = sttMode == mode,
                                onClick = { sttMode = mode },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = cartesiaKey,
                        onValueChange = { cartesiaKey = it },
                        label = { Text("Cartesia AI API Key (Sonic 2 TTS)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cartesiaVoiceId,
                        onValueChange = { cartesiaVoiceId = it },
                        label = { Text("Cartesia Voice ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = elevenKey,
                        onValueChange = { elevenKey = it },
                        label = { Text("ElevenLabs API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = elevenVoiceId,
                        onValueChange = { elevenVoiceId = it },
                        label = { Text("ElevenLabs Voice ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = omniVoiceUrl,
                        onValueChange = { omniVoiceUrl = it },
                        label = { Text("OmniVoice Server URL (e.g. http://192.168.1.5:8765)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TtsEngineMode.entries) { mode ->
                            FilterChip(
                                selected = ttsMode == mode,
                                onClick = { ttsMode = mode },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Boot Auto-Start (फ़ोन चालू होते ही)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "फ़ोन रीस्टार्ट होने पर Floating AURA बबल अपने-आप चालू हो जाए",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = autoBoot,
                        onCheckedChange = { autoBoot = it }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onSave(
                            currentSettings.copy(
                                groqApiKey = groqKey,
                                geminiApiKey = geminiKey,
                                deepSeekApiKey = deepSeekKey,
                                claudeApiKey = claudeKey,
                                claudeModel = claudeModel,
                                openRouterApiKey = openRouterKey,
                                customLlmUrl = customLlmUrl,
                                customLlmModel = customLlmModel,
                                useAnimeArtwork = useAnimeArtwork,
                                cartesiaApiKey = cartesiaKey,
                                cartesiaVoiceId = cartesiaVoiceId,
                                elevenLabsApiKey = elevenKey,
                                elevenLabsVoiceId = elevenVoiceId,
                                openAiApiKey = openAiKey,
                                omniVoiceUrl = omniVoiceUrl,
                                sttMode = sttMode,
                                ttsMode = ttsMode,
                                llmMode = llmMode,
                                autoStartOnBoot = autoBoot,
                                assistantName = assistantName,
                                characterThemeId = characterThemeId,
                                personalityId = personalityId
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("सेटिंग्स सेव करें")
                }
                Button(
                    onClick = onTestVoice,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("आवाज़ टेस्ट करें")
                }
            }
        }

        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val updateState by com.voiceagent.os.core.update.AuraUpdateChecker.state.collectAsState()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "ऐप अपडेट (AURA AI v${com.voiceagent.os.BuildConfig.VERSION_NAME})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = updateState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    com.voiceagent.os.core.update.AuraUpdateChecker.checkForUpdate(silent = false)
                                }
                            },
                            enabled = !updateState.checking && !updateState.downloading,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (updateState.checking) "जाँच रहा है..." else "Check for Updates")
                        }
                        if (updateState.availableUpdate != null) {
                            Button(
                                onClick = {
                                    com.voiceagent.os.core.update.AuraUpdateChecker.openDialogIfAvailable()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Update v${updateState.availableUpdate?.versionName}")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "पब्लिश करने के बाद जब आप GitHub पर releases/version.json और नया APK (उसी keystore से) अपडेट करेंगे, तो हर यूज़र को ऐप खुलते ही अपडेट का पॉपअप अपने-आप दिखेगा।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }
        }

        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            val lic by com.voiceagent.os.core.license.AuraLicenseManager.state.collectAsState()
            var keyInput by remember { mutableStateOf("") }
            var keyMsg by remember { mutableStateOf("") }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "License & Anti-Tamper Firewall",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${lic.planLabel} • ${lic.expiryLabel.ifBlank { lic.status.name }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Device Code: ${lic.deviceCode} • Cert=${if (lic.certVerified) "OK" else "FAIL"} • Clock=${if (lic.clockVerified) "OK" else "ALERT"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val syncScope = androidx.compose.runtime.rememberCoroutineScope()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(lic.deviceCode))
                                keyMsg = "Device Code कॉपी हो गया!"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Copy Code", maxLines = 1) }
                        Button(
                            onClick = {
                                syncScope.launch {
                                    val r = com.voiceagent.os.core.license.AuraLicenseManager.syncLicenseFromGitHub(context, silent = false)
                                    keyMsg = r.getOrElse { it.localizedMessage ?: "Sync error" }
                                }
                            },
                            enabled = !lic.isSyncing,
                            modifier = Modifier.weight(1.2f)
                        ) { Text(if (lic.isSyncing) "जाँच रहा..." else "Sync GitHub", maxLines = 1) }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("License Key (AURA1.xxx.yyy)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val r = com.voiceagent.os.core.license.AuraLicenseManager.activateKey(context, keyInput)
                            keyMsg = r.getOrElse { it.localizedMessage ?: "Invalid key" }
                            if (r.isSuccess) keyInput = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Activate / Upgrade Key") }
                    if (keyMsg.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(keyMsg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryAndToolsTab(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var activeProfile by remember {
        mutableStateOf(com.voiceagent.os.core.agent.UserProfileStore.getActiveProfile(context))
    }
    var profiles by remember {
        mutableStateOf(com.voiceagent.os.core.agent.UserProfileStore.getProfiles(context))
    }
    var newProfileName by remember { mutableStateOf("") }
    var facts by remember(activeProfile) {
        mutableStateOf(com.voiceagent.os.core.agent.AgentMemoryStore.getFacts(context))
    }
    var newFact by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Text(
                text = "यूज़र प्रोफ़ाइल (Multi-User: $activeProfile)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profiles) { profile ->
                    FilterChip(
                        selected = profile == activeProfile,
                        onClick = {
                            com.voiceagent.os.core.agent.UserProfileStore.setActiveProfile(context, profile)
                            activeProfile = profile
                        },
                        label = { Text(profile) }
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("नई प्रोफ़ाइल (जैसे Work / Family)...") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    if (newProfileName.isNotBlank()) {
                        com.voiceagent.os.core.agent.UserProfileStore.setActiveProfile(context, newProfileName)
                        activeProfile = com.voiceagent.os.core.agent.UserProfileStore.getActiveProfile(context)
                        profiles = com.voiceagent.os.core.agent.UserProfileStore.getProfiles(context)
                        newProfileName = ""
                    }
                }) {
                    Text("बदलें")
                }
            }
        }
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "लॉन्ग-टर्म मेमोरी (${facts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newFact,
                    onValueChange = { newFact = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("कोई बात याद दिलाएँ...") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    if (newFact.isNotBlank()) {
                        com.voiceagent.os.core.agent.AgentMemoryStore.addFact(context, newFact)
                        facts = com.voiceagent.os.core.agent.AgentMemoryStore.getFacts(context)
                        newFact = ""
                    }
                }) {
                    Text("जोड़ें")
                }
            }
        }
        if (facts.isEmpty()) {
            item {
                Text(
                    text = "अभी कोई मेमोरी सेव नहीं है। आप बोलकर भी कह सकते हैं: 'याद रखना मेरा नाम...'",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(facts.indices.toList()) { idx ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = facts[idx],
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            com.voiceagent.os.core.agent.AgentMemoryStore.removeFact(context, idx)
                            facts = com.voiceagent.os.core.agent.AgentMemoryStore.getFacts(context)
                        }) {
                            Text("हटाएँ", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "सिस्टम टूल्स सक्रिय",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "सभी मोबाइल फीचर्स (स्क्रीन कंट्रोल, कॉल, SMS, ऐप्स, स्मार्ट होम, प्लगइन्स, कोडिंग, सेंसर) बैकग्राउंड में तैयार हैं और आपकी अनुमति के अनुसार काम करते हैं।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                ToolRegistry.getTool("export_cloud_backup")?.execute(context, emptyMap())
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("क्लाउड बैकअप / डेटा एक्सपोर्ट करें (JSON)")
                    }
                }
            }
        }
    }
}
