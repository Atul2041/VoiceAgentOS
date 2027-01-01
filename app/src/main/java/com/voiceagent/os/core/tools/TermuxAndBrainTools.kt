package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.agent.AuraSelfBrain
import com.voiceagent.os.core.termux.TermuxBridge

class TermuxCheckSetupTool : AgentTool {
    override val name = "termux_check_setup"
    override val description = "Checks whether Termux is installed and ready for Python/Java/Kotlin/Gradle commands."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val installed = TermuxBridge.isInstalled(context)
        val hasPerm = TermuxBridge.hasRunPermission(context)
        TermuxBridge.copyToClipboard(context, "Termux Setup Script", TermuxBridge.TERMUX_SETUP_SCRIPT)
        val msg = when {
            installed && hasPerm -> "Termux इंस्टॉल है और RUN_COMMAND अनुमति सक्रिय है! Setup स्क्रिप्ट क्लिपबोर्ड पर कॉपी हो गई।"
            installed -> "Termux इंस्टॉल है। सीधे कमांड चलाने के लिए `~/.termux/termux.properties` में `allow-external-apps = true` जोड़ें। Setup स्क्रिप्ट क्लिपबोर्ड पर कॉपी कर दी गई है।"
            else -> "Termux इंस्टॉल नहीं है (F-Droid से Termux डाउनलोड करें)। Setup स्क्रिप्ट क्लिपबोर्ड पर कॉपी कर दी गई है।"
        }
        return ToolResult(installed, msg)
    }
}

class TermuxRunCommandTool : AgentTool {
    override val name = "termux_run_command"
    override val description = "Runs a bash/python/java/kotlin/gradle/git command inside Termux (requires user confirmation)."
    override val category = ToolCategory.AUTOMATION
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("command", "string", "Shell command to run in Termux (e.g. python3 main.py, javac Main.java)", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val cmd = (params["command"] as? String).orEmpty().trim()
        if (cmd.isBlank()) return ToolResult(false, "कमांड खाली है।")
        val res = TermuxBridge.runCommand(context, cmd)
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, it.localizedMessage ?: "Termux त्रुटि") }
        )
    }
}

class TermuxExportProjectTool : AgentTool {
    override val name = "termux_export_project"
    override val description = "Exports a Studio project (Web/Python/Java/Kotlin) to Downloads/AURAProjects/<slug>/ for running in Termux."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("app_slug", "string", "Project slug ID in AURA Studio", required = true),
        ToolParameter("project_type", "string", "web, python, java, kotlin, or kotlin_android", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val slug = (params["app_slug"] as? String).orEmpty().trim()
        val type = (params["project_type"] as? String).orEmpty().ifBlank { "python" }
        if (slug.isBlank()) return ToolResult(false, "प्रोजेक्ट ID बताएं।")
        val res = TermuxBridge.exportProjectToDownloads(context, slug, type)
        return res.fold(
            onSuccess = { ToolResult(true, it) },
            onFailure = { ToolResult(false, "Export त्रुटि: ${it.localizedMessage}") }
        )
    }
}

class SaveBrainLessonTool : AgentTool {
    override val name = "save_brain_lesson"
    override val description = "Saves a permanent coding/debugging lesson into AURA's self-evolving brain so mistakes are never repeated."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("topic", "string", "Short topic name", required = true),
        ToolParameter("lesson", "string", "Clear rule or lesson learned", required = true),
        ToolParameter("language", "string", "web, python, kotlin, java, or all", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val topic = (params["topic"] as? String).orEmpty()
        val lesson = (params["lesson"] as? String).orEmpty()
        val lang = (params["language"] as? String).orEmpty().ifBlank { "all" }
        if (lesson.isBlank()) return ToolResult(false, "सीख (lesson) खाली है।")
        val saved = AuraSelfBrain.addLesson(context, topic, lesson, lang)
        val st = AuraSelfBrain.stats.value
        return ToolResult(true, "ब्रेन ने नया पाठ सीख लिया (Lv.${st.level}): ${saved.topic} — ${saved.lesson}")
    }
}

class RecallBrainLessonsTool : AgentTool {
    override val name = "recall_brain_lessons"
    override val description = "Shows AURA Self-Brain level, XP, and recently learned coding lessons."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        AuraSelfBrain.ensureLoaded(context)
        val st = AuraSelfBrain.stats.value
        val top = AuraSelfBrain.lessons.value.take(5)
        val summary = if (top.isEmpty()) "अभी कोई पाठ दर्ज नहीं है।"
        else top.joinToString(" | ") { "[${it.language}] ${it.topic}: ${it.lesson.take(60)}" }
        return ToolResult(true, "AURA Brain Lv.${st.level} (XP ${st.xp}, ${st.totalBuilds} builds, ${st.lessonsCount} lessons, ${st.skillsCount} skills). $summary")
    }
}

class CreateCodingSkillTool : AgentTool {
    override val name = "create_coding_skill"
    override val description = "Creates or upgrades a reusable versioned coding skill inside AURA's Self-Brain."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("name", "string", "Skill name (e.g. FastAPI JWT Template)", required = true),
        ToolParameter("language", "string", "web, python, kotlin, java, or all", required = true),
        ToolParameter("instructions", "string", "Coding rules/architecture instructions for this skill", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["name"] as? String).orEmpty()
        val lang = (params["language"] as? String).orEmpty()
        val inst = (params["instructions"] as? String).orEmpty()
        if (name.isBlank() || inst.isBlank()) return ToolResult(false, "स्किल का नाम और निर्देश दोनों बताएं।")
        val skill = AuraSelfBrain.saveOrUpgradeSkill(context, name, lang, inst)
        return ToolResult(true, "स्किल '${skill.name}' v${skill.version} (${skill.language}) AURA Brain में सेव हो गई!")
    }
}

class ListCodingSkillsTool : AgentTool {
    override val name = "list_coding_skills"
    override val description = "Lists all self-authored reusable coding skills stored in AURA's Brain."
    override val category = ToolCategory.UTILITY

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        AuraSelfBrain.ensureLoaded(context)
        val all = AuraSelfBrain.skills.value
        return ToolResult(true, "कोडिंग स्किल्स (${all.size}): ${all.joinToString(" | ") { "${it.name} v${it.version} (${it.language})" }}")
    }
}
