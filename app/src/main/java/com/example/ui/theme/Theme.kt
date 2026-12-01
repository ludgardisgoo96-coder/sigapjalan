package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PuprAmber,
    onPrimary = PuprSlate,
    primaryContainer = CivicAmberContainer,
    onPrimaryContainer = OnCivicAmberContainer,
    secondary = GpsBlue,
    onSecondary = Color.White,
    secondaryContainer = GpsBlueContainer,
    onSecondaryContainer = OnGpsBlueContainer,
    tertiary = CivicTeal,
    onTertiary = Color.White,
    tertiaryContainer = CivicTealContainer,
    onTertiaryContainer = OnCivicTealContainer,
    error = CivicRed,
    onError = Color.White,
    errorContainer = CivicRedContainer,
    onErrorContainer = OnCivicRedContainer,
    background = WarmBackground,
    onBackground = InkPrimary,
    surface = CardSurface,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF0A2540),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = DarkTeal,
    onTertiary = Color(0xFF003732),
    tertiaryContainer = Color(0xFF0F4C46),
    onTertiaryContainer = Color(0xFFCCFBF1),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF991B1B),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = DarkOutline
)

val PengaduanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PengaduanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PengaduanTypography,
        shapes = PengaduanShapes,
        content = content
    )
}
