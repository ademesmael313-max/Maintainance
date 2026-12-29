package com.upkeep.app.core.billing

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** What the app may do, as last written down by Google Play. */
data class Entitlement(
    val isPro: Boolean = false,
    /** A purchase Play has taken but not yet confirmed. Blocked features stay blocked. */
    val pendingPurchase: Boolean = false,
)

private val Context.billingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "upkeep_billing",
)

/**
 * The entitlement, cached locally.
 *
 * "Offline entitlement" is the whole point: the answer is written to disk when Play tells us, so
 * the unlocked app works on a plane and after a cold start with no network. Play remains the
 * source of truth — Restore asks it again — but a failure to reach Play must never downgrade a
 * purchase the user already paid for, so nothing here is cleared by a network error.
 *
 * It lives in its own DataStore file, apart from user settings and apart from anything a backup
 * ZIP carries: a purchase is a fact about a Google account, not about the household, and it must
 * not be restorable from a file someone else can write.
 */
@Singleton
class EntitlementStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val entitlement: Flow<Entitlement> = context.billingDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            Entitlement(
                isPro = preferences[Keys.PRO] ?: false,
                pendingPurchase = preferences[Keys.PENDING] ?: false,
            )
        }

    /** Called only after a purchase is PURCHASED (and acknowledged), or found by Restore. */
    suspend fun grantPro() {
        context.billingDataStore.edit { preferences ->
            preferences[Keys.PRO] = true
            preferences[Keys.PENDING] = false
        }
    }

    suspend fun setPendingPurchase(pending: Boolean) {
        context.billingDataStore.edit { preferences -> preferences[Keys.PENDING] = pending }
    }

    private object Keys {
        val PRO = booleanPreferencesKey("pro_unlocked")
        val PENDING = booleanPreferencesKey("pending_purchase")
    }
}
