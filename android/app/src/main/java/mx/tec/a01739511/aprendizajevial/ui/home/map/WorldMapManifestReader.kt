package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.math.BigDecimal

/** Public reader boundary for the versioned production map manifest. */
object WorldMapManifestReader {
    const val SupportedSchemaVersion: Int = 1

    fun read(source: String): WorldMapManifest {
        require(source.isNotBlank()) { "Map manifest source must not be blank." }
        val root = try {
            StrictJsonParser(source).parseObject()
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Map manifest JSON is malformed: ${error.message}", error)
        }
        val schemaVersion = root.required("schemaVersion", "manifest").int("schemaVersion")
        require(schemaVersion == SupportedSchemaVersion) {
            "Unsupported map manifest schemaVersion=$schemaVersion; " +
                "supported=$SupportedSchemaVersion."
        }

        val grid = root.required("grid", "manifest.grid").obj("manifest.grid").let { json ->
            WorldTileGrid(
                worldWidth = json.required("worldWidth", "manifest.grid.worldWidth")
                    .double("manifest.grid.worldWidth"),
                worldHeight = json.required("worldHeight", "manifest.grid.worldHeight")
                    .double("manifest.grid.worldHeight"),
                baseTileWorldSize = json.required(
                    "baseTileWorldSize",
                    "manifest.grid.baseTileWorldSize"
                ).double("manifest.grid.baseTileWorldSize"),
                tilePixelSize = json.required("tilePixelSize", "manifest.grid.tilePixelSize")
                    .int("manifest.grid.tilePixelSize"),
                paddingWorld = json.required("paddingWorld", "manifest.grid.paddingWorld")
                    .double("manifest.grid.paddingWorld"),
                minimumLod = json.required("minimumLod", "manifest.grid.minimumLod")
                    .int("manifest.grid.minimumLod"),
                maximumLod = json.required("maximumLod", "manifest.grid.maximumLod")
                    .int("manifest.grid.maximumLod")
            )
        }
        val layers = root.required("layers", "manifest.layers").array("manifest.layers")
            .mapIndexed { index, value -> parseLayer(value.obj("manifest.layers[$index]"), index) }
        val slots = root.required("slots", "manifest.slots").array("manifest.slots")
            .mapIndexed { index, value -> parseSlot(value.obj("manifest.slots[$index]"), index) }
        val manifest = WorldMapManifest(
            mapVersion = root.required("mapVersion", "manifest.mapVersion")
                .string("manifest.mapVersion"),
            grid = grid,
            layers = layers,
            slots = slots
        )
        val validation = WorldMapManifestValidator.validate(manifest)
        require(validation.isValid) {
            "Invalid map manifest: ${validation.errors.joinToString(" ")}"
        }
        return manifest
    }

    private fun parseLayer(json: JsonObject, index: Int): MapLayerManifest {
        val path = "manifest.layers[$index]"
        return MapLayerManifest(
            layer = parseLayerType(json.required("layer", "$path.layer").string("$path.layer"), path),
            source = json.required("source", "$path.source").string("$path.source"),
            renderer = json.required("renderer", "$path.renderer").string("$path.renderer"),
            version = json.required("version", "$path.version").string("$path.version"),
            cachePolicy = parseCachePolicy(
                json.required("cachePolicy", "$path.cachePolicy").string("$path.cachePolicy"),
                path
            ),
            lods = json.required("lods", "$path.lods").array("$path.lods")
                .mapIndexed { lodIndex, value -> parseLod(value.obj("$path.lods[$lodIndex]"), "$path.lods[$lodIndex]") },
            byteBudget = json.optional("byteBudget")?.long("$path.byteBudget")
        )
    }

    private fun parseLod(json: JsonObject, path: String): MapLayerLodManifest =
        MapLayerLodManifest(
            lod = json.required("lod", "$path.lod").int("$path.lod"),
            columns = json.required("columns", "$path.columns").int("$path.columns"),
            rows = json.required("rows", "$path.rows").int("$path.rows"),
            bounds = parseBounds(json.required("bounds", "$path.bounds"), "$path.bounds"),
            tilePixelSize = json.required("tilePixelSize", "$path.tilePixelSize")
                .int("$path.tilePixelSize"),
            paddingWorld = json.required("paddingWorld", "$path.paddingWorld")
                .double("$path.paddingWorld"),
            format = json.required("format", "$path.format").string("$path.format"),
            totalBytes = json.required("totalBytes", "$path.totalBytes")
                .long("$path.totalBytes"),
            indexSha256 = json.required("indexSha256", "$path.indexSha256")
                .string("$path.indexSha256")
        )

    private fun parseSlot(json: JsonObject, index: Int): MapResourceSlot {
        val path = "manifest.slots[$index]"
        return MapResourceSlot(
            id = json.required("id", "$path.id").string("$path.id"),
            bounds = parseBounds(json.required("bounds", "$path.bounds"), "$path.bounds"),
            zOrder = json.required("zOrder", "$path.zOrder").int("$path.zOrder"),
            version = json.required("version", "$path.version").string("$path.version"),
            family = json.required("family", "$path.family").string("$path.family"),
            artworkKey = json.optional("artworkKey")?.nullableString("$path.artworkKey")
        )
    }

    private fun parseBounds(value: JsonValue, path: String): MapWorldBounds {
        val json = value.obj(path)
        return MapWorldBounds(
            left = json.required("left", "$path.left").double("$path.left"),
            top = json.required("top", "$path.top").double("$path.top"),
            right = json.required("right", "$path.right").double("$path.right"),
            bottom = json.required("bottom", "$path.bottom").double("$path.bottom")
        )
    }

    private fun parseLayerType(value: String, path: String): MapTileLayer =
        MapTileLayer.entries.firstOrNull { it.manifestId == value }
            ?: throw IllegalArgumentException("$path must be one of ${MapTileLayer.entries.map { it.manifestId }}.")

    private fun parseCachePolicy(value: String, path: String): MapTileCachePolicy =
        MapTileCachePolicy.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
            ?: throw IllegalArgumentException("$path must be a supported cache policy.")
}

data class WorldMapManifestValidationResult(
    val errors: List<String>
) {
    val isValid: Boolean
        get() = errors.isEmpty()
}

/** Public semantic validation boundary shared by readers and future generators. */
object WorldMapManifestValidator {
    fun validate(manifest: WorldMapManifest): WorldMapManifestValidationResult {
        val errors = mutableListOf<String>()
        val expectedLayers = MapTileLayer.entries.toSet()
        val actualLayers = manifest.layers.map { it.layer }.toSet()
        if (actualLayers != expectedLayers) {
            errors += "layers must contain exactly ${expectedLayers.map { it.manifestId }}."
        }

        val expectedBounds = MapWorldBounds(
            left = 0.0,
            top = 0.0,
            right = manifest.grid.worldWidth,
            bottom = manifest.grid.worldHeight
        )
        manifest.layers.forEach { layer ->
            val path = "layers.${layer.layer.manifestId}"
            if (layer.lods.isEmpty()) {
                errors += "$path must declare at least one LOD."
                return@forEach
            }
            val levels = layer.lods.map { it.lod }.toSet()
            val expectedLevels = (manifest.grid.minimumLod..manifest.grid.maximumLod).toSet()
            if (levels != expectedLevels) {
                errors += "$path LODs must cover exactly $expectedLevels."
            }
            layer.lods.forEach { lod ->
                val lodPath = "$path.lods[${lod.lod}]"
                if (lod.lod in manifest.grid.minimumLod..manifest.grid.maximumLod) {
                    if (lod.columns != manifest.grid.columnCount(lod.lod)) {
                        errors += "$lodPath columns do not match the world grid."
                    }
                    if (lod.rows != manifest.grid.rowCount(lod.lod)) {
                        errors += "$lodPath rows do not match the world grid."
                    }
                }
                if (lod.bounds != expectedBounds) {
                    errors += "$lodPath bounds must cover the complete world."
                }
                if (lod.tilePixelSize != manifest.grid.tilePixelSize) {
                    errors += "$lodPath tilePixelSize must match the world grid."
                }
                if (lod.paddingWorld != manifest.grid.paddingWorld) {
                    errors += "$lodPath paddingWorld must match the world grid."
                }
                if (layer.byteBudget != null && lod.totalBytes > layer.byteBudget) {
                    errors += "$lodPath totalBytes exceeds the layer byte budget."
                }
            }
        }
        manifest.slots.forEach { slot ->
            if (slot.bounds.left < 0.0 ||
                slot.bounds.top < 0.0 ||
                slot.bounds.right > manifest.grid.worldWidth ||
                slot.bounds.bottom > manifest.grid.worldHeight
            ) {
                errors += "slot ${slot.id} must remain inside the world bounds."
            }
        }
        return WorldMapManifestValidationResult(errors.toList())
    }
}

private sealed interface JsonValue {
    data class StringValue(val value: String) : JsonValue
    data class NumberValue(val raw: String) : JsonValue
    data class BooleanValue(val value: Boolean) : JsonValue
    data class ObjectValue(val value: JsonObject) : JsonValue
    data class ArrayValue(val value: List<JsonValue>) : JsonValue
    data object NullValue : JsonValue
}

private typealias JsonObject = LinkedHashMap<String, JsonValue>

private class StrictJsonParser(private val source: String) {
    private var index = 0

    fun parseObject(): JsonObject {
        val value = parseValue()
        skipWhitespace()
        require(index == source.length) { "Unexpected trailing JSON at index $index." }
        return value.obj("manifest")
    }

    private fun parseValue(): JsonValue {
        skipWhitespace()
        require(index < source.length) { "Expected a JSON value at index $index." }
        return when (source[index]) {
            '{' -> JsonValue.ObjectValue(parseObjectValue())
            '[' -> JsonValue.ArrayValue(parseArrayValue())
            '"' -> JsonValue.StringValue(parseString())
            't' -> parseLiteral("true", JsonValue.BooleanValue(true))
            'f' -> parseLiteral("false", JsonValue.BooleanValue(false))
            'n' -> parseLiteral("null", JsonValue.NullValue)
            '-', in '0'..'9' -> JsonValue.NumberValue(parseNumber())
            else -> throw IllegalArgumentException("Unexpected JSON token at index $index.")
        }
    }

    private fun parseObjectValue(): JsonObject {
        expect('{')
        skipWhitespace()
        val result = linkedMapOf<String, JsonValue>()
        if (consume('}')) return result
        while (true) {
            skipWhitespace()
            val key = parseString()
            require(result.put(key, parseMemberValue()) == null) {
                "Duplicate JSON object key '$key'."
            }
            skipWhitespace()
            when {
                consume('}') -> return result
                consume(',') -> Unit
                else -> throw IllegalArgumentException("Expected ',' or '}' at index $index.")
            }
        }
    }

    private fun parseMemberValue(): JsonValue {
        skipWhitespace()
        expect(':')
        return parseValue()
    }

    private fun parseArrayValue(): List<JsonValue> {
        expect('[')
        skipWhitespace()
        val result = mutableListOf<JsonValue>()
        if (consume(']')) return result
        while (true) {
            result += parseValue()
            skipWhitespace()
            when {
                consume(']') -> return result
                consume(',') -> Unit
                else -> throw IllegalArgumentException("Expected ',' or ']' at index $index.")
            }
        }
    }

    private fun parseLiteral(expected: String, value: JsonValue): JsonValue {
        require(source.regionMatches(index, expected, 0, expected.length)) {
            "Invalid JSON literal at index $index."
        }
        index += expected.length
        return value
    }

    private fun parseNumber(): String {
        val start = index
        consume('-')
        if (consume('0')) {
            require(index >= source.length || source[index] !in '0'..'9') {
                "JSON numbers cannot contain leading zeroes."
            }
        } else {
            require(consumeDigits()) { "JSON number is missing its integer part." }
        }
        if (consume('.')) require(consumeDigits()) { "JSON number is missing fraction digits." }
        if (index < source.length && source[index] in "eE") {
            index++
            if (index < source.length && source[index] in "+-") index++
            require(consumeDigits()) { "JSON number is missing exponent digits." }
        }
        return source.substring(start, index)
    }

    private fun parseString(): String {
        expect('"')
        val result = StringBuilder()
        while (index < source.length) {
            when (val character = source[index++]) {
                '"' -> return result.toString()
                '\\' -> {
                    require(index < source.length) { "Unterminated JSON escape." }
                    when (val escaped = source[index++]) {
                        '"', '\\', '/' -> result.append(escaped)
                        'b' -> result.append('\b')
                        'f' -> result.append('\u000C')
                        'n' -> result.append('\n')
                        'r' -> result.append('\r')
                        't' -> result.append('\t')
                        'u' -> result.append(parseUnicodeEscape())
                        else -> throw IllegalArgumentException("Invalid JSON escape at index $index.")
                    }
                }
                else -> {
                    require(character >= ' ') { "JSON strings cannot contain control characters." }
                    result.append(character)
                }
            }
        }
        throw IllegalArgumentException("Unterminated JSON string.")
    }

    private fun parseUnicodeEscape(): Char {
        require(index + 4 <= source.length) { "Incomplete JSON unicode escape." }
        val raw = source.substring(index, index + 4)
        require(raw.all { it in "0123456789abcdefABCDEF" }) {
            "Invalid JSON unicode escape at index $index."
        }
        index += 4
        return raw.toInt(16).toChar()
    }

    private fun consumeDigits(): Boolean {
        val start = index
        while (index < source.length && source[index].isDigit()) index++
        return index > start
    }

    private fun skipWhitespace() {
        while (index < source.length && source[index] in " \t\r\n") index++
    }

    private fun consume(expected: Char): Boolean = if (index < source.length && source[index] == expected) {
        index++
        true
    } else {
        false
    }

    private fun expect(expected: Char) {
        require(consume(expected)) { "Expected '$expected' at index $index." }
    }
}

private fun JsonObject.required(name: String, path: String): JsonValue =
    this[name] ?: throw IllegalArgumentException("Missing required field $path.")

private fun JsonObject.optional(name: String): JsonValue? = this[name]

private fun JsonValue.obj(path: String): JsonObject =
    (this as? JsonValue.ObjectValue)?.value
        ?: throw IllegalArgumentException("$path must be an object.")

private fun JsonValue.array(path: String): List<JsonValue> =
    (this as? JsonValue.ArrayValue)?.value
        ?: throw IllegalArgumentException("$path must be an array.")

private fun JsonValue.string(path: String): String =
    (this as? JsonValue.StringValue)?.value
        ?: throw IllegalArgumentException("$path must be a string.")

private fun JsonValue.nullableString(path: String): String? = when (this) {
    JsonValue.NullValue -> null
    is JsonValue.StringValue -> value
    else -> throw IllegalArgumentException("$path must be a string or null.")
}

private fun JsonValue.number(path: String): Double {
    val raw = (this as? JsonValue.NumberValue)?.raw
        ?: throw IllegalArgumentException("$path must be a number.")
    val value = raw.toDoubleOrNull()
    require(value != null && value.isFinite()) { "$path must be a finite number." }
    return value
}

private fun JsonValue.double(path: String): Double = number(path)

private fun JsonValue.long(path: String): Long {
    val raw = (this as? JsonValue.NumberValue)?.raw
        ?: throw IllegalArgumentException("$path must be a number.")
    val value = runCatching { BigDecimal(raw) }.getOrNull()
    require(value != null) { "$path must be a valid number." }
    return try {
        value.longValueExact()
    } catch (error: ArithmeticException) {
        throw IllegalArgumentException("$path must be an integer in the Long range.", error)
    }
}

private fun JsonValue.int(path: String): Int {
    val value = long(path)
    require(value >= Int.MIN_VALUE && value <= Int.MAX_VALUE) {
        "$path must be an integer in the Int range."
    }
    return value.toInt()
}
