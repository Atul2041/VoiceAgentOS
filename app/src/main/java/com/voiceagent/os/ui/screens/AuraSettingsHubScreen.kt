package com.voiceagent.os.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.BuildConfig
import com.voiceagent.os.core.settings.AddressingStyle
import com.voiceagent.os.core.settings.AuraPreferences
import com.voiceagent.os.core.settings.AuraPreferencesStore
import com.voiceagent.os.core.settings.CompanionTone
import com.voiceagent.os.core.settings.MusicAppChoice
import com.voiceagent.os.core.voice.VoiceLanguage
import com.voiceagent.os.core.voice.VoiceSettings

private val HubBg = Color(0xFF0A0F18)
private val HubSurface = Color(0xFF131B29)
private val HubElevated = Color(0xFF1A2436)
private val HubGold = Color(0xFFE6BC6A)
private val HubTeal = Color(0xFF2DD4BF)
private val HubLine = Color.White.copy(alpha = 0.08f)

enum class AuraSettingsPage {
    INDEX,
    PROFILE,
    PREFERENCES,
    CALLS_DRIVING,
    APP_LOCK,
    BACKUP,
    BATTERY
}

private data class SettingsRowModel(
    val section: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String = "",
    val keywords: String = "",
    val onClick: () -> Unit
)

/**
 * Original Obsidian-Slate + Champagne-Gold + Teal Settings Hub for AURA AI.
 * Keeps all Profile, Assistant, Language, Calls/Driving, App Lock, Backup & System options
 * neatly organized inside the Settings tab without cluttering the left drawer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuraSettingsHubScreen(
    voiceSettings: VoiceSettings,
    currentLanguage: VoiceLanguage,
    isWakeWordEnabled: Boolean,
    permissionCountLabel: String,
    onSaveVoiceSettings: (VoiceSettings) -> Unit,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onToggleWakeWord: () -> Unit,
    onOpenVoiceEngine: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenPersonaGallery: () -> Unit,
    onOpenStudyMode: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenCodingStudio: () -> Unit,
    onOpenMarketing: () -> Unit,
    onOpenPcHub: () -> Unit,
    onOpenPrivacyDialog: () -> Unit,
    onRequestPermissions: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var page by remember { mutableStateOf(AuraSettingsPage.INDEX) }
    var search by remember { mutableStateOf("") }
    var prefs by remember { mutableStateOf(AuraPreferencesStore.load(context)) }
    var toastMsg by remember { mutableStateOf("") }

    fun reload() {
        prefs = AuraPreferencesStore.load(context)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HubBg)
    ) {
        if (page != AuraSettingsPage.INDEX) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(HubSurface)
                        .border(1.dp, HubLine, RoundedCornerShape(12.dp))
                        .clickable {
                            toastMsg = ""
                            page = AuraSettingsPage.INDEX
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = HubGold, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = when (page) {
                        AuraSettingsPage.PROFILE -> "Personal Profile"
                        AuraSettingsPage.PREFERENCES -> "AURA Preferences"
                        AuraSettingsPage.CALLS_DRIVING -> "Calls & Driving Mode"
                        AuraSettingsPage.APP_LOCK -> "App Lock & Privacy"
                        AuraSettingsPage.BACKUP -> "Local Backup & Restore"
                        AuraSettingsPage.BATTERY -> "Battery & Performance"
                        else -> "Settings"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        if (toastMsg.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(HubTeal.copy(alpha = 0.14f))
                    .border(1.dp, HubTeal.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(toastMsg, fontSize = 12.sp, color = HubTeal, fontWeight = FontWeight.SemiBold)
            }
        }

        when (page) {
            AuraSettingsPage.INDEX -> {
                val rows = remember(prefs, currentLanguage, isWakeWordEnabled, permissionCountLabel, voiceSettings.assistantName) {
                    listOf(
                        SettingsRowModel(
                            section = "PROFILE & ACCESS",
                            title = "Personal Profile",
                            subtitle = "Display name, addressing style, music app & optional YouTube key",
                            icon = Icons.Default.Person,
                            badge = prefs.displayName.ifBlank { "Set" },
                            keywords = "name phone music spotify youtube key account",
                            onClick = { page = AuraSettingsPage.PROFILE }
                        ),
                        SettingsRowModel(
                            section = "ASSISTANT CORE",
                            title = "AURA Preferences",
                            subtitle = "Assistant name, wake phrase, tone, memory & language (${currentLanguage.label})",
                            icon = Icons.Default.Tune,
                            badge = currentLanguage.tag.uppercase(),
                            keywords = "language gujarati hindi english wake phrase tone memory reels updates",
                            onClick = { page = AuraSettingsPage.PREFERENCES }
                        ),
                        SettingsRowModel(
                            section = "ASSISTANT CORE",
                            title = "Voice & Brain Engine",
                            subtitle = "DeepSeek, Gemini, Claude, OpenAI, STT/TTS, License & Updater",
                            icon = Icons.Default.GraphicEq,
                            badge = "Keys",
                            keywords = "api key gemini deepseek claude openai groq voice tts stt license",
                            onClick = onOpenVoiceEngine
                        ),
                        SettingsRowModel(
                            section = "ASSISTANT CORE",
                            title = "Persona Studio",
                            subtitle = "Switch live companion visual styles & themes",
                            icon = Icons.Default.Face,
                            keywords = "theme look avatar gallery",
                            onClick = onOpenPersonaGallery
                        ),
                        SettingsRowModel(
                            section = "ASSISTANT CORE",
                            title = "Playbooks & Rules",
                            subtitle = "Custom voice shortcuts, routines & self-learning rules",
                            icon = Icons.Default.VerifiedUser,
                            keywords = "skills shortcuts commands routines rules",
                            onClick = onOpenRules
                        ),
                        SettingsRowModel(
                            section = "ASSISTANT CORE",
                            title = "Coding & Sub-Agents",
                            subtitle = "App Studio, Termux bridge & Cloud APK builder",
                            icon = Icons.Default.Code,
                            keywords = "sub-agents coding apk builder termux python kotlin",
                            onClick = onOpenCodingStudio
                        ),
                        SettingsRowModel(
                            section = "COMMS & AUTOMATION",
                            title = "Calls & Driving Mode",
                            subtitle = "Call announcements, loudspeaker defaults & 60-min driving auto-SMS",
                            icon = Icons.Default.DirectionsCar,
                            badge = if (prefs.drivingModeEnabled) "ON ${prefs.drivingRemainingMin}m" else "OFF",
                            keywords = "driving call speakerphone auto reply sms",
                            onClick = { page = AuraSettingsPage.CALLS_DRIVING }
                        ),
                        SettingsRowModel(
                            section = "COMMS & AUTOMATION",
                            title = "Study Mode",
                            subtitle = "Quiet DND focus timer, breaks, 3-call breakthrough & app blocker",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            keywords = "study focus dnd block apps pomodoro",
                            onClick = onOpenStudyMode
                        ),
                        SettingsRowModel(
                            section = "COMMS & AUTOMATION",
                            title = "Messages & WhatsApp",
                            subtitle = "Alert reader, WhatsApp auto-reply & notification logs",
                            icon = Icons.Default.MarkChatUnread,
                            keywords = "whatsapp sms messages notifications auto reply",
                            onClick = onOpenNotifications
                        ),
                        SettingsRowModel(
                            section = "COMMS & AUTOMATION",
                            title = "Creator & Social",
                            subtitle = "Captions, scripts, Ghost Creator & marketing tools",
                            icon = Icons.Default.Campaign,
                            keywords = "social media marketing reels captions email",
                            onClick = onOpenMarketing
                        ),
                        SettingsRowModel(
                            section = "PRIVACY, DATA & SYSTEM",
                            title = "Cloud & Connectors",
                            subtitle = "PC ⇄ Phone bridge, GitHub Cloud APK & smart links",
                            icon = Icons.Default.SwapHoriz,
                            keywords = "connectors github pc phone bridge",
                            onClick = onOpenPcHub
                        ),
                        SettingsRowModel(
                            section = "PRIVACY, DATA & SYSTEM",
                            title = "App Lock & Privacy",
                            subtitle = "4-digit PIN lock (salted SHA-256) & Privacy Policy",
                            icon = Icons.Default.Lock,
                            badge = if (prefs.pinLockEnabled) "PIN ON" else "OFF",
                            keywords = "lock pin security privacy password",
                            onClick = { page = AuraSettingsPage.APP_LOCK }
                        ),
                        SettingsRowModel(
                            section = "PRIVACY, DATA & SYSTEM",
                            title = "Local Backup & Restore",
                            subtitle = "Export/restore profile & preferences locally as JSON",
                            icon = Icons.Default.Save,
                            keywords = "backup restore export import json",
                            onClick = { page = AuraSettingsPage.BACKUP }
                        ),
                        SettingsRowModel(
                            section = "PRIVACY, DATA & SYSTEM",
                            title = "Permissions & Accessibility",
                            subtitle = "Manage mic, SMS, DND, notifications & screen access ($permissionCountLabel)",
                            icon = Icons.Default.Security,
                            badge = permissionCountLabel,
                            keywords = "permissions accessibility advanced safety",
                            onClick = onOpenPermissions
                        ),
                        SettingsRowModel(
                            section = "PRIVACY, DATA & SYSTEM",
                            title = "Battery & Performance",
                            subtitle = "Low-power toggle & Android background optimization settings",
                            icon = Icons.Default.BatteryChargingFull,
                            badge = if (prefs.batterySaverEnabled) "SAVER" else "STD",
                            keywords = "battery saver optimization background",
                            onClick = { page = AuraSettingsPage.BATTERY }
                        )
                    )
                }

                val filteredGroups = remember(search, rows) {
                    val q = search.trim().lowercase()
                    val matched = if (q.isBlank()) rows else rows.filter {
                        it.title.lowercase().contains(q) ||
                            it.subtitle.lowercase().contains(q) ||
                            it.section.lowercase().contains(q) ||
                            it.keywords.lowercase().contains(q)
                    }
                    listOf("PROFILE & ACCESS", "ASSISTANT CORE", "COMMS & AUTOMATION", "PRIVACY, DATA & SYSTEM")
                        .mapNotNull { sec ->
                            val items = matched.filter { it.section == sec }
                            if (items.isEmpty()) null else sec to items
                        }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Clean hairline search field
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(HubSurface)
                            .border(1.dp, HubLine, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = HubGold.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (search.isEmpty()) {
                                Text("Find any setting...", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = search,
                                onValueChange = { search = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                cursorBrush = SolidColor(HubGold),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    filteredGroups.forEach { (section, items) ->
                        Text(
                            text = section,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = HubGold.copy(alpha = 0.85f),
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(HubSurface)
                                .border(1.dp, HubLine, RoundedCornerShape(16.dp))
                        ) {
                            items.forEachIndexed { idx, item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = item.onClick)
                                        .padding(horizontal = 14.dp, vertical = 13.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(HubElevated)
                                            .border(1.dp, HubGold.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(item.icon, contentDescription = null, tint = HubGold, modifier = Modifier.size(19.dp))
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.subtitle, fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.62f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (item.badge.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (item.badge.startsWith("ON") || item.badge == "PIN ON") HubTeal.copy(alpha = 0.18f) else HubElevated)
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = item.badge,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (item.badge.startsWith("ON") || item.badge == "PIN ON") HubTeal else HubGold
                                            )
                                        }
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.38f), modifier = Modifier.size(20.dp))
                                }
                                if (idx < items.lastIndex) {
                                    HorizontalDivider(color = HubLine, modifier = Modifier.padding(start = 64.dp))
                                }
                            }
                        }
                    }

                    Text(
                        text = "AURA AI • v${BuildConfig.VERSION_NAME}",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.42f),
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                    )
                }
            }

            AuraSettingsPage.PROFILE -> {
                var name by remember { mutableStateOf(prefs.displayName) }
                var style by remember { mutableStateOf(prefs.addressingStyle) }
                var phone by remember { mutableStateOf(prefs.localPhoneOptional) }
                var music by remember { mutableStateOf(prefs.defaultMusicApp) }
                var song by remember { mutableStateOf(prefs.favoriteSong) }
                var ytHandle by remember { mutableStateOf(prefs.youtubeChannelHandle) }
                var ytKey by remember { mutableStateOf(prefs.youtubeApiKey) }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HubCard("Identity") {
                        Text("How AURA addresses you (leave blank for \"Friend\")", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.65f))
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Addressing Style", fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AddressingStyle.entries.forEach { opt ->
                                HubChip(opt.label, style == opt) { style = opt }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Optional Phone (stored locally only)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HubCard("Music & Entertainment") {
                        Text("Preferred music app", fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MusicAppChoice.entries.forEach { m ->
                                HubChip(m.label, music == m) { music = m }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = song,
                            onValueChange = { song = it },
                            label = { Text("Favorite Song (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HubCard("YouTube (Optional)") {
                        Text("Add your own YouTube Data API key only if needed.", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.65f))
                        OutlinedTextField(value = ytHandle, onValueChange = { ytHandle = it }, label = { Text("Channel Handle (@yourchannel)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = ytKey,
                            onValueChange = { ytKey = it },
                            label = { Text("YouTube Data API Key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            AuraPreferencesStore.updateProfile(context, name, style, phone, music, song, ytHandle, ytKey)
                            reload()
                            toastMsg = "Personal Profile सेव हो गया!"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HubGold, contentColor = Color(0xFF171207)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Profile", fontWeight = FontWeight.ExtraBold)
                    }

                    OutlinedButton(
                        onClick = onOpenVoiceEngine,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open AI API Keys (DeepSeek, Gemini, Claude, OpenAI)", color = HubTeal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            AuraSettingsPage.PREFERENCES -> {
                var assistantName by remember(voiceSettings.assistantName) { mutableStateOf(voiceSettings.assistantName) }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HubCard("Assistant Identity") {
                        OutlinedTextField(
                            value = assistantName,
                            onValueChange = { assistantName = it },
                            label = { Text("Assistant Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val clean = assistantName.trim().ifBlank { "AURA AI" }
                                onSaveVoiceSettings(voiceSettings.copy(assistantName = clean))
                                toastMsg = "Assistant name updated: $clean"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HubGold, contentColor = Color(0xFF171207)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Name", fontWeight = FontWeight.Bold)
                        }
                        HubToggle("Wake phrase (\"Hey AURA\")", "Listen for assistant name while active", isWakeWordEnabled) {
                            onToggleWakeWord()
                        }
                        OutlinedButton(onClick = onOpenPersonaGallery, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Open Persona Studio (3D & Urmila)", color = HubGold, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    HubCard("Companion Tone") {
                        Text("Choose how AURA responds in conversations.", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.65f))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompanionTone.entries.forEach { tone ->
                                HubChip(tone.label, prefs.companionTone == tone) {
                                    AuraPreferencesStore.setCompanionTone(context, tone)
                                    onSaveVoiceSettings(voiceSettings.copy(personalityId = tone.id))
                                    reload()
                                }
                            }
                        }
                        Text(prefs.companionTone.desc, fontSize = 11.5.sp, color = HubTeal)
                    }

                    // Full Global + Indian Language & Live Read/Write Sync Card
                    val langSavedTag = remember(currentLanguage) {
                        com.voiceagent.os.core.i18n.AuraLanguageManager.getSavedSelectionTag(context)
                    }
                    var langQuery by remember { mutableStateOf("") }
                    var speakTyping by remember {
                        mutableStateOf(com.voiceagent.os.core.i18n.AuraLanguageManager.isSpeakWhileTyping(context))
                    }
                    var liveCaps by remember {
                        mutableStateOf(com.voiceagent.os.core.i18n.AuraLanguageManager.isLiveCaptionsEnabled(context))
                    }
                    var writeListen by remember {
                        mutableStateOf(com.voiceagent.os.core.i18n.AuraLanguageManager.isWriteWhileSpeakingEnabled(context))
                    }

                    HubCard("Language & Speech Sync (35+)") {
                        Text(
                            "Changes app UI text, AI replies, speech input (STT) & spoken voice (TTS).",
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                        OutlinedTextField(
                            value = langQuery,
                            onValueChange = { langQuery = it },
                            placeholder = { Text("Search language (e.g. Hindi, Gujarati, Arabic, Spanish)...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val isSys = langSavedTag.equals(com.voiceagent.os.core.i18n.AuraAppLanguage.SYSTEM_TAG, true)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            HubChip("System Language", isSys) {
                                val resolved = com.voiceagent.os.core.i18n.AuraAppLanguage.resolveDeviceLanguage()
                                com.voiceagent.os.core.i18n.AuraLanguageManager.setAppLanguageTag(
                                    context,
                                    com.voiceagent.os.core.i18n.AuraAppLanguage.SYSTEM_TAG
                                )
                                onSelectLanguage(VoiceLanguage.fromTag(resolved.tag))
                                reload()
                                toastMsg = "Using system language: ${resolved.label}"
                            }
                        }
                        val q = langQuery.trim().lowercase()
                        val filteredGlobal = com.voiceagent.os.core.i18n.AuraAppLanguage.entries.filter {
                            it.region == com.voiceagent.os.core.i18n.AuraLangRegion.GLOBAL &&
                                (q.isBlank() || it.label.lowercase().contains(q) || it.nativeLabel.lowercase().contains(q) || it.tag.lowercase().contains(q))
                        }
                        val filteredIndia = com.voiceagent.os.core.i18n.AuraAppLanguage.entries.filter {
                            it.region == com.voiceagent.os.core.i18n.AuraLangRegion.INDIA &&
                                (q.isBlank() || it.label.lowercase().contains(q) || it.nativeLabel.lowercase().contains(q) || it.tag.lowercase().contains(q))
                        }
                        if (filteredGlobal.isNotEmpty()) {
                            Text("Global Languages", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HubGold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                filteredGlobal.forEach { appLang ->
                                    val sel = !isSys && currentLanguage.tag.equals(appLang.tag, true)
                                    HubChip("${appLang.nativeLabel} (${appLang.label})", sel) {
                                        com.voiceagent.os.core.i18n.AuraLanguageManager.setAppLanguageTag(context, appLang.tag)
                                        onSelectLanguage(VoiceLanguage.fromTag(appLang.tag))
                                        reload()
                                        toastMsg = "Language set to ${appLang.label}"
                                    }
                                }
                            }
                        }
                        if (filteredIndia.isNotEmpty()) {
                            Text("Indian Languages (22 Scheduled)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HubGold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                filteredIndia.forEach { appLang ->
                                    val sel = !isSys && currentLanguage.tag.equals(appLang.tag, true)
                                    HubChip("${appLang.nativeLabel} (${appLang.label})", sel) {
                                        com.voiceagent.os.core.i18n.AuraLanguageManager.setAppLanguageTag(context, appLang.tag)
                                        onSelectLanguage(VoiceLanguage.fromTag(appLang.tag))
                                        reload()
                                        toastMsg = "Language set to ${appLang.label}"
                                    }
                                }
                            }
                        }
                        HubToggle(
                            "Speak while typing",
                            "Read words aloud as you finish typing each word",
                            speakTyping
                        ) {
                            speakTyping = it
                            com.voiceagent.os.core.i18n.AuraLanguageManager.setSpeakWhileTyping(context, it)
                        }
                        HubToggle(
                            "Write live captions while speaking",
                            "Reveal spoken reply word-by-word on screen in real time",
                            liveCaps
                        ) {
                            liveCaps = it
                            com.voiceagent.os.core.i18n.AuraLanguageManager.setLiveCaptionsEnabled(context, it)
                        }
                        HubToggle(
                            "Write transcript live while listening",
                            "Stream your voice directly into the input box as you speak",
                            writeListen
                        ) {
                            writeListen = it
                            com.voiceagent.os.core.i18n.AuraLanguageManager.setWriteWhileSpeakingEnabled(context, it)
                        }
                    }

                    // Open-Source Voice Engines (Kokoro-82M / Chatterbox / VoxCPM2 / Faster-Whisper)
                    var openTtsUrl by remember(voiceSettings.openTtsUrl) { mutableStateOf(voiceSettings.openTtsUrl) }
                    var openTtsVoice by remember(voiceSettings.openTtsVoice) { mutableStateOf(voiceSettings.openTtsVoice) }
                    var openSttUrl by remember(voiceSettings.openSttUrl) { mutableStateOf(voiceSettings.openSttUrl) }
                    HubCard("Open-Source Voice (Kokoro / Chatterbox / Whisper)") {
                        Text(
                            "Connect any free MIT/Apache-2.0 OpenAI-compatible voice server (Kokoro-FastAPI, Chatterbox, Piper, Faster-Whisper, Whisper.cpp). Blank = built-in Neural TTS/STT.",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                        OutlinedTextField(
                            value = openTtsUrl,
                            onValueChange = { openTtsUrl = it },
                            label = { Text("Open TTS Server URL (e.g. http://192.168.1.5:8880)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = openTtsVoice,
                            onValueChange = { openTtsVoice = it },
                            label = { Text("Voice ID (e.g. af_heart, hf_alpha)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = openSttUrl,
                            onValueChange = { openSttUrl = it },
                            label = { Text("Open Whisper STT URL (e.g. http://192.168.1.5:8000)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveVoiceSettings(
                                    voiceSettings.copy(
                                        openTtsUrl = openTtsUrl.trim().trimEnd('/'),
                                        openTtsVoice = openTtsVoice.trim().ifBlank { "af_heart" },
                                        openSttUrl = openSttUrl.trim().trimEnd('/')
                                    )
                                )
                                toastMsg = "Open-source voice servers saved."
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HubGold, contentColor = Color(0xFF171207)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Voice Endpoints", fontWeight = FontWeight.Bold)
                        }
                    }

                    HubCard("Memory, Reels & Updates") {
                        HubToggle(
                            "Auto memory",
                            "Save helpful preferences locally. Passwords, OTPs, PINs & card numbers are never stored.",
                            prefs.autoMemoryEnabled
                        ) {
                            AuraPreferencesStore.setAutoMemory(context, it); reload()
                        }
                        HubToggle(
                            "Reels auto-scroll helper",
                            "Off by default. Leaves Instagram scrolling alone unless turned on.",
                            prefs.reelsAutoScrollEnabled
                        ) {
                            AuraPreferencesStore.setReelsAutoScroll(context, it); reload()
                        }
                        HubToggle(
                            "Background update checks",
                            "Check GitHub releases automatically when opening AURA AI.",
                            prefs.backgroundUpdateCheck
                        ) {
                            AuraPreferencesStore.setBackgroundUpdateCheck(context, it); reload()
                        }
                    }
                }
            }

            AuraSettingsPage.CALLS_DRIVING -> {
                var drivingTpl by remember { mutableStateOf(prefs.drivingSmsTemplate) }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HubCard("Call Handling") {
                        HubToggle(
                            "Announce incoming calls",
                            "Speak caller name aloud when phone rings",
                            voiceSettings.callAnnouncerEnabled
                        ) { enabled ->
                            onSaveVoiceSettings(voiceSettings.copy(callAnnouncerEnabled = enabled))
                            if (enabled) onRequestPermissions(listOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS))
                        }
                        HubToggle(
                            "Speakerphone on answered calls",
                            "Prefer loudspeaker when AURA answers",
                            prefs.speakerOnAnswer
                        ) {
                            AuraPreferencesStore.setSpeakerPrefs(context, it, prefs.speakerOnPlace); reload()
                        }
                        HubToggle(
                            "Speakerphone on placed calls",
                            "Prefer loudspeaker when AURA places a call",
                            prefs.speakerOnPlace
                        ) {
                            AuraPreferencesStore.setSpeakerPrefs(context, prefs.speakerOnAnswer, it); reload()
                        }
                    }

                    HubCard("Driving Mode (Max 60 min)") {
                        Text(
                            "Quiets incoming calls for up to 1 hour and sends one auto-SMS reply per caller every 30 minutes. Switches off automatically afterward.",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        HubToggle(
                            title = if (prefs.drivingModeEnabled) "Driving Mode ON (${prefs.drivingRemainingMin}m left)" else "Enable Driving Mode",
                            subtitle = "Say \"driving mode band karo\" anytime to stop",
                            checked = prefs.drivingModeEnabled
                        ) { enabled ->
                            AuraPreferencesStore.setDrivingMode(context, enabled)
                            if (enabled) onRequestPermissions(listOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG))
                            reload()
                            toastMsg = if (enabled) "ड्राइविंग मोड चालू (अधिकतम 60 मिनट)।" else "ड्राइविंग मोड बंद कर दिया गया।"
                        }
                        OutlinedTextField(
                            value = drivingTpl,
                            onValueChange = { drivingTpl = it },
                            label = { Text("Auto-SMS template ({name} = your name)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Preview: ${AuraPreferencesStore.buildDrivingReply(context, drivingTpl)}",
                            fontSize = 11.5.sp,
                            color = HubTeal
                        )
                        Button(
                            onClick = {
                                AuraPreferencesStore.setDrivingSmsTemplate(context, drivingTpl)
                                reload()
                                toastMsg = "Driving Mode SMS सेव हो गया!"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HubGold, contentColor = Color(0xFF171207)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Message", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            AuraSettingsPage.APP_LOCK -> {
                var pinInput by remember { mutableStateOf("") }
                var pinConfirm by remember { mutableStateOf("") }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HubCard("4-Digit PIN Lock") {
                        Text(
                            text = if (prefs.pinLockEnabled) "Status: PIN Lock ACTIVE (stored as salted SHA-256 hash)." else "Status: Unlocked. Set a 4-digit PIN to protect AURA AI on launch.",
                            fontSize = 12.sp,
                            color = if (prefs.pinLockEnabled) HubTeal else Color.White.copy(alpha = 0.72f)
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text("New 4-digit PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pinConfirm,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinConfirm = it },
                            label = { Text("Confirm 4-digit PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    when {
                                        pinInput.length != 4 -> toastMsg = "PIN ठीक 4 अंकों का होना चाहिए।"
                                        pinInput != pinConfirm -> toastMsg = "दोनों PIN मेल नहीं खाते।"
                                        AuraPreferencesStore.setPin(context, pinInput) -> {
                                            pinInput = ""; pinConfirm = ""; reload()
                                            toastMsg = "App Lock PIN सक्रिय हो गया!"
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HubGold, contentColor = Color(0xFF171207)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Enable / Update PIN", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            if (prefs.pinLockEnabled) {
                                OutlinedButton(
                                    onClick = {
                                        AuraPreferencesStore.clearPin(context); reload()
                                        toastMsg = "PIN Lock हटा दिया गया।"
                                    }
                                ) {
                                    Text("Disable", color = Color(0xFFF87171), fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    HubCard("Privacy & Data Controls") {
                        Text(
                            "Your AI API keys, messages, and profile stay strictly inside your phone storage.",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        OutlinedButton(onClick = onOpenPrivacyDialog, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Policy, contentDescription = null, tint = HubGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("View Privacy Policy", color = HubGold)
                        }
                    }
                }
            }

            AuraSettingsPage.BACKUP -> {
                var importText by remember { mutableStateOf("") }
                val exported = remember(prefs) { AuraPreferencesStore.exportSafeBackupJson(context) }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HubCard("Export Settings (Safe Local JSON)") {
                        Text(
                            "Copies your profile, tone, language, driving template, and preferences. API keys, phone number, and PIN are excluded for safety.",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(exported))
                                toastMsg = "Backup JSON क्लिपबोर्ड पर कॉपी हो गया!"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HubGold, contentColor = Color(0xFF171207)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Backup JSON", fontWeight = FontWeight.Bold)
                        }
                    }

                    HubCard("Restore Backup JSON") {
                        OutlinedTextField(
                            value = importText,
                            onValueChange = { importText = it },
                            label = { Text("Paste exported JSON here") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                val res = AuraPreferencesStore.importSafeBackupJson(context, importText)
                                toastMsg = res.getOrElse { "Error: ${it.localizedMessage}" }
                                reload()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Restore Preferences", color = HubTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            AuraSettingsPage.BATTERY -> {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HubCard("Power & Background Reliability") {
                        HubToggle(
                            "Battery Saver Mode",
                            "Reduces optional background polling and effects while keeping voice & license checks working.",
                            prefs.batterySaverEnabled
                        ) {
                            AuraPreferencesStore.setBatterySaver(context, it); reload()
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val i = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(i)
                                }.onFailure {
                                    runCatching {
                                        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(details)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, tint = HubGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Android Battery Settings", color = HubGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(HubSurface)
            .border(1.dp, HubLine, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = HubGold)
        content()
    }
}

@Composable
private fun HubChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) HubGold.copy(alpha = 0.2f) else HubElevated)
            .border(1.dp, if (selected) HubGold else HubLine, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) HubGold else Color.White.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun HubToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(HubElevated)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(subtitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.62f))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0F18),
                checkedTrackColor = HubTeal,
                uncheckedThumbColor = Color(0xFF8896AE),
                uncheckedTrackColor = HubBg
            )
        )
    }
}
