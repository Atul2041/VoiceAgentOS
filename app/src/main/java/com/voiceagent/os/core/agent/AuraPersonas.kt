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
    val surfaceVariantHex: Long,
    val personaGroup: String = "Aura",
    val lookTitle: String = label,
    val tagline: String = "A warm, intelligent companion who stays with you all day.",
    val caption: String = ""
) {
    SAREE(
        id = "saree",
        label = "AURA Saree",
        primaryHex = 0xFFF2BE66,
        secondaryHex = 0xFF7EB89E,
        tertiaryHex = 0xFFFCE3A4,
        bgHex = 0xFF0A1128,
        surfaceHex = 0xFF162042,
        surfaceVariantHex = 0xFF23305C,
        personaGroup = "Aura",
        lookTitle = "AURA — saree",
        tagline = "A warm, helpful companion who stays with you all day.",
        caption = "Sage-green & gold silk saree, moonlit lanterns"
    ),
    URMILA(
        id = "urmila",
        label = "Urmila Royal Saree",
        primaryHex = 0xFFF3C66E,
        secondaryHex = 0xFFD9466E,
        tertiaryHex = 0xFFFFE1A8,
        bgHex = 0xFF140814,
        surfaceHex = 0xFF281020,
        surfaceVariantHex = 0xFF3E1930,
        personaGroup = "Urmila",
        lookTitle = "Urmila — royal saree",
        tagline = "Graceful traditional companion styled with Banarasi silk, jhumkas & nath.",
        caption = "Crimson & gold Banarasi saree, jhumkas, delicate nath, bindi & rose lips"
    ),
    STUDIO(
        id = "studio",
        label = "AURA Cyber",
        primaryHex = 0xFF38BDF8,
        secondaryHex = 0xFF818CF8,
        tertiaryHex = 0xFF2DD4BF,
        bgHex = 0xFF060B16,
        surfaceHex = 0xFF111B33,
        surfaceVariantHex = 0xFF1E2D4D,
        personaGroup = "Aura",
        lookTitle = "AURA — cyber",
        tagline = "A sharp, futuristic assistant built for coding and speed.",
        caption = "Midnight cyan cyber jacket, starry horizon"
    ),
    VIOLET(
        id = "violet",
        label = "AURA Violet",
        primaryHex = 0xFFA78BFA,
        secondaryHex = 0xFFE879F9,
        tertiaryHex = 0xFF38BDF8,
        bgHex = 0xFF0C071A,
        surfaceHex = 0xFF191133,
        surfaceVariantHex = 0xFF2A1D4E,
        personaGroup = "Aura",
        lookTitle = "AURA — violet",
        tagline = "A calm cosmic companion for deep thinking and study.",
        caption = "Starlight lavender gown, glowing fireflies"
    ),
    GREEN(
        id = "green",
        label = "AURA Green",
        primaryHex = 0xFF34D399,
        secondaryHex = 0xFF10B981,
        tertiaryHex = 0xFF38BDF8,
        bgHex = 0xFF051412,
        surfaceHex = 0xFF0D2621,
        surfaceVariantHex = 0xFF173D35,
        personaGroup = "Aura",
        lookTitle = "AURA — green",
        tagline = "A gentle, cozy everyday friend for notes and routines.",
        caption = "Emerald knit cardigan, warm garden lanterns"
    ),
    JARVIS(
        id = "jarvis",
        label = "Jarvis Gold",
        primaryHex = 0xFFFBBF24,
        secondaryHex = 0xFFF97316,
        tertiaryHex = 0xFF38BDF8,
        bgHex = 0xFF0A0E1A,
        surfaceHex = 0xFF181C2C,
        surfaceVariantHex = 0xFF2A2E42,
        personaGroup = "Jarvis",
        lookTitle = "Jarvis — gold",
        tagline = "Executive command intelligence with orbital precision.",
        caption = "Obsidian & gold armor, glowing orbital rings"
    ),
    VENOM(
        id = "venom",
        label = "Venom Crimson",
        primaryHex = 0xFFF43F5E,
        secondaryHex = 0xFFFB7185,
        tertiaryHex = 0xFFA855F7,
        bgHex = 0xFF0E060C,
        surfaceHex = 0xFF210D16,
        surfaceVariantHex = 0xFF361624,
        personaGroup = "Venom",
        lookTitle = "Venom — crimson",
        tagline = "Bold, fearless guardian core for unstoppable multitasking.",
        caption = "Tactical obsidian armor, crimson energy veins"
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
            } ?: SAREE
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
