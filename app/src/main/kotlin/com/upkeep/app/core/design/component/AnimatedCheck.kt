package com.upkeep.app.core.design.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepMotion

/**
 * A tick that draws itself.
 *
 * The path is measured once and revealed by distance, so the line grows along its own length
 * rather than being wiped by a clipping rectangle — at any frame it looks like a pen, which is
 * what makes a 260 ms gesture read as "done" instead of "something appeared".
 *
 * With reduced motion the tick is simply there: same shape, same [onDrawn] moment, no travel.
 */
@Composable
fun AnimatedCheck(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    onDrawn: (() -> Unit)? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val reveal = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val tick = remember { Path() }
    val measure = remember { PathMeasure() }
    val segment = remember { Path() }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = UpkeepMotion.DurationQuick + 60,
                    easing = LinearOutSlowInEasing,
                ),
            )
        }
        onDrawn?.invoke()
    }

    Canvas(modifier = modifier.size(size)) {
        val width = this.size.width
        val height = this.size.height
        val strokePx = width * 0.09f

        // Ticked in the middle two-thirds so the drawing reads at any size.
        tick.reset()
        tick.moveTo(width * 0.26f, height * 0.53f)
        tick.lineTo(width * 0.43f, height * 0.70f)
        tick.lineTo(width * 0.76f, height * 0.32f)

        measure.setPath(tick, false)
        segment.reset()
        measure.getSegment(
            startDistance = 0f,
            stopDistance = measure.length * reveal.value,
            destination = segment,
            startWithMoveTo = true,
        )

        drawPath(
            path = segment,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
