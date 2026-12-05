package dev.ruka.keyline.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import dev.ruka.keyline.ui.components.rememberAppIcon
import dev.ruka.keyline.ui.theme.LocalKeylineColors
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
    Column(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(state.gridApps, key = { _, app -> app.key }) { index, app ->
                Column(
                    Modifier
                        .combinedClickable(
                            onClick = { actions.onGridClick(index) },
                            onLongClick = { actions.onGridLongClick(index) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val icon = previewIcon ?: rememberAppIcon(app.packageName, app.activityName)
                    if (icon != null) {
                        Image(
                            icon,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accent.copy(alpha = 0.35f)),
                        )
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
                            if (index == 0) actions.showSettings() else actions.onCommand(dev.ruka.keyline.domain.input.KeyCommand.EditWidgets)
                        }, { onMenu(null) }))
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
