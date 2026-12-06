package com.bmscompanion.bms2d.art

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** An ARGB pixel as BMS's RGB555; a transparent pixel (alpha < 128) becomes the transparent magenta 0x7C1F. */
/** BMS draws magenta as transparent only in a picture flagged so (`_RSC_USECOLORKEY_`; 8,739 of its own pictures with magenta carry it). */
const val USE_COLOR_KEY = 0x40000000

/** The flags of a direct RGB555 picture of [px], from [old] (the picture it replaces, 0 for a new one): the colour key exactly when it has a transparent pixel. */
fun flagsFor(px: Pixels, old: Int): Int {
    val clear = px.argb.any { it ushr 24 < 128 }
    return ((old and 1.inv() and USE_COLOR_KEY.inv()) or 2) or (if (clear) USE_COLOR_KEY else 0)
}

fun rgb555(argb: Int): Int {
    if (argb ushr 24 < 128) return 0x7C1F
    val v = (((argb shr 19) and 31) shl 10) or (((argb shr 11) and 31) shl 5) or ((argb shr 3) and 31)
    return if (v == 0x7C1F) 0x7C1E else v   // an opaque pixel must never read as transparent
}

/**
 * A picture held as it will be written (RGB555, 0x7C1F transparent) in a temporary file ([Spill]) until the bundle is
 * written: applying to every theater makes over 700 million pixels, far more than the program's memory.
 */
class Packed private constructor(val width: Int, val height: Int, private val at: Long) {
    fun unpack(): Pixels {
        val n = width * height; val b = Spill.read(at, n * 2)
        return Pixels(width, height, IntArray(n) { val v = (b[it * 2].toInt() and 0xFF) or ((b[it * 2 + 1].toInt() and 0xFF) shl 8); if (v == 0x7C1F) 0 else argbOf555(v) })
    }
    companion object {
        fun of(p: Pixels): Packed {
            val b = ByteArray(p.argb.size * 2)
            for (i in p.argb.indices) { val v = rgb555(p.argb[i]); b[i * 2] = v.toByte(); b[i * 2 + 1] = (v shr 8).toByte() }
            return Packed(p.width, p.height, Spill.write(b))
        }
    }
}

/** The temporary file [Packed] pictures wait in; emptied at the start of each apply or preview, deleted when the program ends. */
object Spill {
    private var file: java.io.RandomAccessFile? = null
    private var path: File? = null
    // (deleteOnExit alone never worked: Windows will not delete a file still open, and this one stays open to the end —
    // every run up to 0.7.2 left its file behind, hundreds of megabytes to a few gigabytes each)
    init { Runtime.getRuntime().addShutdownHook(Thread { release() }) }

    @Synchronized private fun f(): java.io.RandomAccessFile = file ?: run {
        sweep()
        val p = File.createTempFile(PREFIX, ".tmp").also { it.deleteOnExit() }
        path = p; java.io.RandomAccessFile(p, "rw").also { file = it }
    }
    @Synchronized fun write(b: ByteArray): Long { val r = f(); val at = r.length(); r.seek(at); r.write(b); return at }
    @Synchronized fun read(at: Long, n: Int): ByteArray { val r = f(); val b = ByteArray(n); r.seek(at); r.readFully(b); return b }
    /** Empties the file (every [Packed] made before is gone). */
    @Synchronized fun reset() { file?.setLength(0) }
    /** Closes and deletes the file (every [Packed] made before is gone); the next write makes a new one. */
    @Synchronized fun release() {
        runCatching { file?.close() }; file = null
        path?.let { runCatching { it.delete() } }; path = null
    }
    /** Earlier runs' files left in the temp folder: deleted (one another program still holds open is refused by Windows and kept). */
    private fun sweep() {
        val dir = File(System.getProperty("java.io.tmpdir"))
        dir.listFiles { f -> f.isFile && f.name.startsWith(PREFIX) && f.name.endsWith(".tmp") }?.forEach { runCatching { it.delete() } }
    }
    private const val PREFIX = "bms2d-pictures-"
}

/** Pictures by name, held [Packed] (a whole apply keeps every restyled picture of every folder until it writes). */
class PixelMap : AbstractMutableMap<String, Pixels>() {
    private val m = LinkedHashMap<String, Packed>()
    override val size get() = m.size
    override fun containsKey(key: String) = m.containsKey(key)
    override fun get(key: String): Pixels? = m[key]?.unpack()
    override fun put(key: String, value: Pixels): Pixels? { m[key] = Packed.of(value); return null }
    override fun remove(key: String): Pixels? = m.remove(key)?.unpack()
    override val entries: MutableSet<MutableMap.MutableEntry<String, Pixels>>
        get() = m.entries.mapTo(LinkedHashSet()) { java.util.AbstractMap.SimpleEntry(it.key, it.value.unpack()) }
}

/** New pictures by name, their pixels held [Packed]. */
class NewImageMap : AbstractMutableMap<String, BundleWriter.NewImage>() {
    private class Held(val name: String, val px: Packed, val cx: Int, val cy: Int)
    private val m = LinkedHashMap<String, Held>()
    override val size get() = m.size
    override fun containsKey(key: String) = m.containsKey(key)
    override fun get(key: String): BundleWriter.NewImage? = m[key]?.let { BundleWriter.NewImage(it.name, it.px.unpack(), it.cx, it.cy) }
    override fun put(key: String, value: BundleWriter.NewImage): BundleWriter.NewImage? { m[key] = Held(value.name, Packed.of(value.pixels), value.cx, value.cy); return null }
    override fun remove(key: String): BundleWriter.NewImage? = get(key).also { m.remove(key) }
    override val entries: MutableSet<MutableMap.MutableEntry<String, BundleWriter.NewImage>>
        get() = m.keys.mapTo(LinkedHashSet()) { java.util.AbstractMap.SimpleEntry(it, get(it)!!) }
}

/**
 * Writes a bundle with some pictures replaced and some added, **keeping every original entry as stored**: the `.rsc`
 * is copied whole and the new pixels are appended after it; a replaced entry's record gets the new offset, size and
 * `flags` = direct RGB555 (bit 1; bit 0 cleared, the higher bits kept; its palette fields are left as they were and
 * are not read for a direct picture); an added picture is a new type-100 record at the end of the `.idx`. Both
 * headers' size fields are updated. Sounds and flat data are untouched byte for byte.
 */
object BundleWriter {
    class NewImage(val name: String, val pixels: Pixels, val cx: Int = 0, val cy: Int = 0)

    /**
     * A bundle's new index and the data to add after its original `.rsc` bytes. The original bytes are kept as the new
     * `.rsc`'s start (only its header's size field changes, see [writeRsc]); pictures and palettes go after them.
     * [origLen] = the original `.rsc`'s length. Pictures named in [addIn] that the bundle already has replace those.
     * [palettes]: a paletted picture's new palette (RGB555 values), for a recolour that leaves its pixels as they are.
     */
    class Built(val idx: ByteArray, val tail: ByteArray, val origLen: Long, val indexed: List<Indexed> = emptyList())

    /**
     * New 8-bit pixels for a paletted picture of the same size (the 2D map drawn anew): [bytes] of them, written by
     * [write] straight into the new `.rsc` after everything else, so a 268 MB map is never held in memory.
     */
    class Indexed(val bytes: Long, val write: (java.io.OutputStream) -> Unit)

    fun plan(src: Bundle.Data, replaceIn: Map<String, Pixels>, addIn: List<NewImage>, origLen: Long, palettes: Map<String, IntArray> = emptyMap(),
             indexedIn: Map<String, Indexed> = emptyMap()): Built {
        val have = src.entries.map { it.name.uppercase() }.toSet()
        val replace = replaceIn + addIn.filter { it.name.uppercase() in have }.associate { it.name to it.pixels }
        val add = addIn.filter { it.name.uppercase() !in have }.distinctBy { it.name.uppercase() }
        val idx = src.idx.readBytes().copyOf()
        val tail = ByteArrayOutputStream()
        fun at(): Int = (origLen - 8 + tail.size()).toInt()
        fun appendPixels(p: Pixels): Int {
            val o = at()
            val bb = ByteBuffer.allocate(p.width * p.height * 2).order(ByteOrder.LITTLE_ENDIAN)
            p.argb.forEach { bb.putShort(rgb555(it).toShort()) }
            tail.write(bb.array()); return o
        }
        fun appendPalette(pal: IntArray): Int {
            val o = at()
            val bb = ByteBuffer.allocate(pal.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            pal.forEach { bb.putShort(it.toShort()) }
            tail.write(bb.array()); return o
        }
        val b = ByteBuffer.wrap(idx).order(ByteOrder.LITTLE_ENDIAN)
        val end = minOf(idx.size, 8 + b.getInt(0))
        val left = replace.mapKeys { it.key.uppercase() }.toMutableMap()
        val palLeft = palettes.mapKeys { it.key.uppercase() }.toMutableMap()
        val idxLeft = indexedIn.mapKeys { it.key.uppercase() }.toMutableMap()
        val pending = ArrayList<Pair<Int, Indexed>>() // (record's field place, its new pixels)
        var p = 8
        while (p + 36 <= end) {
            val type = b.getInt(p)
            val name = String(idx, p + 4, 32, Charsets.ISO_8859_1).substringBefore('\u0000').trim().uppercase()
            val q = p + 36
            when (type) {
                100 -> {
                    left.remove(name)?.let { px ->
                        b.putInt(q, flagsFor(px, b.getInt(q)))
                        b.putShort(q + 8, px.width.toShort()); b.putShort(q + 10, px.height.toShort())
                        b.putInt(q + 12, appendPixels(px))
                    }
                    palLeft.remove(name)?.let { pal -> if (b.getInt(q) and 1 != 0) b.putInt(q + 20, appendPalette(pal)) }
                    idxLeft.remove(name)?.let { ix ->
                        require(b.getInt(q) and 1 != 0) { "$name is not paletted" }
                        require(ix.bytes == (b.getShort(q + 8).toLong() and 0xFFFF) * (b.getShort(q + 10).toLong() and 0xFFFF)) { "$name: new pixels of another size" }
                        pending += (q + 12) to ix
                    }
                    p = q + 24
                }
                101 -> p = q + 16
                102 -> p = q + 8
                else -> p = end
            }
        }
        require(left.isEmpty()) { "not in ${src.idx.name}: ${left.keys}" }
        val extra = ByteArrayOutputStream()
        for (n in add) {
            val r = ByteBuffer.allocate(60).order(ByteOrder.LITTLE_ENDIAN)
            r.putInt(100)
            val nb = n.name.toByteArray(Charsets.ISO_8859_1); require(nb.size < 32) { "name too long: ${n.name}" }
            r.put(nb); repeat(32 - nb.size) { r.put(0) }
            r.putInt(flagsFor(n.pixels, 0)); r.putShort(n.cx.toShort()); r.putShort(n.cy.toShort())
            r.putShort(n.pixels.width.toShort()); r.putShort(n.pixels.height.toShort())
            r.putInt(appendPixels(n.pixels)); r.putInt(0); r.putInt(0)
            extra.write(r.array())
        }
        require(idxLeft.isEmpty()) { "not in ${src.idx.name}: ${idxLeft.keys}" }
        // the new 8-bit pixels go after everything else, in order
        var at = origLen - 8 + tail.size()
        for ((field, ix) in pending) { require(at + ix.bytes < Int.MAX_VALUE) { "bundle too large" }; b.putInt(field, at.toInt()); at += ix.bytes }
        val newIdx = ByteArrayOutputStream().apply { write(idx, 0, end); write(extra.toByteArray()); if (end < idx.size) write(idx, end, idx.size - end) }.toByteArray()
        ByteBuffer.wrap(newIdx).order(ByteOrder.LITTLE_ENDIAN).putInt(0, end - 8 + extra.size())
        return Built(newIdx, tail.toByteArray(), origLen, pending.map { it.second })
    }

    /**
     * Writes the new `.rsc` to [out] without holding it in memory: [origLen] bytes of [current] (whose start is the
     * original's), the original header [head] with the new size, then [b]'s tail.
     */
    fun writeRsc(current: File, head: ByteArray, b: Built, out: File) {
        out.outputStream().buffered(1 shl 20).use { os ->
            current.inputStream().buffered(1 shl 20).use { inp ->
                var left = b.origLen; val buf = ByteArray(1 shl 20)
                while (left > 0) { val n = inp.read(buf, 0, minOf(buf.size.toLong(), left).toInt()); if (n < 0) error("${current.name} is shorter than its original"); os.write(buf, 0, n); left -= n }
            }
            os.write(b.tail)
            for (ix in b.indexed) {
                var n = 0L
                val counting = object : java.io.OutputStream() {
                    override fun write(v: Int) { os.write(v); n++ }
                    override fun write(buf: ByteArray, off: Int, len: Int) { os.write(buf, off, len); n += len }
                }
                ix.write(counting)
                require(n == ix.bytes) { "new pixels: $n bytes written of ${ix.bytes}" }
            }
        }
        java.io.RandomAccessFile(out, "rw").use { r ->
            val h = head.copyOf(8)
            ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN).putInt(0, (b.origLen + b.tail.size + b.indexed.sumOf { it.bytes } - 8).toInt())
            r.seek(0); r.write(h)
        }
    }

    /** Both files in memory (small bundles, previews, tests): the original `.rsc` is [src]'s file. */
    fun build(src: Bundle.Data, replaceIn: Map<String, Pixels>, addIn: List<NewImage>): Pair<ByteArray, ByteArray> {
        val rsc = src.rsc.readBytes()
        val b = plan(src, replaceIn, addIn, rsc.size.toLong())
        val out = rsc + b.tail
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(0, out.size - 8)
        return b.idx to out
    }

    fun write(src: Bundle.Data, replace: Map<String, Pixels>, add: List<NewImage>, outIdx: File, outRsc: File) {
        val (i, r) = build(src, replace, add)
        outIdx.parentFile.mkdirs(); outIdx.writeBytes(i); outRsc.writeBytes(r)
    }
}

/**
 * A `.bft` written in BMS's layout (see [Bft]): name, height, first/last character, bytes a row, glyph records
 * `{0, width, before, after}`, no kerning, 1-bit rows with the leftmost pixel in bit 0.
 */
object BftWriter {
    class Glyph(val width: Int, val before: Int, val after: Int, val rows: Array<BooleanArray>)

    fun write(file: File, name: String, height: Int, first: Int, last: Int, glyphs: List<Glyph>) {
        file.parentFile.mkdirs(); file.writeBytes(build(name, height, first, last, glyphs))
    }

    fun build(name: String, height: Int, first: Int, last: Int, glyphs: List<Glyph>): ByteArray {
        val bpr = ((glyphs.maxOf { it.rows.firstOrNull()?.size ?: 0 } + 7) / 8).coerceAtLeast(1)
        val data = ByteArray(glyphs.size * height * bpr)
        glyphs.forEachIndexed { gi, g ->
            for (y in 0 until height) { val row = g.rows.getOrNull(y) ?: continue
                for (x in row.indices) if (row[x]) { val o = gi * height * bpr + y * bpr + (x shr 3); data[o] = (data[o].toInt() or (1 shl (x and 7))).toByte() } }
        }
        val bb = ByteBuffer.allocate(56 + glyphs.size * 4 + data.size).order(ByteOrder.LITTLE_ENDIAN)
        val nb = name.toByteArray(Charsets.ISO_8859_1).take(31).toByteArray()
        bb.put(nb); repeat(32 - nb.size) { bb.put(0) }
        bb.putInt(height); bb.putShort(first.toShort()); bb.putShort(last.toShort())
        bb.putInt(bpr); bb.putInt(glyphs.size); bb.putInt(0); bb.putInt(data.size)
        glyphs.forEach { g -> bb.put(0); bb.put(g.width.toByte()); bb.put(g.before.toByte()); bb.put(g.after.toByte()) }
        bb.put(data)
        return bb.array()
    }
}
