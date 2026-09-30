package mx.tec.a01739511.aprendizajevial.core.performance

/** Public validation result for one pattern evidence report. */
data class PatternEvidenceValidationResult(
    val status: DiagnosticValidationStatus,
    val inconclusiveReasons: List<String> = emptyList()
)

/** Classifies whether a pattern report contains observable phase evidence. */
object PatternEvidenceValidator {
    private const val PHASE_ADVANCEMENT_EPSILON = 0.0001f

    fun validate(report: PatternDiagnosticReport): PatternEvidenceValidationResult {
        if (report.samples.isEmpty()) {
            return inconclusive("No pattern phase samples were observed.")
        }

        if (report.samples.none { it.animationEnabled }) {
            return inconclusive("Pattern animation was disabled for every observed sample.")
        }

        if (!hasPhaseAdvancement(report.samples)) {
            return inconclusive("Pattern phase did not advance between observed samples.")
        }

        return PatternEvidenceValidationResult(DiagnosticValidationStatus.VALID)
    }

    private fun inconclusive(reason: String) = PatternEvidenceValidationResult(
        status = DiagnosticValidationStatus.INCONCLUSIVE,
        inconclusiveReasons = listOf(reason)
    )

    private fun hasPhaseAdvancement(samples: List<PatternPhaseSample>): Boolean =
        samples.zipWithNext().any { (previous, current) ->
            kotlin.math.abs(current.phaseTiles - previous.phaseTiles) > PHASE_ADVANCEMENT_EPSILON
        }
}
