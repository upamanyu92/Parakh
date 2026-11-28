package app.parakh.ocr

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device text recognition with ML Kit. Both models are bundled in the app, so recognition
 * works offline and the image is never uploaded. The image is decoded in memory, read, and dropped:
 * it is never written to disk.
 */
class MlKitTextExtractor(context: Context) : ScreenshotTextExtractor {
    private val resolver = context.applicationContext.contentResolver
    private val latin by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val devanagari by lazy { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }

    override suspend fun extract(uri: Uri): TextResult = withContext(Dispatchers.Default) {
        val bitmap = BitmapLoader.load(resolver, uri) ?: return@withContext TextResult.Unreadable
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val latinText = latin.process(image).await().text
            val devanagariText = devanagari.process(image).await().text
            val text = TextChoice.best(latinText, devanagariText).take(MAX_CHARS)
            if (text.isBlank()) TextResult.NoText else TextResult.Found(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Deliberately no message or stack trace in logs: it could echo image content.
            TextResult.Unreadable
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val MAX_CHARS = 4_000
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
