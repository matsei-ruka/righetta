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
import dev.ruka.keyline.data.icons.IconPacks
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
    val original = remember(packageName, activityName, look.iconStyle, look.iconPack) {
        if (themed) {
            null
        } else {
            runCatching {
                val raw = if (look.iconStyle == IconStyle.Pack) {
                    IconPacks.icon(context, look.iconPack, component, 96)
                } else {
                    null
                }
                raw?.asImageBitmap() ?: context.packageManager.getActivityIcon(component).let { drawable ->
                    val drawn = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(drawn)
                    drawable.setBounds(0, 0, 96, 96)
                    drawable.draw(canvas)
                    drawn.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val rendered = remember(bitmap) { bitmap?.asImageBitmap() }
    val live = preview ?: rendered ?: original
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
    }
}

private fun Long.toIntColor(): Int = (this and 0xffffffffL).toInt()

private fun chipShape(shape: ChipShape): Shape = when (shape) {
    ChipShape.Circle -> CircleShape
    ChipShape.Squircle -> RoundedCornerShape(percent = 40)
    ChipShape.RoundedSquare -> RoundedCornerShape(percent = 28)
}
