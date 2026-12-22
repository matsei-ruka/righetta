package dev.ruka.keyline.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.theme.ThemePreset
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText

/** What the menu says about the phone right now: the active theme and the widgets on this panel. */
data class HomeMenuInfo(
    val themeName: String = "",
    val themeCount: Int = ThemePreset.entries.size,
    val widgetCount: Int = 0,
)

internal fun homeMenuInfo(state: LauncherUiState): HomeMenuInfo {
    val preset = ThemePresets.resolve(state.preferences).preset
    return HomeMenuInfo(
        themeName = preset.label(),
        themeCount = ThemePreset.entries.size,
        widgetCount = state.preferences.deck(state.nav.panel).size,
    )
}

/**
 * Row for a typed key: 1/2/3 or S/W(A)/T. Null for any other key.
 * Row 1 is Add widget while editing, so it answers to A as well as W.
 */
internal fun homeMenuShortcut(text: String, editing: Boolean): Int? = when (text.trim().lowercase()) {
    "1", "s" -> 0
    "2", "w" -> 1
    "a" -> if (editing) 1 else null
    "3", "t" -> 2
    else -> null
}

private enum class MenuGlyph { Settings, Widgets, Themes }

private data class MenuEntry(
    val glyph: MenuGlyph,
    val title: String,
    val subtitle: String,
    val key: String,
)

@Composable
fun HomeMenuOverlay(request: HomeMenuRequest) {
    val colors = LocalKeylineColors.current
    val resources = LocalContext.current.resources
    val info = request.info
    val entries = listOf(
        MenuEntry(
            MenuGlyph.Settings,
            stringResource(R.string.menu_settings),
            stringResource(R.string.menu_settings_sub),
            "S",
        ),
        MenuEntry(
            MenuGlyph.Widgets,
            stringResource(if (request.editing) R.string.menu_add else R.string.menu_widgets),
            when {
                request.editing -> stringResource(R.string.menu_add_sub)
                info.widgetCount > 0 -> resources.getQuantityString(R.plurals.menu_widgets_sub_count, info.widgetCount, info.widgetCount)
                else -> stringResource(R.string.menu_widgets_sub)
            },
            if (request.editing) "A" else "W",
        ),
        MenuEntry(
            MenuGlyph.Themes,
            stringResource(R.string.menu_themes),
            if (info.themeName.isBlank()) {
                stringResource(R.string.menu_themes_sub)
            } else {
                resources.getQuantityString(R.plurals.menu_themes_sub, info.themeCount, info.themeName, info.themeCount)
            },
            "T",
        ),
    )
    val dismiss = remember { MutableInteractionSource() }
    val plate = remember { MutableInteractionSource() }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val surface = lerp(colors.background, colors.foreground, if (colors.dark) 0.06f else 0.025f)
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.72f))))
            .clickable(interactionSource = dismiss, indication = null, onClick = request.onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(140)) + slideInVertically(tween(180)) { it / 4 },
        ) {
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                    .fillMaxWidth()
                    .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .background(surface)
                    .border(BorderStroke(1.dp, lerp(colors.hairline, colors.accent, 0.18f)), shape)
                    .clickable(interactionSource = plate, indication = null) {}
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 12.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.foreground.copy(alpha = 0.22f)),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.menu_header),
                        style = keylineText(colors.accent, 12.sp, FontWeight.Medium).copy(letterSpacing = 1.6.sp),
                    )
                    BasicText(
                        text = stringResource(R.string.menu_hint),
                        style = keylineText(colors.tertiary, 11.sp),
                    )
                }
                entries.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(Modifier.height(4.dp))
                    MenuRow(entry, selected = index == request.selected, onClick = { request.onChoose(index) })
                }
            }
        }
    }
}

@Composable
private fun MenuRow(entry: MenuEntry, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    val highlight = if (selected) colors.accent.copy(alpha = 0.14f) else Color.Transparent
    val rim = if (selected) colors.accent.copy(alpha = 0.45f) else Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(shape)
            .background(highlight)
            .border(BorderStroke(1.dp, rim), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics {
                role = Role.Button
                this.selected = selected
                contentDescription = entry.title + ", " + entry.subtitle
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) colors.accent else colors.foreground.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(24.dp)) {
                drawGlyph(entry.glyph, if (selected) colors.background else colors.foreground)
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
            BasicText(
                text = entry.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = keylineText(if (selected) colors.foreground else colors.foreground, 19.sp, FontWeight.Medium),
            )
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = entry.subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = keylineText(if (selected) colors.secondary else colors.tertiary, 13.sp),
            )
        }
        Box(
            Modifier
                .size(width = 30.dp, height = 30.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(
                    BorderStroke(1.dp, if (selected) colors.accent.copy(alpha = 0.7f) else colors.hairline),
                    RoundedCornerShape(9.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = entry.key,
                style = keylineText(if (selected) colors.accent else colors.tertiary, 13.sp, FontWeight.Medium),
            )
        }
    }
}

private fun DrawScope.drawGlyph(glyph: MenuGlyph, color: Color) {
    val u = size.minDimension / 24f
    val line = Stroke(width = 2f * u, cap = StrokeCap.Round)
    when (glyph) {
        MenuGlyph.Settings -> {
            // Three sliders, each with a knob at a different place.
            val rows = listOf(6f to 8f, 12f to 16f, 18f to 11f)
            rows.forEach { (y, _) ->
                drawLine(color, Offset(3f * u, y * u), Offset(21f * u, y * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
            }
            rows.forEach { (y, x) ->
                drawCircle(color, radius = 3.2f * u, center = Offset(x * u, y * u))
            }
        }
        MenuGlyph.Widgets -> {
            val cell = 8f * u
            val radius = CornerRadius(2.5f * u)
            drawRoundRect(color, Offset(3f * u, 3f * u), Size(cell, cell), radius, style = line)
            drawRoundRect(color, Offset(13f * u, 3f * u), Size(cell, cell), radius, style = line)
            drawRoundRect(color, Offset(3f * u, 13f * u), Size(cell, cell), radius, style = line)
            drawRoundRect(color, Offset(13f * u, 13f * u), Size(cell, cell), radius)
        }
        MenuGlyph.Themes -> {
            drawCircle(color, radius = 9f * u, center = Offset(12f * u, 12f * u), style = line)
            drawArc(
                color = color,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(3f * u, 3f * u),
                size = Size(18f * u, 18f * u),
            )
        }
    }
}
