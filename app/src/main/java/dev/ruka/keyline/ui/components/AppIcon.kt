package dev.ruka.keyline.ui.components

import android.content.ComponentName
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap

@Composable
fun rememberAppIcon(packageName: String, activityName: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName, activityName) {
        runCatching {
            val drawable: Drawable = context.packageManager.getActivityIcon(ComponentName(packageName, activityName))
            drawable.toBitmap(width = 64, height = 64).asImageBitmap()
        }.getOrNull()
    }
}
