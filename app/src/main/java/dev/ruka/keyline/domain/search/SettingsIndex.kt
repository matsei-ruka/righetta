package dev.ruka.keyline.domain.search

/**
 * Curated system-settings destinations for search.
 *
 * Keywords are normalized once. A keystroke only compares the query against
 * that index and the localized titles prepared for the current locale.
 * The generic settings page is offered only for the plain queries
 * "settings" and "impostazioni".
 */
object SettingsIndex {
    const val LIMIT = 4
    const val RIGHETTA_ID = "righetta"
    const val GENERIC_ID = "system"

    private val genericQueries = setOf("settings", "impostazioni")

    data class Entry(
        val id: String,
        val actions: List<String>,
        val keywords: List<String>,
        val genericOnly: Boolean = false,
        val internal: Boolean = false,
    )

    data class Match(val id: String, val title: String)

    class Prepared internal constructor(internal val rows: List<Row>)

    private enum class Tier {
        TitleExact,
        TitlePrefix,
        TitleWord,
        KeyExact,
        KeyPrefix,
        KeyWord,
    }

    internal class Row(
        val id: String,
        val genericOnly: Boolean,
        val display: String,
        val title: PreparedText,
        val keys: List<PreparedText>,
    )

    internal class PreparedText(
        val norm: String,
        val compact: String,
        val words: List<String>,
        val wordCompacts: List<String>,
    )

    val entries: List<Entry> = listOf(
        entry("bluetooth", listOf("android.settings.BLUETOOTH_SETTINGS"), "bluetooth", "bt"),
        entry(
            "wifi",
            listOf("android.settings.WIFI_SETTINGS", "android.settings.panel.action.WIFI"),
            "wifi", "wi-fi", "wlan", "rete", "wireless",
        ),
        entry(
            "display",
            listOf("android.settings.DISPLAY_SETTINGS"),
            "display", "screen", "schermo", "luminosità", "brightness",
        ),
        entry(
            "battery",
            listOf("android.intent.action.POWER_USAGE_SUMMARY", "android.settings.BATTERY_SAVER_SETTINGS"),
            "battery", "batteria", "power",
        ),
        entry(
            "sound",
            listOf("android.settings.SOUND_SETTINGS", "android.settings.panel.action.VOLUME"),
            "sound", "suono", "volume", "audio",
        ),
        entry(
            "notifications",
            listOf("android.settings.ALL_APPS_NOTIFICATION_SETTINGS"),
            "notifications", "notifiche",
        ),
        entry("apps", listOf("android.settings.APPLICATION_SETTINGS"), "apps", "applicazioni", "applications"),
        entry("storage", listOf("android.settings.INTERNAL_STORAGE_SETTINGS"), "storage", "memoria", "memory"),
        entry("location", listOf("android.settings.LOCATION_SOURCE_SETTINGS"), "location", "posizione", "gps"),
        entry("security", listOf("android.settings.SECURITY_SETTINGS"), "security", "sicurezza"),
        entry("privacy", listOf("android.settings.PRIVACY_SETTINGS"), "privacy"),
        entry(
            "accessibility",
            listOf("android.settings.ACCESSIBILITY_SETTINGS"),
            "accessibility", "accessibilità",
        ),
        entry("date", listOf("android.settings.DATE_SETTINGS"), "date", "data e ora", "time"),
        entry("language", listOf("android.settings.LOCALE_SETTINGS"), "language", "lingua", "locale"),
        entry(
            "keyboard",
            listOf("android.settings.INPUT_METHOD_SETTINGS", "android.settings.HARD_KEYBOARD_SETTINGS"),
            "keyboard", "tastiera",
        ),
        entry(
            "developer",
            listOf("android.settings.APPLICATION_DEVELOPMENT_SETTINGS"),
            "developer options", "opzioni sviluppatore", "developer", "sviluppatore",
        ),
        entry("about", listOf("android.settings.DEVICE_INFO_SETTINGS"), "about phone", "info telefono", "about"),
        entry(
            "nfc",
            listOf("android.settings.NFC_SETTINGS", "android.settings.panel.action.NFC"),
            "nfc",
        ),
        entry(
            "hotspot",
            listOf("android.settings.TETHER_SETTINGS", "android.settings.WIFI_TETHER_SETTINGS"),
            "hotspot", "tethering", "tether",
        ),
        entry(
            "airplane",
            listOf("android.settings.AIRPLANE_MODE_SETTINGS"),
            "airplane", "modalità aereo", "flight",
        ),
        entry(
            "data",
            listOf("android.settings.DATA_USAGE_SETTINGS"),
            "data usage", "dati mobili", "mobile data",
        ),
        entry("vpn", listOf("android.settings.VPN_SETTINGS"), "vpn"),
        entry(
            "dark",
            listOf("android.settings.DARK_THEME_SETTINGS", "android.settings.DISPLAY_SETTINGS"),
            "dark mode", "tema scuro", "dark theme",
        ),
        entry(
            "night",
            listOf("android.settings.NIGHT_DISPLAY_SETTINGS"),
            "night light", "luce notturna",
        ),
        entry(
            "dnd",
            listOf(
                "android.settings.ZEN_MODE_SETTINGS",
                "android.settings.ZEN_MODE_PRIORITY_SETTINGS",
            ),
            "do not disturb", "non disturbare", "dnd",
        ),
        entry(
            "defaults",
            listOf("android.settings.MANAGE_DEFAULT_APPS_SETTINGS"),
            "default apps", "app predefinite",
        ),
        entry("accounts", listOf("android.settings.SYNC_SETTINGS"), "accounts", "account"),
        entry("backup", listOf("android.settings.BACKUP_AND_RESET_SETTINGS"), "backup"),
        entry(
            "update",
            listOf("android.settings.SYSTEM_UPDATE_SETTINGS"),
            "system update", "aggiornamento",
        ),
        entry("wallpaper", listOf("android.settings.WALLPAPER_SETTINGS"), "wallpaper", "sfondo"),
        Entry(
            id = RIGHETTA_ID,
            actions = emptyList(),
            keywords = listOf("righetta", "launcher"),
            internal = true,
        ),
        Entry(
            id = GENERIC_ID,
            actions = listOf("android.settings.SETTINGS"),
            keywords = emptyList(),
            genericOnly = true,
        ),
    )

    private val keywordIndex: Map<String, List<PreparedText>> = entries.associate { entry ->
        entry.id to entry.keywords.map { prepareText(it) }
    }

    fun prepare(titles: Map<String, String>): Prepared {
        val rows = entries.map { entry ->
            val display = titles[entry.id] ?: entry.id
            Row(
                id = entry.id,
                genericOnly = entry.genericOnly,
                display = display,
                title = prepareText(display),
                keys = keywordIndex[entry.id].orEmpty(),
            )
        }
        return Prepared(rows)
    }

    fun match(
        query: String,
        prepared: Prepared,
        available: Set<String>,
        enabled: Boolean,
        limit: Int = LIMIT,
    ): List<Match> {
        if (!enabled) return emptyList()
        val asked = prepareText(query)
        if (asked.compact.isEmpty()) return emptyList()
        val scored = ArrayList<Scored>(prepared.rows.size)
        for (row in prepared.rows) {
            if (row.id !in available) continue
            if (row.genericOnly) continue
            val tier = bestTier(asked, row) ?: continue
            scored.add(Scored(row, tier))
        }
        if (asked.compact in genericQueries) {
            val generic = prepared.rows.firstOrNull { it.id == GENERIC_ID && it.id in available }
            if (generic != null && scored.none { it.row.id == GENERIC_ID }) {
                scored.add(Scored(generic, Tier.TitleExact))
            }
        }
        scored.sortWith(ORDER)
        return scored.take(limit).map { Match(it.row.id, it.row.display) }
    }

    /** Apps keep the order the app ranker gave them. Settings follow. */
    fun appsThen(apps: List<String>, settings: List<String>): List<String> = apps + settings

    private data class Scored(val row: Row, val tier: Tier)

    private val ORDER = compareBy<Scored> { it.tier.ordinal }
        .thenBy { it.row.title.compact.length }
        .thenBy { it.row.title.norm }
        .thenBy { it.row.id }

    private fun bestTier(query: PreparedText, row: Row): Tier? {
        var best = tier(query, row.title, keyword = false)
        for (key in row.keys) {
            val next = tier(query, key, keyword = true) ?: continue
            if (best == null || next.ordinal < best.ordinal) best = next
        }
        return best
    }

    private fun tier(query: PreparedText, text: PreparedText, keyword: Boolean): Tier? {
        val exact = text.compact == query.compact
        val prefix = text.norm.startsWith(query.norm) || text.compact.startsWith(query.compact)
        val word = text.words.any { it.startsWith(query.norm) } ||
            text.wordCompacts.any { it.startsWith(query.compact) }
        val rank = when {
            exact -> 0
            prefix -> 1
            word -> 2
            else -> return null
        }
        return if (keyword) Tier.entries[rank + 3] else Tier.entries[rank]
    }

    private fun prepareText(raw: String): PreparedText {
        val norm = normalize(raw)
        val parts = words(norm)
        return PreparedText(
            norm = norm,
            compact = compact(norm),
            words = parts,
            wordCompacts = parts.map { compact(it) },
        )
    }

    private fun entry(id: String, actions: List<String>, vararg keywords: String) = Entry(
        id = id,
        actions = actions,
        keywords = keywords.toList(),
    )
}
