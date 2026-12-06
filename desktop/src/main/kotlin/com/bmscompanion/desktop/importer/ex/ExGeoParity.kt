package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.bridge.MapTiles
import com.bmscompanion.desktop.importer.ImportLog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.lang.management.ManagementFactory
import java.lang.management.MemoryType

/**
 * Developer check `--importparity-geo <BMS folder, or - for BMSC_IMPORT_BMS> <outDir> [map ids]`: the importer's
 * borders and towns ([ExGeo]) and its latitude/longitude decision ([ExGeoref]) for each bundled terrain
 * ([MapTiles.SOURCES]), against the bundled `app/src/main/assets/data/geo/<mapId>.json` (geo.mjs's). Read only.
 *
 * Exact equality is not possible: the program's Natural Earth pack keeps points to 1e-5° and its polygon layers are
 * simplified at 0.003°. So: line and label counts within 5 %, points within 5 %, our line vertices within 30 ft of the
 * bundled lines at the median and within the simplification tolerance at the 99th percentile (both ways), the same
 * country and region names, their positions within one cell of the label grid (256 a side for countries, 512 for
 * regions: 1-4 nm) at the median and all but a quarter (at least one) of them within it — the pack's polygons are
 * simplified, and the point farthest from an area's edges jumps on a broad plateau (Argentina's by 73 nm on the
 * Falklands map), and the places exactly. The decision: verified for
 * Korea, Balkans, Hellas, Israel and the Falklands, fitted for Mideast (whose fitted grid is measured against
 * `tools/curated/georef.json`'s), and unverified with no matches. Lines starting FAIL mark the run failed.
 */
object ExGeoParity {
    private val EXPECT = mapOf("mideast" to "fitted")
    private const val NM = 6076.12

    fun run(bmsArg: String?, outDir: File, ids: String?): String {
        val root = File(System.getenv("BMSC_IMPORT_BMS")?.takeIf { bmsArg.isNullOrBlank() || bmsArg == "-" } ?: bmsArg ?: return "FAIL: no BMS folder\n")
        if (!File(root, "Data").isDirectory) return "FAIL: $root has no Data folder\n"
        val repo = findUp("app/src/main/assets/data/index.json")?.parentFile?.parentFile ?: return "FAIL: run from the source tree (no app/src/main/assets)\n"
        val index = Json.parseToJsonElement(File(repo, "data/index.json").readText()).jsonObject
        val curated = findUp("tools/curated/georef.json")?.let { runCatching { Json.parseToJsonElement(it.readText()) as JsonObject }.getOrNull() }
        val log = ImportLog(root)
        log.stage("geo parity")
        val bms = ExBms(root, log)
        val theaters = ExTheaters.load(bms)
        val only = ids?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val out = StringBuilder()
        outDir.mkdirs()
        for ((mapId, rel) in MapTiles.SOURCES) {
            if (only != null && mapId !in only) continue
            out.appendLine("== $mapId")
            val pools = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == MemoryType.HEAP }
            System.gc(); pools.forEach { runCatching { it.resetPeakUsage() } }
            val t0 = System.currentTimeMillis()
            val mainId = index["theaters"]!!.jsonArray.map { it.jsonObject }
                .firstOrNull { it["primary"]?.jsonPrimitive?.content == "true" && it["mapId"]?.jsonPrimitive?.content == mapId }?.get("id")?.jsonPrimitive?.content
            val th = theaters.firstOrNull { it.id == mainId }
            if (th == null) { out.appendLine("FAIL $mapId: no main theater ($mainId) in this install"); continue }
            val terrainDir = bms.resolveCI(bms.root, rel)
            log.stage(mapId)
            val a = ExAirports.build(th, log)
            val t = ExProjection.readTheaterTxt(bms, terrainDir)
            if (t == null) { out.appendLine("FAIL $mapId: no Theater.txt"); continue }
            val sizeKm = t.sizeKm
            val sizeFt = sizeKm * 1000 * 3.27998
            val real = ExGeoref.realAirports() ?: emptyList()
            val matches = ExGeoref.matches(a.airports, real, t, sizeKm)
            val dec = ExGeoref.decide(t, sizeKm, matches, log)
            val want = EXPECT[mapId] ?: "verified"
            out.appendLine("${if (dec.kind == want) "ok  " else "FAIL"} decision: ${dec.words} (${matches.size} fields matched, ${matches.count { it.how == "name" }} by name; expected $want)")
            for (m in dec.matches.sortedBy { it.km }) out.appendLine("      ${f1(m.km)} km${if (!m.kept) " (out)" else ""}  $m")
            dec.grid?.let { out.appendLine("      grid ${ExJson.stringify(it)}") }

            // the unverified path: no matches
            val none = ExGeoref.decide(t, sizeKm, emptyList(), null)
            out.appendLine("${if (none.kind == "unverified" && none.proj == null) "ok  " else "FAIL"} no matches: ${none.words}")

            // the build with the bundle's own grid (geo.mjs: georef.json's, else the terrain's projection), against the bundle
            val bundledProj = ExProjection.georefProjector(curated, mapId) ?: ExProjection.makeProjector(t)!!
            val box = LonLatBox.around(t.centerLat!!, t.centerLon!!, sizeKm)
            val geo = ExGeo.build(bms, terrainDir, sizeKm, bundledProj, box, a.places, log)!!
            val bundled = Json.parseToJsonElement(File(repo, "data/geo/$mapId.json").readText()).jsonObject
            File(outDir, "$mapId.json").writeText(ExJson.stringify(geo.toJson()))
            out.append(compare(geo, bundled, sizeFt))

            // what the importer itself would write: the decision's grid
            if (dec.kind == "fitted" && dec.proj != null) {
                curated?.let { ExProjection.georefProjector(it, mapId) }?.let { cur ->
                    val d = gridDistance(cur, dec.proj, t.centerLat, t.centerLon, sizeFt)
                    val okGrid = d[0] <= 1640 && d[2] <= 4920
                    out.appendLine("${if (okGrid) "ok  " else "FAIL"} fitted grid against tools/curated/georef.json over the theater: median ${d[0].toInt()} ft, 95 % ${d[1].toInt()} ft, worst ${d[2].toInt()} ft (${d[3].toInt()} points)")
                }
                val own = ExGeo.build(bms, terrainDir, sizeKm, dec.proj, dec.box, a.places, log)!!
                File(outDir, "$mapId-fitted.json").writeText(ExJson.stringify(own.toJson()))
                out.appendLine("   the importer's own build (fitted grid) against the bundle:")
                out.append(compare(own, bundled, sizeFt, strict = false).prependIndent("   "))
            }
            if (mapId == MapTiles.SOURCES.keys.first()) {
                val placesOnly = ExGeo.build(bms, terrainDir, sizeKm, null, null, a.places, log)!!
                val ok = placesOnly.borders.isEmpty() && placesOnly.countries.isEmpty() && placesOnly.places.size == geo.places.size
                out.appendLine("${if (ok) "ok  " else "FAIL"} unverified build: towns only (${placesOnly.places.size} places, no lines or labels)")
            }
            val peak = pools.sumOf { runCatching { it.peakUsage.used }.getOrDefault(0L) } / 1_048_576
            out.appendLine("   time ${(System.currentTimeMillis() - t0) / 1000.0} s, peak heap $peak MB of ${Runtime.getRuntime().maxMemory() / 1_048_576} MB")
        }
        log.stage("end")
        File(outDir, "import-log.txt").writeText(log.text("--importparity-geo"))
        return out.toString()
    }

    private fun findUp(rel: String): File? {
        var d: File? = File("").absoluteFile
        while (d != null) { val f = File(d, rel); if (f.exists()) return f; d = d.parentFile }
        return null
    }

    private fun f1(d: Double) = if (d.isNaN()) "-" else String.format(java.util.Locale.ROOT, "%.2f", d)

    // ------------------------------------------------------------------ comparison

    private fun lines(j: JsonObject, k: String, lod: String): List<IntArray> =
        (j[k] as? JsonArray).orEmpty().map { l -> l.jsonObject[lod]!!.jsonArray.map { it.jsonPrimitive.int }.toIntArray() }

    private fun compare(ours: ExGeoData, b: JsonObject, sizeFt: Double, strict: Boolean = true): String {
        val sb = StringBuilder()
        val scale = sizeFt / 3358700
        fun mark(ok: Boolean) = if (ok || !strict) (if (ok) "ok  " else "note") else "FAIL"
        fun near(a: Int, e: Int, rel: Double = 0.05) = Math.abs(a - e) <= Math.max(2.0, e * rel)
        for ((k, ol, tolHi) in listOf(Triple("borders", ours.borders, 250 * scale), Triple("provinces", ours.provinces, 350 * scale))) {
            val bh = lines(b, k, "hi"); val bl = lines(b, k, "lo")
            val oh = ol.map { it.hi }; val olo = ol.map { it.lo }
            val ph = oh.sumOf { it.size / 2 }; val pbh = bh.sumOf { it.size / 2 }
            val pl = olo.sumOf { it.size / 2 }; val pbl = bl.sumOf { it.size / 2 }
            val there = vertexDistances(oh, bh); val back = vertexDistances(bh, oh)
            val okCount = near(ol.size, bh.size) && near(ph, pbh) && near(pl, pbl)
            val okDist = there[0] <= 30 && back[0] <= 30 && there[2] <= tolHi + 60 && back[2] <= tolHi + 60 && there[4] <= 0.01 && back[4] <= 0.01
            sb.appendLine("${mark(okCount)} $k: ${ol.size} lines (bundle ${bh.size}), hi ${ph} points (bundle $pbh), lo $pl (bundle $pbl)")
            sb.appendLine("${mark(okDist)} $k distance to the bundle's lines (ft): ours→bundle median ${there[0].toInt()}, 95 % ${there[1].toInt()}, 99 % ${there[2].toInt()}, worst ${there[3].toInt()}, beyond 2,000 ft ${pct(there[4])}; bundle→ours median ${back[0].toInt()}, 95 % ${back[1].toInt()}, 99 % ${back[2].toInt()}, worst ${back[3].toInt()}, beyond ${pct(back[4])}")
        }
        for ((k, ol, grid) in listOf(Triple("countries", ours.countries, 256), Triple("regions", ours.regions, 512))) {
            val cellNm = sizeFt / grid / NM
            val bl = (b[k] as? JsonArray).orEmpty().map { it.jsonObject }.map { ExGeoLabel(it["n"]!!.jsonPrimitive.content, it["x"]!!.jsonPrimitive.int, it["y"]!!.jsonPrimitive.int, it["r"]!!.jsonPrimitive.int) }
            val bByName = bl.groupBy { it.n }
            val missing = bl.map { it.n }.toSet() - ol.map { it.n }.toSet()
            val extra = ol.map { it.n }.toSet() - bl.map { it.n }.toSet()
            val dists = ol.mapNotNull { o -> bByName[o.n]?.minOfOrNull { Js.hypot((it.x - o.x).toDouble(), (it.y - o.y).toDouble()) / NM }?.let { o to it } }
            val within = dists.count { it.second <= cellNm + 0.01 }
            val okNames = near(ol.size, bl.size) && (missing.size + extra.size) <= Math.max(1.0, bl.size * 0.05)
            val okPos = dists.isEmpty() || (dists.size - within <= Math.max(1.0, dists.size * 0.25) && ExGeoref.median(dists.map { it.second }) <= cellNm)
            sb.appendLine("${mark(okNames)} $k: ${ol.size} (bundle ${bl.size})${if (missing.isNotEmpty()) ", missing ${missing.joinToString(", ")}" else ""}${if (extra.isNotEmpty()) ", extra ${extra.joinToString(", ")}" else ""}")
            val far = dists.filter { it.second > cellNm + 0.01 }.sortedByDescending { it.second }
            sb.appendLine("${mark(okPos)} $k positions: $within of ${dists.size} within one label cell (${f1(cellNm)} nm), median ${f1(ExGeoref.median(dists.map { it.second }))} nm" +
                (if (far.isNotEmpty()) "; beyond: " + far.take(8).joinToString(", ") { "${it.first.n} ${f1(it.second)} nm" } else ""))
        }
        val bp = (b["places"] as? JsonArray).orEmpty()
        val same = ExJson.stringify(ExJson.arr(ours.places.map { it.toJson() })) == ExJson.stringify(JsonArray(bp))
        sb.appendLine("${if (same) "ok  " else "FAIL"} places: ${ours.places.size} (bundle ${bp.size})${if (same) ", identical" else ", differ"}")
        return sb.toString()
    }

    private fun pct(f: Double) = String.format(java.util.Locale.ROOT, "%.2f %%", f * 100)

    /**
     * For each vertex of [from], the distance to the nearest segment of [to] (a grid of 2,000 ft cells, searched one cell
     * round): median, 95 %, 99 %, worst (of those found), and the share with none within 2,000 ft.
     */
    private fun vertexDistances(from: List<IntArray>, to: List<IntArray>): DoubleArray {
        val cell = 2000.0
        val grid = HashMap<Long, MutableList<IntArray>>()   // [x0, y0, x1, y1]
        fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) or (cy.toLong() and 0xffffffffL)
        for (l in to) for (i in 0 until l.size / 2 - 1) {
            val s = intArrayOf(l[2 * i], l[2 * i + 1], l[2 * i + 2], l[2 * i + 3])
            val ax = Math.floor(Math.min(s[0], s[2]) / cell).toInt(); val bx = Math.floor(Math.max(s[0], s[2]) / cell).toInt()
            val ay = Math.floor(Math.min(s[1], s[3]) / cell).toInt(); val by = Math.floor(Math.max(s[1], s[3]) / cell).toInt()
            if ((bx - ax + 1).toLong() * (by - ay + 1) > 4000) continue
            for (cx in ax..bx) for (cy in ay..by) grid.getOrPut(key(cx, cy)) { ArrayList() } += s
        }
        val d = ArrayList<Double>()
        var none = 0
        for (l in from) for (i in 0 until l.size / 2) {
            val px = l[2 * i].toDouble(); val py = l[2 * i + 1].toDouble()
            val cx = Math.floor(px / cell).toInt(); val cy = Math.floor(py / cell).toInt()
            var best = Double.MAX_VALUE
            for (dx in -1..1) for (dy in -1..1) grid[key(cx + dx, cy + dy)]?.forEach { s -> best = Math.min(best, segDist(px, py, s)) }
            if (best > cell) none++ else d += best
        }
        if (d.isEmpty()) return doubleArrayOf(Double.NaN, Double.NaN, Double.NaN, Double.NaN, if (none > 0) 1.0 else 0.0)
        d.sort()
        fun q(f: Double) = d[Math.min(d.size - 1, (f * d.size).toInt())]
        return doubleArrayOf(q(0.5), q(0.95), q(0.99), d.last(), none.toDouble() / (none + d.size))
    }

    private fun segDist(px: Double, py: Double, s: IntArray): Double {
        val ax = s[0].toDouble(); val ay = s[1].toDouble(); val dx = s[2] - ax; val dy = s[3] - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else Math.max(0.0, Math.min(1.0, ((px - ax) * dx + (py - ay) * dy) / len2))
        return Js.hypot(px - ax - t * dx, py - ay - t * dy)
    }

    /** Two grids compared over the theater (lat/lon every 0.1° that [a] puts in the square): median, 95 %, worst (ft), count. */
    private fun gridDistance(a: ExProjector, b: ExProjector, lat0: Double, lon0: Double, sizeFt: Double): DoubleArray {
        val d = ArrayList<Double>()
        val span = sizeFt / 3279.98 / 111.0
        var lat = lat0 - span
        while (lat <= lat0 + span) {
            var lon = lon0 - span * 1.6
            while (lon <= lon0 + span * 1.6) {
                val p = a(lat, lon)
                if (p.x in 0.0..sizeFt && p.y in 0.0..sizeFt) { val q = b(lat, lon); d += Js.hypot(p.x - q.x, p.y - q.y) }
                lon += 0.1
            }
            lat += 0.1
        }
        if (d.isEmpty()) return doubleArrayOf(Double.NaN, Double.NaN, Double.NaN, 0.0)
        d.sort()
        return doubleArrayOf(d[d.size / 2], d[(d.size * 0.95).toInt()], d.last(), d.size.toDouble())
    }
}
