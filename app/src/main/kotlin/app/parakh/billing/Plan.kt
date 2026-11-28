package app.parakh.billing

/**
 * What a user can have today. Only things that already exist are sold: Plus removes the daily
 * limit on checks. Add a plan here only when the features it promises are shipped.
 */
enum class Plan { FREE, PLUS }

/** The subscription products configured in Google Play Console (see docs/BILLING.md). */
object PlanCatalog {
    const val PRODUCT_PLUS = "parakh_plus"

    val subscriptionProductIds: List<String> = listOf(PRODUCT_PLUS)

    fun planFor(productId: String): Plan? = when (productId) {
        PRODUCT_PLUS -> Plan.PLUS
        else -> null
    }
}

enum class PurchaseStatus { PURCHASED, PENDING, OTHER }

/** The bits of a Google Play purchase we decide on, as plain data so the logic is unit-testable. */
data class PurchaseInfo(
    val productIds: List<String>,
    val status: PurchaseStatus,
    /** True for subscriptions in account hold: not entitled until payment is fixed. */
    val suspended: Boolean = false,
)

object Entitlements {
    /** The best plan the purchases entitle the user to. Pending, suspended and unknown products grant nothing. */
    fun planFrom(purchases: List<PurchaseInfo>): Plan =
        purchases
            .filter { it.status == PurchaseStatus.PURCHASED && !it.suspended }
            .flatMap { it.productIds }
            .mapNotNull(PlanCatalog::planFor)
            .maxOrNull() ?: Plan.FREE

    fun hasPending(purchases: List<PurchaseInfo>): Boolean =
        purchases.any { it.status == PurchaseStatus.PENDING && it.productIds.any { id -> PlanCatalog.planFor(id) != null } }
}

data class CachedEntitlement(val plan: Plan, val verifiedAtMillis: Long)

/** Persists the last plan Google Play confirmed, so the app still works offline for a while. */
interface EntitlementCache {
    fun read(): CachedEntitlement?
    fun write(value: CachedEntitlement)
}

object EntitlementResolver {
    /** How long a previously confirmed plan is trusted when Google Play cannot be reached. */
    const val OFFLINE_GRACE_MILLIS: Long = 3L * 24 * 60 * 60 * 1000

    /**
     * @param live the plan Google Play just reported, or null if it could not be reached.
     * A live answer always wins, including "FREE" (a cancelled or refunded subscription stops at once).
     */
    fun resolve(live: Plan?, cached: CachedEntitlement?, nowMillis: Long): Plan = when {
        live != null -> live
        cached != null && nowMillis - cached.verifiedAtMillis in 0..OFFLINE_GRACE_MILLIS -> cached.plan
        else -> Plan.FREE
    }
}

enum class PeriodKind {
    WEEK, MONTH, YEAR;

    companion object {
        /** Google Play reports billing periods as ISO-8601 durations. */
        fun fromIso(iso: String): PeriodKind? = when (iso) {
            "P1W" -> WEEK
            "P1M" -> MONTH
            "P1Y" -> YEAR
            else -> null
        }
    }
}

/** One subscription offer as Google Play describes it (recurring price phase only). */
data class OfferInfo(
    val basePlanId: String,
    /** Null for the plain base plan; set for introductory/trial offers the user is eligible for. */
    val offerId: String?,
    val offerToken: String,
    val formattedPrice: String,
    val billingPeriod: String,
)

/** One button on the paywall. The price text always comes from Google Play, never from our code. */
data class PaywallOption(
    val basePlanId: String,
    val formattedPrice: String,
    val period: PeriodKind,
    val offerToken: String,
)

object OfferChooser {
    /**
     * One option per base plan. Google Play only returns an introductory offer to users who are
     * eligible for it, so when one is present it is preferred over the plain base plan.
     * Periods we do not know how to label are skipped. Shortest period first.
     */
    fun choose(offers: List<OfferInfo>): List<PaywallOption> =
        offers.groupBy { it.basePlanId }.values
            .mapNotNull { group ->
                val offer = group.firstOrNull { it.offerId != null } ?: group.first()
                PeriodKind.fromIso(offer.billingPeriod)?.let { period ->
                    PaywallOption(offer.basePlanId, offer.formattedPrice, period, offer.offerToken)
                }
            }
            .sortedBy { it.period }
}
