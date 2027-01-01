package com.voiceagent.os.core.agent

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WhiteboardLesson(
    val title: String = "Pythagoras Theorem",
    val formula: String = "a² + b² = c²",
    val diagramType: String = "triangle", // "triangle", "flow", "cycle", "bullets"
    val steps: List<String> = listOf(
        "समकोण त्रिभुज (Right Triangle) में एक कोण 90° का होता है।",
        "सबसे लंबी भुजा को कर्ण (Hypotenuse = c) कहते हैं।",
        "बाकी दो भुजाएँ आधार (a) और लंब (b) हैं।",
        "उदाहरण: यदि a = 3 और b = 4, तो c² = 9 + 16 = 25 → c = 5।"
    ),
    val sessionId: Long = System.currentTimeMillis()
)

object WhiteboardState {
    private val _lesson = MutableStateFlow(WhiteboardLesson())
    val lesson: StateFlow<WhiteboardLesson> = _lesson.asStateFlow()

    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    fun present(
        title: String,
        formula: String,
        diagramType: String,
        steps: List<String>
    ) {
        _lesson.value = WhiteboardLesson(
            title = title.ifBlank { "AURA Whiteboard" },
            formula = formula,
            diagramType = diagramType.lowercase().ifBlank { "bullets" },
            steps = steps.ifEmpty { listOf("कोई स्टेप नहीं दिया गया।") },
            sessionId = System.currentTimeMillis()
        )
        _isOpen.value = true
    }

    fun close() {
        _isOpen.value = false
    }
}
