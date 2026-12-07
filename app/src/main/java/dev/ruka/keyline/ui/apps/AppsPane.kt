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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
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
import dev.ruka.keyline.ui.components.rememberAppIcon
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
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading && state.results.isEmpty() -> Unit
                state.loadFailed && state.results.isEmpty() -> {
                    TextAction(stringResource(R.string.try_again), actions::refresh)
                }
                state.results.isEmpty() -> Unit
                else -> {
                    val listState = rememberLazyListState()
                    val selected = state.nav.listSelection
                    LaunchedEffect(selected, state.results.size) {
                        val last = state.results.lastIndex
                        if (last >= 0) listState.scrollToItem(selected.coerceIn(0, last))
                    }
                    val pinnedKeys = state.preferences.pinnedOrder.toSet()
                    SelectionHaptic(selected, state.preferences.scrubHaptics)
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(state.results, key = { _, app -> app.key }) { index, app ->
                                AppRow(
                                    label = app.label,
                                    subtitle = app.subtitle,
                                    selected = index == selected,
                                    pinned = app.key in pinnedKeys,
                                    packageName = app.packageName,
                                    activityName = app.activityName,
                                    onClick = { actions.onResultClick(index) },
                                    onLongClick = { actions.onResultLongClick(index) },
                                )
                            }
                        }
                        EdgeScrub(
                            count = state.results.size,
                            launchOnRelease = state.preferences.launchOnRelease,
                            letter = { index ->
                                state.results.getOrNull(index)?.label?.take(1)?.uppercase().orEmpty()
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
private fun caption(state: LauncherUiState): String {
    val count = state.results.size
    return when {
        state.loading && count == 0 -> stringResource(R.string.loading_apps)
        state.loadFailed && count == 0 -> stringResource(R.string.apps_failed)
        state.nav.query.isNotEmpty() && count == 0 -> stringResource(R.string.no_matches)
        state.nav.query.isEmpty() -> pluralStringResource(R.plurals.app_count, count, count)
        else -> pluralStringResource(R.plurals.match_count, count, count)
    }
}
