package com.bmscompanion.bms2d.art

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A picture as ARGB (0xAARRGGBB), rows top first. */
class Pixels(val width: Int, val height: Int, val argb: IntArray = IntArray(width * height)) {
    operator fun get(x: Int, y: Int) = argb[y * width + x]
    operator fun set(x: Int, y: Int, v: Int) { argb[y * width + x] = v }
}

/** RGB555 (or the colour bits of ARGB1555) as opaque ARGB, each 5-bit channel spread over 8 bits. */
fun argbOf555(v: Int): Int {
    val r = (v shr 10) and 31; val g = (v shr 5) and 31; val b = v and 31
    return (0xFF shl 24) or (((r shl 3) or (r shr 2)) shl 16) or (((g shl 3) or (g shr 2)) shl 8) or ((b shl 3) or (b shr 2))
}

private fun le(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

/**
 * Falcon BMS's art bundles (`<name>.idx` + `<name>.rsc`, loaded by an `.irc` `[LOADRES]`). `.idx`: `u32 size` (bytes
 * after the 8-byte header), `u32 version`, then records — `u32 type`, `char[32] name`, and for type 100 (an image)
 * `u32 flags, u16 cx, u16 cy, u16 width, u16 height, u32 offset, u32 paletteSize, u32 paletteOffset`; 101 a sound
 * (16 more bytes), 102 flat data (8). `.rsc`: `u32 size, u32 version`, data; offsets count from byte 8. Flags bit 0 =
 * 8-bit indices into a palette of RGB555, bit 1 = RGB555 pixels; bit 30 is set on some images (meaning not yet read).
 * cx/cy are the image's hot spot (its centre as the scripts place it).
 */
object Bundle {
    class Entry(val name: String, val type: Int, val flags: Int, val cx: Int, val cy: Int, val width: Int, val height: Int,
                val offset: Long, val paletteSize: Int, val paletteOffset: Long) {
        val paletted get() = flags and 1 != 0
    }

    class Data(val idx: File, val rsc: File, val version: Int, val entries: List<Entry>) {
        val images get() = entries.filter { it.type == 100 }
        /**
         * One picture's pixels, read from its own bytes of the `.rsc` (never the whole file: a theater's map bundle is
         * hundreds of megabytes, and every theater's interface reads the bundles it loads).
         */
        fun pixels(e: Entry): Pixels {
            val px = Pixels(e.width, e.height)
            val n = e.width * e.height
            val raw = ByteArray(if (e.paletted) n else n * 2)
            var palRaw = ByteArray(0)
            java.io.RandomAccessFile(rsc, "r").use { f ->
                f.seek(8 + e.offset); f.readFully(raw)
                if (e.paletted) { palRaw = ByteArray(e.paletteSize * 2); f.seek(8 + e.paletteOffset); f.readFully(palRaw) }
            }
            val pal = if (e.paletted) IntArray(e.paletteSize) { (palRaw[it * 2].toInt() and 0xFF) or ((palRaw[it * 2 + 1].toInt() and 0xFF) shl 8) } else null
            for (i in 0 until n) {
                val v = if (pal != null) pal.getOrElse(raw[i].toInt() and 0xFF) { 0 } else (raw[i * 2].toInt() and 0xFF) or ((raw[i * 2 + 1].toInt() and 0xFF) shl 8)
                // pure magenta (RGB555 0x7C1F) is BMS's transparent colour in the bundles
                px.argb[i] = if (v and 0x7FFF == 0x7C1F) 0 else argbOf555(v)
            }
            return px
        }
    }

    /** A bundle from its `.idx` and the `.rsc` beside it, or [rscAt] (an original `.idx` kept in a backup reads its pictures from the install's `.rsc`, whose original bytes are kept at its start). */
    fun read(idx: File, rscAt: File? = null): Data? = runCatching {
        val rsc = rscAt ?: idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
        val bytes = idx.readBytes(); val b = le(bytes)
        val end = minOf(bytes.size, 8 + b.getInt(0))
        val out = ArrayList<Entry>(); var p = 8
        while (p + 36 <= end) {
            val type = b.getInt(p)
            val name = String(bytes, p + 4, 32, Charsets.ISO_8859_1).substringBefore('\u0000').trim()
            val q = p + 36
            when (type) {
                100 -> {
                    out += Entry(name, type, b.getInt(q), b.getShort(q + 4).toInt() and 0xFFFF, b.getShort(q + 6).toInt() and 0xFFFF,
                        b.getShort(q + 8).toInt() and 0xFFFF, b.getShort(q + 10).toInt() and 0xFFFF,
                        b.getInt(q + 12).toLong() and 0xFFFFFFFFL, b.getInt(q + 16), b.getInt(q + 20).toLong() and 0xFFFFFFFFL)
                    p = q + 24
                }
                101 -> { out += Entry(name, type, 0, 0, 0, 0, 0, 0, 0, 0); p = q + 16 }
                102 -> { out += Entry(name, type, 0, 0, 0, 0, 0, 0, 0, 0); p = q + 8 }
                else -> p = end
            }
        }
        Data(idx, rsc, b.getInt(4), out)
    }.getOrNull()
}

/** A 16-bit TGA as BMS's 2D art uses (type 2, ARGB1555, the alpha bit = shown); rows top first in the result. */
object Tga {
    /**
     * [bytes] (a 16-bit TGA as BMS's art uses) with each region's pixels written in: header, ID and orientation kept;
     * a pixel with alpha < 128 becomes transparent (alpha bit 0), every other opaque (alpha bit 1).
     */
    fun patch(bytes: ByteArray, regions: List<Pair<IntArray, Pixels>>): ByteArray {
        val out = bytes.copyOf(); val b = le(out)
        val idLen = out[0].toInt() and 0xFF
        val w = b.getShort(12).toInt() and 0xFFFF; val h = b.getShort(14).toInt() and 0xFFFF
        val desc = out[17].toInt() and 0xFF
        require(out[2].toInt() == 2 && (out[16].toInt() and 0xFF) == 16) { "not a 16-bit TGA" }
        val topFirst = desc and 0x20 != 0
        val base = 18 + idLen
        for ((r, px) in regions) {
            for (y in 0 until px.height) for (x in 0 until px.width) {
                val sx = r[0] + x; val sy = r[1] + y
                if (sx !in 0 until w || sy !in 0 until h) continue
                val row = if (topFirst) sy else h - 1 - sy
                val v = px[x, y]
                val c = if (v ushr 24 < 128) 0 else 0x8000 or (((v shr 19) and 31) shl 10) or (((v shr 11) and 31) shl 5) or ((v shr 3) and 31)
                b.putShort(base + (row * w + sx) * 2, c.toShort())
            }
        }
        return out
    }

    fun read(file: File): Pixels? = runCatching {
        val bytes = file.readBytes(); val b = le(bytes)
        val idLen = bytes[0].toInt() and 0xFF
        val type = bytes[2].toInt()
        val w = b.getShort(12).toInt() and 0xFFFF; val h = b.getShort(14).toInt() and 0xFFFF
        val bpp = bytes[16].toInt() and 0xFF; val desc = bytes[17].toInt() and 0xFF
        require(type == 2 && bpp == 16) { "type $type bpp $bpp" }
        val alphaBits = desc and 15
        val topFirst = desc and 0x20 != 0
        val px = Pixels(w, h); val base = 18 + idLen
        for (y in 0 until h) for (x in 0 until w) {
            val v = b.getShort(base + (y * w + x) * 2).toInt() and 0xFFFF
            val shown = alphaBits == 0 || v and 0x8000 != 0
            val c = argbOf555(v)
            px[x, if (topFirst) y else h - 1 - y] = if (shown) c else c and 0x00FFFFFF
        }
        px
    }.getOrNull()
}

/**
 * A `.bft` bitmap font (`C_Fontmgr::Setup`): `char name[32]; i32 height; u16 first; u16 last; i32 bytesPerRow;
 * i32 nChars; i32 nKern; i32 dataSize`, then nChars 4-byte glyph records, nKern 6-byte kerning records and the bitmaps:
 * every glyph `height` rows of `bytesPerRow` bytes, **one bit a pixel** (no grey levels, the leftmost pixel in bit 0), glyph i at i × height ×
 * bytesPerRow. A glyph record is four bytes `{?, width, before, after}` (before/after signed; byte 0 always 0 in the
 * shipped fonts) — the meaning of before/after is read from the shipped fonts, to be checked against the exe.
 */
class Bft(val name: String, val height: Int, val first: Int, val last: Int, val bytesPerRow: Int,
          val glyphs: List<IntArray>, val kern: ByteArray, val data: ByteArray) {
    fun bit(glyph: Int, x: Int, y: Int): Boolean {
        val o = glyph * height * bytesPerRow + y * bytesPerRow + (x shr 3)
        return o < data.size && (data[o].toInt() shr (x and 7)) and 1 != 0
    }

    companion object {
        fun read(file: File): Bft? = runCatching {
            val bytes = file.readBytes(); val b = le(bytes)
            val name = String(bytes, 0, 32, Charsets.ISO_8859_1).substringBefore('\u0000')
            val h = b.getInt(32); val first = b.getShort(36).toInt() and 0xFFFF; val last = b.getShort(38).toInt() and 0xFFFF
            val bpr = b.getInt(40); val n = b.getInt(44); val nk = b.getInt(48); val ds = b.getInt(52)
            val glyphs = List(n) { i -> IntArray(4) { k -> if (k == 0) bytes[56 + i * 4].toInt() and 0xFF else if (k == 1) bytes[56 + i * 4 + 1].toInt() and 0xFF else bytes[56 + i * 4 + k].toInt() } }
            val ko = 56 + n * 4
            Bft(name, h, first, last, bpr, glyphs, bytes.copyOfRange(ko, ko + nk * 6), bytes.copyOfRange(ko + nk * 6, ko + nk * 6 + ds))
        }.getOrNull()
    }
}

/** One `[TOKEN] args…` line of a `.scf`/`.irc` script, `#` comments dropped, quoted strings kept whole. */
data class ScriptLine(val token: String, val args: List<String>, val line: Int)

object Script {
    fun read(file: File): List<ScriptLine> = file.readLines(Charsets.ISO_8859_1).mapIndexedNotNull { i, raw ->
        val s = raw.substringBefore('#').trim()
        if (!s.startsWith("[")) null else {
            val tok = s.substring(0, s.indexOf(']').coerceAtLeast(1) + 1)
            val rest = s.substring(tok.length).trim()
            // values are separated by blanks or commas ("SINGLE_FLY_CTRL,C_TYPE_NORMAL 1740 5"); a quoted string is kept whole
            val args = Regex("\"[^\"]*\"|[^\\s,]+").findAll(rest).map { it.value.trim('"') }.toList()
            ScriptLine(tok.uppercase(), args, i + 1)
        }
    }
}
