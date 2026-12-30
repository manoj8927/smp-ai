package com.example.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ai.ProviderConnectionStatus
import com.example.data.prefs.StudioSettings
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

fun View.performStudioHaptic(settings: StudioSettings, strong: Boolean = false) {
    if (!settings.hapticsEnabled) return
    val flag = if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
    performHapticFeedback(flag)
}

@Composable
fun shouldAnimate(settings: StudioSettings = LocalStudioSettings.current): Boolean {
    return settings.animationsEnabled && !settings.reduceMotion
}

@Composable
fun AnimatedStudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)

    val phase = if (animate) {
        val duration = (10500 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(4000, 22000)
        val transition = rememberInfiniteTransition(label = "bg_aurora")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bg_phase"
        )
        value
    } else 0.7f

    val bgColor = MaterialTheme.colorScheme.background
    val neon = accent.neonIntensity
    Box(modifier = modifier.background(bgColor)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val ox1 = w * (0.24f + 0.14f * sin(phase))
            val oy1 = h * (0.14f + 0.06f * sin(phase * 0.7f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.gradientStart.copy(alpha = (if (accent.isDark) 0.22f else 0.11f) * neon),
                        Color.Transparent
                    ),
                    center = Offset(ox1, oy1),
                    radius = w * 0.76f
                ),
                center = Offset(ox1, oy1),
                radius = w * 0.76f
            )
            val ox2 = w * (0.78f - 0.12f * sin(phase + 1.3f))
            val oy2 = h * (0.78f + 0.08f * sin(phase * 0.5f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.gradientEnd.copy(alpha = (if (accent.isDark) 0.22f else 0.09f) * neon),
                        accent.accentPink.copy(alpha = (if (accent.isDark) 0.10f else 0.04f) * neon),
                        Color.Transparent
                    ),
                    center = Offset(ox2, oy2),
                    radius = w * 0.72f
                ),
                center = Offset(ox2, oy2),
                radius = w * 0.72f
            )
        }
        content()
    }
}

@Composable
fun GlassStudioCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlightBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animate && onClick != null) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_press"
    )

    val neon = accent.neonIntensity
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = if (accent.isDark) 0.86f else 0.94f)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(
            listOf(
                accent.gradientStart.copy(alpha = (0.80f * neon).coerceAtMost(1f)),
                accent.gradientEnd.copy(alpha = (0.85f * neon).coerceAtMost(1f)),
                accent.accentPink.copy(alpha = (0.72f * neon).coerceAtMost(1f))
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outline.copy(alpha = if (accent.isDark) 0.72f else 0.50f),
                accent.gradientEnd.copy(alpha = if (accent.isDark) 0.35f else 0.20f)
            )
        )
    }

    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onClick
                    )
                } else Modifier
            ),
        shape = shape,
        color = surfaceColor,
        border = BorderStroke(if (highlightBorder) 1.5.dp else 1.dp, borderBrush),
        tonalElevation = 2.dp
    ) {
        Box(content = content)
    }
}

@Composable
fun GradientNeonButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: List<Color> = listOf(SmpGlowCyan, SmpElectricBlue, SmpNeonPurple, SmpNeonPink),
    height: Dp = 52.dp,
    content: @Composable RowScope.() -> Unit
) {
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animate && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "grad_btn_press"
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = Color.White,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .scale(scale)
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) Brush.horizontalGradient(colors)
                else Brush.horizontalGradient(
                    listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                )
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
fun AnimatedSplashOverlay(
    visible: Boolean,
    onSplashComplete: () -> Unit
) {
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val animate = shouldAnimate(settings)
    var showLogo by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            showLogo = true
            delay(if (animate) 1650L else 350L)
            onSplashComplete()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(450))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040612)),
            contentAlignment = Alignment.Center
        ) {
            // Neon Cosmic Splash Background & Drifting Particles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(SmpElectricBlue.copy(alpha = 0.28f), SmpNeonPurple.copy(alpha = 0.22f), Color.Transparent)
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.5f, h * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(SmpNeonPink.copy(alpha = 0.22f), Color.Transparent)
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.8f, h * 0.75f)
                )
            }
            AnimatedNeonParticleField(modifier = Modifier.fillMaxSize())

            val pulseScale = if (animate) {
                val inf = rememberInfiniteTransition(label = "splash_ring")
                val v by inf.animateFloat(
                    initialValue = 0.95f,
                    targetValue = 1.05f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "splash_pulse"
                )
                v
            } else 1f

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                AnimatedVisibility(
                    visible = showLogo,
                    enter = scaleIn(spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)) + fadeIn()
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(236.dp)) {
                        // Outer glowing circular neon energy ring
                        Canvas(modifier = Modifier.fillMaxSize().scale(pulseScale)) {
                            val r = size.minDimension / 2f
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink, SmpElectricBlue, SmpGlowCyan)
                                ),
                                radius = r - 12f,
                                style = Stroke(width = 8f, cap = StrokeCap.Round)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(SmpNeonPurple.copy(alpha = 0.22f), Color.Transparent)
                                ),
                                radius = r
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            SmpCrownLogo(size = 54.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "SMP",
                                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                            Text(
                                text = "AI Studio",
                                style = MaterialTheme.typography.headlineMedium.merge(
                                    TextStyle(
                                        brush = Brush.horizontalGradient(
                                            listOf(SmpGlowCyan, SmpNeonPink, Color(0xFFB388FF))
                                        ),
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFFFD54F),
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Think • Create • Innovate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD6E0FA)
                )

                Spacer(Modifier.height(16.dp))
                CuteAiRobotIllustration(size = 128.dp)
                Spacer(Modifier.height(14.dp))

                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = accent.gradientStart,
                    trackColor = SmpNeonPurple.copy(alpha = 0.25f)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Welcome to SMP AI Studio...",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFBFCBF0)
                )
            }
        }
    }
}

@Composable
fun ThinkingIndicator(
    label: String = "Synthesizing...",
    modifier: Modifier = Modifier
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)

    val transition = rememberInfiniteTransition(label = "thinking_dots")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (animate) 900 else 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinking_progress"
    )

    Row(
        modifier = modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { index ->
                val active = if (animate) ((progress - index).coerceIn(0f, 1f)) else 0.7f
                val dotScale = 0.75f + 0.4f * sin(active * PI).toFloat()
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .scale(dotScale)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(accent.gradientStart, accent.gradientEnd))
                        )
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accent.gradientStart
        )
    }
}

@Composable
fun ShimmerLoadingCard(
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    label: String = "Generating high-resolution output..."
) {
    val accent = LocalStudioAccent.current
    val animate = shouldAnimate()
    val shift = if (animate) {
        val inf = rememberInfiniteTransition(label = "shimmer")
        val v by inf.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmer_x"
        )
        v
    } else 0.5f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        accent.gradientEnd.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.surfaceVariant
                    ),
                    start = Offset(shift * 400f, 0f),
                    end = Offset((shift + 1f) * 400f, 300f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        ThinkingIndicator(label = label)
    }
}

@Composable
fun VoiceWaveformCanvas(
    amplitude: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val animate = shouldAnimate()
    val phase = if (animate && isActive) {
        val inf = rememberInfiniteTransition(label = "wave")
        val v by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1050, easing = LinearEasing), RepeatMode.Restart),
            label = "wave_phase"
        )
        v
    } else 0f

    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val barCount = 34
        val spacing = size.width / barCount
        val effectiveAmp = if (isActive) amplitude.coerceIn(0.22f, 1.0f) else 0.14f
        for (i in 0 until barCount) {
            val norm = i.toFloat() / barCount.toFloat()
            val envelope = sin(norm * PI).toFloat()
            val wave = sin(phase + i * 0.48f) * 0.5f + 0.5f
            val barH = size.height * 0.82f * effectiveAmp * envelope * (0.35f + 0.65f * wave)
            val x = i * spacing + spacing / 2f
            val barBrush = Brush.verticalGradient(
                listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink)
            )
            drawLine(
                brush = barBrush,
                start = Offset(x, midY - barH / 2f),
                end = Offset(x, midY + barH / 2f),
                strokeWidth = (spacing * 0.48f).coerceAtLeast(3.5f),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ProviderStatusBadge(status: ProviderConnectionStatus) {
    val (color, bg) = when (status) {
        ProviderConnectionStatus.CONNECTED,
        ProviderConnectionStatus.READY -> StatusSuccess to StatusSuccess.copy(alpha = 0.16f)
        ProviderConnectionStatus.RATE_LIMITED -> StatusWarning to StatusWarning.copy(alpha = 0.16f)
        ProviderConnectionStatus.ERROR -> StatusError to StatusError.copy(alpha = 0.16f)
        ProviderConnectionStatus.UNCONFIGURED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}
