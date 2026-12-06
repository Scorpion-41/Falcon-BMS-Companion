package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Pixels
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Typeface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Drawing helpers shared by the generators: the fonts, paints, and Skia → BMS pixels (RGB555, dithered). */
object Draw {
    private val cache = HashMap<String, Typeface>()
    /** One of the open fonts the program carries (resources/fonts, SIL Open Font License; the licences beside them). */
    fun tf(file: String): Typeface = cache.getOrPut(file) {
        // a variable font's instance: "sys:bahnschrift.ttf@wght=700,wdth=75"
        if ('@' in file) {
            val vars = file.substringAfter('@').split(',').map { org.jetbrains.skia.FontVariation(it.substringBefore('='), it.substringAfter('=').toFloat()) }
            return@getOrPut tf(file.substringBefore('@')).makeClone(vars.toTypedArray(), 0)
        }
        // a Windows font by its file name ("sys:tahoma.ttf"): read from the PC, never shipped
        val bytes = if (file.startsWith("sys:")) File(System.getenv("WINDIR") ?: "C:\\Windows", "Fonts\\" +file.removePrefix("sys:")).readBytes()
            else Draw::class.java.getResourceAsStream("/fonts/$file")?.use { it.readBytes() } ?: error("font $file")
        FontMgr.default.makeFromData(org.jetbrains.skia.Data.makeFromBytes(bytes)) ?: error("font $file")
    }

    val regular get() = tf("Barlow-Regular.ttf")
    val medium get() = tf("Barlow-Medium.ttf")
    val semi get() = tf("Barlow-SemiBold.ttf")

    /** Text painted into a picture: anti-aliased. */
    fun aa(tf: Typeface, size: Float) = Font(tf, size).apply { edging = FontEdging.ANTI_ALIAS; hinting = FontHinting.SLIGHT; isSubpixel = true }
    fun fill(c: Int, a: Int = 255) = Paint().apply { color = (c and 0x00FFFFFF) or (a shl 24); isAntiAlias = true }
    fun stroke(c: Int, w: Float, a: Int = 255) = Paint().apply { color = (c and 0x00FFFFFF) or (a shl 24); mode = PaintMode.STROKE; strokeWidth = w; isAntiAlias = true }
    fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - f) + ((b shr s) and 255) * f).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float) = RRect.makeLTRB(l, t, r, b, rad, rad)

    fun image(p: Pixels): Image {
        val bb = ByteBuffer.allocate(p.argb.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        p.argb.forEach { bb.putInt(it or (0xFF shl 24)) }
        return Image.makeRaster(ImageInfo.makeN32(p.width, p.height, ColorAlphaType.OPAQUE), bb.array(), p.width * 4)
    }

    /**
     * Draws [w] × [h] and returns it reduced to RGB555 with a 4 × 4 ordered dither (opaque). [ox], [oy] = where BMS
     * places the picture on screen, so its dither pattern lines up with the background's and no seam shows.
     */
    fun picture(w: Int, h: Int, ox: Int = 0, oy: Int = 0, block: (Canvas) -> Unit): Pixels {
        val s = Surface.makeRasterN32Premul(w, h)
        block(s.canvas)
        val bmp = Bitmap(); bmp.allocN32Pixels(w, h, true)
        s.makeImageSnapshot().readPixels(bmp, 0, 0)
        val bb = ByteBuffer.wrap(bmp.readPixels()!!).order(ByteOrder.LITTLE_ENDIAN)
        val p = Pixels(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val v = bb.getInt((y * w + x) * 4)
            val d = (BAYER[((y + oy) and 3) * 4 + ((x + ox) and 3)] - 7.5f) / 16f * 8f
            fun q(ch: Int): Int { val c = ((v shr ch) and 255) + d; val five = (c / 255f * 31f + 0.5f).toInt().coerceIn(0, 31); return (five shl 3) or (five shr 2) }
            p[x, y] = (0xFF shl 24) or (q(16) shl 16) or (q(8) shl 8) or q(0)
        }
        return p
    }
    /**
     * Like [picture], but transparent wherever nothing was drawn: the content is drawn once on a clear surface for its
     * coverage, and over [face] (the colour BMS shows behind it) for its colour, so its edges are smooth against that
     * colour while the bar or panel behind shows through everywhere else.
     */
    fun pictureOver(w: Int, h: Int, face: Int, ox: Int = 0, oy: Int = 0, block: (Canvas) -> Unit): Pixels {
        val clear = Surface.makeRasterN32Premul(w, h); block(clear.canvas)
        val bmp = Bitmap(); bmp.allocN32Pixels(w, h, true); clear.makeImageSnapshot().readPixels(bmp, 0, 0)
        val cov = ByteBuffer.wrap(bmp.readPixels()!!).order(ByteOrder.LITTLE_ENDIAN)
        val p = picture(w, h, ox, oy) { c -> c.clear(face); block(c) }
        for (i in 0 until w * h) if ((cov.getInt(i * 4) ushr 24) < 10) p.argb[i] = 0
        return p
    }

    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
}
