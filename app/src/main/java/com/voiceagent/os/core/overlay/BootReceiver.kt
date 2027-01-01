package com.voiceagent.os.core.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.voiceagent.os.core.voice.VoiceSettingsStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val settings = VoiceSettingsStore.load(context)
            if (settings.autoStartOnBoot) {
                FloatingOverlayService.start(context)
            }
        }
    }
}
