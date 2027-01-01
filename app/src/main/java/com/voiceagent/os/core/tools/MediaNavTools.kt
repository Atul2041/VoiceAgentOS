package com.voiceagent.os.core.tools

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent

class MediaControlTool : AgentTool {
    override val name = "media_control"
    override val description = "Controls active music/video playback: play_pause, next, previous, or stop."
    override val category = ToolCategory.MEDIA
    override val parameters = listOf(
        ToolParameter(
            "action",
            "string",
            "Playback action",
            required = true,
            enumValues = listOf("play_pause", "next", "previous", "stop")
        )
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val action = (params["action"] as? String)?.lowercase() ?: "play_pause"
        val keyCode = when (action) {
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return ToolResult(true, "मीडिया कमांड '$action' भेज दिया गया है।")
    }
}

class SetVolumePercentTool : AgentTool {
    override val name = "set_volume_percent"
    override val description = "Sets media, ring, or alarm volume directly to a percentage (0-100)."
    override val category = ToolCategory.MEDIA
    override val parameters = listOf(
        ToolParameter("percent", "integer", "Volume percentage 0 to 100", required = true),
        ToolParameter("stream", "string", "media, ring, or alarm", required = false, enumValues = listOf("media", "ring", "alarm"))
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val pct = ((params["percent"] as? Number)?.toInt() ?: 50).coerceIn(0, 100)
        val streamName = (params["stream"] as? String)?.lowercase() ?: "media"
        val stream = when (streamName) {
            "ring" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            else -> AudioManager.STREAM_MUSIC
        }
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(stream)
        val target = ((pct / 100.0) * max).toInt().coerceIn(0, max)
        am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
        return ToolResult(true, "$streamName वॉल्यूम $pct% पर सेट कर दिया गया है।")
    }
}

class PlayYouTubeSearchTool : AgentTool {
    override val name = "play_youtube_search"
    override val description = "Opens YouTube and searches for a song, video, or channel."
    override val category = ToolCategory.MEDIA
    override val parameters = listOf(
        ToolParameter("query", "string", "Video or song name to search on YouTube", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["query"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "YouTube पर खोजने के लिए कुछ बताएं।")
        val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ToolResult(true, "YouTube पर '$query' खोला गया है।")
    }
}

class OpenMapsNavigationTool : AgentTool {
    override val name = "open_maps_navigation"
    override val description = "Starts Google Maps turn-by-turn navigation to a destination."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("destination", "string", "Destination address or place name", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val dest = (params["destination"] as? String).orEmpty().trim()
        if (dest.isBlank()) return ToolResult(false, "कृपया जगह का नाम बताएं।")
        val uri = Uri.parse("google.navigation:q=${Uri.encode(dest)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ToolResult(true, "$dest के लिए Maps नेविगेशन शुरू कर दिया गया है।")
        } catch (_: Exception) {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(dest)}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(web)
            ToolResult(true, "ब्राउज़र में $dest का रास्ता खोला गया है।")
        }
    }
}

class SearchNearbyPlacesTool : AgentTool {
    override val name = "search_nearby_places"
    override val description = "Searches nearby places on Google Maps (e.g. ATM, hospital, restaurant, petrol pump)."
    override val category = ToolCategory.UTILITY
    override val parameters = listOf(
        ToolParameter("place_type", "string", "Type of place to find nearby", required = true)
    )

    override suspend fun execute(context: Context, params: Map<String, Any?>): ToolResult {
        val query = (params["place_type"] as? String).orEmpty().trim()
        if (query.isBlank()) return ToolResult(false, "कृपया बताएं कि आस-पास क्या खोजना है।")
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ToolResult(true, "आस-पास '$query' मैप्स पर खोजा जा रहा है।")
    }
}
