package app.parakh.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class TextChoiceTest {
    @Test
    fun englishImageUsesTheLatinReader() {
        val latin = "Your account will be blocked. Update KYC now."
        assertEquals(latin, TextChoice.best(latin, "xx"))
    }

    @Test
    fun hindiImageUsesTheDevanagariReader() {
        val devanagari = "प्रिय ग्राहक आपका खाता बंद हो जाएगा तुरंत केवाईसी अपडेट करें"
        assertEquals(devanagari, TextChoice.best("ID", devanagari))
    }

    @Test
    fun aFewStrayDevanagariCharactersDoNotSwitchReaders() {
        val latin = "Pay Rs 5000 processing fee to claim your lottery prize today"
        val devanagari = "क ख Pay Rs 5000"
        assertEquals(latin, TextChoice.best(latin, devanagari))
    }

    @Test
    fun emptyOutputsGiveAnEmptyString() {
        assertEquals("", TextChoice.best("", ""))
        assertEquals("", TextChoice.best("   ", "\n"))
    }

    @Test
    fun resultIsTrimmed() {
        assertEquals("hello", TextChoice.best("  hello \n", ""))
    }
}

class BitmapLoaderTest {
    @Test
    fun normalPhoneScreenshotIsNotDownsampled() {
        assertEquals(1, BitmapLoader.sampleSizeFor(1080, 2400, BitmapLoader.MAX_DIMENSION))
    }

    @Test
    fun bigPhotoIsHalvedUntilItFits() {
        assertEquals(2, BitmapLoader.sampleSizeFor(4000, 3000, BitmapLoader.MAX_DIMENSION))
        assertEquals(4, BitmapLoader.sampleSizeFor(12000, 9000, BitmapLoader.MAX_DIMENSION))
    }

    @Test
    fun hugeImageIsBounded() {
        val sample = BitmapLoader.sampleSizeFor(40_000, 30_000, BitmapLoader.MAX_DIMENSION)
        assert(40_000 / sample <= BitmapLoader.MAX_DIMENSION)
    }

    @Test
    fun tallPanoramaUsesTheLongSide() {
        assertEquals(2, BitmapLoader.sampleSizeFor(500, 6000, BitmapLoader.MAX_DIMENSION))
    }
}
