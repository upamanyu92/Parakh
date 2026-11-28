package app.parakh

import android.app.Application
import app.parakh.billing.BillingRepository
import app.parakh.billing.CheckGate
import app.parakh.billing.PrefsEntitlementCache
import app.parakh.billing.PrefsUsageStore
import app.parakh.ocr.MlKitTextExtractor
import app.parakh.ocr.ScreenshotTextExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's long-lived objects, wired by hand. Swap for Hilt/Koin only if this grows painful. */
class AppContainer(application: Application) {
    val checkGate = CheckGate(PrefsUsageStore(application))

    val billing = BillingRepository(
        context = application,
        cache = PrefsEntitlementCache(application),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    )

    val textExtractor: ScreenshotTextExtractor = MlKitTextExtractor(application)
}

class ParakhApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
