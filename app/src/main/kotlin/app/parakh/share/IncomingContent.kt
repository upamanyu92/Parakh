package app.parakh.share

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** What another app handed us: some text, or an image to read the text from. */
sealed interface IncomingContent {
    data class Text(val text: String) : IncomingContent
    data class Image(val uri: Uri) : IncomingContent

    companion object {
        /**
         * Reads a share / "process text" intent. Intents come from other apps, so everything in
         * them is untrusted: failures to read extras are treated as "nothing usable".
         */
        fun from(intent: Intent?): IncomingContent? {
            intent ?: return null
            return runCatching {
                when (intent.action) {
                    Intent.ACTION_SEND -> fromSend(intent)
                    Intent.ACTION_PROCESS_TEXT ->
                        IncomingText.sanitize(intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))?.let(::Text)
                    else -> null
                }
            }.getOrNull()
        }

        /** Only `content://` Uris are read. `file://` and anything else is refused. */
        fun isAcceptableImageUri(scheme: String?): Boolean = scheme == "content"

        private fun fromSend(intent: Intent): IncomingContent? {
            val type = intent.type.orEmpty()
            return when {
                type.startsWith("image/") ->
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                        ?.takeIf { isAcceptableImageUri(it.scheme) }
                        ?.let(::Image)
                type.startsWith("text/") ->
                    IncomingText.sanitize(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))?.let(::Text)
                else -> null
            }
        }
    }
}
