package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SmpCrownLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animated: Boolean = true
) {
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val doAnimate = animated && shouldAnimate(settings)
    val glowPhase = rememberConditionalInfinitePhase(
        enabled = doAnimate,
        durationMillis = (2600 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(1300, 5200),
        label = "crown_halo"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val haloPulse = if (doAnimate) 0.34f + 0.14f * sin(glowPhase.value) else 0.42f

        // Animated warm golden & neon halo behind crown
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    Color(0xFFFFD54F).copy(alpha = (haloPulse * accent.neonIntensity).coerceAtMost(0.7f)),
                    SmpNeonPurple.copy(alpha = (0.18f * accent.neonIntensity).coerceAtMost(0.4f)),
                    Color.Transparent
                )
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.5f, h * 0.55f)
        )

        val crownPath = Path().apply {
            moveTo(w * 0.16f, h * 0.74f)
            lineTo(w * 0.10f, h * 0.34f)
            lineTo(w * 0.33f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.22f)
            lineTo(w * 0.67f, h * 0.54f)
            lineTo(w * 0.90f, h * 0.34f)
            lineTo(w * 0.84f, h * 0.74f)
            close()
        }
        drawPath(
            path = crownPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFEA70), Color(0xFFFFA726), Color(0xFFE65100))
            )
        )
        drawPath(
            path = crownPath,
            color = Color(0xFFFFF59D).copy(alpha = 0.85f),
            style = Stroke(width = w * 0.03f)
        )

        // Base rim
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFFB300), Color(0xFFFFE082), Color(0xFFFF8F00))),
            topLeft = Offset(w * 0.16f, h * 0.76f),
            size = Size(w * 0.68f, h * 0.11f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )

        // Crown tip jewels
        val tips = listOf(
            Offset(w * 0.10f, h * 0.31f),
            Offset(w * 0.50f, h * 0.19f),
            Offset(w * 0.90f, h * 0.31f)
        )
        tips.forEach { pt ->
            drawCircle(color = Color(0xFFFFF59D), radius = w * 0.055f, center = pt)
        }
    }
}

@Composable
fun CuteAiRobotIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 120.dp
) {
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val speed = settings.animationIntensity.speedMultiplier

    val floatPhaseState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (2400 / speed).toInt().coerceIn(1100, 4200),
        label = "robot_anim"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val floatPhase = if (animate) floatPhaseState.value else 0f
        val bobY = sin(floatPhase) * h * 0.028f
        val waveAngle = if (animate) -16f + 18f * sin(floatPhase * 2f) else -10f

        // Ground neon glow shadow
        drawOval(
            brush = Brush.radialGradient(listOf(SmpGlowCyan.copy(alpha = 0.40f), Color.Transparent)),
            topLeft = Offset(w * 0.22f, h * 0.86f),
            size = Size(w * 0.56f, h * 0.11f)
        )

        // Waving left arm
        rotate(degrees = waveAngle, pivot = Offset(w * 0.27f, h * 0.62f + bobY)) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFE2E8F0), Color(0xFF93C5FD))),
                topLeft = Offset(w * 0.09f, h * 0.42f + bobY),
                size = Size(w * 0.13f, h * 0.26f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )
            drawCircle(
                color = SmpGlowCyan,
                radius = w * 0.055f,
                center = Offset(w * 0.155f, h * 0.40f + bobY)
            )
        }

        // Right arm
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFE2E8F0), Color(0xFF93C5FD))),
            topLeft = Offset(w * 0.74f, h * 0.60f + bobY),
            size = Size(w * 0.12f, h * 0.21f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )

        // Torso
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFF8FAFC), Color(0xFFBFDBFE))),
            topLeft = Offset(w * 0.28f, h * 0.55f + bobY),
            size = Size(w * 0.44f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        // Torso core glowing ring
        drawCircle(
            brush = Brush.radialGradient(listOf(SmpGlowCyan, SmpElectricBlue)),
            radius = w * 0.075f,
            center = Offset(w * 0.50f, h * 0.69f + bobY)
        )

        // Antenna
        drawLine(
            color = Color(0xFF93C5FD),
            start = Offset(w * 0.50f, h * 0.16f + bobY),
            end = Offset(w * 0.50f, h * 0.07f + bobY),
            strokeWidth = w * 0.03f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = SmpGlowCyan,
            radius = w * 0.042f,
            center = Offset(w * 0.50f, h * 0.06f + bobY)
        )

        // Head ear pods
        drawCircle(color = SmpElectricBlue, radius = w * 0.075f, center = Offset(w * 0.20f, h * 0.36f + bobY))
        drawCircle(color = SmpElectricBlue, radius = w * 0.075f, center = Offset(w * 0.80f, h * 0.36f + bobY))

        // Rounded white helmet head
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFDBEAFE))),
            topLeft = Offset(w * 0.22f, h * 0.16f + bobY),
            size = Size(w * 0.56f, h * 0.40f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
        )

        // Dark navy visor screen
        drawRoundRect(
            color = Color(0xFF0A1026),
            topLeft = Offset(w * 0.28f, h * 0.24f + bobY),
            size = Size(w * 0.44f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )

        // Glowing neon cyan eyes & cute smile
        drawCircle(color = SmpGlowCyan, radius = w * 0.046f, center = Offset(w * 0.40f, h * 0.34f + bobY))
        drawCircle(color = SmpGlowCyan, radius = w * 0.046f, center = Offset(w * 0.60f, h * 0.34f + bobY))
        drawCircle(color = Color.White, radius = w * 0.015f, center = Offset(w * 0.415f, h * 0.325f + bobY))
        drawCircle(color = Color.White, radius = w * 0.015f, center = Offset(w * 0.615f, h * 0.325f + bobY))

        val smile = Path().apply {
            moveTo(w * 0.44f, h * 0.41f + bobY)
            quadraticTo(w * 0.50f, h * 0.46f + bobY, w * 0.56f, h * 0.41f + bobY)
        }
        drawPath(smile, color = SmpGlowCyan, style = Stroke(width = w * 0.025f, cap = StrokeCap.Round))
    }
}

@Composable
fun CreatorAnimeAvatar(
    photoUrl: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val accent = LocalStudioAccent.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(SmpElectricBlue, SmpNeonPurple, SmpNeonPink))
            )
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(accent.gradientStart, accent.accentPink)),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "User profile avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            // Stylized anime-inspired AI creator avatar portrait
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFF1E1B4B), Color(0xFF090D24))),
                    radius = w * 0.5f
                )
                // Jacket shoulders
                drawOval(
                    brush = Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF7C3AED))),
                    topLeft = Offset(w * 0.14f, h * 0.72f),
                    size = Size(w * 0.72f, h * 0.42f)
                )
                // Face
                drawCircle(color = Color(0xFFFFDFC4), radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.49f))
                // Spiky dark-blue anime hair
                val hair = Path().apply {
                    moveTo(w * 0.24f, h * 0.52f)
                    lineTo(w * 0.22f, h * 0.30f)
                    lineTo(w * 0.36f, h * 0.18f)
                    lineTo(w * 0.50f, h * 0.13f)
                    lineTo(w * 0.65f, h * 0.19f)
                    lineTo(w * 0.79f, h * 0.32f)
                    lineTo(w * 0.76f, h * 0.52f)
                    lineTo(w * 0.67f, h * 0.38f)
                    lineTo(w * 0.56f, h * 0.43f)
                    lineTo(w * 0.47f, h * 0.35f)
                    lineTo(w * 0.35f, h * 0.43f)
                    close()
                }
                drawPath(
                    path = hair,
                    brush = Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E3A8A)))
                )
                // Bright eyes
                drawCircle(color = Color(0xFF1D4ED8), radius = w * 0.036f, center = Offset(w * 0.42f, h * 0.50f))
                drawCircle(color = Color(0xFF1D4ED8), radius = w * 0.036f, center = Offset(w * 0.58f, h * 0.50f))
                drawCircle(color = SmpGlowCyan, radius = w * 0.014f, center = Offset(w * 0.43f, h * 0.49f))
                drawCircle(color = SmpGlowCyan, radius = w * 0.014f, center = Offset(w * 0.59f, h * 0.49f))
            }
        }
    }
}

@Composable
fun NeonBrainArtwork(
    modifier: Modifier = Modifier,
    size: Dp = 148.dp
) {
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val animate = shouldAnimate(settings)

    val pulsePhase = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (1800 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(900, 3600),
        label = "brain_pulse"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w * 0.5f, h * 0.5f)
        val pulse = if (animate) 0.72f + 0.28f * (0.5f + 0.5f * sin(pulsePhase.value)) else 0.85f

        // Radiant blue/purple glow backdrop
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    SmpGlowCyan.copy(alpha = 0.30f * pulse * accent.neonIntensity),
                    SmpNeonPurple.copy(alpha = 0.22f * pulse),
                    Color.Transparent
                )
            ),
            radius = w * 0.50f,
            center = center
        )

        // Outer neon brain lobes
        val brainStroke = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
        val brainBrush = Brush.linearGradient(listOf(SmpGlowCyan, SmpElectricBlue, SmpNeonPurple, SmpNeonPink))

        drawOval(
            brush = brainBrush,
            topLeft = Offset(w * 0.19f, h * 0.20f),
            size = Size(w * 0.33f, h * 0.56f),
            style = brainStroke
        )
        drawOval(
            brush = brainBrush,
            topLeft = Offset(w * 0.48f, h * 0.20f),
            size = Size(w * 0.33f, h * 0.56f),
            style = brainStroke
        )
        // Neural fold circuits
        val nodes = listOf(
            Offset(w * 0.31f, h * 0.36f),
            Offset(w * 0.37f, h * 0.52f),
            Offset(w * 0.30f, h * 0.62f),
            Offset(w * 0.69f, h * 0.36f),
            Offset(w * 0.63f, h * 0.52f),
            Offset(w * 0.70f, h * 0.62f),
            Offset(w * 0.50f, h * 0.44f),
            Offset(w * 0.50f, h * 0.76f)
        )
        drawLine(brainBrush, nodes[0], nodes[1], strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(brainBrush, nodes[1], nodes[2], strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(brainBrush, nodes[3], nodes[4], strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(brainBrush, nodes[4], nodes[5], strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(brainBrush, nodes[1], nodes[6], strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(brainBrush, nodes[4], nodes[6], strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(brainBrush, nodes[6], nodes[7], strokeWidth = w * 0.024f, cap = StrokeCap.Round)

        nodes.forEach { n ->
            drawCircle(color = SmpGlowCyan.copy(alpha = pulse), radius = w * 0.030f, center = n)
        }
    }
}

@Composable
fun AnimatedNeonParticleField(
    modifier: Modifier = Modifier
) {
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    if (!settings.particleEffectsEnabled) return
    val animate = shouldAnimate(settings)
    val speed = settings.animationIntensity.speedMultiplier

    val driftState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (6500 / speed).toInt().coerceIn(3000, 12000),
        label = "particles_phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val drift = if (animate) driftState.value else 0.4f
        val seeds = listOf(
            Triple(0.12f, 0.14f, 3.2f),
            Triple(0.86f, 0.18f, 4.0f),
            Triple(0.22f, 0.34f, 2.4f),
            Triple(0.75f, 0.42f, 3.5f),
            Triple(0.16f, 0.64f, 3.8f),
            Triple(0.84f, 0.68f, 2.8f),
            Triple(0.45f, 0.11f, 2.6f),
            Triple(0.56f, 0.85f, 3.4f),
            Triple(0.34f, 0.78f, 2.2f),
            Triple(0.68f, 0.25f, 2.9f)
        )
        seeds.forEachIndexed { idx, (px, py, r) ->
            val dx = sin(drift + idx * 0.9f) * w * 0.022f
            val dy = cos(drift * 0.8f + idx * 1.1f) * h * 0.016f
            val alpha = (0.32f + 0.42f * (0.5f + 0.5f * sin(drift + idx))) * accent.neonIntensity.coerceAtMost(1.2f)
            val color = when (idx % 3) {
                0 -> SmpGlowCyan
                1 -> SmpNeonPurple
                else -> SmpNeonPink
            }
            drawCircle(
                color = color.copy(alpha = alpha.coerceIn(0.08f, 0.95f)),
                radius = r * 1.4f,
                center = Offset(w * px + dx, h * py + dy)
            )
        }
    }
}
