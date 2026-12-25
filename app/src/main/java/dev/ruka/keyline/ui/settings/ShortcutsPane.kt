package dev.ruka.keyline.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.input.KeyboardShortcuts
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.AppRow
import androidx.compose.ui.graphics.Color
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.keylineText

@Composable
fun ShortcutsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val chipColor = Color(LocalLook.current.look.chipColor)
    var pickingLetter by remember { mutableStateOf<Char?>(null) }
    val appsByKey = remember(state.allApps) { state.allApps.associateBy { it.key } }
    val shortcuts = state.preferences.keyboardShortcuts
    val listState = rememberLazyListState()

    val selectedRow = state.nav.shortcutRow.coerceIn(0, KeyboardShortcuts.LETTERS.lastIndex)
    LaunchedEffect(selectedRow, pickingLetter) {
        if (pickingLetter == null) {
            listState.scrollToItem(selectedRow)
        }
    }

    val activeLetter = pickingLetter
    if (activeLetter != null) {
        ShortcutAppPicker(
            letter = activeLetter,
            currentKey = shortcuts[activeLetter],
            state = state,
            onPick = { appKey ->
                actions.setKeyboardShortcut(activeLetter, appKey)
                pickingLetter = null
            },
            onCancel = { pickingLetter = null },
        )
        return
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.shortcuts_title),
            modifier = Modifier.semantics { heading() },
            style = keylineText(colors.foreground, 28.sp, FontWeight.Medium),
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = stringResource(R.string.shortcuts_hint),
            style = keylineText(colors.tertiary, 13.sp),
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            itemsIndexed(KeyboardShortcuts.LETTERS, key = { _, ch -> ch }) { index, letter ->
                val mappedKey = shortcuts[letter]
                val mappedApp = mappedKey?.let { appsByKey[it] }
                val selected = index == selectedRow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) chipColor.copy(alpha = 0.7f) else colors.background)
                        .clickable { pickingLetter = letter }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (mappedApp != null) colors.accent else chipColor)
                            .border(
                                1.dp,
                                if (selected) colors.accent else colors.hairline,
                                RoundedCornerShape(8.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = letter.toString(),
                            style = keylineText(
                                if (mappedApp != null) colors.background else colors.foreground,
                                15.sp,
                                FontWeight.Bold,
                            ),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    BasicText(
                        text = mappedApp?.label ?: stringResource(R.string.shortcuts_unassigned),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = keylineText(
                            if (mappedApp != null) colors.foreground else colors.tertiary,
                            17.sp,
                            if (mappedApp != null) FontWeight.Medium else FontWeight.Normal,
                        ),
                    )
                    if (mappedKey != null) {
                        BasicText(
                            text = stringResource(R.string.shortcuts_clear),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { actions.setKeyboardShortcut(letter, null) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            style = keylineText(colors.secondary, 13.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutAppPicker(
    letter: Char,
    currentKey: String?,
    state: LauncherUiState,
    onPick: (String?) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalKeylineColors.current
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = stringResource(R.string.shortcuts_pick_title, letter.toString()),
                style = keylineText(colors.foreground, 22.sp, FontWeight.Medium),
            )
            BasicText(
                text = stringResource(R.string.nav_back),
                modifier = Modifier
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                style = keylineText(colors.accent, 15.sp, FontWeight.Medium),
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (currentKey != null) {
                item(key = "__clear__") {
                    AppRow(
                        label = stringResource(R.string.shortcuts_clear_binding),
                        subtitle = stringResource(R.string.shortcuts_unassigned),
                        selected = false,
                        onClick = { onPick(null) },
                    )
                }
            }
            itemsIndexed(state.allApps, key = { _, app -> app.key }) { _, app ->
                AppRow(
                    label = app.label,
                    subtitle = if (app.key == currentKey) stringResource(R.string.shortcuts_assigned) else app.subtitle,
                    selected = app.key == currentKey,
                    packageName = app.packageName,
                    activityName = app.activityName,
                    onClick = { onPick(app.key) },
                )
            }
        }
    }
}
