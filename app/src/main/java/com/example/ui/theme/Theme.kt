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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class ShieldSemanticColors(
    val profit: Color,
    val profitContainer: Color,
    val risk: Color,
    val riskContainer: Color,
    val caution: Color,
    val cautionContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val heroDark: Color,
    val heroAccent: Color
)

val LocalShieldColors = staticCompositionLocalOf {
    ShieldSemanticColors(
        profit = ProfitMatteLight,
        profitContainer = ProfitContainerLight,
        risk = RiskMatteLight,
        riskContainer = RiskContainerLight,
        caution = CautionMatteLight,
        cautionContainer = CautionContainerLight,
        gold = ShieldAccentLight,
        goldContainer = ShieldContainerLight,
        heroDark = MatteDeepSlate,
        heroAccent = MatteMidSlate
    )
}

private val LightColors = lightColorScheme(
    primary = MatteSteelBlue,
    onPrimary = Color(0xFFF7F9FA),
    primaryContainer = SoftBlueContainerLight,
    onPrimaryContainer = OnSoftBlueLight,
    secondary = MutedSlateAccent,
    onSecondary = Color(0xFFF4F6F8),
    secondaryContainer = MistContainerLight,
    onSecondaryContainer = OnMistContainerLight,
    tertiary = MatteMidSlate,
    onTertiary = Color(0xFFF4F6F8),
    background = MatteGrayCanvas,
    onBackground = SlateInk,
    surface = MatteCardLight,
    onSurface = SlateInk,
    surfaceVariant = SoftGraySurface,
    onSurfaceVariant = MutedSlateInk,
    surfaceContainerLowest = MatteCardLight,
    surfaceContainerLow = Color(0xFFE7ECEF),
    surfaceContainer = SoftGraySurface,
    surfaceContainerHigh = Color(0xFFDCE2E7),
    outline = MatteOutlineLight,
    outlineVariant = Color(0xFFD9E0E6),
    error = RiskMatteLight,
    onError = Color(0xFFFDF8F8),
    errorContainer = RiskContainerLight,
    onErrorContainer = Color(0xFF542222)
)

private val DarkColors = darkColorScheme(
    primary = SoftSteelBlue,
    onPrimary = Color(0xFF10212E),
    primaryContainer = SoftBlueContainerDark,
    onPrimaryContainer = OnSoftBlueDark,
    secondary = SoftMistAccent,
    onSecondary = Color(0xFF192229),
    secondaryContainer = MistContainerDark,
    onSecondaryContainer = OnMistContainerDark,
    tertiary = Color(0xFFAABCCB),
    onTertiary = Color(0xFF16232D),
    background = MatteCharcoalBg,
    onBackground = DarkInk,
    surface = MatteCardDark,
    onSurface = DarkInk,
    surfaceVariant = MatteElevatedDark,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = MatteCharcoalBg,
    surfaceContainerLow = Color(0xFF181F25),
    surfaceContainer = MatteCardDark,
    surfaceContainerHigh = MatteElevatedDark,
    outline = MatteOutlineDark,
    outlineVariant = Color(0xFF28323B),
    error = RiskMatteDark,
    onError = Color(0xFF3A1616),
    errorContainer = RiskContainerDark,
    onErrorContainer = Color(0xFFF2CECE)
)

private val ShieldShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Composable
fun CapitalShieldTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) DarkColors else LightColors
    val semanticColors = if (useDark) {
        ShieldSemanticColors(
            profit = ProfitMatteDark,
            profitContainer = ProfitContainerDark,
            risk = RiskMatteDark,
            riskContainer = RiskContainerDark,
            caution = CautionMatteDark,
            cautionContainer = CautionContainerDark,
            gold = ShieldAccentDark,
            goldContainer = ShieldContainerDark,
            heroDark = MatteDeepSlate,
            heroAccent = MatteMidSlate
        )
    } else {
        ShieldSemanticColors(
            profit = ProfitMatteLight,
            profitContainer = ProfitContainerLight,
            risk = RiskMatteLight,
            riskContainer = RiskContainerLight,
            caution = CautionMatteLight,
            cautionContainer = CautionContainerLight,
            gold = ShieldAccentLight,
            goldContainer = ShieldContainerLight,
            heroDark = MatteDeepSlate,
            heroAccent = MatteMidSlate
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalShieldColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = ShieldShapes,
            content = content
        )
    }
}
