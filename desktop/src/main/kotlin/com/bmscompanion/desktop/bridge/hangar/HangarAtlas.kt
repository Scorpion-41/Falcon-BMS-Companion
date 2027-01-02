package com.bmscompanion.desktop.bridge.hangar

import androidx.compose.ui.graphics.asComposeImageBitmap
import com.bmscompanion.desktop.bridge.CampaignArchive
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.File
import java.security.MessageDigest
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The Hangar's one picture: every albedo texture a scene uses, packed side by side ([layout]), built and encoded only
 * when a device asks for it ([image]).
 *
 * A texture takes a cell the size of the mip level it is read at (an airframe's at 1024 for a 2048 atlas, 2048 for
 * 4096; a pylon's, rack's or store's at a quarter of that; a smaller texture at its own size), its picture resampled
 * into the cell less 4 pixels each side, which repeat its edge (so a device's filtering never reaches a neighbour).
 * A texture with an ambient occlusion map has it multiplied in (its red channel), as the sim's ambient light
 * darkens the deep parts. A white tile serves untextured primitives. Cells are packed in shelves; while they do not fit, the largest is
 * halved. The atlas is as small as the cells allow (powers of two, at most the size asked for).
 *
 * Nothing is written to disk: the layouts are kept by key (the hash of the texture files, their cells and the atlas
 * size), the encoded pictures in about [CACHE_BYTES] of memory. One atlas is built at a time (512 MB heap).
 */
object HangarAtlas {
    const val PAD = 4
    private const val WHITE = 16
    private const val CACHE_BYTES = 24L shl 20

    /** A placed cell: [x], [y] its corner, [w] x [h] its size with the padding. */
    class Cell(val file: File?, val x: Int, val y: Int, val w: Int, val h: Int, val ao: File? = null) {
        /** atlas u of the texture's u (0..1) */
        fun u(u: Float, width: Int): Float = (x + PAD + u * (w - 2 * PAD)) / width
        fun v(v: Float, height: Int): Float = (y + PAD + v * (h - 2 * PAD)) / height
    }

    class Layout(val key: String, val width: Int, val height: Int, val cells: Map<String, Cell>, val white: Cell, val notes: List<String>) {
        fun cellOf(f: File?): Cell = f?.let { cells[it.path] } ?: white
    }

    private val layouts = LinkedHashMap<String, Layout>(16, 0.75f, true)
    private val encoded = LinkedHashMap<String, Pair<ByteArray, String>>(16, 0.75f, true)
    private var encodedBytes = 0L
    private val buildLock = Any()

    private class Item(val file: File?, var w: Int, var h: Int, var x: Int = 0, var y: Int = 0, val ao: File? = null)

    private fun pow2(n: Int): Int { var p = 1; while (p < n) p = p shl 1; return p }

    /**
     * The layout of [textures] (file → the largest side it is wanted at) in an atlas of at most [size] x [size];
     * [ao] gives a texture its ambient occlusion map.
     */
    fun layout(textures: Map<File, Int>, size: Int, ao: Map<File, File> = emptyMap()): Layout {
        val notes = ArrayList<String>()
        val items = ArrayList<Item>()
        for ((f, target) in textures.entries.sortedBy { it.key.path }) {
            val info = HangarDds.info(f)
            if (info.format == null) { notes += "${f.name}: ${info.why ?: "not readable"}"; continue }
            val l = HangarDds.levelFor(info, target)
            var w = info.levelWidth(l); var h = info.levelHeight(l)
            while (max(w, h) > target && w > 1 && h > 1) { w /= 2; h /= 2 }
            val occlusion = ao[f]?.takeIf { HangarDds.info(it).format != null }
            items += Item(f, max(w, 4 * PAD), max(h, 4 * PAD), ao = occlusion)
        }
        val white = Item(null, WHITE, WHITE)
        items += white
        var width = size; var height = size
        while (true) {
            val packed = pack(items, size)
            if (packed != null) { width = packed.first; height = packed.second; break }
            val big = items.filter { it.file != null && max(it.w, it.h) > 4 * PAD * 2 }.maxByOrNull { it.w.toLong() * it.h }
            if (big == null) { notes += "the textures do not fit a $size atlas"; width = size; height = size; break }
            big.w = max(big.w / 2, 4 * PAD); big.h = max(big.h / 2, 4 * PAD)
        }
        val digest = MessageDigest.getInstance("SHA-1")
        val sb = StringBuilder("$size|$width|$height")
        for (it in items) sb.append('|').append(it.file?.let(CampaignArchive::key) ?: "white").append('+').append(it.ao?.let(CampaignArchive::key) ?: "").append(':').append(it.x).append(',').append(it.y).append(',').append(it.w).append(',').append(it.h)
        val key = digest.digest(sb.toString().toByteArray()).joinToString("") { "%02x".format(it) }.take(20)
        val cells = items.filter { it.file != null }.associate { it.file!!.path to Cell(it.file, it.x, it.y, it.w, it.h, it.ao) }
        val layout = Layout(key, width, height, cells, Cell(null, white.x, white.y, white.w, white.h), notes)
        synchronized(layouts) {
            layouts[key] = layout
            while (layouts.size > 48) layouts.remove(layouts.keys.first())
        }
        return layout
    }

    /** Shelves, tallest first; the atlas width and height used, or null when they overflow [size]. */
    private fun pack(items: List<Item>, size: Int): Pair<Int, Int>? {
        var x = 0; var y = 0; var shelf = 0; var usedW = 0
        for (it in items.sortedWith(compareByDescending<Item> { it.h }.thenByDescending { it.w })) {
            if (it.w > size || it.h > size) return null
            if (x + it.w > size) { y += shelf; x = 0; shelf = 0 }
            if (y + it.h > size) return null
            it.x = x; it.y = y
            x += it.w; shelf = max(shelf, it.h); usedW = max(usedW, x)
        }
        return pow2(usedW) to pow2(y + shelf)
    }

    /** Lets the encoded pictures go; the layouts stay (a few kilobytes), so an atlas asked for later is built again. */
    fun forget() = synchronized(encoded) { encoded.clear(); encodedBytes = 0L }

    /**
     * The atlas [key] as a picture for this program's own window: its pixels handed over as they are, where a device gets
     * them encoded and decodes them again (on the PC that was a second's work and three copies of 64 MB). Null: unknown key.
     */
    fun picture(key: String): androidx.compose.ui.graphics.ImageBitmap? {
        val layout = synchronized(layouts) { layouts[key] } ?: return null
        return synchronized(buildLock) {
            val px = runCatching { build(layout).first }.getOrNull() ?: return@synchronized null
            var opaque = true
            for (i in 3 until px.size step 4) if (px[i].toInt() and 0xFF < 250) { opaque = false; break }
            // Compose draws premultiplied pixels; an atlas whose alpha is all but full is opaque, as it is encoded
            for (o in px.indices step 4) {
                val a = px[o + 3].toInt() and 0xFF
                if (opaque) px[o + 3] = -1
                else if (a < 255) for (c in o..o + 2) px[c] = (((px[c].toInt() and 0xFF) * a + 127) / 255).toByte()
            }
            runCatching {
                val bmp = Bitmap()
                bmp.installPixels(ImageInfo(layout.width, layout.height, ColorType.RGBA_8888, if (opaque) ColorAlphaType.OPAQUE else ColorAlphaType.PREMUL), px, layout.width * 4)
                bmp.setImmutable()
                bmp.asComposeImageBitmap()
            }.getOrNull()
        }
    }

    /** What [image] answers: the encoded picture and its type, or why there is none. */
    class Answer(val bytes: ByteArray?, val type: String, val why: String?, val buildMs: Long = 0, val hasAlpha: Boolean = false)

    /** The atlas [key] encoded (WebP with alpha, PNG when WebP loses the alpha), built on first ask. */
    fun image(key: String): Answer {
        synchronized(encoded) { encoded[key]?.let { return Answer(it.first, it.second, null) } }
        val layout = synchronized(layouts) { layouts[key] } ?: return Answer(null, "", "This atlas is not known (any more); ask for the scene again.")
        return synchronized(buildLock) {
            synchronized(encoded) { encoded[key]?.let { return@synchronized Answer(it.first, it.second, null) } }
            val t0 = System.nanoTime()
            val built = try { build(layout) } catch (e: Throwable) { null to (e.message ?: e.javaClass.simpleName) }
            val rgba = built.first ?: return@synchronized Answer(null, "", "The atlas could not be built (${built.second}).")
            val hasAlpha = run { var i = 3; var a = false; while (i < rgba.size) { if (rgba[i].toInt() and 0xFF < 250) { a = true; break }; i += 4 }; a }
            val enc = encode(rgba, layout.width, layout.height, hasAlpha) ?: return@synchronized Answer(null, "", "The atlas could not be encoded.")
            synchronized(encoded) {
                encoded[key] = enc; encodedBytes += enc.first.size
                val it = encoded.entries.iterator()
                while (encodedBytes > CACHE_BYTES && encoded.size > 1 && it.hasNext()) {
                    val e = it.next(); if (e.key == key) continue
                    encodedBytes -= e.value.first.size; it.remove()
                }
            }
            Answer(enc.first, enc.second, null, (System.nanoTime() - t0) / 1_000_000, hasAlpha)
        }
    }

    /** The atlas's pixels, RGBA unpremultiplied, or null and why. */
    private fun build(l: Layout): Pair<ByteArray?, String?> {
        val w = l.width; val h = l.height
        val out = ByteArray(w * h * 4)
        fun fill(c: Cell, argb: Int) {
            for (yy in c.y until min(h, c.y + c.h)) for (xx in c.x until min(w, c.x + c.w)) put(out, (yy * w + xx) * 4, argb)
        }
        fill(l.white, -1)
        for (c in l.cells.values) {
            val r = HangarDds.read(c.file!!, max(c.w, c.h))
            val px = r.px
            if (px == null) { fill(c, -1); continue }
            val o = c.ao?.let { HangarDds.read(it, max(c.w, c.h)) }?.takeIf { it.px != null }
            val cw = c.w - 2 * PAD; val ch = c.h - 2 * PAD
            for (yy in 0 until c.h) {
                val ty = (yy - PAD).coerceIn(0, ch - 1)
                val sy = (ty + 0.5f) / ch * r.height - 0.5f
                for (xx in 0 until c.w) {
                    val tx = (xx - PAD).coerceIn(0, cw - 1)
                    val sx = (tx + 0.5f) / cw * r.width - 0.5f
                    val ax = c.x + xx; val ay = c.y + yy
                    if (ax >= w || ay >= h) continue
                    var argb = bilinear(px, r.width, r.height, sx, sy)
                    if (o != null) {
                        val occ = (bilinear(o.px!!, o.width, o.height, (tx + 0.5f) / cw * o.width - 0.5f, (ty + 0.5f) / ch * o.height - 0.5f) ushr 16) and 0xFF
                        val rr = ((argb ushr 16) and 0xFF) * occ / 255; val gg = ((argb ushr 8) and 0xFF) * occ / 255; val bb = (argb and 0xFF) * occ / 255
                        argb = (argb and 0xFF000000.toInt()) or (rr shl 16) or (gg shl 8) or bb
                    }
                    put(out, (ay * w + ax) * 4, argb)
                }
            }
        }
        return out to null
    }

    private fun put(out: ByteArray, o: Int, argb: Int) {
        out[o] = (argb ushr 16).toByte(); out[o + 1] = (argb ushr 8).toByte(); out[o + 2] = argb.toByte(); out[o + 3] = (argb ushr 24).toByte()
    }

    private fun bilinear(px: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0f = floor(x); val y0f = floor(y)
        val fx = x - x0f; val fy = y - y0f
        val x0 = x0f.toInt().coerceIn(0, w - 1); val x1 = (x0f.toInt() + 1).coerceIn(0, w - 1)
        val y0 = y0f.toInt().coerceIn(0, h - 1); val y1 = (y0f.toInt() + 1).coerceIn(0, h - 1)
        val a = px[y0 * w + x0]; val b = px[y0 * w + x1]; val c = px[y1 * w + x0]; val d = px[y1 * w + x1]
        var res = 0
        for (s in 0..24 step 8) {
            val top = ((a ushr s) and 0xFF) * (1 - fx) + ((b ushr s) and 0xFF) * fx
            val bot = ((c ushr s) and 0xFF) * (1 - fx) + ((d ushr s) and 0xFF) * fx
            res = res or (((top * (1 - fy) + bot * fy) + 0.5f).toInt().coerceIn(0, 255) shl s)
        }
        return res
    }

    /** WebP q85 keeping the alpha (checked by decoding it again when there is any), else PNG. */
    private fun encode(rgba: ByteArray, w: Int, h: Int, hasAlpha: Boolean): Pair<ByteArray, String>? {
        val info = ImageInfo(w, h, ColorType.RGBA_8888, if (hasAlpha) ColorAlphaType.UNPREMUL else ColorAlphaType.OPAQUE)
        return try {
            Image.makeRaster(info, rgba, w * 4).use { img ->
                val webp = img.encodeToData(EncodedImageFormat.WEBP, 85)?.bytes
                if (webp != null && (!hasAlpha || alphaSurvives(webp, w, h))) webp to "image/webp"
                else img.encodeToData(EncodedImageFormat.PNG)?.bytes?.let { it to "image/png" }
            }
        } catch (_: Throwable) { null }
    }

    private fun alphaSurvives(encoded: ByteArray, w: Int, h: Int): Boolean = try {
        Image.makeFromEncoded(encoded).use { img ->
            val bmp = Bitmap()
            bmp.allocPixels(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL))
            img.readPixels(bmp, 0, 0)
            val b = bmp.readPixels() ?: return false
            bmp.close()
            var i = 3; var found = false
            while (i < b.size) { if (b[i].toInt() and 0xFF < 250) { found = true; break }; i += 4 }
            found
        }
    } catch (_: Throwable) { false }

    /** Pixels of an encoded atlas for the developer check (ARGB), or null. */
    fun decodeForCheck(encoded: ByteArray): Triple<IntArray, Int, Int>? = try {
        Image.makeFromEncoded(encoded).use { img ->
            val bmp = Bitmap()
            bmp.allocPixels(ImageInfo(img.width, img.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL))
            img.readPixels(bmp, 0, 0)
            val b = bmp.readPixels() ?: return null
            bmp.close()
            val px = IntArray(img.width * img.height) { i ->
                val o = i * 4
                ((b[o + 3].toInt() and 0xFF) shl 24) or ((b[o].toInt() and 0xFF) shl 16) or ((b[o + 1].toInt() and 0xFF) shl 8) or (b[o + 2].toInt() and 0xFF)
            }
            Triple(px, img.width, img.height)
        }
    } catch (_: Throwable) { null }
}
