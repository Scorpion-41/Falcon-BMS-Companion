package com.bmscompanion.desktop.importer.ex

/**
 * The small pieces of JavaScript the ground charts' port leans on: `num()` (util.mjs), `Math.min`/`Math.max` over a
 * few values (NaN wins, as in JS), and the caches the extractor keeps at module level.
 */
object ExAirfieldMath {
    /** util.mjs `num(v)`: null for a missing or empty value, else `Number(v)` (NaN for text that is not a number). */
    fun num(v: String?): Double? = if (v == null || v == "") null else Js.number(v)

    fun min3(a: Double, b: Double, c: Double): Double = Math.min(Math.min(a, b), c)
    fun max3(a: Double, b: Double, c: Double): Double = Math.max(Math.max(a, b), c)
    fun minOf(l: List<Double>): Double = l.fold(Double.POSITIVE_INFINITY) { a, b -> Math.min(a, b) }
    fun maxOf(l: List<Double>): Double = l.fold(Double.NEGATIVE_INFINITY) { a, b -> Math.max(a, b) }
}

/**
 * What the extractor's modules keep between fields, and between theaters in one run (`known` in pavement.mjs and
 * footprint.mjs, `stats`, `groundStats`). An import makes one per theater; the parity check shares one across the
 * theaters in theater.lst order, as main.mjs does, because pavement.mjs keys its cache by graphics number alone (a
 * later theater whose 3D folder holds another model under the same number gets the first one's).
 *
 * Bounded: [ground] keeps only the small shared models (as the extractor does), up to [MAX_GROUND_FLOATS] floats in all.
 */
class ExAirfieldCaches {
    val ground = HashMap<String, FloatArray?>()
    private var groundFloats = 0L
    val footprints = HashMap<String, ExFootprint.Footprint?>()
    val pavement = ExPavement.Stats()
    var towers = 0; var towerModel = 0; var towerBox = 0; var towerKind = 0
    var cables = 0; var cableFields = 0; var strayCables = 0

    internal fun keepGround(key: String, v: FloatArray?) {
        val n = v?.size ?: 0
        if (groundFloats + n > MAX_GROUND_FLOATS) return
        groundFloats += n
        ground[key] = v
    }

    companion object {
        const val MAX_GROUND_FLOATS = 16_000_000L
    }
}
