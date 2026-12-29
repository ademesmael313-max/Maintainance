package com.upkeep.app.core.design.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Every duration and spring in the app comes from here, so motion stays inside the
 * 200-400 ms band and nothing hard-codes a magic number.
 */
object UpkeepMotion {

    /** Taps, chips, small state changes. */
    const val DurationQuick = 200

    /** The default for a transition that explains where something came from. */
    const val DurationStandard = 300

    /** Shared elements and container transforms. Never longer than this. */
    const val DurationExpressive = 400

    val QuickFade: TweenSpec<Float> = tween(durationMillis = DurationQuick)
    val StandardFade: TweenSpec<Float> = tween(durationMillis = DurationStandard)
    val ExpressiveFade: TweenSpec<Float> = tween(durationMillis = DurationExpressive)

    /** For anything the finger drives: it settles with a little life. */
    val ResponsiveSpring: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** For content that simply arrives: calm, no overshoot. */
    val CalmSpring: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    val ScaleEnter: EnterTransition = fadeIn(animationSpec = QuickFade) +
        scaleIn(initialScale = 0.92f, animationSpec = CalmSpring)

    val ScaleExit: ExitTransition = fadeOut(animationSpec = QuickFade) +
        scaleOut(targetScale = 0.92f, animationSpec = QuickFade)

    val FadeEnter: EnterTransition = fadeIn(animationSpec = StandardFade)
    val FadeExit: ExitTransition = fadeOut(animationSpec = QuickFade)
}

/**
 * True when the user asked the system for less movement ("Remove animations" in
 * accessibility settings, or animator duration scale set to off). Everything that moves
 * swaps to [UpkeepMotion.FadeEnter] / [UpkeepMotion.FadeExit] when this is set.
 */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val uri = remember { Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE) }
    var reduceMotion by remember { mutableStateOf(resolver.animationsDisabled()) }

    DisposableEffect(resolver, uri) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduceMotion = resolver.animationsDisabled()
            }
        }
        resolver.registerContentObserver(uri, false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }

    return reduceMotion
}

private fun ContentResolver.animationsDisabled(): Boolean {
    val scale = runCatching {
        Settings.Global.getFloat(this, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    return scale == 0f
}
