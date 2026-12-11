package dev.ruka.keyline.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsIndexTest {
    private val available = SettingsIndex.entries.map { it.id }.toSet()
    private val english by lazy { SettingsIndex.prepare(titles(english = true)) }
    private val italian by lazy { SettingsIndex.prepare(titles(english = false)) }

    @Test
    fun englishQueriesFindTheCuratedPages() {
        assertEquals("bluetooth", first(english, "bluetooth"))
        assertEquals("bluetooth", first(english, "BLUETOOTH"))
        assertEquals("wifi", first(english, "wifi"))
        assertEquals("wifi", first(english, "wi-fi"))
        assertEquals("display", first(english, "display"))
        assertEquals("battery", first(english, "battery"))
        assertEquals("sound", first(english, "volume"))
        assertEquals("notifications", first(english, "notifications"))
        assertEquals("dnd", first(english, "do not disturb"))
        assertEquals("developer", first(english, "developer options"))
        assertEquals("about", first(english, "about phone"))
        assertEquals("night", first(english, "night light"))
        assertEquals(SettingsIndex.RIGHETTA_ID, first(english, "righetta"))
    }

    @Test
    fun italianQueriesAndAccentsMatch() {
        assertEquals("wifi", first(italian, "rete"))
        assertEquals("display", first(italian, "schermo"))
        assertEquals("display", first(italian, "luminosità"))
        assertEquals("display", first(italian, "luminosita"))
        assertEquals("battery", first(italian, "batteria"))
        assertEquals("sound", first(italian, "suono"))
        assertEquals("notifications", first(italian, "notifiche"))
        assertEquals("apps", first(italian, "applicazioni"))
        assertEquals("storage", first(italian, "memoria"))
        assertEquals("location", first(italian, "posizione"))
        assertEquals("security", first(italian, "sicurezza"))
        assertEquals("accessibility", first(italian, "accessibilità"))
        assertEquals("date", first(italian, "data e ora"))
        assertEquals("language", first(italian, "lingua"))
        assertEquals("keyboard", first(italian, "tastiera"))
        assertEquals("developer", first(italian, "opzioni sviluppatore"))
        assertEquals("about", first(italian, "info telefono"))
        assertEquals("airplane", first(italian, "modalità aereo"))
        assertEquals("data", first(italian, "dati mobili"))
        assertEquals("dark", first(italian, "tema scuro"))
        assertEquals("dnd", first(italian, "non disturbare"))
        assertEquals("defaults", first(italian, "app predefinite"))
        assertEquals("wallpaper", first(italian, "sfondo"))
        assertEquals("update", first(italian, "aggiornamento"))
    }

    @Test
    fun genericSettingsOnlyForThePlainQuery() {
        assertEquals(SettingsIndex.GENERIC_ID, first(english, "settings"))
        assertEquals(SettingsIndex.GENERIC_ID, first(italian, "impostazioni"))
        assertFalse(ids(english, "set").contains(SettingsIndex.GENERIC_ID))
        assertFalse(ids(english, "setti").contains(SettingsIndex.GENERIC_ID))
        assertFalse(ids(italian, "impost").contains(SettingsIndex.GENERIC_ID))
    }

    @Test
    fun qualityOrderCapsTheList() {
        val hits = SettingsIndex.match("a", english, available, enabled = true)
        assertTrue(hits.size <= SettingsIndex.LIMIT)
        assertTrue(hits.isNotEmpty())
        val bluetooth = SettingsIndex.match("blue", english, available, enabled = true)
        assertEquals("bluetooth", bluetooth.first().id)
    }

    @Test
    fun unavailableEntriesStayHidden() {
        val hits = SettingsIndex.match("bluetooth", english, setOf("wifi"), enabled = true)
        assertTrue(hits.isEmpty())
    }

    @Test
    fun toggleOffShowsNothing() {
        assertTrue(SettingsIndex.match("bluetooth", english, available, enabled = false).isEmpty())
        assertTrue(SettingsIndex.match("impostazioni", italian, available, enabled = false).isEmpty())
    }

    @Test
    fun settingsFollowApps() {
        assertEquals(
            listOf("Phone", "Messages", "Bluetooth"),
            SettingsIndex.appsThen(listOf("Phone", "Messages"), listOf("Bluetooth")),
        )
    }

    @Test
    fun autoOpenIgnoresSettings() {
        val settingsOnly = listOf(SearchAutoOpen.HitKind.Other, SearchAutoOpen.HitKind.Other)
        assertFalse(
            SearchAutoOpen.decide(
                enabled = true,
                edit = SearchAutoOpen.Edit.Typed,
                hits = settingsOnly,
                query = "bluetooth",
                alreadyLaunched = false,
            ),
        )
        assertTrue(
            SearchAutoOpen.decide(
                enabled = true,
                edit = SearchAutoOpen.Edit.Typed,
                hits = listOf(SearchAutoOpen.HitKind.App) + settingsOnly,
                query = "bluetooth",
                alreadyLaunched = false,
            ),
        )
    }

    private fun first(prepared: SettingsIndex.Prepared, query: String): String =
        SettingsIndex.match(query, prepared, available, enabled = true).first().id

    private fun ids(prepared: SettingsIndex.Prepared, query: String): List<String> =
        SettingsIndex.match(query, prepared, available, enabled = true).map { it.id }

    private fun titles(english: Boolean): Map<String, String> {
        val localized = if (english) englishTitles else italianTitles
        return SettingsIndex.entries.associate { it.id to (localized[it.id] ?: it.id) }
    }

    private val englishTitles = mapOf(
        "bluetooth" to "Bluetooth",
        "wifi" to "Wi-Fi",
        "display" to "Display",
        "battery" to "Battery",
        "sound" to "Sound",
        "notifications" to "Notifications",
        "apps" to "Apps",
        "storage" to "Storage",
        "location" to "Location",
        "security" to "Security",
        "privacy" to "Privacy",
        "accessibility" to "Accessibility",
        "date" to "Date and time",
        "language" to "Language",
        "keyboard" to "Keyboard",
        "developer" to "Developer options",
        "about" to "About phone",
        "nfc" to "NFC",
        "hotspot" to "Hotspot",
        "airplane" to "Airplane mode",
        "data" to "Data usage",
        "vpn" to "VPN",
        "dark" to "Dark theme",
        "night" to "Night light",
        "dnd" to "Do not disturb",
        "defaults" to "Default apps",
        "accounts" to "Accounts",
        "backup" to "Backup",
        "update" to "System update",
        "wallpaper" to "Wallpaper",
        SettingsIndex.RIGHETTA_ID to "Righetta settings",
        SettingsIndex.GENERIC_ID to "Settings",
    )

    private val italianTitles = mapOf(
        "bluetooth" to "Bluetooth",
        "wifi" to "Wi-Fi",
        "display" to "Schermo",
        "battery" to "Batteria",
        "sound" to "Suono",
        "notifications" to "Notifiche",
        "apps" to "Applicazioni",
        "storage" to "Memoria",
        "location" to "Posizione",
        "security" to "Sicurezza",
        "privacy" to "Privacy",
        "accessibility" to "Accessibilità",
        "date" to "Data e ora",
        "language" to "Lingua",
        "keyboard" to "Tastiera",
        "developer" to "Opzioni sviluppatore",
        "about" to "Info telefono",
        "nfc" to "NFC",
        "hotspot" to "Hotspot",
        "airplane" to "Modalità aereo",
        "data" to "Dati mobili",
        "vpn" to "VPN",
        "dark" to "Tema scuro",
        "night" to "Luce notturna",
        "dnd" to "Non disturbare",
        "defaults" to "App predefinite",
        "accounts" to "Account",
        "backup" to "Backup",
        "update" to "Aggiornamento di sistema",
        "wallpaper" to "Sfondo",
        SettingsIndex.RIGHETTA_ID to "Impostazioni di Righetta",
        SettingsIndex.GENERIC_ID to "Impostazioni",
    )
}
