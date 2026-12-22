package dev.ruka.keyline.ui.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText
import dev.ruka.keyline.widget.KeylineAppWidgetHost

@Composable
fun WidgetPickerPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val listState = rememberLazyListState()
    val selected = state.nav.pickerSelection
    LaunchedEffect(selected, state.pickerResults.size) {
        val last = state.pickerResults.lastIndex
        if (last >= 0) listState.scrollToItem(selected.coerceIn(0, last))
    }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = if (state.nav.pickerQuery.isEmpty()) {
                stringResource(R.string.picker_title)
            } else {
                state.nav.pickerQuery
            },
            modifier = Modifier.semantics { heading() },
            style = keylineText(colors.foreground, 28.sp, FontWeight.Medium),
        )
        Spacer(Modifier.height(8.dp))
        if (state.pickerResults.isEmpty()) {
            BasicText(
                text = stringResource(R.string.picker_empty),
                style = keylineText(colors.tertiary, 14.sp),
            )
            return
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(state.pickerResults, key = { _, choice -> choice.id }) { index, choice ->
                ChoiceRow(
                    label = choice.label,
                    value = null,
                    selected = index == selected,
                    onClick = { actions.onPickerClick(index) },
                )
            }
        }
    }
}

@Composable
fun HostedWidget(widget: PlacedWidget, host: KeylineAppWidgetHost) {
    val colors = LocalKeylineColors.current
    val height = when (widget.span) {
        WidgetSpan.Compact -> 72.dp
        WidgetSpan.Regular -> 110.dp
        WidgetSpan.Tall -> 150.dp
    }
    if (!widget.bound) {
        BasicText(
            text = stringResource(R.string.widget_missing),
            modifier = Modifier.height(height),
            style = keylineText(colors.tertiary, 14.sp),
        )
        return
    }
    key(widget.appWidgetId) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
            val widthDp = maxWidth.value.toInt()
            val heightDp = height.value.toInt()
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(widget.appWidgetId)
                    if (info == null) {
                        View(context)
                    } else {
                        host.createView(context, widget.appWidgetId, info).apply {
                            setAppWidget(widget.appWidgetId, info)
                        }
                    }
                },
                update = { view ->
                    // Tell the provider the real size it is drawn at, so it can pick a layout.
                    if (view is AppWidgetHostView) {
                        runCatching { view.updateAppWidgetSize(Bundle(), widthDp, heightDp, widthDp, heightDp) }
                    }
                },
            )
        }
    }
}
