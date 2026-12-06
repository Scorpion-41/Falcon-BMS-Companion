package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportLog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * Developer check `--importparity <BMS folder> <outDir> [ids]`: the Kotlin port's per-theater results written as the
 * extractor's `tools/extractor/src/paritydump.mjs` writes them, for `paritycompare.mjs` to compare file by file:
 *
 *     BMS_ROOT="G:/Falcon BMS 4.38" node src/paritydump.mjs <jsDir>
 *     "BMS Companion.exe" --importparity "G:\Falcon BMS 4.38" <ktDir>
 *     node src/paritycompare.mjs <jsDir> <ktDir>
 *
 * Read only: the BMS folder is only read; everything goes under [outDir] (with `import-log.txt`). The BMS folder may
 * also come from `BMSC_IMPORT_BMS` (when an argument with spaces is hard to pass).
 */
object ExParity {
    fun run(bmsArg: String?, outDir: File, ids: String?): String {
        val root = File(System.getenv("BMSC_IMPORT_BMS")?.takeIf { bmsArg.isNullOrBlank() || bmsArg == "-" } ?: bmsArg ?: return "FAIL: no BMS folder\n")
        if (!File(root, "Data").isDirectory) return "FAIL: $root has no Data folder\n"
        val log = ImportLog(root)
        log.stage("parity")
        val bms = ExBms(root, log)
        val only = ids?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val georef = findGeoref()
        val theaters = ExTheaters.load(bms)
        val maps = LinkedHashMap<String, String>()
        val entries = ArrayList<ExIndexEntry>()
        val wantedEntries = ArrayList<ExIndexEntry>()
        val report = StringBuilder()
        // each theater written as it is read (one theater's tables in memory at a time); entry.json after the grouping
        for (th in theaters) {
            val wanted = only == null || th.id in only
            val t0 = System.currentTimeMillis()
            val res = if (wanted) ExAirports.build(th) else null
            val ppt = ExTheaters.readPptTable(th)
            val e = ExIndex.entry(th, res, ppt, maps)
            entries += e
            if (!wanted || res == null) continue
            wantedEntries += e
            val dir = File(outDir, th.id).also { it.mkdirs() }
            fun write(name: String, j: JsonElement) = File(dir, name).writeText(ExJson.pretty(j))
            write("theater.json", th.toJson())
            write("airports.json", res.airportSetJson())
            write("radio.json", res.radioJson())
            write("ppt.json", ppt?.toJson() ?: JsonNull)
            write("geo.json", res.geoJson())
            write("db.json", dbDump(bms, ExDb.load(th)))
            write("terrain.json", terrainDump(th, e.mapId, georef))
            val rt = Runtime.getRuntime()
            report.appendLine("${th.id}: ${res.airports.size} airports, ${res.navaids.size} navaids, ${res.places.size} places, ${res.radio.size} radio, ${ppt?.rows?.size ?: "-"} ppt (${System.currentTimeMillis() - t0} ms, heap ${(rt.totalMemory() - rt.freeMemory()) / 1_048_576} MB)")
        }
        ExIndex.group(entries)
        for (e in wantedEntries) File(File(outDir, e.id), "entry.json").writeText(ExJson.pretty(e.toJson()))
        log.stage("end")
        File(outDir, "import-log.txt").writeText(log.text("--importparity"))
        return report.toString()
    }

    /** `tools/curated/georef.json` of the source tree the check runs in (a developer check: the importer passes its own). */
    private fun findGeoref(): JsonObject? {
        var d: File? = File("").absoluteFile
        while (d != null) {
            val f = File(d, "tools/curated/georef.json")
            if (f.isFile) return runCatching { Json.parseToJsonElement(f.readText()) as JsonObject }.getOrNull()
            d = d.parentFile
        }
        return null
    }

    private fun table(r: ExRecords): JsonElement = ExJson.obj(
        "count" to ExJson.num(r.records.size), "length" to ExJson.num(r.length), "hash" to ExJson.str(ExJson.hash10(r.toJson())),
    )

    private fun dbDump(bms: ExBms, db: ExDb): JsonElement {
        fun rel(p: String?) = p?.let { ExJson.str(Js.relative(bms.root, it).replace('\\', '/')) } ?: JsonNull
        val acdata = LinkedHashMap<String, JsonElement>()
        for (n in db.acTypes) if (n.isNotEmpty() && !acdata.containsKey(n)) acdata[n] = db.readAcdata(n)?.toJson() ?: JsonNull
        val home = db.tacrefHomeDb()
        val ctLen = minOf(db.ct.length, 400L).toInt()
        return ExJson.obj(
            "files" to ExJson.obj("bmsRack" to rel(db.bmsRackFile), "tacref" to rel(db.tacrefFile), "tacrefObjects" to rel(db.tacrefObjects)),
            "tables" to ExJson.obj(listOf("ct", "vcd", "wcd", "wld", "acd", "swd", "rcd", "fcd", "ocd", "ssd", "ucd").map { it to table(db.table(it)!!) }),
            "racks" to db.racks.toJson(), "acdataDir" to rel(db.acdataDir), "acTypes" to ExJson.strings(db.acTypes),
            "tacref" to ExJson.obj(
                "count" to ExJson.num(db.tacref.size),
                "hash" to ExJson.str(ExJson.hash10(ExJson.arr(db.tacref.map { (k, v) -> ExJson.arr(listOf(ExJson.num(k), v.toJson())) }))),
                "first" to ExJson.arr(db.tacref.values.take(3).map { it.toJson() }),
            ),
            "tacrefOwn" to ExJson.bool(db.tacrefOwn), "acdata" to ExJson.obj(acdata.map { it.key to it.value }),
            "acdataFiles" to ExJson.strings(db.listAcdataFiles()),
            "ctNames" to ExJson.strings((0 until ctLen).map { db.ctName(it.toDouble()) }),
            "wclass" to ExJson.strings(listOf(0.0, 3.0, 10.0, 11.0, 7.0, -1.0).map { ExDb.wclassName(it) }),
            "tacrefHome" to (home?.let { h ->
                ExJson.obj("ct" to table(h.ct), "vcd" to table(h.vcd), "wcd" to table(h.wcd), "tacref" to ExJson.num(h.tacref.size), "acTypes" to ExJson.num(h.acTypes.size))
            } ?: JsonNull),
        )
    }

    private fun terrainDump(th: ExTheater, mapId: String?, georef: JsonObject?): JsonElement {
        val bms = th.bms
        fun rel(p: String?) = p?.let { ExJson.str(Js.relative(bms.root, it).replace('\\', '/')) } ?: JsonNull
        val ti = ExTerrain.info(th)
        val t = ExProjection.readTheaterTxt(bms, th.terrainDir)
        val pts = ArrayList<Pair<Double, Double>>()
        if (t?.centerLat != null) for (dl in listOf(-2.0, 0.0, 1.5)) for (dn in listOf(-2.5, 0.0, 2.0)) pts += (t.centerLat + dl) to (t.centerLon!! + dn)
        val proj = t?.let { ExProjection.makeProjector(it) }
        val geo = mapId?.let { ExProjection.georefProjector(georef, it) }
        fun ptJson(p: ExPt) = ExJson.obj("x" to ExJson.num(p.x), "y" to ExJson.num(p.y))
        val sampler = ExTerrainSampler.open(th)
        val side = ti?.sizeFt ?: 0.0
        val heights = listOf(0.1, 0.33, 0.5, 0.71, 0.9).map { f -> ExJson.num(sampler?.at(side * f, side * (1 - f * 0.8))) }
        sampler?.close()
        val lev = ExLevelling.of(th)
        return ExJson.obj(
            "info" to (ti?.let {
                ExJson.obj("dir" to rel(it.dir), "bil" to rel(it.bil), "legacyBil" to ExJson.bool(it.legacyBil), "l2" to rel(it.l2), "o2" to rel(it.o2),
                    "n" to ExJson.num(it.n), "sizeFt" to ExJson.num(it.sizeFt), "sizeFtY" to ExJson.num(it.sizeFtY))
            } ?: JsonNull),
            "theaterTxt" to (t?.let {
                ExJson.obj(
                    "dir" to rel(it.dir), "name" to (it.name?.let { n -> ExJson.str(n) } ?: ExJson.UNDEFINED), "sizeKm" to ExJson.num(it.sizeKm), "mapPx" to ExJson.num(it.mapPx),
                    "lon0" to ExJson.num(it.lon0), "k0" to ExJson.num(it.k0), "x0" to ExJson.num(it.x0), "y0" to ExJson.num(it.y0), "lat0" to ExJson.num(it.lat0),
                    "ellps" to ExJson.str(it.ellps), "centerLat" to ExJson.num(it.centerLat), "centerLon" to ExJson.num(it.centerLon), "proj" to ExJson.str(it.proj),
                    "centredFrom" to (it.centredFrom?.let { c -> ExJson.obj("lat0" to ExJson.num(c.first), "x0" to ExJson.num(c.second), "y0" to ExJson.num(c.third)) } ?: ExJson.UNDEFINED),
                )
            } ?: JsonNull),
            "projected" to (proj?.let { p -> ExJson.arr(pts.map { ptJson(p(it.first, it.second)) }) } ?: JsonNull),
            "georef" to (geo?.let { g -> ExJson.arr(pts.map { ptJson(g(it.first, it.second)) }) } ?: JsonNull),
            "heightmapSamples" to ExJson.num(ExTerrain.heightmapSamples(bms, th.terrainDir)),
            "heights" to ExJson.arr(heights),
            "levelling" to (lev?.let { l ->
                ExJson.obj("dir" to rel(l.dir), "zones" to ExJson.num(l.zones.size), "ids" to ExJson.arr(l.zones.take(30).map { ExJson.num(it.id) }),
                    "levels" to ExJson.arr(l.zones.take(30).map { ExJson.num(it.level) }))
            } ?: JsonNull),
        )
    }
}
