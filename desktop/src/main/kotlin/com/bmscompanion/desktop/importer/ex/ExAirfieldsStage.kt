package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportContext
import com.bmscompanion.desktop.importer.StageOutcome
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest

/**
 * The import stage "Ground charts" (after 1.4.4): `data/airfields/af-<hash>.json` per field and the theater's index
 * `ai-<hash>.json` (`{ campId: "af-<hash>" }`), exactly as the extractor's main.mjs / airfieldrun.mjs write them for
 * the bundled theaters ([ExAirfields]); sets the index entry's `airfieldSet` (null when no field could be charted).
 *
 * Needs the "Theater" and "Airports" stages (their [ImportContext.th] and [ImportContext.airports]). Reads the BMS
 * folder only; writes through [ImportContext.out] only; never throws. Its model caches live for this theater alone.
 */
object ExAirfieldsStage {
    fun run(c: ImportContext): StageOutcome = (try {
        inner(c)
    } catch (e: OutOfMemoryError) {
        c.log.fail("ground charts: ran out of memory", e); StageOutcome.failed("ran out of memory")
    } catch (e: Throwable) {
        c.log.fail("ground charts: stopped", e); StageOutcome.failed(e.message ?: e.javaClass.simpleName)
    }).also { o ->
        // a stage cut short leaves no charts behind that no index names (devices would fetch them for nothing)
        if (!o.ok) { c.indexEntry?.airfieldSet = null; java.io.File(c.out.dir, "data/airfields").listFiles()?.forEach { it.delete() } }
    }

    /** One theater's files: name (without `.json`) → text, the index's name (null without fields), ships. */
    class Files(val texts: LinkedHashMap<String, String>, val set: String?, val fields: Int, val ships: Int)

    /** The files main.mjs writes for one theater's fields ([ExAirfields.Result]), keyed by their names. */
    fun files(r: ExAirfields.Result): Files {
        val texts = LinkedHashMap<String, String>()
        val index = ArrayList<Pair<String, kotlinx.serialization.json.JsonElement>>()
        for ((id, f) in r.fields) {
            val text = ExJson.stringify(f)
            val name = "af-" + sha10(text)
            texts[name] = text
            index += Js.str(id) to ExJson.str(name)
        }
        var set: String? = null
        if (r.fields.isNotEmpty()) {
            val text = ExJson.stringify(ExJson.obj(index))
            set = "ai-" + sha10(text)
            texts[set] = text
        }
        return Files(texts, set, r.fields.size, r.ships)
    }

    private fun sha10(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }.substring(0, 10)

    private fun inner(c: ImportContext): StageOutcome {
        val th = c.th ?: return StageOutcome.failed("no theater")
        val a = c.airports ?: return StageOutcome.failed("no airports")
        if (ExShips.table == null) c.log.warn("ground charts: the program's carrier decks (importer/carriers.json) could not be read; carriers are drawn from their dimensions")
        val db = ExDb.load(th)
        val r = ExAirfields.build(th, a, db, ExAirfieldCaches(), { d, n, name -> c.tick(d, n, name) }, c.cancelled)
        if (c.cancelled()) return StageOutcome.failed("cancelled")
        for (w in r.warnings) c.log.warn("ground charts: $w")
        val f = files(r)
        for ((name, text) in f.texts) {
            if (!c.out.writeText("data/airfields/$name.json", text)) return StageOutcome.failed("could not write: ${c.out.lastError}")
        }
        c.indexEntry?.airfieldSet = f.set
        val total = a.airports.size
        c.log.info("ground charts: ${f.fields} of $total fields charted, ${f.ships} carriers, ${r.failed} failed, set ${f.set ?: "none"}")
        if (f.fields == 0) return if (r.failed > 0) StageOutcome.failed("no field could be charted (${r.failed} failed)") else StageOutcome.nothing("no field has authored ground data")
        return StageOutcome.ok("${f.fields} of $total fields charted, ${f.ships} carriers" + (if (r.failed > 0) ", ${r.failed} failed" else ""))
    }
}
