package app.parakh.detection

/** How worried the user should be. Deliberately not "safe": we can only say we found no red flags. */
enum class RiskLevel { LOW, MEDIUM, HIGH }

/** Where the text came from. Used for analytics-free routing and, later, per-source thresholds. */
enum class InputSource { PASTE, SHARE, PROCESS_TEXT, SCREENSHOT, SMS, NOTIFICATION }

data class ScanInput(
    val text: String,
    /** Sender header or number, when the channel provides one (SMS, notifications). Null for paste/share. */
    val sender: String? = null,
    val source: InputSource = InputSource.PASTE,
)

enum class SignalCategory { PRESSURE, IMPERSONATION, MONEY, CREDENTIALS, INSTALL, LINK, COMBINED }

/**
 * One red flag. [id] is a stable key: the app maps it to a localized explanation and the
 * backend can log it without ever touching message text. Never put message content in here.
 */
data class Signal(val id: String, val category: SignalCategory, val weight: Int)

data class Verdict(
    val risk: RiskLevel,
    /** 0..100, higher is riskier. For ranking and thresholds, not for display. */
    val score: Int,
    /** Strongest first. */
    val signals: List<Signal>,
    /** True when the on-device result is inconclusive and a (consented, redacted) server check would help. */
    val needsDeepCheck: Boolean,
)

/** Stable signal ids. Every id the engine can emit must be listed in [all] (a test enforces it). */
object SignalId {
    const val URGENCY = "urgency"
    const val KYC_UPDATE = "kyc_update"
    const val PRIZE_REWARD = "prize_reward"
    const val ASKS_CREDENTIALS = "asks_credentials"
    const val UPI_PIN_TO_RECEIVE = "upi_pin_to_receive"
    const val APK_INSTALL = "apk_install"
    const val REMOTE_ACCESS_APP = "remote_access_app"
    const val AUTHORITY_THREAT = "authority_threat"
    const val DIGITAL_ARREST = "digital_arrest"
    const val UPFRONT_FEE = "upfront_fee"
    const val JOB_TASK_SCAM = "job_task_scam"
    const val DELIVERY_PRETEXT = "delivery_pretext"
    const val LOOKALIKE_DOMAIN = "lookalike_domain"
    const val SHORTENED_LINK = "shortened_link"
    const val RAW_IP_LINK = "raw_ip_link"
    const val RISKY_TLD = "risky_tld"
    const val PUNYCODE_LINK = "punycode_link"
    const val SENDER_MISMATCH = "sender_mismatch"
    const val MULTIPLE_RED_FLAGS = "multiple_red_flags"

    val all: List<String> = listOf(
        URGENCY, KYC_UPDATE, PRIZE_REWARD, ASKS_CREDENTIALS, UPI_PIN_TO_RECEIVE, APK_INSTALL,
        REMOTE_ACCESS_APP, AUTHORITY_THREAT, DIGITAL_ARREST, UPFRONT_FEE, JOB_TASK_SCAM,
        DELIVERY_PRETEXT, LOOKALIKE_DOMAIN, SHORTENED_LINK, RAW_IP_LINK, RISKY_TLD,
        PUNYCODE_LINK, SENDER_MISMATCH, MULTIPLE_RED_FLAGS,
    )
}
