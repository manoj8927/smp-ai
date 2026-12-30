package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    val orbPulse = if (animate) {
        val inf = rememberInfiniteTransition(label = "center_orb")
        val v by inf.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "orb_scale"
        )
        v
    } else 1f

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
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    accent.gradientStart.copy(alpha = 0.35f),
                    accent.gradientEnd.copy(alpha = 0.55f),
                    accent.accentPink.copy(alpha = 0.35f)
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
                    onClick = {
                        view.performStudioHaptic(settings)
                        onSelectRoute(tab.route)
                    }
                )
            }

            // Center Glowing AI Assistant Orb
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
                    modifier = Modifier
                        .size(54.dp)
                        .scale(orbPulse)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(SmpGlowCyan, SmpElectricBlue, SmpNeonPurple, SmpNeonPink)
                            )
                        )
                        .border(
                            width = 2.dp,
                            color = Color.White.copy(alpha = 0.65f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "AI Assistant",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            rightTabs.forEach { tab ->
                BottomTabItem(
                    spec = tab,
                    selected = currentRoute == tab.route,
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
    onClick: () -> Unit
) {
    val accent = LocalStudioAccent.current
    val contentColor = if (selected) accent.gradientStart else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("bottom_nav_${spec.route}")
    ) {
        Icon(
            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
            contentDescription = spec.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor
        )
    }
}
