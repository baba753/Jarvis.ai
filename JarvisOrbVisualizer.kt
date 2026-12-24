package com.jarvis.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.model.AssistantState
import com.jarvis.ai.ui.theme.JarvisAccent
import com.jarvis.ai.ui.theme.JarvisError
import com.jarvis.ai.ui.theme.JarvisWarning
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-ring Iron Man inspired holographic circular visualizer with
 * counter-rotating concentric arcs, glowing orbital particles, pulsing core,
 * explicit state labels (LISTENING..., PROCESSING..., SPEAKING..., SLEEPING...),
 * and a live audio waveform when JARVIS speaks.
 */
@Composable
fun JarvisOrbVisualizer(
    state: AssistantState,
    audioLevel: Float,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    micMuted: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "jarvis_holo")
    val outerRot by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == AssistantState.PROCESSING || state == AssistantState.THINKING) 2600 else 11000,
                easing = LinearEasing
            )
        ),
        label = "outerRot"
    )
    val innerRot by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8500, easing = LinearEasing)
        ),
        label = "innerRot"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing)
        ),
        label = "wavePhase"
    )

    val primaryColor = when (state) {
        AssistantState.CONFIRMING_CALL,
        AssistantState.DISAMBIGUATING_APP,
        AssistantState.DISAMBIGUATING_MUSIC_APP,
        AssistantState.DISAMBIGUATING_CONTACT,
        AssistantState.DISAMBIGUATING_NUMBER -> JarvisWarning
        AssistantState.ERROR,
        AssistantState.PERMISSION_REQUIRED -> JarvisError
        else -> JarvisAccent
    }
    val secondaryCyan = if (primaryColor == JarvisAccent) Color(0xFF22D3EE) else primaryColor

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(258.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTap
                )
        ) {
            Canvas(modifier = Modifier.size(258.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension / 2f * 0.72f
                val voiceBoost = if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                    audioLevel * 18f
                } else {
                    0f
                }

                // Ambient glowing halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryCyan.copy(alpha = 0.25f),
                            primaryColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius * 1.48f * pulse
                    ),
                    radius = baseRadius * 1.48f * pulse,
                    center = center
                )

                // Ring 1 (outer clockwise segmented arcs)
                val r1 = baseRadius * 1.18f
                val arc1Size = Size(r1 * 2f, r1 * 2f)
                val arc1TopLeft = Offset(center.x - r1, center.y - r1)
                for (i in 0 until 4) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.55f),
                        startAngle = outerRot + i * 90f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = arc1TopLeft,
                        size = arc1Size,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Ring 2 (middle counter-clockwise cyan ring)
                val r2 = baseRadius * 1.02f
                val arc2Size = Size(r2 * 2f, r2 * 2f)
                val arc2TopLeft = Offset(center.x - r2, center.y - r2)
                for (i in 0 until 3) {
                    drawArc(
                        color = secondaryCyan.copy(alpha = 0.72f),
                        startAngle = innerRot + i * 120f,
                        sweepAngle = 68f,
                        useCenter = false,
                        topLeft = arc2TopLeft,
                        size = arc2Size,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Glowing orbital particles
                val particleCount = 14
                for (i in 0 until particleCount) {
                    val speedMult = if (i % 2 == 0) 1f else -0.7f
                    val angle = ((i * (360f / particleCount)) + outerRot * speedMult) * PI / 180.0
                    val pRadius = if (i % 2 == 0) baseRadius * 1.28f else baseRadius * 1.09f
                    val px = center.x + (pRadius * cos(angle)).toFloat()
                    val py = center.y + (pRadius * sin(angle)).toFloat()
                    drawCircle(
                        color = secondaryCyan.copy(alpha = if (i % 3 == 0) 0.9f else 0.45f),
                        radius = if (i % 3 == 0) 2.5.dp.toPx() else 1.5.dp.toPx(),
                        center = Offset(px, py)
                    )
                }

                // Ring 3 (reactive radial frequency ticks)
                val tickCount = 40
                val tickInner = baseRadius * 0.80f
                for (i in 0 until tickCount) {
                    val angleRad = ((i * (360f / tickCount)) + innerRot * 0.4f) * PI / 180.0
                    val wave = if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                        (abs(sin(angleRad * 5 + wavePhase))).toFloat() * (8f + voiceBoost)
                    } else {
                        if (i % 4 == 0) 7f else 3f
                    }
                    val start = Offset(
                        center.x + (tickInner * cos(angleRad)).toFloat(),
                        center.y + (tickInner * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        center.x + ((tickInner + wave) * cos(angleRad)).toFloat(),
                        center.y + ((tickInner + wave) * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = primaryColor.copy(alpha = if (i % 4 == 0) 0.95f else 0.35f),
                        start = start,
                        end = end,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Pulsing central holographic core
                drawCircle(
                    color = Color(0xFF0B111C),
                    radius = baseRadius * 0.56f,
                    center = center
                )
                drawCircle(
                    color = secondaryCyan.copy(alpha = 0.85f),
                    radius = baseRadius * 0.56f * (if (state == AssistantState.SPEAKING) pulse else 1f),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Icon(
                imageVector = if (state == AssistantState.PERMISSION_REQUIRED) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                contentDescription = "Tap to activate JARVIS",
                tint = secondaryCyan,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live state banner
        val statusLabel = if (
            micMuted && (state == AssistantState.IDLE || state == AssistantState.SLEEPING || state == AssistantState.WAKE_LISTENING)
        ) {
            "ACTIVE · MIC OFF"
        } else {
            state.displayTag
        }
        Text(
            text = statusLabel,
            color = primaryColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp
        )

        // Live horizontal waveform when speaking or listening
        if (state == AssistantState.SPEAKING || state == AssistantState.LISTENING) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(24.dp)
            ) {
                for (i in 0 until 15) {
                    val h = (6f + abs(sin(wavePhase + i * 0.55f)) * (12f + audioLevel * 10f)).dp
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(h)
                            .clickable(enabled = false) {}
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(color = secondaryCyan)
                        }
                    }
                }
            }
        }
    }
}
