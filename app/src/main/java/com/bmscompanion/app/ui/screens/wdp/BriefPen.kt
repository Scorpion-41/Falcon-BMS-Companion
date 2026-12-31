package com.bmscompanion.app.ui.screens.wdp

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/*
 * The layout kit of the briefing pages (`BriefDesigns`): words, radio tags and tables whose columns take the width their
 * widest cell needs, on a canvas in the page's own 450 x 675 units.
 */

/** A design's inks on one paper. [cell] and [band] are a table's two row fills (transparent = the paper), [own] the pilot's own flight and the target. */
internal class SheetInks(
    val page: Color, val ink: Color, val dim: Color, val line: Color,
    val bar: Color, val barInk: Color, val head: Color, val headInk: Color,
    val cell: Color, val band: Color, val own: Color, val ownInk: Color,
    val amber: Color, val red: Color, val card: Color,
    /** the two radios' tags: UHF is a filled plate, VHF a framed one, so they differ without their colour too */
    val uhf: Color, val uhfInk: Color, val vhf: Color,
)

internal enum class SheetTone { TEXT, DIM, AMBER, RED, HEAD, BAR }

/** A run of words in a cell: [size] is a share of the table's print, [tag] a radio's plate ("UHF", "VHF"). */
internal class SheetBit(val s: String, val size: Float = 1f, val bold: Boolean = false, val tone: SheetTone = SheetTone.TEXT, val tag: Boolean = false)
internal typealias SheetWords = List<SheetBit>

internal fun say(s: String, size: Float = 1f, bold: Boolean = false, tone: SheetTone = SheetTone.TEXT): SheetWords = if (s.isEmpty()) emptyList() else listOf(SheetBit(s, size, bold, tone))
internal fun strong(s: String, size: Float = 1f, tone: SheetTone = SheetTone.TEXT): SheetWords = say(s, size, true, tone)
internal fun faint(s: String, size: Float = 1f): SheetWords = say(s, size, false, SheetTone.DIM)
internal val UHF_TAG = SheetBit("UHF", tag = true)
internal val VHF_TAG = SheetBit("VHF", tag = true)

/** "UHF 307.300 ch 16": the radio's plate, the frequency, the preset it is on. Empty where the station has none. */
internal fun radioWords(uhf: Boolean, freq: String, ch: String, size: Float = 1f): SheetWords =
    if (freq.isEmpty() && ch.isEmpty()) emptyList()
    else listOf(if (uhf) UHF_TAG else VHF_TAG) + strong(freq, size) + (if (ch.isEmpty()) emptyList() else faint("ch $ch", size * 0.86f))

/** A table's column. [flex] shares out what the columns leave of the width; [most] caps its natural width as a share of the table's; [tag] heads it with a radio's plate. */
internal class SheetCol(val head: String = "", val flex: Float = 0f, val right: Boolean = false, val most: Float = 0.5f, val tag: SheetBit? = null)

/** A table's row: a cell is one or more lines; [under] are lines of their own below it, their parts at equal steps. */
internal class SheetRow(val cells: List<List<SheetWords>>, val own: Boolean = false, val under: List<List<SheetWords>> = emptyList())
internal fun rowOf(vararg cells: SheetWords, own: Boolean = false, under: List<List<SheetWords>> = emptyList()) = SheetRow(cells.map { listOf(it) }, own, under)

/** How a table is ruled. */
internal class SheetLook(
    /** white gaps between tinted cells */
    val gaps: Boolean = false,
    /** a hairline under every row */
    val rules: Boolean = true,
    /** a hairline between the columns */
    val posts: Boolean = false,
    /** the column heads on the head fill */
    val headFill: Boolean = false,
    val line: Float = 1.34f,
    val pad: Float = 0.3f,
)

/** How wide words are, added up from their letters: a page asks thousands of times while it looks for the print that fits. */
private object SheetAdvances {
    private val known = HashMap<Long, Float>()
    private const val AT = 40f
    fun of(tm: TextMeasurer, d: DrawScope, s: String, fam: FontFamily, bold: Boolean): Float {
        var w = 0f
        for (ch in s) {
            val key = ((ch.code.toLong() shl 1) or (if (bold) 1L else 0L)) * 31L + fam.hashCode().toLong() * 1_000_003L
            w += known.getOrPut(key) {
                tm.measure("$ch$ch$ch$ch", TextStyle(fontFamily = fam, fontSize = AT.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, fontFeatureSettings = "tnum"), softWrap = false, maxLines = 1, density = d, layoutDirection = d.layoutDirection).size.width / 4f / AT / d.density
            }
        }
        return w
    }
}

/** Where the table rows of a page went (left, top, width, height), for the check that nothing is drawn over anything else. */
internal object SheetTrace { var rows: MutableList<FloatArray>? = null }

/** Draws in the page's units; [dry] only adds up the height. [k] scales the print and its rows. */
internal class SheetPen(val d: DrawScope, val tm: TextMeasurer, val font: FontFamily, val cond: FontFamily, val k: Float, val dry: Boolean, val c: SheetInks) {
    var y = 0f
    var left = 8f
    var width = 434f
    private val u get() = d.density
    /** the print */
    val z get() = 11f * k

    fun tone(t: SheetTone): Color = when (t) { SheetTone.TEXT -> c.ink; SheetTone.DIM -> c.dim; SheetTone.AMBER -> c.amber; SheetTone.RED -> c.red; SheetTone.HEAD -> c.headInk; SheetTone.BAR -> c.barInk }

    // ---------------------------------------------------------------- words

    fun widthOf(s: String, size: Float, bold: Boolean = false, fam: FontFamily = font) = SheetAdvances.of(tm, d, s, fam, bold) * size
    private fun gapAfter(b: SheetBit, size: Float) = if (b.tag) size * 0.36f else size * 0.3f
    private fun tagSize(size: Float) = size * 0.7f
    fun widthOf(b: SheetBit, size: Float): Float = if (b.tag) widthOf(b.s, tagSize(size), true, cond) + size * 0.44f else widthOf(b.s, size * b.size, b.bold)
    fun widthOf(w: SheetWords, size: Float): Float = w.foldIndexed(0f) { i, sum, b -> sum + widthOf(b, size) + (if (i < w.size - 1) gapAfter(b, size) else 0f) }

    private fun lay(s: String, size: Float, bold: Boolean, fam: FontFamily, spacing: Float): TextLayoutResult = tm.measure(
        s, TextStyle(fontFamily = fam, fontSize = size.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, letterSpacing = if (spacing == 0f) TextUnit.Unspecified else spacing.sp, fontFeatureSettings = "tnum"),
        softWrap = false, maxLines = 1, density = d, layoutDirection = d.layoutDirection,
    )

    /** [s] in the box at [x], [top], [w] wide and [h] tall: its capitals centred in the height, made smaller where too wide. [at]: 0 left, 0.5 middle, 1 right. */
    fun words(s: String, x: Float, top: Float, w: Float, h: Float, size: Float, ink: Color, bold: Boolean = false, at: Float = 0f, fam: FontFamily = font, spacing: Float = 0f) {
        if (dry || s.isEmpty() || w <= 0f) return
        var l = lay(s, size, bold, fam, spacing)
        var z = size
        if (l.size.width > w * u) { z = size * (w * u / l.size.width) * 0.99f; l = lay(s, z, bold, fam, spacing * z / size) }
        d.drawText(l, ink, Offset(x * u + (w * u - l.size.width) * at, (top + h / 2f + z * 0.35f) * u - l.firstBaseline))
    }

    /** A line of [SheetBit]s in a box; a radio's plate at the start of a line set to the right stays at the box's left, so the plates of a column stand under each other. */
    fun line(w: SheetWords, x: Float, top: Float, room: Float, h: Float, size: Float, right: Boolean = false, own: Boolean = false, over: Color? = null) {
        if (dry || w.isEmpty()) return
        val need = widthOf(w, size)
        val z = if (need > room) size * room / need * 0.99f else size
        var at = x
        if (right) {
            val lead = w.first().takeIf { it.tag }
            if (lead != null) bit(lead, x, top, h, z, own, over)
            val rest = if (lead != null) w.drop(1) else w
            at = x + room - widthOf(rest, z)
            for (b in rest) { bit(b, at, top, h, z, own, over); at += widthOf(b, z) + gapAfter(b, z) }
            return
        }
        for (b in w) { bit(b, at, top, h, z, own, over); at += widthOf(b, z) + gapAfter(b, z) }
    }

    private fun bit(b: SheetBit, x: Float, top: Float, h: Float, size: Float, own: Boolean, over: Color?) {
        if (b.tag) { plate(b.s, x, top + h / 2f, size); return }
        val ink = over ?: if (own && b.tone == SheetTone.TEXT) c.ownInk else tone(b.tone)
        words(b.s, x, top, widthOf(b, size) * 1.04f + 1f, h, size * b.size, ink, b.bold)
    }

    /** The radio's plate, [mid] its middle. */
    private fun plate(s: String, x: Float, mid: Float, size: Float) {
        val w = widthOf(s, tagSize(size), true, cond) + size * 0.44f
        val h = size * 0.92f
        val filled = s == "UHF"
        val r = CornerRadius(size * 0.12f * u)
        if (filled) d.drawRoundRect(c.uhf, Offset(x * u, (mid - h / 2f) * u), Size(w * u, h * u), r)
        else { val t = size * 0.085f; d.drawRoundRect(c.vhf, Offset((x + t / 2) * u, (mid - h / 2f + t / 2) * u), Size((w - t) * u, (h - t) * u), r, style = Stroke(t * u)) }
        words(s, x, mid - h / 2f, w, h, tagSize(size), if (filled) c.uhfInk else c.vhf, true, 0.5f, cond)
    }

    // ---------------------------------------------------------------- shapes

    fun fill(x: Float, top: Float, w: Float, h: Float, ink: Color) { if (!dry && ink.alpha > 0f && w > 0f && h > 0f) d.drawRect(ink, Offset(x * u, top * u), Size(w * u, h * u)) }
    fun frame(x: Float, top: Float, w: Float, h: Float, ink: Color, t: Float = 0.8f, round: Float = 0f) {
        if (!dry) d.drawRoundRect(ink, Offset((x + t / 2) * u, (top + t / 2) * u), Size((w - t) * u, (h - t) * u), CornerRadius(round * u), style = Stroke(t * u))
    }
    fun plateFill(x: Float, top: Float, w: Float, h: Float, ink: Color, round: Float) { if (!dry) d.drawRoundRect(ink, Offset(x * u, top * u), Size(w * u, h * u), CornerRadius(round * u)) }
    fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, ink: Color, t: Float, dashed: Boolean = false) {
        if (!dry) d.drawLine(ink, Offset(x0 * u, y0 * u), Offset(x1 * u, y1 * u), t * u, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(3.4f * u, 3.4f * u)) else null)
    }
    fun ring(x: Float, y: Float, r: Float, fill: Color, ink: Color, t: Float) {
        if (dry) return
        d.drawCircle(fill, r * u, Offset(x * u, y * u))
        d.drawCircle(ink, (r - t / 2) * u, Offset(x * u, y * u), style = Stroke(t * u))
    }

    /** [s] reading upwards, centred in the box. */
    fun upward(s: String, x: Float, top: Float, w: Float, h: Float, size: Float, ink: Color, spacing: Float) {
        if (dry) return
        val px = Offset((x + w / 2) * u, (top + h / 2) * u)
        d.rotate(-90f, px) { words(s, x + w / 2 - h / 2 + 1f, top + h / 2 - w / 2, h - 2f, w, size, ink, true, 0.5f, cond, spacing) }
    }

    fun gap(h: Float) { y += h * k.coerceIn(0.75f, 1.15f) }

    /** The height [body] takes at this print, from here. */
    fun tall(body: SheetPen.() -> Unit): Float = SheetPen(d, tm, font, cond, k, true, c).also { it.left = left; it.width = width; it.y = 0f; it.body() }.y

    /** Two columns side by side, [gap] between them; the page goes on under the longer one. */
    fun two(gap: Float, one: SheetPen.() -> Unit, other: SheetPen.() -> Unit) {
        val (l, w, top) = Triple(left, width, y)
        val half = (w - gap) / 2
        width = half; one()
        val end = y
        y = top; left = l + half + gap; other()
        y = maxOf(end, y); left = l; width = w
    }

    // ---------------------------------------------------------------- tables

    /** A label and its words, wrapped onto [most] lines at the spaces. */
    fun fact(name: String, value: String, look: SheetLook, band: Boolean = false, most: Int = 2, labelWidth: Float = z * 5f) {
        if (value.isEmpty()) return
        val room = width - labelWidth - z * look.pad * 2
        val lines = ArrayList<String>()
        var cur = ""
        for (part in value.split(" ")) {
            val next = if (cur.isEmpty()) part else "$cur $part"
            if (cur.isNotEmpty() && lines.size < most - 1 && widthOf(next, z * 0.94f) > room) { lines += cur; cur = part.trimStart() } else cur = next
        }
        if (cur.isNotEmpty()) lines += cur
        val h = z * look.line
        fill(left, y, width, h * lines.size, if (band) c.band else c.cell)
        words(name, left + z * look.pad, y, labelWidth - z * look.pad, h, z * 0.82f, c.dim, true, fam = cond, spacing = 0.3f)
        for (l in lines) { words(l, left + labelWidth, y, room, h, z * 0.94f, c.ink); y += h }
        if (look.rules) fill(left, y - 0.5f, width, 0.5f, c.line) else if (look.gaps) fill(left, y - 0.8f, width, 0.8f, c.line)
    }

    fun table(cols: List<SheetCol>, rows: List<SheetRow>, look: SheetLook, heads: Boolean = true, steps: Int = 4) {
        if (rows.isEmpty()) return
        val h = z * look.line
        val headH = z * 1.16f
        val headZ = z * 0.76f
        val pad = z * look.pad
        val w = FloatArray(cols.size)
        var f = 1f
        if (!dry) {
            for (i in cols.indices) {
                val col = cols[i]
                var n = if (heads) (if (col.tag != null) widthOf(col.tag, z) else widthOf(col.head, headZ, true, cond) * 1.06f) else 0f
                for (r in rows) for (l in r.cells.getOrNull(i).orEmpty()) n = maxOf(n, widthOf(l, z))
                w[i] = minOf(n * 1.02f, width * col.most)
            }
            val pads = 2 * pad * cols.size
            val sum = w.sum()
            if (sum + pads > width) { f = (width - pads) / sum; for (i in w.indices) w[i] *= f }
            else {
                val flex = cols.sumOf { it.flex.toDouble() }.toFloat()
                val left = width - sum - pads
                for (i in w.indices) w[i] += if (flex > 0f) left * cols[i].flex / flex else if (i == w.size - 1) left else 0f
            }
        }
        fun posts(top: Float, tall: Float) {
            if (!look.posts && !look.gaps) return
            var x = left
            for (i in 0 until cols.size - 1) { x += w[i] + 2 * pad; fill(x - 0.4f, top, 0.8f, tall, c.line) }
        }
        if (heads) {
            if (look.headFill) fill(left, y, width, headH, c.head)
            var x = left + pad
            cols.forEachIndexed { i, col ->
                if (col.tag != null) line(listOf(col.tag), x, y, w[i], headH, z * 0.94f)
                else words(col.head, x, y, w[i], headH, headZ, c.headInk, true, if (col.right) 1f else 0f, cond, 0.3f)
                x += w[i] + 2 * pad
            }
            if (look.posts || look.gaps) posts(y, headH)
            y += headH
            fill(left, y - 0.7f, width, 0.7f, if (look.gaps) c.line else c.headInk.copy(alpha = 0.55f))
        }
        rows.forEachIndexed { n, r ->
            val lines = r.cells.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val main = if (lines == 1) h else z * (look.line + 1.02f * (lines - 1))
            val underH = z * 1.14f
            val all = main + r.under.size * underH + (if (r.under.isEmpty()) 0f else z * 0.12f)
            if (!dry) SheetTrace.rows?.add(floatArrayOf(left, y, width, all))
            fill(left, y, width, all, if (r.own) c.own else if (n % 2 == 1) c.band else c.cell)
            var x = left + pad
            r.cells.forEachIndexed { i, cell ->
                val lh = if (cell.size <= 1) main else z * 1.02f
                val top = if (cell.size <= 1) y else y + (main - cell.size * lh) / 2
                val room = if (i == r.cells.size - 1 && r.cells.size < cols.size) left + width - pad - x else w[i]
                cell.forEachIndexed { j, l -> line(l, x, top + j * lh, room, lh, z * f, cols[i].right, r.own) }
                x += w[i] + 2 * pad
            }
            posts(y, main)
            r.under.forEachIndexed { j, parts ->
                val step = (width - 2 * pad) / maxOf(steps, parts.size)
                parts.forEachIndexed { p, l -> line(l, left + pad + p * step, y + main + j * underH - z * 0.08f, step - pad, underH, z * 0.88f, own = r.own) }
            }
            y += all
            if (look.gaps) fill(left, y - 0.8f, width, 0.8f, c.line) else if (look.rules && n < rows.size - 1) fill(left, y - 0.25f, width, 0.5f, c.line)
        }
    }
}
