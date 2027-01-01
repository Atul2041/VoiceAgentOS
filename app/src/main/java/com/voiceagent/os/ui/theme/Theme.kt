package com.voiceagent.os.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.voiceagent.os.core.agent.AuraCharacterTheme

@Composable
fun VoiceAgentTheme(
    characterTheme: AuraCharacterTheme = AuraCharacterTheme.STUDIO,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = characterTheme.primaryColor,
        onPrimary = Color(0xFF04131E),
        secondary = characterTheme.secondaryColor,
        onSecondary = Color(0xFF0B0E24),
        tertiary = characterTheme.tertiaryColor,
        background = characterTheme.bgColor,
        surface = characterTheme.surfaceColor,
        surfaceVariant = characterTheme.surfaceVariantColor,
        onBackground = Color(0xFFF1F5F9),
        onSurface = Color(0xFFF1F5F9),
        onSurfaceVariant = Color(0xFF94A3B8),
        error = Color(0xFFF87171)
    )
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
