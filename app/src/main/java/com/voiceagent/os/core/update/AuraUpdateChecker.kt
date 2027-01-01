package com.voiceagent.os.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.voiceagent.os.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Int = 0, // 0..100
    val availableUpdate: UpdateInfo? = null,
    val showDialog: Boolean = false,
    val downloadedApkPath: String = "",
    val statusMessage: String = "वर्ज़न: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
)

/**
 * GitHub In-App Auto-Update Checker + Shared One-Tap APK Installer.
 * Uses raw `releases/version.json` on GitHub (zero API rate limits, zero token required)
 * and Android FileProvider + PackageInstaller for safe same-keystore upgrades.
 */
object AuraUpdateChecker {

    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/Atul2041/VoiceAgentOS/main/releases/version.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    suspend fun checkForUpdate(silent: Boolean = false): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        if (!silent) {
            _state.value = _state.value.copy(checking = true, statusMessage = "नया अपडेट जाँचा जा रहा है...")
        }
        runCatching {
            val req = Request.Builder()
                .url("$VERSION_JSON_URL?t=${System.currentTimeMillis()}")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "AURA-AI-Android")
                .get()
                .build()

            val json = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Update check HTTP ${resp.code}")
                JSONObject(resp.body?.string().orEmpty())
            }

            val remoteCode = json.getInt("versionCode")
            val remoteName = json.getString("versionName")
            val apkUrl = json.getString("apkUrl")
            val notes = json.optString("notes", "नए सुधार और बग फिक्स।")

            if (remoteCode > BuildConfig.VERSION_CODE && apkUrl.isNotBlank()) {
                val info = UpdateInfo(remoteCode, remoteName, apkUrl, notes)
                _state.value = _state.value.copy(
                    checking = false,
                    availableUpdate = info,
                    showDialog = true,
                    statusMessage = "नया अपडेट उपलब्ध: v$remoteName"
                )
                info
            } else {
                _state.value = _state.value.copy(
                    checking = false,
                    availableUpdate = null,
                    showDialog = false,
                    statusMessage = if (silent) _state.value.statusMessage else "आप पहले से नवीनतम वर्ज़न v${BuildConfig.VERSION_NAME} पर हैं।"
                )
                null
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                checking = false,
                statusMessage = if (silent) _state.value.statusMessage else "अपडेट जाँच नहीं हो सकी: ${err.localizedMessage}"
            )
        }
    }

    fun dismissDialog() {
        _state.value = _state.value.copy(showDialog = false)
    }

    fun openDialogIfAvailable() {
        if (_state.value.availableUpdate != null) {
            _state.value = _state.value.copy(showDialog = true)
        }
    }

    suspend fun downloadAndInstallUpdate(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val info = _state.value.availableUpdate
            ?: return@withContext Result.failure(IllegalStateException("कोई नया अपडेट उपलब्ध नहीं है।"))

        _state.value = _state.value.copy(
            downloading = true,
            downloadProgress = 0,
            statusMessage = "AURA AI v${info.versionName} डाउनलोड हो रहा है..."
        )
        runCatching {
            val outDir = File(context.cacheDir, "apks").apply { mkdirs() }
            val outFile = File(outDir, "AURA-AI-v${info.versionName}.apk")

            val req = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "AURA-AI-Android")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Download HTTP ${resp.code}")
                val body = resp.body ?: throw IllegalStateException("Empty APK response")
                val total = body.contentLength()
                var readTotal = 0L
                body.byteStream().use { input ->
                    outFile.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            readTotal += n
                            if (total > 0L) {
                                val pct = ((readTotal * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    _state.value = _state.value.copy(downloadProgress = pct)
                                }
                            }
                        }
                    }
                }
            }

            _state.value = _state.value.copy(
                downloading = false,
                downloadProgress = 100,
                downloadedApkPath = outFile.absolutePath,
                statusMessage = "डाउनलोड पूरा — इंस्टॉलर खुल रहा है..."
            )
            withContext(Dispatchers.Main) {
                installApkFile(context, outFile).getOrThrow()
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                downloading = false,
                statusMessage = "डाउनलोड त्रुटि: ${err.localizedMessage}"
            )
        }
    }

    /**
     * Launches Android's native PackageInstaller for any local `.apk` file using FileProvider.
     * If "Install unknown apps" permission is not yet granted, opens that exact settings toggle.
     */
    fun installApkFile(context: Context, apkFile: File): Result<String> = runCatching {
        require(apkFile.exists() && apkFile.length() > 0L) { "APK फ़ाइल नहीं मिली — पहले डाउनलोड करें।" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return@runCatching "कृपया AURA AI के लिए 'Install unknown apps' चालू करें, फिर वापस आकर 'Install APK' दबाएँ।"
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        "इंस्टॉलर खुल गया: ${apkFile.name}"
    }
}
