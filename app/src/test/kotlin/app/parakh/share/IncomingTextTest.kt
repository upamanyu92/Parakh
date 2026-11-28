package app.parakh.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingTextTest {
    @Test
    fun trimsWhitespace() {
        assertEquals("hello", IncomingText.sanitize("  hello \n"))
    }

    @Test
    fun blankAndNullBecomeNull() {
        assertNull(IncomingText.sanitize(null))
        assertNull(IncomingText.sanitize("   \n\t "))
    }

    @Test
    fun capsLength() {
        val result = IncomingText.sanitize("a".repeat(IncomingText.MAX_CHARS + 500))
        assertEquals(IncomingText.MAX_CHARS, result?.length)
    }
}
