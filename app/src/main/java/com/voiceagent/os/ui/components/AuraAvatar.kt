package com.voiceagent.os.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.R
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.voice.AgentState
import kotlinx.coroutines.delay

@Composable
fun MayaHudBackground(
    characterTheme: AuraCharacterTheme,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val gridStep = 34.dp.toPx()
        val lineColor = characterTheme.primaryColor.copy(alpha = 0.055f)
        var x = 0f
        while (x < size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += gridStep
        }
        var y = 0f
        while (y < size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += gridStep
        }
        // Subtle radial ambient core glow behind orb area
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    characterTheme.primaryColor.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(size.width / 2f, size.height * 0.22f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width / 2f, size.height * 0.22f)
        )
    }
}

@Composable
fun AuraSplashScreen(
    assistantName: String = "AURA AI",
    characterTheme: AuraCharacterTheme = AuraCharacterTheme.STUDIO,
    useAnimeArtwork: Boolean = true,
    onFinished: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(650),
        label = "splashAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.82f,
        animationSpec = tween(750),
        label = "splashScale"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(1500L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(characterTheme.bgColor, characterTheme.surfaceColor, characterTheme.bgColor)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        MayaHudBackground(characterTheme = characterTheme)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(alpha)
                .scale(scale)
        ) {
            AuraCharacterView(
                agentState = AgentState.IDLE,
                rmsLevel = 0.25f,
                characterTheme = characterTheme,
                useAnimeArtwork = useAnimeArtwork,
                modifier = Modifier.size(192.dp)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = assistantName.uppercase(),
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                color = characterTheme.primaryColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "FREE OPEN-SOURCE AI OS • v2.1",
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
fun AuraCharacterView(
    agentState: AgentState,
    rmsLevel: Float,
    characterTheme: AuraCharacterTheme = AuraCharacterTheme.STUDIO,
    useAnimeArtwork: Boolean = true,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "auraChar")

    val breath by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRot"
    )

    val innerRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "innerRot"
    )

    val mouthWave by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(210, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouthWave"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200L)
            isBlinking = true
            delay(135L)
            isBlinking = false
        }
    }

    val auraColor = when (agentState) {
        AgentState.LISTENING -> Color(0xFF34D399)
        AgentState.THINKING -> Color(0xFFFBBF24)
        AgentState.SPEAKING -> characterTheme.secondaryColor
        AgentState.IDLE -> characterTheme.primaryColor
    }

    if (useAnimeArtwork) {
        val portraitRes = when (characterTheme) {
            AuraCharacterTheme.SAREE -> R.drawable.aura_full_saree
            AuraCharacterTheme.URMILA -> R.drawable.aura_full_urmila
            AuraCharacterTheme.STUDIO -> R.drawable.aura_avatar_studio
            AuraCharacterTheme.GREEN -> R.drawable.aura_avatar_green
            AuraCharacterTheme.VIOLET -> R.drawable.aura_avatar_violet
            AuraCharacterTheme.JARVIS -> R.drawable.aura_avatar_jarvis
            AuraCharacterTheme.VENOM -> R.drawable.aura_avatar_venom
        }
        val activeScale = when (agentState) {
            AgentState.SPEAKING -> breath + (mouthWave * 0.028f)
            AgentState.LISTENING -> breath + (rmsLevel * 0.045f)
            else -> breath
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            // Outer rotating holographic HUD rings & reactive glow
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = (minOf(size.width, size.height) / 2f) * 0.94f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = if (agentState != AgentState.IDLE) 0.42f else 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius * 1.15f
                    ),
                    radius = radius * 1.15f,
                    center = Offset(cx, cy)
                )
                val segCount = 36
                for (i in 0 until segCount) {
                    val angleDeg = i * (360f / segCount) + ringRotation * 0.25f
                    val rad = Math.toRadians(angleDeg.toDouble())
                    val rIn = if (i % 3 == 0) radius * 0.91f else radius * 0.95f
                    val rOut = radius * 1.02f
                    drawLine(
                        color = auraColor.copy(alpha = if (i % 3 == 0) 0.72f else 0.26f),
                        start = Offset(cx + (rIn * kotlin.math.cos(rad)).toFloat(), cy + (rIn * kotlin.math.sin(rad)).toFloat()),
                        end = Offset(cx + (rOut * kotlin.math.cos(rad)).toFloat(), cy + (rOut * kotlin.math.sin(rad)).toFloat()),
                        strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.dp.toPx()
                    )
                }
                drawArc(
                    color = auraColor.copy(alpha = 0.9f),
                    startAngle = ringRotation,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(cx - radius * 0.94f, cy - radius * 0.94f),
                    size = Size(radius * 1.88f, radius * 1.88f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = characterTheme.tertiaryColor.copy(alpha = 0.7f),
                    startAngle = innerRotation,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(cx - radius * 0.88f, cy - radius * 0.88f),
                    size = Size(radius * 1.76f, radius * 1.76f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            // Original 3D/Anime Portrait with breathing + reactive pulse
            Image(
                painter = painterResource(id = portraitRes),
                contentDescription = characterTheme.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize(0.76f)
                    .scale(activeScale)
                    .clip(CircleShape)
                    .border(2.5.dp, auraColor.copy(alpha = 0.9f), CircleShape)
            )
        }
        return
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = (minOf(w, h) / 2f) * 0.88f * breath

        // Outer holographic aura glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auraColor.copy(alpha = 0.34f + rmsLevel * 0.28f),
                    auraColor.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = radius * 1.18f
            ),
            radius = radius * 1.18f,
            center = Offset(cx, cy)
        )

        // Outer HUD tick ring (Maya-UI style quantum ring)
        val segCount = 36
        for (i in 0 until segCount) {
            val angleDeg = i * (360f / segCount) + ringRotation * 0.2f
            val rad = Math.toRadians(angleDeg.toDouble())
            val rIn = if (i % 3 == 0) radius * 0.94f else radius * 0.98f
            val rOut = radius * 1.05f
            drawLine(
                color = auraColor.copy(alpha = if (i % 3 == 0) 0.55f else 0.20f),
                start = Offset(cx + (rIn * kotlin.math.cos(rad)).toFloat(), cy + (rIn * kotlin.math.sin(rad)).toFloat()),
                end = Offset(cx + (rOut * kotlin.math.cos(rad)).toFloat(), cy + (rOut * kotlin.math.sin(rad)).toFloat()),
                strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
            )
        }

        // Rotating primary & counter arcs
        drawArc(
            color = auraColor.copy(alpha = 0.78f),
            startAngle = ringRotation,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = auraColor.copy(alpha = 0.55f),
            startAngle = ringRotation + 180f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = characterTheme.tertiaryColor.copy(alpha = 0.5f),
            startAngle = innerRotation,
            sweepAngle = 65f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.87f, cy - radius * 0.87f),
            size = Size(radius * 1.74f, radius * 1.74f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )

        if (characterTheme == AuraCharacterTheme.JARVIS) {
            // Arc Reactor core design for Jarvis Gold skin
            drawCircle(
                color = auraColor.copy(alpha = 0.25f),
                radius = radius * 0.62f,
                center = Offset(cx, cy),
                style = Stroke(width = 6.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, auraColor, Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius * (0.34f + rmsLevel * 0.14f)
                ),
                radius = radius * (0.34f + rmsLevel * 0.14f),
                center = Offset(cx, cy)
            )
            val triPath = Path().apply {
                moveTo(cx, cy + radius * 0.42f)
                lineTo(cx - radius * 0.36f, cy - radius * 0.22f)
                lineTo(cx + radius * 0.36f, cy - radius * 0.22f)
                close()
            }
            drawPath(triPath, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 3.dp.toPx()))
            return@Canvas
        }

        // Humanoid Shoulders
        val shoulderPath = Path().apply {
            moveTo(cx - radius * 0.56f, cy + radius * 0.72f)
            quadraticTo(cx, cy + radius * 0.34f, cx + radius * 0.56f, cy + radius * 0.72f)
            lineTo(cx + radius * 0.46f, cy + radius * 0.84f)
            quadraticTo(cx, cy + radius * 0.58f, cx - radius * 0.46f, cy + radius * 0.84f)
            close()
        }
        drawPath(
            path = shoulderPath,
            brush = Brush.verticalGradient(
                colors = listOf(characterTheme.surfaceVariantColor, characterTheme.bgColor)
            )
        )
        drawPath(
            path = shoulderPath,
            color = auraColor.copy(alpha = 0.7f),
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Humanoid Head / Visor silhouette
        val headW = radius * 0.66f
        val headH = radius * 0.80f
        val headTop = cy - radius * 0.50f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(characterTheme.surfaceVariantColor, characterTheme.surfaceColor)
            ),
            topLeft = Offset(cx - headW / 2f, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headW * 0.46f, headW * 0.46f)
        )
        drawRoundRect(
            color = auraColor,
            topLeft = Offset(cx - headW / 2f, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headW * 0.46f, headW * 0.46f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Expressive Eyes (sharp symbiote style for Venom, glowing visor eyes for others)
        val eyeY = headTop + headH * 0.42f
        val eyeOffsetX = headW * 0.22f
        if (characterTheme == AuraCharacterTheme.VENOM && !isBlinking) {
            val leftEye = Path().apply {
                moveTo(cx - eyeOffsetX - 10.dp.toPx(), eyeY - 6.dp.toPx())
                lineTo(cx - 4.dp.toPx(), eyeY + 3.dp.toPx())
                lineTo(cx - eyeOffsetX - 2.dp.toPx(), eyeY + 7.dp.toPx())
                close()
            }
            val rightEye = Path().apply {
                moveTo(cx + eyeOffsetX + 10.dp.toPx(), eyeY - 6.dp.toPx())
                lineTo(cx + 4.dp.toPx(), eyeY + 3.dp.toPx())
                lineTo(cx + eyeOffsetX + 2.dp.toPx(), eyeY + 7.dp.toPx())
                close()
            }
            drawPath(leftEye, color = Color.White)
            drawPath(rightEye, color = Color.White)
        } else {
            val eyeH = if (isBlinking) 2.dp.toPx() else 7.dp.toPx()
            val eyeW = 11.dp.toPx()
            drawRoundRect(
                color = auraColor,
                topLeft = Offset(cx - eyeOffsetX - eyeW / 2f, eyeY - eyeH / 2f),
                size = Size(eyeW, eyeH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = auraColor,
                topLeft = Offset(cx + eyeOffsetX - eyeW / 2f, eyeY - eyeH / 2f),
                size = Size(eyeW, eyeH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }

        // Expressive Mouth / Voice Equalizer when speaking or listening
        val mouthY = headTop + headH * 0.72f
        val mouthW = headW * 0.34f
        val mouthH = when (agentState) {
            AgentState.SPEAKING -> (3f + mouthWave * 9f).dp.toPx()
            AgentState.LISTENING -> (3f + rmsLevel * 8f).dp.toPx()
            else -> 2.5.dp.toPx()
        }
        drawRoundRect(
            color = auraColor.copy(alpha = 0.92f),
            topLeft = Offset(cx - mouthW / 2f, mouthY - mouthH / 2f),
            size = Size(mouthW, mouthH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
    }
}

@Composable
fun MayaAudioWaveform(
    agentState: AgentState,
    rmsLevel: Float,
    characterTheme: AuraCharacterTheme = AuraCharacterTheme.STUDIO,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mayaWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val active = agentState == AgentState.LISTENING || agentState == AgentState.SPEAKING
    val energy = when (agentState) {
        AgentState.LISTENING -> (0.28f + rmsLevel * 0.72f)
        AgentState.SPEAKING -> 0.76f
        AgentState.THINKING -> 0.38f
        AgentState.IDLE -> 0.14f
    }

    Canvas(modifier = modifier) {
        val barCount = 28
        val gap = size.width / (barCount * 2f)
        val barW = gap
        val cy = size.height / 2f
        for (i in 0 until barCount) {
            val norm = kotlin.math.sin(phase + i * 0.52f).toFloat()
            val hFactor = if (active) (0.24f + kotlin.math.abs(norm) * energy) else 0.14f
            val bh = (size.height * hFactor).coerceAtLeast(3.dp.toPx())
            val x = i * (barW + gap) + gap / 2f
            val color = Brush.verticalGradient(
                colors = listOf(
                    characterTheme.primaryColor,
                    characterTheme.secondaryColor,
                    characterTheme.tertiaryColor
                )
            )
            drawRoundRect(
                brush = color,
                topLeft = Offset(x, cy - bh / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}

@Composable
fun MayaHudTelemetryBar(
    ramUsedPct: Float,
    batteryPct: Int,
    storageUsedPct: Float,
    netKbps: Int = 0,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HudMetricChip("RAM", "${(ramUsedPct * 100).toInt()}%", ramUsedPct, Modifier.weight(1f))
        HudMetricChip("BAT", "$batteryPct%", batteryPct / 100f, Modifier.weight(1f), invertGood = true)
        HudMetricChip("STR", "${(storageUsedPct * 100).toInt()}%", storageUsedPct, Modifier.weight(1f))
        HudMetricChip(
            "NET",
            if (netKbps >= 1024) "${netKbps / 1024}MB/s" else "${netKbps}KB/s",
            (netKbps / 500f).coerceIn(0.08f, 1f),
            Modifier.weight(1.1f),
            forceAccent = true
        )
    }
}

@Composable
fun MayaServiceStatusStrip(
    accActive: Boolean,
    notifActive: Boolean,
    orbActive: Boolean,
    wakeActive: Boolean,
    autoReplyActive: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A1220).copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusLed("ACC", accActive)
        StatusLed("NOTIF", notifActive)
        StatusLed("ORB", orbActive)
        StatusLed("WAKE", wakeActive)
        StatusLed("REPLY", autoReplyActive)
    }
}

@Composable
private fun StatusLed(label: String, active: Boolean) {
    val dot = if (active) Color(0xFF34D399) else Color(0xFF475569)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dot, CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Color(0xFFE2E8F0) else Color(0xFF64748B)
        )
    }
}

@Composable
private fun HudMetricChip(
    label: String,
    valueText: String,
    fraction: Float,
    modifier: Modifier = Modifier,
    invertGood: Boolean = false,
    forceAccent: Boolean = false
) {
    val barColor = if (forceAccent) {
        MaterialTheme.colorScheme.primary
    } else if (invertGood) {
        when {
            fraction > 0.5f -> Color(0xFF34D399)
            fraction > 0.2f -> Color(0xFFFBBF24)
            else -> Color(0xFFF87171)
        }
    } else {
        when {
            fraction < 0.65f -> Color(0xFF34D399)
            fraction < 0.85f -> Color(0xFFFBBF24)
            else -> Color(0xFFF87171)
        }
    }
    Column(
        modifier = modifier
            .background(Color(0xFF0A1220).copy(alpha = 0.86f), RoundedCornerShape(10.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 7.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, fontSize = 9.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
            Text(text = valueText, fontSize = 9.sp, color = barColor, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color(0xFF1E293B), RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.06f, 1f))
                    .height(3.dp)
                    .background(barColor, RoundedCornerShape(2.dp))
            )
        }
    }
}
