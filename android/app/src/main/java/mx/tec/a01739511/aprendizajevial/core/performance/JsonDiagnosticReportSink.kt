package mx.tec.a01739511.aprendizajevial.core.performance

import java.io.File

/** Version of the raw diagnostic JSON contract consumed by baseline tooling. */
object DiagnosticReportSchema {
    const val VERSION = 1
}

/** Writes one complete raw report per file for automated connected-test recovery. */
class JsonDiagnosticReportSink(
    private val directory: File,
    private val filePrefix: String = "d1-navigation"
) : DiagnosticReportSink {
    init {
        require(filePrefix.isNotBlank()) { "filePrefix must not be blank." }
    }

    override fun write(report: DiagnosticRunReport) {
        require(directory.mkdirs() || directory.isDirectory) {
            "Unable to create diagnostic directory: ${directory.absolutePath}"
        }
        val safeRunId = report.metadata.runId
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(directory, "$filePrefix-$safeRunId.json")
        file.bufferedWriter().use { writer ->
            writer.appendLine("{")
            writer.appendLine("  \"schemaVersion\": ${DiagnosticReportSchema.VERSION},")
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
            writer.appendLine("  \"discardedSampleCount\": ${report.discardedSampleCount},")
            writer.appendLine("  \"samples\": [")
            report.samples.forEachIndexed { index, sample ->
                writer.append("    {")
                writer.append("\"iteration\": ${sample.iteration}, ")
                writer.append("\"phase\": \"${sample.phase.jsonEscaped()}\", ")
                writer.append("\"startedAtNanos\": ${sample.startedAtNanos}, ")
                writer.append("\"endedAtNanos\": ${sample.endedAtNanos}, ")
                writer.append("\"frameOverrunNanos\": ${sample.frameOverrunNanos ?: "null"}, ")
                writer.append("\"frameDurationCpuNanos\": ${sample.frameDurationCpuNanos ?: "null"}")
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
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(character)
            }
        }
    }
}
