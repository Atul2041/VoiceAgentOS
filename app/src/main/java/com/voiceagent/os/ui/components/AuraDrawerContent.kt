package com.voiceagent.os.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.BuildConfig
import com.voiceagent.os.R
import com.voiceagent.os.core.i18n.AuraStrings
import com.voiceagent.os.core.i18n.LocalAuraStrings

enum class AuraDrawerDestination(
    val section: String,
    val label: String,
    val icon: ImageVector,
    val keywords: String = ""
) {
    // HOME (top of drawer — Study Mode visible immediately without scrolling)
    HOME("HOME", "Home", Icons.Default.Home, "moonlight companion main"),
    STUDY_MODE("HOME", "Study Mode", Icons.AutoMirrored.Filled.MenuBook, "study focus dnd quiet sms whatsapp block apps pomodoro timer whiteboard tutor"),
    AURA_HOME("HOME", "AURA Home", Icons.Default.AutoAwesome, "activity q-brain routines macros dashboard"),
    PERSONA("HOME", "Persona", Icons.Default.Face, "avatar look theme saree urmila jarvis venom violet green 3d vrm"),

    // PRODUCTIVITY
    MARKETS("PRODUCTIVITY", "Markets", Icons.AutoMirrored.Filled.ShowChart, "stocks crypto nifty sensex gold forex"),
    MARKETING("PRODUCTIVITY", "Marketing", Icons.Default.Storefront, "ghost creator ads reels shorts captions seo"),
    DOCUMENTS("PRODUCTIVITY", "Documents", Icons.Default.Description, "rag knowledge docs files backup notes"),
    MY_PICTURES("PRODUCTIVITY", "My pictures", Icons.Default.PhotoLibrary, "gallery photos images visual ai camera"),
    CODING("PRODUCTIVITY", "Website / Coding", Icons.Default.Code, "aura code studio html python kotlin java cloud apk"),
    TERMINAL("PRODUCTIVITY", "Terminal", Icons.Default.Terminal, "termux shell cli commands"),
    GAMES("PRODUCTIVITY", "Games with AURA", Icons.Default.SportsEsports, "tic tac toe quiz guess fun play"),
    BROWSER("PRODUCTIVITY", "Browser", Icons.Default.Language, "web search internet url chrome"),
    ACCESSIBILITY("PRODUCTIVITY", "Accessibility", Icons.Default.Accessibility, "permissions screen control automation"),

    // SYSTEM
    SETTINGS("SYSTEM", "Settings", Icons.Default.Settings, "api keys claude deepseek gemini voice tts stt language"),
    RULES("SYSTEM", "AURA Rules", Icons.Default.VerifiedUser, "shortcuts custom commands self brain lessons safety"),
    PC_PHONE("SYSTEM", "PC ⇄ Phone", Icons.Default.SwapHoriz, "hub windows bridge smart home auto reply"),

    // OTHER
    PRIVACY("OTHER", "Privacy Policy", Icons.Default.Lock, "security data local keys"),
    ABOUT("OTHER", "About", Icons.Default.Info, "version tools credits info"),
    UPGRADE("OTHER", "Upgrade", Icons.Default.Star, "update check new version"),
    NOTIFICATIONS("OTHER", "Notifications", Icons.Default.Notifications, "alerts reader whatsapp call announcer");

    fun localizedLabel(s: AuraStrings): String = when (this) {
        HOME -> s.dHome
        STUDY_MODE -> s.dStudyMode
        AURA_HOME -> s.dAuraHome
        PERSONA -> s.dPersona
        MARKETS -> s.dMarkets
        MARKETING -> s.dMarketing
        DOCUMENTS -> s.dDocuments
        MY_PICTURES -> s.dMyPictures
        CODING -> s.dCoding
        TERMINAL -> s.dTerminal
        GAMES -> s.dGames
        BROWSER -> s.dBrowser
        ACCESSIBILITY -> s.dAccessibility
        SETTINGS -> s.dSettings
        RULES -> s.dRules
        PC_PHONE -> s.dPcPhone
        PRIVACY -> s.dPrivacy
        ABOUT -> s.dAbout
        UPGRADE -> s.dUpgrade
        NOTIFICATIONS -> s.dNotifications
    }
}

private fun localizedSection(sec: String, s: AuraStrings): String = when (sec) {
    "HOME" -> s.secHome
    "PRODUCTIVITY" -> s.secProductivity
    "SYSTEM" -> s.secSystem
    "OTHER" -> s.secOther
    else -> sec
}

/**
 * Midnight-navy glossy pill navigation drawer matching the user's reference menu design,
 * with live settings search, golden active highlight pill, 20 working AURA destinations,
 * localized strings (English default + 35+ languages), and sticky version footer.
 */
@Composable
fun AuraDrawerContent(
    assistantName: String,
    activeDestination: AuraDrawerDestination,
    onSelect: (AuraDrawerDestination) -> Unit
) {
    val s = LocalAuraStrings.current
    var query by remember { mutableStateOf("") }
    val displayTitle = assistantName.removeSuffix(" AI").ifBlank { "AURA" }
    val gold = Color(0xFFF3C66E)

    val filteredGroups = remember(query, s.langTag) {
        val q = query.trim().lowercase()
        val matched = if (q.isBlank()) {
            AuraDrawerDestination.entries.toList()
        } else {
            AuraDrawerDestination.entries.filter {
                it.label.lowercase().contains(q) ||
                    it.localizedLabel(s).lowercase().contains(q) ||
                    it.section.lowercase().contains(q) ||
                    it.keywords.lowercase().contains(q)
            }
        }
        val order = listOf("HOME", "PRODUCTIVITY", "SYSTEM", "OTHER")
        order.mapNotNull { sec ->
            val items = matched.filter { it.section == sec }
            if (items.isEmpty()) null else sec to items
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = Color(0xFF101936),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        modifier = Modifier.width(296.dp).fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header: Rounded App Icon + AURA Title + Subtitle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_voiceagent),
                    contentDescription = displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = displayTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "by AURA AI",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            // Recessed Search Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(Color(0xFF0A1128))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(23.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = s.searchSettings,
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        cursorBrush = SolidColor(gold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Scrollable Raised Glossy Pill Sections
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                filteredGroups.forEach { (section, items) ->
                    item(key = "hdr_$section") {
                        Text(
                            text = localizedSection(section, s),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = gold.copy(alpha = 0.78f),
                            modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(items, key = { it.name }) { dest ->
                        val active = dest == activeDestination
                        val pillShape = RoundedCornerShape(18.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .shadow(
                                    elevation = if (active) 10.dp else 4.dp,
                                    shape = pillShape,
                                    ambientColor = if (active) Color(0xFFF5A623) else Color.Black,
                                    spotColor = if (active) Color(0xFFFFD466) else Color.Black
                                )
                                .clip(pillShape)
                                .background(
                                    if (active) {
                                        Brush.verticalGradient(listOf(Color(0xFFFFE590), Color(0xFFF5B138)))
                                    } else {
                                        Brush.verticalGradient(listOf(Color(0xFF233262), Color(0xFF19244B)))
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) Color(0xFFFFF3C4).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.10f),
                                    shape = pillShape
                                )
                                .clickable { onSelect(dest) }
                                .padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.localizedLabel(s),
                                tint = if (active) Color(0xFF161108) else gold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = dest.localizedLabel(s),
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                                color = if (active) Color(0xFF161108) else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Sticky Footer
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Text(
                text = "v${BuildConfig.VERSION_NAME}  ·  AURA AI",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = gold.copy(alpha = 0.75f),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
    }
}
