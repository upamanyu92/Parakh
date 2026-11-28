package app.parakh.detection

import java.text.Normalizer
import java.util.Locale

/**
 * Canonical form every rule matches against: NFKC, no zero-width characters (a common evasion
 * trick), lower-case, single spaces. Devanagari is unaffected by lower-casing but NFKC does
 * rewrite some letters (e.g. nukta forms), so keyword lists are normalized the same way.
 */
internal object TextNormalizer {
    private val ZERO_WIDTH = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\uFEFF]")
    private val WHITESPACE = Regex("\\s+")

    fun normalize(raw: String): String =
        Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace(ZERO_WIDTH, "")
            .lowercase(Locale.ROOT)
            .replace(WHITESPACE, " ")
            .trim()
}

/**
 * A set of keywords/phrases. ASCII phrases match on word boundaries (so "pan" does not hit
 * "company"); phrases containing other scripts (Hindi) match as substrings because `\b` is
 * unreliable around combining marks.
 */
internal class PhraseSet(phrases: List<String>) {
    private val matchers: List<(String) -> Boolean> = phrases.map { build(TextNormalizer.normalize(it)) }

    fun matches(text: String): Boolean = matchers.any { it(text) }

    private companion object {
        fun build(phrase: String): (String) -> Boolean =
            if (phrase.all { it.code < 128 }) {
                val body = phrase.split(' ').joinToString("\\s+") { Regex.escape(it) }
                val regex = Regex("(?<![a-z0-9])$body(?![a-z0-9])")
                regex::containsMatchIn
            } else {
                { text -> phrase in text }
            }
    }
}

/**
 * True when a negation ("do not share", "never", Hindi "मत"/"कभी") or a known-legitimate recipient
 * ("delivery agent") sits right around a match. Stops genuine bank warnings such as
 * "Do not share your OTP" from being flagged as OTP requests.
 */
internal fun hasSafeContext(text: String, match: MatchResult, window: Int = 35): Boolean {
    val start = (match.range.first - window).coerceAtLeast(0)
    val end = (match.range.last + 1 + window).coerceAtMost(text.length)
    val around = text.substring(start, end)
    return SAFE_CONTEXT.any { it in around }
}

private val SAFE_CONTEXT = listOf(
    "do not", "don't", "dont", "never", "no one", "not to", "should not",
    "delivery agent", "delivery partner", "delivery executive",
    "मत ", "कभी", "नहीं", " न ",
)
