package dev.ruka.keyline.ui.widget

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.NavReducer
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.home.CalendarFace
import dev.ruka.keyline.ui.home.ClockFace
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText
import dev.ruka.keyline.widget.WidgetPreview
import dev.ruka.keyline.widget.WidgetPreviewLoader

/** The loader that fills picker thumbnails. Null shows the icon-and-badge fallback only. */
val LocalWidgetPreviews = staticCompositionLocalOf<WidgetPreviewLoader?> { null }

@Composable
fun WidgetPickerPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val listState = rememberLazyListState()
    val nav = state.nav
    val selected = nav.pickerSelection
    val deck = state.preferences.deck(nav.panel)
    val replacing = deck.getOrNull(nav.pickerReplace)
    LaunchedEffect(selected, state.pickerResults.size) {
        val last = state.pickerResults.lastIndex
        if (last >= 0) listState.scrollToItem(selected.coerceIn(0, last))
    }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = if (replacing != null) {
                stringResource(R.string.picker_replace_title, widgetTitle(replacing))
            } else {
                stringResource(R.string.picker_title)
            },
            modifier = Modifier.semantics { heading() },
            style = keylineText(colors.foreground, 24.sp, FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        if (replacing == null) {
            PlacementBar(state, actions)
        } else {
            BasicText(
                text = stringResource(
                    R.string.picker_replace_sub,
                    panelName(nav.panel),
                    nav.pickerReplace + 1,
                    deck.size,
                ),
                style = keylineText(colors.tertiary, 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = if (nav.pickerQuery.isEmpty()) stringResource(R.string.picker_filter_hint) else "/ " + nav.pickerQuery + "▏",
            style = keylineText(if (nav.pickerQuery.isEmpty()) colors.tertiary else colors.accent, 14.sp),
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        if (state.pickerResults.isEmpty()) {
            BasicText(
                text = stringResource(R.string.picker_empty),
                style = keylineText(colors.tertiary, 14.sp),
            )
            return
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(state.pickerResults, key = { _, choice -> choice.id }) { index, choice ->
                PickerCard(
                    choice = choice,
                    selected = index == selected,
                    onClick = { actions.onPickerClick(index) },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Panel and position the new widget will take, with touch arrows for what Left and Right do on a keyboard. */
@Composable
private fun PlacementBar(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val nav = state.nav
    val deck = state.preferences.deck(nav.panel)
    val position = NavReducer.insertPosition(nav.pickerInsert, deck.size)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text = stringResource(R.string.picker_to), style = keylineText(colors.tertiary, 13.sp))
        HomePanel.entries.forEach { panel ->
            val on = panel == nav.panel
            BasicText(
                text = panelName(panel),
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clickable { actions.onWidgetPanel(panel) }
                    .padding(vertical = 8.dp),
                style = keylineText(if (on) colors.accent else colors.secondary, 15.sp, if (on) FontWeight.Medium else FontWeight.Normal),
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        NudgeButton("◀", enabled = position > 0) { actions.onPickerPlace(-1) }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = positionLabel(deck, position),
            modifier = Modifier.weight(1f),
            style = keylineText(colors.foreground, 15.sp, FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(10.dp))
        NudgeButton("▶", enabled = position < deck.size) { actions.onPickerPlace(1) }
    }
}

@Composable
private fun positionLabel(deck: List<dev.ruka.keyline.domain.widget.PlacedWidget>, position: Int): String = when {
    deck.isEmpty() -> stringResource(R.string.picker_pos_empty)
    position <= 0 -> stringResource(R.string.picker_pos_top)
    position >= deck.size -> stringResource(R.string.picker_pos_bottom)
    else -> stringResource(R.string.picker_pos_after, widgetTitle(deck[position - 1]))
}

@Composable
private fun NudgeButton(glyph: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    Box(
        Modifier
            .size(40.dp)
            .border(1.dp, if (enabled) colors.hairline else colors.hairline.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = glyph,
            style = keylineText(if (enabled) colors.accent else colors.tertiary.copy(alpha = 0.5f), 14.sp),
        )
    }
}

@Composable
private fun PickerCard(choice: WidgetChoice, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.accent.copy(alpha = 0.10f) else colors.foreground.copy(alpha = 0.04f))
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.hairline, shape)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewThumb(choice)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            BasicText(
                text = choice.name,
                style = keylineText(if (selected) colors.accent else colors.foreground, 16.sp, FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (choice.app.isNotEmpty()) {
                BasicText(
                    text = choice.app,
                    style = keylineText(colors.tertiary, 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (choice.sizeLabel.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = choice.sizeLabel,
                    modifier = Modifier
                        .border(1.dp, colors.hairline, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    style = keylineText(colors.secondary, 11.sp),
                )
            }
        }
    }
}

/** The widget's own preview when it has one; Righetta's widgets draw themselves; otherwise icon or initial. */
@Composable
private fun PreviewThumb(choice: WidgetChoice) {
    val colors = LocalKeylineColors.current
    val loader = LocalWidgetPreviews.current
    val preview: WidgetPreview? by produceState(
        initialValue = loader?.cached(choice.provider),
        key1 = choice.provider,
        key2 = loader,
    ) {
        if (choice.kind == WidgetKind.App && loader != null) value = loader.load(choice.provider)
    }
    Box(
        Modifier
            .width(116.dp)
            .height(68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (colors.dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f))
            .border(1.dp, colors.hairline, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val shown = preview
        when {
            choice.kind == WidgetKind.Clock || choice.kind == WidgetKind.Calendar -> {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = density.fontScale * 0.5f)) {
                    Box(Modifier.padding(8.dp), contentAlignment = Alignment.CenterStart) {
                        if (choice.kind == WidgetKind.Clock) {
                            ClockFace(span = WidgetSpan.Compact)
                        } else {
                            CalendarFace(events = emptyList(), granted = true, span = WidgetSpan.Compact)
                        }
                    }
                }
            }
            shown?.image != null -> Image(
                bitmap = shown.image,
                contentDescription = choice.name,
                modifier = Modifier.fillMaxSize().padding(4.dp),
                contentScale = ContentScale.Fit,
            )
            shown?.icon != null -> Image(
                bitmap = shown.icon,
                contentDescription = choice.name,
                modifier = Modifier.size(40.dp),
                contentScale = ContentScale.Fit,
            )
            else -> BasicText(
                text = choice.name.firstOrNull()?.uppercase().orEmpty(),
                style = keylineText(colors.accent, 26.sp, FontWeight.Medium),
            )
        }
    }
}
