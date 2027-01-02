package com.voiceagent.os.core.study

import android.app.NotificationManager
import android.content.Context
import com.voiceagent.os.core.agent.UserProfileStore
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class StudyBreakPreset(val id: String, val label: String, val studyMin: Int, val breakMin: Int) {
    NONE("none", "No breaks", 0, 0),
    P25_5("25_5", "25 min study, 5 min break", 25, 5),
    P50_10("50_10", "50 min study, 10 min break", 50, 10);

    companion object {
        fun fromId(id: String): StudyBreakPreset = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class StudyContact(
    val name: String,
    val phone: String
)

data class StudyDayStat(
    val dayKey: String,
    val label: String,
    val minutes: Int
)

data class StudyModeState(
    val durationMin: Int = 60,
    val breakPreset: StudyBreakPreset = StudyBreakPreset.NONE,
    val dailyGoalMin: Int = 120,
    val smsAutoReplyEnabled: Boolean = true,
    val whatsAppAutoReplyEnabled: Boolean = false,
    val customLine: String = DEFAULT_CUSTOM_LINE,
    val vipContacts: List<StudyContact> = emptyList(),
    val blockedApps: Set<String> = emptySet(),
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isBreakPhase: Boolean = false,
    val remainingSec: Int = 0,
    val phaseRemainingSec: Int = 0,
    val totalSessionSec: Int = 3600,
    val todayMinutes: Int = 0,
    val weekStats: List<StudyDayStat> = emptyList(),
    val previewSms: String = ""
) {
    companion object {
        const val DEFAULT_CUSTOM_LINE = "{name} abhi padhai kar rahe hain, disturb na karein."
    }
}

/**
 * Manages AURA AI Study Mode sessions, Pomodoro break cycles, 7-day study history,
 * DND silencing, emergency 3-calls-in-a-row breakthrough, VIP contacts, SMS/WhatsApp
 * auto-reply text & cooldowns, and distracting app blocking.
 */
object StudyModeManager {

    private const val PREFS = "aura_study_mode"
    private const val KEY_DURATION = "duration_min"
    private const val KEY_BREAK = "break_preset"
    private const val KEY_GOAL = "daily_goal_min"
    private const val KEY_SMS = "sms_reply"
    private const val KEY_WHATSAPP = "wa_reply"
    private const val KEY_LINE = "custom_line"
    private const val KEY_VIPS = "vip_contacts_json"
    private const val KEY_BLOCKED = "blocked_apps"
    private const val KEY_RUNNING = "is_running"
    private const val KEY_PAUSED = "is_paused"
    private const val KEY_START_WALL = "start_wall"
    private const val KEY_ELAPSED_STUDY_MS = "elapsed_study_ms"
    private const val KEY_LAST_TICK_WALL = "last_tick_wall"
    private const val KEY_TOTAL_SEC = "total_sec"
    private const val KEY_STATS_JSON = "daily_stats_json"
    private const val KEY_DND_CHANGED = "dnd_changed"
    private const val KEY_PREV_FILTER = "prev_interruption_filter"
    private const val KEY_LOGGED_SESSION_MIN = "logged_session_min"

    const val CALL_COOLDOWN_MS = 30L * 60L * 1000L
    const val REPEAT_CALL_WINDOW_MS = 10L * 60L * 1000L
    const val REPEAT_CALL_THRESHOLD = 3
    private const val EMERGENCY_LINE = "Emergency ho to lagatar 3 baar call karein, 3rd call lag jayegi. - AURA AI (auto reply)"

    private val smsReplyTimestamps = ConcurrentHashMap<String, Long>()
    private val waRepliedChats = ConcurrentHashMap.newKeySet<String>()
    private val recentCallTimestamps = ConcurrentHashMap<String, MutableList<Long>>()
    @Volatile
    var emergencyBreakthroughActive: Boolean = false

    val DURATION_OPTIONS = listOf(25, 45, 60, 90, 120, 180)
    val GOAL_OPTIONS = listOf(60, 120, 180, 240, 360)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun dayKey(offsetDays: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun dayLabel(offsetDays: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return SimpleDateFormat("EEEEE", Locale.US).format(cal.time)
    }

    fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    fun buildAutoReplyMessage(context: Context, customLineOverride: String? = null): String {
        val rawName = UserProfileStore.getActiveProfile(context).trim()
        val displayName = if (rawName.isBlank() || rawName.equals("Default", ignoreCase = true)) "Boss" else rawName
        val lineTemplate = (customLineOverride ?: prefs(context).getString(KEY_LINE, StudyModeState.DEFAULT_CUSTOM_LINE))
            .orEmpty().trim().ifBlank { StudyModeState.DEFAULT_CUSTOM_LINE }
        val resolved = lineTemplate.replace("{name}", displayName, ignoreCase = true).trim()
        return "$resolved $EMERGENCY_LINE"
    }

    private fun readVipContacts(context: Context): List<StudyContact> {
        val raw = prefs(context).getString(KEY_VIPS, "[]").orEmpty()
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                val phone = obj.optString("phone").trim()
                if (phone.isNotBlank()) add(StudyContact(name.ifBlank { phone }, phone))
            }
        }
    }

    private fun saveVipContacts(context: Context, list: List<StudyContact>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("name", it.name)
                put("phone", it.phone)
            })
        }
        prefs(context).edit().putString(KEY_VIPS, arr.toString()).apply()
    }

    private fun readStatsMap(context: Context): MutableMap<String, Int> {
        val raw = prefs(context).getString(KEY_STATS_JSON, "{}").orEmpty()
        val obj = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val map = mutableMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optInt(k, 0).coerceAtLeast(0)
        }
        return map
    }

    private fun addTodayMinutes(context: Context, deltaMin: Int) {
        if (deltaMin <= 0) return
        val map = readStatsMap(context)
        val today = dayKey(0)
        map[today] = (map[today] ?: 0) + deltaMin
        // Keep last 30 days only
        val cutoff = dayKey(-30)
        val pruned = JSONObject()
        map.entries.filter { it.key >= cutoff }.forEach { (k, v) -> pruned.put(k, v) }
        prefs(context).edit().putString(KEY_STATS_JSON, pruned.toString()).apply()
    }

    fun getState(context: Context): StudyModeState {
        val p = prefs(context)
        val durationMin = p.getInt(KEY_DURATION, 60)
        val breakPreset = StudyBreakPreset.fromId(p.getString(KEY_BREAK, StudyBreakPreset.NONE.id).orEmpty())
        val goalMin = p.getInt(KEY_GOAL, 120)
        val smsEnabled = p.getBoolean(KEY_SMS, true)
        val waEnabled = p.getBoolean(KEY_WHATSAPP, false)
        val customLine = p.getString(KEY_LINE, StudyModeState.DEFAULT_CUSTOM_LINE)
            .orEmpty().ifBlank { StudyModeState.DEFAULT_CUSTOM_LINE }
        val vips = readVipContacts(context)
        val blocked = p.getStringSet(KEY_BLOCKED, emptySet()).orEmpty().toSet()

        var isRunning = p.getBoolean(KEY_RUNNING, false)
        val isPaused = p.getBoolean(KEY_PAUSED, false)
        var elapsedMs = p.getLong(KEY_ELAPSED_STUDY_MS, 0L)
        val lastTick = p.getLong(KEY_LAST_TICK_WALL, 0L)
        val totalSec = p.getInt(KEY_TOTAL_SEC, durationMin * 60).coerceAtLeast(60)
        val totalMs = totalSec * 1000L

        if (isRunning && !isPaused && lastTick > 0L) {
            val now = System.currentTimeMillis()
            if (now > lastTick) {
                elapsedMs += (now - lastTick)
                val loggedMin = p.getInt(KEY_LOGGED_SESSION_MIN, 0)
                val studyOnlyMin = computeActiveStudyMinutes(elapsedMs.coerceAtMost(totalMs), breakPreset)
                if (studyOnlyMin > loggedMin) {
                    addTodayMinutes(context, studyOnlyMin - loggedMin)
                    p.edit().putInt(KEY_LOGGED_SESSION_MIN, studyOnlyMin).apply()
                }
                if (elapsedMs >= totalMs) {
                    stopSession(context, completed = true)
                    isRunning = false
                    elapsedMs = 0L
                } else {
                    p.edit()
                        .putLong(KEY_ELAPSED_STUDY_MS, elapsedMs)
                        .putLong(KEY_LAST_TICK_WALL, now)
                        .apply()
                }
            }
        }

        val remainingSec = if (isRunning) {
            ((totalMs - elapsedMs).coerceAtLeast(0L) / 1000L).toInt()
        } else 0

        val (isBreak, phaseRemSec) = if (isRunning) {
            computePhase(elapsedMs, breakPreset, remainingSec)
        } else {
            false to 0
        }

        val statsMap = readStatsMap(context)
        val week = (-6..0).map { offset ->
            val key = dayKey(offset)
            StudyDayStat(key, dayLabel(offset), statsMap[key] ?: 0)
        }

        return StudyModeState(
            durationMin = durationMin,
            breakPreset = breakPreset,
            dailyGoalMin = goalMin,
            smsAutoReplyEnabled = smsEnabled,
            whatsAppAutoReplyEnabled = waEnabled,
            customLine = customLine,
            vipContacts = vips,
            blockedApps = blocked,
            isRunning = isRunning,
            isPaused = isPaused,
            isBreakPhase = isBreak,
            remainingSec = remainingSec,
            phaseRemainingSec = phaseRemSec,
            totalSessionSec = totalSec,
            todayMinutes = statsMap[dayKey(0)] ?: 0,
            weekStats = week,
            previewSms = buildAutoReplyMessage(context, customLine)
        )
    }

    private fun computePhase(elapsedMs: Long, preset: StudyBreakPreset, fallbackRemSec: Int): Pair<Boolean, Int> {
        if (preset == StudyBreakPreset.NONE) return false to fallbackRemSec
        val studyMs = preset.studyMin * 60_000L
        val breakMs = preset.breakMin * 60_000L
        val cycleMs = studyMs + breakMs
        val pos = elapsedMs % cycleMs
        return if (pos < studyMs) {
            val phaseRem = (((studyMs - pos) + 999L) / 1000L).toInt()
            false to phaseRem.coerceAtMost(fallbackRemSec)
        } else {
            val phaseRem = (((cycleMs - pos) + 999L) / 1000L).toInt()
            true to phaseRem.coerceAtMost(fallbackRemSec)
        }
    }

    private fun computeActiveStudyMinutes(elapsedMs: Long, preset: StudyBreakPreset): Int {
        if (elapsedMs <= 0L) return 0
        if (preset == StudyBreakPreset.NONE) return (elapsedMs / 60_000L).toInt()
        val studyMs = preset.studyMin * 60_000L
        val breakMs = preset.breakMin * 60_000L
        val cycleMs = studyMs + breakMs
        val fullCycles = elapsedMs / cycleMs
        val rem = elapsedMs % cycleMs
        val activeMs = fullCycles * studyMs + minOf(rem, studyMs)
        return (activeMs / 60_000L).toInt()
    }

    fun isActivelyStudying(context: Context): Boolean {
        val st = getState(context)
        return st.isRunning && !st.isPaused && !st.isBreakPhase
    }

    fun setDuration(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_DURATION, minutes.coerceIn(5, 360)).apply()
    }

    fun setBreakPreset(context: Context, preset: StudyBreakPreset) {
        prefs(context).edit().putString(KEY_BREAK, preset.id).apply()
    }

    fun setDailyGoal(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_GOAL, minutes.coerceIn(15, 720)).apply()
    }

    fun setSmsAutoReply(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SMS, enabled).apply()
    }

    fun setWhatsAppAutoReply(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WHATSAPP, enabled).apply()
    }

    fun setCustomLine(context: Context, text: String) {
        prefs(context).edit().putString(KEY_LINE, text).apply()
    }

    fun addVipContact(context: Context, name: String, phone: String) {
        val norm = normalizePhone(phone)
        if (norm.isBlank()) return
        val current = readVipContacts(context).toMutableList()
        if (current.none { normalizePhone(it.phone) == norm }) {
            current.add(StudyContact(name.ifBlank { phone }, phone.trim()))
            saveVipContacts(context, current)
        }
    }

    fun removeVipContact(context: Context, phone: String) {
        val norm = normalizePhone(phone)
        val filtered = readVipContacts(context).filterNot { normalizePhone(it.phone) == norm }
        saveVipContacts(context, filtered)
    }

    fun isVipNumber(context: Context, number: String): Boolean {
        val norm = normalizePhone(number)
        if (norm.isBlank()) return false
        return readVipContacts(context).any { normalizePhone(it.phone) == norm }
    }

    fun isVipName(context: Context, name: String): Boolean {
        val clean = name.trim().lowercase(Locale.getDefault())
        if (clean.isBlank()) return false
        return readVipContacts(context).any {
            val vn = it.name.trim().lowercase(Locale.getDefault())
            vn.isNotBlank() && (clean == vn || clean.contains(vn))
        }
    }

    fun setBlockedApps(context: Context, packages: Set<String>) {
        prefs(context).edit().putStringSet(KEY_BLOCKED, HashSet(packages)).apply()
    }

    fun startSession(context: Context): StudyModeState {
        val p = prefs(context)
        val durationMin = p.getInt(KEY_DURATION, 60)
        val now = System.currentTimeMillis()
        smsReplyTimestamps.clear()
        waRepliedChats.clear()
        recentCallTimestamps.clear()
        emergencyBreakthroughActive = false
        p.edit()
            .putBoolean(KEY_RUNNING, true)
            .putBoolean(KEY_PAUSED, false)
            .putLong(KEY_START_WALL, now)
            .putLong(KEY_ELAPSED_STUDY_MS, 0L)
            .putLong(KEY_LAST_TICK_WALL, now)
            .putInt(KEY_TOTAL_SEC, durationMin * 60)
            .putInt(KEY_LOGGED_SESSION_MIN, 0)
            .apply()
        applyQuietDnd(context, enable = true)
        return getState(context)
    }

    fun togglePause(context: Context): StudyModeState {
        val p = prefs(context)
        if (!p.getBoolean(KEY_RUNNING, false)) return getState(context)
        val now = System.currentTimeMillis()
        val paused = p.getBoolean(KEY_PAUSED, false)
        if (!paused) {
            // Compute latest elapsed before pausing
            getState(context)
            p.edit().putBoolean(KEY_PAUSED, true).putLong(KEY_LAST_TICK_WALL, now).apply()
            applyQuietDnd(context, enable = false)
        } else {
            p.edit().putBoolean(KEY_PAUSED, false).putLong(KEY_LAST_TICK_WALL, now).apply()
            applyQuietDnd(context, enable = true)
        }
        return getState(context)
    }

    fun stopSession(context: Context, completed: Boolean = false): StudyModeState {
        val p = prefs(context)
        emergencyBreakthroughActive = false
        p.edit()
            .putBoolean(KEY_RUNNING, false)
            .putBoolean(KEY_PAUSED, false)
            .putLong(KEY_ELAPSED_STUDY_MS, 0L)
            .putLong(KEY_LAST_TICK_WALL, 0L)
            .putInt(KEY_LOGGED_SESSION_MIN, 0)
            .apply()
        waRepliedChats.clear()
        applyQuietDnd(context, enable = false)
        return getState(context)
    }

    fun hasDndAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun applyQuietDnd(context: Context, enable: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        val p = prefs(context)
        runCatching {
            if (enable) {
                if (!p.getBoolean(KEY_DND_CHANGED, false)) {
                    p.edit()
                        .putBoolean(KEY_DND_CHANGED, true)
                        .putInt(KEY_PREV_FILTER, nm.currentInterruptionFilter)
                        .apply()
                }
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
            } else if (p.getBoolean(KEY_DND_CHANGED, false)) {
                val prev = p.getInt(KEY_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
                nm.setInterruptionFilter(prev)
                p.edit().putBoolean(KEY_DND_CHANGED, false).apply()
            }
        }
    }

    /** Temporarily lifts DND so VIP or 3rd-in-a-row emergency calls ring out loud. */
    fun temporarilyAllowRing(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        emergencyBreakthroughActive = true
        runCatching {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
    }

    fun restoreDndAfterCall(context: Context) {
        if (!emergencyBreakthroughActive) return
        emergencyBreakthroughActive = false
        if (isActivelyStudying(context)) {
            applyQuietDnd(context, enable = true)
        }
    }

    /**
     * Tracks repeat calls inside REPEAT_CALL_WINDOW_MS. Returns true if the caller is a VIP
     * or has called >= 3 times in a row within 10 minutes.
     */
    fun shouldBreakThroughCall(context: Context, number: String): Boolean {
        if (number.isNotBlank() && isVipNumber(context, number)) return true
        val norm = normalizePhone(number)
        if (norm.isBlank()) return false
        val now = System.currentTimeMillis()
        val list = recentCallTimestamps.getOrPut(norm) { mutableListOf() }
        synchronized(list) {
            list.removeAll { now - it > REPEAT_CALL_WINDOW_MS }
            list.add(now)
            return list.size >= REPEAT_CALL_THRESHOLD
        }
    }

    fun canSendStudySms(context: Context, number: String): Boolean {
        val st = getState(context)
        if (!st.isRunning || st.isPaused || st.isBreakPhase || !st.smsAutoReplyEnabled) return false
        val norm = normalizePhone(number)
        if (norm.isBlank() || isVipNumber(context, number)) return false
        val last = smsReplyTimestamps[norm] ?: 0L
        return (System.currentTimeMillis() - last) >= CALL_COOLDOWN_MS
    }

    fun markStudySmsSent(number: String) {
        val norm = normalizePhone(number)
        if (norm.isNotBlank()) smsReplyTimestamps[norm] = System.currentTimeMillis()
    }

    fun canSendStudyWhatsAppReply(context: Context, senderKey: String, displayName: String): Boolean {
        val st = getState(context)
        if (!st.isRunning || st.isPaused || st.isBreakPhase || !st.whatsAppAutoReplyEnabled) return false
        if (isVipName(context, displayName)) return false
        return waRepliedChats.add(senderKey)
    }

    fun shouldBlockPackage(context: Context, packageName: String): Boolean {
        if (packageName.isBlank() || packageName == context.packageName) return false
        val p = prefs(context)
        if (!p.getBoolean(KEY_RUNNING, false) || p.getBoolean(KEY_PAUSED, false)) return false
        val blocked = p.getStringSet(KEY_BLOCKED, emptySet()).orEmpty()
        if (packageName !in blocked) return false
        return isActivelyStudying(context)
    }
}
