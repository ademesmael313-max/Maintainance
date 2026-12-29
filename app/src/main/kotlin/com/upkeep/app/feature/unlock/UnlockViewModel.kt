package com.upkeep.app.feature.unlock

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.billing.BillingManager
import com.upkeep.app.core.billing.BillingMessage
import com.upkeep.app.core.billing.BillingState
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.model.FreeTier
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class UnlockUiState(
    val isPro: Boolean = false,
    val pendingPurchase: Boolean = false,
    val itemCount: Int = 0,
    val billing: BillingState = BillingState.Idle,
) {
    val itemLimit: Int get() = FreeTier.ITEM_LIMIT

    val canBuy: Boolean get() = !isPro && billing is BillingState.Ready

    val price: String? get() = (billing as? BillingState.Ready)?.formattedPrice
}

/**
 * The unlock screen's state, straight from the two sources that own it: the cached entitlement
 * (which survives a cold start with no network) and the live connection to Play (which decides
 * whether a button can do anything).
 */
@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val billing: BillingManager,
    itemRepository: ItemRepository,
) : ViewModel() {

    val uiState: StateFlow<UnlockUiState> = combine(
        billing.entitlement,
        billing.state,
        itemRepository.observeItemCount(),
    ) { entitlement, state, count ->
        UnlockUiState(
            isPro = entitlement.isPro,
            pendingPurchase = entitlement.pendingPurchase,
            itemCount = count,
            billing = state,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UnlockUiState(),
        )

    val messages: SharedFlow<BillingMessage> = billing.messages

    fun connect() = billing.connect()

    fun disconnect() = billing.disconnect()

    fun buy(activity: Activity) = billing.purchase(activity)

    fun restore() = billing.restore()

    override fun onCleared() {
        billing.disconnect()
        super.onCleared()
    }
}
