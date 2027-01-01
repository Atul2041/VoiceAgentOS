package com.voiceagent.os.ui.screens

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
import androidx.compose.material.icons.filled.GraphicEq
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
import androidx.compose.runtime.getValue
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
import com.voiceagent.os.core.agent.PendingConfirmation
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentHomeScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    agentState: AgentState,
    partialTranscript: String,
    rmsLevel: Float,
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
    onOpenSpecialPermission: (SpecialPermission) -> Unit
) {
    var commandInput by remember { mutableStateOf("") }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    if (pendingConfirmation != null) {
        AlertDialog(
            onDismissRequest = { onConfirmAction(false) },
            title = { Text("अनुमति कन्फर्म करें") },
            text = { Text(pendingConfirmation.summary) },
            confirmButton = {
                Button(onClick = { onConfirmAction(true) }) {
                    Text("हाँ, करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { onConfirmAction(false) }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "AURA AI",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${ToolRegistry.count()} टूल्स • ${permissionSnapshot.grantedCount}/${permissionSnapshot.totalCount} अनुमतियाँ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                NavigationDrawerItem(
                    label = { Text("AURA AI (मुख्य एजेंट)") },
                    selected = selectedTab == 0,
                    onClick = {
                        onSelectTab(0)
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("App Studio (Self-Coding)") },
                    selected = selectedTab == 1,
                    onClick = {
                        onSelectTab(1)
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.Code, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("अनुमति केंद्र (Permissions)") },
                    selected = selectedTab == 2,
                    onClick = {
                        onSelectTab(2)
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.Security, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Pro AI & Voice सेटिंग्स") },
                    selected = selectedTab == 3,
                    onClick = {
                        onSelectTab(3)
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("मेमोरी (Memory)") },
                    selected = selectedTab == 4,
                    onClick = {
                        onSelectTab(4)
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = {
                        Text(
                            if (isWakeWordEnabled) "Hey AURA Wake Word: ON"
                            else "Hey AURA Wake Word: OFF"
                        )
                    },
                    selected = isWakeWordEnabled,
                    onClick = {
                        onToggleWakeWord()
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Floating AURA बबल (ON/OFF)") },
                    selected = false,
                    onClick = {
                        val isRunning = com.voiceagent.os.core.overlay.FloatingOverlayService.isRunning
                        onRunTool("toggle_floating_orb", mapOf("enable" to !isRunning))
                        scope.launch { drawerState.close() }
                    },
                    icon = { Icon(Icons.Default.GraphicEq, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }
        }
    ) {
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
                                text = "AURA AI",
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = activeEngineLabel,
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
                                    text = if (language == VoiceLanguage.HINDI) "हिंदी" else "EN",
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
            when (selectedTab) {
                0 -> AgentConsoleTab(
                    modifier = Modifier.padding(innerPadding),
                    agentState = agentState,
                    partialTranscript = partialTranscript,
                    rmsLevel = rmsLevel,
                    commandInput = commandInput,
                    logs = logs,
                    onCommandInputChange = { commandInput = it },
                    onOrbClick = onOrbClick,
                    onStopSpeaking = onStopSpeaking,
                    onRunTool = onRunTool,
                    onLaunchCameraVision = onLaunchCameraVision,
                    onSendCommand = { text ->
                        if (text.isNotBlank()) {
                            onSendCommand(text)
                            commandInput = ""
                        }
                    }
                )
                1 -> AppStudioTab(
                    modifier = Modifier.padding(innerPadding),
                    apps = generatedApps,
                    activeApp = activeApp,
                    onSelectApp = onSelectGeneratedApp,
                    onCloseActiveApp = onCloseActiveApp,
                    onDeleteApp = onDeleteGeneratedApp
                )
                2 -> PermissionCenterTab(
                    modifier = Modifier.padding(innerPadding),
                    snapshot = permissionSnapshot,
                    onRequestAllRuntime = {
                        onRequestPermissions(PermissionManager.getAllRuntimePermissions())
                    },
                    onRequestGroup = { group ->
                        onRequestPermissions(group.permissions)
                    },
                    onOpenSpecial = onOpenSpecialPermission
                )
                3 -> ProVoiceSettingsTab(
                    modifier = Modifier.padding(innerPadding),
                    currentSettings = voiceSettings,
                    onSave = onSaveVoiceSettings,
                    onTestVoice = onTestProVoice
                )
                else -> MemoryAndToolsTab(modifier = Modifier.padding(innerPadding))
            }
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
        AgentState.SPEAKING -> Color(0xFF818CF8)
        AgentState.IDLE -> MaterialTheme.colorScheme.primary
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var ramUsedPct by remember { mutableStateOf(0.45f) }
    var batteryPct by remember { mutableStateOf(80) }
    var storageUsedPct by remember { mutableStateOf(0.4f) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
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
            }
            kotlinx.coroutines.delay(5000L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Maya AI HUD Live Telemetry Strip (RAM, BAT, STR)
        com.voiceagent.os.ui.components.MayaHudTelemetryBar(
            ramUsedPct = ramUsedPct,
            batteryPct = batteryPct,
            storageUsedPct = storageUsedPct,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Center Human-like AURA AI Character
        AuraCharacterView(
            agentState = agentState,
            rmsLevel = rmsLevel,
            modifier = Modifier.size(132.dp)
        )

        // Maya AI Neon Audio Spectrum Waveform
        com.voiceagent.os.ui.components.MayaAudioWaveform(
            agentState = agentState,
            rmsLevel = rmsLevel,
            modifier = Modifier
                .fillMaxWidth(0.72f)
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            val activeBrain = when {
                llmMode == LlmProviderMode.DEEPSEEK && deepSeekKey.isNotBlank() -> "DeepSeek V3 ✓"
                llmMode == LlmProviderMode.GEMINI && geminiKey.isNotBlank() -> "Gemini 2.5 ✓"
                llmMode == LlmProviderMode.GROQ && groqKey.isNotBlank() -> "Groq Llama 3.3 ✓"
                llmMode == LlmProviderMode.OPENAI && openAiKey.isNotBlank() -> "GPT-4o Mini ✓"
                llmMode == LlmProviderMode.AUTO && deepSeekKey.isNotBlank() -> "DeepSeek V3 (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && geminiKey.isNotBlank() -> "Gemini 2.5 (Auto) ✓"
                llmMode == LlmProviderMode.AUTO && groqKey.isNotBlank() -> "Groq Llama 3.3 (Auto) ✓"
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
                        text = "1. AI Brain API Keys (DeepSeek को प्राथमिकता)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "DeepSeek V3 सबसे पहले चुना जाएगा। नीचे से कोई भी Brain चुन सकते हैं।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = deepSeekKey,
                        onValueChange = { deepSeekKey = it },
                        label = { Text("DeepSeek API Key (sk-...) — Priority #1") },
                        visualTransformation = PasswordVisualTransformation(),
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
                            VoiceSettings(
                                groqApiKey = groqKey,
                                geminiApiKey = geminiKey,
                                deepSeekApiKey = deepSeekKey,
                                cartesiaApiKey = cartesiaKey,
                                cartesiaVoiceId = cartesiaVoiceId,
                                elevenLabsApiKey = elevenKey,
                                elevenLabsVoiceId = elevenVoiceId,
                                openAiApiKey = openAiKey,
                                omniVoiceUrl = omniVoiceUrl,
                                sttMode = sttMode,
                                ttsMode = ttsMode,
                                llmMode = llmMode,
                                autoStartOnBoot = autoBoot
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
