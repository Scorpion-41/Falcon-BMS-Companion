package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** A point of the theater grid: [x] north feet, [y] east feet. */
data class ExPt(val x: Double, val y: Double)

/** (lat°, lon°) → the theater grid */
typealias ExProjector = (Double, Double) -> ExPt

/**
 * `NewTerrain/Theater.txt` as `readTheaterTxt` reads it (`projection.mjs`), after [ExProjection.centred]. A number
 * the file does not have is null where the extractor's is null or undefined, and NaN where it is NaN (`parseFloat` of
 * nothing numeric).
 */
data class ExTheaterTxt(
    val dir: String,
    val name: String?,
    val sizeKm: Double,
    val mapPx: Double,
    val lon0: Double?,
    val k0: Double,
    val x0: Double,
    val y0: Double,
    val lat0: Double,
    val ellps: String?,
    val centerLat: Double?,
    val centerLon: Double?,
    val proj: String,
    /** the string's own lat0/x0/y0 when [ExProjection.centred] replaced them */
    val centredFrom: Triple<Double, Double, Double>? = null,
)

/**
 * Geographic ↔ theater coordinates for BMS "new terrain" theaters (`projection.mjs`).
 * Each theater's NewTerrain/Theater.txt holds a PROJ string (+proj=tmerc +lon_0 +k +x_0 +y_0, metres, WGS84).
 * Theater feet: x = north, y = east (the campaign grid), 3.27998 ft per metre (1024 km = 3,358,700 ft).
 * This is what the maps, towns and ground charts are laid on. The latitude and longitude BMS itself gives (its ACMI
 * recordings, its AIPs) are another grid over the same terrain's size and centre and its heightmap's length — see
 * [theaterProjection] and the app's WdpCoords.coordData (docs/WDP-PORT.md, D26).
 */
object ExProjection {
    const val FT_PER_M = 3.27998

    private fun projNum(proj: String, k: String): Double? =
        Regex("\\+$k=([-+0-9.eE]+)").find(proj)?.let { Js.parseFloat(it.groupValues[1]) }

    /** `readTheaterTxt(terrainDir)`: null without the file or when it is not a transverse Mercator. */
    fun readTheaterTxt(bms: ExBms, terrainDir: String): ExTheaterTxt? {
        val nt = bms.findFileCI(terrainDir, "NewTerrain")
        val f = nt?.let { bms.findFileCI(it, "Theater.txt") } ?: return null
        val kv = HashMap<String, String>()
        val text = runCatching { File(f).readText(Charsets.ISO_8859_1) }.getOrElse { bms.log.warn("projection: $f could not be read"); return null }
        for (line in Js.lines(text)) {
            val i = line.indexOf('=')
            if (i > 0) kv[Js.trim(line.substring(0, i))] = Js.trim(line.substring(i + 1))
        }
        val proj = kv["Projection string"] ?: ""
        if (!proj.contains("+proj=tmerc")) return null
        fun numKey(k: String): Double? { val v = Js.parseFloat(kv[k]); return if (v.isNaN() || v.isInfinite()) null else v }
        val t = ExTheaterTxt(
            dir = nt, name = kv["Theater name"], sizeKm = Js.parseFloat(kv["Theater size in KM"]), mapPx = Js.parseInt(kv["Map size in pixels"]),
            lon0 = projNum(proj, "lon_0"), k0 = projNum(proj, "k") ?: 0.9996, x0 = projNum(proj, "x_0") ?: 0.0, y0 = projNum(proj, "y_0") ?: 0.0,
            lat0 = projNum(proj, "lat_0") ?: 0.0,
            ellps = Regex("\\+ellps=(${Js.NS}+)").find(proj)?.groupValues?.get(1) ?: (if (proj.contains("+datum=WGS84")) "WGS84" else null),
            centerLat = numKey("Center latitude"), centerLon = numKey("Center longitude"), proj = proj,
        )
        return centred(t)
    }

    /**
     * The theater grid counts from its south-west corner, with the terrain's centre (`Center latitude/longitude`) in the
     * middle — BMS's own latitude and longitude are built that way, and every terrain up to 4.38.2 writes a string whose
     * false easting/northing put that centre there to within 10 m (Korea, Balkans, Hellas, Israel, the Falklands). A
     * string that does not (Mideast's community terrain: `+lat_0=29.8 +x_0=0 +y_0=0`, the projection's origin at its
     * middle, which put the centre 3,288 km north of it) gets its false origin worked out from the centre, keeping its
     * meridian and scale; `lat0` is then 0, as the drawing measures northings from the equator. `proj` stays word for word.
     */
    fun centred(t: ExTheaterTxt): ExTheaterTxt {
        if (t.lon0 == null || t.sizeKm.isNaN() || t.sizeKm.isInfinite() || t.centerLat == null || t.centerLon == null) return t
        val half = (t.sizeKm * 1000) / 2
        val at = makeProjector(t.lon0, t.k0, t.x0, t.y0)(t.centerLat, t.centerLon)
        if (t.lat0 == 0.0 && Math.abs(at.x / FT_PER_M - half) < 1000 && Math.abs(at.y / FT_PER_M - half) < 1000) return t
        val bare = makeProjector(t.lon0, t.k0, 0.0, 0.0)(t.centerLat, t.centerLon)
        return t.copy(lat0 = 0.0, x0 = half - bare.y / FT_PER_M, y0 = half - bare.x / FT_PER_M, centredFrom = Triple(t.lat0, t.x0, t.y0))
    }

    /**
     * What goes into index.json for a theater (`theaterProjection`): the figures of the terrain BMS itself flies it on
     * (the definition's `terraindir`, or `Terrdata/korea` when it names none, as for Korea TvT); null when that terrain
     * has no `NewTerrain/Theater.txt` or it is not a transverse Mercator.
     *
     * Two things read them. **The latitude and longitude BMS prints** (its ACMI, its AIPs' "BMS coord") are a grid
     * built from three of these figures, the size, the centre and the heightmap's sample count (`heightmapBytes`, the
     * length of `Heightmaps/HeightMap.raw`): metres are feet / 3.28084, the false origin is the centre's forward
     * projection less half the theater, and the north is one heightmap sample (31.25 m) further up. The app's
     * `WdpCoords.coordData` builds that grid; docs/WDP-PORT.md D26 has the evidence. **The drawing**: easting =
     * y ft / ftPerM - x0 and northing = x ft / ftPerM - y0 on the projection string (makeProjector's the other way
     * round, 3.27998 ft/m) is what the maps, towns and ground charts were laid on, and what the app falls back on for a
     * terrain the grid is not established for (the Falklands' 2,048 km). The proj string is kept word for word, so a
     * reader that meets a parameter it does not know can say so rather than print a wrong position.
     */
    fun theaterProjection(bms: ExBms, terrainDir: String): JsonElement? {
        val t = readTheaterTxt(bms, terrainDir) ?: return null
        if (t.lon0 == null || t.sizeKm.isNaN() || t.sizeKm.isInfinite()) return null
        val hmDir = bms.findFileCI(t.dir, "Heightmaps")
        val hm = hmDir?.let { bms.findFileCI(it, "HeightMap.raw") }
        return ExJson.obj(
            "type" to ExJson.str("tmerc"), "ellps" to ExJson.str(t.ellps), "lat0" to ExJson.num(t.lat0), "lon0" to ExJson.num(t.lon0),
            "k0" to ExJson.num(t.k0), "x0" to ExJson.num(t.x0), "y0" to ExJson.num(t.y0), "ftPerM" to ExJson.num(FT_PER_M),
            "sizeKm" to ExJson.num(t.sizeKm), "centerLat" to ExJson.num(t.centerLat), "centerLon" to ExJson.num(t.centerLon),
            "proj" to ExJson.str(t.proj), "heightmapBytes" to ExJson.num(hm?.let { File(it).length() }),
        )
    }

    // WGS84 Transverse Mercator (Krüger series, 6th order): accurate to well under a metre across a 2000 km theater.
    // The powers and transcendental functions are taken where V8 takes them (fdlibm: StrictMath; asinh/atanh: Js), so
    // the figures are the extractor's to the bit.
    private const val A = 6378137.0
    private const val F = 1 / 298.257223563
    private val N = F / (2 - F)
    private fun p(x: Double, e: Int) = StrictMath.pow(x, e.toDouble())
    private val A_RECT = A / (1 + N) * (1 + N * N / 4 + p(N, 4) / 64 + p(N, 6) / 256)
    private val ALPHA = doubleArrayOf(
        N / 2 - 2 * p(N, 2) / 3 + 5 * p(N, 3) / 16 + 41 * p(N, 4) / 180 - 127 * p(N, 5) / 288 + 7891 * p(N, 6) / 37800,
        13 * p(N, 2) / 48 - 3 * p(N, 3) / 5 + 557 * p(N, 4) / 1440 + 281 * p(N, 5) / 630 - 1983433 * p(N, 6) / 1935360,
        61 * p(N, 3) / 240 - 103 * p(N, 4) / 140 + 15061 * p(N, 5) / 26880 + 167603 * p(N, 6) / 181440,
        49561 * p(N, 4) / 161280 - 179 * p(N, 5) / 168 + 6601661 * p(N, 6) / 7257600,
        34729 * p(N, 5) / 80640 - 3418889 * p(N, 6) / 1995840,
        212378941 * p(N, 6) / 319334400,
    )
    private val E2 = F * (2 - F)
    private val E = Math.sqrt(E2)

    /** `makeProjector(t)`: (lat°, lon°) → {x: north ft, y: east ft} in the theater grid (lat0 is not used: northings from the equator). */
    fun makeProjector(lon0Deg: Double, k0: Double, x0: Double, y0: Double): ExProjector {
        val lon0 = lon0Deg * Math.PI / 180
        return { lat, lon ->
            val phi = lat * Math.PI / 180
            val lam = lon * Math.PI / 180 - lon0
            val tau = StrictMath.tan(phi)
            val sigma = StrictMath.sinh(E * Js.atanh(E * tau / Math.sqrt(1 + tau * tau)))
            val tauP = tau * Math.sqrt(1 + sigma * sigma) - sigma * Math.sqrt(1 + tau * tau)
            val cl = StrictMath.cos(lam)
            val xiP = StrictMath.atan2(tauP, cl)
            val etaP = Js.asinh(StrictMath.sin(lam) / Math.sqrt(tauP * tauP + StrictMath.pow(cl, 2.0)))
            var xi = xiP
            var eta = etaP
            for (j in 1..6) {
                xi += ALPHA[j - 1] * StrictMath.sin(2 * j * xiP) * StrictMath.cosh(2 * j * etaP)
                eta += ALPHA[j - 1] * StrictMath.cos(2 * j * xiP) * StrictMath.sinh(2 * j * etaP)
            }
            val easting = k0 * A_RECT * eta + x0
            val northing = k0 * A_RECT * xi + y0
            ExPt(northing * FT_PER_M, easting * FT_PER_M)
        }
    }

    fun makeProjector(t: ExTheaterTxt): ExProjector? = t.lon0?.let { makeProjector(it, t.k0, t.x0, t.y0) }

    /**
     * The projector for map [id] when its terrain is laid on another georeference than its projection string
     * ([table]: `tools/curated/georef.json`'s object, or a grid the importer fitted; Mideast's is a sinusoidal grid),
     * else null and the caller takes [makeProjector]. Model 'sinusoidal': east metres = R·(lon − lon0)·cos(lat), north
     * metres = R·(lat − lat0), R = 6371008.8 m; then x = x[0]·east + x[1]·north + x[2], y = y[0]·east + y[1]·north + y[2].
     */
    fun georefProjector(table: JsonObject?, id: String): ExProjector? {
        val g = table?.get(id) as? JsonObject ?: return null
        if ((g["type"] as? JsonPrimitive)?.content != "sinusoidal") return null
        fun d(k: String) = (g[k] as? JsonPrimitive)?.doubleOrNull ?: Double.NaN
        fun v(k: String): List<Double>? = runCatching { g[k]!!.jsonArray.map { it.jsonPrimitive.doubleOrNull ?: Double.NaN } }.getOrNull()?.takeIf { it.size >= 3 }
        val lat0 = d("lat0"); val lon0 = d("lon0")
        val x = v("x") ?: return null
        val y = v("y") ?: return null
        val R = 6371008.8
        val rad = Math.PI / 180
        return { lat, lon ->
            val e = R * (lon - lon0) * rad * StrictMath.cos(lat * rad)
            val n = R * (lat - lat0) * rad
            ExPt(x[0] * e + x[1] * n + x[2], y[0] * e + y[1] * n + y[2])
        }
    }
}
