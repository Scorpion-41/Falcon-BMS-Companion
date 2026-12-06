package com.bmscompanion.desktop.importer.ex

/**
 * The outline of a filled grid, as closed rings (the extractor's `outline.mjs`).
 *
 * Every side of a filled cell whose neighbour is empty is a piece of the boundary. Collect those pieces, oriented so
 * the filled side is always on the same hand, and chain them end to end: every corner then has as many pieces arriving
 * as leaving, so the chains close of their own accord and a ring can never be left open. Walking the boundary cell by
 * cell instead — the obvious way — gets stuck wherever a shape narrows to a single cell, and closes the ring with a
 * straight line across the field.
 *
 * The extractor keeps the pieces in a JS Map of corner → list; here an open-addressed table of corner → slot, the slots
 * in the order the corners were first met (the Map's order), each with its list of up to four corners it leads to — the
 * same lists, popped from the end as JS pops them, at a fraction of the memory.
 */
object ExOutline {
    /** An int → int table (open addressing, keys ≥ 0), growing as needed. */
    private class IntIndex(cap: Int) {
        private var keys = IntArray(Integer.highestOneBit(maxOf(16, cap) * 2)) { -1 }
        private var vals = IntArray(keys.size)
        private var size = 0
        private fun slot(k: Int): Int {
            val mask = keys.size - 1
            var h = (k * -0x61c88647) ushr 7 and mask
            while (keys[h] != -1 && keys[h] != k) h = (h + 1) and mask
            return h
        }
        fun get(k: Int): Int { val s = slot(k); return if (keys[s] == k) vals[s] else -1 }
        fun put(k: Int, v: Int) {
            if ((size + 1) * 2 > keys.size) grow()
            val s = slot(k)
            if (keys[s] != k) { keys[s] = k; size++ }
            vals[s] = v
        }
        private fun grow() {
            val ok = keys; val ov = vals
            keys = IntArray(ok.size * 2) { -1 }; vals = IntArray(keys.size); size = 0
            for (i in ok.indices) if (ok[i] != -1) put(ok[i], ov[i])
        }
    }

    /**
     * `outlineRings(mask, w, h)`: rings of grid corners (x, y pairs) for the filled parts of [mask], which is [w] x [h]
     * cells of 0 or 1. Outer edges come back one way round and holes the other, so the whole set fills even-odd.
     */
    fun outlineRings(mask: ByteArray, w: Int, h: Int): List<IntArray> {
        fun on(x: Int, y: Int): Boolean = !(x < 0 || y < 0 || x >= w || y >= h) && mask[y * w + x].toInt() != 0
        val w1 = w + 1
        val index = IntIndex(1024)
        var corners = IntArray(1024)       // slot → corner key, in the order first met
        var outs = IntArray(4096)          // slot → up to four corners it leads to
        var outN = IntArray(1024)
        var n = 0
        fun add(x0: Int, y0: Int, x1: Int, y1: Int) {
            val k = y0 * w1 + x0
            var s = index.get(k)
            if (s < 0) {
                if (n == corners.size) { corners = corners.copyOf(n * 2); outN = outN.copyOf(n * 2); outs = outs.copyOf(n * 8) }
                s = n++
                corners[s] = k
                index.put(k, s)
            }
            // no corner of a grid has more than two pieces leaving it; four is room to spare
            if (outN[s] < 4) outs[s * 4 + outN[s]++] = y1 * w1 + x1
        }

        // Filled on the right of travel: top edges run east, right edges south, bottom edges west, left edges north.
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!on(x, y)) continue
                if (!on(x, y - 1)) add(x, y, x + 1, y)
                if (!on(x + 1, y)) add(x + 1, y, x + 1, y + 1)
                if (!on(x, y + 1)) add(x + 1, y + 1, x, y + 1)
                if (!on(x - 1, y)) add(x, y + 1, x, y)
            }
        }

        val rings = ArrayList<IntArray>()
        val guardMax = 4L * w1 * (h + 1)
        var ring = IntArray(64)
        for (s0 in 0 until n) {
            val start = corners[s0]
            while (outN[s0] > 0) {
                var len = 0
                var at = start
                var guard = 0L
                while (guard++ < guardMax) {
                    val s = index.get(at)
                    if (s < 0 || outN[s] == 0) break
                    val to = outs[s * 4 + --outN[s]]
                    if (len + 2 > ring.size) ring = ring.copyOf(ring.size * 2)
                    ring[len++] = at % w1; ring[len++] = at / w1
                    at = to
                    if (at == start) break
                }
                if (len >= 8) rings += ring.copyOf(len)
            }
        }
        return rings
    }

    /** `simplifyRing(pts, tol)`: Douglas-Peucker on a closed ring of points, in the ring's own units. */
    fun simplifyRing(pts: IntArray, tol: Double): IntArray {
        val n = pts.size / 2
        if (n < 4) return pts
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        val stack = ArrayList<IntArray>()
        stack += intArrayOf(0, n - 1)
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeAt(stack.size - 1).let { it[0] to it[1] }
            if (b <= a + 1) continue
            val ax = pts[a * 2].toDouble(); val ay = pts[a * 2 + 1].toDouble()
            val bx = pts[b * 2].toDouble(); val by = pts[b * 2 + 1].toDouble()
            val dx = bx - ax; val dy = by - ay
            val len = Js.hypot(dx, dy).let { if (Js.truthy(it)) it else 1.0 }
            var far = -1; var fd = tol
            for (i in a + 1 until b) {
                val d = Math.abs((pts[i * 2] - ax) * dy - (pts[i * 2 + 1] - ay) * dx) / len
                if (d > fd) { fd = d; far = i }
            }
            if (far > 0) { keep[far] = true; stack += intArrayOf(a, far); stack += intArrayOf(far, b) }
        }
        var m = 0
        for (i in 0 until n) if (keep[i]) m++
        val out = IntArray(m * 2)
        var o = 0
        for (i in 0 until n) if (keep[i]) { out[o++] = pts[i * 2]; out[o++] = pts[i * 2 + 1] }
        return out
    }

    /** `ringArea(pts)`: the area a ring encloses, signed by which way round it runs. */
    fun ringArea(pts: IntArray): Double {
        var a = 0.0
        val n = pts.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            a += pts[i * 2].toDouble() * pts[j * 2 + 1] - pts[j * 2].toDouble() * pts[i * 2 + 1]
        }
        return a / 2
    }
}
