package app.parakh.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CheckGateTest {
    private class FakeStore : UsageStore {
        var stored: DailyUsage? = null
        var writes = 0
        override fun read() = stored
        override fun write(usage: DailyUsage) {
            stored = usage
            writes++
        }
    }

    private val store = FakeStore()
    private var today = LocalDate.of(2026, 11, 28)
    private val gate = CheckGate(store, QuotaPolicy(freeChecksPerDay = 3)) { today }

    @Test
    fun freeUserGetsExactlyTheDailyAllowance() {
        assertEquals(CheckGate.Result.Allowed(2), gate.tryConsume(Plan.FREE))
        assertEquals(CheckGate.Result.Allowed(1), gate.tryConsume(Plan.FREE))
        assertEquals(CheckGate.Result.Allowed(0), gate.tryConsume(Plan.FREE))
        assertEquals(CheckGate.Result.LimitReached, gate.tryConsume(Plan.FREE))
    }

    @Test
    fun hittingTheLimitDoesNotConsumeAnything() {
        repeat(3) { gate.tryConsume(Plan.FREE) }
        val writesBefore = store.writes
        gate.tryConsume(Plan.FREE)
        assertEquals(writesBefore, store.writes)
        assertEquals(0, gate.remaining(Plan.FREE))
    }

    @Test
    fun allowanceResetsOnANewDay() {
        repeat(3) { gate.tryConsume(Plan.FREE) }
        assertEquals(CheckGate.Result.LimitReached, gate.tryConsume(Plan.FREE))
        today = today.plusDays(1)
        assertEquals(3, gate.remaining(Plan.FREE))
        assertEquals(CheckGate.Result.Allowed(2), gate.tryConsume(Plan.FREE))
    }

    @Test
    fun plusIsUnlimitedAndNeverTouchesTheStore() {
        repeat(50) { assertEquals(CheckGate.Result.Allowed(null), gate.tryConsume(Plan.PLUS)) }
        assertEquals(0, store.writes)
        assertEquals(null, gate.remaining(Plan.PLUS))
    }

    @Test
    fun upgradingMidDayRemovesTheLimit() {
        repeat(3) { gate.tryConsume(Plan.FREE) }
        assertEquals(CheckGate.Result.LimitReached, gate.tryConsume(Plan.FREE))
        assertEquals(CheckGate.Result.Allowed(null), gate.tryConsume(Plan.PLUS))
    }

    @Test
    fun remainingDoesNotConsume() {
        assertEquals(3, gate.remaining(Plan.FREE))
        assertEquals(3, gate.remaining(Plan.FREE))
        assertEquals(0, store.writes)
    }

    @Test
    fun storedUsageContainsOnlyADateAndACount() {
        gate.tryConsume(Plan.FREE)
        val usage = store.stored!!
        assertEquals("2026-11-28", usage.dayKey)
        assertEquals(1, usage.count)
    }

    @Test
    fun defaultPolicyAllowsFiveFreeChecks() {
        assertTrue(QuotaPolicy().freeChecksPerDay == 5)
    }
}
