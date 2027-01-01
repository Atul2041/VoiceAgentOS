package com.voiceagent.os.core.voice

enum class AgentState(val label: String) {
    IDLE("तैयार हूँ — बोलने के लिए माइक दबाएँ"),
    LISTENING("सुन रहा हूँ..."),
    THINKING("सोच रहा हूँ..."),
    SPEAKING("जवाब दे रहा हूँ...")
}

data class AgentLogEntry(
    val id: Long,
    val speaker: String,
    val text: String
)
