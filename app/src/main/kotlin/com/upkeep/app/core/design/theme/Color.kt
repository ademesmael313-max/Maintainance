package com.upkeep.app.core.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Upkeep's fallback palette: warm clay, sage and lagoon on sandy neutrals.
 * Dynamic colour (Android 12+) replaces this when the user leaves the setting on.
 */

// Clay / amber - primary
private val Amber10 = Color(0xFF271900)
private val Amber20 = Color(0xFF422C00)
private val Amber30 = Color(0xFF5E4200)
private val Amber40 = Color(0xFF7D5700)
private val Amber80 = Color(0xFFF8BD4B)
private val Amber90 = Color(0xFFFFDEA6)

// Sage - secondary
private val Sage10 = Color(0xFF0C1F14)
private val Sage20 = Color(0xFF223528)
private val Sage30 = Color(0xFF384B3D)
private val Sage40 = Color(0xFF4F6354)
private val Sage80 = Color(0xFFB6CCB9)
private val Sage90 = Color(0xFFD2E8D5)

// Lagoon - tertiary
private val Lagoon10 = Color(0xFF001F27)
private val Lagoon20 = Color(0xFF053540)
private val Lagoon30 = Color(0xFF224C57)
private val Lagoon40 = Color(0xFF3B6470)
private val Lagoon80 = Color(0xFFA3CCD9)
private val Lagoon90 = Color(0xFFBFE9F6)

// Error
private val Error20 = Color(0xFF690005)
private val Error30 = Color(0xFF93000A)
private val Error40 = Color(0xFFBA1A1A)
private val Error80 = Color(0xFFFFB4AB)
private val Error10 = Color(0xFF410002)
private val Error90 = Color(0xFFFFDAD6)

// Warm neutrals
private val White = Color(0xFFFFFFFF)
private val Black = Color(0xFF000000)
private val Warm99 = Color(0xFFFFF8F1)
private val Warm97 = Color(0xFFFBF2E7)
private val Warm95 = Color(0xFFF5ECE1)
private val Warm93 = Color(0xFFEFE6DB)
private val Warm91 = Color(0xFFE9E1D6)
private val Warm90 = Color(0xFFEDE0CC)
private val Warm87 = Color(0xFFE0D8CC)
private val Warm80 = Color(0xFFD3C5B4)
private val Warm60 = Color(0xFF9C8F80)
private val Warm50 = Color(0xFF817567)
private val Warm30 = Color(0xFF4F4539)
private val Warm27 = Color(0xFF37342C)
private val Warm23 = Color(0xFF2C2922)
private val Warm20 = Color(0xFF33302A)
private val Warm18 = Color(0xFF211F19)
private val Warm14 = Color(0xFF1D1B15)
private val Warm10 = Color(0xFF1E1B16)
private val Warm6 = Color(0xFF15130E)
private val Warm4 = Color(0xFF100E09)
private val Warm31 = Color(0xFF3B3830)

internal val UpkeepLightColorScheme = lightColorScheme(
    primary = Amber40,
    onPrimary = White,
    primaryContainer = Amber90,
    onPrimaryContainer = Amber10,
    inversePrimary = Amber80,
    secondary = Sage40,
    onSecondary = White,
    secondaryContainer = Sage90,
    onSecondaryContainer = Sage10,
    tertiary = Lagoon40,
    onTertiary = White,
    tertiaryContainer = Lagoon90,
    onTertiaryContainer = Lagoon10,
    error = Error40,
    onError = White,
    errorContainer = Error90,
    onErrorContainer = Error10,
    background = Warm99,
    onBackground = Warm10,
    surface = Warm99,
    onSurface = Warm10,
    surfaceVariant = Warm90,
    onSurfaceVariant = Warm30,
    surfaceTint = Amber40,
    inverseSurface = Warm20,
    inverseOnSurface = Warm95,
    outline = Warm50,
    outlineVariant = Warm80,
    scrim = Black,
    surfaceBright = Warm99,
    surfaceDim = Warm87,
    surfaceContainerLowest = White,
    surfaceContainerLow = Warm97,
    surfaceContainer = Warm95,
    surfaceContainerHigh = Warm93,
    surfaceContainerHighest = Warm91,
)

internal val UpkeepDarkColorScheme = darkColorScheme(
    primary = Amber80,
    onPrimary = Amber20,
    primaryContainer = Amber30,
    onPrimaryContainer = Amber90,
    inversePrimary = Amber40,
    secondary = Sage80,
    onSecondary = Sage20,
    secondaryContainer = Sage30,
    onSecondaryContainer = Sage90,
    tertiary = Lagoon80,
    onTertiary = Lagoon20,
    tertiaryContainer = Lagoon30,
    onTertiaryContainer = Lagoon90,
    error = Error80,
    onError = Error20,
    errorContainer = Error30,
    onErrorContainer = Error90,
    background = Warm6,
    onBackground = Warm91,
    surface = Warm6,
    onSurface = Warm91,
    surfaceVariant = Warm30,
    onSurfaceVariant = Warm80,
    surfaceTint = Amber80,
    inverseSurface = Warm91,
    inverseOnSurface = Warm20,
    outline = Warm60,
    outlineVariant = Warm30,
    scrim = Black,
    surfaceBright = Warm31,
    surfaceDim = Warm6,
    surfaceContainerLowest = Warm4,
    surfaceContainerLow = Warm14,
    surfaceContainer = Warm18,
    surfaceContainerHigh = Warm23,
    surfaceContainerHighest = Warm27,
)
