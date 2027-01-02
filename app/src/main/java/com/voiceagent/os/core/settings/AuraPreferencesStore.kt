package com.voiceagent.os.core.settings

import android.app.NotificationManager
import android.content.Context
import com.voiceagent.os.core.agent.UserProfileStore
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class AddressingStyle(val id: String, val label: String) {
    NEUTRAL("neutral", "Neutral"),
    MALE("male", "Male"),
    FEMALE("female", "Female");

    companion object {
        fun fromId(id: String): AddressingStyle = entries.firstOrNull { it.id == id } ?: NEUTRAL
    }
}

enum class MusicAppChoice(val id: String, val label: String, val packageName: String) {
    YT_MUSIC("yt_music", "YT Music", "com.google.android.apps.youtube.music"),
    SPOTIFY("spotify", "Spotify", "com.spotify.music"),
    YOUTUBE("youtube", "YouTube", "com.google.android.youtube");

    companion object {
        fun fromId(id: String): MusicAppChoice = entries.firstOrNull { it.id == id } ?: YT_MUSIC
    }
}

enum class CompanionTone(val id: String, val label: String, val desc: String) {
    PROFESSIONAL("professional", "Professional", "Clear, concise, task-focused replies"),
    FRIENDLY("friendly", "Friendly", "Casual, warm everyday assistant"),
    WARM("warm", "Warm", "Supportive and empathetic tone"),
    MENTOR("mentor", "Mentor", "Step-by-step guidance for learning");

    companion object {
        fun fromId(id: String): CompanionTone = entries.firstOrNull { it.id == id } ?: PROFESSIONAL
    }
}

data class AuraPreferences(
    // Profile
    val displayName: String = "",
    val addressingStyle: AddressingStyle = AddressingStyle.NEUTRAL,
    val localPhoneOptional: String = "",
    val defaultMusicApp: MusicAppChoice = MusicAppChoice.YT_MUSIC,
    val favoriteSong: String = "",
    val youtubeChannelHandle: String = "",
    val youtubeApiKey: String = "",
    // Assistant preferences
    val companionTone: CompanionTone = CompanionTone.PROFESSIONAL,
    val autoMemoryEnabled: Boolean = true,
    val reelsAutoScrollEnabled: Boolean = false,
    val spokenLanguageTag: String = "hi-IN",
    val backgroundUpdateCheck: Boolean = true,
    val batterySaverEnabled: Boolean = false,
    // Calls & Driving mode
    val speakerOnAnswer: Boolean = false,
    val speakerOnPlace: Boolean = false,
    val drivingModeEnabled: Boolean = false,
    val drivingModeStartedAt: Long = 0L,
    val drivingRemainingMin: Int = 0,
    val drivingSmsTemplate: String = DEFAULT_DRIVING_TEMPLATE,
    // App Lock
    val pinLockEnabled: Boolean = false
) {
    companion object {
        const val DEFAULT_DRIVING_TEMPLATE =
            "{name} is currently driving and cannot answer right now. They will call back shortly. - AURA AI (auto reply)"
    }
}

/**
 * Original local preferences store for AURA AI Settings Hub (Profile, Tone, Language,
 * Calls & Driving Mode, Battery Saver, 4-digit salted SHA-256 PIN Lock, and Local Backup).
 * Sensitive values (API keys, phone, PIN hash) are never included in exported backups.
 */
object AuraPreferencesStore {

    private const val PREFS = "aura_hub_prefs_v1"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_ADDRESSING = "addressing_style"
    private const val KEY_PHONE = "local_phone_opt"
    private const val KEY_MUSIC_APP = "music_app"
    private const val KEY_FAV_SONG = "fav_song"
    private const val KEY_YT_HANDLE = "yt_handle"
    private const val KEY_YT_API = "yt_api_key"

    private const val KEY_TONE = "companion_tone"
    private const val KEY_AUTO_MEMORY = "auto_memory"
    private const val KEY_REELS_SCROLL = "reels_auto_scroll"
    private const val KEY_LANG_TAG = "spoken_lang_tag"
    private const val KEY_BG_UPDATES = "bg_update_check"
    private const val KEY_BATTERY_SAVER = "battery_saver"

    private const val KEY_SPK_ANSWER = "speaker_on_answer"
    private const val KEY_SPK_PLACE = "speaker_on_place"
    private const val KEY_DRIVING_ON = "driving_mode_on"
    private const val KEY_DRIVING_START = "driving_mode_start"
    private const val KEY_DRIVING_SMS = "driving_sms_template"
    private const val KEY_DRIVING_DND_CHANGED = "driving_dnd_changed"
    private const val KEY_DRIVING_PREV_FILTER = "driving_prev_filter"

    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_HASH = "pin_hash"

    const val DRIVING_MAX_DURATION_MS = 60L * 60L * 1000L
    private const val DRIVING_SMS_COOLDOWN_MS = 30L * 60L * 1000L
    private val drivingSmsHistory = ConcurrentHashMap<String, Long>()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): AuraPreferences {
        val p = prefs(context)
        var drivingOn = p.getBoolean(KEY_DRIVING_ON, false)
        val drivingStart = p.getLong(KEY_DRIVING_START, 0L)
        var remMin = 0
        if (drivingOn) {
            val elapsed = System.currentTimeMillis() - drivingStart
            if (drivingStart <= 0L || elapsed >= DRIVING_MAX_DURATION_MS || elapsed < -5_000L) {
                setDrivingMode(context, false)
                drivingOn = false
            } else {
                remMin = (((DRIVING_MAX_DURATION_MS - elapsed) + 59_999L) / 60_000L).toInt().coerceIn(1, 60)
            }
        }
        val storedName = p.getString(KEY_DISPLAY_NAME, "").orEmpty()
        return AuraPreferences(
            displayName = storedName,
            addressingStyle = AddressingStyle.fromId(p.getString(KEY_ADDRESSING, AddressingStyle.NEUTRAL.id).orEmpty()),
            localPhoneOptional = p.getString(KEY_PHONE, "").orEmpty(),
            defaultMusicApp = MusicAppChoice.fromId(p.getString(KEY_MUSIC_APP, MusicAppChoice.YT_MUSIC.id).orEmpty()),
            favoriteSong = p.getString(KEY_FAV_SONG, "").orEmpty(),
            youtubeChannelHandle = p.getString(KEY_YT_HANDLE, "").orEmpty(),
            youtubeApiKey = p.getString(KEY_YT_API, "").orEmpty(),
            companionTone = CompanionTone.fromId(p.getString(KEY_TONE, CompanionTone.PROFESSIONAL.id).orEmpty()),
            autoMemoryEnabled = p.getBoolean(KEY_AUTO_MEMORY, true),
            reelsAutoScrollEnabled = p.getBoolean(KEY_REELS_SCROLL, false),
            spokenLanguageTag = p.getString(KEY_LANG_TAG, "hi-IN").orEmpty().ifBlank { "hi-IN" },
            backgroundUpdateCheck = p.getBoolean(KEY_BG_UPDATES, true),
            batterySaverEnabled = p.getBoolean(KEY_BATTERY_SAVER, false),
            speakerOnAnswer = p.getBoolean(KEY_SPK_ANSWER, false),
            speakerOnPlace = p.getBoolean(KEY_SPK_PLACE, false),
            drivingModeEnabled = drivingOn,
            drivingModeStartedAt = drivingStart,
            drivingRemainingMin = remMin,
            drivingSmsTemplate = p.getString(KEY_DRIVING_SMS, AuraPreferences.DEFAULT_DRIVING_TEMPLATE)
                .orEmpty().ifBlank { AuraPreferences.DEFAULT_DRIVING_TEMPLATE },
            pinLockEnabled = p.getString(KEY_PIN_HASH, "").orEmpty().isNotBlank()
        )
    }

    fun updateProfile(
        context: Context,
        displayName: String,
        addressingStyle: AddressingStyle,
        localPhoneOptional: String,
        defaultMusicApp: MusicAppChoice,
        favoriteSong: String,
        youtubeChannelHandle: String,
        youtubeApiKey: String
    ) {
        val cleanName = displayName.trim()
        prefs(context).edit()
            .putString(KEY_DISPLAY_NAME, cleanName)
            .putString(KEY_ADDRESSING, addressingStyle.id)
            .putString(KEY_PHONE, localPhoneOptional.trim())
            .putString(KEY_MUSIC_APP, defaultMusicApp.id)
            .putString(KEY_FAV_SONG, favoriteSong.trim())
            .putString(KEY_YT_HANDLE, youtubeChannelHandle.trim())
            .putString(KEY_YT_API, youtubeApiKey.trim())
            .apply()
        if (cleanName.isNotBlank()) {
            UserProfileStore.setActiveProfile(context, cleanName)
        }
    }

    fun setCompanionTone(context: Context, tone: CompanionTone) {
        prefs(context).edit().putString(KEY_TONE, tone.id).apply()
    }

    fun setAutoMemory(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_MEMORY, enabled).apply()
    }

    fun setReelsAutoScroll(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REELS_SCROLL, enabled).apply()
    }

    fun setSpokenLanguageTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_LANG_TAG, tag).apply()
    }

    fun setBackgroundUpdateCheck(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BG_UPDATES, enabled).apply()
    }

    fun setBatterySaver(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BATTERY_SAVER, enabled).apply()
    }

    fun setSpeakerPrefs(context: Context, onAnswer: Boolean, onPlace: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_SPK_ANSWER, onAnswer)
            .putBoolean(KEY_SPK_PLACE, onPlace)
            .apply()
    }

    fun setDrivingSmsTemplate(context: Context, template: String) {
        prefs(context).edit().putString(KEY_DRIVING_SMS, template.trim()).apply()
    }

    fun setDrivingMode(context: Context, enabled: Boolean) {
        val p = prefs(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (enabled) {
            drivingSmsHistory.clear()
            p.edit()
                .putBoolean(KEY_DRIVING_ON, true)
                .putLong(KEY_DRIVING_START, System.currentTimeMillis())
                .apply()
            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                runCatching {
                    if (!p.getBoolean(KEY_DRIVING_DND_CHANGED, false)) {
                        p.edit()
                            .putBoolean(KEY_DRIVING_DND_CHANGED, true)
                            .putInt(KEY_DRIVING_PREV_FILTER, nm.currentInterruptionFilter)
                            .apply()
                    }
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                }
            }
        } else {
            p.edit()
                .putBoolean(KEY_DRIVING_ON, false)
                .putLong(KEY_DRIVING_START, 0L)
                .apply()
            if (nm != null && nm.isNotificationPolicyAccessGranted && p.getBoolean(KEY_DRIVING_DND_CHANGED, false)) {
                runCatching {
                    val prev = p.getInt(KEY_DRIVING_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
                    nm.setInterruptionFilter(prev)
                }
                p.edit().putBoolean(KEY_DRIVING_DND_CHANGED, false).apply()
            }
        }
    }

    fun resolveUserName(context: Context): String {
        val prefName = prefs(context).getString(KEY_DISPLAY_NAME, "").orEmpty().trim()
        if (prefName.isNotBlank()) return prefName
        val profile = UserProfileStore.getActiveProfile(context).trim()
        return if (profile.isBlank() || profile.equals("Default", ignoreCase = true)) "Friend" else profile
    }

    fun buildDrivingReply(context: Context, overrideTemplate: String? = null): String {
        val tpl = (overrideTemplate ?: prefs(context).getString(KEY_DRIVING_SMS, AuraPreferences.DEFAULT_DRIVING_TEMPLATE))
            .orEmpty().trim().ifBlank { AuraPreferences.DEFAULT_DRIVING_TEMPLATE }
        return tpl.replace("{name}", resolveUserName(context), ignoreCase = true)
    }

    fun canSendDrivingSms(context: Context, number: String): Boolean {
        val st = load(context)
        if (!st.drivingModeEnabled) return false
        val digits = number.filter { it.isDigit() }.let { if (it.length > 10) it.takeLast(10) else it }
        if (digits.isBlank()) return false
        val last = drivingSmsHistory[digits] ?: 0L
        return (System.currentTimeMillis() - last) >= DRIVING_SMS_COOLDOWN_MS
    }

    fun markDrivingSmsSent(number: String) {
        val digits = number.filter { it.isDigit() }.let { if (it.length > 10) it.takeLast(10) else it }
        if (digits.isNotBlank()) drivingSmsHistory[digits] = System.currentTimeMillis()
    }

    // --- 4-Digit Salted SHA-256 App Lock PIN ---
    private fun hashPin(pin: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest("AURA-PIN-v1|$saltHex|$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun setPin(context: Context, pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(8).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        prefs(context).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hashPin(pin, salt))
            .apply()
        return true
    }

    fun clearPin(context: Context) {
        prefs(context).edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
    }

    fun verifyPin(context: Context, candidate: String): Boolean {
        val p = prefs(context)
        val salt = p.getString(KEY_PIN_SALT, "").orEmpty()
        val stored = p.getString(KEY_PIN_HASH, "").orEmpty()
        if (stored.isBlank()) return true
        return hashPin(candidate, salt) == stored
    }

    // --- Safe Local JSON Backup / Restore (excludes API keys, phone & PIN hash!) ---
    fun exportSafeBackupJson(context: Context): String {
        val st = load(context)
        return JSONObject().apply {
            put("app", "AURA AI")
            put("format", 1)
            put("displayName", st.displayName)
            put("addressingStyle", st.addressingStyle.id)
            put("defaultMusicApp", st.defaultMusicApp.id)
            put("favoriteSong", st.favoriteSong)
            put("youtubeChannelHandle", st.youtubeChannelHandle)
            put("companionTone", st.companionTone.id)
            put("autoMemoryEnabled", st.autoMemoryEnabled)
            put("spokenLanguageTag", st.spokenLanguageTag)
            put("backgroundUpdateCheck", st.backgroundUpdateCheck)
            put("batterySaverEnabled", st.batterySaverEnabled)
            put("speakerOnAnswer", st.speakerOnAnswer)
            put("speakerOnPlace", st.speakerOnPlace)
            put("drivingSmsTemplate", st.drivingSmsTemplate)
        }.toString(2)
    }

    fun importSafeBackupJson(context: Context, rawJson: String): Result<String> = runCatching {
        val obj = JSONObject(rawJson.trim())
        require(obj.optString("app") == "AURA AI") { "Valid AURA AI backup JSON नहीं है।" }
        val p = prefs(context)
        p.edit().apply {
            if (obj.has("displayName")) putString(KEY_DISPLAY_NAME, obj.optString("displayName").trim())
            if (obj.has("addressingStyle")) putString(KEY_ADDRESSING, obj.optString("addressingStyle"))
            if (obj.has("defaultMusicApp")) putString(KEY_MUSIC_APP, obj.optString("defaultMusicApp"))
            if (obj.has("favoriteSong")) putString(KEY_FAV_SONG, obj.optString("favoriteSong").trim())
            if (obj.has("youtubeChannelHandle")) putString(KEY_YT_HANDLE, obj.optString("youtubeChannelHandle").trim())
            if (obj.has("companionTone")) putString(KEY_TONE, obj.optString("companionTone"))
            if (obj.has("autoMemoryEnabled")) putBoolean(KEY_AUTO_MEMORY, obj.optBoolean("autoMemoryEnabled"))
            if (obj.has("spokenLanguageTag")) putString(KEY_LANG_TAG, obj.optString("spokenLanguageTag"))
            if (obj.has("backgroundUpdateCheck")) putBoolean(KEY_BG_UPDATES, obj.optBoolean("backgroundUpdateCheck"))
            if (obj.has("batterySaverEnabled")) putBoolean(KEY_BATTERY_SAVER, obj.optBoolean("batterySaverEnabled"))
            if (obj.has("speakerOnAnswer")) putBoolean(KEY_SPK_ANSWER, obj.optBoolean("speakerOnAnswer"))
            if (obj.has("speakerOnPlace")) putBoolean(KEY_SPK_PLACE, obj.optBoolean("speakerOnPlace"))
            if (obj.has("drivingSmsTemplate")) putString(KEY_DRIVING_SMS, obj.optString("drivingSmsTemplate").trim())
        }.apply()
        val name = obj.optString("displayName").trim()
        if (name.isNotBlank()) UserProfileStore.setActiveProfile(context, name)
        "बैकअप सफलतापूर्वक रीस्टोर हो गया (API Keys व PIN सुरक्षित रूप से अपरिवर्तित रखे गए)।"
    }
}
