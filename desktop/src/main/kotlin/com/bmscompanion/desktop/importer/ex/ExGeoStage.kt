package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportContext
import com.bmscompanion.desktop.importer.StageOutcome
import kotlinx.serialization.json.JsonPrimitive

/**
 * The import stage "Borders and towns" (after 1.4.4): `data/geo/<mapId>.json` for a theater on its own terrain, as the
 * extractor's geo.mjs makes it for the bundled maps ([ExGeo]), laid on the grid [ExGeoref] decides for — the terrain's
 * own projection when real airports confirm it ("verified"), a grid fitted to them ("fitted"), or none ("unverified":
 * towns only). Sets [ImportContext.georef]. A theater on a bundled terrain gets that map's own file, so nothing is made.
 *
 * Runs after the airports (it needs their places and codes) and the map pictures (whose stage names the map id in
 * `fields["mapId"]`). Writes through [ImportContext.out] only; never throws.
 */
object ExGeoStage {
    fun run(c: ImportContext): StageOutcome = try {
        inner(c)
    } catch (e: OutOfMemoryError) {
        c.log.fail("borders: ran out of memory", e); StageOutcome.failed("ran out of memory")
    } catch (e: Throwable) {
        c.log.fail("borders: stopped", e); StageOutcome.failed(e.message ?: e.javaClass.simpleName)
    }

    private fun inner(c: ImportContext): StageOutcome {
        c.sharedTerrain?.let { return StageOutcome.ok("shared with ${it.name}") }
        val th = c.th ?: return StageOutcome.failed("no theater")
        val a = c.airports ?: return StageOutcome.failed("no airports")
        val mapId = (c.fields["mapId"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: ("x-" + th.id)
        val bms = th.bms
        val t = ExProjection.readTheaterTxt(bms, th.terrainDir)
        val sizeKm = t?.sizeKm?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0 }
            ?: ExTerrain.info(th)?.sizeFt?.takeIf { it > 0 }?.let { it / 3279.98 }
            ?: Double.NaN
        c.log.info("borders: map $mapId, terrain ${th.terrainDir}, ${if (sizeKm.isNaN()) "size unknown" else "$sizeKm km"}, Theater.txt ${t?.proj ?: "missing"}" +
            (t?.centredFrom?.let { " (its false origin taken from the centre: the string's lat_0 ${it.first}, x_0 ${it.second}, y_0 ${it.third})" } ?: ""))
        val real = ExGeoref.realAirports()
        if (real == null) c.log.warn("borders: the program's list of real airports (importer/airports.csv.gz) could not be read")
        val decision = ExGeoref.decide(t, sizeKm, ExGeoref.matches(a.airports, real ?: emptyList(), t, sizeKm), c.log)
        c.georef = decision.kind
        if (c.cancelled()) return StageOutcome.failed("cancelled")
        val geo = ExGeo.build(bms, th.terrainDir, sizeKm, decision.proj, decision.box, a.places, c.log, c.cancelled) { d, n -> c.tick(d, n, "") }
            ?: return StageOutcome.failed("cancelled")
        if (!c.out.writeText("data/geo/$mapId.json", ExJson.stringify(geo.toJson()))) return StageOutcome.failed("could not write: ${c.out.lastError}")
        val words = "${geo.borders.size} border lines (${geo.points(geo.borders, true)} points), ${geo.provinces.size} province lines " +
            "(${geo.points(geo.provinces, true)} points), ${geo.countries.size} countries, ${geo.regions.size} regions, ${geo.places.size} places"
        c.log.info("borders: $words")
        return StageOutcome.ok(
            when (decision.kind) {
                "verified" -> "projection verified; $words"
                "fitted" -> "grid fitted to the airports; $words"
                else -> "towns only: the latitude and longitude frame could not be verified (${geo.places.size} places)"
            },
        )
    }
}
