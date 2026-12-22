package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TactixDarkColorScheme = darkColorScheme(
    primary = TactixPrimary,
    onPrimary = TactixOnPrimary,
    primaryContainer = TactixPrimaryContainer,
    onPrimaryContainer = TactixOnPrimaryContainer,
    secondary = TactixSecondary,
    onSecondary = TactixOnSecondary,
    secondaryContainer = TactixSecondaryContainer,
    onSecondaryContainer = TactixOnSecondaryContainer,
    tertiary = TactixAnalytics,
    onTertiary = TactixBackground,
    tertiaryContainer = TactixAnalyticsContainer,
    onTertiaryContainer = TactixAnalytics,
    background = TactixBackground,
    onBackground = TactixTextPrimary,
    surface = TactixSurface,
    onSurface = TactixTextPrimary,
    surfaceVariant = TactixSurfaceVariant,
    onSurfaceVariant = TactixTextSecondary,
    surfaceContainerLowest = TactixBackground,
    surfaceContainerLow = TactixSurface,
    surfaceContainer = TactixSurfaceVariant,
    surfaceContainerHigh = TactixSurfaceElevated,
    surfaceContainerHighest = TactixOutlineSubtle,
    outline = TactixOutline,
    outlineVariant = TactixOutlineSubtle,
    error = TactixWarning,
    onError = TactixBackground,
    errorContainer = TactixWarningContainer,
    onErrorContainer = TactixWarning
)

val TactixShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TactixAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TactixDarkColorScheme,
        typography = TactixTypography,
        shapes = TactixShapes,
        content = content
    )
}
