package com.bmscompanion.bms2d.terrain

import com.bmscompanion.bms2d.Draw
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Font
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Path
import org.jetbrains.skia.PathEffect
import kotlin.math.max

/**
 * BMS Companion's landmarks drawn into the 2D map picture the way BMS Companion draws them over its maps: borders with
 * a casing (disputed ones dashed), provinces thin and dashed, towns as a faint dashed ring with their name under it,
 * country names large and spaced, region names small — laid out once for the whole picture (no two names overlap),
 * then drawn tile by tile ([draw]). [size] is the picture's side in pixels, [sizeFt] the theater's.
 * [light]: a light map (Chart, Topographic) — dark inks with a light halo; else light inks with a dark halo.
 */
class MapOverlay(geo: Geo.Data, private val sizeFt: Double, val size: Int, private val light: Boolean, private val photo: Boolean, private val names: Boolean = false) {
    private val s = size / sizeFt
    /** the drawing's scale: 1 where a pixel is 205 ft (Korea's 16,384 px map), the scale BMS's own names are drawn for */
    private val k = (s * 6076.12 / 29.6).coerceIn(0.35, 1.6).toFloat()

    private class Poly(val path: Path, val l: Float, val t: Float, val r: Float, val b: Float, val disputed: Boolean)
    private class Label(val text: String, val font: Font, val x: Float, val base: Float, val color: Int, val tracking: Float,
                        val l: Float, val t: Float, val r: Float, val b: Float)
    private class Ring(val x: Float, val y: Float, val r: Float, val dot: Boolean)

    private val borders: List<Poly>
    private val provinces: List<Poly>
    private val labels = ArrayList<Label>()
    private val rings = ArrayList<Ring>()

    // the inks (BMS Companion's, the halo stronger: BMS's own symbols are drawn over these)
    private val placeInk = if (light) 0xFF3F3122.toInt() else 0xFFFFE6A8.toInt()
    private val halo = if (light) 0xFFF4F1E8.toInt() else 0xFF000000.toInt()
    private val haloA = if (light) 200 else 190
    private val borderInk = if (light) 0xFF5B3F6B.toInt() else 0xFFF7E7C6.toInt()
    private val casing = if (light) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    private val casingA = if (light) 190 else 128
    private val provinceInk = if (light) 0xFF6E5D78.toInt() else 0xFFFFFFFF.toInt()
    private val provinceA = if (light) 128 else if (photo) 107 else 80
    private val countryInk = if (light) 0xFF4A3A55.toInt() else 0xFFFFFFFF.toInt()
    private val countryA = if (light) 128 else 120
    private val regionInk = if (light) 0xFF5F5066.toInt() else 0xFFFFFFFF.toInt()
    private val regionA = if (light) 140 else 110

    // the names placed so far, by 256 px cells (made before [layout] runs from init)
    private val placed = HashMap<Long, MutableList<FloatArray>>()
    private val CELL = 256

    init {
        fun polys(lines: List<Geo.Line>) = lines.mapNotNull { ln ->
            if (ln.pts.size < 4) return@mapNotNull null
            val p = Path(); var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
            var i = 0
            while (i + 1 < ln.pts.size) {
                val x = (ln.pts[i + 1] * s).toFloat(); val y = ((sizeFt - ln.pts[i]) * s).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                l = minOf(l, x); t = minOf(t, y); r = maxOf(r, x); b = maxOf(b, y); i += 2
            }
            p.updateBoundsCache(); Poly(p, l, t, r, b, ln.disputed)
        }
        borders = polys(geo.borders)
        provinces = polys(geo.provinces)
        // towns and names only on request: BMS draws its own town names on the 2D map (its map options), so by default
        // the picture carries the border lines alone
        if (names) layout(geo)
    }

    // ---------------------------------------------------------------- where the names go (once)

    private fun free(l: Float, t: Float, r: Float, b: Float): Boolean {
        if (l < 2 || t < 2 || r > size - 2 || b > size - 2) return false
        for (cy in (t.toInt() / CELL)..(b.toInt() / CELL)) for (cx in (l.toInt() / CELL)..(r.toInt() / CELL))
            placed[(cy.toLong() shl 32) or cx.toLong()]?.forEach { q -> if (l < q[2] && r > q[0] && t < q[3] && b > q[1]) return false }
        return true
    }
    private fun take(l: Float, t: Float, r: Float, b: Float) {
        val q = floatArrayOf(l, t, r, b)
        for (cy in (t.toInt() / CELL)..(b.toInt() / CELL)) for (cx in (l.toInt() / CELL)..(r.toInt() / CELL)) placed.getOrPut((cy.toLong() shl 32) or cx.toLong()) { ArrayList() } += q
    }

    private fun width(text: String, f: Font, tracking: Float) = if (tracking == 0f) f.measureTextWidth(text) else text.sumOf { f.measureTextWidth(it.toString()).toDouble() }.toFloat() + tracking * (text.length - 1)

    /** A name centred on (cx, cy) unless it would crowd one already placed ([gapX], [gapY] of room round it). */
    private fun place(text: String, f: Font, cx: Float, cy: Float, color: Int, tracking: Float = 0f, gapX: Float = 6f * k, gapY: Float = 3f * k): Boolean {
        val w = width(text, f, tracking)
        val cap = f.metrics.capHeight
        val l = cx - w / 2; val r = cx + w / 2; val t = cy - cap / 2 - 2 * k; val b = cy + cap / 2 + max(-f.metrics.descent, 2f * k)
        if (!free(l - gapX, t - gapY, r + gapX, b + gapY)) return false
        take(l - 2 * k, t - 2 * k, r + 2 * k, b + 2 * k)
        labels += Label(text, f, l, cy + cap / 2, color, tracking, l - 4 * k, t - 4 * k, r + 4 * k, b + 4 * k)
        return true
    }

    private fun layout(geo: Geo.Data) {
        val cityF = Draw.aa(Draw.semi, 24f * k); val townF = Draw.aa(Draw.medium, 20f * k); val villageF = Draw.aa(Draw.regular, 17f * k)
        fun px(x: Double, y: Double) = (y * s).toFloat() to ((sizeFt - x) * s).toFloat()
        fun towns(level: String) {
            val (f, radiusFt) = when (level) { "city" -> cityF to 9000.0; "town" -> townF to 4200.0; else -> villageF to 1900.0 }
            for (p in geo.places) {
                if ((p.t.ifEmpty { "village" }).let { if (it == "city" || it == "town") it else "village" } != level) continue
                val (x, y) = px(p.x, p.y)
                if (x < 0 || y < 0 || x >= size || y >= size) continue
                val r = (radiusFt * s).toFloat()
                val ring = r >= 9f * k
                val below = max(r, 4f * k) + 5f * k + f.metrics.capHeight / 2
                // Natural Earth names some Korean towns "Paju-si City", "Munsan-eup Town": the kind is shown by the ring
                val name = p.n.replace(Regex("\\s+(City|Town|Village)$", RegexOption.IGNORE_CASE), "").ifBlank { p.n }
                val ok = place(name, f, x, y + below, placeInk)
                if (ok) { rings += Ring(x, y, if (ring) r else 3.2f * k, dot = !ring); take(x - r, y - r, x + r, y + r) }
            }
        }
        towns("city"); towns("town")
        // country names: large, spaced, faint
        for (c in geo.countries) {
            val onPx = c.r * s * 6076.12
            if (onPx < 220) continue
            val f = Draw.aa(Draw.semi, (onPx / 14.0).toFloat().coerceIn(46f * k, 96f * k))
            val (x, y) = px(c.x, c.y)
            place(c.n.uppercase(), f, x, y, countryInk, tracking = f.size * 0.22f, gapX = 10f * k, gapY = 6f * k)
        }
        // region (province) names: small, faint
        val regionF = Draw.aa(Draw.regular, 28f * k)
        for (r in geo.regions) {
            val onPx = r.r * s * 6076.12
            if (onPx < 160) continue
            val (x, y) = px(r.x, r.y)
            place(r.n, regionF, x, y, regionInk, tracking = 2f * k)
        }
        towns("village")
    }

    // ---------------------------------------------------------------- drawing

    /** Whether anything is drawn in the picture's rectangle ([x0], [y0], [w] × [h]). */
    fun any(x0: Int, y0: Int, w: Int, h: Int): Boolean {
        val r = x0 + w.toFloat(); val b = y0 + h.toFloat()
        fun hit(l: Float, t: Float, rr: Float, bb: Float, m: Float) = l - m < r && rr + m > x0 && t - m < b && bb + m > y0
        return borders.any { hit(it.l, it.t, it.r, it.b, 8f * k) } || provinces.any { hit(it.l, it.t, it.r, it.b, 4f * k) } ||
            labels.any { hit(it.l, it.t, it.r, it.b, 0f) } || rings.any { hit(it.x - it.r, it.y - it.r, it.x + it.r, it.y + it.r, 3f * k) }
    }

    /** Draws everything touching ([x0], [y0], [w] × [h]) onto [c], whose origin is the picture's (the caller translates). */
    fun draw(c: Canvas, x0: Int, y0: Int, w: Int, h: Int) {
        val r = x0 + w.toFloat(); val b = y0 + h.toFloat()
        fun hit(l: Float, t: Float, rr: Float, bb: Float, m: Float) = l - m < r && rr + m > x0 && t - m < b && bb + m > y0
        fun line(color: Int, a: Int, width: Float, dash: FloatArray? = null) = Paint().apply {
            this.color = (color and 0xFFFFFF) or (a shl 24); mode = PaintMode.STROKE; strokeWidth = width; isAntiAlias = true
            strokeCap = PaintStrokeCap.ROUND; strokeJoin = PaintStrokeJoin.ROUND
            if (dash != null) pathEffect = PathEffect.makeDash(dash, 0f)
        }
        // provinces: thin, dashed, faint
        val prov = line(provinceInk, provinceA, (if (photo) 2.2f else 1.8f) * k, floatArrayOf(10f * k, 8f * k))
        for (p in provinces) if (hit(p.l, p.t, p.r, p.b, 4f * k)) c.drawPath(p.path, prov)
        // borders: a casing for contrast, then a clear line; disputed ones dashed
        val cas = line(casing, casingA, 8f * k); val main = line(borderInk, 235, 3.8f * k)
        val casD = line(casing, casingA, 6.5f * k, floatArrayOf(14f * k, 10f * k)); val mainD = line(borderInk, 235, 2.8f * k, floatArrayOf(14f * k, 10f * k))
        for (p in borders) if (hit(p.l, p.t, p.r, p.b, 8f * k)) c.drawPath(p.path, if (p.disputed) casD else cas)
        for (p in borders) if (hit(p.l, p.t, p.r, p.b, 8f * k)) c.drawPath(p.path, if (p.disputed) mainD else main)
        // towns: a faint dashed ring (a small one solid), or a dot
        val ringA = if (light) 110 else if (photo) 150 else 105
        val ringP = line(placeInk, ringA, 2f * k, floatArrayOf(6f * k, 6f * k)); val ringS = line(placeInk, ringA, 1.7f * k)
        val dot = Paint().apply { color = (placeInk and 0xFFFFFF) or (170 shl 24); isAntiAlias = true }
        for (g in rings) if (hit(g.x - g.r, g.y - g.r, g.x + g.r, g.y + g.r, 3f * k)) {
            if (g.dot) c.drawCircle(g.x, g.y, g.r, dot) else c.drawCircle(g.x, g.y, g.r, if (g.r < 16f * k) ringS else ringP)
        }
        // names: a halo, then the ink
        for (l in labels) if (hit(l.l, l.t, l.r, l.b, 0f)) {
            val big = l.tracking > 3f * k
            val haloP = Paint().apply { color = (halo and 0xFFFFFF) or ((if (big) haloA / 2 else haloA) shl 24); mode = PaintMode.STROKE
                strokeWidth = (if (big) 4f else 3.4f) * k; strokeJoin = PaintStrokeJoin.ROUND; isAntiAlias = true }
            val a = when (l.color) { countryInk -> countryA; regionInk -> regionA; else -> 245 }
            val ink = Paint().apply { color = (l.color and 0xFFFFFF) or (a shl 24); isAntiAlias = true }
            text(c, l, haloP); text(c, l, ink)
        }
    }

    private fun text(c: Canvas, l: Label, p: Paint) {
        if (l.tracking == 0f) { c.drawString(l.text, l.x, l.base, l.font, p); return }
        var x = l.x
        for (ch in l.text) { val g = ch.toString(); c.drawString(g, x, l.base, l.font, p); x += l.font.measureTextWidth(g) + l.tracking }
    }
}
