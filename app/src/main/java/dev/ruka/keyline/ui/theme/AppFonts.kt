package dev.ruka.keyline.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.theme.FontChoice

object AppFonts {
    private val inter = variable(R.font.inter)
    private val outfit = variable(R.font.outfit)
    private val space = variable(R.font.spacegrotesk)
    private val fredoka = variable(R.font.fredoka)
    private val playfair = variable(R.font.playfair)
    private val mono = variable(R.font.jetbrainsmono)

    fun family(choice: FontChoice): FontFamily = when (choice) {
        FontChoice.System -> FontFamily.SansSerif
        FontChoice.Inter -> inter
        FontChoice.Outfit -> outfit
        FontChoice.SpaceGrotesk -> space
        FontChoice.Fredoka -> fredoka
        FontChoice.Playfair -> playfair
        FontChoice.JetBrainsMono -> mono
    }

    private fun variable(res: Int): FontFamily = FontFamily(
        Font(res, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(res, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(res, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )
}
