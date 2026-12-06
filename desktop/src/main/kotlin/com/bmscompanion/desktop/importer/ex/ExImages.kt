package com.bmscompanion.desktop.importer.ex

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.File

/**
 * The TacRef pictures (`images.mjs`): a `.tga` decoded as Falcon BMS shows it, flattened on the app's dark ground and
 * encoded as WebP at the extractor's quality (sharp's `flatten({ background: '#10161d' }).webp({ quality: 78 })`, here
 * through Skia). Read only; nothing here throws for a bad file — a picture that cannot be read is null.
 */
object ExImages {
    const val QUALITY = 78
    private const val BG_R = 0x10; private const val BG_G = 0x16; private const val BG_B = 0x1d
    /** the largest picture decoded (BMS's are 320 x 151; a header claiming more is not a TacRef picture) */
    private const val MAX_PIXELS = 16_000_000L

    /** RGBA pixels, four bytes a pixel, rows from the top. */
    class Rgba(val w: Int, val h: Int, val data: ByteArray)

    /**
     * `decodeTga(buf)`: types 2/3/10/11 at 8/15/16/24/32 bits. Rows are taken bottom row first whatever the header's
     * origin bit says (`honourOrigin` false), as BMS shows a TacRef picture; a 32-bit picture whose alpha is all zero
     * is opaque.
     */
    fun decodeTga(buf: ByteArray, honourOrigin: Boolean = false): Rgba {
        fun u8(o: Int): Int = if (o in buf.indices) buf[o].toInt() and 0xFF else 0
        fun u16(o: Int): Int { if (o < 0 || o + 1 >= buf.size) throw IndexOutOfBoundsException("TGA ends early"); return u8(o) or (u8(o + 1) shl 8) }
        val idLen = u8(0); val cmapType = u8(1); val type = u8(2)
        val cmapLen = u16(5); val cmapDepth = u8(7)
        val w = u16(12); val h = u16(14); val bpp = u8(16); val flags = u8(17)
        if (w.toLong() * h > MAX_PIXELS) throw IllegalArgumentException("TGA of $w x $h")
        var off = 18 + idLen + (if (cmapType != 0) cmapLen * Math.ceil(cmapDepth / 8.0).toInt() else 0)
        val rle = type == 10 || type == 11
        val gray = type == 3 || type == 11
        val bytes = bpp / 8 // JS: bpp / 8 (a fraction for 15 bits: the offset then moves by 1.875, see below)
        val step = bpp / 8.0
        val out = ByteArray(w * h * 4)
        fun readPixel(o: Int, dst: Int) {
            if (gray) { val g = u8(o).toByte(); out[dst] = g; out[dst + 1] = g; out[dst + 2] = g; out[dst + 3] = 0xFF.toByte(); return }
            if (bpp == 16 || bpp == 15) {
                val v = u16(o)
                out[dst] = (((v shr 10) and 31) * 255 / 31).toByte(); out[dst + 1] = (((v shr 5) and 31) * 255 / 31).toByte()
                out[dst + 2] = ((v and 31) * 255 / 31).toByte(); out[dst + 3] = 0xFF.toByte()
                return
            }
            out[dst] = u8(o + 2).toByte(); out[dst + 1] = u8(o + 1).toByte(); out[dst + 2] = u8(o).toByte()
            out[dst + 3] = (if (bpp == 32) u8(o + 3) else 255).toByte()
        }
        val px = w * h
        var i = 0
        if (bpp == 15) {
            // JS reads a 15-bit picture at offsets of 1.875 bytes (bpp / 8), which Buffer reads floor: kept as it is
            var offD = off.toDouble()
            if (!rle) { while (i < px) { readPixel(Math.floor(offD).toInt(), i * 4); i++; offD += step } }
            else while (i < px && offD < buf.size) {
                val c = u8(Math.floor(offD).toInt()); offD += 1
                val n = (c and 127) + 1
                if ((c and 128) != 0) { var k = 0; while (k < n && i < px) { readPixel(Math.floor(offD).toInt(), i * 4); k++; i++ }; offD += step }
                else { var k = 0; while (k < n && i < px) { readPixel(Math.floor(offD).toInt(), i * 4); k++; i++; offD += step } }
            }
        } else if (!rle) {
            while (i < px) { readPixel(off, i * 4); i++; off += bytes }
        } else {
            while (i < px && off < buf.size) {
                val c = u8(off++)
                val n = (c and 127) + 1
                if ((c and 128) != 0) { var k = 0; while (k < n && i < px) { readPixel(off, i * 4); k++; i++ }; off += bytes }
                else { var k = 0; while (k < n && i < px) { readPixel(off, i * 4); k++; i++; off += bytes } }
            }
        }
        if (if (honourOrigin) (flags and 0x20) == 0 else true) {
            val row = w * 4; val tmp = ByteArray(row)
            for (y in 0 until (h shr 1)) {
                val a = y * row; val b = (h - 1 - y) * row
                System.arraycopy(out, a, tmp, 0, row); System.arraycopy(out, b, out, a, row); System.arraycopy(tmp, 0, out, b, row)
            }
        }
        if (bpp == 32) {
            var any = false
            var k = 3
            while (k < out.size) { if (out[k].toInt() != 0) { any = true; break }; k += 4 }
            if (!any) { k = 3; while (k < out.size) { out[k] = 0xFF.toByte(); k += 4 } }
        }
        return Rgba(w, h, out)
    }

    /**
     * `findTacRefImage(th, pic)`: `<artdir>\Art\TacRData`, then `<artdir>\TacRData`, then the base theater's
     * `Data\Art\TacRData`, the first holding `<pic>.tga` in any case.
     */
    fun findTacRefImage(th: ExTheater, pic: String?): String? {
        if (pic.isNullOrEmpty()) return null
        val bms = th.bms
        val art = bms.findFileCI(th.artDir, "Art")
        val dirs = listOfNotNull(art?.let { Js.join(it, "TacRData") }, Js.join(th.artDir, "TacRData"), Js.join(bms.data, "Art/TacRData"))
        for (d in dirs) bms.findFileCI(d, "$pic.tga")?.let { return it }
        return null
    }

    /** `isPlaceholderTga(src)`: a picture of one flat colour (the Falklands' EF2K.tga is solid red). */
    fun isFlat(p: Rgba): Boolean {
        val d = p.data
        var i = 4
        while (i < d.size) {
            if (d[i] != d[0] || d[i + 1] != d[1] || d[i + 2] != d[2]) return false
            i += 4
        }
        return true
    }

    /** The picture on the app's dark ground (`flatten({ background: '#10161d' })`): opaque RGBA. */
    fun flatten(p: Rgba): Rgba {
        val s = p.data
        val o = ByteArray(s.size)
        var i = 0
        while (i < s.size) {
            val a = s[i + 3].toInt() and 0xFF
            fun mix(c: Int, bg: Int) = ((c * a + bg * (255 - a)) / 255.0 + 0.5).toInt().coerceIn(0, 255).toByte()
            o[i] = mix(s[i].toInt() and 0xFF, BG_R); o[i + 1] = mix(s[i + 1].toInt() and 0xFF, BG_G); o[i + 2] = mix(s[i + 2].toInt() and 0xFF, BG_B)
            o[i + 3] = 0xFF.toByte()
            i += 4
        }
        return Rgba(p.w, p.h, o)
    }

    /** A TacRef `.tga` read and flattened, or null when it cannot be read. */
    fun readTga(file: String): Rgba? = runCatching { decodeTga(File(file).readBytes()) }.getOrNull()

    /** `tgaToWebp`: the flattened picture as WebP. */
    fun webp(flat: Rgba): ByteArray? = runCatching {
        Image.makeRaster(ImageInfo(flat.w, flat.h, ColorType.RGBA_8888, ColorAlphaType.OPAQUE), flat.data, flat.w * 4).use { img ->
            img.encodeToData(EncodedImageFormat.WEBP, QUALITY)!!.bytes
        }
    }.getOrNull()

    /** Any encoded picture (WebP, PNG, JPEG …) as RGBA, or null. */
    fun decode(bytes: ByteArray): Rgba? = runCatching {
        Image.makeFromEncoded(bytes).use { img ->
            val info = ImageInfo(img.width, img.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
            Bitmap().use { bmp ->
                bmp.allocPixels(info)
                check(img.readPixels(bmp, 0, 0))
                Rgba(img.width, img.height, bmp.readPixels(info, img.width * 4, 0, 0)!!)
            }
        }
    }.getOrNull()

    /** The mean difference of two pictures' colours per channel (0-255), or null when their sizes differ. */
    fun meanDiff(a: Rgba, b: Rgba): Double? {
        if (a.w != b.w || a.h != b.h) return null
        var sum = 0L
        var i = 0
        while (i < a.data.size) {
            sum += Math.abs((a.data[i].toInt() and 0xFF) - (b.data[i].toInt() and 0xFF)) +
                Math.abs((a.data[i + 1].toInt() and 0xFF) - (b.data[i + 1].toInt() and 0xFF)) +
                Math.abs((a.data[i + 2].toInt() and 0xFF) - (b.data[i + 2].toInt() and 0xFF))
            i += 4
        }
        return sum.toDouble() / (a.w.toLong() * a.h * 3).coerceAtLeast(1)
    }

    /**
     * Whether a source picture is the one a shipped WebP was made from: the same size, and colours within what WebP's
     * loss leaves (a WebP at quality 78 of a 320 x 151 photograph is a few levels off on average; another photograph is
     * tens of levels off).
     */
    const val SAME_PICTURE_MAX_DIFF = 8.0
}
