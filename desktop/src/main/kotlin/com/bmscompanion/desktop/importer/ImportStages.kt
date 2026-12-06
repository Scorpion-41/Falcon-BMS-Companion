package com.bmscompanion.desktop.importer

import com.bmscompanion.desktop.bridge.MapTiles
import com.bmscompanion.desktop.bridge.Theaters
import com.bmscompanion.desktop.importer.ex.ExAirports
import com.bmscompanion.desktop.importer.ex.ExBms
import com.bmscompanion.desktop.importer.ex.ExIndex
import com.bmscompanion.desktop.importer.ex.ExJson
import com.bmscompanion.desktop.importer.ex.ExTheaters
import kotlinx.serialization.json.JsonArray
import java.io.File

/**
 * The stages of a theater import, in order ([ImportJob.run]). Each reads the BMS folder only, writes through the
 * context's writer, logs what it read and what it could not, and answers a [StageOutcome]; only an essential stage
 * that fails stops the import. The extraction itself is the port of the developer's extractor in `importer.ex`.
 */
object ImportStages {
    fun all(): List<ImportStage> = listOf(
        ImportStage("Theater", essential = true, ::theater),
        ImportStage("Airports and radios", essential = true, ::airports),
        ImportStage("Ground charts", essential = false) { com.bmscompanion.desktop.importer.ex.ExAirfieldsStage.run(it) },
        ImportStage("Map pictures", essential = false, ::maps),
        ImportStage("Borders and places", essential = false) { com.bmscompanion.desktop.importer.ex.ExGeoStage.run(it) },
        ImportStage("Aircraft, weapons and pictures", essential = false) { com.bmscompanion.desktop.importer.ex.ExCatalogStage.run(it) },
    )

    /** The relative path of [f] under [base] with forward slashes (what [MapTiles] and the manifest keep). */
    fun rel(base: File, f: File): String = base.canonicalFile.toPath().relativize(f.canonicalFile.toPath()).toString().replace('\\', '/')

    // ------------------------------------------------------------------ the theater itself

    private fun theater(c: ImportContext): StageOutcome {
        val t = c.theater
        c.log.info("definition ${t.tdf.path}")
        c.log.info("campaigndir ${t.campaignDir} → ${ImportJob.campaignDir(c.set, t)?.path ?: "missing"}")
        c.log.info("objectdir ${t.objectDir} → ${ImportJob.objectDir(c.set, t)?.path ?: "missing"}")
        c.log.info("3ddatadir ${t.threeDDataDir} → ${c.set.threeDDataDir(t)?.path ?: "missing"}")
        c.log.info("terraindir ${t.terrainDir} → ${ImportJob.terrainDir(c.set, t)?.path ?: "missing"}")
        c.log.info("artdir ${t.artDir}")
        c.log.keepInput("theater/${t.tdf.name}", t.tdf)
        c.log.keepInput("theater/theater.lst", Theaters.resolveFile(c.set.data, "TerrData/TheaterDefinition/theater.lst"))
        val terrain = ImportJob.terrainDir(c.set, t)
        terrain?.let { Theaters.resolveFile(it, "NewTerrain/Theater.txt") }?.let { c.log.keepInput("terrain/Theater.txt", it) }
        val hm = terrain?.let { Theaters.resolveFile(it, "NewTerrain/HeightMaps/HeightMap.raw") }
        c.log.info("height map ${hm?.length() ?: "missing"} bytes")
        terrain?.let { Theaters.resolveDir(it, "NewTerrain/Photoreal") }?.let { p ->
            val names = p.list().orEmpty().sorted()
            c.log.info("photoreal: ${names.joinToString(", ").take(400)}")
            for (sub in listOf("4K", "16K", "Hires/Day")) Theaters.resolveDir(p, sub)?.let { c.log.info("  $sub: ${it.list()?.size ?: 0} files") }
        }
        ImportJob.campaignDir(c.set, t)?.listFiles()?.let { files ->
            c.log.info("campaign folder: ${files.size} files")
            for (n in listOf("Stations+Ils.dat", "RadioMap.dat", "Ppt.ini", "Atc.ini")) Theaters.resolveFile(ImportJob.campaignDir(c.set, t)!!, n)?.let { c.log.keepInput("campaign/$n", it) }
        }
        c.log.info("shares terrain with: ${c.sharedTerrain?.let { "${it.name} (${it.mapId})" } ?: "none (its own terrain)"}")

        // the extractor's own reading of the theater list (ported: importer.ex), which every later stage uses
        val bms = ExBms(c.base, c.log)
        val all = ExTheaters.load(bms)
        val th = all.firstOrNull { it.id == t.appId } ?: all.firstOrNull { it.name.trim().equals(t.name.trim(), ignoreCase = true) }
            ?: return StageOutcome.failed("the extractor's reading of theater.lst has no “${t.name}” (${all.size} theaters read)")
        c.ex = bms
        c.th = th
        c.log.info("extractor theater: ${th.id}, terrain ${th.terrainDir}, objects ${th.objectDir}, addon ${th.addon}")
        return StageOutcome.ok()
    }

    // ------------------------------------------------------------------ airports, navaids, radios, PPT types

    private fun airports(c: ImportContext): StageOutcome {
        val th = c.th ?: return StageOutcome.failed("no theater")
        val a = ExAirports.build(th, c.log)
        if (a.airports.isEmpty()) return StageOutcome.failed("no airport could be read (see the log)")
        val ppt = runCatching { ExTheaters.readPptTable(th) }.onFailure { c.log.warn("Ppt.ini: ${it.message}") }.getOrNull()
        val e = ExIndex.entry(th, a, ppt, HashMap())
        c.airports = a
        c.indexEntry = e
        val ok = listOfNotNull(
            e.airportSet?.let { c.out.writeText("data/airports/$it.json", ExJson.stringify(a.airportSetJson())) },
            e.radioSet?.let { c.out.writeText("data/radio/$it.json", ExJson.stringify(a.radioJson())) },
            e.pptSet?.let { s -> ppt?.let { c.out.writeText("data/ppt/$s.json", ExJson.stringify(it.rowsJson())) } },
        ).all { it }
        if (!ok) return StageOutcome.failed("could not write: ${c.out.lastError}")
        // never under another theater: an imported theater is its own main theater, or a bundled one's on its terrain
        c.put("mainTheater", if (c.sharedTerrain == null) e.id else c.sharedTerrain.mainId ?: e.id)
        c.put("includes", JsonArray(emptyList()))
        if (e.projection == null) c.log.warn("no projection (NewTerrain/Theater.txt): latitude and longitude cannot be printed")
        if (ppt == null || ppt.rows.isEmpty()) c.log.warn("no PPT type table (Campaign/Ppt.ini)")
        return StageOutcome.ok("${a.airports.size} airports, ${a.navaids.size} navaids, ${a.radio.size} radio callsigns, ${a.places.size} places")
    }

    // ------------------------------------------------------------------ the map pictures

    private fun maps(c: ImportContext): StageOutcome {
        c.sharedTerrain?.let { s ->
            c.put("map", "maps/${s.mapId}/relief.webp")
            c.put("mapId", s.mapId)
            return StageOutcome.ok("shared with ${s.name}")
        }
        val terrain = ImportJob.terrainDir(c.set, c.theater) ?: return StageOutcome.failed("no terrain folder")
        val mapId = "x-" + c.theater.appId
        // relative to the BMS folder (the manifest's record); a terrain elsewhere (another drive, a junction) cannot be
        val dirRel = runCatching { rel(c.base, terrain) }.getOrNull()?.takeIf { !it.startsWith("..") && ':' !in it }
            ?: return StageOutcome.failed("the terrain folder ${terrain.path} is not inside the Falcon BMS folder")
        val objRel = ImportJob.objectDir(c.set, c.theater)?.let { o -> runCatching { rel(c.base, o) }.getOrNull()?.takeIf { !it.startsWith("..") && ':' !in it } }
        val fill = fillThrough(c, terrain)
        val styles = listOf("relief", "satellite", "dark", "chart", "topo")
        val why = try {
            MapTiles.importLevels(
                c.base, dirRel, objRel, mapId, fill, styles, { s -> if (s == "topo") 3 else 4 },
                put = { rel, bytes -> c.out.write(rel, bytes).also { if (!it) c.log.warn("$rel: ${c.out.lastError}") } },
                tick = { d, n -> c.tick(d, n, "") },
                cancelled = c.cancelled,
            )
        } catch (e: OutOfMemoryError) { c.log.fail("the map pictures ran out of memory", e); "ran out of memory" }
        catch (e: Throwable) { c.log.fail("the map pictures stopped", e); e.message ?: e.javaClass.simpleName }
        if (why == "cancelled") return StageOutcome.failed("cancelled")
        // the entry names the map only when its overview is there; else the theater is listed without a map of its own
        if (!File(c.out.dir, "maps/$mapId/relief.webp").isFile) return StageOutcome.failed(why ?: "no overview picture was made")
        c.terrain = ImportTerrain(dirRel, objRel, fill)
        c.put("map", "maps/$mapId/relief.webp")
        c.put("mapId", mapId)
        c.put("primary", true)
        val drawn = styles.count { File(c.out.dir, "maps/$mapId/$it.webp").isFile }
        return if (why == null) StageOutcome.ok("$drawn styles drawn") else { c.log.warn(why); StageOutcome.ok("$drawn of ${styles.size} styles drawn, missing: $why".take(160)) }
    }

    /**
     * Whether the 4K/16K cells' sea should show the GlobalColorMap under it (the Falklands' case, [MapTiles]): BMS's
     * cells there are flat navy fills. Off for an import: the share of painted fill in the 4K cells does not tell
     * (measured with `--fillmeasure` on 4.38.2: Korea 0.05, Balkans 0.25, Hellas 0.23, Israel 0.09, Falklands 0.18,
     * MidEast 0.01 — only the Falklands fill through), so the cells are drawn as BMS draws them; the share and the
     * GlobalColorMap's layout are logged for a theater that needs it later.
     */
    private fun fillThrough(c: ImportContext, terrain: File): Boolean {
        val g = Theaters.resolveFile(terrain, "NewTerrain/Photoreal/GlobalColorMap.dds")
        if (g == null) { c.log.warn("no GlobalColorMap.dds: the satellite style has only the detail cells"); return false }
        runCatching {
            val h = ByteArray(128)
            g.inputStream().use { it.read(h) }
            fun le(o: Int) = (h[o].toInt() and 0xFF) or ((h[o + 1].toInt() and 0xFF) shl 8) or ((h[o + 2].toInt() and 0xFF) shl 16) or ((h[o + 3].toInt() and 0xFF) shl 24)
            c.log.info("GlobalColorMap ${le(16)} x ${le(12)}, ${le(28)} mip levels, format ${String(h, 84, 4)}")
        }
        runCatching { MapTiles.measureFill(terrain) }.getOrNull()?.let { (share, n) ->
            c.log.info("painted fill in the 4K cells: ${"%.3f".format(share)} over $n cells (drawn as BMS draws them)")
        } ?: c.log.info("no 4K cells: the satellite style has the GlobalColorMap alone")
        return false
    }
}
