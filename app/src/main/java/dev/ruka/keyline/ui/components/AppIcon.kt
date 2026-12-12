package dev.ruka.keyline.ui.components

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import dev.ruka.keyline.data.icons.AppIconCache

@Composable
fun rememberAppIcon(packageName: String, activityName: String): ImageBitmap? {
    val context = LocalContext.current
    val component = remember(packageName, activityName) { ComponentName(packageName, activityName) }
    val slot = "${AppIconCache.generation.intValue}|${component.flattenToShortString()}|64"
    var bitmap by remember(slot) { mutableStateOf(AppIconCache.peek(slot)?.asImageBitmap()) }
    LaunchedEffect(slot) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = AppIconCache.load(context.applicationContext, component, 64, "", slot).asImageBitmap()
    }
    return bitmap
}
