package com.voiceagent.os.core.agent

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BrainLesson(
    val id: String,
    val topic: String,
    val lesson: String,
    val language: String,
    val date: String,
    val hitCount: Int = 1
)

data class CodingSkill(
    val id: String,
    val name: String,
    val language: String,
    val version: Int,
    val instructions: String,
    val date: String
)

data class BrainStats(
    val totalBuilds: Int = 0,
    val totalFixes: Int = 0,
    val lessonsCount: Int = 0,
    val skillsCount: Int = 0,
    val level: Int = 1,
    val xp: Int = 0
)

/**
 * AURA AI Self-Evolving Brain (Maya 6.0 "Lessons Learned" + Self-Authored Versioned Skills).
 * Note: Cannot modify cloud LLM neural weights on-device; instead it continuously evolves
 * persistent coding lessons, reusable versioned skills, and project patterns recalled on every run.
 */
object AuraSelfBrain {
    private const val PREFS = "aura_self_brain_prefs"
    private const val KEY_LESSONS = "lessons_json"
    private const val KEY_SKILLS = "skills_json"
    private const val KEY_BUILDS = "stat_builds"
    private const val KEY_FIXES = "stat_fixes"
    private const val MAX_LESSONS = 80

    private val _lessons = MutableStateFlow<List<BrainLesson>>(emptyList())
    val lessons: StateFlow<List<BrainLesson>> = _lessons.asStateFlow()

    private val _skills = MutableStateFlow<List<CodingSkill>>(emptyList())
    val skills: StateFlow<List<CodingSkill>> = _skills.asStateFlow()

    private val _stats = MutableStateFlow(BrainStats())
    val stats: StateFlow<BrainStats> = _stats.asStateFlow()

    @Volatile
    private var loaded = false

    private fun today(): String =
        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date())

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val lRaw = prefs.getString(KEY_LESSONS, "[]") ?: "[]"
            val lArr = runCatching { JSONArray(lRaw) }.getOrDefault(JSONArray())
            val lessonList = buildList {
                for (i in 0 until lArr.length()) {
                    val o = lArr.optJSONObject(i) ?: continue
                    add(
                        BrainLesson(
                            id = o.optString("id", "l_$i"),
                            topic = o.optString("topic"),
                            lesson = o.optString("lesson"),
                            language = o.optString("language", "all"),
                            date = o.optString("date", today()),
                            hitCount = o.optInt("hitCount", 1)
                        )
                    )
                }
            }
            _lessons.value = lessonList

            val sRaw = prefs.getString(KEY_SKILLS, "") ?: ""
            val skillList = if (sRaw.isBlank()) {
                defaultStarterSkills()
            } else {
                val sArr = runCatching { JSONArray(sRaw) }.getOrDefault(JSONArray())
                buildList {
                    for (i in 0 until sArr.length()) {
                        val o = sArr.optJSONObject(i) ?: continue
                        add(
                            CodingSkill(
                                id = o.optString("id", "sk_$i"),
                                name = o.optString("name"),
                                language = o.optString("language", "all"),
                                version = o.optInt("version", 1),
                                instructions = o.optString("instructions"),
                                date = o.optString("date", today())
                            )
                        )
                    }
                }
            }
            _skills.value = skillList
            loaded = true
            refreshStats(context)
        }
    }

    private fun defaultStarterSkills(): List<CodingSkill> = listOf(
        CodingSkill(
            id = "skill_web_dark",
            name = "Mobile Dark Offline Web App",
            language = "web",
            version = 1,
            instructions = "Always include viewport meta, zero external CDNs, #0b1120 bg, #131c31 cards, touch targets >=44px, localStorage persistence, and defensive null checks.",
            date = today()
        ),
        CodingSkill(
            id = "skill_python_termux",
            name = "Termux Python CLI / API",
            language = "python",
            version = 1,
            instructions = "Write clean Python 3.10+ using stdlib first; include requirements.txt, argparse/menu UX, try/except error messages in clear text, and README.md with `python3 main.py` Termux run steps.",
            date = today()
        ),
        CodingSkill(
            id = "skill_kotlin_android",
            name = "Kotlin Jetpack Compose Android Project",
            language = "kotlin",
            version = 1,
            instructions = "Generate complete Gradle Kotlin DSL project ready for GitHub Actions Cloud APK Builder: settings.gradle.kts, build.gradle.kts (AGP 8.5.2, Kotlin 2.0.21, org.jetbrains.kotlin.plugin.compose 2.0.21), gradle.properties (android.useAndroidX=true), app/build.gradle.kts (compileSdk=35, minSdk=26, targetSdk=35, Compose BOM 2024.10.00 + Material 3), app/src/main/AndroidManifest.xml, app/src/main/res/values/strings.xml & themes.xml, app/src/main/java/com/aura/app/MainActivity.kt.",
            date = today()
        ),
        CodingSkill(
            id = "skill_java_core",
            name = "Java Console / Android App",
            language = "java",
            version = 1,
            instructions = "Use clean Java 17 compatible syntax (javac Main.java && java Main), handle invalid Scanner input gracefully, organize classes cleanly, and include README.md with Termux OpenJDK commands.",
            date = today()
        )
    )

    fun recordBuildSuccess(context: Context, isFix: Boolean = false) {
        ensureLoaded(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putInt(KEY_BUILDS, prefs.getInt(KEY_BUILDS, 0) + 1)
        if (isFix) editor.putInt(KEY_FIXES, prefs.getInt(KEY_FIXES, 0) + 1)
        editor.apply()
        refreshStats(context)
    }

    fun addLesson(context: Context, topic: String, lesson: String, language: String = "all"): BrainLesson {
        ensureLoaded(context)
        val cleanTopic = topic.trim().ifBlank { "General Coding" }
        val cleanLesson = lesson.trim()
        val lang = language.trim().lowercase().ifBlank { "all" }
        val existingIdx = _lessons.value.indexOfFirst {
            it.lesson.equals(cleanLesson, ignoreCase = true) ||
                (it.topic.equals(cleanTopic, ignoreCase = true) && it.language == lang && it.lesson.take(40) == cleanLesson.take(40))
        }
        val list = _lessons.value.toMutableList()
        val saved = if (existingIdx >= 0) {
            val old = list.removeAt(existingIdx)
            val bumped = old.copy(hitCount = old.hitCount + 1, date = today())
            list.add(0, bumped)
            bumped
        } else {
            val item = BrainLesson("l_${System.currentTimeMillis()}", cleanTopic, cleanLesson, lang, today(), 1)
            list.add(0, item)
            item
        }
        _lessons.value = list.take(MAX_LESSONS)
        persistLessons(context, _lessons.value)
        refreshStats(context)
        return saved
    }

    fun removeLesson(context: Context, id: String) {
        ensureLoaded(context)
        val updated = _lessons.value.filterNot { it.id == id }
        _lessons.value = updated
        persistLessons(context, updated)
        refreshStats(context)
    }

    fun saveOrUpgradeSkill(context: Context, name: String, language: String, instructions: String): CodingSkill {
        ensureLoaded(context)
        val cleanName = name.trim().ifBlank { "Custom Skill" }
        val lang = language.trim().lowercase().ifBlank { "all" }
        val existing = _skills.value.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
        val skill = if (existing != null) {
            existing.copy(
                language = lang,
                version = existing.version + 1,
                instructions = instructions.trim(),
                date = today()
            )
        } else {
            CodingSkill(
                id = "sk_${System.currentTimeMillis()}",
                name = cleanName,
                language = lang,
                version = 1,
                instructions = instructions.trim(),
                date = today()
            )
        }
        val updated = listOf(skill) + _skills.value.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        _skills.value = updated
        persistSkills(context, updated)
        refreshStats(context)
        return skill
    }

    fun removeSkill(context: Context, id: String) {
        ensureLoaded(context)
        val updated = _skills.value.filterNot { it.id == id }
        _skills.value = updated
        persistSkills(context, updated)
        refreshStats(context)
    }

    /**
     * Builds a compact context snippet of the most relevant past lessons & matching skills
     * to inject into AuraCodeAgent so AURA actually improves over time while staying token-lean.
     */
    fun buildLearningContext(context: Context, query: String, projectType: String): String {
        ensureLoaded(context)
        val qTokens = query.lowercase().split(Regex("[^a-z0-9\\u0900-\\u097F]+")).filter { it.length > 2 }.toSet()

        val matchedSkills = _skills.value.filter {
            it.language == "all" || it.language.equals(projectType, ignoreCase = true) ||
                qTokens.any { tok -> it.name.lowercase().contains(tok) }
        }.take(2)

        val matchedLessons = _lessons.value
            .sortedByDescending { l ->
                val langBoost = if (l.language == projectType || l.language == "all") 2 else 0
                val wordHits = qTokens.count { tok ->
                    l.topic.lowercase().contains(tok) || l.lesson.lowercase().contains(tok)
                }
                langBoost + wordHits * 2 + l.hitCount.coerceAtMost(3)
            }
            .take(5)

        if (matchedSkills.isEmpty() && matchedLessons.isEmpty()) return ""
        return buildString {
            if (matchedSkills.isNotEmpty()) {
                append("\n[Active Self-Authored Skills]\n")
                matchedSkills.forEach { s ->
                    append("- ${s.name} (v${s.version}, ${s.language}): ${s.instructions.take(260)}\n")
                }
            }
            if (matchedLessons.isNotEmpty()) {
                append("\n[Self-Learned Lessons — DO NOT repeat past mistakes]\n")
                matchedLessons.forEach { l ->
                    append("- [${l.language}] ${l.topic}: ${l.lesson.take(200)}\n")
                }
            }
        }
    }

    fun exportBrainJson(context: Context): String {
        ensureLoaded(context)
        val st = _stats.value
        return JSONObject()
            .put("brain_level", st.level)
            .put("xp", st.xp)
            .put("total_builds", st.totalBuilds)
            .put("total_fixes", st.totalFixes)
            .put(
                "lessons",
                JSONArray().apply {
                    _lessons.value.forEach { l ->
                        put(
                            JSONObject()
                                .put("topic", l.topic)
                                .put("lesson", l.lesson)
                                .put("language", l.language)
                                .put("hits", l.hitCount)
                        )
                    }
                }
            )
            .put(
                "skills",
                JSONArray().apply {
                    _skills.value.forEach { s ->
                        put(
                            JSONObject()
                                .put("name", s.name)
                                .put("language", s.language)
                                .put("version", s.version)
                                .put("instructions", s.instructions)
                        )
                    }
                }
            )
            .toString(2)
    }

    private fun refreshStats(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val builds = prefs.getInt(KEY_BUILDS, 0)
        val fixes = prefs.getInt(KEY_FIXES, 0)
        val lCount = _lessons.value.size
        val sCount = _skills.value.size
        val xp = builds * 25 + fixes * 15 + lCount * 10 + sCount * 20
        val level = (xp / 100) + 1
        _stats.value = BrainStats(builds, fixes, lCount, sCount, level, xp)
    }

    private fun persistLessons(context: Context, list: List<BrainLesson>) {
        val arr = JSONArray()
        list.forEach { l ->
            arr.put(
                JSONObject()
                    .put("id", l.id)
                    .put("topic", l.topic)
                    .put("lesson", l.lesson)
                    .put("language", l.language)
                    .put("date", l.date)
                    .put("hitCount", l.hitCount)
            )
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LESSONS, arr.toString()).apply()
    }

    private fun persistSkills(context: Context, list: List<CodingSkill>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("language", s.language)
                    .put("version", s.version)
                    .put("instructions", s.instructions)
                    .put("date", s.date)
            )
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SKILLS, arr.toString()).apply()
    }
}
