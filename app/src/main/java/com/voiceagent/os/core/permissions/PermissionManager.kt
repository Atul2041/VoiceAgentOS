package com.voiceagent.os.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class PermissionGroup(
    val title: String,
    val description: String,
    val permissions: List<String>
) {
    VOICE(
        title = "आवाज़ और माइक्रोफ़ोन (Voice)",
        description = "बोलने और सुनने के लिए ज़रूरी",
        permissions = listOf(Manifest.permission.RECORD_AUDIO)
    ),
    COMMUNICATION(
        title = "कॉल, SMS और कॉन्टैक्ट्स",
        description = "कॉल लगाने, मैसेज भेजने और नंबर खोजने के लिए",
        permissions = listOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS
        )
    ),
    CAMERA_MEDIA(
        title = "कैमरा और मीडिया",
        description = "फ़ोटो, वीडियो, टॉर्च और फ़ाइलें एक्सेस करने के लिए",
        permissions = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
    ),
    LOCATION_CONNECTIVITY(
        title = "लोकेशन और ब्लूटूथ",
        description = "नेविगेशन, मौसम और ब्लूटूथ डिवाइस कंट्रोल के लिए",
        permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }
    ),
    CALENDAR_NOTIFICATIONS(
        title = "कैलेंडर और नोटिफिकेशन",
        description = "रिमाइंडर, इवेंट्स और अलर्ट के लिए",
        permissions = buildList {
            add(Manifest.permission.READ_CALENDAR)
            add(Manifest.permission.WRITE_CALENDAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    )
}

enum class SpecialPermission(
    val title: String,
    val description: String
) {
    OVERLAY(
        title = "Floating Overlay (स्क्रीन के ऊपर)",
        description = "किसी भी ऐप के ऊपर Voice Orb दिखाने के लिए"
    ),
    WRITE_SETTINGS(
        title = "System Settings (ब्राइटनेस / साउंड)",
        description = "सिस्टम ब्राइटनेस और रिंगटोन सेटिंग बदलने के लिए"
    ),
    ACCESSIBILITY(
        title = "Accessibility Service (ऑटोमेशन)",
        description = "Phase 5 में दूसरे ऐप्स में टैप और टाइप करने के लिए"
    )
}

data class PermissionSnapshot(
    val runtimeGroups: Map<PermissionGroup, Boolean>,
    val specialPermissions: Map<SpecialPermission, Boolean>,
    val grantedCount: Int,
    val totalCount: Int
)

object PermissionManager {

    fun getAllRuntimePermissions(): List<String> =
        PermissionGroup.entries.flatMap { it.permissions }.distinct()

    fun isGroupGranted(context: Context, group: PermissionGroup): Boolean =
        group.permissions.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

    fun isSpecialGranted(context: Context, special: SpecialPermission): Boolean =
        when (special) {
            SpecialPermission.OVERLAY -> Settings.canDrawOverlays(context)
            SpecialPermission.WRITE_SETTINGS -> Settings.System.canWrite(context)
            SpecialPermission.ACCESSIBILITY -> isAccessibilityEnabled(context)
        }

    fun getSnapshot(context: Context): PermissionSnapshot {
        val runtime = PermissionGroup.entries.associateWith { isGroupGranted(context, it) }
        val special = SpecialPermission.entries.associateWith { isSpecialGranted(context, it) }
        val granted = runtime.values.count { it } + special.values.count { it }
        val total = runtime.size + special.size
        return PermissionSnapshot(
            runtimeGroups = runtime,
            specialPermissions = special,
            grantedCount = granted,
            totalCount = total
        )
    }

    fun openSpecialPermissionSettings(context: Context, special: SpecialPermission) {
        val intent = when (special) {
            SpecialPermission.OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            SpecialPermission.WRITE_SETTINGS -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            SpecialPermission.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(context.packageName)
    }
}
