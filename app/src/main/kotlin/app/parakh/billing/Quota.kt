package app.parakh.billing

import java.time.LocalDate

/** How many checks were used on which calendar day. Contains no message content, ever. */
data class DailyUsage(val dayKey: String, val count: Int)

interface UsageStore {
    fun read(): DailyUsage?
    fun write(usage: DailyUsage)
}

/**
 * Product decision, kept in one place: free users get this many checks per day.
 * It is deliberately generous; tune it with real usage data (and consider making it remote-configurable).
 */
class QuotaPolicy(val freeChecksPerDay: Int = DEFAULT_FREE_CHECKS_PER_DAY) {
    /** Checks left today, or null when the plan has no limit. */
    fun remaining(plan: Plan, usedToday: Int): Int? =
        if (plan == Plan.PLUS) null else (freeChecksPerDay - usedToday).coerceAtLeast(0)

    companion object {
        const val DEFAULT_FREE_CHECKS_PER_DAY = 5
    }
}

/**
 * Decides whether a check may run and counts it. The limit resets at local midnight.
 * Changing the device clock can reset it; that is an accepted trade-off for a client-side counter.
 */
class CheckGate(
    private val store: UsageStore,
    private val policy: QuotaPolicy = QuotaPolicy(),
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    sealed interface Result {
        data class Allowed(val remaining: Int?) : Result
        data object LimitReached : Result
    }

    @Synchronized
    fun remaining(plan: Plan): Int? = policy.remaining(plan, usedToday())

    @Synchronized
    fun tryConsume(plan: Plan): Result {
        if (plan == Plan.PLUS) return Result.Allowed(remaining = null)
        val used = usedToday()
        if (used >= policy.freeChecksPerDay) return Result.LimitReached
        store.write(DailyUsage(today().toString(), used + 1))
        return Result.Allowed(policy.remaining(plan, used + 1))
    }

    private fun usedToday(): Int {
        val stored = store.read()
        return if (stored != null && stored.dayKey == today().toString()) stored.count else 0
    }
}
