package com.bmscompanion.desktop.importer.ex

import java.io.File

/**
 * What a building looks like from above, out of its own BMS 3D model (the extractor's `footprint.mjs`).
 *
 * Used for the control towers on a ground chart — a pilot finds his way round a field by them, so they are drawn as
 * the shape they are rather than as a symbol. Three sources, in order:
 *
 *   model   the model's own triangles ([ExBml.modelTriangles]), every one that stands off the ground projected
 *           straight down, and the union of them traced into outlines: the shape a pilot sees from above, exact
 *   box     where the model will not read, the bounding box the model's own `Parent.dat` states
 *           ("Dimensions = radius xmin xmax ymin ymax zmin zmax", x forward, y right, z down): the right size and
 *           heading, a rectangle
 *   kind    neither: the feature kind's representative size (FEATURE_KINDS in [ExAirfields])
 *
 * The model's axes are x right, y up, z forward; Parent.dat's x is the model's z and its y the model's x. A model's
 * reading is only believed when its extent agrees with what Parent.dat states, so a model whose vertices are stored
 * some other way (one lists every vertex inside a unit cube) falls back to the box instead of drawing a speck.
 */
object ExFootprint {
    /** One foot: a control tower is 30 to 300 ft across, so this is a pixel or less at any chart scale. */
    private const val GRID_FT = 1.0
    /** A triangle lower than this all round is lying on the ground — an apron decal, a shadow plane — not the building. */
    private const val RAISED_FT = 0.5
    /** Smaller than this and it is a lamp post or an aerial seen end on. */
    private const val MIN_RING_SQFT = 24.0
    /** The tallest part of a model, which on a control tower is the shaft and the cab: what reaches this share of its height. */
    private const val TOP_SHARE = 0.6

    /** A footprint: rings as flat x,z lists in model feet, the high part's rings, and the height (feet). */
    class Footprint(val src: String, val rings: List<DoubleArray>, val top: List<DoubleArray>, val height: Double)

    private class Box(val x0: Double, val x1: Double, val z0: Double, val z1: Double, val height: Double)
    private class Sil(val rings: List<DoubleArray>, val x0: Double, val x1: Double, val z0: Double, val z1: Double)

    private fun modelDir(th: ExTheater, gfx: Double): String? {
        val bms = th.bms
        for (base in listOf(Js.join(th.data3dDir, "Models"), Js.join(th.objectDir, "Models"), Js.join(bms.data, "TerrData/Objects/Models"))) {
            val dir = bms.findFileCI(base, Js.str(gfx))
            if (dir != null) return dir
        }
        return null
    }

    private val DIMENSIONS = Regex("Dimensions${Js.S}*=${Js.S}*([-0-9.eE+${Js.WS}]+)")

    /** Parent.dat's bounding box, in the model's own axes, or null. */
    private fun parentBox(th: ExTheater, dir: String): Box? {
        val file = th.bms.findFileCI(dir, "Parent.dat") ?: return null
        val text = try { String(File(file).readBytes(), Charsets.ISO_8859_1) } catch (_: Exception) { return null }
        val m = DIMENSIONS.find(text) ?: return null
        val v = Js.splitWs(Js.trim(m.groupValues[1])).map { Js.number(it) }
        if (v.size < 7 || v.any { !it.isFinite() }) return null
        val fx0 = v[1]; val fx1 = v[2]; val ry0 = v[3]; val ry1 = v[4]; val dz0 = v[5]; val dz1 = v[6]
        // forward is the model's z, right its x, down its -y
        return Box(ry0, ry1, fx0, fx1, Js.round(Math.abs(dz1 - dz0)))
    }

    /** How tall the model stands, in its own feet. */
    private fun topOf(tris: FloatArray): Double {
        var top = 0.0
        var i = 1
        while (i < tris.size) {
            val y = tris[i].toDouble()
            if (y.isFinite() && y < 5000 && y > top) top = y
            i += 3
        }
        return top
    }

    /**
     * The outlines of the raised triangles, seen from above: rings of x,z pairs in model feet. With [above], only the
     * triangles that reach that height.
     */
    private fun silhouette(tris: FloatArray, above: Double = 0.0): Sil? {
        var x0 = Double.POSITIVE_INFINITY; var x1 = Double.NEGATIVE_INFINITY; var z0 = Double.POSITIVE_INFINITY; var z1 = Double.NEGATIVE_INFINITY
        val keep = ArrayList<Int>()
        var i = 0
        while (i + 8 < tris.size) {
            val y0 = tris[i + 1].toDouble(); val y1 = tris[i + 4].toDouble(); val y2 = tris[i + 7].toDouble()
            if (Math.abs(y0) < RAISED_FT && Math.abs(y1) < RAISED_FT && Math.abs(y2) < RAISED_FT) { i += 9; continue }
            if (above > 0 && ExAirfieldMath.max3(y0, y1, y2) < above) { i += 9; continue }
            var sane = true
            for (j in 0 until 9) { val t = tris[i + j].toDouble(); if (!t.isFinite() || Math.abs(t) > 5000) sane = false }
            if (!sane) { i += 9; continue }
            keep += i
            for (j in intArrayOf(0, 3, 6)) {
                val x = tris[i + j].toDouble(); val z = tris[i + j + 2].toDouble()
                if (x < x0) x0 = x; if (x > x1) x1 = x
                if (z < z0) z0 = z; if (z > z1) z1 = z
            }
            i += 9
        }
        if (keep.isEmpty()) return null
        val wd = Math.ceil((x1 - x0) / GRID_FT) + 3
        val hd = Math.ceil((z1 - z0) / GRID_FT) + 3
        if (wd * hd > 4e6) return null
        val w = wd.toInt(); val h = hd.toInt()
        val mask = ByteArray(w * h)
        // grid row 0 at the far end (largest z), so the traced rings come back the right way round
        val px = DoubleArray(3); val py = DoubleArray(3); val xs = DoubleArray(3)
        for (k in keep) {
            px[0] = (tris[k] - x0) / GRID_FT + 1; px[1] = (tris[k + 3] - x0) / GRID_FT + 1; px[2] = (tris[k + 6] - x0) / GRID_FT + 1
            py[0] = (z1 - tris[k + 2]) / GRID_FT + 1; py[1] = (z1 - tris[k + 5]) / GRID_FT + 1; py[2] = (z1 - tris[k + 8]) / GRID_FT + 1
            val ya = Math.max(0.0, Math.floor(ExAirfieldMath.min3(py[0], py[1], py[2])))
            val yb = Math.min((h - 1).toDouble(), Math.ceil(ExAirfieldMath.max3(py[0], py[1], py[2])))
            var y = ya
            while (y <= yb) {
                val yc = y + 0.5
                var nx = 0
                for (e in 0 until 3) {
                    val q = (e + 1) % 3
                    if ((py[e] <= yc && py[q] > yc) || (py[q] <= yc && py[e] > yc)) xs[nx++] = px[e] + ((yc - py[e]) / (py[q] - py[e])) * (px[q] - px[e])
                }
                // a wall seen from above is a line: give an edge-on triangle the cell it crosses
                if (nx >= 2) {
                    java.util.Arrays.sort(xs, 0, nx)
                    var x = Math.max(0.0, Math.floor(xs[0]))
                    val xe = Math.min((w - 1).toDouble(), Math.floor(xs[nx - 1]))
                    val row = y.toInt() * w
                    while (x <= xe) { mask[row + x.toInt()] = 1; x++ }
                }
                y++
            }
        }
        val rings = ArrayList<DoubleArray>()
        for (ring in ExOutline.outlineRings(mask, w, h)) {
            if (Math.abs(ExOutline.ringArea(ring)) * GRID_FT * GRID_FT < MIN_RING_SQFT) continue
            val simple = ExOutline.simplifyRing(ring, 0.8 / GRID_FT)
            if (simple.size < 6) continue
            val out = DoubleArray(simple.size)
            var k = 0
            while (k + 1 < simple.size) {
                out[k] = (simple[k] - 1) * GRID_FT + x0
                out[k + 1] = z1 - (simple[k + 1] - 1) * GRID_FT
                k += 2
            }
            rings += out
        }
        return if (rings.isNotEmpty()) Sil(rings, x0, x1, z0, z1) else null
    }

    /**
     * `modelFootprint(th, gfx)`: the footprint of the model in graphics folder [gfx]; null when the model has no folder at
     * all, or neither its model nor its Parent.dat gives one. Kept per folder in [cache].
     */
    fun modelFootprint(th: ExTheater, gfx: Double, cache: ExAirfieldCaches): Footprint? {
        val dir = modelDir(th, gfx) ?: return null
        val key = dir.lowercase()
        if (cache.footprints.containsKey(key)) return cache.footprints[key]
        val box = parentBox(th, dir)
        var out: Footprint? = null
        val file = th.bms.findFileCI(dir, "Model_0.bml") ?: th.bms.findFileCI(dir, "Model_1.bml")
        val tris = file?.let { ExBml.modelTriangles(it) }
        val sil = tris?.let { silhouette(it) }
        if (tris != null && sil != null) {
            // believed only when it is about the size its Parent.dat says the model is
            val agrees = box == null || (
                (sil.x1 - sil.x0) > 0.5 * (box.x1 - box.x0) && (sil.x1 - sil.x0) < 1.6 * (box.x1 - box.x0) + 10 &&
                    (sil.z1 - sil.z0) > 0.5 * (box.z1 - box.z0) && (sil.z1 - sil.z0) < 1.6 * (box.z1 - box.z0) + 10
                )
            if (agrees) {
                val top = topOf(tris)
                // the shaft and the cab: on a tower that stands over a building, the part a pilot looks for
                val high = if (top > 10) silhouette(tris, top * TOP_SHARE) else null
                out = Footprint("model", sil.rings, high?.rings ?: emptyList(), box?.height ?: Js.round(top))
            }
        }
        if (out == null && box != null && box.x1 > box.x0 && box.z1 > box.z0) {
            out = Footprint("box", listOf(doubleArrayOf(box.x0, box.z0, box.x1, box.z0, box.x1, box.z1, box.x0, box.z1)), emptyList(), box.height)
        }
        cache.footprints[key] = out
        return out
    }

    private fun rad(d: Double) = (d * Math.PI) / 180

    /**
     * `placeFootprint(rings, e, n, heading)`: a footprint placed on the field, rotated by the feature's heading and moved
     * to its offset, the way a field's pavement models are placed. Rings come back as flat east,north lists, whole feet.
     */
    fun placeFootprint(rings: List<DoubleArray>, e: Double, n: Double, heading: Double): List<DoubleArray> {
        val t = rad(-heading)
        val c = StrictMath.cos(t); val s = StrictMath.sin(t)
        return rings.map { r ->
            val out = DoubleArray(r.size and 1.inv())
            var i = 0
            while (i + 1 < r.size) {
                out[i] = Js.round(e + r[i] * c - r[i + 1] * s)
                out[i + 1] = Js.round(n + r[i] * s + r[i + 1] * c)
                i += 2
            }
            out
        }
    }
}
