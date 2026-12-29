package com.upkeep.app.core.design.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle

private val Base = Typography()

/**
 * Tabular figures for the big numbers (dates, countdowns, money) so digits do not
 * jitter as they animate or change.
 */
private fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

internal val UpkeepTypography = Base.copy(
    displayLarge = Base.displayLarge.tabular(),
    displayMedium = Base.displayMedium.tabular(),
    displaySmall = Base.displaySmall.tabular(),
    headlineLarge = Base.headlineLarge.tabular(),
    headlineMedium = Base.headlineMedium.tabular(),
    headlineSmall = Base.headlineSmall.tabular(),
    titleLarge = Base.titleLarge.tabular(),
)
