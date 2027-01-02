package com.voiceagent.os.core.notifications

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.voiceagent.os.core.agent.ActivityCategory
import com.voiceagent.os.core.agent.ActivityLogStore
import com.voiceagent.os.core.voice.VoiceSettingsStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class CapturedNotification(
    val app: String,
    val title: String,
    val text: String,
    val time: String,
    val packageName: String = "",
    val autoReplied: Boolean = false
)

class AuraNotificationListener : NotificationListenerService() {

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set

        private val recent = CopyOnWriteArrayList<CapturedNotification>()
        private val lastAutoReplyAt = ConcurrentHashMap<String, Long>()
        private const val AUTO_REPLY_COOLDOWN_MS = 60_000L

        private val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b"
        )

        fun getRecent(limit: Int = 10): List<CapturedNotification> = recent.take(limit)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
    }

    override fun onListenerDisconnected() {
        isConnected = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        val notif = sbn.notification ?: return
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(sbn.packageName)

        var didAutoReply = false
        val settings = VoiceSettingsStore.load(applicationContext)
        val isWhatsApp = sbn.packageName in WHATSAPP_PACKAGES
        val isGroupChat = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) ||
            !extras.getString(Notification.EXTRA_CONVERSATION_TITLE).isNullOrBlank() ||
            title.contains(": ") && title.contains("(")

        if (isWhatsApp && !isGroupChat &&
            com.voiceagent.os.core.study.StudyModeManager.isActivelyStudying(applicationContext)
        ) {
            val senderKey = "${sbn.packageName}:${title.lowercase()}"
            if (com.voiceagent.os.core.study.StudyModeManager.canSendStudyWhatsAppReply(applicationContext, senderKey, title)) {
                val studyReply = com.voiceagent.os.core.study.StudyModeManager.buildAutoReplyMessage(applicationContext)
                didAutoReply = sendRemoteInputReply(notif, studyReply)
            }
        } else if (settings.autoReplyEnabled &&
            isWhatsApp &&
            settings.autoReplyMessage.isNotBlank()
        ) {
            val senderKey = "${sbn.packageName}:${title.lowercase()}"
            val now = System.currentTimeMillis()
            val prev = lastAutoReplyAt[senderKey] ?: 0L
            if (now - prev > AUTO_REPLY_COOLDOWN_MS) {
                didAutoReply = sendRemoteInputReply(notif, settings.autoReplyMessage)
                if (didAutoReply) {
                    lastAutoReplyAt[senderKey] = now
                }
            }
        }

        val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(sbn.postTime))
        recent.add(0, CapturedNotification(appLabel, title, text, time, sbn.packageName, didAutoReply))
        while (recent.size > 30) {
            recent.removeAt(recent.size - 1)
        }

        ActivityLogStore.record(
            context = applicationContext,
            category = ActivityCategory.NOTIF,
            title = if (didAutoReply) "$appLabel (Auto-Replied)" else appLabel,
            detail = "$title: ${text.take(120)}"
        )
    }

    private fun sendRemoteInputReply(notification: Notification, replyText: String): Boolean {
        val actions = notification.actions ?: return false
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            val textInput = remoteInputs.firstOrNull { it.allowFreeFormInput } ?: continue
            return runCatching {
                val replyIntent = Intent()
                val bundle = Bundle().apply {
                    putCharSequence(textInput.resultKey, replyText)
                }
                RemoteInput.addResultsToIntent(remoteInputs, replyIntent, bundle)
                action.actionIntent.send(applicationContext, 0, replyIntent)
                true
            }.getOrDefault(false)
        }
        return false
    }
}
