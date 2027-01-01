package com.voiceagent.os.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.voiceagent.os.core.permissions.PermissionGroup
import com.voiceagent.os.core.permissions.PermissionManager
import com.voiceagent.os.core.permissions.PermissionSnapshot
import com.voiceagent.os.core.permissions.SpecialPermission
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.AgentLogEntry
import com.voiceagent.os.core.voice.AgentState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentHomeScreen(
    permissionSnapshot: PermissionSnapshot,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenSpecialPermission: (SpecialPermission) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var agentState by remember { mutableStateOf(AgentState.IDLE) }
    var commandInput by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val logs = remember {
        mutableStateListOf(
            AgentLogEntry(
                id = 1L,
                speaker = "Agent",
                text = "नमस्ते! Phase 1 कोर सिस्टम तैयार है। नीचे दिए गए 'अनुमति केंद्र' में जाकर परमिशन दें, या टेस्ट टूल्स चलाएँ।"
            )
        )
    }

    fun appendLog(speaker: String, text: String) {
        logs.add(0, AgentLogEntry(id = System.nanoTime(), speaker = speaker, text = text))
    }

    fun runTool(toolName: String) {
        scope.launch {
            agentState = AgentState.THINKING
            val tool = ToolRegistry.getTool(toolName)
            val result = tool?.execute(context, emptyMap())
            if (result != null) {
                appendLog("Agent", result.message)
            } else {
                appendLog("Agent", "टूल '$toolName' नहीं मिला।")
            }
            agentState = AgentState.IDLE
        }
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
                            text = "Phase 1 • ${ToolRegistry.count()} टूल्स • ${permissionSnapshot.grantedCount}/${permissionSnapshot.totalCount} अनुमतियाँ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = "Agent") },
                    label = { Text("एजेंट") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Security, contentDescription = "Permissions") },
                    label = { Text("अनुमति केंद्र") }
                )
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            AgentConsoleTab(
                modifier = Modifier.padding(innerPadding),
                agentState = agentState,
                commandInput = commandInput,
                logs = logs,
                onCommandInputChange = { commandInput = it },
                onOrbClick = {
                    agentState = if (agentState == AgentState.IDLE) {
                        appendLog("System", "माइक ट्रिगर हुआ (Phase 2 में Live STT/TTS जुड़ेगा)।")
                        AgentState.LISTENING
                    } else {
                        AgentState.IDLE
                    }
                },
                onRunTool = ::runTool,
                onSendCommand = { text ->
                    if (text.isNotBlank()) {
                        appendLog("You", text)
                        commandInput = ""
                        when {
                            text.contains("device", ignoreCase = true) || text.contains("फोन") ->
                                runTool("get_device_info")
                            text.contains("perm", ignoreCase = true) || text.contains("अनुमति") ->
                                runTool("check_permissions_status")
                            else ->
                                appendLog(
                                    "Agent",
                                    "कमांड मिला: \"$text\" — Phase 3 में AI Brain इसे ऑटोमैटिक 150+ टूल्स से जोड़ेगा।"
                                )
                        }
                    }
                }
            )
        } else {
            PermissionCenterTab(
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
        }
    }
}

@Composable
private fun AgentConsoleTab(
    modifier: Modifier = Modifier,
    agentState: AgentState,
    commandInput: String,
    logs: List<AgentLogEntry>,
    onCommandInputChange: (String) -> Unit,
    onOrbClick: () -> Unit,
    onRunTool: (String) -> Unit,
    onSendCommand: (String) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orbPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (agentState == AgentState.LISTENING) 1.14f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (agentState == AgentState.LISTENING) 650 else 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .size(136.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                )
                .clickable(onClick = onOrbClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "Voice Mic",
                modifier = Modifier.size(48.dp),
                tint = Color.White
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = agentState.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = { onRunTool("get_device_info") },
                modifier = Modifier.weight(1f)
            ) {
                Text("डिवाइस जानकारी", maxLines = 1)
            }
            FilledTonalButton(
                onClick = { onRunTool("check_permissions_status") },
                modifier = Modifier.weight(1f)
            ) {
                Text("अनुमति जांचें", maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
                    imageVector = Icons.Default.Send,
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
