package app.parakh.backend

import app.parakh.detection.DetectionEngine
import app.parakh.detection.Redactor
import app.parakh.detection.ScanInput

/**
 * The seam for the "small AI step". Today there is one implementation, [RulesClassifier].
 * Phase 2 adds an LLM-backed implementation behind the same interface, called only for
 * inconclusive messages (Verdict.needsDeepCheck) and only with redacted text.
 */
fun interface Classifier {
    suspend fun classify(request: ClassifyRequest): ClassifyResponse
}

class RulesClassifier(private val engine: DetectionEngine = DetectionEngine()) : Classifier {
    override suspend fun classify(request: ClassifyRequest): ClassifyResponse {
        val safeText = Redactor.redact(request.text)
        val verdict = engine.scan(ScanInput(text = safeText, sender = request.sender))
        return ClassifyResponse(
            risk = verdict.risk.name,
            score = verdict.score,
            signals = (verdict.signals.map { it.id } + request.localSignals).distinct(),
            engine = ENGINE_ID,
        )
    }

    private companion object {
        const val ENGINE_ID = "rules-v1"
    }
}
