package dev.ruka.keyline.domain.input

/**
 * Maps physical keyboard letters (A-Z) to installed app component keys.
 *
 * Stored as one "A=package/activity" line per binding so it stays human-readable
 * and survives DataStore migrations cleanly.
 */
object KeyboardShortcuts {
    const val KEYCODE_A = 29
    const val KEYCODE_Z = 54

    val LETTERS: List<Char> = ('A'..'Z').toList()

    fun letterForKeyCode(keyCode: Int): Char? {
        if (keyCode !in KEYCODE_A..KEYCODE_Z) return null
        return ('A'.code + (keyCode - KEYCODE_A)).toChar()
    }

    fun normalizeLetter(letter: Char): Char? {
        val up = letter.uppercaseChar()
        return if (up in 'A'..'Z') up else null
    }

    fun encode(map: Map<Char, String>): String =
        map.entries
            .mapNotNull { (k, v) ->
                val letter = normalizeLetter(k) ?: return@mapNotNull null
                val clean = v.replace("\n", "").replace("\r", "").trim()
                if (clean.isEmpty()) null else "$letter=$clean"
            }
            .sorted()
            .joinToString("\n")

    fun decode(raw: String?): Map<Char, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<Char, String>()
        raw.lineSequence().forEach { line ->
            val idx = line.indexOf('=')
            if (idx != 1) return@forEach
            val letter = normalizeLetter(line[0]) ?: return@forEach
            val target = line.substring(idx + 1).trim()
            if (target.isNotEmpty()) out[letter] = target
        }
        return out
    }
}
