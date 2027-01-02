package com.voiceagent.os.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.voiceagent.os.core.accessibility.AgentAccessibilityService
import com.voiceagent.os.core.notifications.AuraNotificationListener
import com.voiceagent.os.core.permissions.SpecialPermission
import com.voiceagent.os.core.study.StudyBreakPreset
import com.voiceagent.os.core.study.StudyModeManager
import kotlinx.coroutines.delay
import java.util.Locale

private val NavyBg = Color(0xFF0B1228)
private val NavyBgBottom = Color(0xFF101B3C)
private val CardBg = Color(0xFF18244A)
private val CardInnerBg = Color(0xFF111A38)
private val PillBg = Color(0xFF21305F)
private val SkyBlueTop = Color(0xFF4FB3FF)
private val SkyBlueBottom = Color(0xFF1677FF)
private val GlowBlue = Color(0xFF2D96FF)

private data class InstalledAppItem(val label: String, val packageName: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuraStudyModeScreen(
    onRequestPermissions: (List<String>) -> Unit,
    onOpenSpecialPermission: (SpecialPermission) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(StudyModeManager.getState(context)) }
    var lineInput by remember { mutableStateOf(state.customLine) }
    var showAppPicker by remember { mutableStateOf(false) }

    // Live 1-second timer tick while a study session is active
    LaunchedEffect(state.isRunning, state.isPaused) {
        while (state.isRunning && !state.isPaused) {
            delay(1000L)
            state = StudyModeManager.getState(context)
        }
    }

    // Native Android contact picker for VIP emergency bypass contacts
    val contactPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val name = c.getString(0).orEmpty().trim()
                        val phone = c.getString(1).orEmpty().trim()
                        StudyModeManager.addVipContact(context, name, phone)
                        state = StudyModeManager.getState(context)
                    }
                }
            }
        }
    }

    val hasDnd = StudyModeManager.hasDndAccess(context)
    val hasSms = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
    val hasCallLog = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    val hasNotifListener = AuraNotificationListener.isConnected
    val hasAccessibility = AgentAccessibilityService.instance != null

    if (showAppPicker) {
        StudyDistractingAppsDialog(
            selectedPackages = state.blockedApps,
            onDismiss = { showAppPicker = false },
            onSave = { updated ->
                StudyModeManager.setBlockedApps(context, updated)
                state = StudyModeManager.getState(context)
                showAppPicker = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyBg, NavyBgBottom, NavyBg)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar matching glossy midnight-navy design
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFF283A71), Color(0xFF192652))))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "Study Mode",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF283A71), Color(0xFF192652))))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable(onClick = onOpenNotifications),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Card 1: Study Mode Hero, Timer, Breaks & Start
                StudyGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = GlowBlue, spotColor = GlowBlue)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF2A3E79), Color(0xFF1B2959))))
                                .border(1.dp, SkyBlueTop.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = SkyBlueTop, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Study Mode", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text("Calls and messages stay quiet while you study", fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Calls and WhatsApp stay quiet, and the caller gets a message that you are studying. If someone calls 3 times in a row, the 3rd call rings out loud.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color.White.copy(alpha = 0.78f)
                    )

                    if (state.isRunning) {
                        Spacer(modifier = Modifier.height(16.dp))
                        val total = state.totalSessionSec.coerceAtLeast(1)
                        val progress = ((total - state.remainingSec).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        val accent = if (state.isBreakPhase) Color(0xFF34D399) else SkyBlueTop
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(CardInnerBg)
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = when {
                                    state.isPaused -> "PAUSED"
                                    state.isBreakPhase -> "BREAK TIME"
                                    else -> "STUDYING • QUIET ON"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                                color = accent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatSeconds(state.remainingSec),
                                fontSize = 42.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (state.breakPreset != StudyBreakPreset.NONE) {
                                Text(
                                    text = "Current phase: ${formatSeconds(state.phaseRemainingSec)} left",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.68f)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudyActionPill(
                                    label = if (state.isPaused) "Resume" else "Pause",
                                    icon = if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    active = true,
                                    onClick = { state = StudyModeManager.togglePause(context) },
                                    modifier = Modifier.weight(1f)
                                )
                                StudyActionPill(
                                    label = "Stop",
                                    icon = Icons.Default.Stop,
                                    active = false,
                                    danger = true,
                                    onClick = { state = StudyModeManager.stopSession(context) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("How long will you study?", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudyModeManager.DURATION_OPTIONS.forEach { min ->
                                StudyGlowChip(
                                    label = "$min min",
                                    selected = state.durationMin == min,
                                    onClick = {
                                        StudyModeManager.setDuration(context, min)
                                        state = StudyModeManager.getState(context)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        Text("Breaks in between", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudyBreakPreset.entries.forEach { preset ->
                                StudyGlowChip(
                                    label = preset.label,
                                    selected = state.breakPreset == preset,
                                    onClick = {
                                        StudyModeManager.setBreakPreset(context, preset)
                                        state = StudyModeManager.getState(context)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        // Glowing blue full-width Start studying button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .shadow(14.dp, RoundedCornerShape(20.dp), ambientColor = GlowBlue, spotColor = SkyBlueTop)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF71C7FF), Color(0xFF288CFF), Color(0xFF1569F5))))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                                .clickable {
                                    state = StudyModeManager.startSession(context)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = Color(0xFF061631), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Start studying", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF061631))
                            }
                        }
                    }

                    // Show quick 1-tap permission chips only for anything not yet granted
                    val missingPerms = buildList<Pair<String, () -> Unit>> {
                        if (!hasDnd) add("DND Access" to {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        })
                        if (!hasCallLog) add("Call Log" to {
                            onRequestPermissions(listOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG))
                        })
                        if (!hasSms) add("SMS" to {
                            onRequestPermissions(listOf(Manifest.permission.SEND_SMS))
                        })
                        if (!hasNotifListener) add("WhatsApp Access" to {
                            onOpenSpecialPermission(SpecialPermission.NOTIFICATION_LISTENER)
                        })
                        if (!hasAccessibility && state.blockedApps.isNotEmpty()) add("App Blocker" to {
                            onOpenSpecialPermission(SpecialPermission.ACCESSIBILITY)
                        })
                    }
                    if (missingPerms.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Tap to enable full quiet/auto-reply features:",
                            fontSize = 11.sp,
                            color = Color(0xFFF3C66E)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            missingPerms.forEach { (label, action) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFFF3C66E).copy(alpha = 0.16f))
                                        .border(1.dp, Color(0xFFF3C66E).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .clickable(onClick = action)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Enable $label", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF3C66E))
                                }
                            }
                        }
                    }
                }

                // Card 2: Your studying (7-day vertical progress bars + daily goal)
                StudyGlassCard {
                    Text("Your studying", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Today ${state.todayMinutes} min. Goal ${state.dailyGoalMin} min.",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    val maxBar = maxOf(state.dailyGoalMin, state.weekStats.maxOfOrNull { it.minutes } ?: 0, 1)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(92.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        state.weekStats.forEachIndexed { idx, stat ->
                            val frac = (stat.minutes.toFloat() / maxBar.toFloat()).coerceIn(0f, 1f)
                            val isToday = idx == state.weekStats.lastIndex
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF263566).copy(alpha = 0.85f))
                                        .border(
                                            1.dp,
                                            if (isToday) SkyBlueTop.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f),
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (frac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(frac.coerceAtLeast(0.08f))
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Brush.verticalGradient(listOf(SkyBlueTop, SkyBlueBottom)))
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stat.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isToday) SkyBlueTop else Color.White.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Daily goal", fontSize = 13.sp, color = Color.White.copy(alpha = 0.72f))
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudyModeManager.GOAL_OPTIONS.forEach { goal ->
                            StudyGlowChip(
                                label = "$goal min",
                                selected = state.dailyGoalMin == goal,
                                onClick = {
                                    StudyModeManager.setDailyGoal(context, goal)
                                    state = StudyModeManager.getState(context)
                                }
                            )
                        }
                    }
                }

                // Card 3: What the caller gets
                StudyGlassCard {
                    Text("What the caller gets", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(modifier = Modifier.height(12.dp))

                    StudyToggleRow(
                        title = "Send the caller an SMS",
                        subtitle = "Once per caller in half an hour. Your plan's SMS rate applies.",
                        checked = state.smsAutoReplyEnabled,
                        onCheckedChange = { enabled ->
                            StudyModeManager.setSmsAutoReply(context, enabled)
                            if (enabled && !hasSms) {
                                onRequestPermissions(listOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG))
                            }
                            state = StudyModeManager.getState(context)
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    StudyToggleRow(
                        title = "Also tell people who message on WhatsApp",
                        subtitle = "Once per chat. Never in groups.",
                        checked = state.whatsAppAutoReplyEnabled,
                        onCheckedChange = { enabled ->
                            StudyModeManager.setWhatsAppAutoReply(context, enabled)
                            if (enabled && !hasNotifListener) {
                                onOpenSpecialPermission(SpecialPermission.NOTIFICATION_LISTENER)
                            }
                            state = StudyModeManager.getState(context)
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Your line", fontSize = 13.sp, color = Color.White.copy(alpha = 0.72f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardInnerBg)
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        BasicTextField(
                            value = lineInput,
                            onValueChange = {
                                lineInput = it
                                StudyModeManager.setCustomLine(context, it)
                                state = StudyModeManager.getState(context)
                            },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            cursorBrush = SolidColor(SkyBlueTop),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "{name} becomes your name. The line about calling 3 times is always added.",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.62f)
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("The caller will get this SMS", fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.previewSms,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Card 4: These people always get through
                StudyGlassCard {
                    Text("These people always get through", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("For example, your parents", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.72f))

                    if (state.vipContacts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.vipContacts.forEach { contact ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF21305F))
                                        .border(1.dp, SkyBlueTop.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                ) {
                                    Text("${contact.name} (${contact.phone})", fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(
                                        onClick = {
                                            StudyModeManager.removeVipContact(context, contact.phone)
                                            state = StudyModeManager.getState(context)
                                        },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    StudyActionPill(
                        label = "Add a contact",
                        icon = Icons.Default.ContactPhone,
                        active = false,
                        onClick = {
                            if (!hasContacts) {
                                onRequestPermissions(listOf(Manifest.permission.READ_CONTACTS))
                            }
                            runCatching {
                                val pickIntent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                contactPicker.launch(pickIntent)
                            }
                        }
                    )
                }

                // Card 5: Distracting apps
                StudyGlassCard {
                    Text("Distracting apps", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Open one while studying and you go straight back to Home.", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.72f))
                    if (state.blockedApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.blockedApps.size} app(s) selected${if (!hasAccessibility) " • Accessibility चालू करें ताकि ब्लॉकर काम करे" else " • Blocker ready"}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasAccessibility) Color(0xFF34D399) else Color(0xFFF3C66E)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    StudyActionPill(
                        label = if (state.blockedApps.isEmpty()) "Choose apps" else "Choose apps (${state.blockedApps.size})",
                        icon = Icons.Default.Apps,
                        active = false,
                        onClick = { showAppPicker = true }
                    )
                }

                // Bonus Card: Keep AI Tutor Whiteboard 1 tap away inside Study Mode
                StudyGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Whiteboard Tutor", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text("Formulas, diagrams & step-by-step lessons", fontSize = 12.sp, color = Color.White.copy(alpha = 0.68f))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        StudyActionPill(
                            label = "Open",
                            icon = Icons.Default.Draw,
                            active = true,
                            onClick = onOpenWhiteboard
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StudyGlassCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1E2D59), CardBg)))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(26.dp))
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
private fun StudyGlowChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .shadow(
                elevation = if (selected) 10.dp else 4.dp,
                shape = shape,
                ambientColor = if (selected) GlowBlue else Color.Black,
                spotColor = if (selected) SkyBlueTop else Color.Black
            )
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(SkyBlueTop, SkyBlueBottom))
                else Brush.verticalGradient(listOf(Color(0xFF283970), PillBg))
            )
            .border(
                1.dp,
                if (selected) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color(0xFF061631) else Color.White
        )
    }
}

@Composable
private fun StudyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF203060), Color(0xFF162247))))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.68f))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SkyBlueBottom,
                uncheckedThumbColor = Color(0xFF8EA1D1),
                uncheckedTrackColor = Color(0xFF0F1833)
            )
        )
    }
}

@Composable
private fun StudyActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val bg = when {
        danger -> Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C)))
        active -> Brush.verticalGradient(listOf(SkyBlueTop, SkyBlueBottom))
        else -> Brush.verticalGradient(listOf(Color(0xFF2A3C74), Color(0xFF1E2D5B)))
    }
    val fg = if (active && !danger) Color(0xFF061631) else Color.White
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .shadow(6.dp, shape)
            .clip(shape)
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun StudyDistractingAppsDialog(
    selectedPackages: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(selectedPackages.toMutableSet()) }

    val installedApps = remember {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                InstalledAppItem(label, pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    val filtered = remember(search, installedApps) {
        val q = search.trim().lowercase(Locale.getDefault())
        if (q.isBlank()) installedApps else installedApps.filter {
            it.label.lowercase(Locale.getDefault()).contains(q) || it.packageName.lowercase(Locale.getDefault()).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131F44),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Choose distracting apps", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search apps...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text("No apps found.", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val isChecked = app.packageName in working
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = working.toMutableSet()
                                        if (isChecked) next.remove(app.packageName) else next.add(app.packageName)
                                        working = next
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { ch ->
                                        val next = working.toMutableSet()
                                        if (ch) next.add(app.packageName) else next.remove(app.packageName)
                                        working = next
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = SkyBlueTop)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.packageName, color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(working.toSet()) }) {
                Text("Save (${working.size})", color = SkyBlueTop, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White.copy(alpha = 0.72f))
            }
        }
    )
}

private fun formatSeconds(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val hrs = s / 3600
    val mins = (s % 3600) / 60
    val secs = s % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
}
