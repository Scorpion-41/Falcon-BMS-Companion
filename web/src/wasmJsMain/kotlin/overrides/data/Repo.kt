package com.bmscompanion.app.data

import com.bmscompanion.app.data.airfield.Airfield

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.bmscompanion.web.httpBytes
import com.bmscompanion.web.httpText
import com.bmscompanion.web.storageGet
import com.bmscompanion.web.storageSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/**
 * Browser version of the Android Repo: same API. The bundled BMS data is downloaded on demand from the PC program
 * that serves the page (/assets/...), and preferences live in this browser (localStorage), so each device keeps its own.
 */
object Repo {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }
    private val cache = HashMap<String, Deferred<Any?>>()

    /** when each of [cache]'s entries was last asked for, for [sweep] */
    private val used = HashMap<String, Long>()

    /**
     * Forgets the data nobody asked for in the last [idleMs] (the aircraft list, the encyclopedia, the fields' ground
     * charts …): it is read again, in a fraction of a second, when a page wants it. A page on screen keeps what it holds.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun sweep(idleMs: Long = 180_000L) {
        val now = com.bmscompanion.web.nowMillis().toLong()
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
            if (cur != null && !cur.listed) cur.mainTheater?.let { m -> migratePin(m) }
        }
    }

    private suspend fun open(path: String): String = httpText("/assets/$path", timeoutMs = 120_000)

    private inline fun <reified T> load(path: String): Deferred<T?> {
        used[path] = com.bmscompanion.web.nowMillis().toLong()
        @Suppress("UNCHECKED_CAST")
        return cache.getOrPut(path) {
            scope.async {
                runCatching {
                    json.decodeFromString(serializer<T>(), open(path))
                }.onFailure { println("Repo: load $path failed: $it")
                    // asked again the next time (the link dropped for a moment), unless the PC said there is no such file
                    if ((it as? com.bmscompanion.web.HttpException)?.status != 404) cache.remove(path)
                }.getOrNull()
            }
        } as Deferred<T?>
    }

    suspend fun index(): DataIndex = load<DataIndex>("data/index.json").await() ?: DataIndex()
    // BMS's empty slots ("*free", "--Free Slot--") never reach a list: `Placeholders` in Models.kt
    suspend fun aircraft(): List<Aircraft> = mapCache("aircraftList") { Compact.aircraft(Placeholders.aircraft(load<List<Aircraft>>("data/aircraft.json").await().orEmpty())).also { cache.remove("data/aircraft.json") } }
    suspend fun weapons(): List<Weapon> = mapCache("weaponList") { Compact.weapons(Placeholders.weapons(load<List<Weapon>>("data/weapons.json").await().orEmpty())).also { cache.remove("data/weapons.json") } }
    suspend fun encyclopedia(): List<EncyEntry> = mapCache("encyList") { Compact.encyclopedia(Placeholders.named(load<List<EncyEntry>>("data/encyclopedia.json").await().orEmpty()) { it.name }).also { cache.remove("data/encyclopedia.json") } }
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
        val files = runCatching { json.decodeFromString(ListSerializer(String.serializer()), httpText("/api/assets?dir=data/curated")) }
            .getOrDefault(listOf("checklist_f16cm.json", "checklist_f16cj.json", "checklist_f15c.json"))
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
        used[key] = com.bmscompanion.web.nowMillis().toLong()
        val made = (cache.getOrPut(key) { scope.async { build() } } as Deferred<T>).await()
        // nothing came (the PC was away): not kept, or the list would stay empty until the page is loaded again
        if ((made as? Collection<*>)?.isEmpty() == true || (made as? Map<*, *>)?.isEmpty() == true) cache.remove(key)
        return made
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
        used["text:$path"] = com.bmscompanion.web.nowMillis().toLong()
        @Suppress("UNCHECKED_CAST")
        val d = cache.getOrPut("text:$path") {
            scope.async { runCatching { open(path) }.onFailure { cache.remove("text:$path") }.getOrNull() }
        } as Deferred<String?>
        return d.await()
    }

    /**
     * The PC's imported theaters changed ([com.bmscompanion.app.data.mission.BridgeInfo.importedTheaters], after
     * 1.4.4): the PC serves them merged under `/assets`, so what depends on them is read again.
     */
    private var importedSeen = ""
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    suspend fun importedStamp(stamp: String) {
        if (stamp == importedSeen) return
        importedSeen = stamp
        listOf("data/index.json", "data/aircraft.json", "data/weapons.json", "data/encyclopedia.json",
            "aircraftList", "weaponList", "encyList", "weaponMap", "aircraftMap", "encyMap").forEach { cache.remove(it) }
        // the browser cannot tell a bundled file from an imported one: every data file is read again (the HTTP cache keeps it cheap)
        cache.keys.filter { it.startsWith("data/") || it.startsWith("text:") }.forEach { cache.remove(it) }
        bitmaps.keys.filter { it.startsWith("maps/x-") || it.startsWith("img/") }.forEach { k -> bitmaps.remove(k)?.let { bitmapBytes -= it.byteCount } }
    }

    // ---------- images ----------
    /** Browsers get full-size map tiles; the page would otherwise look soft on high-resolution screens. */
    const val lowMemory = false

    private const val BITMAP_BUDGET = 40L * 1024 * 1024
    private val bitmaps = LinkedHashMap<String, Bitmap>()
    private var bitmapBytes = 0L

    suspend fun bitmap(path: String, sample: Int = 1): Bitmap? {
        val key = "$path@$sample"
        bitmaps[key]?.let { b -> bitmaps.remove(key); bitmaps[key] = b; return b }
        val bytes = httpBytes("/assets/$path") ?: return null
        return decodeBitmap(bytes, sample)?.also { b ->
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

    /** Decodes downloaded image bytes (e.g. screenshots from the BMS PC); [sample] > 1 keeps a smaller copy. */
    suspend fun decodeBitmap(bytes: ByteArray, sample: Int = 1): Bitmap? = runCatching {
        val full = Image.makeFromEncoded(bytes)
        val img = if (sample > 1) {
            val w = (full.width / sample).coerceAtLeast(1)
            val h = (full.height / sample).coerceAtLeast(1)
            val s = Surface.makeRasterN32Premul(w, h)
            s.canvas.drawImageRect(full, Rect.makeWH(w.toFloat(), h.toFloat()))
            s.makeImageSnapshot().also { s.close(); full.close() }
        } else full
        // the copy is the picture from here on; its source is given back now, not at some later collection
        Bitmap(img.toComposeImageBitmap().also { img.close() })
    }.getOrNull()

    /** Drops the pictures kept for later (a page on screen keeps its own). */
    fun trimBitmaps() { bitmaps.clear(); bitmapBytes = 0L }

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

    // ---------- preferences (this browser) ----------
    private const val PREFIX = "bmsc."
    private val stringList = ListSerializer(String.serializer())

    private fun loadPrefs() {}

    fun getInt(key: String, def: Int = 0) = storageGet(PREFIX + key)?.trim()?.toIntOrNull() ?: def
    fun putInt(key: String, v: Int) = put(key, v.toString(), "i")
    fun getString(key: String): String? = storageGet(PREFIX + key)
    fun putString(key: String, v: String?) = put(key, v, "s")
    fun getStringSet(key: String): Set<String> =
        getString(key)?.let { runCatching { json.decodeFromString(stringList, it).toSet() }.getOrNull() }.orEmpty()
    fun putStringSet(key: String, v: Set<String>) = put(key, json.encodeToString(stringList, v.toList()), "S")

    private fun put(key: String, v: String?, type: String) {
        storageSet(PREFIX + key, v)
        types[key] = type
        com.bmscompanion.app.data.mission.MissionSync.touched(key)
    }

    // ---------- the Mission section on every device (MissionSync) ----------
    /** the type each key was last written as in this page's life; "" not known */
    private val types = HashMap<String, String>()

    /** what kind of device this is, in a word, for the PC's record of who changed what */
    const val deviceKind = "Browser"

    /** A preference as it is kept here: its type and its text; null when not set. */
    fun prefRaw(key: String): Pair<String, String>? = storageGet(PREFIX + key)?.let { (types[key] ?: "") to it }

    /** Every preference kept in this browser. */
    fun prefKeys(): Set<String> = com.bmscompanion.web.storageKeys(PREFIX).split('\n').filter { it.isNotEmpty() }.toSet()

    /** Another device's value, written without telling MissionSync (it is not this device's change). */
    fun adoptPref(key: String, type: String, value: String?) {
        storageSet(PREFIX + key, value)
        if (type.isNotEmpty()) types[key] = type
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
