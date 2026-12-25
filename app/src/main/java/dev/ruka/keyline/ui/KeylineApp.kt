package dev.ruka.keyline.ui

import androidx.activity.compose.BackHandler
import dev.ruka.keyline.applyTransparentSystemBars
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.ui.apps.ActionsPane
import dev.ruka.keyline.ui.apps.AppsPane
import dev.ruka.keyline.ui.components.Hairline
import dev.ruka.keyline.ui.components.TextAction
import dev.ruka.keyline.ui.home.HomeDeck
import dev.ruka.keyline.ui.home.HomeMenuOverlay
import dev.ruka.keyline.ui.home.HomeMenuRequest
import dev.ruka.keyline.ui.home.HomePane
import dev.ruka.keyline.ui.home.HomeWallpaper
import dev.ruka.keyline.ui.update.UpdatePrompt
import dev.ruka.keyline.ui.settings.FeedsPane
import dev.ruka.keyline.ui.settings.GesturesPane
import dev.ruka.keyline.ui.settings.HiddenPane
import dev.ruka.keyline.ui.settings.BackupPane
import dev.ruka.keyline.ui.settings.SettingsPane
import dev.ruka.keyline.ui.settings.ShortcutsPane
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.ui.home.ThemeCustomizePane
import dev.ruka.keyline.ui.home.ThemePickerPane
import dev.ruka.keyline.ui.theme.AppFonts
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.LookBundle
import dev.ruka.keyline.ui.theme.colorsFrom
import dev.ruka.keyline.ui.theme.keylineText
import dev.ruka.keyline.ui.widget.HostedWidget
import dev.ruka.keyline.ui.widget.LocalWidgetPreviews
import dev.ruka.keyline.ui.widget.WidgetEditorPane
import dev.ruka.keyline.ui.widget.WidgetPickerPane
import dev.ruka.keyline.widget.WidgetPreviewLoader
import dev.ruka.keyline.widget.KeylineAppWidgetHost

@Composable
fun KeylineApp(
    state: LauncherUiState,
    actions: LauncherActions,
    widgetHost: KeylineAppWidgetHost,
    widgetPreviews: WidgetPreviewLoader? = null,
) {
    val look = remember(state.preferences) { ThemePresets.resolve(state.preferences) }
    val colors = remember(look) { colorsFrom(look.palette) }
    val fonts = remember(look) {
        LookBundle(look, AppFonts.family(look.uiFont), AppFonts.family(look.clockFont))
    }
    val activity = LocalContext.current as? androidx.activity.ComponentActivity
    LaunchedEffect(colors.dark) {
        activity?.applyTransparentSystemBars(darkIcons = !colors.dark)
    }
    val density = LocalDensity.current
    val scaled = remember(density.density, density.fontScale, state.preferences.fontScale) {
        Density(
            density = density.density,
            fontScale = density.fontScale * state.preferences.fontScale.multiplier,
        )
    }
    CompositionLocalProvider(
        LocalKeylineColors provides colors,
        LocalLook provides fonts,
        LocalDensity provides scaled,
    ) {
        BackHandler { actions.onCommand(KeyCommand.Back) }
        val showWallpaper = state.preferences.wallpaper &&
            (state.nav.page == Page.Home || state.nav.page == Page.Widgets)
        val homeMenu = remember { mutableStateOf<HomeMenuRequest?>(null) }
        val publishMenu = remember<(HomeMenuRequest?) -> Unit> { { homeMenu.value = it } }
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (homeMenu.value != null) Modifier.blur(16.dp) else Modifier),
            ) {
            if (showWallpaper) HomeWallpaper()
            val pagePlate = state.nav.page != Page.Home && state.nav.page != Page.Widgets
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (pagePlate) Modifier.background(colors.background) else Modifier)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp),
            ) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (state.nav.page) {
                        Page.Home -> HomeDeck(
                            state,
                            actions,
                            onMenu = publishMenu,
                            captureKeys = state.updateOffer == null,
                            hostedWidget = { HostedWidget(it, widgetHost) },
                        )
                        Page.Widgets -> WidgetEditorPane(
                            state,
                            actions,
                            hostedWidget = { HostedWidget(it, widgetHost) },
                        )
                        Page.WidgetPicker -> CompositionLocalProvider(LocalWidgetPreviews provides widgetPreviews) {
                            WidgetPickerPane(state, actions)
                        }
                        Page.Apps -> AppsPane(state, actions)
                        Page.Settings -> SettingsPane(state, actions)
                        Page.Gestures -> GesturesPane(state, actions)
                        Page.Feeds -> FeedsPane(state, actions)
                        Page.Themes -> ThemePickerPane(state, actions)
                        Page.ThemeCustom -> ThemeCustomizePane(state, actions)
                        Page.Shortcuts -> ShortcutsPane(state, actions)
                        Page.Backup -> BackupPane(state, actions)
                        Page.Hidden -> HiddenPane(state, actions)
                        Page.Actions -> ActionsPane(state, actions)
                    }
                }
                if (state.nav.page != Page.Home && state.nav.page != Page.Widgets) {
                    Footer(state, actions)
                }
            }
            if (state.notice == Notice.WallpaperApplied || state.notice == Notice.WallpaperRefused) {
                BasicText(
                    text = when (state.notice) {
                        Notice.WallpaperApplied -> stringResource(R.string.notice_wallpaper_applied)
                        Notice.WallpaperRefused -> stringResource(
                            R.string.notice_wallpaper_refused,
                            state.noticeDetail.orEmpty(),
                        )
                        else -> ""
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                        .background(colors.background, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    style = keylineText(colors.accent, 15.sp),
                )
            }
            state.pinFlashPinned?.let { pinned ->
                BasicText(
                    text = stringResource(if (pinned) R.string.note_pinned else R.string.note_unpinned),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 8.dp, end = 16.dp)
                        .background(colors.background, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    style = keylineText(colors.accent, 13.sp),
                )
            }
            }
            homeMenu.value?.let { HomeMenuOverlay(it) }
            state.updateOffer?.let { offer ->
                if (state.updateConsole == null) {
                    UpdatePrompt(manifest = offer, status = state.updateStatus, actions = actions)
                }
            }
            state.updateConsole?.let {
                dev.ruka.keyline.ui.update.UpdateConsole(state, actions)
            }
            if (state.gestureHint) {
                AccessibilityHint(onOpen = actions::openAccessibilitySettings, onLater = actions::dismissGestureHint)
            }
        }
    }
}

@Composable
private fun AccessibilityHint(onOpen: () -> Unit, onLater: () -> Unit) {
    val colors = LocalKeylineColors.current
    val plate = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onLater),
        contentAlignment = Alignment.Center,
    ) {
    Column(
        Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .shadow(8.dp, androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(colors.background)
            .clickable(interactionSource = plate, indication = null) {}
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        BasicText(
            text = stringResource(R.string.accessibility_title),
            style = keylineText(colors.foreground, 28.sp),
        )
        Spacer(Modifier.height(12.dp))
        BasicText(
            text = stringResource(R.string.accessibility_body),
            style = keylineText(colors.secondary, 16.sp),
        )
        Spacer(Modifier.height(20.dp))
        TextAction(stringResource(R.string.accessibility_open), onOpen)
        TextAction(stringResource(R.string.accessibility_later), onLater)
    }
    }
}

@Composable
private fun Footer(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val hint: Int? = when (state.nav.page) {
        Page.Home -> R.string.hint_home
        Page.Widgets -> R.string.hint_widgets
        Page.WidgetPicker -> R.string.hint_picker
        Page.Apps -> if (state.nav.query.isEmpty()) R.string.hint_apps else R.string.hint_search
        Page.Settings -> null
        Page.Gestures -> null
        Page.Feeds -> null
        Page.Themes -> null
        Page.ThemeCustom -> null
        Page.Shortcuts -> null
        Page.Backup -> null
        Page.Hidden -> R.string.hint_hidden
        Page.Actions -> R.string.hint_actions
    }
    val message = when (state.notice) {
        Notice.OpenFailed -> stringResource(R.string.notice_open_failed)
        Notice.SaveFailed -> stringResource(R.string.notice_save_failed)
        Notice.WallpaperApplied -> stringResource(R.string.notice_wallpaper_applied)
        Notice.WallpaperRefused -> stringResource(R.string.notice_wallpaper_refused, state.noticeDetail.orEmpty())
        Notice.BackupExported -> state.noticeDetail ?: stringResource(R.string.notice_backup_exported)
        Notice.BackupRestored -> state.noticeDetail ?: stringResource(R.string.notice_backup_restored)
        Notice.BackupFailed -> state.noticeDetail ?: stringResource(R.string.notice_backup_failed)
        null -> hint?.let { stringResource(it) }.orEmpty()
    }
    val messageColor = if (state.notice != null) colors.accent else colors.tertiary
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
        Hairline()
        Spacer(Modifier.height(8.dp))
        if (message.isNotEmpty()) {
            BasicText(
                text = message,
                style = TextStyle(
                    color = messageColor,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontFamily = LocalLook.current.uiFamily,
                ),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state.nav.page) {
                Page.Home -> {
                    TextAction(stringResource(R.string.nav_apps), actions::showApps)
                    TextAction(stringResource(R.string.nav_widgets)) { actions.onCommand(KeyCommand.EditWidgets) }
                    TextAction(stringResource(R.string.nav_settings), actions::showSettings)
                }
                Page.Widgets -> {
                    TextAction(stringResource(R.string.nav_back)) { actions.onCommand(KeyCommand.Back) }
                    TextAction(stringResource(R.string.nav_add)) { actions.onCommand(KeyCommand.Insert) }
                }
                Page.WidgetPicker -> {
                    TextAction(stringResource(R.string.nav_back)) { actions.onCommand(KeyCommand.Back) }
                    TextAction(stringResource(R.string.nav_add)) { actions.onCommand(KeyCommand.Confirm) }
                }
                Page.Apps -> {
                    TextAction(stringResource(R.string.nav_home), actions::showHome)
                    TextAction(stringResource(R.string.nav_settings), actions::showSettings)
                }
                Page.Settings, Page.Hidden, Page.Gestures, Page.Feeds, Page.Themes, Page.ThemeCustom, Page.Shortcuts, Page.Backup -> {
                    TextAction(stringResource(R.string.nav_home), actions::showHome)
                    TextAction(stringResource(R.string.nav_apps), actions::showApps)
                }
                Page.Actions -> {
                    TextAction(stringResource(R.string.nav_back)) { actions.onCommand(KeyCommand.Back) }
                    TextAction(stringResource(R.string.nav_settings), actions::showSettings)
                }
            }
        }
    }
}
