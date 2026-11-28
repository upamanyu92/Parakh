package app.parakh.ui

import androidx.annotation.StringRes
import app.parakh.R
import app.parakh.detection.SignalId

/**
 * Maps a stable signal id from the detection core to a localized, plain-language reason.
 * A unit test fails if a signal id has no string, so adding a rule forces adding its text
 * (and its Hindi translation in values-hi).
 */
@StringRes
fun signalExplanationRes(id: String): Int? = when (id) {
    SignalId.URGENCY -> R.string.signal_urgency
    SignalId.KYC_UPDATE -> R.string.signal_kyc_update
    SignalId.PRIZE_REWARD -> R.string.signal_prize_reward
    SignalId.ASKS_CREDENTIALS -> R.string.signal_asks_credentials
    SignalId.UPI_PIN_TO_RECEIVE -> R.string.signal_upi_pin_to_receive
    SignalId.APK_INSTALL -> R.string.signal_apk_install
    SignalId.REMOTE_ACCESS_APP -> R.string.signal_remote_access_app
    SignalId.AUTHORITY_THREAT -> R.string.signal_authority_threat
    SignalId.DIGITAL_ARREST -> R.string.signal_digital_arrest
    SignalId.UPFRONT_FEE -> R.string.signal_upfront_fee
    SignalId.JOB_TASK_SCAM -> R.string.signal_job_task_scam
    SignalId.DELIVERY_PRETEXT -> R.string.signal_delivery_pretext
    SignalId.LOOKALIKE_DOMAIN -> R.string.signal_lookalike_domain
    SignalId.SHORTENED_LINK -> R.string.signal_shortened_link
    SignalId.RAW_IP_LINK -> R.string.signal_raw_ip_link
    SignalId.RISKY_TLD -> R.string.signal_risky_tld
    SignalId.PUNYCODE_LINK -> R.string.signal_punycode_link
    SignalId.SENDER_MISMATCH -> R.string.signal_sender_mismatch
    SignalId.MULTIPLE_RED_FLAGS -> R.string.signal_multiple_red_flags
    else -> null
}
