package dev.ruka.keyline.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import dev.ruka.keyline.R
import dev.ruka.keyline.ui.theme.LocalKeylineColors

/**
 * Theme wallpaper, cropped so the flower stays on the right.
 * A left scrim keeps the clock and app names on the plain theme color.
 */
@Composable
fun HomeWallpaper(modifier: Modifier = Modifier) {
    val colors = LocalKeylineColors.current
    val artwork = if (colors.dark) R.drawable.wallpaper_dark else R.drawable.wallpaper_light
    Box(modifier.fillMaxSize()) {
        Image(
            painter = painterResource(artwork),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.00f to colors.background.copy(alpha = 0.94f),
                        0.42f to colors.background.copy(alpha = 0.82f),
                        0.62f to colors.background.copy(alpha = 0.38f),
                        0.82f to colors.background.copy(alpha = 0f),
                    ),
                ),
        )
    }
}
