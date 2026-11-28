package app.parakh.share

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingContentTest {
    @Test
    fun onlyContentUrisAreAccepted() {
        assertTrue(IncomingContent.isAcceptableImageUri("content"))
    }

    @Test
    fun fileAndOtherSchemesAreRefused() {
        assertFalse(IncomingContent.isAcceptableImageUri("file"))
        assertFalse(IncomingContent.isAcceptableImageUri("http"))
        assertFalse(IncomingContent.isAcceptableImageUri("https"))
        assertFalse(IncomingContent.isAcceptableImageUri("android.resource"))
        assertFalse(IncomingContent.isAcceptableImageUri(null))
        assertFalse(IncomingContent.isAcceptableImageUri(""))
    }
}
