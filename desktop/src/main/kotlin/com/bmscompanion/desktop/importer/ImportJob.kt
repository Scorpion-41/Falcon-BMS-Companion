package com.bmscompanion.desktop.importer

import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.DataIndex
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Theater
import com.bmscompanion.app.data.mission.ImportCandidate
import com.bmscompanion.app.data.mission.ImportProgress
import com.bmscompanion.app.data.mission.TheaterImportState
import com.bmscompanion.desktop.bridge.ApiRequest
import com.bmscompanion.desktop.bridge.ApiResponse
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.Installs
import com.bmscompanion.desktop.bridge.PcFileRoutes
import com.bmscompanion.desktop.bridge.Theaters
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * One-click import of a theater the app does not ship (after 1.4.4, Setup → Theaters): the PC builds, from the
 * pilot's own Falcon BMS install, the per-theater data the developer's extractor builds for the bundled theaters —
 * index entry, airports and radios, map pictures, borders and towns, ground charts, catalogue rows — into its own
 * folder ([ImportPaths]), and [ImportedTheaters] lays it under the bundled data.
 *
 * **The pilot's data is never touched**: the BMS folder is only read ([ImportWriter] refuses any path in it), an
 * import is built in a staging folder beside the result and swapped in by renames only when it finished, a failed or
 * cancelled one leaves the previous import as it was, and Remove deletes only the importer's own folder.
 *
 * One import at a time, on a background thread of low priority. Every run writes a log ([ImportLog]) that the pilot
 * can save as a zip (`/api/theaters/savelog`) for the developer.
 *
 * Routes (`Bridge` hands `/api/theaters/…` to [ImportedServe], which passes the rest here):
 * - `GET  /api/theaters/import` → [TheaterImportState]
 * - `POST /api/theaters/import?name=<theater name>` starts an import
 * - `POST /api/theaters/import/cancel`
 * - `POST /api/theaters/remove?id=<theater id>`
 * - `GET  /api/theaters/log?id=` the last run's log as a zip; `POST /api/theaters/savelog?id=&path=` writes it to a path
 */
object ImportJob {
    /** Bumped when what an import writes changes; a manifest of a newer importer is not read ([ImportedTheaters]). */
    const val IMPORTER_VERSION = 1

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false; encodeDefaults = false }
    private val pretty = Json { prettyPrint = true; encodeDefaults = false; explicitNulls = false }

    @Volatile private var progress: ImportProgress? = null
    @Volatile private var cancelAsked = false
    @Volatile private var thread: Thread? = null
    /** An import is running. */
    val busy: Boolean get() = thread?.isAlive == true

    // ------------------------------------------------------------------ routes

    fun handle(req: ApiRequest): ApiResponse = try {
        when (req.path) {
            "/api/theaters/import" ->
                if (req.method == "POST") start(req.query["name"].orEmpty())
                else ApiResponse.json(Bridge.json.encodeToString(TheaterImportState.serializer(), state()))
            "/api/theaters/import/cancel" -> if (req.method != "POST") postOnly() else { cancelAsked = true; ok() }
            "/api/theaters/remove" -> if (req.method != "POST") postOnly() else remove(req.query["id"].orEmpty())
            "/api/theaters/log" -> logZipFile(req.query["id"].orEmpty())?.let { ApiResponse(200, "application/zip", it.readBytes()) }
                ?: ApiResponse.json("""{"error":"No import log for this theater on this PC."}""", 404)
            "/api/theaters/savelog" -> if (req.method != "POST") postOnly() else saveLog(req.query["id"].orEmpty(), req.query["path"], req.query["overwrite"] == "1")
            else -> ApiResponse.notFound()
        }
    } catch (e: Throwable) {
        ApiResponse.json(err("The theater import could not answer: ${e.message ?: e.javaClass.simpleName}"), 500)
    }

    private fun postOnly() = ApiResponse.json(err("Use POST."), 405)
    private fun ok(extra: String = "") = ApiResponse.json("""{"ok":true$extra}""")
    private fun err(text: String) = """{"error":${JsonPrimitive(text)}}"""

    // ------------------------------------------------------------------ the list

    /** The bundled index (the classpath's, never merged): the theaters the app ships. */
    private val bundled: DataIndex by lazy {
        runCatching {
            Repo::class.java.classLoader.getResourceAsStream("data/index.json")!!.use { json.decodeFromString(DataIndex.serializer(), it.readBytes().decodeToString()) }
        }.getOrDefault(DataIndex())
    }

    /** Bundled ids the developer's checks treat as unknown, to import them and compare (`BMSC_IMPORT_AS_UNKNOWN=a,b`). */
    private val asUnknown: Set<String> get() = System.getenv("BMSC_IMPORT_AS_UNKNOWN")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()

    fun isBuiltIn(id: String): Boolean = id !in asUnknown && bundled.theaters.any { it.id == id }

    fun state(): TheaterImportState {
        val progress = progress?.let { p -> if (p.running && thread?.isAlive != true) p.copy(running = false, ok = false, error = p.error ?: "The import stopped.") else p }
        val base = Bridge.install.baseDir?.let(::File)
            ?: return TheaterImportState(job = progress, note = "Falcon BMS was not found on this PC.")
        val set = Theaters.at(base)
        if (set.theaters.isEmpty()) return TheaterImportState(job = progress, note = set.error ?: "Falcon BMS's theater list could not be read.")
        val imported = ImportedTheaters.list().associateBy { it.id }
        val current = set.current(Bridge.install.theater)?.appId
        val list = set.theaters.map { t ->
            val id = t.appId
            val shares = sharedTerrain(set, t)?.let { it.mapId to it.name }
            val imp = imported[id]
            when {
                isBuiltIn(id) -> ImportCandidate(t.name, id, ImportCandidate.BUILT_IN, current = id == current)
                imp != null -> {
                    val now = fingerprint(set, t)
                    val changed = changedFiles(imp.manifest.sources, now)
                    ImportCandidate(
                        t.name, id, if (changed.isEmpty()) ImportCandidate.IMPORTED else ImportCandidate.CHANGED,
                        why = changed.takeIf { it.isNotEmpty() }?.let { "Changed since the import: " + it.take(4).joinToString(", ") + if (it.size > 4) " …" else "" },
                        current = id == current, sharesTerrainWith = shares?.second, importedAt = imp.manifest.builtAt,
                        sizeBytes = imp.manifest.bytes, stages = imp.manifest.stages, georef = imp.manifest.georef,
                    )
                }
                else -> {
                    val why = unavailable(set, t)
                    ImportCandidate(t.name, id, if (why == null) ImportCandidate.IMPORTABLE else ImportCandidate.UNAVAILABLE,
                        why = why, current = id == current, sharesTerrainWith = shares?.second)
                }
            }
        }
        return TheaterImportState(list, progress)
    }

    /** Why [t] cannot be imported (its folders missing), or null. */
    private fun unavailable(set: Theaters.TheaterSet, t: Theaters.Theater): String? = when {
        campaignDir(set, t) == null -> "Its campaign folder (${t.campaignDir ?: "Campaign"}) is not installed."
        objectDir(set, t) == null -> "Its object folder (${t.objectDir ?: "Terrdata/objects"}) is not installed."
        terrainDir(set, t) == null -> "Its terrain folder (${t.terrainDir ?: "Terrdata/korea"}) is not installed."
        terrainDir(set, t)?.let { Theaters.resolveDir(it, "NewTerrain") } == null -> "Its terrain has no NewTerrain folder (BMS 4.38's terrain)."
        else -> null
    }

    // a definition without the key reads BMS's base folders, as the extractor does (Korea TvT names no terrain)
    fun terrainDir(set: Theaters.TheaterSet, t: Theaters.Theater): File? = Theaters.resolveDir(set.data, t.terrainDir ?: "Terrdata/korea")
    fun objectDir(set: Theaters.TheaterSet, t: Theaters.Theater): File? = Theaters.resolveDir(set.data, t.objectDir ?: "Terrdata/objects")
    fun campaignDir(set: Theaters.TheaterSet, t: Theaters.Theater): File? = Theaters.resolveDir(set.data, t.campaignDir ?: "Campaign")

    /**
     * The bundled map whose terrain [t] flies, or null: its terrain folder is one the app ships the pictures of.
     * Forced off by `BMSC_IMPORT_OWN_TERRAIN=1` (the checks draw a bundled one).
     */
    fun sharedTerrain(set: Theaters.TheaterSet, t: Theaters.Theater): SharedTerrain? {
        if (System.getenv("BMSC_IMPORT_OWN_TERRAIN") == "1") return null
        val mine = terrainDir(set, t)?.let(Theaters::canonical) ?: return null
        for ((mapId, rel) in com.bmscompanion.desktop.bridge.MapTiles.SOURCES) {
            val dir = Theaters.resolveDir(set.root, rel) ?: continue
            if (Theaters.canonical(dir) == mine) {
                val main = bundled.theaters.firstOrNull { it.mapId == mapId && it.primary } ?: bundled.theaters.firstOrNull { it.mapId == mapId }
                return SharedTerrain(mapId, main?.name ?: mapId, main?.id)
            }
        }
        return null
    }

    // ------------------------------------------------------------------ fingerprints

    /**
     * What [t]'s data is read from, as name → "size:time": the theater definition, its class tables, its campaign
     * folder's station, radio and PPT tables, the terrain's description and height map. A change here offers the
     * theater again ([ImportCandidate.CHANGED]); the files are only listed, never read.
     */
    fun fingerprint(set: Theaters.TheaterSet, t: Theaters.Theater): Map<String, String> {
        val out = sortedMapOf<String, String>()
        fun add(label: String, f: File?) { if (f != null && f.isFile) out[label] = "${f.length()}:${f.lastModified()}" }
        add("theater definition", t.tdf)
        objectDir(set, t)?.listFiles()?.filter { it.isFile && it.name.startsWith("Falcon4_", true) && it.name.endsWith(".xml", true) }
            ?.forEach { add("objects/" + it.name, it) }
        campaignDir(set, t)?.let { c ->
            for (n in listOf("Stations+Ils.dat", "RadioMap.dat", "Ppt.ini")) add("campaign/$n", Theaters.resolveFile(c, n))
        }
        terrainDir(set, t)?.let { d ->
            add("terrain/Theater.txt", Theaters.resolveFile(d, "NewTerrain/Theater.txt"))
            add("terrain/HeightMap.raw", Theaters.resolveFile(d, "NewTerrain/HeightMaps/HeightMap.raw"))
        }
        return out
    }

    private fun changedFiles(was: Map<String, String>, now: Map<String, String>): List<String> =
        (was.keys + now.keys).distinct().filter { was[it] != now[it] }.sorted()

    // ------------------------------------------------------------------ running

    @Synchronized
    private fun start(name: String): ApiResponse {
        if (thread?.isAlive == true) return ApiResponse.json(err("Another theater is being imported (${progress?.theater}). Wait for it or cancel it."), 409)
        val base = Bridge.install.baseDir?.let(::File) ?: return ApiResponse.json(err("Falcon BMS was not found on this PC."), 409)
        val set = Theaters.at(base)
        val t = set.byName(name) ?: return ApiResponse.json(err("Falcon BMS on this PC has no theater named “$name”."), 404)
        if (isBuiltIn(t.appId)) return ApiResponse.json(err("${t.name} is one of the app's own theaters; it needs no import."), 409)
        unavailable(set, t)?.let { return ApiResponse.json(err(it), 409) }
        cancelAsked = false
        val now = System.currentTimeMillis()
        progress = ImportProgress(t.name, running = true, stage = "Starting", startedAt = now)
        thread = Thread({ run(base, set, t) }, "theater-import").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
        return ok()
    }

    /** For the developer's checks: imports [name] and waits (the same run the button starts). */
    fun runNow(name: String): ImportProgress? {
        val r = start(name)
        if (r.status != 200) return ImportProgress(name, false, ok = false, error = String(r.body))
        thread?.join()
        return progress
    }

    private fun run(base: File, set: Theaters.TheaterSet, t: Theaters.Theater) {
        val started = System.currentTimeMillis()
        val log = ImportLog(base)
        val installDir = ImportPaths.installDir(base)
        val staging = File(installDir, ".staging-${t.appId}")
        val final = File(installDir, t.appId)
        val stagesDone = LinkedHashMap<String, String>()
        var failed: String? = null
        val stages = ImportStages.all()
        try {
            // never inside a Falcon BMS folder (LOCALAPPDATA or BMSC_THEATERS_DIR set there): refused before anything is made
            insideAnInstall(installDir)?.let { throw IllegalStateException("the importer's folder $installDir lies inside the Falcon BMS folder $it") }
            installDir.mkdirs()
            sweep(installDir)
            safeDelete(staging, installDir)
            staging.mkdirs()
            val out = ImportWriter(staging, base)
            val shared = sharedTerrain(set, t)
            // what each stage usually takes (measured on 4.38.2): the map pictures are most of an import on a terrain of its own
            val weights = stages.map { s ->
                when (s.name) {
                    "Theater" -> 1.0; "Airports and radios" -> 4.0; "Ground charts" -> 20.0
                    "Map pictures" -> if (shared == null) 70.0 else 0.5
                    "Borders and places" -> 10.0; "Aircraft, weapons and pictures" -> 15.0; else -> 5.0
                }
            }
            fun timed(p: ImportProgress, step: Int, d: Int, n: Int): ImportProgress {
                val within = if (n > 0) (d.toDouble() / n).coerceIn(0.0, 1.0) else 0.0
                val share = (weights.take(step).sum() + weights.getOrElse(step) { 0.0 } * within) / weights.sum()
                val el = (System.currentTimeMillis() - started) / 1000.0
                val left = if (share >= 0.05 && el >= 3) ((el / share) - el).coerceAtLeast(0.0).toInt() else -1
                return p.copy(percent = (share * 100).toInt().coerceIn(0, 99), elapsedS = el.toInt(), leftS = left)
            }
            val ctx = ImportContext(base, set, t, log, out, shared, { cancelAsked }) { d, n, line ->
                log.sampleHeap()
                progress = progress?.let { p -> timed(p.copy(done = d, total = n, line = line.ifEmpty { p.line }), p.step, d, n) }
            }
            log.info("BMS Companion ${AppVersion.NAME} (bundled data for Falcon BMS ${AppVersion.BMS}), importer $IMPORTER_VERSION")
            log.info("Falcon BMS: ${Bridge.install.registryVersion ?: "version not in the registry"}; theater “${t.name}” (${t.appId}), listed as “${t.listed}”")
            log.info("java heap ${Runtime.getRuntime().maxMemory() / 1_048_576} MB, ${Runtime.getRuntime().availableProcessors()} processors")
            for ((i, stage) in stages.withIndex()) {
                if (cancelAsked) { failed = "Cancelled."; break }
                progress = progress?.let { timed(it.copy(stage = stage.name, step = i, steps = stages.size, done = 0, total = 0, line = ""), i, 0, 0) }
                log.stage(stage.name)
                val outcome = try {
                    stage.run(ctx)
                } catch (e: OutOfMemoryError) {
                    log.fail("ran out of memory", e); StageOutcome.failed("ran out of memory")
                } catch (e: Throwable) {
                    log.fail("stopped", e); StageOutcome.failed(e.message ?: e.javaClass.simpleName)
                }
                stagesDone[stage.name] = outcome.words
                log.info("outcome: ${outcome.words}")
                if (!outcome.ok && stage.essential) { failed = "${stage.name}: ${outcome.words}"; break }
                if (cancelAsked) { failed = "Cancelled."; break }
            }
            if (failed == null) {
                log.stage("Finishing")
                runCatching { collisions(staging, t.appId, log) }.onFailure { log.warn("could not compare with the app's files: ${it.message}") }
                val entry = ctx.entry()
                if (!out.writeText("theater.json", pretty.encodeToString(Theater.serializer(), entry))) failed = "theater.json: ${out.lastError}"
                else {
                    val manifest = ImportManifest(
                        importer = IMPORTER_VERSION, app = AppVersion.NAME, bmsBuild = Bridge.install.registryVersion,
                        theaterName = t.name, builtAt = Instant.now().toString(), tookSeconds = (System.currentTimeMillis() - started) / 1000,
                        mapId = entry.mapId, terrain = ctx.terrain, georef = ctx.georef, stages = stagesDone,
                        sources = fingerprint(set, t), bytes = out.written,
                    )
                    out.writeText("import-log.txt", log.text(header(t, stagesDone, null)))
                    // the manifest last: only a folder holding it is listed
                    if (!out.writeText("manifest.json", pretty.encodeToString(ImportManifest.serializer(), manifest))) failed = "manifest.json: ${out.lastError}"
                    else {
                        swapIn(staging, final, installDir)
                        ImportedTheaters.invalidate()
                        runCatching { Repo.importedChanged() }
                    }
                }
            }
        } catch (e: Throwable) {
            failed = e.message ?: e.javaClass.simpleName
            log.fail("the import stopped", e)
        } finally {
            try {
                if (failed != null) runCatching { safeDelete(staging, installDir) }
                runCatching { writeLogZip(installDir, base, t.appId, log.text(header(t, stagesDone, failed)), log.inputs) }
                ImportedTheaters.invalidate()
                runCatching { Repo.importedChanged() }
            } catch (_: Throwable) {
            } finally {
            progress = progress?.copy(
                running = false, ok = failed == null, error = failed ?: stagesDone.filterValues { it.startsWith("failed") || it.startsWith("nothing") || "missing:" in it }
                    .keys.takeIf { it.isNotEmpty() }?.let { "Made without: " + it.joinToString(", ") },
                endedAt = System.currentTimeMillis(), step = stages.size, steps = stages.size,
                percent = if (failed == null) 100 else progress?.percent ?: -1, leftS = -1,
                elapsedS = ((System.currentTimeMillis() - started) / 1000).toInt(),
            )
            thread = null
            }
        }
    }

    /**
     * Every file the import made must be its own: a path the app ships is shadowed by the bundled file, and a path
     * another import holds with other content shows whichever folder is listed first. Both are logged (the stages
     * name their files by theater or content hash, so this finds a stage's slip).
     */
    private fun collisions(staging: File, id: String, log: ImportLog) {
        val others = ImportedTheaters.list().filter { it.id != id }
        var n = 0; var shared = 0
        for (sub in listOf("data", "maps", "img", "charts")) File(staging, sub).takeIf { it.isDirectory }?.walkTopDown()?.filter { it.isFile }?.forEach { f ->
            val rel = f.relativeTo(staging).path.replace('\\', '/')
            val bundled = Repo::class.java.classLoader.getResource(rel)
            if (bundled != null) {
                // the same file the app ships (data files are named by their content) is no news; another content is
                val same = runCatching { bundled.openStream().use { it.readBytes() }.contentEquals(f.readBytes()) }.getOrDefault(false)
                if (same) shared++ else if (n++ < 50) log.warn("$rel is also a bundled file with other content; the bundled one wins")
            }
            for (o in others) {
                val g = File(o.folder, rel)
                if (g.isFile && (g.length() != f.length() || !runCatching { g.readBytes().contentEquals(f.readBytes()) }.getOrDefault(false)) && n++ < 50)
                    log.warn("$rel is also ${o.id}'s, with other content")
            }
        }
        if (n > 50) log.warn("${n - 50} more files shared with the app or another import")
        if (shared > 0) log.info("$shared files are the same as the app ships (kept; the app reads its own)")
    }

    private fun header(t: Theaters.Theater, stages: Map<String, String>, failed: String?) = buildString {
        append("BMS Companion theater import — ${t.name} (${t.appId}) — ${Instant.now()}\n")
        append("result: ${failed?.let { "STOPPED: $it" } ?: "made"}\n")
        stages.forEach { (k, v) -> append("  $k: $v\n") }
    }

    /** Puts the finished [staging] folder in [final]'s place: the old one is renamed away first and deleted after. */
    private fun swapIn(staging: File, final: File, installDir: File) {
        val old = File(installDir, ".old-${final.name}-${System.currentTimeMillis()}")
        if (final.exists()) moveRetrying(final, old)
        try {
            moveRetrying(staging, final)
        } catch (e: Throwable) {
            if (old.exists() && !final.exists()) runCatching { moveRetrying(old, final) }
            throw e
        }
        runCatching { safeDelete(old, installDir) }
    }

    /** A folder rename, tried for up to 10 s: Windows refuses one while a file in it is open (a device downloading a tile). */
    private fun moveRetrying(from: File, to: File) {
        var last: Throwable? = null
        repeat(40) {
            try { Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE); return } catch (e: Throwable) { last = e; Thread.sleep(250) }
        }
        throw last ?: IllegalStateException("move failed")
    }

    /**
     * What a run cut short (the program closed, the PC turned off) left behind: a finished import whose swap was cut
     * short takes its place (`.staging-<id>` holding its manifest → `<id>`); else a theater whose folder was renamed
     * away for a swap and never replaced is put back (`.old-<id>-<time>` → `<id>`); unfinished staging folders,
     * swapped-out and removed folders (`.trash-…`) are deleted. Only inside [installDir]; only while no import runs.
     */
    private fun sweep(installDir: File) = runCatching {
        // a staging folder holding its manifest (written last) is a finished import whose swap was cut short between
        // its two renames: it is the newest, so it takes the theater's place
        for (f in installDir.listFiles().orEmpty().filter { it.isDirectory && it.name.startsWith(".staging-") }) {
            val id = f.name.removePrefix(".staging-")
            val final = File(installDir, id)
            if (id.isNotEmpty() && !final.exists() && File(f, "manifest.json").isFile && File(f, "theater.json").isFile) runCatching { moveRetrying(f, final) }
        }
        val all = installDir.listFiles().orEmpty()
        for (f in all.filter { it.isDirectory && it.name.startsWith(".old-") }.sortedByDescending { it.name }) {
            val id = f.name.removePrefix(".old-").substringBeforeLast('-')
            val final = File(installDir, id)
            if (id.isNotEmpty() && !final.exists() && File(f, "manifest.json").isFile) runCatching { moveRetrying(f, final) }
            else runCatching { safeDelete(f, installDir) }
        }
        for (f in all.filter { it.isDirectory && (it.name.startsWith(".staging-") || it.name.startsWith(".trash-")) }) runCatching { safeDelete(f, installDir) }
    }

    /** The Falcon BMS folder [f] lies in — the one in use or any other install the program knows — or null. */
    private fun insideAnInstall(f: File): String? {
        val path = runCatching { f.canonicalFile.path + File.separator }.getOrNull() ?: return null
        val dirs = (listOfNotNull(Bridge.install.baseDir) + runCatching { Installs.list().installs.map { it.path } }.getOrDefault(emptyList()))
            .filter { it.isNotBlank() }.distinct()
        return dirs.firstOrNull { d -> runCatching { path.startsWith(File(d).canonicalFile.path + File.separator, ignoreCase = true) }.getOrDefault(false) }
    }

    /**
     * At program start: what a run cut short left in the current install's folder is put right at once ([sweep]), so a
     * theater renamed away mid-swap is back before anyone looks, not only at the next import.
     */
    fun sweepAtStart() {
        if (thread?.isAlive == true) return
        val base = Bridge.install.baseDir?.let(::File) ?: return
        val dir = ImportPaths.installDir(base)
        if (dir.isDirectory && insideAnInstall(dir) == null) sweep(dir)
    }

    /** Deletes [f] (a file or folder) only when it lies inside [within], itself inside the importer's root. */
    private fun safeDelete(f: File, within: File) {
        if (!f.exists()) return
        val root = ImportPaths.root.canonicalFile.path + File.separator
        val inner = within.canonicalFile.path + File.separator
        val path = f.canonicalFile.path
        require(inner.startsWith(root) && path.startsWith(inner) && path.length > inner.length) { "refused to delete outside the importer's folder" }
        deleteTree(f)
    }

    /** Deletes [f] and what is under it, never following a link or junction out of it (only the link itself goes). */
    private fun deleteTree(f: File) {
        val a = runCatching { Files.readAttributes(f.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java, java.nio.file.LinkOption.NOFOLLOW_LINKS) }.getOrNull()
        if (a != null && a.isDirectory && !a.isSymbolicLink && !a.isOther) f.listFiles()?.forEach(::deleteTree)
        f.delete()
    }

    // ------------------------------------------------------------------ remove

    @Synchronized
    private fun remove(id: String): ApiResponse {
        if (thread?.isAlive == true && progress?.let { Theaters.slug(it.theater) } == id) return ApiResponse.json(err("This theater is being imported now; cancel it first."), 409)
        val base = Bridge.install.baseDir?.let(::File) ?: return ApiResponse.json(err("Falcon BMS was not found on this PC."), 409)
        val installDir = ImportPaths.installDir(base)
        val dir = ImportedTheaters.list().firstOrNull { it.id == id }?.folder ?: return ApiResponse.json(err("No theater “$id” is imported on this PC."), 404)
        val trash = File(installDir, ".trash-$id-${System.currentTimeMillis()}")
        return try {
            moveRetrying(dir, trash)
            ImportedTheaters.invalidate()
            runCatching { Repo.importedChanged() }
            runCatching { safeDelete(trash, installDir) }
            ok()
        } catch (e: Throwable) {
            ApiResponse.json(err("The imported theater could not be removed: ${e.message ?: e.javaClass.simpleName}"), 500)
        }
    }

    // ------------------------------------------------------------------ the log

    private fun logZipFile(id: String): File? {
        val base = Bridge.install.baseDir?.let(::File) ?: return null
        if (id.isEmpty() || id.any { !(it.isLetterOrDigit() || it == '-' || it == '_') }) return null
        return File(ImportPaths.installDir(base), ".logs/$id.zip").takeIf { it.isFile }
    }

    /** The last run's log and small inputs as a zip, kept (one per theater) beside the imports. */
    private fun writeLogZip(installDir: File, base: File, id: String, text: String, inputs: Map<String, ByteArray>) = runCatching {
        val bytes = ByteArrayOutputStream().also { bo ->
            ZipOutputStream(bo).use { z ->
                z.putNextEntry(ZipEntry("import-log.txt")); z.write(text.toByteArray()); z.closeEntry()
                for ((name, b) in inputs) {
                    val safe = name.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != ".." && it != "." }.joinToString("/")
                    if (safe.isEmpty()) continue
                    z.putNextEntry(ZipEntry("inputs/$safe")); z.write(b); z.closeEntry()
                }
            }
        }.toByteArray()
        ImportWriter(File(installDir, ".logs"), base).write("$id.zip", bytes)
    }

    private fun saveLog(id: String, path: String?, overwrite: Boolean): ApiResponse {
        val zip = logZipFile(id) ?: return ApiResponse.json(err("No import log for this theater on this PC."), 404)
        val target = when (val r = PcFileRoutes.resolve(path)) {
            is PcFileRoutes.Target.Ok -> r.file
            is PcFileRoutes.Target.Bad -> return ApiResponse.json(err(r.why), 400)
        }
        if (!target.name.endsWith(".zip", ignoreCase = true)) return ApiResponse.json(err("The log is a zip file: give the name a .zip ending."), 400)
        if (target.exists() && !overwrite) return ApiResponse.json(err("${target.name} is there already."), 409)
        if (insideAnInstall(target) != null)
            return ApiResponse.json(err("The log is not saved inside a Falcon BMS folder; choose another folder."), 400)
        val tmp = File(target.parentFile, target.name + ".bmsc-" + System.nanoTime() + ".part")
        return try {
            target.parentFile?.mkdirs()
            tmp.writeBytes(zip.readBytes())
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            ok(""","path":${JsonPrimitive(target.path)}""")
        } catch (e: Throwable) {
            runCatching { tmp.delete() }
            ApiResponse.json(err("The log could not be saved: ${e.message ?: e.javaClass.simpleName}"), 500)
        }
    }
}

/** What a stage gave: [ok] false only when it made nothing usable; [words] is the few words shown and kept. */
class StageOutcome(val ok: Boolean, val words: String) {
    companion object {
        fun ok(words: String = "ok") = StageOutcome(true, words)
        fun failed(why: String) = StageOutcome(false, "failed: $why")
        fun nothing(why: String) = StageOutcome(true, "nothing: $why")
    }
}

/** A terrain the app ships the pictures of: its map id, the bundled main theater flying it (name, id). */
class SharedTerrain(val mapId: String, val name: String, val mainId: String?)

/** One stage of an import ([ImportStages]); an [essential] one that fails stops the import. */
class ImportStage(val name: String, val essential: Boolean, val run: (ImportContext) -> StageOutcome)

/**
 * What every stage shares: the BMS folder ([base], read only), the theater, the log, the writer into the staging
 * folder ([out]), and the index entry the stages fill ([fields], encoded as the app's [Theater] at the end).
 */
class ImportContext(
    val base: File,
    val set: Theaters.TheaterSet,
    val theater: Theaters.Theater,
    val log: ImportLog,
    val out: ImportWriter,
    /** the bundled map whose terrain the theater flies, or null */
    val sharedTerrain: SharedTerrain?,
    val cancelled: () -> Boolean,
    val tick: (done: Int, total: Int, line: String) -> Unit,
) {
    /** the extractor's install and theater (the "Theater" stage), its airports (the "Airports" stage) and index entry */
    var ex: com.bmscompanion.desktop.importer.ex.ExBms? = null
    var th: com.bmscompanion.desktop.importer.ex.ExTheater? = null
    var airports: com.bmscompanion.desktop.importer.ex.ExAirportsResult? = null
    var indexEntry: com.bmscompanion.desktop.importer.ex.ExIndexEntry? = null
    /** fields laid over the index entry's (map, mapId, primary, airfieldSet, aircraftCount …) */
    val fields = LinkedHashMap<String, JsonElement>()
    /** the terrain the import drew, or null (a bundled one) */
    var terrain: ImportTerrain? = null
    /** "verified", "fitted" or "unverified" */
    var georef: String? = null

    fun put(key: String, v: JsonElement) { fields[key] = v }
    fun put(key: String, v: String?) { if (v != null) fields[key] = JsonPrimitive(v) }
    fun put(key: String, v: Number?) { if (v != null) fields[key] = JsonPrimitive(v) }
    fun put(key: String, v: Boolean) { fields[key] = JsonPrimitive(v) }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }

    /** The index entry as the app reads it; `imported` is set when it is listed ([ImportedTheaters]). */
    fun entry(): Theater {
        val f = LinkedHashMap<String, JsonElement>()
        indexEntry?.toJson()?.let { e -> (e as? JsonObject)?.let { f.putAll(it) } }
        f.putAll(fields)
        f.putIfAbsent("id", JsonPrimitive(theater.appId))
        f.putIfAbsent("name", JsonPrimitive(theater.name))
        return json.decodeFromJsonElement(Theater.serializer(), JsonObject(f))
    }
}
