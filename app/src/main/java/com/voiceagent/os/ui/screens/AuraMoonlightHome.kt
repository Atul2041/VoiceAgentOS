package com.voiceagent.os.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.agent.AuraPersonality
import com.voiceagent.os.core.agent.QuantumBrainEngine
import com.voiceagent.os.core.agent.UserProfileStore
import com.voiceagent.os.core.i18n.AuraStrings
import com.voiceagent.os.core.i18n.LocalAuraStrings
import com.voiceagent.os.core.voice.AgentLogEntry
import com.voiceagent.os.core.voice.AgentState
import com.voiceagent.os.ui.components.Aura3DAvatarStage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun readLiveBatteryPercent(context: Context): Int = runCatching {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
}.getOrDefault(0)

private fun readLiveRamUsedPercent(context: Context): Int = runCatching {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    if (mi.totalMem <= 0L) 0 else (((mi.totalMem - mi.availMem) * 100L) / mi.totalMem).toInt().coerceIn(0, 100)
}.getOrDefault(0)

private fun timeGreeting(s: AuraStrings): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..4 -> s.greetLateNight
        in 5..11 -> s.greetMorning
        in 12..16 -> s.greetAfternoon
        in 17..21 -> s.greetEvening
        else -> s.greetLateNight
    }
}

/**
 * Full-bleed moonlit companion Home HUD powered by the live 3D VRM avatar stage,
 * localized system strings (English default + 35+ world/Indian languages),
 * live captions while speaking, and real-time voice/typing sync.
 */
@Composable
fun AuraMoonlightHome(
    assistantName: String,
    characterTheme: AuraCharacterTheme,
    personality: AuraPersonality,
    agentState: AgentState,
    partialTranscript: String,
    rmsLevel: Float,
    speakingText: String = "",
    speechRate: Float = 1.0f,
    use3DAvatar: Boolean = true,
    customVrmStamp: Long = 0L,
    batterySaver: Boolean = false,
    speakWhileTyping: Boolean = false,
    liveCaptionsEnabled: Boolean = true,
    writeWhileSpeakingEnabled: Boolean = true,
    isMuted: Boolean,
    logs: List<AgentLogEntry>,
    commandInput: String,
    onCommandInputChange: (String) -> Unit,
    onSendCommand: (String) -> Unit,
    onSpeakTypingEcho: (String) -> Unit = {},
    onOpenMenu: () -> Unit,
    onOpenPersonaGallery: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenChatTab: () -> Unit,
    onToggleMute: () -> Unit,
    onLaunchCameraVision: () -> Unit,
    onRunTool: (String, Map<String, Any?>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val s = LocalAuraStrings.current
    val qTelemetry by QuantumBrainEngine.telemetry.collectAsState()
    val batteryPct = remember(agentState, logs.size) { readLiveBatteryPercent(context) }
    val ramPct = remember(agentState, logs.size) { readLiveRamUsedPercent(context) }
    val userName = remember {
        val raw = runCatching { UserProfileStore.getActiveProfile(context) }.getOrDefault("Default")
        if (raw.isBlank() || raw.equals("Default", ignoreCase = true)) "Boss" else raw
    }
    val dayNum = remember { SimpleDateFormat("d", Locale.getDefault()).format(Date()) }
    val dayMonth = remember { SimpleDateFormat("EEE, MMM", Locale.getDefault()).format(Date()) }
    val greeting = remember(s.langTag) { timeGreeting(s) }

    val latestReply = logs.firstOrNull { it.speaker != "You" && it.speaker != "System" }
    var showReplyBubble by remember(latestReply?.id) {
        mutableStateOf(latestReply != null && latestReply.id != 1L)
    }

    // Write live typewriter caption synchronized with spoken text
    val activeSpeechFull = if (speakingText.isNotBlank()) speakingText else latestReply?.text.orEmpty()
    var revealedWords by remember(activeSpeechFull, agentState) { mutableIntStateOf(0) }
    LaunchedEffect(activeSpeechFull, agentState, liveCaptionsEnabled, speechRate) {
        if (!liveCaptionsEnabled || agentState != AgentState.SPEAKING || activeSpeechFull.isBlank()) {
            revealedWords = Int.MAX_VALUE
            return@LaunchedEffect
        }
        val words = activeSpeechFull.trim().split(Regex("\\s+"))
        revealedWords = 1
        val stepMs = (280L / speechRate.coerceIn(0.7f, 1.5f)).toLong().coerceIn(130L, 420L)
        for (i in 2..words.size) {
            delay(stepMs)
            revealedWords = i
        }
    }

    val glassSurface = Color(0xFF1A264A).copy(alpha = 0.66f)
    val glassBorder = Color.White.copy(alpha = 0.16f)
    val gold = Color(0xFFF3C66E)
    val shortName = assistantName.removeSuffix(" AI").ifBlank { "AURA" }

    Box(modifier = modifier.fillMaxSize()) {
        // Living full-bleed 3D VRM avatar stage across ALL personas (seamless 2D fallback)
        Aura3DAvatarStage(
            theme = characterTheme,
            agentState = agentState,
            rmsLevel = rmsLevel,
            speakingText = speakingText,
            speechRate = speechRate,
            use3DAvatar = use3DAvatar,
            customVrmStamp = customVrmStamp,
            batterySaver = batterySaver,
            bottomFadeAlpha = 0.90f,
            showAmbientEffects = true,
            interactiveTap = true
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(bottom = 92.dp) // room for floating pill bottom bar + glowing mic orb
        ) {
            // Minimal Floating Top Bar: Menu circle + Title | Mute + Bell circles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(glassSurface)
                        .border(1.dp, glassBorder, CircleShape)
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = shortName,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glassSurface)
                        .border(1.dp, glassBorder, CircleShape)
                        .clickable(onClick = onToggleMute),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (isMuted) Color(0xFFF87171) else gold,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glassSurface)
                        .border(1.dp, glassBorder, CircleShape)
                        .clickable { onRunTool("read_notifications", emptyMap()) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }

            // Floating Greeting (Left) + Live Q-Brain Pill (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = greeting,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                    Text(
                        text = userName,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glassSurface)
                        .border(1.dp, glassBorder, RoundedCornerShape(50))
                        .clickable(onClick = onOpenActivity)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = gold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Column {
                        Text(
                            text = "${qTelemetry.coherencePercent}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Q-Brain",
                            fontSize = 9.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            // Unobstructed Breathing 3D Companion Space
            Spacer(modifier = Modifier.weight(1f))

            // Live Listening Transcript or Synchronized Speaking Typewriter Caption Bubble
            AnimatedVisibility(visible = agentState != AgentState.IDLE || (showReplyBubble && latestReply != null)) {
                val displayText = when {
                    agentState == AgentState.LISTENING && partialTranscript.isNotBlank() -> partialTranscript
                    agentState == AgentState.LISTENING -> s.listening
                    agentState == AgentState.THINKING -> s.thinking
                    agentState == AgentState.SPEAKING -> {
                        if (activeSpeechFull.isBlank()) s.speaking
                        else if (liveCaptionsEnabled && revealedWords < Int.MAX_VALUE) {
                            activeSpeechFull.trim().split(Regex("\\s+")).take(revealedWords).joinToString(" ")
                        } else activeSpeechFull
                    }
                    else -> latestReply?.text.orEmpty()
                }
                Surface(
                    color = Color(0xFF141F40).copy(alpha = 0.80f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, gold.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clickable {
                            if (agentState == AgentState.IDLE) onOpenChatTab()
                        }
                ) {
                    Text(
                        text = displayText.take(200),
                        fontSize = 13.sp,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3 Frosted Action Pills: Music | Study | Persona
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FrostedQuickPill(
                    icon = Icons.Default.MusicNote,
                    label = s.pillMusic,
                    glassBg = Color(0xFF213163).copy(alpha = 0.72f),
                    borderColor = glassBorder,
                    onClick = { onRunTool("play_youtube_search", mapOf("query" to "lofi chill music")) },
                    modifier = Modifier.weight(1f)
                )
                FrostedQuickPill(
                    icon = Icons.Default.MenuBook,
                    label = s.pillStudy,
                    glassBg = Color(0xFF213163).copy(alpha = 0.72f),
                    borderColor = glassBorder,
                    onClick = onOpenWhiteboard,
                    modifier = Modifier.weight(1f)
                )
                FrostedQuickPill(
                    icon = Icons.Default.AutoAwesome,
                    label = s.pillPersona,
                    glassBg = Color(0xFF213163).copy(alpha = 0.72f),
                    borderColor = gold.copy(alpha = 0.45f),
                    iconTint = gold,
                    onClick = onOpenPersonaGallery,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3 Frosted Glass Live Bento Metric Cards: System | Today | Mood
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FrostedBentoCard(
                    icon = Icons.Default.BatteryStd,
                    title = s.cardSystem,
                    value = "$batteryPct%",
                    subtitle = s.cardBattery,
                    footNote = "RAM $ramPct%",
                    glassBg = glassSurface,
                    borderColor = glassBorder,
                    onClick = onOpenActivity,
                    modifier = Modifier.weight(1f)
                )
                FrostedBentoCard(
                    icon = Icons.Default.CalendarToday,
                    title = s.cardToday,
                    value = dayNum,
                    subtitle = dayMonth,
                    footNote = "",
                    glassBg = glassSurface,
                    borderColor = glassBorder,
                    onClick = { onRunTool("get_current_time_date", emptyMap()) },
                    modifier = Modifier.weight(1f)
                )
                FrostedBentoCard(
                    icon = Icons.Default.Favorite,
                    title = s.cardMood,
                    value = when (personality) {
                        AuraPersonality.FRIENDLY -> "Warm"
                        AuraPersonality.VENOM -> "Bold"
                        else -> "Pro"
                    },
                    subtitle = when (agentState) {
                        AgentState.LISTENING -> s.listening
                        AgentState.THINKING -> s.thinking
                        AgentState.SPEAKING -> s.speaking
                        else -> s.ready
                    },
                    footNote = "",
                    glassBg = glassSurface,
                    borderColor = glassBorder,
                    onClick = onOpenPersonaGallery,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Frosted Glass Chat Input Capsule (writes live while listening & optionally speaks while typing)
            val displayInput = if (writeWhileSpeakingEnabled && agentState == AgentState.LISTENING && partialTranscript.isNotBlank()) {
                partialTranscript
            } else {
                commandInput
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF1A2548).copy(alpha = 0.78f))
                    .border(1.dp, glassBorder, RoundedCornerShape(26.dp))
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AttachFile,
                    contentDescription = "Visual AI",
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier
                        .size(21.dp)
                        .clickable(onClick = onLaunchCameraVision)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (displayInput.isEmpty()) {
                        Text(
                            text = String.format(s.askPlaceholder, shortName),
                            color = Color.White.copy(alpha = 0.58f),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = displayInput,
                        onValueChange = { updated ->
                            if (speakWhileTyping && updated.length > commandInput.length &&
                                (updated.endsWith(" ") || updated.endsWith(".") || updated.endsWith("?") || updated.endsWith("!") || updated.endsWith("।"))
                            ) {
                                val lastWord = updated.trim().substringAfterLast(" ")
                                if (lastWord.isNotBlank()) onSpeakTypingEcho(lastWord)
                            }
                            onCommandInputChange(updated)
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(gold),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (commandInput.isNotBlank()) onSendCommand(commandInput)
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF283666).copy(alpha = 0.90f))
                        .clickable {
                            if (commandInput.isNotBlank()) onSendCommand(commandInput)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FrostedQuickPill(
    icon: ImageVector,
    label: String,
    glassBg: Color,
    borderColor: Color,
    iconTint: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(glassBg)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun FrostedBentoCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    footNote: String,
    glassBg: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(glassBg)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Color(0xFFF3D59B), modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
        Column {
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
            if (footNote.isNotBlank()) {
                Text(
                    text = footNote,
                    fontSize = 9.sp,
                    color = Color(0xFFF3C66E).copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Floating frosted pill bottom navigation bar with a prominent glowing GOLDEN center Mic Orb.
 * Preserves quick access to Home (0), Studio (2), Activity (1), and Chat (5);
 * Hub, Settings, Persona Gallery & Permissions sit in the Menu drawer & top bar.
 */
@Composable
fun AuraFloatingBottomBar(
    selectedTab: Int,
    agentState: AgentState,
    onSelectTab: (Int) -> Unit,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "mic_orb")
    val orbPulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (agentState == AgentState.LISTENING || agentState == AgentState.SPEAKING) 550 else 1800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val goldStart = Color(0xFFFFD87A)
    val goldEnd = Color(0xFFF59E0B)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Frosted Pill Bar
        val s = LocalAuraStrings.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF152042).copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(32.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FloatingNavItem(
                icon = Icons.Default.Home,
                label = s.navHome,
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f)
            )
            FloatingNavItem(
                icon = Icons.Default.Code,
                label = s.navStudio,
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(68.dp)) // room for center golden mic orb
            FloatingNavItem(
                icon = Icons.Default.History,
                label = s.navActivity,
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1f)
            )
            FloatingNavItem(
                icon = Icons.AutoMirrored.Filled.Chat,
                label = s.navChat,
                selected = selectedTab == 5,
                onClick = { onSelectTab(5) },
                modifier = Modifier.weight(1f)
            )
        }

        // Protruding Glowing Golden Center Mic Orb
        val isActiveVoice = agentState == AgentState.LISTENING || agentState == AgentState.SPEAKING
        Box(
            modifier = Modifier
                .offset(y = (-8).dp)
                .size(66.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isActiveVoice) {
                Box(
                    modifier = Modifier
                        .size((66 * orbPulse).dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFFFFD87A).copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                )
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(14.dp, CircleShape, ambientColor = goldEnd, spotColor = goldStart)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (agentState == AgentState.SPEAKING) listOf(Color(0xFFFCA5A5), Color(0xFFEF4444))
                            else listOf(Color(0xFFFFF4D2), goldStart, goldEnd)
                        )
                    )
                    .border(2.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    .clickable {
                        if (agentState == AgentState.SPEAKING) onStopSpeaking() else onMicClick()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (agentState == AgentState.SPEAKING) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = "Voice",
                    tint = Color(0xFF231806),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(Color(0xFFFFE59D), Color(0xFFD5A14B)))
                } else {
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFF1F1606) else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color(0xFF1F1606) else Color.White.copy(alpha = 0.78f),
            maxLines = 1
        )
    }
}

/**
 * Clean dedicated Chat history screen for tab 5 so Home stays open & portrait-first.
 */
@Composable
fun AuraChatHistoryTab(
    logs: List<AgentLogEntry>,
    commandInput: String,
    onCommandInputChange: (String) -> Unit,
    onSendCommand: (String) -> Unit,
    onLaunchCameraVision: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAuraStrings.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 14.dp)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(logs, key = { it.id }) { entry ->
                val isUser = entry.speaker == "You"
                Surface(
                    color = if (isUser) Color(0xFF3E3524) else Color(0xFF141F40),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isUser) Color(0xFFF3C66E).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(16.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = entry.speaker,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isUser) Color(0xFFF3C66E) else Color(0xFF38BDF8)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(text = entry.text, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(25.dp))
                .background(Color(0xFF1A2548))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(25.dp))
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AttachFile,
                contentDescription = "Visual AI",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp).clickable(onClick = onLaunchCameraVision)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (commandInput.isEmpty()) {
                    Text(String.format(s.askPlaceholder, "AURA"), color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
                }
                BasicTextField(
                    value = commandInput,
                    onValueChange = onCommandInputChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(Color(0xFFF3C66E)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (commandInput.isNotBlank()) onSendCommand(commandInput)
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF3C66E))
                    .clickable {
                        if (commandInput.isNotBlank()) onSendCommand(commandInput)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color(0xFF1F1606), modifier = Modifier.size(18.dp))
            }
        }
    }
}
