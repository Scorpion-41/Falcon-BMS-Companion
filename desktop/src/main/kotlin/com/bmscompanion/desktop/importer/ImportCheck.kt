package com.bmscompanion.desktop.importer

import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Theater
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.Theaters
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File

/**
 * `--importtest <BMS folder> <out folder> <theater name>[|<name>…]`: imports theaters the app ships as if they were
 * unknown (set `BMSC_IMPORT_AS_UNKNOWN` to their ids, `BMSC_THEATERS_DIR` to the out folder — refused otherwise, so a
 * check never writes the pilot's own imports) through the same run the Import button starts ([ImportJob.runNow]), then
 * compares what it made with the bundled data: the index entry field by field, every file of the same path byte for
 * byte (a file only the import has is listed). Reads the BMS folder only.
 */
object ImportCheck {
    private val json = Json { ignoreUnknownKeys = true }
    private val full = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = true; coerceInputValues = true }

    fun run(bms: File, out: File, names: List<String>): String = buildString {
        val dirEnv = System.getenv("BMSC_THEATERS_DIR")
        if (dirEnv == null || File(dirEnv).canonicalPath != out.canonicalPath) {
            appendLine("FAIL set BMSC_THEATERS_DIR to the out folder ($out) first: a check never writes the pilot's own imports")
            return@buildString
        }
        Bridge.install.refresh(bms.path)
        val set = Theaters.at(bms)
        val bundledIndex = Repo::class.java.classLoader.getResourceAsStream("data/index.json")!!.use { json.parseToJsonElement(it.readBytes().decodeToString()) }
        val bundled = (bundledIndex.jsonObject["theaters"] as JsonArray).associateBy { (it as JsonObject)["id"].toString().trim('"') }
        for (name in names) {
            val t = set.byName(name) ?: run { appendLine("FAIL no theater “$name” in ${bms.path}"); null } ?: continue
            appendLine("== ${t.name} (${t.appId})")
            val t0 = System.currentTimeMillis()
            val p = ImportJob.runNow(t.name)
            appendLine("result: ok=${p?.ok} error=${p?.error} in ${(System.currentTimeMillis() - t0) / 1000} s")
            val dir = File(ImportPaths.installDir(bms), t.appId)
            val m = File(dir, "manifest.json")
            if (!m.isFile) { appendLine("FAIL no import made"); File(ImportPaths.installDir(bms), ".logs/${t.appId}.zip").takeIf { it.isFile }?.let { appendLine("log: $it") }; continue }
            appendLine(m.readText().lines().filter { it.contains(":") && !it.trim().startsWith("\"") || it.contains("\": \"") }.take(40).joinToString("\n") { "  $it" })
            // the index entry
            // both as the app reads them (defaults filled in), then written whole
            fun norm(e: JsonElement) = full.encodeToJsonElement(Theater.serializer(), full.decodeFromJsonElement(Theater.serializer(), e)).jsonObject
            val mine = norm(json.parseToJsonElement(File(dir, "theater.json").readText()))
            val theirs = (bundled[t.appId] as? JsonObject)?.let(::norm)
            if (theirs == null) appendLine("(not a bundled theater: nothing to compare)")
            else for (k in (theirs.keys + mine.keys).distinct()) {
                val a = theirs[k]; val b = mine[k]
                val same = a == b || (a is JsonPrimitive && b is JsonPrimitive && a.content.toDoubleOrNull() != null && a.content.toDoubleOrNull() == b.content.toDoubleOrNull())
                appendLine("${if (same) "same  " else "DIFFER"} entry.$k: bundled ${short(a)} | imported ${short(b)}")
            }
            // the files
            var same = 0; var differ = 0; var only = 0
            for (sub in listOf("data", "img", "charts")) File(dir, sub).takeIf { it.isDirectory }?.walkTopDown()?.filter { it.isFile }?.forEach { f ->
                val rel = f.relativeTo(dir).path.replace('\\', '/')
                val res = Repo::class.java.classLoader.getResourceAsStream(rel)?.use { it.readBytes() }
                when {
                    res == null -> { only++; if (only <= 20) appendLine("only imported: $rel (${f.length()} bytes)") }
                    res.contentEquals(f.readBytes()) -> same++
                    else -> { differ++; if (differ <= 20) appendLine("DIFFER file $rel: bundled ${res.size} bytes, imported ${f.length()}") }
                }
            }
            val maps = File(dir, "maps").takeIf { it.isDirectory }?.walkTopDown()?.count { it.isFile } ?: 0
            appendLine("files: $same same as bundled, $differ differ, $only only imported; $maps map pictures")
        }
        // every import whose id the app does not ship, read back as the program reads it (the PC's Repo)
        ImportedTheaters.invalidate()
        Repo.importedChanged()
        for (t in ImportedTheaters.list().filter { it.id !in bundled.keys }) kotlinx.coroutines.runBlocking {
            appendLine("== served: ${t.entry.name} (${t.id})")
            val e = Repo.theater(t.id)
            if (e == null) { appendLine("FAIL not in the merged index"); return@runBlocking }
            appendLine("index: imported=${e.imported} georef=${e.georef} map=${e.map}")
            val ap = e.airportSet?.let { Repo.airportSet(it) }
            appendLine("airports: ${ap?.airports?.size ?: "FAIL none"}")
            val first = ap?.airports?.firstOrNull()
            val af = e.airfieldSet?.let { s -> first?.let { Repo.airfield(s, it.id) } }
            appendLine("ground chart of ${first?.name}: ${af?.let { "${it.runways.size} runways, ${it.paved.size} paved rings" } ?: "none"}")
            val geo = e.mapId?.let { Repo.geo(it) }
            appendLine("geo ${e.mapId}: ${geo?.let { "${it.borders.size} borders, ${it.places.size} places" } ?: "FAIL none"}")
            val bmp = e.map?.let { Repo.bitmap(it) }
            appendLine("map picture: ${bmp?.let { "${it.width} x ${it.height}" } ?: "FAIL none"}")
            val ac = Repo.aircraft().count { a -> a.variants.any { t.id in it.theaters } }
            appendLine("aircraft listed for it: $ac (entry says ${e.aircraftCount})${if (ac == 0 && e.aircraftCount > 0) " FAIL" else ""}")
        }
    }

    private fun short(e: JsonElement?): String = e?.toString()?.let { if (it.length > 140) it.take(140) + "…" else it } ?: "absent"
}
