package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportLog
import kotlinx.serialization.json.JsonObject
import java.util.zip.GZIPInputStream

/**
 * How sure the importer is of the frame it lays latitude and longitude on (after 1.4.4), worked out from the theater's
 * own airports against the real ones (OurAirports, public domain: the program's resource `importer/airports.csv.gz`,
 * made by the extractor's airportpack.mjs), as the extractor's geocheck.mjs checks the bundled theaters:
 *
 * - **verified**: the terrain's own projection (`NewTerrain/Theater.txt`, its false origin taken from the centre where
 *   the string puts it elsewhere: [ExProjection.centred]) puts at least [MIN_FIELDS] matched fields within a median of
 *   [MAX_MEDIAN_KM] — after the matches far from the rest are dropped (a code matched to another airport must not sink it);
 * - else **fitted**: a grid fitted to the matched fields — a sinusoidal, transverse Mercator or Lambert conformal grid
 *   under a free affine map, as `tools/curated/georef.json` holds Mideast's — accepted only when its median error on
 *   fields held out of the fit (leave one out) is within [MAX_MEDIAN_KM]; used for the borders only, the index entry's
 *   `projection` stays the terrain's own (as for Mideast);
 * - else **unverified**: no grid is trusted, and the borders are left out.
 */
object ExGeoref {
    const val MIN_FIELDS = 10
    const val MAX_MEDIAN_KM = 2.0
    private const val FT_PER_KM = 3279.98

    /** A theater field matched to a real airport ([how] "code" or "name"); [km] the distance under the grid judged. */
    class Match(val code: String, val name: String, val x: Double, val y: Double, val lat: Double, val lon: Double, val how: String = "code", val real: String = "") {
        var km = Double.NaN
        var kept = true
        override fun toString() = "$code $name" + (if (how == "name") " = $real (by name)" else "")
    }

    class Decision(
        /** "verified", "fitted" or "unverified" */
        val kind: String,
        /** the grid to lay Natural Earth on; null when unverified */
        val proj: ExProjector?,
        /** what was decided, with its figures, in a sentence */
        val words: String,
        /** a fitted grid as `tools/curated/georef.json` would hold it (its type, centre and affine terms) */
        val grid: JsonObject?,
        val matches: List<Match>,
        /** the box the borders are read from */
        val box: LonLatBox?,
    )

    // ------------------------------------------------------------------ the real airports

    /** An airport of the pack: [type] L large, M medium, S small, W seaplane base. */
    class RealAirport(val lat: Double, val lon: Double, val type: Char, val codes: List<String>, val name: String, val town: String, val keywords: String) {
        val nameTokens by lazy { tokens(name) }
        val otherTokens by lazy { tokens("$town $keywords") }
    }

    /** Every airport of the program's pack (about 49,000), or null when the resource cannot be read. */
    fun realAirports(): List<RealAirport>? = try {
        val s = ExGeoref::class.java.getResourceAsStream("/importer/airports.csv.gz") ?: return null
        val out = ArrayList<RealAirport>(50_000)
        GZIPInputStream(s, 1 shl 16).bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                val f = line.split(',', limit = 5)
                if (f.size < 5) continue
                val lat = f[0].toDoubleOrNull() ?: continue
                val lon = f[1].toDoubleOrNull() ?: continue
                val names = f[4].split('|')
                out += RealAirport(lat, lon, f[2].firstOrNull() ?: 'S', f[3].split(' ').filter { it.isNotEmpty() }, names[0], names.getOrElse(1) { "" }, names.getOrElse(2) { "" })
            }
        }
        out
    } catch (_: Exception) { null }

    private val CODE = Regex("^[A-Z0-9]{4}$")

    /** Words that say what a field is, not which one (dropped before names are compared). */
    private val GENERIC = setOf(
        "airport", "airports", "airbase", "airfield", "airstrip", "air", "base", "ab", "afb", "aab", "aaf", "ab", "field", "strip",
        "highway", "hwy", "intl", "international", "int", "national", "regional", "municipal", "military", "army", "navy", "naval",
        "station", "nas", "raf", "force", "airforce", "the", "of", "al", "el", "de", "la", "le", "di", "do", "da", "domestic", "civil",
        "airpark", "aerodrome", "aeroport", "aeropuerto", "aeroporto", "heliport", "landing", "zone", "lz", "and", "royal", "sabre", "ii",
    )

    /** A name's distinguishing words: accents taken off, lower case, generic words out. */
    fun tokens(s: String): List<String> =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
            .split(Regex("[^a-z0-9]+")).filter { it.length >= 2 && it !in GENERIC }.distinct()

    /** Two words the same, or one the other's start where both have five letters or more (Agrinio, Agrinion). */
    private fun same(a: String, b: String) = a == b || (a.length >= 5 && b.length >= 5 && (a.startsWith(b) || b.startsWith(a)))
    private fun within(t: List<String>, of: List<String>) = t.isNotEmpty() && t.all { w -> of.any { same(w, it) } }

    /**
     * The theater's fields matched to real airports: by an ICAO-like code (four letters or digits) where the field has
     * one, else by name among the real airports within the terrain's square and 150 km round it (centred at [t]'s
     * centre): every distinguishing word of the field's name in the airport's name (else its town or keywords), the
     * airport the only one that fits — or the only large or medium one, or several within 5 km of each other.
     */
    fun matches(airports: List<ExAirport>, real: List<RealAirport>, t: ExTheaterTxt?, sizeKm: Double): List<Match> {
        val byCode = HashMap<String, RealAirport>()
        for (r in real) for (c in r.codes) byCode.putIfAbsent(c, r)
        val near: List<RealAirport> = if (t?.centerLat == null || t.centerLon == null || sizeKm.isNaN() || sizeKm <= 0) emptyList() else {
            val dLat = (sizeKm / 2 + 150) / 111.0
            val worst = Math.min(85.0, Math.abs(t.centerLat) + dLat)
            val dLon = dLat / Math.cos(worst * Math.PI / 180)
            real.filter { Math.abs(it.lat - t.centerLat) <= dLat && Math.abs(((it.lon - t.centerLon + 540) % 360) - 180) <= dLon }
        }
        val out = ArrayList<Match>()
        val used = HashSet<RealAirport>()
        for (a in airports) {
            if (a.x.isNaN() || a.y.isNaN()) continue
            val code = a.icao?.trim()?.uppercase()?.takeIf { CODE.matches(it) }
            val r = code?.let { byCode[it] }
            if (r != null) { out += Match(code, a.name, a.x, a.y, r.lat, r.lon); used += r }
        }
        val coded = out.map { it.name }.toSet()
        for (a in airports) {
            if (a.x.isNaN() || a.y.isNaN() || a.name in coded) continue
            val tk = tokens(a.name)
            if (tk.isEmpty()) continue
            fun pick(c: List<RealAirport>): RealAirport? {
                if (c.isEmpty()) return null
                if (c.size == 1) return c[0]
                val big = c.filter { it.type == 'L' || it.type == 'M' }
                if (big.size == 1) return big[0]
                val f = c[0]
                return if (c.all { kmBetween(it, f) <= 5 }) (big.firstOrNull() ?: f) else null
            }
            val r = pick(near.filter { it !in used && within(tk, it.nameTokens) })
                ?: pick(near.filter { it !in used && within(tk, it.nameTokens + it.otherTokens) })
                ?: continue
            used += r
            out += Match(r.codes.firstOrNull() ?: "----", a.name, a.x, a.y, r.lat, r.lon, "name", r.name)
        }
        return out
    }

    private fun kmBetween(a: RealAirport, b: RealAirport): Double {
        val dy = (a.lat - b.lat) * 111.2
        val dx = (a.lon - b.lon) * 111.2 * Math.cos((a.lat + b.lat) / 2 * Math.PI / 180)
        return Math.hypot(dx, dy)
    }

    // ------------------------------------------------------------------ the decision

    /**
     * Decides for a terrain whose `Theater.txt` reads as [t] (null without one), [sizeKm] across, from [all] the
     * matched fields. Logs every match (code, distance) as detail lines and the decision with its figures.
     */
    fun decide(t: ExTheaterTxt?, sizeKm: Double, all: List<Match>, log: ImportLog?): Decision {
        val centre: Pair<Double, Double>? = if (t?.centerLat != null && t.centerLon != null) t.centerLat to t.centerLon
            else if (all.isNotEmpty()) median(all.map { it.lat }) to median(all.map { it.lon }) else null
        val box = centre?.takeIf { !sizeKm.isNaN() && sizeKm > 0 }?.let { LonLatBox.around(it.first, it.second, sizeKm) }
        // a code matched to an airport on another continent is no evidence either way
        val matches = all.filter { m -> box == null || box.intersects(m.lon, m.lat, m.lon, m.lat) }
        log?.info("georef: ${all.size} of the theater's fields matched to a real airport (${all.count { it.how == "code" }} by code, ${all.count { it.how == "name" }} by name)${if (matches.size < all.size) ", ${all.size - matches.size} of them far outside the theater and left out" else ""}")

        // 1. the terrain's own projection
        val own = t?.let { ExProjection.makeProjector(it) }
        if (own != null && matches.isNotEmpty()) {
            for (m in matches) { val p = own(m.lat, m.lon); m.km = Js.hypot(p.x - m.x, p.y - m.y) / FT_PER_KM }
            val kept = dropFar(matches)
            val med = median(kept.map { it.km })
            log?.info("georef: the terrain's own projection: ${kept.size} fields kept of ${matches.size}, median ${f2(med)} km, 80 % within ${f2(quantile(kept.map { it.km }, 0.8))} km")
            for (m in matches.sortedBy { it.km }) log?.detail("$m: ${f2(m.km)} km${if (!m.kept) " (left out: far from the rest)" else ""}")
            if (kept.size >= MIN_FIELDS && kept.size * 2 >= matches.size && med <= MAX_MEDIAN_KM) {
                val w = "verified: the terrain's own projection puts ${kept.size} real airports a median ${f2(med)} km from the theater's fields"
                log?.info("georef: $w")
                return Decision("verified", own, w, null, matches, box)
            }
        } else if (own == null) log?.warn("georef: no projection in NewTerrain/Theater.txt to check")

        // 2. a fitted grid
        val fits = if (centre == null) emptyList() else MODELS.mapNotNull { model -> fit(model, centre, matches)?.also { f ->
            log?.info("georef: fitted ${model.name}: ${f.inliers.size} of ${matches.size} fields, median ${f2(f.medianKm)} km in the fit, ${f2(f.looMedianKm)} km held out, worst held out ${f2(f.looWorstKm)} km")
        } }
        val best = fits.filter { it.inliers.size >= MIN_FIELDS && it.inliers.size * 2 >= matches.size && it.looMedianKm <= MAX_MEDIAN_KM }.minByOrNull { it.looMedianKm }
        if (best != null) {
            for (m in matches) { val p = best.proj(m.lat, m.lon); m.km = Js.hypot(p.x - m.x, p.y - m.y) / FT_PER_KM; m.kept = m in best.inliers }
            for (m in matches.sortedBy { it.km }) log?.detail("$m: ${f2(m.km)} km under the fitted ${best.model.name} grid${if (!m.kept) " (left out of the fit)" else ""}")
            log?.info("georef: fitted grid ${ExJson.stringify(best.grid)}")
            val w = "fitted: a ${best.model.name} grid fitted to ${best.inliers.size} real airports, median ${f2(best.looMedianKm)} km on fields held out of the fit (the terrain's own projection did not fit them)"
            log?.info("georef: $w")
            return Decision("fitted", best.proj, w, best.grid, matches, box)
        }
        val w = when {
            own == null && matches.isEmpty() -> "unverified: no projection and no field matched to a real airport"
            matches.isEmpty() -> "unverified: no field of the theater could be matched to a real airport by its code"
            matches.size < MIN_FIELDS -> "unverified: only ${matches.size} fields matched to a real airport (at least $MIN_FIELDS needed)"
            else -> "unverified: neither the terrain's projection nor a fitted grid puts the matched airports within $MAX_MEDIAN_KM km" +
                (fits.minByOrNull { it.looMedianKm }?.let { " (best fit: ${it.model.name}, ${f2(it.looMedianKm)} km held out)" } ?: "")
        }
        log?.warn("georef: $w; the borders, provinces and country and region names are left out, the towns kept")
        return Decision("unverified", null, w, null, matches, box)
    }

    /** Leaves out (marks [Match.kept] false) the matches far from the others' distance; answers the kept ones. */
    private fun dropFar(ms: List<Match>): List<Match> {
        val med = median(ms.map { it.km })
        val mad = median(ms.map { Math.abs(it.km - med) }) * 1.4826
        val limit = med + Math.max(3 * mad, 2.0)
        for (m in ms) m.kept = m.km <= limit
        return ms.filter { it.kept }
    }

    // ------------------------------------------------------------------ fitted grids

    /** A base grid in metres (east, north) about a centre; the fit lays an affine map over it. */
    private class Model(val name: String, val make: (lat0: Double, lon0: Double) -> ((Double, Double) -> DoubleArray)?)

    private val R = 6371008.8
    private val RAD = Math.PI / 180

    private val MODELS = listOf(
        // as tools/curated/georef.json's Mideast: east = R·(lon − lon0)·cos(lat), north = R·(lat − lat0)
        Model("sinusoidal") { lat0, lon0 -> { lat, lon -> doubleArrayOf(R * (lon - lon0) * RAD * StrictMath.cos(lat * RAD), R * (lat - lat0) * RAD) } },
        Model("transverse Mercator") { _, lon0 ->
            val p = ExProjection.makeProjector(lon0, 1.0, 0.0, 0.0)
            ({ lat, lon -> val q = p(lat, lon); doubleArrayOf(q.y / ExProjection.FT_PER_M, q.x / ExProjection.FT_PER_M) })
        },
        // spherical Lambert conformal conic, tangent at the centre's latitude (none near the equator)
        Model("Lambert conformal") { lat0, lon0 ->
            if (Math.abs(lat0) < 5) null else {
                val phi0 = lat0 * RAD
                val n = Math.sin(phi0)
                val f = Math.cos(phi0) * Math.pow(Math.tan(Math.PI / 4 + phi0 / 2), n) / n
                val rho0 = R * f / Math.pow(Math.tan(Math.PI / 4 + phi0 / 2), n)
                ({ lat, lon ->
                    val rho = R * f / Math.pow(Math.tan(Math.PI / 4 + lat * RAD / 2), n)
                    val th = n * (lon - lon0) * RAD
                    doubleArrayOf(rho * Math.sin(th), rho0 - rho * Math.cos(th))
                })
            }
        },
    )

    private class Fit(
        val model: Model, val proj: ExProjector, val grid: JsonObject, val inliers: List<Match>,
        val medianKm: Double, val looMedianKm: Double, val looWorstKm: Double,
    )

    /** x = a·(u, v, 1), y = b·(u, v, 1) by least squares; null when the points do not span a plane. */
    private fun affine(u: DoubleArray, v: DoubleArray, x: DoubleArray, y: DoubleArray, idx: List<Int>): Pair<DoubleArray, DoubleArray>? {
        if (idx.size < 3) return null
        var mu = 0.0; var mv = 0.0; var mx = 0.0; var my = 0.0
        for (i in idx) { mu += u[i]; mv += v[i]; mx += x[i]; my += y[i] }
        val n = idx.size.toDouble(); mu /= n; mv /= n; mx /= n; my /= n
        var suu = 0.0; var suv = 0.0; var svv = 0.0; var sux = 0.0; var svx = 0.0; var suy = 0.0; var svy = 0.0
        for (i in idx) {
            val du = u[i] - mu; val dv = v[i] - mv; val dx = x[i] - mx; val dy = y[i] - my
            suu += du * du; suv += du * dv; svv += dv * dv; sux += du * dx; svx += dv * dx; suy += du * dy; svy += dv * dy
        }
        val det = suu * svv - suv * suv
        if (Math.abs(det) <= 1e-9 * suu * svv || det == 0.0) return null
        val a0 = (sux * svv - svx * suv) / det; val a1 = (svx * suu - sux * suv) / det
        val b0 = (suy * svv - svy * suv) / det; val b1 = (svy * suu - suy * suv) / det
        return doubleArrayOf(a0, a1, mx - a0 * mu - a1 * mv) to doubleArrayOf(b0, b1, my - b0 * mu - b1 * mv)
    }

    private fun residuals(u: DoubleArray, v: DoubleArray, x: DoubleArray, y: DoubleArray, ab: Pair<DoubleArray, DoubleArray>): DoubleArray {
        val (a, b) = ab
        return DoubleArray(u.size) { i -> Js.hypot(a[0] * u[i] + a[1] * v[i] + a[2] - x[i], b[0] * u[i] + b[1] * v[i] + b[2] - y[i]) / FT_PER_KM }
    }

    /**
     * Fits [model] about [centre] to [ms] robustly: trimmed least squares (the 60 % that fit best, refitted until the
     * set holds still), then every field within max(3 km, 3 × that set's median) of the fit, refitted; then each kept
     * field is held out in turn and measured against the fit of the others.
     */
    private fun fit(model: Model, centre: Pair<Double, Double>, ms: List<Match>): Fit? {
        if (ms.size < 4) return null
        val base = model.make(centre.first, centre.second) ?: return null
        val n = ms.size
        val u = DoubleArray(n); val v = DoubleArray(n); val x = DoubleArray(n); val y = DoubleArray(n)
        for ((i, m) in ms.withIndex()) { val q = base(m.lat, m.lon); u[i] = q[0]; v[i] = q[1]; x[i] = m.x; y[i] = m.y }
        if ((u + v).any { it.isNaN() || it.isInfinite() }) return null
        var ab = affine(u, v, x, y, (0 until n).toList()) ?: return null
        val h = Math.max(4, Math.ceil(0.6 * n).toInt())
        var subset: List<Int> = emptyList()
        for (step in 0 until 30) {
            val res = residuals(u, v, x, y, ab)
            val next = (0 until n).sortedBy { res[it] }.take(h).sorted()
            if (next == subset) break
            subset = next
            ab = affine(u, v, x, y, subset) ?: return null
        }
        var inl: List<Int> = subset
        for (step in 0 until 5) {
            val res = residuals(u, v, x, y, ab)
            val limit = Math.max(3.0, 3 * median(inl.map { res[it] }))
            val next = (0 until n).filter { res[it] <= limit }
            if (next.size < 4) return null
            ab = affine(u, v, x, y, next) ?: return null
            if (next == inl) break
            inl = next
        }
        val res = residuals(u, v, x, y, ab)
        val loo = inl.map { i ->
            val o = affine(u, v, x, y, inl.filter { it != i }) ?: return null
            val (a, b) = o
            Js.hypot(a[0] * u[i] + a[1] * v[i] + a[2] - x[i], b[0] * u[i] + b[1] * v[i] + b[2] - y[i]) / FT_PER_KM
        }
        val (a, b) = ab
        val grid = ExJson.obj(
            "type" to ExJson.str(when (model.name) { "sinusoidal" -> "sinusoidal"; "transverse Mercator" -> "tmerc-affine"; else -> "lcc-affine" }),
            "lat0" to ExJson.num(centre.first), "lon0" to ExJson.num(centre.second),
            "x" to ExJson.arr(a.map { ExJson.num(it) }), "y" to ExJson.arr(b.map { ExJson.num(it) }),
            "fields" to ExJson.num(inl.size), "medianKm" to ExJson.num(median(loo)),
        )
        // a sinusoidal grid is projected by the same code as tools/curated/georef.json's
        val proj: ExProjector = if (model.name == "sinusoidal") ExProjection.georefProjector(JsonObject(mapOf("g" to grid)), "g")!!
            else { lat, lon -> val q = base(lat, lon); ExPt(a[0] * q[0] + a[1] * q[1] + a[2], b[0] * q[0] + b[1] * q[1] + b[2]) }
        return Fit(model, proj, grid, inl.map { ms[it] }, median(inl.map { res[it] }), median(loo), loo.maxOrNull() ?: Double.NaN)
    }

    // ------------------------------------------------------------------ small things

    fun median(l: List<Double>): Double = quantile(l, 0.5)

    fun quantile(l: List<Double>, q: Double): Double {
        if (l.isEmpty()) return Double.NaN
        val s = l.sorted()
        if (q == 0.5) return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
        return s[Math.min(s.size - 1, Math.floor(q * s.size).toInt())]
    }

    private fun f2(d: Double) = if (d.isNaN()) "-" else String.format(java.util.Locale.ROOT, "%.2f", d)
}
