package dev.ruka.keyline.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import dev.ruka.keyline.domain.nav.HomePanel
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.domain.theme.IconStyle
import dev.ruka.keyline.ui.components.ThemedIcon
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.keylineText

@Composable
fun AppGridPane(
    state: LauncherUiState,
    actions: LauncherActions,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
    onMenu: (HomeMenuRequest?) -> Unit,
    previewIcon: ImageBitmap? = null,
) {
    val colors = LocalKeylineColors.current
    val gridState = rememberLazyGridState()
    val focus = state.nav.gridFocus.coerceIn(0, (state.gridApps.size - 1).coerceAtLeast(0))
    val keyboardOn = state.nav.panel == HomePanel.Apps && state.gridApps.isNotEmpty()
    // Scroll the grid so the tile the keyboard is on never leaves the screen.
    LaunchedEffect(focus, keyboardOn, gridState.layoutInfo.totalItemsCount) {
        val info = gridState.layoutInfo
        if (keyboardOn && info.visibleItemsInfo.isNotEmpty()) {
            val tile = info.visibleItemsInfo.firstOrNull { it.index == focus }
            when {
                tile == null || tile.offset.y < info.viewportStartOffset -> gridState.animateScrollToItem(focus)
                tile.offset.y + tile.size.height > info.viewportEndOffset ->
                    gridState.animateScrollBy((tile.offset.y + tile.size.height - info.viewportEndOffset).toFloat())
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(state.gridApps, key = { _, app -> app.key }) { index, app ->
                val focused = keyboardOn && index == focus
                Column(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (focused) {
                                Modifier
                                    .background(colors.accent.copy(alpha = 0.12f))
                                    .border(1.dp, colors.accent.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                            } else {
                                Modifier
                            },
                        )
                        .combinedClickable(
                            onClick = { actions.onGridClick(index) },
                            onLongClick = { actions.onGridLongClick(index) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (LocalLook.current.look.iconStyle != IconStyle.TextOnly) {
                        ThemedIcon(app.packageName, app.activityName, 44.dp, preview = previewIcon, padEnd = false)
                    }
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        text = app.label,
                        style = keylineText(colors.foreground, 12.sp).copy(textAlign = TextAlign.Center),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        WidgetStrip(state.preferences.appsWidgets, hostedWidget)
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = {
                        onMenu(HomeMenuRequest(false, 0, { index ->
                            onMenu(null)
                            when (index) {
                                0 -> actions.showSettings()
                                2 -> actions.showThemes()
                                else -> actions.onCommand(dev.ruka.keyline.domain.input.KeyCommand.EditWidgets)
                            }
                        }, { onMenu(null) }, homeMenuInfo(state)))
                    })
                },
        ) {
            if (state.preferences.appsWidgets.isEmpty()) {
                BasicText(
                    text = stringResource(R.string.widgets_hold),
                    style = keylineText(colors.tertiary, 13.sp),
                )
            }
        }
    }
}
