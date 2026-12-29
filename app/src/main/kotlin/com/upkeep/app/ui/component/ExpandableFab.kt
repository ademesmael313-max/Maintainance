package com.upkeep.app.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import com.upkeep.app.ui.icon.UpkeepIcons
import com.upkeep.app.ui.theme.LocalReduceMotion
import com.upkeep.app.ui.theme.UpkeepSpacing

/** One choice inside the expanding action button. */
data class FabAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * The central action button. It morphs open into three choices: scan a receipt, add an
 * item, add a task. Phase 5 replaces the simple scale with the container transform into
 * the add sheet; the timing and spring already match the final motion spec.
 */
@Composable
fun UpkeepExpandableFab(
    actions: List<FabAction>,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val reduceMotion = LocalReduceMotion.current

    val enter: EnterTransition = if (reduceMotion) {
        fadeIn(animationSpec = tween(durationMillis = 180))
    } else {
        fadeIn(animationSpec = tween(durationMillis = 180)) + scaleIn(
            initialScale = 0.9f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    val exit: ExitTransition = if (reduceMotion) {
        fadeOut(animationSpec = tween(durationMillis = 120))
    } else {
        fadeOut(animationSpec = tween(durationMillis = 120)) + scaleOut(
            targetScale = 0.9f,
            animationSpec = tween(durationMillis = 120),
        )
    }

    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = 150)
        } else {
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
        },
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
