package com.upkeep.app.feature.unlock

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.billing.BillingMessage
import com.upkeep.app.core.billing.BillingProblem
import com.upkeep.app.core.billing.BillingState
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.theme.UpkeepSpacing
import kotlinx.coroutines.launch

/**
 * The one purchase, described honestly.
 *
 * The free limit counts things, and the copy says so; nothing on this screen suggests that data
 * already in the app needs paying for, because it never does. Restore is always visible — a
 * reinstall or a new phone is the normal way people lose this button — and a pending payment
 * says it is pending rather than pretending to have failed.
 */
@Composable
fun UnlockScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UnlockViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    DisposableEffect(viewModel) {
        viewModel.connect()
        onDispose { viewModel.disconnect() }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message.text(context))
        }
    }

    UpkeepScreenScaffold(
        title = stringResource(R.string.unlock_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpkeepSpacing.lg)
                .padding(bottom = UpkeepSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
        ) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(UpkeepSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.isPro) {
                                R.string.unlock_headline_pro
                            } else {
                                R.string.unlock_headline_free
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = if (uiState.isPro) {
                            stringResource(R.string.unlock_body_pro)
                        } else {
                            stringResource(
                                R.string.unlock_usage,
                                uiState.itemCount,
                                uiState.itemLimit,
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (uiState.pendingPurchase) {
                Text(
                    text = stringResource(R.string.unlock_pending),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            when (val state = uiState.billing) {
                is BillingState.Ready -> Unit

                BillingState.Connecting -> Text(
                    text = stringResource(R.string.unlock_connecting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                is BillingState.Unavailable -> Text(
                    text = stringResource(
                        when (state.problem) {
                            BillingProblem.NO_PLAY -> R.string.unlock_no_play
                            BillingProblem.NO_PRODUCT -> R.string.unlock_no_product
                            BillingProblem.DISCONNECTED -> R.string.unlock_disconnected
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                BillingState.Idle -> Unit
            }

            if (!uiState.isPro) {
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity == null) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.unlock_no_play),
                                )
                            }
                        } else {
                            viewModel.buy(activity)
                        }
                    },
                    enabled = uiState.canBuy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val price = uiState.price
                    Text(
                        text = if (price != null) {
                            stringResource(R.string.unlock_buy, price)
                        } else {
                            stringResource(R.string.unlock_buy_generic)
                        },
                    )
                }
            }

            TextButton(
                onClick = viewModel::restore,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.unlock_restore))
            }

            Text(
                text = stringResource(R.string.unlock_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The billing flow needs an Activity, and Compose hands out a Context. */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun BillingMessage.text(context: Context): String = when (this) {
    BillingMessage.Unlocked -> context.getString(R.string.unlock_unlocked)
    BillingMessage.Pending -> context.getString(R.string.unlock_pending)
    BillingMessage.Restored -> context.getString(R.string.unlock_restored)
    BillingMessage.NothingToRestore -> context.getString(R.string.unlock_nothing_to_restore)
    BillingMessage.NotConnected -> context.getString(R.string.unlock_connecting)
    is BillingMessage.Failed -> context.getString(R.string.unlock_failed)
}
