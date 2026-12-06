package com.bmscompanion.desktop.importer

import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.EncyEntry
import com.bmscompanion.app.data.ImportedFile
import com.bmscompanion.app.data.ImportedList
import com.bmscompanion.app.data.ImportedTheaterInfo
import com.bmscompanion.app.data.Theater
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.MapTiles
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The theaters imported on this PC for the Falcon BMS install it reads (after 1.4.4), as the rest of the program sees
 * them: their index entries ([entries]), their files ([fileFor], laid under the bundled ones by the PC's Repo and
 * PcServer and served to devices by `/api/theaters/…`), their catalogue rows ([catalog]) and their terrains (handed to
 * [MapTiles.extraSources] for the map levels the PC draws).
 *
 * Only a theater the importer finished is listed: its folder holds `manifest.json` and `theater.json`, written last
 * ([ImportJob]). A folder whose manifest is missing or unreadable (an import cut short, an older importer) is passed
 * over, and so is one whose id the app now ships (a later version bundled it: the bundled data wins whole, files and
 * catalogue rows too, not only the index entry). Read only; cached until [invalidate] or the folder changes.
 */
object ImportedTheaters {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }

    class Imported(val id: String, val folder: File, val manifest: ImportManifest, val entry: Theater)

    @Volatile private var cache: Pair<String, List<Imported>>? = null

    /** The folder of the current install's imported theaters, or null with no install. */
    fun installDir(): File? = Bridge.install.baseDir?.let { ImportPaths.installDir(File(it)) }

    fun list(): List<Imported> {
        val dir = installDir() ?: return emptyList()
        val key = dir.path + "|" + (dir.listFiles()?.joinToString(",") { it.name + ":" + File(it, "manifest.json").lastModified() } ?: "")
        cache?.takeIf { it.first == key }?.let { return it.second }
        val found = dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.sortedBy { it.name }?.mapNotNull { f ->
            runCatching {
                val m = json.decodeFromString(ImportManifest.serializer(), File(f, "manifest.json").readText())
                val e = json.decodeFromString(Theater.serializer(), File(f, "theater.json").readText())
                // a theater the app has since shipped is the app's: its import is left alone and read no more
                if (m.importer > ImportJob.IMPORTER_VERSION || ImportJob.isBuiltIn(e.id)) null
                else Imported(e.id, f, m, e.copy(imported = true, georef = m.georef))
            }.getOrNull()
        }.orEmpty()
        cache = key to found
        return found
    }

    fun invalidate() { cache = null; catalogCache = null }

    fun entries(): List<Theater> = list().map { it.entry }

    /** The file an imported theater has at [rel] (`data/…`, `maps/…`, `img/…`), or null. Never leaves its folder. */
    fun fileFor(rel: String): File? {
        val clean = rel.replace('\\', '/').trim('/')
        if (clean.isEmpty() || clean.split('/').any { it == ".." || it == "." } || ':' in clean) return null
        val root = clean.substringBefore('/')
        if (root !in setOf("data", "maps", "img", "charts")) return null
        for (t in list()) {
            val f = File(t.folder, clean)
            if (f.isFile) return f
        }
        return null
    }

    /** Changes whenever an import is made, removed or rebuilt (devices refetch on a change). */
    fun stamp(): String = list().joinToString(";") { it.id + "@" + it.manifest.builtAt }

    /** `GET /api/theaters/imported`: what a device needs to show the imported theaters and fetch their files. */
    fun listForDevices(): ImportedList = ImportedList(
        stamp = stamp(),
        theaters = list().map { t ->
            val files = ArrayList<ImportedFile>()
            for (sub in listOf("data", "maps", "img", "charts")) {
                val base = File(t.folder, sub)
                if (base.isDirectory) base.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.forEach { f ->
                    files += ImportedFile(f.relativeTo(t.folder).path.replace('\\', '/'), f.length(), f.lastModified())
                }
            }
            ImportedTheaterInfo(t.entry, files, File(t.folder, "catalog").isDirectory)
        },
    )

    // ------------------------------------------------------------------ catalogue

    class Catalog(val aircraft: List<Aircraft>, val weapons: List<Weapon>, val encyclopedia: List<EncyEntry>)

    @Volatile private var catalogCache: Pair<String, Catalog>? = null

    /** Every imported theater's catalogue rows, in [list]'s order (merged over the bundled ones by `ImportedData`). */
    fun catalog(): Catalog {
        val key = stamp()
        catalogCache?.takeIf { it.first == key }?.let { return it.second }
        val ac = ArrayList<Aircraft>(); val wp = ArrayList<Weapon>(); val en = ArrayList<EncyEntry>()
        for (t in list()) {
            val dir = File(t.folder, "catalog")
            runCatching { ac += json.decodeFromString(ListSerializer(Aircraft.serializer()), File(dir, "aircraft.json").readText()) }
            runCatching { wp += json.decodeFromString(ListSerializer(Weapon.serializer()), File(dir, "weapons.json").readText()) }
            runCatching { en += json.decodeFromString(ListSerializer(EncyEntry.serializer()), File(dir, "encyclopedia.json").readText()) }
        }
        return Catalog(ac, wp, en).also { catalogCache = key to it }
    }

    /** The raw catalogue file of every imported theater, for a device to merge ([name] = aircraft, weapons, encyclopedia). */
    fun catalogFiles(name: String): List<File> = list().mapNotNull { File(it.folder, "catalog/$name.json").takeIf { f -> f.isFile } }

    // ------------------------------------------------------------------ terrains

    /** Hooks the imported terrains into the PC's map levels. Called once at start. */
    fun install() {
        Thread({ runCatching { ImportJob.sweepAtStart() } }, "theater import sweep").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
        MapTiles.extraSources = {
            list().mapNotNull { t ->
                val tr = t.manifest.terrain ?: return@mapNotNull null
                val mapId = t.entry.mapId ?: return@mapNotNull null
                mapId to MapTiles.ExtraTerrain(tr.dir, tr.objects, tr.fillThrough)
            }.toMap()
        }
    }
}

/**
 * What an import made and from what (`manifest.json`, written last). [importer] is [ImportJob.IMPORTER_VERSION] at the
 * time; a newer one than this program knows is not read. [sources] fingerprints the theater's files (name → size and
 * time) so a theater that changed since is offered again. [stages] gives each stage's outcome in a few words.
 */
@Serializable
data class ImportManifest(
    val importer: Int = 0,
    val app: String = "",
    val bmsBuild: String? = null,
    val theaterName: String = "",
    val builtAt: String = "",
    val tookSeconds: Long = 0,
    val mapId: String? = null,
    val terrain: ImportTerrain? = null,
    val georef: String? = null,
    val stages: Map<String, String> = emptyMap(),
    val sources: Map<String, String> = emptyMap(),
    val bytes: Long = 0,
)

/** A terrain the import drew (null when the theater flies a bundled theater's terrain): folders relative to the BMS folder. */
@Serializable
data class ImportTerrain(val dir: String, val objects: String? = null, val fillThrough: Boolean = false)
