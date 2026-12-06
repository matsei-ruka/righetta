package dev.ruka.keyline.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.news.FeedCatalog
import dev.ruka.keyline.domain.news.FeedCategory
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.LocalKeylineColors

private sealed interface FeedVisual {
    data class Header(val label: String) : FeedVisual
    data class Row(val index: Int, val label: String, val value: String?) : FeedVisual
}

@Composable
fun FeedsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    if (state.nav.feedAdding) {
        Column(Modifier.fillMaxSize().background(colors.background).padding(top = 8.dp)) {
            BasicText(
                text = stringResource(R.string.feeds_title),
                modifier = Modifier.semantics { heading() },
                style = TextStyle(color = colors.foreground, fontSize = 28.sp, fontWeight = FontWeight.Medium),
            )
            Spacer(Modifier.height(12.dp))
            BasicText(
                text = if (state.nav.feedTopic) stringResource(R.string.feed_type_topic) else stringResource(R.string.feed_type_url),
                style = TextStyle(color = colors.secondary, fontSize = 14.sp),
            )
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = state.nav.feedQuery.ifEmpty { "…" },
                style = TextStyle(color = colors.accent, fontSize = 18.sp),
            )
        }
        return
    }
    val on = stringResource(R.string.value_on)
    val off = stringResource(R.string.value_off)
    val visuals = feedVisuals(state, on, off)
    val listState = rememberLazyListState()
    LaunchedEffect(state.nav.feedRow, visuals.size) {
        val visual = visuals.indexOfFirst { it is FeedVisual.Row && it.index == state.nav.feedRow }
        if (visual >= 0) listState.animateScrollToItem(visual)
    }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.feeds_title),
            modifier = Modifier.semantics { heading() },
            style = TextStyle(color = colors.foreground, fontSize = 28.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            itemsIndexed(visuals) { _, row ->
                when (row) {
                    is FeedVisual.Header -> BasicText(
                        text = row.label,
                        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                        style = TextStyle(color = colors.tertiary, fontSize = 13.sp),
                    )
                    is FeedVisual.Row -> ChoiceRow(
                        label = row.label,
                        value = row.value,
                        selected = row.index == state.nav.feedRow,
                        onClick = { actions.onFeedRow(row.index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun feedVisuals(state: LauncherUiState, on: String, off: String): List<FeedVisual> {
    val disabled = state.preferences.disabledFeeds
    return buildList {
        var category: FeedCategory? = null
        FeedCatalog.sources.forEachIndexed { index, source ->
            if (source.category != category) {
                category = source.category
                add(FeedVisual.Header(categoryLabel(source.category)))
            }
            add(FeedVisual.Row(index, source.name, if (source.id in disabled) off else on))
        }
        val customStart = FeedCatalog.sources.size
        add(FeedVisual.Header(stringResource(R.string.feed_yours)))
        state.preferences.feedUrls.forEachIndexed { index, url ->
            add(FeedVisual.Row(customStart + index, url, null))
        }
        val topicStart = customStart + state.preferences.feedUrls.size
        state.preferences.feedTopics.forEachIndexed { index, topic ->
            add(FeedVisual.Row(topicStart + index, stringResource(R.string.feed_topic_row, topic), null))
        }
        val addUrl = topicStart + state.preferences.feedTopics.size
        add(FeedVisual.Row(addUrl, stringResource(R.string.feed_add), null))
        add(FeedVisual.Row(addUrl + 1, stringResource(R.string.feed_add_topic), null))
    }
}

@Composable
private fun categoryLabel(category: FeedCategory): String = when (category) {
    FeedCategory.Uae -> stringResource(R.string.feed_cat_uae)
    FeedCategory.World -> stringResource(R.string.feed_cat_world)
    FeedCategory.Italy -> stringResource(R.string.feed_cat_italy)
    FeedCategory.Business -> stringResource(R.string.feed_cat_business)
}
