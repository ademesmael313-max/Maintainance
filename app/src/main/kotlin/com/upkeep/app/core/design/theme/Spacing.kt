package com.upkeep.app.core.design.theme

import androidx.compose.ui.unit.dp

/** One spacing scale for the whole app, so screens line up without guessing. */
object UpkeepSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** Minimum touch target, per the Material accessibility guidance. */
    val touchTarget = 48.dp
}
