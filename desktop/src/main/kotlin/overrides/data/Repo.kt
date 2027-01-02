package com.bmscompanion.app.data

import com.bmscompanion.app.data.airfield.Airfield

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.serializer
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File
import java.io.InputStream
import java.net.JarURLConnection
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap

/**
 * PC version of the Android Repo: same API, but the bundled BMS data comes from the classpath
 * (app/src/main/assets is added as resources) and preferences live in %APPDATA%\BMS Companion\pc-app.properties.
 */
object Repo {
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

    fun init() {
        loadPrefs()
        _favorites.value = getStringSet("favorites")
        selectedTheater.value = getString("theater") ?: "korea-kto"
        followBms.value = getInt("theater_follow", 1) != 0
        MemoryCare.onTrim("data") { sweep(0L) }
        MemoryCare.onTrim("pictures") { trimBitmaps() }
        scope.async {
            // Airfield/map pickers only offer main theaters; migrate an old add-on selection to its main theater.
            val idx = index()
            val cur = idx.theaters.firstOrNull { it.id == selectedTheater.value }
            if (cur != null && !cur.listed) cur.mainTheater?.let { m -> withContext(Dispatchers.Main) { migratePin(m) } }
        }
    }

    /**
     * A bundled file, else the same path in a theater imported on this PC (after 1.4.4, `ImportedTheaters`): the
     * bundled data always wins, and an imported theater only ever adds files the app does not ship.
     */
    private fun open(path: String): InputStream =
        Repo::class.java.classLoader.getResourceAsStream(path)
            ?: com.bmscompanion.desktop.importer.ImportedTheaters.fileFor(path)?.inputStream()
            ?: throw java.io.FileNotFoundException(path)

    /**
     * Forgets what depends on the imported theaters (the index, the catalogue, a file asked for before it was there),
     * after an import is made, rebuilt or removed. The bundled files stay cached.
     */
    /** The devices' hook ([com.bmscompanion.app.data.mission.BridgeInfo.importedTheaters]): the PC's own window reads its imports in-process, so nothing to do. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun importedStamp(stamp: String) {}

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun importedChanged() {
        val keys = listOf("data/index.json", "data/aircraft.json", "data/weapons.json", "data/encyclopedia.json",
            "aircraftList", "weaponList", "encyList", "weaponMap", "aircraftMap", "encyMap", "mergedIndex")
        keys.forEach { cache.remove(it) }
        com.bmscompanion.desktop.bridge.CampaignFiles.forgetAirports()
        // every file an import may have given (not on the classpath) is read again: a re-import or Remove changes it
        cache.keys.filter { (it.startsWith("data/") && Repo::class.java.classLoader.getResource(it) == null) || it.contains('@') }.forEach { cache.remove(it) }
        // a file an earlier read found missing (null) is asked for again
        cache.entries.removeIf { (k, v) -> v.isCompleted && runCatching { v.getCompleted() == null }.getOrDefault(false) && (k.startsWith("data/") || k.startsWith("text:")) }
        synchronized(bitmaps) { bitmaps.keys.filter { it.startsWith("maps/x-") || it.startsWith("img/") }.forEach { k -> bitmaps.remove(k)?.let { bitmapBytes -= it.byteCount } } }
    }

    private inline fun <reified T> load(path: String): Deferred<T?> {
        used[path] = System.currentTimeMillis()
        @Suppress("UNCHECKED_CAST")
        return cache.getOrPut(path) {
            scope.async {
                runCatching {
                    // read as it is decoded: a 7 MB file is never in memory whole, twice over
                    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
                    open(path).buffered().use { stream -> json.decodeFromStream(serializer<T>(), stream) }
                }.onFailure { System.err.println("Repo: load $path failed: $it") }.getOrNull()
            }
        } as Deferred<T?>
    }

    /** The imported theaters' stamp, in the merged caches' keys: an import, a Remove or an install switch is never served stale. */
    private fun importedKey(): String = runCatching { com.bmscompanion.desktop.importer.ImportedTheaters.stamp() }.getOrDefault("")

    /** The bundled index with this PC's imported theaters appended (`ImportedData.mergeIndex`). */
    suspend fun index(): DataIndex = mapCache("mergedIndex@" + importedKey()) {
        ImportedData.mergeIndex(load<DataIndex>("data/index.json").await() ?: DataIndex(),
            runCatching { com.bmscompanion.desktop.importer.ImportedTheaters.entries() }.getOrDefault(emptyList()))
    }
    // BMS's empty slots ("*free", "--Free Slot--") never reach a list: `Placeholders` in Models.kt
    // the imported theaters' rows are laid over the bundled ones (ImportedData)
    private fun importedCatalog() = runCatching { com.bmscompanion.desktop.importer.ImportedTheaters.catalog() }.getOrNull()
    suspend fun aircraft(): List<Aircraft> = mapCache("aircraftList@" + importedKey()) {
        Compact.aircraft(Placeholders.aircraft(ImportedData.mergeAircraft(load<List<Aircraft>>("data/aircraft.json").await().orEmpty(), importedCatalog()?.aircraft.orEmpty()))).also { cache.remove("data/aircraft.json") }
    }
    suspend fun weapons(): List<Weapon> = mapCache("weaponList@" + importedKey()) {
        Compact.weapons(Placeholders.weapons(ImportedData.mergeWeapons(load<List<Weapon>>("data/weapons.json").await().orEmpty(), importedCatalog()?.weapons.orEmpty()))).also { cache.remove("data/weapons.json") }
    }
    suspend fun encyclopedia(): List<EncyEntry> = mapCache("encyList@" + importedKey()) {
        Compact.encyclopedia(Placeholders.named(ImportedData.mergeEncyclopedia(load<List<EncyEntry>>("data/encyclopedia.json").await().orEmpty(), importedCatalog()?.encyclopedia.orEmpty())) { it.name }).also { cache.remove("data/encyclopedia.json") }
    }
    /** An airport set, its radios, TACAN and ILS laid over with the PC's `Stations+Ils.dat` while the PC answers ([com.bmscompanion.app.data.mission.LiveStations]). */
    suspend fun airportSet(id: String): AirportSet =
        com.bmscompanion.app.data.mission.LiveStations.apply(id, bundledAirportSet(id))

    /** The airport set as the app ships it (the developer checks compare BMS's files with it). */
    suspend fun bundledAirportSet(id: String): AirportSet = load<AirportSet>("data/airports/$id.json").await() ?: AirportSet()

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
        val files = withContext(Dispatchers.IO) { listResources("data/curated") }
        return files.filter { it.startsWith("checklist_") }.sortedBy { listOf("checklist_f16cm.json", "checklist_f16cj.json", "checklist_f15c.json").indexOf(it).let { i -> if (i < 0) 99 else i } }.mapNotNull { load<Checklist>("data/curated/$it").await() }
    }

    /** File names directly inside a resource folder, whether running from the build folders or from the packaged jar. */
    private fun listResources(dir: String): List<String> {
        val url = Repo::class.java.classLoader.getResource("$dir/") ?: Repo::class.java.classLoader.getResource(dir) ?: return emptyList()
        return runCatching {
            when (url.protocol) {
                "file" -> File(url.toURI()).list()?.toList().orEmpty()
                // uncached connection: closing a cached JarFile would break the class loader that shares it
                "jar" -> (url.openConnection() as JarURLConnection).apply { useCaches = false }.jarFile.use { jar ->
                    jar.entries().toList().map { it.name }.filter { it.startsWith("$dir/") && it.length > dir.length + 1 }
                        .map { it.removePrefix("$dir/") }.filter { '/' !in it }
                }
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun weaponMap(): Map<String, Weapon> = mapCache("weaponMap@" + importedKey()) { weapons().associateBy { it.key } }
    suspend fun aircraftMap(): Map<String, Aircraft> = mapCache("aircraftMap@" + importedKey()) { aircraft().associateBy { it.key } }
    suspend fun encyMap(): Map<String, EncyEntry> = mapCache("encyMap@" + importedKey()) { encyclopedia().associateBy { it.key } }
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

    /** One Weapon Delivery Planner page as Falcas laid it out (docs/WDP-PORT.md); the shared Repo has the same. */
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
            scope.async { runCatching { open(path).use { it.readBytes().decodeToString() } }.getOrNull() }
        } as Deferred<String?>
        return d.await()
    }

    // ---------- images ----------
    // charts and map tiles; the map keeps its own visible tiles, so this only has to cover what is reused
    /** The PC always has room for full-size map tiles (see the Android Repo). */
    const val lowMemory = false

    private val BITMAP_BUDGET = (Runtime.getRuntime().maxMemory() / 8).coerceIn(24L * 1024 * 1024, 64L * 1024 * 1024)
    private val bitmaps = object : LinkedHashMap<String, Bitmap>(64, 0.75f, true) {}
    private var bitmapBytes = 0L

    suspend fun bitmap(path: String, sample: Int = 1): Bitmap? {
        val key = "$path@$sample"
        synchronized(bitmaps) { bitmaps[key] }?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val full = Image.makeFromEncoded(open(path).use { it.readBytes() })
                val img = if (sample > 1) {
                    // thumbnails (e.g. chart previews): keep a downscaled copy only, like Android's inSampleSize
                    val w = (full.width / sample).coerceAtLeast(1)
                    val h = (full.height / sample).coerceAtLeast(1)
                    Surface.makeRasterN32Premul(w, h).use { s ->
                        s.canvas.drawImageRect(full, Rect.makeWH(w.toFloat(), h.toFloat()))
                        s.makeImageSnapshot()
                    }.also { full.close() }
                } else full
                // the copy is the picture from here on; its source is given back now, not at some later collection
                Bitmap(img.toComposeImageBitmap().also { img.close() })
            }.getOrNull()?.also { b ->
                synchronized(bitmaps) {
                    bitmaps.put(key, b)?.let { bitmapBytes -= it.byteCount }
                    bitmapBytes += b.byteCount
                    val it = bitmaps.entries.iterator()
                    while (bitmapBytes > BITMAP_BUDGET && it.hasNext()) {
                        val e = it.next()
                        if (e.key == key) continue
                        bitmapBytes -= e.value.byteCount
                        it.remove()
                    }
                }
            }
        }
    }

    /** Decodes downloaded image bytes (e.g. screenshots from the BMS PC); [sample] > 1 keeps a smaller copy. */
    suspend fun decodeBitmap(bytes: ByteArray, sample: Int = 1): Bitmap? = withContext(Dispatchers.Default) {
        runCatching {
            val full = Image.makeFromEncoded(bytes)
            val img = if (sample > 1) {
                val w = (full.width / sample).coerceAtLeast(1)
                val h = (full.height / sample).coerceAtLeast(1)
                Surface.makeRasterN32Premul(w, h).use { s -> s.canvas.drawImageRect(full, Rect.makeWH(w.toFloat(), h.toFloat())); s.makeImageSnapshot() }.also { full.close() }
            } else full
            Bitmap(img.toComposeImageBitmap().also { img.close() })
        }.getOrNull()
    }

    /** Drops the pictures kept for later (a page on screen keeps its own). */
    fun trimBitmaps() = synchronized(bitmaps) { bitmaps.clear(); bitmapBytes = 0L }

    fun tacrefImagePath(pic: String?) = pic?.let { "img/tacref/${it.lowercase()}.webp" }

    // ---------- preferences ----------
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites
    val selectedTheater = mutableStateOf("korea-kto")

    fun toggleFavorite(id: String) {
        val s = _favorites.value.toMutableSet()
        if (!s.add(id)) s.remove(id)
        _favorites.value = s
        putStringSet("favorites", s)
    }

    /** The pilot's choice in a theater picker: pins that theater, and so stops following Falcon BMS's (review #13). */
    fun setTheater(id: String) {
        selectedTheater.value = id
        putString("theater", id)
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
        putString("theater", id)
        if (bmsTheater.value == null) selectedTheater.value = id
    }

    /** Same folder as the bridge's settings. */
    val settingsFolder: File = File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "BMS Companion")
    private val prefsFile = File(settingsFolder, "pc-app.properties")
    private val prefs = Properties()
    private val stringList = ListSerializer(String.serializer())

    private fun loadPrefs() {
        runCatching { if (prefsFile.exists()) prefsFile.inputStream().use { prefs.load(it) } }
    }

    private fun savePrefs() {
        scope.async {
            synchronized(prefsFile) {
                // taken here, not at the call: two saves in flight may run in either order, and one holding an older
                // copy that ran last put a setting back (a page that writes on every slider move does exactly this)
                val snapshot = synchronized(prefs) { Properties().also { it.putAll(prefs) } }
                runCatching {
                    settingsFolder.mkdirs()
                    val tmp = File(settingsFolder, "pc-app.properties.tmp")
                    tmp.outputStream().use { snapshot.store(it, "BMS Companion PC app") }
                    if (!tmp.renameTo(prefsFile)) { prefsFile.delete(); tmp.renameTo(prefsFile) }
                }
            }
        }
    }

    private fun set(key: String, v: String?, type: String = "s") {
        synchronized(prefs) {
            if (v == null) prefs.remove(key) else prefs.setProperty(key, v)
            // the type each key was written as, for another device that keeps types (Android): MissionSync
            types[key] = type
        }
        savePrefs()
        com.bmscompanion.app.data.mission.MissionSync.touched(key)
    }

    fun getInt(key: String, def: Int = 0) = synchronized(prefs) { prefs.getProperty(key) }?.trim()?.toIntOrNull() ?: def
    fun putInt(key: String, v: Int) = set(key, v.toString(), "i")
    fun getString(key: String): String? = synchronized(prefs) { prefs.getProperty(key) }
    fun putString(key: String, v: String?) = set(key, v)
    fun getStringSet(key: String): Set<String> =
        getString(key)?.let { runCatching { json.decodeFromString(stringList, it).toSet() }.getOrNull() }.orEmpty()
    fun putStringSet(key: String, v: Set<String>) = set(key, json.encodeToString(stringList, v.toList()), "S")

    // ---------- the Mission section on every device (MissionSync) ----------
    /** the type each key was last written as in this run ("i", "s", "S"); a key not written yet is "" (not known) */
    private val types = HashMap<String, String>()

    /** what kind of device this is, in a word, for the PC's record of who changed what */
    const val deviceKind = "PC"

    /** A preference as it is kept here: its type and its text; null when not set. */
    fun prefRaw(key: String): Pair<String, String>? = synchronized(prefs) { prefs.getProperty(key)?.let { (types[key] ?: "") to it } }

    /** Every preference kept here. */
    fun prefKeys(): Set<String> = synchronized(prefs) { prefs.stringPropertyNames().toSet() }

    /** Another device's value, written without telling MissionSync (it is not this device's change). */
    fun adoptPref(key: String, type: String, value: String?) {
        synchronized(prefs) {
            if (value == null) prefs.remove(key) else prefs.setProperty(key, value)
            if (type.isNotEmpty()) types[key] = type
        }
        savePrefs()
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
