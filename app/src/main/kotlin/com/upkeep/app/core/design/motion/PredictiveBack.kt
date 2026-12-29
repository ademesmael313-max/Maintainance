package com.upkeep.app.core.design.motion

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.upkeep.app.core.design.theme.LocalReduceMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Back that follows the finger.
 *
 * The system hands the gesture to [PredictiveBackHandler] before deciding anything, so the
 * screen can scale down and round its corners in proportion to [progress]. Two endings, both
 * continuous:
 *
 * * the gesture completes — `onBack()` runs and the destination leaves through the navigation
 *   transition, starting from wherever the finger left it, so there is no snap back to 1.0
 *   first;
 * * the finger lifts short — the value settles back to 0 with a short tween instead of jumping,
 *   which is the difference between a transition that feels interruptible and one that blinks.
 *
 * Returns 0 when predictive back is unavailable (old platform, or reduced motion) and the
 * screen is simply static; ordinary back still works through the same callback.
 */
@Composable
fun rememberPredictiveBackProgress(enabled: Boolean, onBack: () -> Unit): Float {
    val reduceMotion = LocalReduceMotion.current
    val progress = remember { Animatable(0f) }
    val settleScope = rememberCoroutineScope()

    if (enabled && !reduceMotion) {
        PredictiveBackHandler(enabled = true) { events ->
            try {
                events.collect { event -> progress.snapTo(event.progress) }
                // Committed: the destination is about to go, so leave the value where it is.
                onBack()
            } catch (cancelled: CancellationException) {
                // Not committed. Settle back rather than snapping, then rethrow: the handler
                // coroutine must still be cancelled so the gesture is properly abandoned.
                settleScope.launch { progress.animateTo(0f, animationSpec = tween(160)) }
                throw cancelled
            }
        }
    }

    return progress.value
}

/**
 * The visual half of the same gesture: the screen shrinks slightly and its corners round off as
 * the finger pulls it away. Nothing is clipped until the gesture starts, so a static screen
 * pays for no layer at all.
 */
@Composable
fun Modifier.predictiveBackEffect(progress: Float): Modifier {
    val reduceMotion = LocalReduceMotion.current
    return if (reduceMotion || progress <= 0f) {
        this
    } else {
        val scale = 1f - progress * 0.06f
        this
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(radius = 28.dp * progress))
    }
}
