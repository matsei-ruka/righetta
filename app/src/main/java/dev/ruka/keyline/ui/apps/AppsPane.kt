package dev.ruka.keyline.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.data.contacts.ContactHit
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.search.QuickCalculator
import dev.ruka.keyline.domain.search.SettingsIndex
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.AppRow
import dev.ruka.keyline.ui.components.EdgeScrub
import dev.ruka.keyline.ui.components.Hairline
import dev.ruka.keyline.ui.components.TextAction
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.keylineText

@Composable
fun AppsPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val listState = rememberLazyListState()
    val selected = state.nav.listSelection
    val hasQuery = state.nav.query.isNotEmpty()
    val calc = if (hasQuery) state.calcResult else null
    val contacts = if (hasQuery) state.contactResults else emptyList()
    val settings = if (hasQuery) state.settingResults else emptyList()
    val appCount = state.results.size
    val calcCount = if (calc != null) 1 else 0
    val contactStart = appCount + calcCount
    val settingStart = contactStart + contacts.size
    val total = settingStart + settings.size
    val pinnedKeys = remember(state.preferences.pinnedOrder) { state.preferences.pinnedOrder.toSet() }
    val gear = rememberSettingsGear(colors.secondary)
    val kind = stringResource(R.string.settings_hit_kind)

    LaunchedEffect(selected, total) {
        if (total > 0) listState.scrollToItem(selected.coerceIn(0, total - 1))
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = if (hasQuery) state.nav.query else stringResource(R.string.apps_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = TextStyle(
                    color = colors.foreground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalLook.current.uiFamily,
                ),
            )
            if (hasQuery) {
                BasicText(
                    text = "|",
                    style = TextStyle(color = colors.accent, fontSize = 28.sp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = caption(state, total),
            style = TextStyle(
                color = colors.tertiary,
                fontSize = 13.sp,
                fontFamily = LocalLook.current.uiFamily,
            ),
        )
        Spacer(Modifier.height(10.dp))
        Hairline()
        Spacer(Modifier.height(6.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading && total == 0 -> {
                    BasicText(
                        text = stringResource(R.string.loading_apps),
                        modifier = Modifier.padding(top = 16.dp),
                        style = TextStyle(color = colors.secondary, fontSize = 18.sp),
                    )
                }
                state.loadFailed && total == 0 -> {
                    Column(Modifier.padding(top = 16.dp)) {
                        BasicText(
                            text = stringResource(R.string.apps_failed),
                            style = TextStyle(color = colors.secondary, fontSize = 18.sp),
                        )
                        Spacer(Modifier.height(8.dp))
                        TextAction(stringResource(R.string.update_retry), actions::refresh)
                    }
                }
                total == 0 -> {
                    BasicText(
                        text = stringResource(R.string.no_matches),
                        modifier = Modifier.padding(top = 16.dp),
                        style = TextStyle(color = colors.secondary, fontSize = 18.sp),
                    )
                }
                else -> {
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            items(
                                count = total,
                                key = { index ->
                                    when {
                                        index < appCount -> state.results[index].key
                                        index < contactStart -> "calc:${calc?.expression}"
                                        index < settingStart -> "contact:${contacts[index - contactStart].id}"
                                        else -> "setting:${settings[index - settingStart].id}"
                                    }
                                },
                            ) { index ->
                                when {
                                    index < appCount -> {
                                        IndexedAppRow(
                                            app = state.results[index],
                                            index = index,
                                            selected = index == selected,
                                            pinned = state.results[index].key in pinnedKeys,
                                            actions = actions,
                                        )
                                    }
                                    index < contactStart && calc != null -> {
                                        CalculatorResultCard(
                                            result = calc,
                                            selected = index == selected,
                                            onCopy = actions::copyCalcResult,
                                        )
                                    }
                                    index < settingStart -> {
                                        ContactResultRow(
                                            contact = contacts[index - contactStart],
                                            selected = index == selected,
                                            actions = actions,
                                        )
                                    }
                                    else -> {
                                        IndexedSettingRow(
                                            hit = settings[index - settingStart],
                                            index = index,
                                            selected = index == selected,
                                            kind = kind,
                                            gear = gear,
                                            actions = actions,
                                        )
                                    }
                                }
                            }
                        }
                        if (!hasQuery || appCount > 0) {
                            EdgeScrub(
                                count = total,
                                launchOnRelease = state.preferences.launchOnRelease,
                                letter = { index ->
                                    val label = when {
                                        index < appCount -> state.results[index].label
                                        index < contactStart -> "="
                                        index < settingStart -> contacts[index - contactStart].name
                                        else -> settings[index - settingStart].title
                                    }
                                    label.take(1).uppercase()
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
}

@Composable
private fun CalculatorResultCard(
    result: QuickCalculator.Result,
    selected: Boolean,
    onCopy: () -> Unit,
) {
    val colors = LocalKeylineColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(LocalLook.current.look.chipColor).copy(alpha = if (selected) 0.9f else 0.65f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.accent else colors.hairline,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onCopy)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        BasicText(
            text = "= ${result.formatted}",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = keylineText(colors.accent, 24.sp, FontWeight.SemiBold),
        )
        Spacer(Modifier.height(3.dp))
        BasicText(
            text = result.subtitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = keylineText(colors.tertiary, 12.sp),
        )
    }
}

@Composable
private fun ContactResultRow(
    contact: ContactHit,
    selected: Boolean,
    actions: LauncherActions,
) {
    val colors = LocalKeylineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(LocalLook.current.look.chipColor).copy(alpha = 0.7f) else colors.background)
            .clickable { actions.openContact(contact) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(
                text = contact.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = keylineText(
                    if (selected) colors.accent else colors.foreground,
                    18.sp,
                    FontWeight.Medium,
                ),
            )
            BasicText(
                text = contact.phone ?: stringResource(R.string.search_contact_kind),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = keylineText(colors.tertiary, 13.sp),
            )
        }
        if (!contact.phone.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    text = stringResource(R.string.search_contact_call),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accent)
                        .clickable { actions.callContact(contact) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    style = keylineText(colors.background, 12.sp, FontWeight.SemiBold),
                )
                BasicText(
                    text = stringResource(R.string.search_contact_sms),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(LocalLook.current.look.chipColor))
                        .border(1.dp, colors.hairline, RoundedCornerShape(8.dp))
                        .clickable { actions.smsContact(contact) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    style = keylineText(colors.foreground, 12.sp, FontWeight.Medium),
                )
            }
        }
    }
}

@Composable
private fun IndexedAppRow(
    app: AppRecord,
    index: Int,
    selected: Boolean,
    pinned: Boolean,
    actions: LauncherActions,
) {
    val onClick = remember(actions, index) { { actions.onResultClick(index) } }
    val onLongClick = remember(actions, index) { { actions.onResultLongClick(index) } }
    AppRow(
        label = app.label,
        subtitle = app.subtitle,
        selected = selected,
        pinned = pinned,
        packageName = app.packageName,
        activityName = app.activityName,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

@Composable
private fun IndexedSettingRow(
    hit: SettingsIndex.Match,
    index: Int,
    selected: Boolean,
    kind: String,
    gear: ImageBitmap,
    actions: LauncherActions,
) {
    val onClick = remember(actions, index) { { actions.onResultClick(index) } }
    AppRow(
        label = hit.title,
        subtitle = kind,
        selected = selected,
        icon = gear,
        onClick = onClick,
    )
}

@Composable
private fun caption(state: LauncherUiState, count: Int): String = when {
    state.loading && count == 0 -> stringResource(R.string.loading_apps)
    state.loadFailed && count == 0 -> stringResource(R.string.apps_failed)
    state.nav.query.isNotEmpty() && count == 0 -> stringResource(R.string.no_matches)
    state.nav.query.isEmpty() -> pluralStringResource(R.plurals.app_count, count, count)
    else -> pluralStringResource(R.plurals.match_count, count, count)
}

@Composable
private fun rememberSettingsGear(color: Color): ImageBitmap {
    val argb = color.value.toLong()
    return remember(argb) {
        val size = 64
        val bitmap = ImageBitmap(size, size)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            this.color = color
            isAntiAlias = true
            style = PaintingStyle.Stroke
            strokeWidth = 5f
            strokeCap = StrokeCap.Round
        }
        val center = size / 2f
        canvas.drawCircle(Offset(center, center), 12f, paint)
        for (step in 0 until 8) {
            canvas.save()
            canvas.translate(center, center)
            canvas.rotate(step * 45f)
            canvas.drawLine(Offset(0f, -16f), Offset(0f, -26f), paint)
            canvas.restore()
        }
        bitmap
    }
}
