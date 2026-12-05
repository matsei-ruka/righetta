package dev.ruka.keyline.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.theme.Palette
import dev.ruka.keyline.domain.theme.ResolvedLook
import dev.ruka.keyline.domain.theme.ThemePresets

/**
 * System sans for now. Replace [family] when a branded face is added;
 * clock, events, and app names all read it from here.
 */
object KeylineFont {
    val family: FontFamily = FontFamily.SansSerif
}

data class KeylineColors(
    val background: Color,
    val foreground: Color,
    val secondary: Color,
    val tertiary: Color,
    val hairline: Color,
    val accent: Color,
    val dark: Boolean,
)

fun keylineColors(accent: Accent, theme: ThemeMode = ThemeMode.Dark): KeylineColors {
    val accentColor = if (theme == ThemeMode.Dark) Color(accent.argb) else Color(accent.inkArgb)
    return if (theme == ThemeMode.Dark) {
        KeylineColors(
            background = Color(0xFF12110F),
            foreground = Color(0xFFF4F1EA),
            secondary = Color(0xFFC9C2B6),
            tertiary = Color(0xFF9C968C),
            hairline = Color(0xFF34322E),
            accent = accentColor,
            dark = true,
        )
    } else {
        KeylineColors(
            background = Color(0xFFF6F4EF),
            foreground = Color(0xFF161513),
            secondary = Color(0xFF5E5952),
            tertiary = Color(0xFF8A847A),
            hairline = Color(0xFFE4DFD6),
            accent = accentColor,
            dark = false,
        )
    }
}

@Composable
fun keylineText(
    color: Color,
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    family: FontFamily? = null,
): TextStyle = TextStyle(
    color = color,
    fontSize = size,
    fontWeight = weight,
    fontFamily = family ?: LocalLook.current.uiFamily,
)

fun colorsFrom(palette: Palette): KeylineColors = KeylineColors(
    background = Color(palette.background),
    foreground = Color(palette.foreground),
    secondary = Color(palette.secondary),
    tertiary = Color(palette.tertiary),
    hairline = Color(palette.hairline),
    accent = Color(palette.accent),
    dark = palette.dark,
)

val LocalKeylineColors = staticCompositionLocalOf { keylineColors(Accent.Amber) }

val LocalLook = staticCompositionLocalOf {
    ThemePresets.resolve(
        dev.ruka.keyline.domain.model.UserPreferences(),
    ).let { look ->
        LookBundle(look, FontFamily.SansSerif, FontFamily.SansSerif)
    }
}

data class LookBundle(
    val look: ResolvedLook,
    val uiFamily: FontFamily,
    val clockFamily: FontFamily,
)
