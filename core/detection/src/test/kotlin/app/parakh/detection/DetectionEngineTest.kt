package app.parakh.detection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DetectionEngineTest {
    private val engine = DetectionEngine()

    private fun scan(text: String, sender: String? = null) = engine.scan(ScanInput(text, sender))

    private fun Verdict.ids() = signals.map { it.id }

    // ---- Things that must be flagged -------------------------------------------------------

    @Test
    fun `bank KYC phishing with lookalike link is high risk`() {
        val v = scan("Dear customer your SBI account will be blocked today. Update your KYC immediately: http://sbi-kyc-update.xyz/login")
        assertEquals(RiskLevel.HIGH, v.risk)
        assertTrue(SignalId.KYC_UPDATE in v.ids())
        assertTrue(SignalId.LOOKALIKE_DOMAIN in v.ids())
        assertTrue(SignalId.URGENCY in v.ids())
        assertTrue(SignalId.MULTIPLE_RED_FLAGS in v.ids())
    }

    @Test
    fun `hindi KYC phishing is high risk`() {
        val v = scan("प्रिय ग्राहक, आपका खाता आज बंद हो जाएगा। तुरंत केवाईसी अपडेट करें: http://sbi-kyc.xyz")
        assertEquals(RiskLevel.HIGH, v.risk)
        assertTrue(SignalId.KYC_UPDATE in v.ids())
        assertTrue(SignalId.URGENCY in v.ids())
    }

    @Test
    fun `digital arrest call script is high risk`() {
        val v = scan("This is CBI. A parcel in your name has narcotics. Digital arrest warrant issued. Call immediately.")
        assertEquals(RiskLevel.HIGH, v.risk)
        assertTrue(SignalId.DIGITAL_ARREST in v.ids())
        assertTrue(SignalId.AUTHORITY_THREAT in v.ids())
    }

    @Test
    fun `asking for UPI PIN to receive money is high risk`() {
        val v = scan("Congratulations! You have won Rs 5000 cashback. Enter your UPI PIN to receive the money.")
        assertEquals(RiskLevel.HIGH, v.risk)
        assertTrue(SignalId.UPI_PIN_TO_RECEIVE in v.ids())
    }

    @Test
    fun `lottery with processing fee is high risk`() {
        val v = scan("You have won lottery of 25 lakh. Pay Rs 5000 processing fee to claim.")
        assertEquals(RiskLevel.HIGH, v.risk)
    }

    @Test
    fun `apk download link is high risk`() {
        val v = scan("Your RTO challan is pending. Download the app: http://challan-info.in/echallan.apk")
        assertEquals(RiskLevel.HIGH, v.risk)
        assertTrue(SignalId.APK_INSTALL in v.ids())
    }

    @Test
    fun `remote access app request is high risk`() {
        val v = scan("Install AnyDesk and share the 9 digit code so our executive can fix your account.")
        assertEquals(RiskLevel.HIGH, v.risk)
        assertTrue(SignalId.REMOTE_ACCESS_APP in v.ids())
    }

    @Test
    fun `asking someone to share their OTP is flagged`() {
        val v = scan("Sir please share your OTP so we can reverse the wrong transfer.")
        assertTrue(SignalId.ASKS_CREDENTIALS in v.ids())
        assertTrue(v.risk >= RiskLevel.MEDIUM)
    }

    @Test
    fun `task job scam on telegram is at least medium`() {
        val v = scan("Part time job! Earn Rs 5000 daily by liking videos. Join our group on Telegram: t.me/xyz123")
        assertTrue(SignalId.JOB_TASK_SCAM in v.ids())
        assertTrue(v.risk >= RiskLevel.MEDIUM)
    }

    @Test
    fun `ambiguous delivery message is medium and asks for a deeper check`() {
        val v = scan("Your package is on hold. Confirm your address: https://bit.ly/3xyz")
        assertEquals(RiskLevel.MEDIUM, v.risk)
        assertTrue(v.needsDeepCheck)
        assertTrue(SignalId.SHORTENED_LINK in v.ids())
    }

    @Test
    fun `lookalike brand domain on its own is at least medium`() {
        val v = scan("Check your balance at https://hdfc-netbanking-login.com")
        assertTrue(SignalId.LOOKALIKE_DOMAIN in v.ids())
        assertTrue(v.risk >= RiskLevel.MEDIUM)
    }

    @Test
    fun `raw IP and punycode links are flagged`() {
        assertTrue(SignalId.RAW_IP_LINK in scan("Login here http://192.168.10.5/bank").ids())
        assertTrue(SignalId.PUNYCODE_LINK in scan("Login here http://xn--sbi-kyc-9ya.com/verify").ids())
    }

    @Test
    fun `mobile number claiming to be a bank is flagged when a sender is known`() {
        val fromMobile = scan("Dear customer your SBI KYC pending, update now", sender = "+91 98765 43210")
        assertTrue(SignalId.SENDER_MISMATCH in fromMobile.ids())
        val fromHeader = scan("Dear customer your SBI KYC pending, update now", sender = "VM-SBIINB")
        assertFalse(SignalId.SENDER_MISMATCH in fromHeader.ids())
    }

    @Test
    fun `zero-width characters do not hide a keyword`() {
        val v = scan("Update your KYC imme​diately or the account will be bl​ocked")
        assertTrue(SignalId.URGENCY in v.ids())
    }

    // ---- Genuine messages that must NOT be flagged -----------------------------------------

    @Test
    fun `genuine bank debit alert with OTP warning is low`() {
        val v = scan(
            "Rs 500.00 debited from A/c XX1234 on 12-Nov-26. If not you, call 1800 1234. Do not share OTP/PIN with anyone. -SBI",
            sender = "VM-SBIINB",
        )
        assertEquals(RiskLevel.LOW, v.risk)
        assertTrue(v.signals.isEmpty(), "unexpected signals: ${v.ids()}")
    }

    @Test
    fun `genuine OTP message is low`() {
        val v = scan("123456 is your OTP for Amazon login. Do not share it with anyone. -Amazon")
        assertEquals(RiskLevel.LOW, v.risk)
    }

    @Test
    fun `genuine amazon marketing link is low`() {
        val v = scan("Flat 50% off on your next order. Shop now https://www.amazon.in/deals")
        assertEquals(RiskLevel.LOW, v.risk)
        assertFalse(SignalId.LOOKALIKE_DOMAIN in v.ids())
    }

    @Test
    fun `delivery OTP to the delivery agent is not a credential request`() {
        val v = scan("Your Amazon order is out for delivery. Please share OTP 4821 with the delivery agent to receive your package.")
        assertFalse(SignalId.ASKS_CREDENTIALS in v.ids())
    }

    @Test
    fun `KYC completed confirmation is not flagged`() {
        val v = scan("Your KYC is updated successfully. Thank you for banking with us.")
        assertFalse(SignalId.KYC_UPDATE in v.ids())
    }

    @Test
    fun `hindi OTP warning is not a credential request`() {
        val v = scan("आपका ओटीपी 482913 है। इसे किसी को न बताएं।")
        assertFalse(SignalId.ASKS_CREDENTIALS in v.ids())
    }

    @Test
    fun `electricity reminder is low`() {
        val v = scan("Your electricity bill of Rs 1,250 is due on 15 Nov. Pay at https://www.tatapower.com. Ignore if already paid.")
        assertEquals(RiskLevel.LOW, v.risk)
    }

    @Test
    fun `government domain that mentions a brand is not a lookalike`() {
        val v = scan("Download your e-Aadhaar at https://myaadhaar.uidai.gov.in")
        assertFalse(SignalId.LOOKALIKE_DOMAIN in v.ids())
    }

    // ---- Engine invariants -----------------------------------------------------------------

    @Test
    fun `empty input is low with no signals`() {
        val v = scan("")
        assertEquals(RiskLevel.LOW, v.risk)
        assertEquals(0, v.score)
        assertFalse(v.needsDeepCheck)
    }

    @Test
    fun `score is capped at 100`() {
        val v = scan("Digital arrest by CBI warrant. Install anydesk. Update your kyc immediately at http://sbi-kyc.xyz/a.apk. Share your otp. You have won lottery, pay processing fee.")
        assertEquals(100, v.score)
    }

    @Test
    fun `only declared signal ids are emitted`() {
        val corpus = listOf(
            "Update your KYC immediately: http://sbi-kyc-update.xyz/login",
            "This is CBI. Digital arrest warrant. Install anydesk",
            "Part time job earn rs 500 daily join telegram t.me/x",
            "Your package is on hold. Confirm your address: https://bit.ly/3xyz http://1.2.3.4/x.apk",
        )
        val emitted = corpus.flatMap { scan(it, sender = "9876543210").ids() }.toSet()
        assertTrue(SignalId.all.containsAll(emitted), "undeclared ids: ${emitted - SignalId.all.toSet()}")
    }

    @Test
    fun `huge input is bounded and does not hang`() {
        val started = System.nanoTime()
        scan("a".repeat(200_000) + " http://" + "b".repeat(5_000) + ".com")
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(elapsedMs < 2_000, "scan took ${elapsedMs}ms")
    }
}
