package com.voiceagent.os.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.core.agent.WhiteboardState
import kotlinx.coroutines.delay

@Composable
fun MayaWhiteboardOverlay(
    onClose: () -> Unit,
    onSpeakLesson: (String) -> Unit
) {
    val lesson by WhiteboardState.lesson.collectAsState()
    var visibleSteps by remember(lesson.sessionId) { mutableIntStateOf(0) }
    var replayTick by remember(lesson.sessionId) { mutableIntStateOf(0) }

    LaunchedEffect(lesson.sessionId, replayTick) {
        visibleSteps = 0
        for (i in 1..lesson.steps.size) {
            delay(550L)
            visibleSteps = i
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val accent2 = MaterialTheme.colorScheme.tertiary

    Surface(
        color = Color(0xFF07111A),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C1826))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AURA Whiteboard",
                        fontSize = 11.sp,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                IconButton(onClick = { replayTick++ }) {
                    Icon(Icons.Default.Replay, contentDescription = "Replay", tint = accent)
                }
                IconButton(
                    onClick = {
                        val narration = buildString {
                            append(lesson.title).append(". ")
                            if (lesson.formula.isNotBlank()) append("फ़ॉर्मूला है ").append(lesson.formula).append(". ")
                            append(lesson.steps.joinToString(". "))
                        }
                        onSpeakLesson(narration)
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak", tint = accent2)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Diagram Canvas Board
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .background(Color(0xFF0B1C28), RoundedCornerShape(16.dp))
                        .border(1.5.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    // Chalkboard grid
                    val step = 28.dp.toPx()
                    var gx = 0f
                    while (gx < size.width) {
                        drawLine(Color.White.copy(alpha = 0.04f), Offset(gx, 0f), Offset(gx, size.height))
                        gx += step
                    }
                    var gy = 0f
                    while (gy < size.height) {
                        drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, gy), Offset(size.width, gy))
                        gy += step
                    }

                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    when (lesson.diagramType) {
                        "triangle" -> {
                            val p = Path().apply {
                                moveTo(cx - 110f, cy + 75f)
                                lineTo(cx + 110f, cy + 75f)
                                lineTo(cx - 110f, cy - 75f)
                                close()
                            }
                            drawPath(p, color = accent, style = Stroke(width = 5f, cap = StrokeCap.Round))
                            // Right angle mark
                            drawRect(
                                color = accent2,
                                topLeft = Offset(cx - 110f, cy + 50f),
                                size = Size(25f, 25f),
                                style = Stroke(width = 3f)
                            )
                        }
                        "cycle" -> {
                            drawCircle(
                                color = accent,
                                radius = 78f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 5f)
                            )
                            val nodeAngles = listOf(0.0, 90.0, 180.0, 270.0)
                            nodeAngles.forEach { deg ->
                                val rad = Math.toRadians(deg)
                                drawCircle(
                                    color = accent2,
                                    radius = 12f,
                                    center = Offset(
                                        cx + (78f * kotlin.math.cos(rad)).toFloat(),
                                        cy + (78f * kotlin.math.sin(rad)).toFloat()
                                    )
                                )
                            }
                        }
                        else -> {
                            // Flow / concept nodes
                            val count = 3
                            val boxW = 90f
                            val gap = (size.width - boxW * count) / (count + 1)
                            for (i in 0 until count) {
                                val x = gap + i * (boxW + gap)
                                drawRoundRect(
                                    color = if (i == 1) accent2 else accent,
                                    topLeft = Offset(x, cy - 30f),
                                    size = Size(boxW, 60f),
                                    cornerRadius = CornerRadius(14f, 14f),
                                    style = Stroke(width = 4f)
                                )
                                if (i < count - 1) {
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.7f),
                                        start = Offset(x + boxW + 4f, cy),
                                        end = Offset(x + boxW + gap - 4f, cy),
                                        strokeWidth = 3f
                                    )
                                }
                            }
                        }
                    }
                }

                if (lesson.formula.isNotBlank()) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = lesson.formula,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                lesson.steps.forEachIndexed { idx, stepText ->
                    AnimatedVisibility(
                        visible = idx < visibleSteps,
                        enter = fadeIn() + slideInVertically { it / 2 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0E1B2A), RoundedCornerShape(12.dp))
                                .border(1.dp, accent2.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                color = accent2.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontWeight = FontWeight.Bold,
                                    color = accent2,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stepText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0),
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C1826))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { replayTick++ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("दोबारा दिखाएँ")
                }
                Button(
                    onClick = onClose,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("बंद करें")
                }
            }
        }
    }
}
