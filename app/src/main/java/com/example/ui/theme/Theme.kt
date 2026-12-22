package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = UnscOliveBright,
    onPrimary = VoidSlate,
    primaryContainer = UnscOliveDark,
    onPrimaryContainer = UnscSteel,
    secondary = PassiveBlue,
    onSecondary = VoidSlate,
    secondaryContainer = Color(0xFF1F3847),
    onSecondaryContainer = UnscSteel,
    tertiary = FloodToxic,
    onTertiary = VoidSlate,
    tertiaryContainer = FloodToxicDim,
    onTertiaryContainer = UnscSteel,
    background = VoidSlate,
    onBackground = UnscSteel,
    surface = PanelDark,
    onSurface = UnscSteel,
    surfaceVariant = PanelElevated,
    onSurfaceVariant = UnscMuted,
    outline = PanelBorder,
    error = AlertRed,
    onError = VoidSlate,
)

private val TacticalShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
)

@Composable
fun FloodFoodTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content,
    )
}
