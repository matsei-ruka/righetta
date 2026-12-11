package dev.ruka.keyline.data.settings

import dev.ruka.keyline.R
import dev.ruka.keyline.domain.search.SettingsIndex

internal fun settingsTitleRes(id: String): Int = when (id) {
    "bluetooth" -> R.string.settings_hit_bluetooth
    "wifi" -> R.string.settings_hit_wifi
    "display" -> R.string.settings_hit_display
    "battery" -> R.string.settings_hit_battery
    "sound" -> R.string.settings_hit_sound
    "notifications" -> R.string.settings_hit_notifications
    "apps" -> R.string.settings_hit_apps
    "storage" -> R.string.settings_hit_storage
    "location" -> R.string.settings_hit_location
    "security" -> R.string.settings_hit_security
    "privacy" -> R.string.settings_hit_privacy
    "accessibility" -> R.string.settings_hit_accessibility
    "date" -> R.string.settings_hit_date
    "language" -> R.string.settings_hit_language
    "keyboard" -> R.string.settings_hit_keyboard
    "developer" -> R.string.settings_hit_developer
    "about" -> R.string.settings_hit_about
    "nfc" -> R.string.settings_hit_nfc
    "hotspot" -> R.string.settings_hit_hotspot
    "airplane" -> R.string.settings_hit_airplane
    "data" -> R.string.settings_hit_data
    "vpn" -> R.string.settings_hit_vpn
    "dark" -> R.string.settings_hit_dark
    "night" -> R.string.settings_hit_night
    "dnd" -> R.string.settings_hit_dnd
    "defaults" -> R.string.settings_hit_defaults
    "accounts" -> R.string.settings_hit_accounts
    "backup" -> R.string.settings_hit_backup
    "update" -> R.string.settings_hit_update
    "wallpaper" -> R.string.settings_hit_wallpaper
    SettingsIndex.RIGHETTA_ID -> R.string.settings_hit_righetta
    else -> R.string.settings_hit_generic
}
