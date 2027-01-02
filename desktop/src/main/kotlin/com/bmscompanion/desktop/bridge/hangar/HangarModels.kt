package com.bmscompanion.desktop.bridge.hangar

import com.bmscompanion.app.data.hangar.HangarFormat
import com.bmscompanion.desktop.bridge.BmlModel
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.CampaignArchive
import com.bmscompanion.desktop.bridge.Theaters
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * What the Hangar draws, found in Falcon BMS's own files (read only; nothing here throws):
 *
 * - **the aircraft** by the app's key (the slug of its `Falcon4_VCD.xml` name, as the extractor makes
 *   `aircraft.json`'s keys): the first class-table row of an aircraft (domain 2, class 7, type 1, a vehicle whose
 *   flags carry 0x40000000) with that name → `GraphicsNormal` → `Models/<n>` in the theater's 3-D data folder, its object folder and the base
 *   theater's, each file from the first that has it ([ModelDir]);
 * - **its level of detail**: the most detailed `Model_<n>.bml` whose header's vertex count is at most three times the
 *   limit ([lod]; 60,000 triangles for an aircraft, 8,000 for a pylon, rack or store) — read from the start of each
 *   file only;
 * - **its skins**: `Parent.dat` `TextureSets` ([sets]);
 * - **materials** ([materials]): version 2, the `.mti` beside the level (`TextureSets` x N names, set s material i on
 *   line s*N+i; none = the model's own names) resolved in the folder's `Materials.mtl` (slot 0 = albedo); version 1,
 *   the model's texture numbers (`TextureSets` runs of equal length) in `KoreaObj` / `KoreaObj_HiRes`;
 * - **stores** ([stores]): the VCD's hardpoint (a fixed store or a `Falcon4_WLD.xml` list), the hardpoint's rack
 *   group from the aircraft data (`Data/Sim/Acdata/<name>.txtpb` `hardpoint_grp`), and `BmsRack.dat`
 *   ([BmsRack.findBest], `RDFindBestRack`).
 */
object HangarModels {
    /** A developer check reads a given BMS folder instead of the install. */
    @Volatile var setOverride: Theaters.TheaterSet? = null

    fun theaterSet(): Theaters.TheaterSet? = setOverride ?: Theaters.of(Bridge.install)

    const val AIRFRAME_TRIANGLES = 60_000
    const val STORE_TRIANGLES = 2_500

    /** One theater's tables, as the Hangar needs them. */
    class Db(
        val set: Theaters.TheaterSet,
        val theater: Theaters.Theater?,
        val key: String,
        val ct: Map<Int, Map<String, String>>,
        val vcd: Map<Int, Map<String, String>>,
        val wcd: Map<Int, Map<String, String>>,
        val wld: Map<Int, Map<String, String>>,
        val acd: Map<Int, Map<String, String>>,
        val swd: Map<Int, Map<String, String>>,
        val racks: BmsRack,
        val acTypes: List<String>,
        val acdataDirs: List<File>,
        /** folders holding `Models` and `KoreaObj`, in BMS's order: the 3-D data folder, the object folder, the base */
        val roots: List<File>,
        val hiRes: Boolean,
    ) {
        fun int(row: Map<String, String>?, k: String): Int? = row?.get(k)?.trim()?.toIntOrNull()
        /** a WCD row by the app's store key, the first in the table */
        val wcdBySlug: Map<String, Int> by lazy {
            val m = HashMap<String, Int>()
            for (n in wcd.keys.sorted()) { val name = wcd[n]?.get("Name")?.trim().orEmpty(); if (name.isNotEmpty()) m.putIfAbsent(Theaters.slug(name), n) }
            m
        }
        fun wcdName(n: Int): String = wcd[n]?.get("Name")?.trim().orEmpty()
        /** a class-table row's name: its weapon's (a pylon, a rack) or vehicle's */
        fun ctName(n: Int): String {
            val c = ct[n] ?: return "CT $n"
            val idx = int(c, "EntityIdx") ?: return "CT $n"
            return when (int(c, "EntityType")) { 6 -> wcdName(idx); 5 -> vcd[idx]?.get("Name")?.trim().orEmpty(); else -> "" }.ifEmpty { "CT $n" }
        }
        fun gfx(ctIdx: Int): Int? = int(ct[ctIdx], "GraphicsNormal")?.takeIf { it > 0 }
        /** `Models/<gfx>` in every root that has it, the theater's first (BMS takes each file from the first that has it). */
        fun modelDir(gfx: Int): ModelDir? = modelDirs.getOrPut(gfx) {
            ModelDir(gfx, roots.mapNotNull { r -> Theaters.resolveDir(r, "Models")?.let { Theaters.resolveDir(it, "$gfx") } })
        }.takeIf { it.dirs.isNotEmpty() }
        private val modelDirs = ConcurrentHashMap<Int, ModelDir>()
        /** the weapon class name BMS's rack data matches (`SWD[CT.MoverDefinitionData].WpnClass`) */
        fun weaponClass(wid: Int): String? {
            val c = int(wcd[wid], "CtIdx") ?: return null
            val swd = int(ct[c], "MoverDefinitionData") ?: return null
            val cls = int(this.swd[swd], "WpnClass") ?: return null
            return WCLASS.getOrNull(cls)
        }
        fun swdOf(wid: Int): Int? = int(wcd[wid], "CtIdx")?.let { int(ct[it], "MoverDefinitionData") }
    }

    /**
     * One model number's folders: an add-on theater's `Models/<n>` may hold only some of the model's files (Balkans'
     * 1909 has its own `Materials.mtl` and pilot textures, the `.bml` levels are the base theater's), so each file is
     * taken from the first folder that has it.
     */
    class ModelDir(val gfx: Int, val dirs: List<File>) {
        fun file(name: String): File? = dirs.firstNotNullOfOrNull { Theaters.resolveFile(it, name) }
        val name: String get() = "$gfx"
    }

    private val WCLASS = listOf("aim", "rocket", "bomb", "gun", "ecm", "tank", "agm", "harm", "sam", "gbu", "camera")
    private val dbs = ConcurrentHashMap<String, Db>()

    private val CT_FIELDS = setOf("Domain", "Class", "Type", "EntityType", "EntityIdx", "GraphicsNormal", "MoverDefinitionData")
    private val VCD_FIELDS = setOf("Name", "Flags", "VisibleFlags") + (0 until 16).flatMap { listOf("WpnOrHpIdx_$it", "WpnCount_$it") }
    private val WLD_FIELDS = setOf("Name") + (0 until 64).flatMap { listOf("WpnIdx_$it", "WpnCount_$it") }

    /** The tables of the theater [theaterId] (the app's id or BMS's name; BMS's current theater when null). */
    fun db(theaterId: String?): Pair<Db?, String?> = try {
        val set = theaterSet() ?: return null to "Falcon BMS's folder is not known on this PC."
        val t = theaterId?.takeIf { it.isNotBlank() }?.let { set.byName(it) ?: return null to "There is no theater \"$it\" in this Falcon BMS." }
            ?: set.current(Bridge.install.theater)
        val files = listOf("Falcon4_CT.xml", "Falcon4_VCD.xml", "Falcon4_WCD.xml", "Falcon4_WLD.xml", "Falcon4_ACD.xml", "Falcon4_SWD.xml", "BmsRack.dat")
            .associateWith { set.classFile(t, it) }
        if (files["Falcon4_CT.xml"] == null) null to "No class table (Falcon4_CT.xml) was found for ${t?.name ?: "this theater"}."
        else {
            val key = files.values.joinToString("|") { it?.let(CampaignArchive::key) ?: "-" } + "|" + set.root.path + "|" + (t?.name ?: "-")
            (dbs[key] ?: build(set, t, files, key)?.also { if (dbs.size > 8) dbs.clear(); dbs[key] = it })?.let { it to null }
                ?: (null to "The class tables of ${t?.name ?: "this theater"} could not be read.")
        }
    } catch (e: Throwable) {
        null to "The class tables could not be read (${e.message ?: e.javaClass.simpleName})."
    }

    private fun build(set: Theaters.TheaterSet, t: Theaters.Theater?, files: Map<String, File?>, key: String): Db? {
        val ct = CampaignArchive.table(files["Falcon4_CT.xml"], "CT", CT_FIELDS)
        val vcd = CampaignArchive.table(files["Falcon4_VCD.xml"], "VCD", VCD_FIELDS)
        val wcd = CampaignArchive.table(files["Falcon4_WCD.xml"], "WCD", setOf("Name", "CtIdx"))
        val wld = CampaignArchive.table(files["Falcon4_WLD.xml"], "WLD", WLD_FIELDS)
        val acd = CampaignArchive.table(files["Falcon4_ACD.xml"], "ACD", setOf("AirframeDatIdx"))
        val swd = CampaignArchive.table(files["Falcon4_SWD.xml"], "SWD", setOf("WpnClass"))
        val racks = BmsRack.parse(files["BmsRack.dat"]?.let { runCatching { it.readText(Charsets.ISO_8859_1) }.getOrNull() }.orEmpty())
        // the aircraft data: the theater's simdatadir (its .tdf), else Data\Sim
        val simDirs = listOfNotNull(simDir(set, t), Theaters.resolveDir(set.data, "Sim"))
        val acdataDirs = simDirs.mapNotNull { Theaters.resolveDir(it, "Acdata") }.distinctBy { Theaters.canonical(it) }
        val typesFile = acdataDirs.firstNotNullOfOrNull { Theaters.resolveFile(it, "AcTypes.lst") }
        val acTypes = typesFile?.let { f -> runCatching { f.readText(Charsets.ISO_8859_1) }.getOrNull() }.orEmpty()
            .split("\r\n", "\n", "\r").map { it.trim() }.filterIndexed { i, s -> s.isNotEmpty() || i == 0 }
        val roots = listOfNotNull(set.threeDDataDir(t), set.objectDir(t), Theaters.resolveDir(set.data, "TerrData\\Objects"))
            .distinctBy { Theaters.canonical(it) }
        return Db(set, t, key, ct, vcd, wcd, wld, acd, swd, racks, acTypes, acdataDirs, roots, hiResTextures(set.root))
    }

    private fun simDir(set: Theaters.TheaterSet, t: Theaters.Theater?): File? = try {
        t?.tdf?.readLines(Charsets.ISO_8859_1)?.firstNotNullOfOrNull { raw ->
            val line = raw.trim()
            val cut = line.indexOfFirst { it == ' ' || it == '\t' }
            if (cut > 0 && line.substring(0, cut).equals("simdatadir", true)) line.substring(cut).trim().trim('"').takeIf { it.isNotEmpty() } else null
        }?.let { Theaters.resolveDir(set.data, it) }
    } catch (_: Throwable) { null }

    private val SET_LINE = Regex("""^\s*set\s+g_bHiResTextures\s+(\S+)""", RegexOption.IGNORE_CASE)

    /** `g_bHiResTextures` as Falcon BMS reads it: `Falcon BMS.cfg`, then the User cfg, the last line winning. */
    fun hiResTextures(root: File): Boolean {
        var on = false
        for (name in listOf("Falcon BMS.cfg", "Falcon BMS User.cfg")) {
            val f = Theaters.resolveFile(root, "User\\Config\\$name") ?: continue
            runCatching { f.readLines(Charsets.ISO_8859_1) }.getOrNull()?.forEach { l ->
                SET_LINE.find(l)?.let { on = it.groupValues[1].trim('"') == "1" }
            }
        }
        return on
    }

    // ================================================================================================ the aircraft

    class Hardpoint(val n: Int, val idx: Int, val count: Int, val visible: Boolean)

    class Aircraft(
        val key: String, val name: String, val ct: Int, val vcd: Int, val gfx: Int, val dir: ModelDir?,
        val hardpoints: Map<Int, Hardpoint>, val groups: List<String>,
    )

    /** The aircraft of the app's key [key], or null. */
    fun aircraft(db: Db, key: String): Aircraft? {
        val want = key.trim().lowercase()
        for (n in db.ct.keys.sorted()) {
            val c = db.ct.getValue(n)
            if (db.int(c, "Domain") != 2 || db.int(c, "Class") != 7 || db.int(c, "Type") != 1 || db.int(c, "EntityType") != 5) continue
            val vi = db.int(c, "EntityIdx") ?: continue
            val v = db.vcd[vi] ?: continue
            val flags = v["Flags"]?.trim()?.toLongOrNull() ?: 0L
            if (flags and 0x40000000L == 0L) continue
            val name = v["Name"]?.trim().orEmpty()
            if (name.isEmpty() || Theaters.slug(name) != want) continue
            val gfx = db.int(c, "GraphicsNormal") ?: 0
            val visible = v["VisibleFlags"]?.trim()?.toLongOrNull() ?: 0L
            val hps = HashMap<Int, Hardpoint>()
            for (h in 1 until 16) {
                val idx = db.int(v, "WpnOrHpIdx_$h") ?: continue
                val count = db.int(v, "WpnCount_$h") ?: continue
                hps[h] = Hardpoint(h, idx, count, visible and (1L shl h) != 0L)
            }
            // the aircraft data's hardpoint groups: AcTypes.lst line AirframeDatIdx + 1
            val dat = db.int(db.acd[db.int(c, "MoverDefinitionData") ?: -1], "AirframeDatIdx")?.let { db.acTypes.getOrNull(it + 1) }
            return Aircraft(Theaters.slug(name), name, n, vi, gfx, if (gfx > 0) db.modelDir(gfx) else null, hps, hardpointGroups(db, dat))
        }
        return null
    }

    private val HP_BLOCK = Regex("""hardpoints\s*\{([\s\S]*?)is_external_hardpoint""")
    private val HP_GROUP = Regex("""hardpoint_grp:\s*"([^"]*)"""")

    /** `hardpoint_grp` of each hardpoint (index = hardpoint number) in the aircraft data `<name>.txtpb`. */
    private fun hardpointGroups(db: Db, name: String?): List<String> {
        if (name.isNullOrEmpty()) return emptyList()
        val f = db.acdataDirs.firstNotNullOfOrNull { Theaters.resolveFile(it, "$name.txtpb") } ?: return emptyList()
        val t = runCatching { f.readText(Charsets.ISO_8859_1) }.getOrNull() ?: return emptyList()
        val block = HP_BLOCK.find(t)?.groupValues?.get(1) ?: return emptyList()
        return HP_GROUP.findAll(block).map { it.groupValues[1] }.toList()
    }

    // ================================================================================================ models

    class Lod(val file: File, val name: String, val triangles: Int, val version: Int, val compression: Int)

    /** The most detailed level of [dir] with at most [maxTriangles] (by its header's vertex count), else the least detailed. */
    fun lod(dir: ModelDir, maxTriangles: Int): Lod? {
        var best: Lod? = null
        for (lod in levels(dir).asReversed()) {
            if (best != null && lod.triangles > maxTriangles) break
            best = lod
        }
        return best
    }

    /** Every level of [dir] whose header reads, most detailed first. */
    fun levels(dir: ModelDir): List<Lod> = (0 until 10).mapNotNull { n ->
        val f = dir.file("Model_$n.bml") ?: return@mapNotNull null
        val h = lodHead(f) ?: return@mapNotNull null
        Lod(f, "Model_$n", h.vertexCount / 3, h.version, h.compression)
    }

    private val heads = ConcurrentHashMap<String, BmlModel.Companion.Head>()
    private fun lodHead(f: File): BmlModel.Companion.Head? {
        val k = CampaignArchive.key(f)
        heads[k]?.let { return it }
        return BmlModel.head(f)?.also { if (heads.size > 4000) heads.clear(); heads[k] = it }
    }

    /** Parsed models, kept while their unpacked size stays under [MODEL_CACHE] bytes. */
    private const val MODEL_CACHE = 24L shl 20
    private val models = LinkedHashMap<String, BmlModel>(16, 0.75f, true)
    private var modelBytes = 0L

    /** Lets the parsed models go. */
    fun forget() = synchronized(models) { models.clear(); modelBytes = 0L }

    /** Why the last [model] answered null. */
    @Volatile var lastError: String? = null

    fun model(f: File): BmlModel? {
        val k = CampaignArchive.key(f)
        synchronized(models) { models[k]?.let { return it } }
        val m = BmlModel.read(f) ?: run { lastError = BmlModel.lastError; return null }
        synchronized(models) {
            models.put(k, m)?.let { modelBytes -= it.bytes }
            modelBytes += m.bytes
            val it = models.entries.iterator()
            while (modelBytes > MODEL_CACHE && models.size > 1 && it.hasNext()) {
                val e = it.next()
                if (e.key == k) continue
                modelBytes -= e.value.bytes; it.remove()
            }
        }
        return m
    }

    /** `Parent.dat`'s `TextureSets` (1 when it says nothing). */
    fun sets(dir: ModelDir): Int = parent(dir)["texturesets"]?.trim()?.toIntOrNull()?.coerceIn(1, 64) ?: 1

    private fun parent(dir: ModelDir): Map<String, String> = try {
        val f = dir.file("Parent.dat")
        val out = HashMap<String, String>()
        f?.readLines(Charsets.ISO_8859_1)?.forEach { l ->
            val eq = l.indexOf('=')
            if (eq > 0) out.putIfAbsent(l.substring(0, eq).trim().lowercase(), l.substring(eq + 1).trim())
        }
        out
    } catch (_: Throwable) { emptyMap() }

    // ================================================================================================ materials

    /**
     * What a primitive is drawn with: the albedo picture (null = untextured, the white tile), the HangarFormat TRI_
     * flags, and the ambient occlusion picture (the red channel of the material's ARMW map, slot 1), which the atlas
     * multiplies into the albedo — without it a deep part painted white (the F-16's intake duct, BMS's ambient
     * darkening it in the sim) showed as a bright white disc.
     */
    class Look(val albedo: File?, val flags: Int, val what: String, val ao: File? = null)

    /**
     * Per primitive of [model] (at the level [lodName] of [dir]) in texture set [set], keyed by the primitive's
     * material (version 2) or texture index (version 1) — [lookOf] answers for a primitive.
     */
    class Materials(private val v2: List<Look>?, private val v1: Map<Int, File?>?, val notes: List<String>) {
        fun lookOf(p: BmlModel.Primitive): Look {
            if (v2 != null) return v2.getOrNull(p.material) ?: Look(null, 0, "material ${p.material} (none)")
            val tex = if (p.texture >= 0) v1?.get(p.texture) else null
            return Look(tex, legacyFlags(p.renderState), "texture ${p.texture} state ${p.renderState}")
        }
    }

    /** Version 1's blending from `renderState` (`STATE_*`). */
    fun legacyFlags(state: Int): Int = when (state) {
        in 37..48, in 22..27, in 28..36 -> HangarFormat.TRI_ALPHA or HangarFormat.TRI_DOUBLE
        in 50..54 -> HangarFormat.TRI_ADDITIVE or HangarFormat.TRI_DOUBLE
        else -> 0
    }

    fun materials(db: Db, dir: ModelDir, lodName: String, model: BmlModel, set: Int): Materials {
        val notes = ArrayList<String>()
        if (model.version != 2) {
            val sets = sets(dir)
            val list = model.textures
            val run = if (sets > 1 && list.size % sets == 0) list.size / sets else list.size
            val s = if (run * sets == list.size) set.coerceIn(0, sets - 1) else 0
            val map = HashMap<Int, File?>()
            for (i in 0 until run) {
                val id = list.getOrNull(s * run + i) ?: continue
                map[i] = koreaObj(db, id).also { if (it == null) notes += "texture $id is not in KoreaObj" }
            }
            return Materials(null, map, notes)
        }
        val sets = sets(dir)
        val n = model.materials.size
        val mti = dir.file("$lodName.mti")?.let { f -> runCatching { f.readLines(Charsets.ISO_8859_1) }.getOrNull() }
            ?.map { it.trim() }?.filter { it.isNotEmpty() }
        val names: List<String> = when {
            mti == null -> model.materials
            mti.size == sets * n -> List(n) { i -> mti[set.coerceIn(0, sets - 1) * n + i] }
            else -> { notes += "$lodName.mti has ${mti.size} names for $sets sets of $n"; model.materials }
        }
        val entries = mtl(dir)
        if (entries.isEmpty()) notes += "no Materials.mtl in ${dir.name}"
        val group = if (sets > 1 && entries.size % sets == 0) entries.size / sets else 0
        val looks = names.map { name ->
            val own = if (group > 0) entries.subList(set.coerceIn(0, sets - 1) * group, (set.coerceIn(0, sets - 1) + 1) * group).firstOrNull { it.name.equals(name, true) } else null
            val e = own ?: entries.firstOrNull { it.name.equals(name, true) }
            if (e == null) { notes += "material $name is not in Materials.mtl"; Look(null, 0, name) }
            else {
                var flags = 0
                val tpl = e.template.lowercase()
                if (tpl.startsWith("pbr-glass") || tpl == "pbr-defaultalpha") flags = flags or HangarFormat.TRI_ALPHA
                if (tpl == "pbr-afterburner" || tpl == "pure-pbr-emissive") flags = flags or HangarFormat.TRI_ADDITIVE
                if (e.cull.equals("NONE", true)) flags = flags or HangarFormat.TRI_DOUBLE
                val file = e.albedo?.let { texturePath(db, dir, it).also { f -> if (f == null) notes += "$name: ${e.albedo} not found" } }
                val ao = if (file != null) e.ao?.let { texturePath(db, dir, it) } else null
                Look(file, flags, name, ao)
            }
        }
        return Materials(looks, null, notes)
    }

    class MtlEntry(val name: String, val template: String, val cull: String, val albedo: String?, val ao: String? = null)

    private val mtls = ConcurrentHashMap<String, List<MtlEntry>>()

    /** The folder's `Materials.mtl` (JSON; `//` comments and trailing commas tolerated). */
    fun mtl(dir: ModelDir): List<MtlEntry> {
        val f = dir.file("Materials.mtl") ?: return emptyList()
        val k = CampaignArchive.key(f)
        mtls[k]?.let { return it }
        val list = try {
            val text = cleanJson(f.readText(Charsets.UTF_8).removePrefix("﻿"))
            val root = Json { isLenient = true; ignoreUnknownKeys = true }.parseToJsonElement(text).jsonObject
            (root["Materials"] as? JsonArray).orEmpty().mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                fun str(e: kotlinx.serialization.json.JsonElement?) = (e as? JsonPrimitive)?.content
                val name = str(o["Name"]) ?: return@mapNotNull null
                val tpl = when (val t = o["Template"]) { is JsonObject -> str(t["Material"]) ?: str(t["File"]); else -> str(t) }.orEmpty()
                val cull = (o["Flags"] as? JsonObject)?.let { str(it["Cull"]) }.orEmpty()
                val textures = (o["Textures"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
                fun slot(n: String) = textures.firstOrNull { t -> (t["Slot"] as? JsonPrimitive)?.content?.trim() == n }?.let { str(it["File"]) }?.trim()?.takeIf { it.isNotEmpty() }
                // slot 1 is the ARMW map (ambient occlusion, roughness, metal, wear) in every PBR material that has one
                val ao = slot("1")?.takeIf { it.contains("armw", ignoreCase = true) }
                MtlEntry(name.trim(), tpl.trim(), cull.trim(), slot("0"), ao)
            }
        } catch (_: Throwable) { emptyList() }
        if (mtls.size > 2000) mtls.clear()
        mtls[k] = list
        return list
    }

    /** JSON with `//` and `/* */` comments outside strings taken out, and commas before `}` or `]` dropped. */
    fun cleanJson(s: String): String {
        val out = StringBuilder(s.length)
        var i = 0
        var inStr = false
        while (i < s.length) {
            val c = s[i]
            if (inStr) {
                out.append(c)
                if (c == '\\' && i + 1 < s.length) { out.append(s[i + 1]); i += 2; continue }
                if (c == '"') inStr = false
                i++; continue
            }
            when {
                c == '"' -> { inStr = true; out.append(c); i++ }
                c == '/' && i + 1 < s.length && s[i + 1] == '/' -> { while (i < s.length && s[i] != '\n') i++ }
                c == '/' && i + 1 < s.length && s[i + 1] == '*' -> { val e = s.indexOf("*/", i + 2); i = if (e < 0) s.length else e + 2 }
                c == ',' -> {
                    var j = i + 1
                    while (j < s.length && s[j].isWhitespace()) j++
                    if (j < s.length && (s[j] == '}' || s[j] == ']')) i++ else { out.append(c); i++ }
                }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }

    /** A material's texture path: `name.dds` (the model folder), `<n>/name.dds` (`Models/<n>`), `_MiscTex/…`, `Data/…`. */
    fun texturePath(db: Db, dir: ModelDir, path: String): File? {
        val p = path.replace('/', '\\').trimStart('\\')
        val first = p.substringBefore('\\')
        val rest = p.substringAfter('\\', "")
        return when {
            rest.isEmpty() -> dir.file(p)
            first.equals("Data", true) -> Theaters.resolveFile(db.set.root, p)
            first.toIntOrNull() != null -> db.modelDir(first.toInt())?.file(rest)
            first.equals("_MiscTex", true) -> db.roots.firstNotNullOfOrNull { r -> Theaters.resolveDir(r, "Models")?.let { Theaters.resolveFile(it, p) } }
            else -> dir.file(p)
                ?: db.roots.firstNotNullOfOrNull { r -> Theaters.resolveDir(r, "Models")?.let { Theaters.resolveFile(it, p) } }
        }
    }

    /** Version 1's texture [id]: `KoreaObj_HiRes\<id>.dds` when it exists and high-resolution textures are on, else `KoreaObj\<id>.dds`. */
    fun koreaObj(db: Db, id: Int): File? {
        if (id < 0) return null
        if (db.hiRes) db.roots.firstNotNullOfOrNull { r -> Theaters.resolveDir(r, "KoreaObj_HiRes")?.let { Theaters.resolveFile(it, "$id.dds") } }?.let { return it }
        return db.roots.firstNotNullOfOrNull { r -> Theaters.resolveDir(r, "KoreaObj")?.let { Theaters.resolveFile(it, "$id.dds") } }
    }

    // ================================================================================================ stores

    /** One store of a loadout, as BMS hangs it: the weapon, the pylon and rack it chose, and the load order. */
    class Store(
        val n: Int, val key: String, val count: Int, val wid: Int, val name: String,
        val pylonCt: Int, val rackCt: Int, val stations: Int, val loadOrder: List<Int>,
        /** why it is not drawn (null: drawn) */
        val why: String?,
    )

    /** The store [key] x [count] on hardpoint [n] of [ac]: which weapon, pylon and rack, or why none. */
    fun store(db: Db, ac: Aircraft, n: Int, key: String, count: Int): Store {
        fun refuse(why: String, wid: Int = -1) = Store(n, key, count, wid, if (wid >= 0) db.wcdName(wid) else key, 0, 0, 0, emptyList(), why)
        val hp = ac.hardpoints[n] ?: return refuse("${ac.name} has no hardpoint $n")
        if (count <= 0) return refuse("a count of $count")
        if (!hp.visible) return refuse("Falcon BMS does not draw stores on hardpoint $n of ${ac.name}")
        val want = key.trim().lowercase()
        val wid: Int = if (hp.count == 255) {
            val list = db.wld[hp.idx] ?: return refuse("hardpoint $n's list (WLD ${hp.idx}) is missing")
            (0 until 64).firstNotNullOfOrNull { j ->
                db.int(list, "WpnIdx_$j")?.takeIf { it >= 0 && Theaters.slug(db.wcdName(it)) == want }
            } ?: return refuse("$key is not on hardpoint $n's list")
        } else {
            hp.idx.takeIf { Theaters.slug(db.wcdName(it)) == want } ?: return refuse("hardpoint $n carries only ${db.wcdName(hp.idx)}")
        }
        val group = ac.groups.getOrNull(n)?.takeIf { it.isNotEmpty() } ?: return refuse("hardpoint $n has no rack group in the aircraft data", wid)
        val best = db.racks.findBest(group, wid, count, db.weaponClass(wid), db.swdOf(wid))
            ?: return refuse("no rack of group $group takes ${db.wcdName(wid)} x $count", wid)
        return Store(n, key, count, wid, db.wcdName(wid), best.pylonCt, best.rack.ct, best.rack.stations, best.loadOrder, null)
    }
}

/**
 * `BmsRack.dat` with what the Hangar needs (the extractor's reader leaves out load orders): racks (`definerack`:
 * `rackct`, `rackstations`, `addwid`, `addwclass`, `addswd`, `addloadorder`) and hardpoint groups (`definegroup` →
 * `addpylon` → `pylonct`, `addrack`), each in the file's order.
 */
class BmsRack(val racks: Map<String, Rack>, val groups: Map<String, Group>) {
    class Rack(val name: String) {
        var ct = 0; var stations = 1
        val wids = HashSet<Int>(); val swds = HashSet<Int>(); val classes = HashSet<String>()
        val loadOrders = ArrayList<List<Int>>()
    }
    class Pylon { var ct = 0; val racks = ArrayList<String>() }
    class Group(val name: String) { val pylons = ArrayList<Pylon>() }

    class Choice(val pylonCt: Int, val rack: Rack, val loadOrder: List<Int>)

    /**
     * `RDFindBestRack(group, weapon, count)`: the group's pylons in file order, each pylon's racks in file order, the
     * first rack with at least [count] stations that lists the weapon by number; else by its class; else by its
     * SWD. The load order is the first `addloadorder` line with at least [count] entries.
     */
    fun findBest(group: String, wid: Int, count: Int, cls: String?, swd: Int?): Choice? {
        val g = groups.entries.firstOrNull { it.key.equals(group, true) }?.value ?: return null
        val passes: List<(Rack) -> Boolean> = listOf(
            { r -> wid in r.wids },
            { r -> cls != null && cls in r.classes },
            { r -> swd != null && swd in r.swds },
        )
        for (pass in passes) for (p in g.pylons) for (rn in p.racks) {
            val r = racks.entries.firstOrNull { it.key.equals(rn, true) }?.value ?: continue
            if (r.stations >= count && pass(r)) return Choice(p.ct, r, r.loadOrders.firstOrNull { it.size >= count }.orEmpty())
        }
        return null
    }

    companion object {
        private val SPLIT = Regex("[\\s,]+")

        fun parse(text: String): BmsRack {
            val racks = LinkedHashMap<String, Rack>(); val groups = LinkedHashMap<String, Group>()
            var rack: Rack? = null; var group: Group? = null; var pylon: Pylon? = null
            for (raw in text.split("\r\n", "\n", "\r")) {
                val line = raw.substringBefore('#').trim()
                if (line.isEmpty()) continue
                val words = line.split(SPLIT).filter { it.isNotEmpty() }
                if (words.isEmpty()) continue
                val rest = words.drop(1)
                fun ints() = rest.mapNotNull { it.toIntOrNull() }
                when (words[0].lowercase()) {
                    "definerack" -> { val r = Rack(rest.firstOrNull() ?: ""); racks[r.name] = r; rack = r; group = null; pylon = null }
                    "definegroup" -> { val g = Group(rest.firstOrNull() ?: ""); groups[g.name] = g; group = g; rack = null; pylon = null }
                    "rackct" -> rack?.ct = rest.firstOrNull()?.toIntOrNull() ?: 0
                    "rackstations" -> rack?.stations = rest.firstOrNull()?.toIntOrNull() ?: 1
                    "addwid" -> rack?.wids?.addAll(ints())
                    "addswd" -> rack?.swds?.addAll(ints())
                    "addwclass" -> rack?.classes?.addAll(rest.map { it.lowercase() })
                    "addloadorder" -> rack?.loadOrders?.add(ints())
                    "addpylon" -> group?.let { g -> val p = Pylon(); g.pylons += p; pylon = p }
                    "pylonct" -> pylon?.ct = rest.firstOrNull()?.toIntOrNull() ?: 0
                    "addrack" -> rest.firstOrNull()?.let { pylon?.racks?.add(it) }
                }
            }
            return BmsRack(racks, groups)
        }
    }
}
