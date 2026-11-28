package app.parakh.ocr

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.parakh.share.IncomingContent

/**
 * Decodes an image from another app safely. The Uri is untrusted input: only `content://` Uris are
 * read, the image is sized before it is decoded, and huge images are downsampled so a hostile or
 * accidental 100-megapixel file cannot exhaust memory.
 */
object BitmapLoader {
    /** Long side limit. Phone screenshots (about 1080x2400) pass untouched, which keeps small text readable. */
    const val MAX_DIMENSION = 3072

    fun load(resolver: ContentResolver, uri: Uri): Bitmap? {
        if (!IncomingContent.isAcceptableImageUri(uri.scheme)) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    /** Smallest power-of-two divisor that brings the longer side to at most [maxDimension]. */
    fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
        var sample = 1
        var longSide = maxOf(width, height)
        while (longSide > maxDimension) {
            sample *= 2
            longSide /= 2
        }
        return sample
    }
}
