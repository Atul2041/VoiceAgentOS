package com.voiceagent.os.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.voiceagent.os.BuildConfig
import com.voiceagent.os.core.agent.AuraRagStore
import com.voiceagent.os.core.agent.AuraSelfBrain
import com.voiceagent.os.core.agent.CustomShortcutsStore
import com.voiceagent.os.core.notifications.AuraNotificationListener
import com.voiceagent.os.core.permissions.PermissionManager
import com.voiceagent.os.core.permissions.SpecialPermission
import com.voiceagent.os.core.tools.ToolRegistry
import com.voiceagent.os.core.voice.VoiceSettings
import kotlin.random.Random

private val PanelBg = Color(0xFF0A1128)
private val CardBg = Color(0xFF152042)
private val GoldAccent = Color(0xFFF3C66E)

@Composable
private fun FeatureTopBar(title: String, subtitle: String = "", onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1633))
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFF1E2B54))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 11.sp, color = GoldAccent.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
fun AuraMarketsScreen(
    onAskAura: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit
) {
    var ticker by remember { mutableStateOf("") }
    val presets = listOf(
        "NIFTY 50" to "https://www.google.com/finance/quote/NIFTY_50:INDEXNSE",
        "SENSEX" to "https://www.google.com/finance/quote/SENSEX:INDEXBOM",
        "Gold (INR)" to "https://www.google.com/search?q=gold+price+today+india",
        "Bitcoin" to "https://www.google.com/finance/quote/BTC-USD",
        "USD / INR" to "https://www.google.com/finance/quote/USD-INR",
        "OMR / INR" to "https://www.google.com/finance/quote/OMR-INR"
    )
    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("Markets", "लाइव वेब रिसर्च और फाइनेंस ट्रैकर", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("किसी भी शेयर, क्रिप्टो या करेंसी का लाइव भाव पूछें", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = ticker,
                            onValueChange = { ticker = it },
                            placeholder = { Text("जैसे: TCS share price, Silver rate") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val q = ticker.trim().ifBlank { "NIFTY 50 and Gold price today" }
                                    onAskAura("deep_research से ताज़ा मार्केट अपडेट बताओ: $q")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF1A1409)),
                                modifier = Modifier.weight(1f)
                            ) { Text("Ask AURA Live") }
                            OutlinedButton(
                                onClick = {
                                    val q = Uri.encode(ticker.trim().ifBlank { "stock market india today" })
                                    onOpenUrl("https://www.google.com/search?q=$q")
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Open Browser") }
                        }
                    }
                }
            }
            items(presets) { (name, url) ->
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("ताज़ा डेटा देखने के लिए टैप करें", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { onAskAura("$name का आज का लाइव रेट और संक्षिप्त विश्लेषण बताओ।") }) {
                                Text("Ask AI", color = GoldAccent)
                            }
                            OutlinedButton(onClick = { onOpenUrl(url) }) {
                                Text("Live", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AuraMarketingScreen(
    onRunPrompt: (String) -> Unit,
    onBack: () -> Unit
) {
    var topic by remember { mutableStateOf("") }
    val templates = listOf(
        "Shorts / Reels Script" to "Ghost Creator से 30 सेकंड की वायरल Hindi Shorts/Reels स्क्रिप्ट, हुक और CTA बनाओ: ",
        "Instagram Caption + Hashtags" to "इसके लिए आकर्षक Instagram कैप्शन और 15 ट्रेंडिंग हैशटैग लिखो: ",
        "Product Ad Copy" to "इसके लिए हाई-कन्वर्टिंग WhatsApp और Facebook विज्ञापन कॉपी बनाओ: ",
        "YouTube SEO & Title" to "इसके लिए 5 क्लिकेबल YouTube टाइटल, डिस्क्रिप्शन और SEO टैग्स लिखो: ",
        "Thumbnail Image Prompt" to "इसके लिए एक शानदार AI थंबनेल प्रॉम्प्ट तैयार करो: ",
        "Business Pitch Email" to "इसके लिए छोटा और प्रोफेशनल सेल्स ईमेल लिखो: "
    )
    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("Marketing", "Ghost Creator और कंटेंट स्टूडियो", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("प्रोडक्ट या वीडियो का विषय (Topic)") },
                    placeholder = { Text("जैसे: AI Mobile App Launch") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(templates) { (label, prefix) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        val t = topic.trim().ifBlank { "AURA AI Assistant App" }
                        onRunPrompt("$prefix$t")
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("टैप करते ही AURA तैयार करेगी", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                        }
                        Text("Generate →", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AuraDocumentsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var docs by remember { mutableStateOf(AuraRagStore.listDocs(context)) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("Documents", "RAG नॉलेज बेस (${docs.size} डॉक्स)", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("नया डॉक्यूमेंट / नोट सेव करें", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("शीर्षक") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("सामग्री (AURA इसे याद रखेगी)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (title.isNotBlank() && content.isNotBlank()) {
                                    AuraRagStore.saveDoc(context, title, content)
                                    docs = AuraRagStore.listDocs(context)
                                    title = ""; content = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF1A1409)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("डॉक्यूमेंट सेव करें") }
                    }
                }
            }
            if (docs.isEmpty()) {
                item {
                    Text(
                        "अभी कोई डॉक्यूमेंट सेव नहीं है। ऊपर नोट जोड़ें ताकि AURA आपके सवालों में उसका उपयोग कर सके।",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            items(docs, key = { it.title }) { doc ->
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(doc.content.take(240), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, doc.title)
                                putExtra(Intent.EXTRA_TEXT, "${doc.title}\n\n${doc.content}")
                            }
                            context.startActivity(Intent.createChooser(share, "Share Doc").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Icon(Icons.Default.Share, contentDescription = "Share", tint = GoldAccent) }
                        IconButton(onClick = {
                            AuraRagStore.deleteDoc(context, doc.title)
                            docs = AuraRagStore.listDocs(context)
                        }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171)) }
                    }
                }
            }
        }
    }
}

@Composable
fun AuraPicturesScreen(
    onLaunchCameraVision: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> pickedUri = uri }

    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("My pictures", "गैलरी और Visual AI कैमरा", onBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("फ़ोटो चुनें या Visual AI चलाएँ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Button(
                        onClick = onLaunchCameraVision,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF1A1409)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("कैमरा खोलें (Visual AI)")
                    }
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("फ़ोन गैलरी से फ़ोटो चुनें")
                    }
                    pickedUri?.let { uri ->
                        Text("चुनी गई फ़ोटो: ${uri.lastPathSegment ?: uri.toString()}", color = Color(0xFF34D399), fontSize = 12.sp)
                        OutlinedButton(onClick = {
                            runCatching {
                                val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "image/*")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(view)
                            }
                        }) { Text("फ़ुल स्क्रीन देखें") }
                    }
                }
            }
        }
    }
}

@Composable
fun AuraGamesScreen(
    onBuildCustomGame: () -> Unit,
    onBack: () -> Unit
) {
    var selectedGame by remember { mutableIntStateOf(0) } // 0=TicTacToe, 1=Guess
    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("Games with AURA", "ऑफलाइन मिनी-गेम्स और AI गेम बिल्डर", onBack)
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = selectedGame == 0, onClick = { selectedGame = 0 }, label = { Text("Tic-Tac-Toe") }, modifier = Modifier.weight(1f))
            FilterChip(selected = selectedGame == 1, onClick = { selectedGame = 1 }, label = { Text("Number Guess") }, modifier = Modifier.weight(1f))
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
            if (selectedGame == 0) TicTacToeGame() else NumberGuessGame()
        }
        Button(
            onClick = onBuildCustomGame,
            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF1A1409)),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text("AURA Code से अपना नया गेम बनवाएँ") }
    }
}

@Composable
private fun TicTacToeGame() {
    var board by remember { mutableStateOf(List(9) { "" }) }
    var status by remember { mutableStateOf("आपकी बारी (X)") }
    var gameOver by remember { mutableStateOf(false) }

    fun checkWinner(b: List<String>): String? {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for ((a, c, d) in lines) {
            if (b[a].isNotBlank() && b[a] == b[c] && b[c] == b[d]) return b[a]
        }
        return if (b.none { it.isBlank() }) "DRAW" else null
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(status, color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(modifier = Modifier.height(14.dp))
        for (r in 0..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                for (c in 0..2) {
                    val idx = r * 3 + c
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(CardBg)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                            .clickable(enabled = !gameOver && board[idx].isBlank()) {
                                val afterUser = board.toMutableList().apply { this[idx] = "X" }
                                val w1 = checkWinner(afterUser)
                                if (w1 != null) {
                                    board = afterUser
                                    gameOver = true
                                    status = if (w1 == "X") "आप जीत गए! 🎉" else "ड्रॉ रहा!"
                                } else {
                                    val empty = afterUser.indices.filter { afterUser[it].isBlank() }
                                    val aiPick = empty.random()
                                    afterUser[aiPick] = "O"
                                    board = afterUser
                                    val w2 = checkWinner(afterUser)
                                    if (w2 != null) {
                                        gameOver = true
                                        status = if (w2 == "O") "AURA जीत गई! (O)" else "ड्रॉ रहा!"
                                    } else {
                                        status = "आपकी बारी (X)"
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = board[idx],
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (board[idx] == "X") GoldAccent else Color(0xFF38BDF8)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(onClick = { board = List(9) { "" }; status = "आपकी बारी (X)"; gameOver = false }) {
            Text("नया गेम शुरू करें")
        }
    }
}

@Composable
private fun NumberGuessGame() {
    var secret by remember { mutableIntStateOf(Random.nextInt(1, 51)) }
    var guess by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("1 से 50 के बीच एक संख्या सोचो!") }
    var tries by remember { mutableIntStateOf(0) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(hint, color = GoldAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("कोशिशें: $tries", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(value = guess, onValueChange = { guess = it.filter(Char::isDigit).take(2) }, label = { Text("आपका नंबर") }, singleLine = true)
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val n = guess.toIntOrNull() ?: return@Button
                tries++
                hint = when {
                    n == secret -> "बधाई हो! सही नंबर $secret था ($tries कोशिशें) 🎉"
                    n < secret -> "$n छोटा है — बड़ा नंबर ट्राई करें ↑"
                    else -> "$n बड़ा है — छोटा नंबर ट्राई करें ↓"
                }
                guess = ""
            }, colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF1A1409))) { Text("Check") }
            OutlinedButton(onClick = {
                secret = Random.nextInt(1, 51)
                tries = 0
                guess = ""
                hint = "नया नंबर सेट हो गया (1–50)!"
            }) { Text("Reset") }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AuraBrowserScreen(
    initialUrl: String = "https://www.google.com",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf(initialUrl) }
    var activeUrl by remember { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("Browser", "इन-ऐप वेब ब्राउज़र", onBack)
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0E1633)).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { webViewRef?.goBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                placeholder = { Text("URL या खोज लिखें") },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                val raw = urlInput.trim()
                activeUrl = when {
                    raw.startsWith("http://") || raw.startsWith("https://") -> raw
                    raw.contains(".") && !raw.contains(" ") -> "https://$raw"
                    else -> "https://www.google.com/search?q=${Uri.encode(raw)}"
                }
            }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Go", tint = GoldAccent) }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }) { Icon(Icons.Default.OpenInBrowser, contentDescription = "External", tint = GoldAccent, modifier = Modifier.size(18.dp)) }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (!url.isNullOrBlank()) urlInput = url
                        }
                    }
                    loadUrl(activeUrl)
                    webViewRef = this
                }
            },
            update = { wv ->
                if (wv.url != activeUrl) wv.loadUrl(activeUrl)
            }
        )
    }
}

@Composable
fun AuraRulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { AuraSelfBrain.ensureLoaded(context) }
    val lessons by AuraSelfBrain.lessons.collectAsState()
    var shortcuts by remember { mutableStateOf(CustomShortcutsStore.loadAll(context)) }
    var trigger by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("") }
    var ruleTopic by remember { mutableStateOf("") }
    var ruleText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("AURA Rules", "सुरक्षा नियम, कस्टम शॉर्टकट और Self-Brain", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("सुरक्षा कन्फर्मेशन नियम (Active)", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "• SMS भेजना, ऐप अनइंस्टॉल, Termux कमांड, GitHub Cloud APK पुश और PC कमांड — ये हमेशा आपकी अनुमति लेकर ही चलते हैं।\n• सभी API Keys और GitHub Token केवल आपके फोन में सुरक्षित रहते हैं।",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("कस्टम वॉइस शॉर्टकट (${shortcuts.size})", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("जब मैं बोलूँ (Trigger)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = action, onValueChange = { action = it }, label = { Text("तब AURA करे (Command)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = {
                            if (trigger.isNotBlank() && action.isNotBlank()) {
                                CustomShortcutsStore.addShortcut(context, trigger, action)
                                shortcuts = CustomShortcutsStore.loadAll(context)
                                trigger = ""; action = ""
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF1A1409)), modifier = Modifier.fillMaxWidth()) {
                            Text("शॉर्टकट जोड़ें")
                        }
                        shortcuts.forEach { sc ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("“${sc.trigger}”", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("→ ${sc.actionCommand}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                }
                                IconButton(onClick = {
                                    CustomShortcutsStore.removeShortcut(context, sc.trigger)
                                    shortcuts = CustomShortcutsStore.loadAll(context)
                                }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171)) }
                            }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("स्थायी AURA नियम / Self-Brain Lessons (${lessons.size})", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = ruleTopic, onValueChange = { ruleTopic = it }, label = { Text("विषय (Topic)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = ruleText, onValueChange = { ruleText = it }, label = { Text("नियम / सीख") }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = {
                            if (ruleText.isNotBlank()) {
                                AuraSelfBrain.addLesson(context, ruleTopic.ifBlank { "Rule" }, ruleText, "all")
                                ruleTopic = ""; ruleText = ""
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("नियम सेव करें") }
                        lessons.take(10).forEach { l ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${l.language}] ${l.topic}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(l.lesson, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                                }
                                IconButton(onClick = { AuraSelfBrain.removeLesson(context, l.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AuraNotificationsScreen(
    voiceSettings: VoiceSettings,
    onSaveSettings: (VoiceSettings) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var recent by remember { mutableStateOf(AuraNotificationListener.getRecent(25)) }
    val connected = AuraNotificationListener.isConnected

    Column(modifier = Modifier.fillMaxSize().background(PanelBg).navigationBarsPadding()) {
        FeatureTopBar("Notifications", if (connected) "लाइव रीडर चालू है" else "अनुमति चालू करें", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Call Voice Announcer", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(checked = voiceSettings.callAnnouncerEnabled, onCheckedChange = {
                                onSaveSettings(voiceSettings.copy(callAnnouncerEnabled = it))
                            })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("WhatsApp Auto-Reply", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(checked = voiceSettings.autoReplyEnabled, onCheckedChange = {
                                onSaveSettings(voiceSettings.copy(autoReplyEnabled = it))
                            })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { recent = AuraNotificationListener.getRecent(25) }, modifier = Modifier.weight(1f)) {
                                Text("Refresh")
                            }
                            if (!connected) {
                                Button(onClick = {
                                    PermissionManager.openSpecialPermissionSettings(context, SpecialPermission.NOTIFICATION_LISTENER)
                                }, modifier = Modifier.weight(1f)) { Text("Allow Access") }
                            }
                        }
                    }
                }
            }
            if (recent.isEmpty()) {
                item {
                    Text(
                        "अभी कोई नई नोटिफिकेशन कैप्चर नहीं हुई है।",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            items(recent) { n ->
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(n.app, color = GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(n.time, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                        }
                        Text(n.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(n.text, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AuraPrivacyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy Policy — AURA AI") },
        text = {
            Text(
                "• आपके सभी API Keys (Claude, DeepSeek, Gemini आदि) और GitHub Token केवल आपके फोन के लोकल स्टोरेज में रहते हैं।\n" +
                    "• कोई भी थर्ड-पार्टी विज्ञापन या ट्रैकर नहीं है।\n" +
                    "• आपकी आवाज़/टेक्स्ट सिर्फ़ आपके चुने हुए AI प्रोवाइडर को भेजा जाता है।\n" +
                    "• SMS, कॉल, Accessibility, Termux और Cloud APK पुश आपकी स्पष्ट अनुमति के बाद ही चलते हैं।"
            )
        },
        confirmButton = { Button(onClick = onDismiss) { Text("ठीक है") } }
    )
}

@Composable
fun AuraAboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About AURA AI") },
        text = {
            Text(
                "AURA AI v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n\n" +
                    "• ${ToolRegistry.count()} ऑन-डिवाइस व AI टूल्स\n" +
                    "• Quantum-Inspired Fault-Tolerant Brain Core\n" +
                    "• Multi-language AURA Code + Termux Kit + Self-Brain\n" +
                    "• GitHub Actions Cloud APK Builder + 1-Tap Install\n" +
                    "• In-App GitHub Auto-Update Checker\n" +
                    "• 6 Original Animated Companion Personas"
            )
        },
        confirmButton = { Button(onClick = onDismiss) { Text("बंद करें") } }
    )
}
