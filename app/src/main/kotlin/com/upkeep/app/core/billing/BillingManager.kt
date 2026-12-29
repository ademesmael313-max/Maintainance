package com.upkeep.app.core.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where the connection to Play stands, for the screen that shows a price. */
sealed interface BillingState {
    data object Idle : BillingState
    data object Connecting : BillingState

    /** Connected with a price to show; the product was found. */
    data class Ready(val formattedPrice: String?) : BillingState

    data class Unavailable(val problem: BillingProblem) : BillingState
}

enum class BillingProblem {
    /** No Play Store app, or the service refused the connection. */
    NO_PLAY,

    /** Play answered, but this account cannot see the product (unpublished, or another country). */
    NO_PRODUCT,

    /** The connection dropped; the next attempt will reconnect. */
    DISCONNECTED,
}

/** One-off things that happened, for a snackbar. Nothing here changes entitlement by itself. */
sealed interface BillingMessage {
    data object Unlocked : BillingMessage
    data object Pending : BillingMessage
    data object Restored : BillingMessage
    data object NothingToRestore : BillingMessage
    data object NotConnected : BillingMessage
    data class Failed(val detail: String) : BillingMessage
}

/**
 * Google Play Billing, one in-app product, no server.
 *
 * The rules this file exists to get right:
 *
 * - **Pending is not purchased.** A purchase in [Purchase.PurchaseState.PENDING] (cash at a
 *   shop, a bank that needs a day) writes a pending flag and grants nothing. Play calls back
 *   again when it settles, and that callback is the only thing that unlocks.
 * - **Acknowledge or refund.** Play refunds any purchase not acknowledged within three days, so
 *   every PURCHASED purchase is acknowledged here, including ones found by Restore.
 * - **Restore means ask Play.** The cached entitlement is for offline use; `restore()` queries the
 *   account again and only ever grants, never revokes.
 * - **A failure changes nothing.** A dropped connection, a cancelled sheet or an unknown product
 *   leaves the cached entitlement exactly as it was.
 */
@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: EntitlementStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<BillingState>(BillingState.Idle)
    val state: StateFlow<BillingState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<BillingMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<BillingMessage> = _messages.asSharedFlow()

    val entitlement: Flow<Entitlement> = store.entitlement

    private var client: BillingClient? = null
    private var product: ProductDetails? = null

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases.orEmpty().forEach { purchase -> handlePurchase(purchase) }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> Unit

            // Already owned: the unlock is on this account, so the account is the answer.
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> restore()

            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
                _messages.tryEmit(BillingMessage.Failed(result.debugMessage))

            else -> _messages.tryEmit(BillingMessage.Failed(result.debugMessage))
        }
    }

    /** Connects once; the screen calls this when it opens and [disconnect] when it closes. */
    fun connect() {
        if (client != null) return

        _state.value = BillingState.Connecting
        val created = BillingClient.newBuilder(context)
            .setListener(purchasesListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .build()
        client = created

        created.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    _state.value = BillingState.Unavailable(BillingProblem.NO_PLAY)
                    return
                }
                loadProduct(created)
                // A reinstall must not look like a lost purchase: ask Play quietly once.
                queryOwned(created, silent = true)
            }

            override fun onBillingServiceDisconnected() {
                client = null
                _state.value = BillingState.Unavailable(BillingProblem.DISCONNECTED)
            }
        })
    }

    fun disconnect() {
        runCatching { client?.endConnection() }
        client = null
        product = null
        _state.value = BillingState.Idle
    }

    fun purchase(activity: Activity) {
        val billing = client
        val details = product
        if (billing == null || details == null) {
            _messages.tryEmit(BillingMessage.NotConnected)
            return
        }

        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build(),
                ),
            )
            .build()

        val result = billing.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _messages.tryEmit(BillingMessage.Failed(result.debugMessage))
        }
    }

    /** Asks Play whether this account already owns the unlock. Grants, never revokes. */
    fun restore() {
        val billing = client
        if (billing == null) {
            _messages.tryEmit(BillingMessage.NotConnected)
            return
        }
        queryOwned(billing, silent = false)
    }

    private fun loadProduct(billing: BillingClient) {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()

        billing.queryProductDetailsAsync(params) { result, detailsResult ->
            val details = detailsResult.productDetailsList.firstOrNull()
            if (result.responseCode == BillingClient.BillingResponseCode.OK && details != null) {
                product = details
                _state.value = BillingState.Ready(
                    formattedPrice = details.oneTimePurchaseOfferDetails?.formattedPrice,
                )
            } else {
                product = null
                _state.value = BillingState.Unavailable(BillingProblem.NO_PRODUCT)
            }
        }
    }

    private fun queryOwned(billing: BillingClient, silent: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billing.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                if (!silent) _messages.tryEmit(BillingMessage.Failed(result.debugMessage))
                return@queryPurchasesAsync
            }

            val owned = purchases.filter { purchase ->
                purchase.products.contains(PRODUCT_ID) &&
                    purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            owned.forEach { purchase -> acknowledge(purchase) }

            val pending = purchases.any { purchase ->
                purchase.products.contains(PRODUCT_ID) &&
                    purchase.purchaseState == Purchase.PurchaseState.PENDING
            }
            scope.launch { store.setPendingPurchase(pending) }

            if (owned.isNotEmpty()) {
                scope.launch { store.grantPro() }
                if (!silent) _messages.tryEmit(BillingMessage.Restored)
            } else if (!silent) {
                _messages.tryEmit(BillingMessage.NothingToRestore)
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (!purchase.products.contains(PRODUCT_ID)) return

        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                acknowledge(purchase)
                scope.launch { store.grantPro() }
                _messages.tryEmit(BillingMessage.Unlocked)
            }

            Purchase.PurchaseState.PENDING -> {
                scope.launch { store.setPendingPurchase(true) }
                _messages.tryEmit(BillingMessage.Pending)
            }

            else -> Unit
        }
    }

    /** Play refunds anything left unacknowledged for three days, so this is not optional. */
    private fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        client?.acknowledgePurchase(params) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _messages.tryEmit(BillingMessage.Failed(result.debugMessage))
            }
        }
    }

    companion object {
        /** One non-consumable unlock. Must match the product id in the Play Console. */
        const val PRODUCT_ID = "upkeep_pro_unlock"
    }
}
