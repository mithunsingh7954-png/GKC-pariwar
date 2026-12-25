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
    primary = GkcRoyalBlue,
    onPrimary = GkcWhite,
    primaryContainer = GkcIceBlue,
    onPrimaryContainer = GkcNavy,
    secondary = GkcGoldDark,
    onSecondary = GkcWhite,
    secondaryContainer = GkcGoldContainer,
    onSecondaryContainer = GkcNavy,
    tertiary = GkcTealSuccess,
    onTertiary = GkcWhite,
    tertiaryContainer = GkcTealContainer,
    onTertiaryContainer = GkcNavy,
    background = GkcSurfaceLight,
    onBackground = GkcTextPrimary,
    surface = GkcWhite,
    onSurface = GkcTextPrimary,
    surfaceVariant = GkcIceBlue,
    onSurfaceVariant = GkcTextSecondary,
    outline = GkcOutlineLight,
    error = GkcRedError,
    onError = GkcWhite,
    errorContainer = GkcRedContainer,
    onErrorContainer = GkcRedError
)

private val DarkColorScheme = darkColorScheme(
    primary = GkcDarkPrimary,
    onPrimary = GkcNavy,
    primaryContainer = GkcRoyalBlue,
    onPrimaryContainer = GkcWhite,
    secondary = GkcDarkGold,
    onSecondary = GkcNavy,
    secondaryContainer = Color(0xFF473700),
    onSecondaryContainer = GkcGoldContainer,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = GkcNavy,
    background = GkcDarkBg,
    onBackground = Color(0xFFF1F5F9),
    surface = GkcDarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = GkcDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334E73),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val GkcShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GkcPariwarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = GkcShapes,
        content = content
    )
}
