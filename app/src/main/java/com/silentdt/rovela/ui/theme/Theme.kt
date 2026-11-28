package com.silentdt.rovela.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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

val OceanPrimary = Color(0xFF176B87)
val OceanOnPrimary = Color(0xFFFFFFFF)
val OceanPrimaryContainer = Color(0xFFCDEFF7)
val OceanOnPrimaryContainer = Color(0xFF062E3B)
val OceanSecondary = Color(0xFF159A9C)
val OceanOnSecondary = Color(0xFFFFFFFF)
val OceanSecondaryContainer = Color(0xFFBDEFEA)
val OceanOnSecondaryContainer = Color(0xFF002F30)

private val RovelaLightColors = lightColorScheme(
    primary = OceanPrimary, onPrimary = OceanOnPrimary,
    primaryContainer = OceanPrimaryContainer, onPrimaryContainer = OceanOnPrimaryContainer,
    secondary = OceanSecondary, onSecondary = OceanOnSecondary,
    secondaryContainer = OceanSecondaryContainer, onSecondaryContainer = OceanOnSecondaryContainer,
    tertiary = Color(0xFF477DAB),
    background = Color(0xFFF3F8FA), onBackground = Color(0xFF142B33),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF142B33),
    surfaceVariant = Color(0xFFE7F0F3), onSurfaceVariant = Color(0xFF50666E),
    outline = Color(0xFFB9C9CE), outlineVariant = Color(0xFFD7E3E7),
    error = Color(0xFFBA1A1A), errorContainer = Color(0xFFFFDAD6),
)

private val RovelaDarkColors = darkColorScheme(
    primary = Color(0xFF83D4E8), onPrimary = Color(0xFF003542),
    primaryContainer = Color(0xFF07566A), onPrimaryContainer = Color(0xFFCDEFF7),
    secondary = Color(0xFF71D5CD), onSecondary = Color(0xFF003735),
    secondaryContainer = Color(0xFF075B59), onSecondaryContainer = Color(0xFFBDEFEA),
    tertiary = Color(0xFFA4C9F1),
    background = Color(0xFF0D1B20), onBackground = Color(0xFFE0EEF1),
    surface = Color(0xFF14262D), onSurface = Color(0xFFE0EEF1),
    surfaceVariant = Color(0xFF203840), onSurfaceVariant = Color(0xFFB4C9CF),
    outline = Color(0xFF526A72), outlineVariant = Color(0xFF354D55),
    error = Color(0xFFFFB4AB), errorContainer = Color(0xFF93000A),
)

private val RovelaTypography = Typography(
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun RovelaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) RovelaDarkColors else RovelaLightColors,
        typography = RovelaTypography,
        content = content,
    )
}
