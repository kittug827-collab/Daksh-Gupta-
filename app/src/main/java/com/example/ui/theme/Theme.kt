package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyanSoft,
    secondary = CobaltTelemetry,
    onSecondary = StarlightText,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = StarlightText,
    tertiary = AmberTactical,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberTactical,
    background = ObsidianVoid,
    onBackground = StarlightText,
    surface = DeepSlate,
    onSurface = StarlightText,
    surfaceVariant = GlassPanel,
    onSurfaceVariant = MistSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = GlassPanel,
    surfaceContainerHigh = GlassElevated,
    surfaceContainerHighest = GlassHighlight,
    outline = HudBorder,
    outlineVariant = HudBorderSubtle,
    error = CoralFault,
    onError = ObsidianVoid,
    errorContainer = CoralContainer,
    onErrorContainer = CoralFault
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
