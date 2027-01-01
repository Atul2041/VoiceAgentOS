package com.voiceagent.os.core.tools

import android.content.Context
import android.content.Intent
import com.voiceagent.os.core.agent.AgentMemoryStore
import com.voiceagent.os.core.agent.AuraRagStore
import com.voiceagent.os.core.agent.CustomShortcutsStore
import com.voiceagent.os.core.agent.UserProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val sharedHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

// --- 1. Multi-User Profile Tools ---

class SwitchUserProfileTool : AgentTool {
    override val name = "switch_user_profile"
    override val description = "Switches or creates an active user profile with isolated memory."
    override val category = ToolCategory.SYSTEM
    override val parameters = listOf(
        ToolParameter("profile_name", "string", "User profile name (e.g. Atul, Work, Guest)", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["profile_name"] as? String).orEmpty().trim()
        if (name.isBlank()) return ToolResult(false, "प्रोफ़ाइल का नाम बताएं।")
        UserProfileStore.setActiveProfile(context, name)
        return ToolResult(true, "यूज़र प्रोफ़ाइल '$name' सक्रिय कर दी गई है।")
    }
}

class ListUserProfilesTool : AgentTool {
    override val name = "list_user_profiles"
    override val description = "Lists all user profiles and shows the currently active profile."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val active = UserProfileStore.getActiveProfile(context)
        val all = UserProfileStore.getProfiles(context)
        return ToolResult(true, "सक्रिय प्रोफ़ाइल: $active | सभी प्रोफ़ाइल्स: ${all.joinToString(", ")}")
    }
}

// --- 2. Smart Home Control Tools (Webhook / Home Assistant) ---

object SmartHomeStore {
    private const val PREFS = "aura_smart_home"
    private const val KEY = "devices_json"

    fun listDevices(context: Context): List<Triple<String, String, String>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Triple(o.optString("name"), o.optString("on_url"), o.optString("off_url"))
        }
    }

    fun saveDevice(context: Context, name: String, onUrl: String, offUrl: String) {
        val list = listDevices(context).filterNot { it.first.equals(name, ignoreCase = true) }.toMutableList()
        list.add(Triple(name.trim(), onUrl.trim(), offUrl.trim()))
        persist(context, list)
    }

    fun removeDevice(context: Context, name: String) {
        val list = listDevices(context).filterNot { it.first.equals(name, ignoreCase = true) }
        persist(context, list)
    }

    private fun persist(context: Context, list: List<Triple<String, String, String>>) {
        val arr = JSONArray()
        list.forEach { (n, on, off) ->
            arr.put(JSONObject().put("name", n).put("on_url", on).put("off_url", off))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}

class RegisterSmartDeviceTool : AgentTool {
    override val name = "register_smart_device"
    override val description = "Registers a smart home device (light, fan, AC, plug) with ON/OFF webhook URLs."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("device_name", "string", "Device name like Bedroom Light, AC", required = true),
        ToolParameter("on_url", "string", "HTTP webhook URL to turn ON", required = true),
        ToolParameter("off_url", "string", "HTTP webhook URL to turn OFF", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["device_name"] as? String).orEmpty().trim()
        val onUrl = (params["on_url"] as? String).orEmpty().trim()
        val offUrl = (params["off_url"] as? String).orEmpty().trim()
        if (name.isBlank() || onUrl.isBlank()) return ToolResult(false, "डिवाइस का नाम और URL बताएं।")
        SmartHomeStore.saveDevice(context, name, onUrl, offUrl.ifBlank { onUrl })
        return ToolResult(true, "स्मार्ट डिवाइस '$name' सेव कर दिया गया है।")
    }
}

class ControlSmartDeviceTool : AgentTool {
    override val name = "control_smart_device"
    override val description = "Turns a registered smart home device ON or OFF via webhook."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("device_name", "string", "Name of smart home device", required = true),
        ToolParameter("turn_on", "boolean", "true for ON, false for OFF", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["device_name"] as? String).orEmpty().trim()
        val turnOn = (params["turn_on"] as? Boolean) ?: true
        val match = SmartHomeStore.listDevices(context)
            .firstOrNull { it.first.contains(name, ignoreCase = true) }
            ?: return ToolResult(false, "स्मार्ट डिवाइस '$name' रजिस्टर्ड नहीं है। पहले register_smart_device से जोड़ें।")

        val targetUrl = if (turnOn) match.second else match.third
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(targetUrl)
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .build()
                sharedHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                }
                ToolResult(true, "${match.first} को ${if (turnOn) "ON" else "OFF"} कर दिया गया है।")
            }.getOrElse { err ->
                ToolResult(false, "स्मार्ट होम कंट्रोल त्रुटि: ${err.localizedMessage}")
            }
        }
    }
}

// --- 3. Plugin / Extension System (Custom Webhook Plugins) ---

object PluginStore {
    private const val PREFS = "aura_plugins"
    private const val KEY = "plugins_json"

    fun listPlugins(context: Context): List<Triple<String, String, String>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Triple(o.optString("name"), o.optString("description"), o.optString("url"))
        }
    }

    fun savePlugin(context: Context, name: String, description: String, url: String) {
        val list = listPlugins(context).filterNot { it.first.equals(name, ignoreCase = true) }.toMutableList()
        list.add(Triple(name.trim(), description.trim(), url.trim()))
        persist(context, list)
    }

    fun removePlugin(context: Context, name: String) {
        val list = listPlugins(context).filterNot { it.first.equals(name, ignoreCase = true) }
        persist(context, list)
    }

    private fun persist(context: Context, list: List<Triple<String, String, String>>) {
        val arr = JSONArray()
        list.forEach { (n, d, u) ->
            arr.put(JSONObject().put("name", n).put("description", d).put("url", u))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}

class RegisterPluginTool : AgentTool {
    override val name = "register_plugin"
    override val description = "Registers a custom HTTP Webhook plugin extension that AURA can call anytime."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("plugin_name", "string", "Plugin name", required = true),
        ToolParameter("description", "string", "What this plugin does", required = true),
        ToolParameter("webhook_url", "string", "HTTP endpoint URL", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["plugin_name"] as? String).orEmpty().trim()
        val desc = (params["description"] as? String).orEmpty().trim()
        val url = (params["webhook_url"] as? String).orEmpty().trim()
        if (name.isBlank() || url.isBlank()) return ToolResult(false, "प्लगइन का नाम और URL दोनों बताएं।")
        PluginStore.savePlugin(context, name, desc, url)
        return ToolResult(true, "प्लगइन एक्सटेंशन '$name' जोड़ दिया गया है।")
    }
}

class RunPluginTool : AgentTool {
    override val name = "run_plugin"
    override val description = "Executes a registered custom webhook plugin with optional payload text."
    override val category = ToolCategory.AUTOMATION
    override val parameters = listOf(
        ToolParameter("plugin_name", "string", "Registered plugin name", required = true),
        ToolParameter("payload_text", "string", "Optional JSON or text payload", required = false)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val name = (params["plugin_name"] as? String).orEmpty().trim()
        val payloadText = (params["payload_text"] as? String).orEmpty()
        val plugin = PluginStore.listPlugins(context)
            .firstOrNull { it.first.contains(name, ignoreCase = true) }
            ?: return ToolResult(false, "प्लगइन '$name' नहीं मिला।")

        return withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("input", payloadText).toString()
                val req = Request.Builder()
                    .url(plugin.third)
                    .post(body.toRequestBody("application/json".toMediaType()))
                    .build()
                sharedHttpClient.newCall(req).execute().use { resp ->
                    val respText = resp.body?.string().orEmpty().take(300)
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    ToolResult(true, "प्लगइन '${plugin.first}' चलाया गया: ${respText.ifBlank { "OK" }}")
                }
            }.getOrElse { err ->
                ToolResult(false, "प्लगइन त्रुटि: ${err.localizedMessage}")
            }
        }
    }
}

class ListPluginsTool : AgentTool {
    override val name = "list_plugins"
    override val description = "Lists all registered custom plugin extensions."
    override val category = ToolCategory.AUTOMATION

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val list = PluginStore.listPlugins(context)
        return if (list.isEmpty()) {
            ToolResult(true, "अभी कोई कस्टम प्लगइन रजिस्टर्ड नहीं है।")
        } else {
            ToolResult(true, "रजिस्टर्ड प्लगइन (${list.size}): ${list.joinToString(", ") { it.first }}")
        }
    }
}

// --- 4. Cloud Backup & Sync Export Tool ---

class ExportCloudBackupTool : AgentTool {
    override val name = "export_cloud_backup"
    override val description =
        "Exports AURA AI Memory, Custom Shortcuts, User Profiles, and RAG Knowledge as a JSON backup via Android Share Sheet."
    override val category = ToolCategory.SYSTEM

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val backup = JSONObject()
            .put("active_profile", UserProfileStore.getActiveProfile(context))
            .put("profiles", JSONArray(UserProfileStore.getProfiles(context)))
            .put("memory_facts", JSONArray(AgentMemoryStore.getFacts(context)))
            .put(
                "shortcuts",
                JSONArray().apply {
                    CustomShortcutsStore.loadAll(context).forEach {
                        put(JSONObject().put("trigger", it.trigger).put("action", it.actionCommand))
                    }
                }
            )
            .put(
                "rag_docs",
                JSONArray().apply {
                    AuraRagStore.listDocs(context).forEach {
                        put(JSONObject().put("title", it.title).put("content", it.content))
                    }
                }
            )
            .toString(2)

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "AURA AI Backup")
            putExtra(Intent.EXTRA_TEXT, backup)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Export AURA AI Backup")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return ToolResult(true, "आपका पूरा AURA AI बैकअप (Memory, Shortcuts, RAG, Profiles) एक्सपोर्ट के लिए तैयार है।")
    }
}
