package com.upkeep.app.ui.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * True when the user asked the system for less movement ("Remove animations" in
 * accessibility settings, or animator duration scale set to off). Screens replace
 * movement with plain fades when this is set.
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
