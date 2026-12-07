package dev.ruka.keyline.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.ruka.keyline.ui.theme.LocalLook
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import kotlinx.coroutines.delay

/** Apps title and the query share this so the first typed character does not move the list. */
internal val queryHeaderSize = 28.sp
internal val queryHeaderLine = 36.sp

@Composable
fun AppRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: ImageBitmap? = null,
    compact: Boolean = false,
    pinned: Boolean = false,
    packageName: String? = null,
    activityName: String? = null,
    emphasize: Boolean = true,
) {
    val colors = LocalKeylineColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val titleColor = when {
        selected -> colors.accent
        pressed -> colors.secondary
        else -> colors.foreground
    }
    val scale by animateFloatAsState(
        targetValue = if (emphasize && selected) 1f else if (emphasize) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "selection",
    )
    val line = if (compact) 22.sp else 24.sp
    val pad = if (compact) 6.dp else 8.dp
    val reserved = with(LocalDensity.current) { pad * 2 + (line * if (emphasize) 1.18f else 1f).toDp() }
    val click = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(reserved)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .then(click)
            .semantics { this.selected = selected }
            .padding(vertical = pad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Marker(selected)
        val showIcon = LocalLook.current.look.iconStyle != dev.ruka.keyline.domain.theme.IconStyle.TextOnly
        if (showIcon && packageName != null && activityName != null) {
            ThemedIcon(packageName, activityName, if (compact) 20.dp else 22.dp, preview = icon)
        } else if (showIcon && icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(if (compact) 20.dp else 22.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                text = label,
                style = TextStyle(
                    color = titleColor,
                    fontSize = if (compact) 20.sp else 21.sp,
                    lineHeight = line * 1.18f,
                    fontFamily = LocalLook.current.uiFamily,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                BasicText(
                    text = subtitle,
                    style = TextStyle(color = colors.tertiary, fontSize = 12.sp, fontFamily = LocalLook.current.uiFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (pinned) {
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(if (compact) 5.dp else 6.dp)
                    .background(colors.accent, CircleShape),
            )
        }
    }
}

@Composable
fun ChoiceRow(
    label: String,
    value: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onDecrease: (() -> Unit)? = null,
    onIncrease: (() -> Unit)? = null,
) {
    val colors = LocalKeylineColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val labelColor = when {
        selected -> colors.accent
        pressed -> colors.secondary
        else -> colors.foreground
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Marker(selected)
        BasicText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = labelColor, fontSize = 18.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onDecrease != null && onIncrease != null && !value.isNullOrEmpty()) {
            StepperButton("−", onDecrease)
            BasicText(
                text = value,
                modifier = Modifier.padding(horizontal = 10.dp),
                style = TextStyle(
                    color = if (selected) colors.accent else colors.secondary,
                    fontSize = 16.sp,
                ),
            )
            StepperButton("+", onIncrease)
        } else if (!value.isNullOrEmpty()) {
            BasicText(
                text = value,
                modifier = Modifier.padding(start = 12.dp),
                style = TextStyle(
                    color = if (selected) colors.accent else colors.secondary,
                    fontSize = 16.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StepperButton(label: String, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    BasicText(
        text = label,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = TextStyle(color = colors.accent, fontSize = 20.sp),
    )
}

@Composable
fun TextAction(label: String, onClick: () -> Unit) {
    val colors = LocalKeylineColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    BasicText(
        text = label,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 12.dp)
            .semantics { role = Role.Button },
        style = TextStyle(
            color = if (pressed) colors.accent else colors.secondary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        ),
    )
}

@Composable
fun QueryLine(query: String) {
    val colors = LocalKeylineColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            visible = true
            return@LaunchedEffect
        }
        while (true) {
            delay(520)
            visible = !visible
        }
    }
    // The block glyph and a space fall back to different fonts, so swapping them
    // changed the line height and shifted the results. The caret stays in the
    // layout and only its alpha blinks. The row height is the text line height,
    // whether or not the query is empty.
    val line = queryHeaderLine
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(with(density) { line.toDp() })
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = query
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = query,
            modifier = Modifier.weight(1f, fill = false),
            style = TextStyle(
                color = colors.accent,
                fontSize = queryHeaderSize,
                lineHeight = line,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier
                .padding(start = 2.dp)
                .width(with(density) { (queryHeaderSize * 0.34f).toDp() })
                .height(with(density) { (queryHeaderSize * 0.72f).toDp() })
                .graphicsLayer { alpha = if (visible) 1f else 0f }
                .background(colors.accent),
        )
    }
}

@Composable
fun Hairline() {
    val colors = LocalKeylineColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.hairline),
    )
}

@Composable
private fun Marker(selected: Boolean) {
    val colors = LocalKeylineColors.current
    Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterStart) {
        if (selected) {
            BasicText(
                text = "▸",
                style = TextStyle(color = colors.accent, fontSize = 16.sp),
            )
        }
    }
}
