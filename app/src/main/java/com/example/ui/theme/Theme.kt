package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepTeal,
    primaryContainer = DeepTeal,
    onPrimaryContainer = CyanTint,
    secondary = WarmAmber,
    onSecondary = DeepAmber,
    secondaryContainer = DeepAmber,
    onSecondaryContainer = AmberTint,
    tertiary = SoftViolet,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = ElevatedSlate,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = CoralRose
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = PureSurface,
    primaryContainer = CyanTint,
    onPrimaryContainer = DeepTeal,
    secondary = AmberSecondaryLight,
    onSecondary = PureSurface,
    secondaryContainer = AmberTint,
    onSecondaryContainer = DeepAmber,
    tertiary = SoftViolet,
    background = CloudBg,
    onBackground = TextPrimaryLight,
    surface = PureSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = HairlineBorderLight,
    outlineVariant = HairlineBorderLight,
    error = CoralRose
)

val EdgePadShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EdgePadTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EdgePadTypography,
        shapes = EdgePadShapes,
        content = content
    )
}
