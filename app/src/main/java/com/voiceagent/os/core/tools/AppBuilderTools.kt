package com.voiceagent.os.core.tools

import android.content.Context
import com.voiceagent.os.core.studio.AppStudioManager

class BuildMiniAppTool(
    private val onAppBuilt: () -> Unit
) : AgentTool {
    override val name = "build_mini_app"
    override val description =
        "Generates and launches a complete, self-contained, mobile-responsive HTML5+CSS3+JS mini-app inside the App Studio."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Short slug name like calculator, todo_app, snake_game", required = true),
        ToolParameter("title", "string", "Human-readable title for the app", required = true),
        ToolParameter("html_code", "string", "Complete single-file HTML5+CSS3+JS code", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val appName = (params["app_name"] as? String).orEmpty().ifBlank { "my_app" }
        val title = (params["title"] as? String).orEmpty().ifBlank { appName }
        val htmlCode = (params["html_code"] as? String).orEmpty()

        if (htmlCode.isBlank()) {
            return ToolResult(false, "ऐप का HTML कोड खाली है।")
        }

        val app = AppStudioManager.saveApp(context, appName, title, htmlCode)
        onAppBuilt()
        return ToolResult(
            success = true,
            message = "आपका '${app.title}' ऐप तैयार हो गया है और App Studio में खुल गया है!",
            data = mapOf("id" to app.id, "title" to app.title)
        )
    }
}

class ListGeneratedAppsTool : AgentTool {
    override val name = "list_generated_apps"
    override val description = "Lists all mini-apps built by the AI Agent."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        AppStudioManager.refresh(context)
        val apps = AppStudioManager.apps.value
        return if (apps.isEmpty()) {
            ToolResult(true, "अभी App Studio में कोई ऐप नहीं बना है।")
        } else {
            val names = apps.joinToString(", ") { it.title }
            ToolResult(true, "बने हुए ऐप्स (${apps.size}): $names")
        }
    }
}

class OpenGeneratedAppTool(
    private val onAppOpened: () -> Unit
) : AgentTool {
    override val name = "open_generated_app"
    override val description = "Opens a previously built mini-app in App Studio live preview."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("app_name", "string", "Name or title of the generated app", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["app_name"] as? String).orEmpty()
        val app = AppStudioManager.openApp(context, query)
            ?: return ToolResult(false, "ऐप '$query' App Studio में नहीं मिला।")
        onAppOpened()
        return ToolResult(true, "'${app.title}' App Studio में खोल दिया गया है।")
    }
}

class DeleteGeneratedAppTool : AgentTool {
    override val name = "delete_generated_app"
    override val description = "Deletes a generated mini-app from App Studio."
    override val category = ToolCategory.AUTOMATION
    override val requiresConfirmation = true
    override val parameters = listOf(
        ToolParameter("app_name", "string", "ID or name of the app to delete", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["app_name"] as? String).orEmpty()
        val app = AppStudioManager.openApp(context, query)
            ?: return ToolResult(false, "ऐप '$query' नहीं मिला।")
        AppStudioManager.deleteApp(context, app.id)
        return ToolResult(true, "'${app.title}' को App Studio से डिलीट कर दिया गया है।")
    }
}
