package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = TacticalCrimson,
    onPrimary = TacticalCream,
    primaryContainer = TacticalCrimsonDark,
    onPrimaryContainer = TacticalCream,
    secondary = TacticalCyan,
    onSecondary = TacticalSlate,
    tertiary = TacticalAmber,
    onTertiary = TacticalSlate,
    background = TacticalSlate,
    onBackground = TacticalCream,
    surface = TacticalSlateElevated,
    onSurface = TacticalCream,
    surfaceVariant = TacticalSlateCard,
    onSurfaceVariant = TacticalMuted,
    outline = TacticalBorder,
    error = TacticalCrimson,
    onError = TacticalCream,
)

private val TacticalShapes = Shapes(
    extraSmall = CutCornerShape(2.dp),
    small = CutCornerShape(4.dp),
    medium = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun VectrTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content,
    )
}
