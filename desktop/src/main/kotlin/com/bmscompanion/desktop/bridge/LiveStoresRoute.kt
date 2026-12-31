package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.AircraftSpec
import com.bmscompanion.app.data.AircraftVariant
import com.bmscompanion.app.data.Gun
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Station
import com.bmscompanion.app.data.StationWeapon
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.app.data.wdp.LiveStoresAnswer
import com.bmscompanion.app.data.wdp.PerformanceLoadout
import com.bmscompanion.desktop.importer.ImportLog
import com.bmscompanion.desktop.importer.ex.ExBms
import com.bmscompanion.desktop.importer.ex.ExCatalog
import com.bmscompanion.desktop.importer.ex.ExDb
import com.bmscompanion.desktop.importer.ex.ExTheater
import com.bmscompanion.desktop.importer.ex.ExTheaters
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.floor

/**
 * `GET /api/stores?theater=<app theater id>` (1.5.1, [LiveStoresAnswer], docs/PROTOCOL.md): what the jets of a theater
 * carry in the pilot's own Falcon BMS — the class tables, `BmsRack.dat` and the flight models of the theater's
 * `objectdir`/`simdatadir`, read by the extractor's own Kotlin port ([ExCatalog], and [racks], the port of
 * `tools/extractor/src/wdpracks.mjs`), so an untouched install answers with nothing to change. Only what differs from
 * the bundled data is sent. Read only; kept per theater until one of the files read changes; nothing throws.
 */
object LiveStoresRoute {
    private class Kept(val stamp: String, val text: String)
    private val kept = object : LinkedHashMap<String, Kept>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Kept>?) = size > 6
    }
    private val lock = Any()
    private val lenient = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    fun handle(req: ApiRequest): ApiResponse = try {
        val root = Bridge.install.baseDir?.let(::File)?.takeIf { it.isDirectory }
        val id = req.query["theater"].orEmpty()
        when {
            root == null -> refuse("Falcon BMS was not found on this PC.", 409)
            id.isEmpty() -> refuse("No theater was asked for.", 400)
            else -> synchronized(lock) {
                val bms = ExBms(root, ImportLog(root))
                val th = ExTheaters.load(bms).firstOrNull { it.id == id }
                if (th == null) refuse("This Falcon BMS has no theater \"$id\".") else {
                    val stamp = stamp(th)
                    val key = root.path.lowercase() + "|" + id
                    val k = kept[key]?.takeIf { it.stamp == stamp } ?: Kept(stamp, Bridge.json.encodeToString(LiveStoresAnswer.serializer(), answer(th))).also { kept[key] = it }
                    ApiResponse.json(k.text)
                }
            }
        }
    } catch (e: Throwable) {
        BridgeLog.warn("/api/stores: ${e.message}")
        refuse("Falcon BMS's store data could not be read (${e.message ?: e.javaClass.simpleName}).", 409)
    }

    private fun refuse(why: String, status: Int = 404) =
        ApiResponse.json("""{"error":${Bridge.json.encodeToString(String.serializer(), why)}}""", status)

    /** The files the answer is made of, by size and time: the class tables of the theater's and the default object folder, and the flight models. */
    private fun stamp(th: ExTheater): String {
        val dirs = listOf(th.objectDir, th.bms.data + "\\TerrData\\Objects").distinct()
        val files = dirs.flatMap { d -> TABLES.map { File(d, it) } } +
            listOf(th.simDir, th.bms.data + "\\Sim").distinct().flatMap { d -> File(d, "Acdata").let { a -> listOf(a) + a.listFiles().orEmpty().sortedBy { it.name } } }
        var h = 1125899906842597L
        for (f in files) { h = 31 * h + f.lastModified(); h = 31 * h + f.length() }
        return h.toString()
    }

    private val TABLES = listOf("BmsRack.dat") + listOf("CT", "VCD", "WCD", "WLD", "SWD", "ACD", "RCD", "SSD").map { "Falcon4_$it.xml" }

    /** What [th]'s own files say, less what the bundled data already says of it. */
    fun answer(th: ExTheater): LiveStoresAnswer {
        val cat = ExCatalog.build(th)
        val (bundledAc, bundledWp, bundledRacks) = runBlocking { Triple(Repo.aircraft(), Repo.weaponMap(), PerformanceLoadout.loadRacks()) }
        val families = HashMap<String, String>()
        for (a in bundledAc) a.family?.let { families.getOrPut(it) { a.familyTitle } }
        val byKey = bundledAc.associateBy { it.key }

        val aircraft = cat.aircraft.groupBy { it.key }.mapNotNull { (key, rows) ->
            val variants = rows.map { variant(it, th.id) }.distinct()
            val b = byKey[key]
            val was = b?.variants.orEmpty().filter { th.id in it.theaters }.map { it.copy(theaters = listOf(th.id)) }
            if (b != null && was.toSet() == variants.toSet()) null
            else {
                val r = rows.first()
                Aircraft(key, r.name, r.family, r.family?.let { families[it] ?: it }.orEmpty(), r.role, b?.pic, b?.tacref, variants)
            }
        }
        val weapons = cat.weapons.filter { it.key !in bundledWp }.map(::weapon)
        val figures = LinkedHashMap<String, List<Double>>()
        for (w in cat.weapons) {
            val b = bundledWp[w.key]
            val f = listOf(w.weightLbs.orZero(), w.drag.orZero(), w.strength.orZero())
            if (b == null || f != listOf(b.weightLbs.orZero(), b.drag.orZero(), b.strength.orZero())) figures[w.key] = f
        }
        val live = racks(th, cat)
        return LiveStoresAnswer(th.id, th.name, aircraft, weapons, figures, live.takeIf { !sameRacks(it, bundledRacks, th.id, cat) })
    }

    private fun Double?.orZero(): Double = this?.takeIf { !it.isNaN() } ?: 0.0

    private fun variant(a: ExCatalog.Aircraft, theater: String): AircraftVariant = AircraftVariant(
        // through text: the extractor's writer prints 2.0 as 2, which an Int reads
        spec = lenient.decodeFromString(AircraftSpec.serializer(), com.bmscompanion.desktop.importer.ex.ExJson.stringify(a.spec)),
        gun = a.gun?.let { Gun(it.weapon, it.name, it.rounds.toInt()) },
        stations = a.stations.map { s ->
            Station(s.n, s.label, s.list, s.fixed, s.weapons.map { StationWeapon(it.key, it.max.toInt(), it.rack) })
        },
        theaters = listOf(theater),
    )

    private fun weapon(w: ExCatalog.Weapon) = Weapon(
        key = w.key, name = w.name, category = w.category, weightLbs = w.weightLbs, drag = w.drag, rangeKm = w.rangeKm,
        blastRadiusFt = w.blastRadiusFt, guidance = w.guidance, simClass = w.simClass, simName = w.simName, strength = w.strength,
    )

    // ------------------------------------------------------------ wdpracks.mjs

    private fun accepts(r: ExDb.Rack?, wid: Double, swd: Double, cls: String?): Boolean =
        r != null && (r.any || wid in r.wids || swd in r.swds || (!cls.isNullOrEmpty() && cls in r.wclasses))

    /** `Math.round`. */
    private fun round(d: Double): Int = if (d.isNaN()) 0 else floor(d + 0.5).toInt()

    /**
     * `theaterSet(th)` of `wdpracks.mjs`: each F-16's pylons and racks per hardpoint and store in `BmsRack.dat`'s order,
     * the stores' figures and the conformal tanks, as one theater's [PerformanceLoadout.Racks].
     */
    fun racks(th: ExTheater, cat: ExCatalog.Catalog): PerformanceLoadout.Racks {
        val db = cat.db
        val known = HashSet<String>()
        for (a in cat.aircraft) for (s in a.stations) for (w in s.weapons) known += "${a.key}|${s.n}|${w.key}"
        val options = ArrayList<List<List<Int>>>()
        val optionAt = HashMap<List<List<Int>>, Int>()
        val tables = ArrayList<Map<String, Int>>()
        val set = LinkedHashMap<String, LinkedHashMap<String, LinkedHashMap<String, Int>>>()
        val stores = LinkedHashMap<String, List<Double>>()
        val cft = LinkedHashMap<String, List<Double>>()
        fun figures(ct: Double): Pair<Int, Int> {
            if (ct == 0.0 || ct.isNaN()) return 0 to 0
            val w = db.ct[ct]?.n("EntityIdx")?.takeIf { it >= 0 }?.let { db.wcd[it] } ?: return 0 to 0
            return round(w.n("Weight")) to round(w.n("Drag"))
        }
        for (c in db.ct.records) {
            if (c.n("Domain") != 2.0 || c.n("Class") != 7.0 || c.n("Type") != 1.0 || c.n("EntityType") != 5.0) continue
            val v = db.vcd[c.n("EntityIdx")] ?: continue
            if ((ExCatalog.toUint32(v.n("Flags")) and 0x40000000L) == 0L) continue
            val name = v["Name"]?.trim().orEmpty()
            if (!PLANNED.containsMatchIn(name)) continue
            val key = com.bmscompanion.desktop.importer.ex.ExBms.slug(name)
            val dat = db.acd[c.n("MoverDefinitionData")]?.let { ExCatalog.intKey(it.n("AirframeDatIdx") + 1) }?.let { db.acTypes.getOrNull(it) }
            val fm = db.readAcdata(dat)
            val groups = fm?.hardpointGroups.orEmpty()
            val tank = fm?.cftFuelLbs
            if (fm != null && fm.hasCft && tank != null && tank != 0.0) cft.getOrPut(key) { listOf(fm.cftEmptyLbs.orZero(), tank, fm.cftDrag.orZero()) }
            for (i in 0 until 16) {
                val idx = v["WpnOrHpIdx_$i"]?.toDoubleOrNull() ?: continue
                if (v["WpnCount_$i"]?.toDoubleOrNull() != 255.0) continue
                val list = db.wld[idx] ?: continue
                val group = groups.getOrNull(i)?.let { db.racks.groups[it] }
                for (j in 0 until 64) {
                    val wid = list["WpnIdx_$j"]?.toDoubleOrNull() ?: break
                    val w = db.wcd[wid] ?: continue
                    val wkey = com.bmscompanion.desktop.importer.ex.ExBms.slug(w["Name"].orEmpty())
                    if ("$key|$i|$wkey" !in known) continue
                    stores.getOrPut(wkey) { listOf(ExCatalog.num(w["Weight"]).orZero(), ExCatalog.num(w["Drag"]).orZero(), ExCatalog.num(w["Strength"]).orZero()) }
                    if (group == null) continue
                    val swdIdx = db.ct[w.n("CtIdx")]?.n("MoverDefinitionData") ?: -1.0
                    val cls = db.swd[swdIdx]?.let { ExDb.wclassName(it.n("WpnClass")) }
                    val opts = ArrayList<List<Int>>()
                    for (p in group.pylons) {
                        val (pw, pd) = figures(p.ct)
                        for (rn in p.racks) {
                            val r = db.racks.racks[rn]
                            if (!accepts(r, wid, swdIdx, cls)) continue
                            val (rw, rd) = figures(r!!.ct)
                            if (opts.isNotEmpty() && r.stations <= opts.last()[0]) continue
                            opts += listOf(r.stations.toInt(), pw, pd, rw, rd)
                        }
                    }
                    if (opts.isEmpty()) continue
                    set.getOrPut(key) { LinkedHashMap() }.getOrPut(i.toString()) { LinkedHashMap() }
                        .getOrPut(wkey) { optionAt.getOrPut(opts) { options += opts; options.size - 1 } }
                }
            }
        }
        val numbered = set.mapValues { (_, st) -> st.mapValues { (_, t) -> tables += t; tables.size - 1 } }
        return PerformanceLoadout.Racks(
            theaters = mapOf(th.id to "own"), sets = mapOf("own" to numbered), tables = tables, options = options,
            weights = mapOf(th.id to "own"), weightSets = mapOf("own" to PerformanceLoadout.Racks.WeightSet(stores, cft)),
        )
    }

    private fun sameRacks(live: PerformanceLoadout.Racks, bundled: PerformanceLoadout.Racks, theater: String, cat: ExCatalog.Catalog): Boolean {
        val where = listOf(theater)
        return live.storeFigures(where) == bundled.storeFigures(where) && cat.aircraft.map { it.key }.distinct().filter { PLANNED.containsMatchIn(it) }.all { k ->
            live.forVariant(k, where) == bundled.forVariant(k, where) && live.cft(k, where) == bundled.cft(k, where)
        }
    }

    private val PLANNED = Regex("\\bK?F-16", RegexOption.IGNORE_CASE)

    /** `--storestest out.txt <a BMS folder>` (read only): each theater's answer, what differs from the bundled data and how long it took. */
    fun check(root: File): String = buildString {
        val bms = ExBms(root, ImportLog(root))
        val shipped = runBlocking { Repo.index().theaters }.filter { !it.imported }.map { it.id }.toSet()
        for (th in ExTheaters.load(bms)) {
            val t0 = System.currentTimeMillis()
            val a = answer(th)
            val text = Bridge.json.encodeToString(LiveStoresAnswer.serializer(), a)
            val same = !a.changed
            appendLine((if (same || th.id !in shipped) "PASS " else "FAIL ") + "${th.name} (${th.id}): ${a.aircraft.size} aircraft and ${a.weapons.size} stores not as bundled, racks ${if (a.racks == null) "as bundled" else "DIFFER"}, " +
                "${a.figures.size} stores with this theater's own figures; ${text.length / 1024} KB, ${System.currentTimeMillis() - t0} ms")
            for (x in a.aircraft.take(6)) appendLine("       aircraft ${x.key}")
            for (x in a.weapons.take(6)) appendLine("       store ${x.key}: ${x.name}")
        }
    }
}
