package dev.ruka.keyline.ui.components

import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.data.icons.AppIconCache
import dev.ruka.keyline.data.icons.ThemedIconCache
import dev.ruka.keyline.domain.theme.ChipShape
import dev.ruka.keyline.domain.theme.IconStyle
import dev.ruka.keyline.ui.theme.LocalLook

private const val TINTED_CHIP = 0xFF161616

@Composable
fun ThemedIcon(
    packageName: String,
    activityName: String,
    size: Dp,
    preview: ImageBitmap? = null,
    padEnd: Boolean = true,
) {
    val context = LocalContext.current
    val look = LocalLook.current.look
    if (look.iconStyle == IconStyle.TextOnly) return
    val themed = look.iconStyle == IconStyle.Monochrome ||
        look.iconStyle == IconStyle.OutlineChip ||
        look.iconStyle == IconStyle.Tinted
    val glyphColor = if (look.iconStyle == IconStyle.Tinted) look.palette.accent else look.palette.foreground
    val chipColor = if (look.iconStyle == IconStyle.Tinted) TINTED_CHIP else look.chipColor
    val generation = ThemedIconCache.generation.intValue
    val component = remember(packageName, activityName) { ComponentName(packageName, activityName) }
    val cacheKey = remember(component, look.iconStyle, glyphColor, chipColor, generation) {
        ThemedIconCache.key(component, look.iconStyle, glyphColor.toIntColor(), chipColor.toIntColor(), generation)
    }
    var bitmap by remember(cacheKey) { mutableStateOf(if (themed) ThemedIconCache.peek(cacheKey) else null) }
    if (preview == null && themed) {
        LaunchedEffect(cacheKey) {
            if (bitmap != null) return@LaunchedEffect
            bitmap = ThemedIconCache.load(
                context.applicationContext,
                component,
                look.iconStyle,
                glyphColor.toIntColor(),
                chipColor.toIntColor(),
                cacheKey,
            )
        }
    }
    val plainSlot = remember(component, look.iconStyle, look.iconPack, AppIconCache.generation.intValue) {
        "${AppIconCache.generation.intValue}|${component.flattenToShortString()}|${look.iconStyle.name}|${look.iconPack}"
    }
    var plain by remember(plainSlot) { mutableStateOf(if (themed) null else AppIconCache.peek(plainSlot)) }
    if (preview == null && !themed) {
        LaunchedEffect(plainSlot) {
            if (plain != null) return@LaunchedEffect
            plain = AppIconCache.load(
                context.applicationContext,
                component,
                96,
                look.iconPack,
                plainSlot,
            )
        }
    }
    val rendered = remember(bitmap) { bitmap?.asImageBitmap() }
    val plainImage = remember(plain) { plain?.asImageBitmap() }
    val live = preview ?: rendered ?: plainImage
    val shape = chipShape(look.chipShape)
    val end = if (padEnd) 10.dp else 0.dp
    if (look.iconStyle == IconStyle.OutlineChip || look.iconStyle == IconStyle.Tinted) {
        val plate = if (look.iconStyle == IconStyle.Tinted) Color(TINTED_CHIP) else Color(look.chipColor)
        Box(
            Modifier
                .padding(end = end)
                .size(size)
                .clip(shape)
                .background(plate),
        ) {
            if (live != null) {
                Image(
                    bitmap = live,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(size * 0.12f),
                )
            }
        }
    } else if (live != null) {
        Image(
            bitmap = live,
            contentDescription = null,
            modifier = Modifier.padding(end = end).size(size).clip(shape),
        )
    } else {
        Box(Modifier.padding(end = end).size(size))
    }
}

private fun Long.toIntColor(): Int = (this and 0xffffffffL).toInt()

private fun chipShape(shape: ChipShape): Shape = when (shape) {
    ChipShape.Circle -> CircleShape
    ChipShape.Squircle -> RoundedCornerShape(percent = 40)
    ChipShape.RoundedSquare -> RoundedCornerShape(percent = 28)
}
