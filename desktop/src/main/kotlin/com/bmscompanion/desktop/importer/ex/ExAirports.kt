package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

// Airports / navaids per theater (`airports.mjs`): CampObjData + Stations+Ils.dat + ATC/*.dat + runway geometry
// (PHD/PDX/FED). Numbers are JS numbers (Double; NaN where the extractor's are NaN, written as null).

/** A station line's TACAN (`Stations+Ils.dat`): channel, band, callsign index, range, type. */
data class ExStationTacan(val channel: Double, val band: String?, val callsignIdx: Double, val rangeNm: Double, val type: Double) {
    fun toJson(): JsonElement = ExJson.obj(
        "channel" to ExJson.num(channel), "band" to (band?.let { ExJson.str(it) } ?: ExJson.UNDEFINED),
        "callsignIdx" to ExJson.num(callsignIdx), "rangeNm" to ExJson.num(rangeNm), "type" to ExJson.num(type),
    )
}

/** One line of `Stations+Ils.dat` (`parseStations`); [alternatives] the earlier lines of the same CampId. */
data class ExStation(
    val campId: Double, val label: String?, val tacan: ExStationTacan?,
    val towerUhf: String?, val towerVhf: String?, val ils: List<String?>,
    val opsUhf: String?, val groundUhf: String?, val approachUhf: String?, val lsoUhf: String?, val atisVhf: String?,
    val alternatives: List<ExStation> = emptyList(),
)

/** A pattern point of an ATC file: two figures and the altitude (`pt()`). */
data class ExAtcPt(val a: Double, val b: Double, val altFt: Double) {
    fun toJson(): JsonElement = ExJson.obj("a" to ExJson.num(a), "b" to ExJson.num(b), "altFt" to ExJson.num(altFt))
}

/** One runway entry of an ATC file. A field not set is absent (`undefined`); [points] holds a point key only once set (its value may be null). */
class ExAtcRunway {
    var dbRunway: Double? = null
    var axisTrue: Double? = null
    var hasBase: Boolean? = null
    var hasLongFinal: Boolean? = null
    var overheadSide: String? = null
    var qfu: String? = null
    var sayBase: String? = null
    var loiter: String? = null
    var longLoiter: String? = null
    /** final, base, entry, holding, longEntry, longHolding */
    val points = HashMap<String, ExAtcPt?>()
}

/** An ATC `.dat` (`parseAtc`). */
class ExAtc {
    val runways = ArrayList<ExAtcRunway>()
    var campId: Double? = null
    var activeRunways: Double? = null
    var shortPattern: Boolean? = null
    var ifrMinVisM: Double? = null
    var ifrMinCloudFt: Double? = null
    var vfrMinVisM: Double? = null
    var vfrMinCloudFt: Double? = null
    var elevationFt: Double? = null
    var file: String? = null
}

data class ExPattern(
    val overheadSide: String?, val hasBase: Boolean, val hasLongFinal: Boolean, val loiter: String?,
    /** the points the ATC entry has, absent = not given (undefined), a null value = given as zeros */
    val points: Map<String, ExAtcPt?>,
) {
    fun toJson(): JsonElement {
        fun pt(k: String): JsonElement = if (points.containsKey(k)) points[k]?.toJson() ?: JsonNull else ExJson.UNDEFINED
        return ExJson.obj(
            "overheadSide" to ExJson.str(overheadSide), "hasBase" to ExJson.bool(hasBase), "hasLongFinal" to ExJson.bool(hasLongFinal),
            "final" to pt("final"), "base" to pt("base"), "entry" to pt("entry"), "holding" to pt("holding"),
            "loiter" to ExJson.str(loiter), "longEntry" to pt("longEntry"), "longHolding" to pt("longHolding"),
        )
    }
}

data class ExRunwayEnd(val designator: String, val headingTrue: Double, val ils: String?, val pattern: ExPattern?) {
    fun toJson(): JsonElement = ExJson.obj(
        "designator" to ExJson.str(designator), "headingTrue" to ExJson.num(headingTrue), "ils" to ExJson.str(ils),
        "pattern" to (pattern?.toJson() ?: JsonNull),
    )
}

/**
 * A runway of the airport record. [lengthFt]/[widthFt] are BMS's own rectangle (header type 8); [lenEst] the estimate
 * between threshold lights where none fits. [widthFt] is written only with a rectangle, [lenEst] only when true.
 */
data class ExRunway(val dbRunway: Double, val name: String, val lengthFt: Double?, val widthFt: Double?, val lenEst: Boolean, val ends: List<ExRunwayEnd>, val strip: Boolean) {
    fun toJson(): JsonElement = ExJson.obj(
        "dbRunway" to ExJson.num(dbRunway), "name" to ExJson.str(name), "lengthFt" to ExJson.num(lengthFt),
        "widthFt" to (if (strip) ExJson.num(widthFt) else ExJson.UNDEFINED),
        "lenEst" to (if (!strip && lenEst) ExJson.bool(true) else ExJson.UNDEFINED),
        "ends" to ExJson.arr(ends.map { it.toJson() }),
    )
}

/** An airport's TACAN: its station's, or ([station]) a navaid's next to it. */
data class ExAirportTacan(val channel: Double, val band: String?, val rangeNm: Double?, val station: String? = null, val fromNavaid: Boolean = false) {
    fun toJson(): JsonElement = ExJson.obj(
        "channel" to ExJson.num(channel), "band" to (band?.let { ExJson.str(it) } ?: ExJson.UNDEFINED), "rangeNm" to ExJson.num(rangeNm),
        "station" to (if (fromNavaid) ExJson.str(station) else ExJson.UNDEFINED),
    )
}

data class ExFreqs(val towerUhf: String?, val towerVhf: String?, val groundUhf: String?, val approachUhf: String?, val opsUhf: String?, val lsoUhf: String?, val atisVhf: String?) {
    fun toJson(): JsonElement = ExJson.obj(
        "towerUhf" to ExJson.str(towerUhf), "towerVhf" to ExJson.str(towerVhf), "groundUhf" to ExJson.str(groundUhf),
        "approachUhf" to ExJson.str(approachUhf), "opsUhf" to ExJson.str(opsUhf), "lsoUhf" to ExJson.str(lsoUhf), "atisVhf" to ExJson.str(atisVhf),
    )
}

data class ExAtcInfo(val activeRunways: Double?, val shortPattern: Boolean, val ifrMinVisM: Double?, val ifrMinCloudFt: Double?, val vfrMinVisM: Double?, val vfrMinCloudFt: Double?) {
    fun toJson(): JsonElement = ExJson.obj(
        "activeRunways" to ExJson.num(activeRunways), "shortPattern" to ExJson.bool(shortPattern), "ifrMinVisM" to ExJson.num(ifrMinVisM),
        "ifrMinCloudFt" to ExJson.num(ifrMinCloudFt), "vfrMinVisM" to ExJson.num(vfrMinVisM), "vfrMinCloudFt" to ExJson.num(vfrMinCloudFt),
    )
}

/** One airport of the set (the app's `Airport`). [tacan] is mutable because a navaid next to the field can give it one. */
data class ExAirport(
    val id: Double, val name: String, val fullName: String, val icao: String?, val type: String?,
    val x: Double, val y: Double, val elevationFt: Double?,
    var tacan: ExAirportTacan?, val freqs: ExFreqs?, val atc: ExAtcInfo?, val runways: List<ExRunway>,
) {
    fun toJson(): JsonElement = ExJson.obj(
        "id" to ExJson.num(id), "name" to ExJson.str(name), "fullName" to ExJson.str(fullName), "icao" to ExJson.str(icao),
        "type" to (type?.let { ExJson.str(it) } ?: ExJson.UNDEFINED), "x" to ExJson.num(x), "y" to ExJson.num(y),
        "elevationFt" to ExJson.num(elevationFt), "tacan" to (tacan?.toJson() ?: JsonNull), "freqs" to (freqs?.toJson() ?: JsonNull),
        "atc" to (atc?.toJson() ?: JsonNull), "runways" to ExJson.arr(runways.map { it.toJson() }),
    )
}

/** A TACAN that is an objective of its own (the app's `Navaid`); [nearAirport] set when an airport takes it. */
data class ExNavaid(val campId: Double, val name: String, val objective: String, val x: Double, val y: Double, val tacan: ExStationTacan, var nearAirport: Double? = null) {
    fun toJson(): JsonElement = ExJson.obj(
        "campId" to ExJson.num(campId), "name" to ExJson.str(name), "objective" to ExJson.str(objective), "x" to ExJson.num(x), "y" to ExJson.num(y),
        "tacan" to tacan.toJson(), "nearAirport" to (nearAirport?.let { ExJson.num(it) } ?: ExJson.UNDEFINED),
    )
}

/** A city, town or village (`t`), same-name objectives within 8 nm merged. */
data class ExPlace(val n: String, val t: String, val x: Double, val y: Double) {
    fun toJson(): JsonElement = ExJson.obj("n" to ExJson.str(n), "t" to ExJson.str(t), "x" to ExJson.num(x), "y" to ExJson.num(y))
}

/** A line of `RadioMap.dat` (package/flight/agency frequencies). */
data class ExRadio(val agency: String, val uhf1: String?, val vhf: String?, val uhf2: String?) {
    fun toJson(): JsonElement = ExJson.obj("agency" to ExJson.str(agency), "uhf1" to ExJson.str(uhf1), "vhf" to ExJson.str(vhf), "uhf2" to ExJson.str(uhf2))
}

/** One runway end of a field as the ground chart takes it: its point header's place among the type 1 headers. */
data class ExGeoEnd(val order: Int, val designator: String, val rwyNo: Double, val headingTrue: Double) {
    fun toJson(): JsonElement = ExJson.obj("order" to ExJson.num(order), "designator" to ExJson.str(designator), "rwyNo" to ExJson.num(rwyNo), "headingTrue" to ExJson.num(headingTrue))
}

/**
 * What the ground chart needs on top of the airport record (`geo` in airports.mjs, handed to airfields.mjs): which
 * object class the field is, and which point header belongs to which runway end. The designators are worked out here
 * (from the threshold features), so the chart must not work them out again and risk disagreeing with the rest.
 */
data class ExFieldGeo(val ocd: Double, val ends: List<ExGeoEnd>) {
    fun toJson(): JsonElement = ExJson.obj("ocd" to ExJson.num(ocd), "ends" to ExJson.arr(ends.map { it.toJson() }))
}

/** How a field's elevation was found (for the checks; not written to the app's data). */
data class ExElevationNote(val name: String, val atc: Double?, val tld: Double?, val zones: List<Double>, val map: Double?) {
    fun toJson(): JsonElement = ExJson.obj(
        "name" to ExJson.str(name), "atc" to ExJson.num(atc), "tld" to ExJson.num(tld),
        "zones" to ExJson.arr(zones.map { ExJson.num(it) }), "map" to ExJson.num(map),
    )
}

/** `buildAirports(th)`'s answer. Maps keep the extractor's insertion order. */
class ExAirportsResult(
    val airports: List<ExAirport>,
    val navaids: List<ExNavaid>,
    val radio: List<ExRadio>,
    val places: List<ExPlace>,
    /** campId → the field's runway ends (airfields.mjs's `geo`) */
    val geo: LinkedHashMap<Double, ExFieldGeo>,
    val elevations: LinkedHashMap<Double, ExElevationNote>,
) {
    /** main.mjs's airport set `{ airports, navaids, places }` (hashed into `ap-…`) */
    fun airportSetJson(): JsonElement = ExJson.obj(
        "airports" to ExJson.arr(airports.map { it.toJson() }),
        "navaids" to ExJson.arr(navaids.map { it.toJson() }),
        "places" to ExJson.arr(places.map { it.toJson() }),
    )
    /** the radio set (hashed into `rm-…`) */
    fun radioJson(): JsonElement = ExJson.arr(radio.map { it.toJson() })
    fun geoJson(): JsonElement = ExJson.obj(
        "geo" to ExJson.arr(geo.map { (k, v) -> ExJson.arr(listOf(ExJson.num(k), v.toJson())) }),
        "elevations" to ExJson.arr(elevations.map { (k, v) -> ExJson.arr(listOf(ExJson.num(k), v.toJson())) }),
    )

    companion object {
        val EMPTY get() = ExAirportsResult(emptyList(), emptyList(), emptyList(), emptyList(), LinkedHashMap(), LinkedHashMap())
    }
}

object ExAirports {
    private val OBJ_TYPES = mapOf(1.0 to "Airbase", 2.0 to "Airstrip")
    private val PLACE_TYPES = mapOf(8.0 to "city", 28.0 to "town", 29.0 to "village")

    private fun fmtUhf(v: String?): String? = if (v.isNullOrEmpty() || v == "0") null else Js.toFixed(Js.number(v) / 1000, if (Js.truthy(Js.number(v) % 100)) 3 else 2)
    private fun fmtIls(v: String?): String? = if (v.isNullOrEmpty() || v == "0") null else Js.toFixed(Js.number(v) / 100, 2)

    private val HASHES = Regex("^#+${Js.S}*")
    private val RULE = Regex("^[-=]+\\z")
    private val NOT_A_LABEL = Regex("^(file format|<|revised|added|navaids)", RegexOption.IGNORE_CASE)
    private val DIGITS = Regex("^\\d+\\z")

    /** `parseStations(file)`: `Stations+Ils.dat` by CampId (the last line of a CampId kept, the earlier ones as its alternatives). */
    fun parseStations(bms: ExBms, file: String?): LinkedHashMap<Double, ExStation> {
        val out = LinkedHashMap<Double, ExStation>()
        val text = bms.readText(file, latin1 = true)
        if (text.isNullOrEmpty()) return out
        var lastComment: String? = null
        for (raw in Js.lines(text)) {
            val line = Js.trim(raw)
            if (line.isEmpty()) continue
            if (line.startsWith("#")) {
                val c = Js.trim(line.replaceFirst(HASHES, ""))
                if (c.isNotEmpty() && !RULE.containsMatchIn(c) && !NOT_A_LABEL.containsMatchIn(c)) lastComment = c
                continue
            }
            val f = Js.splitWs(line)
            if (f.size < 12 || !DIGITS.containsMatchIn(f[0])) continue
            fun at(i: Int) = f.getOrNull(i)
            val id = Js.number(f[0])
            val ch = Js.number(f[1])
            val rec = ExStation(
                campId = id,
                label = lastComment,
                tacan = if (ch > 0 && !(ch == 1.0 && Js.number(f[4]) == 0.0)) ExStationTacan(ch, f[2], Js.number(f[3]), Js.number(f[4]), Js.number(f[5])) else null,
                towerUhf = fmtUhf(at(6)), towerVhf = fmtUhf(at(7)),
                ils = listOf(fmtIls(at(8)), fmtIls(at(9)), fmtIls(at(10)), fmtIls(at(11))),
                opsUhf = fmtUhf(at(12)), groundUhf = fmtUhf(at(13)), approachUhf = fmtUhf(at(14)), lsoUhf = fmtUhf(at(15)), atisVhf = fmtUhf(at(16)),
            )
            // A theater's file can give one campaign ID twice (Israel 1545, 2734; Balkans and EF2000 2677): the last is
            // kept as before, with the earlier ones beside it for stationFor to choose between.
            val prev = out[id]
            out[id] = if (prev != null) rec.copy(alternatives = prev.alternatives + prev.copy(alternatives = emptyList())) else rec
            lastComment = null
        }
        return out
    }

    private val GENERIC = setOf("CARRIER", "AIRBASE", "AIRFIELD", "AIRPORT", "AIRSTRIP", "INTL", "INTERNATIONAL", "BASE", "USS", "THE")
    private val NON_AZ = Regex("[^A-Z]+")

    /**
     * The station record for an objective, where the theater's file lists its campaign ID more than once. Israel's gives
     * 2734 twice: first "USS CARL VINSON CVN70" (TACAN 10X, UHF 270.2), then "Chinese Carrier - CV-16 Liaoning" (14X,
     * 272.2), a copy of the line meant for the Liaoning's own objective (2733 "Carrier Type 001", which has none). Keeping
     * the last, as a plain map does, gave the Vinson the Liaoning's name and radios. So the record whose own comment names
     * the objective wins; when none or several do (Balkans' two Wasps, 2677), the last is kept, as it always was.
     * Which of two records Falcon BMS itself uses for one ID is NOT TESTED (it needs the sim running); the theater's own
     * navaid list prints both under the Vinson's name, with the 10X line first.
     */
    fun stationFor(st: ExStation?, objectiveName: String?): ExStation? {
        if (st == null || st.alternatives.isEmpty()) return st
        fun words(s: String?) = (s ?: "").uppercase().split(NON_AZ).filter { it.length >= 3 && it !in GENERIC }
        val own = words(objectiveName).toSet()
        val all = st.alternatives + st.copy(alternatives = emptyList())
        val naming = all.filter { r -> words(r.label).any { it in own } }
        return if (naming.size == 1) naming[0] else st
    }

    private val INFO = Regex("^#[*]*INFO${Js.S}+(-?\\d+)", RegexOption.IGNORE_CASE)
    private val TRAIL_HASH = Regex("#+\\z")
    private val RUNWAY_HEAD = Regex("^RUNWAY:", RegexOption.IGNORE_CASE)
    private val BASE_HEAD = Regex("^BASE\\z", RegexOption.IGNORE_CASE)
    private val LONG_HEAD = Regex("^LONG\\z", RegexOption.IGNORE_CASE)

    /** `parseAtc(file)`: ATC .dat, values positional but always preceded by a descriptive comment. Null when missing. */
    fun parseAtc(bms: ExBms, file: String): ExAtc? {
        val text = bms.readText(file, latin1 = true)
        if (text.isNullOrEmpty()) return null
        val atc = ExAtc()
        var label = ""
        var rwy: ExAtcRunway? = null
        var section = "top"
        var elevation: Double? = null
        for (raw in Js.lines(text)) {
            val line = Js.trim(raw)
            if (line.isEmpty()) continue
            val info = INFO.find(line)
            if (info != null) { elevation = Js.number(info.groupValues[1]); continue }
            if (line.startsWith("#")) {
                val c = Js.trim(line.replaceFirst(HASHES, "").replaceFirst(TRAIL_HASH, ""))
                if (RUNWAY_HEAD.containsMatchIn(c)) { rwy = ExAtcRunway(); atc.runways += rwy; section = "main"; continue }
                if (BASE_HEAD.containsMatchIn(c)) { section = "base"; continue }
                if (LONG_HEAD.containsMatchIn(c)) { section = "long"; continue }
                if (c.isNotEmpty()) label = c.lowercase()
                continue
            }
            val vals = Js.splitWs(line).map { Js.number(it) }
            fun pt(): ExAtcPt? = if (vals.size >= 3 && (Js.truthy(vals[0]) || Js.truthy(vals[1]) || Js.truthy(vals[2]))) ExAtcPt(vals[0], vals[1], Js.round(vals[2])) else null
            val r = rwy
            if (r == null) {
                when {
                    label.startsWith("campid") -> atc.campId = vals[0]
                    label.startsWith("number of active runways") -> atc.activeRunways = Js.round(vals[0])
                    label.startsWith("force closer vfr") -> atc.shortPattern = vals[0] == 1.0
                    label.startsWith("ifr minimum visibility") -> atc.ifrMinVisM = Js.round(vals[0])
                    label.startsWith("ifr minimum cloud") -> atc.ifrMinCloudFt = Js.round(vals[0])
                    label.startsWith("vfr minimum visibility") -> atc.vfrMinVisM = Js.round(vals[0])
                    label.startsWith("vfr minimum cloud") -> atc.vfrMinCloudFt = Js.round(vals[0])
                }
                continue
            }
            val long = section == "long"
            when {
                label.startsWith("database runway") -> r.dbRunway = vals[0]
                label.startsWith("runway axis") -> r.axisTrue = vals[0]
                label.startsWith("has \"base\"") -> r.hasBase = vals[0] == 1.0
                label.startsWith("has \"long final\"") -> r.hasLongFinal = vals[0] == 1.0
                label.startsWith("overhead side") -> r.overheadSide = if (vals[0] < 0) "Left" else "Right"
                label.startsWith("qfu") -> r.qfu = Js.pad(Js.str(vals[0]), 2)
                label.startsWith("final pt") -> r.points["final"] = pt()
                label.startsWith("say base") -> r.sayBase = when (vals[0]) { 1.0 -> "Right"; 2.0 -> "Left"; else -> null }
                label.startsWith("base pt") -> r.points["base"] = pt()
                label.startsWith("entry pt") -> r.points[if (long) "longEntry" else "entry"] = pt()
                label.startsWith("holding pt") -> r.points[if (long) "longHolding" else "holding"] = pt()
                label.startsWith("loiter turn") -> { val v = if (vals[0] < 0) "Left" else "Right"; if (long) r.longLoiter = v else r.loiter = v }
            }
        }
        atc.elevationFt = elevation?.let { Js.round(it) }
        return atc
    }

    private val DAT = Regex("\\.dat\\z", RegexOption.IGNORE_CASE)

    private fun loadAtcDir(th: ExTheater): LinkedHashMap<Double, ExAtc> {
        val bms = th.bms
        val dir = bms.findFileCI(th.terrDataDir, "ATC") ?: Js.join(bms.data, "TerrData/ATC")
        val byCamp = LinkedHashMap<Double, ExAtc>()
        val names = bms.list(dir)
        if (names == null) { bms.log.warn("airports: no ATC folder for ${th.id} (${dir}); the fields have no patterns"); return byCamp }
        for (f in names) {
            if (!DAT.containsMatchIn(f)) continue
            val atc = parseAtc(bms, Js.join(dir, f)) ?: continue
            val c = atc.campId ?: continue
            atc.file = f
            byCamp[c] = atc
        }
        return byCamp
    }

    private fun rad(d: Double) = (d * Math.PI) / 180
    private fun norm360(d: Double) = ((d % 360) + 360) % 360

    /** A type 1 point header of a field (one runway end's taxi network), as runwayGeometry reads it. */
    class Header(val order: Int, val hdg: Double, val rwyNo: Double, val lateral: Double, val f: DoubleArray, val r: DoubleArray, val p2: ExEN?)
    class Feat(val name: String, val e: Double, val n: Double)
    class Strip(val rwyNo: Double, val lengthFt: Double, val widthFt: Double, val mid: ExEN, val axis: Double)
    /** A field's runway geometry (`runwayGeometry`): headers, features, rectangles and what each rectangle measures. */
    class Geometry(val headers: List<Header>, val feats: List<Feat>, val rects: List<List<ExEN>>, val strips: List<Strip>)

    /** `endPairs(c)`: a runway rectangle's corners with one end's pair first and the other end's after it (Sabiha Gokcen's start along the side). */
    fun <T> endPairs(c: List<T>, e: (T) -> Double, n: (T) -> Double): List<T> {
        val across = Js.hypot(e(c[1]) - e(c[0]), n(c[1]) - n(c[0]))
        val along = Js.hypot((e(c[2]) + e(c[3]) - e(c[0]) - e(c[1])) / 2, (n(c[2]) + n(c[3]) - n(c[0]) - n(c[1])) / 2)
        return if (across > along && across > 2000) listOf(c[1], c[2], c[3], c[0]) else c
    }

    /** `courseFor(h, des, geo, axisTrue)`: the true course of an end whose header states 0 and means nothing by it (Korce, Novo Mesto); null where the header's stands. */
    private fun courseFor(h: Header, des: String, geo: Geometry, axisTrue: Double?): Double? {
        if (h.hdg != 0.0 || geo.feats.isEmpty() || geo.strips.size != 1) return null
        val num = Js.parseInt(des) * 10
        fun off(a: Double) = Math.abs(((a - num) % 360 + 540) % 360 - 180)
        val axis = geo.strips[0].axis
        val back = norm360(axis + 180)
        val best = if (off(axis) <= off(back)) axis else back
        if (off(0.0) < 30) return null
        return if (off(best) < 30) best else if (axisTrue != null && off(axisTrue) < 30) norm360(axisTrue) else null
    }

    /** `runwayGeometry(th, db, ocdIdx)`; null without the field's OCD folder. */
    fun runwayGeometry(th: ExTheater, db: ExDb, ocdIdx: Double): Geometry? {
        val bms = th.bms
        val id = Js.pad(Js.str(ocdIdx), 5)
        val dir = bms.ocdDir(th, ocdIdx) ?: return null
        val phd = bms.parseRecords(bms.findFileCI(dir, "PHD_$id.XML"), "PHD") ?: ExRecords()
        val pd = bms.parseRecords(bms.findFileCI(dir, "PDX_$id.XML"), "PD") ?: ExRecords()
        val fed = bms.parseRecords(bms.findFileCI(dir, "FED_$id.XML"), "FED") ?: ExRecords()
        val feats = fed.records.map { f ->
            val c = db.ct[f.n("FeatureCtIdx")]
            val name = if (c != null) db.fcd[c.n("EntityIdx")]?.get("Name")?.takeIf { it.isNotEmpty() } ?: "" else ""
            Feat(name, f.n("OffsetX"), f.n("OffsetY"))
        }
        val headers = phd.records.filter { it.n("Type") == 1.0 }.mapIndexed { order, h ->
            val pts = pd.slice(h.n("FirstPtIdx"), h.n("FirstPtIdx") + h.n("PointCount"))
            val hd = rad(h.n("Data"))
            val f = doubleArrayOf(StrictMath.sin(hd), StrictMath.cos(hd))
            val r = doubleArrayOf(StrictMath.cos(hd), -StrictMath.sin(hd))
            val p2 = pts.firstOrNull { it.n("Type") == 2.0 } ?: pts.firstOrNull()
            val lateral = if (p2 != null) p2.n("OffsetX") * r[0] + p2.n("OffsetY") * r[1] else 0.0
            Header(order, norm360(h.n("Data")), h.n("RunwayNumber"), lateral, f, r, p2?.let { ExEN(it.n("OffsetX"), it.n("OffsetY")) })
        }
        // each runway's rectangle (a point header of type 8, its first four runway-edge points: one end's pair, then the
        // other's), as airfields.mjs draws it: where the field's elevation is read when its ATC file gives none
        val rectHeaders = phd.records.filter { it.n("Type") == 8.0 }.map { h ->
            h.n("RunwayNumber") to pd.slice(h.n("FirstPtIdx"), h.n("FirstPtIdx") + h.n("PointCount"))
                .filter { it.n("Type") == 8.0 }.take(4).map { ExEN(it.n("OffsetX"), it.n("OffsetY")) }
        }.filter { it.second.size == 4 }.map { (no, c) -> no to endPairs(c, { it.e }, { it.n }) }
        val rects = rectHeaders.map { it.second }
        // and what each measures, exactly as airfields.mjs's buildRunways measures it for the ground charts (the middle of
        // one end's pair of corners to the middle of the other's; the width across the first pair) — the figure BMS's own
        // ground charts print in metres ("2745 X 45 M" at Osan is 9,004 × 149 ft)
        val strips = rectHeaders.map { (rwyNo, c) ->
            val a = ExEN((c[0].e + c[1].e) / 2, (c[0].n + c[1].n) / 2)
            val b = ExEN((c[2].e + c[3].e) / 2, (c[2].n + c[3].n) / 2)
            Strip(
                rwyNo,
                lengthFt = Js.round(Js.hypot(b.e - a.e, b.n - a.n)),
                widthFt = Js.round(Js.hypot(c[1].e - c[0].e, c[1].n - c[0].n)),
                mid = ExEN((a.e + b.e) / 2, (a.n + b.n) / 2),
                axis = norm360((StrictMath.atan2(b.e - a.e, b.n - a.n) * 180) / Math.PI),
            )
        }
        return Geometry(headers, feats, rects, strips)
    }

    /** `(a, b) => x(a) - x(b)` as Array.prototype.sort takes it (NaN as equal) */
    private fun <T> jsBy(x: (T) -> Double) = Comparator<T> { a, b -> val d = x(a) - x(b); if (d.isNaN() || d == 0.0) 0 else if (d < 0) -1 else 1 }

    /**
     * The runway rectangle a pair of runway ends belongs to: one of the field's type 8 headers, its own RunwayNumber first
     * (parallel strips share a course — Osan's 09L and 09R), lying along the ends' course, the nearest to their centre
     * line (an end BMS gives no reciprocal finds the same rectangle as its other end would). A field with one rectangle has
     * one runway, so an end whose own record is off — a taxi network stating course 0 (Novo Mesto), or one laid for a
     * strip at another angle (Al-Muzabin's "18/36" on its 14/32 rectangle, Wujah Al Hajar, Kastoria in Hellas) — is on
     * that one. Null where the field has none that fits.
     */
    private fun stripFor(h: Header, geo: Geometry): Strip? {
        val free = geo.strips
        fun fits(list: List<Strip>): Strip? = list
            .filter { s -> val d = Math.abs(((s.axis - h.hdg) % 180 + 180) % 180); Math.min(d, 180 - d) < 15 }
            .map { s -> s to Math.abs(s.mid.e * h.r[0] + s.mid.n * h.r[1] - h.lateral) }
            .filter { it.second < 400 }
            .sortedWith(jsBy { it.second })
            .firstOrNull()?.first
        return fits(free.filter { it.rwyNo == h.rwyNo }) ?: fits(free) ?: (if (free.size == 1) free[0] else null)
    }

    private val THR = Regex("THR${Js.S}*([0-3]?\\d[LRC]?)${Js.B}", RegexOption.IGNORE_CASE)
    private val LIGHTS = Regex("lights", RegexOption.IGNORE_CASE)

    /** Threshold features named "... Runway THR 31L" lying on this header's centerline. */
    private fun designatorFor(h: Header, geo: Geometry): String? {
        var best: Pair<String, Double>? = null
        for (t in geo.feats) {
            val m = THR.find(t.name)
            if (m == null || LIGHTS.containsMatchIn(t.name)) continue
            val lat = t.e * h.r[0] + t.n * h.r[1]
            val des = m.groupValues[1].uppercase()
            val num = Js.parseInt(des)
            val expected = Js.round(h.hdg / 10).let { if (Js.truthy(it)) it else 36.0 }
            val diff = Math.min(Math.abs(num - expected), 36 - Math.abs(num - expected))
            if (diff > 2 || Math.abs(lat - h.lateral) > 120) continue
            if (best == null || Math.abs(lat - h.lateral) < best.second) best = (if (des.length == 1) "0$des" else des) to Math.abs(lat - h.lateral)
        }
        return best?.first
    }

    /**
     * Which runway end each of a station line's four ILS frequencies serves, as Falcon BMS itself works it out (read out
     * of `Falcon BMS.exe` with its pdb, 4.38.1):
     * - `ATCBrain::ATCBrain` takes the field's number of runways from the objective class (OCD `DataRate`, held to 2) and
     *   walks its type 1 point headers in PHD order (`NextHeaderIdx`, which `LoadClassTable` sets to the next record of the
     *   same file), filing each under its `RunwayNumber` q: the first as the runway's header 0, any later one as header 1.
     * - `TacanList::TuneILS` takes frequency slot s as runway s / 2's header s % 2, and `NavigationSystem::SetIlsData` flies
     *   that header's first point to its next one with the localizer at the OTHER header's first point
     *   (`ATCBrain::GetOppositeRunway`), naming the runway from the other header's heading and landing pattern ("%02dL").
     * - `ATCBrain::FindBestLandingRunway` agrees from the other side: landing on runway q's header j asks
     *   `TacanList::ILSFreqForRwy` for slot 2q + (1 - j).
     * So slot 2q is the end of runway q's second header, slot 2q + 1 its first's: within each RunwayNumber the PHD order is
     * swapped. A runway with one header serves no slot (its other end does not exist to the sim), nor does a runway past
     * the count. Returns header order → slot.
     */
    fun ilsEnds(headers: List<Header>, runways: Double): Map<Int, Int> {
        val out = HashMap<Int, Int>()
        val count = Math.min(if (runways > 0) runways else 2.0, 2.0)
        var q = 0
        while (q < count) {
            val list = headers.filter { it.rwyNo == q.toDouble() }
            if (list.size >= 2) {
                out[list[list.size - 1].order] = 2 * q
                out[list[0].order] = 2 * q + 1
            }
            q++
        }
        return out
    }

    /**
     * The ATC file's entry for a runway end (its QFU and its pattern): the one on the end's own runway (Database Runway
     * "Number" = the header's RunwayNumber) whose axis lies along the end's heading. The ATC files do not keep the PHD
     * order (Aviano's lists 05 first and its PHD the 230° end first). An entry with no axis is taken by place.
     */
    private fun atcRunwayFor(atc: ExAtc?, h: Header): ExAtcRunway? {
        val list = atc?.runways ?: emptyList()
        fun along(r: ExAtcRunway): Boolean { val a = r.axisTrue ?: return false; return Math.abs(((a - h.hdg) % 360 + 540) % 360 - 180) < 30 }
        val byPlace = list.getOrNull(h.order)
        // a header stating course 0 says nothing (Novo Mesto, Korce): it keeps the entry at its place
        if (!Js.truthy(h.hdg)) return byPlace
        return list.firstOrNull { r -> r.dbRunway.let { it != null && it == h.rwyNo } && along(r) } ?: list.firstOrNull { along(it) }
            ?: (if (byPlace != null && byPlace.axisTrue == null) byPlace else null)
    }

    private val LIGHTS_THR = Regex("lights${Js.S}*THR", RegexOption.IGNORE_CASE)
    private val RUNWAY_THR = Regex("runway${Js.S}*THR", RegexOption.IGNORE_CASE)
    private val RUNWAY_ANY = Regex("runway|rwy", RegexOption.IGNORE_CASE)

    private fun jsMax(l: List<Double>): Double = l.fold(Double.NEGATIVE_INFINITY) { a, b -> if (a.isNaN() || b.isNaN()) Double.NaN else Math.max(a, b) }
    private fun jsMin(l: List<Double>): Double = l.fold(Double.POSITIVE_INFINITY) { a, b -> if (a.isNaN() || b.isNaN()) Double.NaN else Math.min(a, b) }

    private fun runwayLength(h: Header, geo: Geometry): Double? {
        fun on(rx: Regex) = geo.feats.filter { rx.containsMatchIn(it.name) }.filter { Math.abs(it.e * h.r[0] + it.n * h.r[1] - h.lateral) < 120 }
        for (rx in listOf(LIGHTS_THR, RUNWAY_THR, RUNWAY_ANY)) {
            val list = on(rx)
            if (list.size >= 2) {
                val along = list.map { it.e * h.f[0] + it.n * h.f[1] }
                val len = jsMax(along) - jsMin(along)
                if (len > 1000) return Js.round(len / 10) * 10
            }
        }
        return null
    }

    private class End(val h: Header, var des: String, val hdgTrue: Double, val ils: String?, val pattern: ExPattern?, val byStrip: Boolean)
    private class OcdType(val type: Double, val name: String?, val runways: Double)

    private val ICAO_IN = Regex("\\(([A-Z0-9]{4})\\)")
    private val ICAO_TAIL = Regex("${Js.S}*\\([A-Z0-9]{4}\\)${Js.S}*\\z")
    private val ICAO_ANY = Regex("\\([A-Z0-9]{4}\\)")
    private val NON_AZ09 = Regex("[^a-z0-9]+")
    private val CARRIER = Regex("(^|${Js.S})(CV|CVN|LHD|USS|TAKR|Carrier)${Js.B}", RegexOption.IGNORE_CASE)
    private val LRC_END = Regex("[LRC]\\z")

    /**
     * `buildAirports(th)`: the theater's airports, navaids, radio map and places, and the runway geometry the ground
     * charts take ([ExAirportsResult.geo]). Never throws: what cannot be read is logged and left out (a theater without
     * CampObjData.XML and without a readable start has none).
     */
    fun build(th: ExTheater, log: com.bmscompanion.desktop.importer.ImportLog = th.bms.log): ExAirportsResult {
        return try { buildInner(th) } catch (e: Exception) { log.fail("airports: ${th.id}", e); ExAirportsResult.EMPTY }
    }

    private fun buildInner(th: ExTheater): ExAirportsResult {
        val bms = th.bms
        val db = ExDb.load(th)
        // BMS's own list of the theater's objectives, or its campaign start's where that list is another theater's
        val found = ExCampObjects.of(th, db)
        val objs = found.objs
        if (objs.isEmpty()) { bms.log.fail("airports: ${th.id} has no CampObjData.XML and no campaign start in its campaign folder"); return ExAirportsResult.EMPTY }
        if (found.instead) bms.log.warn("objectives from ${found.source}, not CampObjData.XML: ${found.note}") else bms.log.info("objectives from ${found.source}: ${found.note}")
        val stations = parseStations(bms, bms.findFileCI(th.campaignDir, "Stations+Ils.dat"))
        val atcByCamp = loadAtcDir(th)
        // BMS's own terrain, for the fields whose ATC file gives no elevation (ExElevation)
        val terrain = ExTerrainSampler.open(th)
        try {
            // and BMS's levelling of it under the airbases, which wins over both
            val lev = ExLevelling.of(th)
            val elevations = LinkedHashMap<Double, ExElevationNote>()

            val ocdCache = HashMap<Double, OcdType?>()
            fun readOcdType(ocd: Double): OcdType? {
                val dir = bms.ocdDir(th, ocd) ?: return null
                val rec = bms.parseRecords(bms.findFileCI(dir, "OCD_${Js.pad(Js.str(ocd), 5)}.XML"), "OCD")?.get(ocd) ?: return null
                val c = db.ct[rec.n("CtIdx")]
                // DataRate is the field's number of runways to the sim (ATCBrain's constructor reads it as such: 1 or 2 at the
                // fields, 7 on the carriers, held to 2), which decides how many ILS slots it serves (ilsEnds)
                return if (c != null && c.n("Domain") == 3.0 && c.n("Class") == 4.0) OcdType(c.n("Type"), rec["Name"], rec.n("DataRate").let { if (Js.truthy(it)) it else 0.0 }) else null
            }
            fun ocdType(ocd: Double): OcdType? {
                if (!ocdCache.containsKey(ocd)) ocdCache[ocd] = readOcdType(ocd)
                return ocdCache[ocd]
            }

            val airports = ArrayList<ExAirport>()
            val geoByCamp = LinkedHashMap<Double, ExFieldGeo>()
            val navaids = ArrayList<ExNavaid>()
            class RawPlace(val n: String, var t: String, var x: Double, var y: Double) { var k = 1 }
            val placeRaw = ArrayList<RawPlace>()
            // Every field's own objective name (1.4.1). A station line's comment is only a label, and it can name another
            // field: Korea's line for CampId 947 (Sangwon Highwaystrip) says "# Songwhan Highway Strip", the name of objective
            // 925, which has no line at all. A comment naming another field is not this one's full name (nor where its ICAO
            // code comes from). BMS's genuine other names (Kumi for Gumi, Koksan for Kangdong) name no objective, so they stay.
            fun fieldKey(s: String?) = (s ?: "").replace(ICAO_ANY, "").lowercase().replace(NON_AZ09, "")
            val fieldByName = HashMap<String, Double>()
            for (o in objs.values) {
                val t = ocdType(o.ocd)
                if (t != null && OBJ_TYPES[t.type] != null && o.name.isNotEmpty() && !fieldByName.containsKey(fieldKey(o.name))) fieldByName[fieldKey(o.name)] = o.campId
            }
            fun namesAnother(label: String, campId: Double): Boolean { val c = fieldByName[fieldKey(label)]; return c != null && c != campId }

            for (o in objs.values) {
                val t = ocdType(o.ocd)
                val placeKind = t?.let { PLACE_TYPES[it.type] }
                if (placeKind != null && o.name.isNotEmpty()) placeRaw += RawPlace(Js.trim(o.name.replace("&amp;", "&")), placeKind, o.x, o.y)
                val st = stationFor(stations[o.campId], o.name)
                val objType = t?.let { OBJ_TYPES[it.type] }
                if (t == null || objType == null) {
                    if (st?.tacan != null && st.towerUhf == null) navaids += ExNavaid(o.campId, st.label?.takeIf { it.isNotEmpty() } ?: o.name, o.name, Js.round(o.x), Js.round(o.y), st.tacan)
                    continue
                }
                val ownLabel = if (st?.label != null && st.label.isNotEmpty() && !namesAnother(st.label, o.campId)) st.label else null
                val icao = (ICAO_IN.find(o.name) ?: ownLabel?.let { ICAO_IN.find(it) })?.groupValues?.get(1)?.takeIf { it.isNotEmpty() }
                val atc = atcByCamp[o.campId]
                val geo = runwayGeometry(th, db, o.ocd)
                if (!(geo != null && geo.headers.isNotEmpty()) && st?.towerUhf == null && st?.towerVhf == null) continue
                val runways = ArrayList<ExRunway>()
                if (geo != null && geo.headers.isNotEmpty()) {
                    // which end each ILS frequency serves: the sim's own rule (ilsEnds), PHD order swapped within each RunwayNumber
                    val ilsSlot = ilsEnds(geo.headers, t.runways)
                    val ends = geo.headers.map { h ->
                        val atcRwy = atcRunwayFor(atc, h)
                        val des = designatorFor(h, geo) ?: atcRwy?.qfu?.takeIf { it.isNotEmpty() }
                            ?: Js.pad(Js.str(Js.round(h.hdg / 10).let { if (Js.truthy(it)) it else 36.0 }), 2)
                        val course = courseFor(h, des, geo, atcRwy?.axisTrue)
                        End(
                            h, des, Js.round((course ?: h.hdg) * 10) / 10,
                            if (st != null && ilsSlot.containsKey(h.order)) st.ils[ilsSlot.getValue(h.order)]?.takeIf { it.isNotEmpty() } else null,
                            atcRwy?.let { a ->
                                ExPattern(a.overheadSide, a.hasBase == true, a.hasLongFinal == true, a.loiter, a.points.toMap())
                            },
                            byStrip = course != null,
                        )
                    }
                    // add L/R suffix for parallel runways without named thresholds
                    val byNum = LinkedHashMap<String, MutableList<End>>()
                    for (e in ends) byNum.getOrPut(e.des.replaceFirst(LRC_END, "")) { ArrayList() } += e
                    for (list in byNum.values) {
                        if (list.size == 2 && !LRC_END.containsMatchIn(list[0].des) && !(list[0].h.rwyNo == list[1].h.rwyNo)) {
                            list.sortWith(jsBy { it.h.lateral })
                            list[0].des += "L"; list[1].des += "R"
                        }
                    }
                    geoByCamp[o.campId] = ExFieldGeo(o.ocd, ends.map { ExGeoEnd(it.h.order, it.des, it.h.rwyNo, it.hdgTrue) })
                    val groups = LinkedHashMap<Double, MutableList<End>>()
                    for (e in ends) groups.getOrPut(e.h.rwyNo) { ArrayList() } += e
                    for ((rwyNo, list) in groups) {
                        // split same runway number into pairs of reciprocal headings
                        val pairs = ArrayList<MutableList<End>>()
                        val used = HashSet<End>()
                        for (a in list) {
                            if (a in used) continue
                            used += a
                            val b = list.firstOrNull { x -> x !in used && Math.abs(((x.hdgTrue - a.hdgTrue + 360) % 360) - 180) < 10 && (Math.abs(x.h.lateral + a.h.lateral) < 200 || x.byStrip && a.byStrip) }
                            if (b != null) used += b
                            pairs += if (b != null) mutableListOf(a, b) else mutableListOf(a)
                        }
                        for (p in pairs) {
                            p.sortWith(jsBy { Js.parseInt(it.des) })
                            // the length and width are BMS's own runway rectangle's (the ground chart's, to the foot); only a field
                            // with none that fits keeps the old estimate between the threshold lights (often thousands of feet
                            // short: Souda's 8,800 for 10,990), marked lenEst. A ship (no features at all) has no strip: its
                            // rectangle is the deck's approach path, and the estimate finds nothing on it either.
                            val strip = if (geo.feats.isNotEmpty()) stripFor(p[0].h, geo) else null
                            val est = if (strip != null) null else runwayLength(p[0].h, geo)
                            runways += ExRunway(
                                dbRunway = rwyNo, name = p.joinToString("/") { it.des },
                                lengthFt = strip?.lengthFt ?: est, widthFt = strip?.widthFt, lenEst = est != null,
                                ends = p.map { ExRunwayEnd(it.des, it.hdgTrue, it.ils, it.pattern) }, strip = strip != null,
                            )
                        }
                    }
                }
                val isCarrier = CARRIER.containsMatchIn(o.name)
                if (isCarrier && runways.isNotEmpty()) {
                    val ends = runways.flatMap { it.ends }.filter { !it.ils.isNullOrEmpty() }
                    runways.clear()
                    runways += ExRunway(0.0, "Deck", null, null, false, ends.map { it.copy(designator = "Deck " + it.designator, pattern = null) }, strip = false)
                }
                val tld = if (isCarrier || geo == null || geo.feats.isEmpty()) null else ExTerrainSampler.levelledUnder(lev, terrain, o.x, o.y, geo.rects)
                val mapGround = if (isCarrier || geo == null || geo.feats.isEmpty()) null else ExTerrainSampler.groundUnder(terrain, o.x, o.y, geo.rects)
                elevations[o.campId] = ExElevationNote(o.name, atc?.elevationFt, tld?.ft, tld?.zones ?: emptyList(), mapGround)
                val atcElev = atc?.elevationFt
                airports += ExAirport(
                    id = o.campId,
                    name = Js.trim(o.name.replace(ICAO_TAIL, "")),
                    fullName = ownLabel ?: o.name,
                    icao = icao,
                    type = if (isCarrier) "Carrier" else objType,
                    x = Js.round(o.x), y = Js.round(o.y),
                    // the level BMS flattens the field's runways to (TerrainRelatedData/TLD_<CampId>.TPB); else the ATC
                    // file's figure; where it has none, or 0 (Hellas's placeholder: Kasteli is 1,180 ft up), the ground BMS
                    // puts the jet on, its height map under the runways. A ship has none: it is told by having no features
                    // at all, as the ground charts tell it (the Falklands type their whole fleet "Airbase")
                    elevationFt = tld?.ft ?: (if ((atcElev ?: 0.0) != 0.0) null else mapGround) ?: atcElev,
                    tacan = st?.tacan?.let { ExAirportTacan(it.channel, it.band, if (Js.truthy(it.rangeNm)) it.rangeNm else null) },
                    freqs = st?.let { ExFreqs(it.towerUhf, it.towerVhf, it.groundUhf, it.approachUhf, it.opsUhf, it.lsoUhf, it.atisVhf) },
                    atc = atc?.let { ExAtcInfo(it.activeRunways, it.shortPattern ?: false, it.ifrMinVisM, it.ifrMinCloudFt, it.vfrMinVisM, it.vfrMinCloudFt) },
                    runways = runways,
                )
            }
            // Radio map (package/flight/agency frequencies)
            val radio = ArrayList<ExRadio>()
            val rm = bms.readText(bms.findFileCI(th.campaignDir, "RadioMap.dat"), latin1 = true) ?: ""
            for (raw in Js.lines(rm)) {
                val line = Js.trim(raw)
                if (line.isEmpty() || line.startsWith("//")) continue
                val f = line.split(',').map(Js::trim)
                if (f.size < 4) continue
                fun fr(v: String) = if (DIGITS.containsMatchIn(v)) fmtUhf(v) else null
                radio += ExRadio(f[0], fr(f[1]), fr(f[2]), fr(f[3]))
            }
            // Many 4.38 airbases carry their TACAN as a separate navaid objective next to the field.
            for (a in airports) {
                var best: ExNavaid? = null
                var bestD = 0.0
                for (n in navaids) {
                    val d = Js.hypot(n.x - a.x, n.y - a.y)
                    if (d < 6076 * 4 && (best == null || d < bestD)) { best = n; bestD = d }
                }
                if (best != null && a.tacan == null) a.tacan = ExAirportTacan(best.tacan.channel, best.tacan.band, if (Js.truthy(best.tacan.rangeNm)) best.tacan.rangeNm else null, best.name, fromNavaid = true)
                if (best != null) best.nearAirport = a.id
            }
            val sorted = airports.sortedWith { a, b -> ExCollate.compare(a.name, b.name) }
            // Cities are made of several objectives with the same name: merge same-name places within 8 nm.
            val places = ArrayList<RawPlace>()
            val rank = mapOf("city" to 0, "town" to 1, "village" to 2)
            for (p in placeRaw) {
                val hit = places.firstOrNull { q -> q.n == p.n && Js.hypot(q.x - p.x, q.y - p.y) < 8 * 6076 }
                if (hit != null) {
                    hit.k++; hit.x += (p.x - hit.x) / hit.k; hit.y += (p.y - hit.y) / hit.k
                    if (rank.getValue(p.t) < rank.getValue(hit.t)) hit.t = p.t
                } else places += RawPlace(p.n, p.t, p.x, p.y)
            }
            val placeList = places.map { ExPlace(it.n, it.t, Js.round(it.x), Js.round(it.y)) }
                .sortedWith { a, b -> (rank.getValue(a.t) - rank.getValue(b.t)).takeIf { it != 0 } ?: ExCollate.compare(a.n, b.n) }
            return ExAirportsResult(sorted, navaids, radio, placeList, geoByCamp, elevations)
        } finally {
            terrain?.close()
        }
    }
}
