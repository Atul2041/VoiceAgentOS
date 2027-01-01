package com.voiceagent.os.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.core.agent.AgentMemoryStore
import com.voiceagent.os.core.agent.AuraRagStore
import com.voiceagent.os.core.agent.CustomShortcutsStore
import com.voiceagent.os.core.agent.UserProfileStore
import com.voiceagent.os.core.tools.PluginStore
import com.voiceagent.os.core.tools.SmartHomeStore
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.VoiceSettings
import kotlinx.coroutines.launch

@Composable
fun MayaHubTab(
    modifier: Modifier = Modifier,
    voiceSettings: VoiceSettings,
    onSaveSettings: (VoiceSettings) -> Unit,
    onRunTool: (String, Map<String, Any?>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var autoReplyOn by remember(voiceSettings) { mutableStateOf(voiceSettings.autoReplyEnabled) }
    var autoReplyMsg by remember(voiceSettings) { mutableStateOf(voiceSettings.autoReplyMessage) }
    var callAnnounceOn by remember(voiceSettings) { mutableStateOf(voiceSettings.callAnnouncerEnabled) }

    var devices by remember { mutableStateOf(SmartHomeStore.listDevices(context)) }
    var devName by remember { mutableStateOf("") }
    var devOnUrl by remember { mutableStateOf("") }
    var devOffUrl by remember { mutableStateOf("") }

    var shortcuts by remember { mutableStateOf(CustomShortcutsStore.loadAll(context)) }
    var scTrigger by remember { mutableStateOf("") }
    var scAction by remember { mutableStateOf("") }

    var plugins by remember { mutableStateOf(PluginStore.listPlugins(context)) }
    var plugName by remember { mutableStateOf("") }
    var plugUrl by remember { mutableStateOf("") }

    var ragDocs by remember { mutableStateOf(AuraRagStore.listDocs(context)) }
    var ragTitle by remember { mutableStateOf("") }
    var ragBody by remember { mutableStateOf("") }

    var activeProfile by remember { mutableStateOf(UserProfileStore.getActiveProfile(context)) }
    var profiles by remember { mutableStateOf(UserProfileStore.getProfiles(context)) }
    var newProfile by remember { mutableStateOf("") }
    var facts by remember(activeProfile) { mutableStateOf(AgentMemoryStore.getFacts(context)) }
    var newFact by remember { mutableStateOf("") }

    var pcUrl by remember(voiceSettings) { mutableStateOf(voiceSettings.pcLinkUrl) }
    var pcToken by remember(voiceSettings) { mutableStateOf(voiceSettings.pcLinkToken) }
    var pcEdgeVoice by remember(voiceSettings) { mutableStateOf(voiceSettings.pcEdgeVoice) }
    var pcStatusText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        // 0. Free Windows PC Companion Link (PC Control + Free Edge-TTS Hindi Voice)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "PC ⇄ Phone Link (FREE Edge-TTS + Remote Control)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "GitHub के pc-companion/start_aura_pc.bat को Windows PC पर चलाएँ — बिल्कुल फ्री!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pcUrl,
                        onValueChange = { pcUrl = it },
                        label = { Text("PC Link URL (e.g. http://192.168.1.12:8787)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = pcToken,
                        onValueChange = { pcToken = it },
                        label = { Text("Pairing Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Free Edge-TTS हिंदी आवाज़:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val voices = listOf(
                            "hi-IN-SwaraNeural" to "Swara (हिंदी F)",
                            "hi-IN-MadhurNeural" to "Madhur (हिंदी M)",
                            "en-IN-NeerjaNeural" to "Neerja (EN-IN)"
                        )
                        items(voices) { (id, label) ->
                            FilterChip(
                                selected = pcEdgeVoice == id,
                                onClick = { pcEdgeVoice = id },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                    if (pcStatusText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pcStatusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val updated = voiceSettings.copy(
                                pcLinkUrl = pcUrl.trim(),
                                pcLinkToken = pcToken.trim(),
                                pcEdgeVoice = pcEdgeVoice
                            )
                            onSaveSettings(updated)
                            pcStatusText = "कनेक्ट किया जा रहा है..."
                            scope.launch {
                                val res = com.voiceagent.os.core.pc.PcLinkClient.checkStatus(updated)
                                pcStatusText = res.getOrElse { "कनेक्ट त्रुटि: ${it.localizedMessage}" }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("PC सेव करें और कनेक्शन जांचें")
                    }
                }
            }
        }

        // 1. WhatsApp Auto-Reply & Incoming Call Voice Announcer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "कॉल & WhatsApp ऑटोमेशन",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Incoming Call Voice Announcer", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "कॉल आने पर कॉलर का नाम बोलकर बताए",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = callAnnounceOn,
                            onCheckedChange = {
                                callAnnounceOn = it
                                onSaveSettings(voiceSettings.copy(callAnnouncerEnabled = it))
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WhatsApp Auto-Reply", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "बिज़ी होने पर WhatsApp / WA Business को स्वतः जवाब दे",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoReplyOn,
                            onCheckedChange = {
                                autoReplyOn = it
                                onSaveSettings(
                                    voiceSettings.copy(
                                        autoReplyEnabled = it,
                                        autoReplyMessage = autoReplyMsg
                                    )
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = autoReplyMsg,
                        onValueChange = { autoReplyMsg = it },
                        label = { Text("ऑटो-रिप्लाई संदेश") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            onSaveSettings(
                                voiceSettings.copy(
                                    autoReplyEnabled = autoReplyOn,
                                    autoReplyMessage = autoReplyMsg,
                                    callAnnouncerEnabled = callAnnounceOn
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ऑटो-रिप्लाई संदेश सेव करें")
                    }
                }
            }
        }

        // 2. Smart Home Dashboard (Lights, Fans, AC, Plugs)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "स्मार्ट होम डैशबोर्ड (${devices.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (devices.isEmpty()) {
                        Text(
                            "लाइट, पंखा या AC के HTTP Webhook URL जोड़ें और एक टैप या आवाज़ से कंट्रोल करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        devices.forEach { (name, _, _) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { onRunTool("control_smart_device", mapOf("device_name" to name, "turn_on" to true)) }) {
                                    Text("ON")
                                }
                                TextButton(onClick = { onRunTool("control_smart_device", mapOf("device_name" to name, "turn_on" to false)) }) {
                                    Text("OFF", color = MaterialTheme.colorScheme.error)
                                }
                                IconButton(onClick = {
                                    SmartHomeStore.removeDevice(context, name)
                                    devices = SmartHomeStore.listDevices(context)
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = devName,
                        onValueChange = { devName = it },
                        label = { Text("डिवाइस नाम (जैसे Bedroom Light)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = devOnUrl,
                        onValueChange = { devOnUrl = it },
                        label = { Text("ON Webhook URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = devOffUrl,
                        onValueChange = { devOffUrl = it },
                        label = { Text("OFF Webhook URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (devName.isNotBlank() && devOnUrl.isNotBlank()) {
                                SmartHomeStore.saveDevice(context, devName, devOnUrl, devOffUrl.ifBlank { devOnUrl })
                                devices = SmartHomeStore.listDevices(context)
                                devName = ""; devOnUrl = ""; devOffUrl = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("स्मार्ट डिवाइस जोड़ें")
                    }
                }
            }
        }

        // 3. Custom Voice Shortcuts
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "कस्टम वॉइस शॉर्टकट्स (${shortcuts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    shortcuts.forEach { sc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "“${sc.trigger}” → ${sc.actionCommand}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                CustomShortcutsStore.removeShortcut(context, sc.trigger)
                                shortcuts = CustomShortcutsStore.loadAll(context)
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = scTrigger,
                        onValueChange = { scTrigger = it },
                        label = { Text("ट्रिगर शब्द (जैसे गुड मॉर्निंग)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = scAction,
                        onValueChange = { scAction = it },
                        label = { Text("असली कमांड (जैसे बैटरी बताओ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (scTrigger.isNotBlank() && scAction.isNotBlank()) {
                                CustomShortcutsStore.addShortcut(context, scTrigger, scAction)
                                shortcuts = CustomShortcutsStore.loadAll(context)
                                scTrigger = ""; scAction = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("शॉर्टकट जोड़ें")
                    }
                }
            }
        }

        // 4. Plugins / Extensions
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "प्लगइन्स / एक्सटेंशन (${plugins.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    plugins.forEach { (name, _, url) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(url.take(48), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onRunTool("run_plugin", mapOf("plugin_name" to name)) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Run", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                PluginStore.removePlugin(context, name)
                                plugins = PluginStore.listPlugins(context)
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = plugName,
                        onValueChange = { plugName = it },
                        label = { Text("प्लगइन नाम") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = plugUrl,
                        onValueChange = { plugUrl = it },
                        label = { Text("Webhook Endpoint URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (plugName.isNotBlank() && plugUrl.isNotBlank()) {
                                PluginStore.savePlugin(context, plugName, "Custom plugin", plugUrl)
                                plugins = PluginStore.listPlugins(context)
                                plugName = ""; plugUrl = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("प्लगइन जोड़ें")
                    }
                }
            }
        }

        // 5. RAG Knowledge Base
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "RAG ज्ञान आधार (${ragDocs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ragDocs.forEach { doc ->
                        Text(
                            text = "• ${doc.title}: ${doc.content.take(70)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ragTitle,
                        onValueChange = { ragTitle = it },
                        label = { Text("डॉक्यूमेंट टाइटल") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ragBody,
                        onValueChange = { ragBody = it },
                        label = { Text("जानकारी / नोट्स") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (ragTitle.isNotBlank() && ragBody.isNotBlank()) {
                                AuraRagStore.saveDoc(context, ragTitle, ragBody)
                                ragDocs = AuraRagStore.listDocs(context)
                                ragTitle = ""; ragBody = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("RAG में सेव करें")
                    }
                }
            }
        }

        // 6. Multi-User Profiles + Long-Term Memory + JSON Export
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "प्रोफ़ाइल & मेमोरी ($activeProfile • ${facts.size} facts)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(profiles) { p ->
                            FilterChip(
                                selected = p == activeProfile,
                                onClick = {
                                    UserProfileStore.setActiveProfile(context, p)
                                    activeProfile = p
                                },
                                label = { Text(p, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newProfile,
                            onValueChange = { newProfile = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("नई प्रोफ़ाइल...") },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(onClick = {
                            if (newProfile.isNotBlank()) {
                                UserProfileStore.setActiveProfile(context, newProfile)
                                activeProfile = UserProfileStore.getActiveProfile(context)
                                profiles = UserProfileStore.getProfiles(context)
                                newProfile = ""
                            }
                        }) {
                            Text("बदलें")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newFact,
                            onValueChange = { newFact = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("कोई बात याद दिलाएँ...") },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(onClick = {
                            if (newFact.isNotBlank()) {
                                AgentMemoryStore.addFact(context, newFact)
                                facts = AgentMemoryStore.getFacts(context)
                                newFact = ""
                            }
                        }) {
                            Text("जोड़ें")
                        }
                    }
                    facts.forEachIndexed { idx, fact ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(fact, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                AgentMemoryStore.removeFact(context, idx)
                                facts = AgentMemoryStore.getFacts(context)
                            }) {
                                Text("हटाएँ", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                ToolRegistry.getTool("export_cloud_backup")?.execute(context, emptyMap())
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("बैकअप एक्सपोर्ट करें (JSON)")
                    }
                }
            }
        }
    }
}
