package dev.ruka.keyline.domain.update

/**
 * One flat JSON object: strings, numbers, booleans, and null.
 * Enough for `update.json`. Nested objects and arrays are rejected.
 */
internal class FlatJson private constructor(private val values: Map<String, JsonValue>) {
    fun string(key: String): String? = (values[key] as? JsonValue.Str)?.value

    fun int(key: String): Int? = when (val value = values[key]) {
        is JsonValue.Num -> value.raw.toIntOrNull()
        else -> null
    }

    fun bool(key: String): Boolean? = (values[key] as? JsonValue.Bool)?.value

    fun isNull(key: String): Boolean = values[key] is JsonValue.Null

    fun keys(): Set<String> = values.keys

    companion object {
        fun parse(text: String): FlatJson? {
            val parser = Parser(text)
            val values = parser.objectOrNull() ?: return null
            parser.skip()
            if (!parser.done()) return null
            return FlatJson(values)
        }
    }
}

private sealed interface JsonValue {
    data class Str(val value: String) : JsonValue
    data class Num(val raw: String) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue
}

private class Parser(private val text: String) {
    private var index = 0

    fun done(): Boolean = index >= text.length

    fun objectOrNull(): Map<String, JsonValue>? {
        skip()
        if (!eat('{')) return null
        val values = LinkedHashMap<String, JsonValue>()
        skip()
        if (eat('}')) return values
        while (true) {
            skip()
            val key = string() ?: return null
            skip()
            if (!eat(':')) return null
            skip()
            val value = value() ?: return null
            if (values.put(key, value) != null) return null
            skip()
            when {
                eat(',') -> continue
                eat('}') -> return values
                else -> return null
            }
        }
    }

    fun skip() {
        while (index < text.length && text[index].isWhitespace()) index++
    }

    private fun value(): JsonValue? {
        if (index >= text.length) return null
        return when (text[index]) {
            '"' -> string()?.let { JsonValue.Str(it) }
            't' -> literal("true")?.let { JsonValue.Bool(true) }
            'f' -> literal("false")?.let { JsonValue.Bool(false) }
            'n' -> literal("null")?.let { JsonValue.Null }
            '-', in '0'..'9' -> number()
            else -> null
        }
    }

    private fun string(): String? {
        if (!eat('"')) return null
        val out = StringBuilder()
        while (index < text.length) {
            val char = text[index++]
            when (char) {
                '"' -> return out.toString()
                '\\' -> {
                    if (index >= text.length) return null
                    when (val escaped = text[index++]) {
                        '"', '\\', '/' -> out.append(escaped)
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        't' -> out.append('\t')
                        'u' -> {
                            if (index + 4 > text.length) return null
                            val hex = text.substring(index, index + 4)
                            index += 4
                            val code = hex.toIntOrNull(16) ?: return null
                            out.append(code.toChar())
                        }
                        else -> return null
                    }
                }
                else -> out.append(char)
            }
        }
        return null
    }

    private fun number(): JsonValue.Num? {
        val start = index
        if (eat('-')) Unit
        if (index >= text.length || !text[index].isDigit()) return null
        while (index < text.length && text[index].isDigit()) index++
        return JsonValue.Num(text.substring(start, index))
    }

    private fun literal(expected: String): String? {
        if (!text.startsWith(expected, index)) return null
        index += expected.length
        return expected
    }

    private fun eat(char: Char): Boolean {
        if (index < text.length && text[index] == char) {
            index++
            return true
        }
        return false
    }
}
