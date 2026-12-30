package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF002431),
    primaryContainer = CyanGlowContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = CobaltBlue,
    onSecondary = Color.White,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = CobaltOnContainer,
    tertiary = IndigoAccent,
    onTertiary = Color(0xFF11163A),
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = IndigoOnContainer,
    background = ObsidianBg,
    onBackground = CloudWhite,
    surface = DeepSlateSurface,
    onSurface = CloudWhite,
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = MistGray,
    surfaceContainerLowest = Color(0xFF040914),
    surfaceContainerLow = DeepSlateSurface,
    surfaceContainer = ElevatedNavyCard,
    surfaceContainerHigh = HighNavyCard,
    surfaceContainerHighest = Color(0xFF1E355B),
    outline = NavyOutline,
    outlineVariant = NavyOutlineSubtle,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonBgDark,
    onErrorContainer = Color(0xFFFECACA),
)

private val LightColorScheme = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = Color.White,
    primaryContainer = OceanContainer,
    onPrimaryContainer = OceanOnContainer,
    secondary = SkySecondary,
    onSecondary = Color.White,
    secondaryContainer = SkyContainer,
    onSecondaryContainer = SkyOnContainer,
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF1E1B4B),
    background = IceCanvas,
    onBackground = InkNavy,
    surface = PureSurface,
    onSurface = InkNavy,
    surfaceVariant = SoftTintCard,
    onSurfaceVariant = SlateBody,
    surfaceContainerLowest = PureSurface,
    surfaceContainerLow = Color(0xFFF9FBFF),
    surfaceContainer = PureSurface,
    surfaceContainerHigh = SoftTintCard,
    surfaceContainerHighest = Color(0xFFDFE8F6),
    outline = LightBorder,
    outlineVariant = LightBorderSubtle,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonBgLight,
    onErrorContainer = Color(0xFF7F1D1D),
)

@Immutable
data class SemanticColors(
    val verified: Color,
    val verifiedContainer: Color,
    val caution: Color,
    val cautionContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val isDark: Boolean,
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        verified = VerifiedEmerald,
        verifiedContainer = VerifiedEmeraldBgDark,
        caution = CautionAmber,
        cautionContainer = CautionAmberBgDark,
        danger = AlertCrimson,
        dangerContainer = AlertCrimsonBgDark,
        isDark = true,
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemePreference {
    SYSTEM, DARK, LIGHT;

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DARK
    }
}

@Composable
fun TelegramFinderTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (useDarkTheme) {
        SemanticColors(
            verified = VerifiedEmerald,
            verifiedContainer = VerifiedEmeraldBgDark,
            caution = CautionAmber,
            cautionContainer = CautionAmberBgDark,
            danger = AlertCrimson,
            dangerContainer = AlertCrimsonBgDark,
            isDark = true,
        )
    } else {
        SemanticColors(
            verified = Color(0xFF047857),
            verifiedContainer = VerifiedEmeraldBgLight,
            caution = Color(0xFFB45309),
            cautionContainer = CautionAmberBgLight,
            danger = Color(0xFFB91C1C),
            dangerContainer = AlertCrimsonBgLight,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
