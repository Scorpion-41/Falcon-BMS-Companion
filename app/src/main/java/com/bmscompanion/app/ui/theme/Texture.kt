package com.bmscompanion.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.bmscompanion.app.data.Platform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The surface the Sand and Olive looks are printed on: a small tile made once by arithmetic (nothing shipped), laid over
 * the ground and, fainter, over the plates. Sand is unbleached paper — soft clouds, a few fibres, fine grain; Olive is
 * canvas — a weave and broad tone-on-tone patches. A tile only ever darkens or lightens by a few per cent, so the
 * contrast floors hold on it (`--lookcontrast` measures them on the tile's own extremes). Dark, Light, a kneeboard and
 * whatever is drawn on glass or a map have none.
 */
internal object Texture {
    enum class Kind { SAND, OLIVE }

    /** The most a tile may darken or lighten the ground, 0-255 of the overlay's alpha. */
    const val MOST = 22

    /** What the plates keep of it. */
    const val ON_PLATE = 0.55f

    val kind: Kind? get() = if (Hud.screenLight && HudSkin.sand) Kind.SAND else if (Hud.screenOlive) Kind.OLIVE else null

    private val brushes = HashMap<Int, ShaderBrush>()

    fun brush(k: Kind, density: Float): ShaderBrush? {
        // a tile per whole step of half a pixel a dp: the grain keeps its size on a tablet and at a larger text size
        val step = (density * 2).roundToInt().coerceIn(2, 6)
        val key = k.ordinal * 16 + step
        brushes[key]?.let { return it }
        val px = 240 * step / 2
        val image = Platform.imageFromArgb?.invoke(tile(k, px, step / 2f), px, px) ?: return null // asked again next time
        return ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated)).also { brushes[key] = it }
    }

    /** [px] square and seamless; ARGB, not premultiplied: black or white at a small alpha (warm in Sand). */
    fun tile(k: Kind, px: Int, scale: Float): IntArray {
        val out = IntArray(px * px)
        val clouds = Noise(px, 5, 11)
        val patches = Noise(px, 11, 23)
        val bend = Noise(px, 7, 71)
        val bend2 = Noise(px, 7, 97)
        val fine = Noise(px, (px / (1.6f * scale)).roundToInt().coerceIn(8, px), 37)
        // fibres lie mostly along the sheet: many cells down, few across
        val fibre = Noise(px, (px / (1.3f * scale)).roundToInt().coerceIn(8, px), 53, across = 17)
        // whole pixels to a thread, a divisor of the tile, so the weave neither shimmers nor breaks at the seam
        val thread = (4..12).filter { px % it == 0 }.minByOrNull { abs(it - 3.2f * scale) } ?: 4
        val sway = 22f * scale
        for (y in 0 until px) for (x in 0 until px) {
            val v = when (k) {
                Kind.SAND -> clouds.at(x, y) * 7f + patches.at(x, y) * 4f + fibre.at(x, y) * 8f + fine.at(x, y) * 6f
                Kind.OLIVE -> {
                    val warp = sin(2 * PI * x / thread).toFloat()
                    val weft = sin(2 * PI * y / thread).toFloat()
                    // broad patches of two olives with soft, irregular edges: each point looked up a little aside
                    val u = (x + bend.at(x, y) * sway).roundToInt().mod(px)
                    val w = (y + bend2.at(x, y) * sway).roundToInt().mod(px)
                    val p = ((clouds.at(u, w) * 0.7f + patches.at(u, w) * 0.4f) * 3f).coerceIn(-1f, 1f)
                    p * 6f + warp * weft * 3.5f + fine.at(x, y) * 5f
                }
            }
            val a = abs(v).roundToInt().coerceAtMost(MOST)
            val ink = if (v >= 0) (if (k == Kind.SAND) 0xFFF6E0 else 0xF2F4DC) else (if (k == Kind.SAND) 0x4A2E0C else 0x0A0F04)
            out[y * px + x] = (a shl 24) or ink
        }
        return out
    }

    /** Value noise that repeats over the tile, −1 to 1. */
    private class Noise(private val px: Int, private val cells: Int, seed: Int, private val across: Int = cells) {
        private val v = FloatArray(cells * across) { i ->
            var h = i * 374761393 + seed * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            ((h xor (h ushr 16)) and 0xFFFF) / 32767.5f - 1f
        }

        fun at(x: Int, y: Int): Float {
            val fx = x.toFloat() * across / px
            val fy = y.toFloat() * cells / px
            val x0 = floor(fx).toInt(); val y0 = floor(fy).toInt()
            val tx = ease(fx - x0); val ty = ease(fy - y0)
            fun g(cx: Int, cy: Int) = v[(cy % cells) * across + cx % across]
            val a = g(x0, y0) + (g(x0 + 1, y0) - g(x0, y0)) * tx
            val b = g(x0, y0 + 1) + (g(x0 + 1, y0 + 1) - g(x0, y0 + 1)) * tx
            return a + (b - a) * ty
        }

        private fun ease(t: Float) = t * t * (3 - 2 * t)
    }
}

private fun Modifier.textured(strength: Float): Modifier {
    val k = Texture.kind ?: return this
    return drawWithCache {
        val b = Texture.brush(k, density)
        onDrawBehind { if (b != null) drawRect(b, alpha = strength) }
    }
}

/** The page's ground in the look in use, with its texture where the look has one: `background(Hud.Bg)` for a page. */
fun Modifier.hudGround(): Modifier = background(Hud.Bg).textured(1f)

/** A plate on the page (a bar, a panel, a menu), its texture fainter: `background(Hud.Surface)`. */
fun Modifier.hudPlate(color: Color = Hud.Surface): Modifier = background(color).textured(Texture.ON_PLATE)

/**
 * Keys that carry an icon and no words keep their size whatever the text size: at 150 % the keys over a map or a ground
 * chart covered it, and there is nothing in them to read larger. Keys with a legend grow with their text.
 */
@Composable
fun Steady(content: @Composable () -> Unit) {
    val f = TextSize.factor
    if (f == 1f || Hud.onPaper) { content(); return }
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density / f, d.fontScale), content = content)
}
