package app.parakh.share

import android.content.Intent

/**
 * Pulls text out of an incoming share / "process text" intent.
 * Intents come from other apps, so treat everything in them as untrusted input.
 */
object IncomingText {
    const val MAX_CHARS = 4_000

    fun from(intent: Intent?): String? {
        intent ?: return null
        val raw: CharSequence? = runCatching {
            when (intent.action) {
                Intent.ACTION_SEND ->
                    if (intent.type?.startsWith("text/") == true) intent.getCharSequenceExtra(Intent.EXTRA_TEXT) else null
                Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                else -> null
            }
        }.getOrNull()
        return sanitize(raw)
    }

    /** Trim, cap the length, and turn "nothing useful" into null. */
    fun sanitize(raw: CharSequence?): String? =
        raw?.toString()?.trim()?.take(MAX_CHARS)?.takeIf { it.isNotEmpty() }
}
