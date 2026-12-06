package dev.ruka.keyline.ui.apps

import androidx.compose.foundation.background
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.nav.ActionRows
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.LocalKeylineColors

@Composable
fun ActionsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val app = state.actionApp
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        if (app == null) {
            BasicText(
                text = stringResource(R.string.missing_app),
                style = TextStyle(color = colors.secondary, fontSize = 16.sp),
            )
            return
        }
        BasicText(
            text = app.label,
            modifier = Modifier.semantics { heading() },
            style = TextStyle(
                color = colors.foreground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(
            text = app.packageName,
            style = TextStyle(color = colors.tertiary, fontSize = 13.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        val pinned = state.preferences.pinnedOrder.contains(state.actionKey)
        val rows = (0 until ActionRows.COUNT).toList()
        val listState = rememberLazyListState()
        val selected = state.nav.actionSelection
        LaunchedEffect(selected) {
            listState.scrollToItem(selected.coerceIn(0, rows.lastIndex))
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(rows, key = { it }) { row ->
                ChoiceRow(
                    label = actionLabel(row, pinned),
                    value = null,
                    selected = row == selected,
                    onClick = { actions.onActionClick(row) },
                )
            }
        }
    }
}

@Composable
private fun actionLabel(row: Int, pinned: Boolean): String = when (row) {
    ActionRows.PIN -> stringResource(if (pinned) R.string.action_unpin else R.string.action_pin)
    ActionRows.HIDE -> stringResource(R.string.action_hide)
    ActionRows.INFO -> stringResource(R.string.action_info)
    ActionRows.UNINSTALL -> stringResource(R.string.action_uninstall)
    else -> ""
}
