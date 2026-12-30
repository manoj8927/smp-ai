package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import kotlin.math.sin

private data class BottomTabSpec(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun SmpStudioBottomBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    onCenterAiAssistantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val view = LocalView.current
    val animate = shouldAnimate(settings)

    val orbPulsePhase = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (1800 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(900, 3600),
        label = "center_orb_pulse"
    )
    val orbRingRot = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (3400 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(1600, 6500),
        targetValue = 360f,
        label = "center_orb_ring"
    )

    val leftTabs = listOf(
        BottomTabSpec("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
        BottomTabSpec("ai_tools", "Tools", Icons.Rounded.Build, Icons.Outlined.Build)
    )
    val rightTabs = listOf(
        BottomTabSpec("history", "History", Icons.Rounded.History, Icons.Outlined.History),
        BottomTabSpec("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (accent.isDark) 0.96f else 0.98f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    accent.gradientStart.copy(alpha = 0.35f * accent.neonIntensity),
                    accent.gradientEnd.copy(alpha = 0.55f * accent.neonIntensity),
                    accent.accentPink.copy(alpha = 0.35f * accent.neonIntensity)
                )
            )
        ),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            leftTabs.forEach { tab ->
                BottomTabItem(
                    spec = tab,
                    selected = currentRoute == tab.route,
                    animate = animate,
                    pulsePhase = orbPulsePhase.value,
                    onClick = {
                        view.performStudioHaptic(settings)
                        onSelectRoute(tab.route)
                    }
                )
            }

            // Center Glowing AI Assistant Orb with rotating neon outer energy halo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .offset(y = (-4).dp)
                    .clickable(
                        onClick = {
                            view.performStudioHaptic(settings, strong = true)
                            onCenterAiAssistantClick()
                        }
                    )
                    .testTag("bottom_nav_ai_assistant")
            ) {
                Box(
                    modifier = Modifier.size(62.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (animate || currentRoute == "chat") {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            rotate(degrees = orbRingRot.value) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink, SmpGlowCyan)
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = if (currentRoute == "chat") 360f else 240f,
                                    useCenter = false,
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                val s = if (animate) 0.97f + 0.055f * sin(orbPulsePhase.value) else 1f
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(SmpGlowCyan, SmpElectricBlue, SmpNeonPurple, SmpNeonPink)
                                )
                            )
                            .border(
                                width = 2.dp,
                                color = Color.White.copy(alpha = 0.72f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI Assistant",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }

            rightTabs.forEach { tab ->
                BottomTabItem(
                    spec = tab,
                    selected = currentRoute == tab.route,
                    animate = animate,
                    pulsePhase = orbPulsePhase.value,
                    onClick = {
                        view.performStudioHaptic(settings)
                        onSelectRoute(tab.route)
                    }
                )
            }
        }
    }
}

@Composable
private fun BottomTabItem(
    spec: BottomTabSpec,
    selected: Boolean,
    animate: Boolean,
    pulsePhase: Float,
    onClick: () -> Unit
) {
    val accent = LocalStudioAccent.current
    val contentColor by animateColorAsState(
        targetValue = if (selected) accent.gradientStart else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(if (animate) 220 else 0),
        label = "tab_color"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected && animate) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "tab_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                if (selected) {
                    val glowPulse = if (animate) 0.18f + 0.09f * sin(pulsePhase) else 0.20f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.gradientStart.copy(alpha = (glowPulse * accent.neonIntensity).coerceAtMost(0.45f)),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.maxDimension * 0.65f
                        )
                    )
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("bottom_nav_${spec.route}")
    ) {
        Crossfade(
            targetState = selected,
            animationSpec = tween(if (animate) 180 else 0),
            label = "tab_icon_morph"
        ) { isSel ->
            Icon(
                imageVector = if (isSel) spec.selectedIcon else spec.unselectedIcon,
                contentDescription = spec.label,
                tint = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor
        )
    }
}
