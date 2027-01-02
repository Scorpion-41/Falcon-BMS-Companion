package com.bmscompanion.app.data

import com.bmscompanion.app.data.airfield.Airfield

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.serializer
import java.util.concurrent.ConcurrentHashMap

/** Loads bundled BMS data from assets lazily and caches it for the app lifetime. */
object Repo {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }
    private val cache = ConcurrentHashMap<String, Deferred<Any?>>()

    /** when each of [cache]'s entries was last asked for, for [sweep] */
    private val used = ConcurrentHashMap<String, Long>()

    /**
     * Forgets the data nobody asked for in the last [idleMs] (the aircraft list, the encyclopedia, the fields' ground
     * charts …): it is read again, in a fraction of a second, when a page wants it. A page on screen keeps what it holds.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun sweep(idleMs: Long = 180_000L) {
        val now = System.currentTimeMillis()
        for (k in cache.keys.toList()) {
            if (k in SMALL || k.startsWith("mergedIndex")) continue
            if (cache[k]?.isCompleted == true && now - (used[k] ?: 0L) >= idleMs) { cache.remove(k); used.remove(k) }
        }
    }

    /** kept whatever happens: a few kilobytes every page reads */
    private val SMALL = setOf("data/index.json", "photoCredits")

    fun init(context: Context) {
        app = context.applicationContext
        ImportedCopy.init(java.io.File(app.filesDir, "imported"))
        prefs = app.getSharedPreferences("bmscompanion", Context.MODE_PRIVATE)
        _favorites.value = prefs.getStringSet("favorites", emptySet())!!.toSet()
        selectedTheater.value = prefs.getString("theater", "korea-kto") ?: "korea-kto"
        followBms.value = getInt("theater_follow", 1) != 0
        MemoryCare.onTrim("data") { sweep(0L) }
        MemoryCare.onTrim("pictures") { trimBitmaps() }
        scope.async {
            // Airfield/map pickers only offer main theaters; migrate an old add-on selection to its main theater.
            val idx = index()
            val cur = idx.theaters.firstOrNull { it.id == selectedTheater.value }
            if (cur != null && !cur.listed) cur.mainTheater?.let { m -> kotlinx.coroutines.withContext(Dispatchers.Main) { migratePin(m) } }
        }
    }

    private inline fun <reified T> load(path: String): Deferred<T?> {
        used[path] = System.currentTimeMillis()
        @Suppress("UNCHECKED_CAST")
        return cache.getOrPut(path) {
            scope.async {
                runCatching {
                    openAsset(path).use { stream ->
                        // read as it is decoded: a 7 MB file is never in memory whole, twice over
                        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
                        json.decodeFromStream(serializer<T>(), stream.buffered())
                    }
                }.onFailure { android.util.Log.e("Repo", "load $path", it) }.getOrNull()
            }
        } as Deferred<T?>
    }

    private suspend fun bundledTheaterIds(): Set<String> = load<DataIndex>("data/index.json").await()?.theaters?.mapTo(HashSet()) { it.id }.orEmpty()

    /** The bundled index with the theaters imported on the linked PC appended (`ImportedData.mergeIndex`, [ImportedCopy]). */
    suspend fun index(): DataIndex = mapCache("mergedIndex") {
        ImportedData.mergeIndex(load<DataIndex>("data/index.json").await() ?: DataIndex(), ImportedCopy.list().theaters.map { it.entry })
    }
    // BMS's empty slots ("*free", "--Free Slot--") never reach a list: `Placeholders` in Models.kt
    // the imported theaters' rows are laid over the bundled ones (ImportedData)
    suspend fun aircraft(): List<Aircraft> = mapCache("aircraftList") {
        Compact.aircraft(Placeholders.aircraft(ImportedData.mergeAircraft(load<List<Aircraft>>("data/aircraft.json").await().orEmpty(), ImportedCopy.catalog("aircraft", Aircraft.serializer(), bundledTheaterIds())))).also { cache.remove("data/aircraft.json") }
    }
    suspend fun weapons(): List<Weapon> = mapCache("weaponList") {
        Compact.weapons(Placeholders.weapons(ImportedData.mergeWeapons(load<List<Weapon>>("data/weapons.json").await().orEmpty(), ImportedCopy.catalog("weapons", Weapon.serializer(), bundledTheaterIds())))).also { cache.remove("data/weapons.json") }
    }
    suspend fun encyclopedia(): List<EncyEntry> = mapCache("encyList") {
        Compact.encyclopedia(Placeholders.named(ImportedData.mergeEncyclopedia(load<List<EncyEntry>>("data/encyclopedia.json").await().orEmpty(), ImportedCopy.catalog("encyclopedia", EncyEntry.serializer(), bundledTheaterIds()))) { it.name }).also { cache.remove("data/encyclopedia.json") }
    }

    /**
     * A bundled asset, else the same path in this device's copy of the theaters imported on the linked PC (after
     * 1.4.4, [ImportedCopy]): the bundled data always wins.
     */
    private fun openAsset(path: String): java.io.InputStream =
        try { app.assets.open(path) } catch (e: java.io.FileNotFoundException) { ImportedCopy.file(path)?.inputStream() ?: throw e }

    /**
     * The linked PC's imported theaters changed ([com.bmscompanion.app.data.mission.BridgeInfo.importedTheaters]):
     * the copy is brought up to date, then what depends on it is read again.
     */
    suspend fun importedStamp(stamp: String) {
        ImportedCopy.sync(stamp)?.let(::importedChanged)
    }

    /** Forgets what depends on the imported theaters; the bundled files stay cached. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun importedChanged(paths: Set<String>) {
        listOf("mergedIndex", "aircraftList", "weaponList", "encyList", "weaponMap", "aircraftMap", "encyMap").forEach { cache.remove(it) }
        // the imported files read before (a re-import or a Remove changed them)
        paths.forEach { cache.remove(it); cache.remove("text:$it") }
        cache.entries.removeIf { (k, v) -> v.isCompleted && runCatching { v.getCompleted() == null }.getOrDefault(false) && (k.startsWith("data/") || k.startsWith("text:")) }
        bitmaps.snapshot().keys.filter { it.startsWith("maps/x-") || it.startsWith("img/") }.forEach { bitmaps.remove(it) }
    }
    /** An airport set, its radios, TACAN and ILS laid over with the PC's `Stations+Ils.dat` while the PC answers ([com.bmscompanion.app.data.mission.LiveStations]). */
    suspend fun airportSet(id: String): AirportSet =
        com.bmscompanion.app.data.mission.LiveStations.apply(id, load<AirportSet>("data/airports/$id.json").await() ?: AirportSet())

    /** Which ground chart file each field uses, by campaign objective id (the airport's own id). */
    suspend fun airfieldIndex(setId: String): Map<String, String> = load<Map<String, String>>("data/airfields/$setId.json").await().orEmpty()

    /** One field's ground chart: runways, taxi networks, ramp spots. */
    suspend fun airfield(setId: String, airportId: Int): Airfield? {
        val file = airfieldIndex(setId)[airportId.toString()] ?: return null
        return load<Airfield>("data/airfields/$file.json").await()
    }

    suspend fun radio(id: String): List<RadioEntry> = load<List<RadioEntry>>("data/radio/$id.json").await().orEmpty()
    suspend fun charts(setId: String): Map<String, List<ChartRef>> = load<Map<String, Map<String, List<ChartRef>>>>("data/charts.json").await()?.get(setId).orEmpty()
    suspend fun hotas(id: String): HotasFile? = load<HotasFile>("data/curated/hotas_$id.json").await()
    suspend fun harm(): HarmFile? = load<HarmFile>("data/curated/harm.json").await()
    suspend fun rwr(): RwrFile? = load<RwrFile>("data/curated/rwr.json").await()
    suspend fun comms(): CommsFile? = load<CommsFile>("data/curated/comms.json").await()

    suspend fun threatFiles(): List<ThreatFile> = listOfNotNull(
        load<ThreatFile>("data/curated/threats_airdefense.json").await(),
        load<ThreatFile>("data/curated/threats_air_sea.json").await(),
    )

    suspend fun threats(): List<Threat> = Placeholders.named(threatFiles().flatMap { it.threats }) { it.name }

    suspend fun checklists(): List<Checklist> {
        val files = withContext(Dispatchers.IO) { app.assets.list("data/curated")?.toList().orEmpty() }
        return files.filter { it.startsWith("checklist_") }.sortedBy { listOf("checklist_f16cm.json", "checklist_f16cj.json", "checklist_f15c.json").indexOf(it).let { i -> if (i < 0) 99 else i } }.mapNotNull { load<Checklist>("data/curated/$it").await() }
    }

    suspend fun weaponMap(): Map<String, Weapon> = mapCache("weaponMap") { weapons().associateBy { it.key } }
    suspend fun aircraftMap(): Map<String, Aircraft> = mapCache("aircraftMap") { aircraft().associateBy { it.key } }
    suspend fun encyMap(): Map<String, EncyEntry> = mapCache("encyMap") { encyclopedia().associateBy { it.key } }
    /** The Reference section's photographs and their credits (Wikimedia Commons), by picture id. */
    suspend fun photoCredits(): Map<String, PhotoCredit> = mapCache("photoCredits") {
        load<PhotoCredits>("data/credits/photos.json").await()?.photos.orEmpty().associateBy { it.id }
    }
    suspend fun theater(id: String): Theater? = index().theaters.firstOrNull { it.id == id }
    suspend fun mainTheaters(): List<Theater> = index().theaters.filter { it.listed }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> mapCache(key: String, build: suspend () -> T): T {
        used[key] = System.currentTimeMillis()
        return (cache.getOrPut(key) { scope.async { build() } } as Deferred<T>).await()
    }

    /** Theater display name lookup (synchronous after index loaded). */
    suspend fun theaterNames(): Map<String, String> = index().theaters.associate { it.id to it.name }

    /** Map landmarks (borders, provinces, labels, places) for a map id such as "korea". */
    /** Every Falcon BMS config option: what it does, what it defaults to, which group it belongs in. */
    suspend fun cfgOptions(): CfgCatalog = load<CfgCatalog>("data/cfg/options.json").await() ?: CfgCatalog()

    suspend fun geo(mapId: String): GeoLayers? = load<GeoLayers>("data/geo/$mapId.json").await()

    /**
     * One Weapon Delivery Planner page, as Falcas laid it out (see docs/WDP-PORT.md).
     *
     * Cached like every other asset, because a page is read once and then drawn many times — cntDTC alone is
     * 1,878 controls and re-parsing it on every recomposition would be felt.
     */
    suspend fun wdpForm(form: String): com.bmscompanion.app.data.wdp.WdpForm? =
        load<com.bmscompanion.app.data.wdp.WdpForm>("data/wdp/$form.json").await()

    /**
     * An asset as plain text, cached like every other: the Weapon Delivery Planner engine tables and databases,
     * which are Falcas’s own formats and parsed by the ported code rather than by the JSON serializer.
     */
    suspend fun text(path: String): String? {
        used["text:$path"] = System.currentTimeMillis()
        @Suppress("UNCHECKED_CAST")
        val d = cache.getOrPut("text:$path") {
            scope.async { runCatching { openAsset(path).use { it.readBytes().decodeToString() } }.getOrNull() }
        } as Deferred<String?>
        return d.await()
    }

    // ---------- images ----------
    // a share of the heap this device allows (old tablets get ~64-128 MB in total), never more than 40 MB
    private val bitmaps = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).coerceIn(8L * 1024 * 1024, 40L * 1024 * 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun bitmap(path: String, sample: Int = 1): Bitmap? {
        val key = "$path@$sample"
        bitmaps.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            runCatching { openAsset(path).use { BitmapFactory.decodeStream(it, null, opts) } }.getOrNull()?.also { bitmaps.put(key, it) }
        }
    }

    /**
     * A device with little memory for apps (old tablets and phones): maps then load half-size tiles, which look
     * slightly softer but use a quarter of the memory. Forced on with the BMSC_SMALL_TILES debug setting.
     */
    val lowMemory: Boolean by lazy {
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        am.isLowRamDevice || am.memoryClass <= 192 || getInt("small_tiles", 0) == 1
    }

    /** Drops cached images (e.g. when the system asks for memory back). */
    fun trimBitmaps() = bitmaps.evictAll()

    /** Decodes downloaded image bytes (e.g. screenshots from the BMS PC); [sample] > 1 decodes a smaller copy. */
    suspend fun decodeBitmap(bytes: ByteArray, sample: Int = 1): Bitmap? = withContext(Dispatchers.Default) {
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull()
    }

    fun tacrefImagePath(pic: String?) = pic?.let { "img/tacref/${it.lowercase()}.webp" }

    // ---------- preferences ----------
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites
    val selectedTheater = mutableStateOf("korea-kto")

    fun toggleFavorite(id: String) {
        val s = _favorites.value.toMutableSet()
        if (!s.add(id)) s.remove(id)
        _favorites.value = s
        prefs.edit().putStringSet("favorites", s).apply()
    }

    /** The pilot's choice in a theater picker: pins that theater, and so stops following Falcon BMS's (review #13). */
    fun setTheater(id: String) {
        selectedTheater.value = id
        prefs.edit().putString("theater", id).apply()
        if (followBms.value) setFollowBms(false)
    }

    /**
     * Reference follows the theater Falcon BMS is set to while this device is linked (review #13): `theater_follow`, this
     * device's own (in `MissionPrefs`' exclusions), on unless the pilot pins one. While following, [selectedTheater] is
     * BMS's (`TheaterFollow`) and the pref `theater` keeps the pinned one, shown again when the link is gone.
     */
    val followBms = mutableStateOf(true)

    /** The bundled theater id Falcon BMS is set to while followed and linked, else null (`TheaterFollow` keeps it). */
    val bmsTheater = mutableStateOf<String?>(null)

    /** The theater the pilot pinned (the pref), whatever is shown while following. */
    val pinnedTheater: String get() = getString("theater") ?: "korea-kto"

    fun setFollowBms(on: Boolean) {
        followBms.value = on
        putInt("theater_follow", if (on) 1 else 0)
        if (!on) bmsTheater.value = null
        selectedTheater.value = bmsTheater.value ?: pinnedTheater
    }

    /** An add-on pinned by an older version becomes its main theater, without unpinning or overriding a followed one. */
    private fun migratePin(id: String) {
        prefs.edit().putString("theater", id).apply()
        if (bmsTheater.value == null) selectedTheater.value = id
    }

    // a value another device sent (MissionSync) may have come as another type than this device kept it: read tolerantly
    fun getInt(key: String, def: Int = 0): Int = try { prefs.getInt(key, def) } catch (e: ClassCastException) { prefs.all[key]?.toString()?.trim()?.toIntOrNull() ?: def }
    fun putInt(key: String, v: Int) { prefs.edit().putInt(key, v).apply(); com.bmscompanion.app.data.mission.MissionSync.touched(key) }
    fun getString(key: String): String? = try { prefs.getString(key, null) } catch (e: ClassCastException) { prefs.all[key]?.let { if (it is Set<*>) json.encodeToString(stringList, it.map { s -> s.toString() }) else it.toString() } }
    fun putString(key: String, v: String?) { prefs.edit().putString(key, v).apply(); com.bmscompanion.app.data.mission.MissionSync.touched(key) }
    fun getStringSet(key: String): Set<String> = try { prefs.getStringSet(key, emptySet())!!.toSet() } catch (e: ClassCastException) {
        prefs.all[key]?.toString()?.let { runCatching { json.decodeFromString(stringList, it).toSet() }.getOrNull() }.orEmpty()
    }
    fun putStringSet(key: String, v: Set<String>) { prefs.edit().putStringSet(key, v).apply(); com.bmscompanion.app.data.mission.MissionSync.touched(key) }

    // ---------- the Mission section on every device (MissionSync) ----------
    private val stringList = kotlinx.serialization.builtins.ListSerializer(serializer<String>())

    /** what kind of device this is, in a word, for the PC's record of who changed what */
    const val deviceKind = "Android"

    /** A preference as it is kept here: its type ("i", "s", "S" a set as a JSON list) and its text; null when not set. */
    fun prefRaw(key: String): Pair<String, String>? = when (val v = prefs.all[key]) {
        null -> null
        is Int -> "i" to v.toString()
        is Set<*> -> "S" to json.encodeToString(stringList, v.map { it.toString() })
        else -> "s" to v.toString()
    }

    /** Every preference kept on this device. */
    fun prefKeys(): Set<String> = prefs.all.keys.toSet()

    /**
     * Another device's value, written without telling [com.bmscompanion.app.data.mission.MissionSync] (it is not this
     * device's change). Kept in the type this device keeps the key in, else the type it came as.
     */
    fun adoptPref(key: String, type: String, value: String?) {
        val e = prefs.edit()
        if (value == null) { e.remove(key).apply(); return }
        val here = prefs.all[key]
        val t = when (here) { null -> type; is Int -> "i"; is Set<*> -> "S"; else -> "s" }
        when (t) {
            "i" -> value.trim().toIntOrNull()?.let { e.putInt(key, it) } ?: e.putString(key, value)
            "S" -> runCatching { json.decodeFromString(stringList, value).toSet() }.getOrNull()?.let { e.putStringSet(key, it) } ?: e.putString(key, value)
            else -> e.putString(key, value)
        }
        e.apply()
    }
}

object Labels {
    val weaponCategory = linkedMapOf(
        "AAM_IR" to "IR Air-to-Air",
        "AAM_RADAR" to "Radar Air-to-Air",
        "AGM" to "Air-to-Ground Missiles",
        "ARM" to "Anti-Radiation",
        "ANTI_SHIP" to "Anti-Ship",
        "BOMB_GP" to "General Purpose Bombs",
        "BOMB_LGB" to "Laser Guided Bombs",
        "BOMB_GUIDED" to "GPS / TV / Glide Bombs",
        "BOMB_CLUSTER" to "Cluster Munitions",
        "BOMB_INCENDIARY" to "Incendiary / FAE",
        "BOMB_SPECIAL" to "Special Purpose",
        "BOMB_NUCLEAR" to "Nuclear",
        "ROCKETS" to "Rockets",
        "GUN" to "Guns",
        "GUN_POD" to "Gun Pods",
        "TARGETING_POD" to "Targeting Pods",
        "ECM_POD" to "ECM Pods",
        "CM_POD" to "Countermeasure Pods",
        "AVIONICS_POD" to "Nav / Datalink / Training Pods",
        "RECON_POD" to "Recon Pods",
        "FUEL_TANK" to "Fuel Tanks",
        "SAM" to "Surface-to-Air",
        "ATGM" to "Anti-Tank",
        "MISSILE_OTHER" to "Other Missiles",
        "OTHER" to "Other",
    )

    val threatCategory = linkedMapOf(
        "SAM" to "SAM Systems",
        "SAM_RADAR" to "SAM Radars",
        "SEARCH_RADAR" to "Search Radars",
        "AAA" to "AAA",
        "MANPADS" to "MANPADS",
        "AIRCRAFT" to "Aircraft",
        "AAM" to "Air-to-Air Missiles",
        "SHIP" to "Ships",
        "OTHER" to "Other",
    )
}

/**
 * This device's copy of the theaters imported on the linked BMS PC (after 1.4.4; Android only — the PC reads its own,
 * the browser reads the PC's merged files through `/assets`): `files/<path>` mirrors the PC's imported files
 * (`data/…`, `maps/…`, `img/…`), `catalog/<theater>/<name>.json` their catalogue rows, `list.json` the list last
 * taken, written last. [sync] fetches what the PC's list holds and this copy lacks (same path and size are kept),
 * deletes what it no longer lists, and is skipped while its stamp is the copy's.
 */
private object ImportedCopy {
    private var dir: java.io.File? = null
    @Volatile private var cached: ImportedList? = null
    private val lock = kotlinx.coroutines.sync.Mutex()
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }

    fun init(d: java.io.File) { dir = d }

    fun list(): ImportedList = cached ?: if (dir == null) ImportedList() else runCatching {
        json.decodeFromString(ImportedList.serializer(), java.io.File(dir, "list.json").readText())
    }.getOrDefault(ImportedList()).also { cached = it }

    /** The copy's file at [rel], or null; never outside the copy. */
    fun file(rel: String): java.io.File? {
        val d = dir ?: return null
        val clean = rel.replace('\\', '/').trim('/')
        if (clean.isEmpty() || clean.split('/').any { it == ".." || it == "." } || ':' in clean) return null
        if (list().theaters.isEmpty()) return null
        return java.io.File(d, "files/$clean").takeIf { it.isFile }
    }

    /** The catalogue rows of every theater copied, but one this app ships ([skip]: a PC older than the app imported
     *  a theater this version bundles — the bundled data wins whole). */
    fun <T> catalog(name: String, ser: kotlinx.serialization.KSerializer<T>, skip: Set<String>): List<T> = list().theaters.filter { it.catalog && it.entry.id !in skip }.flatMap { t ->
        runCatching { json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ser), java.io.File(dir, "catalog/${t.entry.id}/$name.json").readText()) }.getOrDefault(emptyList())
    }

    /**
     * Brings the copy to the PC's [stamp]: the paths that changed (to be read again), or null when nothing did. The
     * new list is kept only when every file arrived — else the copy keeps its stamp and the next link tries again
     * (a file already fetched is not fetched twice: same path, size and PC time as the list kept).
     */
    suspend fun sync(stamp: String): Set<String>? = lock.withLock {
        val d = dir ?: return null
        val was = list()
        if (stamp == was.stamp) return null
        val now = if (stamp.isEmpty()) ImportedList() else {
            val bytes = com.bmscompanion.app.data.mission.MissionLink.fetchBytes("/api/theaters/imported") ?: return null
            runCatching { json.decodeFromString(ImportedList.serializer(), bytes.decodeToString()) }.getOrNull() ?: return null
        }
        val known = was.theaters.flatMap { it.files }.associateBy { it.path }
        var complete = true
        val changed = HashSet<String>()
        withContext(Dispatchers.IO) {
            val keep = HashSet<String>()
            for (t in now.theaters) {
                for (f in t.files) {
                    val target = java.io.File(d, "files/" + f.path).takeIf { safe(d, it) } ?: continue
                    keep += target.canonicalPath
                    val k = known[f.path]
                    if (k != null && k.size == f.size && k.mtime == f.mtime && target.isFile && target.length() == f.size) continue
                    val b = com.bmscompanion.app.data.mission.MissionLink.fetchBytes("/api/theaters/file?path=" + java.net.URLEncoder.encode(f.path, "UTF-8"), 60_000)
                    if (b == null || b.size.toLong() != f.size || !put(target, b)) { complete = false; continue }
                    changed += f.path
                }
                if (t.catalog) for (name in listOf("aircraft", "weapons", "encyclopedia")) {
                    val target = java.io.File(d, "catalog/${t.entry.id}/$name.json").takeIf { safe(d, it) } ?: continue
                    keep += target.canonicalPath
                    val b = com.bmscompanion.app.data.mission.MissionLink.fetchBytes("/api/theaters/file?path=" + java.net.URLEncoder.encode("catalog/${t.entry.id}/$name.json", "UTF-8"), 60_000)
                    if (b == null || !put(target, b)) complete = false
                }
            }
            if (complete) {
                // what the PC no longer lists goes
                for (sub in listOf("files", "catalog")) java.io.File(d, sub).takeIf { it.isDirectory }?.walkBottomUp()?.forEach { f ->
                    if (f.isFile && f.canonicalPath !in keep) f.delete()
                    else if (f.isDirectory && f.list()?.isEmpty() == true) f.delete()
                }
                if (!put(java.io.File(d, "list.json"), json.encodeToString(ImportedList.serializer(), now).toByteArray())) complete = false
            }
        }
        if (!complete) return null
        cached = now
        changed + known.keys + now.theaters.flatMap { t -> t.files.map { it.path } }
    }

    private fun safe(d: java.io.File, f: java.io.File) = runCatching { f.canonicalPath.startsWith(d.canonicalPath + java.io.File.separator) }.getOrDefault(false)

    private fun put(f: java.io.File, b: ByteArray): Boolean = runCatching {
        f.parentFile?.mkdirs()
        val tmp = java.io.File(f.parentFile, f.name + ".part")
        java.io.FileOutputStream(tmp).use { o -> o.write(b); o.fd.sync() }
        tmp.renameTo(f) || (f.delete() && tmp.renameTo(f))
    }.getOrDefault(false)
}
