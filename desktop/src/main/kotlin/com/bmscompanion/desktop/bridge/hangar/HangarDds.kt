package com.bmscompanion.desktop.bridge.hangar

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.max

/**
 * The colour pictures of Falcon BMS's models, read for the Hangar: a `.dds` with the legacy header (DXT1/3/5,
 * uncompressed 32/24-bit) or the DX10 one (BC1/2/3/7, RGBA8/BGRA8; BC7 as 4.38's PBR albedo textures are, `_SRGB`
 * taken as the display values it already is). BC4/BC5 (normal maps) and float formats are refused: the Hangar reads
 * albedo only.
 *
 * **Only the mip level asked for is read**: [read] picks the first level no larger than the target and reads just its
 * bytes from the file (a 4096 BC7 sheet read at 1024 is 1 MB of the file, not 22). A file with no level small enough is
 * decoded at its smallest and box-averaged down. Nothing here throws: [read] answers null with [Read.why].
 */
object HangarDds {
    enum class Format(val block: Int, val bytes: Int) {
        BC1(4, 8), BC2(4, 16), BC3(4, 16), BC7(4, 16), RGBA8(1, 4), BGRA8(1, 4), BGRX8(1, 4), MASKED(1, 0),
    }

    class Info(
        val width: Int, val height: Int, val levels: Int, val format: Format?, val dataOffset: Long, val why: String?,
        /** for [Format.MASKED]: bits per pixel and the R, G, B, A masks */
        val bpp: Int = 0, val masks: IntArray = IntArray(4),
    ) {
        fun levelWidth(l: Int) = max(1, width shr l)
        fun levelHeight(l: Int) = max(1, height shr l)
        fun levelBytes(l: Int): Long {
            val f = format ?: return 0
            val w = levelWidth(l); val h = levelHeight(l)
            return if (f.block == 4) max(1, (w + 3) / 4).toLong() * max(1, (h + 3) / 4) * f.bytes
            else w.toLong() * h * (if (f == Format.MASKED) bpp / 8 else f.bytes)
        }
        fun levelOffset(l: Int): Long { var o = dataOffset; for (i in 0 until l) o += levelBytes(i); return o }
    }

    /** A decoded picture: ARGB, [width] x [height]; or [why] it could not be. */
    class Read(val px: IntArray?, val width: Int, val height: Int, val why: String? = null)

    private fun u32(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

    /** The header of [file] (148 bytes at most are read). */
    fun info(file: File): Info = try {
        val head = ByteArray(148)
        val n = RandomAccessFile(file, "r").use { it.read(head) }
        header(head, n)
    } catch (e: Throwable) {
        Info(0, 0, 0, null, 0, "${file.name} could not be read (${e.message ?: e.javaClass.simpleName})")
    }

    fun header(h: ByteArray, n: Int): Info {
        fun bad(why: String) = Info(0, 0, 0, null, 0, why)
        if (n < 128 || h[0] != 'D'.code.toByte() || h[1] != 'D'.code.toByte() || h[2] != 'S'.code.toByte()) return bad("not a DDS picture")
        val height = u32(h, 12); val width = u32(h, 16)
        val levels = max(1, u32(h, 28))
        if (width !in 1..16384 || height !in 1..16384) return bad("a DDS picture of $width x $height")
        val pfFlags = u32(h, 80)
        val fourcc = String(h, 84, 4, Charsets.ISO_8859_1)
        if (pfFlags and 4 != 0) {
            if (fourcc == "DX10") {
                if (n < 148) return bad("a DX10 DDS header cut short")
                val dxgi = u32(h, 128)
                val f = when (dxgi) {
                    70, 71, 72 -> Format.BC1
                    73, 74, 75 -> Format.BC2
                    76, 77, 78 -> Format.BC3
                    97, 98, 99 -> Format.BC7
                    27, 28, 29 -> Format.RGBA8
                    87, 90, 91 -> Format.BGRA8
                    88, 92, 93 -> Format.BGRX8
                    else -> return bad("a DDS picture in DXGI format $dxgi (not a colour format the Hangar reads)")
                }
                return Info(width, height, levels, f, 148, null)
            }
            val f = when (fourcc) {
                "DXT1" -> Format.BC1
                "DXT2", "DXT3" -> Format.BC2
                "DXT4", "DXT5" -> Format.BC3
                else -> return bad("a DDS picture in ${fourcc.trim { it < ' ' }} (not a colour format the Hangar reads)")
            }
            return Info(width, height, levels, f, 128, null)
        }
        val bits = u32(h, 88)
        if (pfFlags and 0x40 == 0 || bits !in setOf(16, 24, 32)) return bad("an uncompressed DDS picture of $bits bits")
        val masks = intArrayOf(u32(h, 92), u32(h, 96), u32(h, 100), if (pfFlags and 1 != 0) u32(h, 104) else 0)
        return Info(width, height, levels, Format.MASKED, 128, null, bits, masks)
    }

    /** The level [read] would take for [target]: the first no larger than it, else the smallest there is. */
    fun levelFor(info: Info, target: Int): Int {
        var l = 0
        while (l < info.levels - 1 && max(info.levelWidth(l), info.levelHeight(l)) > target) l++
        return l
    }

    /**
     * [file] decoded at the first mip level whose larger side is at most [target] (box-averaged down when the file
     * has none that small). Only that level's bytes are read.
     */
    fun read(file: File, target: Int): Read {
        val info = info(file)
        val f = info.format ?: return Read(null, 0, 0, info.why ?: "${file.name}: unknown layout")
        val level = levelFor(info, target)
        val w = info.levelWidth(level); val h = info.levelHeight(level)
        val bytes = info.levelBytes(level)
        if (bytes > 96L shl 20) return Read(null, 0, 0, "${file.name} is too large to read ($w x $h)")
        val data = try {
            RandomAccessFile(file, "r").use { raf ->
                val off = info.levelOffset(level)
                if (off + bytes > raf.length()) return Read(null, 0, 0, "${file.name} ends before its level $level")
                ByteArray(bytes.toInt()).also { raf.seek(off); raf.readFully(it) }
            }
        } catch (e: Throwable) {
            return Read(null, 0, 0, "${file.name} could not be read (${e.message ?: e.javaClass.simpleName})")
        }
        var px = try { decode(data, info, f, w, h) } catch (e: Throwable) {
            return Read(null, 0, 0, "${file.name} could not be decoded (${e.message ?: e.javaClass.simpleName})")
        }
        var cw = w; var ch = h
        while (max(cw, ch) > target && cw > 1 && ch > 1) { px = half(px, cw, ch); cw /= 2; ch /= 2 }
        return Read(px, cw, ch)
    }

    /** One level's bytes as ARGB. */
    fun decode(data: ByteArray, info: Info, f: Format, w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        if (f.block == 4) {
            val bw = max(1, (w + 3) / 4); val bh = max(1, (h + 3) / 4)
            val block = IntArray(16)
            for (by in 0 until bh) for (bx in 0 until bw) {
                val o = (by * bw + bx) * f.bytes
                when (f) {
                    Format.BC1 -> colour(data, o, block, true)
                    Format.BC2 -> { colour(data, o + 8, block, false); alphaBc2(data, o, block) }
                    Format.BC3 -> { colour(data, o + 8, block, false); alphaBc3(data, o, block) }
                    Format.BC7 -> Bc7.decode(data, o, block)
                    else -> Unit
                }
                for (y in 0 until 4) {
                    val py = by * 4 + y
                    if (py >= h) break
                    for (x in 0 until 4) {
                        val qx = bx * 4 + x
                        if (qx < w) out[py * w + qx] = block[y * 4 + x]
                    }
                }
            }
            return out
        }
        when (f) {
            Format.RGBA8 -> for (i in 0 until w * h) {
                val o = i * 4
                out[i] = ((data[o + 3].toInt() and 0xFF) shl 24) or ((data[o].toInt() and 0xFF) shl 16) or ((data[o + 1].toInt() and 0xFF) shl 8) or (data[o + 2].toInt() and 0xFF)
            }
            Format.BGRA8, Format.BGRX8 -> for (i in 0 until w * h) {
                val o = i * 4
                val a = if (f == Format.BGRX8) 0xFF else data[o + 3].toInt() and 0xFF
                out[i] = (a shl 24) or ((data[o + 2].toInt() and 0xFF) shl 16) or ((data[o + 1].toInt() and 0xFF) shl 8) or (data[o].toInt() and 0xFF)
            }
            Format.MASKED -> {
                val bpp = info.bpp / 8
                fun channel(v: Int, m: Int): Int {
                    if (m == 0) return -1
                    val shift = Integer.numberOfTrailingZeros(m)
                    val top = (m ushr shift)
                    return ((v and m) ushr shift) * 255 / top
                }
                for (i in 0 until w * h) {
                    val o = i * bpp
                    var v = 0
                    for (k in 0 until bpp) v = v or ((data[o + k].toInt() and 0xFF) shl (8 * k))
                    val r = channel(v, info.masks[0]).coerceAtLeast(0)
                    val g = channel(v, info.masks[1]).coerceAtLeast(0)
                    val b = channel(v, info.masks[2]).coerceAtLeast(0)
                    val a = channel(v, info.masks[3]).let { if (it < 0) 255 else it }
                    out[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            else -> Unit
        }
        return out
    }

    private fun rgb565(c: Int): Int {
        val r = (c ushr 11) and 31; val g = (c ushr 5) and 63; val b = c and 31
        return ((r shl 3) or (r ushr 2) shl 16) or ((g shl 2) or (g ushr 4) shl 8) or ((b shl 3) or (b ushr 2))
    }

    private fun mix(a: Int, b: Int, wa: Int, wb: Int): Int {
        val d = wa + wb
        val r = (((a ushr 16) and 0xFF) * wa + ((b ushr 16) and 0xFF) * wb) / d
        val g = (((a ushr 8) and 0xFF) * wa + ((b ushr 8) and 0xFF) * wb) / d
        val bl = ((a and 0xFF) * wa + (b and 0xFF) * wb) / d
        return (r shl 16) or (g shl 8) or bl
    }

    /** A DXT colour block: four colours, or (DXT1 with c0 <= c1) three and transparent black. */
    private fun colour(b: ByteArray, o: Int, out: IntArray, dxt1: Boolean) {
        val c0 = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
        val c1 = (b[o + 2].toInt() and 0xFF) or ((b[o + 3].toInt() and 0xFF) shl 8)
        val p0 = rgb565(c0); val p1 = rgb565(c1)
        val pal = IntArray(4)
        pal[0] = p0 or (0xFF shl 24); pal[1] = p1 or (0xFF shl 24)
        if (c0 > c1 || !dxt1) {
            pal[2] = mix(p0, p1, 2, 1) or (0xFF shl 24); pal[3] = mix(p0, p1, 1, 2) or (0xFF shl 24)
        } else {
            pal[2] = mix(p0, p1, 1, 1) or (0xFF shl 24); pal[3] = 0
        }
        val bits = u32(b, o + 4)
        for (i in 0 until 16) out[i] = pal[(bits ushr (2 * i)) and 3]
    }

    private fun alphaBc2(b: ByteArray, o: Int, out: IntArray) {
        for (i in 0 until 16) {
            val v = ((b[o + i / 2].toInt() and 0xFF) ushr (4 * (i and 1))) and 15
            out[i] = (out[i] and 0xFFFFFF) or ((v * 17) shl 24)
        }
    }

    private fun alphaBc3(b: ByteArray, o: Int, out: IntArray) {
        val a0 = b[o].toInt() and 0xFF; val a1 = b[o + 1].toInt() and 0xFF
        val pal = IntArray(8)
        pal[0] = a0; pal[1] = a1
        if (a0 > a1) for (i in 1..6) pal[i + 1] = ((7 - i) * a0 + i * a1) / 7
        else { for (i in 1..4) pal[i + 1] = ((5 - i) * a0 + i * a1) / 5; pal[6] = 0; pal[7] = 255 }
        var bits = 0L
        for (k in 0 until 6) bits = bits or ((b[o + 2 + k].toLong() and 0xFF) shl (8 * k))
        for (i in 0 until 16) out[i] = (out[i] and 0xFFFFFF) or (pal[((bits ushr (3 * i)) and 7).toInt()] shl 24)
    }

    /** A picture at half its size, each pixel the mean of four (alpha included). */
    fun half(px: IntArray, w: Int, h: Int): IntArray {
        val ow = max(1, w / 2); val oh = max(1, h / 2)
        val out = IntArray(ow * oh)
        for (y in 0 until oh) for (x in 0 until ow) {
            val x0 = minOf(2 * x, w - 1); val x1 = minOf(2 * x + 1, w - 1)
            val y0 = minOf(2 * y, h - 1); val y1 = minOf(2 * y + 1, h - 1)
            val a = px[y0 * w + x0]; val b = px[y0 * w + x1]; val c = px[y1 * w + x0]; val d = px[y1 * w + x1]
            var v = 0
            for (s in intArrayOf(0, 8, 16, 24)) {
                val ch = (((a ushr s) and 0xFF) + ((b ushr s) and 0xFF) + ((c ushr s) and 0xFF) + ((d ushr s) and 0xFF) + 2) / 4
                v = v or (ch shl s)
            }
            out[y * ow + x] = v
        }
        return out
    }
}
