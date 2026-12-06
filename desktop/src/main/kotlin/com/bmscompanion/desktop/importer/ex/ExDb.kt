package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement

/**
 * A theater's object database as the extractor's `loadDb` loads it (`db.mjs`), with the fallback to the default (KTO)
 * files BMS uses: each class table from the theater's `objectdir`, else `Data/TerrData/Objects`.
 *
 * The tables are [ExRecords] (sparse by Num, fields as strings, `+rec.Field` = [ExRec.n]). [tacref] is keyed by the
 * entry's ClassTable number (a JS number: NaN when it is not one). Get one through [ExDb.load], which keeps the last
 * few per install ([ExBms.dbCache]).
 */
class ExDb internal constructor(
    val bms: ExBms,
    val ct: ExRecords, val vcd: ExRecords, val wcd: ExRecords, val wld: ExRecords, val acd: ExRecords, val swd: ExRecords,
    val rcd: ExRecords, val fcd: ExRecords, val ocd: ExRecords, val ssd: ExRecords, val ucd: ExRecords,
    /** files.bmsRack */
    val bmsRackFile: String?,
    val racks: RackData,
    val acdataDir: String,
    val acTypes: List<String>,
    /** files.tacref */
    val tacrefFile: String,
    val tacref: LinkedHashMap<Double, TacRef>,
    /** files.tacrefObjects: the class table a TacRef file was written against (the Objects folder beside it) */
    val tacrefObjects: String?,
    /** whether that is this theater's own objectdir */
    val tacrefOwn: Boolean,
) {
    private var tacrefHome: ExDb? = null

    /** `db[name]` for a table name ("ct", "vcd", "wcd", …) */
    fun table(name: String): ExRecords? = when (name) {
        "ct" -> ct; "vcd" -> vcd; "wcd" -> wcd; "wld" -> wld; "acd" -> acd; "swd" -> swd; "rcd" -> rcd
        "fcd" -> fcd; "ocd" -> ocd; "ssd" -> ssd; "ucd" -> ucd; else -> null
    }

    /** BmsRack.dat: racks (definerack) and hardpoint groups (definegroup → addpylon → addrack), each in the file's order. */
    class RackData(val racks: LinkedHashMap<String, Rack>, val groups: LinkedHashMap<String, Group>) {
        /** the racks as `Object.values(racks)` lists them (a JS object puts integer-like names first, ascending) */
        fun racksInJsOrder(): List<Rack> = ExJson.keyOrder(racks.keys).map { racks.getValue(it) }
        fun groupsInJsOrder(): List<Group> = ExJson.keyOrder(groups.keys).map { groups.getValue(it) }
        fun toJson(): JsonElement = ExJson.obj(
            "racks" to ExJson.obj(racks.map { (k, v) -> k to v.toJson() }),
            "groups" to ExJson.obj(groups.map { (k, v) -> k to v.toJson() }),
        )
    }
    class Rack(val name: String) {
        var ct = 0.0; var stations = 1.0
        val wids = LinkedHashSet<Double>(); val swds = LinkedHashSet<Double>(); val wclasses = LinkedHashSet<String>()
        var any = false; var sms: String? = null
        fun toJson(): JsonElement = ExJson.obj(
            "name" to ExJson.str(name), "ct" to ExJson.num(ct), "stations" to ExJson.num(stations),
            "wids" to ExJson.arr(wids.map { ExJson.num(it) }), "swds" to ExJson.arr(swds.map { ExJson.num(it) }),
            "wclasses" to ExJson.strings(wclasses.toList()), "any" to ExJson.bool(any), "sms" to ExJson.str(sms),
        )
    }
    class Pylon { var ct = 0.0; var sms: String? = null; val racks = ArrayList<String>()
        fun toJson(): JsonElement = ExJson.obj("ct" to ExJson.num(ct), "sms" to ExJson.str(sms), "racks" to ExJson.strings(racks)) }
    class Group(val name: String) { val pylons = ArrayList<Pylon>()
        fun toJson(): JsonElement = ExJson.obj("name" to ExJson.str(name), "pylons" to ExJson.arr(pylons.map { it.toJson() })) }

    /** One TacRef entry (`parseTacRef`). */
    class TacRef(
        val num: Double, val category: Double, val subCategory: Double, val ct: Double, val name: String, val pic: String?,
        val sections: List<Pair<String?, List<String>>>, val description: String,
        val rwrName: String?, val rwrImage: Double, val rwrIndex: Double,
    ) {
        fun toJson(): JsonElement = ExJson.obj(
            "num" to ExJson.num(num), "category" to ExJson.num(category), "subCategory" to ExJson.num(subCategory), "ct" to ExJson.num(ct),
            "name" to ExJson.str(name), "pic" to ExJson.str(pic),
            "sections" to ExJson.arr(sections.map { (t, l) -> ExJson.obj("title" to ExJson.str(t), "lines" to ExJson.strings(l)) }),
            "description" to ExJson.str(description),
            "rwr" to ExJson.obj("name" to ExJson.str(rwrName), "image" to ExJson.num(rwrImage), "index" to ExJson.num(rwrIndex)),
        )
    }

    /** `readAcdata(db, name)`'s figures. */
    class Acdata(
        val file: String, val fm: String?,
        val emptyWeightLbs: Double?, val internalFuelLbs: Double?, val wingAreaSqft: Double?, val maxG: Double?, val aoaMax: Double?,
        val maxVcasKts: Double?, val cornerVcasKts: Double?, val minVcasKts: Double?, val lengthFt: Double?, val spanFt: Double?,
        val maxRollDeg: Double?, val hasCft: Boolean, val cftEmptyLbs: Double?, val cftFuelLbs: Double?, val cftDrag: Double?,
        val chaff: Double?, val flares: Double?, val hardpointGroups: List<String>,
    ) {
        fun toJson(): JsonElement = ExJson.obj(
            "file" to ExJson.str(file), "fm" to ExJson.str(fm), "emptyWeightLbs" to ExJson.num(emptyWeightLbs),
            "internalFuelLbs" to ExJson.num(internalFuelLbs), "wingAreaSqft" to ExJson.num(wingAreaSqft), "maxG" to ExJson.num(maxG),
            "aoaMax" to ExJson.num(aoaMax), "maxVcasKts" to ExJson.num(maxVcasKts), "cornerVcasKts" to ExJson.num(cornerVcasKts),
            "minVcasKts" to ExJson.num(minVcasKts), "lengthFt" to ExJson.num(lengthFt), "spanFt" to ExJson.num(spanFt),
            "maxRollDeg" to ExJson.num(maxRollDeg), "hasCft" to ExJson.bool(hasCft), "cftEmptyLbs" to ExJson.num(cftEmptyLbs),
            "cftFuelLbs" to ExJson.num(cftFuelLbs), "cftDrag" to ExJson.num(cftDrag), "chaff" to ExJson.num(chaff),
            "flares" to ExJson.num(flares), "hardpointGroups" to ExJson.strings(hardpointGroups),
        )
    }

    /** `ctName(db, n)`: the class-table row's name by what it is: its entity record's (EntityType 5 = VCD, a vehicle; 6 = WCD, a weapon). */
    fun ctName(n: Double): String? {
        val c = ct[n] ?: return null
        val table = when (c.n("EntityType")) { 5.0 -> vcd; 6.0 -> wcd; else -> return null }
        return table[c.n("EntityIdx")]?.get("Name")?.let(Js::trim)
    }

    /** `tacrefHomeDb(db)`: the database a borrowed TacRef was written for (its own Objects folder), loaded once. */
    fun tacrefHomeDb(): ExDb? {
        if (tacrefOwn || tacrefObjects == null) return null
        if (tacrefHome == null) tacrefHome = load(bms, tacrefObjects, Js.join(bms.data, "Sim"), Js.dirname(tacrefFile))
        return tacrefHome
    }

    /** `readAcdata(db, name)`: a handful of scalar values out of an aircraft .txtpb flight model; null without one. */
    fun readAcdata(name: String?): Acdata? {
        if (name.isNullOrEmpty()) return null
        val file = bms.findFileCI(acdataDir, "$name.txtpb") ?: bms.findFileCI(Js.join(bms.data, "Sim", "Acdata"), "$name.txtpb") ?: return null
        val t = bms.readText(file, latin1 = true) ?: return null
        fun scalar(k: String): Double? = Regex("(?m)^${Js.S}*$k:${Js.S}*([-\\d.]+)").find(t)?.let { Js.number(it.groupValues[1]) }
        val hp = ArrayList<String>()
        Regex("hardpoints${Js.S}*\\{([\\s\\S]*?)is_external_hardpoint").find(t)?.let { block ->
            for (m in Regex("hardpoint_grp:${Js.S}*\"([^\"]*)\"").findAll(block.groupValues[1])) hp += m.groupValues[1]
        }
        val chaff = Regex("chaff_dispencer${Js.S}*\\{[\\s\\S]*?decoys:${Js.S}*(\\d+)").findAll(t).map { Js.number(it.groupValues[1]) }.toList()
        val flare = Regex("flare_dispencer${Js.S}*\\{[\\s\\S]*?decoys:${Js.S}*(\\d+)").findAll(t).map { Js.number(it.groupValues[1]) }.toList()
        fun sumOrNull(l: List<Double>) = l.fold(0.0) { a, b -> a + b }.let { if (Js.truthy(it)) it else null }
        return Acdata(
            file = Js.basename(file),
            fm = Regex("(?m)^fmtype:${Js.S}*(\\w+)").find(t)?.groupValues?.get(1)?.takeIf { it.isNotEmpty() },
            emptyWeightLbs = scalar("empty_weight_lbs"), internalFuelLbs = scalar("internal_fuel_lbs"), wingAreaSqft = scalar("area_sqft"),
            maxG = scalar("max_g"), aoaMax = scalar("aoa_max_player_deg"), maxVcasKts = scalar("max_vcas_kts"),
            cornerVcasKts = scalar("corner_vcas_kts"), minVcasKts = scalar("min_vcas_kts"), lengthFt = scalar("length_ft"),
            spanFt = scalar("span_ft"), maxRollDeg = scalar("max_roll_deg"),
            // conformal fuel tanks: whether the jet can carry them, and what they weigh, hold and drag when it does
            hasCft = Regex("(?m)^${Js.S}*has_cft:${Js.S}*true").containsMatchIn(t),
            cftEmptyLbs = scalar("cft_empty_weight"), cftFuelLbs = scalar("cft_fuel"), cftDrag = scalar("cft_drag"),
            chaff = sumOrNull(chaff), flares = sumOrNull(flare), hardpointGroups = hp,
        )
    }

    /** `listAcdataFiles(db)` */
    fun listAcdataFiles(): List<String> = bms.list(acdataDir)?.toList() ?: emptyList()

    companion object {
        /** `loadDb(th)` */
        fun load(th: ExTheater): ExDb = load(th.bms, th.objectDir, th.simDir, th.terrDataDir)

        /** `loadDb({ objectDir, simDir, terrDataDir })` */
        fun load(bms: ExBms, objectDir: String, simDir: String, terrDataDir: String): ExDb {
            val key = "$objectDir|$simDir|$terrDataDir"
            synchronized(bms.dbCache) { bms.dbCache[key]?.let { return it } }
            val defaultObj = Js.join(bms.data, "TerrData/Objects")
            val defaultSim = Js.join(bms.data, "Sim")
            fun objFile(name: String) = bms.findFileCI(objectDir, name) ?: bms.findFileCI(defaultObj, name)
            fun rec(n: String, tag: String): ExRecords {
                val f = objFile(n)
                return bms.parseRecords(f, tag) ?: ExRecords() // a table the install lacks is empty, silently, as in db.mjs (4.38.2 has no Falcon4_OCD.xml)
            }
            val bmsRack = objFile("BmsRack.dat")
            val acdataDir = bms.findFileCI(simDir, "Acdata") ?: Js.join(defaultSim, "Acdata")
            val typesFile = bms.findFileCI(acdataDir, "AcTypes.lst") ?: Js.join(defaultSim, "Acdata/AcTypes.lst")
            val acTypes = Js.lines(bms.readText(typesFile, latin1 = true) ?: "").map(Js::trim).filterIndexed { i, s -> s.isNotEmpty() || i == 0 }
            val tacrefFile = bms.findFileCI(terrDataDir, "TacRefDB.xml") ?: Js.join(bms.data, "TerrData/TacRefDB.xml")
            // the class table a TacRef file was written against: the Objects folder beside it (Data/TerrData/TacRefDB.xml →
            // Data/TerrData/Objects). Many theaters borrow another's TacRef, whose ClassTable numbers then name rows of a
            // table that is not theirs (`tacrefFor` in catalog.mjs).
            val tacrefObjects = bms.findFileCI(Js.dirname(tacrefFile), "Objects")
            val db = ExDb(
                bms,
                ct = rec("Falcon4_CT.xml", "CT"), vcd = rec("Falcon4_VCD.xml", "VCD"), wcd = rec("Falcon4_WCD.xml", "WCD"),
                wld = rec("Falcon4_WLD.xml", "WLD"), acd = rec("Falcon4_ACD.xml", "ACD"), swd = rec("Falcon4_SWD.xml", "SWD"),
                rcd = rec("Falcon4_RCD.xml", "RCD"), fcd = rec("Falcon4_FCD.xml", "FCD"), ocd = rec("Falcon4_OCD.xml", "OCD"),
                ssd = rec("Falcon4_SSD.xml", "SSD"), ucd = rec("Falcon4_UCD.xml", "UCD"),
                bmsRackFile = bmsRack, racks = parseBmsRack(bms.readText(bmsRack, latin1 = true) ?: ""),
                acdataDir = acdataDir, acTypes = acTypes,
                tacrefFile = tacrefFile, tacref = parseTacRef(bms, tacrefFile),
                tacrefObjects = tacrefObjects,
                tacrefOwn = tacrefObjects != null && Js.resolve(tacrefObjects).lowercase() == Js.resolve(objectDir).lowercase(),
            )
            synchronized(bms.dbCache) { bms.dbCache[key] = db }
            return db
        }

        private val COMMENT = Regex("#${Js.DOT}*\\z")
        private val SPLIT = Regex("[${Js.WS},]+")

        /** `parseBmsRack(text)` */
        fun parseBmsRack(text: String): RackData {
            val racks = LinkedHashMap<String, Rack>(); val groups = LinkedHashMap<String, Group>()
            var rack: Rack? = null; var group: Group? = null; var pylon: Pylon? = null
            for (raw in Js.lines(text)) {
                val line = Js.trim(raw.replace(COMMENT, ""))
                if (line.isEmpty()) continue
                val words = line.split(SPLIT).filter { it.isNotEmpty() }
                if (words.isEmpty()) continue // a line of commas: the extractor would stop on it
                val kw = words[0].lowercase()
                val rest = words.drop(1)
                fun at0() = rest.getOrNull(0)
                when (kw) {
                    "definerack" -> { val r = Rack(at0() ?: "undefined"); racks[r.name] = r; rack = r; group = null; pylon = null }
                    "definegroup" -> { val g = Group(at0() ?: "undefined"); groups[g.name] = g; group = g; rack = null; pylon = null }
                    "rackct" -> rack?.ct = Js.number(at0())
                    "rackstations" -> rack?.stations = Js.number(at0())
                    "racksmsname" -> rack?.sms = rest.joinToString(" ")
                    "addwid" -> rack?.let { r -> rest.forEach { r.wids += Js.number(it) } }
                    "addswd" -> rack?.let { r -> rest.forEach { r.swds += Js.number(it) } }
                    "addwclass" -> rack?.let { r -> rest.forEach { r.wclasses += it.lowercase() } }
                    "addany" -> rack?.any = true
                    "addpylon" -> group?.let { g -> val p = Pylon(); g.pylons += p; pylon = p }
                    "pylonct" -> pylon?.ct = Js.number(at0())
                    "pylonsmsname" -> pylon?.sms = rest.joinToString(" ")
                    "addrack" -> pylon?.racks?.add(at0() ?: "undefined")
                    else -> {}
                }
            }
            return RackData(racks, groups)
        }

        private val WCLASS = listOf("aim", "rocket", "bomb", "gun", "ecm", "tank", "agm", "harm", "sam", "gbu", "camera")
        /** `wclassName(n)` (n as JS takes `+n`) */
        fun wclassName(n: Double): String = if (n.isNaN() || n < 0 || n != Math.floor(n) || n >= WCLASS.size) "other" else WCLASS[n.toInt()]

        private val TACREF = Regex("<TacRefData Num=\"(\\d+)\">([\\s\\S]*?)</TacRefData>")
        private val CATEGORY = Regex("<CategoryData Num=\"\\d+\">([\\s\\S]*?)</CategoryData>")
        private val TWO_WS = Regex("${Js.S}{2,}")
        private val WS_RUN = Regex("${Js.S}+")

        private fun parseTacRef(bms: ExBms, file: String): LinkedHashMap<Double, TacRef> {
            val x = bms.readText(file, latin1 = true)
            val byCt = LinkedHashMap<Double, TacRef>()
            if (x == null) return byCt
            fun g(b: String, t: String): String? = Regex("<$t>([\\s\\S]*?)</$t>").find(b)?.let { Js.trim(ExBms.decodeEntities(it.groupValues[1])) }
            for (m in TACREF.findAll(x)) {
                val b = m.groupValues[2]
                val main = g(b, "MainData") ?: ""
                val cats = ArrayList<Pair<String?, List<String>>>()
                for (c in CATEGORY.findAll(b)) {
                    val title = g(c.groupValues[1], "CategoryTitle")
                    val desc = g(c.groupValues[1], "CategoryDescription") ?: ""
                    cats += title to Js.lines(desc).map(Js::trim)
                }
                val rwrBlock = g(b, "RwrData") ?: ""
                val entry = TacRef(
                    num = Js.number(m.groupValues[1]),
                    category = Js.numOrZero(g(main, "CategoryId")),
                    subCategory = Js.numOrZero(g(main, "SubCategoryId")),
                    ct = Js.numOrZero(g(main, "ClassTable")),
                    name = (g(main, "Name") ?: "").replace(TWO_WS, " "),
                    pic = g(main, "PicName"),
                    sections = cats,
                    description = Js.trim((g(b, "DescriptionData") ?: "").replace(WS_RUN, " ")),
                    rwrName = g(rwrBlock, "Name"), rwrImage = Js.numOrZero(g(rwrBlock, "Image")), rwrIndex = Js.numOrZero(g(rwrBlock, "Index")),
                )
                if (!byCt.containsKey(entry.ct)) byCt[entry.ct] = entry
            }
            return byCt
        }

        /** A record table as the extractor's sparse array would stringify, for hashing in the parity check. */
        fun tableJson(r: ExRecords): JsonElement = r.toJson()
    }
}
