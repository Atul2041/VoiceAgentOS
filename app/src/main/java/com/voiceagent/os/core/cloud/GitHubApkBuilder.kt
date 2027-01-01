package com.voiceagent.os.core.cloud

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.voiceagent.os.core.studio.AppStudioManager
import com.voiceagent.os.core.voice.VoiceSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class CloudBuildState(
    val active: Boolean = false,
    val appSlug: String = "",
    val repoFullName: String = "",
    val status: String = "IDLE", // IDLE, PREPARING, PUSHING, QUEUED, IN_PROGRESS, SUCCESS, FAILED
    val message: String = "GitHub Token और Repo सेट करके कोई भी Kotlin Android प्रोजेक्ट सीधे क्लाउड में APK बनाएँ।",
    val runUrl: String = "",
    val directApkUrl: String = "",
    val releaseAssetApiUrl: String = "",
    val artifactApiUrl: String = "",
    val localApkPath: String = "",
    val logs: List<String> = emptyList()
)

/**
 * GitHub Actions Cloud APK Builder:
 * Pushes any AURA-generated Kotlin/Android project straight from phone to the user's own GitHub
 * repository, auto-fills missing Gradle glue files, triggers `.github/workflows/aura-apk-builder.yml`
 * on GitHub's ubuntu-latest runner (JDK 17 + Android SDK 35 + Gradle 8.8), polls live progress,
 * and downloads the finished installable `.apk` right into `Downloads/AURAProjects/`.
 */
object GitHubApkBuilder {

    const val WORKFLOW_PATH = ".github/workflows/aura-apk-builder.yml"
    const val DEFAULT_REPO_NAME = "aura-generated-apps"

    const val WORKFLOW_YAML = """name: AURA Cloud APK Builder

on:
  workflow_dispatch:
    inputs:
      project_path:
        description: "Relative path to the Android Kotlin project (e.g. projects/my_app)"
        required: true
        type: string
      app_slug:
        description: "Short app slug used for artifact and release naming"
        required: true
        type: string

permissions:
  contents: write

jobs:
  build-apk:
    runs-on: ubuntu-latest
    timeout-minutes: 20

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      - name: Verify pre-installed Android SDK 35
        run: |
          SDK_ROOT="${'$'}{ANDROID_HOME:-${'$'}ANDROID_SDK_ROOT}"
          if [ -z "${'$'}SDK_ROOT" ] && [ -d "/usr/local/lib/android/sdk" ]; then
            SDK_ROOT="/usr/local/lib/android/sdk"
          fi
          echo "Using ANDROID_HOME=${'$'}SDK_ROOT"
          echo "ANDROID_HOME=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          SDKMANAGER="${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
          if [ -x "${'$'}SDKMANAGER" ]; then
            echo "${'$'}SDK_ROOT/cmdline-tools/latest/bin" >> "${'$'}GITHUB_PATH"
            echo "${'$'}SDK_ROOT/platform-tools" >> "${'$'}GITHUB_PATH"
            yes | "${'$'}SDKMANAGER" --licenses > /dev/null 2>&1 || true
            if [ ! -d "${'$'}SDK_ROOT/platforms/android-35" ] || [ ! -d "${'$'}SDK_ROOT/build-tools/35.0.0" ]; then
              "${'$'}SDKMANAGER" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
            fi
          fi
          ls -la "${'$'}SDK_ROOT/platforms" "${'$'}SDK_ROOT/build-tools" || true

      - name: Set up Gradle 8.8
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "8.8"

      - name: Build Debug APK
        working-directory: ${'$'}{{ inputs.project_path }}
        run: |
          echo "sdk.dir=${'$'}ANDROID_HOME" > local.properties
          if [ -f "./gradlew" ]; then
            chmod +x ./gradlew
            ./gradlew assembleDebug --no-daemon --stacktrace
          else
            gradle assembleDebug --no-daemon --stacktrace
          fi
          mkdir -p build_out
          APK_FILE=${'$'}(find app/build/outputs/apk -name "*.apk" | head -n 1)
          if [ -z "${'$'}APK_FILE" ]; then
            echo "ERROR: No APK generated!"
            exit 1
          fi
          cp "${'$'}APK_FILE" "build_out/${'$'}{{ inputs.app_slug }}-debug.apk"
          ls -lh "build_out/${'$'}{{ inputs.app_slug }}-debug.apk"

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: ${'$'}{{ inputs.app_slug }}-debug-apk
          path: ${'$'}{{ inputs.project_path }}/build_out/${'$'}{{ inputs.app_slug }}-debug.apk
          retention-days: 30

      - name: Publish Direct Download Release
        continue-on-error: true
        uses: softprops/action-gh-release@v2
        with:
          tag_name: build-${'$'}{{ inputs.app_slug }}
          name: "${'$'}{{ inputs.app_slug }} (AURA Cloud APK)"
          body: "Built automatically by AURA AI Cloud APK Builder from `${'$'}{{ inputs.project_path }}`."
          files: ${'$'}{{ inputs.project_path }}/build_out/${'$'}{{ inputs.app_slug }}-debug.apk
"""

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(CloudBuildState())
    val state: StateFlow<CloudBuildState> = _state.asStateFlow()

    private fun log(line: String, status: String? = null, message: String? = null) {
        val prev = _state.value
        _state.value = prev.copy(
            status = status ?: prev.status,
            message = message ?: prev.message,
            logs = (prev.logs + line).takeLast(40)
        )
    }

    private fun reqBuilder(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "AURA-AI-Android")

    /** Validates PAT and returns the GitHub login username. */
    suspend fun validateToken(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "GitHub Token खाली है।" }
            client.newCall(reqBuilder("https://api.github.com/user", token).get().build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub auth (${resp.code}): ${raw.take(140)}")
                }
                JSONObject(raw).getString("login")
            }
        }
    }

    fun normalizeRepo(login: String, rawRepo: String): String {
        val trimmed = rawRepo.trim().removePrefix("https://github.com/").removeSuffix(".git").trim('/')
        return when {
            trimmed.isBlank() -> "$login/$DEFAULT_REPO_NAME"
            trimmed.contains("/") -> trimmed
            else -> "$login/$trimmed"
        }
    }

    /** Creates the builder repo if missing and installs `.github/workflows/aura-apk-builder.yml`. */
    suspend fun setupBuilderRepo(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = VoiceSettingsStore.load(context)
            val token = settings.githubToken.trim()
            val login = validateToken(token).getOrThrow()
            val fullRepo = normalizeRepo(login, settings.githubRepo)
            val (owner, repoName) = fullRepo.split("/", limit = 2)

            _state.value = CloudBuildState(
                active = true,
                repoFullName = fullRepo,
                status = "PREPARING",
                message = "Repo '$fullRepo' की जाँच हो रही है...",
                logs = listOf("[AUTH] Logged in as $login")
            )

            // Save normalized repo slug back if user left blank
            if (settings.githubRepo.isBlank() || !settings.githubRepo.contains("/")) {
                VoiceSettingsStore.save(context, settings.copy(githubRepo = fullRepo))
            }

            // 1. Check / Create Repo
            val exists = client.newCall(
                reqBuilder("https://api.github.com/repos/$owner/$repoName", token).get().build()
            ).execute().use { it.isSuccessful }

            if (!exists) {
                log("[REPO] Creating $fullRepo (private=${settings.githubRepoPrivate})...")
                val payload = JSONObject()
                    .put("name", repoName)
                    .put("description", "AURA AI Cloud APK Builder workspace (Kotlin/Android projects)")
                    .put("private", settings.githubRepoPrivate)
                    .put("auto_init", true)
                client.newCall(
                    reqBuilder("https://api.github.com/user/repos", token)
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                ).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Repo बनाने में त्रुटि (${resp.code}): ${raw.take(150)}")
                    }
                }
                delay(1800L) // allow default main branch initialization
                log("[REPO] Created $fullRepo ✓")
            } else {
                log("[REPO] Found existing $fullRepo ✓")
            }

            // 2. Install or verify workflow YAML
            val branch = getDefaultBranch(owner, repoName, token)
            putFileToGitHub(
                owner = owner,
                repo = repoName,
                branch = branch,
                path = WORKFLOW_PATH,
                bytes = WORKFLOW_YAML.toByteArray(Charsets.UTF_8),
                commitMessage = "Install AURA Cloud APK Builder workflow",
                token = token
            ).getOrElse { err ->
                throw IllegalStateException(
                    "Workflow फ़ाइल पुश नहीं हो सकी (${err.localizedMessage}). अपने GitHub Token में 'workflow' permission चालू करें या 'Copy YAML' से एक बार मैन्युअल जोड़ें।"
                )
            }
            log("[WORKFLOW] $WORKFLOW_PATH ready on '$branch' ✓", status = "IDLE", message = "Builder repo '$fullRepo' तैयार है!")
            _state.value = _state.value.copy(active = false, status = "IDLE")
            "GitHub Builder Repo तैयार है: $fullRepo ($WORKFLOW_PATH स्थापित)"
        }.onFailure { err ->
            _state.value = _state.value.copy(
                active = false,
                status = "FAILED",
                message = err.localizedMessage ?: "Setup failed",
                logs = _state.value.logs + "[ERROR] ${err.localizedMessage}"
            )
        }
    }

    /**
     * Auto-fills any missing Gradle/Manifest/Resource glue files inside a local AURA workspace
     * so cloud Gradle builds succeed even if the AI omitted boilerplate files.
     */
    fun ensureAndroidSkeleton(context: Context, slug: String, title: String) {
        val cleanSlug = AppStudioManager.sanitizeSlug(slug)
        val pkgSuffix = cleanSlug.replace(Regex("[^a-z0-9]"), "").ifBlank { "auraapp" }.let {
            if (it.first().isDigit()) "a$it" else it
        }
        val pkg = "com.aura.$pkgSuffix"
        val files = AppStudioManager.listProjectFiles(context, cleanSlug)

        if (!files.contains("settings.gradle.kts") && !files.contains("settings.gradle")) {
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "settings.gradle.kts",
                """
                pluginManagement {
                    repositories {
                        google()
                        mavenCentral()
                        gradlePluginPortal()
                    }
                }
                dependencyResolutionManagement {
                    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                    repositories {
                        google()
                        mavenCentral()
                    }
                }
                rootProject.name = "$cleanSlug"
                include(":app")
                """.trimIndent() + "\n"
            )
        }

        if (!files.contains("build.gradle.kts") && !files.contains("build.gradle")) {
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "build.gradle.kts",
                """
                plugins {
                    id("com.android.application") version "8.5.2" apply false
                    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
                }
                """.trimIndent() + "\n"
            )
        }

        if (!files.contains("gradle.properties")) {
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "gradle.properties",
                """
                org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
                android.useAndroidX=true
                kotlin.code.style=official
                android.nonTransitiveRClass=true
                android.suppressUnsupportedCompileSdk=35
                """.trimIndent() + "\n"
            )
        }

        if (!files.contains("app/build.gradle.kts") && !files.contains("app/build.gradle")) {
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "app/build.gradle.kts",
                """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                    id("org.jetbrains.kotlin.plugin.compose")
                }

                android {
                    namespace = "$pkg"
                    compileSdk = 35
                    defaultConfig {
                        applicationId = "$pkg"
                        minSdk = 26
                        targetSdk = 35
                        versionCode = 1
                        versionName = "1.0.0"
                    }
                    compileOptions {
                        sourceCompatibility = JavaVersion.VERSION_17
                        targetCompatibility = JavaVersion.VERSION_17
                    }
                    kotlinOptions { jvmTarget = "17" }
                    buildFeatures { compose = true }
                }

                dependencies {
                    val composeBom = platform("androidx.compose:compose-bom:2024.10.00")
                    implementation(composeBom)
                    implementation("androidx.core:core-ktx:1.13.1")
                    implementation("androidx.activity:activity-compose:1.9.3")
                    implementation("androidx.compose.ui:ui")
                    implementation("androidx.compose.material3:material3")
                    implementation("androidx.compose.material:material-icons-extended")
                }
                """.trimIndent() + "\n"
            )
        }

        if (!files.contains("app/src/main/res/values/strings.xml")) {
            val safeTitle = title
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "\\'")
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "app/src/main/res/values/strings.xml",
                """
                <resources>
                    <string name="app_name">$safeTitle</string>
                </resources>
                """.trimIndent() + "\n"
            )
        }

        if (!files.contains("app/src/main/res/values/themes.xml")) {
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "app/src/main/res/values/themes.xml",
                """
                <resources>
                    <style name="Theme.AuraGenerated" parent="android:Theme.Material.NoActionBar" />
                </resources>
                """.trimIndent() + "\n"
            )
        }

        val updatedFiles = AppStudioManager.listProjectFiles(context, cleanSlug)
        if (!updatedFiles.any { it.endsWith("AndroidManifest.xml") }) {
            AppStudioManager.writeProjectFile(
                context,
                cleanSlug,
                "app/src/main/AndroidManifest.xml",
                """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                    <uses-permission android:name="android.permission.INTERNET" />
                    <application
                        android:label="@string/app_name"
                        android:usesCleartextTraffic="true"
                        android:theme="@style/Theme.AuraGenerated">
                        <activity
                            android:name=".MainActivity"
                            android:exported="true"
                            android:configChanges="orientation|screenSize|keyboardHidden">
                            <intent-filter>
                                <action android:name="android.intent.action.MAIN" />
                                <category android:name="android.intent.category.LAUNCHER" />
                            </intent-filter>
                        </activity>
                    </application>
                </manifest>
                """.trimIndent() + "\n"
            )
        }

        // If AI placed MainActivity.kt at project root instead of app/src/main/java/<pkg>/MainActivity.kt
        val currentFiles = AppStudioManager.listProjectFiles(context, cleanSlug)
        val hasAppMain = currentFiles.any {
            it.startsWith("app/src/main/") && (it.endsWith("MainActivity.kt") || it.endsWith("MainActivity.java"))
        }
        if (!hasAppMain) {
            val rootMain = AppStudioManager.readProjectFile(context, cleanSlug, "MainActivity.kt")
                ?: AppStudioManager.readProjectFile(context, cleanSlug, "Main.kt")
            if (rootMain != null) {
                val pkgLine = Regex("""^\s*package\s+([a-zA-Z0-9_.]+)""", RegexOption.MULTILINE).find(rootMain)?.groupValues?.get(1)
                val targetPkg = pkgLine ?: pkg
                val pkgPath = targetPkg.replace('.', '/')
                val content = if (pkgLine == null) "package $targetPkg\n\n$rootMain" else rootMain
                AppStudioManager.writeProjectFile(context, cleanSlug, "app/src/main/java/$pkgPath/MainActivity.kt", content)
            } else if (currentFiles.contains("index.html")) {
                // Auto-wrap Web / Ghost HTML projects into a real fullscreen Android WebView APK!
                val webExts = setOf("html", "htm", "css", "js", "json", "svg", "png", "jpg", "jpeg", "webp", "woff2")
                val projectDir = AppStudioManager.projectDir(context, cleanSlug)
                currentFiles.forEach { rel ->
                    if (rel.startsWith("app/") || rel.startsWith("gradle/") || rel == "meta.json") return@forEach
                    val ext = rel.substringAfterLast('.', "").lowercase()
                    if (ext in webExts) {
                        val srcFile = File(projectDir, rel)
                        val destFile = File(projectDir, "app/src/main/assets/$rel")
                        if (srcFile.exists() && srcFile.isFile && srcFile.length() <= 512_000L) {
                            destFile.parentFile?.mkdirs()
                            srcFile.copyTo(destFile, overwrite = true)
                        }
                    }
                }
                val pkgPath = pkg.replace('.', '/')
                val webWrapperKt = """
                    package $pkg

                    import android.annotation.SuppressLint
                    import android.app.Activity
                    import android.graphics.Color
                    import android.os.Bundle
                    import android.webkit.WebChromeClient
                    import android.webkit.WebView
                    import android.webkit.WebViewClient

                    class MainActivity : Activity() {
                        private lateinit var webView: WebView

                        @SuppressLint("SetJavaScriptEnabled")
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            webView = WebView(this).apply {
                                setBackgroundColor(Color.parseColor("#0B1120"))
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = true
                                settings.databaseEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                webViewClient = WebViewClient()
                                webChromeClient = WebChromeClient()
                                loadUrl("file:///android_asset/index.html")
                            }
                            setContentView(webView)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onBackPressed() {
                            if (this::webView.isInitialized && webView.canGoBack()) {
                                webView.goBack()
                            } else {
                                super.onBackPressed()
                            }
                        }
                    }
                """.trimIndent() + "\n"
                AppStudioManager.writeProjectFile(context, cleanSlug, "app/src/main/java/$pkgPath/MainActivity.kt", webWrapperKt)
            }
        }
    }

    /**
     * End-to-end cloud APK build: ensures repo & workflow, completes Gradle skeleton,
     * pushes every project file to `projects/<slug>/`, dispatches GitHub Actions,
     * and optionally polls until the APK is ready!
     */
    suspend fun pushAndBuildApk(
        context: Context,
        appSlug: String,
        appTitle: String,
        pollUntilDone: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = VoiceSettingsStore.load(context)
            val token = settings.githubToken.trim()
            require(token.isNotBlank()) { "पहले Cloud APK टैब में GitHub Token सेव करें।" }

            val setupRes = setupBuilderRepo(context)
            if (setupRes.isFailure) throw setupRes.exceptionOrNull()!!

            val freshSettings = VoiceSettingsStore.load(context)
            val fullRepo = freshSettings.githubRepo.trim()
            val (owner, repoName) = fullRepo.split("/", limit = 2)
            val cleanSlug = AppStudioManager.sanitizeSlug(appSlug)
            val branch = getDefaultBranch(owner, repoName, token)

            _state.value = CloudBuildState(
                active = true,
                appSlug = cleanSlug,
                repoFullName = fullRepo,
                status = "PREPARING",
                message = "'$cleanSlug' के लिए Android Gradle ढाँचा जाँचा जा रहा है...",
                logs = _state.value.logs + "[SKELETON] Checking Gradle & Manifest files for $cleanSlug"
            )

            ensureAndroidSkeleton(context, cleanSlug, appTitle.ifBlank { cleanSlug })
            val relFiles = AppStudioManager.listProjectFiles(context, cleanSlug)
            require(relFiles.isNotEmpty()) { "प्रोजेक्ट '$cleanSlug' में कोई फ़ाइल नहीं मिली।" }

            log("[PUSH] Uploading ${relFiles.size} files to projects/$cleanSlug/...", status = "PUSHING", message = "${relFiles.size} फ़ाइलें GitHub पर अपलोड हो रही हैं...")
            val projectDir = AppStudioManager.projectDir(context, cleanSlug)
            relFiles.forEach { rel ->
                val f = File(projectDir, rel)
                if (f.exists() && f.isFile && f.length() <= 512_000L) {
                    putFileToGitHub(
                        owner = owner,
                        repo = repoName,
                        branch = branch,
                        path = "projects/$cleanSlug/$rel",
                        bytes = f.readBytes(),
                        commitMessage = "AURA build $cleanSlug: $rel",
                        token = token
                    ).getOrThrow()
                }
            }
            log("[PUSH] Upload complete ✓")
            delay(1000L)

            val triggeredAt = System.currentTimeMillis()
            val dispatchBody = JSONObject()
                .put("ref", branch)
                .put(
                    "inputs",
                    JSONObject()
                        .put("project_path", "projects/$cleanSlug")
                        .put("app_slug", cleanSlug)
                )
            client.newCall(
                reqBuilder("https://api.github.com/repos/$owner/$repoName/actions/workflows/aura-apk-builder.yml/dispatches", token)
                    .post(dispatchBody.toString().toRequestBody("application/json".toMediaType()))
                    .build()
            ).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub Action ट्रिगर नहीं हुआ (${resp.code}): ${raw.take(150)}")
                }
            }
            log("[ACTION] Cloud build triggered on ubuntu-latest ✓", status = "QUEUED", message = "GitHub Cloud Runner शुरू हो गया (2–4 मिनट लग सकते हैं)...")

            if (!pollUntilDone) {
                return@runCatching "Cloud APK बिल्ड शुरू हो गया ($fullRepo → projects/$cleanSlug)। थोड़ी देर में Status जाँचें।"
            }

            // Poll up to ~8 minutes (48 × 10s)
            repeat(48) { attempt ->
                delay(if (attempt < 2) 5000L else 10_000L)
                val poll = checkLatestBuildStatus(context, cleanSlug, minTimestampMs = triggeredAt - 15_000L).getOrNull()
                if (poll != null && (poll.status == "SUCCESS" || poll.status == "FAILED")) {
                    return@runCatching if (poll.status == "SUCCESS") {
                        val linkNote = if (poll.directApkUrl.isNotBlank()) "Direct APK: ${poll.directApkUrl}" else "Run: ${poll.runUrl}"
                        "APK सफलतापूर्वक बन गया! $linkNote"
                    } else {
                        "Cloud APK बिल्ड विफल रहा। लॉग देखें: ${poll.runUrl}"
                    }
                }
            }
            "बिल्ड अभी GitHub Actions पर चल रहा है — 'Refresh Status' दबाकर जाँचें: ${_state.value.runUrl}"
        }.onFailure { err ->
            _state.value = _state.value.copy(
                active = false,
                status = "FAILED",
                message = err.localizedMessage ?: "Cloud APK build failed",
                logs = _state.value.logs + "[ERROR] ${err.localizedMessage}"
            )
        }
    }

    suspend fun checkLatestBuildStatus(
        context: Context,
        appSlug: String = _state.value.appSlug,
        minTimestampMs: Long = 0L
    ): Result<CloudBuildState> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = VoiceSettingsStore.load(context)
            val token = settings.githubToken.trim()
            require(token.isNotBlank()) { "GitHub Token सेट नहीं है।" }
            val login = validateToken(token).getOrThrow()
            val fullRepo = normalizeRepo(login, settings.githubRepo)
            val (owner, repoName) = fullRepo.split("/", limit = 2)

            val runsJson = client.newCall(
                reqBuilder("https://api.github.com/repos/$owner/$repoName/actions/workflows/aura-apk-builder.yml/runs?per_page=5", token)
                    .get().build()
            ).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("Runs fetch (${resp.code}): ${raw.take(120)}")
                JSONObject(raw)
            }

            val arr = runsJson.optJSONArray("workflow_runs")
            if (arr == null || arr.length() == 0) {
                val idle = _state.value.copy(active = false, repoFullName = fullRepo, status = "IDLE", message = "अभी कोई बिल्ड रन नहीं मिला।")
                _state.value = idle
                return@runCatching idle
            }

            val runObj = arr.getJSONObject(0)
            val runId = runObj.getLong("id")
            val runUrl = runObj.optString("html_url")
            val ghStatus = runObj.optString("status") // queued, in_progress, completed
            val conclusion = runObj.optString("conclusion") // success, failure, cancelled

            var mappedStatus = when {
                ghStatus == "queued" -> "QUEUED"
                ghStatus == "in_progress" -> "IN_PROGRESS"
                ghStatus == "completed" && conclusion == "success" -> "SUCCESS"
                ghStatus == "completed" -> "FAILED"
                else -> "QUEUED"
            }

            var directApkUrl = ""
            var releaseApiUrl = ""
            var artifactApiUrl = ""
            if (mappedStatus == "SUCCESS") {
                val cleanSlug = AppStudioManager.sanitizeSlug(appSlug.ifBlank { "app" })
                // Try direct GitHub Release asset first
                runCatching {
                    client.newCall(
                        reqBuilder("https://api.github.com/repos/$owner/$repoName/releases/tags/build-$cleanSlug", token)
                            .get().build()
                    ).execute().use { rResp ->
                        if (rResp.isSuccessful) {
                            val assets = JSONObject(rResp.body?.string().orEmpty()).optJSONArray("assets")
                            if (assets != null && assets.length() > 0) {
                                val first = assets.getJSONObject(0)
                                directApkUrl = first.optString("browser_download_url")
                                releaseApiUrl = first.optString("url")
                            }
                        }
                    }
                }
                // Also capture artifact zip URL as fallback
                runCatching {
                    client.newCall(
                        reqBuilder("https://api.github.com/repos/$owner/$repoName/actions/runs/$runId/artifacts", token)
                            .get().build()
                    ).execute().use { aResp ->
                        if (aResp.isSuccessful) {
                            val artifacts = JSONObject(aResp.body?.string().orEmpty()).optJSONArray("artifacts")
                            if (artifacts != null && artifacts.length() > 0) {
                                artifactApiUrl = artifacts.getJSONObject(0).optString("archive_download_url")
                            }
                        }
                    }
                }
            }

            val msg = when (mappedStatus) {
                "QUEUED" -> "GitHub Runner कतार में है..."
                "IN_PROGRESS" -> "Cloud में Gradle APK कंपाइल हो रहा है..."
                "SUCCESS" -> if (directApkUrl.isNotBlank()) "APK तैयार है! नीचे डाउनलोड या ओपन करें।" else "बिल्ड सफल! Artifact/Run लिंक से डाउनलोड करें।"
                else -> "बिल्ड विफल रहा ($conclusion) — रन लॉग देखें।"
            }
            val updated = _state.value.copy(
                active = mappedStatus == "QUEUED" || mappedStatus == "IN_PROGRESS",
                repoFullName = fullRepo,
                status = mappedStatus,
                message = msg,
                runUrl = runUrl,
                directApkUrl = directApkUrl,
                releaseAssetApiUrl = releaseApiUrl,
                artifactApiUrl = artifactApiUrl,
                logs = (_state.value.logs + "[STATUS] #$runId → $ghStatus${if (conclusion.isNotBlank() && conclusion != "null") "/$conclusion" else ""}").distinct().takeLast(40)
            )
            _state.value = updated
            updated
        }
    }

    /** Downloads the built `.apk` (supports private repos via PAT!) into `Downloads/AURAProjects/`. */
    suspend fun downloadBuiltApk(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val st = _state.value
            val token = VoiceSettingsStore.load(context).githubToken.trim()
            val targetUrl = st.releaseAssetApiUrl.ifBlank { st.directApkUrl.ifBlank { st.artifactApiUrl } }
            require(targetUrl.isNotBlank()) { "डाउनलोड करने के लिए APK URL उपलब्ध नहीं है।" }

            val isZip = st.releaseAssetApiUrl.isBlank() && st.directApkUrl.isBlank()
            val ext = if (isZip) "zip" else "apk"
            val fileName = "${st.appSlug.ifBlank { "aura_app" }}-debug.$ext"
            val mime = if (isZip) "application/zip" else "application/vnd.android.package-archive"

            val req = Request.Builder()
                .url(targetUrl)
                .header("Authorization", "Bearer $token")
                .header("Accept", if (st.releaseAssetApiUrl.isNotBlank()) "application/octet-stream" else "application/vnd.github+json")
                .header("User-Agent", "AURA-AI-Android")
                .get()
                .build()

            var localCachePath = ""
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Download failed (${resp.code})")
                val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty download body")
                if (!isZip) {
                    val cacheDir = File(context.cacheDir, "apks").apply { mkdirs() }
                    val cacheApk = File(cacheDir, fileName)
                    cacheApk.writeBytes(bytes)
                    localCachePath = cacheApk.absolutePath
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AURAProjects")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("MediaStore URI नहीं बन सका।")
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                } else {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AURAProjects").apply { mkdirs() }
                    File(dir, fileName).writeBytes(bytes)
                }
            }
            val savedPath = "Downloads/AURAProjects/$fileName"
            _state.value = _state.value.copy(localApkPath = localCachePath)
            log("[SAVED] $savedPath ✓", message = "सेव हो गया: $savedPath")
            savedPath
        }
    }

    /** Launches Android's native PackageInstaller for the last downloaded cloud `.apk`. */
    fun installDownloadedApk(context: Context): Result<String> {
        val path = _state.value.localApkPath
        if (path.isBlank()) return Result.failure(IllegalStateException("पहले 'Download APK' दबाएँ।"))
        return com.voiceagent.os.core.update.AuraUpdateChecker.installApkFile(context, File(path))
    }

    private fun getDefaultBranch(owner: String, repo: String, token: String): String {
        return client.newCall(reqBuilder("https://api.github.com/repos/$owner/$repo", token).get().build())
            .execute().use { resp ->
                if (resp.isSuccessful) JSONObject(resp.body?.string().orEmpty()).optString("default_branch", "main").ifBlank { "main" }
                else "main"
            }
    }

    private fun putFileToGitHub(
        owner: String,
        repo: String,
        branch: String,
        path: String,
        bytes: ByteArray,
        commitMessage: String,
        token: String
    ): Result<Unit> = runCatching {
        val cleanPath = path.trimStart('/')
        val getUrl = "https://api.github.com/repos/$owner/$repo/contents/$cleanPath?ref=$branch"
        var existingSha: String? = null
        var existingContentB64: String? = null
        client.newCall(reqBuilder(getUrl, token).get().build()).execute().use { resp ->
            if (resp.isSuccessful) {
                val obj = JSONObject(resp.body?.string().orEmpty())
                existingSha = obj.optString("sha").takeIf { it.isNotBlank() }
                existingContentB64 = obj.optString("content").replace("\n", "").replace("\r", "")
            }
        }
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        if (existingContentB64 != null && existingContentB64 == b64) {
            return@runCatching
        }
        val body = JSONObject()
            .put("message", commitMessage)
            .put("content", b64)
            .put("branch", branch)
        if (existingSha != null) body.put("sha", existingSha)

        client.newCall(
            reqBuilder("https://api.github.com/repos/$owner/$repo/contents/$cleanPath", token)
                .put(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
        ).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("PUT $cleanPath (${resp.code}): ${raw.take(140)}")
            }
        }
    }
}
