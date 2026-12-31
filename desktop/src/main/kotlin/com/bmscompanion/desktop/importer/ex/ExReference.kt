package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.EncyEntry
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.desktop.importer.ImportLog
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * What the app ships of the Reference section, which an imported theater's rows are keyed against: the bundled
 * aircraft, stores and encyclopedia (`data/aircraft.json` and the other two on the classpath) and the pictures in `img/tacref`.
 */
class ExCatalogRef(
    val aircraft: List<Aircraft>,
    val weapons: List<Weapon>,
    val ency: List<EncyEntry>,
    /** the bytes of a shipped `img/tacref/<id>.webp`, or null */
    private val picture: (String) -> ByteArray?,
    /** whether `img/tacref/<id>.webp` ships */
    private val exists: (String) -> Boolean,
) {
    val aircraftByKey: Map<String, Aircraft> = aircraft.associateBy { it.key }
    val weaponsByKey: Map<String, Weapon> = weapons.associateBy { it.key }
    val encyByKey: Map<String, EncyEntry> = ency.associateBy { it.key }
    private val shippedCache = HashMap<String, Boolean>()

    /** whether the app ships the picture [id] (lower case, without `.webp`) */
    fun shipped(id: String): Boolean = synchronized(shippedCache) { shippedCache.getOrPut(id) { exists(id) } }
    fun pictureBytes(id: String): ByteArray? = picture(id)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }

        /** The bundled lists and pictures of the program's own classpath. */
        fun bundled(): ExCatalogRef {
            val cl = Repo::class.java.classLoader
            fun text(p: String) = cl.getResourceAsStream(p)?.use { it.readBytes().decodeToString() }
            return ExCatalogRef(
                text("data/aircraft.json")?.let { json.decodeFromString(ListSerializer(Aircraft.serializer()), it) }.orEmpty(),
                text("data/weapons.json")?.let { json.decodeFromString(ListSerializer(Weapon.serializer()), it) }.orEmpty(),
                text("data/encyclopedia.json")?.let { json.decodeFromString(ListSerializer(EncyEntry.serializer()), it) }.orEmpty(),
                picture = { id -> cl.getResourceAsStream("img/tacref/$id.webp")?.use { it.readBytes() } },
                exists = { id -> cl.getResource("img/tacref/$id.webp") != null },
            )
        }
    }
}

/**
 * The Reference section's rows of ONE theater (`reference.mjs`'s `buildReference`, run for a single theater), keyed
 * exactly as the extractor keys them for the bundled set, so `ImportedData` lays them over the bundled lists:
 *  - a store's and an aircraft's key are their names' slugs (the same object everywhere);
 *  - an encyclopedia entry is `<slug>-<category>`, or `<slug>-<category>-<theater id>` when the bundled entry of that
 *    key says something else (compared field by field, as the extractor compares their hashes);
 *  - a picture is the TacRef picture's name, or `<name>__<add-on folder>` when the first bundled theater showing that
 *    name (in the bundled order, on this install) has other bytes under it — the extractor's rule, so a shipped WebP
 *    the extractor never re-made after BMS changed the source (CN235) is matched as the extractor matched it; a new
 *    file only for a picture the app does not ship;
 *  - a BMS picture the app replaced by a photograph (`photos.mjs`'s `applyPhotos`; the picture is then not shipped)
 *    shows the photograph: `ph-<slug of the picture name>`, or the photograph a bundled row of the same key shows;
 *  - an aircraft's `familyTitle` is its bundled family's, else worked out from this theater's names.
 * Read only. Nothing here throws for one bad record or picture (it is logged and left out).
 */
object ExReference {
    val TACREF_CATS = mapOf(8100 to "Aircraft", 8200 to "Ground Units", 8300 to "Ships", 8400 to "Missiles", 8500 to "Bombs", 8600 to "Stores & Pods", 8700 to "Other")
    val TACREF_SUBCATS = mapOf(
        8110 to "Fighters", 8120 to "Multirole", 8130 to "Attack", 8140 to "Bombers", 8150 to "Helicopters", 8160 to "Support & EW", 8170 to "Transports",
        8210 to "Tanks", 8220 to "IFV / APC", 8230 to "Artillery", 8240 to "SAM Systems", 8250 to "AAA", 8260 to "Radars", 8270 to "Support Vehicles",
        8310 to "Carriers", 8320 to "Cruisers", 8330 to "Frigates", 8340 to "Destroyers", 8350 to "Submarines", 8360 to "Amphibious & Patrol", 8370 to "Civilian",
        8410 to "IR Air-to-Air", 8420 to "Radar Air-to-Air", 8430 to "Anti-Ship", 8440 to "Anti-Radiation", 8450 to "Air-to-Ground", 8460 to "Surface-to-Air", 8470 to "Anti-Tank",
        8510 to "General Purpose", 8520 to "Laser Guided", 8530 to "Guided (GPS/TV/Glide)", 8540 to "Cluster", 8550 to "Incendiary / FAE", 8560 to "Special Purpose", 8570 to "Nuclear",
        8610 to "Fuel Tanks", 8620 to "Recon Pods", 8630 to "ECM Pods", 8640 to "Countermeasure Pods", 8650 to "Targeting Pods", 8660 to "Rocket Pods", 8670 to "Nav / Datalink / Training Pods",
        8710 to "Other",
    )

    // where BMS's own data puts another thing's picture on an entry, reviewed by eye (reference.mjs, 1.3.9)
    private val ENTRY_PICTURE_SLIPS = mapOf("MR.2 Nimrod" to "f35c", "MLRS Family of Munition" to "m72")
    private val LINKED_TO_ANOTHER_TYPE = mapOf("J-15" to "SU37", "MiG-17PF" to "MIG19PM", "Su-30MKK" to "J16", "GR.9" to "AV8B", "AV-8B+" to "gr9", "Su-xx RPod" to "FRECON", "F-16A-20 FAC" to "F16AMRNLAF")
    private val PICTURED_IN_ANOTHER_NATION = mapOf(
        "F-16CM-40" to "F16C40", "F-15A IAF" to "F15A", "F-4E IAF" to "F4E", "F-4E USAF" to "F4E", "F-4E EAF" to "F4D", "RF-4C" to "RF4C",
        "F-5E FAC" to "F5E", "F-5E RJAF" to "F5E", "F-5E ROKAF" to "F5E", "Mirage F1EJ" to "MF1CT",
        "F-16A-20 USAF" to "f16a20fac", "F-16AM FAA" to "F16AMRDAF",
    )
    private val ENTRY_OF_ITS_NAME = mapOf("S.2B Buccaneer" to "s2b")
    private fun slipped(table: Map<String, String>, name: String, pic: String?): Boolean = !pic.isNullOrEmpty() && table[name]?.lowercase() == pic.lowercase()

    private class NationPicture(val pic: String, val nation: String, val type: Regex, val prefer: Regex? = null)
    private val F16 = Regex("${Js.B}(?:K?F-?16|F16)", RegexOption.IGNORE_CASE)
    private val NATION_PICTURES = listOf(
        NationPicture("F16C40", "Turkey", F16),
        NationPicture("F16C52+", "Greece", F16),
        NationPicture("F16C52+CFT", "Greece", F16, Regex("CFT|PXIV")),
        NationPicture("KF16C52", "Korea", F16, Regex("52")),
        NationPicture("KF16C32", "Korea", F16, Regex("3[02]")),
        NationPicture("F-16C40EAF", "Egypt", F16, Regex("40")),
        NationPicture("F-16C32EAF", "Egypt", F16, Regex("3[02]")),
        NationPicture("F-16C52EAF", "Egypt", F16, Regex("52")),
        NationPicture("F-16ABMRJAF", "Jordan", F16),
        NationPicture("F-16CCGIAF", "Israel", F16, Regex("F-16C")),
        NationPicture("F-16DDGIAF", "Israel", F16, Regex("F-16D")),
        NationPicture("F-16ABIAF", "Israel", F16, Regex("F-16[AB]")),
        NationPicture("F16AMRDAF", "Denmark", F16),
        NationPicture("F16AMRNLAF", "Netherlands", F16),
        NationPicture("F16AMRNoAF", "Norway", F16),
        NationPicture("F16AMBE", "Belgium", F16),
        NationPicture("f16a20fac", "Chile", Regex("${Js.B}F-16A-20")),
        NationPicture("F15CIAF", "Israel", Regex("${Js.B}F-15")),
        NationPicture("F15A", "USA", Regex("${Js.B}F-15"), Regex("F-15A")),
        NationPicture("F15C", "USA", Regex("${Js.B}F-15"), Regex("F-15C")),
        NationPicture("F4E", "Korea", Regex("${Js.B}F-4"), Regex("F-4E")),
        NationPicture("F4D", "Korea", Regex("${Js.B}F-4"), Regex("F-4D")),
        NationPicture("RF4C", "Japan", Regex("${Js.B}RF-4")),
        NationPicture("F5E", "USA", Regex("${Js.B}F-5")),
        NationPicture("MF1CT", "France", Regex("${Js.B}Mirage F1", RegexOption.IGNORE_CASE)),
    )
    private val NATION_WORDS = mapOf(
        "HAF" to "Greece", "PXII" to "Greece", "PXIII" to "Greece", "PXIV" to "Greece", "THK" to "Turkey", "TUAF" to "Turkey", "IAF" to "Israel", "IDF" to "Israel",
        "ROKAF" to "Korea", "ROK" to "Korea", "JASDF" to "Japan", "EAF" to "Egypt", "RJAF" to "Jordan", "USAF" to "USA", "USN" to "USA", "USMC" to "USA",
        "RAF" to "UK", "RN" to "UK", "RDAF" to "Denmark", "RNLAF" to "Netherlands", "RNOAF" to "Norway", "BAC" to "Belgium", "BAF" to "Belgium", "SYAF" to "Syria", "FAC" to "Chile",
    )
    private val LATIN_WORD = Regex("[A-Za-z]+")
    private fun nationOf(name: String): String? {
        val found = LATIN_WORD.findAll(name).mapNotNull { NATION_WORDS[it.value.uppercase()] }.toSet()
        return if (found.size == 1) found.first() else null
    }
    private fun sameNationPicture(name: String): String? {
        val nation = nationOf(name) ?: return null
        val same = NATION_PICTURES.filter { it.nation == nation && it.type.containsMatchIn(name) }
        return (same.firstOrNull { it.prefer?.containsMatchIn(name) == true } ?: same.firstOrNull())?.pic
    }

    private val FAMILY = Regex("^(F/A-18|Mirage 2000|Mirage F1|Mirage III|Tornado|Jaguar|Harrier|Typhoon|Eurofighter|Rafale|[A-Za-z]{1,4}-\\d+|[A-Z][a-z]+ ?\\d*)")
    fun familyTitle(names: List<String>): String {
        val counts = LinkedHashMap<String, Int>()
        for (n in names) { val k = FAMILY.find(n)?.groupValues?.get(1) ?: n; counts[k] = (counts[k] ?: 0) + 1 }
        return counts.entries.sortedByDescending { it.value }.first().key
    }

    // ---------------------------------------------------------------- result

    class Result(
        val aircraft: List<JsonObject>,
        val weapons: List<JsonObject>,
        val encyclopedia: List<JsonObject>,
        /** the theater's flyable aircraft (main.mjs's `aircraftCount`) */
        val aircraftCount: Int,
        /** the pictures to write (lower-case id → source `.tga`): those the rows new to the app show and the app does not ship */
        val pictures: Map<String, String>,
        /** every picture id the rows named before the photographs went in (lower case) → its source `.tga` */
        val sources: Map<String, String>,
        /** each row's picture before the photographs went in: "a:"/"w:"/"e:" + key → id */
        val prePhoto: Map<String, String?>,
        /** how far each picture compared with a shipped one was from it (id → mean difference; null = another size) */
        val compared: Map<String, Double?>,
    )

    private class AcRow(
        val key: String, val name: String, val family: String?, val role: String, var pic: String?, var tacNum: Double?,
        var tacNumLater: Double?, var later: Boolean,
        val variants: LinkedHashMap<String, Pair<JsonObject, ArrayList<String>>> = LinkedHashMap(),
    ) { var tacref: String? = null; var familyTitle = "" }

    private class EncRaw(val e: ExDb.TacRef, val content: JsonObject, val pic: String?, val sections: List<Pair<String?, List<String>>>, val rwr: String?)

    /** `buildReference([th])` for one theater against the bundled set [ref]. */
    fun build(th: ExTheater, ref: ExCatalogRef, log: ImportLog, tick: (Int, Int) -> Unit = { _, _ -> }, cancelled: () -> Boolean = { false }): Result? {
        val cat = ExCatalog.build(th)
        val db = cat.db
        val bms = th.bms

        // ---- pictures: idFor (`pictureFiles` in reference.mjs). The extractor registers a picture name with the source
        // of the first theater, in the bundled order, whose rows show it; a later theater whose own art holds other
        // bytes under that name gets `<name>__<its first folder under Data>`. So this theater's id is decided against
        // the first bundled theater before it on this install that shows the name (same path, else same bytes).
        val decided = HashMap<String, String?>()   // lower-case picture name → its id, or null for none
        val sources = LinkedHashMap<String, String>() // id (lower case) → source
        val compared = LinkedHashMap<String, Double?>()
        val newJobs = HashSet<String>()            // ids the app does not ship (written when a new row shows them)
        val priors = priorTheaters(th)
        val pics = PictureFacts(log)
        var picturesDone = 0
        fun idFor(pic: String?): String? {
            if (pic.isNullOrEmpty()) return null
            val key = pic.lowercase()
            if (decided.containsKey(key)) return decided[key]?.let { if (it == key) pic else it }
            val src = ExImages.findTacRefImage(th, pic)
            val id: String? = when {
                src == null -> null
                !pics.usable(src) -> null
                else -> {
                    tick(++picturesDone, 0)
                    if (ref.shipped(key)) compared[key] = pics.diffFromShipped(src, key, ref)
                    val first = pics.firstSource(priors, key, pic)
                    if (first == null || pics.sameFile(first, src)) {
                        if (!ref.shipped(key)) newJobs += key
                        key
                    } else {
                        val dir = Js.relative(bms.data, src).split('\\', '/')[0]
                        val own = key + "__" + ExBms.slug(dir)
                        if (!ref.shipped(own)) newJobs += own
                        own
                    }
                }
            }
            if (id != null && !sources.containsKey(id)) sources[id] = src!!
            decided[key] = id
            return if (id == key) pic else id
        }

        // ---- encyclopedia (TacRef): contents first, keys once the photographs are known
        val encRaw = ArrayList<EncRaw>()
        for (e in db.tacref.values) {
            if (cancelled()) return null
            if (ExCatalog.isPlaceholderName(e.name)) continue
            val pic = if (slipped(ENTRY_PICTURE_SLIPS, e.name, e.pic)) null else idFor(e.pic)
            val sections = e.sections.map { (t, l) -> t to l.filter { it != "" } }
            val rwr = e.rwrName?.takeIf { it.isNotEmpty() && it != "No Radar" }
            val content = ExJson.obj(
                "name" to ExJson.str(e.name), "cat" to ExJson.num(e.category), "sub" to ExJson.num(e.subCategory), "pic" to ExJson.str(pic),
                "sections" to ExJson.arr(sections.map { (t, l) -> ExJson.obj("title" to ExJson.str(t), "lines" to ExJson.strings(l)) }),
                "description" to ExJson.str(e.description), "rwr" to ExJson.str(rwr),
            )
            encRaw += EncRaw(e, content, pic, sections, rwr)
        }

        // ---- weapons
        class WpRow(val w: ExCatalog.Weapon, var pic: String?, val tacNum: Double?) { var tacref: String? = null; val carriedBy = java.util.TreeSet<String>() }
        val weapons = LinkedHashMap<String, WpRow>()
        for (w in cat.weapons) {
            val other = slipped(LINKED_TO_ANOTHER_TYPE, w.name, w.pic)
            val row = WpRow(w, if (other) null else idFor(w.pic), if (!other) w.tacrefNum else null)
            if (!weapons.containsKey(w.key)) weapons[w.key] = row
        }

        // ---- aircraft
        val aircraft = LinkedHashMap<String, AcRow>()
        for (a in cat.aircraft) {
            if (cancelled()) return null
            if (ExCatalog.isPlaceholderName(a.name)) continue
            val variant = ExJson.obj(
                "spec" to a.spec,
                "gun" to (a.gun?.toJson() ?: JsonNull),
                "stations" to ExJson.arr(a.stations.map { s ->
                    ExJson.obj("n" to ExJson.num(s.n), "label" to ExJson.str(s.label), "list" to ExJson.str(s.list?.takeIf { it.isNotEmpty() }),
                        "fixed" to ExJson.bool(s.fixed), "weapons" to ExJson.arr(s.weapons.map { it.toJson() }))
                }),
            )
            val vh = ExJson.stringify(variant)
            val other = slipped(LINKED_TO_ANOTHER_TYPE, a.name, a.pic)
            val wrong = slipped(PICTURED_IN_ANOTHER_NATION, a.name, a.pic) || slipped(ENTRY_PICTURE_SLIPS, a.name, a.pic)
            val pic = if (other || wrong) null else idFor(a.pic)
            val tacNum = if (!other) a.tacrefNum else null
            val ac = aircraft.getOrPut(a.key) { AcRow(a.key, a.name, a.family, a.role, pic, tacNum, null, false) }
            if (ac.pic == null && pic != null) { ac.pic = pic; ac.later = true; ac.tacNumLater = tacNum }
            ac.variants.getOrPut(vh) { variant to ArrayList() }.second += th.id
            for (s in a.stations) for (w in s.weapons) weapons[w.key]?.carriedBy?.add(a.key)
            a.gun?.let { weapons[it.weapon]?.carriedBy?.add(a.key) }
        }

        // ---- the photographs: a picture the app replaced by one is not shipped; its photograph is `ph-<slug>`, or the
        // one a bundled row of the same key shows
        val alias = HashMap<String, String>()
        fun replacedBy(id: String?): String? {
            if (id == null) return null
            val lower = id.lowercase()
            if (ref.shipped(lower)) return null
            val bySlug = "ph-" + ExBms.slug(id)
            if (ref.shipped(bySlug)) return bySlug
            return alias[lower]
        }
        fun learn(pic: String?, bundledPic: String?) {
            if (pic == null || bundledPic == null || !bundledPic.startsWith("ph-")) return
            val lower = pic.lowercase()
            if (ref.shipped(lower) || ref.shipped("ph-" + ExBms.slug(pic))) return
            alias.putIfAbsent(lower, bundledPic)
        }
        for (ac in aircraft.values) learn(ac.pic, ref.aircraftByKey[ac.key]?.pic)
        for (w in weapons.values) learn(w.pic, ref.weaponsByKey[w.w.key]?.pic)

        // ---- encyclopedia keys
        fun sameEntry(r: EncRaw, b: EncyEntry, key: String): Boolean {
            if (b.name != r.e.name || b.cat.toDouble() != r.e.category || b.sub.toDouble() != r.e.subCategory) return false
            if (b.description != r.e.description || b.rwr != r.rwr) return false
            if (b.sections.size != r.sections.size || b.sections.zip(r.sections).any { (x, y) -> x.title != y.first || x.lines != y.second }) return false
            val bp = b.pic
            return when {
                bp == r.pic -> true
                bp == null || !bp.startsWith("ph-") -> false
                bp == "ph-en-" + ExBms.slug(key) -> true // a photograph named for the entry itself (photos.json `enc:`)
                // a photograph given to one entry by name (`enc:`/`aircraft:`… with `same`) replaces whatever it showed,
                // so what it showed before cannot be told: the same words are the same entry (the MR.2 Nimrod)
                DIRECT_PHOTO.any { bp.startsWith(it) } -> true
                replacedBy(r.pic) == bp -> true
                r.pic != null && !ref.shipped(r.pic.lowercase()) -> { learn(r.pic, bp); true }
                else -> false
            }
        }
        val encyclopedia = LinkedHashMap<String, Pair<JsonObject, ArrayList<String>>>() // key → (entry without theaters, theaters)
        val encContent = HashMap<String, String>()
        val tacKeyByNum = HashMap<Double, String>()
        for (r in encRaw) {
            val e = r.e
            var key = ExBms.slug(e.name) + "-" + Js.str(e.category)
            val text = ExJson.stringify(r.content)
            val mine = encContent[key]
            val same = when {
                mine != null -> mine == text
                else -> ref.encyByKey[key]?.let { sameEntry(r, it, key) } ?: true
            }
            if (!same) key = key + "-" + th.id
            if (!encyclopedia.containsKey(key)) {
                encContent[key] = text
                val cat = ExCatalog.intKey(e.category)?.let { TACREF_CATS[it] } ?: "Other"
                val sub = ExCatalog.intKey(e.subCategory)?.let { TACREF_SUBCATS[it] }
                val entry = ExJson.obj(listOf("key" to ExJson.str(key)) + r.content.entries.map { it.key to it.value } +
                    listOf("catName" to ExJson.str(cat), "subName" to ExJson.str(sub)))
                encyclopedia[key] = entry to ArrayList()
            }
            encyclopedia.getValue(key).second += th.id
            tacKeyByNum[e.num] = key
        }

        // ---- tacref keys, family titles, same type same nation
        for (w in weapons.values) w.tacref = w.tacNum?.let { tacKeyByNum[it] }
        for (ac in aircraft.values) {
            val first = ac.tacNum?.let { tacKeyByNum[it] }
            ac.tacref = if (ac.later) first ?: ac.tacNumLater?.let { tacKeyByNum[it] } else first
        }
        val bundledTitle = HashMap<String, String>()
        for (a in ref.aircraft) bundledTitle.putIfAbsent(a.family?.takeIf { it.isNotEmpty() } ?: a.name, a.familyTitle)
        val byFamily = LinkedHashMap<String, ArrayList<String>>()
        for (ac in aircraft.values) byFamily.getOrPut(ac.family ?: ac.name) { ArrayList() } += ac.name
        for (ac in aircraft.values) {
            val f = ac.family ?: ac.name
            ac.familyTitle = bundledTitle[f]?.takeIf { it.isNotEmpty() } ?: familyTitle(byFamily.getValue(f))
        }
        fun known(pic: String): Boolean { val l = pic.lowercase(); return ref.shipped(l) || replacedBy(pic) != null || l in newJobs }
        for (ac in aircraft.values) {
            if (ac.pic != null) continue
            val pic = sameNationPicture(ac.name) ?: ENTRY_OF_ITS_NAME[ac.name] ?: continue
            if (known(pic)) {
                ac.pic = pic
                if (!sources.containsKey(pic.lowercase())) ExImages.findTacRefImage(th, pic)?.let { sources[pic.lowercase()] = it }
            }
        }

        // ---- the photographs in place (applyPhotos's `pic:` swap)
        val prePhoto = HashMap<String, String?>()
        for (ac in aircraft.values) { prePhoto["a:" + ac.key] = ac.pic; replacedBy(ac.pic)?.let { ac.pic = it } }
        for (w in weapons.values) { prePhoto["w:" + w.w.key] = w.pic; replacedBy(w.pic)?.let { w.pic = it } }
        val encPics = HashMap<String, String?>()
        for ((k, v) in encyclopedia) {
            val pic = (v.first["pic"] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
            prePhoto["e:$k"] = pic
            encPics[k] = replacedBy(pic) ?: pic
        }

        // ---- the rows as the app reads them
        val acList = aircraft.values.map { ac ->
            ExJson.obj(
                "key" to ExJson.str(ac.key), "name" to ExJson.str(ac.name), "family" to ExJson.str(ac.family), "role" to ExJson.str(ac.role),
                "pic" to ExJson.str(ac.pic), "tacref" to ExJson.str(ac.tacref),
                "variants" to ExJson.arr(ac.variants.values.map { (v, t) -> ExJson.obj(v.entries.map { it.key to it.value } + ("theaters" to ExJson.strings(t))) }),
                "familyTitle" to ExJson.str(ac.familyTitle),
            )
        }.sortedWith { a, b ->
            ExCollate.compare(a.str("familyTitle"), b.str("familyTitle")).takeIf { it != 0 } ?: ExCollate.compare(a.str("name"), b.str("name"))
        }
        val wpList = weapons.values.map { r ->
            val w = r.w
            ExJson.obj(
                "key" to ExJson.str(w.key), "name" to ExJson.str(w.name), "category" to ExJson.str(w.category),
                "weightLbs" to ExJson.num(w.weightLbs), "drag" to ExJson.num(w.drag), "rangeKm" to ExJson.num(w.rangeKm), "blastRadiusFt" to ExJson.num(w.blastRadiusFt),
                "guidance" to ExJson.strings(w.guidance), "guidanceCode" to ExJson.num(w.guidanceCode),
                "simClass" to ExJson.str(w.simClass), "simName" to ExJson.str(w.simName),
                "hits" to ExJson.obj("air" to ExJson.num(w.hitAir), "lowAir" to ExJson.num(w.hitLowAir), "ground" to ExJson.num(w.hitGround), "naval" to ExJson.num(w.hitNaval)),
                "strength" to ExJson.num(w.strength), "tacref" to ExJson.str(r.tacref), "pic" to ExJson.str(r.pic),
                "theaters" to ExJson.strings(listOf(th.id)), "carriedBy" to ExJson.strings(r.carriedBy.toList()),
            )
        }.sortedWith { a, b -> ExCollate.compare(a.str("name"), b.str("name")) }
        val encList = encyclopedia.map { (k, v) ->
            ExJson.obj(v.first.entries.map { (n, x) -> n to (if (n == "pic") ExJson.str(encPics[k]) else x) } + ("theaters" to ExJson.strings(v.second)))
        }.sortedWith { a, b -> ExCollate.compare(a.str("name"), b.str("name")) }

        // ---- the pictures the rows new to the app need and the app does not ship
        val pictures = LinkedHashMap<String, String>()
        fun need(pic: String?) {
            val l = pic?.lowercase() ?: return
            if (l.startsWith("ph-") || ref.shipped(l)) return
            sources[l]?.let { pictures[l] = it } ?: log.warn("tacref picture $pic: no source found")
        }
        for (a in acList) if (ref.aircraftByKey[a.str("key")] == null) need(a.strOrNull("pic"))
        for (w in wpList) if (ref.weaponsByKey[w.str("key")] == null) need(w.strOrNull("pic"))
        for (e in encList) if (ref.encyByKey[e.str("key")] == null) need(e.strOrNull("pic"))

        return Result(acList, wpList, encList, cat.aircraft.size, pictures, sources, prePhoto, compared)
    }

    /** the photographs `photos.mjs` gives one entry by name (`photoId` of an aircraft:/weapon:/enc:/threat: target) */
    private val DIRECT_PHOTO = listOf("ph-ac-", "ph-wp-", "ph-en-", "ph-th-")

    // ---------------------------------------------------------------- the bundled theaters' pictures

    /**
     * The bundled theaters on this install that come before [th] in the bundled order (`index.json`'s, which is
     * `theater.lst`'s as shipped): all of them for a theater the app does not ship.
     */
    private fun priorTheaters(th: ExTheater): List<ExTheater> {
        val ids = bundledOrder()
        val cut = ids.indexOf(th.id).let { if (it < 0) ids.size else it }
        val wanted = ids.subList(0, cut)
        val here = installTheaters(th.bms).associateBy { it.id }
        return wanted.mapNotNull { here[it] }
    }

    private var orderCache: List<String>? = null
    private fun bundledOrder(): List<String> = synchronized(this) {
        orderCache ?: runCatching {
            val text = Repo::class.java.classLoader.getResourceAsStream("data/index.json")?.use { it.readBytes().decodeToString() } ?: return@runCatching emptyList()
            val o = Json.parseToJsonElement(text) as JsonObject
            (o["theaters"] as kotlinx.serialization.json.JsonArray).mapNotNull { ((it as? JsonObject)?.get("id") as? kotlinx.serialization.json.JsonPrimitive)?.content }
        }.getOrDefault(emptyList()).also { orderCache = it }
    }

    private val theaterCache = HashMap<String, List<ExTheater>>()
    private fun installTheaters(bms: ExBms): List<ExTheater> = synchronized(theaterCache) {
        theaterCache.getOrPut(bms.root.lowercase()) { runCatching { ExTheaters.load(bms) }.getOrDefault(emptyList()) }
    }

    private val MAIN_DATA = Regex("<MainData>([\\s\\S]*?)</MainData>")
    private val CLASS_TABLE = Regex("<ClassTable>([\\s\\S]*?)</ClassTable>")
    private val NAME = Regex("<Name>([\\s\\S]*?)</Name>")
    private val PIC_NAME = Regex("<PicName>([\\s\\S]*?)</PicName>")
    private val ENTRY = Regex("<TacRefData Num=\"\\d+\">([\\s\\S]*?)</TacRefData>")
    private val TWO_WS = Regex("${Js.S}{2,}")
    /** TacRef file (lower case) → the picture names (lower case) its entries show, as `buildReference` reads them */
    private val picNames = HashMap<String, Set<String>>()

    /**
     * The picture names a theater's rows show: its TacRef's entries (the first of each ClassTable, as `parseTacRef`
     * keeps them), empty slots and the reviewed slips left out. An aircraft's or a store's picture is its linked
     * entry's, so this is every name the theater registers.
     */
    private fun picturesOf(t: ExTheater): Set<String> {
        val bms = t.bms
        val file = bms.findFileCI(t.terrDataDir, "TacRefDB.xml") ?: Js.join(bms.data, "TerrData/TacRefDB.xml")
        synchronized(picNames) { picNames[file.lowercase()]?.let { return it } }
        val out = HashSet<String>()
        val seen = HashSet<Double>()
        bms.readText(file, latin1 = true)?.let { x ->
            fun g(b: String, r: Regex): String? = r.find(b)?.let { Js.trim(ExBms.decodeEntities(it.groupValues[1])) }
            for (m in ENTRY.findAll(x)) {
                val main = g(m.groupValues[1], MAIN_DATA) ?: ""
                if (!seen.add(Js.numOrZero(g(main, CLASS_TABLE)))) continue
                val name = (g(main, NAME) ?: "").replace(TWO_WS, " ")
                val pic = g(main, PIC_NAME)
                if (pic.isNullOrEmpty() || ExCatalog.isPlaceholderName(name) || slipped(ENTRY_PICTURE_SLIPS, name, pic)) continue
                out += pic.lowercase()
            }
        }
        synchronized(picNames) { picNames[file.lowercase()] = out }
        return out
    }

    /** What a build learns of picture files: placeholders, contents, and the first bundled source of a name. */
    private class PictureFacts(private val log: ImportLog) {
        private val usable = HashMap<String, Boolean>()
        private val sums = HashMap<String, String?>()

        /** readable and not one flat colour (`isPlaceholderTga`) */
        fun usable(src: String): Boolean = usable.getOrPut(src) {
            val raw = ExImages.readTga(src)
            if (raw == null) { log.warn("tacref picture $src could not be read"); false } else !ExImages.isFlat(raw)
        }

        fun sameFile(a: String, b: String): Boolean = a == b || (sum(a) != null && sum(a) == sum(b))
        private fun sum(f: String): String? = sums.getOrPut(f) {
            runCatching { java.security.MessageDigest.getInstance("SHA-1").digest(java.io.File(f).readBytes()).joinToString("") { "%02x".format(it) } }.getOrNull()
        }

        /** The source the extractor registered [key] with: the first prior theater showing it with a usable file. */
        fun firstSource(priors: List<ExTheater>, key: String, pic: String): String? {
            for (p in priors) {
                if (key !in picturesOf(p)) continue
                val s = ExImages.findTacRefImage(p, pic) ?: continue
                if (usable(s)) return s
            }
            return null
        }

        /** a diagnostic: how far the source is from the shipped WebP of that name (null = another size or unreadable) */
        fun diffFromShipped(src: String, key: String, ref: ExCatalogRef): Double? {
            val shipped = ref.pictureBytes(key)?.let(ExImages::decode) ?: return null
            val raw = ExImages.readTga(src) ?: return null
            return ExImages.meanDiff(ExImages.flatten(raw), shipped)
        }
    }

    private fun JsonObject.strOrNull(k: String): String? = (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.str(k: String): String = strOrNull(k) ?: ""

    /** The three lists as the catalogue files hold them. */
    fun listJson(rows: List<JsonObject>): JsonElement = ExJson.arr(rows)
}
