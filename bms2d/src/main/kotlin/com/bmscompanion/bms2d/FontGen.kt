package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Bft
import com.bmscompanion.bms2d.art.BftWriter
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.charset.Charset

/**
 * BMS's 2D fonts made new from open-licence fonts: every `.bft` keeps its file name, height and character range
 * (31-255, Windows-1252), so every text still fits the box BMS lays it in, and each glyph is rasterised one bit a pixel
 * with full hinting (the only way a `.bft` can be sharp). Which face replaces which:
 * Zurich Bold Extra Condensed, Haettenschweiler and Bank Gothic → Tahoma Bold; Arial Narrow → Tahoma; OCR-A → Lucida
 * Console (fixed width, as OCR-A is). Larger text: capitals up to 70 % of the height and 12 % wider.
 */
object FontGen {
    private val cp1252: Charset = Charset.forName("windows-1252")

    /**
     * The face for a BMS font: Windows' own fonts made for one-bit text at small sizes (Tahoma's hinting puts every
     * stem on whole pixels, which open fonts do not: compared in `bms2d fontlab`), read from the PC and never shipped;
     * the bundled open fonts only where Windows has none.
     */
    fun faceFor(original: String): String {
        val n = original.lowercase()
        fun win(file: String, fallback: String) = if (windowsFont(file)) "sys:$file" else fallback
        return when {
            (n.startsWith("zur") || n.startsWith("haet")) && System.getenv("BMS2D_CONDENSED") != null -> System.getenv("BMS2D_CONDENSED")
            n.startsWith("zur") || n.startsWith("haet") || n.startsWith("bnkgth") -> win("tahomabd.ttf", "BarlowCondensed-SemiBold.ttf")
            n.startsWith("ocr") -> win("lucon.ttf", "IBMPlexMono-Medium.ttf")
            else -> win("tahoma.ttf", "Barlow-Medium.ttf")
        }
    }

    /**
     * Whether the font [name] is remade: OCR and the larger Arial sizes. BMS's condensed pixel fonts and its smallest
     * Arial stay as BMS made them: no face fitted to their widths reads as well at one bit a pixel.
     */
    fun replaced(name: String): Boolean = name.lowercase().let { (it.startsWith("arial") && !it.startsWith("arial12")) || it.startsWith("ocr") || it.startsWith("bnkgth") }

    private fun windowsFont(file: String) = File(System.getenv("WINDIR") ?: "C:\\Windows", "Fonts\\$file").isFile

    /** [src] (an original `.bft`) remade: the new file's bytes. */
    fun bytes(src: File, face: String? = null, larger: Boolean = false): ByteArray = make(src, face, larger).first

    /** Remakes [src] into [out]; returns a one-line summary. */
    fun remake(src: File, out: File): String { val (b, s) = make(src); out.parentFile.mkdirs(); out.writeBytes(b); return s }

    fun make(src: File, face: String? = null, larger: Boolean = false): Pair<ByteArray, String> {
        val orig = Bft.read(src) ?: error("unreadable font ${src.name}")
        val h = orig.height
        val tf = Draw.tf(face ?: faceFor(src.name))
        // the original's capital height and baseline, read from its 'H': the new face is sized so its capitals are as
        // tall and sit on the same baseline (descenders that do not fit the original's height are cut, as BMS's own are)
        val hi = 'H'.code - orig.first
        val inkRows = (0 until h).filter { y -> (0 until orig.bytesPerRow * 8).any { x -> orig.bit(hi, x, y) } }
        val capTop = inkRows.firstOrNull() ?: 0
        val base = (inkRows.lastOrNull() ?: (h - 3)) + 1
        val capPx = (base - capTop).coerceAtLeast(5)
        val probe = Font(tf, 100f)
        val capRatio = (probe.metrics.capHeight.takeIf { it > 0 } ?: 70f) / 100f
        // the original's own advance of every character (before + width + after): each new glyph takes exactly that
        // width, so every line BMS lays out — a label and its value, a table's columns, a centred title — keeps the
        // original's measure, whatever the face; the face is narrowed (or widened a little) to fit those widths
        fun advOf(code: Int) = orig.glyphs.getOrNull(code - orig.first)?.let { it[1] + it[2] + it[3] } ?: 0
        // capitals as tall as the original's (larger text: 12 % taller, still above the baseline), descenders that fit below it
        val capTarget = if (larger) minOf(capPx * 1.12f, base.toFloat()) else capPx.toFloat()
        val byCaps = capTarget / capRatio
        val byHeight = minOf(base / capRatio, (h - base + 1) / (probe.metrics.descent / 100f))
        val size = minOf(byCaps, byHeight * 1.08f).coerceAtLeast(capPx / capRatio * 0.8f)
        val font = Font(tf, size).apply { edging = FontEdging.ALIAS; hinting = FontHinting.FULL; isSubpixel = false }
        // how much narrower (or wider) the face must be: the original's widths over the face's on letters and digits
        val ref = ('A'..'Z') + ('a'..'z') + ('0'..'9')
        val origSum = ref.sumOf { advOf(it.code) }.toFloat()
        val newSum = ref.sumOf { font.measureTextWidth(it.toString()).toDouble() }.toFloat()
        // Bank Gothic (titles, tabs, labels): drawn in its real upper and lower case at their natural widths, one pixel
        // apart (as small capitals the full-size first letter read as a thick initial); never wider than the original
        val smallCaps = src.name.lowercase().startsWith("bnkgth")
        val xRows = (0 until h).filter { y -> (0 until orig.bytesPerRow * 8).any { x -> orig.bit('x'.code - orig.first, x, y) } }
        val smallFont = if (false && smallCaps && xRows.isNotEmpty()) Font(tf, size * (xRows.last() - xRows.first() + 1) / capPx).apply { edging = FontEdging.ALIAS; hinting = FontHinting.FULL; isSubpixel = false } else null
        fun drawn(c: Char) = if (smallFont != null && c.isLowerCase()) c.uppercaseChar().toString() else c.toString()
        fun fontFor(c: Char) = if (smallFont != null && c.isLowerCase()) smallFont else font
        val scaleX = (if (newSum > 0f && origSum > 0f) origSum / ref.sumOf { fontFor(it).measureTextWidth(drawn(it)).toDouble() }.toFloat() * 0.97f else 1f)
            .coerceIn(0.55f, 1.06f).let { if (smallCaps) 1f else it }
        smallFont?.scaleX = scaleX
        font.scaleX = scaleX
        val baseline = base.toFloat()
        val cell = (h * 3).coerceAtLeast(24)
        val pad = h
        val glyphs = (orig.first..orig.last).map { code ->
            val ch = if (code < 32) "" else String(byteArrayOf(code.toByte()), cp1252)
            // Bank Gothic's own letters are so wide that BMS's labels run into their values (Comms, the 2D toolbar): its
            // small capitals take their natural width, one pixel apart, never more than the original's
            val adv = (if (smallCaps && code > 32) minOf(advOf(code), Math.round(fontFor(String(byteArrayOf(code.toByte()), cp1252)[0]).measureTextWidth(drawn(String(byteArrayOf(code.toByte()), cp1252)[0]))) + 1)
                else advOf(code)).coerceIn(0, cell)
            val rows = Array(h) { BooleanArray(adv) }
            if (adv > 0 && ch.isNotEmpty() && ch != " ") {
                val c0 = ch[0]; val t = drawn(c0)
                val w = cell + 2 * pad
                // one rendering of the glyph at a horizontal scale: its pixels and its ink's columns
                fun render(sx: Float): Pair<(Int, Int) -> Boolean, List<Int>> {
                    val f = Font(fontFor(c0).typeface, fontFor(c0).size).also { it.edging = FontEdging.ALIAS; it.hinting = FontHinting.FULL; it.isSubpixel = false; it.scaleX = sx }
                    val s = Surface.makeRasterN32Premul(w, h)
                    s.canvas.clear(0xFF000000.toInt())
                    s.canvas.drawString(t, pad.toFloat(), baseline, f, Paint().apply { color = -1; isAntiAlias = false })
                    val bmp = Bitmap(); bmp.allocN32Pixels(w, h, true)
                    s.makeImageSnapshot().readPixels(bmp, 0, 0)
                    val px = bmp.readPixels()!!
                    val on = { x: Int, y: Int -> (px[(y * w + x) * 4 + 1].toInt() and 0xFF) > 127 }
                    return on to (0 until w).filter { x -> (0 until h).any { y -> on(x, y) } }
                }
                // the room the original gives its ink: its width, less the blank column it keeps on either side (the
                // gap to the next letter: without it 'I' and 'n' joined into an 'h' in the smallest size)
                val g = orig.glyphs[code - orig.first]
                val oc = (0 until orig.bytesPerRow * 8).filter { x -> (0 until h).any { y -> orig.bit(code - orig.first, x, y) } }.map { it + g[2] }
                val lo = if (!smallCaps && oc.isNotEmpty() && oc.first() >= 1) 1 else 0
                val hi = if (smallCaps || (oc.isNotEmpty() && oc.last() <= adv - 2)) adv - 2 else adv - 1
                val room = (hi - lo + 1).coerceAtLeast(1)
                val (on, cols) = render(fontFor(c0).scaleX)
                if (cols.isNotEmpty()) {
                    // the new ink centred where the original's ink is centred (as BMS's own glyph is spaced), kept in the room
                    val centre = if (oc.isNotEmpty() && !smallCaps) (oc.first() + oc.last() + 1) / 2f else (adv - 1) / 2f
                    var off = Math.round(centre - (cols.first() + cols.last() + 1) / 2f)
                    // kept in the room when it fits (a glyph wider than its room keeps its centre)
                    if (cols.last() - cols.first() + 1 <= room) {
                        if (cols.last() + off > hi) off -= cols.last() + off - hi
                        if (cols.first() + off < lo) off += lo - (cols.first() + off)
                    }
                    for (y in 0 until h) for (x in cols.first()..cols.last()) { val tx = x + off; if (tx in 0 until adv && on(x, y)) rows[y][tx] = true }
                }
            }
            BftWriter.Glyph(adv, 0, 0, rows)
        }
        return BftWriter.build(orig.name, h, orig.first, orig.last, glyphs) to "${src.name}: ${faceFor(src.name).removeSuffix(".ttf")} ${"%.2f".format(size)} px, narrowed to ${"%.2f".format(scaleX)}, capitals $capPx px, baseline $base of $h"
    }
}
