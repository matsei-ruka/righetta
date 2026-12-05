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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.data.icons.IconPacks
import dev.ruka.keyline.domain.theme.ChipShape
import dev.ruka.keyline.domain.theme.IconStyle
import dev.ruka.keyline.ui.theme.LocalLook

@Composable
fun ThemedIcon(
    packageName: String,
    activityName: String,
    size: Dp,
    preview: ImageBitmap? = null,
    padEnd: Boolean = true,
) {
    val context = LocalContext.current
    val bundle = LocalLook.current
    val look = bundle.look
    if (look.iconStyle == IconStyle.TextOnly) return
    val bitmap = preview ?: remember(packageName, activityName, look.iconStyle, look.iconPack) {
        runCatching {
            val component = ComponentName(packageName, activityName)
            val raw = when (look.iconStyle) {
                IconStyle.Pack -> IconPacks.icon(context, look.iconPack, component, 96)
                IconStyle.Monochrome, IconStyle.OutlineChip -> IconPacks.monochrome(context, component, 96)
                else -> null
            }
            raw?.asImageBitmap() ?: context.packageManager.getActivityIcon(component)
                .let { drawable ->
                    val bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bmp)
                    drawable.setBounds(0, 0, 96, 96)
                    drawable.draw(canvas)
                    bmp.asImageBitmap()
                }
        }.getOrNull()
    }
    if (bitmap == null) return
    val shape = chipShape(look.chipShape)
    val tint = when (look.iconStyle) {
        IconStyle.Monochrome -> ColorFilter.tint(Color(look.palette.foreground))
        IconStyle.OutlineChip -> ColorFilter.tint(Color(look.palette.foreground))
        else -> null
    }
    if (look.iconStyle == IconStyle.OutlineChip) {
        Box(
            Modifier
                .padding(end = if (padEnd) 10.dp else 0.dp)
                .size(size)
                .clip(shape)
                .background(Color(look.chipColor)),
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                colorFilter = tint,
                modifier = Modifier.fillMaxSize().padding(size * 0.18f),
            )
        }
    } else {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            colorFilter = tint,
            modifier = Modifier.padding(end = if (padEnd) 10.dp else 0.dp).size(size).clip(shape),
        )
    }
}

private fun chipShape(shape: ChipShape): Shape = when (shape) {
    ChipShape.Circle -> CircleShape
    ChipShape.Squircle -> RoundedCornerShape(percent = 40)
    ChipShape.RoundedSquare -> RoundedCornerShape(percent = 28)
}
