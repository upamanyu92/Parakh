package app.parakh.detection

/**
 * Strips personal data from message text before it can leave the device.
 *
 * Rule of the product: nothing is uploaded without the user's consent, and what is uploaded
 * is only ever the redacted text. The backend runs this again on whatever it receives.
 *
 * Known limit: names and free-text addresses cannot be found with patterns. Show the user the
 * redacted preview and let them edit it before sending.
 */
object Redactor {
    private val URL = Regex("""(?i)\b(https?://[^\s/?#]+)([/?#]\S*)?""")
    private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+""")
    private val UPI_ID = Regex("""[A-Za-z0-9._-]{2,}@[A-Za-z]{2,}\b""")
    private val PAN = Regex("""(?i)\b[A-Z]{5}[0-9]{4}[A-Z]\b""")
    private val CARD = Regex("""\b(?:\d[ -]?){12,18}\d\b""")
    private val AADHAAR = Regex("""\b\d{4}\s?\d{4}\s?\d{4}\b""")
    private val PHONE = Regex("""(?<!\d)(?:\+?91[\s-]?)?[6-9]\d{4}[\s-]?\d{5}(?!\d)""")
    private val CODE_AFTER_LABEL = Regex("""(?i)\b(otp|pin|cvv|code|password|passcode)\b([^\d]{0,25})(\d{3,8})\b""")
    private val CODE_BEFORE_LABEL = Regex("""(?i)\b\d{4,8}\b(?=[^.]{0,20}\b(?:otp|code|pin)\b)""")
    private val MASKED_ACCOUNT = Regex("""(?i)\b(?:x{2,}|\*{2,})\s?\d{2,6}\b""")
    private val LONG_NUMBER = Regex("""(?<!\d)\d{9,18}(?!\d)""")

    fun redact(text: String): String {
        var out = text
        out = URL.replace(out) { m -> m.groupValues[1] + if (m.groups[2] != null) "/[link]" else "" }
        out = EMAIL.replace(out, "[EMAIL]")
        out = UPI_ID.replace(out, "[UPI]")
        out = PAN.replace(out, "[PAN]")
        out = CARD.replace(out, "[CARD]")
        out = AADHAAR.replace(out, "[ID]")
        out = PHONE.replace(out, "[PHONE]")
        out = CODE_AFTER_LABEL.replace(out) { m -> m.groupValues[1] + m.groupValues[2] + "[CODE]" }
        out = CODE_BEFORE_LABEL.replace(out, "[CODE]")
        out = MASKED_ACCOUNT.replace(out, "[ACCT]")
        out = LONG_NUMBER.replace(out, "[NUM]")
        return out
    }
}
