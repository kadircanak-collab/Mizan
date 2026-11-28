package com.mizan.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.mizan.app.domain.model.CalorieLightStatus

// --- Material 3 Warm Minimalist Light Palette ---
val LightBackground = Color(0xFFFAF8F5)
val LightOnBackground = Color(0xFF1F2421)
val LightSurface = Color(0xFFFAF8F5)
val LightOnSurface = Color(0xFF1F2421)
val LightOnSurfaceVariant = Color(0xFF5A635D)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF6F3EE)
val LightSurfaceContainer = Color(0xFFF0ECE4)
val LightSurfaceContainerHigh = Color(0xFFE8E3D9)
val LightSurfaceContainerHighest = Color(0xFFDFD9CD)
val LightPrimary = Color(0xFF4F6F52)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDDE7DD)
val LightOnPrimaryContainer = Color(0xFF1D3320)
val LightSecondary = Color(0xFF7A6351)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFEFE6DD)
val LightOnSecondaryContainer = Color(0xFF2E2218)
val LightTertiary = Color(0xFF9E7B42)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFF4EAD6)
val LightOnTertiaryContainer = Color(0xFF33250B)
val LightOutline = Color(0xFFC9C2B6)
val LightOutlineVariant = Color(0xFFE5DFD5)
val LightError = Color(0xFFBA4D43)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9E4E1)
val LightOnErrorContainer = Color(0xFF4A1713)

// --- Material 3 Warm Minimalist Dark Palette ---
val DarkBackground = Color(0xFF141715)
val DarkOnBackground = Color(0xFFF2EFEA)
val DarkSurface = Color(0xFF141715)
val DarkOnSurface = Color(0xFFF2EFEA)
val DarkOnSurfaceVariant = Color(0xFFA8B0AA)
val DarkSurfaceContainerLowest = Color(0xFF0F1210)
val DarkSurfaceContainerLow = Color(0xFF1C211E)
val DarkSurfaceContainer = Color(0xFF232925)
val DarkSurfaceContainerHigh = Color(0xFF2C332E)
val DarkSurfaceContainerHighest = Color(0xFF363E38)
val DarkPrimary = Color(0xFF8FB596)
val DarkOnPrimary = Color(0xFF132617)
val DarkPrimaryContainer = Color(0xFF293D2D)
val DarkOnPrimaryContainer = Color(0xFFD4E8D6)
val DarkSecondary = Color(0xFFC7AD95)
val DarkOnSecondary = Color(0xFF2D2116)
val DarkSecondaryContainer = Color(0xFF3D3127)
val DarkOnSecondaryContainer = Color(0xFFEFE3D7)
val DarkTertiary = Color(0xFFD9B77B)
val DarkOnTertiary = Color(0xFF30220A)
val DarkTertiaryContainer = Color(0xFF42341C)
val DarkOnTertiaryContainer = Color(0xFFF5E6CA)
val DarkOutline = Color(0xFF525B55)
val DarkOutlineVariant = Color(0xFF2E3530)
val DarkError = Color(0xFFE58A80)
val DarkOnError = Color(0xFF471410)
val DarkErrorContainer = Color(0xFF4D2420)
val DarkOnErrorContainer = Color(0xFFFCE4E1)

val MizanLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

val MizanDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

@Immutable
data class CalorieLightPalette(
    val orbCore: Color,
    val orbGlow: Color,
    val orbGlowMaxAlpha: Float,
    val barFill: Color,
    val badgeBg: Color,
    val badgeText: Color,
)

@Immutable
data class MacroPalette(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

@Immutable
data class MizanExtendedColors(
    val isDark: Boolean,
    val cardSurface: Color,
    val nestedSurface: Color,
    val idealDeficit: CalorieLightPalette,
    val nearTarget: CalorieLightPalette,
    val overTarget: CalorieLightPalette,
    val underMinimum: CalorieLightPalette,
    val macroProtein: MacroPalette,
    val macroCarb: MacroPalette,
    val macroFat: MacroPalette,
) {
    fun forStatus(status: CalorieLightStatus): CalorieLightPalette = when (status) {
        CalorieLightStatus.IDEAL_DEFICIT -> idealDeficit
        CalorieLightStatus.NEAR_TARGET -> nearTarget
        CalorieLightStatus.OVER_TARGET -> overTarget
        CalorieLightStatus.UNDER_MINIMUM -> underMinimum
    }
}

val LightMizanExtendedColors = MizanExtendedColors(
    isDark = false,
    cardSurface = LightSurfaceContainerLowest,
    nestedSurface = LightSurfaceContainerLow,
    idealDeficit = CalorieLightPalette(
        orbCore = Color(0xFF3E8E63),
        orbGlow = Color(0xFF3E8E63),
        orbGlowMaxAlpha = 0.26f,
        barFill = Color(0xFF4A8B66),
        badgeBg = Color(0xFFE3F1E8),
        badgeText = Color(0xFF1E5638),
    ),
    nearTarget = CalorieLightPalette(
        orbCore = Color(0xFFD48A29),
        orbGlow = Color(0xFFD48A29),
        orbGlowMaxAlpha = 0.26f,
        barFill = Color(0xFFD48A29),
        badgeBg = Color(0xFFFBF0DC),
        badgeText = Color(0xFF7A4B0C),
    ),
    overTarget = CalorieLightPalette(
        orbCore = Color(0xFFC85A4A),
        orbGlow = Color(0xFFC85A4A),
        orbGlowMaxAlpha = 0.28f,
        barFill = Color(0xFFC85A4A),
        badgeBg = Color(0xFFFAE6E3),
        badgeText = Color(0xFF7D271C),
    ),
    underMinimum = CalorieLightPalette(
        orbCore = Color(0xFF527FA3),
        orbGlow = Color(0xFF527FA3),
        orbGlowMaxAlpha = 0.24f,
        barFill = Color(0xFF5C8AB0),
        badgeBg = Color(0xFFE5EFF7),
        badgeText = Color(0xFF254B6B),
    ),
    macroProtein = MacroPalette(
        accent = Color(0xFF3F7A5E),
        container = Color(0xFFE3EFE8),
        onContainer = Color(0xFF1E4734),
    ),
    macroCarb = MacroPalette(
        accent = Color(0xFFB87D32),
        container = Color(0xFFF7ECDC),
        onContainer = Color(0xFF633F10),
    ),
    macroFat = MacroPalette(
        accent = Color(0xFFB56254),
        container = Color(0xFFF6E6E3),
        onContainer = Color(0xFF662B22),
    ),
)

val DarkMizanExtendedColors = MizanExtendedColors(
    isDark = true,
    cardSurface = DarkSurfaceContainerLow,
    nestedSurface = DarkSurfaceContainer,
    idealDeficit = CalorieLightPalette(
        orbCore = Color(0xFF6CC292),
        orbGlow = Color(0xFF6CC292),
        orbGlowMaxAlpha = 0.34f,
        barFill = Color(0xFF6CC292),
        badgeBg = Color(0xFF1E3829),
        badgeText = Color(0xFFA8E2C0),
    ),
    nearTarget = CalorieLightPalette(
        orbCore = Color(0xFFE8B15C),
        orbGlow = Color(0xFFE8B15C),
        orbGlowMaxAlpha = 0.34f,
        barFill = Color(0xFFE8B15C),
        badgeBg = Color(0xFF3B2E1A),
        badgeText = Color(0xFFF6D59E),
    ),
    overTarget = CalorieLightPalette(
        orbCore = Color(0xFFE68475),
        orbGlow = Color(0xFFE68475),
        orbGlowMaxAlpha = 0.36f,
        barFill = Color(0xFFE68475),
        badgeBg = Color(0xFF42221E),
        badgeText = Color(0xFFF8BCB2),
    ),
    underMinimum = CalorieLightPalette(
        orbCore = Color(0xFF7CAED6),
        orbGlow = Color(0xFF7CAED6),
        orbGlowMaxAlpha = 0.32f,
        barFill = Color(0xFF7CAED6),
        badgeBg = Color(0xFF1E3140),
        badgeText = Color(0xFFB4D5F0),
    ),
    macroProtein = MacroPalette(
        accent = Color(0xFF7AC29E),
        container = Color(0xFF21382C),
        onContainer = Color(0xFFB5E4CC),
    ),
    macroCarb = MacroPalette(
        accent = Color(0xFFE0AE6A),
        container = Color(0xFF3A2E1E),
        onContainer = Color(0xFFF4D5A9),
    ),
    macroFat = MacroPalette(
        accent = Color(0xFFDF9184),
        container = Color(0xFF3B2522),
        onContainer = Color(0xFFF5C3BA),
    ),
)

val LocalMizanColors = staticCompositionLocalOf { LightMizanExtendedColors }
