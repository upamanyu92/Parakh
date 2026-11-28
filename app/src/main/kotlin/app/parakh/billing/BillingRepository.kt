package app.parakh.billing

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
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Thin wrapper around the Google Play Billing client. All decisions (who is entitled, which
 * offers to show) live in the pure functions in Plan.kt; this class only talks to Google Play.
 *
 * Entitlement here is client-side. Before relying on it for anything valuable, verify purchases
 * on the server (see docs/BILLING.md, "Not done yet").
 */
class BillingRepository(
    context: Context,
    private val cache: EntitlementCache,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) : PurchasesUpdatedListener {

    enum class Status { CONNECTING, READY, UNAVAILABLE }

    enum class Notice { PURCHASE_PENDING, PURCHASE_FAILED }

    data class State(
        val plan: Plan,
        val status: Status = Status.CONNECTING,
        val options: List<PaywallOption> = emptyList(),
        val notice: Notice? = null,
    )

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private val _state = MutableStateFlow(
        State(plan = EntitlementResolver.resolve(live = null, cached = cache.read(), nowMillis = clock())),
    )
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile
    private var plusDetails: ProductDetails? = null
    private val refreshMutex = Mutex()

    init {
        connect()
    }

    /** Re-checks purchases and prices. Cheap; call when the app comes to the foreground. */
    fun refresh() {
        when {
            client.isReady -> scope.launch { refreshNow() }
            client.connectionState == BillingClient.ConnectionState.DISCONNECTED -> connect()
        }
    }

    /** "Restore purchase": Google Play is the source of truth, so restoring is just asking again. */
    fun restore() = refresh()

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    /** Opens Google Play's purchase sheet (UPI AutoPay, cards, etc. are handled there). */
    fun launchPurchase(activity: Activity, option: PaywallOption): Boolean {
        val details = plusDetails
        if (details == null || !client.isReady) {
            _state.update { it.copy(notice = Notice.PURCHASE_FAILED) }
            return false
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(option.offerToken)
                        .build(),
                ),
            )
            .build()
        val ok = client.launchBillingFlow(activity, params).responseCode == BillingClient.BillingResponseCode.OK
        if (!ok) _state.update { it.copy(notice = Notice.PURCHASE_FAILED) }
        return ok
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK ->
                if (purchases != null) scope.launch { applyPurchases(purchases) }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
            else -> _state.update { it.copy(notice = Notice.PURCHASE_FAILED) }
        }
    }

    private fun connect() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    scope.launch { refreshNow() }
                } else {
                    markUnavailable()
                }
            }

            // enableAutoServiceReconnection() reconnects for us.
            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private suspend fun refreshNow() = refreshMutex.withLock {
        loadPurchases()
        loadProducts()
        _state.update { it.copy(status = Status.READY) }
    }

    private suspend fun loadPurchases() {
        val result = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
        )
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            applyPurchases(result.purchasesList)
        } else {
            // Could not reach Google Play: fall back to the cached plan for a limited time.
            applyLive(live = null, pending = false)
        }
    }

    private suspend fun loadProducts() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                PlanCatalog.subscriptionProductIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                },
            )
            .build()
        val result = client.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return

        val details = result.productDetailsList.orEmpty().firstOrNull { it.productId == PlanCatalog.PRODUCT_PLUS }
        plusDetails = details
        val offers = details?.subscriptionOfferDetails.orEmpty().mapNotNull { offer ->
            val recurring = offer.pricingPhases.pricingPhaseList.lastOrNull() ?: return@mapNotNull null
            OfferInfo(
                basePlanId = offer.basePlanId,
                offerId = offer.offerId,
                offerToken = offer.offerToken,
                formattedPrice = recurring.formattedPrice,
                billingPeriod = recurring.billingPeriod,
            )
        }
        _state.update { it.copy(options = OfferChooser.choose(offers)) }
    }

    private suspend fun applyPurchases(purchases: List<Purchase>) {
        // Google refunds a purchase that is not acknowledged within 3 days, so always acknowledge.
        purchases
            .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isSuspended && !it.isAcknowledged }
            .forEach { acknowledge(it) }

        val infos = purchases.map { it.toInfo() }
        applyLive(live = Entitlements.planFrom(infos), pending = Entitlements.hasPending(infos))
    }

    private suspend fun acknowledge(purchase: Purchase) {
        // A failure here is retried on the next refresh (every app start), well inside Google's window.
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
    }

    private fun applyLive(live: Plan?, pending: Boolean) {
        val now = clock()
        if (live != null) cache.write(CachedEntitlement(live, now))
        _state.update {
            it.copy(
                plan = EntitlementResolver.resolve(live, cache.read(), now),
                notice = if (pending) Notice.PURCHASE_PENDING else it.notice,
            )
        }
    }

    private fun markUnavailable() = _state.update { it.copy(status = Status.UNAVAILABLE) }

    private fun Purchase.toInfo() = PurchaseInfo(
        productIds = products,
        status = when (purchaseState) {
            Purchase.PurchaseState.PURCHASED -> PurchaseStatus.PURCHASED
            Purchase.PurchaseState.PENDING -> PurchaseStatus.PENDING
            else -> PurchaseStatus.OTHER
        },
        suspended = isSuspended,
    )
}
