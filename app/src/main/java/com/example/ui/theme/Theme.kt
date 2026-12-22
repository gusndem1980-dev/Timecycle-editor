package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = SunsetAmber,
    onPrimary = ObsidianBg,
    primaryContainer = SunsetAmberMuted,
    onPrimaryContainer = SunsetAmber,
    secondary = PacificCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = PacificCyanMuted,
    onSecondaryContainer = PacificCyan,
    tertiary = IrisAccent,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = GunmetalCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = GunmetalCard,
    surfaceContainerHigh = GunmetalHighlight,
    surfaceContainerHighest = ElevatedControl,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.55f),
    error = CoralAlert,
    onError = ObsidianBg,
    errorContainer = CoralMuted,
    onErrorContainer = CoralAlert,
)

val TimecycleShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TimecycleLabTheme(
    content: @Composable () -> Unit,
) {
    // Deliberate fixed Cinema Dark Studio palette for accurate HDR/color-grading perception
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = TimecycleTypography,
        shapes = TimecycleShapes,
        content = content,
    )
}
