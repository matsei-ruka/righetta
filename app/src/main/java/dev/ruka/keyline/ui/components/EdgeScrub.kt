package dev.ruka.keyline.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText
import kotlin.math.abs

/** List bounds in root coordinates, so gesture detectors on other nodes can share them. */
class ListSpan {
    var left: Float = 0f
    var top: Float = 0f
    var width: Float = 0f
    var height: Float = 0f
}

class RootPoint {
    var x: Float = 0f
    var y: Float = 0f
}

@Composable
fun SelectionHaptic(selected: Int, enabled: Boolean) {
    val view = LocalView.current
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (!armed) {
            armed = true
            return@LaunchedEffect
        }
        if (enabled) view.scrubTick()
    }
}

fun View.scrubTick() {
    performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
}

/**
 * Right-edge drag target. The caller sets the size: this box must already be
 * the list's height and the right-hand portion of its width. Vertical motion
 * moves the selection. A horizontal slide is left for the panel pager.
 * Releasing inside the zone launches when [launchOnRelease] is set.
 */
@Composable
fun EdgeScrub(
    count: Int,
    launchOnRelease: Boolean,
    letter: (Int) -> String,
    onSelect: (Int) -> Unit,
    onLaunch: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count <= 0) return
    val colors = LocalKeylineColors.current
    var mark by remember { mutableStateOf<Pair<Float, String>?>(null) }
    Box(
        modifier
            .pointerInput(count, launchOnRelease) {
                val slop = 16.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var mode = 0
                    var index = indexFor(down.position.y, size.height.toFloat(), count)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            mark = null
                            if (mode != 2) {
                                change.consume()
                                onSelect(index)
                                if (launchOnRelease) onLaunch(index)
                            }
                            break
                        }
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (mode == 0) {
                            if (abs(dx) > slop && abs(dx) > abs(dy) * 1.15f) {
                                mode = 2
                                mark = null
                                break
                            }
                            if (abs(dy) > slop && abs(dy) >= abs(dx)) mode = 1
                        }
                        if (change.position.x < -20.dp.toPx()) {
                            mode = 2
                            mark = null
                            break
                        }
                        if (mode == 1) {
                            change.consume()
                            val next = indexFor(change.position.y, size.height.toFloat(), count)
                            if (next != index) {
                                index = next
                                onSelect(index)
                            }
                            mark = change.position.y to letter(index)
                        }
                    }
                }
            },
    ) {
        val shown = mark
        if (shown != null) {
            BasicText(
                text = shown.second,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (shown.first - 22.dp.toPx()).toInt().coerceAtLeast(0)) }
                    .padding(end = 8.dp)
                    .background(colors.accent, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                style = keylineText(colors.background, 14.sp),
            )
        }
    }
}

private fun indexFor(y: Float, height: Float, count: Int): Int {
    if (count <= 1 || height <= 1f) return 0
    val fraction = (y / height).coerceIn(0f, 0.999f)
    return (fraction * count).toInt().coerceIn(0, count - 1)
}

fun Modifier.rememberListSpan(span: ListSpan): Modifier = onGloballyPositioned { coords ->
    val pos = coords.positionInRoot()
    span.left = pos.x
    span.top = pos.y
    span.width = coords.size.width.toFloat()
    span.height = coords.size.height.toFloat()
}

fun Modifier.rememberRootPoint(point: RootPoint): Modifier = onGloballyPositioned { coords ->
    val pos = coords.positionInRoot()
    point.x = pos.x
    point.y = pos.y
}
