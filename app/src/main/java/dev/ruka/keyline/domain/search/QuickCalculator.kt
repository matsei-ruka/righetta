package dev.ruka.keyline.domain.search

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

/**
 * Deterministic offline calculator and unit converter for the global search bar.
 *
 * Uses a safe recursive-descent parser (no eval) and only returns a result when the
 * query is unmistakably a calculation or unit conversion, never for bare numbers or app names.
 */
object QuickCalculator {
    data class Result(
        val expression: String,
        val formatted: String,
        val subtitle: String,
    )

    private val PERCENT_OF = Regex(
        """^\s*([+-]?\d+(?:[.,]\d+)?)\s*%\s+of\s+([+-]?\d+(?:[.,]\d+)?)\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val PLUS_MINUS_PERCENT = Regex(
        """^\s*([+-]?\d+(?:[.,]\d+)?)\s*([+-])\s*(\d+(?:[.,]\d+)?)\s*%\s*$""",
    )
    private val UNIT_CONVERSION = Regex(
        """^\s*([+-]?\d+(?:[.,]\d+)?)\s*°?([a-zA-Z]+)\s+(?:to|in|->|=)\s+°?([a-zA-Z]+)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun evaluate(rawQuery: String): Result? {
        val query = rawQuery.trim()
        if (query.length < 3 || query.length > 64) return null

        // 1. Unit conversions: e.g. "100 km to mi", "72 f to c"
        UNIT_CONVERSION.matchEntire(query)?.let { m ->
            val value = parseDouble(m.groupValues[1]) ?: return null
            val from = m.groupValues[2].lowercase(Locale.ROOT)
            val to = m.groupValues[3].lowercase(Locale.ROOT)
            val converted = convertUnit(value, from, to) ?: return null
            val formatted = "${formatNumber(converted.first)} ${converted.second}"
            return Result(
                expression = query,
                formatted = formatted,
                subtitle = "Conversion · tap to copy",
            )
        }

        // 2. "15% of 320"
        PERCENT_OF.matchEntire(query)?.let { m ->
            val pct = parseDouble(m.groupValues[1]) ?: return null
            val base = parseDouble(m.groupValues[2]) ?: return null
            val ans = (pct / 100.0) * base
            if (!ans.isFinite()) return null
            return Result(
                expression = query,
                formatted = formatNumber(ans),
                subtitle = "Calculator · tap to copy",
            )
        }

        // 3. "200 + 15%" or "200 - 15%"
        PLUS_MINUS_PERCENT.matchEntire(query)?.let { m ->
            val base = parseDouble(m.groupValues[1]) ?: return null
            val op = m.groupValues[2]
            val pct = parseDouble(m.groupValues[3]) ?: return null
            val delta = base * (pct / 100.0)
            val ans = if (op == "+") base + delta else base - delta
            if (!ans.isFinite()) return null
            return Result(
                expression = query,
                formatted = formatNumber(ans),
                subtitle = "Calculator · tap to copy",
            )
        }

        // 4. General arithmetic expression
        val normalized = query
            .replace('×', '*')
            .replace('÷', '/')
            .replace(',', '.')
        if (!hasMathOperator(normalized)) return null
        if (!normalized.all { it.isDigit() || it in "+-*/^%.() " }) return null

        val parser = Parser(normalized)
        val value = parser.parse() ?: return null
        if (!value.isFinite()) return null
        return Result(
            expression = query,
            formatted = formatNumber(value),
            subtitle = "Calculator · tap to copy",
        )
    }

    private fun hasMathOperator(expr: String): Boolean {
        var seenDigit = false
        for (i in expr.indices) {
            val c = expr[i]
            if (c.isDigit() || c == ')') seenDigit = true
            else if (seenDigit && c in "+-*/^%") return true
        }
        return false
    }

    private fun parseDouble(raw: String): Double? = raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    internal fun formatNumber(value: Double): String {
        if (abs(value) < 1e-12) return "0"
        if (abs(value) >= 1e12 || (abs(value) < 1e-6 && value != 0.0)) {
            return String.format(Locale.US, "%.6g", value)
        }
        val bd = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parse(): Double? {
            val v = parseAddSub() ?: return null
            skipSpaces()
            return if (pos == src.length) v else null
        }

        private fun skipSpaces() {
            while (pos < src.length && src[pos] == ' ') pos++
        }

        private fun peek(): Char? {
            skipSpaces()
            return if (pos < src.length) src[pos] else null
        }

        private fun parseAddSub(): Double? {
            var left = parseMulDiv() ?: return null
            while (true) {
                when (peek()) {
                    '+' -> {
                        pos++
                        val right = parseMulDiv() ?: return null
                        left += right
                    }
                    '-' -> {
                        pos++
                        val right = parseMulDiv() ?: return null
                        left -= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseMulDiv(): Double? {
            var left = parsePower() ?: return null
            while (true) {
                when (peek()) {
                    '*' -> {
                        pos++
                        val right = parsePower() ?: return null
                        left *= right
                    }
                    '/' -> {
                        pos++
                        val right = parsePower() ?: return null
                        if (right == 0.0) return null
                        left /= right
                    }
                    '%' -> {
                        pos++
                        val right = parsePower() ?: return null
                        if (right == 0.0) return null
                        left %= right
                    }
                    '(' -> {
                        val right = parsePower() ?: return null
                        left *= right
                    }
                    else -> return left
                }
            }
        }

        private fun parsePower(): Double? {
            val base = parseUnary() ?: return null
            if (peek() == '^') {
                pos++
                val exp = parsePower() ?: return null
                if (abs(exp) > 1000.0) return null
                val res = base.pow(exp)
                return if (res.isFinite()) res else null
            }
            return base
        }

        private fun parseUnary(): Double? {
            return when (peek()) {
                '+' -> {
                    pos++
                    parseUnary()
                }
                '-' -> {
                    pos++
                    parseUnary()?.let { -it }
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double? {
            if (peek() == '(') {
                pos++
                val inner = parseAddSub() ?: return null
                if (peek() != ')') return null
                pos++
                return inner
            }
            return parseNumber()
        }

        private fun parseNumber(): Double? {
            skipSpaces()
            val start = pos
            var dotSeen = false
            while (pos < src.length) {
                val c = src[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !dotSeen) {
                    dotSeen = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) return null
            val token = src.substring(start, pos)
            if (token == ".") return null
            return token.toDoubleOrNull()
        }
    }

    private fun convertUnit(value: Double, fromRaw: String, toRaw: String): Pair<Double, String>? {
        val from = canonicalUnit(fromRaw) ?: return null
        val to = canonicalUnit(toRaw) ?: return null
        if (from == to) return value to unitLabel(to)

        if (from in TEMP_UNITS && to in TEMP_UNITS) {
            val celsius = when (from) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> return null
            }
            val out = when (to) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> return null
            }
            return out to unitLabel(to)
        }

        for (table in LINEAR_TABLES) {
            val f = table[from]
            val t = table[to]
            if (f != null && t != null) {
                return (value * f / t) to unitLabel(to)
            }
        }
        return null
    }

    private val TEMP_UNITS = setOf("c", "f", "k")

    private val LENGTH_METERS = mapOf(
        "mm" to 0.001,
        "cm" to 0.01,
        "m" to 1.0,
        "km" to 1000.0,
        "in" to 0.0254,
        "ft" to 0.3048,
        "yd" to 0.9144,
        "mi" to 1609.344,
    )

    private val MASS_GRAMS = mapOf(
        "mg" to 0.001,
        "g" to 1.0,
        "kg" to 1000.0,
        "oz" to 28.349523125,
        "lb" to 453.59237,
    )

    private val VOLUME_ML = mapOf(
        "ml" to 1.0,
        "l" to 1000.0,
        "gal" to 3785.411784,
        "floz" to 29.5735295625,
    )

    private val DATA_BYTES = mapOf(
        "b" to 1.0,
        "kb" to 1024.0,
        "mb" to 1024.0 * 1024.0,
        "gb" to 1024.0 * 1024.0 * 1024.0,
        "tb" to 1024.0 * 1024.0 * 1024.0 * 1024.0,
    )

    private val LINEAR_TABLES = listOf(LENGTH_METERS, MASS_GRAMS, VOLUME_ML, DATA_BYTES)

    private fun canonicalUnit(raw: String): String? = when (raw) {
        "mm", "millimeter", "millimeters", "millimetre", "millimetres" -> "mm"
        "cm", "centimeter", "centimeters", "centimetre", "centimetres" -> "cm"
        "m", "meter", "meters", "metre", "metres" -> "m"
        "km", "kilometer", "kilometers", "kilometre", "kilometres" -> "km"
        "in", "inch", "inches" -> "in"
        "ft", "foot", "feet" -> "ft"
        "yd", "yard", "yards" -> "yd"
        "mi", "mile", "miles" -> "mi"
        "mg", "milligram", "milligrams" -> "mg"
        "g", "gram", "grams" -> "g"
        "kg", "kilogram", "kilograms" -> "kg"
        "oz", "ounce", "ounces" -> "oz"
        "lb", "lbs", "pound", "pounds" -> "lb"
        "c", "celsius" -> "c"
        "f", "fahrenheit" -> "f"
        "k", "kelvin" -> "k"
        "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> "ml"
        "l", "liter", "liters", "litre", "litres" -> "l"
        "gal", "gallon", "gallons" -> "gal"
        "floz" -> "floz"
        "b", "byte", "bytes" -> "b"
        "kb" -> "kb"
        "mb" -> "mb"
        "gb" -> "gb"
        "tb" -> "tb"
        else -> null
    }

    private fun unitLabel(canonical: String): String = when (canonical) {
        "c" -> "°C"
        "f" -> "°F"
        "k" -> "K"
        "l" -> "L"
        "kb" -> "KB"
        "mb" -> "MB"
        "gb" -> "GB"
        "tb" -> "TB"
        else -> canonical
    }
}
