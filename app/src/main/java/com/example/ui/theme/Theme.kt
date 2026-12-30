package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AccentPreset
import com.example.data.prefs.StudioSettings
import com.example.data.prefs.ThemeMode

data class StudioAccentColors(
    val gradientStart: Color,
    val gradientEnd: Color,
    val accentPink: Color = SmpNeonPink,
    val glow: Color,
    val neonIntensity: Float = 1.0f,
    val isDark: Boolean
)

val LocalStudioAccent = staticCompositionLocalOf {
    StudioAccentColors(
        gradientStart = SmpGlowCyan,
        gradientEnd = SmpNeonPurple,
        accentPink = SmpNeonPink,
        glow = SmpNeonPurple.copy(alpha = 0.28f),
        neonIntensity = 1.0f,
        isDark = true
    )
}

val LocalStudioSettings = staticCompositionLocalOf { StudioSettings() }

private val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun SmpAiStudioTheme(
    settings: StudioSettings = StudioSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val (primaryColor, secondaryColor, tertiaryColor) = when (settings.accentPreset) {
        AccentPreset.SMP_NEON -> Triple(
            if (useDark) SmpGlowCyan else SmpElectricBlue,
            SmpNeonPurple,
            SmpNeonPink
        )
        AccentPreset.CYAN_VIOLET -> Triple(
            if (useDark) NeonCyan else NeonCyanDark,
            ElectricViolet,
            ElectricVioletSoft
        )
        AccentPreset.EMERALD_TEAL -> Triple(
            if (useDark) AuroraEmerald else AuroraEmeraldDark,
            AuroraTeal,
            NeonCyan
        )
        AccentPreset.AMBER_ROSE -> Triple(
            if (useDark) SolarisRose else SolarisRoseDark,
            SolarisAmber,
            ElectricViolet
        )
        AccentPreset.NEON_BLUE -> Triple(
            if (useDark) ElectricCobalt else ElectricCobaltDark,
            ElectricSky,
            ElectricVioletSoft
        )
        AccentPreset.DYNAMIC -> Triple(SmpGlowCyan, SmpNeonPurple, SmpNeonPink)
    }

    val colorScheme = if (settings.accentPreset == AccentPreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val ctx = LocalContext.current
        if (useDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (useDark) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = Color(0xFF040918),
            primaryContainer = ObsidianSurfaceBright,
            onPrimaryContainer = Color(0xFFE7EEFF),
            secondary = secondaryColor,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFF281A4D),
            onSecondaryContainer = Color(0xFFEDE2FF),
            tertiary = tertiaryColor,
            background = ObsidianVoid,
            onBackground = Color(0xFFF3F6FF),
            surface = ObsidianSurface,
            onSurface = Color(0xFFF3F6FF),
            surfaceVariant = ObsidianSurfaceHigh,
            onSurfaceVariant = Color(0xFFA9B4D4),
            outline = ObsidianOutline,
            error = StatusError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEAFE),
            onPrimaryContainer = Color(0xFF0A1B44),
            secondary = secondaryColor,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF3E8FF),
            onSecondaryContainer = Color(0xFF3B0764),
            tertiary = tertiaryColor,
            background = PearlBackground,
            onBackground = Color(0xFF0E152B),
            surface = PearlSurface,
            onSurface = Color(0xFF0E152B),
            surfaceVariant = PearlSurfaceHigh,
            onSurfaceVariant = Color(0xFF4B5778),
            outline = PearlOutline,
            error = StatusError,
            onError = Color.White
        )
    }

    val neon = settings.neonIntensity.coerceIn(0.3f, 1.5f)
    val accent = StudioAccentColors(
        gradientStart = colorScheme.primary,
        gradientEnd = colorScheme.secondary,
        accentPink = colorScheme.tertiary,
        glow = colorScheme.secondary.copy(alpha = (if (useDark) 0.28f else 0.14f) * neon),
        neonIntensity = neon,
        isDark = useDark
    )

    val typography = buildStudioTypography(settings.fontSizePreset.scale)

    CompositionLocalProvider(
        LocalStudioAccent provides accent,
        LocalStudioSettings provides settings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = StudioShapes
        ) {
            CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
                content()
            }
        }
    }
}
