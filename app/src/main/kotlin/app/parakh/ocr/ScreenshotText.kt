package app.parakh.ocr

import android.net.Uri

sealed interface TextResult {
    data class Found(val text: String) : TextResult
    data object NoText : TextResult
    data object Unreadable : TextResult
}

/** Turns an image into text. The real implementation runs fully on the device. */
interface ScreenshotTextExtractor {
    suspend fun extract(uri: Uri): TextResult
}

/**
 * Chooses between the Latin and Devanagari recognizer outputs for the same image.
 * If the image contains a meaningful amount of Devanagari we trust the Devanagari reader
 * (it also reads the Latin words around it); otherwise the Latin reader is the better bet.
 * The user always sees the extracted text and can correct it, so this only needs to be a good default.
 */
object TextChoice {
    private const val MIN_DEVANAGARI_LETTERS = 8

    fun best(latin: String, devanagari: String): String {
        val devanagariLetters = devanagari.count(::isDevanagariLetter)
        val allLetters = devanagari.count { it.isLetter() }
        val mostlyDevanagari = devanagariLetters >= MIN_DEVANAGARI_LETTERS && devanagariLetters * 10 >= allLetters
        return when {
            mostlyDevanagari -> devanagari
            latin.length >= devanagari.length -> latin
            else -> devanagari
        }.trim()
    }

    private fun isDevanagariLetter(c: Char): Boolean = c.code in 0x0900..0x097F && c.isLetter()
}
