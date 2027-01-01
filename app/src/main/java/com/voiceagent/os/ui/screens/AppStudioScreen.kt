package com.voiceagent.os.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.voiceagent.os.core.agent.AuraCodeAgent
import com.voiceagent.os.core.agent.AuraSelfBrain
import com.voiceagent.os.core.cloud.GitHubApkBuilder
import com.voiceagent.os.core.studio.AppStudioManager
import com.voiceagent.os.core.studio.GeneratedApp
import com.voiceagent.os.core.termux.TermuxBridge
import com.voiceagent.os.core.voice.VoiceSettingsStore
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AppStudioTab(
    modifier: Modifier = Modifier,
    apps: List<GeneratedApp>,
    activeApp: GeneratedApp?,
    onSelectApp: (GeneratedApp) -> Unit,
    onCloseActiveApp: () -> Unit,
    onDeleteApp: (GeneratedApp) -> Unit,
    requestedSubTab: Int = -1,
    onSubTabConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val events by AuraCodeAgent.events.collectAsState()
    val isRunning by AuraCodeAgent.isRunning.collectAsState()
    val lastRuntimeError by AuraCodeAgent.lastError.collectAsState()

    LaunchedEffect(Unit) {
        AuraSelfBrain.ensureLoaded(context)
    }

    var studioSubTab by remember { mutableIntStateOf(0) } // 0=Code, 1=Termux, 2=Brain, 3=Cloud APK
    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab in 0..3) {
            studioSubTab = requestedSubTab
            onSubTabConsumed()
        }
    }
    var cloudTargetSlug by remember { mutableStateOf("") }
    var editingSlug by remember { mutableStateOf("") }
    var editingTitle by remember { mutableStateOf("") }
    var selectedStack by remember { mutableStateOf("web") }
    var promptInput by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf("") }

    if (activeApp != null) {
        var reloadTick by remember(activeApp.id) { mutableIntStateOf(0) }
        val isWeb = activeApp.projectType == "web"
        var showCode by remember(activeApp.id) { mutableStateOf(!isWeb) }
        val projectFiles = remember(activeApp.id, activeApp.updatedAt, reloadTick) {
            AppStudioManager.listProjectFiles(context, activeApp.id)
        }
        var selectedFile by remember(activeApp.id) {
            mutableStateOf(
                if (projectFiles.contains("index.html")) "index.html"
                else projectFiles.firstOrNull() ?: "index.html"
            )
        }
        val bundledHtml = remember(activeApp.id, activeApp.updatedAt, reloadTick, isWeb) {
            if (isWeb) AppStudioManager.buildBundledHtml(context, activeApp.id)
                .ifBlank { "<html><body style='background:#0b1120;color:#fff;padding:20px'>Error loading app.</body></html>" }
            else ""
        }
        val selectedCodeText = remember(activeApp.id, selectedFile, activeApp.updatedAt, reloadTick) {
            AppStudioManager.readProjectFile(context, activeApp.id, selectedFile) ?: bundledHtml
        }
        var actionStatus by remember(activeApp.id) { mutableStateOf("") }

        Column(modifier = modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCloseActiveApp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeApp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(activeApp.projectType.uppercase(), fontSize = 9.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = {
                        editingSlug = activeApp.id
                        editingTitle = activeApp.title
                        selectedStack = activeApp.projectType
                        studioSubTab = 0
                        onCloseActiveApp()
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit with AURA Code", tint = MaterialTheme.colorScheme.tertiary)
                    }
                    if (isWeb) {
                        IconButton(onClick = { showCode = !showCode }) {
                            Icon(
                                Icons.Default.Code,
                                contentDescription = "Toggle Code",
                                tint = if (showCode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(onClick = {
                        if (selectedCodeText.isNotBlank()) {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "${activeApp.title} — $selectedFile")
                                putExtra(Intent.EXTRA_TEXT, selectedCodeText)
                            }
                            context.startActivity(Intent.createChooser(share, "Share Code").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share Code")
                    }
                    IconButton(onClick = {
                        AuraCodeAgent.clearRuntimeError()
                        reloadTick++
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reload")
                    }
                }
            }

            if (showCode) {
                Surface(color = Color(0xFF060B16), modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (projectFiles.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(projectFiles) { path ->
                                    FilterChip(
                                        selected = selectedFile == path,
                                        onClick = { selectedFile = path },
                                        label = { Text(path, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = selectedCodeText,
                                color = Color(0xFFE2E8F0),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                        if (actionStatus.isNotBlank()) {
                            Text(
                                text = actionStatus,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        // Termux Export & Run + Cloud APK Bar
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF0C1526)).padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val res = TermuxBridge.exportProjectToDownloads(context, activeApp.id, activeApp.projectType)
                                    actionStatus = res.getOrElse { "Export error: ${it.localizedMessage}" }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Text("Export", fontSize = 11.sp, maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    TermuxBridge.exportProjectToDownloads(context, activeApp.id, activeApp.projectType)
                                    val cmd = TermuxBridge.recommendedRunCommand(activeApp.projectType, activeApp.id)
                                    val res = TermuxBridge.runCommand(context, cmd)
                                    actionStatus = res.getOrElse { it.localizedMessage ?: "Termux खोलें" }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Termux", fontSize = 11.sp, maxLines = 1)
                            }
                            if (!isWeb) {
                                Button(
                                    onClick = {
                                        cloudTargetSlug = activeApp.id
                                        studioSubTab = 3
                                        onCloseActiveApp()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Cloud APK", fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(android.graphics.Color.parseColor("#0B1120"))
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                webViewClient = WebViewClient()
                                webChromeClient = object : WebChromeClient() {
                                    override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                        if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                            AuraCodeAgent.reportRuntimeError("${msg.message()} (line ${msg.lineNumber()})")
                                        }
                                        return super.onConsoleMessage(msg)
                                    }
                                }
                            }
                        },
                        update = { webView ->
                            val loadKey = "${activeApp.id}:${activeApp.updatedAt}:$reloadTick"
                            if (webView.tag != loadKey) {
                                webView.tag = loadKey
                                webView.loadDataWithBaseURL(null, bundledHtml, "text/html", "UTF-8", null)
                            }
                        }
                    )

                    if (lastRuntimeError.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF450A0A)).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lastRuntimeError.take(90),
                                color = Color(0xFFFECACA),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val errToFix = lastRuntimeError
                                    editingSlug = activeApp.id
                                    editingTitle = activeApp.title
                                    selectedStack = activeApp.projectType
                                    onCloseActiveApp()
                                    scope.launch {
                                        AuraCodeAgent.runTask(
                                            context = context,
                                            prompt = "Fix this runtime JS error while keeping all features intact: $errToFix",
                                            appSlug = activeApp.id,
                                            appTitle = activeApp.title,
                                            settings = VoiceSettingsStore.load(context),
                                            projectType = activeApp.projectType
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Auto-Fix", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Studio Sub-Tabs: Code | Cloud APK | Termux | Brain
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                FilterChip(
                    selected = studioSubTab == 0,
                    onClick = { studioSubTab = 0 },
                    label = { Text("AURA Code", fontSize = 11.sp) }
                )
            }
            item {
                FilterChip(
                    selected = studioSubTab == 3,
                    onClick = { studioSubTab = 3 },
                    label = { Text("Cloud APK", fontSize = 11.sp) }
                )
            }
            item {
                FilterChip(
                    selected = studioSubTab == 1,
                    onClick = { studioSubTab = 1 },
                    label = { Text("Termux Kit", fontSize = 11.sp) }
                )
            }
            item {
                FilterChip(
                    selected = studioSubTab == 2,
                    onClick = { studioSubTab = 2 },
                    label = { Text("Self-Brain", fontSize = 11.sp) }
                )
            }
        }

        when (studioSubTab) {
            1 -> TermuxKitPanel(modifier = Modifier.weight(1f))
            2 -> SelfBrainPanel(modifier = Modifier.weight(1f))
            3 -> CloudApkPanel(
                modifier = Modifier.weight(1f),
                apps = apps,
                initialSlug = cloudTargetSlug
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                // Multi-Language AURA Code Terminal Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A111F)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ">_ AURA Code (Web • Python • Kotlin • Java)",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Claude Prompt Cache / DeepSeek / Free • Self-Learning Brain",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (editingSlug.isNotBlank()) {
                                    TextButton(onClick = { editingSlug = ""; editingTitle = "" }) {
                                        Text("New", fontSize = 11.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Stack / Language Picker
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val stacks = listOf(
                                    "web" to "Web App",
                                    "python" to "Python",
                                    "kotlin_android" to "Android Kotlin",
                                    "kotlin" to "Kotlin",
                                    "java" to "Java"
                                )
                                items(stacks) { (id, label) ->
                                    FilterChip(
                                        selected = selectedStack == id,
                                        onClick = { selectedStack = id },
                                        label = { Text(label, fontSize = 11.sp) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            if (editingSlug.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Editing: $editingSlug ($editingTitle) [${selectedStack.uppercase()}]",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                placeholder = {
                                    Text(
                                        when (selectedStack) {
                                            "python" -> "Python स्क्रिप्ट / FastAPI / बॉट बताएं..."
                                            "kotlin_android" -> "Android Kotlin Compose ऐप बताएं..."
                                            "kotlin" -> "Kotlin प्रोग्राम बताएं..."
                                            "java" -> "Java प्रोग्राम / ऐप बताएं..."
                                            else -> "नया ऐप लिखें या पुराने में बदलाव बताएं..."
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val presets = when (selectedStack) {
                                    "python" -> listOf(
                                        "CLI To-Do" to "py_todo",
                                        "REST API Server" to "py_api",
                                        "File Organizer" to "py_organizer"
                                    )
                                    "kotlin_android" -> listOf(
                                        "Compose Calculator" to "kt_calc_app",
                                        "Notes Android App" to "kt_notes_app"
                                    )
                                    "kotlin" -> listOf("Student Manager" to "kt_students", "CLI Quiz" to "kt_quiz")
                                    "java" -> listOf("Bank CLI" to "java_bank", "Calculator" to "java_calc")
                                    else -> listOf("Calculator" to "calc_pro", "Expense Tracker" to "expense_tracker", "Snake Game" to "snake_game")
                                }
                                items(presets) { (label, slug) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            editingSlug = slug
                                            editingTitle = label
                                            promptInput = "Build a clean, complete $label using $selectedStack with clear UX and zero bugs."
                                        },
                                        label = { Text(label, fontSize = 11.sp) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !isRunning && promptInput.isNotBlank(),
                                    onClick = {
                                        val task = promptInput.trim()
                                        val slug = editingSlug.ifBlank {
                                            AppStudioManager.sanitizeSlug(task.split(" ").take(3).joinToString("_"))
                                        }
                                        val title = editingTitle.ifBlank { task.take(28) }
                                        val stack = selectedStack
                                        promptInput = ""
                                        scope.launch {
                                            AuraCodeAgent.runTask(
                                                context = context,
                                                prompt = task,
                                                appSlug = slug,
                                                appTitle = title,
                                                settings = VoiceSettingsStore.load(context),
                                                projectType = stack
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isRunning) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Coding...")
                                    } else {
                                        Text(if (editingSlug.isBlank()) "Build ${selectedStack.uppercase()}" else "Apply Edit")
                                    }
                                }
                                if (events.isNotEmpty()) {
                                    OutlinedButton(onClick = { AuraCodeAgent.clearLogs() }) { Text("Clear") }
                                }
                            }

                            if (statusBanner.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(statusBanner, fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary)
                            }

                            if (events.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF040812), RoundedCornerShape(10.dp))
                                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    events.takeLast(14).forEach { ev ->
                                        val tagColor = when (ev.tag) {
                                            "DONE" -> Color(0xFF34D399)
                                            "ERROR" -> Color(0xFFF87171)
                                            "WRITE", "EDIT" -> Color(0xFF38BDF8)
                                            "CHECK" -> Color(0xFFFBBF24)
                                            "CACHE" -> Color(0xFF2DD4BF)
                                            "BRAIN" -> Color(0xFFE879F9)
                                            "TERMUX" -> Color(0xFFFB923C)
                                            "ENGINE" -> Color(0xFFA78BFA)
                                            else -> Color(0xFF94A3B8)
                                        }
                                        Text(
                                            text = "[${ev.tag}] ${ev.message}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp,
                                            color = tagColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "प्रोजेक्ट वर्कस्पेस (${apps.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (apps.isEmpty()) {
                    item {
                        Text(
                            text = "अभी कोई प्रोजेक्ट नहीं है। Web, Python, Kotlin या Java चुनकर अपना पहला प्रोजेक्ट बनाएँ!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(apps, key = { it.id }) { app ->
                        val fileCount = remember(app.id, app.updatedAt) {
                            AppStudioManager.listProjectFiles(context, app.id).size
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectApp(app) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (app.projectType == "web") Icons.Default.PlayArrow else Icons.Default.Code,
                                    contentDescription = "Open",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${app.projectType.uppercase()} • ${app.id} • $fileCount file(s)",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    editingSlug = app.id
                                    editingTitle = app.title
                                    selectedStack = app.projectType
                                    statusBanner = "'${app.title}' एडिट के लिए लोड हो गया।"
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteApp(app) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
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
private fun TermuxKitPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val installed = remember { TermuxBridge.isInstalled(context) }
    val hasPerm = remember { TermuxBridge.hasRunPermission(context) }
    var termuxCmd by remember { mutableStateOf("python3 --version && java -version") }
    var statusMsg by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Termux मोबाइल कोडिंग किट", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Termux: ${if (installed) "इंस्टॉल ✓" else "नहीं मिला (F-Droid से इंस्टॉल करें)"} • Permission: ${if (hasPerm) "OK ✓" else "Setup ज़रूरी"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (installed) MaterialTheme.colorScheme.tertiary else Color(0xFFFBBF24)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                TermuxBridge.copyToClipboard(context, "AURA Termux Setup", TermuxBridge.TERMUX_SETUP_SCRIPT)
                                statusMsg = "Setup स्क्रिप्ट कॉपी हो गई! Termux में पेस्ट करके Enter दबाएँ (Python, Java 17, Kotlin, Gradle, Node.js इंस्टॉल होंगे)।"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Copy Setup Script", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = {
                                val ok = TermuxBridge.openTermux(context)
                                statusMsg = if (ok) "Termux खोला जा रहा है..." else "Termux इंस्टॉल नहीं है।"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Open Termux", fontSize = 11.sp) }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0A111F)), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Run Command in Termux", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = termuxCmd,
                        onValueChange = { termuxCmd = it },
                        label = { Text("Bash / Python / Java / Kotlin / Gradle Command") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val res = TermuxBridge.runCommand(context, termuxCmd)
                            statusMsg = res.getOrElse { it.localizedMessage ?: "Error" }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Execute in Termux") }
                    if (statusMsg.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(statusMsg, fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SelfBrainPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val stats by AuraSelfBrain.stats.collectAsState()
    val lessons by AuraSelfBrain.lessons.collectAsState()
    val skills by AuraSelfBrain.skills.collectAsState()

    var newTopic by remember { mutableStateOf("") }
    var newLesson by remember { mutableStateOf("") }
    var newSkillName by remember { mutableStateOf("") }
    var newSkillLang by remember { mutableStateOf("all") }
    var newSkillInst by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0A111F)), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "AURA Self-Evolving Brain • Lv.${stats.level} (${stats.xp} XP)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE879F9)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Builds: ${stats.totalBuilds} • Auto-Fixes: ${stats.totalFixes} • Lessons: ${stats.lessonsCount} • Skills: ${stats.skillsCount}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "हर कोडिंग टास्क व बग-फ़िक्स से AURA एक नया पाठ सीखती है और अगली बार वही गलती नहीं दोहराती।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val json = AuraSelfBrain.exportBrainJson(context)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "AURA Self-Brain Backup")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(share, "Export Brain JSON").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export Brain JSON") }
                }
            }
        }

        // Lessons Learned
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("सीखे हुए पाठ (Lessons Learned • ${lessons.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = newTopic, onValueChange = { newTopic = it }, label = { Text("विषय") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(value = newLesson, onValueChange = { newLesson = it }, label = { Text("नियम / सीख जो याद रखनी है") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (newLesson.isNotBlank()) {
                                AuraSelfBrain.addLesson(context, newTopic, newLesson, "all")
                                newTopic = ""; newLesson = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("नया पाठ सिखाएँ") }
                    Spacer(modifier = Modifier.height(6.dp))
                    lessons.forEach { l ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("[${l.language}] ${l.topic}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(l.lesson, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { AuraSelfBrain.removeLesson(context, l.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Self-Authored Skills
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Reusable Coding Skills (${skills.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = newSkillName, onValueChange = { newSkillName = it }, label = { Text("स्किल नाम (जैसे FastAPI Template)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(value = newSkillLang, onValueChange = { newSkillLang = it }, label = { Text("Language (web/python/kotlin/java/all)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(value = newSkillInst, onValueChange = { newSkillInst = it }, label = { Text("कोडिंग नियम / टेम्पलेट निर्देश") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (newSkillName.isNotBlank() && newSkillInst.isNotBlank()) {
                                AuraSelfBrain.saveOrUpgradeSkill(context, newSkillName, newSkillLang, newSkillInst)
                                newSkillName = ""; newSkillInst = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("स्किल जोड़ें / अपग्रेड करें") }
                    Spacer(modifier = Modifier.height(6.dp))
                    skills.forEach { sk ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sk.name} v${sk.version} (${sk.language})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(sk.instructions.take(110), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { AuraSelfBrain.removeSkill(context, sk.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudApkPanel(
    modifier: Modifier = Modifier,
    apps: List<GeneratedApp>,
    initialSlug: String
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val buildState by GitHubApkBuilder.state.collectAsState()

    val initialSettings = remember { VoiceSettingsStore.load(context) }
    var ghToken by remember { mutableStateOf(initialSettings.githubToken) }
    var ghRepo by remember { mutableStateOf(initialSettings.githubRepo) }
    var ghPrivate by remember { mutableStateOf(initialSettings.githubRepoPrivate) }
    var infoMsg by remember { mutableStateOf("") }

    val androidCandidates = remember(apps) {
        apps.filter { it.projectType == "kotlin_android" || it.projectType == "kotlin" || it.projectType == "java" }
            .ifEmpty { apps }
    }
    var selectedSlug by remember(initialSlug, androidCandidates) {
        mutableStateOf(
            initialSlug.takeIf { it.isNotBlank() }
                ?: androidCandidates.firstOrNull()?.id
                ?: ""
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        // Setup Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A111F)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "GitHub Actions Cloud APK Builder",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8)
                    )
                    Text(
                        text = "बिना PC के Kotlin/Android प्रोजेक्ट सीधे GitHub पर .apk में बिल्ड करें। Classic Token में 'repo' + 'workflow' स्कोप चालू करें।",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ghToken,
                        onValueChange = { ghToken = it },
                        label = { Text("GitHub Personal Access Token (ghp_...)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ghRepo,
                        onValueChange = { ghRepo = it },
                        label = { Text("Builder Repo (खाली छोड़ने पर username/aura-generated-apps)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Private Repo रखें", fontSize = 12.sp)
                        Switch(checked = ghPrivate, onCheckedChange = { ghPrivate = it })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val current = VoiceSettingsStore.load(context)
                                VoiceSettingsStore.save(
                                    context,
                                    current.copy(
                                        githubToken = ghToken.trim(),
                                        githubRepo = ghRepo.trim(),
                                        githubRepoPrivate = ghPrivate
                                    )
                                )
                                infoMsg = "GitHub सेटिंग्स सेव हो गईं।"
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) { Text("Save", fontSize = 11.sp) }
                        Button(
                            onClick = {
                                val current = VoiceSettingsStore.load(context)
                                VoiceSettingsStore.save(
                                    context,
                                    current.copy(
                                        githubToken = ghToken.trim(),
                                        githubRepo = ghRepo.trim(),
                                        githubRepoPrivate = ghPrivate
                                    )
                                )
                                scope.launch {
                                    val res = GitHubApkBuilder.setupBuilderRepo(context)
                                    infoMsg = res.getOrElse { it.localizedMessage ?: "Setup error" }
                                    ghRepo = VoiceSettingsStore.load(context).githubRepo
                                }
                            },
                            enabled = !buildState.active,
                            modifier = Modifier.weight(1.5f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) { Text("Setup Repo + Workflow", fontSize = 11.sp, maxLines = 1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://github.com/settings/tokens/new?description=AURA%20AI&scopes=repo,workflow")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        ) { Text("1-Tap Token Page", fontSize = 11.sp, color = Color(0xFF38BDF8)) }
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(GitHubApkBuilder.WORKFLOW_YAML))
                                infoMsg = "Workflow YAML कॉपी हो गया (.github/workflows/aura-apk-builder.yml)।"
                            }
                        ) { Text("Copy YAML", fontSize = 11.sp) }
                    }
                    if (infoMsg.isNotBlank()) {
                        Text(infoMsg, fontSize = 11.sp, color = Color(0xFF34D399))
                    }
                }
            }
        }

        // Build Project Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "प्रोजेक्ट चुनें और APK बिल्ड करें",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Android Kotlin (नेटिव) और Web HTML (ऑटो WebView रैपर) — दोनों अब असली APK बनते हैं।",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (androidCandidates.isEmpty()) {
                        Text(
                            text = "पहले 'AURA Code' में जाकर 'Android Kotlin' या 'Web' चुनें और कोई ऐप बनाएं।",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(androidCandidates, key = { it.id }) { app ->
                                val tag = when (app.projectType) {
                                    "kotlin_android" -> "Kotlin APK"
                                    "web" -> "Web→APK"
                                    else -> app.projectType
                                }
                                val shortTitle = app.title.take(26) + if (app.title.length > 26) "…" else ""
                                FilterChip(
                                    selected = selectedSlug == app.id,
                                    onClick = { selectedSlug = app.id },
                                    label = { Text("$shortTitle [$tag]", fontSize = 11.sp, maxLines = 1) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val current = VoiceSettingsStore.load(context)
                                VoiceSettingsStore.save(
                                    context,
                                    current.copy(
                                        githubToken = ghToken.trim(),
                                        githubRepo = ghRepo.trim(),
                                        githubRepoPrivate = ghPrivate
                                    )
                                )
                                val app = androidCandidates.firstOrNull { it.id == selectedSlug }
                                if (app != null) {
                                    scope.launch {
                                        val res = GitHubApkBuilder.pushAndBuildApk(context, app.id, app.title, pollUntilDone = true)
                                        infoMsg = res.getOrElse { it.localizedMessage ?: "Build failed" }
                                    }
                                }
                            },
                            enabled = !buildState.active && selectedSlug.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (buildState.active) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Cloud में APK बन रहा है...")
                            } else {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Build APK on GitHub")
                            }
                        }
                    }
                }
            }
        }

        // Live Build Status & Download Card
        item {
            val stColor = when (buildState.status) {
                "SUCCESS" -> Color(0xFF34D399)
                "FAILED" -> Color(0xFFF87171)
                "QUEUED", "IN_PROGRESS", "PUSHING", "PREPARING" -> Color(0xFFFBBF24)
                else -> Color(0xFF94A3B8)
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF080F1E)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, stColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Status: ${buildState.status}",
                            fontWeight = FontWeight.Bold,
                            color = stColor,
                            fontSize = 13.sp
                        )
                        TextButton(onClick = {
                            scope.launch {
                                val res = GitHubApkBuilder.checkLatestBuildStatus(context, selectedSlug)
                                if (res.isFailure) infoMsg = res.exceptionOrNull()?.localizedMessage ?: "Status error"
                            }
                        }) { Text("Refresh Status", fontSize = 11.sp) }
                    }
                    Text(buildState.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    if (buildState.logs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(color = Color(0xFF030712), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                buildState.logs.takeLast(8).forEach { line ->
                                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFCBD5E1))
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (buildState.runUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(buildState.runUrl))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                modifier = Modifier.weight(0.9f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                            ) { Text("Run Log", fontSize = 11.sp, maxLines = 1) }
                        }
                        if (buildState.directApkUrl.isNotBlank() || buildState.artifactApiUrl.isNotBlank()) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = GitHubApkBuilder.downloadBuiltApk(context)
                                        infoMsg = res.getOrElse { "Download error: ${it.localizedMessage}" }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                modifier = Modifier.weight(1.1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                            ) { Text("Download", fontSize = 11.sp, maxLines = 1) }
                        }
                        if (buildState.localApkPath.isNotBlank()) {
                            Button(
                                onClick = {
                                    val res = GitHubApkBuilder.installDownloadedApk(context)
                                    infoMsg = res.getOrElse { "Install error: ${it.localizedMessage}" }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                                modifier = Modifier.weight(1.1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                            ) { Text("Install APK", fontSize = 11.sp, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}

