package com.bmscompanion.desktop.importer.ex

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile

/** A point a field's corners are given in: [e] east and [n] north feet from the objective. */
data class ExEN(val e: Double, val n: Double)

/**
 * The ground an airfield stands on, from Falcon BMS's own height map (`elevation.mjs`).
 *
 * An airport's elevation is its ATC file's `#INFO` line (`TerrData/ATC/<field>.dat`, airports.mjs) where it has one.
 * Most fields have none — 73 of Korea's 94, every field of the Balkans, EF2000 and Israel — and Hellas's files give 0
 * for fields standing up to 1,180 ft up (Kasteli), so every page that uses the figure (the Planner's take-off factor,
 * refusal speed and climb, the DataCard's ELV, a steerpoint put on a field) had them at sea level.
 *
 * BMS puts the jet on its terrain, whose heights are NewTerrain/HeightMaps/HeightMap.raw: a square of int16 feet,
 * row 0 the theater's north edge, read here bilinear between the four samples round the point in BMS's own terrain
 * frame ([ExTerrain.sampleOf]: metres of 3.28084 ft from the centre of the south-west sample, where the campaign
 * grid counts 3.27998 — the frame the PC's map tiles and TerrainHeights.kt use). The ground under a field is the
 * median of the cells under both ends and the middle of every runway rectangle BMS draws (the point header of type
 * 8), or under the objective itself where the field has no rectangle. Where the ATC file has a figure, the two agree:
 * Korea's 21 fields 18 to the foot (Osan 42, Daegu 120, Gunsan 22); Hellas's four non-zero ones within 10 ft.
 *
 * BMS then levels the terrain under most airbases ([ExLevelling]: `TerrainRelatedData/TLD_<CampId>.TPB`), and inside a
 * zone's 100 % polygon the ground is the zone's `terrain_level`. So a field whose runways lie in a levelled zone
 * takes that level first ([levelledUnder]), ahead of the ATC figure and the height map.
 *
 * Read only: the file is opened for reading, two bytes a cell, never whole (it is 2 GB).
 */
class ExTerrainSampler private constructor(private val raf: RandomAccessFile, private val cells: Double, private val side: Double) : Closeable {
    private val buf = ByteArray(2)

    private fun sample(r: Int, c: Int): Double? {
        val n = cells.toLong()
        val row = minOf(n - 1, maxOf(0L, r.toLong()))
        val col = minOf(n - 1, maxOf(0L, c.toLong()))
        return try {
            raf.seek((row * n + col) * 2)
            if (raf.read(buf, 0, 2) != 2) null else ((buf[0].toInt() and 0xff) or (buf[1].toInt() shl 8)).toShort().toDouble()
        } catch (e: Exception) { null }
    }

    /**
     * The ground at ([north], [east]) feet: bilinear between the four samples round the point, in BMS's terrain frame —
     * the height BMS stands its ground units on, as the PC's TerrainHeights.kt reads it. Null off the map.
     */
    fun at(north: Double, east: Double): Double? {
        if (north.isNaN() || north.isInfinite() || east.isNaN() || east.isInfinite() || north < 0 || east < 0 || north > side || east > side) return null
        val s = ExTerrain.sampleOf(east / side, north / side, cells)
        val r0 = Math.floor(s.row); val c0 = Math.floor(s.col)
        val fy = s.row - r0; val fx = s.col - c0
        val nw = sample(r0.toInt(), c0.toInt()); val ne = sample(r0.toInt(), c0.toInt() + 1)
        val sw = sample(r0.toInt() + 1, c0.toInt()); val se = sample(r0.toInt() + 1, c0.toInt() + 1)
        if (nw == null || ne == null || sw == null || se == null) return null
        return (nw * (1 - fx) + ne * fx) * (1 - fy) + (sw * (1 - fx) + se * fx) * fy
    }

    override fun close() { runCatching { raf.close() } }

    companion object {
        /**
         * `terrainSampler(th)`: a reader of the theater's height map, or null when the theater has none or its size is
         * not known. Close it when done.
         */
        fun open(th: ExTheater): ExTerrainSampler? {
            val bms = th.bms
            val file = ExTerrain.heightmapFile(bms, th.terrainDir) ?: return null
            if (!File(file).isFile) return null
            // the campaign grid's side (3.27998 ft a metre); the terrain frame itself is ExTerrain's
            val km = ExProjection.readTheaterTxt(bms, th.terrainDir)?.sizeKm
            val side = if (km != null && !km.isNaN() && !km.isInfinite() && km > 0) km * 1000 * ExProjection.FT_PER_M else ExTerrain.info(th)?.sizeFt
            if (side == null || side.isNaN() || side.isInfinite() || side <= 0) return null
            val len = File(file).length()
            val cells = Js.round(Math.sqrt(len / 2.0))
            return try { ExTerrainSampler(RandomAccessFile(File(file), "r"), cells, side) } catch (e: Exception) { bms.log.warn("elevation: $file could not be opened: ${e.message}"); null }
        }

        /** The points a field's ground is read at: both ends and the middle of every runway, else the objective itself. */
        private fun fieldPoints(north: Double, east: Double, runways: List<List<ExEN>>?): List<ExEN> {
            fun mid(a: ExEN, b: ExEN) = ExEN((a.e + b.e) / 2, (a.n + b.n) / 2)
            val points = ArrayList<ExEN>()
            for (c in runways.orEmpty()) {
                if (c.size < 4) continue
                val a = mid(c[0], c[1]); val b = mid(c[2], c[3])
                points += a; points += b; points += mid(a, b)
            }
            return (if (points.isNotEmpty()) points else listOf(ExEN(0.0, 0.0))).map { ExEN(e = east + it.e, n = north + it.n) }
        }

        /**
         * `groundUnder`: the median of the cells under each runway's two ends and middle ([runways]: each the
         * rectangle's four corners, feet from the objective at [north]/[east], in BMS's order — the first two one end,
         * the last two the other), or the cell under the objective when there is no rectangle. Null when the map has
         * nothing there.
         */
        fun groundUnder(sampler: ExTerrainSampler?, north: Double, east: Double, runways: List<List<ExEN>>?): Double? {
            if (sampler == null) return null
            val heights = fieldPoints(north, east, runways).mapNotNull { sampler.at(it.n, it.e) }.sortedWith(JS_NUM_ORDER)
            return if (heights.isNotEmpty()) Js.round(heights[heights.size / 2]) else null
        }

        /** The ground BMS levels a field to: [ft] and the CampIds of the zones holding the points. */
        data class Levelled(val ft: Double, val zones: List<Double>)

        /**
         * `levelledUnder`: the median, over the same points as [groundUnder], of the levelled ground, when at least one
         * of them lies inside a zone's 100 % polygon — which, for a field whose runways all lie in one zone, is that
         * zone's `terrain_level`. Null when no point is levelled.
         */
        fun levelledUnder(lev: ExLevelling?, sampler: ExTerrainSampler?, north: Double, east: Double, runways: List<List<ExEN>>?): Levelled? {
            if (lev == null) return null
            val pts = fieldPoints(north, east, runways)
            val zones = LinkedHashSet<Double>()
            for (p in pts) lev.core(p.n, p.e)?.let { zones += it.id }
            if (zones.isEmpty()) return null
            val heights = pts.mapNotNull { p -> lev.at(p.n, p.e, sampler?.at(p.n, p.e)) }.sortedWith(JS_NUM_ORDER)
            return if (heights.isNotEmpty()) Levelled(Js.round(heights[heights.size / 2]), zones.toList()) else null
        }

        /** `(a, b) => a - b` as Array.prototype.sort takes it (NaN as equal) */
        val JS_NUM_ORDER = Comparator<Double> { a, b -> val d = a - b; if (d.isNaN() || d == 0.0) 0 else if (d < 0) -1 else 1 }
    }
}

/**
 * Falcon BMS's terrain levelling (an airbase's flattened ground; `tld.mjs`).
 *
 * BMS levels the terrain at run time, on top of NewTerrain/HeightMaps/HeightMap.raw: the sim reads
 * NewTerrain/HeightMaps/TerrainLevelingData.bin, and every objective that levels has a readable source of it,
 * `<objectdir>/TerrainRelatedData/TLD_<the objective's CampId, five digits>.TPB` — protocol buffers in text form
 * (the number is the objective's CampId in CampObjData.XML, not its OCD: Osan AB is CampId 1784 and TLD_01784):
 *
 *     terrain_level_data {                                one zone; a file may hold several, each with its own level
 *       terrain_level: 42                                 the ground, feet, inside the zone's 100 % polygon
 *       terrain_level_polygon {
 *         terrain_leveling_percentage: 100                100, then rings round it: 66.7/33.3, 75/50/25, 80/60/40/20, 50
 *         terrain_level_point { sim_grid_pos_x: <north ft> sim_grid_pos_y: <east ft> } …
 *       } …
 *     }
 *
 * Positions are theater feet, x north and y east (the frame of CampObjData's PositionX/Y), absolute. Where the
 * ATC file gives a field elevation the 100 % level is that figure (Osan 42, Daegu 120, Gunsan 22). Inside the 100 %
 * polygon the ground is the level; in a ring of p % it is taken as p % of the level and the rest the height map
 * (BMS's own blend in the rings is not documented; this is the linear mix). Read only.
 */
class ExLevelling(val dir: String, val zones: List<Zone>) {
    class Ring(val pct: Double, val pts: List<DoubleArray>) {
        val n0: Double; val n1: Double; val e0: Double; val e1: Double
        init {
            var a = Double.POSITIVE_INFINITY; var b = Double.NEGATIVE_INFINITY; var c = Double.POSITIVE_INFINITY; var d = Double.NEGATIVE_INFINITY
            for (p in pts) { a = minOf(a, p[0]); b = maxOf(b, p[0]); c = minOf(c, p[1]); d = maxOf(d, p[1]) }
            n0 = a; n1 = b; e0 = c; e1 = d
        }
        /** Whether ([north], [east]) lies inside the ring (even-odd). */
        fun inside(north: Double, east: Double): Boolean {
            if (north < n0 || north > n1 || east < e0 || east > e1) return false
            var c = false
            var j = pts.size - 1
            for (i in pts.indices) {
                val xi = pts[i][0]; val yi = pts[i][1]; val xj = pts[j][0]; val yj = pts[j][1]
                if ((yi > east) != (yj > east) && north < (xj - xi) * (east - yi) / (yj - yi) + xi) c = !c
                j = i
            }
            return c
        }
    }

    /** One zone: its [level] and its rings, innermost (100 %) first; [id] the CampId its file names. */
    class Zone(val level: Double, val rings: List<Ring>, val id: Double = Double.NaN, val file: String = "")

    data class Weight(val zone: Zone, val pct: Double)

    /** The zone whose 100 % polygon holds the point. */
    fun core(north: Double, east: Double): Zone? = zones.firstOrNull { it.rings[0].inside(north, east) }

    fun weight(north: Double, east: Double): Weight? {
        var best: Weight? = null
        for (z in zones) {
            if (!z.rings[z.rings.size - 1].inside(north, east)) continue
            val r = z.rings.firstOrNull { it.inside(north, east) }
            if (r != null && (best == null || r.pct > best.pct)) best = Weight(z, r.pct)
            if (best != null && best.pct >= 99.9) break
        }
        return best
    }

    /** The levelled ground at a point where the height map says [ground] (null: not known). */
    fun at(north: Double, east: Double, ground: Double?): Double? {
        val w = weight(north, east) ?: return ground
        if (w.pct >= 99.9 || ground == null) return w.zone.level
        val p = w.pct / 100
        return w.zone.level * p + ground * (1 - p)
    }

    companion object {
        private const val NUM = "(-?[\\d.]+(?:[eE][-+]?\\d+)?)"
        private val DATA_SPLIT = Regex("terrain_level_data${Js.S}*\\{")
        private val POLY_SPLIT = Regex("terrain_level_polygon${Js.S}*\\{")
        private val LEVEL = Regex("terrain_level:${Js.S}*$NUM")
        private val PCT = Regex("terrain_leveling_percentage:${Js.S}*$NUM")
        private val POINT = Regex("sim_grid_pos_x:${Js.S}*$NUM${Js.S}*sim_grid_pos_y:${Js.S}*$NUM")
        private val TLD_FILE = Regex("^TLD_(-?\\d+)\\.TPB\\z", RegexOption.IGNORE_CASE)

        /** One TLD file's text → its zones (rings innermost first). */
        fun parseTld(text: String?): List<Zone> {
            val zones = ArrayList<Zone>()
            if (text.isNullOrEmpty()) return zones
            for (block in text.split(DATA_SPLIT).drop(1)) {
                val level = LEVEL.find(block) ?: continue
                val rings = ArrayList<Ring>()
                for (poly in block.split(POLY_SPLIT).drop(1)) {
                    val pct = PCT.find(poly)
                    val pts = POINT.findAll(poly).map { doubleArrayOf(Js.number(it.groupValues[1]), Js.number(it.groupValues[2])) }.toList()
                    if (pts.size >= 3) rings += Ring(if (pct != null) Js.number(pct.groupValues[1]) else 100.0, pts)
                }
                val sorted = rings.sortedWith { a, b -> ExTerrainSampler.JS_NUM_ORDER.compare(b.pct, a.pct) }
                if (sorted.isNotEmpty() && sorted[0].pct >= 99.9) zones += Zone(Js.number(level.groupValues[1]), sorted)
            }
            return zones
        }

        /**
         * The folder of TLD files for theater [th]: its objectdir's, else its 3ddatadir's, else (a theater on the base
         * terrain whose own folder has none, OFM KTO) the base Objects folder's. Null when there is none.
         */
        fun tldDir(th: ExTheater): String? {
            val bms = th.bms
            fun has(dir: String?): String? {
                val sub = dir?.let { bms.findFileCI(it, "TerrainRelatedData") } ?: return null
                return if (bms.list(sub)?.any { TLD_FILE.containsMatchIn(it) } == true) sub else null
            }
            val base = Js.join(bms.data, "TerrData/Objects")
            val onBase = Js.resolve(th.terrainDir).lowercase() == Js.resolve(bms.data, "Terrdata/korea").lowercase()
            return has(th.objectDir) ?: has(th.data3dDir) ?: (if (onBase) has(base) else null)
        }

        /** `levelling(th)`: every levelling zone of theater [th], read once per folder; null without any. */
        fun of(th: ExTheater): ExLevelling? {
            val bms = th.bms
            val dir = tldDir(th) ?: return null
            synchronized(bms.levellingCache) { if (bms.levellingCache.containsKey(dir)) return bms.levellingCache[dir] }
            val zones = ArrayList<Zone>()
            for (f in bms.list(dir).orEmpty()) {
                val m = TLD_FILE.find(f) ?: continue
                val text = runCatching { File(Js.join(dir, f)).readText(Charsets.ISO_8859_1) }.getOrNull()
                if (text == null) { bms.log.warn("tld: $f could not be read"); continue }
                for (z in parseTld(text)) zones += Zone(z.level, z.rings, Js.number(m.groupValues[1]), f)
            }
            val out = ExLevelling(dir, zones)
            synchronized(bms.levellingCache) { bms.levellingCache[dir] = out }
            return out
        }
    }
}
