package com.voiceagent.os.core.termux

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.content.ContentValues
import androidx.core.content.ContextCompat
import com.voiceagent.os.core.studio.AppStudioManager
import java.io.File

object TermuxBridge {
    const val TERMUX_PACKAGE = "com.termux"
    const val TERMUX_PERMISSION = "com.termux.permission.RUN_COMMAND"
    private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val SERVICE_CLASS = "com.termux.app.RunCommandService"

    val TERMUX_SETUP_SCRIPT = """
        #!/data/data/com.termux/files/usr/bin/bash
        pkg update -y && pkg upgrade -y
        pkg install -y python openjdk-17 kotlin gradle git nodejs curl
        termux-setup-storage
        mkdir -p ~/.termux ~/AURAProjects
        grep -q "allow-external-apps" ~/.termux/termux.properties 2>/dev/null || echo "allow-external-apps = true" >> ~/.termux/termux.properties
        termux-reload-settings
        echo "✅ AURA AI Termux Dev Kit ready! (Python, Java 17, Kotlin, Gradle, Node.js)"
    """.trimIndent()

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun hasRunPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, TERMUX_PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun openTermux(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun recommendedRunCommand(projectType: String, slug: String): String {
        val dir = "~/storage/downloads/AURAProjects/$slug"
        return when (projectType.lowercase()) {
            "python" -> "cd $dir && (test -f requirements.txt && pip install -r requirements.txt || true) && python3 main.py"
            "java" -> "cd $dir && javac *.java && java Main"
            "kotlin" -> "cd $dir && (test -f build.gradle.kts && gradle assembleDebug || (kotlinc Main.kt -include-runtime -d app.jar && java -jar app.jar))"
            "kotlin_android" -> "cd $dir && ls -la && echo 'Open in Android Studio or run gradle assembleDebug with Android SDK'"
            else -> "cd $dir && python3 -m http.server 8080"
        }
    }

    /**
     * Dispatches a command to Termux via official RUN_COMMAND intent.
     * Falls back cleanly by copying the command & opening Termux if permission or external-apps isn't enabled.
     */
    fun runCommand(
        context: Context,
        command: String,
        workDir: String = "/data/data/com.termux/files/home",
        background: Boolean = false
    ): Result<String> {
        if (!isInstalled(context)) {
            copyToClipboard(context, "AURA Termux Command", command)
            return Result.failure(
                IllegalStateException("Termux इंस्टॉल नहीं है (F-Droid से Termux इंस्टॉल करें)। कमांड क्लिपबोर्ड पर कॉपी कर दिया गया है।")
            )
        }

        val intent = Intent(ACTION_RUN_COMMAND).apply {
            setClassName(TERMUX_PACKAGE, SERVICE_CLASS)
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", command))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", workDir)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", background)
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        }

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && background) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            "Termux में कमांड चलाया गया: ${command.take(100)}"
        }.recoverCatching { err ->
            copyToClipboard(context, "AURA Termux Command", command)
            openTermux(context)
            throw IllegalStateException(
                "कमांड कॉपी करके Termux खोल दिया गया है (सीधे चलाने के लिए Termux में `allow-external-apps = true` चालू करें)। [${err.javaClass.simpleName}]"
            )
        }
    }

    /**
     * Exports every file of a generated workspace into `Downloads/AURAProjects/<slug>/`
     * using scoped MediaStore on Android 10+ so Termux can access it without special storage hacks.
     */
    fun exportProjectToDownloads(context: Context, slug: String, projectType: String): Result<String> = runCatching {
        val cleanSlug = AppStudioManager.sanitizeSlug(slug)
        val files = AppStudioManager.listProjectFiles(context, cleanSlug)
        if (files.isEmpty()) throw IllegalStateException("प्रोजेक्ट '$cleanSlug' खाली है।")

        val helperScript = "#!/data/data/com.termux/files/usr/bin/bash\n${recommendedRunCommand(projectType, cleanSlug)}\n"
        var written = 0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            for (relPath in files + "run_in_termux.sh") {
                val content = if (relPath == "run_in_termux.sh") helperScript
                else AppStudioManager.readProjectFile(context, cleanSlug, relPath) ?: continue
                val subDir = relPath.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "/$it" }
                val fileName = relPath.substringAfterLast('/')
                val relLocation = "${Environment.DIRECTORY_DOWNLOADS}/AURAProjects/$cleanSlug$subDir"

                val cv = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, relLocation)
                }
                val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                    ?: continue
                resolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                written++
            }
        } else {
            @Suppress("DEPRECATION")
            val outRoot = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "AURAProjects/$cleanSlug"
            ).apply { mkdirs() }
            for (relPath in files) {
                val content = AppStudioManager.readProjectFile(context, cleanSlug, relPath) ?: continue
                val dst = File(outRoot, relPath)
                dst.parentFile?.mkdirs()
                dst.writeText(content)
                written++
            }
            File(outRoot, "run_in_termux.sh").writeText(helperScript)
            written++
        }

        val cmd = recommendedRunCommand(projectType, cleanSlug)
        copyToClipboard(context, "Termux Run", cmd)
        "Exported $written file(s) → Downloads/AURAProjects/$cleanSlug/ (Run कमांड कॉपी हो गया!)"
    }
}
