package com.upkeep.app.core.design.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepMotion
import com.upkeep.app.core.design.theme.UpkeepSpacing

/** One choice inside the expanding action button. */
data class FabAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * The central action button. It morphs open into three choices: scan a receipt, add an item,
 * add a task. Phase 5 replaces the scale with the container transform into the add sheet; the
 * timings already come from [UpkeepMotion] and collapse to fades when movement is reduced.
 */
@Composable
fun UpkeepExpandableFab(
    actions: List<FabAction>,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val reduceMotion = LocalReduceMotion.current

    val enter = if (reduceMotion) UpkeepMotion.FadeEnter else UpkeepMotion.ScaleEnter
    val exit = if (reduceMotion) UpkeepMotion.FadeExit else UpkeepMotion.ScaleExit

    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = if (reduceMotion) UpkeepMotion.QuickFade else UpkeepMotion.ResponsiveSpring,
        label = "actionButtonRotation",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        AnimatedVisibility(visible = expanded, enter = enter, exit = exit) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            ) {
                actions.forEach { action ->
                    ExtendedFloatingActionButton(
                        text = { Text(text = action.label) },
                        icon = { Icon(imageVector = action.icon, contentDescription = null) },
                        onClick = {
                            expanded = false
                            action.onClick()
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        FloatingActionButton(onClick = { expanded = !expanded }) {
            Icon(
                imageVector = UpkeepIcons.Add,
                contentDescription = stringResource(
                    if (expanded) R.string.cd_close_quick_actions else R.string.cd_open_quick_actions,
                ),
                modifier = Modifier.rotate(rotation),
            )
        }
    }
}
