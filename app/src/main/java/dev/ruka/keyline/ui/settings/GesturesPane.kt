package dev.ruka.keyline.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.gesture.GestureAction
import dev.ruka.keyline.domain.gesture.GestureId
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.theme.LocalKeylineColors

@Composable
fun GesturesPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.gestures_title),
            modifier = Modifier.semantics { heading() },
            style = TextStyle(color = colors.foreground, fontSize = 28.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.gestures_body),
            style = TextStyle(color = colors.secondary, fontSize = 14.sp),
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(GestureId.entries) { index, id ->
                val binding = state.preferences.gestures[id]
                ChoiceRow(
                    label = gestureLabel(id),
                    value = actionLabel(binding?.action ?: GestureAction.None),
                    selected = index == state.nav.gestureRow,
                    onClick = { actions.cycleGesture(index, 1) },
                )
            }
        }
    }
}

@Composable
private fun gestureLabel(id: GestureId): String = when (id) {
    GestureId.SwipeDown -> stringResource(R.string.gesture_swipe_down)
    GestureId.TwoFingerDown -> stringResource(R.string.gesture_two_finger)
    GestureId.SwipeUp -> stringResource(R.string.gesture_swipe_up)
    GestureId.DoubleTap -> stringResource(R.string.gesture_double_tap)
}

@Composable
fun actionLabel(action: GestureAction): String = when (action) {
    GestureAction.None -> stringResource(R.string.gesture_none)
    GestureAction.Notifications -> stringResource(R.string.gesture_notifications)
    GestureAction.QuickSettings -> stringResource(R.string.gesture_quick_settings)
    GestureAction.AppList -> stringResource(R.string.gesture_app_list)
    GestureAction.Lock -> stringResource(R.string.gesture_lock)
    GestureAction.Clock -> stringResource(R.string.gesture_clock)
    GestureAction.Calendar -> stringResource(R.string.gesture_calendar)
}
