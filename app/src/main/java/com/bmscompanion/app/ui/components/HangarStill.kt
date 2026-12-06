package com.bmscompanion.app.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import com.bmscompanion.app.data.hangar.HangarFormat
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The atlas's pixels for [HangarStill], read once per atlas: ARGB (not premultiplied), reduced by a power of two to at
 * most [MAX] a side (a 4096 atlas is 64 MB as ints; the still never needs more than 2048 texels across), each texel
 * the mean of the block it stands for.
 */
class HangarTexels(val px: IntArray, val w: Int, val h: Int, /** atlas pixels a texel stands for */ val step: Int) {
    companion object {
        const val MAX = 2048

        /** [img]'s pixels, reduced; null when the platform cannot read them (the still is then drawn untextured). */
        suspend fun read(img: ImageBitmap): HangarTexels? = try {
            val w0 = img.width; val h0 = img.height
            var step = 1
            while (w0 / step > MAX || h0 / step > MAX) step *= 2
            val w = w0 / step; val h = h0 / step
            if (step == 1) {
                val px = IntArray(w * h)
                img.readPixels(px, 0, 0, w, h)
                HangarTexels(px, w, h, 1)
            } else readReduced(img, w0, w, h, step)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }

        private suspend fun readReduced(img: ImageBitmap, w0: Int, w: Int, h: Int, step: Int): HangarTexels {
            // a band of [step] rows at a time, each block averaged
            val px = IntArray(w * h)
            val band = IntArray(w0 * step)
            val n = step * step
            for (y in 0 until h) {
                // the browser has one thread: let it draw between bands
                if (y and 63 == 0) kotlinx.coroutines.yield()
                img.readPixels(band, 0, y * step, w0, step)
                for (x in 0 until w) {
                    var a = 0; var r = 0; var g = 0; var b = 0
                    for (dy in 0 until step) {
                        var o = dy * w0 + x * step
                        for (dx in 0 until step) {
                            val c = band[o++]
                            a += c ushr 24; r += c shr 16 and 0xFF; g += c shr 8 and 0xFF; b += c and 0xFF
                        }
                    }
                    px[y * w + x] = (a / n shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
                }
            }
            return HangarTexels(px, w, h, step)
        }
    }
}

/**
 * **The Hangar's still picture**: the frame [HangarMesh.render] last laid out, drawn again on the processor with a
 * depth buffer, so where the painter's order of the moving view is wrong (a canopy rail under the cockpit's inside,
 * two parts cutting through each other) the still is right. Opaque triangles first, any order, depth tested and
 * written, the atlas sampled bilinear and multiplied by the lit vertex colour (a texel under half alpha is a hole, as
 * a cut-out decal is); then the alpha triangles back to front, depth tested, blended over. Culling, lighting and the
 * selection tint are the layout's own. Pure Kotlin, any thread; [snapshot] is taken on the thread that laid it out.
 */
object HangarStill {
    /** The largest still in pixels; a bigger view is drawn smaller and scaled up. */
    const val MAX_PIXELS = 2_500_000

    /** What one layout gave, copied so the still can be drawn off the drawing thread while the view goes on. */
    class Snapshot(
        val n: Int, val pos: FloatArray, val tex: FloatArray, val col: IntArray, val depth: FloatArray, val alpha: BooleanArray,
        val texW: Int, val texH: Int,
    )

    fun snapshot(m: HangarMesh): Snapshot {
        val n = m.drawn
        val alpha = BooleanArray(n) { i -> m.scene.triFlags[m.order[i]].toInt() and HangarFormat.TRI_ALPHA != 0 }
        return Snapshot(n, m.pos.copyOf(n * 6), m.tex.copyOf(n * 6), m.col.copyOf(n * 3), m.depth.copyOf(n * 3), alpha, m.texW, m.texH)
    }

    /** The scale a still of a [w] x [h] view is drawn at (1, or less for a view over [MAX_PIXELS]). */
    fun scaleFor(w: Int, h: Int): Float = if (w.toLong() * h <= MAX_PIXELS) 1f else sqrt(MAX_PIXELS.toFloat() / (w.toFloat() * h))

    /**
     * The still of [s] for a view [viewW] x [viewH] pixels: ARGB, not premultiplied, transparent where nothing is
     * drawn, [scaleFor] the view's size. [texels] null draws the vertex colours alone. It yields every few hundred
     * triangles (the browser has one thread), so a move of the view cancels it there too.
     */
    suspend fun draw(s: Snapshot, texels: HangarTexels?, viewW: Int, viewH: Int): Result {
        val k = scaleFor(viewW, viewH)
        val w = max(1, (viewW * k).toInt()); val h = max(1, (viewH * k).toInt())
        val out = IntArray(w * h)
        val zb = FloatArray(w * h) { Float.MAX_VALUE }
        val r = Raster(out, zb, w, h, texels, if (texels == null || s.texW <= 0) 0f else texels.w.toFloat() / s.texW, if (texels == null || s.texH <= 0) 0f else texels.h.toFloat() / s.texH, k)
        for (pass in 0..1) {
            for (i in 0 until s.n) {
                if (s.alpha[i] != (pass == 1)) continue
                if (i and 511 == 0) kotlinx.coroutines.yield()
                r.triangle(s, i, blend = pass == 1)
            }
        }
        return Result(w, h, out)
    }

    class Result(val w: Int, val h: Int, val argb: IntArray)

    private class Raster(
        val out: IntArray, val zb: FloatArray, val w: Int, val h: Int, val t: HangarTexels?,
        /** layout texel coordinates → reduced texels */
        val tu: Float, val tv: Float,
        /** view pixels → still pixels */
        val k: Float,
    ) {
        fun triangle(s: Snapshot, i: Int, blend: Boolean) {
            val o = i * 6
            val x0 = s.pos[o] * k; val y0 = s.pos[o + 1] * k
            val x1 = s.pos[o + 2] * k; val y1 = s.pos[o + 3] * k
            val x2 = s.pos[o + 4] * k; val y2 = s.pos[o + 5] * k
            val area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
            if (area > -1e-6f && area < 1e-6f) return
            val minX = max(0, floor(min(x0, min(x1, x2))).toInt()); val maxX = min(w - 1, ceil(max(x0, max(x1, x2))).toInt())
            val minY = max(0, floor(min(y0, min(y1, y2))).toInt()); val maxY = min(h - 1, ceil(max(y0, max(y1, y2))).toInt())
            if (minX > maxX || minY > maxY) return
            val inv = 1f / area
            // barycentric weights as planes: l0 = (x1 - x)(y2 - y) - (x2 - x)(y1 - y), over the area; l1 likewise
            val a0 = (y1 - y2) * inv; val b0 = (x2 - x1) * inv; val c0 = (x1 * y2 - x2 * y1) * inv
            val a1 = (y2 - y0) * inv; val b1 = (x0 - x2) * inv; val c1 = (x2 * y0 - x0 * y2) * inv
            val v = i * 3
            val z0 = s.depth[v]; val z1 = s.depth[v + 1]; val z2 = s.depth[v + 2]
            val u0 = s.tex[o] * tu; val u1 = s.tex[o + 2] * tu; val u2 = s.tex[o + 4] * tu
            val w0 = s.tex[o + 1] * tv; val w1 = s.tex[o + 3] * tv; val w2 = s.tex[o + 5] * tv
            val ca = s.col[v]; val cb = s.col[v + 1]; val cc = s.col[v + 2]
            val textured = t != null && tu > 0f
            val eps = -1e-4f
            for (py in minY..maxY) {
                val fy = py + 0.5f
                var row = py * w + minX
                for (px in minX..maxX) {
                    val fx = px + 0.5f
                    val l0 = a0 * fx + b0 * fy + c0
                    val l1 = a1 * fx + b1 * fy + c1
                    val l2 = 1f - l0 - l1
                    if (l0 < eps || l1 < eps || l2 < eps) { row++; continue }
                    val z = l0 * z0 + l1 * z1 + l2 * z2
                    if (z >= zb[row]) { row++; continue }
                    // the lit vertex colour
                    var ca8 = l0 * (ca ushr 24) + l1 * (cb ushr 24) + l2 * (cc ushr 24)
                    var cr = l0 * (ca shr 16 and 0xFF) + l1 * (cb shr 16 and 0xFF) + l2 * (cc shr 16 and 0xFF)
                    var cg = l0 * (ca shr 8 and 0xFF) + l1 * (cb shr 8 and 0xFF) + l2 * (cc shr 8 and 0xFF)
                    var cbl = l0 * (ca and 0xFF) + l1 * (cb and 0xFF) + l2 * (cc and 0xFF)
                    if (textured) {
                        val texel = sample(l0 * u0 + l1 * u1 + l2 * u2, l0 * w0 + l1 * w1 + l2 * w2)
                        ca8 = ca8 * (texel ushr 24) / 255f
                        cr = cr * (texel shr 16 and 0xFF) / 255f
                        cg = cg * (texel shr 8 and 0xFF) / 255f
                        cbl = cbl * (texel and 0xFF) / 255f
                    }
                    if (!blend) {
                        if (ca8 >= 128f) {
                            out[row] = (0xFF shl 24) or (cr.toInt().coerceIn(0, 255) shl 16) or (cg.toInt().coerceIn(0, 255) shl 8) or cbl.toInt().coerceIn(0, 255)
                            zb[row] = z
                        }
                    } else if (ca8 > 1f) {
                        out[row] = over(out[row], ca8 / 255f, cr, cg, cbl)
                    }
                    row++
                }
            }
        }

        /** The texel at ([u], [v]) in reduced texels, bilinear, clamped to the edges. */
        private fun sample(u: Float, v: Float): Int {
            val t = t!!
            val x = (u - 0.5f).coerceIn(0f, (t.w - 1).toFloat()); val y = (v - 0.5f).coerceIn(0f, (t.h - 1).toFloat())
            val xi = x.toInt(); val yi = y.toInt()
            val fx = x - xi; val fy = y - yi
            val x1 = min(xi + 1, t.w - 1); val y1 = min(yi + 1, t.h - 1)
            val p = t.px
            val c00 = p[yi * t.w + xi]; val c10 = p[yi * t.w + x1]; val c01 = p[y1 * t.w + xi]; val c11 = p[y1 * t.w + x1]
            fun ch(sh: Int): Int {
                val a = (c00 ushr sh and 0xFF) + ((c10 ushr sh and 0xFF) - (c00 ushr sh and 0xFF)) * fx
                val b = (c01 ushr sh and 0xFF) + ((c11 ushr sh and 0xFF) - (c01 ushr sh and 0xFF)) * fx
                return (a + (b - a) * fy + 0.5f).toInt().coerceIn(0, 255)
            }
            return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }

        /** [dst] (not premultiplied) with a colour of alpha [a] (0..1) over it. */
        private fun over(dst: Int, a: Float, r: Float, g: Float, b: Float): Int {
            val da = (dst ushr 24) / 255f
            val oa = a + da * (1f - a)
            if (oa <= 0f) return 0
            val kd = da * (1f - a)
            val rr = (r * a + (dst shr 16 and 0xFF) * kd) / oa
            val og = (g * a + (dst shr 8 and 0xFF) * kd) / oa
            val ob = (b * a + (dst and 0xFF) * kd) / oa
            return ((oa * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or (rr.toInt().coerceIn(0, 255) shl 16) or
                (og.toInt().coerceIn(0, 255) shl 8) or ob.toInt().coerceIn(0, 255)
        }
    }
}
