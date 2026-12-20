package com.labix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Density and input mode. They are separate: a large touch screen can still be compact. */
enum class DsDensity { COMPACT, COMFORTABLE }
enum class DsInputMode { FINE, COARSE }

@Immutable
data class DsColors(
    val isDark: Boolean,
    val actionPrimaryDefault: Color,
    val actionPrimaryHover: Color,
    val actionPrimaryActive: Color,
    val actionPrimaryDisabled: Color,
    val borderFocus: Color,
    val textInverse: Color,

    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSubtle: Color,
    val bgOverlay: Color,

    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,

    val borderSubtle: Color,
    val borderDefault: Color,
    val borderStrong: Color,

    val statusSuccessSubtle: Color,
    val statusSuccessStrong: Color,
    val statusWarningSubtle: Color,
    val statusWarningStrong: Color,
    val statusDangerSubtle: Color,
    val statusDangerStrong: Color,
    val statusInfoSubtle: Color,
    val statusInfoStrong: Color
)

@Immutable
data class DsSpacing(
    val insetSm: Dp = 8.dp,
    val insetMd: Dp = 12.dp,
    val insetLg: Dp = 16.dp,
    val gapSm: Dp = 4.dp,
    val gapMd: Dp = 8.dp,
    val gapLg: Dp = 12.dp,
    val stackSm: Dp = 8.dp,
    val stackMd: Dp = 12.dp,
    val stackLg: Dp = 16.dp,
    val sectionSm: Dp = 20.dp,
    val sectionMd: Dp = 24.dp,
    val sectionLg: Dp = 32.dp
)

@Immutable
data class DsRadius(
    val none: Dp = 0.dp,
    val sm: Dp = 4.dp,
    val md: Dp = 8.dp,
    val lg: Dp = 12.dp,
    val xl: Dp = 16.dp,
    val full: Dp = 999.dp
)

val DsLightColors = DsColors(
    isDark = false,
    actionPrimaryDefault = DsBrandOverride.light.actionPrimaryDefault,
    actionPrimaryHover = DsBrandOverride.light.actionPrimaryHover,
    actionPrimaryActive = DsBrandOverride.light.actionPrimaryActive,
    actionPrimaryDisabled = DsBrandOverride.light.actionPrimaryDisabled,
    borderFocus = DsBrandOverride.light.borderFocus,
    textInverse = DsBrandOverride.light.textInverse,

    bgCanvas = DsBrandOverride.light.bgCanvas,
    bgSurface = DsBrandOverride.light.bgSurface,
    bgSubtle = DsBrandOverride.light.bgSubtle,
    bgOverlay = DsBrandOverride.light.bgOverlay,

    textPrimary = DsBrandOverride.light.textPrimary,
    textSecondary = DsBrandOverride.light.textSecondary,
    textMuted = DsBrandOverride.light.textMuted,

    borderSubtle = DsBrandOverride.light.borderSubtle,
    borderDefault = DsBrandOverride.light.borderDefault,
    borderStrong = DsBrandOverride.light.borderStrong,

    statusSuccessSubtle = Color(0xFFECFDF5),
    statusSuccessStrong = Color(0xFF047857),
    statusWarningSubtle = Color(0xFFFFFBEB),
    statusWarningStrong = Color(0xFFB45309),
    statusDangerSubtle = Color(0xFFFEF2F2),
    statusDangerStrong = Color(0xFFB91C1C),
    statusInfoSubtle = Color(0xFFEFF6FF),
    statusInfoStrong = Color(0xFF1D4ED8)
)

val DsDarkColors = DsColors(
    isDark = true,
    actionPrimaryDefault = DsBrandOverride.dark.actionPrimaryDefault,
    actionPrimaryHover = DsBrandOverride.dark.actionPrimaryHover,
    actionPrimaryActive = DsBrandOverride.dark.actionPrimaryActive,
    actionPrimaryDisabled = DsBrandOverride.dark.actionPrimaryDisabled,
    borderFocus = DsBrandOverride.dark.borderFocus,
    textInverse = DsBrandOverride.dark.textInverse,

    bgCanvas = DsBrandOverride.dark.bgCanvas,
    bgSurface = DsBrandOverride.dark.bgSurface,
    bgSubtle = DsBrandOverride.dark.bgSubtle,
    bgOverlay = DsBrandOverride.dark.bgOverlay,

    textPrimary = DsBrandOverride.dark.textPrimary,
    textSecondary = DsBrandOverride.dark.textSecondary,
    textMuted = DsBrandOverride.dark.textMuted,

    borderSubtle = DsBrandOverride.dark.borderSubtle,
    borderDefault = DsBrandOverride.dark.borderDefault,
    borderStrong = DsBrandOverride.dark.borderStrong,

    statusSuccessSubtle = Color(0xFF063B2C),
    statusSuccessStrong = Color(0xFF34D399),
    statusWarningSubtle = Color(0xFF3B2407),
    statusWarningStrong = Color(0xFFFBBF24),
    statusDangerSubtle = Color(0xFF3F1216),
    statusDangerStrong = Color(0xFFF87171),
    statusInfoSubtle = Color(0xFF12264A),
    statusInfoStrong = Color(0xFF60A5FA)
)

val LocalDsColors = staticCompositionLocalOf { DsLightColors }
val LocalDsSpacing = staticCompositionLocalOf { DsSpacing() }
val LocalDsRadius = staticCompositionLocalOf { DsRadius() }
val LocalDsDensity = staticCompositionLocalOf { DsDensity.COMPACT }
val LocalDsInput = staticCompositionLocalOf { DsInputMode.COARSE }

/** Touch controls are always 48 dp. Fine (mouse) controls are smaller. */
@Composable
fun controlHeight(small: Boolean = false): Dp {
    val input = LocalDsInput.current
    return when {
        input == DsInputMode.COARSE -> 48.dp
        small -> 32.dp
        else -> 40.dp
    }
}

private fun lightScheme(c: DsColors) = lightColorScheme(
    primary = c.actionPrimaryDefault,
    onPrimary = c.textInverse,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF475569),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFF0F766E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF134E4A),
    background = c.bgCanvas,
    onBackground = c.textPrimary,
    surface = c.bgSurface,
    onSurface = c.textPrimary,
    surfaceVariant = c.bgSubtle,
    onSurfaceVariant = c.textSecondary,
    outline = c.borderDefault,
    outlineVariant = c.borderSubtle,
    error = c.statusDangerStrong,
    onError = Color(0xFFFFFFFF),
    surfaceTint = Color.Transparent
)

private fun darkScheme(c: DsColors) = darkColorScheme(
    primary = c.actionPrimaryDefault,
    onPrimary = c.textInverse,
    primaryContainer = Color(0xFF082F49),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = Color(0xFFCBD5E1),
    onSecondary = Color(0xFF0B1120),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFF8FAFC),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF134E4A),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = c.bgCanvas,
    onBackground = c.textPrimary,
    surface = c.bgSurface,
    onSurface = c.textPrimary,
    surfaceVariant = c.bgSubtle,
    onSurfaceVariant = c.textSecondary,
    outline = c.borderDefault,
    outlineVariant = c.borderSubtle,
    error = c.statusDangerStrong,
    onError = Color(0xFF450A0A),
    surfaceTint = Color.Transparent
)

/** High contrast: text and borders move to the strongest level of the palette. */
private fun highContrastColors(c: DsColors): DsColors = c.copy(
    textSecondary = c.textPrimary,
    textMuted = c.textSecondary,
    borderSubtle = c.borderDefault,
    borderDefault = c.borderStrong,
    borderStrong = c.textPrimary
)

@Composable
fun DsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    density: DsDensity = DsDensity.COMPACT,
    inputMode: DsInputMode = DsInputMode.COARSE,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseColors = if (darkTheme) DsDarkColors else DsLightColors
    val colors = if (highContrast) highContrastColors(baseColors) else baseColors
    val scheme = if (darkTheme) darkScheme(colors) else lightScheme(colors)

    CompositionLocalProvider(
        LocalDsColors provides colors,
        LocalDsSpacing provides DsSpacing(),
        LocalDsRadius provides DsRadius(),
        LocalDsDensity provides density,
        LocalDsInput provides inputMode
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
    }
}
