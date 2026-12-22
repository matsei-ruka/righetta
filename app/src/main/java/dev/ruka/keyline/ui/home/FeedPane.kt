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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
    Column(Modifier.fillMaxSize()) {
        WidgetStrip(state.preferences.feedWidgets, hostedWidget)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(stringResource(R.string.feed_title), style = keylineText(colors.tertiary, 12.sp))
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
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { actions.openArticle(article.link) }
                        .padding(vertical = if (hero) 12.dp else 8.dp),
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
                    BasicText(
                        text = if (whenText.isEmpty()) article.source else article.source + "  ·  " + whenText,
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
