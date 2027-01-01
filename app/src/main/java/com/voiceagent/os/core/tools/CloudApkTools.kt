package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.cloud.GitHubApkBuilder
import com.voiceagent.os.core.studio.AppStudioManager

class GitHubSetupBuilderRepoTool : AgentTool {
    override val name = "github_setup_builder_repo"
    override val description =
        "Validates saved GitHub token, creates the AURA Cloud APK Builder repo if missing, and installs .github/workflows/aura-apk-builder.yml."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val res = GitHubApkBuilder.setupBuilderRepo(context)
        return ToolResult(res.isSuccess, res.getOrElse { "Setup failed: ${it.localizedMessage}" })
    }
}

class GitHubBuildApkTool : AgentTool {
    override val name = "github_build_apk"
    override val description =
        "Pushes an AURA-generated Kotlin Android project to GitHub and triggers a cloud GitHub Actions build that compiles an installable .apk without a PC. Requires confirmation and saved GitHub token."
    override val category = ToolCategory.AUTOMATION
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Generated project slug/id inside App Studio", required = true),
        ToolParameter("title", "string", "Human-readable app title", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val slug = AppStudioManager.sanitizeSlug((params["app_name"] as? String).orEmpty())
        val title = (params["title"] as? String).orEmpty().ifBlank { slug }
        val res = GitHubApkBuilder.pushAndBuildApk(context, slug, title, pollUntilDone = false)
        return ToolResult(res.isSuccess, res.getOrElse { "Cloud APK बिल्ड विफल: ${it.localizedMessage}" })
    }
}

class GitHubCheckApkStatusTool : AgentTool {
    override val name = "github_check_apk_status"
    override val description =
        "Checks the latest GitHub Actions Cloud APK build status and returns the direct APK download URL when ready."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Optional project slug to look up release asset", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val slug = (params["app_name"] as? String).orEmpty()
        val res = GitHubApkBuilder.checkLatestBuildStatus(context, slug)
        return if (res.isSuccess) {
            val st = res.getOrThrow()
            val extra = when {
                st.directApkUrl.isNotBlank() -> "\nAPK: ${st.directApkUrl}"
                st.runUrl.isNotBlank() -> "\nRun: ${st.runUrl}"
                else -> ""
            }
            ToolResult(true, "[${st.status}] ${st.message}$extra")
        } else {
            ToolResult(false, res.exceptionOrNull()?.localizedMessage ?: "Status error")
        }
    }
}
