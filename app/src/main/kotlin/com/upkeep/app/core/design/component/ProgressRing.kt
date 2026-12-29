package com.upkeep.app.core.design.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepMotion

/**
 * A ring that fills to [progress].
 *
 * Two jobs, one implementation. As a health gauge it follows the value smoothly whenever the
 * value changes. With [animateOneTime] it starts empty and fills once the first time it is
 * seen — the warranty ring's entrance — and after that it behaves like an ordinary gauge, so
 * scrolling past it again does not re-run the whole animation.
 *
 * Reduced motion keeps the ring truthful (it still shows the value) and drops the travel: it
 * gets a short fade-length tween instead of the long fill.
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    strokeWidth: Dp = 6.dp,
    animateOneTime: Boolean = false,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: (@Composable () -> Unit)? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val target = progress.coerceIn(0f, 1f)

    // Saved so a rotation or a return to the screen does not replay the entrance.
    var started by rememberSaveable { mutableStateOf(!animateOneTime) }
    LaunchedEffect(Unit) {
        // Flipping one frame later is what makes the "empty → value" journey visible at all.
        started = true
    }

    val shown by animateFloatAsState(
        targetValue = if (started) target else 0f,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = UpkeepMotion.DurationQuick)
        } else {
            tween(durationMillis = 900, easing = FastOutSlowInEasing)
        },
        label = "progressRing",
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val diameter = this.size.minDimension - strokePx
            val topLeft = Offset(
                x = (this.size.width - diameter) / 2f,
                y = (this.size.height - diameter) / 2f,
            )
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx),
            )
            if (shown > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * shown,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        content?.invoke()
    }
}
