package dev.ruka.keyline.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import dev.ruka.keyline.domain.nav.HomePanel
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.data.news.StoryImages
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.news.FeedCatalog
import dev.ruka.keyline.domain.news.ago
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FeedPane(
    state: LauncherUiState,
    actions: LauncherActions,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
    onMenu: (HomeMenuRequest?) -> Unit,
) {
    val colors = LocalKeylineColors.current
    val listState = rememberLazyListState()
    val focus = state.nav.feedFocus.coerceIn(0, (state.articles.size - 1).coerceAtLeast(0))
    val keyboardOn = state.nav.panel == HomePanel.Feed && state.articles.isNotEmpty()
    // Keep the story the keyboard is on in view.
    LaunchedEffect(focus, keyboardOn, listState.layoutInfo.totalItemsCount) {
        val info = listState.layoutInfo
        if (keyboardOn && info.visibleItemsInfo.isNotEmpty()) {
            val item = info.visibleItemsInfo.firstOrNull { it.index == focus }
            when {
                item == null || item.offset < info.viewportStartOffset -> listState.animateScrollToItem(focus)
                item.offset + item.size > info.viewportEndOffset ->
                    listState.animateScrollBy((item.offset + item.size - info.viewportEndOffset).toFloat())
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        WidgetStrip(state.preferences.feedWidgets, hostedWidget)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(
                text = if (state.articles.isEmpty()) stringResource(R.string.feed_title) else stringResource(R.string.feed_count, state.articles.size),
                style = keylineText(colors.tertiary, 12.sp),
            )
            BasicText(
                text = stringResource(if (state.newsLoading) R.string.feed_loading_short else R.string.feed_refresh),
                modifier = Modifier.clickable(enabled = !state.newsLoading) { actions.refreshNews(force = true) },
                style = keylineText(if (state.newsLoading) colors.tertiary else colors.accent, 12.sp),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (state.articles.isEmpty()) {
            val noFeeds = FeedCatalog.enabled(state.preferences.disabledFeeds).isEmpty() &&
                state.preferences.feedUrls.isEmpty() && state.preferences.feedTopics.isEmpty()
            val message = when {
                state.newsLoading -> R.string.feed_loading
                noFeeds -> R.string.feed_none_on
                state.newsOffline -> R.string.feed_offline
                else -> R.string.feed_empty
            }
            BasicText(
                text = stringResource(message),
                style = keylineText(colors.secondary, 16.sp),
            )
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
            itemsIndexed(state.articles, key = { _, article -> article.link }) { index, article ->
                val hero = index < 2
                val focused = keyboardOn && index == focus
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (focused) {
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.accent.copy(alpha = 0.10f))
                                    .border(1.dp, colors.accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                            },
                        )
                        .clickable { actions.openArticle(article.link) }
                        .padding(horizontal = if (focused) 6.dp else 0.dp, vertical = if (hero) 12.dp else 8.dp),
                ) {
                    if (hero) {
                        StoryPicture(article, 320.dp, 168.dp, fillWidth = true)
                        Spacer(Modifier.height(8.dp))
                        BasicText(
                            text = article.title,
                            style = keylineText(colors.foreground, 20.sp, FontWeight.Medium),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StoryPicture(article, 84.dp, 84.dp, fillWidth = false)
                            Column(Modifier.weight(1f)) {
                                BasicText(
                                    text = article.title,
                                    style = keylineText(colors.foreground, 16.sp, FontWeight.Medium),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val whenText = article.ago(System.currentTimeMillis())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicText(
                            text = article.source.uppercase(),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.accent.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            style = keylineText(colors.accent, 10.sp, FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (whenText.isNotEmpty()) {
                            BasicText(
                                text = "  ·  " + if (whenText == "now") "just now" else "$whenText ago",
                                style = keylineText(colors.tertiary, 12.sp),
                                maxLines = 1,
                            )
                        }
                    }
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
                                    when (index) {
                                        0 -> actions.showSettings()
                                        2 -> actions.showThemes()
                                        else -> actions.onCommand(KeyCommand.EditWidgets)
                                    }
                                },
                                onDismiss = { onMenu(null) },
                                info = homeMenuInfo(state),
                            ),
                        )
                    })
                },
        )
    }
}

private sealed interface Picture {
    data object Pending : Picture
    data object Empty : Picture
    data class Ready(val image: ImageBitmap) : Picture
}

@Composable
private fun StoryPicture(article: Article, width: Dp, height: Dp, fillWidth: Boolean) {
    val colors = LocalKeylineColors.current
    val context = LocalContext.current
    val px = with(LocalDensity.current) { width.roundToPx().coerceAtLeast(1) }
    val picture by produceState<Picture>(Picture.Pending, article.link, article.imageUrl, px) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = StoryImages.load(context, article.imageUrl, article.link, px)
                if (bitmap == null) Picture.Empty else Picture.Ready(bitmap.asImageBitmap())
            }.getOrDefault(Picture.Empty)
        }
    }
    val showPlaceholder = picture is Picture.Pending && !article.imageUrl.isNullOrBlank()
    val ready = picture as? Picture.Ready
    if (ready == null && !showPlaceholder) return
    Box(
        Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(width).padding(end = 12.dp))
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.hairline),
    ) {
        if (ready != null) {
            Image(
                bitmap = ready.image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
