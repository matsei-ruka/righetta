package dev.ruka.keyline.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import dev.ruka.keyline.ui.components.EdgeScrub
import dev.ruka.keyline.ui.components.SelectionHaptic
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.AppRow
import dev.ruka.keyline.ui.components.QueryLine
import dev.ruka.keyline.ui.components.queryHeaderLine
import dev.ruka.keyline.ui.components.queryHeaderSize
import dev.ruka.keyline.ui.components.TextAction
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.search.SettingsIndex
import dev.ruka.keyline.ui.theme.LocalKeylineColors

@Composable
fun AppsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val query = state.nav.query
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        // Same slot for "Apps" and the query, so a theme font's own line height
        // cannot shift the matches line when the first character arrives.
        Box(
            Modifier
                .fillMaxWidth()
                .height(with(LocalDensity.current) { queryHeaderLine.toDp() }),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                BasicText(
                    text = stringResource(R.string.apps_title),
                    modifier = Modifier.semantics { heading() },
                    style = TextStyle(
                        color = colors.foreground,
                        fontSize = queryHeaderSize,
                        lineHeight = queryHeaderLine,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            } else {
                QueryLine(query)
            }
        }
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = caption(state),
            style = TextStyle(color = colors.tertiary, fontSize = 13.sp),
        )
        Spacer(Modifier.height(8.dp))
        val settings = if (query.isEmpty()) emptyList() else state.settingResults
        val total = state.results.size + settings.size
        val kind = stringResource(R.string.settings_hit_kind)
        val gear = rememberSettingsGear(colors.foreground)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading && total == 0 -> Unit
                state.loadFailed && total == 0 -> {
                    TextAction(stringResource(R.string.try_again), actions::refresh)
                }
                total == 0 -> Unit
                else -> {
                    val listState = rememberLazyListState()
                    val selected = state.nav.listSelection
                    LaunchedEffect(selected, total) {
                        if (total > 0) listState.scrollToItem(selected.coerceIn(0, total - 1))
                    }
                    val pinnedKeys = remember(state.preferences.pinnedOrder) {
                        state.preferences.pinnedOrder.toSet()
                    }
                    SelectionHaptic(selected, state.preferences.scrubHaptics)
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            items(
                                count = total,
                                key = { index ->
                                    if (index < state.results.size) {
                                        state.results[index].key
                                    } else {
                                        "setting:" + settings[index - state.results.size].id
                                    }
                                },
                                contentType = { index ->
                                    if (index < state.results.size) "app" else "setting"
                                },
                            ) { index ->
                                if (index < state.results.size) {
                                    IndexedAppRow(
                                        app = state.results[index],
                                        index = index,
                                        selected = index == selected,
                                        pinned = state.results[index].key in pinnedKeys,
                                        actions = actions,
                                    )
                                } else {
                                    IndexedSettingRow(
                                        hit = settings[index - state.results.size],
                                        index = index,
                                        selected = index == selected,
                                        kind = kind,
                                        gear = gear,
                                        actions = actions,
                                    )
                                }
                            }
                        }
                        EdgeScrub(
                            count = total,
                            launchOnRelease = state.preferences.launchOnRelease,
                            letter = { index ->
                                val label = if (index < state.results.size) {
                                    state.results[index].label
                                } else {
                                    settings[index - state.results.size].title
                                }
                                label.take(1).uppercase()
                            },
                            onSelect = actions::onResultSelect,
                            onLaunch = actions::onResultClick,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .fillMaxWidth(0.40f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexedAppRow(
    app: AppRecord,
    index: Int,
    selected: Boolean,
    pinned: Boolean,
    actions: LauncherActions,
) {
    val onClick = remember(actions, index) { { actions.onResultClick(index) } }
    val onLongClick = remember(actions, index) { { actions.onResultLongClick(index) } }
    AppRow(
        label = app.label,
        subtitle = app.subtitle,
        selected = selected,
        pinned = pinned,
        packageName = app.packageName,
        activityName = app.activityName,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

@Composable
private fun IndexedSettingRow(
    hit: SettingsIndex.Match,
    index: Int,
    selected: Boolean,
    kind: String,
    gear: ImageBitmap,
    actions: LauncherActions,
) {
    val onClick = remember(actions, index) { { actions.onResultClick(index) } }
    AppRow(
        label = hit.title,
        subtitle = kind,
        selected = selected,
        icon = gear,
        onClick = onClick,
    )
}

@Composable
private fun caption(state: LauncherUiState): String {
    val settings = if (state.nav.query.isEmpty()) 0 else state.settingResults.size
    val count = state.results.size + settings
    return when {
        state.loading && count == 0 -> stringResource(R.string.loading_apps)
        state.loadFailed && count == 0 -> stringResource(R.string.apps_failed)
        state.nav.query.isNotEmpty() && count == 0 -> stringResource(R.string.no_matches)
        state.nav.query.isEmpty() -> pluralStringResource(R.plurals.app_count, count, count)
        else -> pluralStringResource(R.plurals.match_count, count, count)
    }
}

@Composable
private fun rememberSettingsGear(color: Color): ImageBitmap {
    val argb = color.value.toLong()
    return remember(argb) {
        val size = 64
        val bitmap = ImageBitmap(size, size)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            this.color = color
            isAntiAlias = true
            style = PaintingStyle.Stroke
            strokeWidth = 5f
            strokeCap = StrokeCap.Round
        }
        val center = size / 2f
        canvas.drawCircle(Offset(center, center), 12f, paint)
        for (step in 0 until 8) {
            canvas.save()
            canvas.translate(center, center)
            canvas.rotate(step * 45f)
            canvas.drawLine(Offset(0f, -16f), Offset(0f, -26f), paint)
            canvas.restore()
        }
        bitmap
    }
}
