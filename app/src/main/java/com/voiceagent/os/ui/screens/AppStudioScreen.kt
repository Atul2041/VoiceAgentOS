package com.voiceagent.os.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.voiceagent.os.core.agent.AuraCodeAgent
import com.voiceagent.os.core.studio.AppStudioManager
import com.voiceagent.os.core.studio.GeneratedApp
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
    onDeleteApp: (GeneratedApp) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val events by AuraCodeAgent.events.collectAsState()
    val isRunning by AuraCodeAgent.isRunning.collectAsState()
    val lastRuntimeError by AuraCodeAgent.lastError.collectAsState()

    var editingSlug by remember { mutableStateOf("") }
    var editingTitle by remember { mutableStateOf("") }
    var promptInput by remember { mutableStateOf("") }

    if (activeApp != null) {
        var reloadTick by remember(activeApp.id) { mutableIntStateOf(0) }
        var showCode by remember(activeApp.id) { mutableStateOf(false) }
        val projectFiles = remember(activeApp.id, activeApp.updatedAt, reloadTick) {
            AppStudioManager.listProjectFiles(context, activeApp.id)
        }
        var selectedFile by remember(activeApp.id) { mutableStateOf("index.html") }
        val bundledHtml = remember(activeApp.id, activeApp.updatedAt, reloadTick) {
            AppStudioManager.buildBundledHtml(context, activeApp.id)
                .ifBlank { "<html><body style='background:#0b1120;color:#fff;padding:20px'>Error loading app.</body></html>" }
        }
        val selectedCodeText = remember(activeApp.id, selectedFile, activeApp.updatedAt, reloadTick) {
            AppStudioManager.readProjectFile(context, activeApp.id, selectedFile) ?: bundledHtml
        }

        Column(modifier = modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCloseActiveApp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = activeApp.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    IconButton(
                        onClick = {
                            editingSlug = activeApp.id
                            editingTitle = activeApp.title
                            onCloseActiveApp()
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit with AURA Code", tint = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(onClick = { showCode = !showCode }) {
                        Icon(
                            Icons.Default.Code,
                            contentDescription = "Toggle Code",
                            tint = if (showCode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = {
                        if (selectedCodeText.isNotBlank()) {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "${activeApp.title} — $selectedFile")
                                putExtra(Intent.EXTRA_TEXT, selectedCodeText)
                            }
                            context.startActivity(
                                Intent.createChooser(share, "Share Code")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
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
                Surface(
                    color = Color(0xFF060B16),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (projectFiles.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                .fillMaxSize()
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF450A0A))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                    onCloseActiveApp()
                                    scope.launch {
                                        AuraCodeAgent.runTask(
                                            context = context,
                                            prompt = "Fix this runtime JS error while keeping all features intact: $errToFix",
                                            appSlug = activeApp.id,
                                            appTitle = activeApp.title,
                                            settings = VoiceSettingsStore.load(context)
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        // Claude Code-style Interactive Terminal Card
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
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ">_ AURA Code (Claude Code-style • Free/Cheap)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Claude Prompt Cache / DeepSeek / OpenRouter Free / Ollama",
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

                    if (editingSlug.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Editing workspace: $editingSlug ($editingTitle)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        placeholder = {
                            Text(
                                if (editingSlug.isBlank()) "नया ऐप लिखें (जैसे: Expense Tracker बनाएं)"
                                else "बदलाव लिखें (जैसे: Dark/Light बटन जोड़ो)"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val quickPrompts = listOf(
                            "Scientific Calculator" to "calc_pro",
                            "Expense Tracker" to "expense_tracker",
                            "Snake Game" to "snake_game",
                            "Pomodoro Timer" to "pomodoro_pro",
                            "Notes App" to "notes_pro"
                        )
                        items(quickPrompts) { (label, slug) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    editingSlug = slug
                                    editingTitle = label
                                    promptInput = "Build a polished, complete, offline mobile $label with smooth UI and working localStorage."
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
                                promptInput = ""
                                scope.launch {
                                    AuraCodeAgent.runTask(
                                        context = context,
                                        prompt = task,
                                        appSlug = slug,
                                        appTitle = title,
                                        settings = VoiceSettingsStore.load(context)
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Coding...")
                            } else {
                                Text(if (editingSlug.isBlank()) "Build App" else "Apply Edit")
                            }
                        }
                        if (events.isNotEmpty()) {
                            OutlinedButton(onClick = { AuraCodeAgent.clearLogs() }) {
                                Text("Clear")
                            }
                        }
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
                            events.takeLast(12).forEach { ev ->
                                val tagColor = when (ev.tag) {
                                    "DONE" -> Color(0xFF34D399)
                                    "ERROR" -> Color(0xFFF87171)
                                    "WRITE", "EDIT" -> Color(0xFF38BDF8)
                                    "CHECK" -> Color(0xFFFBBF24)
                                    "CACHE" -> Color(0xFF2DD4BF)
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

        // Saved Apps / Workspaces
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
                    text = "अभी कोई प्रोजेक्ट नहीं है। ऊपर प्रॉम्प्ट लिखकर या कोई टेम्पलेट चुनकर अपना पहला ऐप बनाएँ!",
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectApp(app) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Run",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${app.id} • $fileCount file(s)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            editingSlug = app.id
                            editingTitle = app.title
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit in AURA Code", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteApp(app) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
