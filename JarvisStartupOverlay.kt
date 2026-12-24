package com.jarvis.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Full-screen 2-stage JARVIS startup sequence:
 * 1) Angular cyan frame with "INITIATING SYSTEM..." and 18 glowing segmented blocks.
 * 2) Counter-rotating concentric cyan rings around crisp "J.A.R.V.I.S" center typography.
 * Tap anywhere to skip immediately into the 4-view holographic command dashboard.
 */
@Composable
fun JarvisStartupOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSegments = 18
    var litSegments by remember { mutableIntStateOf(0) }
    var phase by remember { mutableIntStateOf(0) } // 0 = bar, 1 = ring

    LaunchedEffect(Unit) {
        for (i in 1..totalSegments) {
            delay(36L)
            litSegments = i
        }
        delay(80L)
        phase = 1
        delay(680L)
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "startup_ring")
    val rotClockwise by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(3600, easing = LinearEasing)),
        label = "cw"
    )
    val rotCounter by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(animation = tween(2900, easing = LinearEasing)),
        label = "ccw"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF03060B))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onFinished() }
    ) {
        AnimatedVisibility(visible = phase == 0, enter = fadeIn(), exit = fadeOut()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INITIATING SYSTEM...",
                        color = Color(0xFF7DD3FC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.4.sp
                    )
                    Text(
                        text = "${(litSegments * 100) / totalSegments}%",
                        color = Color(0xFF22D3EE),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                        .background(Color(0xFF050C16), RoundedCornerShape(4.dp))
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (idx in 0 until totalSegments) {
                            val active = idx < litSegments
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp)
                                    .background(
                                        if (active) Color(0xFFCFEFFF)
                                        else Color(0xFF38BDF8).copy(alpha = 0.14f)
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "TAP TO SKIP",
                    color = Color(0xFF64748B),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )
            }
        }

        AnimatedVisibility(visible = phase == 1, enter = fadeIn(), exit = fadeOut()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(230.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val rOuter = size.minDimension * 0.45f
                        val rMid = size.minDimension * 0.36f
                        val rCore = size.minDimension * 0.25f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF22D3EE).copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = rOuter * 1.15f
                            ),
                            radius = rOuter * 1.15f,
                            center = center
                        )

                        for (i in 0 until 4) {
                            drawArc(
                                color = Color(0xFF22D3EE).copy(alpha = 0.85f),
                                startAngle = rotClockwise + i * 90f,
                                sweepAngle = 60f,
                                useCenter = false,
                                topLeft = Offset(center.x - rOuter, center.y - rOuter),
                                size = Size(rOuter * 2f, rOuter * 2f),
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        for (i in 0 until 3) {
                            drawArc(
                                color = Color(0xFF7DD3FC).copy(alpha = 0.72f),
                                startAngle = rotCounter + i * 120f,
                                sweepAngle = 72f,
                                useCenter = false,
                                topLeft = Offset(center.x - rMid, center.y - rMid),
                                size = Size(rMid * 2f, rMid * 2f),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        drawCircle(
                            color = Color(0xFF040912),
                            radius = rCore,
                            center = center
                        )
                        drawCircle(
                            color = Color(0xFF22D3EE),
                            radius = rCore,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    Text(
                        text = "J.A.R.V.I.S",
                        color = Color(0xFF7DD3FC),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.2.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "LOADING 4 COMMAND VIEWS...",
                    color = Color(0xFF38BDF8),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}
