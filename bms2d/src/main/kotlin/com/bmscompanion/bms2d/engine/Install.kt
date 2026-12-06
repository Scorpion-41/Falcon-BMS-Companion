package com.bmscompanion.bms2d.engine

import java.io.File

/** A Falcon BMS install: where it is, its version, its theaters and their interface folders. Read only. */
class Install(val root: File) {
    val data: File = File(root, "Data")

    /** A theater from `theater.lst`: its name and its interface folder (`Data\<artdir>`, null = the base one). */
    data class Theater(val name: String, val tdf: String, val uiRoot: File?, val terrain: File? = null)

    val theaters: List<Theater> by lazy { readTheaters() }

    /** The distinct interface folders: null (the base `Data`) first, then each theater's own that exists. */
    val uiRoots: List<File?> by lazy {
        listOf<File?>(null) + theaters.mapNotNull { it.uiRoot }.distinctBy { it.canonicalPath.lowercase() }
    }

    /** `Falcon BMS.exe`'s FileVersion ("4.38.2.xxxxx"), read from its version resource; null when it cannot be read. */
    val version: String? by lazy { exeVersion() }

    fun looksLikeBms(): Boolean = File(data, "Art").isDirectory && exe() != null

    fun exe(): File? = sequenceOf("Bin/x64/Falcon BMS.exe", "Bin/x86/Falcon BMS.exe").map { File(root, it) }.firstOrNull { it.isFile }

    /** BMS's Tools folder (where this program keeps its own folder), found without case. */
    fun tools(): File = root.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("Tools", true) } ?: File(root, "Tools")

    /** A stable key for an interface folder: "" for the base, else its path under Data ("Add-On Balkans"). */
    fun keyOf(uiRoot: File?): String = uiRoot?.canonicalFile?.relativeTo(data.canonicalFile)?.path ?: ""

    /**
     * The main theater an interface folder belongs to, as a family: the folder of the add-on that owns the terrain its
     * theaters fly on (Hellas WCP and LHTO → Hellas, EF2000 → Balkans), the base interface (null) for every theater flown
     * on Korea's terrain (Korea 2012's variants, KTO 80s, the LKTOs, OFM KTO, Korea TvT). A folder on a terrain of its own,
     * or one this program does not know, is its own main ([uiRoot] itself); the base is the base's.
     */
    fun mainOf(uiRoot: File?): File? {
        if (uiRoot == null) return null
        val t = MapGen.terrainOf(this, uiRoot) ?: return uiRoot
        if (t == "korea") return null
        val seg = com.bmscompanion.bms2d.terrain.MapTiles.SOURCES[t]?.removePrefix("Data/")?.substringBefore('/') ?: return uiRoot
        return uiRoots.firstOrNull { it != null && keyOf(it).replace('\\', '/').let { k -> k.equals(seg, true) || k.startsWith("$seg/", true) } } ?: uiRoot
    }

    /** The theaters an interface folder serves (the base serves every theater without its own). */
    fun theatersOf(uiRoot: File?): List<Theater> =
        if (uiRoot == null) theaters.filter { it.uiRoot == null } else theaters.filter { it.uiRoot?.canonicalPath == uiRoot.canonicalPath }

    /** A path relative to the install root ("Data\Art\Fonts\Zur14.bft"). */
    fun rel(f: File): String = f.canonicalFile.relativeTo(root.canonicalFile).path

    private fun find(base: File, rel: String): File? {
        var f = base
        for (p in rel.replace('/', '\\').split('\\').filter { it.isNotEmpty() }) {
            f = f.listFiles()?.firstOrNull { it.name.equals(p, true) } ?: return null
        }
        return f
    }

    private fun readTheaters(): List<Theater> = runCatching {
        val lst = find(data, "TerrData\\TheaterDefinition\\theater.lst") ?: return emptyList()
        lst.readLines(Charsets.ISO_8859_1).map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith(";") }.mapNotNull { line ->
            val tdf = find(data, line) ?: return@mapNotNull null
            val kv = HashMap<String, String>()
            tdf.readLines(Charsets.ISO_8859_1).forEach { l ->
                Regex("^\\s*(\\w+)\\s+(.*?)\\s*$").find(l)?.let { m -> kv.putIfAbsent(m.groupValues[1].lowercase(), m.groupValues[2]) }
            }
            val art = kv["artdir"]?.let { find(data, it) }
            // the base theater's artdir is "Art" itself: its interface is the base one
            val ui = art?.takeIf { it.isDirectory && !it.canonicalPath.equals(File(data, "Art").canonicalPath, true) }
            // the terrain it is flown on (a definition without one is flown on BMS's own Korea)
            val terrain = find(data, kv["terraindir"]?.trim()?.takeIf { it.isNotEmpty() } ?: "TerrData\\Korea")
            Theater(kv["name"]?.trim() ?: tdf.nameWithoutExtension, line, ui, terrain)
        }
    }.getOrDefault(emptyList())

    private fun exeVersion(): String? = runCatching {
        val b = exe()!!.readBytes()
        val key = "FileVersion".toByteArray(Charsets.UTF_16LE)
        var i = indexOf(b, key, 0)
        while (i >= 0) {
            // the value follows the key's terminating NUL, aligned to 4 bytes
            var p = i + key.size + 2
            while (p % 4 != 0) p++
            val sb = StringBuilder()
            while (p + 1 < b.size) { val c = (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8); if (c == 0) break; sb.append(c.toChar()); p += 2 }
            val v = sb.toString().trim()
            if (Regex("^\\d+[.,]\\s*\\d+").containsMatchIn(v)) return@runCatching v.replace(", ", ".").replace(',', '.')
            i = indexOf(b, key, i + 1)
        }
        null
    }.getOrNull()

    private fun indexOf(b: ByteArray, k: ByteArray, from: Int): Int {
        outer@ for (i in from..b.size - k.size) { for (j in k.indices) if (b[i + j] != k[j]) continue@outer; return i }
        return -1
    }

    companion object {
        /** The newest Falcon BMS 4.x install the registry names (both registry views), else null. */
        /**
         * The newest Falcon BMS installed: every `Falcon BMS 4.x` key of both registry views whose `baseDir` is a BMS
         * folder, the highest version first (4.38 before 4.37, compared as numbers, the key's name then the install's own
         * version), so with several installs the latest is the one found.
         */
        fun detect(): File? {
            val found = LinkedHashMap<String, Pair<String, File>>()
            for (view in listOf("HKLM\\SOFTWARE\\WOW6432Node\\Benchmark Sims", "HKLM\\SOFTWARE\\Benchmark Sims")) {
                val keys = runCatching { run("reg", "query", view) }.getOrDefault("").lines().map { it.trim() }.filter { it.contains("Falcon BMS 4", true) }
                for (k in keys) {
                    val out = runCatching { run("reg", "query", k, "/v", "baseDir") }.getOrDefault("")
                    val dir = Regex("baseDir\\s+REG_SZ\\s+(.+)").find(out)?.groupValues?.get(1)?.trim()?.let { File(it) }?.takeIf { Install(it).looksLikeBms() } ?: continue
                    found.putIfAbsent(dir.canonicalPath.lowercase(), k.substringAfterLast('\\') to dir)
                }
            }
            fun nums(s: String?) = Regex("\\d+").findAll(s.orEmpty()).map { it.value.toInt() }.toList()
            val byVersion = Comparator<List<Int>> { a, b -> (0 until maxOf(a.size, b.size)).map { (a.getOrElse(it) { 0 }).compareTo(b.getOrElse(it) { 0 }) }.firstOrNull { it != 0 } ?: 0 }
            return found.values.sortedWith(compareByDescending<Pair<String, File>, List<Int>>(byVersion) { nums(it.first) }
                .thenByDescending(byVersion) { nums(Install(it.second).version) }).firstOrNull()?.second
        }

        private fun run(vararg cmd: String): String {
            val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText(); p.waitFor(); return out
        }

        /** True while Falcon BMS is running (its files are then in use and must not be replaced). */
        fun bmsRunning(): Boolean = runCatching {
            run("tasklist", "/FI", "IMAGENAME eq Falcon BMS.exe", "/NH").contains("Falcon BMS.exe", true)
        }.getOrDefault(false)
    }
}
