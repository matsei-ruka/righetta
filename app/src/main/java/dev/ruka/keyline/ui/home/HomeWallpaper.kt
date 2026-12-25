package dev.ruka.keyline.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.theme.BgKind
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeWallpaper(modifier: Modifier = Modifier) {
    val colors = LocalKeylineColors.current
    val look = LocalLook.current.look
    val systemDark = isSystemInDarkTheme()
    val artworkId = if (look.autoWallpaper) { if (systemDark) "classic-dark" else "classic-light" } else look.wallpaperId
    val artwork = wallpaperRes(artworkId)
    val context = LocalContext.current
    val gallery by produceState<ImageBitmap?>(null, look.bgKind, look.wallpaperId) {
        if (look.bgKind != BgKind.Gallery) {
            value = null
        } else {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(context.filesDir, "wallpapers/custom.jpg")
                    if (!file.exists()) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= 1080) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    val imageMod = Modifier.fillMaxSize().then(if (look.blur > 0.5f) Modifier.blur(look.blur.dp) else Modifier)
    Box(modifier.fillMaxSize().background(colors.background)) {
        when (look.bgKind) {
            BgKind.Solid -> Unit
            BgKind.Gradient -> Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(look.bgColor), Color(look.bgColor2))),
                ),
            )
            BgKind.Gallery -> gallery?.let {
                Image(it, contentDescription = null, modifier = imageMod, contentScale = ContentScale.Crop)
            }
            BgKind.BuiltIn -> Image(
                painter = painterResource(artwork),
                contentDescription = null,
                modifier = imageMod,
                contentScale = ContentScale.Crop,
                alignment = wallpaperAlign(artworkId),
            )
        }
        val veil = (0.22f + look.dim).coerceIn(0.12f, 0.9f)
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0.00f to colors.background.copy(alpha = veil),
                    0.42f to colors.background.copy(alpha = veil * 0.86f),
                    0.62f to colors.background.copy(alpha = veil * 0.4f),
                    0.82f to colors.background.copy(alpha = 0f),
                ),
            ),
        )
    }
}

fun wallpaperRes(id: String): Int = when (id) {
    "classic-light" -> R.drawable.wallpaper_light
    "dusk" -> R.drawable.wallpaper_dusk
    "midnight" -> R.drawable.wallpaper_midnight
    "peach" -> R.drawable.wallpaper_peach
    "forest" -> R.drawable.wallpaper_forest
    "riviera" -> R.drawable.wallpaper_riviera
    "carbon" -> R.drawable.wallpaper_carbon
    "obsidian" -> R.drawable.wallpaper_obsidian
    "aurora" -> R.drawable.wallpaper_aurora
    "swiss" -> R.drawable.wallpaper_swiss
    "ember" -> R.drawable.wallpaper_ember
    "omarchy" -> R.drawable.wallpaper_omarchy
    "atari" -> R.drawable.wallpaper_atari
    else -> R.drawable.wallpaper_dark
}

fun wallpaperAlign(id: String): Alignment =
    if (id == "classic-dark" || id == "classic-light") Alignment.CenterEnd else Alignment.Center

val builtinWallpapers = listOf(
    "classic-dark",
    "classic-light",
    "dusk",
    "midnight",
    "peach",
    "forest",
    "riviera",
    "carbon",
    "obsidian",
    "aurora",
    "swiss",
    "ember",
    "omarchy",
    "atari",
)
