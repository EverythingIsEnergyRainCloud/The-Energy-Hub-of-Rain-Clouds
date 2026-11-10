package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FlowStackDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = Color(0xFFB3F7FF),
    secondary = SignalAmber,
    onSecondary = OnSignalAmber,
    secondaryContainer = DeepAmberContainer,
    onSecondaryContainer = Color(0xFFFFDF9E),
    tertiary = NeuralViolet,
    onTertiary = Color(0xFF1A0942),
    tertiaryContainer = DeepVioletContainer,
    onTertiaryContainer = Color(0xFFE7DEFF),
    background = StudioObsidian,
    onBackground = TextPrimaryDark,
    surface = StudioSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = OutlineDark,
    error = CoralError
)

private val FlowStackLightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8EAFF),
    onPrimaryContainer = Color(0xFF001F25),
    secondary = SecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDF9A),
    onSecondaryContainer = Color(0xFF271900),
    tertiary = TertiaryLight,
    onTertiary = Color.White,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant
)

val FlowStackShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FlowStackTheme(
    darkTheme: Boolean = true, // Creator Studio luxury dark aesthetic by default
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FlowStackDarkColorScheme else FlowStackLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = FlowStackShapes,
        content = content
    )
}
