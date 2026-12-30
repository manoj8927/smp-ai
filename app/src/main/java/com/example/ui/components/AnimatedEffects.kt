package com.example.ui.components

import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.example.ui.theme.TileGreenStart
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class BackgroundMood(
    val primaryBlob: Color,
    val secondaryBlob: Color,
    val waveAccent: Color
) {
    COSMIC_HOME(SmpElectricBlue, SmpNeonPurple, SmpGlowCyan),
    CYBER_CHAT(SmpGlowCyan, SmpElectricBlue, SmpNeonPurple),
    AURORA_IMAGE(SmpNeonPurple, SmpNeonPink, SmpGlowCyan),
    CINEMA_VIDEO(SmpNeonPink, SmpElectricBlue, SmpNeonPurple),
    SONIC_VOICE(TileGreenStart, SmpGlowCyan, SmpNeonPurple),
    GATEWAY_MATRIX(Color(0xFF1D4ED8), Color(0xFF06B6D4), SmpNeonPink)
}

fun backgroundMoodForRoute(route: String): BackgroundMood = when {
    route == "chat" -> BackgroundMood.CYBER_CHAT
    route == "image_studio" -> BackgroundMood.AURORA_IMAGE
    route == "video_studio" -> BackgroundMood.CINEMA_VIDEO
    route == "voice_studio" -> BackgroundMood.SONIC_VOICE
    route.startsWith("providers") || route.contains("gateway") || route.startsWith("model_explorer") -> BackgroundMood.GATEWAY_MATRIX
    else -> BackgroundMood.COSMIC_HOME
}

enum class AiOrbState {
    IDLE,
    THINKING,
    GENERATING,
    SPEAKING,
    ERROR
}

enum class ToastTone {
    INFO,
    SUCCESS,
    ERROR
}

fun View.performStudioHaptic(settings: StudioSettings, strong: Boolean = false) {
    if (!settings.hapticsEnabled) return
    val flag = if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
    performHapticFeedback(flag)
}

@Composable
fun rememberIsAppForeground(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { source, _ ->
            isForeground = source.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isForeground
}

@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun shouldAnimate(settings: StudioSettings = LocalStudioSettings.current): Boolean {
    val isForeground = rememberIsAppForeground()
    val systemReduced = rememberSystemReduceMotion()
    return settings.animationsEnabled && !settings.reduceMotion && !systemReduced && isForeground
}

@Composable
fun rememberConditionalInfinitePhase(
    enabled: Boolean,
    durationMillis: Int,
    targetValue: Float = (2f * PI.toFloat()),
    label: String = "phase"
): State<Float> {
    return if (enabled) {
        val transition = rememberInfiniteTransition(label = label)
        transition.animateFloat(
            initialValue = 0f,
            targetValue = targetValue,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMillis.coerceAtLeast(300), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "${label}_val"
        )
    } else {
        rememberUpdatedState(0.75f)
    }
}

@Composable
fun AnimatedStudioBackground(
    modifier: Modifier = Modifier,
    mood: BackgroundMood = BackgroundMood.COSMIC_HOME,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val speed = settings.animationIntensity.speedMultiplier

    val blobPrimary by animateColorAsState(
        targetValue = mood.primaryBlob,
        animationSpec = tween(if (animate) 650 else 0),
        label = "bg_blob_1"
    )
    val blobSecondary by animateColorAsState(
        targetValue = mood.secondaryBlob,
        animationSpec = tween(if (animate) 650 else 0),
        label = "bg_blob_2"
    )
    val waveAccent by animateColorAsState(
        targetValue = mood.waveAccent,
        animationSpec = tween(if (animate) 650 else 0),
        label = "bg_wave"
    )

    val phaseState = rememberConditionalInfinitePhase(
        enabled = animate && settings.backgroundEffectsEnabled,
        durationMillis = (11000 / speed).toInt().coerceIn(4500, 24000),
        label = "bg_aurora"
    )

    val bgColor = MaterialTheme.colorScheme.background
    val neon = accent.neonIntensity

    Box(modifier = modifier.background(bgColor)) {
        if (settings.backgroundEffectsEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val phase = phaseState.value
                val darkMultiplier = if (accent.isDark) 1f else 0.45f

                // Moving primary aurora glow
                val ox1 = w * (0.24f + 0.16f * sin(phase))
                val oy1 = h * (0.14f + 0.08f * cos(phase * 0.7f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            blobPrimary.copy(alpha = (0.22f * neon * darkMultiplier).coerceAtMost(0.45f)),
                            Color.Transparent
                        ),
                        center = Offset(ox1, oy1),
                        radius = w * 0.78f
                    ),
                    center = Offset(ox1, oy1),
                    radius = w * 0.78f
                )

                // Moving secondary aurora + pink cosmic nebula
                val ox2 = w * (0.78f - 0.14f * sin(phase + 1.4f))
                val oy2 = h * (0.76f + 0.09f * cos(phase * 0.6f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            blobSecondary.copy(alpha = (0.22f * neon * darkMultiplier).coerceAtMost(0.45f)),
                            accent.accentPink.copy(alpha = (0.10f * neon * darkMultiplier).coerceAtMost(0.28f)),
                            Color.Transparent
                        ),
                        center = Offset(ox2, oy2),
                        radius = w * 0.74f
                    ),
                    center = Offset(ox2, oy2),
                    radius = w * 0.74f
                )

                // Flowing neon light energy wave ribbon
                val wavePath = Path()
                val baseY = h * 0.52f
                val step = (w / 18f).coerceAtLeast(16f)
                wavePath.moveTo(0f, baseY + sin(phase) * h * 0.03f)
                var x = step
                while (x <= w + step) {
                    val norm = x / w
                    val y = baseY + sin(phase * 1.3f + norm * 4.5f) * h * 0.036f
                    wavePath.lineTo(x, y)
                    x += step
                }
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            waveAccent.copy(alpha = 0.18f * neon * darkMultiplier),
                            blobSecondary.copy(alpha = 0.16f * neon * darkMultiplier),
                            Color.Transparent
                        )
                    ),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )

                // Subtle galaxy starfield twinkling
                val starSeeds = listOf(
                    0.08f to 0.12f, 0.22f to 0.07f, 0.41f to 0.19f, 0.64f to 0.09f, 0.89f to 0.15f,
                    0.14f to 0.46f, 0.83f to 0.41f, 0.29f to 0.71f, 0.72f to 0.88f, 0.91f to 0.67f
                )
                starSeeds.forEachIndexed { idx, (sx, sy) ->
                    val twinkle = 0.22f + 0.45f * (0.5f + 0.5f * sin(phase * 1.8f + idx * 1.1f))
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle * darkMultiplier),
                        radius = if (idx % 2 == 0) 2.2f else 1.5f,
                        center = Offset(w * sx, h * sy)
                    )
                }
            }

            if (settings.particleEffectsEnabled) {
                AnimatedNeonParticleField(modifier = Modifier.fillMaxSize())
            }
        }
        content()
    }
}

@Composable
fun GlassStudioCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlightBorder: Boolean = false,
    enableTilt: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var tiltOffset by remember { mutableStateOf(Offset.Zero) }

    val scale by animateFloatAsState(
        targetValue = if (pressed && animate && onClick != null) 0.972f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "card_press"
    )
    val rotX by animateFloatAsState(
        targetValue = if (pressed && enableTilt && animate) tiltOffset.y * 4f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_rot_x"
    )
    val rotY by animateFloatAsState(
        targetValue = if (pressed && enableTilt && animate) tiltOffset.x * -4f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_rot_y"
    )

    val borderShiftState = rememberConditionalInfinitePhase(
        enabled = animate && highlightBorder,
        durationMillis = (4200 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(2200, 9000),
        targetValue = 1f,
        label = "card_border_flow"
    )

    val neon = accent.neonIntensity
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = if (accent.isDark) 0.88f else 0.95f)
    val shift = borderShiftState.value
    val borderBrush = if (highlightBorder) {
        val alpha1 = (0.82f * neon).coerceAtMost(1f)
        val alpha2 = (0.88f * neon).coerceAtMost(1f)
        val alpha3 = (0.74f * neon).coerceAtMost(1f)
        val colors = if (shift > 0.5f) {
            listOf(
                accent.accentPink.copy(alpha = alpha3),
                accent.gradientStart.copy(alpha = alpha1),
                accent.gradientEnd.copy(alpha = alpha2)
            )
        } else {
            listOf(
                accent.gradientStart.copy(alpha = alpha1),
                accent.gradientEnd.copy(alpha = alpha2),
                accent.accentPink.copy(alpha = alpha3)
            )
        }
        Brush.linearGradient(colors)
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outline.copy(alpha = if (accent.isDark) 0.72f else 0.50f),
                accent.gradientEnd.copy(alpha = if (accent.isDark) 0.36f else 0.22f)
            )
        )
    }

    val shape = RoundedCornerShape(cornerRadius)
    val sheenColor = if (accent.isDark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.25f)

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationX = rotX
                rotationY = rotY
                cameraDistance = 12f * density
            }
            .clip(shape)
            .then(
                if (enableTilt && animate) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = { offset ->
                                val nx = ((offset.x / size.width.coerceAtLeast(1)) - 0.5f).coerceIn(-1f, 1f)
                                val ny = ((offset.y / size.height.coerceAtLeast(1)) - 0.5f).coerceIn(-1f, 1f)
                                tiltOffset = Offset(nx, ny)
                                tryAwaitRelease()
                                tiltOffset = Offset.Zero
                            }
                        )
                    }
                } else Modifier
            )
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
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(if (highlightBorder) 1.5.dp else 1.dp, borderBrush),
        tonalElevation = if (highlightBorder) 4.dp else 2.dp
    ) {
        Box(
            modifier = Modifier.drawBehind {
                // Soft glass sheen reflection at top edge
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(sheenColor, Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.65f, size.height * 0.55f)
                    )
                )
            },
            content = content
        )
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
    val accent = LocalStudioAccent.current
    val animate = shouldAnimate(settings)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && animate && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "grad_btn_press"
    )
    val glowPhase = rememberConditionalInfinitePhase(
        enabled = animate && enabled,
        durationMillis = (2600 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(1300, 5200),
        label = "grad_btn_shimmer"
    )

    val glowColor = (colors.getOrNull(colors.size / 2) ?: accent.gradientEnd)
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
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                if (enabled) {
                    val pulse = 0.16f + 0.10f * sin(glowPhase.value)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = (pulse * accent.neonIntensity).coerceAtMost(0.42f)),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.maxDimension * 0.65f
                        )
                    )
                }
            }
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
    var showRobot by remember { mutableStateOf(false) }
    val studioSubtitle = "AI Studio"
    var revealedChars by remember { mutableIntStateOf(if (animate) 0 else studioSubtitle.length) }

    LaunchedEffect(visible, animate) {
        if (visible) {
            showLogo = true
            if (animate) {
                delay(180L)
                showRobot = true
                for (i in 1..studioSubtitle.length) {
                    revealedChars = i
                    delay(55L)
                }
                delay(1150L)
            } else {
                showRobot = true
                revealedChars = studioSubtitle.length
                delay(320L)
            }
            onSplashComplete()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(420)) + scaleOut(targetScale = 1.06f, animationSpec = tween(420))
    ) {
        val ringRotation = rememberConditionalInfinitePhase(
            enabled = animate,
            durationMillis = 3600,
            targetValue = 360f,
            label = "splash_ring_rot"
        )
        val pulseScale = rememberConditionalInfinitePhase(
            enabled = animate,
            durationMillis = 1600,
            label = "splash_ring_pulse"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040612)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(SmpElectricBlue.copy(alpha = 0.30f), SmpNeonPurple.copy(alpha = 0.24f), Color.Transparent)
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.5f, h * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(SmpNeonPink.copy(alpha = 0.24f), Color.Transparent)
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.8f, h * 0.75f)
                )
            }
            if (settings.particleEffectsEnabled) {
                AnimatedNeonParticleField(modifier = Modifier.fillMaxSize())
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                AnimatedVisibility(
                    visible = showLogo,
                    enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)) + fadeIn()
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(244.dp)) {
                        // Rotating Outer & Inner Circular Neon Energy Rings
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = if (animate) 0.96f + 0.05f * sin(pulseScale.value) else 1f
                                    scaleX = p
                                    scaleY = p
                                }
                        ) {
                            val r = size.minDimension / 2f
                            rotate(degrees = ringRotation.value) {
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink, SmpElectricBlue, SmpGlowCyan)
                                    ),
                                    radius = r - 12f,
                                    style = Stroke(width = 8.5f, cap = StrokeCap.Round)
                                )
                            }
                            rotate(degrees = -ringRotation.value * 0.7f) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(Color.Transparent, SmpGlowCyan, SmpNeonPink, Color.Transparent)
                                    ),
                                    startAngle = 20f,
                                    sweepAngle = 220f,
                                    useCenter = false,
                                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                                )
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(SmpNeonPurple.copy(alpha = 0.25f), Color.Transparent)
                                ),
                                radius = r
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            SmpCrownLogo(size = 56.dp, animated = animate)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "SMP",
                                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                            Text(
                                text = studioSubtitle.take(revealedChars.coerceIn(0, studioSubtitle.length)),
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
                AnimatedVisibility(
                    visible = showRobot,
                    enter = slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(tween(300))
                ) {
                    CuteAiRobotIllustration(size = 128.dp)
                }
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
fun AiStatusOrb(
    state: AiOrbState,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val animate = shouldAnimate(settings)
    val speed = settings.animationIntensity.speedMultiplier

    val duration = when (state) {
        AiOrbState.IDLE -> (3200 / speed).toInt()
        AiOrbState.THINKING -> (1400 / speed).toInt()
        AiOrbState.GENERATING -> (950 / speed).toInt()
        AiOrbState.SPEAKING -> (1100 / speed).toInt()
        AiOrbState.ERROR -> (1600 / speed).toInt()
    }.coerceIn(500, 5000)

    val phaseState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = duration,
        label = "ai_status_orb_${state.name}"
    )

    val (colorA, colorB) = when (state) {
        AiOrbState.IDLE -> SmpGlowCyan to SmpElectricBlue
        AiOrbState.THINKING -> SmpElectricBlue to SmpNeonPurple
        AiOrbState.GENERATING -> SmpNeonPurple to SmpNeonPink
        AiOrbState.SPEAKING -> TileGreenStart to SmpGlowCyan
        AiOrbState.ERROR -> StatusError to StatusWarning
    }

    val animColorA by animateColorAsState(colorA, tween(320), label = "orb_a")
    val animColorB by animateColorAsState(colorB, tween(320), label = "orb_b")

    Box(
        modifier = modifier
            .size(size)
            .testTag("ai_status_orb_${state.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val p = phaseState.value
            val pulse = if (animate) {
                when (state) {
                    AiOrbState.SPEAKING -> 0.85f + 0.15f * sin(p * 2f)
                    AiOrbState.GENERATING -> 0.88f + 0.12f * sin(p * 2f)
                    AiOrbState.ERROR -> 0.86f + 0.14f * sin(p)
                    else -> 0.92f + 0.08f * sin(p)
                }
            } else 0.95f

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        animColorA.copy(alpha = 0.34f * accent.neonIntensity),
                        animColorB.copy(alpha = 0.14f * accent.neonIntensity),
                        Color.Transparent
                    )
                ),
                radius = r * pulse
            )

            rotate(degrees = if (animate) (p * 180f / PI.toFloat()) else 0f) {
                drawCircle(
                    brush = Brush.sweepGradient(listOf(animColorA, animColorB, animColorA)),
                    radius = r * 0.78f,
                    style = Stroke(
                        width = if (state == AiOrbState.GENERATING || state == AiOrbState.THINKING) 3.5f else 2.2f,
                        cap = StrokeCap.Round
                    )
                )
            }

            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), animColorA, animColorB)),
                radius = r * 0.34f * pulse
            )

            if (state == AiOrbState.THINKING && animate) {
                val sparkPos = Offset(
                    center.x + cos(p * 2f) * r * 0.78f,
                    center.y + sin(p * 2f) * r * 0.78f
                )
                drawCircle(color = Color.White, radius = 2.6f, center = sparkPos)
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

    val phaseState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (950 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(550, 2000),
        targetValue = 3f,
        label = "thinking_dots"
    )

    Row(
        modifier = modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AiStatusOrb(state = AiOrbState.THINKING, size = 24.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { index ->
                val active = if (animate) ((phaseState.value - index).coerceIn(0f, 1f)) else 0.7f
                val dotScale = 0.72f + 0.42f * sin(active * PI).toFloat()
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer {
                            scaleX = dotScale
                            scaleY = dotScale
                            translationY = -dotScale * 3f + 2f
                        }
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
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val speed = settings.animationIntensity.speedMultiplier

    val shiftState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (1300 / speed).toInt().coerceIn(700, 2800),
        targetValue = 3f,
        label = "shimmer_x"
    )
    val ringRotState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (1400 / speed).toInt().coerceIn(700, 2800),
        targetValue = 360f,
        label = "shimmer_ring"
    )

    val shift = if (animate) shiftState.value - 1f else 0.5f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        accent.gradientEnd.copy(alpha = 0.30f * accent.neonIntensity),
                        accent.gradientStart.copy(alpha = 0.22f * accent.neonIntensity),
                        MaterialTheme.colorScheme.surfaceVariant
                    ),
                    start = Offset(shift * 420f, 0f),
                    end = Offset((shift + 1f) * 420f, 320f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(degrees = ringRotState.value) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink, SmpGlowCyan)
                            ),
                            startAngle = 0f,
                            sweepAngle = 280f,
                            useCenter = false,
                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent.gradientStart,
                    modifier = Modifier.size(24.dp)
                )
            }
            ThinkingIndicator(label = label)
        }
    }
}

@Composable
fun VoiceWaveformCanvas(
    amplitude: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val phaseState = rememberConditionalInfinitePhase(
        enabled = animate && isActive,
        durationMillis = (1050 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(550, 2200),
        label = "wave_phase"
    )

    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val barCount = 36
        val spacing = size.width / barCount
        val effectiveAmp = if (isActive) amplitude.coerceIn(0.24f, 1.0f) else 0.14f
        val phase = phaseState.value
        for (i in 0 until barCount) {
            val norm = i.toFloat() / barCount.toFloat()
            val envelope = sin(norm * PI).toFloat()
            val wave = sin(phase + i * 0.48f) * 0.5f + 0.5f
            val barH = size.height * 0.84f * effectiveAmp * envelope * (0.35f + 0.65f * wave)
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
fun StudioAnimatedToast(
    message: String?,
    tone: ToastTone = ToastTone.INFO,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            delay(2600L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = if (animate) spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow) else tween(0)
        ) + fadeIn(tween(if (animate) 200 else 0)),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(if (animate) 200 else 0)
        ) + fadeOut(tween(if (animate) 180 else 0)),
        modifier = modifier
    ) {
        val (tint, icon) = when (tone) {
            ToastTone.SUCCESS -> StatusSuccess to Icons.Rounded.CheckCircle
            ToastTone.ERROR -> StatusError to Icons.Rounded.ErrorOutline
            ToastTone.INFO -> SmpGlowCyan to Icons.Rounded.Info
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.2.dp, tint.copy(alpha = 0.7f)),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("studio_animated_toast")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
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
        color = bg,
        contentColor = color
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = color,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(240)) },
                label = "status_dot"
            ) { dotColor ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}
