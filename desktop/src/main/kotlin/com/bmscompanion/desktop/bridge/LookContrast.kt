package com.bmscompanion.desktop.bridge

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.bmscompanion.app.ui.theme.AppLook
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.PanelDark
import com.bmscompanion.app.ui.theme.LookMode
import com.bmscompanion.app.ui.theme.PanelLight
import com.bmscompanion.app.ui.theme.PanelOlive
import com.bmscompanion.app.ui.theme.PanelSand
import com.bmscompanion.app.ui.theme.Texture
import com.bmscompanion.app.ui.theme.Skin
import com.bmscompanion.app.ui.theme.ink

/**
 * `--lookcontrast out.txt` — the screen's two panels (Setup's Appearance) held to their contrast floors (WCAG 2): on
 * the light panel every text tier and signal colour at least 4.5:1 on the ground, a plate and a row band, the key
 * edge 3:1, and the thinned inks, tints and veils of `Theme.kt` at the figures they were made for; the dark panel's
 * figures are printed beside them. Pure: nothing is read or drawn.
 */
internal object LookContrast {
    private fun ratio(a: Color, b: Color): Double {
        val x = a.luminance().toDouble()
        val y = b.luminance().toDouble()
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun f(d: Double) = String.format(java.util.Locale.US, "%5.2f", d)

    fun run(): String = buildString {
        var fails = 0
        fun need(what: String, got: Double, floor: Double) {
            val ok = got >= floor
            if (!ok) fails++
            appendLine("${if (ok) "ok  " else "FAIL"} ${f(got)} >= ${f(floor)}  $what")
        }
        fun table(name: String, s: Skin) {
            appendLine("$name: on bg / surface / surface2 / surface3")
            val grounds = listOf(s.bg, s.surface, s.surface2, s.surface3)
            for ((n, c) in listOf(
                "text" to s.text, "textDim" to s.textDim, "textFaint" to s.textFaint, "label" to s.label, "head" to s.head, "amber" to s.amber, "caution" to s.caution,
                "green" to s.green, "cyan" to s.cyan, "red" to s.red, "blue" to s.blue, "magenta" to s.magenta,
                "outlineStrong" to s.outlineStrong, "outline" to s.outline,
            )) appendLine("  ${n.padEnd(14)} " + grounds.joinToString("  ") { f(ratio(c, it)) })
            appendLine("  onAccent on amber ${f(ratio(s.onAccent, s.amber))}")
        }
        table("dark panel", PanelDark)
        table("light panel", PanelLight)
        table("sand panel", PanelSand)
        table("olive panel", PanelOlive)
        val before = AppLook.mode
        for ((look, s) in listOf(LookMode.LIGHT to PanelLight, LookMode.SAND to PanelSand, LookMode.OLIVE to PanelOlive)) {
        appendLine()
        appendLine("$look")
        val signals = listOf("amber" to s.amber, "caution" to s.caution, "green" to s.green, "cyan" to s.cyan, "red" to s.red, "blue" to s.blue, "magenta" to s.magenta)
        for ((gn, g) in listOf("bg" to s.bg, "surface" to s.surface, "surface2" to s.surface2)) {
            need("text on $gn", ratio(s.text, g), 7.0)
            need("textDim on $gn", ratio(s.textDim, g), 4.5)
            for ((n, c) in signals) need("$n on $gn", ratio(c, g), 4.5)
            need("outlineStrong on $gn", ratio(s.outlineStrong, g), 3.0)
        }
        need("textFaint on bg", ratio(s.textFaint, s.bg), 4.5)
        need("textFaint on surface", ratio(s.textFaint, s.surface), 4.5)
        need("textFaint on surface2", ratio(s.textFaint, s.surface2), 4.5)
        need("onAccent on amber", ratio(s.onAccent, s.amber), 4.5)
        for ((n, c) in listOf("green" to s.green, "red" to s.red, "cyan" to s.cyan, "blue" to s.blue)) need("${if (s.light) "white" else "onAccent"} on $n", ratio(if (s.light) Color.White else s.onAccent, c), 4.5)
        // on the texture: the tile's 1st and 99th percentile, over the ground and at a plate's strength
        val kind = when (look) { LookMode.SAND -> Texture.Kind.SAND; LookMode.OLIVE -> Texture.Kind.OLIVE; else -> null }
        if (kind != null) {
            val tile = Texture.tile(kind, 224, 1f)
            for ((gn, g, k) in listOf(Triple("bg", s.bg, 1f), Triple("surface", s.surface, Texture.ON_PLATE))) {
                val seen = tile.map { Color(it).let { c -> c.copy(alpha = c.alpha * k) }.compositeOver(g) }.sortedBy { it.luminance() }
                for ((en, e) in listOf("dark" to seen[seen.size / 100], "light" to seen[seen.size * 99 / 100])) {
                    need("textFaint on the texture's $en grain, $gn", ratio(s.textFaint, e), 4.5)
                    for ((n, c) in signals) need("$n on the texture's $en grain, $gn", ratio(c, e), 4.5)
                }
            }
        }
        // the helpers, in the light look
        AppLook.forCheck(look)
        try {
            for ((n, c) in signals) {
                val tint = Hud.tint(c, 0.25f).compositeOver(s.surface)
                need("$n on its own tint (asked 0.25) over a plate", ratio(c, tint), 4.5)
                need("$n thinned as ink (asked 0.45) on bg", ratio(c.ink(0.45f).compositeOver(s.bg), s.bg), 3.0)
            }
            val veil = Hud.veil(s.bg, 0.6f).compositeOver(Color(0xFF101810))
            need("textDim on a veil (asked 0.6) over dark relief", ratio(s.textDim, veil), 4.5)
            need("amber on that veil", ratio(s.amber, veil), 4.5)
        } finally {
            AppLook.forCheck(before)
        }
        }
        // reading at a glance: the label's ink on every ground a row has, a section heading and its trailing words on
        // the heading's band, the label apart from the value's ink, and a tooltip on its own plate, in all four looks
        for ((look, s) in listOf(LookMode.DARK to PanelDark, LookMode.LIGHT to PanelLight, LookMode.SAND to PanelSand, LookMode.OLIVE to PanelOlive)) {
            AppLook.forCheck(look)
            try {
                for ((gn, g) in listOf("bg" to s.bg, "surface" to s.surface, "surface2" to s.surface2)) {
                    need("$look label on $gn", ratio(s.label, g), 4.5)
                    val band = Hud.Band.compositeOver(g)
                    // 7:1 on the page's own ground, where a heading stands; the text floor on a plate or a row
                    need("$look head on the band over $gn", ratio(s.head, band), if (gn == "bg") 7.0 else 4.5)
                    need("$look textDim on the band over $gn", ratio(s.textDim, band), 4.5)
                }
                // every ink a row of values is written in, on the shade of every second row; and the shade seen, yet weaker
                // than the heading's band
                val row = Hud.RowBand.compositeOver(s.bg)
                for ((n, c) in listOf("text" to s.text, "label" to s.label, "textDim" to s.textDim, "textFaint" to s.textFaint, "green" to s.green, "amber" to s.amber, "cyan" to s.cyan, "red" to s.red))
                    need("$look $n on a shaded row", ratio(c, row), 4.5)
                need("$look shaded row against the ground", ratio(row, s.bg), 1.06)
                need("$look heading band against a shaded row", ratio(Hud.Band.compositeOver(s.bg), row), 1.01)
                need("$look value against label", ratio(s.text, s.label), 1.6)
                need("$look tooltip", ratio(Hud.TipInk, Hud.TipGround), 10.0)
                val kind = when (look) { LookMode.SAND -> Texture.Kind.SAND; LookMode.OLIVE -> Texture.Kind.OLIVE; else -> null }
                if (kind != null) {
                    val seen = Texture.tile(kind, 224, 1f).map { Color(it).compositeOver(s.bg) }.sortedBy { it.luminance() }
                    for (e in listOf(seen[seen.size / 100], seen[seen.size * 99 / 100])) need("$look label on the texture's grain", ratio(s.label, e), 4.5)
                }
            } finally {
                AppLook.forCheck(before)
            }
        }
        // the dark look is as written: the helpers change nothing there
        AppLook.forCheck(false)
        val same = Hud.veil(PanelDark.bg, 0.6f) == PanelDark.bg.copy(alpha = 0.6f) && Hud.tint(PanelDark.amber, 0.25f) == PanelDark.amber.copy(alpha = 0.25f) &&
            PanelDark.amber.ink(0.7f) == PanelDark.amber.copy(alpha = 0.7f) &&
            Hud.Hover == Color.White.copy(alpha = 0.08f)
        if (!same) fails++
        appendLine("${if (same) "ok  " else "FAIL"} veil, tint, ink and Hover are the written values in the dark look")
        AppLook.forCheck(before)
        appendLine(if (fails == 0) "PASS" else "FAIL: $fails")
    }
}
