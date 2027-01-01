package com.voiceagent.os.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentHomeScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    agentState: AgentState,
    partialTranscript: String,
    rmsLevel: Float,
    isMuted: Boolean,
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
    onToggleLanguage: () -> Unit,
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "VoiceAgent OS",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "$activeEngineLabel • ${ToolRegistry.count()} टूल्स • ${permissionSnapshot.grantedCount}/${permissionSnapshot.totalCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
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
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    icon = { Icon(Icons.Default.Mic, contentDescription = "Agent") },
                    label = { Text("एजेंट") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    icon = { Icon(Icons.Default.Code, contentDescription = "App Studio") },
                    label = { Text("App Studio") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    icon = { Icon(Icons.Default.Security, contentDescription = "Permissions") },
                    label = { Text("अनुमति") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { onSelectTab(3) },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "Pro Voice") },
                    label = { Text("Pro AI") }
                )
            }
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
            else -> ProVoiceSettingsTab(
                modifier = Modifier.padding(innerPadding),
                currentSettings = voiceSettings,
                onSave = onSaveVoiceSettings,
                onTestVoice = onTestProVoice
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
    onCommandInputChange: (String) -> Unit,
    onOrbClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onRunTool: (String, Map<String, Any?>) -> Unit,
    onSendCommand: (String) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orbPulse")
    val idleScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleScale"
    )
    val micScale by animateFloatAsState(
        targetValue = if (agentState == AgentState.LISTENING) 1.06f + (rmsLevel * 0.24f) else idleScale,
        animationSpec = tween(durationMillis = 90),
        label = "micScale"
    )

    val orbColor = when (agentState) {
        AgentState.LISTENING -> Color(0xFF34D399)
        AgentState.THINKING -> Color(0xFFFBBF24)
        AgentState.SPEAKING -> Color(0xFF818CF8)
        AgentState.IDLE -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .size(132.dp)
                .scale(micScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            orbColor.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.32f),
                            Color.Transparent
                        )
                    )
                )
                .border(width = 2.dp, color = orbColor, shape = CircleShape)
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
                contentDescription = "Voice Mic",
                modifier = Modifier.size(46.dp),
                tint = Color.White
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (partialTranscript.isNotBlank()) "“$partialTranscript”" else agentState.label,
            style = MaterialTheme.typography.bodyMedium,
            color = orbColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    onClick = { onRunTool("toggle_torch", mapOf("enable" to false)) },
                    label = { Text("टॉर्च OFF") }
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
                    onClick = { onRunTool("adjust_volume", mapOf("direction" to "up")) },
                    label = { Text("वॉल्यूम +") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("get_device_info", emptyMap()) },
                    label = { Text("डिवाइस") }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onRunTool("check_permissions_status", emptyMap()) },
                    label = { Text("अनुमतियाँ") }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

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

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = onCommandInputChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("कुछ भी बोलें या टाइप करें...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { onSendCommand(commandInput) },
                modifier = Modifier
                    .size(48.dp)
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
    var groqKey by remember(currentSettings) { mutableStateOf(currentSettings.groqApiKey) }
    var elevenKey by remember(currentSettings) { mutableStateOf(currentSettings.elevenLabsApiKey) }
    var elevenVoiceId by remember(currentSettings) { mutableStateOf(currentSettings.elevenLabsVoiceId) }
    var openAiKey by remember(currentSettings) { mutableStateOf(currentSettings.openAiApiKey) }
    var llmMode by remember(currentSettings) { mutableStateOf(currentSettings.llmMode) }
    var sttMode by remember(currentSettings) { mutableStateOf(currentSettings.sttMode) }
    var ttsMode by remember(currentSettings) { mutableStateOf(currentSettings.ttsMode) }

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
                        text = "Phase 3: AI Brain (स्मार्ट निर्णय और टूल्स)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Google Gemini 2.5 Flash या Groq Llama 3.3 जोड़ें ताकि एजेंट आपकी हर बात समझकर अपने-आप टूल्स चला सके।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Google Gemini API Key (AIza...)") },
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
                        text = "Pro STT (दुनिया का सबसे तेज़ सुनने वाला इंजन)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Groq Whisper Large v3 Turbo: शोरगुल, हिंदी और Hinglish को 98%+ सटीकता से सुनता है। (Groq Key AI Brain में भी काम करती है!)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = groqKey,
                        onValueChange = { groqKey = it },
                        label = { Text("Groq API Key (gsk_...)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SttEngineMode.entries) { mode ->
                            FilterChip(
                                selected = sttMode == mode,
                                onClick = { sttMode = mode },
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
                        text = "Pro TTS (बिल्कुल इंसान जैसी नेचुरल आवाज़)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ElevenLabs Flash v2.5 या OpenAI HD TTS जोड़ें। Key न होने पर ऐप अपने-आप Android Native TTS इस्तेमाल करेगा।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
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
                        value = openAiKey,
                        onValueChange = { openAiKey = it },
                        label = { Text("OpenAI API Key (वैकल्पिक — Brain & HD TTS)") },
                        visualTransformation = PasswordVisualTransformation(),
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
                                elevenLabsApiKey = elevenKey,
                                elevenLabsVoiceId = elevenVoiceId,
                                openAiApiKey = openAiKey,
                                sttMode = sttMode,
                                ttsMode = ttsMode,
                                llmMode = llmMode
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("सेटिंग्स सेव करें")
                }
                OutlinedButton(
                    onClick = onTestVoice,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("आवाज़ टेस्ट करें")
                }
            }
        }
    }
}
