package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement
import java.io.File
import java.io.RandomAccessFile

/**
 * A theater's terrain as the extractor reads it: its size from the sim's `Terrain/Theater.map` (`terrain.mjs`), its
 * height map's file and frame (`heightmap.mjs`, only what the elevations need; the maps are drawn elsewhere), and what
 * Weapon Delivery Planner reads to print latitude and longitude (`wdpterrain.mjs`).
 */
data class ExTerrainInfo(
    /** the terrain's `Terrain` folder */
    val dir: String,
    /** the legacy TERRAIN*.BIL, or Theater.map where there is none: the key main.mjs groups theaters flying one terrain by */
    val bil: String,
    val legacyBil: Boolean,
    val l2: String?,
    val o2: String?,
    /** NCOLS of the .HDR beside the .BIL; null without one */
    val n: Double?,
    val sizeFt: Double,
    val sizeFtY: Double,
)

object ExTerrain {
    private val BIL = Regex("^TERRAIN${Js.DOT}*\\.BIL\\z", RegexOption.IGNORE_CASE)
    private val L2 = Regex("^THEATER${Js.DOT}*${Js.DOT}L2\\z", RegexOption.IGNORE_CASE)
    private val O2 = Regex("^THEATER${Js.DOT}*${Js.DOT}O2\\z", RegexOption.IGNORE_CASE)
    private val NCOLS = Regex("NCOLS${Js.S}+(\\d+)")

    /**
     * `terrainInfo(th)`: the theater's size (feet) from `Terrain/Theater.map` (float feet a post, then posts × 32 across
     * and down). The legacy TERRAIN*.BIL height grid is optional: Korea's Terrain folder no longer carries one (the
     * 4.38.1 and 4.38.2 installs hold only Theater.map/.mea/.l2/.o2), and the size comes from Theater.map. Without it,
     * the Theater.map file keys the terrain (main.mjs groups theaters flying the same terrain by `bil`).
     */
    fun info(th: ExTheater): ExTerrainInfo? {
        val bms = th.bms
        val tdir = bms.findFileCI(th.terrainDir, "Terrain") ?: return null
        val map = bms.findFileCI(tdir, "Theater.map")
        val names = bms.list(tdir) ?: return null
        val bil = names.firstOrNull { BIL.containsMatchIn(it) }
        if (map == null) return null
        val head = ByteArray(12)
        try {
            RandomAccessFile(File(map), "r").use { if (it.length() < 12) { bms.log.warn("terrain: $map is shorter than its header"); return null }; it.readFully(head) }
        } catch (e: Exception) { bms.log.warn("terrain: $map could not be read: ${e.message}"); return null }
        val bb = java.nio.ByteBuffer.wrap(head).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val fpp = bb.getFloat(0).toDouble()
        val w = bb.getInt(4).toLong() and 0xffffffffL
        val h = bb.getInt(8).toLong() and 0xffffffffL
        val hdrFile = bil?.let { Js.join(tdir, it.replace(Regex("BIL\\z", RegexOption.IGNORE_CASE), "HDR")) }
        val n = if (hdrFile != null && bms.exists(hdrFile)) {
            val v = Js.number(NCOLS.find(runCatching { File(hdrFile).readText(Charsets.ISO_8859_1) }.getOrDefault(""))?.groupValues?.get(1) ?: "0")
            if (Js.truthy(v)) v else null
        } else null
        val l2 = names.firstOrNull { L2.containsMatchIn(it) }
        val o2 = names.firstOrNull { O2.containsMatchIn(it) }
        return ExTerrainInfo(
            dir = tdir, bil = if (bil != null) Js.join(tdir, bil) else map, legacyBil = bil != null,
            l2 = l2?.let { Js.join(tdir, it) }, o2 = o2?.let { Js.join(tdir, it) }, n = n,
            sizeFt = Js.round(w * 32 * fpp), sizeFtY = Js.round(h * 32 * fpp),
        )
    }

    // ---------------------------------------------------------------- heightmap.mjs
    //
    // NewTerrain/HeightMaps/HeightMap.raw: N × N int16 heights in feet, row 0 = north.
    //
    // The map's square (MapProjection, every object's position, the campaign grid) counts 3.27998 ft a metre: a 1,024 km
    // theater is 3,358,700 ft. Falcon BMS lays its terrain — HeightMap.raw and the photoreal textures alike, which agree
    // with each other — in metres of 3.28084 ft, sample k's centre k samples from the square's south-west corner (and so
    // the textures' edge half a sample south-west of it). Every reader of the height map or a texture by map position
    // goes through [sampleOf]/[textureOf]; the PC's MapTiles.kt (`Terrain.scale`, `Terrain.halfSample`) is the same
    // formula, so the bundled levels and the PC's deep tiles join.

    /** The share of the terrain's width the map's square covers (3.27998 / 3.28084, whatever the theater's size). */
    const val TERRAIN_SCALE = 3.27998 / 3.28084

    /** `heightmapFile(terrainDir)`: `NewTerrain/HeightMaps/HeightMap.raw` in any case; null where the extractor would throw. */
    fun heightmapFile(bms: ExBms, terrainDir: String): String? {
        val dir = bms.findFileCI(bms.findFileCI(terrainDir, "NewTerrain"), "HeightMaps") ?: return null
        val hit = bms.list(dir)?.firstOrNull { it.equals("heightmap.raw", ignoreCase = true) } ?: return null
        return Js.join(dir, hit)
    }

    /** A place on the height map: [col] from the west, [row] from the north, sample k's centre at k. */
    data class Sample(val col: Double, val row: Double)

    /**
     * A place on the map — [east] and [north] as fractions of the square's side from its west and south edges — as a
     * place among the height map's [n] × [n] samples.
     */
    fun sampleOf(east: Double, north: Double, n: Double) = Sample(col = TERRAIN_SCALE * east * n, row = n - 1 - TERRAIN_SCALE * north * n)

    /** The same place on a photoreal texture covering the whole terrain (GlobalColorMap): `u` from its west, `v` from its north. */
    fun textureOf(east: Double, north: Double, n: Double): Pair<Double, Double> = (TERRAIN_SCALE * east + 0.5 / n) to (1 - TERRAIN_SCALE * north - 0.5 / n)

    /** The samples a side of a terrain's height map (its file is n × n int16); null without one. */
    fun heightmapSamples(bms: ExBms, terrainDir: String): Double? =
        heightmapFile(bms, terrainDir)?.let { Js.round(Math.sqrt(File(it).length() / 2.0)) }

    // ---------------------------------------------------------------- wdpterrain.mjs
    //
    // What Weapon Delivery Planner reads out of a theater's terrain to print latitude and longitude (Falcas's program;
    // the app's port of it is app/.../data/wdp/WdpCoords.kt, and docs/WDP-PORT.md says how it is checked).
    //
    // WDP sets its projection up in fclsMain.InitNewTerrain + InitTransverseMercator from two files in the folder its
    // theater definition names:
    //   - NewTerrain/Heightmaps/HeightMap.raw, of which it reads only the LENGTH (samples a side = sqrt(bytes / 2));
    //   - NewTerrain/Theater.txt, of which it reads three keys, "theater size in km", "center latitude" and "center
    //     longitude" (the projection string's offsets are read too, but then replaced by the forward projection of the
    //     centre, so they never matter).
    // The arithmetic that turns these into the projection is WDP's, and lives in the port, not here.

    /**
     * The folder WDP reads a theater's terrain from: the definition's `terraindir`, or — when it names none — WDP's
     * own default, the old terrain's folder `Terrdata\korea\terrain\`, which has no NewTerrain in it (Korea TvT). BMS
     * itself falls back to `Terrdata\korea` there; WDP does not, and a port keeps WDP's answer.
     */
    fun wdpTerrainDir(th: ExTheater): String = if (th.tdfTerrainDir) th.terrainDir else th.bms.resolveCI(th.bms.data, "Terrdata/korea/terrain")

    // VB's IsNumeric, for the plain decimal numbers Theater.txt holds. Anything fancier ("1,024", "&H400") is left out
    // with a warning rather than guessed at: WDP would read some of those, and a wrong guess is worse than a gap.
    private val NUMERIC = Regex("^${Js.S}*[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?${Js.S}*\\z")

    /** What WDP reads (`wdpTerrain(th)`). */
    data class WdpTerrain(val heightmapBytes: Long?, val theaterTxt: Boolean, val sizeKm: Double?, val centerLat: Double?, val centerLon: Double?) {
        fun toJson(): JsonElement = ExJson.obj(
            "heightmapBytes" to ExJson.num(heightmapBytes), "theaterTxt" to ExJson.bool(theaterTxt),
            "sizeKm" to ExJson.num(sizeKm), "centerLat" to ExJson.num(centerLat), "centerLon" to ExJson.num(centerLon),
        )
    }

    /**
     * The figures, or null when WDP finds neither file. `heightmapBytes` is null when there is no heightmap (WDP then
     * stops before reading Theater.txt at all), `theaterTxt` false when there is no Theater.txt (WDP says so and
     * leaves the projection's centre at zero); a key Theater.txt does not have is null (WDP leaves it at zero).
     */
    fun wdpTerrain(th: ExTheater): WdpTerrain? {
        val bms = th.bms
        val dir = wdpTerrainDir(th)
        val nt = bms.findFileCI(dir, "NewTerrain")
        val hmDir = nt?.let { bms.findFileCI(it, "Heightmaps") }
        val hm = hmDir?.let { bms.findFileCI(it, "HeightMap.raw") }
        val txt = nt?.let { bms.findFileCI(it, "Theater.txt") }
        if (hm == null && txt == null) return null
        var out = WdpTerrain(hm?.let { File(it).length() }, txt != null, null, null, null)
        if (txt == null) return out
        val text = runCatching { File(txt).readText(Charsets.ISO_8859_1) }.getOrElse { bms.log.warn("wdpterrain: $txt could not be read"); return out }
        // InitTransverseMercator: each line split at its FIRST "=", the key compared lower-cased and untrimmed (so
        // "Center latitude = 38" would not match), the value everything after the "=", the last matching line winning
        for (line in text.split(Regex("\r\n|\r|\n"))) {
            val i = line.indexOf('=')
            if (i <= 0) continue
            val key = line.substring(0, i).lowercase()
            val value = line.substring(i + 1)
            val field = when (key) { "theater size in km" -> "sizeKm"; "center latitude" -> "centerLat"; "center longitude" -> "centerLon"; else -> null } ?: continue
            if (!NUMERIC.containsMatchIn(value)) { bms.log.warn("wdpterrain: $txt: \"$line\" is not a plain number; left out"); continue }
            val v = Js.number(Js.trim(value))
            out = when (field) { "sizeKm" -> out.copy(sizeKm = v); "centerLat" -> out.copy(centerLat = v); else -> out.copy(centerLon = v) }
        }
        return out
    }
}
