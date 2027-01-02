package com.voiceagent.os.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.voiceagent.os.R
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.voice.AgentState
import kotlin.math.PI
import kotlin.math.sin

fun personaFullDrawable(theme: AuraCharacterTheme): Int = when (theme) {
    AuraCharacterTheme.SAREE -> R.drawable.aura_full_saree
    AuraCharacterTheme.URMILA -> R.drawable.aura_full_urmila
    AuraCharacterTheme.STUDIO -> R.drawable.aura_full_studio
    AuraCharacterTheme.VIOLET -> R.drawable.aura_full_violet
    AuraCharacterTheme.GREEN -> R.drawable.aura_full_green
    AuraCharacterTheme.JARVIS -> R.drawable.aura_full_jarvis
    AuraCharacterTheme.VENOM -> R.drawable.aura_full_venom
}

fun personaThumbDrawable(theme: AuraCharacterTheme): Int = when (theme) {
    AuraCharacterTheme.SAREE -> R.drawable.aura_full_saree
    AuraCharacterTheme.URMILA -> R.drawable.aura_full_urmila
    AuraCharacterTheme.STUDIO -> R.drawable.aura_avatar_studio
    AuraCharacterTheme.VIOLET -> R.drawable.aura_avatar_violet
    AuraCharacterTheme.GREEN -> R.drawable.aura_avatar_green
    AuraCharacterTheme.JARVIS -> R.drawable.aura_avatar_jarvis
    AuraCharacterTheme.VENOM -> R.drawable.aura_avatar_venom
}

private data class FloatingLantern(
    val xFraction: Float,
    val speed: Float,
    val phase: Float,
    val sizeDp: Float,
    val swayAmp: Float
)

private data class TwinkleStar(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val phase: Float
)

/**
 * Full-bleed living animated companion stage inspired by modern moonlit portrait HUDs.
 * Smooth breathing motion, gentle sway, rising warm glowing lanterns, twinkling stars,
 * voice-reactive halo glow, and seamless top/bottom gradient blending for frosted cards.
 */
@Composable
fun AuraCompanionStage(
    theme: AuraCharacterTheme,
    agentState: AgentState = AgentState.IDLE,
    rmsLevel: Float = 0f,
    modifier: Modifier = Modifier,
    bottomFadeAlpha: Float = 0.94f,
    showAmbientEffects: Boolean = true,
    showPortrait: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "aura_stage")

    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (agentState) {
                    AgentState.SPEAKING -> 520
                    AgentState.LISTENING -> 680
                    AgentState.THINKING -> 900
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_pulse"
    )

    val lanterns = remember {
        listOf(
            FloatingLantern(0.08f, 1.0f, 0.05f, 11f, 0.018f),
            FloatingLantern(0.22f, 0.72f, 0.41f, 8f, 0.012f),
            FloatingLantern(0.76f, 0.85f, 0.22f, 10f, 0.016f),
            FloatingLantern(0.89f, 1.15f, 0.68f, 7f, 0.010f),
            FloatingLantern(0.62f, 0.62f, 0.84f, 6f, 0.014f),
            FloatingLantern(0.35f, 0.92f, 0.55f, 6f, 0.011f)
        )
    }

    val stars = remember {
        listOf(
            TwinkleStar(0.11f, 0.12f, 2.2f, 0.1f),
            TwinkleStar(0.27f, 0.08f, 1.6f, 0.5f),
            TwinkleStar(0.45f, 0.16f, 1.9f, 0.9f),
            TwinkleStar(0.64f, 0.11f, 2.4f, 0.3f),
            TwinkleStar(0.84f, 0.22f, 1.7f, 0.7f),
            TwinkleStar(0.18f, 0.29f, 1.5f, 0.4f),
            TwinkleStar(0.92f, 0.15f, 2.0f, 0.2f),
            TwinkleStar(0.53f, 0.06f, 1.5f, 0.8f),
            TwinkleStar(0.72f, 0.28f, 1.8f, 0.6f)
        )
    }

    val voiceBoost = (rmsLevel.coerceIn(0f, 1f) * 0.022f)
    val scale = 1.015f + (breath * 0.026f) + voiceBoost +
        if (agentState == AgentState.SPEAKING) 0.01f * pulse else 0f
    val translateY = (-8f + breath * 14f)

    Box(modifier = modifier.fillMaxSize().background(theme.bgColor)) {
        if (showPortrait) {
            // Crossfade smoothly when user switches Persona
            Crossfade(
                targetState = theme,
                animationSpec = tween(550),
                label = "persona_crossfade"
            ) { target ->
                Image(
                    painter = painterResource(id = personaFullDrawable(target)),
                    contentDescription = target.lookTitle,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationY = translateY
                        }
                )
            }
        }

        // Animated voice-reactive aura glow + rising lanterns + twinkling stars
        if (showAmbientEffects) {
            val glowColor = when (agentState) {
                AgentState.LISTENING -> Color(0xFF38BDF8)
                AgentState.SPEAKING -> theme.primaryColor
                AgentState.THINKING -> Color(0xFFA78BFA)
                else -> theme.primaryColor
            }
            val glowStrength = when (agentState) {
                AgentState.LISTENING, AgentState.SPEAKING -> 0.24f + pulse * 0.18f
                AgentState.THINKING -> 0.20f + pulse * 0.12f
                else -> 0.08f + breath * 0.05f
            }
            val lanternTint = if (theme == AuraCharacterTheme.VENOM) Color(0xFFFB7185) else Color(0xFFFBBF24)

            Canvas(modifier = Modifier.fillMaxSize()) {
                // Soft breathing aura ring around upper body
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = glowStrength), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.36f),
                        radius = size.width * (0.48f + pulse * 0.08f)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = size.width * 0.62f
                )

                // Twinkling stars
                stars.forEach { s ->
                    val tw = (0.35f + 0.65f * ((sin((drift * 4f + s.phase) * 2f * PI).toFloat() + 1f) * 0.5f))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f * tw),
                        radius = s.radius * density * 0.6f,
                        center = Offset(size.width * s.xFraction, size.height * s.yFraction)
                    )
                }

                // Gently rising glowing lanterns
                lanterns.forEach { l ->
                    val yProg = ((drift * l.speed + l.phase) % 1f)
                    val y = size.height * (0.78f - yProg * 0.72f)
                    val x = size.width * (l.xFraction + sin((yProg + l.phase) * 4f * PI).toFloat() * l.swayAmp)
                    val alpha = sin(yProg * PI).toFloat().coerceIn(0f, 1f) * 0.72f
                    val r = l.sizeDp * density * 0.45f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(lanternTint.copy(alpha = alpha * 0.65f), Color.Transparent),
                            center = Offset(x, y),
                            radius = r * 2.8f
                        ),
                        center = Offset(x, y),
                        radius = r * 2.8f
                    )
                    drawOval(
                        color = Color(0xFFFFF3C4).copy(alpha = alpha),
                        topLeft = Offset(x - r * 0.55f, y - r * 0.72f),
                        size = Size(r * 1.1f, r * 1.44f)
                    )
                }
            }
        }

        // Top subtle vignette for crisp greeting/header legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to theme.bgColor.copy(alpha = 0.68f),
                        0.18f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.76f to theme.bgColor.copy(alpha = bottomFadeAlpha * 0.72f),
                        1f to theme.bgColor.copy(alpha = bottomFadeAlpha)
                    )
                )
        )
    }
}
