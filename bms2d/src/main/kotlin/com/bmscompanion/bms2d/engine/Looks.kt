package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Mockups.Theme

/**
 * What the pilot can change in a style besides choosing it: the accent colour (buttons that act, the selected tab,
 * highlights) from a short list of restrained colours, and the corners of the drawn buttons and plates (square as BMS
 * draws them, or rounded). The text size is a font option ([Applier.Options.largerText]).
 */
object Looks {
    /** id to (name, colour); "style" keeps the style's own accent. */
    val ACCENTS: List<Triple<String, String, Int>> = listOf(
        Triple("style", "Style's own", 0),
        Triple("brass", "Brass", 0xFFC4A052.toInt()),
        Triple("amber", "Amber", 0xFFD49A3A.toInt()),
        Triple("steel", "Steel blue", 0xFF6F9FBA.toInt()),
        Triple("teal", "Teal", 0xFF4E9E98.toInt()),
        Triple("olive", "Olive", 0xFF8C9E62.toInt()),
        Triple("signal", "Signal red", 0xFFC0564E.toInt()),
    )

    const val ROUND_RADIUS = 10f

    fun custom(t: Theme, o: Applier.Options): Theme {
        val accent = ACCENTS.firstOrNull { it.first == o.accent && it.first != "style" }?.third
        var out = t
        if (accent != null) out = out.copy(accent = accent, onAccent = if (lum(accent) > 0.45) 0xFF101214.toInt() else 0xFFF4F5F6.toInt())
        // square corners everywhere: BMS draws pictures with one bit of transparency, so a rounded corner showed a
        // square of the picture's face against whatever lay behind it (the Rounded choice is gone; [Applier.Options.rounded] is ignored)
        out = out.copy(radius = 0f)
        return out
    }

    private fun lum(c: Int): Double = (0.2126 * (c shr 16 and 255) + 0.7152 * (c shr 8 and 255) + 0.0722 * (c and 255)) / 255.0
}
