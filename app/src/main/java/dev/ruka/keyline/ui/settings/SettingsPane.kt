package dev.ruka.keyline.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.BuildConfig
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.FontScale
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.nav.SettingsRows
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.AppRow
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.update.UpdateStatus

@Composable
fun SettingsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val rows = (0 until SettingsRows.COUNT).toList()
    val listState = rememberLazyListState()
    val selected = state.nav.settingsRow
    LaunchedEffect(selected) {
        listState.scrollToItem(selected.coerceIn(0, rows.lastIndex))
    }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.settings_title),
            modifier = Modifier.semantics { heading() },
            style = TextStyle(
                color = colors.foreground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            items(rows, key = { it }) { row ->
                val stepped = row == SettingsRows.HOME_COUNT || row == SettingsRows.GRID_COUNT
                ChoiceRow(
                    label = settingsLabel(row),
                    value = settingsValue(state, row),
                    selected = row == selected,
                    onClick = { actions.onSettingsClick(row) },
                    onDecrease = if (stepped) ({ actions.onSettingsAdjust(row, -1) }) else null,
                    onIncrease = if (stepped) ({ actions.onSettingsAdjust(row, 1) }) else null,
                )
            }
        }
        BasicText(
            text = stringResource(R.string.about_version, stringResource(R.string.app_name), BuildConfig.VERSION_NAME),
            style = TextStyle(color = colors.tertiary, fontSize = 13.sp),
        )
        BasicText(
            text = stringResource(R.string.about_author),
            style = TextStyle(color = colors.tertiary, fontSize = 13.sp),
        )
        BasicText(
            text = stringResource(R.string.about_icons),
            style = TextStyle(color = colors.tertiary, fontSize = 13.sp),
        )
        settingsStatus(state.updateStatus)?.let { line ->
            Spacer(Modifier.height(6.dp))
            BasicText(text = line, style = TextStyle(color = colors.secondary, fontSize = 13.sp))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun HiddenPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.hidden_title),
            modifier = Modifier.semantics { heading() },
            style = TextStyle(
                color = colors.foreground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(Modifier.height(12.dp))
        if (state.hidden.isEmpty()) {
            BasicText(
                text = stringResource(R.string.hidden_empty),
                style = TextStyle(color = colors.secondary, fontSize = 16.sp),
            )
            return
        }
        val listState = rememberLazyListState()
        val selected = state.nav.hiddenSelection
        LaunchedEffect(selected, state.hidden.size) {
            val last = state.hidden.lastIndex
            if (last >= 0) listState.scrollToItem(selected.coerceIn(0, last))
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(state.hidden.size, key = { state.hidden[it].key }) { index ->
                val app = state.hidden[index]
                AppRow(
                    label = app.label,
                    subtitle = app.packageName,
                    selected = index == selected,
                    onClick = { actions.onHiddenClick(index) },
                )
            }
        }
    }
}

@Composable
private fun settingsLabel(row: Int): String = when (row) {
    SettingsRows.ACCENT -> stringResource(R.string.settings_accent)
    SettingsRows.FONT -> stringResource(R.string.settings_font)
    SettingsRows.HIDDEN -> stringResource(R.string.settings_hidden)
    SettingsRows.THEME -> stringResource(R.string.settings_theme)
    SettingsRows.WALLPAPER -> stringResource(R.string.settings_wallpaper)
    SettingsRows.HOME_COUNT -> stringResource(R.string.settings_home_count)
    SettingsRows.ICONS -> stringResource(R.string.settings_icons)
    SettingsRows.USAGE -> stringResource(R.string.settings_usage)
    SettingsRows.AUTO_UPDATE -> stringResource(R.string.settings_auto_update)
    SettingsRows.CHECK_UPDATE -> stringResource(R.string.settings_check_update)
    SettingsRows.INSTALL_PING -> stringResource(R.string.settings_install_ping)
    SettingsRows.GRID_COUNT -> stringResource(R.string.settings_grid)
    SettingsRows.GESTURES -> stringResource(R.string.settings_gestures)
    SettingsRows.FEEDS -> stringResource(R.string.settings_feeds)
    SettingsRows.THEMES -> stringResource(R.string.settings_themes)
    SettingsRows.SCRUB_HAPTICS -> stringResource(R.string.settings_scrub_haptics)
    SettingsRows.LAUNCH_ON_RELEASE -> stringResource(R.string.settings_launch_on_release)
    SettingsRows.AUTO_OPEN_SINGLE -> stringResource(R.string.settings_auto_open_single)
    SettingsRows.SHOW_SETTINGS -> stringResource(R.string.settings_show_settings)
    SettingsRows.SHOW_CONTACTS -> stringResource(R.string.settings_show_contacts)
    SettingsRows.SHORTCUTS -> stringResource(R.string.settings_shortcuts)
    SettingsRows.BACKUP -> stringResource(R.string.settings_backup)
    SettingsRows.UPDATE_LOG -> stringResource(R.string.settings_update_log)
    else -> ""
}

@Composable
private fun settingsValue(state: LauncherUiState, row: Int): String = when (row) {
    SettingsRows.ACCENT -> state.preferences.accent.label()
    SettingsRows.FONT -> state.preferences.fontScale.label()
    SettingsRows.HIDDEN -> state.hidden.size.toString()
    SettingsRows.THEME -> when (state.preferences.theme) {
        ThemeMode.Dark -> stringResource(R.string.theme_dark)
        ThemeMode.Light -> stringResource(R.string.theme_light)
    }
    SettingsRows.WALLPAPER -> stringResource(if (state.preferences.wallpaper) R.string.value_on else R.string.value_off)
    SettingsRows.HOME_COUNT -> {
        val shown = state.preferences.homeCount.coerceAtMost(state.homeFit)
        if (state.homeFit < dev.ruka.keyline.domain.home.FrequentApps.MAX_COUNT) {
            stringResource(R.string.settings_home_fits, shown, state.homeFit)
        } else {
            shown.toString()
        }
    }
    SettingsRows.ICONS -> stringResource(if (state.preferences.showIcons) R.string.value_on else R.string.value_off)
    SettingsRows.USAGE -> stringResource(if (state.usageGranted) R.string.value_on else R.string.value_off)
    SettingsRows.AUTO_UPDATE -> stringResource(if (state.preferences.autoUpdateCheck) R.string.value_on else R.string.value_off)
    SettingsRows.INSTALL_PING -> stringResource(if (state.preferences.installPing) R.string.value_on else R.string.value_off)
    SettingsRows.GRID_COUNT -> state.preferences.gridCount.toString()
    SettingsRows.THEMES -> dev.ruka.keyline.domain.theme.ThemePresets.resolve(state.preferences).preset.name
    SettingsRows.SCRUB_HAPTICS -> stringResource(if (state.preferences.scrubHaptics) R.string.value_on else R.string.value_off)
    SettingsRows.LAUNCH_ON_RELEASE -> stringResource(if (state.preferences.launchOnRelease) R.string.value_on else R.string.value_off)
    SettingsRows.AUTO_OPEN_SINGLE -> stringResource(if (state.preferences.searchAutoOpenSingle) R.string.value_on else R.string.value_off)
    SettingsRows.SHOW_SETTINGS -> stringResource(if (state.preferences.searchShowSettings) R.string.value_on else R.string.value_off)
    SettingsRows.SHOW_CONTACTS -> stringResource(if (state.preferences.searchShowContacts && state.contactsGranted) R.string.value_on else R.string.value_off)
    SettingsRows.SHORTCUTS -> state.preferences.keyboardShortcuts.size.toString()
    SettingsRows.BACKUP -> "JSON"
    else -> ""
}

@Composable
private fun settingsStatus(status: UpdateStatus): String? = when (status) {
    UpdateStatus.Checking -> stringResource(R.string.update_checking)
    UpdateStatus.UpToDate -> stringResource(R.string.update_up_to_date)
    UpdateStatus.Failed -> stringResource(R.string.update_failed)
    UpdateStatus.NeedPermission -> stringResource(R.string.update_permission)
    UpdateStatus.ChecksumMismatch -> stringResource(R.string.update_checksum)
    UpdateStatus.NotKeyline -> stringResource(R.string.update_signature)
    UpdateStatus.Downloading -> stringResource(R.string.update_downloading)
    UpdateStatus.Idle -> null
}

@Composable
private fun Accent.label(): String = when (this) {
    Accent.Amber -> stringResource(R.string.accent_amber)
    Accent.Ice -> stringResource(R.string.accent_ice)
    Accent.Lime -> stringResource(R.string.accent_lime)
    Accent.Rose -> stringResource(R.string.accent_rose)
    Accent.Violet -> stringResource(R.string.accent_violet)
}

@Composable
private fun FontScale.label(): String = when (this) {
    FontScale.Small -> stringResource(R.string.font_small)
    FontScale.Default -> stringResource(R.string.font_default)
    FontScale.Large -> stringResource(R.string.font_large)
}
