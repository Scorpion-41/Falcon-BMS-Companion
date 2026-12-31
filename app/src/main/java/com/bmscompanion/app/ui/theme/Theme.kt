package com.bmscompanion.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * One set of colours, whatever the app is being drawn on.
 *
 * The app itself is a dark HUD, which is right on a phone in a dark room and beside a monitor. A kneeboard is not a
 * screen you look at, it is a page you glance down at with a helmet on, so it gets ink on paper instead: no saturated
 * colour to catch the eye, no glow, and enough contrast to read at an angle. [Paper] is for daylight, [PaperNight] for
 * a night mission, where a white page in the cockpit would blind you.
 */
@Immutable
data class Skin(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val outline: Color,
    val green: Color,
    val amber: Color,
    val cyan: Color,
    val red: Color,
    val blue: Color,
    val magenta: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val light: Boolean,
    /** Edges of keys, fields and switches: about 3:1 on [surface], where [outline] is a decorative hairline. */
    val outlineStrong: Color,
    /** A legend on a filled [amber] key. */
    val onAccent: Color,
    /**
     * Caution: a lamp or a line that asks the pilot to act. Apart from [amber] (brass), which is left to selection and
     * the primary key, so a caution lamp never reads as the selection bar (the review, 2.9).
     */
    val caution: Color,
    /**
     * What names a figure: the label beside or over a value, a table's column head, a small legend. A cool slate apart
     * from the text inks, so a label and its value differ in hue, weight and tone at once. Paper and the map inks keep
     * their dim ink.
     */
    val label: Color = textDim,
    /** A section heading on its band ([com.bmscompanion.app.ui.components.headBand]). */
    val head: Color = text,
)

/**
 * The maps' inks on a dark ground: the screen palette as it was up to 1.4.5, kept for every map drawing pass
 * ([HudSkin.mapPass]) so that no symbol, label or ring on a map changes colour with the app's look.
 */
private val MapDark = Skin(
    bg = Color(0xFF0A0F14), surface = Color(0xFF111820), surface2 = Color(0xFF16202A), surface3 = Color(0xFF1D2935),
    outline = Color(0xFF2A3947),
    green = Color(0xFF5BE38A), amber = Color(0xFFFFB547), cyan = Color(0xFF56C8F5),
    red = Color(0xFFFF5A5F), blue = Color(0xFF4F8DFF), magenta = Color(0xFFE07BFF),
    text = Color(0xFFE6EDF3), textDim = Color(0xFF93A4B4), textFaint = Color(0xFF5E7082),
    light = false,
    outlineStrong = Color(0xFF3E5163), onAccent = Color(0xFF231500), caution = Color(0xFFFFB547),
)

/**
 * The screen ("Panel"): a night-lit instrument panel. Olive-black ground, flat plates on three surface steps, and the
 * cockpit's colour code for state — green go, amber caution or selected, red warning, cyan advisory.
 */
internal val PanelDark = Skin(
    // a muted, military panel (the owner, 12-06: professional, never bright or colourful): gunmetal olive ground,
    // flat plates, off-white legends, and five desaturated signal colours that keep their meaning — brass for
    // selected and caution, olive green for go, slate teal for advisory, brick for warning, steel for friendly
    bg = Color(0xFF0F110F), surface = Color(0xFF171A17), surface2 = Color(0xFF1E221E), surface3 = Color(0xFF272C27),
    outline = Color(0xFF343A33),
    green = Color(0xFF86A872), amber = Color(0xFFC8A24E), cyan = Color(0xFF7BA3AE),
    red = Color(0xFFD06C58), blue = Color(0xFF7F95B5), magenta = Color(0xFFA28CA8),
    text = Color(0xFFDCDED5), textDim = Color(0xFFA0A598), textFaint = Color(0xFF80867A),
    light = false,
    outlineStrong = Color(0xFF656D62), onAccent = Color(0xFF15130D), caution = Color(0xFFC98A45),
    label = Color(0xFF8FA3AE), head = Color(0xFFD3D9D2),
)

/**
 * The screen in daylight (Setup's Appearance, [AppLook]): the same panel on a pale stone-olive ground. Plates are a
 * step lighter than the ground, rows and key faces a step darker, and the signal colours are the dark panel's hues
 * taken down to ink strength: every one of them, and every text tier, is at least 4.5:1 on the ground, a plate and a
 * row band (`--lookcontrast`). Not the kneeboard's cream paper, which is another object.
 */
internal val PanelLight = Skin(
    bg = Color(0xFFE6E8E1), surface = Color(0xFFF1F2ED), surface2 = Color(0xFFDFE2D9), surface3 = Color(0xFFD2D6CB),
    outline = Color(0xFFB8BDAF),
    green = Color(0xFF3A6229), amber = Color(0xFF76560F), cyan = Color(0xFF2B5E6B),
    red = Color(0xFF9E3A28), blue = Color(0xFF35557F), magenta = Color(0xFF6A4C74),
    text = Color(0xFF14170F), textDim = Color(0xFF444A3F), textFaint = Color(0xFF5C6356),
    light = true,
    outlineStrong = Color(0xFF767D6E), onAccent = Color(0xFFFFFFFF), caution = Color(0xFF8F4A12),
    label = Color(0xFF4F6170), head = Color(0xFF2E3A2A),
)

/**
 * The light panel on unbleached paper ("Sand"): between Light and Dark for a room Light is too white for. A warm
 * parchment with leather and olive inks, laid on a faint paper texture ([Texture]). The same steps, the same hues and
 * the same 4.5:1 floors ([PanelLight]).
 */
internal val PanelSand = Skin(
    bg = Color(0xFFD9CAAE), surface = Color(0xFFE4D8C0), surface2 = Color(0xFFCFBE9F), surface3 = Color(0xFFC2AF8D),
    outline = Color(0xFFB5A280),
    green = Color(0xFF3A4F1C), amber = Color(0xFF6B4010), cyan = Color(0xFF1E4C54),
    red = Color(0xFF84301E), blue = Color(0xFF2C4569), magenta = Color(0xFF5C3C5C),
    text = Color(0xFF1A140C), textDim = Color(0xFF43392A), textFaint = Color(0xFF524632),
    light = true,
    outlineStrong = Color(0xFF75654A), onAccent = Color(0xFFFFFFFF), caution = Color(0xFF7A3808),
    label = Color(0xFF454E4A), head = Color(0xFF3A2E1A),
)

/**
 * Field green ("Olive"): olive drab canvas with stencil-cream legends, a dark look a step lighter and warmer than
 * [PanelDark]. The dark panel's signal colours a step paler, so each still holds 4.5:1 on the ground, a plate and a row.
 */
internal val PanelOlive = Skin(
    bg = Color(0xFF2F3826), surface = Color(0xFF38422D), surface2 = Color(0xFF424D35), surface3 = Color(0xFF4D593F),
    outline = Color(0xFF55614A),
    green = Color(0xFFA9CC8C), amber = Color(0xFFDDBB6C), cyan = Color(0xFF9FC6CC),
    red = Color(0xFFF0B2A0), blue = Color(0xFFAFC2DC), magenta = Color(0xFFCDB6D0),
    text = Color(0xFFFAF7EA), textDim = Color(0xFFC9C9B2), textFaint = Color(0xFFBCBEA6),
    light = false,
    outlineStrong = Color(0xFF99A287), onAccent = Color(0xFF1B1707), caution = Color(0xFFEBB684),
    label = Color(0xFFA9BDB6), head = Color(0xFFE6E2CC),
)

/**
 * Daylight: an old sheet of paper with the page printed on it.
 *
 * Aged stock rather than white — warm, slightly brown, the colour of a chart that has been in a flight suit pocket —
 * and one family of inks over it: sepia, olive, slate, brick, all mixed down so that nothing on the board is brighter
 * than anything else. A kneeboard is read at a glance in a lit cockpit, and a colour that jumps is a colour that
 * pulls the eye off the instruments.
 */
private val Paper = Skin(
    bg = Color(0xFFE5DAC0), surface = Color(0xFFEDE3CD), surface2 = Color(0xFFDCD0B2), surface3 = Color(0xFFCFC2A1),
    outline = Color(0xFFB0A183),
    green = Color(0xFF4A6146), amber = Color(0xFF7A5A24), cyan = Color(0xFF3E5A68),
    red = Color(0xFF8A3A2E), blue = Color(0xFF3B5470), magenta = Color(0xFF6A4A62),
    text = Color(0xFF2A2318), textDim = Color(0xFF5E5442), textFaint = Color(0xFF8C8168),
    light = true,
    outlineStrong = Color(0xFF8C8168), onAccent = Color(0xFFFFFFFF), caution = Color(0xFF8A4F1E),
)

/** Night: the same sheet under a dimmed floodlight. Nothing bright enough to leave an after-image. */
private val PaperNight = Skin(
    bg = Color(0xFF15120B), surface = Color(0xFF1D1A12), surface2 = Color(0xFF262218), surface3 = Color(0xFF30291E),
    outline = Color(0xFF46402F),
    green = Color(0xFF7A9578), amber = Color(0xFFA8823F), cyan = Color(0xFF6E8C9C),
    red = Color(0xFFA96A5F), blue = Color(0xFF7286A3), magenta = Color(0xFF98849C),
    text = Color(0xFFD3CBB6), textDim = Color(0xFF948B79), textFaint = Color(0xFF6A6252),
    light = false,
    outlineStrong = Color(0xFF6A6252), onAccent = Color(0xFF15120B), caution = Color(0xFFA8743C),
)

/**
 * Inks for a map drawn on a light ground — the chart style. The screen palette is made for a dark background and
 * disappears on white: pale cyan contacts, a white label with a black blur behind it that reads as a smudge. These
 * are the same hues taken down to where they hold against paper-white terrain.
 */
private val HudOnLight = Skin(
    bg = Color(0xFFF3F1EA), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFE8E5DC), surface3 = Color(0xFFD9D5CA),
    outline = Color(0xFF8A8678),
    green = Color(0xFF1B7A33), amber = Color(0xFFA85600), cyan = Color(0xFF0B5FA8),
    red = Color(0xFFBE1B1B), blue = Color(0xFF123FA8), magenta = Color(0xFF7D25A8),
    text = Color(0xFF12151A), textDim = Color(0xFF3E444E), textFaint = Color(0xFF69707A),
    light = true,
    outlineStrong = Color(0xFF69707A), onAccent = Color(0xFFFFFFFF), caution = Color(0xFFA85600),
)

/**
 * Which skin is in use: a kneeboard's paper ([board], [night]), else the screen's panel, dark or light ([light], set
 * by [AppLook] alone).
 */
object HudSkin {
    var board by mutableStateOf(false)
    var night by mutableStateOf(false)
    var light by mutableStateOf(false)
    /** With [light]: the sand panel in place of the light one ([AppLook]). */
    var sand by mutableStateOf(false)

    /** Without [light]: the olive panel in place of the dark one ([AppLook]). */
    var olive by mutableStateOf(false)

    /** The light panel in use: Light's or Sand's. */
    val lightPanel: Skin get() = if (sand) PanelSand else PanelLight

    /** The screen's panel in use, whatever pass is being drawn. */
    val panel: Skin get() = if (light) lightPanel else if (olive) PanelOlive else PanelDark

    /**
     * True for the length of one map drawing pass ([inMapInks]), and true with it when that map is a light one.
     * Deliberately not Compose state: both are set and cleared inside a single draw, so nothing observes them and
     * nothing recomposes because of them.
     */
    var mapPass = false
    var mapLight = false

    /** True for the length of one drawing pass on dark instrument glass ([onGlass]); plain, like [mapPass]. */
    var glassPass = false

    val current: Skin get() = when {
        mapPass -> if (mapLight) HudOnLight else MapDark
        board -> if (night) PaperNight else Paper
        glassPass -> PanelDark
        else -> panel
    }

    /** The inks for what sits on dark instrument glass: the dark panel's, whatever the look; a board keeps its own. */
    val glass: Skin get() = if (board || mapPass) current else PanelDark
}

/**
 * Draws [block] in the dark panel's inks: for what stays as it is in the light look — instrument glass (a DED, a
 * scope), every theater map (`TheaterMap` wraps its whole drawing so), a printed page's map. A drawing pass only,
 * never round composable content; a style made in composition for such a drawing takes [HudSkin.glass].
 */
inline fun <T> onGlass(block: () -> T): T {
    val was = HudSkin.glassPass
    HudSkin.glassPass = true
    try {
        return block()
    } finally {
        HudSkin.glassPass = was
    }
}

/**
 * A colour thinned as ink (a text, a lamp, a line). On the light panel thinning costs twice the contrast, so there
 * half the transparency is given back, and in the olive one; the dark look is as written.
 */
fun Color.ink(alpha: Float): Color = copy(alpha = if (Hud.screenLight || Hud.screenOlive) 1f - (1f - alpha) * 0.5f else alpha)

/**
 * Draws [block] in the screen's inks, even on a kneeboard.
 *
 * A board's map is a picture of the ground, not a sheet of paper. The paper inks — sepia, slate, brick, mixed down on
 * purpose so that nothing on a page jumps — sank into the relief: route labels, friendlies, hostiles and your own jet
 * could hardly be read in the headset, while the tanker and AWACS tracks, which have fixed bright colours, read fine.
 * So the map's symbols and labels are drawn as the app draws them; the page around the map keeps its paper.
 */
inline fun <T> inMapInks(onLightMap: Boolean, block: () -> T): T {
    val wasPass = HudSkin.mapPass
    val wasLight = HudSkin.mapLight
    HudSkin.mapPass = true
    HudSkin.mapLight = onLightMap
    try {
        return block()
    } finally {
        HudSkin.mapPass = wasPass
        HudSkin.mapLight = wasLight
    }
}

/**
 * The app's colours. Every screen reads these, so switching skin re-draws the lot; nothing may copy one into a
 * top-level `val`, which would freeze it on whatever the skin was at class-load.
 */
object Hud {
    val Bg: Color get() = HudSkin.current.bg
    val Surface: Color get() = HudSkin.current.surface
    val Surface2: Color get() = HudSkin.current.surface2
    val Surface3: Color get() = HudSkin.current.surface3
    val Outline: Color get() = HudSkin.current.outline
    val Green: Color get() = HudSkin.current.green
    val Amber: Color get() = HudSkin.current.amber
    val Cyan: Color get() = HudSkin.current.cyan
    val Red: Color get() = HudSkin.current.red
    val Blue: Color get() = HudSkin.current.blue
    val Magenta: Color get() = HudSkin.current.magenta
    val Text: Color get() = HudSkin.current.text
    val TextDim: Color get() = HudSkin.current.textDim
    val TextFaint: Color get() = HudSkin.current.textFaint
    val OutlineStrong: Color get() = HudSkin.current.outlineStrong
    val OnAccent: Color get() = HudSkin.current.onAccent
    /** A lamp or line that asks the pilot to act (orange-brass); [Amber] is brass, for selection and the primary key. */
    val Caution: Color get() = HudSkin.current.caution

    /** The ink of a label, a column head or a small legend, whatever names a value; the value itself is [Text], bolder. */
    val Label: Color get() = HudSkin.current.label

    /** [Label] for a legend that paper prints in its faint ink. */
    val LabelFaint: Color get() = if (HudSkin.board && !HudSkin.mapPass) HudSkin.current.textFaint else HudSkin.current.label

    /** A section heading's ink. */
    val Head: Color get() = HudSkin.current.head

    /** The strip a section heading stands on: the heading's own ink, thin enough that the look's texture shows through. */
    val Band: Color get() = Head.copy(alpha = if (screenLight) 0.09f else if (screenOlive) 0.06f else 0.08f)

    /**
     * The shade behind every second row of a list of values: the text's ink, thin enough that the look's texture shows
     * through and always weaker than [Band]. `--lookcontrast` holds every ink of a row to 4.5:1 on it.
     */
    val RowBand: Color get() = Text.copy(alpha = if (screenLight) (if (HudSkin.sand) 0.06f else 0.05f) else if (screenOlive) 0.045f else 0.05f)

    /** True while the app is drawing on paper rather than on a screen. */
    val onPaper: Boolean get() = HudSkin.board

    /** On paper and drawing in paper inks — false inside a map, which is drawn in inks that suit the ground. */
    val paperInks: Boolean get() = HudSkin.board && !HudSkin.mapPass

    /** Drawing on a map whose ground is light (the chart style): symbols and labels go dark, haloed in white. */
    val onLightMap: Boolean get() = HudSkin.mapPass && HudSkin.mapLight

    /**
     * The app's own pages are drawn light (Setup's Appearance): never on a kneeboard, inside a map pass or on
     * instrument glass. This, not [onPaper], is the test for "light".
     */
    val screenLight: Boolean get() = HudSkin.light && !HudSkin.board && !HudSkin.mapPass && !HudSkin.glassPass

    /** The app's own pages are drawn in the olive look: a dark look, so [screenLight] is false with it. */
    val screenOlive: Boolean get() = HudSkin.olive && !HudSkin.light && !HudSkin.board && !HudSkin.mapPass && !HudSkin.glassPass

    /**
     * The ground is light: a light map being drawn, or the light panel itself. For the maps' named inks (Friendly,
     * the tanker's mint, the SAM red) where they are also used on a page: a legend lamp, a list, a card.
     */
    val lightGround: Boolean get() = onLightMap || screenLight

    /** The shade under the mouse and under a press, for a control that draws its own. */
    val Hover: Color get() = if (screenLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f)
    val Press: Color get() = if (screenLight) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.18f)

    /**
     * A plate laid over a map or a picture: see-through in the dark look as written, nearly opaque in the light one,
     * where dark text on a light veil over dark ground would be lost.
     */
    fun veil(c: Color, alpha: Float): Color = c.copy(alpha = if (screenLight) maxOf(alpha, 0.97f) else if (screenOlive) maxOf(alpha, 0.9f) else alpha)

    /** A colour's tint as the fill behind its own text: held to where that text stays 4.5:1 on the light panel. */
    fun tint(c: Color, alpha: Float): Color = 
        c.copy(alpha = if (screenLight) minOf(alpha, if (HudSkin.sand) 0.10f else 0.12f) else if (screenOlive) minOf(alpha, 0.10f) else alpha)

    /**
     * The ground of a dark inset that is no instrument (a line of code, a radio call's text, a small diagram): as
     * written in the dark look, the panel's own inset in the light one, so its [Hud] inks read on it.
     */
    fun inset(dark: Color): Color = if (screenLight) HudSkin.current.surface2 else if (screenOlive) Color(0xFF232A1C) else dark

    /**
     * A tooltip: a dark plate with cream ink in every look, so it stands off whatever page it lies over. The three go
     * together: never the page's own [Text] on this ground, which is black on black in the light looks.
     */
    val TipGround: Color get() = when {
        screenLight -> if (HudSkin.sand) Color(0xFF2B251A) else Color(0xFF242823)
        screenOlive -> Color(0xFF191E13)
        else -> Color(0xFF242924)
    }
    val TipInk: Color get() = if (HudSkin.sand && screenLight) Color(0xFFF3EBDA) else Color(0xFFEFF0EA)
    val TipEdge: Color get() = if (screenLight) Color(0xFF55594F) else Color(0xFF6F776A)

}

/** [Hud]'s colours for what sits on dark instrument glass in a composable (a drawing pass uses [onGlass]). */
object Glass {
    val Green: Color get() = HudSkin.glass.green
    val TextFaint: Color get() = HudSkin.glass.textFaint

    /**
     * A [Hud] colour handed to something that draws on dark glass (an RWR symbol's colour): in the light look the
     * dark panel's colour of the same name, else as given.
     */
    fun of(c: Color): Color {
        if (!Hud.screenLight) return c
        val l = HudSkin.lightPanel
        val d = PanelDark
        return when (c) {
            l.green -> d.green; l.amber -> d.amber; l.cyan -> d.cyan; l.red -> d.red; l.blue -> d.blue; l.magenta -> d.magenta
            l.caution -> d.caution; l.text -> d.text; l.textDim -> d.textDim; l.textFaint -> d.textFaint
            l.outline -> d.outline; l.outlineStrong -> d.outlineStrong
            else -> c
        }
    }
}

private fun schemeFor(s: Skin) = if (s === PanelLight || s === PanelSand) {
    lightColorScheme(
        primary = s.amber, onPrimary = Color(0xFFFFFFFF), primaryContainer = s.surface3, onPrimaryContainer = s.text,
        secondary = s.green, onSecondary = Color(0xFFFFFFFF), secondaryContainer = s.surface3, onSecondaryContainer = s.text,
        tertiary = s.cyan, onTertiary = Color(0xFFFFFFFF), tertiaryContainer = s.surface3, onTertiaryContainer = s.text,
        error = s.red, onError = Color(0xFFFFFFFF), errorContainer = if (s === PanelSand) Color(0xFFD8C3B0) else Color(0xFFE7DCD5), onErrorContainer = s.red,
        background = s.bg, onBackground = s.text,
        surface = s.surface, onSurface = s.text,
        surfaceVariant = s.surface2, onSurfaceVariant = s.textDim,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = s.bg, surfaceContainerLow = s.surface, surfaceContainer = s.surface,
        surfaceContainerHigh = s.surface2, surfaceContainerHighest = s.surface3,
        surfaceBright = s.surface, surfaceDim = s.surface3,
        outline = s.outlineStrong, outlineVariant = s.outline,
        inverseSurface = if (s === PanelSand) Color(0xFF2A281F) else Color(0xFF262A24), inverseOnSurface = s.bg, inversePrimary = Color(0xFFC8A24E),
        scrim = Color(0x66000000),
    )
} else if (s.light) {
    lightColorScheme(
        primary = s.amber, onPrimary = Color(0xFFFFFFFF), primaryContainer = s.surface3, onPrimaryContainer = s.text,
        secondary = s.green, onSecondary = Color(0xFFFFFFFF), secondaryContainer = s.surface3, onSecondaryContainer = s.text,
        tertiary = s.cyan, onTertiary = Color(0xFFFFFFFF), tertiaryContainer = s.surface3, onTertiaryContainer = s.text,
        error = s.red,
        background = s.bg, onBackground = s.text,
        surface = s.surface, onSurface = s.text,
        surfaceVariant = s.surface2, onSurfaceVariant = s.textDim,
        surfaceContainerLowest = s.bg, surfaceContainerLow = s.surface, surfaceContainer = s.surface2,
        surfaceContainerHigh = s.surface3, surfaceContainerHighest = s.surface3,
        outline = s.outline, outlineVariant = s.outline,
        inverseSurface = s.text, inverseOnSurface = s.bg,
        scrim = Color(0x66000000),
    )
} else {
    darkColorScheme(
        primary = s.amber, onPrimary = s.onAccent, primaryContainer = s.surface3, onPrimaryContainer = s.text,
        secondary = s.green, onSecondary = Color(0xFF00210C), secondaryContainer = s.surface3, onSecondaryContainer = s.text,
        tertiary = s.cyan, onTertiary = Color(0xFF002233), tertiaryContainer = s.surface3, onTertiaryContainer = s.text,
        error = s.red,
        background = s.bg, onBackground = s.text,
        surface = s.surface, onSurface = s.text,
        surfaceVariant = s.surface2, onSurfaceVariant = s.textDim,
        surfaceContainerLowest = s.bg, surfaceContainerLow = s.surface, surfaceContainer = s.surface2,
        surfaceContainerHigh = s.surface3, surfaceContainerHighest = s.surface3,
        outline = s.outlineStrong, outlineVariant = s.outline,
        inverseSurface = s.text, inverseOnSurface = s.bg,
        scrim = Color(0xCC000000),
    )
}

/**
 * The screen's faces, set by each platform's entry point before the first composition; null = the platform's default
 * face. Barlow for text, Barlow Semi Condensed for titles, Barlow Condensed for legends (SIL Open Font Licence,
 * `fonts/` in the app's assets). Paper (a kneeboard) keeps its serif, and the Planner's forms WDP's Arial (`WdpType`).
 */
/**
 * The overhaul's corners: a screen's 16, 14 and 12 dp radius becomes 4 dp, 11 to 8 dp becomes 3 dp. On paper (a
 * kneeboard) the radius [was] stays, so the boards are unchanged. Read at use, never kept in a top-level val.
 */
fun hudRound(was: Int): RoundedCornerShape =
    RoundedCornerShape(if (Hud.onPaper) was.dp else if (was >= 12) 4.dp else 3.dp)

object HudFonts {
    var text: FontFamily? by mutableStateOf(null)
    var title: FontFamily? by mutableStateOf(null)
    var legend: FontFamily? by mutableStateOf(null)
    var mono: FontFamily? by mutableStateOf(null)
}

/** Figures: frequencies, times, coordinates, the DED. */
val Mono: FontFamily get() = HudFonts.mono ?: FontFamily.Monospace

private val base = Typography()

/**
 * The screen's type scale ("Panel"). Every style names its family, or a `Text` without a style would fall back on the
 * platform's face. The families have no 700: a bold request is set in 600, which is intended.
 */
private fun screenTypography(text: FontFamily?, title: FontFamily?, legend: FontFamily?): Typography {
    val t = text ?: FontFamily.Default
    val h = title ?: t
    val l = legend ?: t
    val semi = FontWeight.SemiBold
    val c: TextStyle.() -> TextStyle = { if (text != null) capsCentred() else this }
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = h, fontWeight = semi).c(),
        displayMedium = base.displayMedium.copy(fontFamily = h, fontWeight = semi).c(),
        displaySmall = base.displaySmall.copy(fontFamily = l, fontWeight = semi, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp).c(),
        headlineLarge = base.headlineLarge.copy(fontFamily = h, fontWeight = semi).c(),
        headlineMedium = base.headlineMedium.copy(fontFamily = h, fontWeight = semi, fontSize = 26.sp, lineHeight = 30.sp).c(),
        headlineSmall = base.headlineSmall.copy(fontFamily = h, fontWeight = semi, fontSize = 22.sp, lineHeight = 26.sp).c(),
        titleLarge = base.titleLarge.copy(fontFamily = h, fontWeight = semi, fontSize = 20.sp, lineHeight = 24.sp).c(),
        titleMedium = base.titleMedium.copy(fontFamily = h, fontWeight = semi, fontSize = 17.sp, lineHeight = 22.sp).c(),
        titleSmall = base.titleSmall.copy(fontFamily = h, fontWeight = semi, fontSize = 15.sp, lineHeight = 20.sp).c(),
        // body text set close (the review, 2.8): Material's 0.25-0.5 sp tracking read as loose, most on a phone
        bodyLarge = base.bodyLarge.copy(fontFamily = t, lineHeight = 22.sp, letterSpacing = 0.1.sp).c(),
        bodyMedium = base.bodyMedium.copy(fontFamily = t, fontSize = 14.5.sp, lineHeight = 20.sp, letterSpacing = 0.sp).c(),
        bodySmall = base.bodySmall.copy(fontFamily = t, fontSize = 12.5.sp, lineHeight = 16.sp, letterSpacing = 0.1.sp).c(),
        labelLarge = base.labelLarge.copy(fontFamily = l, fontWeight = semi, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.6.sp).c(),
        labelMedium = base.labelMedium.copy(fontFamily = t, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp).c(),
        labelSmall = base.labelSmall.copy(fontFamily = l, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.8.sp).c(),
    )
}

/**
 * [overline]: a small engraved legend over a block; [legend]: a plate's title, a page key, a rail label — Barlow
 * Condensed capitals with tracking. Callers set the capitals (`uppercase(Locale.US)`).
 */
@Immutable
data class ExtraStyles(val mono: TextStyle, val monoSmall: TextStyle, val overline: TextStyle, val legend: TextStyle)

private fun screenExtra(legend: FontFamily?, mono: FontFamily): ExtraStyles = ExtraStyles(
    mono = TextStyle(fontFamily = mono, fontSize = 15.sp, fontWeight = FontWeight.Medium),
    monoSmall = TextStyle(fontFamily = mono, fontSize = 12.sp),
    overline = TextStyle(fontFamily = legend ?: FontFamily.Default, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp)
        .let { if (legend != null) it.capsCentred() else it },
    legend = TextStyle(fontFamily = legend ?: FontFamily.Default, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.9.sp)
        .let { if (legend != null) it.capsCentred() else it },
)

/**
 * Barlow's capitals centred in their line box (the owner, 12-06: legends sat low in their keys and beside their icons).
 * Barlow's line is 1.0 em above the baseline and 0.2 below, its capitals 0.7 em: centred on the glyph box, as
 * Compose places a line, a capital's middle sits 0.05 em under the box's middle (Roboto's, 0.01 em above it), so a
 * legend looked a dp low in every key, pill and box. Here the line is at least 1.3 em, the line height in em (so a
 * Text that sets only its size keeps it right), and the extra space is laid so that a single line is exactly 1.3 em
 * with the capitals' middle on its middle: the top of the first line is trimmed and the leading put [r] above, 1 - r
 * below, with (1 - r) × extra = 0.1 em. Lines after the first keep the style's own spacing. Barlow's three families
 * share these metrics (head, hhea and OS/2 read from the shipped files: 1000 / -200, cap height 700).
 */
private fun TextStyle.capsCentred(): TextStyle {
    if (!fontSize.isSp) return this
    val asked = when {
        lineHeight.isSp -> lineHeight.value / fontSize.value
        lineHeight.isEm -> lineHeight.value
        else -> 0f
    }
    val em = if (asked < 1.3f) 1.3f else asked
    val extra = em - 1.2f
    val r = (1f - 0.1f / extra).coerceIn(0f, 1f)
    return copy(
        lineHeight = em.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment(r), LineHeightStyle.Trim.FirstLineTop),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
}

val LocalExtra = staticCompositionLocalOf { screenExtra(null, FontFamily.Monospace) }

/** Plates 4 dp, keys 3 dp, tags 2 dp: menus, dialogs, chips and text fields squared off. */
private val panelShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(3.dp), medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp), extraLarge = RoundedCornerShape(6.dp),
)

/** The board's own typography: a serif face, the way a printed chart is set. Everywhere else keeps the HUD's sans. */
private val paperTypography = Typography(
    displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.Serif),
    bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.Serif),
    bodySmall = base.bodySmall.copy(fontFamily = FontFamily.Serif),
    labelLarge = base.labelLarge.copy(fontFamily = FontFamily.Serif),
    labelMedium = base.labelMedium.copy(fontFamily = FontFamily.Serif),
    labelSmall = base.labelSmall.copy(fontFamily = FontFamily.Serif, letterSpacing = 0.8.sp),
)

/** The headings on the board are set in the same serif; the figures stay monospaced, which is what they are for. */
private val paperOverline = TextStyle(fontFamily = FontFamily.Serif, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
private val paperExtra = ExtraStyles(
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, fontWeight = FontWeight.Medium),
    monoSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
    overline = paperOverline,
    legend = paperOverline,
)

private val defaultShapes = Shapes()

@Composable
fun BmsTheme(content: @Composable () -> Unit) {
    val skin = HudSkin.current
    val scheme = remember(skin) { schemeFor(skin) }
    val board = HudSkin.board
    val text = HudFonts.text
    val title = HudFonts.title
    val legend = HudFonts.legend
    val mono = Mono
    val typo = remember(board, text, title, legend) { if (board) paperTypography else screenTypography(text, title, legend) }
    val extra = remember(board, legend, mono) { if (board) paperExtra else screenExtra(legend, mono) }
    CompositionLocalProvider(LocalExtra provides extra) {
        MaterialTheme(
            colorScheme = scheme, typography = typo, shapes = if (board) defaultShapes else panelShapes, content = content,
        )
    }
}
