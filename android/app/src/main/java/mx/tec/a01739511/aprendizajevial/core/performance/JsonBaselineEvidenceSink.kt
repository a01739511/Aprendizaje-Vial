package mx.tec.a01739511.aprendizajevial.core.performance

import java.io.File

object BaselineEvidenceSchema {
    const val VERSION = 1
}

/** Writes one self-describing baseline record for later comparison. */
class JsonBaselineEvidenceSink(
    private val directory: File
) {
    fun write(
        runId: String,
        evidence: BaselineEvidence,
        acceptance: BaselineAcceptanceResult,
        captureFiles: Map<BaselineCaptureKind, String> = emptyMap()
    ): File {
        require(runId.isNotBlank()) { "runId must not be blank." }
        require(directory.mkdirs() || directory.isDirectory) {
            "Unable to create baseline directory: ${directory.absolutePath}"
        }

        val safeRunId = runId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val output = File(directory, "baseline-$safeRunId.json")
        output.bufferedWriter().use { writer ->
            writer.appendLine("{")
            writer.appendLine("  \"schemaVersion\": ${BaselineEvidenceSchema.VERSION},")
            writer.appendLine("  \"runId\": \"${runId.jsonEscaped()}\",")
            writer.appendLine("  \"deviceProfile\": \"${evidence.deviceProfile.jsonEscaped()}\",")
            writer.appendLine("  \"metrics\": {")
            writer.appendLine(
                "    \"entryToUsefulMapNanos\": ${evidence.entryToUsefulMapNanos ?: "null"},"
            )
            writer.appendLine("    \"bitmapBytes\": ${evidence.bitmapBytes ?: "null"}")
            writer.appendLine("  },")
            writeStringArray(writer, "visualStates", evidence.visualStates.map { it.name }, true)
            writeStringArray(writer, "gestureStates", evidence.gestureStates.map { it.name }.sorted(), true)
            writer.appendLine("  \"captures\": [")
            val captures = evidence.captures.sortedBy { it.name }
            captures.forEachIndexed { index, kind ->
                val path = captureFiles[kind]
                writer.append("    {\"kind\": \"${kind.name}\", \"file\": ")
                writer.append(if (path == null) "null" else "\"${path.jsonEscaped()}\"")
                writer.append("}")
                if (index < captures.lastIndex) writer.append(',')
                writer.newLine()
            }
            writer.appendLine("  ],")
            writer.appendLine("  \"frameDurationNanos\": ${evidence.frameDurationNanos.toJsonArray()},")
            writer.appendLine("  \"frameOverrunNanos\": ${evidence.frameOverrunNanos.toJsonArray()},")
            writer.appendLine("  \"acceptance\": {")
            writer.appendLine("    \"status\": \"${acceptance.status}\",")
            writer.appendLine("    \"isAccepted\": ${acceptance.isAccepted},")
            writeStringArray(
                writer,
                "errors",
                acceptance.errors,
                trailingComma = true,
                indent = "    "
            )
            writeStringArray(
                writer,
                "inconclusiveReasons",
                acceptance.inconclusiveReasons,
                trailingComma = false,
                indent = "    "
            )
            writer.appendLine("  }")
            writer.appendLine("}")
        }
        return output
    }

    private fun writeStringArray(
        writer: java.io.Writer,
        name: String,
        values: List<String>,
        trailingComma: Boolean,
        indent: String = "  "
    ) {
        writer.appendLine("$indent\"$name\": [")
        values.forEachIndexed { index, value ->
            writer.append("$indent  \"${value.jsonEscaped()}\"")
            if (index < values.lastIndex) writer.append(',')
            writer.append('\n')
        }
        writer.appendLine("$indent]${if (trailingComma) "," else ""}")
    }

    private fun List<Long>.toJsonArray(): String =
        joinToString(prefix = "[", postfix = "]")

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
