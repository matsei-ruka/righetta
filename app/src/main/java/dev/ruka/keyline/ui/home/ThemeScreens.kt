package dev.ruka.keyline.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.theme.BgKind
import dev.ruka.keyline.domain.theme.FontChoice
import dev.ruka.keyline.domain.theme.IconStyle
import dev.ruka.keyline.domain.theme.ThemePreset
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.AppRow
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.AppFonts
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.LookBundle
import dev.ruka.keyline.ui.theme.colorsFrom
import dev.ruka.keyline.ui.theme.keylineText

@Composable
fun ThemePickerPane(state: LauncherUiState, actions: LauncherActions) {
    val presets = ThemePreset.entries
    val pager = rememberPagerState(initialPage = state.nav.themeIndex.coerceIn(0, presets.lastIndex)) { presets.size }
    LaunchedEffect(state.nav.themeIndex) {
        val target = state.nav.themeIndex.coerceIn(0, presets.lastIndex)
        if (pager.currentPage != target) pager.animateScrollToPage(target)
    }
    LaunchedEffect(pager.settledPage) {
        if (pager.settledPage != state.nav.themeIndex) actions.onThemeFocused(pager.settledPage)
    }
    // The controls below take the colors of the theme in focus, so the next theme is felt before it is applied.
    val focusIndex = state.nav.themeIndex.coerceIn(0, presets.lastIndex)
    val focusPreset = presets[focusIndex]
    val focusColors = remember(focusPreset, state.preferences.themePreset) {
        colorsFrom(ThemePresets.resolve(themePreviewPrefs(state.preferences, focusPreset)).palette)
    }
    val active = state.preferences.themePreset == focusPreset.name
    val colors = LocalKeylineColors.current
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = "←",
                modifier = Modifier.clickable { actions.showSettings() }.padding(8.dp),
                style = keylineText(colors.foreground, 24.sp),
            )
            BasicText(
                text = "Themes",
                modifier = Modifier.padding(start = 8.dp).weight(1f),
                style = keylineText(colors.foreground, 24.sp, FontWeight.Medium),
            )
            BasicText(
                text = "${focusIndex + 1} / ${presets.size}",
                modifier = Modifier.padding(end = 8.dp),
                style = keylineText(colors.tertiary, 14.sp),
            )
        }
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 48.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            ThemeCard(state, presets[page], selected = page == pager.currentPage)
        }
        PagerDots(count = presets.size, current = focusIndex, accent = focusColors.accent, idle = colors.hairline)
        val applyText = if (state.nav.themeCustomFocus) focusColors.secondary else focusColors.background
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(focusColors.accent)
                .clickable { actions.applyTheme(pager.currentPage) },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                if (active) "Active · tap to reset tweaks" else "Apply ${focusPreset.label()}",
                style = keylineText(applyText, 17.sp, FontWeight.Medium),
                maxLines = 1,
            )
        }
        BasicText(
            text = "Customize",
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { actions.showThemeCustom() }
                .padding(4.dp),
            style = keylineText(
                if (state.nav.themeCustomFocus) colors.accent else colors.secondary,
                15.sp,
            ),
        )
    }
}

@Composable
private fun PagerDots(count: Int, current: Int, accent: androidx.compose.ui.graphics.Color, idle: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val on = index == current
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .width(if (on) 16.dp else 6.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (on) accent else idle),
            )
        }
    }
}

/** A preset as it looks with no personal tweaks, which is what applying it gives. */
internal fun themePreviewPrefs(prefs: UserPreferences, preset: ThemePreset): UserPreferences {
    val spec = ThemePresets.spec(preset)
    return prefs.copy(
        themePreset = preset.name,
        iconStyle = "",
        clockFont = "",
        uiFont = "",
        bgKind = "",
        bgId = "",
        chipShape = "",
        chipColor = 0L,
        accentOverride = 0L,
        themeDim = -1,
        themeBlur = -1,
        wallpaper = true,
        showIcons = spec.iconStyle != IconStyle.TextOnly,
    )
}

@Composable
private fun ThemeCard(state: LauncherUiState, preset: ThemePreset, selected: Boolean) {
    val look = ThemePresets.resolve(themePreviewPrefs(state.preferences, preset))
    val bundle = LookBundle(look, AppFonts.family(look.uiFont), AppFonts.family(look.clockFont))
    val colors = colorsFrom(look.palette)
    val outer = LocalKeylineColors.current
    val density = LocalDensity.current
    val active = state.preferences.themePreset == preset.name
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        Box(
            Modifier
                .width(220.dp)
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.background)
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) colors.accent else colors.hairline,
                    RoundedCornerShape(24.dp),
                ),
        ) {
            CompositionLocalProvider(
                LocalKeylineColors provides colors,
                LocalLook provides bundle,
                LocalDensity provides Density(density.density, fontScale = density.fontScale * 0.72f),
            ) {
                HomeWallpaper()
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp)) {
                    ClockFace()
                    Spacer(Modifier.height(8.dp))
                    val apps = state.homeApps.take(4)
                    if (apps.isEmpty()) {
                        listOf("Phone", "Messages", "Camera").forEach { name ->
                            AppRow(label = name, subtitle = null, selected = false, onClick = {})
                        }
                    } else {
                        apps.forEach { app ->
                            AppRow(
                                label = app.label,
                                subtitle = null,
                                selected = false,
                                onClick = {},
                                packageName = app.packageName,
                                activityName = app.activityName,
                                compact = true,
                                emphasize = false,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = preset.label(),
                style = keylineText(if (selected) colors.accent else outer.foreground, 16.sp, FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (active) {
                BasicText(
                    text = "ACTIVE",
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.accent)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    style = keylineText(colors.background, 10.sp, FontWeight.Medium),
                    maxLines = 1,
                )
            }
            // The palette at a glance: background, text, secondary text and accent.
            Row(Modifier.padding(start = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(colors.background, colors.foreground, colors.secondary, colors.accent).forEach { swatch ->
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, outer.foreground.copy(alpha = 0.35f), CircleShape),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun ThemeCustomizePane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val look = LocalLook.current.look
    val rows = listOf(
        "Icon style" to look.iconStyle.name,
        "Chip shape" to look.chipShape.name,
        "Clock font" to look.clockFont.name,
        "UI font" to look.uiFont.name,
        "Clock size" to "${state.preferences.clockScale.coerceIn(80, 140)}%",
        "Background" to look.bgKind.name,
        "Wallpaper" to look.wallpaperId,
        "Dim" to "${(look.dim * 100).toInt()}",
        "Blur" to "${look.blur.toInt()}",
        "Auto wallpaper" to if (look.autoWallpaper) "On" else "Off",
        "Apply to lock screen" to if (look.systemWallpaper) "On" else "Off",
        "Accent" to if (state.preferences.accentOverride == 0L) "Preset" else "Custom",
    )
    val listState = rememberLazyListState()
    LaunchedEffect(state.nav.themeRow) {
        listState.scrollToItem(state.nav.themeRow.coerceIn(0, rows.lastIndex))
    }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        BasicText("Customize", style = keylineText(colors.foreground, 28.sp, FontWeight.Medium))
        Spacer(Modifier.height(8.dp))
        BasicText("Wallpapers", style = keylineText(colors.tertiary, 13.sp))
        Spacer(Modifier.height(6.dp))
        WallpaperGrid(selected = look.wallpaperId, onPick = actions::onBuiltinWallpaper)
        Spacer(Modifier.height(8.dp))
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            items(rows.size, key = { it }) { index ->
                ChoiceRow(
                    label = rows[index].first,
                    value = rows[index].second,
                    selected = index == state.nav.themeRow,
                    onClick = { actions.onThemeAdjust(index, 1) },
                )
            }
        }
    }
}

@Composable
private fun WallpaperGrid(selected: String, onPick: (String) -> Unit) {
    val colors = LocalKeylineColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        builtinWallpapers.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { id ->
                    val chosen = id == selected
                    Image(
                        painter = painterResource(wallpaperRes(id)),
                        contentDescription = id,
                        contentScale = ContentScale.Crop,
                        alignment = wallpaperAlign(id),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (chosen) Modifier.border(2.dp, colors.accent, RoundedCornerShape(12.dp))
                                else Modifier,
                            )
                            .clickable { onPick(id) },
                    )
                }
            }
        }
    }
}

internal fun ThemePreset.label(): String = when (this) {
    ThemePreset.DefaultDark -> "Default Dark"
    ThemePreset.DefaultLight -> "Default Light"
    ThemePreset.Dusk -> "Dusk"
    ThemePreset.Midnight -> "Midnight"
    ThemePreset.Peach -> "Peach"
    ThemePreset.Forest -> "Forest"
    ThemePreset.Riviera -> "Riviera"
    ThemePreset.Carbon -> "Carbon"
    ThemePreset.Obsidian -> "Obsidian"
    ThemePreset.Aurora -> "Aurora"
    ThemePreset.Atelier -> "Atelier"
    ThemePreset.Ember -> "Ember"
    ThemePreset.Omarchy -> "Omarchy"
    ThemePreset.Atari -> "Atari"
}
