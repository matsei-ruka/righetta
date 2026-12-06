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
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val colors = LocalKeylineColors.current
    val presets = ThemePreset.entries
    val pager = rememberPagerState(initialPage = state.nav.themeIndex.coerceIn(0, presets.lastIndex)) { presets.size }
    LaunchedEffect(state.nav.themeIndex) {
        val target = state.nav.themeIndex.coerceIn(0, presets.lastIndex)
        if (pager.currentPage != target) pager.animateScrollToPage(target)
    }
    LaunchedEffect(pager.settledPage) {
        if (pager.settledPage != state.nav.themeIndex) actions.onThemeFocused(pager.settledPage)
    }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = "←",
                modifier = Modifier.clickable { actions.showSettings() }.padding(8.dp),
                style = keylineText(colors.foreground, 28.sp),
            )
            BasicText(
                text = "Themes",
                modifier = Modifier.padding(start = 8.dp),
                style = keylineText(colors.foreground, 28.sp, FontWeight.Medium),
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
        val applyColor = if (state.nav.themeCustomFocus) colors.secondary else colors.background
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.accent)
                .clickable { actions.applyTheme(pager.currentPage) },
            contentAlignment = Alignment.Center,
        ) {
            BasicText("Apply theme", style = keylineText(applyColor, 18.sp, FontWeight.Medium))
        }
        BasicText(
            text = "Customize",
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { actions.showThemeCustom() }
                .padding(8.dp),
            style = keylineText(
                if (state.nav.themeCustomFocus) colors.accent else colors.secondary,
                16.sp,
            ),
        )
    }
}

@Composable
private fun ThemeCard(state: LauncherUiState, preset: ThemePreset, selected: Boolean) {
    val spec = ThemePresets.spec(preset)
    val previewPrefs = state.preferences.copy(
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
    val look = ThemePresets.resolve(previewPrefs)
    val bundle = LookBundle(look, AppFonts.family(look.uiFont), AppFonts.family(look.clockFont))
    val colors = colorsFrom(look.palette)
    val density = LocalDensity.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .width(220.dp)
                .height(360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.background),
        ) {
            CompositionLocalProvider(
                LocalKeylineColors provides colors,
                LocalLook provides bundle,
                LocalDensity provides Density(density.density, fontScale = density.fontScale * 0.72f),
            ) {
                HomeWallpaper()
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp)) {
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
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = preset.label(),
            style = keylineText(if (selected) colors.accent else LocalKeylineColors.current.foreground, 16.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
        "System wallpaper" to if (look.systemWallpaper) "On" else "Off",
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
        BasicText(
            text = "Left and right change the row. Enter on Wallpaper picks a photo when the background is Gallery.",
            style = keylineText(colors.tertiary, 13.sp),
        )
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

private fun ThemePreset.label(): String = when (this) {
    ThemePreset.DefaultDark -> "Default Dark"
    ThemePreset.DefaultLight -> "Default Light"
    ThemePreset.Dusk -> "Dusk"
    ThemePreset.Midnight -> "Midnight"
    ThemePreset.Peach -> "Peach"
    ThemePreset.Forest -> "Forest"
    ThemePreset.Riviera -> "Riviera"
    ThemePreset.Carbon -> "Carbon"
}
