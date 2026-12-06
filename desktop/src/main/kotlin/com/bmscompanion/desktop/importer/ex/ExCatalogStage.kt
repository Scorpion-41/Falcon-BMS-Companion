package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportContext
import com.bmscompanion.desktop.importer.StageOutcome

/**
 * The import stage "Reference catalogue": the theater's aircraft, stores and encyclopedia entries
 * ([ExReference], the port of `catalog.mjs` + `reference.mjs` for one theater) written as `catalog/aircraft.json`,
 * `catalog/weapons.json` and `catalog/encyclopedia.json` (merged over the bundled lists by `ImportedData`), and the
 * TacRef pictures its new rows show that the app does not ship, as `img/tacref/<id>.webp` (`images.mjs`). Sets the
 * index entry's `aircraftCount` as main.mjs counts it.
 *
 * Reads the BMS folder only; writes only through the context's writer; never throws.
 */
object ExCatalogStage {
    fun run(c: ImportContext): StageOutcome = try {
        runChecked(c)
    } catch (e: OutOfMemoryError) {
        c.log.fail("reference catalogue: out of memory", e); StageOutcome.failed("ran out of memory")
    } catch (e: Throwable) {
        c.log.fail("reference catalogue stopped", e); StageOutcome.failed(e.message ?: e.javaClass.simpleName)
    }

    private fun runChecked(c: ImportContext): StageOutcome {
        val th = c.th ?: return StageOutcome.failed("no theater")
        val t0 = System.currentTimeMillis()
        val ref = ExCatalogRef.bundled()
        if (ref.aircraft.isEmpty()) c.log.warn("the app's own aircraft list could not be read: every row counts as new")
        val res = ExReference.build(th, ref, c.log, tick = { d, _ -> c.tick(d, 0, "pictures read: $d") }, cancelled = c.cancelled)
            ?: return StageOutcome.failed("cancelled")
        val ok = c.out.writeText("catalog/aircraft.json", ExJson.stringify(ExReference.listJson(res.aircraft))) &&
            c.out.writeText("catalog/weapons.json", ExJson.stringify(ExReference.listJson(res.weapons))) &&
            c.out.writeText("catalog/encyclopedia.json", ExJson.stringify(ExReference.listJson(res.encyclopedia)))
        if (!ok) return StageOutcome.failed("could not write: ${c.out.lastError}")
        c.indexEntry?.let { it.aircraftCount = res.aircraftCount } ?: c.put("aircraftCount", res.aircraftCount)

        val newAc = res.aircraft.count { ref.aircraftByKey[(it["key"] as? kotlinx.serialization.json.JsonPrimitive)?.content] == null }
        val newWp = res.weapons.count { ref.weaponsByKey[(it["key"] as? kotlinx.serialization.json.JsonPrimitive)?.content] == null }
        val newEn = res.encyclopedia.count { ref.encyByKey[(it["key"] as? kotlinx.serialization.json.JsonPrimitive)?.content] == null }
        c.log.info("catalogue: ${res.aircraft.size} aircraft ($newAc new to the app), ${res.weapons.size} stores ($newWp new), " +
            "${res.encyclopedia.size} encyclopedia entries ($newEn new); flyable aircraft ${res.aircraftCount}")
        for ((id, d) in res.compared) if (d == null || d > ExImages.SAME_PICTURE_MAX_DIFF) c.log.detail("picture $id differs from the app's (${d?.let { "%.1f".format(it) } ?: "another size"}): kept under its own name")

        var written = 0; var failed = 0
        for ((i, e) in res.pictures.entries.withIndex()) {
            if (c.cancelled()) return StageOutcome.failed("cancelled")
            c.tick(i + 1, res.pictures.size, "pictures: ${e.key}")
            val bytes = ExImages.readTga(e.value)?.let(ExImages::flatten)?.let(ExImages::webp)
            if (bytes == null) { failed++; c.log.warn("picture ${e.key} (${e.value}) could not be converted"); continue }
            if (c.out.write("img/tacref/${e.key}.webp", bytes)) written++ else { failed++; c.log.warn("img/tacref/${e.key}.webp: ${c.out.lastError}") }
        }
        c.log.info("pictures: $written written${if (failed > 0) ", $failed failed" else ""} (${System.currentTimeMillis() - t0} ms)")
        return StageOutcome.ok("${res.aircraft.size} aircraft, ${res.weapons.size} stores, ${res.encyclopedia.size} entries, $written pictures")
    }
}
