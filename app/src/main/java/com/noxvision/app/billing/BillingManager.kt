package com.noxvision.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.*
import com.noxvision.app.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/**
 * Google Play Billing for consumable credit packs.
 *
 * Purchases are reconciled on every successful connection ([refreshPurchases]): a purchase that
 * completed while the app was killed, or a pending purchase that was paid later, is otherwise
 * never consumed, and Play refunds unacknowledged purchases automatically after three days.
 *
 * @param onCreditsPurchased called on the main thread once per consumed purchase with the
 *   product ID and the number of credits to grant (pack size x quantity).
 */
class BillingManager(
    context: Context,
    private val onCreditsPurchased: (productId: String, credits: Int) -> Unit
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var retryCount = 0
    private val maxRetryAttempts = 3
    private val baseDelayMillis = 1000L

    // Purchase tokens currently being consumed, so the purchase listener and a parallel
    // refreshPurchases() cannot grant the same purchase twice.
    private val tokensInFlight = mutableSetOf<String>()

    private val _billingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    private val _productDetails = MutableStateFlow<List<ProductDetails>>(emptyList())
    val productDetails = _productDetails.asStateFlow()

    // Consumable product IDs
    private val productIds = CREDIT_PACKS.keys.toList()

    fun startConnection() {
        _billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    AppLogger.log("Billing setup finished", AppLogger.LogType.INFO)
                    retryCount = 0
                    queryProductDetails()
                    refreshPurchases()
                } else {
                    AppLogger.log("Billing setup failed: ${billingResult.debugMessage}", AppLogger.LogType.ERROR)
                }
            }

            override fun onBillingServiceDisconnected() {
                AppLogger.log("Billing service disconnected", AppLogger.LogType.ERROR)
                retryConnection()
            }
        })
    }

    private fun retryConnection() {
        if (retryCount < maxRetryAttempts) {
            retryCount++
            val delayMillis = (baseDelayMillis * (1 shl (retryCount - 1)))
            AppLogger.log("Retrying billing connection in ${delayMillis}ms (Attempt $retryCount/$maxRetryAttempts)", AppLogger.LogType.INFO)

            scope.launch {
                delay(delayMillis.milliseconds)
                startConnection()
            }
        } else {
            AppLogger.log("Max billing retry attempts reached. Giving up.", AppLogger.LogType.ERROR)
        }
    }

    private fun queryProductDetails() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }
            )
            .build()

        _billingClient.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _productDetails.value = result.productDetailsList
            } else {
                AppLogger.log("Error querying products: ${billingResult.debugMessage}", AppLogger.LogType.ERROR)
            }
        }
    }

    fun launchBillingFlow(activity: Activity, productDetails: ProductDetails) {
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetails)
                        .build()
                )
            )
            .build()
        _billingClient.launchBillingFlow(activity, flowParams)
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK if purchases != null -> {
                for (purchase in purchases) {
                    handlePurchase(purchase)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                AppLogger.log("User canceled purchase", AppLogger.LogType.INFO)
            }
            else -> {
                AppLogger.log("Purchase failed: ${billingResult.debugMessage}", AppLogger.LogType.ERROR)
            }
        }
    }

    /**
     * Query purchases Play still holds for this user and finish them. Call after the connection
     * is established and whenever the purchase screen resumes.
     */
    fun refreshPurchases() {
        if (!_billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        _billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            } else {
                AppLogger.log("Error querying purchases: ${billingResult.debugMessage}", AppLogger.LogType.ERROR)
            }
        }
    }

    fun endConnection() {
        _billingClient.endConnection()
        scope.cancel()
    }

    private fun handlePurchase(purchase: Purchase) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> consumeAndGrant(purchase)
            Purchase.PurchaseState.PENDING ->
                AppLogger.log("Purchase pending, credits follow after payment", AppLogger.LogType.INFO)
            else -> Unit
        }
    }

    private fun consumeAndGrant(purchase: Purchase) {
        val productId = purchase.products.firstOrNull()
        val credits = productId?.let { creditsForProduct(it) }
        if (productId == null || credits == null) {
            AppLogger.log("Unknown product in purchase: ${purchase.products}", AppLogger.LogType.ERROR)
            return
        }

        val token = purchase.purchaseToken
        synchronized(tokensInFlight) {
            if (!tokensInFlight.add(token)) return
        }

        scope.launch {
            try {
                val consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(token)
                    .build()
                val result = _billingClient.consumePurchase(consumeParams)
                if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    val total = credits * purchase.quantity.coerceAtLeast(1)
                    withContext(Dispatchers.Main) {
                        onCreditsPurchased(productId, total)
                    }
                    AppLogger.log("Purchase consumed: $productId (+$total)", AppLogger.LogType.SUCCESS)
                } else {
                    // Not consumed: Play keeps the purchase and refreshPurchases() retries later.
                    AppLogger.log(
                        "Consume failed: ${result.billingResult.debugMessage}",
                        AppLogger.LogType.ERROR
                    )
                }
            } finally {
                synchronized(tokensInFlight) { tokensInFlight.remove(token) }
            }
        }
    }

    companion object {
        /** Credits granted per pack. Product IDs must match the Play Console. */
        internal val CREDIT_PACKS: Map<String, Int> = mapOf(
            "credits_50" to 50,
            "credits_120" to 120,
            "credits_250" to 250,
            "credits_700" to 700,
            "credits_1500" to 1500
        )

        internal fun creditsForProduct(productId: String): Int? = CREDIT_PACKS[productId]
    }
}
