package app.parakh.detection

/**
 * Runs the rules over one message and turns the signals into a [Verdict].
 *
 * Pure and synchronous: no I/O, no clock, no randomness. Input is capped at [MAX_SCAN_CHARS]
 * so the worst-case cost is bounded no matter what a user pastes.
 */
class DetectionEngine(
    private val rules: List<Rule> = DefaultRules.all,
    private val thresholds: Thresholds = Thresholds(),
) {
    data class Thresholds(
        val medium: Int = 25,
        val high: Int = 55,
        /** Scores from here up to (excluding) [high] are inconclusive and worth a deeper check. */
        val deepCheckFrom: Int = 15,
    )

    fun scan(input: ScanInput): Verdict {
        val text = TextNormalizer.normalize(input.text.take(MAX_SCAN_CHARS))
        val context = ScanContext(input, text, Links.extract(text))

        val found = rules.flatMap { it.evaluate(context) }.distinctBy { it.id }
        val distinctCategories = found.map { it.category }.toSet()
        val signals = if (distinctCategories.size >= 3) {
            found + Signal(SignalId.MULTIPLE_RED_FLAGS, SignalCategory.COMBINED, weight = 10)
        } else {
            found
        }

        val score = signals.sumOf { it.weight }.coerceAtMost(100)
        val risk = when {
            score >= thresholds.high -> RiskLevel.HIGH
            score >= thresholds.medium -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }
        return Verdict(
            risk = risk,
            score = score,
            signals = signals.sortedByDescending { it.weight },
            needsDeepCheck = score >= thresholds.deepCheckFrom && risk != RiskLevel.HIGH,
        )
    }

    companion object {
        const val MAX_SCAN_CHARS = 4_000
    }
}
