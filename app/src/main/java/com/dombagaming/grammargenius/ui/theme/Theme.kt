package com.dombagaming.grammargenius.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.dombagaming.grammargenius.data.model.ThemeMode

@Immutable
data class GrammarExtendedColors(
    val primary: Color,
    val accentIndigo: Color,
    val grammarPurple: Color,
    val success: Color,
    val error: Color,
    val warning: Color,
    val quizAccent: Color,
    val background: Color,
    val card: Color,
    val cardElevated: Color,
    val surfaceVariant: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val isDark: Boolean
)

private val LightExtendedColors = GrammarExtendedColors(
    primary = ElectricBlue,
    accentIndigo = IndigoAccent,
    grammarPurple = MagicPurple,
    success = MintGreen,
    error = SoftRed,
    warning = WarmAmber,
    quizAccent = QuizGold,
    background = LightBackground,
    card = LightCard,
    cardElevated = LightCardElevated,
    surfaceVariant = LightSurfaceVariant,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    border = LightBorder,
    isDark = false
)

private val DarkExtendedColors = GrammarExtendedColors(
    primary = DarkPrimary,
    accentIndigo = DarkIndigo,
    grammarPurple = DarkGrammarPurple,
    success = DarkMintGreen,
    error = DarkSoftRed,
    warning = DarkWarmAmber,
    quizAccent = DarkWarmAmber,
    background = DarkBackground,
    card = DarkCard,
    cardElevated = DarkCardElevated,
    surfaceVariant = DarkSurfaceVariant,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    border = DarkBorder,
    isDark = true
)

val LocalGrammarColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    secondary = MagicPurple,
    onSecondary = Color.White,
    tertiary = MintGreen,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    error = SoftRed,
    onError = Color.White,
    outline = LightBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF041322),
    secondary = DarkGrammarPurple,
    onSecondary = Color(0xFF1E0B36),
    tertiary = DarkMintGreen,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    error = DarkSoftRed,
    onError = Color(0xFF3B0812),
    outline = DarkBorder
)

@Composable
fun GrammarGeniusTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalGrammarColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            content = content
        )
    }
}
