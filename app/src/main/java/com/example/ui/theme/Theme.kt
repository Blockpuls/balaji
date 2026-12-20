package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = DeepForest,
    onPrimaryContainer = EmeraldSoft,
    secondary = DeepForestElevated,
    onSecondary = PureWhite,
    secondaryContainer = DarkSurfaceMuted,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = UrgentOrange,
    onTertiary = PureWhite,
    background = DarkBg,
    onBackground = DarkInkPrimary,
    surface = DarkSurfaceCard,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceMuted,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = ErrorRed,
    onError = PureWhite
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDarkText,
    secondary = DeepForest,
    onSecondary = PureWhite,
    secondaryContainer = SubtleSurface,
    onSecondaryContainer = InkPrimary,
    tertiary = UrgentOrange,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftCanvas,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = ErrorRed,
    onError = PureWhite
)

val BalajiShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BalajiShapes,
        content = content
    )
}
