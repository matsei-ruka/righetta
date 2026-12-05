package dev.ruka.keyline.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import dev.ruka.keyline.domain.gesture.GestureId
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun HomeDeck(
    state: LauncherUiState,
    actions: LauncherActions,
    onMenu: (HomeMenuRequest?) -> Unit,
    captureKeys: Boolean,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
) {
    val pager = rememberPagerState(initialPage = HomePanel.Home.ordinal) { HomePanel.entries.size }
    LaunchedEffect(state.nav.panel) {
        val target = state.nav.panel.ordinal
        if (pager.currentPage != target && !pager.isScrollInProgress) {
            pager.animateScrollToPage(target)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val panel = HomePanel.entries[page]
                if (panel != state.nav.panel) actions.showPanel(panel)
            }
    }
    LaunchedEffect(state.nav.panel) {
        if (state.nav.panel == HomePanel.Feed) actions.refreshNews(force = false)
    }
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
        when (HomePanel.entries[page]) {
            HomePanel.Feed -> FeedPane(state, actions, hostedWidget, onMenu)
            HomePanel.Home -> Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val origin = first.position
                            var two = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size >= 2) two = true
                                if (pressed.isEmpty()) {
                                    val dy = (event.changes.firstOrNull()?.position?.y ?: origin.y) - origin.y
                                    if (two && dy > 90f) actions.performGesture(GestureId.TwoFingerDown)
                                    break
                                }
                                if (two) event.changes.forEach { it.consume() }
                            }
                        }
                    },
            ) {
                HomePane(
                    state = state,
                    actions = actions,
                    onMenu = onMenu,
                    captureKeys = captureKeys,
                    deck = state.preferences.deck(HomePanel.Home),
                    onTimeClick = actions::openClock,
                    onDateClick = actions::openCalendar,
                    onSwipeDown = { actions.performGesture(GestureId.SwipeDown) },
                    onSwipeUp = { actions.performGesture(GestureId.SwipeUp) },
                    onDoubleTap = { actions.performGesture(GestureId.DoubleTap) },
                    hostedWidget = hostedWidget,
                )
            }
            HomePanel.Apps -> AppGridPane(state, actions, hostedWidget, onMenu)
        }
    }
}
