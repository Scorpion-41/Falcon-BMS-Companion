package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Carriers, drawn as ships (the extractor's `ships.mjs`).
 *
 * **Each ship is drawn from its own BMS 3D model** (`tools/curated/carriers.json`, `decks`, shipped as the classpath
 * resource `importer/carriers.json`). A carrier's deck points in `ObjectiveRelatedData` are in the frame of the ship's
 * model — east is the model's starboard, north its bow, and the origin is the model's — so a deck laid in that frame
 * with no turning and no offset puts every BMS spot, every launch point and the jet itself exactly where the sim has
 * them. What each deck carries — the outline with every step and sponson, the structures below the deck edge, the
 * landing area and its lines, the wires, the catapults and their deflectors, the lifts, the ski jump, the islands, the
 * hull number — is measured from the model or placed from a published figure, and `_src` on each deck says which.
 *
 * A class with no deck falls back on the old way: a deck **built** from the published dimensions of the real ship,
 * laid on the axis its parking spots give ([bestFrame]). BMS's spot numbering is never drawn on a ship either way — a
 * carrier steams into wind, and the runway it names and the numbers on its deck turn with it.
 *
 * Everything comes back in the field's own feet, as the JSON the chart carries.
 */
object ExShips {
    /** carriers.json, read once; null when the resource is missing (then no ship gets a deck, and the stage says so). */
    val table: JsonObject? by lazy {
        runCatching {
            ExShips::class.java.classLoader.getResourceAsStream("importer/carriers.json")!!.use { Json.parseToJsonElement(it.readBytes().decodeToString()) as JsonObject }
        }.getOrNull()
    }

    /** A point of a ship's frame given as east, north. */
    class Pt(val e: Double, val n: Double)

    /** What [shipShapes] answers: the chart's `ship` fields (`marks` and the model fields only for a deck of its own). */
    class Shapes(
        val cls: String, val hull: List<Double>, val strip: List<Double>, val stripLine: List<Double>, val cats: List<List<Double>>,
        val ski: List<Double>, val islands: List<List<Double>>,
        val model: String? = null, val tone: JsonElement? = null, val skiDeg: JsonElement? = null, val marks: List<JsonElement>? = null,
    )

    // ---------------------------------------------------------------- JS's reading of the JSON

    private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.arr(): JsonArray? = this as? JsonArray
    private fun JsonElement?.dbl(): Double? = (this as? JsonPrimitive)?.takeIf { !it.isString && it !is JsonNull }?.content?.let(Js::number)
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** JS truthiness of a JSON value (undefined = null) */
    private fun truthy(v: JsonElement?): Boolean = when (v) {
        null, JsonNull -> false
        is JsonPrimitive -> if (v.isString) v.content.isNotEmpty() else if (v.content == "true" || v.content == "false") v.content == "true" else Js.truthy(Js.number(v.content))
        else -> true
    }
    /** `a || b` for numbers */
    private fun or(v: Double?, d: Double): Double = if (v != null && Js.truthy(v)) v else d
    private fun num(o: JsonObject, k: String): Double? = o[k].dbl()
    /** `o[k]` as a JS number would read in arithmetic (undefined = NaN) */
    private fun n(o: JsonObject, k: String): Double = o[k].dbl() ?: Double.NaN

    /**
     * The class whose deck to draw, by name — the field's name and its full name together, specific ships first.
     *
     * BMS's Falklands "HMS CAUSEWAY" is the Wasp-class LHD renamed (same model, same deck data), its "HMS ARC ROYAL" is
     * the 1970s R09 with an angled deck and catapults rather than the Invincible-class ship, and "Carrier Wasp" is LHD-2
     * only by its full name ("US LHD 2 - WASP"). The Vinson entries come before the Liaoning's, so a name that mixes the
     * two is the Vinson.
     */
    fun carrierClass(name: String?): JsonObject? {
        val t = table ?: return null
        val up = (name ?: "").uppercase()
        for (c in t["classes"].arr() ?: JsonArray(emptyList())) {
            val o = c.obj() ?: continue
            if ((o["match"].arr() ?: JsonArray(emptyList())).any { m -> m.str()?.let { up.contains(it) } == true }) return o
        }
        return t["default"].obj()
    }

    /** The widest point of the deck, which is what the old beam figure was. */
    private fun beamOf(c: JsonObject) = n(c, "stbdFt") + n(c, "sponsonFt")

    // ---------------------------------------------------------------- the deck, in ship units

    /**
     * The flight deck as a ring of [along, across] in feet from amidships and from the ship's axis: a long deck that
     * narrows towards the bow, with the angled-deck sponson bulging out to port over the after half.
     */
    private fun deckRing(c: JsonObject): List<DoubleArray> {
        val l = n(c, "deckFt") / 2
        val s = n(c, "stbdFt")
        val p = n(c, "portFwdFt")
        val w = n(c, "sponsonFt")
        // clockwise from the bow
        return listOf(
            d(l * 0.93, -p * 0.62), d(l, -p * 0.4), d(l, s * 0.4), d(l * 0.93, s * 0.62),   // the bow: blunt, the way a deck ends
            d(l * 0.78, s * 0.9), d(l * 0.55, s),                                          // out to the full starboard edge
            d(-l * 0.9, s), d(-l, s * 0.85),                                               // down the starboard side to the stern
            d(-l, -p * 0.85), d(-l * 0.95, -w * 0.7),                                      // the stern, square, and onto the sponson
            d(-l * 0.78, -w), d(l * 0.04, -w),                                             // the sponson, its outboard edge
            d(l * 0.18, -p), d(l * 0.55, -p), d(l * 0.78, -p * 0.9),                       // back in, and up the port side
        )
    }
    private fun d(a: Double, b: Double) = doubleArrayOf(a, b)

    private class Landing(val a0: Double, val c0: Double, val a1: Double, val c1: Double, val wid: Double)

    /** The landing area: angled off the axis to port on a CATOBAR ship, straight down the deck on the others. */
    private fun landing(c: JsonObject): Landing {
        val len = or(num(c, "stripLenFt"), n(c, "deckFt") * 0.8)
        val wid = or(num(c, "stripWidFt"), Math.min(110.0, beamOf(c) * 0.42))
        if (c["kind"].str() != "catobar") {
            // a ski-jump or amphibious deck lands straight down the deck, offset a little to port of the island
            val across = -(n(c, "portFwdFt") * 0.25)
            return Landing(-n(c, "deckFt") / 2 + len * 0.02, across, -n(c, "deckFt") / 2 + len, across, wid)
        }
        // The angled deck: it crosses the after deck from the starboard quarter out over the port sponson.
        val r = (or(num(c, "angleDeg"), 9.0) * Math.PI) / 180
        val a0 = -n(c, "deckFt") / 2 + n(c, "deckFt") * 0.02
        val c0 = n(c, "stbdFt") * 0.45
        return Landing(a0, c0, a0 + len * StrictMath.cos(r), c0 - len * StrictMath.sin(r), wid)
    }

    /** The catapults: two down the bow; on a big deck two more across the waist, parallel to the landing area. */
    private fun catapults(c: JsonObject): List<List<DoubleArray>> {
        // A ship with a ski jump launches over it. The Kuznetsov has an angled landing deck and no catapults at all.
        if (c["kind"].str() != "catobar" || truthy(c["skiDeg"])) return emptyList()
        val l = n(c, "deckFt") / 2
        val out = ArrayList<List<DoubleArray>>()
        out += listOf(d(l * 0.1, n(c, "stbdFt") * 0.35), d(l * 0.88, n(c, "stbdFt") * 0.35))
        out += listOf(d(l * 0.1, -n(c, "portFwdFt") * 0.45), d(l * 0.88, -n(c, "portFwdFt") * 0.45))
        if (n(c, "deckFt") > 900) {
            val st = landing(c)
            val r = StrictMath.atan2(st.c1 - st.c0, st.a1 - st.a0)
            val run = n(c, "deckFt") * 0.34
            for (off in doubleArrayOf(-n(c, "sponsonFt") * 0.45, -n(c, "sponsonFt") * 0.2)) {
                val a0 = -l * 0.34
                out += listOf(d(a0, off), d(a0 + run * StrictMath.cos(r), off + run * StrictMath.sin(r)))
            }
        }
        return out
    }

    // ---------------------------------------------------------------- where the ship lies

    private class Frame(val ce: Double, val cn: Double, val ue: Double, val un: Double, val pe: Double, val pn: Double)

    /** The middle of a cloud of points. */
    private fun centroid(points: List<Pt>): DoubleArray {
        var ce = 0.0; var cn = 0.0
        for (p in points) { ce += p.e; cn += p.n }
        return d(ce / points.size, cn / points.size)
    }

    /**
     * The direction the ship lies in: the one that holds its parking spots on its deck. Not the principal axis of the
     * spots (aircraft on a fleet carrier park along the angled landing deck), nor the course of the longest runway. The
     * deck is laid at every degree of a half turn and the one that leaves fewest spots over the side wins, ties going to
     * the one whose worst spot is least far out.
     */
    private fun bestFrame(cls: JsonObject, points: List<Pt>, all: List<Pt>): Frame {
        val c0 = centroid(points)
        var best: Frame? = null; var bestIn = 0; var bestWorst = 0.0
        for (deg in 0 until 180) {
            val r = (deg * Math.PI) / 180
            val frame = frameFor(cls, StrictMath.sin(r), StrictMath.cos(r), points, all, c0)
            var inside = 0; var worst = 0.0
            val halfL = n(cls, "deckFt") / 2
            for (q in points) {
                val dl = (q.e - frame.ce) * frame.ue + (q.n - frame.cn) * frame.un
                val dc = (q.e - frame.ce) * frame.pe + (q.n - frame.cn) * frame.pn
                val ol = Math.max(0.0, Math.abs(dl) - halfL)
                val oc = Math.max(0.0, if (dc > 0) dc - n(cls, "stbdFt") else -dc - n(cls, "sponsonFt"))
                if (ol == 0.0 && oc == 0.0) inside++
                worst = Math.max(worst, Js.hypot(ol, oc))
            }
            if (best == null || inside > bestIn || (inside == bestIn && worst < bestWorst)) { best = frame; bestIn = inside; bestWorst = worst }
        }
        return best!!
    }

    /**
     * The ship's own frame at one angle: where its middle is, which way is forward and which way is starboard. The spots
     * give a direction but not a centre, so the middle comes from the deck: every point of the field within a ship's
     * length of them, which is the deck and not the mile of approach path the same list carries.
     */
    private fun frameFor(cls: JsonObject, ue: Double, un: Double, points: List<Pt>, all: List<Pt>, c0: DoubleArray): Frame {
        // Aircraft park to starboard, round the island, so the side the spots are on is the side the island goes.
        var pe = -un; var pn = ue
        run {
            var sum = 0.0
            for (q in points) sum += (q.e - c0[0]) * pe + (q.n - c0[1]) * pn
            if (sum < 0) { pe = -pe; pn = -pn }
        }
        fun alongOf(q: Pt) = (q.e - c0[0]) * ue + (q.n - c0[1]) * un
        fun acrossOf(q: Pt) = (q.e - c0[0]) * pe + (q.n - c0[1]) * pn
        val near = all.filter { Math.abs(alongOf(it)) <= n(cls, "deckFt") * 0.6 }
        val deck = if (near.size >= 4) near else points
        fun mid(f: (Pt) -> Double): Double {
            var lo = Double.POSITIVE_INFINITY; var hi = Double.NEGATIVE_INFINITY
            for (q in deck) { val v = f(q); if (v < lo) lo = v; if (v > hi) hi = v }
            return (lo + hi) / 2
        }
        return Frame(c0[0] + ue * mid(::alongOf) + pe * mid(::acrossOf), c0[1] + un * mid(::alongOf) + pn * mid(::acrossOf), ue, un, pe, pn)
    }

    // ---------------------------------------------------------------- a deck from its own model

    /** [along, across] in the model's frame to [east, north] in the field's: the bow is north, starboard east. */
    private fun fieldPt(p: JsonElement?): List<Double> {
        val a = p.arr()
        return listOf(Js.round(a?.getOrNull(1).dbl() ?: Double.NaN), Js.round(a?.getOrNull(0).dbl() ?: Double.NaN))
    }
    private fun flatRing(pts: JsonElement?): List<Double> = (pts.arr() ?: JsonArray(emptyList())).flatMap { fieldPt(it) }

    /** Where a line square across the deck at [along] crosses a ring: the ends of a ski jump's contour, say. */
    private fun acrossRing(ring: JsonArray, along: Double): DoubleArray? {
        val xs = ArrayList<Double>()
        for (i in ring.indices) {
            val p = ring[i].arr()!!; val q = ring[(i + 1) % ring.size].arr()!!
            val a0 = p[0].dbl() ?: Double.NaN; val c0 = p[1].dbl() ?: Double.NaN
            val a1 = q[0].dbl() ?: Double.NaN; val c1 = q[1].dbl() ?: Double.NaN
            if ((a0 <= along) != (a1 <= along)) xs += c0 + ((along - a0) / (a1 - a0)) * (c1 - c0)
        }
        return if (xs.size >= 2) d(ExAirfieldMath.minOf(xs), ExAirfieldMath.maxOf(xs)) else null
    }

    private fun nums(l: List<Double>): JsonElement = ExJson.arr(l.map { ExJson.num(it) })

    /**
     * One deck, as the marks the chart draws, in the order it draws them: the structures below the deck edge first,
     * then everything painted on the deck, then the islands standing on it. Each mark is { k, p } with [p] east,north
     * pairs in field feet; a circle or a number is its middle, with [r] its radius or height in feet and [t] the text.
     */
    private fun deckMarks(dk: JsonObject, cls: JsonObject): List<JsonElement> {
        val marks = ArrayList<JsonElement>()
        fun put(k: String, pts: List<JsonElement?>, extra: List<Pair<String, JsonElement>> = emptyList()) {
            marks += ExJson.obj(listOf("k" to ExJson.str(k), "p" to nums(pts.flatMap { fieldPt(it) })) + extra)
        }
        fun list(e: JsonElement?): List<JsonElement> = e.arr() ?: emptyList()
        fun ptsOf(e: JsonElement?): List<JsonElement?> = list(e)
        for (r in list(dk["structures"])) put("edge", ptsOf(r))
        if (truthy(dk["lane"])) put("lane", ptsOf(dk["lane"]))
        for (l in list(dk["lifts"])) put(if (truthy(l.obj()?.get("est"))) "lift?" else "lift", ptsOf(l.obj()?.get("p")))
        for (h in list(dk["hatches"])) put("hatch", ptsOf(h))
        dk["ski"].obj()?.let { ski ->
            put("ski", ptsOf(ski["p"]))
            for (a in list(ski["steps"])) {
                val along = a.dbl() ?: Double.NaN
                val x = ski["p"].arr()?.let { acrossRing(it, along) }
                if (x != null) put("step", listOf(pair(along, x[0] + 2), pair(along, x[1] - 2)))
            }
        }
        for (l in list(dk["lines"])) put(l.obj()?.get("k").str() ?: "undefined", ptsOf(l.obj()?.get("p")))
        for (w in list(dk["wires"])) put("wire", ptsOf(w))
        for (c in list(dk["cats"])) {
            val o = c.obj() ?: continue
            if (truthy(o["jbd"])) put("jbd", ptsOf(o["jbd"]))
            if (truthy(o["track"])) put("cat", ptsOf(o["track"]))
        }
        for (sp in list(dk["spots"])) {
            val o = sp.obj() ?: continue
            val extra = ArrayList<Pair<String, JsonElement>>()
            extra += "r" to (if (truthy(o["r"])) o["r"]!! else ExJson.num(15.0))
            if (truthy(o["t"])) extra += "t" to o["t"]!!
            put(if (truthy(o["tee"])) "tee" else "spot", listOf(o["p"]), extra)
        }
        // the ship's own hull number where the class shares a deck, or the one the deck's paint carries (the Liaoning's 16)
        val number = cls["number"]?.takeIf { it !is JsonNull } ?: dk["number"]
        val numberAt = dk["numberAt"]
        if (truthy(number) && truthy(numberAt)) {
            put("text", listOf(numberAt.obj()?.get("p")), listOf("r" to (numberAt.obj()?.get("ft") ?: ExJson.UNDEFINED), "t" to number!!))
        }
        for (i in list(dk["islands"])) put("island", ptsOf(i))
        for (q in list(dk["parts"])) put("part", ptsOf(q))
        return marks
    }
    private fun pair(a: Double, c: Double): JsonElement = JsonArray(listOf(JsonPrimitive(a), JsonPrimitive(c)))

    /** The ship drawn from its own model: nothing is fitted, because BMS's deck points are already in its frame. */
    private fun modelShip(cls: JsonObject, dk: JsonObject): Shapes {
        val lines = dk["lines"].arr() ?: JsonArray(emptyList())
        val centre = lines.firstOrNull { l -> l.obj()?.get("k").str().let { it == "ydash" || it == "dash" } }
        val cats = (dk["cats"].arr() ?: JsonArray(emptyList())).mapNotNull { it.obj() }.filter { truthy(it["track"]) }.map { flatRing(it["track"]) }
        val model = dk["model"]
        return Shapes(
            cls = cls["name"].str() ?: "",
            hull = flatRing(dk["outline"]),
            strip = if (truthy(dk["lane"])) flatRing(dk["lane"]) else emptyList(),
            stripLine = centre?.let { flatRing(it.obj()?.get("p")) } ?: emptyList(),
            cats = cats,
            ski = dk["ski"].obj()?.let { flatRing(it["p"]) } ?: emptyList(),
            islands = (dk["islands"].arr() ?: JsonArray(emptyList())).map { flatRing(it) },
            model = if (truthy(model)) model.str() ?: "" else "",
            tone = if (truthy(dk["tone"])) dk["tone"] else ExJson.num(0.0),
            skiDeg = dk["skiDeg"]?.takeIf { it !is JsonNull } ?: JsonNull,
            marks = deckMarks(dk, cls),
        )
    }

    // ---------------------------------------------------------------- putting it together

    /**
     * `shipShapes(name, points, all, courseDeg)`: the deck of one ship, in the field's own feet. [name] is the field's
     * name and full name; a class with a deck of its own is drawn from it and needs nothing else. For one without,
     * [points] are BMS's own ramp spots, [all] every deck point it has, [courseDeg] the heading of its longest strip,
     * which is only used to decide which end is the bow. Null when there is no class table or nothing to lay it on.
     */
    fun shipShapes(name: String, points: List<Pt>, all: List<Pt> = points, courseDeg: Double? = null): Shapes? {
        val cls = carrierClass(name) ?: return null
        val deck = cls["deck"].str()?.let { table?.get("decks").obj()?.get(it).obj() }
        if (truthy(cls["deck"]) && deck != null) return modelShip(cls, deck)
        if (points.isEmpty()) return null
        val f = bestFrame(cls, points, all)

        // Which way the bow points. A measured axis has no sign, so it comes from the deck's own course: a carrier
        // launches over the bow, so the strip's heading is forward. Without one, either end will do.
        var ue = f.ue; var un = f.un
        if (courseDeg != null) {
            val r = (courseDeg * Math.PI) / 180
            if (ue * StrictMath.sin(r) + un * StrictMath.cos(r) < 0) { ue = -ue; un = -un }
        }
        // Starboard is worked out again from whichever way the bow ended up, and is always the side the spots are
        // parked on: that is where the island stands, and it is what mirrors the ship the right way round.
        var pe = -un; var pn = ue
        run {
            var sum = 0.0
            for (q in points) sum += (q.e - f.ce) * pe + (q.n - f.cn) * pn
            if (sum < 0) { pe = -pe; pn = -pn }
        }
        val ce = f.ce; val cn = f.cn
        fun at(along: Double, across: Double) = listOf(Js.round(ce + ue * along + pe * across), Js.round(cn + un * along + pn * across))
        fun flat(pairs: List<DoubleArray>) = pairs.flatMap { at(it[0], it[1]) }

        val hull = flat(deckRing(cls))
        val st = landing(cls)
        val strip = flat(listOf(
            d(st.a0, st.c0 + st.wid / 2), d(st.a1, st.c1 + st.wid / 2),
            d(st.a1, st.c1 - st.wid / 2), d(st.a0, st.c0 - st.wid / 2),
        ))
        val stripLine = at(st.a0, st.c0) + at(st.a1, st.c1)
        val cats = catapults(cls).map { flat(it) }
        val skiRing = if (truthy(cls["skiDeg"])) {
            val l = n(cls, "deckFt") / 2
            val a0 = l * 0.78; val a1 = l; val c0 = -n(cls, "portFwdFt") * 0.8; val c1 = n(cls, "stbdFt") * 0.1
            flat(listOf(d(a0, c0), d(a1, c0), d(a1, c1), d(a0, c1)))
        } else emptyList()
        val islands = (cls["islands"].arr() ?: JsonArray(emptyList())).mapNotNull { it.obj() }.map { i ->
            val hl = n(i, "long") / 2; val hw = n(i, "wide") / 2
            val along = n(i, "along"); val across = n(i, "across")
            flat(listOf(d(along - hl, across - hw), d(along + hl, across - hw), d(along + hl, across + hw), d(along - hl, across + hw)))
        }
        return Shapes(cls["name"].str() ?: "", hull, strip, stripLine, cats, skiRing, islands)
    }
}
