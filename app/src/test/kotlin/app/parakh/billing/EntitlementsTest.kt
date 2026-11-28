package app.parakh.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntitlementsTest {
    private fun purchase(
        vararg ids: String,
        status: PurchaseStatus = PurchaseStatus.PURCHASED,
        suspended: Boolean = false,
    ) = PurchaseInfo(ids.toList(), status, suspended)

    @Test
    fun noPurchasesMeansFree() {
        assertEquals(Plan.FREE, Entitlements.planFrom(emptyList()))
    }

    @Test
    fun purchasedPlusMeansPlus() {
        assertEquals(Plan.PLUS, Entitlements.planFrom(listOf(purchase(PlanCatalog.PRODUCT_PLUS))))
    }

    @Test
    fun pendingPurchaseGrantsNothingButIsReported() {
        val pending = listOf(purchase(PlanCatalog.PRODUCT_PLUS, status = PurchaseStatus.PENDING))
        assertEquals(Plan.FREE, Entitlements.planFrom(pending))
        assertTrue(Entitlements.hasPending(pending))
    }

    @Test
    fun suspendedSubscriptionGrantsNothing() {
        val suspended = listOf(purchase(PlanCatalog.PRODUCT_PLUS, suspended = true))
        assertEquals(Plan.FREE, Entitlements.planFrom(suspended))
    }

    @Test
    fun unknownProductGrantsNothingAndIsNotPending() {
        val unknown = listOf(purchase("something_else", status = PurchaseStatus.PENDING))
        assertEquals(Plan.FREE, Entitlements.planFrom(unknown))
        assertFalse(Entitlements.hasPending(unknown))
    }

    @Test
    fun otherStatusGrantsNothing() {
        assertEquals(Plan.FREE, Entitlements.planFrom(listOf(purchase(PlanCatalog.PRODUCT_PLUS, status = PurchaseStatus.OTHER))))
    }

    @Test
    fun oneGoodPurchaseAmongBadOnesStillCounts() {
        val mixed = listOf(
            purchase(PlanCatalog.PRODUCT_PLUS, suspended = true),
            purchase("something_else"),
            purchase(PlanCatalog.PRODUCT_PLUS),
        )
        assertEquals(Plan.PLUS, Entitlements.planFrom(mixed))
    }
}

class EntitlementResolverTest {
    private val now = 1_000_000_000_000L
    private val hour = 60L * 60 * 1000

    @Test
    fun liveAnswerAlwaysWins() {
        val cached = CachedEntitlement(Plan.PLUS, now - hour)
        assertEquals(Plan.FREE, EntitlementResolver.resolve(Plan.FREE, cached, now))
        assertEquals(Plan.PLUS, EntitlementResolver.resolve(Plan.PLUS, null, now))
    }

    @Test
    fun offlineUsesRecentCache() {
        val cached = CachedEntitlement(Plan.PLUS, now - 2 * 24 * hour)
        assertEquals(Plan.PLUS, EntitlementResolver.resolve(null, cached, now))
    }

    @Test
    fun offlineIgnoresStaleCache() {
        val stale = CachedEntitlement(Plan.PLUS, now - EntitlementResolver.OFFLINE_GRACE_MILLIS - 1)
        assertEquals(Plan.FREE, EntitlementResolver.resolve(null, stale, now))
    }

    @Test
    fun offlineIgnoresCacheFromTheFuture() {
        // Clock tampering: a "verified" time later than now is not trusted.
        val future = CachedEntitlement(Plan.PLUS, now + hour)
        assertEquals(Plan.FREE, EntitlementResolver.resolve(null, future, now))
    }

    @Test
    fun offlineWithNoCacheIsFree() {
        assertEquals(Plan.FREE, EntitlementResolver.resolve(null, null, now))
    }
}

class OfferChooserTest {
    private fun offer(base: String, price: String, period: String, offerId: String? = null, token: String = "tok-$base-$offerId") =
        OfferInfo(base, offerId, token, price, period)

    @Test
    fun oneOptionPerBasePlanShortestPeriodFirst() {
        val options = OfferChooser.choose(
            listOf(
                offer("annual", "₹399.00", "P1Y"),
                offer("monthly", "₹49.00", "P1M"),
            ),
        )
        assertEquals(listOf("monthly", "annual"), options.map { it.basePlanId })
        assertEquals(listOf(PeriodKind.MONTH, PeriodKind.YEAR), options.map { it.period })
        assertEquals("₹49.00", options.first().formattedPrice)
    }

    @Test
    fun prefersAnIntroOfferWhenOneIsReturned() {
        val options = OfferChooser.choose(
            listOf(
                offer("monthly", "₹49.00", "P1M", offerId = null, token = "base"),
                offer("monthly", "₹49.00", "P1M", offerId = "trial", token = "intro"),
            ),
        )
        assertEquals(1, options.size)
        assertEquals("intro", options.single().offerToken)
    }

    @Test
    fun skipsPeriodsItCannotLabel() {
        val options = OfferChooser.choose(listOf(offer("quarterly", "₹120.00", "P3M"), offer("monthly", "₹49.00", "P1M")))
        assertEquals(listOf("monthly"), options.map { it.basePlanId })
    }

    @Test
    fun noOffersMeansNoOptions() {
        assertTrue(OfferChooser.choose(emptyList()).isEmpty())
    }

    @Test
    fun periodParsing() {
        assertEquals(PeriodKind.WEEK, PeriodKind.fromIso("P1W"))
        assertEquals(PeriodKind.MONTH, PeriodKind.fromIso("P1M"))
        assertEquals(PeriodKind.YEAR, PeriodKind.fromIso("P1Y"))
        assertEquals(null, PeriodKind.fromIso("P6M"))
    }
}
