package dev.ruka.keyline.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalDensity
import dev.ruka.keyline.domain.home.HomeFit
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.home.CalendarEvent
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.home.EventTime
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.AppRow
import dev.ruka.keyline.ui.components.EdgeScrub
import dev.ruka.keyline.ui.components.ListSpan
import dev.ruka.keyline.ui.components.RootPoint
import dev.ruka.keyline.ui.components.SelectionHaptic
import dev.ruka.keyline.ui.components.rememberListSpan
import dev.ruka.keyline.ui.components.rememberRootPoint
import dev.ruka.keyline.ui.components.TextAction
import dev.ruka.keyline.ui.components.rememberAppIcon
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.keylineText
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

@Composable
fun HomePane(
    state: LauncherUiState,
    actions: LauncherActions,
    editing: Boolean = false,
    hostedWidget: @Composable (PlacedWidget) -> Unit = {},
    forcedIcon: ImageBitmap? = null,
    menuPreview: Boolean = false,
    onMenu: (HomeMenuRequest?) -> Unit = {},
    captureKeys: Boolean = true,
    deck: List<PlacedWidget>? = null,
    onTimeClick: () -> Unit = {},
    onDateClick: () -> Unit = {},
    onSwipeDown: () -> Unit = {},
    onSwipeUp: () -> Unit = {},
    onDoubleTap: () -> Unit = {},
) {
    val colors = LocalKeylineColors.current
    val widgets = deck ?: state.preferences.widgets
    val appSelection = state.nav.pinSelection
    val widgetSelection = state.nav.widgetSelection
    var menu by remember { mutableStateOf(menuPreview) }
    val menuIndex = remember { mutableIntStateOf(0) }
    BackHandler(enabled = menu) { menu = false }
    DisposableEffect(menu, editing, captureKeys) {
        if (!captureKeys || !menu) {
            return@DisposableEffect onDispose { }
        }
        actions.setKeyOverlay { command ->
            when (command) {
                KeyCommand.Up, KeyCommand.Down -> {
                    menuIndex.intValue = (menuIndex.intValue + 1) % 3
                    true
                }
                KeyCommand.Confirm -> {
                    val pick = menuIndex.intValue
                    menu = false
                    chooseMenu(pick, editing, actions)
                    true
                }
                KeyCommand.Back -> {
                    menu = false
                    true
                }
                KeyCommand.Left, KeyCommand.Right -> true
                else -> {
                    menu = false
                    false
                }
            }
        }
        onDispose { actions.setKeyOverlay(null) }
    }
    fun openMenu() {
        menuIndex.intValue = 0
        menu = true
    }
    LaunchedEffect(menu, menuIndex.intValue, editing) {
        if (!menu) {
            onMenu(null)
            return@LaunchedEffect
        }
        onMenu(
            HomeMenuRequest(
                editing = editing,
                selected = menuIndex.intValue,
                onChoose = { index ->
                    menu = false
                    chooseMenu(index, editing, actions)
                },
                onDismiss = { menu = false },
            ),
        )
    }
    DisposableEffect(onMenu) {
        onDispose { onMenu(null) }
    }
    val pinnedKeys = state.preferences.pinnedOrder.toSet()
    val listSpan = remember { ListSpan() }
    val paneOrigin = remember { RootPoint() }
    Box(
        Modifier
            .fillMaxSize()
            .rememberRootPoint(paneOrigin)
            .pointerInput(editing) {
                // A drag must not become a long-press. detectTapGestures fires even
                // after the finger has moved, which steals a slow scrub.
                val slop = viewConfiguration.touchSlop
                val timeout = viewConfiguration.longPressTimeoutMillis
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rootX = paneOrigin.x + down.position.x
                    val rootY = paneOrigin.y + down.position.y
                    val margin = 24.dp.toPx()
                    val inScrubZone = !editing && listSpan.height > 0f &&
                        rootX >= listSpan.left + listSpan.width * 0.60f &&
                        rootY >= listSpan.top - margin &&
                        rootY <= listSpan.top + listSpan.height + margin
                    if (inScrubZone || down.isConsumed) {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.all { !it.pressed }) break
                        }
                        return@awaitEachGesture
                    }
                    val origin = down.position
                    try {
                        withTimeout(timeout) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: return@withTimeout
                                if (change.isConsumed) return@withTimeout
                                val dx = change.position.x - origin.x
                                val dy = change.position.y - origin.y
                                if (dx * dx + dy * dy > slop * slop) return@withTimeout
                                if (!change.pressed) {
                                    menu = false
                                    return@withTimeout
                                }
                            }
                        }
                    } catch (_: PointerEventTimeoutCancellationException) {
                        openMenu()
                    }
                }
            },
    ) {
    if (editing) {
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(widgets, key = { _, widget -> widget.slotId }) { index, widget ->
                WidgetCard(
                    widget = widget,
                    selected = index == widgetSelection,
                    editing = true,
                    events = state.upcoming,
                    calendarGranted = state.calendarGranted,
                    eventFocus = -1,
                    onEventClick = actions::onEventClick,
                    onClick = { actions.onWidgetClick(index) },
                    onLongClick = { actions.onWidgetLongClick(index) },
                    hostedWidget = hostedWidget,
                    onTimeClick = {},
                    onDateClick = {},
                    onSwipeDown = {},
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
            // KeylineApp already folds the in-app font setting into LocalDensity.
            // sp.toDp() follows the same non-linear font scale the text uses.
            val eventLines = if (state.calendarGranted && state.upcoming.isNotEmpty()) {
                state.upcoming.size.coerceIn(1, 2)
            } else {
                0
            }
            val widgetHeights = widgets.map { widgetSlotDp(it, eventLines).value }
            val density = LocalDensity.current
            val rowDp = with(density) { (12.dp + 22.sp.toDp() * 1.18f).coerceAtLeast(36.dp).value }
            val fit = HomeFit.maxApps(maxHeight.value, widgetHeights, rowDp)
            SideEffect { actions.reportHomeFit(fit) }
            val apps = state.homeApps.take(fit)
            val columnOrigin = remember { RootPoint() }
            SelectionHaptic(
                selected = if (state.nav.eventFocus < 0) appSelection else -1,
                enabled = state.preferences.scrubHaptics,
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .rememberRootPoint(columnOrigin)
                    .centerSwipes(onSwipeDown, onSwipeUp, listSpan, columnOrigin),
            ) {
                widgets.forEachIndexed { index, widget ->
                    val slot = if (widget.kind == WidgetKind.App) {
                        Modifier.heightIn(max = appWidgetSlotDp(widget.span)).clipToBounds()
                    } else {
                        Modifier
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .then(slot),
                    ) {
                        WidgetCard(
                            widget = widget,
                            selected = false,
                            editing = false,
                            events = state.upcoming,
                            calendarGranted = state.calendarGranted,
                            eventFocus = state.nav.eventFocus,
                            onEventClick = actions::onEventClick,
                            onClick = {
                                if (widget.kind == WidgetKind.Calendar && !state.calendarGranted) actions.onCalendarClick()
                            },
                            onLongClick = { actions.onWidgetLongClick(index) },
                            hostedWidget = hostedWidget,
                            onTimeClick = onTimeClick,
                            onDateClick = onDateClick,
                            onSwipeDown = onSwipeDown,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                when {
                    state.loading && apps.isEmpty() -> BasicText(
                        text = stringResource(R.string.loading_apps),
                        style = keylineText(colors.secondary, 16.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    state.loadFailed && apps.isEmpty() -> {
                        BasicText(
                            text = stringResource(R.string.apps_failed),
                            style = keylineText(colors.secondary, 16.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextAction(stringResource(R.string.try_again), actions::refresh)
                    }
                    apps.isEmpty() && state.homeApps.isEmpty() -> {
                        BasicText(
                            text = stringResource(R.string.empty_pins_title),
                            style = keylineText(colors.foreground, 17.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    else -> {
                        var listHeight by remember { mutableStateOf(0.dp) }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 20.dp)
                                .rememberListSpan(listSpan),
                        ) {
                            Column(
                                Modifier.onGloballyPositioned { coords ->
                                    listHeight = with(density) { coords.size.height.toDp() }
                                },
                            ) {
                                apps.forEachIndexed { index, app ->
                                    AppRow(
                                        label = app.label,
                                        subtitle = null,
                                        selected = state.nav.eventFocus < 0 && index == appSelection,
                                        compact = true,
                                        pinned = app.key in pinnedKeys,
                                        icon = forcedIcon,
                                        packageName = app.packageName,
                                        activityName = app.activityName,
                                        onClick = { actions.onPinClick(index) },
                                        onLongClick = { actions.onPinLongClick(index) },
                                    )
                                }
                            }
                            EdgeScrub(
                                count = apps.size,
                                launchOnRelease = state.preferences.launchOnRelease,
                                letter = { index -> apps[index].label.take(1).uppercase() },
                                onSelect = actions::onHomeSelect,
                                onLaunch = actions::onPinClick,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .height(listHeight)
                                    .fillMaxWidth(0.40f),
                            )
                        }
                    }
                }
                Spacer(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = { openMenu() },
                                onDoubleTap = { onDoubleTap() },
                            )
                        },
                )
            }
        }
    }
    }
}

data class HomeMenuRequest(
    val editing: Boolean,
    val selected: Int,
    val onChoose: (Int) -> Unit,
    val onDismiss: () -> Unit,
)

private fun Modifier.centerSwipes(
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit,
    listSpan: ListSpan,
    columnOrigin: RootPoint,
): Modifier = pointerInput(onSwipeDown, onSwipeUp) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
        val origin = first.position
        val rootX = columnOrigin.x + origin.x
        val rootY = columnOrigin.y + origin.y
        val margin = 24.dp.toPx()
        // ListSpan is in root coordinates. Comparing it to this column's local
        // position used to miss the list entirely and let the drag open notifications.
        val inScrubZone = listSpan.height > 0f &&
            rootX >= listSpan.left + listSpan.width * 0.60f &&
            rootY >= listSpan.top - margin &&
            rootY <= listSpan.top + listSpan.height + margin
        var dx = 0f
        var dy = 0f
        var stolen = inScrubZone
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val pressed = event.changes.filter { it.pressed }
            val change = event.changes.firstOrNull() ?: break
            if (change.isConsumed) stolen = true
            if (stolen) {
                if (pressed.isEmpty()) break
                continue
            }
            dx = change.position.x - origin.x
            dy = change.position.y - origin.y
            val vertical = kotlin.math.abs(dy) > 64f && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.3f
            if (vertical) event.changes.forEach { it.consume() }
            if (pressed.isEmpty()) {
                if (vertical && dy > 0f) onSwipeDown()
                else if (vertical && dy < 0f) onSwipeUp()
                break
            }
        }
    }
}

private fun chooseMenu(index: Int, editing: Boolean, actions: LauncherActions) {
    when (index) {
        0 -> actions.showSettings()
        2 -> actions.showThemes()
        else -> if (editing) actions.onCommand(KeyCommand.Insert) else actions.onCommand(KeyCommand.EditWidgets)
    }
}

@Composable
fun HomeMenuOverlay(request: HomeMenuRequest) {
    val colors = LocalKeylineColors.current
    val second = stringResource(if (request.editing) R.string.menu_add else R.string.menu_widgets)
    val labels = listOf(stringResource(R.string.menu_settings), second, stringResource(R.string.menu_themes))
    val dismiss = remember { MutableInteractionSource() }
    val plate = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = dismiss, indication = null, onClick = request.onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(horizontal = 28.dp)
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(colors.background)
                .clickable(interactionSource = plate, indication = null) {}
                .padding(horizontal = 12.dp, vertical = 20.dp),
        ) {
            labels.forEachIndexed { index, label ->
                if (index > 0) Spacer(Modifier.height(28.dp))
                MenuLine(
                    label = label,
                    selected = index == request.selected,
                    onClick = { request.onChoose(index) },
                )
            }
        }
    }
}

@Composable
private fun MenuLine(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .heightIn(min = 72.dp)
            .padding(end = 28.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                this.selected = selected
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
            if (selected) {
                BasicText("▸", style = keylineText(colors.accent, 22.sp))
            }
        }
        BasicText(
            text = label,
            style = keylineText(
                color = if (selected) colors.accent else colors.foreground,
                size = 28.sp,
            ),
        )
    }
}

@Composable
private fun WidgetCard(
    widget: PlacedWidget,
    selected: Boolean,
    editing: Boolean,
    events: List<CalendarEvent>,
    calendarGranted: Boolean,
    eventFocus: Int,
    onEventClick: (Int) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
    onTimeClick: () -> Unit,
    onDateClick: () -> Unit,
    onSwipeDown: () -> Unit,
) {
    val colors = LocalKeylineColors.current
    val frame = if (selected) Modifier.border(1.dp, colors.accent) else Modifier
    val touch = when {
        editing -> Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
        widget.kind == WidgetKind.Calendar && !calendarGranted -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Column(
        modifier = frame
            .fillMaxWidth()
            .then(touch)
            .padding(if (editing) 6.dp else 0.dp),
    ) {
        when (widget.kind) {
            WidgetKind.Clock -> ClockFace(
                span = widget.span,
                onTimeClick = onTimeClick,
                onDateClick = onDateClick,
                onSwipeDown = onSwipeDown,
            )
            WidgetKind.Calendar -> CalendarFace(
                events = events,
                granted = calendarGranted,
                span = widget.span,
                selectedIndex = eventFocus,
                onEventClick = onEventClick,
            )
            WidgetKind.App -> hostedWidget(widget)
        }
    }
}

@Composable
private fun widgetSlotDp(widget: PlacedWidget, eventLines: Int): Dp = with(LocalDensity.current) {
    when (widget.kind) {
        WidgetKind.Clock -> when (widget.span) {
            WidgetSpan.Compact -> 36.sp.toDp()
            WidgetSpan.Regular -> 48.sp.toDp() + 2.dp + 16.sp.toDp()
            WidgetSpan.Tall -> 58.sp.toDp() + 2.dp + 16.sp.toDp()
        }
        WidgetKind.Calendar -> if (eventLines <= 0) {
            18.sp.toDp()
        } else {
            val lines = if (widget.span == WidgetSpan.Compact) 1 else eventLines.coerceIn(1, 2)
            val block = maxOf(32.dp, 20.sp.toDp() + 16.sp.toDp())
            block * lines + 10.dp * (lines - 1)
        }
        WidgetKind.App -> appWidgetSlotDp(widget.span)
    }
}

private fun appWidgetSlotDp(span: WidgetSpan): Dp = when (span) {
    WidgetSpan.Compact -> 48.dp
    WidgetSpan.Regular -> 72.dp
    WidgetSpan.Tall -> 96.dp
}

@Composable
fun ClockFace(
    span: WidgetSpan = WidgetSpan.Regular,
    onTimeClick: (() -> Unit)? = null,
    onDateClick: (() -> Unit)? = null,
    onSwipeDown: (() -> Unit)? = null,
) {
    val colors = LocalKeylineColors.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = LocalDateTime.now()
            now = current
            val millisIntoMinute = current.second * 1000L + current.nano / 1_000_000L
            delay((60_000L - millisIntoMinute).coerceAtLeast(250L))
        }
    }
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE d MMM") }
    val timeSize = when (span) {
        WidgetSpan.Compact -> 32.sp
        WidgetSpan.Regular -> 42.sp
        WidgetSpan.Tall -> 52.sp
    }
    val timeLine = when (span) {
        WidgetSpan.Compact -> 36.sp
        WidgetSpan.Regular -> 48.sp
        WidgetSpan.Tall -> 58.sp
    }
    val openTime = onTimeClick
    val openDate = onDateClick
    Column(
        Modifier.pointerInput(onSwipeDown) {
            var dragged = 0f
            detectVerticalDragGestures(
                onVerticalDrag = { _, dy -> dragged += dy },
                onDragEnd = {
                    if (dragged > 72f) onSwipeDown?.invoke()
                    dragged = 0f
                },
            )
        },
    ) {
        BasicText(
            text = now.format(timeFormatter),
            modifier = Modifier
                .semantics { heading() }
                .then(if (openTime != null) Modifier.clickable { openTime() } else Modifier),
            style = keylineText(
                colors.foreground,
                (timeSize.value * LocalLook.current.look.clockScale).sp,
                FontWeight.Bold,
                family = LocalLook.current.clockFamily,
            ).copy(
                fontFeatureSettings = "tnum",
                lineHeight = timeLine,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (span != WidgetSpan.Compact) {
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = now.format(dateFormatter).uppercase(),
                modifier = if (openDate != null) Modifier.clickable { openDate() } else Modifier,
                style = keylineText(colors.tertiary, 12.sp).copy(
                    letterSpacing = 0.8.sp,
                    lineHeight = 16.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CalendarFace(
    events: List<CalendarEvent>,
    granted: Boolean,
    span: WidgetSpan = WidgetSpan.Regular,
    selectedIndex: Int = -1,
    onEventClick: (Int) -> Unit = {},
) {
    val colors = LocalKeylineColors.current
    val zone = remember { ZoneId.systemDefault() }
    val now = System.currentTimeMillis()
    if (!granted) {
        BasicText(
            text = stringResource(R.string.calendar_allow),
            style = keylineText(colors.secondary, 14.sp).copy(lineHeight = 18.sp),
        )
        return
    }
    if (events.isEmpty()) {
        BasicText(
            text = stringResource(R.string.calendar_empty),
            style = keylineText(colors.secondary, 14.sp).copy(lineHeight = 18.sp),
        )
        return
    }
    val shown = if (span == WidgetSpan.Compact) events.take(1) else events.take(2)
    Column {
        shown.forEachIndexed { index, event ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onEventClick(index) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(2.dp)
                        .height(32.dp)
                        .background(if (index == selectedIndex) colors.foreground else colors.accent),
                )
                Column(Modifier.padding(start = 12.dp)) {
                    BasicText(
                        text = event.title,
                        style = keylineText(if (index == selectedIndex) colors.accent else colors.foreground, 15.sp)
                            .copy(lineHeight = 20.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    BasicText(
                        text = EventTime.label(event.startMillis, event.allDay, now, zone),
                        style = keylineText(colors.secondary, 12.sp).copy(lineHeight = 16.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
