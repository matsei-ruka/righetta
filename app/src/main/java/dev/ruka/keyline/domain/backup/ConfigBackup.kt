package dev.ruka.keyline.domain.backup

import dev.ruka.keyline.domain.gesture.GestureMap
import dev.ruka.keyline.domain.home.FrequentApps
import dev.ruka.keyline.domain.input.KeyboardShortcuts
import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.FontScale
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.widget.PlacedWidget

/**
 * Pure-Kotlin versioned JSON serializer and validator for Righetta configuration backups.
 *
 * Schema v1 stores theme, pins, hidden apps, hardware keyboard shortcuts, gestures, feeds,
 * user toggles, and widget slot metadata. Android AppWidget IDs are bound to the originating
 * OS host, so widget metadata is exported for reference while restore preserves all portable
 * launcher settings cleanly without corrupting existing widgets or DataStore.
 */
object ConfigBackup {
    const val SCHEMA_VERSION = 1

    data class RestoreSummary(
        val preferences: UserPreferences,
        val pinCount: Int,
        val shortcutCount: Int,
        val hiddenCount: Int,
        val widgetMetaCount: Int,
    ) {
        fun describe(): String {
            val parts = mutableListOf("theme & settings")
            if (pinCount > 0) parts += "$pinCount pins"
            if (shortcutCount > 0) parts += "$shortcutCount shortcuts"
            if (hiddenCount > 0) parts += "$hiddenCount hidden"
            val base = "Restored " + parts.joinToString(", ")
            return if (widgetMetaCount > 0) "$base (widgets stay device-bound)" else base
        }
    }

    sealed interface DecodeResult {
        data class Ok(val summary: RestoreSummary) : DecodeResult
        data class Error(val reason: String) : DecodeResult
    }

    fun encode(
        prefs: UserPreferences,
        appVersion: String = "",
        exportedAtMillis: Long = System.currentTimeMillis(),
    ): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to SCHEMA_VERSION,
            "app" to "Righetta",
            "appVersion" to appVersion,
            "exportedAt" to exportedAtMillis,
            "theme" to linkedMapOf<String, Any?>(
                "themePreset" to prefs.themePreset,
                "theme" to prefs.theme.name,
                "accent" to prefs.accent.name,
                "fontScale" to prefs.fontScale.name,
                "showIcons" to prefs.showIcons,
                "wallpaper" to prefs.wallpaper,
                "iconStyle" to prefs.iconStyle,
                "iconPack" to prefs.iconPack,
                "chipShape" to prefs.chipShape,
                "chipColor" to prefs.chipColor,
                "clockFont" to prefs.clockFont,
                "uiFont" to prefs.uiFont,
                "clockScale" to prefs.clockScale,
                "bgKind" to prefs.bgKind,
                "bgId" to prefs.bgId,
                "bgColor" to prefs.bgColor,
                "bgColor2" to prefs.bgColor2,
                "themeDim" to prefs.themeDim,
                "themeBlur" to prefs.themeBlur,
                "autoWallpaper" to prefs.autoWallpaper,
                "systemWallpaper" to prefs.systemWallpaper,
                "accentOverride" to prefs.accentOverride,
            ),
            "home" to linkedMapOf<String, Any?>(
                "homeCount" to prefs.homeCount,
                "gridCount" to prefs.gridCount,
                "pinnedOrder" to prefs.pinnedOrder,
                "hidden" to prefs.hidden.sorted(),
            ),
            "shortcuts" to prefs.keyboardShortcuts.entries
                .sortedBy { it.key }
                .associate { (k, v) -> k.toString() to v },
            "gestures" to GestureMap.encode(prefs.gestures),
            "feeds" to linkedMapOf<String, Any?>(
                "feedUrls" to prefs.feedUrls,
                "feedTopics" to prefs.feedTopics,
                "disabledFeeds" to prefs.disabledFeeds.sorted(),
            ),
            "preferences" to linkedMapOf<String, Any?>(
                "autoUpdateCheck" to prefs.autoUpdateCheck,
                "installPing" to prefs.installPing,
                "scrubHaptics" to prefs.scrubHaptics,
                "launchOnRelease" to prefs.launchOnRelease,
                "searchAutoOpenSingle" to prefs.searchAutoOpenSingle,
                "searchShowSettings" to prefs.searchShowSettings,
                "searchShowContacts" to prefs.searchShowContacts,
            ),
            "widgets" to buildWidgetMeta(prefs),
        )
        return writeJson(root, indent = 0) + "\n"
    }

    fun decode(rawJson: String, current: UserPreferences = UserPreferences()): DecodeResult {
        if (rawJson.isBlank()) return DecodeResult.Error("Backup file is empty")
        val parsed = try {
            JsonParser(rawJson).parseRoot()
        } catch (e: IllegalArgumentException) {
            return DecodeResult.Error(e.message ?: "Invalid JSON")
        }
        val root = parsed as? Map<*, *> ?: return DecodeResult.Error("Backup root must be a JSON object")

        val version = (root["schemaVersion"] as? Number)?.toInt()
            ?: return DecodeResult.Error("Missing schemaVersion")
        if (version < 1) return DecodeResult.Error("Invalid schemaVersion: $version")
        if (version > SCHEMA_VERSION) {
            return DecodeResult.Error("Unsupported backup version $version (this app supports up to $SCHEMA_VERSION)")
        }

        val theme = root["theme"] as? Map<*, *>
        val home = root["home"] as? Map<*, *>
        val shortcutsRaw = root["shortcuts"] as? Map<*, *>
        val feeds = root["feeds"] as? Map<*, *>
        val toggles = root["preferences"] as? Map<*, *>
        val widgetsRaw = root["widgets"] as? List<*>

        if (theme == null && home == null && shortcutsRaw == null && toggles == null) {
            return DecodeResult.Error("Backup file contains no Righetta configuration sections")
        }

        val restoredShortcuts = if (shortcutsRaw != null) {
            val out = LinkedHashMap<Char, String>()
            for ((k, v) in shortcutsRaw) {
                val keyStr = k as? String ?: continue
                val valStr = v as? String ?: continue
                if (keyStr.length == 1) {
                    val letter = KeyboardShortcuts.normalizeLetter(keyStr[0])
                    if (letter != null && valStr.isNotBlank()) {
                        out[letter] = valStr.trim()
                    }
                }
            }
            out
        } else {
            current.keyboardShortcuts
        }

        val restoredPins = home?.stringList("pinnedOrder") ?: current.pinnedOrder
        val restoredHidden = home?.stringList("hidden")?.toSet() ?: current.hidden

        val gesturesStr = root["gestures"] as? String
        val restoredGestures = if (gesturesStr != null) GestureMap.decode(gesturesStr) else current.gestures

        val next = current.copy(
            themePreset = theme?.stringOr("themePreset", current.themePreset) ?: current.themePreset,
            theme = theme?.stringOrNull("theme")?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: current.theme,
            accent = theme?.stringOrNull("accent")?.let { name -> Accent.entries.firstOrNull { it.name == name } } ?: current.accent,
            fontScale = theme?.stringOrNull("fontScale")?.let { name -> FontScale.entries.firstOrNull { it.name == name } } ?: current.fontScale,
            showIcons = theme?.boolOr("showIcons", current.showIcons) ?: current.showIcons,
            wallpaper = theme?.boolOr("wallpaper", current.wallpaper) ?: current.wallpaper,
            iconStyle = theme?.stringOr("iconStyle", current.iconStyle) ?: current.iconStyle,
            iconPack = theme?.stringOr("iconPack", current.iconPack) ?: current.iconPack,
            chipShape = theme?.stringOr("chipShape", current.chipShape) ?: current.chipShape,
            chipColor = theme?.longOr("chipColor", current.chipColor) ?: current.chipColor,
            clockFont = theme?.stringOr("clockFont", current.clockFont) ?: current.clockFont,
            uiFont = theme?.stringOr("uiFont", current.uiFont) ?: current.uiFont,
            clockScale = (theme?.intOr("clockScale", current.clockScale) ?: current.clockScale).coerceIn(80, 140),
            bgKind = theme?.stringOr("bgKind", current.bgKind) ?: current.bgKind,
            bgId = theme?.stringOr("bgId", current.bgId) ?: current.bgId,
            bgColor = theme?.longOr("bgColor", current.bgColor) ?: current.bgColor,
            bgColor2 = theme?.longOr("bgColor2", current.bgColor2) ?: current.bgColor2,
            themeDim = (theme?.intOr("themeDim", current.themeDim) ?: current.themeDim).coerceIn(-1, 80),
            themeBlur = (theme?.intOr("themeBlur", current.themeBlur) ?: current.themeBlur).coerceIn(-1, 24),
            autoWallpaper = theme?.boolOr("autoWallpaper", current.autoWallpaper) ?: current.autoWallpaper,
            systemWallpaper = theme?.boolOr("systemWallpaper", current.systemWallpaper) ?: current.systemWallpaper,
            accentOverride = theme?.longOr("accentOverride", current.accentOverride) ?: current.accentOverride,
            homeCount = FrequentApps.clampCount(home?.intOr("homeCount", current.homeCount) ?: current.homeCount),
            gridCount = FrequentApps.clampGrid(home?.intOr("gridCount", current.gridCount) ?: current.gridCount),
            pinnedOrder = restoredPins,
            hidden = restoredHidden,
            keyboardShortcuts = restoredShortcuts,
            gestures = restoredGestures,
            feedUrls = feeds?.stringList("feedUrls") ?: current.feedUrls,
            feedTopics = feeds?.stringList("feedTopics") ?: current.feedTopics,
            disabledFeeds = feeds?.stringList("disabledFeeds")?.toSet() ?: current.disabledFeeds,
            autoUpdateCheck = toggles?.boolOr("autoUpdateCheck", current.autoUpdateCheck) ?: current.autoUpdateCheck,
            installPing = toggles?.boolOr("installPing", current.installPing) ?: current.installPing,
            scrubHaptics = toggles?.boolOr("scrubHaptics", current.scrubHaptics) ?: current.scrubHaptics,
            launchOnRelease = toggles?.boolOr("launchOnRelease", current.launchOnRelease) ?: current.launchOnRelease,
            searchAutoOpenSingle = toggles?.boolOr("searchAutoOpenSingle", current.searchAutoOpenSingle) ?: current.searchAutoOpenSingle,
            searchShowSettings = toggles?.boolOr("searchShowSettings", current.searchShowSettings) ?: current.searchShowSettings,
            searchShowContacts = toggles?.boolOr("searchShowContacts", current.searchShowContacts) ?: current.searchShowContacts,
        )

        return DecodeResult.Ok(
            RestoreSummary(
                preferences = next,
                pinCount = restoredPins.size,
                shortcutCount = restoredShortcuts.size,
                hiddenCount = restoredHidden.size,
                widgetMetaCount = widgetsRaw?.size ?: 0,
            ),
        )
    }

    private fun buildWidgetMeta(prefs: UserPreferences): List<Map<String, Any?>> {
        val out = mutableListOf<Map<String, Any?>>()
        fun addPanel(panel: HomePanel, list: List<PlacedWidget>) {
            list.forEachIndexed { idx, w ->
                out += linkedMapOf<String, Any?>(
                    "panel" to panel.name,
                    "index" to idx,
                    "slotId" to w.slotId,
                    "kind" to w.kind.name,
                    "span" to w.span.name,
                    "provider" to w.provider,
                )
            }
        }
        addPanel(HomePanel.Home, prefs.widgets)
        addPanel(HomePanel.Feed, prefs.feedWidgets)
        addPanel(HomePanel.Apps, prefs.appsWidgets)
        return out
    }

    private fun Map<*, *>.stringOrNull(key: String): String? = this[key] as? String
    private fun Map<*, *>.stringOr(key: String, fallback: String): String = (this[key] as? String) ?: fallback
    private fun Map<*, *>.boolOr(key: String, fallback: Boolean): Boolean = (this[key] as? Boolean) ?: fallback
    private fun Map<*, *>.intOr(key: String, fallback: Int): Int = (this[key] as? Number)?.toInt() ?: fallback
    private fun Map<*, *>.longOr(key: String, fallback: Long): Long = (this[key] as? Number)?.toLong() ?: fallback
    private fun Map<*, *>.stringList(key: String): List<String>? {
        val raw = this[key] as? List<*> ?: return null
        return raw.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.distinct()
    }

    private fun writeJson(value: Any?, indent: Int): String = when (value) {
        null -> "null"
        is Boolean -> value.toString()
        is Number -> value.toString()
        is String -> quote(value)
        is Map<*, *> -> {
            if (value.isEmpty()) "{}"
            else buildString {
                append("{\n")
                val pad = "  ".repeat(indent + 1)
                val closePad = "  ".repeat(indent)
                val entries = value.entries.toList()
                entries.forEachIndexed { idx, (k, v) ->
                    append(pad).append(quote(k.toString())).append(": ").append(writeJson(v, indent + 1))
                    if (idx < entries.lastIndex) append(',')
                    append('\n')
                }
                append(closePad).append('}')
            }
        }
        is List<*> -> {
            if (value.isEmpty()) "[]"
            else buildString {
                append("[\n")
                val pad = "  ".repeat(indent + 1)
                val closePad = "  ".repeat(indent)
                value.forEachIndexed { idx, item ->
                    append(pad).append(writeJson(item, indent + 1))
                    if (idx < value.lastIndex) append(',')
                    append('\n')
                }
                append(closePad).append(']')
            }
        }
        else -> quote(value.toString())
    }

    private fun quote(s: String): String = buildString(s.length + 2) {
        append('"')
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c.code < 0x20) append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

    private class JsonParser(private val src: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWs()
            val v = parseValue()
            skipWs()
            if (pos != src.length) throw IllegalArgumentException("Unexpected trailing characters in JSON")
            return v
        }

        private fun skipWs() {
            while (pos < src.length && src[pos] in " \t\r\n") pos++
        }

        private fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected token '${src[pos]}' at position $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++
            skipWs()
            val map = LinkedHashMap<String, Any?>()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                if (pos >= src.length || src[pos] != '"') {
                    throw IllegalArgumentException("Expected object key at position $pos")
                }
                val key = parseString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' after key '$key'")
                }
                pos++
                map[key] = parseValue()
                skipWs()
                if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON object")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at position $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++
            skipWs()
            val list = ArrayList<Any?>()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWs()
                if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON array")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at position $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == '"') return sb.toString()
                if (c == '\\') {
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated escape sequence")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                            val hex = src.substring(pos, pos + 4)
                            pos += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                } else {
                    sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number: $token")
            } else {
                token.toLongOrNull() ?: throw IllegalArgumentException("Invalid integer: $token")
            }
        }

        private fun <T> expectLiteral(lit: String, value: T): T {
            if (!src.startsWith(lit, pos)) throw IllegalArgumentException("Invalid literal at position $pos")
            pos += lit.length
            return value
        }
    }
}
