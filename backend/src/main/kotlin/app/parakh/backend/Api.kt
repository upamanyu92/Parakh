package app.parakh.backend

import kotlinx.serialization.Serializable

/**
 * What the app sends for a "deep check". The text MUST already be redacted by the client,
 * and the server redacts again anyway: never trust the client with privacy.
 */
@Serializable
data class ClassifyRequest(
    val text: String,
    val sender: String? = null,
    /** BCP-47 tag such as "hi-IN"; lets a future LLM step answer in the user's language. */
    val locale: String? = null,
    /** Signal ids the on-device rules already found. Ids only, never message text. */
    val localSignals: List<String> = emptyList(),
)

@Serializable
data class ClassifyResponse(
    /** LOW, MEDIUM or HIGH. */
    val risk: String,
    val score: Int,
    val signals: List<String>,
    /** Which classifier produced this, e.g. "rules-v1". Lets clients and dashboards compare engines. */
    val engine: String,
)

@Serializable
data class HealthResponse(val status: String)

@Serializable
data class ErrorResponse(val error: String)

const val MAX_TEXT_CHARS = 4_000
