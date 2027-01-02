package com.voiceagent.os.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.voiceagent.os.core.study.StudyModeManager

class AgentAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AgentAccessibilityService? = null
            private set
        private var lastBlockedToastAt = 0L
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString().orEmpty()
        if (StudyModeManager.shouldBlockPackage(this, pkg)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            val now = System.currentTimeMillis()
            if (now - lastBlockedToastAt > 2_500L) {
                lastBlockedToastAt = now
                Toast.makeText(this, "Study Mode चालू है — पहले पढ़ाई पूरी करें!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun getActivePackageName(): String {
        return rootInActiveWindow?.packageName?.toString().orEmpty()
    }

    fun readScreenText(): List<String> {
        val items = mutableListOf<String>()
        val roots = buildList {
            rootInActiveWindow?.let { add(it) }
            runCatching {
                windows?.forEach { w -> w.root?.let { if (!contains(it)) add(it) } }
            }
        }
        if (roots.isEmpty()) return emptyList()
        for (root in roots) {
            collectText(root, items, maxItems = 60)
            if (items.size >= 60) break
        }
        return items
    }

    private fun collectText(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        maxItems: Int
    ) {
        if (node == null || out.size >= maxItems) return
        val label = node.text?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: node.hintText?.toString()?.trim()?.takeIf { it.isNotEmpty() }

        if (label != null) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val coords = if (!rect.isEmpty) " @(${rect.centerX()},${rect.centerY()})" else ""
            val tag = when {
                node.isEditable -> "[Input] "
                node.isClickable -> "[Button] "
                else -> ""
            }
            val entry = "$tag$label$coords"
            if (!out.contains(entry)) {
                out.add(entry)
            }
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            collectText(node.getChild(i), out, maxItems)
        }
    }

    fun tapByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(query)
        val target = matches?.firstOrNull() ?: findNodeByTextOrDesc(root, query) ?: return false

        var clickable: AccessibilityNodeInfo? = target
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }

        val rect = Rect()
        target.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            return tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
        }
        return false
    }

    fun longPressByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = root.findAccessibilityNodeInfosByText(query)?.firstOrNull()
            ?: findNodeByTextOrDesc(root, query)
            ?: return false

        var clickable: AccessibilityNodeInfo? = target
        while (clickable != null && !clickable.isLongClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) {
            return true
        }

        val rect = Rect()
        target.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            val path = Path().apply { moveTo(rect.centerX().toFloat(), rect.centerY().toFloat()) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 650L))
                .build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    private fun findNodeByTextOrDesc(
        node: AccessibilityNodeInfo?,
        query: String
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val txt = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        val hint = node.hintText?.toString().orEmpty()
        if (txt.contains(query, ignoreCase = true) ||
            desc.contains(query, ignoreCase = true) ||
            hint.contains(query, ignoreCase = true)
        ) return node
        for (i in 0 until node.childCount) {
            val found = findNodeByTextOrDesc(node.getChild(i), query)
            if (found != null) return found
        }
        return null
    }

    fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 70L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun swipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long = 320L): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(100L, 1500L)))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun typeText(text: String, targetHintOrLabel: String? = null): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = if (!targetHintOrLabel.isNullOrBlank()) {
            findEditableByHint(root, targetHintOrLabel)
                ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: findFirstEditable(root)
        } else {
            root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: findFirstEditable(root)
        } ?: return false

        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableByHint(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) {
            val h = node.hintText?.toString().orEmpty()
            val t = node.text?.toString().orEmpty()
            val d = node.contentDescription?.toString().orEmpty()
            if (h.contains(query, ignoreCase = true) ||
                t.contains(query, ignoreCase = true) ||
                d.contains(query, ignoreCase = true)
            ) return node
        }
        for (i in 0 until node.childCount) {
            val found = findEditableByHint(node.getChild(i), query)
            if (found != null) return found
        }
        return null
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun scrollScreen(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY: Float
        val endY: Float
        if (direction.lowercase() == "up") {
            startY = dm.heightPixels * 0.3f
            endY = dm.heightPixels * 0.78f
        } else {
            startY = dm.heightPixels * 0.78f
            endY = dm.heightPixels * 0.3f
        }
        return swipe(cx, startY, cx, endY, 320L)
    }

    fun takeScreenshotAction(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    fun lockScreenAction(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }
}
