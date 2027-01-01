package com.voiceagent.os.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.core.voice.AgentState
import kotlinx.coroutines.delay

@Composable
fun AuraSplashScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(700),
        label = "splashAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.82f,
        animationSpec = tween(800),
        label = "splashScale"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(1700L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF060B16), Color(0xFF0B1120), Color(0xFF111C35))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(alpha)
                .scale(scale)
        ) {
            AuraCharacterView(
                agentState = AgentState.IDLE,
                rmsLevel = 0.2f,
                modifier = Modifier.size(160.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "AURA AI",
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp,
                color = Color(0xFF38BDF8)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "आपका पर्सनल मोबाइल एजेंट",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
fun AuraCharacterView(
    agentState: AgentState,
    rmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "auraChar")

    val breath by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRot"
    )

    val mouthWave by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(220, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouthWave"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3400L)
            isBlinking = true
            delay(140L)
            isBlinking = false
        }
    }

    val auraColor = when (agentState) {
        AgentState.LISTENING -> Color(0xFF34D399)
        AgentState.THINKING -> Color(0xFFFBBF24)
        AgentState.SPEAKING -> Color(0xFF818CF8)
        AgentState.IDLE -> Color(0xFF38BDF8)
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
                    auraColor.copy(alpha = 0.28f + rmsLevel * 0.25f),
                    auraColor.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = radius * 1.15f
            ),
            radius = radius * 1.15f,
            center = Offset(cx, cy)
        )

        // Jarvis outer arc ring
        drawArc(
            color = auraColor.copy(alpha = 0.65f),
            startAngle = ringRotation,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = auraColor.copy(alpha = 0.45f),
            startAngle = ringRotation + 180f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.9f, cy - radius * 0.9f),
            size = Size(radius * 1.8f, radius * 1.8f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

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
                colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A))
            )
        )
        drawPath(
            path = shoulderPath,
            color = auraColor.copy(alpha = 0.7f),
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Humanoid Head / Face silhouette
        val headW = radius * 0.68f
        val headH = radius * 0.82f
        val headTop = cy - radius * 0.52f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1E3A5F), Color(0xFF0F172A))
            ),
            topLeft = Offset(cx - headW / 2f, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headW * 0.45f, headW * 0.45f)
        )
        drawRoundRect(
            color = auraColor,
            topLeft = Offset(cx - headW / 2f, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headW * 0.45f, headW * 0.45f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Expressive Eyes (blink naturally)
        val eyeY = headTop + headH * 0.42f
        val eyeOffsetX = headW * 0.22f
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

        // Expressive Mouth / Voice Equalizer when speaking or listening
        val mouthY = headTop + headH * 0.72f
        val mouthW = headW * 0.34f
        val mouthH = when (agentState) {
            AgentState.SPEAKING -> (3f + mouthWave * 9f).dp.toPx()
            AgentState.LISTENING -> (3f + rmsLevel * 8f).dp.toPx()
            else -> 2.5.dp.toPx()
        }
        drawRoundRect(
            color = auraColor.copy(alpha = 0.9f),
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
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mayaWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val active = agentState == AgentState.LISTENING || agentState == AgentState.SPEAKING
    val energy = when (agentState) {
        AgentState.LISTENING -> (0.25f + rmsLevel * 0.75f)
        AgentState.SPEAKING -> 0.7f
        AgentState.THINKING -> 0.35f
        AgentState.IDLE -> 0.12f
    }

    Canvas(modifier = modifier) {
        val barCount = 24
        val gap = size.width / (barCount * 2f)
        val barW = gap
        val cy = size.height / 2f
        for (i in 0 until barCount) {
            val norm = kotlin.math.sin(phase + i * 0.55f).toFloat()
            val hFactor = if (active) (0.25f + kotlin.math.abs(norm) * energy) else 0.12f
            val bh = (size.height * hFactor).coerceAtLeast(3.dp.toPx())
            val x = i * (barW + gap) + gap / 2f
            val color = Brush.verticalGradient(
                colors = listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF34D399))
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
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HudMetricChip("RAM", "${(ramUsedPct * 100).toInt()}%", ramUsedPct, Modifier.weight(1f))
        HudMetricChip("BAT", "$batteryPct%", batteryPct / 100f, Modifier.weight(1f), invertGood = true)
        HudMetricChip("STR", "${(storageUsedPct * 100).toInt()}%", storageUsedPct, Modifier.weight(1f))
    }
}

@Composable
private fun HudMetricChip(
    label: String,
    valueText: String,
    fraction: Float,
    modifier: Modifier = Modifier,
    invertGood: Boolean = false
) {
    val barColor = if (invertGood) {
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
            .background(Color(0xFF0F172A), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .border(
                width = 1.dp,
                color = Color(0xFF1E3A5F),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, fontSize = 10.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
            Text(text = valueText, fontSize = 10.sp, color = barColor, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color(0xFF1E293B), androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                    .height(3.dp)
                    .background(barColor, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
            )
        }
    }
}
