package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportLog
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A line of the geo layers: [lo] simplified for zoomed-out views, [hi] for close ones; flat `[x, y, …]` theater feet. */
class ExGeoLine(val disputed: Boolean?, val lo: IntArray, val hi: IntArray) {
    fun toJson(): JsonElement {
        fun a(v: IntArray) = ExJson.arr(v.map { ExJson.num(it) })
        return if (disputed == null) ExJson.obj("lo" to a(lo), "hi" to a(hi))
        else ExJson.obj("d" to ExJson.num(if (disputed) 1 else 0), "lo" to a(lo), "hi" to a(hi))
    }
}

/** A label of an area: [r] its size in nautical miles. */
data class ExGeoLabel(val n: String, val x: Int, val y: Int, val r: Int)

/** `data/geo/<mapId>.json` as geo.mjs's `build` makes it. */
class ExGeoData(
    val borders: List<ExGeoLine>,
    val provinces: List<ExGeoLine>,
    val countries: List<ExGeoLabel>,
    val regions: List<ExGeoLabel>,
    val places: List<ExPlace>,
) {
    fun toJson(): JsonObject {
        fun labels(l: List<ExGeoLabel>) = ExJson.arr(l.map { ExJson.obj("n" to ExJson.str(it.n), "x" to ExJson.num(it.x), "y" to ExJson.num(it.y), "r" to ExJson.num(it.r)) })
        return ExJson.obj(
            "v" to ExJson.num(1), "source" to ExJson.str("Natural Earth 1:10m (public domain)"),
            "borders" to ExJson.arr(borders.map { it.toJson() }), "provinces" to ExJson.arr(provinces.map { it.toJson() }),
            "countries" to labels(countries), "regions" to labels(regions),
            "places" to ExJson.arr(places.map { it.toJson() }),
        )
    }

    fun points(l: List<ExGeoLine>, hi: Boolean) = l.sumOf { (if (hi) it.hi else it.lo).size / 2 }
}

/**
 * Map landmark layers per theater map (the extractor's geo.mjs and its geodata.mjs helpers): country borders,
 * province/governorate borders, country and region labels from Natural Earth 1:10m (public domain, the program's own
 * pack: [ExGeoPack]), projected into the theater grid with [proj], and the theater's own cities, towns and villages.
 * Coordinates are theater feet (x = north, y = east), whole numbers.
 *
 * Differences from the extractor that cannot be helped: the pack keeps Natural Earth's points to 1e-5° (about a metre),
 * and its two polygon layers (read only to place labels) are simplified at 0.003°.
 */
object ExGeo {
    private const val NM = 6076.12

    /**
     * geo.mjs's `build(src)`: [terrainDir] the terrain (its height map gives the land mask the province lines are cut
     * with), [sizeKm] its side, [proj] the grid to lay Natural Earth on — or null: places only ([ExGeoref]'s
     * "unverified") — and [box] the lon/lat box the features are read from. Null when cancelled or the pack is unreadable.
     */
    fun build(
        bms: ExBms, terrainDir: String, sizeKm: Double, proj: ExProjector?, box: LonLatBox?, places: List<ExPlace>, log: ImportLog,
        cancelled: () -> Boolean = { false }, tick: (Int, Int) -> Unit = { _, _ -> },
    ): ExGeoData? {
        val merged = mergeSameNames(places)
        if (proj == null || box == null || sizeKm.isNaN() || sizeKm <= 0) return ExGeoData(emptyList(), emptyList(), emptyList(), emptyList(), merged)
        val size = sizeKm * 1000 * 3.27998
        val scale = size / 3358700 // Falklands is twice the size: coarser simplification
        fun near(c: DoubleArray): Boolean {
            var i = 0
            while (i + 1 < c.size) {
                val p = proj(c[i + 1], c[i])
                if (p.x > -size * 0.2 && p.x < size * 1.2 && p.y > -size * 0.2 && p.y < size * 1.2) return true
                i += 2
            }
            return false
        }
        tick(0, 5)
        val layers = ExGeoPack.read(box) ?: run { log.warn("borders: ${ExGeoPack.error}"); return ExGeoData(emptyList(), emptyList(), emptyList(), emptyList(), merged) }
        if (cancelled()) return null

        val borders = ArrayList<ExGeoLine>()
        for (f in layers[ExGeoPack.BORDERS].orEmpty()) for (line in f.rings) {
            if (!near(line)) continue
            for (part in clipLine(line, proj, size)) borders += ExGeoLine(f.disputed, simplify(part, 2400 * scale), simplify(part, 250 * scale))
        }
        tick(1, 5)
        if (cancelled()) return null
        val land = landMask(bms, terrainDir, log = log, cancelled = cancelled)
        if (cancelled()) return null
        tick(2, 5)
        val provinces = ArrayList<ExGeoLine>()
        for (f in layers[ExGeoPack.PROVINCE_LINES].orEmpty()) for (line in f.rings) {
            if (!near(line)) continue
            for (part in clipLine(line, proj, size).flatMap { p -> if (land == null) listOf(p) else landParts(p, land, size) }) provinces += ExGeoLine(null, simplify(part, 3000 * scale), simplify(part, 350 * scale))
        }
        tick(3, 5)
        if (cancelled()) return null
        fun polyLabels(features: List<NeFeature>, minNm: Double, grid: Int): List<ExGeoLabel>? {
            val out = ArrayList<ExGeoLabel>()
            for (f in features) {
                if (cancelled()) return null
                if (!f.rings.any(::near)) continue
                val rings = f.rings.map { ring -> DoubleArray(ring.size).also { o -> var i = 0; while (i + 1 < ring.size) { val p = proj(ring[i + 1], ring[i]); o[i] = p.x; o[i + 1] = p.y; i += 2 } } }
                val lp = labelPoint(rings, size, grid)
                if (lp != null && f.name.isNotEmpty() && lp.r >= minNm) out += ExGeoLabel(f.name, lp.x, lp.y, lp.r)
            }
            return out.sortedByDescending { it.r } // stable, as Array.prototype.sort
        }
        val countries = polyLabels(layers[ExGeoPack.COUNTRIES].orEmpty(), 25 * scale, 256) ?: return null
        tick(4, 5)
        val regions = polyLabels(layers[ExGeoPack.PROVINCES].orEmpty(), 12 * scale, 512) ?: return null
        tick(5, 5)
        return ExGeoData(borders, provinces, countries, regions, merged)
    }

    /** Douglas–Peucker on a flat [x, y, x, y, …] array; the points kept, rounded. */
    fun simplify(pts: DoubleArray, tol: Double): IntArray {
        val n = pts.size / 2
        if (n <= 2) return IntArray(pts.size) { Js.round(pts[it]).toInt() }
        val keep = BooleanArray(n); keep[0] = true; keep[n - 1] = true
        val stack = ArrayDeque<Long>()
        stack.addLast(pack(0, n - 1))
        val t2 = tol * tol
        while (stack.isNotEmpty()) {
            val s = stack.removeLast()
            val a = (s ushr 32).toInt(); val b = s.toInt()
            val ax = pts[2 * a]; val ay = pts[2 * a + 1]; val bx = pts[2 * b]; val by = pts[2 * b + 1]
            val dx = bx - ax; val dy = by - ay; val len2 = dx * dx + dy * dy
            var best = -1; var bestD = t2
            for (i in a + 1 until b) {
                val px = pts[2 * i] - ax; val py = pts[2 * i + 1] - ay
                val d = if (len2 == 0.0) px * px + py * py else {
                    val t = Math.max(0.0, Math.min(1.0, (px * dx + py * dy) / len2)); val ex = px - t * dx; val ey = py - t * dy; ex * ex + ey * ey
                }
                if (d > bestD) { bestD = d; best = i }
            }
            if (best >= 0) { keep[best] = true; stack.addLast(pack(a, best)); stack.addLast(pack(best, b)) }
        }
        var count = 0
        for (k in keep) if (k) count++
        val out = IntArray(2 * count)
        var o = 0
        for (i in 0 until n) if (keep[i]) { out[o++] = Js.round(pts[2 * i]).toInt(); out[o++] = Js.round(pts[2 * i + 1]).toInt() }
        return out
    }

    private fun pack(a: Int, b: Int) = (a.toLong() shl 32) or (b.toLong() and 0xffffffffL)

    /** Projects a line ([lon, lat] pairs) and splits it into the parts inside the theater square (plus a margin). */
    fun clipLine(coords: DoubleArray, proj: ExProjector, size: Double): List<DoubleArray> {
        val m = size * 0.02
        val parts = ArrayList<DoubleArray>()
        var cur = DoubleList()
        var prevOut: ExPt? = null
        var i = 0
        while (i + 1 < coords.size) {
            val p = proj(coords[i + 1], coords[i])
            i += 2
            val inside = p.x >= -m && p.x <= size + m && p.y >= -m && p.y <= size + m
            if (inside) {
                if (cur.size == 0 && prevOut != null) cur.add(prevOut.x, prevOut.y)
                cur.add(p.x, p.y)
            } else {
                if (cur.size > 0) { cur.add(p.x, p.y); if (cur.size >= 4) parts += cur.toArray(); cur = DoubleList() }
                prevOut = p
            }
        }
        if (cur.size >= 4) parts += cur.toArray()
        return parts
    }

    /** The land mask: [n] × [n] cells of the square, row 0 north, 1 where the cell or a neighbour holds land. */
    class LandMask(val n: Int, val mask: ByteArray)

    /**
     * geo.mjs's `landMask`: water as BMS marks it (heightmap.mjs's `readHeightmap(terrainDir, n).water`: a block is water
     * when at least half its samples are ≤ 0 and equal to the eight samples two away), grown by one cell. Null without
     * a height map (the province lines are then not cut over the sea) or when cancelled.
     */
    fun landMask(bms: ExBms, terrainDir: String, n: Int = 2048, log: ImportLog? = null, cancelled: () -> Boolean = { false }): LandMask? {
        val file = ExTerrain.heightmapFile(bms, terrainDir) ?: run { log?.warn("borders: no height map, so province lines are not cut over the sea"); return null }
        val water = try { readWater(File(file), n, cancelled) } catch (e: Exception) {
            log?.warn("borders: the height map could not be read (${e.message ?: e.javaClass.simpleName}); province lines are not cut over the sea"); return null
        } ?: return null
        val mask = ByteArray(n * n)
        for (r in 0 until n) for (c in 0 until n) {
            if (water[r * n + c].toInt() == 1) continue
            for (dr in -1..1) for (dc in -1..1) { val rr = r + dr; val cc = c + dc; if (rr >= 0 && cc >= 0 && rr < n && cc < n) mask[rr * n + cc] = 1 }
        }
        return LandMask(n, mask)
    }

    private const val D = 2

    /** heightmap.mjs's `readHeightmap(…).water`, read a band of rows at a time. */
    private fun readWater(file: File, size: Int, cancelled: () -> Boolean): ByteArray? {
        val N = Js.round(Math.sqrt(file.length() / 2.0)).toInt()
        val k = Js.round(N.toDouble() / size).toInt()
        val water = ByteArray(size * size)
        val rows = k + 2 * D
        val buf = ShortArray(rows * N)
        val bytes = ByteArray(rows * N * 2)
        fun firstOf(s: Double) = Math.floor(s - (k - 1) / 2.0 + 0.5).toInt()
        val colFirst = IntArray(size) { c -> firstOf(ExTerrain.sampleOf((c + 0.5) / size, 0.0, N.toDouble()).col) }
        RandomAccessFile(file, "r").use { raf ->
            for (r in 0 until size) {
                if (r % 64 == 0 && cancelled()) return null
                val first = firstOf(ExTerrain.sampleOf(0.0, 1 - (r + 0.5) / size, N.toDouble()).row) - D
                if (first >= 0 && first + rows <= N) {
                    raf.seek(first.toLong() * N * 2); raf.readFully(bytes, 0, rows * N * 2)
                } else for (j in 0 until rows) {
                    val src = Math.min(N - 1, Math.max(0, first + j))
                    raf.seek(src.toLong() * N * 2); raf.readFully(bytes, j * N * 2, N * 2)
                }
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(buf)
                for (c in 0 until size) {
                    var wet = 0
                    for (dy in 0 until k) {
                        val row = (D + dy) * N
                        for (dx in 0 until k) {
                            val x0 = colFirst[c] + dx
                            val x = if (x0 < 0) 0 else if (x0 >= N) N - 1 else x0
                            val v = buf[row + x]
                            if (v > 0) continue
                            val xl = Math.max(0, x - D); val xr = Math.min(N - 1, x + D)
                            val up = row - D * N; val dn = row + D * N
                            if (buf[row + xl] == v && buf[row + xr] == v && buf[up + x] == v && buf[dn + x] == v &&
                                buf[up + xl] == v && buf[up + xr] == v && buf[dn + xl] == v && buf[dn + xr] == v) wet++
                        }
                    }
                    if (wet * 2 >= k * k) water[r * size + c] = 1
                }
            }
        }
        return water
    }

    /** Splits a projected line into its parts over land (Natural Earth province lines also run across the sea between islands). */
    fun landParts(pts: DoubleArray, land: LandMask, size: Double): List<DoubleArray> {
        val n = land.n; val mask = land.mask; val cell = size / n
        fun onLand(x: Double, y: Double): Boolean {
            val r = Math.floor((size - x) / cell); val c = Math.floor(y / cell)
            return if (r < 0 || c < 0 || r >= n || c >= n) true else mask[r.toInt() * n + c.toInt()].toInt() == 1 // outside the terrain: keep
        }
        val parts = ArrayList<DoubleArray>()
        var cur = DoubleList()
        var i = 0
        while (i + 3 < pts.size) {
            val ax = pts[i]; val ay = pts[i + 1]; val bx = pts[i + 2]; val by = pts[i + 3]
            val steps = Math.max(1.0, Math.ceil(Js.hypot(bx - ax, by - ay) / (cell / 2))).toInt()
            var onl = 0
            for (s in 0..steps) if (onLand(ax + (bx - ax) * s / steps, ay + (by - ay) * s / steps)) onl++
            if (onl.toDouble() / (steps + 1) >= 0.5) {
                if (cur.size == 0) cur.add(ax, ay)
                cur.add(bx, by)
            } else if (cur.size > 0) { parts += cur.toArray(); cur = DoubleList() }
            i += 2
        }
        if (cur.size >= 4) parts += cur.toArray()
        return parts
    }

    /**
     * A city is often several campaign objectives with the same name (Seoul, Pyongyang…), which would put the same label
     * on the map two or three times. Objectives of one name closer than 25 nm become one place: the most important type,
     * at the middle of the group. Same names further apart are left alone; they are different towns.
     */
    fun mergeSameNames(places: List<ExPlace>, nm: Double = 25 * NM): List<ExPlace> {
        class P(val n: String, var t: String, var x: Double, var y: Double) { var k = 1 }
        fun level(t: String) = when (t) { "city" -> 0; "town" -> 1; else -> 2 }
        val out = ArrayList<P>()
        for (p in places) {
            val near = out.firstOrNull { it.n == p.n && Js.hypot(it.x - p.x, it.y - p.y) < nm }
            if (near == null) { out += P(p.n, p.t, p.x, p.y); continue }
            near.x = Js.round((near.x * near.k + p.x) / (near.k + 1))
            near.y = Js.round((near.y * near.k + p.y) / (near.k + 1))
            near.k++
            if (level(p.t) < level(near.t)) near.t = p.t
        }
        return out.map { ExPlace(it.n, it.t, it.x, it.y) }
    }

    class LabelAt(val x: Int, val y: Int, val r: Int)

    /** Label position for a polygon inside the theater: the point farthest from its edges (on a grid), and the area's size. */
    fun labelPoint(ringsIn: List<DoubleArray>, size: Double, n: Int = 256): LabelAt? {
        val cell = size / n
        val rings = ringsIn.map { r -> val l = DoubleList(); var i = 0; while (i + 1 < r.size) { if (!r[i].isNaN() && !r[i].isInfinite()) l.add(r[i], r[i + 1]); i += 2 }; l.toArray() }
        var minR = n.toDouble(); var maxR = -1.0; var minC = n.toDouble(); var maxC = -1.0
        for (r in rings) { var i = 0; while (i + 1 < r.size) {
            val row = Math.floor((size - r[i]) / cell); val col = Math.floor(r[i + 1] / cell)
            minR = Math.min(minR, row); maxR = Math.max(maxR, row); minC = Math.min(minC, col); maxC = Math.max(maxC, col); i += 2
        } }
        minR = Math.max(0.0, minR); minC = Math.max(0.0, minC); maxR = Math.min(n - 1.0, maxR); maxC = Math.min(n - 1.0, maxC)
        if (maxR < minR || maxC < minC || minR.isNaN() || minC.isNaN()) return null
        val r0 = minR.toInt(); val c0 = minC.toInt(); val r1 = maxR.toInt(); val c1 = maxC.toInt()
        val H = r1 - r0 + 1; val W = c1 - c0 + 1
        val inside = ByteArray(H * W)
        var xs = DoubleArray(64)
        for (r in 0 until H) {
            val x = size - (r0 + r + 0.5) * cell
            var nx = 0
            for (ring in rings) {
                val m = ring.size / 2
                var i = 0; var j = m - 1
                while (i < m) {
                    val ax = ring[2 * i]; val ay = ring[2 * i + 1]; val bx = ring[2 * j]; val by = ring[2 * j + 1]
                    if ((ax > x) != (bx > x)) {
                        if (nx == xs.size) xs = xs.copyOf(nx * 2)
                        xs[nx++] = ay + (x - ax) / (bx - ax) * (by - ay)
                    }
                    j = i++
                }
            }
            java.util.Arrays.sort(xs, 0, nx)
            var kk = 0
            while (kk + 1 < nx) {
                val ca = Math.max(c0.toDouble(), Math.ceil(xs[kk] / cell - 0.5)); val cb = Math.min(c1.toDouble(), Math.floor(xs[kk + 1] / cell - 0.5))
                var c = ca
                while (c <= cb) { val idx = r * W + (c.toInt() - c0); inside[idx] = (inside[idx].toInt() xor 1).toByte(); c += 1.0 }
                kk += 2
            }
        }
        // chamfer distance to the nearest outside cell (the theater edge counts as outside too, so labels stay on screen)
        val Dd = FloatArray(H * W)
        fun edge(r: Int, c: Int): Int { val R = r0 + r; val C = c0 + c; return minOf(minOf(R + 1, C + 1), minOf(n - R, n - C)) }
        var count = 0
        for (i in 0 until H * W) if (inside[i].toInt() != 0) { Dd[i] = 1e9f; count++ }
        if (count < 3) return null
        fun at(r: Int, c: Int): Double = if (r < 0 || c < 0 || r >= H || c >= W) 0.0 else Dd[r * W + c].toDouble()
        for (r in 0 until H) for (c in 0 until W) {
            val i = r * W + c
            if (inside[i].toInt() != 0) Dd[i] = minOf(minOf(Dd[i].toDouble(), at(r - 1, c) + 1, at(r, c - 1) + 1), minOf(at(r - 1, c - 1) + 1.414, at(r - 1, c + 1) + 1.414, edge(r, c).toDouble())).toFloat()
        }
        var best = 0.0; var bi = 0
        for (r in H - 1 downTo 0) for (c in W - 1 downTo 0) {
            val i = r * W + c
            if (inside[i].toInt() == 0) continue
            Dd[i] = minOf(minOf(Dd[i].toDouble(), at(r + 1, c) + 1, at(r, c + 1) + 1), minOf(at(r + 1, c + 1) + 1.414, at(r + 1, c - 1) + 1.414)).toFloat()
            if (Dd[i] > best) { best = Dd[i].toDouble(); bi = i }
        }
        val r = bi / W; val c = bi % W
        return LabelAt(Js.round(size - (r0 + r + 0.5) * cell).toInt(), Js.round((c0 + c + 0.5) * cell).toInt(), Js.round(Math.sqrt(count.toDouble()) * cell / NM).toInt())
    }

    /** A growing list of doubles (pairs of x, y). */
    class DoubleList {
        private var a = DoubleArray(32)
        var size = 0
            private set
        fun add(x: Double, y: Double) {
            if (size + 2 > a.size) a = a.copyOf(a.size * 2)
            a[size++] = x; a[size++] = y
        }
        fun toArray(): DoubleArray = a.copyOf(size)
    }
}
