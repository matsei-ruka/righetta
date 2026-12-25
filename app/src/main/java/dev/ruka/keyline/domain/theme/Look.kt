package dev.ruka.keyline.domain.theme

import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences

enum class ThemePreset { DefaultDark, DefaultLight, Dusk, Midnight, Peach, Forest, Riviera, Carbon, Obsidian, Aurora, Atelier, Ember, Omarchy, Atari }

enum class FontChoice { System, Inter, Outfit, SpaceGrotesk, Fredoka, Playfair, JetBrainsMono }

enum class IconStyle { Original, Monochrome, OutlineChip, Tinted, TextOnly, Pack }

enum class ChipShape { RoundedSquare, Circle, Squircle }

enum class BgKind { BuiltIn, Gallery, Solid, Gradient }

data class Palette(
    val background: Long,
    val foreground: Long,
    val secondary: Long,
    val tertiary: Long,
    val hairline: Long,
    val accent: Long,
    val chip: Long,
    val dark: Boolean,
)

data class PresetSpec(
    val preset: ThemePreset,
    val palette: Palette,
    val wallpaperId: String,
    val clockFont: FontChoice,
    val uiFont: FontChoice,
    val iconStyle: IconStyle,
    val chipShape: ChipShape,
    val dim: Int,
)

data class ResolvedLook(
    val preset: ThemePreset,
    val palette: Palette,
    val wallpaperId: String,
    val bgKind: BgKind,
    val bgColor: Long,
    val bgColor2: Long,
    val clockFont: FontChoice,
    val uiFont: FontChoice,
    val iconStyle: IconStyle,
    val chipShape: ChipShape,
    val chipColor: Long,
    val iconPack: String,
    val clockScale: Float,
    val dim: Float,
    val blur: Float,
    val autoWallpaper: Boolean,
    val systemWallpaper: Boolean,
)

object ThemePresets {
    private val dark = Palette(
        background = 0xFF12110F,
        foreground = 0xFFF4F1EA,
        secondary = 0xFFC9C2B6,
        tertiary = 0xFF9C968C,
        hairline = 0xFF34322E,
        accent = 0xFFE6A85C,
        chip = 0xFF2A2622,
        dark = true,
    )
    private val light = Palette(
        background = 0xFFF6F4EF,
        foreground = 0xFF161513,
        secondary = 0xFF5E5952,
        tertiary = 0xFF8A847A,
        hairline = 0xFFE4DFD6,
        accent = 0xFF8A5A12,
        chip = 0xFFE7D7C4,
        dark = false,
    )

    val all: List<PresetSpec> = listOf(
        PresetSpec(ThemePreset.DefaultDark, dark, "classic-dark", FontChoice.System, FontChoice.System, IconStyle.TextOnly, ChipShape.RoundedSquare, 0),
        PresetSpec(ThemePreset.DefaultLight, light, "classic-light", FontChoice.System, FontChoice.System, IconStyle.TextOnly, ChipShape.RoundedSquare, 0),
        PresetSpec(
            ThemePreset.Dusk,
            Palette(0xFF1A120C, 0xFFFFF4E8, 0xFFF0D2B4, 0xFFC9A88A, 0xFF3A2A22, 0xFFF0A050, 0xFFC46A32, true),
            "dusk", FontChoice.Fredoka, FontChoice.Outfit, IconStyle.OutlineChip, ChipShape.RoundedSquare, 34,
        ),
        PresetSpec(
            ThemePreset.Midnight,
            Palette(0xFF0C0820, 0xFFF3EEFF, 0xFFD4C8F0, 0xFFA898C8, 0xFF241838, 0xFFC9A6FF, 0xFF3A2870, true),
            "midnight", FontChoice.SpaceGrotesk, FontChoice.Inter, IconStyle.Monochrome, ChipShape.Circle, 20,
        ),
        PresetSpec(
            ThemePreset.Peach,
            Palette(0xFFF8E4D8, 0xFF3A241C, 0xFF6A4638, 0xFF8A6558, 0xFFF0D0C4, 0xFFC45C48, 0xFFF0C2B0, false),
            "peach", FontChoice.Fredoka, FontChoice.Outfit, IconStyle.OutlineChip, ChipShape.RoundedSquare, 18,
        ),
        PresetSpec(
            ThemePreset.Forest,
            Palette(0xFFE7EEE4, 0xFF1A2C22, 0xFF3A5244, 0xFF5C7364, 0xFFD5E4D0, 0xFF2F6B45, 0xFFC5DCC8, false),
            "forest", FontChoice.Playfair, FontChoice.Inter, IconStyle.OutlineChip, ChipShape.Squircle, 20,
        ),
        PresetSpec(
            ThemePreset.Riviera,
            Palette(0xFF0E2A3A, 0xFFF4FBFF, 0xFFD5E8F0, 0xFF9BB8C4, 0xFF1A3C4E, 0xFF3EC6E0, 0xFF1A4E62, true),
            "riviera", FontChoice.Outfit, FontChoice.Outfit, IconStyle.Original, ChipShape.RoundedSquare, 46,
        ),
        PresetSpec(
            ThemePreset.Carbon,
            Palette(0xFF000000, 0xFFF4F4F4, 0xFFD0D0D0, 0xFF9A9A9A, 0xFF2A2A2A, 0xFFC8C8C8, 0xFF222222, true),
            "carbon", FontChoice.JetBrainsMono, FontChoice.Inter, IconStyle.Monochrome, ChipShape.RoundedSquare, 8,
        ),
        PresetSpec(
            ThemePreset.Obsidian,
            Palette(0xFF07080C, 0xFFF1F5FA, 0xFFC3CCD8, 0xFF8B96A6, 0xFF1E2430, 0xFF6FE3F2, 0xFF151A24, true),
            "obsidian", FontChoice.SpaceGrotesk, FontChoice.Inter, IconStyle.Monochrome, ChipShape.Squircle, 10,
        ),
        PresetSpec(
            ThemePreset.Aurora,
            Palette(0xFF080A24, 0xFFF4F6FF, 0xFFCDD3F2, 0xFF9AA2CC, 0xFF222650, 0xFF4FE3C1, 0xFF1B2050, true),
            "aurora", FontChoice.Outfit, FontChoice.Inter, IconStyle.Tinted, ChipShape.Circle, 26,
        ),
        PresetSpec(
            ThemePreset.Atelier,
            Palette(0xFFF4EFE6, 0xFF171513, 0xFF4A453E, 0xFF7A736A, 0xFFE1D9CB, 0xFFD93A22, 0xFFE6DDCF, false),
            "swiss", FontChoice.SpaceGrotesk, FontChoice.Inter, IconStyle.OutlineChip, ChipShape.RoundedSquare, 6,
        ),
        PresetSpec(
            ThemePreset.Ember,
            Palette(0xFF140C10, 0xFFFFF3EA, 0xFFE6CBBB, 0xFFB69283, 0xFF3A242A, 0xFFFF9A5C, 0xFF3A1D24, true),
            "ember", FontChoice.Playfair, FontChoice.Outfit, IconStyle.Tinted, ChipShape.Squircle, 18,
        ),
        // Tokyo Night as shipped with Omarchy: slate #1a1b26, tiling card #24283b, Hyprland blue #7aa2f7.
        PresetSpec(
            ThemePreset.Omarchy,
            Palette(0xFF1A1B26, 0xFFC0CAF5, 0xFFA9B1D6, 0xFF7984B1, 0xFF414868, 0xFF7AA2F7, 0xFF24283B, true),
            "omarchy", FontChoice.JetBrainsMono, FontChoice.JetBrainsMono, IconStyle.Monochrome, ChipShape.RoundedSquare, 12,
        ),
        // Late-70s VCS retro: matte charcoal #141210, walnut surface #241c16, CRT amber-orange #f58220.
        PresetSpec(
            ThemePreset.Atari,
            Palette(0xFF141210, 0xFFF7EFE2, 0xFFE6CBB0, 0xFFB09A84, 0xFF3A2C22, 0xFFF58220, 0xFF241C16, true),
            "atari", FontChoice.JetBrainsMono, FontChoice.JetBrainsMono, IconStyle.OutlineChip, ChipShape.RoundedSquare, 16,
        ),
    )

    fun spec(preset: ThemePreset): PresetSpec = all.first { it.preset == preset }

    fun resolve(prefs: UserPreferences): ResolvedLook {
        val preset = ThemePreset.entries.firstOrNull { it.name == prefs.themePreset }
            ?: if (prefs.theme == ThemeMode.Light) ThemePreset.DefaultLight else ThemePreset.DefaultDark
        val base = spec(preset)
        val explicitPreset = prefs.themePreset.isNotBlank()
        val icon = IconStyle.entries.firstOrNull { it.name == prefs.iconStyle }
            ?: if (!explicitPreset && !prefs.showIcons) IconStyle.TextOnly else base.iconStyle
        val chip = ChipShape.entries.firstOrNull { it.name == prefs.chipShape } ?: base.chipShape
        val clock = FontChoice.entries.firstOrNull { it.name == prefs.clockFont } ?: base.clockFont
        val ui = FontChoice.entries.firstOrNull { it.name == prefs.uiFont } ?: base.uiFont
        val kind = BgKind.entries.firstOrNull { it.name == prefs.bgKind } ?: BgKind.BuiltIn
        val accent = if (prefs.accentOverride != 0L) prefs.accentOverride else base.palette.accent
        val chipColor = if (prefs.chipColor != 0L) prefs.chipColor else base.palette.chip
        val dim = if (prefs.themeDim >= 0) prefs.themeDim else base.dim
        val blur = if (prefs.themeBlur >= 0) prefs.themeBlur else 0
        return ResolvedLook(
            preset = preset,
            palette = base.palette.copy(accent = accent),
            wallpaperId = prefs.bgId.ifBlank { base.wallpaperId },
            bgKind = if (!explicitPreset && !prefs.wallpaper) BgKind.Solid else kind,
            bgColor = if (prefs.bgColor != 0L) prefs.bgColor else base.palette.background,
            bgColor2 = if (prefs.bgColor2 != 0L) prefs.bgColor2 else base.palette.chip,
            clockFont = clock,
            uiFont = ui,
            iconStyle = icon,
            chipShape = chip,
            chipColor = chipColor,
            iconPack = prefs.iconPack,
            clockScale = (prefs.clockScale.coerceIn(80, 140)) / 100f,
            dim = dim.coerceIn(0, 80) / 100f,
            blur = blur.coerceIn(0, 24).toFloat(),
            autoWallpaper = prefs.autoWallpaper,
            systemWallpaper = prefs.systemWallpaper,
        )
    }
}
