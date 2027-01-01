package com.voiceagent.os.core.agent

import androidx.compose.ui.graphics.Color

enum class AuraCharacterTheme(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long,
    val bgHex: Long,
    val surfaceHex: Long,
    val surfaceVariantHex: Long
) {
    STUDIO(
        id = "studio",
        label = "AURA Studio",
        primaryHex = 0xFF38BDF8,
        secondaryHex = 0xFF818CF8,
        tertiaryHex = 0xFF2DD4BF,
        bgHex = 0xFF060B16,
        surfaceHex = 0xFF0F172A,
        surfaceVariantHex = 0xFF1E293B
    ),
    GREEN(
        id = "green",
        label = "AURA Green",
        primaryHex = 0xFF34D399,
        secondaryHex = 0xFF10B981,
        tertiaryHex = 0xFF38BDF8,
        bgHex = 0xFF04120E,
        surfaceHex = 0xFF0A201A,
        surfaceVariantHex = 0xFF133329
    ),
    VIOLET(
        id = "violet",
        label = "AURA Violet",
        primaryHex = 0xFFA78BFA,
        secondaryHex = 0xFFE879F9,
        tertiaryHex = 0xFF38BDF8,
        bgHex = 0xFF0C071A,
        surfaceHex = 0xFF170E2E,
        surfaceVariantHex = 0xFF261947
    ),
    JARVIS(
        id = "jarvis",
        label = "Jarvis Gold",
        primaryHex = 0xFFFBBF24,
        secondaryHex = 0xFFF97316,
        tertiaryHex = 0xFF38BDF8,
        bgHex = 0xFF120C04,
        surfaceHex = 0xFF1F1608,
        surfaceVariantHex = 0xFF30220D
    ),
    VENOM(
        id = "venom",
        label = "Venom Crimson",
        primaryHex = 0xFFF43F5E,
        secondaryHex = 0xFFFB7185,
        tertiaryHex = 0xFFA855F7,
        bgHex = 0xFF13060A,
        surfaceHex = 0xFF220B12,
        surfaceVariantHex = 0xFF35131E
    );

    val primaryColor: Color get() = Color(primaryHex)
    val secondaryColor: Color get() = Color(secondaryHex)
    val tertiaryColor: Color get() = Color(tertiaryHex)
    val bgColor: Color get() = Color(bgHex)
    val surfaceColor: Color get() = Color(surfaceHex)
    val surfaceVariantColor: Color get() = Color(surfaceVariantHex)

    companion object {
        fun fromId(value: String?): AuraCharacterTheme =
            entries.firstOrNull {
                it.id.equals(value?.trim(), ignoreCase = true) ||
                    it.name.equals(value?.trim(), ignoreCase = true) ||
                    it.label.contains(value.orEmpty().trim(), ignoreCase = true)
            } ?: STUDIO
    }
}

enum class AuraPersonality(
    val id: String,
    val label: String,
    val promptInstruction: String,
    val ttsPitch: Float,
    val ttsRate: Float
) {
    PROFESSIONAL(
        id = "professional",
        label = "Professional",
        promptInstruction = "Tone: crisp, executive, calm, and precise. Answer directly with zero fluff.",
        ttsPitch = 1.0f,
        ttsRate = 1.03f
    ),
    FRIENDLY(
        id = "friendly",
        label = "Friendly",
        promptInstruction = "Tone: warm, supportive, natural Hinglish companion (helpful and upbeat, yet still concise).",
        ttsPitch = 1.12f,
        ttsRate = 1.0f
    ),
    VENOM(
        id = "venom",
        label = "Venom",
        promptInstruction = "Tone: bold, sharp, witty, ultra-confident edge — respectful to the user, fearless toward tasks, still concise.",
        ttsPitch = 0.80f,
        ttsRate = 0.96f
    );

    companion object {
        fun fromId(value: String?): AuraPersonality =
            entries.firstOrNull {
                it.id.equals(value?.trim(), ignoreCase = true) ||
                    it.name.equals(value?.trim(), ignoreCase = true)
            } ?: PROFESSIONAL
    }
}
