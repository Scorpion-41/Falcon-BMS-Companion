package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Draw
import com.bmscompanion.bms2d.Draw.aa
import com.bmscompanion.bms2d.Draw.fill
import com.bmscompanion.bms2d.Draw.mix
import com.bmscompanion.bms2d.Draw.rr
import com.bmscompanion.bms2d.Draw.stroke
import com.bmscompanion.bms2d.Mockups.Theme
import com.bmscompanion.bms2d.art.Pixels
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Font
import org.jetbrains.skia.Path
import org.jetbrains.skia.Rect

/**
 * The main menu's buttons for a custom layout ([Layouts.Nav]), each with BMS's own label and an icon: on a bar along
 * the top (icon beside the name), a rail down the left (icon over the name) or a dock along the foot (tiles, icon over
 * the name). States: 0 normal, 1 pressed or selected, 2 under the pointer.
 */
object NavButtons {
    private const val TOP_FONT = 16.5f

    /** A top-bar button's width for its name: the icon, the name and the room round them. */
    fun topWidth(name: String): Int {
        val label = MainMenuPart.LABELS[name] ?: name
        return (aa(Draw.medium, TOP_FONT).measureTextWidth(label) + 26f + 30f).toInt() + 1
    }

    /** The menu's own panel on the background: [bar] x, y, w, h. */
    fun bar(c: Canvas, t: Theme, kind: String, bar: IntArray) {
        val r = Rect.makeXYWH(bar[0].toFloat(), bar[1].toFloat(), bar[2].toFloat(), bar[3].toFloat())
        c.drawRect(r, fill(t.panel))
        when (kind) {
            "top" -> c.drawRect(Rect.makeXYWH(r.left, r.bottom - 1f, r.width, 1f), fill(t.line))
            "rail" -> c.drawRect(Rect.makeXYWH(r.right - 1f, r.top, 1f, r.height), fill(t.line))
            else -> c.drawRect(Rect.makeXYWH(r.left, r.top, r.width, 1f), fill(t.line))
        }
    }

    fun draw(t: Theme, kind: String, name: String, label: String, at: IntArray, state: Int): Pixels {
        val w = at[2]; val h = at[3]
        val exit = name == "MAIN_EXIT"
        return Draw.picture(w, h, at[0], at[1]) { c ->
            c.clear(t.panel)
            val wf = w.toFloat(); val hf = h.toFloat()
            val hover = state == 2; val down = state == 1
            val rad = t.radius + 1f
            val ink = when { down -> t.text; hover -> t.text; exit -> t.dim; else -> mix(t.text, t.dim, 0.3f) }
            when (kind) {
                "top" -> {
                    if (hover || down) c.drawRRect(rr(1f, 1f, wf - 1f, hf - 1f, rad), fill(mix(t.panel, t.panel2, if (down) 1f else 0.7f)))
                    if (down) c.drawRRect(rr(14f, hf - 4f, wf - 14f, hf - 1f, 1.5f), fill(t.accent))
                    val f = aa(if (down) Draw.semi else Draw.medium, TOP_FONT)
                    val total = 26f + f.measureTextWidth(label)
                    val x0 = (wf - total) / 2f
                    icon(c, name, x0 + 10f, hf / 2f, if (down) t.accent else ink, 0.78f)
                    c.drawString(label, x0 + 26f, hf / 2f + f.metrics.capHeight / 2f, f, fill(ink))
                }
                "rail" -> {
                    if (hover || down) c.drawRRect(rr(2f, 2f, wf - 2f, hf - 2f, rad), fill(mix(t.panel, t.panel2, if (down) 1f else 0.7f)))
                    if (down) c.drawRRect(rr(2f, hf * 0.2f, 5f, hf * 0.8f, 1.5f), fill(t.accent))
                    icon(c, name, wf / 2f, if (exit) hf * 0.36f else hf * 0.34f, if (down) t.accent else ink, 1f)
                    lines(c, label, aa(if (down) Draw.semi else Draw.medium, 12.5f), wf - 8f, wf / 2f, hf * 0.66f, ink)
                }
                else -> {
                    // a tile: always a raised face; under the pointer lighter with an accent rim, selected an accent bar
                    c.clear(t.panel)
                    val face = when { down -> t.panel2; hover -> mix(t.panel2, t.text, 0.06f); else -> mix(t.panel, t.panel2, 0.55f) }
                    c.drawRRect(rr(2f, 2f, wf - 2f, hf - 2f, rad), fill(face))
                    c.drawRRect(rr(2f, 2f, wf - 2f, hf - 2f, rad), stroke(if (hover) t.accent else t.line, 1f))
                    if (down) c.drawRRect(rr(wf * 0.25f, 2f, wf * 0.75f, 5f, 1.5f), fill(t.accent))
                    icon(c, name, wf / 2f, hf * 0.37f, if (down || hover) t.accent else ink, 1.1f)
                    lines(c, label, aa(if (down) Draw.semi else Draw.medium, 14f), wf - 10f, wf / 2f, hf * 0.70f, ink)
                }
            }
        }
    }

    /** [label] centred at [cx] from the line at [y]: one line when it fits [maxW], else two (split at the middle space). */
    private fun lines(c: Canvas, label: String, f0: Font, maxW: Float, cx: Float, y: Float, ink: Int) {
        var f = f0
        if (f.measureTextWidth(label) <= maxW) { c.drawString(label, cx - f.measureTextWidth(label) / 2f, y + f.metrics.capHeight / 2f, f, fill(ink)); return }
        val words = label.split(' ')
        val parts = if (words.size < 2) listOf(label) else {
            val cut = (1 until words.size).minBy { k -> kotlin.math.abs(words.take(k).joinToString(" ").length - words.drop(k).joinToString(" ").length) }
            listOf(words.take(cut).joinToString(" "), words.drop(cut).joinToString(" "))
        }
        while (parts.any { f.measureTextWidth(it) > maxW } && f.size > 9f) f = aa(f.typeface!!, f.size - 0.5f)
        val lh = f.size * 1.12f
        parts.forEachIndexed { i, s -> c.drawString(s, cx - f.measureTextWidth(s) / 2f, y + f.metrics.capHeight / 2f + (i - (parts.size - 1) / 2f) * lh, f, fill(ink)) }
    }

    /** Monoline icons in a 28 px box round ([x], [y]). */
    private fun icon(c: Canvas, name: String, x: Float, y: Float, col: Int, k: Float) {
        c.save(); c.translate(x, y); c.scale(k, k)
        val p = stroke(col, 1.9f)
        when (name) {
            "MAIN_IA" -> c.drawPath(Path().moveTo(3f, -13f).lineTo(-7f, 2f).lineTo(0f, 2f).lineTo(-3f, 13f).lineTo(8f, -3f).lineTo(1f, -3f).closePath(), p)
            "MAIN_DGFT" -> { // two jets nose to tail on a circle
                c.drawArc(-11f, -11f, 11f, 11f, 200f, 120f, false, p); c.drawArc(-11f, -11f, 11f, 11f, 20f, 120f, false, p)
                c.drawPath(Path().moveTo(9f, -9f).lineTo(11.5f, -3.5f).lineTo(5.5f, -5f), p); c.drawPath(Path().moveTo(-9f, 9f).lineTo(-11.5f, 3.5f).lineTo(-5.5f, 5f), p) }
            "MAIN_TE" -> { c.drawCircle(0f, 0f, 9f, p); c.drawCircle(0f, 0f, 2.2f, fill(col))
                for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) c.drawLine(dx * 6f, dy * 6f, dx * 13f, dy * 13f, p) }
            "MAIN_CAMP" -> { c.drawLine(-8f, 13f, -8f, -13f, p); c.drawPath(Path().moveTo(-8f, -12f).lineTo(10f, -7f).lineTo(-8f, -1f), p) }
            "MAIN_COMMS" -> { c.drawCircle(-6f, -5f, 4f, p); c.drawCircle(7f, -3f, 3.4f, p)
                c.drawArc(-13f, 1f, 1f, 15f, 180f, 180f, false, p); c.drawArc(1.5f, 2.5f, 12.5f, 13.5f, 180f, 180f, false, p) }
            "MAIN_TR" -> { c.drawPath(Path().moveTo(0f, -8f).lineTo(-12f, -11f).lineTo(-12f, 9f).lineTo(0f, 12f).lineTo(12f, 9f).lineTo(12f, -11f).closePath(), p); c.drawLine(0f, -8f, 0f, 12f, p) }
            "MAIN_LOGBOOK" -> { c.drawRRect(rr(-9f, -12f, 10f, 12f, 2f), p); c.drawLine(-5f, -12f, -5f, 12f, p); for (k2 in 0..2) c.drawLine(-1f, -5f + k2 * 5f, 6f, -5f + k2 * 5f, p) }
            "MAIN_ACMI" -> { c.drawRRect(rr(-12f, -9f, 12f, 9f, 2.5f), p); c.drawPath(Path().moveTo(-3f, -4.5f).lineTo(5f, 0f).lineTo(-3f, 4.5f).closePath(), fill(col)) }
            "MAIN_THEATER" -> { c.drawCircle(0f, 0f, 11f, p); c.drawOval(Rect.makeLTRB(-5f, -11f, 5f, 11f), p); c.drawLine(-11f, 0f, 11f, 0f, p)
                c.drawLine(-9.5f, -5.5f, 9.5f, -5.5f, p); c.drawLine(-9.5f, 5.5f, 9.5f, 5.5f, p) }
            "MAIN_SETUP" -> { c.drawCircle(0f, 0f, 4f, p)
                val g = Path(); for (i in 0 until 16) { val a = Math.PI * i / 8.0; val r = if (i % 2 == 0) 11.5 else 8.5
                    val px = (r * Math.cos(a)).toFloat(); val py = (r * Math.sin(a)).toFloat(); if (i == 0) g.moveTo(px, py) else g.lineTo(px, py) }
                g.closePath(); c.drawPath(g, p) }
            "MAIN_EXIT" -> { c.drawRect(Rect.makeXYWH(-10f, -11f, 12f, 22f), p); c.drawLine(-2f, 0f, 12f, 0f, p)
                c.drawLine(8f, -4f, 12f, 0f, p); c.drawLine(8f, 4f, 12f, 0f, p) }
        }
        c.restore()
    }
}
