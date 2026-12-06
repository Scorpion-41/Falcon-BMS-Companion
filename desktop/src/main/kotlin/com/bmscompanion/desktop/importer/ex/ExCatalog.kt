package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * The aircraft and weapons catalogue of one theater (`catalog.mjs`, `buildCatalog`): the flyable aircraft, their
 * stations and the stores each may carry, and every store they name. Values keep the extractor's JS meaning: a figure
 * the class table leaves empty is null, one it cannot read is NaN (written as null), so the rows stringify as the
 * extractor's do ([ExJson]).
 */
object ExCatalog {
    val AC_ROLES = mapOf(
        1 to "Airplane", 2 to "Attack", 3 to "AWACS", 4 to "Bomber", 5 to "Electronic Warfare", 6 to "Fighter", 7 to "Multirole",
        8 to "Surveillance", 9 to "Reconnaissance", 10 to "Tanker", 11 to "Transport", 12 to "ELINT",
    )

    private val TACREF_WEAPON_CAT = mapOf(
        8410 to "AAM_IR", 8420 to "AAM_RADAR", 8430 to "ANTI_SHIP", 8440 to "ARM", 8450 to "AGM", 8460 to "SAM", 8470 to "ATGM",
        8510 to "BOMB_GP", 8520 to "BOMB_LGB", 8530 to "BOMB_GUIDED", 8540 to "BOMB_CLUSTER", 8550 to "BOMB_INCENDIARY", 8560 to "BOMB_SPECIAL", 8570 to "BOMB_NUCLEAR",
        8610 to "FUEL_TANK", 8620 to "RECON_POD", 8630 to "ECM_POD", 8640 to "CM_POD", 8650 to "TARGETING_POD", 8660 to "ROCKETS", 8670 to "AVIONICS_POD",
    )

    private val GUIDANCE_FLAGS = listOf(1 to "Anti-radiation", 2 to "IR / Heat", 4 to "Radar", 8 to "Laser", 16 to "TV / EO", 32 to "Rear aspect", 64 to "Command / SARH")

    /** a JS number as an integer key of an object (`OBJ[n]`): null unless it is a whole number */
    fun intKey(d: Double): Int? = if (d.isNaN() || d.isInfinite() || d != Math.floor(d) || Math.abs(d) > 1e9) null else d.toInt()

    /** `ToInt32(x)` (what `x & b` does to a number) */
    fun toInt32(d: Double): Int = if (d.isNaN() || d.isInfinite()) 0 else (java.math.BigDecimal(d).toBigInteger().toLong() and 0xFFFFFFFFL).toInt()

    /** `x >>> 0` */
    fun toUint32(d: Double): Long = if (d.isNaN() || d.isInfinite()) 0 else (java.math.BigDecimal(d).toBigInteger().toLong() and 0xFFFFFFFFL)

    /** `num(v)`: null for a missing or empty field, else `Number(v)` (NaN when it is not a number) */
    fun num(v: String?): Double? = if (v == null || v == "") null else Js.number(v)

    private fun guidanceText(g: Double): List<String> { val i = toInt32(g); return GUIDANCE_FLAGS.filter { (b, _) -> (i and b) != 0 }.map { it.second } }

    private val NUCLEAR = Regex("^B${Js.S}?(28|43|53|57|61|83)${Js.B}")

    private fun weaponCategory(ct: ExRec, w: ExRec, swd: ExRec?, tac: ExDb.TacRef?): String {
        if (tac != null) intKey(tac.subCategory)?.let { TACREF_WEAPON_CAT[it] }?.let { return it }
        val cls = swd?.let { ExDb.wclassName(it.n("WpnClass")) }
        val gNum = w.n("Guidance").let { if (Js.truthy(it)) it else 0.0 }
        val g = toInt32(gNum)
        val d = ct.n("Domain"); val k = ct.n("Class"); val t = ct.n("Type"); val s = ct.n("SubType")
        if (cls == "gun" || (d == 1.0 && k == 8.0 && t == 3.0)) return "GUN"
        if (d == 1.0 && k == 8.0 && t == 5.0) return "ROCKETS"
        if (d == 2.0 && k == 7.0) {
            if (t == 6.0) {
                if (s == 1.0) return if ((g and 4) != 0 || (g and 64) != 0) "AAM_RADAR" else "AAM_IR"
                if (s == 2.0) return if ((g and 1) != 0) "ARM" else "AGM"
                if (s == 3.0) return "ANTI_SHIP"
                if (s == 5.0) return "SAM"
                return "MISSILE_OTHER"
            }
            if (t == 2.0) {
                if (NUCLEAR.containsMatchIn(w["Name"] ?: "undefined")) return "BOMB_NUCLEAR"
                return when (s) { 1.0 -> "BOMB_GP"; 2.0 -> "BOMB_LGB"; 3.0 -> "BOMB_GP"; 4.0 -> "BOMB_GUIDED"; 5.0 -> "BOMB_CLUSTER"; else -> "BOMB_GP" }
            }
            if (t == 3.0) return when (s) {
                1.0 -> "ECM_POD"; 2.0 -> "CM_POD"; 5.0, 6.0 -> "TARGETING_POD"; 8.0, 9.0, 10.0, 11.0 -> "AVIONICS_POD"; 12.0 -> "GUN_POD"; else -> "AVIONICS_POD"
            }
            if (t == 4.0) return "FUEL_TANK"
            if (t == 7.0) return "RECON_POD"
            if (t == 8.0) return if (s == 2.0) "ROCKETS" else "GUN"
        }
        if (cls == "tank") return "FUEL_TANK"
        if (cls == "ecm") return "ECM_POD"
        if (cls == "camera") return "RECON_POD"
        return "OTHER"
    }

    // ---------------------------------------------------------------- tacrefFor

    private val PARENS = Regex("\\([^)]*\\)")
    private val BLK = Regex("${Js.B}Blk${Js.B}", RegexOption.IGNORE_CASE)
    private val B_DIGIT = Regex("${Js.B}B(?=\\d)")
    private val WORD_SPLIT = Regex("[${Js.WS}/]+")
    private val NOT_WORD = Regex("[^a-z0-9+]")
    private val NOT_ALNUM = Regex("[^a-z0-9]")
    private val DIGIT = Regex("\\d")
    private val LETTER = Regex("[a-z]")
    private val PAREN_GROUP = Regex("\\(([^)]*)\\)")
    private val WS_RUN = Regex("${Js.S}+")

    /** `nameWords(s)`: a name as words, for comparing an object with a TacRef entry */
    fun nameWords(s: String?): List<String> = (s ?: "").replace(PARENS, " ").replace(BLK, "Block").replace(B_DIGIT, "Block ")
        .split(WORD_SPLIT).map { it.lowercase().replace(NOT_WORD, "") }.filter { it.isNotEmpty() }

    /** Borrowed links the rules would refuse but that are the same store under another name (reviewed, 1.3.9) */
    private val SAME_STORE = mapOf("AIM-120C5" to "AIM-120C AMRAAM", "AIM-2000" to "IRIS-T", "KEPD350 TAURUS" to "Taurus KEPD 350")

    /**
     * `tacrefFor(db, ct, name)`: the TacRef entry BMS links to class-table row [ct], or null. A borrowed TacRef keeps the
     * link only for the same object (the same name in both tables, or the entry's name word for word, or a weapon's
     * designation).
     */
    fun tacrefFor(db: ExDb, ct: Double, name: String): ExDb.TacRef? {
        val tac = db.tacref[ct] ?: return null
        if (db.tacrefOwn) return tac
        if (SAME_STORE[name] == tac.name) return tac
        val home = db.tacrefHomeDb()
        val ours = db.ctName(ct) ?: name
        val theirs = home?.ctName(ct)
        fun norm(s: String?) = (s ?: "").lowercase().replace(NOT_ALNUM, "")
        if (!theirs.isNullOrEmpty() && norm(theirs) == norm(ours)) return tac
        val a = nameWords(name); val b = nameWords(tac.name)
        if (a.isNotEmpty() && a.size <= b.size && a.withIndex().all { (i, w) -> w == b[i] }) return tac
        if (db.ct[ct]?.n("EntityType") == 6.0) {
            fun des(s: String?): List<String> {
                val t = Js.trim(s ?: "")
                val first = t.split(WS_RUN)[0]
                return (listOf(first) + PAREN_GROUP.findAll(s ?: "").map { it.groupValues[1] })
                    .map { it.lowercase().replace(NOT_ALNUM, "") }.filter { DIGIT.containsMatchIn(it) && LETTER.containsMatchIn(it) }
            }
            val theirsDes = des(tac.name).toSet()
            if (des(name).any { it in theirsDes }) return tac
        }
        return null
    }

    private val EDGES = Regex("^[-*_.${Js.WS}]+|[-*_.${Js.WS}]+$")
    private val WHOLE = Regex("^(free(${Js.S}*slot)?|none|empty|unused|n/?a|aircraft)$", RegexOption.IGNORE_CASE)
    private val PLACEHOLDER = Regex("placeholder", RegexOption.IGNORE_CASE)

    /** `isPlaceholderName(name)`: an empty slot ("*free", "--Free Slot--", "", "none" …), never listed. */
    fun isPlaceholderName(name: String?): Boolean {
        val n = stripEdges(Js.trim(name ?: ""))
        return n.isEmpty() || WHOLE.matches(n) || PLACEHOLDER.containsMatchIn(n)
    }
    // `(name || '').trim().replace(/^[-*_.\s]+|[-*_.\s]+$/g, '')`
    private fun stripEdges(s: String): String = s.replace(EDGES, "")

    private val NOT_REAL = Regex("^(- No Weapon|R${Js.S}|Empty w/Pylon)")

    private fun isRealWeapon(w: ExRec?, ct: ExRec?): Boolean {
        if (w == null || ct == null) return false
        if (isPlaceholderName(w["Name"]?.let(Js::trim) ?: "")) return false
        if (NOT_REAL.containsMatchIn(w["Name"] ?: "undefined")) return false
        if (ct.n("Domain") == 1.0 && ct.n("Class") == 8.0 && ct.n("Type") == 4.0) return false // racks
        return true
    }

    private fun rackAccepts(rack: ExDb.Rack?, wid: Double, swdIdx: Double, cls: String?): Boolean {
        if (rack == null) return false
        return rack.any || rack.wids.contains(wid) || rack.swds.contains(swdIdx) || (!cls.isNullOrEmpty() && rack.wclasses.contains(cls))
    }

    private val GROUP_HEAD = Regex("^[a-z0-9+.]+?-(?=[0-9a-z])", RegexOption.IGNORE_CASE)
    private val DASHES = Regex("[-_]")

    private fun prettyGroup(g: String?): String? {
        if (g.isNullOrEmpty() || g == "0") return null
        return g.replaceFirst(GROUP_HEAD, "").replace(DASHES, " ")
    }

    // ---------------------------------------------------------------- rows

    class Weapon(
        val key: String, val name: String, val category: String,
        val weightLbs: Double?, val drag: Double?, val rangeKm: Double?, val blastRadiusFt: Double?,
        val guidance: List<String>, val guidanceCode: Double, val simClass: String?, val simName: String?,
        val hitAir: Double, val hitLowAir: Double, val hitGround: Double, val hitNaval: Double,
        val strength: Double?, val tacrefNum: Double?, val pic: String?,
    )

    /** One store a station takes: a fixed station's has no rack at all (the key is absent), a list's names one or null. */
    class StationWeapon(val key: String, val max: Double, val rack: String?, val hasRack: Boolean) {
        fun toJson(): JsonElement = ExJson.obj(
            "key" to ExJson.str(key), "max" to ExJson.num(max), "rack" to (if (hasRack) ExJson.str(rack) else ExJson.UNDEFINED),
        )
    }

    class Station(val n: Int, val label: String, val group: String?, val fixed: Boolean, val list: String?, val weapons: List<StationWeapon>)

    class Gun(val weapon: String, val name: String, val rounds: Double) {
        fun toJson(): JsonElement = ExJson.obj("weapon" to ExJson.str(weapon), "name" to ExJson.str(name), "rounds" to ExJson.num(rounds))
    }

    class Aircraft(
        val key: String, val name: String, val family: String?, val role: String, val ctIdx: Double,
        /** the variant's `datFile`: [ExJson.UNDEFINED] when AcTypes.lst has no such line */
        val datFile: JsonElement,
        val spec: JsonObject,
        val gun: Gun?, val stations: List<Station>, val tacrefNum: Double?, val pic: String?,
    )

    class Catalog(val aircraft: List<Aircraft>, val weapons: List<Weapon>, val db: ExDb)

    private fun buildWeapon(db: ExDb, wid: Double): Weapon? {
        val w = db.wcd[wid] ?: return null
        val ct = db.ct[w.n("CtIdx")]
        if (!isRealWeapon(w, ct)) return null
        ct!!
        val swd = db.swd[ct.n("MoverDefinitionData")]
        val name = Js.trim(w["Name"]!!)
        val tac = tacrefFor(db, w.n("CtIdx"), name)
        val g = w.n("Guidance").let { if (Js.truthy(it)) it else 0.0 }
        return Weapon(
            key = ExBms.slug(w["Name"]!!), name = name, category = weaponCategory(ct, w, swd, tac),
            weightLbs = num(w["Weight"]), drag = num(w["Drag"]), rangeKm = num(w["Range"]), blastRadiusFt = num(w["BlastRadius"]),
            guidance = guidanceText(g), guidanceCode = g,
            simClass = swd?.let { ExDb.wclassName(it.n("WpnClass")) }, simName = swd?.get("WpnName"),
            hitAir = w.n("Hit_Air"), hitLowAir = w.n("Hit_LowAir"),
            hitGround = jsMax(w.n("Hit_NoMove"), w.n("Hit_Wheeled"), w.n("Hit_Tracked")), hitNaval = w.n("Hit_Naval"),
            strength = num(w["Strength"]), tacrefNum = tac?.num, pic = tac?.pic,
        )
    }

    private fun jsMax(vararg v: Double): Double = if (v.any { it.isNaN() }) Double.NaN else v.max()

    /** `buildCatalog(th)` */
    fun build(th: ExTheater): Catalog {
        val db = ExDb.load(th)
        val weapons = LinkedHashMap<String, Weapon>()
        fun useWeapon(wid: Double): Weapon? {
            val rec = buildWeapon(db, wid) ?: return null
            if (!weapons.containsKey(rec.key)) weapons[rec.key] = rec
            return rec
        }
        val aircraft = ArrayList<Aircraft>()
        val seen = HashSet<String>()
        for (c in db.ct.records) {
            if (c.n("Domain") != 2.0 || c.n("Class") != 7.0 || c.n("Type") != 1.0 || c.n("EntityType") != 5.0) continue
            val v = db.vcd[c.n("EntityIdx")] ?: continue
            val flags = toUint32(v.n("Flags"))
            if ((flags and 0x40000000L) == 0L) continue
            val acd = db.acd[c.n("MoverDefinitionData")]
            // `db.acTypes[+acd.AirframeDatIdx + 1]`: null without an ACD record, undefined past the list
            var datUndefined = false
            val datName: String? = if (acd == null) null else {
                val i = intKey(acd.n("AirframeDatIdx") + 1)
                if (i != null && i >= 0 && i < db.acTypes.size) db.acTypes[i] else { datUndefined = true; null }
            }
            val name = Js.trim(v["Name"] ?: "undefined")
            if (isPlaceholderName(name)) continue
            val dedupeKey = name + "|" + (datName ?: if (datUndefined) "undefined" else "null")
            if (!seen.add(dedupeKey)) continue

            val fm = db.readAcdata(datName)
            val groups = fm?.hardpointGroups ?: emptyList()
            val stations = ArrayList<Station>()
            var gun: Gun? = null
            for (i in 0 until 16) {
                val idx = v["WpnOrHpIdx_$i"] ?: continue
                val cnt = v["WpnCount_$i"] ?: continue
                val count = Js.number(cnt)
                if (count != 255.0) {
                    val rec = useWeapon(Js.number(idx)) ?: continue
                    if (rec.category == "GUN" || rec.simClass == "gun") gun = Gun(rec.key, rec.name, count * 10)
                    else stations += Station(i, prettyGroup(groups.getOrNull(i))?.takeIf { it.isNotEmpty() } ?: "Station $i", groups.getOrNull(i)?.takeIf { it.isNotEmpty() }, true, null,
                        listOf(StationWeapon(rec.key, count, null, hasRack = false)))
                    continue
                }
                val list = db.wld[Js.number(idx)] ?: continue
                val groupName = groups.getOrNull(i) ?: "undefined"
                val group = db.racks.groups[groupName]
                val allowed = ArrayList<StationWeapon>()
                for (j in 0 until 64) {
                    val widS = list["WpnIdx_$j"] ?: break
                    val wid = Js.number(widS)
                    val rec = useWeapon(wid) ?: continue
                    var max = list["WpnCount_$j"].let { if (it.isNullOrEmpty()) 1.0 else Js.number(it) }
                    var viaRack: String? = null
                    if (group != null) {
                        val w = db.wcd[wid]!!
                        val wct = db.ct[w.n("CtIdx")]
                        val swdIdx = wct?.n("MoverDefinitionData") ?: -1.0
                        val cls = rec.simClass
                        var best = 0.0
                        for (p in group.pylons) for (rn in p.racks) {
                            val r = db.racks.racks[rn]
                            if (rackAccepts(r, wid, swdIdx, cls)) { if (r!!.stations > best) { best = r.stations; viaRack = r.sms?.takeIf { it.isNotEmpty() } ?: rn } }
                        }
                        if (best == 0.0) continue // no rack on this hardpoint can mount it
                        max = best
                    }
                    if (allowed.none { it.key == rec.key }) allowed += StationWeapon(rec.key, max, viaRack, hasRack = true)
                }
                val listName = list["Name"]?.takeIf { it.isNotEmpty() }
                if (allowed.isNotEmpty()) stations += Station(i, prettyGroup(groups.getOrNull(i))?.takeIf { it.isNotEmpty() } ?: listName ?: "Station $i",
                    groups.getOrNull(i)?.takeIf { it.isNotEmpty() }, false, listName, allowed)
            }

            val radarIdx = v.n("RadarIdx")
            val radar = db.rcd[radarIdx]
            val tac = tacrefFor(db, c.n("Num"), name)
            val datJson: JsonElement = if (datUndefined) ExJson.UNDEFINED else ExJson.str(datName)
            val maxAlt = v["MaxAlt"]; val cruiseAlt = v["CruiseAlt"]
            val spec = ExJson.obj(
                "datFile" to datJson,
                "crew" to ExJson.num(num(v["NumberOfCrew"])),
                "inService" to ExJson.num(num(v["InServiceStart"])),
                "maxSpeedKts" to ExJson.num(num(v["MaxSpeed"])),
                "ceilingFt" to ExJson.num(if (!maxAlt.isNullOrEmpty()) Js.number(maxAlt) * 100 else null),
                "cruiseAltFt" to ExJson.num(if (!cruiseAlt.isNullOrEmpty()) Js.number(cruiseAlt) * 100 else null),
                "maxWeightLbs" to ExJson.num(num(v["MaxWeight"])),
                "emptyWeightLbs" to ExJson.num(fm?.emptyWeightLbs ?: num(v["EmptyWeight"])),
                "internalFuelLbs" to ExJson.num(fm?.internalFuelLbs ?: num(v["FuelWeight"])),
                "rcs" to ExJson.num(num(v["RadarCs"])),
                "radar" to (if (radar != null && radarIdx > 0) ExJson.obj(
                    "name" to (radar["Name"]?.let { ExJson.str(it) } ?: ExJson.UNDEFINED),
                    "detectionNm" to ExJson.num(num(radar["DetectionRange"])), "scanWidthDeg" to ExJson.num(num(radar["ScanWidth"])),
                ) else kotlinx.serialization.json.JsonNull),
                "fm" to (if (fm != null) ExJson.obj(
                    "type" to ExJson.str(fm.fm), "maxG" to ExJson.num(fm.maxG), "aoaMax" to ExJson.num(fm.aoaMax), "maxVcasKts" to ExJson.num(fm.maxVcasKts),
                    "cornerKts" to ExJson.num(fm.cornerVcasKts), "lengthFt" to ExJson.num(fm.lengthFt), "spanFt" to ExJson.num(fm.spanFt),
                    "wingAreaSqft" to ExJson.num(fm.wingAreaSqft), "chaff" to ExJson.num(fm.chaff), "flares" to ExJson.num(fm.flares),
                ) else kotlinx.serialization.json.JsonNull),
            )
            aircraft += Aircraft(
                key = ExBms.slug(name), name = name, family = v["NCTR"]?.takeIf { it.isNotEmpty() },
                role = intKey(c.n("SubType"))?.let { AC_ROLES[it] } ?: "Aircraft", ctIdx = c.n("Num"),
                datFile = datJson, spec = spec, gun = gun, stations = stations, tacrefNum = tac?.num, pic = tac?.pic,
            )
        }
        return Catalog(aircraft, weapons.values.toList(), db)
    }
}
