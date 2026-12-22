package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val HanaDarkColors = darkColorScheme(
    primary = HanaCyan,
    onPrimary = HanaVoid,
    primaryContainer = Color(0xFF063245),
    onPrimaryContainer = HanaCyanGlow,
    secondary = HanaRed,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3E0A1D),
    onSecondaryContainer = HanaRedGlow,
    tertiary = HanaEmerald,
    onTertiary = HanaVoid,
    background = HanaVoid,
    onBackground = HanaTextPrimary,
    surface = HanaNavySurface,
    onSurface = HanaTextPrimary,
    surfaceVariant = HanaNavyCard,
    onSurfaceVariant = HanaTextMuted,
    surfaceContainerLow = HanaNavySurface,
    surfaceContainer = HanaNavyCard,
    surfaceContainerHigh = HanaNavyCardHigh,
    outline = HanaOutline,
    outlineVariant = Color(0xFF15243D),
    error = HanaRed,
    onError = Color.White
)

private val HanaLightColors = lightColorScheme(
    primary = LightCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F1FA),
    onPrimaryContainer = Color(0xFF00364B),
    secondary = LightRed,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCE5),
    onSecondaryContainer = Color(0xFF4F0018),
    tertiary = Color(0xFF00875A),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardHigh,
    onSurfaceVariant = LightTextMuted,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightCardHigh,
    surfaceContainerHigh = Color(0xFFD7E6F5),
    outline = LightOutline,
    outlineVariant = Color(0xFFD5E3F0),
    error = LightRed,
    onError = Color.White
)

val HanaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun HanaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) HanaDarkColors else HanaLightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HanaTypography,
        shapes = HanaShapes,
        content = content
    )
}
