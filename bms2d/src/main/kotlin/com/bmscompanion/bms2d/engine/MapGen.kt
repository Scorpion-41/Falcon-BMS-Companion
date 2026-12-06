package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Draw
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.terrain.Geo
import com.bmscompanion.bms2d.terrain.MapOverlay
import com.bmscompanion.bms2d.terrain.MapTiles
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Surface
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.max
import kotlin.math.min

/**
 * The 2D campaign map drawn anew from the theater's own terrain, on the pilot's PC, the way BMS Companion draws its
 * maps.
 *
 * BMS's map is one picture, `BIG_MAP_ID`: 16,384² (or 4,096²) pixels of 8 bits over a palette, covering the campaign
 * square north up and linearly — the frame BMS Companion's map tiles are drawn in (level z = 512 · 2^z px across), so a
 * tile at the map's own level is exactly a block of its pixels ([MapTiles], copied from BMS Companion).
 *
 * Nothing of BMS's own picture is kept (its airspace, airways, grid and chart names made the map busy): the ground is
 * one of BMS Companion's styles, with BMS Companion's landmarks over it ([MapOverlay]: borders, provinces, towns and
 * names). The palette is the ground's colours (median cut of an overview, ordered-dithered) and the landmarks' inks
 * (median cut of the pixels they cover, not dithered). BMS draws its units, objectives and routes over it as always.
 * Read only from BMS's files; written only through [MapPart] into the map's bundle.
 */
object MapGen {
    // the 2D map is drawn at full detail and mostly seen zoomed out: contours as a 100 m a pixel map spaces them
    init { MapTiles.contourMetres = 100.0 }

    /** id to (name, the map tiles' style): four of BMS Companion's map styles (its Chart left out: too like Topographic on the 2D map). */
    val KINDS: LinkedHashMap<String, Pair<String, String>> = linkedMapOf(
        "gen-relief" to ("Relief" to "relief"),
        "gen-topo" to ("Topographic" to "topo"),
        "gen-dark" to ("Dark" to "dark"),
        "gen-satellite" to ("Satellite" to "satellite"),
    )

    /** A light map (dark inks over it), as BMS Companion's `MapLook.isLight`. */
    fun light(kind: String) = kind == "gen-chart" || kind == "gen-topo"

    /** The terrain (a [MapTiles.SOURCES] id) a folder's theaters are flown on; null when none of the known ones. */
    fun terrainOf(install: Install, root: File?): String? {
        val dir = install.theatersOf(root).firstNotNullOfOrNull { it.terrain } ?: return null
        val rel = runCatching { dir.canonicalFile.relativeTo(install.root.canonicalFile).path }.getOrNull()?.replace(File.separatorChar, '/') ?: return null
        return MapTiles.SOURCES.entries.firstOrNull { it.value.equals(rel, ignoreCase = true) }?.key
    }

    /**
     * Where the terrain files are read: the install itself; a developer check on a copy of a BMS folder without its
     * terrain (gigabytes) names the real install in BMS2D_TERRAIN_ROOT, read only — the map is still written into the copy.
     */
    fun terrainRoot(install: Install): File = System.getenv("BMS2D_TERRAIN_ROOT")?.let(::File)?.takeIf { it.isDirectory } ?: install.root

    private val availableCache = HashMap<String, List<String>>()

    /** The kinds a folder's terrain can be drawn in (none when its theaters fly a terrain not known here). */
    fun available(install: Install, root: File?): List<String> {
        val id = terrainOf(install, root) ?: return emptyList()
        val key = terrainRoot(install).path + "|" + id
        synchronized(availableCache) { availableCache[key]?.let { return it } }
        MapTiles.rootOverride = terrainRoot(install)
        val t = MapTiles.terrain(id) ?: return emptyList()
        val out = ArrayList<String>()
        for ((k, v) in KINDS) {
            val ok = when (v.second) {
                "satellite" -> runCatching { MapTiles.argb(t, "satellite", 0, 0, 0, 64) != null }.getOrDefault(false)
                else -> t.heightFile?.isFile == true && t.n > 0
            }
            if (ok) out += k
        }
        synchronized(availableCache) { availableCache[key] = out }
        return out
    }

    /**
     * The ground toned for the 2D map, where BMS's symbols go over it: a little less colour (85 %) and a little darker
     * (light maps 8 %, relief 5 %), BMS Companion's colours otherwise.
     */
    fun calm(c: Int, kind: String): Int {
        val r = (c shr 16 and 255) / 255f; val g = (c shr 8 and 255) / 255f; val b = (c and 255) / 255f
        val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val dim = when (kind) { "gen-chart", "gen-topo" -> 0.92f; "gen-relief" -> 0.95f; else -> 1f }
        fun ch(v: Float) = (((l + (v - l) * 0.85f) * dim).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** A map ready to write: its new palette and the pixels, written in rows by [write]. */
    class Made(val palette: IntArray, val bytes: Long, val write: (OutputStream) -> Unit)

    /** Everything a map of one kind needs before its pixels: the terrain, the landmarks, the palette and its lookups. */
    class Prepared(val t: MapTiles.Terrain, val kind: String, val style: String, val z: Int, val size: Int, val palette: IntArray,
                   private val groundLut: IntArray, private val fullLut: IntArray, val overlay: MapOverlay?, val sea: Int) {
        /** The tile's ground (ARGB), toned. */
        fun ground(r: Int, c: Int): IntArray {
            val px = seaOver(t, z, r, c, MapTiles.TILE, MapTiles.argb(t, style, z, r, c, MapTiles.TILE) ?: error("a tile of the map could not be drawn"), sea)
            for (i in px.indices) px[i] = calm(px[i], kind)
            return px
        }

        /** The tile as drawn (ARGB) and how much of each pixel the landmarks cover (0-255; null where they cover none). */
        fun drawn(r: Int, c: Int): Pair<IntArray, ByteArray?> {
            val px = ground(r, c)
            val ov = overlay ?: return px to null
            val T = MapTiles.TILE; val x0 = c * T; val y0 = r * T
            if (!ov.any(x0, y0, T, T)) return px to null
            val surf = Surface.makeRasterN32Premul(T, T)
            val clear = Surface.makeRasterN32Premul(T, T)
            try {
                surf.canvas.drawImage(Draw.image(Pixels(T, T, px)), 0f, 0f)
                for (cv in listOf(surf.canvas, clear.canvas)) { cv.save(); cv.translate(-x0.toFloat(), -y0.toFloat()); ov.draw(cv, x0, y0, T, T); cv.restore() }
                val out = read(surf, T); val cov = read(clear, T)
                val a = ByteArray(T * T) { (cov[it] ushr 24).toByte() }
                for (i in out.indices) out[i] = out[i] or (0xFF shl 24)
                return out to a
            } finally { surf.close(); clear.close() }
        }

        private fun read(s: Surface, n: Int): IntArray {
            val bmp = Bitmap(); bmp.allocN32Pixels(n, n, false)
            s.makeImageSnapshot().readPixels(bmp, 0, 0)
            val bb = ByteBuffer.wrap(bmp.readPixels()!!).order(ByteOrder.LITTLE_ENDIAN)
            return IntArray(n * n) { bb.getInt(it * 4) }
        }

        /** The tile's palette indices: the ground dithered over its colours, the landmarks the nearest of all. */
        fun tile(r: Int, c: Int): ByteArray {
            val (px, cov) = drawn(r, c)
            val T = MapTiles.TILE
            val out = ByteArray(T * T)
            for (y in 0 until T) for (x in 0 until T) {
                val i = y * T + x; val v = px[i]
                out[i] = (if (cov != null && (cov[i].toInt() and 0xFF) > 12) fullLut[key(v, 0f)]
                    else groundLut[key(v, (BAYER[((r * T + y) and 3) * 4 + ((c * T + x) and 3)] - 7.5f) * 0.55f)]).toByte()
            }
            return out
        }

        private fun key(v: Int, d: Float): Int {
            fun ch(s: Int) = (((v shr s and 255) + d).toInt().coerceIn(0, 255)) shr 3
            return (ch(16) shl 10) or (ch(8) shl 5) or ch(0)
        }
    }

    /**
     * The satellite map's sea painted one colour [sea] (0 = left as drawn): BMS's photo cells over the sea differ in
     * brightness and read as a checkerboard on the 2D map. The coast blends by how wet each pixel is.
     */
    private fun seaOver(t: MapTiles.Terrain, z: Int, r: Int, c: Int, size: Int, px: IntArray, sea: Int): IntArray {
        if (sea == 0) return px
        val wet = MapTiles.wet(t, z, r, c, size) ?: return px
        for (i in px.indices) { val k = wet[i]; if (k > 0f) px[i] = mix(px[i], sea, (k * 2f).coerceAtMost(1f)) }
        return px
    }

    private fun mix(a: Int, b: Int, k: Float): Int {
        fun ch(s: Int) = ((a shr s and 255) + ((b shr s and 255) - (a shr s and 255)) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Prepares the map of [kind] for terrain [id], [size]² pixels, a palette of [paletteSize] colours. */
    fun prepare(install: Install, id: String, kind: String, size: Int, paletteSize: Int = 256, landmarks: Boolean = true): Prepared {
        MapTiles.rootOverride = terrainRoot(install)
        val t = MapTiles.terrain(id) ?: error("the terrain of $id was not found")
        val style = KINDS[kind]?.second ?: error("unknown map kind $kind")
        val z = Integer.numberOfTrailingZeros(size / MapTiles.TILE)
        require(size == MapTiles.TILE shl z) { "a map of $size px is not a level of the tiles" }
        val overlay = if (!landmarks) null else Geo.load(id)?.let { MapOverlay(it, t.sizeFt, size, light(kind), kind == "gen-satellite") }
        // the satellite's sea: the mean of the open water in the overview
        val sea = if (kind != "gen-satellite") 0 else run {
            var n = 0L; var rs = 0L; var gs = 0L; var bs = 0L
            for (r in 0..1) for (c in 0..1) {
                val px = MapTiles.argb(t, style, 1, r, c, 512) ?: continue
                val wet = MapTiles.wet(t, 1, r, c, 512) ?: continue
                for (i in px.indices) if (wet[i] >= 0.99f) { n++; rs += px[i] shr 16 and 255; gs += px[i] shr 8 and 255; bs += px[i] and 255 }
            }
            if (n == 0L) 0 else (0xFF shl 24) or ((rs / n).toInt() shl 16) or ((gs / n).toInt() shl 8) or (bs / n).toInt()
        }
        // the ground's colours, from an overview of the whole map (1,024 px), toned
        val sample = IntArray(1024 * 1024)
        for (r in 0..1) for (c in 0..1) {
            val px = seaOver(t, 1, r, c, 512, MapTiles.argb(t, style, 1, r, c, 512) ?: error("the terrain files could not be read"), sea)
            for (y in 0 until 512) for (x in 0 until 512) sample[(r * 512 + y) * 1024 + c * 512 + x] = calm(px[y * 512 + x], kind)
        }
        val inkCount = if (overlay == null) 0 else 40
        val ground = medianCut(sample, paletteSize - inkCount)
        // the landmarks' inks: the pixels they cover on the tiles that hold the most of them
        val inks = if (overlay == null) IntArray(0) else run {
            val probe = Prepared(t, kind, style, z, size, IntArray(0), IntArray(0), IntArray(0), overlay, sea)
            val n = size / MapTiles.TILE
            val picks = (0 until n * n).map { it / n to it % n }.filter { (r, c) -> overlay.any(c * MapTiles.TILE, r * MapTiles.TILE, MapTiles.TILE, MapTiles.TILE) }
            val chosen = if (picks.size <= 14) picks else (0 until 14).map { picks[it * picks.size / 14] }
            val got = ArrayList<Int>()
            for ((r, c) in chosen) { val (px, cov) = probe.drawn(r, c); if (cov != null) for (i in px.indices) if ((cov[i].toInt() and 0xFF) > 12) got += px[i] }
            if (got.isEmpty()) IntArray(0) else medianCut(got.toIntArray(), inkCount)
        }
        val colours = ground + inks
        val palette = IntArray(paletteSize) { to555(colours.getOrElse(it) { colours.last() }) }
        val groundIdx = ground.indices.toList()
        val allIdx = colours.indices.toList()
        fun lut(idx: List<Int>) = IntArray(32768) { key ->
            val r = (key shr 10 and 31) * 255 / 31; val g = (key shr 5 and 31) * 255 / 31; val b = (key and 31) * 255 / 31
            var best = idx[0]; var bd = Int.MAX_VALUE
            for (i in idx) { val c = colours[i]
                val dr = r - (c shr 16 and 255); val dg = g - (c shr 8 and 255); val db = b - (c and 255)
                val d = 3 * dr * dr + 4 * dg * dg + 2 * db * db
                if (d < bd) { bd = d; best = i } }
            best
        }
        return Prepared(t, kind, style, z, size, palette, lut(groundIdx), lut(allIdx), overlay, sea)
    }

    /** The map of [kind] for terrain [id], [size]² pixels, a palette of [paletteSize] colours. */
    fun make(install: Install, id: String, kind: String, size: Int, paletteSize: Int, log: (String) -> Unit): Made {
        val p = prepare(install, id, kind, size, paletteSize)
        val tiles = size / MapTiles.TILE
        val write: (OutputStream) -> Unit = { os ->
            val pool = Executors.newFixedThreadPool(max(1, min(6, Runtime.getRuntime().availableProcessors() - 1)))
            try {
                val outRow = ByteArray(size)
                var next: List<Future<ByteArray>> = (0 until tiles).map { c -> pool.submit<ByteArray> { p.tile(0, c) } }
                for (r in 0 until tiles) {
                    val row = next.map { it.get() }
                    // the next row of tiles is drawn while this one is written
                    if (r + 1 < tiles) next = (0 until tiles).map { c -> pool.submit<ByteArray> { p.tile(r + 1, c) } }
                    for (y in 0 until MapTiles.TILE) {
                        for (c in 0 until tiles) System.arraycopy(row[c], y * MapTiles.TILE, outRow, c * MapTiles.TILE, MapTiles.TILE)
                        os.write(outRow)
                    }
                    if (r % 4 == 3) log("2D map: ${(r + 1) * 100 / tiles} %")
                }
            } finally { pool.shutdownNow() }
        }
        return Made(p.palette, size.toLong() * size, write)
    }

    /** A [w] × [h] piece of the map as it would be written, from pixel ([x0], [y0]), as ARGB (previews, checks). */
    fun preview(p: Prepared, x0: Int, y0: Int, w: Int, h: Int): Pixels {
        val out = Pixels(w, h)
        val T = MapTiles.TILE
        val tiles = HashMap<Long, ByteArray>()
        for (y in 0 until h) for (x in 0 until w) {
            val px = x0 + x; val py = y0 + y
            if (px < 0 || py < 0 || px >= p.size || py >= p.size) continue
            val tile = tiles.getOrPut(((py / T).toLong() shl 32) or (px / T).toLong()) { p.tile(py / T, px / T) }
            out.argb[y * w + x] = com.bmscompanion.bms2d.art.argbOf555(p.palette[tile[(py % T) * T + px % T].toInt() and 0xFF])
        }
        return out
    }

    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    private fun to555(c: Int): Int = ((c shr 19 and 31) shl 10) or ((c shr 11 and 31) shl 5) or (c shr 3 and 31)

    /** [n] colours for [px] (ARGB) by median cut over the 15-bit histogram, each the mean of its box. */
    fun medianCut(px: IntArray, n: Int): IntArray {
        val hist = IntArray(32768)
        for (v in px) hist[((v shr 19 and 31) shl 10) or ((v shr 11 and 31) shl 5) or (v shr 3 and 31)]++
        class Box(val keys: IntArray) {
            val count = keys.sumOf { hist[it].toLong() }
            fun range(s: Int): Int { var lo = 31; var hi = 0; for (k in keys) { val v = k shr s and 31; lo = min(lo, v); hi = max(hi, v) }; return hi - lo }
        }
        val boxes = ArrayList<Box>().apply { add(Box((0 until 32768).filter { hist[it] > 0 }.toIntArray())) }
        while (boxes.size < n) {
            val b = boxes.filter { it.keys.size > 1 }.maxByOrNull { it.count * maxOf(it.range(10), it.range(5), it.range(0)) } ?: break
            val s = listOf(10, 5, 0).maxBy { b.range(it) }
            val sorted = b.keys.sortedBy { it shr s and 31 }
            var acc = 0L; var cut = 0
            while (cut < sorted.size - 1 && acc < b.count / 2) { acc += hist[sorted[cut]]; cut++ }
            cut = cut.coerceIn(1, sorted.size - 1)
            boxes.remove(b); boxes += Box(sorted.subList(0, cut).toIntArray()); boxes += Box(sorted.subList(cut, sorted.size).toIntArray())
        }
        return boxes.map { b ->
            var r = 0L; var g = 0L; var bl = 0L; var w = 0L
            for (k in b.keys) { val c = hist[k].toLong(); r += (k shr 10 and 31) * c; g += (k shr 5 and 31) * c; bl += (k and 31) * c; w += c }
            if (w == 0L) 0xFF000000.toInt() else (0xFF shl 24) or (((r * 255 / 31 / w).toInt()) shl 16) or (((g * 255 / 31 / w).toInt()) shl 8) or (bl * 255 / 31 / w).toInt()
        }.toIntArray()
    }
}
