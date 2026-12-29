package com.upkeep.app.core.security

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.upkeep.app.R
import com.upkeep.app.core.design.theme.UpkeepSpacing

/** The authenticators this app accepts: any biometric, and the device PIN as the fallback. */
val APP_LOCK_AUTHENTICATORS: Int =
    BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

/** True when this device can actually lock the app, so Settings never offers a dead switch. */
fun canUseAppLock(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(APP_LOCK_AUTHENTICATORS) ==
        BiometricManager.BIOMETRIC_SUCCESS

/**
 * Puts the library behind the device lock when the user asked for it, and gets out of the way
 * when they did not.
 *
 * The gate wraps the content rather than any one screen, so there is no route that can be deep
 * linked to or restored around it. A disabled lock composes the content directly — no prompt, no
 * lifecycle observer, no cost.
 */
@Composable
fun AppLockGate(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
    } else {
        val viewModel: AppLockViewModel = viewModel()
        val lifecycleOwner = LocalLifecycleOwner.current

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> viewModel.onForeground()
                    Lifecycle.Event.ON_STOP -> viewModel.onBackground()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        if (viewModel.isLocked) {
            LockScreen(onUnlock = viewModel::unlock, modifier = modifier)
        } else {
            content()
        }
    }
}

/**
 * The screen you see before the library.
 *
 * The prompt opens by itself — a lock screen that needs a second tap to ask for a fingerprint is
 * a lock screen that wastes one. A cancellation (back, or the sheet being dismissed) leaves the
 * screen up with a button, so a refusal never falls through to the content.
 */
@Composable
fun LockScreen(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showHelp by remember { mutableStateOf(false) }

    val authenticate: () -> Unit = {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            showHelp = true
        } else {
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult,
                    ) {
                        onUnlock()
                    }

                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence,
                    ) {
                        when (errorCode) {
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                            BiometricPrompt.ERROR_CANCELED,
                            -> Unit

                            else -> showHelp = true
                        }
                    }
                },
            )

            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(context.getString(R.string.lock_title))
                .setSubtitle(context.getString(R.string.lock_subtitle))
                .setAllowedAuthenticators(APP_LOCK_AUTHENTICATORS)
                .build()

            runCatching { prompt.authenticate(info) }.onFailure { showHelp = true }
        }
    }

    LaunchedEffect(Unit) { authenticate() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(UpkeepSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(
            UpkeepSpacing.md,
            Alignment.CenterVertically,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.lock_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.lock_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (showHelp) {
            Text(
                text = stringResource(R.string.lock_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        Button(onClick = authenticate) {
            Text(text = stringResource(R.string.lock_unlock))
        }
    }
}

/** BiometricPrompt needs a FragmentActivity; Compose only hands out a Context. */
private fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}
