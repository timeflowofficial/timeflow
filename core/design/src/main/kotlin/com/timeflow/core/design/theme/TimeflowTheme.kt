package com.timeflow.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timeflow.domain.model.AppLanguage
import com.timeflow.domain.model.ThemeMode

object TimeflowPalette {
    val LightBackground = Color(0xFFF5F5F7)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceElevated = Color(0xFFF2F2F7)
    val LightBorder = Color(0xFFE5E5EA)
    val LightTextPrimary = Color(0xFF111111)
    val LightTextSecondary = Color(0xFF6E6E73)

    val DarkBackground = Color(0xFF000000)
    val DarkSurface = Color(0xFF1C1C1E)
    val DarkSurfaceElevated = Color(0xFF2C2C2E)
    val DarkBorder = Color(0xFF38383A)
    val DarkTextPrimary = Color(0xFFF5F5F7)
    val DarkTextSecondary = Color(0xFF98989D)

    val BlueLight = Color(0xFF007AFF)
    val BlueDark = Color(0xFF0A84FF)
    val GreenLight = Color(0xFF34C759)
    val GreenDark = Color(0xFF30D158)
    val OrangeLight = Color(0xFFFF9500)
    val OrangeDark = Color(0xFFFF9F0A)
    val RedLight = Color(0xFFFF3B30)
    val RedDark = Color(0xFFFF453A)
    val Purple = Color(0xFF5856D6)
    val Teal = Color(0xFF30B0C7)
    val Pink = Color(0xFFFF2D55)
    val Indigo = Color(0xFF5E5CE6)

    val ActivityColors = listOf(
        "#007AFF",
        "#34C759",
        "#FF9500",
        "#FF3B30",
        "#5856D6",
        "#30B0C7",
        "#FF2D55",
        "#1C1C1E",
    )
}

private val LightColors = lightColorScheme(
    primary = TimeflowPalette.BlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1FF),
    onPrimaryContainer = Color(0xFF004088),
    secondary = TimeflowPalette.GreenLight,
    onSecondary = Color.White,
    tertiary = TimeflowPalette.OrangeLight,
    background = TimeflowPalette.LightBackground,
    onBackground = TimeflowPalette.LightTextPrimary,
    surface = TimeflowPalette.LightSurface,
    onSurface = TimeflowPalette.LightTextPrimary,
    surfaceVariant = TimeflowPalette.LightSurfaceElevated,
    onSurfaceVariant = TimeflowPalette.LightTextSecondary,
    outline = TimeflowPalette.LightBorder,
    error = TimeflowPalette.RedLight,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = TimeflowPalette.BlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0B2E59),
    onPrimaryContainer = Color(0xFF9ACBFF),
    secondary = TimeflowPalette.GreenDark,
    onSecondary = Color.Black,
    tertiary = TimeflowPalette.OrangeDark,
    background = TimeflowPalette.DarkBackground,
    onBackground = TimeflowPalette.DarkTextPrimary,
    surface = TimeflowPalette.DarkSurface,
    onSurface = TimeflowPalette.DarkTextPrimary,
    surfaceVariant = TimeflowPalette.DarkSurfaceElevated,
    onSurfaceVariant = TimeflowPalette.DarkTextSecondary,
    outline = TimeflowPalette.DarkBorder,
    error = TimeflowPalette.RedDark,
    onError = Color.White,
)

private val TimeflowTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

private val TimeflowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }
val LocalUse24Hour = staticCompositionLocalOf { false }

@Composable
fun TimeflowTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    language: AppLanguage = AppLanguage.EN,
    use24Hour: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalUse24Hour provides use24Hour,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = TimeflowTypography,
            shapes = TimeflowShapes,
            content = content,
        )
    }
}

fun parseHexColor(hex: String, fallback: Color = TimeflowPalette.BlueLight): Color = try {
    Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
} catch (_: Exception) {
    fallback
}
