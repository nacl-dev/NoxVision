package com.noxvision.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.noxvision.app.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One-time tips. Product IDs must exist as consumable in-app products in the Play Console. */
enum class TipTier(val productId: String) {
    SMALL("tip_small"),
    MEDIUM("tip_medium"),
    LARGE("tip_large");

    companion object {
        fun fromProductId(id: String): TipTier? = entries.firstOrNull { it.productId == id }
    }
}

data class TipOffer(val tier: TipTier, val formattedPrice: String, internal val details: ProductDetails)

sealed interface TipJarState {
    data object Loading : TipJarState

    /** Billing not available: no Play Store, preview build, or products not set up. */
    data object Unavailable : TipJarState

    data class Ready(val offers: List<TipOffer>) : TipJarState
}

/**
 * Voluntary tips through Google Play Billing. Tips unlock nothing; they are consumed so the same
 * amount can be given again. Open purchases (paid later, or app closed during the purchase)
 * are reconciled on every connection so Play never refunds them automatically.
 *
 * @param onTipReceived called on the main thread once per completed tip.
 */
class TipJar(
    context: Context,
    private val onTipReceived: (TipTier) -> Unit
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val tokensInFlight = mutableSetOf<String>()

    private val _state = MutableStateFlow<TipJarState>(TipJarState.Loading)
    val state: StateFlow<TipJarState> = _state.asStateFlow()

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    fun start() {
        if (client.isReady) return
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    loadOffers()
                    reconcilePurchases()
                } else {
                    AppLogger.log("Billing not available: ${result.debugMessage}", AppLogger.LogType.INFO)
                    _state.value = TipJarState.Unavailable
                }
            }

            override fun onBillingServiceDisconnected() {
                // enableAutoServiceReconnection() reconnects on the next call.
            }
        })
    }

    private fun loadOffers() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                TipTier.entries.map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it.productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }
            )
            .build()
        client.queryProductDetailsAsync(params) { result, products ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _state.value = TipJarState.Unavailable
                return@queryProductDetailsAsync
            }
            val offers = products.productDetailsList.mapNotNull { details ->
                val tier = TipTier.fromProductId(details.productId) ?: return@mapNotNull null
                val price = details.oneTimePurchaseOfferDetails?.formattedPrice ?: return@mapNotNull null
                TipOffer(tier, price, details)
            }.sortedBy { it.tier.ordinal }
            _state.value = if (offers.isEmpty()) TipJarState.Unavailable else TipJarState.Ready(offers)
        }
    }

    fun launch(activity: Activity, offer: TipOffer) {
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(offer.details).build())
            )
            .build()
        client.launchBillingFlow(activity, params)
    }

    /** Finish purchases Play still holds (paid later, or app closed during the purchase). */
    fun reconcilePurchases() {
        if (!client.isReady) return
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases.forEach(::handle)
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases?.forEach(::handle)
    }

    private fun handle(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val tier = purchase.products.firstNotNullOfOrNull { TipTier.fromProductId(it) } ?: return
        val token = purchase.purchaseToken
        synchronized(tokensInFlight) { if (!tokensInFlight.add(token)) return }

        scope.launch {
            try {
                val consumed = client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(token).build())
                if (consumed.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    withContext(Dispatchers.Main) { onTipReceived(tier) }
                    AppLogger.log("Tip received: ${tier.productId}", AppLogger.LogType.SUCCESS)
                }
            } finally {
                synchronized(tokensInFlight) { tokensInFlight.remove(token) }
            }
        }
    }

    fun close() {
        client.endConnection()
        scope.cancel()
    }
}
