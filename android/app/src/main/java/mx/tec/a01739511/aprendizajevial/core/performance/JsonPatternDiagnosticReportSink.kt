package mx.tec.a01739511.aprendizajevial.core.performance

import java.io.File

/** Writes one complete pattern-continuity report per file. */
class JsonPatternDiagnosticReportSink(
    private val directory: File,
    private val filePrefix: String = "d3-pattern"
) : PatternDiagnosticReportSink {
    init {
        require(filePrefix.isNotBlank()) { "filePrefix must not be blank." }
    }

    override fun write(report: PatternDiagnosticReport) {
        require(directory.mkdirs() || directory.isDirectory) {
            "Unable to create diagnostic directory: ${directory.absolutePath}"
        }
        val validation = PatternEvidenceValidator.validate(report)
        val safeRunId = report.metadata.runId
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(directory, "$filePrefix-$safeRunId.json")
        file.bufferedWriter().use { writer ->
            writer.appendLine("{")
            writer.appendLine("  \"metadata\": {")
            writer.appendLine("    \"runId\": \"${report.metadata.runId.jsonEscaped()}\",")
            writer.appendLine("    \"scenario\": \"${report.metadata.scenario.jsonEscaped()}\",")
            writer.appendLine("    \"apkVersion\": \"${report.metadata.apkVersion.jsonEscaped()}\",")
            writer.appendLine("    \"deviceModel\": \"${report.metadata.deviceModel.jsonEscaped()}\",")
            writer.appendLine("    \"apiLevel\": ${report.metadata.apiLevel},")
            writer.appendLine("    \"orientation\": \"${report.metadata.orientation.jsonEscaped()}\",")
            writer.appendLine("    \"refreshRateHz\": ${report.metadata.refreshRateHz},")
            writer.appendLine("    \"warmupIterations\": ${report.metadata.warmupIterations},")
            writer.appendLine("    \"measuredIterations\": ${report.metadata.measuredIterations},")
            writer.appendLine("    \"executionMode\": \"${report.metadata.executionMode}\",")
            writer.appendLine("    \"cacheState\": \"${report.metadata.cacheState}\"")
            writer.appendLine("  },")
            writer.appendLine("  \"validation\": {")
            writer.appendLine("    \"status\": \"${validation.status}\",")
            writer.appendLine("    \"inconclusiveReasons\": [")
            validation.inconclusiveReasons.forEachIndexed { index, reason ->
                writer.append("      \"${reason.jsonEscaped()}\"")
                if (index < validation.inconclusiveReasons.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("    ]")
            writer.appendLine("  },")
            writer.appendLine("  \"samples\": [")
            report.samples.forEachIndexed { index, sample ->
                writer.append("    {")
                writer.append("\"screen\": \"${sample.screen.jsonEscaped()}\", ")
                writer.append("\"phaseTiles\": ${sample.phaseTiles}, ")
                writer.append("\"animationEnabled\": ${sample.animationEnabled}, ")
                writer.append("\"observedAtNanos\": ${sample.observedAtNanos}")
                writer.append("}")
                if (index < report.samples.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("  ]")
            writer.appendLine("}")
        }
    }

    private fun String.jsonEscaped(): String = buildString(length + 8) {
        for (character in this@jsonEscaped) {
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                in '\u0000'..'\u001F' -> append("\\u%04x".format(character.code))
                else -> append(character)
            }
        }
    }
}
