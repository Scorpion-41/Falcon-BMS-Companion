package com.bmscompanion.desktop.ui.command

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.bridge.command.CommandSave
import com.bmscompanion.desktop.bridge.command.PakFile
import com.bmscompanion.desktop.bridge.command.PakOps
import org.jetbrains.skia.Bitmap

/**
 * A PAK map made ready to draw, on the Command map and on the Campaign page: one image pixel a cell and the borders as
 * one path in cells from the north-west, so a frame costs a scaled image and a scaled stroke. Without a team the areas
 * take a few muted colours, no two neighbours the same; with one, amber by the priority in force for it.
 */
internal class PakPicture(private val map: PakFile.Map) {
    private val n = map.size
    private val borders = Path().also { outline(it) { a, b -> a != b } }
    private val single = HashMap<Int, Path>()

    /** the muted colour of each PAK number, no neighbour sharing it */
    private val tint: IntArray = run {
        val top = map.cells.maxOfOrNull { it.toInt() and 0xFF } ?: 0
        val near = Array(top + 1) { HashSet<Int>() }
        for (r in 0 until n) for (c in 0 until n) {
            val a = cell(r, c)
            for (b in intArrayOf(cell(r + 1, c), cell(r, c + 1))) if (a > 0 && b > 0 && a != b) { near[a] += b; near[b] += a }
        }
        val out = IntArray(top + 1) { -1 }
        for (k in 1..top) out[k] = TINTS.indices.minByOrNull { t -> near[k].count { out[it] == t } * 100 + (t + TINTS.size - k % TINTS.size) % TINTS.size } ?: 0
        out
    }

    private fun cell(row: Int, col: Int): Int = if (row !in 0 until n || col !in 0 until n) 0 else map.cells[row * n + col].toInt() and 0xFF

    /** Every edge between cells whose numbers [edge] tells apart, neighbouring edges joined into one line. */
    private fun outline(p: Path, edge: (Int, Int) -> Boolean) {
        for (r in 0..n) {
            var from = -1
            for (c in 0..n) {
                val on = c < n && edge(cell(r - 1, c), cell(r, c))
                if (on && from < 0) from = c
                if (!on && from >= 0) { p.moveTo(from.toFloat(), r.toFloat()); p.lineTo(c.toFloat(), r.toFloat()); from = -1 }
            }
        }
        for (c in 0..n) {
            var from = -1
            for (r in 0..n) {
                val on = r < n && edge(cell(r, c - 1), cell(r, c))
                if (on && from < 0) from = r
                if (!on && from >= 0) { p.moveTo(c.toFloat(), from.toFloat()); p.lineTo(c.toFloat(), r.toFloat()); from = -1 }
            }
        }
    }

    /** The fill: a colour a PAK, or [team]'s priorities. */
    fun fill(doc: CommandSave, shown: PakOps.Shown, team: Int): ImageBitmap {
        val inks = IntArray(256) { k ->
            val o = shown.primaries.getOrNull(k - 1)
            when {
                k == 0 -> 0
                team <= 0 -> tint.getOrNull(k)?.takeIf { it >= 0 }?.let { TINTS[it].copy(alpha = 0.30f).toArgb() } ?: 0
                o == null -> 0
                else -> when (val v = PakOps.priorityInForce(doc, o, team)) {
                    null -> LEFT_TO_HQ.toArgb()
                    0 -> RULED_OUT.toArgb()
                    else -> Color(0xFFE0A030).copy(alpha = 0.12f + 0.45f * v.coerceIn(0, 100) / 100f).toArgb()
                }
            }
        }
        val px = ByteArray(n * n * 4)
        for (i in map.cells.indices) {
            val c = inks[map.cells[i].toInt() and 0xFF]
            val a = c ushr 24
            // premultiplied, blue first
            px[i * 4] = ((c and 0xFF) * a / 255).toByte()
            px[i * 4 + 1] = ((c shr 8 and 0xFF) * a / 255).toByte()
            px[i * 4 + 2] = ((c shr 16 and 0xFF) * a / 255).toByte()
            px[i * 4 + 3] = a.toByte()
        }
        return Bitmap().apply { allocN32Pixels(n, n); installPixels(px) }.asComposeImageBitmap()
    }

    /** Draws [image] and the borders over the square of [side] pixels at [at]; PAK [lit]'s own border is drawn stronger. */
    fun DrawScope.drawPaks(image: ImageBitmap, at: Offset, side: Float, light: Boolean, lit: Int = 0) {
        drawImage(image, IntOffset.Zero, IntSize(n, n), IntOffset(at.x.toInt(), at.y.toInt()), IntSize(side.toInt(), side.toInt()), filterQuality = FilterQuality.None)
        val k = side / n
        withTransform({ translate(at.x, at.y); scale(k, k, Offset.Zero) }) {
            drawPath(borders, if (light) Color(0xB0303840) else Color(0x99E6EAEE), style = Stroke(1f / k))
            if (lit > 0) drawPath(single.getOrPut(lit) { Path().also { p -> outline(p) { a, b -> (a == lit) != (b == lit) } } }, Hud.Amber, style = Stroke(2.2f / k))
        }
    }

    companion object {
        val LEFT_TO_HQ = Color(0x2E9AA4AE)
        val RULED_OUT = Color(0x66A0483C)
        private val TINTS = listOf(0xFF6E8CA0, 0xFFA88B5E, 0xFF7F9A62, 0xFF8A7CA8, 0xFF5F9A8F, 0xFFA8746A, 0xFFA5A5A0).map { Color(it) }
    }
}
