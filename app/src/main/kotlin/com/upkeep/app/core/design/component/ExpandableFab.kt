package com.upkeep.app.core.design.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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
 * The central action button, and the sheet it becomes.
 *
 * The button does not fade into a menu: one container grows out of the button's own corner. A
 * single animated value drives the sheet's scale, its alpha and the button's 45° turn, so all
 * three are the same gesture rather than three animations that happen to start together. The
 * scale origin is the bottom-end corner — the button's position — which is what makes it read as
 * the same object changing shape.
 *
 * Interrupting it is safe by construction: the value is a spring towards a target, so tapping
 * again mid-open reverses it from wherever it had got to, with no blank frame and no restart.
 *
 * With movement reduced the container simply appears at its final size through a short fade, and
 * the icon turns without travelling: same order, same targets, no motion.
 */
@Composable
fun UpkeepExpandableFab(
    actions: List<FabAction>,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val reduceMotion = LocalReduceMotion.current

    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = UpkeepMotion.DurationQuick)
        } else {
            // Slightly bouncy so the sheet arrives with weight but does not overshoot the FAB.
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "actionContainerMorph",
    )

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
        if (progress > 0.01f) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    // The morph itself: grown from the button's corner, not faded in beside it.
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(1f, 1f)
                        val scale = if (reduceMotion) 1f else 0.72f + 0.28f * progress
                        scaleX = scale
                        scaleY = scale
                        alpha = progress
                    },
            ) {
                Column(
                    modifier = Modifier.padding(vertical = UpkeepSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
                ) {
                    actions.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClick = {
                                    expanded = false
                                    action.onClick()
                                })
                                .padding(
                                    horizontal = UpkeepSpacing.lg,
                                    vertical = UpkeepSpacing.md,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(text = action.label, style = MaterialTheme.typography.titleSmall)
                        }
                    }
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
