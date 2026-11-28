package app.parakh.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Official Indian channels for reporting fraud. Opening them needs no permission. */
object ReportTargets {
    /** Sanchar Saathi "Chakshu": report suspected fraud calls, SMS and WhatsApp messages. */
    const val CHAKSHU_URL = "https://sancharsaathi.gov.in/sfc/"

    /** National Cyber Crime Reporting Portal: for fraud that has already happened. */
    const val CYBERCRIME_URL = "https://cybercrime.gov.in"

    /** National cyber crime helpline: call immediately if money was lost. */
    const val HELPLINE_NUMBER = "1930"
}

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No browser installed: nothing sensible to do.
    }
}

/** Opens the dialer pre-filled. The user presses call; no CALL_PHONE permission is needed. */
fun Context.dial(number: String) {
    try {
        startActivity(Intent(Intent.ACTION_DIAL, "tel:$number".toUri()))
    } catch (_: ActivityNotFoundException) {
        // No dialer (tablet): nothing sensible to do.
    }
}
