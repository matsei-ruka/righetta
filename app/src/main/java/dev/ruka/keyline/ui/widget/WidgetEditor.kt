package dev.ruka.keyline.ui.widget

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.home.WidgetCard
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText

private val DeleteRed = Color(0xFFF7768E)

internal fun panelNameRes(panel: HomePanel): Int = when (panel) {
    HomePanel.Feed -> R.string.panel_feed
    HomePanel.Home -> R.string.panel_home
    HomePanel.Apps -> R.string.panel_apps
}

@Composable
internal fun panelName(panel: HomePanel): String = stringResource(panelNameRes(panel))

/** A short name for a placed widget: Clock, Calendar, or the label the widget's app gives it. */
@Composable
internal fun widgetTitle(widget: PlacedWidget): String {
    val context = LocalContext.current
    val clock = stringResource(R.string.widget_title_clock)
    val calendar = stringResource(R.string.widget_title_calendar)
    return remember(widget.kind, widget.appWidgetId, widget.provider) {
        when (widget.kind) {
            WidgetKind.Clock -> clock
            WidgetKind.Calendar -> calendar
            WidgetKind.App -> runCatching {
                AppWidgetManager.getInstance(context).getAppWidgetInfo(widget.appWidgetId)
                    ?.loadLabel(context.packageManager)?.toString()
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: widget.provider.substringAfterLast('.').ifBlank { "Widget" }
        }
    }
}

private fun spanName(span: WidgetSpan): String = when (span) {
    WidgetSpan.Compact -> "Compact"
    WidgetSpan.Regular -> "Medium"
    WidgetSpan.Tall -> "Tall"
}

/**
 * Where widgets are added, moved, swapped and removed. Every widget has its own control bar, so
 * nothing depends on a key; the same actions are on the keyboard (see the hint line).
 */
@Composable
fun WidgetEditorPane(
    state: LauncherUiState,
    actions: LauncherActions,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
) {
    val colors = LocalKeylineColors.current
    val nav = state.nav
    val deck = state.preferences.deck(nav.panel)
    val selected = nav.widgetSelection
    val listState = rememberLazyListState()
    LaunchedEffect(selected, deck.size, nav.panel) {
        if (deck.isNotEmpty()) listState.animateScrollToItem((selected.coerceIn(0, deck.lastIndex)) * 2 + 1)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = stringResource(R.string.editor_title),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = keylineText(colors.foreground, 24.sp, FontWeight.Medium),
            )
            PillButton(stringResource(R.string.editor_add), onClick = { actions.onWidgetAdd(if (deck.isEmpty()) 0 else (selected + 1).coerceAtMost(deck.size)) })
            Spacer(Modifier.padding(start = 8.dp))
            PillButton(stringResource(R.string.editor_done), filled = true, onClick = { actions.onCommand(KeyCommand.Back) })
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomePanel.entries.forEach { panel ->
                val on = panel == nav.panel
                BasicText(
                    text = panelName(panel) + " (" + state.preferences.deck(panel).size + ")",
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clickable { actions.onWidgetPanel(panel) }
                        .semantics { this.selected = on; role = Role.Tab }
                        .padding(vertical = 10.dp)
                        .drawBehind {
                            if (on) drawLine(colors.accent, androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Offset(size.width, size.height - 2.dp.toPx()), 2.dp.toPx())
                        },
                    style = keylineText(if (on) colors.accent else colors.secondary, 15.sp, if (on) FontWeight.Medium else FontWeight.Normal),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairline))
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (deck.isEmpty()) {
                item(key = "empty") {
                    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
                        BasicText(
                            text = stringResource(R.string.editor_empty, panelName(nav.panel)),
                            style = keylineText(colors.secondary, 15.sp),
                        )
                        Spacer(Modifier.height(12.dp))
                        AddSlot(label = stringResource(R.string.editor_add_first), tall = true) { actions.onWidgetAdd(0) }
                    }
                }
            } else {
                deck.forEachIndexed { index, widget ->
                    item(key = "slot-$index-add") {
                        AddSlot(label = stringResource(R.string.editor_add_here)) { actions.onWidgetAdd(index) }
                    }
                    item(key = widget.slotId) {
                        EditableWidget(
                            index = index,
                            count = deck.size,
                            widget = widget,
                            selected = index == selected,
                            state = state,
                            actions = actions,
                            hostedWidget = hostedWidget,
                        )
                    }
                }
                item(key = "slot-end-add") {
                    AddSlot(label = stringResource(R.string.editor_add_here)) { actions.onWidgetAdd(deck.size) }
                }
            }
        }
        BasicText(
            text = stringResource(R.string.editor_hint),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
            style = keylineText(colors.tertiary, 12.sp).copy(lineHeight = 16.sp),
        )
    }
}

@Composable
private fun EditableWidget(
    index: Int,
    count: Int,
    widget: PlacedWidget,
    selected: Boolean,
    state: LauncherUiState,
    actions: LauncherActions,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
) {
    val colors = LocalKeylineColors.current
    val shape = RoundedCornerShape(10.dp)
    val title = widgetTitle(widget)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.accent.copy(alpha = 0.08f) else colors.foreground.copy(alpha = 0.04f))
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.hairline, shape)
            .semantics { this.selected = selected },
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            WidgetCard(
                widget = widget,
                selected = false,
                editing = false,
                events = state.upcoming,
                calendarGranted = state.calendarGranted,
                eventFocus = -1,
                onEventClick = {},
                onClick = {},
                onLongClick = {},
                hostedWidget = hostedWidget,
                onTimeClick = {},
                onDateClick = {},
                onSwipeDown = {},
            )
            // The widget underneath stays visible but inert: a tap here selects it.
            Box(Modifier.matchParentSize().clickable { actions.onWidgetClick(index) })
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "${index + 1}. $title",
                modifier = Modifier.weight(1f),
                style = keylineText(if (selected) colors.accent else colors.secondary, 13.sp, FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(text = spanName(widget.span), style = keylineText(colors.tertiary, 12.sp))
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ControlButton(stringResource(R.string.widget_up), 0.8f, enabled = index > 0) { actions.onWidgetMove(index, -1) }
            ControlButton(stringResource(R.string.widget_down), 1f, enabled = index < count - 1) { actions.onWidgetMove(index, 1) }
            ControlButton(stringResource(R.string.widget_size), 0.9f) { actions.onWidgetResize(index) }
            ControlButton(stringResource(R.string.widget_replace), 1.45f, tint = colors.accent) { actions.onWidgetReplace(index) }
            ControlButton(stringResource(R.string.widget_delete), 1.2f, tint = DeleteRed) { actions.onWidgetRemove(index) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ControlButton(
    label: String,
    weight: Float,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val colors = LocalKeylineColors.current
    val ink = if (tint == Color.Unspecified) colors.foreground else tint
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .weight(weight)
            .heightIn(min = 44.dp)
            .clip(shape)
            .border(1.dp, if (enabled) ink.copy(alpha = 0.55f) else colors.hairline.copy(alpha = 0.5f), shape)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = keylineText(if (enabled) ink else colors.tertiary.copy(alpha = 0.45f), 12.sp, FontWeight.Medium)
                .copy(textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

@Composable
private fun PillButton(label: String, filled: Boolean = false, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (filled) colors.accent else Color.Transparent)
            .border(1.dp, colors.accent, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = keylineText(if (filled) colors.background else colors.accent, 14.sp, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

@Composable
private fun AddSlot(label: String, tall: Boolean = false, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (tall) 64.dp else 38.dp)
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = colors.accent.copy(alpha = 0.55f),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text = label, style = keylineText(colors.accent, 13.sp, FontWeight.Medium), maxLines = 1)
    }
}
