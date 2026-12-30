package com.example.ui.components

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.JarvisStatus
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.CoralFault
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorCore(
    status: JarvisStatus,
    accentColor: Color,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = when (status) {
        JarvisStatus.PROCESSING -> AmberTactical
        JarvisStatus.ERROR -> CoralFault
        else -> accentColor
    }

    val infiniteTransition = rememberInfiniteTransition(label = "reactor")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (status) {
                    JarvisStatus.PROCESSING -> 4200
                    JarvisStatus.LISTENING -> 9000
                    JarvisStatus.SPEAKING -> 7500
                    else -> 22000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_angle"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (status) {
                    JarvisStatus.PROCESSING -> 2600
                    JarvisStatus.SPEAKING -> 5000
                    else -> 14000
                },
                easing = LinearEasing
            )
        ),
        label = "inner_angle"
    )
    val breathe by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing)
        ),
        label = "wave_phase"
    )
    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.72f),
        label = "audio_level"
    )

    val cd = stringResource(R.string.cd_core_reactor)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .semantics { contentDescription = cd }
            .testTag("core_reactor_button")
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = activeColor.copy(alpha = 0.35f)),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = minDim / 2f

            // 1. Atmospheric outer radial halo
            val haloAlpha = when (status) {
                JarvisStatus.LISTENING -> 0.28f + smoothAudio * 0.25f
                JarvisStatus.SPEAKING -> 0.24f + breathe * 0.16f
                JarvisStatus.PROCESSING -> 0.22f + breathe * 0.14f
                JarvisStatus.ERROR -> 0.24f
                JarvisStatus.STANDBY -> 0.14f + breathe * 0.08f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = haloAlpha),
                        activeColor.copy(alpha = haloAlpha * 0.3f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 0.98f
                ),
                radius = maxR * 0.98f,
                center = center
            )

            // 2. Outer calibration ticks (60 crisp degrees markers)
            val tickOuterR = maxR * 0.92f
            rotate(degrees = outerAngle * 0.25f, pivot = center) {
                for (i in 0 until 60) {
                    val isMajor = i % 5 == 0
                    val theta = (i * 6.0) * PI / 180.0
                    val len = if (isMajor) maxR * 0.055f else maxR * 0.025f
                    val startR = tickOuterR - len
                    val sx = center.x + cos(theta).toFloat() * startR
                    val sy = center.y + sin(theta).toFloat() * startR
                    val ex = center.x + cos(theta).toFloat() * tickOuterR
                    val ey = center.y + sin(theta).toFloat() * tickOuterR
                    drawLine(
                        color = activeColor.copy(alpha = if (isMajor) 0.55f else 0.20f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (isMajor) 2.2f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 3. Outer segmented orbital arcs
            val outerArcR = maxR * 0.80f
            val outerTopLeft = Offset(center.x - outerArcR, center.y - outerArcR)
            val outerSize = Size(outerArcR * 2f, outerArcR * 2f)
            rotate(degrees = outerAngle, pivot = center) {
                val arcStarts = listOf(0f, 118f, 238f)
                val arcSweeps = listOf(78f, 84f, 66f)
                arcStarts.forEachIndexed { idx, start ->
                    drawArc(
                        color = activeColor.copy(alpha = if (idx == 0) 0.9f else 0.55f),
                        startAngle = start,
                        sweepAngle = arcSweeps[idx],
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerSize,
                        style = Stroke(width = maxR * 0.022f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Live radial audio-reactive waveform spectrum (36 bars)
            val waveBaseR = maxR * 0.64f
            val barCount = 36
            for (i in 0 until barCount) {
                val angleDeg = i * (360f / barCount)
                val rad = angleDeg * (PI / 180.0)
                val harmonic = sin(wavePhase + i * 0.62f).toFloat()
                val harmonic2 = cos(wavePhase * 1.4f - i * 0.37f).toFloat()
                val amplitude = when (status) {
                    JarvisStatus.LISTENING -> (0.04f + smoothAudio * 0.14f) * (0.45f + 0.55f * kotlin.math.abs(harmonic))
                    JarvisStatus.SPEAKING -> 0.045f + 0.08f * kotlin.math.abs(harmonic * 0.65f + harmonic2 * 0.35f)
                    JarvisStatus.PROCESSING -> 0.028f + 0.045f * kotlin.math.abs(harmonic)
                    JarvisStatus.ERROR -> 0.022f
                    JarvisStatus.STANDBY -> 0.015f + 0.015f * (0.5f + 0.5f * harmonic)
                }
                val barLen = maxR * amplitude
                val inner = waveBaseR - barLen * 0.3f
                val outer = waveBaseR + barLen
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                drawLine(
                    color = activeColor.copy(alpha = 0.4f + (amplitude * 4f).coerceAtMost(0.55f)),
                    start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                    end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                    strokeWidth = maxR * 0.02f,
                    cap = StrokeCap.Round
                )
            }

            // 5. Counter-rotating inner precision ring
            val innerArcR = maxR * 0.52f
            val innerTopLeft = Offset(center.x - innerArcR, center.y - innerArcR)
            val innerSize = Size(innerArcR * 2f, innerArcR * 2f)
            rotate(degrees = innerAngle, pivot = center) {
                for (i in 0 until 6) {
                    drawArc(
                        color = activeColor.copy(alpha = if (i % 2 == 0) 0.78f else 0.32f),
                        startAngle = i * 60f,
                        sweepAngle = 42f,
                        useCenter = false,
                        topLeft = innerTopLeft,
                        size = innerSize,
                        style = Stroke(width = maxR * 0.026f, cap = StrokeCap.Round)
                    )
                }
            }

            // 6. Crystalline hexagonal energy shield
            val hexR = maxR * (0.37f + breathe * 0.018f + if (status == JarvisStatus.LISTENING) smoothAudio * 0.03f else 0f)
            val hexPath = Path()
            for (i in 0 until 6) {
                val theta = (i * 60.0 - 90.0) * PI / 180.0
                val px = center.x + cos(theta).toFloat() * hexR
                val py = center.y + sin(theta).toFloat() * hexR
                if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
            }
            hexPath.close()

            drawPath(
                path = hexPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        StarlightText.copy(alpha = 0.24f),
                        activeColor.copy(alpha = 0.22f),
                        ObsidianVoid.copy(alpha = 0.88f)
                    ),
                    center = center,
                    radius = hexR * 1.15f
                )
            )
            drawPath(
                path = hexPath,
                color = activeColor.copy(alpha = 0.85f),
                style = Stroke(width = maxR * 0.016f)
            )

            // 7. Inner bright iris core
            val irisR = maxR * (0.24f + if (status == JarvisStatus.LISTENING) smoothAudio * 0.025f else 0f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.42f + breathe * 0.14f),
                        activeColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = irisR * 1.45f
                ),
                radius = irisR * 1.45f,
                center = center
            )
            drawCircle(
                color = activeColor.copy(alpha = 0.85f),
                radius = irisR,
                center = center,
                style = Stroke(width = maxR * 0.014f)
            )
        }

        // Center crisp status glyph
        val icon = when (status) {
            JarvisStatus.LISTENING -> Icons.Rounded.Stop
            JarvisStatus.SPEAKING -> Icons.Rounded.GraphicEq
            JarvisStatus.PROCESSING -> Icons.Rounded.GraphicEq
            JarvisStatus.ERROR -> Icons.Rounded.PriorityHigh
            JarvisStatus.STANDBY -> Icons.Rounded.Mic
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StarlightText,
            modifier = Modifier.size(34.dp)
        )
    }
}
