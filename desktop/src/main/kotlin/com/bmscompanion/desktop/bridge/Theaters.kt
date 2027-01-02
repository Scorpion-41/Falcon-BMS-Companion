package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.mission.KbAircraft
import java.io.File

/**
 * Falcon BMS's theaters as BMS itself defines them: `Data/TerrData/TheaterDefinition/theater.lst` names one `.tdf` per
 * line (a path under `Data`, the base theater first), and each `.tdf` gives the theater's `name`, its `campaigndir`
 * (where its campaigns, TEs and trainings are), its `objectdir` (its class tables) and its `3ddatadir` (where the
 * cockpit's kneeboard pages are read from).
 *
 * Everything that has to find a theater's files asks here — the campaign browser, the planned tracks, the team
 * table, the weather maps and the kneeboard printer — because guessing from folder names misses too much: the six
 * theaters of `Add-On Korea 2012` keep their campaigns two levels down, `Add-On LKTO` has two campaign folders
 * (`Campaign` and `Campaign+`), a campaign pack such as Hellas WCP borrows another theater's objects, and LHTO, EF2000
 * and half the Korean add-ons read their kneeboard pages from another theater's folder. Names are written freely:
 * "Carrier War " and "Korea 2012  " carry trailing spaces, and folders differ in case (`Add-on KTO 80s…`,
 * `Add-On Israel\campaign`), so names are trimmed and every path is matched without regard to case.
 *
 * Read only, and nothing throws: a missing list or an unreadable definition is an [TheaterSet.error], not an exception.
 * The set is cached per BMS folder and read again when `theater.lst` or any definition changes.
 */
object Theaters {
    /** How long a save must have been left alone before it is read: BMS may still be writing it. */
    const val SETTLE_MS = 1500L

    /** One theater, as its definition gives it. Paths are as the `.tdf` writes them, relative to `Data`. */
    data class Theater(
        /** the `name` line, trimmed ("Carrier War") */
        val name: String,
        /** the `name` line as written ("Carrier War ") */
        val rawName: String,
        /** the line of `theater.lst` that names it, relative to `Data` */
        val listed: String,
        /** position in `theater.lst`: 0 is the base theater */
        val index: Int,
        val tdf: File,
        val campaignDir: String?,
        val objectDir: String?,
        val threeDDataDir: String?,
        val terrainDir: String?,
        val artDir: String?,
        val cockpitDir: String? = null,
    ) {
        /** the app's own theater id (`data/index.json`), made from the name the way the extractor makes it */
        val appId: String get() = slug(name)
    }

    /** Every theater of one BMS folder. [error] says why the list is short or empty. */
    class TheaterSet(val root: File, val data: File, val theaters: List<Theater>, val error: String?) {
        val all: List<Theater> get() = theaters

        /** The theater named [name]: trimmed and compared without case; the app's id works too. */
        fun byName(name: String?): Theater? {
            val want = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return theaters.firstOrNull { it.name.equals(want, ignoreCase = true) }
                ?: theaters.firstOrNull { it.appId == want.lowercase() }
                ?: theaters.firstOrNull { it.appId == slug(want) }
        }

        /** The theater BMS is set to: the registry's `curTheater` (or shared memory's name), else the base theater. */
        fun current(curTheater: String?): Theater? = byName(curTheater)

        fun campaignDir(t: Theater?): File? = t?.campaignDir?.let { resolveDir(data, it) }
        fun objectDir(t: Theater?): File? = t?.objectDir?.let { resolveDir(data, it) }
        fun threeDDataDir(t: Theater?): File? = t?.threeDDataDir?.let { resolveDir(data, it) }

        /**
         * Where BMS reads the theater's per-objective data (`OCD_nnnnn` with its OCD, FED, PHD and PDX files): the
         * `objectdir`'s `ObjectiveRelatedData`, and only when that folder does not exist the base theater's
         * (`Data\TerrData\Objects`, `g_bUseDbFallback`) — read out of `Falcon BMS.exe` (`LoadClassTable`:
         * `FalconObjectThrDataDir`, then `FalconObjectBaseDataDir`). Never the `3ddatadir`, which is the 3D models': Mideast's
         * names Korea's, and EF2000 BTO's, LHTO's, the LKTOs' and KTO 80s' name a theater whose objectives differ.
         */
        fun objectiveDataDir(t: Theater?): File? =
            objectDir(t)?.let { resolveDir(it, "ObjectiveRelatedData") } ?: resolveDir(data, "TerrData\\Objects\\ObjectiveRelatedData")

        /**
         * Every folder a flyable jet of [t] reads its kneeboard pages from, the one most of them read first. The pages
         * belong to the **pilot model** the jet's cockpit names (`cockpitlegsmodel` in `3dCkpit.dat`), and the models
         * find them in two ways, so one theater can have two folders of pages:
         * - by path, in the model's `Materials.mtl` ("Data/TerrData/Objects/KoreaObj/7982.dds": 4387, the newer F-16s;
         *   4394, the F-15C), the model looked for in the `3ddatadir`, the `objectdir`, then the base theater. Israel has
         *   no 4387 of its own and Korea 2012's names Korea's pages;
         * - by number, the older models (2015, most F-16s; 1913, the F/A-18C, the Mirage 2000…; 4258, an F-15):
         *   `<3ddatadir>/KoreaObj`, and the base theater's for a page that folder lacks.
         * In Israel the F-16CM-50 reads Korea's pages and every Israeli F-16 Israel's: a page written in one folder alone
         * never showed in the other's jets.
         */
        fun kneeboardDirs(t: Theater?, ac: String = KbAircraft.F16): List<File> {
            if (t == null) return emptyList()
            val f15 = KbAircraft.rightOnly(ac)
            val files = (1..KneeboardPrint.PAGES).map { KbAircraft.fileOf(ac, it) }
            val base = resolveDir(data, "TerrData\\Objects")
            val weight = LinkedHashMap<String, Int>()
            val dirs = HashMap<String, File>()
            fun add(d: File, jets: Int) {
                val k = canonical(d)
                dirs.putIfAbsent(k, d)
                weight[k] = (weight[k] ?: 0) + jets
            }
            val models = pilotModels(t)
            // the pages by number, read by the older models: always among them, whatever the cockpits name
            val older = if (f15) BY_NUMBER_F15 else BY_NUMBER_F16
            val own = threeDDataDir(t)?.let { resolveDir(it, "KoreaObj") }
            val baseDir = base?.let { resolveDir(it, "KoreaObj") }
            own?.let { add(it, older.sumOf { m -> models[m] ?: 0 }) }
            if (baseDir != null && (own == null || files.any { !File(own, it).isFile })) add(baseDir, 0)
            // the pages by path
            for (m in models.keys + (if (f15) 4394 else 4387)) namedDir(t, m, files.first())?.let { add(it, models[m] ?: 0) }
            return weight.keys.map { dirs.getValue(it) to weight.getValue(it) }
                .map { (d, w) -> Triple(d, w, files.count { File(d, it).isFile }) }
                .filter { it.third > 0 }
                .sortedWith(compareByDescending<Triple<File, Int, Int>> { it.third }.thenByDescending { it.second })
                .map { it.first }
                .ifEmpty { listOfNotNull(own) }
        }

        /** The folder the pilot model [model] of [t] names for the page file [first] in its `Materials.mtl`; null when it names none that exists. */
        private fun namedDir(t: Theater, model: Int, first: String): File? {
            val mtl = listOfNotNull(threeDDataDir(t), objectDir(t), resolveDir(data, "TerrData\\Objects"))
                .firstNotNullOfOrNull { dir -> File(dir, "Models\\$model\\Materials.mtl").takeIf { it.isFile } } ?: return null
            val named = pageFolders.getOrPut("${mtl.path}|${mtl.lastModified()}|${mtl.length()}|$first") {
                attempt("") {
                    Regex("\"([^\"]*)[/\\\\]" + Regex.escape(first) + "\"", RegexOption.IGNORE_CASE)
                        .find(mtl.readText(Charsets.ISO_8859_1))?.groupValues?.get(1).orEmpty()
                }
            }
            if (named.isEmpty()) return null
            return resolveDir(root, named.replace('/', '\\'))?.takeIf { File(it, first).isFile }
        }

        /** The folders [t]'s cockpits may come from: its `cockpitdir`, its art folder's `CkptArt`, and the base theater's. */
        internal fun cockpitDirs(t: Theater): List<File> = listOfNotNull(
            t.cockpitDir?.let { resolveDir(data, it) },
            t.artDir?.let { resolveDir(data, it) }?.let { resolveDir(it, "CkptArt") ?: resolveDir(it, "Art\\CkptArt") },
            resolveDir(data, "Art\\CkptArt"),
        ).distinctBy { canonical(it) }

        /** The pilot models the cockpits of [t] name, each with how many cockpits name it. Read again after ten minutes. */
        private fun pilotModels(t: Theater): Map<Int, Int> {
            val out = HashMap<Int, Int>()
            for (dir in cockpitDirs(t)) {
                val key = canonical(dir)
                val now = System.currentTimeMillis()
                val of = pilotCache[key]?.takeIf { now - it.first < 600_000L }?.second
                    ?: cockpits(dir).mapNotNull { it.second }.groupingBy { it }.eachCount().also { pilotCache[key] = now to it }
                of.forEach { (m, n) -> out[m] = (out[m] ?: 0) + n }
            }
            return out
        }

        /** Every cockpit under [dir], by folder name, with the pilot model its `3dCkpit.dat` names (null: none). */
        internal fun cockpits(dir: File): List<Pair<String, Int?>> = listing(dir).filter { it.isDirectory }.mapNotNull { d ->
            val f = File(d, "3dCkpit.dat").takeIf { it.isFile } ?: return@mapNotNull null
            d.name to attempt(null) { PILOT.find(f.readText(Charsets.ISO_8859_1))?.groupValues?.get(1)?.toIntOrNull() }
        }

        /** The first of [kneeboardDirs]: the folder most of the theater's jets read their pages from. */
        fun kneeboardDir(t: Theater?, ac: String = KbAircraft.F16): File? = kneeboardDirs(t, ac).firstOrNull()

        /** The `_HiRes` twin some theaters keep beside a page folder. */
        fun hiResOf(dir: File): File? = dir.parentFile?.let { resolveDir(it, dir.name + "_HiRes") }

        /** The F-16 kneeboard page files that exist for [t]: page n (1-16) is `798{1+n}.dds`. */
        fun kneeboardPages(t: Theater?): List<File> {
            val dir = kneeboardDir(t) ?: return emptyList()
            // KoreaObj holds thousands of files: ask for the sixteen by name (Windows matches without case)
            return (7982..7997).mapNotNull { n -> File(dir, "$n.dds").takeIf { it.isFile } }
        }

        /**
         * One class table ([file], e.g. `Falcon4_CT.xml`) for [t]: from its `objectdir` when that folder has it, else
         * from `Data/TerrData/Objects`. Per file, because a theater may ship only some of the four (Korea TvT has two).
         */
        fun classFile(t: Theater?, file: String): File? {
            val places = listOfNotNull(objectDir(t), resolveDir(data, "TerrData\\Objects"))
            for (dir in places) listing(dir).firstOrNull { it.isFile && it.name.equals(file, true) }?.let { return it }
            return null
        }

        /**
         * The campaign string table (`Strings.txt`) of [t]: its `campaigndir`'s own, else `Data/Campaign`'s. A line is a
         * number, a run of whitespace, and the text — split on the first run, tab or space, because some lines use a
         * space ("341 RELOCATE") and splitting on tabs alone lost them.
         */
        fun strings(t: Theater?): Map<Int, String> {
            val file = stringsFile(t) ?: return emptyMap()
            val key = "${file.path}|${file.lastModified()}|${file.length()}"
            stringCache[key]?.let { return it }
            val map = HashMap<Int, String>()
            attempt(Unit) {
                file.readLines(Charsets.ISO_8859_1).forEach { raw ->
                    val line = raw.trimStart()
                    val cut = line.indexOfFirst { it == ' ' || it == '\t' }
                    if (cut <= 0) return@forEach
                    val id = line.substring(0, cut).toIntOrNull() ?: return@forEach
                    val text = line.substring(cut).trim()
                    if (text.isNotEmpty()) map[id] = text
                }
            }
            stringCache[key] = map
            return map
        }

        fun stringsFile(t: Theater?): File? =
            listOfNotNull(campaignDir(t), resolveDir(data, "Campaign"))
                .firstNotNullOfOrNull { dir -> listing(dir).firstOrNull { it.isFile && it.name.equals("Strings.txt", true) } }

        /** The campaigns, TEs and trainings directly in [t]'s `campaigndir` (never its subfolders), newest first. */
        fun saves(t: Theater?, withTraining: Boolean = true): List<File> =
            campaignDir(t)?.let { dir ->
                listing(dir).filter {
                    it.isFile && (it.name.endsWith(".cam", true) || it.name.endsWith(".tac", true) ||
                        (withTraining && it.name.endsWith(".trn", true)))
                }.sortedByDescending { it.lastModified() }
            }.orEmpty()

        /**
         * The save BMS most likely wrote last for [t]: the newest `.cam` or `.tac` directly in its `campaigndir` that has
         * settled ([SETTLE_MS]) and is not a start. A start (a campaign start, `Instant`, a TE template) holds the
         * objectives (`.obj`) and no flights, so it can never be the mission being flown; it is told by its structure,
         * not by its name. Null when there is none.
         */
        fun newestSave(t: Theater?, now: Long = System.currentTimeMillis()): File? = flownSaves(t, now).firstOrNull()

        /** The saves [newestSave] picks from, newest first (looked at one by one as they are asked for). */
        fun flownSaves(t: Theater?, now: Long = System.currentTimeMillis()): Sequence<File> =
            saves(t, withTraining = false).asSequence().filter { f -> now - f.lastModified() >= SETTLE_MS && !isStart(f) && !laidByUpdate(f) }

        /**
         * One of BMS's own missions (`TE_BMS_*`, `TR_BMS_*`, `DF_BMS_*`) as an update laid it down: modified more than
         * a minute before it was created, the patch's own date kept. Nothing on this PC saved it, so it is not the save
         * BMS flies — but it is newer than every save made before the update (4.38.2 rewrote `TE_BMS_04_F-16_DCA.tac`
         * with its build date and became "the newest save", ahead of the pilot's `Auto Save.cam`). Once BMS saves it,
         * its modified time passes its created time and it counts again.
         */
        fun laidByUpdate(f: File): Boolean = runCatching {
            if (!com.bmscompanion.desktop.bridge.command.ShippedSaves.shippedByName(f.nameWithoutExtension)) return false
            val a = java.nio.file.Files.readAttributes(f.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java)
            a.lastModifiedTime().toMillis() < a.creationTime().toMillis() - 60_000L
        }.getOrDefault(false)

        /** The theater whose `campaigndir` is [dir] (compared without case), for a file found some other way. */
        fun owning(dir: File): Theater? {
            val want = canonical(dir)
            return theaters.firstOrNull { t -> campaignDir(t)?.let { canonical(it) == want } == true }
        }
    }

    // ---------------------------------------------------------------- the cache

    private val sets = HashMap<String, Pair<String, TheaterSet>>()
    private val stringCache = java.util.concurrent.ConcurrentHashMap<String, Map<Int, String>>()
    private val pageFolders = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val pilotCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Map<Int, Int>>>()
    private val PILOT = Regex("""^[ \t]*cockpitlegsmodel[ \t]+(\d+)""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    /** the pilot models that read their kneeboard pages by number (`KoreaObj/<n>.dds`), found in every theater's models */
    private val BY_NUMBER_F16 = setOf(2015, 1913, 6113)
    private val BY_NUMBER_F15 = setOf(4258, 3844)
    private val startCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** The theaters of the BMS folder [root] (the folder holding `Data`). */
    @Synchronized
    fun at(root: File): TheaterSet {
        val data = resolveDir(root, "Data") ?: File(root, "Data")
        val lst = resolveFile(data, "TerrData\\TheaterDefinition\\theater.lst")
        // cheap to work out, and it moves whenever the list or a definition does
        val stamp = buildString {
            append(lst?.lastModified() ?: 0L)
            lst?.let { l -> readLines(l).forEach { line -> resolveFile(data, line)?.let { append('|').append(it.lastModified()) } } }
        }
        val key = canonical(root)
        sets[key]?.let { (s, set) -> if (s == stamp) return set }
        val set = read(root, data, lst)
        sets[key] = stamp to set
        return set
    }

    /** The theaters of the BMS folder [install] points at (the settings' override, else the registry's), or null. */
    fun of(install: BmsInstall): TheaterSet? = install.baseDir?.let { at(File(it)) }

    fun all(install: BmsInstall): List<Theater> = of(install)?.all.orEmpty()

    /** The theater BMS is set to (the registry's `curTheater`). */
    fun current(install: BmsInstall): Theater? = of(install)?.current(install.theater)

    fun campaignDir(install: BmsInstall, name: String?): File? = of(install)?.let { it.campaignDir(it.byName(name)) }
    fun threeDDataDir(install: BmsInstall, name: String?): File? = of(install)?.let { it.threeDDataDir(it.byName(name)) }
    fun classFile(install: BmsInstall, name: String?, file: String): File? = of(install)?.let { it.classFile(it.byName(name), file) }
    fun strings(install: BmsInstall, name: String?): Map<Int, String> = of(install)?.let { it.strings(it.byName(name)) }.orEmpty()
    fun newestSave(install: BmsInstall, name: String?): File? = of(install)?.let { it.newestSave(it.byName(name)) }

    private fun read(root: File, data: File, lst: File?): TheaterSet {
        if (!data.isDirectory) return TheaterSet(root, data, emptyList(), "There is no Data folder in ${root.path}.")
        if (lst == null) {
            // no list: the base theater's own definition is all there is
            val base = resolveDir(data, "TerrData\\TheaterDefinition")?.let { listing(it) }.orEmpty()
                .filter { it.isFile && it.name.endsWith(".tdf", true) }
            val theaters = base.mapIndexedNotNull { i, f -> parse(f, "TerrData\\TheaterDefinition\\${f.name}", i) }
            return TheaterSet(root, data, theaters, "Falcon BMS's theater list (Data\\TerrData\\TheaterDefinition\\theater.lst) was not found.")
        }
        val missing = ArrayList<String>()
        val theaters = ArrayList<Theater>()
        readLines(lst).forEach { line ->
            val tdf = resolveFile(data, line)
            if (tdf == null) { missing += line; return@forEach }
            parse(tdf, line, theaters.size)?.let { theaters += it } ?: run { missing += line }
        }
        val error = if (missing.isEmpty()) null else "Theater definitions not found or not readable: " + missing.joinToString("; ")
        return TheaterSet(root, data, theaters, error)
    }

    /** The `.tdf` paths `theater.lst` lists, in order: blank lines and comments skipped. */
    private fun readLines(lst: File): List<String> = attempt(emptyList()) {
        lst.readLines(Charsets.ISO_8859_1).map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") && !it.startsWith(";") }
    }

    /** One definition: `key value` lines, the key without case, the first of each kept. */
    private fun parse(tdf: File, listed: String, index: Int): Theater? = attempt(null) {
        val keys = HashMap<String, String>()
        tdf.readLines(Charsets.ISO_8859_1).forEach { raw ->
            val line = raw.trimStart()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//") || line.startsWith(";")) return@forEach
            val cut = line.indexOfFirst { it == ' ' || it == '\t' }
            if (cut <= 0) return@forEach
            val key = line.substring(0, cut).lowercase()
            if (key !in keys) keys[key] = line.substring(cut + 1).trimStart(' ', '\t')
        }
        val raw = keys["name"] ?: tdf.nameWithoutExtension
        fun dir(k: String) = keys[k]?.trim()?.trim('"')?.takeIf { it.isNotEmpty() }
        Theater(
            name = raw.trim(), rawName = raw, listed = listed, index = index, tdf = tdf,
            campaignDir = dir("campaigndir"), objectDir = dir("objectdir"), threeDDataDir = dir("3ddatadir"),
            terrainDir = dir("terraindir"), artDir = dir("artdir"), cockpitDir = dir("cockpitdir"),
        )
    }

    // ---------------------------------------------------------------- starts

    /**
     * A start (campaign start, `Instant`, TE template): the archive holds an objectives part (`.obj`). Only the
     * archive's own directory is read. Cached by path, size and time; an unreadable file counts as a start, so it is
     * never taken for the mission being flown.
     */
    fun isStart(f: File): Boolean {
        val key = "${f.path}|${f.length()}|${f.lastModified()}"
        startCache[key]?.let { return it }
        val start = attempt(true) {
            val parts = MissionArchive.parts(f.readBytes())
            parts.isEmpty() || parts.any { it.name.endsWith(".obj", true) }
        }
        startCache[key] = start
        return start
    }

    // ---------------------------------------------------------------- paths without regard to case

    /** [rel] (either slash) under [base], each part matched without case; null when a part is missing. */
    fun resolve(base: File, rel: String): File? = attempt(null) {
        var at = base
        for (part in rel.replace('/', '\\').split('\\').map { it.trim() }.filter { it.isNotEmpty() && it != "." }) {
            if (part == "..") return@attempt null
            val exact = File(at, part)
            at = if (exact.exists()) exact
            else listing(at).firstOrNull { it.name.equals(part, ignoreCase = true) } ?: return@attempt null
        }
        // the name as it is on disk (and a long name for an 8.3 one)
        at.canonicalFile
    }

    fun resolveDir(base: File, rel: String): File? = resolve(base, rel)?.takeIf { it.isDirectory }
    fun resolveFile(base: File, rel: String): File? = resolve(base, rel)?.takeIf { it.isFile }

    private fun listing(dir: File): List<File> = attempt(emptyList()) { dir.listFiles()?.toList().orEmpty() }

    fun canonical(f: File): String = attempt(f.absolutePath) { f.canonicalPath }.trimEnd('\\', '/').lowercase()

    /** The extractor's `slug` (tools/extractor/src/util.mjs): the app's theater ids are made this way. */
    fun slug(s: String): String =
        s.lowercase().replace("+", "plus").replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private inline fun <T> attempt(fallback: T, body: () -> T): T = try { body() } catch (_: Throwable) { fallback }
}
