package com.silentdt.rovela.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ForestPrimary = Color(0xFF1B4332)
val ForestOnPrimary = Color(0xFFFFFFFF)
val ForestContainer = Color(0xFFD8F3DC)
val ForestOnContainer = Color(0xFF081C15)

val SlateSecondary = Color(0xFF335C67)
val SlateOnSecondary = Color(0xFFFFFFFF)
val SlateContainer = Color(0xFFD9E6EA)
val SlateOnContainer = Color(0xFF102A31)

val WarmBackground = Color(0xFFF7F6F2)
val WarmSurface = Color(0xFFFFFFFF)
val WarmSurfaceVariant = Color(0xFFECEAE3)
val InkOnSurface = Color(0xFF191C1A)
val InkMuted = Color(0xFF525A55)
val OutlineSubtle = Color(0xFFCFD4CF)

val AlertError = Color(0xFFB3261E)
val AlertErrorContainer = Color(0xFFFCE8E6)
val AmberWarning = Color(0xFF9A5B00)
val AmberWarningContainer = Color(0xFFFFF3DC)

private val RovelaLightColors = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestContainer,
    onPrimaryContainer = ForestOnContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = SlateOnContainer,
    background = WarmBackground,
    onBackground = InkOnSurface,
    surface = WarmSurface,
    onSurface = InkOnSurface,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = OutlineSubtle,
    error = AlertError,
    errorContainer = AlertErrorContainer,
)

private val RovelaDarkColors = darkColorScheme(
    primary = Color(0xFF8FD3A7),
    onPrimary = Color(0xFF082115),
    primaryContainer = Color(0xFF1B4332),
    onPrimaryContainer = Color(0xFFD8F3DC),
    secondary = Color(0xFF9AC5D1),
    onSecondary = Color(0xFF0E2B33),
    background = Color(0xFF121513),
    onBackground = Color(0xFFE6E9E6),
    surface = Color(0xFF191D1A),
    onSurface = Color(0xFFE6E9E6),
    surfaceVariant = Color(0xFF262C28),
    onSurfaceVariant = Color(0xFFB4BEB7),
    outline = Color(0xFF3E4741),
)

private val RovelaTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
)

@Composable
fun RovelaTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) RovelaDarkColors else RovelaLightColors,
        typography = RovelaTypography,
        content = content,
    )
}
