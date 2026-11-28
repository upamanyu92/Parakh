package app.parakh.detection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RedactorTest {
    @Test
    fun `redacts otp phone and upi id`() {
        val out = Redactor.redact("Your OTP is 482913. Call 9876543210 or pay rahul@oksbi")
        assertFalse("482913" in out)
        assertFalse("9876543210" in out)
        assertFalse("rahul@oksbi" in out)
        assertTrue("[CODE]" in out && "[PHONE]" in out && "[UPI]" in out, out)
    }

    @Test
    fun `redacts a code that comes before the label`() {
        val out = Redactor.redact("123456 is your OTP for login")
        assertEquals("[CODE] is your OTP for login", out)
    }

    @Test
    fun `redacts phone with country code and spaces`() {
        assertEquals("call [PHONE] now", Redactor.redact("call +91 98765 43210 now"))
    }

    @Test
    fun `redacts card number before aadhaar-like grouping`() {
        assertEquals("card [CARD] expires soon", Redactor.redact("card 4111 1111 1111 1111 expires soon"))
    }

    @Test
    fun `redacts 12 digit id numbers`() {
        assertEquals("aadhaar [ID]", Redactor.redact("aadhaar 1234 5678 9012"))
    }

    @Test
    fun `redacts email and PAN`() {
        val out = Redactor.redact("mail me at someone@example.com, PAN ABCDE1234F")
        assertEquals("mail me at [EMAIL], PAN [PAN]", out)
    }

    @Test
    fun `redacts masked account numbers`() {
        assertEquals("debited from A/c [ACCT] today", Redactor.redact("debited from A/c XX1234 today"))
    }

    @Test
    fun `strips url path and query but keeps the host`() {
        assertEquals("open https://example.com/[link] now", Redactor.redact("open https://example.com/a/b?token=secret123 now"))
        assertEquals("open https://example.com now", Redactor.redact("open https://example.com now"))
    }

    @Test
    fun `is idempotent`() {
        val once = Redactor.redact("OTP 482913 call 9876543210 pay rahul@oksbi https://x.com/a?b=1 A/c XX1234")
        assertEquals(once, Redactor.redact(once))
    }

    @Test
    fun `leaves ordinary text alone`() {
        val text = "Your package will arrive tomorrow between 2 and 4 pm."
        assertEquals(text, Redactor.redact(text))
    }
}
