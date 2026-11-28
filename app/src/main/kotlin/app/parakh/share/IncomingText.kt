package app.parakh.share

/** Limits and cleanup for text that arrives from outside (share, paste, OCR). */
object IncomingText {
    const val MAX_CHARS = 4_000

    /** Trim, cap the length, and turn "nothing useful" into null. */
    fun sanitize(raw: CharSequence?): String? =
        raw?.toString()?.trim()?.take(MAX_CHARS)?.takeIf { it.isNotEmpty() }
}
