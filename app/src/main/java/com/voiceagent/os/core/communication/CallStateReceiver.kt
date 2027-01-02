package com.voiceagent.os.core.communication

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.voiceagent.os.core.agent.ActivityCategory
import com.voiceagent.os.core.agent.ActivityLogStore
import com.voiceagent.os.core.study.StudyModeManager
import com.voiceagent.os.core.voice.VoiceSettingsStore
import java.util.Locale

class CallStateReceiver : BroadcastReceiver() {

    companion object {
        @Volatile
        var onIncomingCallAnnounce: ((String) -> Unit)? = null
        private var lastAnnouncedNumber: String? = null
        private var lastAnnouncedTime = 0L
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state != TelephonyManager.EXTRA_STATE_RINGING) {
            if (state == TelephonyManager.EXTRA_STATE_IDLE) {
                lastAnnouncedNumber = null
                StudyModeManager.restoreDndAfterCall(context)
            }
            return
        }

        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        val now = System.currentTimeMillis()
        if (number == lastAnnouncedNumber && now - lastAnnouncedTime < 8_000L) return
        lastAnnouncedNumber = number
        lastAnnouncedTime = now

        val callerName = resolveCallerName(context, number)
        val label = if (callerName.isNotBlank()) callerName else if (number.isNotBlank()) number else "Unknown Caller"
        ActivityLogStore.record(
            context = context,
            category = ActivityCategory.CALL,
            title = "Incoming Call",
            detail = "कॉल आ रही है: $label"
        )

        // Study Mode handling: quiet normal calls (+ optional SMS once/30 min),
        // but VIP contacts or 3 calls in a row break through and ring out loud.
        if (StudyModeManager.isActivelyStudying(context)) {
            val breakthrough = StudyModeManager.shouldBreakThroughCall(context, number) ||
                StudyModeManager.isVipName(context, callerName)
            if (breakthrough) {
                StudyModeManager.temporarilyAllowRing(context)
                ActivityLogStore.record(
                    context = context,
                    category = ActivityCategory.CALL,
                    title = "Study Mode Breakthrough",
                    detail = "Emergency/VIP कॉल की अनुमति दी गई: $label"
                )
            } else {
                if (StudyModeManager.canSendStudySms(context, number) &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
                ) {
                    val replyMsg = StudyModeManager.buildAutoReplyMessage(context)
                    runCatching {
                        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.getSystemService(SmsManager::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            SmsManager.getDefault()
                        }
                        val parts = smsManager.divideMessage(replyMsg)
                        if (parts.size > 1) {
                            smsManager.sendMultipartTextMessage(number, null, parts, null, null)
                        } else {
                            smsManager.sendTextMessage(number, null, replyMsg, null, null)
                        }
                        StudyModeManager.markStudySmsSent(number)
                        ActivityLogStore.record(
                            context = context,
                            category = ActivityCategory.CALL,
                            title = "Study Mode Auto-SMS",
                            detail = "$label को भेज दिया गया"
                        )
                    }
                }
                return
            }
        }

        // Driving Mode handling: quiet + SMS auto-reply (auto-expires after 60 min)
        val drivingPrefs = com.voiceagent.os.core.settings.AuraPreferencesStore.load(context)
        if (drivingPrefs.drivingModeEnabled) {
            if (com.voiceagent.os.core.settings.AuraPreferencesStore.canSendDrivingSms(context, number) &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
            ) {
                val replyMsg = com.voiceagent.os.core.settings.AuraPreferencesStore.buildDrivingReply(context)
                runCatching {
                    val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.getSystemService(SmsManager::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        SmsManager.getDefault()
                    }
                    val parts = smsManager.divideMessage(replyMsg)
                    if (parts.size > 1) {
                        smsManager.sendMultipartTextMessage(number, null, parts, null, null)
                    } else {
                        smsManager.sendTextMessage(number, null, replyMsg, null, null)
                    }
                    com.voiceagent.os.core.settings.AuraPreferencesStore.markDrivingSmsSent(number)
                    ActivityLogStore.record(
                        context = context,
                        category = ActivityCategory.CALL,
                        title = "Driving Mode Auto-SMS",
                        detail = "$label को ड्राइविंग रिप्लाई भेजा गया"
                    )
                }
            }
            return
        }

        val settings = VoiceSettingsStore.load(context)
        if (!settings.callAnnouncerEnabled) return

        val spoken = "कॉल आ रही है: $label"
        val listener = onIncomingCallAnnounce
        if (listener != null) {
            listener(spoken)
        } else {
            // Best-effort lightweight TTS announce if app is backgrounded
            val appCtx = context.applicationContext
            var ttsRef: TextToSpeech? = null
            ttsRef = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsRef?.language = Locale("hi", "IN")
                    ttsRef?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "call_announce_${now}")
                }
            }
        }
    }

    private fun resolveCallerName(context: Context, number: String): String {
        if (number.isBlank()) return ""
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return ""
        }
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
            }.orEmpty()
        }.getOrDefault("")
    }
}
