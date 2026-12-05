package dev.ruka.keyline.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetKind

@Composable
fun WidgetStrip(
    widgets: List<PlacedWidget>,
    hostedWidget: @Composable (PlacedWidget) -> Unit,
) {
    if (widgets.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        widgets.forEach { widget ->
            when (widget.kind) {
                WidgetKind.Clock -> ClockFace(span = widget.span)
                WidgetKind.Calendar -> CalendarFace(events = emptyList(), granted = true, span = widget.span)
                WidgetKind.App -> hostedWidget(widget)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
