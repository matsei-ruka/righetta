package dev.ruka.keyline.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.news.ago
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText

@Composable
fun FeedPane(
    state: LauncherUiState,
    actions: LauncherActions,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
    onMenu: (HomeMenuRequest?) -> Unit,
) {
    val colors = LocalKeylineColors.current
    val listState = rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        WidgetStrip(state.preferences.feedWidgets, hostedWidget)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            BasicText(stringResource(R.string.feed_title), style = keylineText(colors.tertiary, 12.sp))
            BasicText(
                text = stringResource(R.string.feed_refresh),
                modifier = Modifier.clickable { actions.refreshNews(force = true) },
                style = keylineText(colors.accent, 12.sp),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (state.articles.isEmpty()) {
            BasicText(
                text = stringResource(if (state.newsOffline) R.string.feed_offline else R.string.feed_empty),
                style = keylineText(colors.secondary, 16.sp),
            )
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(state.articles, key = { it.link }) { article ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { actions.openArticle(article.link) }
                        .padding(vertical = 12.dp),
                ) {
                    BasicText(
                        text = article.title,
                        style = keylineText(colors.foreground, 18.sp, FontWeight.Medium),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        text = article.source + "  ·  " + article.ago(System.currentTimeMillis()),
                        style = keylineText(colors.tertiary, 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = {
                        onMenu(
                            HomeMenuRequest(
                                editing = false,
                                selected = 0,
                                onChoose = { index ->
                                    onMenu(null)
                                    if (index == 0) actions.showSettings() else actions.onCommand(KeyCommand.EditWidgets)
                                },
                                onDismiss = { onMenu(null) },
                            ),
                        )
                    })
                },
        )
    }
}
