package com.voiceagent.os.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.voice.AgentState
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.util.Locale

private const val LOCAL_HOST = "appassets.androidplatform.net"
private const val CUSTOM_VRM_FILENAME = "custom_avatar.vrm"

/**
 * Helper to copy a user-selected .vrm file safely into internal app storage
 * so WebView can render it offline with zero external permissions.
 */
object AuraVrmStorage {
    fun customVrmFile(context: Context): File = File(context.filesDir, CUSTOM_VRM_FILENAME)

    fun hasCustomVrm(context: Context): Boolean = customVrmFile(context).let { it.exists() && it.length() > 1024L }

    fun importCustomVrm(context: Context, uri: Uri): Result<String> = runCatching {
        val target = customVrmFile(context)
        val tmp = File(context.filesDir, "$CUSTOM_VRM_FILENAME.tmp")
        context.contentResolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { out ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    require(total <= 80L * 1024L * 1024L) { "VRM file exceeds 80 MB safety limit." }
                    out.write(buffer, 0, read)
                }
            }
        } ?: error("Unable to open selected VRM file.")
        // Verify glTF magic header "glTF"
        val header = ByteArray(4)
        FileInputStream(tmp).use { it.read(header) }
        require(String(header, Charsets.US_ASCII) == "glTF") { "Selected file is not a valid .vrm (glTF binary)." }
        if (target.exists()) target.delete()
        check(tmp.renameTo(target)) { "Failed to save custom VRM model." }
        target.absolutePath
    }

    fun clearCustomVrm(context: Context) {
        runCatching { customVrmFile(context).delete() }
    }
}

private fun mimeForPath(path: String): String = when {
    path.endsWith(".html", true) -> "text/html"
    path.endsWith(".js", true) || path.endsWith(".mjs", true) -> "application/javascript"
    path.endsWith(".css", true) -> "text/css"
    path.endsWith(".vrm", true) || path.endsWith(".glb", true) -> "application/octet-stream"
    path.endsWith(".png", true) -> "image/png"
    path.endsWith(".jpg", true) || path.endsWith(".jpeg", true) -> "image/jpeg"
    path.endsWith(".json", true) -> "application/json"
    else -> "application/octet-stream"
}

private fun interceptLocalAsset(context: Context, uri: Uri): WebResourceResponse? {
    if (!LOCAL_HOST.equals(uri.host, ignoreCase = true)) return null
    val rawPath = uri.path ?: return null
    val cleanPath = rawPath.removePrefix("/")
    if (cleanPath.contains("..")) return null

    return runCatching {
        when {
            cleanPath.startsWith("assets/") -> {
                val assetPath = cleanPath.removePrefix("assets/")
                val stream = context.assets.open(assetPath)
                WebResourceResponse(mimeForPath(assetPath), "UTF-8", stream)
            }
            cleanPath == "internal/$CUSTOM_VRM_FILENAME" -> {
                val file = AuraVrmStorage.customVrmFile(context)
                if (!file.exists()) null
                else WebResourceResponse("application/octet-stream", null, FileInputStream(file))
            }
            else -> null
        }
    }.getOrNull()
}

/**
 * Full-bleed live 3D companion stage using MIT open-source Three.js + @pixiv/three-vrm
 * bundled 100% offline in assets/avatar3d/.
 * - Real natural eye blinking, eye gaze saccades, 5-viseme Hindi/Gujarati/English lip-sync,
 *   SpringBone hair/cloth physics, neck/head tilts, breathing & interactive gestures.
 * - Dynamic styling + 3D traditional jewelry (jhumka/nath/bindi) across ALL personas.
 * - Falls back seamlessly to the animated 2D portrait if disabled or if WebGL is unavailable.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Aura3DAvatarStage(
    theme: AuraCharacterTheme,
    agentState: AgentState = AgentState.IDLE,
    rmsLevel: Float = 0f,
    speakingText: String = "",
    speechRate: Float = 1.0f,
    use3DAvatar: Boolean = true,
    customVrmStamp: Long = 0L,
    batterySaver: Boolean = false,
    bottomFadeAlpha: Float = 0.90f,
    showAmbientEffects: Boolean = true,
    interactiveTap: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var webGlReady by remember { mutableStateOf(false) }
    var webGlFailed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val modelUrl = remember(customVrmStamp) {
        if (AuraVrmStorage.hasCustomVrm(context)) {
            "https://$LOCAL_HOST/internal/$CUSTOM_VRM_FILENAME?t=$customVrmStamp"
        } else {
            "https://$LOCAL_HOST/assets/avatar3d/aura_default.vrm"
        }
    }
    val show3D = use3DAvatar && !webGlFailed

    // Keep JS bridge synced whenever Kotlin state changes
    LaunchedEffect(webGlReady, theme) {
        if (webGlReady) {
            webViewRef?.evaluateJavascript("window.AuraAvatar?.setTheme(${JSONObject.quote(theme.id)})", null)
        }
    }
    LaunchedEffect(webGlReady, agentState) {
        if (webGlReady) {
            val mode = agentState.name.lowercase(Locale.ROOT)
            webViewRef?.evaluateJavascript("window.AuraAvatar?.setState(${JSONObject.quote(mode)})", null)
        }
    }
    LaunchedEffect(webGlReady, rmsLevel) {
        if (webGlReady) {
            webViewRef?.evaluateJavascript("window.AuraAvatar?.setRms(${rmsLevel.coerceIn(0f, 1f)})", null)
        }
    }
    LaunchedEffect(webGlReady, speakingText, agentState, speechRate) {
        if (!webGlReady) return@LaunchedEffect
        if (agentState == AgentState.SPEAKING && speakingText.isNotBlank()) {
            val q = JSONObject.quote(speakingText.take(420))
            webViewRef?.evaluateJavascript("window.AuraAvatar?.setSpeechText($q, $speechRate)", null)
        } else if (agentState != AgentState.SPEAKING) {
            webViewRef?.evaluateJavascript("window.AuraAvatar?.stopSpeech()", null)
        }
    }
    LaunchedEffect(webGlReady, batterySaver) {
        if (webGlReady) {
            webViewRef?.evaluateJavascript("window.AuraAvatar?.setBatterySaver($batterySaver)", null)
        }
    }
    LaunchedEffect(webGlReady, modelUrl) {
        if (webGlReady) {
            val isDef = modelUrl.contains("aura_default.vrm")
            webViewRef?.evaluateJavascript(
                "window.AuraAvatar?.loadModel(${JSONObject.quote(modelUrl)}, $isDef)",
                null
            )
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("AuraBridge")
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(theme.bgColor)) {
        // Layer 1: Moonlit sky, twinkling stars, glowing aura halo & floating lanterns
        // (Shows 2D portrait smoothly until 3D finishes loading or whenever 2D mode is picked)
        AuraCompanionStage(
            theme = theme,
            agentState = agentState,
            rmsLevel = rmsLevel,
            bottomFadeAlpha = bottomFadeAlpha,
            showAmbientEffects = showAmbientEffects,
            showPortrait = !show3D || !webGlReady
        )

        // Subtle moon crescent silhouette behind the 3D companion head
        if (show3D) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val mx = size.width * 0.24f
                val my = size.height * 0.25f
                val mr = size.width * 0.145f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF3C8).copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(mx, my),
                        radius = mr * 2.2f
                    ),
                    center = Offset(mx, my),
                    radius = mr * 2.2f
                )
                drawCircle(color = Color(0xFFFFF6D6).copy(alpha = 0.88f), radius = mr, center = Offset(mx, my))
                drawCircle(color = theme.bgColor, radius = mr * 0.84f, center = Offset(mx - mr * 0.34f, my - mr * 0.16f))
            }
        }

        // Layer 2: Hardware-accelerated transparent 3D WebView (offline VRM renderer)
        if (show3D) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        overScrollMode = View.OVER_SCROLL_NEVER
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onReady() {
                                    post { webGlReady = true }
                                }

                                @JavascriptInterface
                                fun onError(msg: String) {
                                    post {
                                        webGlFailed = true
                                        webGlReady = false
                                    }
                                }
                            },
                            "AuraBridge"
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(msg: ConsoleMessage?): Boolean = true
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val u = request?.url ?: return null
                                return interceptLocalAsset(ctx, u)
                            }
                        }
                        val encodedModel = Uri.encode(modelUrl)
                        loadUrl(
                            "https://$LOCAL_HOST/assets/avatar3d/index.html?theme=${Uri.encode(theme.id)}&model=$encodedModel"
                        )
                        webViewRef = this
                    }
                }
            )
        }

        // Layer 3: Gentle bottom fade so frosted HUD pills remain razor-sharp over the 3D waist
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to theme.bgColor.copy(alpha = 0.42f),
                        0.15f to Color.Transparent,
                        0.56f to Color.Transparent,
                        0.78f to theme.bgColor.copy(alpha = bottomFadeAlpha * 0.72f),
                        1f to theme.bgColor.copy(alpha = bottomFadeAlpha)
                    )
                )
        )

        // Interactive tap zone on avatar body: triggers smile + wave / namaste!
        if (interactiveTap && show3D && webGlReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val gesture = if (theme == AuraCharacterTheme.URMILA || theme == AuraCharacterTheme.SAREE) {
                            "namaste"
                        } else {
                            "wave"
                        }
                        webViewRef?.evaluateJavascript("window.AuraAvatar?.triggerGesture('$gesture')", null)
                    }
            )
        }

        // Quiet fade when transitioning
        AnimatedVisibility(visible = false, enter = fadeIn(), exit = fadeOut()) { Box(Modifier) }
    }
}
