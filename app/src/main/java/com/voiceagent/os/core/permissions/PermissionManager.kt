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
        description = "कॉल लगाने, आने वाली कॉल बोलकर बताने, SMS पढ़ने/भेजने और कॉन्टैक्ट्स खोजने के लिए",
        permissions = listOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS
        )
    ),
    CAMERA_MEDIA(
        title = "कैमरा और टॉर्च",
        description = "कैमरा और फ्लैशलाइट कंट्रोल करने के लिए",
        permissions = listOf(Manifest.permission.CAMERA)
    ),
    LOCATION_CONNECTIVITY(
        title = "लोकेशन और ब्लूटूथ",
        description = "नेविगेशन, मौसम और ब्लूटूथ डिवाइस कंट्रोल के लिए",
        permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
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
        description = "किसी भी ऐप के ऊपर AURA बबल दिखाने के लिए"
    ),
    ACCESSIBILITY(
        title = "Accessibility Service (ऑटोमेशन)",
        description = "स्क्रीन पढ़ने और दूसरे ऐप्स में ऑटोमेशन करने के लिए"
    ),
    NOTIFICATION_LISTENER(
        title = "Notification Reader (नोटिफिकेशन)",
        description = "नए मैसेज और अलर्ट पढ़कर सुनाने के लिए"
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
            SpecialPermission.ACCESSIBILITY -> isAccessibilityEnabled(context)
            SpecialPermission.NOTIFICATION_LISTENER -> isNotificationListenerEnabled(context)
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
            SpecialPermission.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SpecialPermission.NOTIFICATION_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        if (com.voiceagent.os.core.accessibility.AgentAccessibilityService.instance != null) {
            return true
        }
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(context.packageName)
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        if (com.voiceagent.os.core.notifications.AuraNotificationListener.isConnected) {
            return true
        }
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return flat.contains(context.packageName)
    }
}
