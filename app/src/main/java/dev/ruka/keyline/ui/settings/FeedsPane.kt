package dev.ruka.keyline.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.LocalKeylineColors

@Composable
fun FeedsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val urls = state.preferences.feedUrls.ifEmpty { listOf(stringResource(R.string.feed_default_url)) }
    val topics = state.preferences.feedTopics
    val rows = urls + topics.map { stringResource(R.string.feed_topic_row, it) } + listOf(
        stringResource(R.string.feed_add),
        stringResource(R.string.feed_add_topic),
    )
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.feeds_title),
            modifier = Modifier.semantics { heading() },
            style = TextStyle(color = colors.foreground, fontSize = 28.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(Modifier.height(12.dp))
        if (state.nav.feedAdding) {
            BasicText(
                text = if (state.nav.feedTopic) stringResource(R.string.feed_type_topic) else stringResource(R.string.feed_type_url),
                style = TextStyle(color = colors.secondary, fontSize = 14.sp),
            )
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = state.nav.feedQuery.ifEmpty { "…" },
                style = TextStyle(color = colors.accent, fontSize = 18.sp),
            )
            return
        }
        rows.forEachIndexed { index, label ->
            ChoiceRow(
                label = label,
                value = null,
                selected = index == state.nav.feedRow,
                onClick = { actions.onFeedRow(index) },
            )
        }
    }
}
