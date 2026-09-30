package mx.tec.a01739511.aprendizajevial.core.performance

import java.io.File

/** Persists one validated D4 execution summary as a reproducible JSON artifact. */
class JsonDiagnosticExecutionReportSink(
    private val directory: File,
    private val filePrefix: String = "d4-summary"
) {
    init {
        require(filePrefix.isNotBlank()) { "filePrefix must not be blank." }
    }

    fun write(summary: DiagnosticExecutionSummary) {
        require(directory.mkdirs() || directory.isDirectory) {
            "Unable to create diagnostic directory: ${directory.absolutePath}"
        }
        val safeExecutionId = summary.manifest.executionId
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        File(directory, "$filePrefix-$safeExecutionId.json").bufferedWriter().use { writer ->
            writer.appendLine("{")
            writer.appendLine("  \"executionId\": \"${summary.manifest.executionId.jsonEscaped()}\",")
            writer.appendLine("  \"executionMode\": \"${summary.manifest.executionMode}\",")
            writer.appendLine("  \"generatedAtNanos\": ${summary.generatedAtNanos},")
            writer.appendLine("  \"validation\": {")
            writer.appendLine("    \"status\": \"${summary.validation.status}\",")
            writer.appendLine("    \"isValid\": ${summary.validation.isValid},")
            writer.appendLine("    \"errors\": [")
            summary.validation.errors.forEachIndexed { index, error ->
                writer.append("      \"${error.jsonEscaped()}\"")
                if (index < summary.validation.errors.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("    ],")
            writer.appendLine("    \"inconclusiveReasons\": [")
            summary.validation.inconclusiveReasons.forEachIndexed { index, reason ->
                writer.append("      \"${reason.jsonEscaped()}\"")
                if (index < summary.validation.inconclusiveReasons.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("    ]")
            writer.appendLine("  },")
            writer.appendLine("  \"expectedScenarios\": [")
            summary.manifest.expectedScenarios.forEachIndexed { index, expectation ->
                writer.appendLine("    {")
                writer.appendLine("      \"scenario\": \"${expectation.scenario.jsonEscaped()}\",")
                writer.appendLine("      \"expectedRuns\": ${expectation.expectedRuns},")
                writer.appendLine("      \"minimumSamplesPerRun\": ${expectation.minimumSamplesPerRun},")
                writeStringArray(writer, "requiredPhases", expectation.requiredPhases, "      ")
                writer.appendLine(",")
                writeStringArray(writer, "associatedTraceNames", expectation.associatedTraceNames, "      ")
                writer.appendLine()
                writer.append("    }")
                if (index < summary.manifest.expectedScenarios.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("  ],")
            writer.appendLine("  \"runs\": [")
            summary.runs.forEachIndexed { index, run ->
                writer.appendLine("    {")
                writer.appendLine("      \"runId\": \"${run.metadata.runId.jsonEscaped()}\",")
                writer.appendLine("      \"scenario\": \"${run.metadata.scenario.jsonEscaped()}\",")
                writer.appendLine("      \"executionMode\": \"${run.metadata.executionMode}\",")
                writer.appendLine("      \"apkVersion\": \"${run.metadata.apkVersion.jsonEscaped()}\",")
                writer.appendLine("      \"deviceModel\": \"${run.metadata.deviceModel.jsonEscaped()}\",")
                writer.appendLine("      \"apiLevel\": ${run.metadata.apiLevel},")
                writer.appendLine("      \"orientation\": \"${run.metadata.orientation.jsonEscaped()}\",")
                writer.appendLine("      \"refreshRateHz\": ${run.metadata.refreshRateHz},")
                writer.appendLine("      \"cacheState\": \"${run.metadata.cacheState}\",")
                writer.appendLine("      \"sampleCount\": ${run.sampleCount},")
                writer.appendLine("      \"discardedSampleCount\": ${run.discardedSampleCount},")
                writer.appendLine("      \"missingFrameTimingCount\": ${run.missingFrameTimingCount},")
                writer.appendLine("      \"framesOverBudgetCount\": ${run.framesOverBudgetCount},")
                writePercentiles(writer, "frameDurationCpuNanos", run.frameDurationCpuNanos)
                writer.appendLine(",")
                writePercentiles(writer, "frameOverrunNanos", run.frameOverrunNanos)
                writer.appendLine(",")
                writeStringArray(writer, "associatedTraceNames", run.associatedTraceNames, "      ")
                writer.appendLine()
                writer.append("    }")
                if (index < summary.runs.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("  ]")
            writer.appendLine("}")
        }
    }

    private fun writeStringArray(
        writer: Appendable,
        name: String,
        values: Iterable<String>,
        indent: String
    ) {
        writer.appendLine("$indent\"$name\": [")
        val sortedValues = values.toList().sorted()
        sortedValues.forEachIndexed { index, value ->
            writer.append("$indent  \"${value.jsonEscaped()}\"")
            if (index < sortedValues.lastIndex) writer.append(',')
            writer.append("\n")
        }
        writer.append("$indent]")
    }

    private fun writePercentiles(
        writer: Appendable,
        name: String,
        values: DiagnosticFramePercentiles
    ) {
        writer.appendLine("      \"$name\": {")
        writer.appendLine("        \"p50Nanos\": ${values.p50Nanos ?: "null"},")
        writer.appendLine("        \"p90Nanos\": ${values.p90Nanos ?: "null"},")
        writer.appendLine("        \"p95Nanos\": ${values.p95Nanos ?: "null"},")
        writer.appendLine("        \"p99Nanos\": ${values.p99Nanos ?: "null"},")
        writer.append("        \"maxNanos\": ${values.maxNanos ?: "null"}\n      }")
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
