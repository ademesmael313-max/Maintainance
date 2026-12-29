package com.upkeep.app.core.security

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/**
 * Whether the library should be hidden behind the device lock right now.
 *
 * Two decisions, both in memory on purpose:
 *
 * - the app starts locked when the setting is on, so a cold start never flashes the content;
 * - leaving the app relocks it *only after* [GRACE_MS], so answering a notification, opening the
 *   camera from the app or rotating the phone does not turn a fingerprint into a chore. Rotation
 *   is a configuration change and this ViewModel outlives it, which is why the timer lives here
 *   and not in the composition.
 *
 * Nothing is stored: "unlocked" is a fact about this session, not about the device or the user's
 * data, and the next cold start asks again.
 */
class AppLockViewModel : ViewModel() {

    private var leftAt: Long? = null

    var isLocked by mutableStateOf(true)
        private set

    fun unlock() {
        isLocked = false
        leftAt = null
    }

    /** Back in the foreground: relock if it was away long enough to matter. */
    fun onForeground() {
        val left = leftAt ?: return
        leftAt = null
        if (SystemClock.elapsedRealtime() - left > GRACE_MS) isLocked = true
    }

    fun onBackground() {
        leftAt = SystemClock.elapsedRealtime()
    }

    companion object {
        /** Long enough to answer a notification; short enough that a handed-over phone relocks. */
        const val GRACE_MS = 30_000L
    }
}
