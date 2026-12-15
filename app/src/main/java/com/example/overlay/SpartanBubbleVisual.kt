package com.example.overlay

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SimulationVisualState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.SpartanBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VpnBlue
import com.example.ui.theme.VpnBlueDeep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * SPARTAN FAKE LAG floating circular bubble:
 * Black circular core, red + neon green border, "FL" center letters,
 * energy ring + luminous particles + countdown & active pulse animation.
 */
@Composable
fun SpartanBubbleVisual(
    visualState: SimulationVisualState,
    remainingSeconds: Int,
    totalDurationSeconds: Int,
    preCountdownSeconds: Int,
    longPressProgress: Float = 0f,
    isFreezeHolding: Boolean = false,
    visible: Boolean = true,
    size: Dp = 78.dp,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "fl_bubble_anim")

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (visualState) {
                    SimulationVisualState.ACTIVATING -> 850
                    SimulationVisualState.ACTIVE,
                    SimulationVisualState.COUNTDOWN -> 2000
                    else -> 6200
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fl_rotation",
    )

    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fl_pulse",
    )

    val particleOrbit by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fl_particles",
    )

    val entryScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "fl_entry_scale",
    )

    val activeScale = when (visualState) {
        SimulationVisualState.ACTIVE,
        SimulationVisualState.COUNTDOWN -> pulseFactor
        SimulationVisualState.STOPPED -> 0.90f
        else -> 1f
    } * entryScale

    val isActiveNow = visualState == SimulationVisualState.ACTIVE ||
        visualState == SimulationVisualState.COUNTDOWN ||
        visualState == SimulationVisualState.ACTIVATING

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = activeScale
                scaleY = activeScale
                alpha = entryScale.coerceIn(0f, 1f)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = this.size.minDimension / 2f
            val orbRadius = outerRadius * 0.78f

            val glowAlpha = if (isActiveNow) 0.58f else 0.28f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonGreen.copy(alpha = glowAlpha),
                        AlertRed.copy(alpha = glowAlpha * 0.55f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = outerRadius,
                ),
                radius = outerRadius,
                center = center,
            )

            // Black circular core
            drawCircle(
                color = SpartanBlack.copy(alpha = 0.97f),
                radius = orbRadius,
                center = center,
            )

            // Dual Red & Neon Green circular border
            val borderAlpha = if (isActiveNow) 1f else 0.65f
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        NeonGreen.copy(alpha = borderAlpha),
                        AlertRed.copy(alpha = borderAlpha),
                        NeonGreen.copy(alpha = borderAlpha),
                        AlertRed.copy(alpha = borderAlpha),
                        NeonGreen.copy(alpha = borderAlpha),
                    ),
                    center = center,
                ),
                radius = orbRadius,
                center = center,
                style = Stroke(width = if (isActiveNow) 3.dp.toPx() else 2.2.dp.toPx()),
            )

            // Rotating energy arcs
            val arcRadius = orbRadius + 2.8.dp.toPx()
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            drawArc(
                color = NeonGreen,
                startAngle = rotationAngle,
                sweepAngle = if (isActiveNow) 135f else 85f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = AlertRed,
                startAngle = rotationAngle + 180f,
                sweepAngle = if (isActiveNow) 115f else 70f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )

            // Countdown arc
            if (visualState == SimulationVisualState.COUNTDOWN && totalDurationSeconds > 0) {
                val fraction = (remainingSeconds.toFloat() / totalDurationSeconds.toFloat()).coerceIn(0f, 1f)
                val innerArcRadius = orbRadius - 4.5.dp.toPx()
                drawArc(
                    color = if (isFreezeHolding) AlertRed else NeonGreen,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius),
                    size = Size(innerArcRadius * 2f, innerArcRadius * 2f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Long-press 1s progress ring
            if (longPressProgress > 0.05f) {
                val holdRadius = orbRadius + 6.dp.toPx()
                drawArc(
                    color = CyberPurple,
                    startAngle = -90f,
                    sweepAngle = 360f * longPressProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(center.x - holdRadius, center.y - holdRadius),
                    size = Size(holdRadius * 2f, holdRadius * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Luminous orbiting particles
            val particleCount = if (isActiveNow) 5 else 3
            val orbitR = orbRadius + 4.5.dp.toPx()
            for (i in 0 until particleCount) {
                val angle = particleOrbit + (i * (2f * PI.toFloat() / particleCount))
                val px = center.x + cos(angle) * orbitR
                val py = center.y + sin(angle) * orbitR
                drawCircle(
                    color = (if (i % 2 == 0) NeonGreen else AlertRed).copy(
                        alpha = if (isActiveNow) 0.95f else 0.55f
                    ),
                    radius = if (i % 2 == 0) 2.1.dp.toPx() else 1.7.dp.toPx(),
                    center = Offset(px, py),
                )
            }
        }

        when (visualState) {
            SimulationVisualState.ACTIVATING -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (preCountdownSeconds > 0) "$preCountdownSeconds" else "...",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = NeonGreen,
                    )
                    Text(
                        text = "FL",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = AlertRed,
                    )
                }
            }

            SimulationVisualState.COUNTDOWN -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(4.dp),
                ) {
                    Text(
                        text = formatSecondsShort(remainingSeconds),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isFreezeHolding) AlertRed else NeonGreen,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "FL",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp,
                        color = TextPrimary,
                    )
                }
            }

            SimulationVisualState.STOPPED -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "OFF",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = AlertRed,
                    )
                    Text(
                        text = "FL",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp,
                        color = TextSecondary,
                    )
                }
            }

            SimulationVisualState.DISABLED,
            SimulationVisualState.ACTIVE -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "SPARTAN",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 5.5.sp,
                        lineHeight = 6.sp,
                        color = if (isActiveNow) NeonGreen else TextSecondary,
                        letterSpacing = 0.6.sp,
                    )
                    Text(
                        text = "FL",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 19.sp,
                        color = if (isActiveNow) NeonGreen else TextPrimary,
                        letterSpacing = 1.sp,
                    )
                }
            }
        }
    }
}

/**
 * SPARTAN VPN floating circular bubble:
 * Blue & purple circular aesthetic, "VPN" center letters, blue luminous glow,
 * and continuous rotating energy animation while connected.
 */
@Composable
fun SpartanVpnBubbleVisual(
    isConnected: Boolean,
    realPingMs: Int?,
    visible: Boolean = true,
    size: Dp = 78.dp,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "vpn_bubble_anim")

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isConnected) 1900 else 7200,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vpn_rotation",
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "vpn_glow_pulse",
    )

    val entryScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "vpn_entry_scale",
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = entryScale
                scaleY = entryScale
                alpha = entryScale.coerceIn(0f, 1f)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = this.size.minDimension / 2f
            val orbRadius = outerRadius * 0.78f

            // Blue luminous outer effect
            val glowAlpha = if (isConnected) pulseAlpha * 0.72f else 0.30f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VpnBlue.copy(alpha = glowAlpha),
                        CyberPurple.copy(alpha = glowAlpha * 0.6f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = outerRadius,
                ),
                radius = outerRadius,
                center = center,
            )

            // Circular Blue-Purple core gradient
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A1D3B),
                        Color(0xFF1A1038),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(this.size.width, this.size.height),
                ),
                radius = orbRadius,
                center = center,
            )

            // Blue + Purple ring border
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        VpnBlue,
                        CyberPurple,
                        VpnBlueDeep,
                        CyberPurple,
                        VpnBlue,
                    ),
                    center = center,
                ),
                radius = orbRadius,
                center = center,
                style = Stroke(width = if (isConnected) 3.dp.toPx() else 2.2.dp.toPx()),
            )

            // Rotating ring while connected (and subtle idle arc)
            val arcRadius = orbRadius + 3.dp.toPx()
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            drawArc(
                color = VpnBlue,
                startAngle = rotationAngle,
                sweepAngle = if (isConnected) 150f else 65f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = CyberPurple,
                startAngle = rotationAngle + 180f,
                sweepAngle = if (isConnected) 120f else 55f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "VPN",
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 16.sp,
                color = if (isConnected) VpnBlue else TextPrimary,
                letterSpacing = 0.8.sp,
            )
            Text(
                text = if (isConnected) {
                    realPingMs?.let { "${it}ms" } ?: "ON"
                } else {
                    "OFF"
                },
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = if (isConnected) CyberPurple else TextSecondary,
            )
        }
    }
}

fun formatSecondsShort(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return if (mins > 0) {
        "%02d:%02d".format(mins, secs)
    } else {
        "${secs}s"
    }
}

fun formatMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

fun formatBytesCompact(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "${safe} B"
        safe < 1024L * 1024L -> "%.1f KB".format(safe / 1024f)
        safe < 1024L * 1024L * 1024L -> "%.2f MB".format(safe / (1024f * 1024f))
        else -> "%.2f GB".format(safe / (1024f * 1024f * 1024f))
    }
}

fun formatSpeedCompact(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "${safe} B/s"
        safe < 1024L * 1024L -> "%.1f KB/s".format(safe / 1024f)
        else -> "%.2f MB/s".format(safe / (1024f * 1024f))
    }
}
