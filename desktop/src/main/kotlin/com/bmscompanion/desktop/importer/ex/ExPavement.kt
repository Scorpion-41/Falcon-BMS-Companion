package com.bmscompanion.desktop.importer.ex

/**
 * The asphalt, out of BMS's own 3D models (the extractor's `pavement.mjs`).
 *
 * A field's pavement is not in its point data and is not terrain imagery: it is a model, placed once in the field's
 * feature list. Osan's is one object called "RKSO Taxiways" and nearly every field names its own the same way. It
 * carries the aprons, the dispersals and the turnarounds joining the runway ends — none of which any taxi route
 * describes. [ExBml] reads those models; this places each model by its feature, keeps the triangles lying flat on the
 * ground, and turns the union of them into outlines the app fills — which is why the edges come out straight and the
 * corners square: they are BMS's own.
 */
object ExPavement {
    /** How fine the grid the triangles are laid on is. Three feet is under a pixel on any chart of a whole airfield. */
    private const val GRID_FT = 3.0
    /** How far a simplified outline may move from the traced edge. A stripe's width; it takes the staircase off. */
    private const val SIMPLIFY_FT = 9.0
    /** Smaller than this and it is a fleck — a kerb, a sliver between two triangles — rather than a piece of ground. */
    private const val MIN_RING_SQFT = 2500.0
    /** How close a piece of pavement must come to the airfield to be counted as part of it. */
    private const val ANCHOR_FT = 500.0

    /**
     * How far the triangle areas may exceed the ground they actually cover. A real surface tiles: it covers each patch
     * of ground once, so the sum of its triangle areas is within a few per cent of the area of their union (Osan 1.00).
     * A model read the wrong way makes triangles out of vertices that are not neighbours, and those overlap wildly —
     * Gunsan's reads at 1.68 — so a field whose pavement cannot be trusted falls back to its taxi network instead.
     */
    private const val MAX_PILE_UP = 1.25
    /** A loose cap on how many triangles may span the field: a backstop (Anshan is 0.8% and correct, Osan 0.1%). */
    private const val MAX_HUGE_SHARE = 0.05
    private const val HUGE_EDGE_FT = 1500.0

    /** What the models opened in a run turned out to be (`stats`). */
    class Stats { var models = 0; var read = 0; var unreadable = 0; var withGround = 0; var doesNotTile = 0 }

    /** Whether a model's ground triangles tile the ground rather than piling up on it, measured on a coarse grid. */
    private fun tiles(tris: FloatArray): Boolean {
        var sum = 0.0; var huge = 0; var n = 0
        var lo = Double.POSITIVE_INFINITY; var hi = Double.NEGATIVE_INFINITY; var lz = Double.POSITIVE_INFINITY; var hz = Double.NEGATIVE_INFINITY
        var i = 0
        while (i + 5 < tris.size) {
            val ax = tris[i].toDouble(); val az = tris[i + 1].toDouble(); val bx = tris[i + 2].toDouble(); val bz = tris[i + 3].toDouble()
            val cx = tris[i + 4].toDouble(); val cz = tris[i + 5].toDouble()
            n++
            sum += Math.abs((bx - ax) * (cz - az) - (cx - ax) * (bz - az)) / 2
            val l = ExAirfieldMath.max3(Js.hypot(bx - ax, bz - az), Js.hypot(cx - bx, cz - bz), Js.hypot(ax - cx, az - cz))
            if (l > HUGE_EDGE_FT) huge++
            if (ax < lo) lo = ax; if (ax > hi) hi = ax
            if (az < lz) lz = az; if (az > hz) hz = az
            i += 6
        }
        if (n == 0) return false
        if (huge.toDouble() / n > MAX_HUGE_SHARE) return false

        val g = 8.0
        val w = minOf(3000.0, Math.ceil((hi - lo) / g) + 2).toInt()
        val h = minOf(3000.0, Math.ceil((hz - lz) / g) + 2).toInt()
        if (w < 2 || h < 2) return true
        val mask = ByteArray(w * h)
        val px = DoubleArray(3); val py = DoubleArray(3)
        val xs = DoubleArray(3)
        i = 0
        while (i + 5 < tris.size) {
            px[0] = (tris[i] - lo) / g; px[1] = (tris[i + 2] - lo) / g; px[2] = (tris[i + 4] - lo) / g
            py[0] = (tris[i + 1] - lz) / g; py[1] = (tris[i + 3] - lz) / g; py[2] = (tris[i + 5] - lz) / g
            i += 6
            val y0 = Math.max(0.0, Math.floor(ExAirfieldMath.min3(py[0], py[1], py[2])))
            val y1 = Math.min((h - 1).toDouble(), Math.ceil(ExAirfieldMath.max3(py[0], py[1], py[2])))
            if (y0.isNaN() || y1.isNaN()) continue
            var y = y0
            while (y <= y1) {
                var nx = 0
                for (e in 0 until 3) {
                    val j = (e + 1) % 3
                    if ((py[e] <= y && py[j] > y) || (py[j] <= y && py[e] > y)) xs[nx++] = px[e] + ((y - py[e]) / (py[j] - py[e])) * (px[j] - px[e])
                }
                if (nx >= 2) {
                    java.util.Arrays.sort(xs, 0, nx)
                    val xa = Math.max(0.0, Js.round(xs[0])); val xb = Math.min((w - 1).toDouble(), Js.round(xs[nx - 1]))
                    var x = xa
                    val row = y.toInt() * w
                    while (x <= xb) { mask[row + x.toInt()] = 1; x++ }
                }
                y++
            }
        }
        var cells = 0L
        for (b in mask) cells += b
        val union = cells * g * g
        return union > 0 && sum / union <= MAX_PILE_UP
    }

    /** `modelGround(th, graphicsIdx)`: the ground triangles of one model, in its own feet: six floats per triangle, east and north. */
    fun modelGround(th: ExTheater, graphicsIdx: Double, cache: ExAirfieldCaches): FloatArray? {
        val bms = th.bms
        val bases = listOf(Js.join(th.data3dDir, "Models"), Js.join(th.objectDir, "Models"), Js.join(bms.data, "TerrData/Objects/Models"))
        var file: String? = null
        for (base in bases) {
            val dir = bms.findFileCI(base, Js.str(graphicsIdx)) ?: continue
            file = bms.findFileCI(dir, "Model_0.bml") ?: bms.findFileCI(dir, "Model_1.bml") ?: bms.findFileCI(dir, "Model_2.bml") ?: continue
            break
        }
        if (file == null) return null
        // keyed by the model file, not the graphics number: a theater's own 3D folder may hold another model under the
        // same number (pavement.mjs, after 1.4.4)
        val key = file.lowercase()
        if (cache.ground.containsKey(key)) return cache.ground[key]
        var out: FloatArray? = null
        val st = cache.pavement
        st.models++
        val got = ExBml.groundTriangles(file)
        if (got == null) st.unreadable++
        else {
            st.read++
            if (got.isEmpty()) out = null
            else if (!tiles(got)) { st.doesNotTile++; out = null }
            else { st.withGround++; out = got }
        }
        // A field's own pavement model is used once and never again, so only the small shared ones are worth keeping.
        if (out == null || out.size < 20000) cache.keepGround(key, out)
        return out
    }

    private fun rad(d: Double) = (d * Math.PI) / 180

    /**
     * `fieldTriangles(th, db, fed, heading)`: every paved triangle placed at a field, in the field's own feet (six
     * numbers per triangle). A model is placed by rotating its (x, z) by minus the feature's heading and adding the
     * feature's offset; the field's own heading is then taken out the same way its points are.
     */
    fun fieldTriangles(th: ExTheater, db: ExDb, fed: Collection<ExRec>, heading: Double, cache: ExAirfieldCaches): DoubleArray {
        val oc = StrictMath.cos(rad(heading))
        val os = StrictMath.sin(rad(heading))
        var out = DoubleArray(4096)
        var o = 0
        for (f in fed) {
            val ct = db.ct[f.n("FeatureCtIdx")] ?: continue
            val tris = modelGround(th, ct.n("GraphicsNormal"), cache) ?: continue
            val fe = ExAirfieldMath.num(f["OffsetX"]) ?: 0.0
            val fn = ExAirfieldMath.num(f["OffsetY"]) ?: 0.0
            val t = rad(-(ExAirfieldMath.num(f["Heading"]) ?: 0.0))
            val c = StrictMath.cos(t)
            val s = StrictMath.sin(t)
            if (o + tris.size > out.size) out = out.copyOf(maxOf(out.size * 2, o + tris.size))
            var i = 0
            while (i + 1 < tris.size) {
                val x = tris[i].toDouble(); val z = tris[i + 1].toDouble()
                var e = fe + (x * c - z * s)
                var n = fn + (x * s + z * c)
                if (Js.truthy(heading)) {
                    val e2 = e * oc + n * os
                    n = -e * os + n * oc
                    e = e2
                }
                out[o++] = e; out[o++] = n
                i += 2
            }
        }
        return out.copyOf(o)
    }

    /**
     * `pavementShapes(tris, bounds, anchors)`: the paved surface of one field as outlines, in feet, clipped to [bounds]
     * (e0, e1, n0, n1). [anchors] is a flat list of east,north pairs that are certainly the airfield — its taxi network
     * and the corners of its runways; a piece of pavement that reaches none of them is a road passing by or a
     * neighbour's yard, and is left off. The rings (flat east,north lists, whole feet) are filled even-odd; null when
     * there is nothing.
     */
    fun pavementShapes(tris: DoubleArray, bounds: DoubleArray, anchors: DoubleArray): List<DoubleArray>? {
        val e0 = bounds[0]; val e1 = bounds[1]; val n0 = bounds[2]; val n1 = bounds[3]
        val spanE = e1 - e0; val spanN = n1 - n0
        if (tris.size < 6 || !(spanE > 0) || !(spanN > 0)) return null
        val wd = Math.ceil(spanE / GRID_FT); val hd = Math.ceil(spanN / GRID_FT)
        if (wd * hd > 40e6) return null
        val w = wd.toInt(); val h = hd.toInt()

        val mask = ByteArray(w * h)
        var painted = 0
        val xs = DoubleArray(3)
        var i = 0
        while (i + 5 < tris.size) {
            val ax = (tris[i] - e0) / GRID_FT; val ay = (n1 - tris[i + 1]) / GRID_FT
            val bx = (tris[i + 2] - e0) / GRID_FT; val by = (n1 - tris[i + 3]) / GRID_FT
            val cx = (tris[i + 4] - e0) / GRID_FT; val cy = (n1 - tris[i + 5]) / GRID_FT
            i += 6
            val y0 = Math.max(0.0, Math.floor(ExAirfieldMath.min3(ay, by, cy)))
            val y1 = Math.min((h - 1).toDouble(), Math.ceil(ExAirfieldMath.max3(ay, by, cy)))
            if (y0.isNaN() || y1.isNaN() || y1 < y0) continue
            var y = y0
            while (y <= y1) {
                var nx = edge(xs, 0, y, ax, ay, bx, by)
                nx = edge(xs, nx, y, bx, by, cx, cy)
                nx = edge(xs, nx, y, cx, cy, ax, ay)
                if (nx >= 2) {
                    java.util.Arrays.sort(xs, 0, nx)
                    val xa = Math.max(0.0, Js.round(xs[0]))
                    val xb = Math.min((w - 1).toDouble(), Js.round(xs[nx - 1]))
                    var x = xa
                    val row = y.toInt() * w
                    while (x <= xb) { mask[row + x.toInt()] = 1; x++ }
                    painted++
                }
                y++
            }
        }
        if (painted == 0) return null

        val rings = ArrayList<DoubleArray>()
        for (ring in ExOutline.outlineRings(mask, w, h)) {
            if (Math.abs(ExOutline.ringArea(ring)) * GRID_FT * GRID_FT < MIN_RING_SQFT) continue
            val simple = ExOutline.simplifyRing(ring, SIMPLIFY_FT / GRID_FT)
            if (simple.size < 8) continue
            val out = DoubleArray(simple.size)
            var k = 0
            while (k < simple.size) {
                out[k] = Js.round(e0 + simple[k] * GRID_FT)
                out[k + 1] = Js.round(n1 - simple[k + 1] * GRID_FT)
                k += 2
            }
            rings += out
        }
        if (rings.isEmpty()) return null
        return nearTheAirfield(rings, anchors)
    }

    /** Where an edge crosses row [y], put in [xs] at [nx]; answers the new count. */
    private fun edge(xs: DoubleArray, nx: Int, y: Double, px: Double, py: Double, qx: Double, qy: Double): Int {
        if ((py <= y && qy > y) || (qy <= y && py > y)) { xs[nx] = px + ((y - py) / (qy - py)) * (qx - px); return nx + 1 }
        return nx
    }

    /**
     * Throws away the pieces of pavement that do not reach the airfield: an outline counts if any of its corners comes
     * within [ANCHOR_FT] of a taxi point or a runway corner, or if it lies inside one that does — a hole in an apron
     * belongs to the apron.
     */
    private fun nearTheAirfield(rings: List<DoubleArray>, anchors: DoubleArray): List<DoubleArray> {
        if (anchors.isEmpty()) return rings
        val lim = ANCHOR_FT * ANCHOR_FT
        val keep = java.util.IdentityHashMap<DoubleArray, Boolean>()
        val boxes = ArrayList<DoubleArray>()
        for (r in rings) {
            var near = false
            var i = 0
            while (i + 1 < r.size && !near) {
                var a = 0
                while (a + 1 < anchors.size) {
                    val de = r[i] - anchors[a]; val dn = r[i + 1] - anchors[a + 1]
                    if (de * de + dn * dn <= lim) { near = true; break }
                    a += 2
                }
                i += 2
            }
            if (near) { keep[r] = true; boxes += bbox(r) }
        }
        for (r in rings) {
            if (keep.containsKey(r)) continue
            val b = bbox(r)
            if (boxes.any { k -> b[0] >= k[0] && b[1] <= k[1] && b[2] >= k[2] && b[3] <= k[3] }) keep[r] = true
        }
        return rings.filter { keep.containsKey(it) }
    }

    private fun bbox(r: DoubleArray): DoubleArray {
        var e0 = Double.POSITIVE_INFINITY; var e1 = Double.NEGATIVE_INFINITY; var n0 = Double.POSITIVE_INFINITY; var n1 = Double.NEGATIVE_INFINITY
        var i = 0
        while (i + 1 < r.size) {
            if (r[i] < e0) e0 = r[i]
            if (r[i] > e1) e1 = r[i]
            if (r[i + 1] < n0) n0 = r[i + 1]
            if (r[i + 1] > n1) n1 = r[i + 1]
            i += 2
        }
        return doubleArrayOf(e0, e1, n0, n1)
    }
}
