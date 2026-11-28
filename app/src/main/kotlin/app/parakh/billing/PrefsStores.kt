package app.parakh.billing

import android.content.Context
import androidx.core.content.edit

/** SharedPreferences-backed daily counter. Stores a date and a number, nothing else. */
class PrefsUsageStore(context: Context) : UsageStore {
    private val prefs = context.applicationContext.getSharedPreferences("parakh_usage", Context.MODE_PRIVATE)

    override fun read(): DailyUsage? {
        val day = prefs.getString(KEY_DAY, null) ?: return null
        return DailyUsage(day, prefs.getInt(KEY_COUNT, 0))
    }

    override fun write(usage: DailyUsage) {
        prefs.edit { putString(KEY_DAY, usage.dayKey).putInt(KEY_COUNT, usage.count) }
    }

    private companion object {
        const val KEY_DAY = "day"
        const val KEY_COUNT = "count"
    }
}

/** Last plan Google Play confirmed. A rooted device could edit it; server verification closes that gap later. */
class PrefsEntitlementCache(context: Context) : EntitlementCache {
    private val prefs = context.applicationContext.getSharedPreferences("parakh_entitlement", Context.MODE_PRIVATE)

    override fun read(): CachedEntitlement? {
        val plan = prefs.getString(KEY_PLAN, null)?.let { runCatching { Plan.valueOf(it) }.getOrNull() } ?: return null
        return CachedEntitlement(plan, prefs.getLong(KEY_VERIFIED_AT, 0L))
    }

    override fun write(value: CachedEntitlement) {
        prefs.edit { putString(KEY_PLAN, value.plan.name).putLong(KEY_VERIFIED_AT, value.verifiedAtMillis) }
    }

    private companion object {
        const val KEY_PLAN = "plan"
        const val KEY_VERIFIED_AT = "verified_at"
    }
}
