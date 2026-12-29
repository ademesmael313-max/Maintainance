@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.upkeep.app.core.design.motion

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.upkeep.app.core.design.theme.LocalReduceMotion

/**
 * Shared-element plumbing, kept in one place.
 *
 * A shared element needs two scopes that only exist inside the navigation host: the
 * [SharedTransitionScope] from the layout that owns the overlay, and the [AnimatedContentScope]
 * of the destination that is coming or going. Passing both down through every screen would mean
 * every screen signature carries motion plumbing, so they ride in composition locals and screens
 * ask for a modifier instead:
 *
 * ```
 * PhotoImage(modifier = Modifier.sharedItemPhoto("item-photo-$id"))
 * Text(name, modifier = Modifier.sharedItemBounds("item-card-$id"))
 * ```
 *
 * When there is no host (a preview, a test, a screen opened outside the nav graph) or the user
 * has asked for less movement, both modifiers return the receiver unchanged and the screen lays
 * out exactly as it would have. That is deliberate: a shared element is an explanation of where
 * something came from, never a requirement for showing it.
 */
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedContentScope = staticCompositionLocalOf<AnimatedContentScope?> { null }

/** Installs both scopes for one destination. Called once per `composable { }` block. */
@Composable
fun ProvideMotionScopes(
    shared: SharedTransitionScope,
    animated: AnimatedContentScope,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSharedTransitionScope provides shared,
        LocalAnimatedContentScope provides animated,
        content = content,
    )
}

/**
 * The shared *content*: the photo that flies from the home row into the detail hero. Bounds are
 * interpolated and the content is scaled, so the image does not jump between crops.
 */
@Composable
fun Modifier.sharedItemPhoto(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current
    val animated = LocalAnimatedContentScope.current
    return if (shared != null && animated != null && !LocalReduceMotion.current) {
        val state = shared.rememberSharedContentState(key = key)
        with(shared) {
            this@sharedItemPhoto.sharedElement(
                state = state,
                animatedVisibilityScope = animated,
            )
        }
    } else {
        this
    }
}

/**
 * The shared *container*: the card or hero a screen is built around. A different mode from
 * [sharedItemPhoto] on purpose — a container's content should fade while its box resizes,
 * otherwise every child animates twice.
 */
@Composable
fun Modifier.sharedItemBounds(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current
    val animated = LocalAnimatedContentScope.current
    return if (shared != null && animated != null && !LocalReduceMotion.current) {
        val state = shared.rememberSharedContentState(key = key)
        with(shared) {
            this@sharedItemBounds.sharedBounds(
                sharedContentState = state,
                animatedVisibilityScope = animated,
            )
        }
    } else {
        this
    }
}
