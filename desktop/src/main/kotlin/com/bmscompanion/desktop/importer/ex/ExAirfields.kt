package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * Ground charts, out of Falcon BMS's own authored airfield data (the extractor's `airfields.mjs`).
 *
 * BMS keeps every field it flies in `ObjectiveRelatedData/OCD_nnnnn/`: the objective class (OCD), its features (FED),
 * its point headers (PHD) and its points (PDX). The sim's own ground AI taxis on exactly these points, so a chart
 * drawn from them is the airfield as flown rather than an artist's impression — and it is the only place the ramp
 * spots exist at all.
 *
 * What the files hold, measured against Gunsan AB (the runway rectangle reproduces its published 9000 x 150 ft and
 * the authored course its 169.6 deg):
 *   header type 8   a runway: four corner points (type 8), then pairs across it (type 9, exits and cables)
 *   header type 1   a taxi route, one per runway end, in the same order the airport record's ends are built in
 *   point  type 3   a taxi point; carries the taxiway letter, plus BranchIdx/RootIdx (see below)
 *   point  type 15  a point on a runway crossing, type 21 a hold short, type 2 where the route meets its runway,
 *                   type 1 the far end of that runway
 *   point  type 11  a parking spot for a **small** aircraft, type 12 a spot with no size limit — **large**: the
 *                   encircled and boxed numbers of the parking charts the theaters ship. A spot whose
 *                   ParkingPointGroup is -1 is the field's **alert cell** — the red numbers on the same charts.
 *
 * **The point list is a walk of a tree, not one chain.** A side taxiway is stored as its own run; the run's first
 * point carries RootIdx back to the point it leaves, and that point carries BranchIdx to the run. Joining the list in
 * order therefore invents edges that cross the whole field — ten of them at Gunsan, up to 6000 ft long. Each run is
 * joined at its root instead.
 *
 * Offsets are in feet about the objective's own origin, X east and Y north. Every airfield objective in the stock
 * theaters carries heading 0; [checkField] warns where a runway disagrees with the airport record.
 *
 * The output is the chart JSON exactly as the extractor writes it (key order, numbers), so its hash names the same
 * file. Nothing here writes; [build] answers the fields and the warnings.
 */
object ExAirfields {
    private const val T_RUNWAY_END = 1.0
    private const val T_TAXI_START = 2.0
    private const val T_TAXI = 3.0
    private const val T_RUNWAY_EDGE = 8.0
    private const val T_RUNWAY_CROSS = 9.0
    private const val T_PARK_SIZED = 11.0
    private const val T_PARK = 12.0
    private const val T_ON_RUNWAY = 15.0
    private const val T_HOLD_SHORT = 21.0
    private const val ROUTE_HEADER = 1.0
    private const val RUNWAY_HEADER = 8.0

    /** What an aircraft can roll along. The far runway end (type 1) belongs to the runway, not to the taxi network. */
    private fun isWayType(t: Double?) = t == T_TAXI_START || t == T_TAXI || t == T_ON_RUNWAY || t == T_HOLD_SHORT
    private fun isParkType(t: Double?) = t == T_PARK_SIZED || t == T_PARK

    private fun ci(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    /**
     * BMS's own names for a control tower: "Control Tower", "Control Tower_02", "Istrana Ctrl Tower", "Cervia Cntrl
     * Tower", "LGAV ATC" — never a watchtower, a water or radio tower, or "RKSS Old ATC Part 3" (a piece of a terminal);
     * and (1.4.1) five more names in the Balkans and EF2000 theaters, listed by name, not as a "twr" rule: "LIBG x
     * Control Twr" is a stair piece, "LIBG m Control Twr" a mast, "LIBG Fuel Cntl Twr" a fuel farm's cab and "Amend Old
     * Cntl Twr" a disused one — none of them a control tower. Drawn as the shape the tower's own model has from above
     * ([ExFootprint]), not at the size given here.
     */
    private val CONTROL_TOWER = ci("control tower|ctrl tower|cntrl tower|${Js.B}ATC\\z|^(Aktion Control Twr|Banja LukaCtrl Towe|Batajnica Cntl Twr1|Cpdichino Ctrl Twr|Sigonella Ctrl Twr)\\z")

    /**
     * BMS's arresting gear: "Arrestor System 1", "2", "4", "5", each an object laid across a runway at the cable's own
     * position, its heading across the strip. "Arrestor Cable Sign" is the marker beside one (two per cable).
     */
    private val ARRESTOR = ci("^Arrestor System${Js.B}")

    private class Kind(val re: Regex, val kind: String, val w: Double, val l: Double)

    /**
     * What every object placed at a field is, and how large to draw it in plan. Each object's position and heading are
     * exact; its **footprint is not**: BMS keeps that inside the 3D model and publishes no dimensions anywhere, so the
     * sizes below (feet, across x along) are representative of the real thing.
     */
    private val FEATURE_KINDS = listOf(
        // pavement first: patches of apron and taxiway, drawn under everything else
        Kind(ci("taxiway (extension|curve)|pk area|parking area|apron"), "pavement", 220.0, 150.0),
        Kind(ci("runway (section|stopway)"), "pavement", 300.0, 170.0),
        Kind(CONTROL_TOWER, "tower", 60.0, 60.0),
        Kind(ci("${Js.B}HAS${Js.B}|shelter"), "shelter", 84.0, 66.0),
        Kind(ci("hangar|advance maintenance"), "hangar", 200.0, 140.0),
        Kind(ci("fuel|${Js.B}pol${Js.B}|tank"), "fuel", 70.0, 70.0),
        Kind(ci("radar|radio tower|water tower|beacon|antenna|windsock|mast"), "mast", 34.0, 34.0),
        Kind(ci("warehouse|depot|ammo"), "building", 130.0, 74.0),
        Kind(ci("apartment|dormitory|barrack|house|terminal|office|admin|factory|technical|wing/squad|shed|barn|building|works|maintenance"), "building", 96.0, 62.0),
        // walls and fences are lines rather than boxes, and say where a ramp ends
        Kind(ci("wall|fence|blast barrier|revetment|barrier"), "wall", 130.0, 8.0),
        Kind(ci("papi|lights?${Js.B}|floodlight"), "light", 14.0, 14.0),
    )

    /** The letters BMS signs its own taxiways with, and where it puts each sign. */
    private val TAXI_SIGN = Regex("^Taxi Sign Pos - ([A-Z])\\z")

    /**
     * How far from the airfield a thing may stand and still belong on its chart: what a pilot needs is what is beside
     * the pavement he is taxiing along, so anything further than this from a taxiway, a runway or apron is left off.
     */
    private const val NEAR_FIELD_FT = 900.0

    /**
     * How far a control tower may stand from the edge of a runway or of the asphalt and still be the field's (1.4.1). A
     * highway strip is one long rectangle with corners only at its two ends: Songwhan's tower stands 210 ft from the
     * strip's side and 1,197 ft from its nearest corner. A tower stands back to see the whole runway, so it is measured
     * to the edges, a little further out.
     */
    private const val TOWER_REACH_FT = 1500.0

    private fun rad(d: Double) = (d * Math.PI) / 180
    private fun norm360(d: Double) = ((d % 360) + 360) % 360
    private fun bearing(ae: Double, an: Double, be: Double, bn: Double) = norm360((StrictMath.atan2(be - ae, bn - an) * 180) / Math.PI)
    private fun gap(a: Double, b: Double) = Math.abs(norm360(a - b + 180) - 180)
    private fun span(ae: Double, an: Double, be: Double, bn: Double) = Js.hypot(ae - be, an - bn)
    private fun letterOf(v: Double?): String? =
        if (v != null && v >= 1 && v <= 26) ((64 + v).toLong() and 0xFFFF).toInt().toChar().toString() else null
    /** `String(Math.round(norm360(course) / 10) || 36).padStart(2, '0')` */
    private fun courseName(course: Double): String = Js.pad(Js.str(Js.round(norm360(course) / 10).let { if (Js.truthy(it)) it else 36.0 }), 2)
    private fun num(v: String?) = ExAirfieldMath.num(v)

    // ---------------------------------------------------------------- the records

    private class Pt(val type: Double?, val e: Double, val n: Double, val letter: Double?, val branch: Double?, val root: Double?, val maxWidth: Double?, val group: Double?)
    private class Hd(val type: Double?, val count: Double, val first: Double, val runway: Double, val course: Double?)
    private class En(val e: Double, val n: Double) { fun json() = ExJson.obj("e" to ExJson.num(e), "n" to ExJson.num(n)) }
    private class End(var designator: String, val course: Double, val at: En)
    private class Cable(val e: Double, val n: Double, val d0: Double, val d1: Double)
    private class Runway(val rwy: Double, val lengthFt: Double, val widthFt: Double, val corners: List<En>, val ends: List<End>, val crossings: List<En>) {
        var cables: MutableList<Cable>? = null
    }
    private class Node(val e: Double, val n: Double, val t: Double?, val l: String?)
    private class Spot(val k: Int, val l: Int, val w: Double, val s: Int, val group: Double?, val q: Int) { var n = 0.0; var c = 0 }
    private class Route(val course: Double, val rwy: Double, val start: Int?, val nodes: List<Node>, val ed: List<Double>, val spurs: List<Int>, val parking: List<Spot>) {
        var designator = ""
    }
    private class Feature(val k: String, val e: Double, val n: Double, val h: Double, var w: Double, var l: Double) {
        var p: List<DoubleArray>? = null; var top: List<DoubleArray>? = null; var src: String? = null; var ht: Double? = null
    }
    private class Sign(val l: String, val e: Double, val n: Double)
    private class Arrestor(val e: Double, val n: Double)

    /** One theater's charts: each field's JSON with the campaign id it is filed under, and the warnings. */
    class Result(val fields: List<Pair<Double, JsonObject>>, val warnings: List<String>, val ships: Int, val failed: Int)

    /** The authored points, turned upright: X east, Y north, rotated by the objective's own heading. */
    private fun readPoints(bms: ExBms, dir: String, id: String, heading: Double): List<Pt> {
        val raw = bms.parseRecords(bms.findFileCI(dir, "PDX_$id.XML"), "PD")?.records ?: emptyList()
        val c = StrictMath.cos(rad(heading)); val s = StrictMath.sin(rad(heading))
        return raw.map { p ->
            val e = num(p["OffsetX"]) ?: 0.0; val n = num(p["OffsetY"]) ?: 0.0
            Pt(
                type = num(p["Type"]),
                e = if (Js.truthy(heading)) e * c + n * s else e,
                n = if (Js.truthy(heading)) -e * s + n * c else n,
                letter = num(p["TaxiwayLetter"]), branch = num(p["BranchIdx"]), root = num(p["RootIdx"]),
                maxWidth = num(p["MaxWidth"]), group = num(p["ParkingPointGroup"]),
            )
        }
    }

    private fun readHeaders(bms: ExBms, dir: String, id: String): List<Hd> =
        (bms.parseRecords(bms.findFileCI(dir, "PHD_$id.XML"), "PHD")?.records ?: emptyList()).map { h ->
            Hd(num(h["Type"]), num(h["PointCount"]) ?: 0.0, num(h["FirstPtIdx"]) ?: 0.0, num(h["RunwayNumber"]) ?: 0.0, num(h["Data"]))
        }

    /** `arr.slice(start, end)` with JS's reading of the bounds */
    private fun <T> slice(l: List<T>, start: Double, end: Double): List<T> {
        val len = l.size.toDouble()
        fun bound(v: Double): Int {
            val x = if (v.isNaN()) 0.0 else if (v.isInfinite()) v else (if (v < 0) Math.ceil(v) else Math.floor(v))
            return (if (x < 0) maxOf(len + x, 0.0) else minOf(x, len)).toInt()
        }
        val a = bound(start); val b = bound(end)
        return if (a >= b) emptyList() else l.subList(a, b)
    }

    private class Furniture(val features: List<Feature>, val signs: List<Sign>, val arrestors: List<Arrestor>)

    private fun readFeatures(th: ExTheater, fed: Collection<ExRec>, db: ExDb, heading: Double, cache: ExAirfieldCaches): Furniture {
        val c = StrictMath.cos(rad(heading)); val s = StrictMath.sin(rad(heading))
        val out = ArrayList<Feature>(); val signs = ArrayList<Sign>(); val arrestors = ArrayList<Arrestor>()
        val turned = Js.truthy(heading)
        for (f in fed) {
            val ct = db.ct[f.n("FeatureCtIdx")]
            val name = if (ct != null) db.fcd[ct.n("EntityIdx")]?.get("Name")?.takeIf { it.isNotEmpty() } ?: "" else ""
            val e0 = num(f["OffsetX"]) ?: 0.0; val n0 = num(f["OffsetY"]) ?: 0.0
            val e = Js.round(if (turned) e0 * c + n0 * s else e0)
            val n = Js.round(if (turned) -e0 * s + n0 * c else n0)
            val fh = num(f["Heading"]) ?: 0.0
            val h = Js.round(norm360(fh - heading))

            val sign = TAXI_SIGN.find(name)
            if (sign != null) { signs += Sign(sign.groupValues[1], e, n); continue }
            if (ARRESTOR.containsMatchIn(name)) { arrestors += Arrestor(e, n); continue }

            val hit = FEATURE_KINDS.firstOrNull { it.re.containsMatchIn(name) } ?: continue
            val feature = Feature(hit.kind, e, n, h, hit.w, hit.l)
            if (hit.kind == "tower" && ct != null) {
                // the tower as it is from above, out of its own model; see ExFootprint
                val fp = ExFootprint.modelFootprint(th, ct.n("GraphicsNormal"), cache)
                if (fp != null && fp.rings.isNotEmpty()) {
                    // placed as the field's pavement models are (by the object's own heading, at its own offset), then
                    // turned by the objective's heading as its points are
                    fun place(rings: List<DoubleArray>) = ExFootprint.placeFootprint(rings, e0, n0, fh).map { if (turned) turnRing(it, heading) else it }
                    feature.p = place(fp.rings)
                    if (fp.top.isNotEmpty()) feature.top = place(fp.top)
                    feature.src = fp.src
                    if (Js.truthy(fp.height)) feature.ht = fp.height
                    // the box it fills, across and along its own heading, so a cull has a size to go by
                    var x0 = Double.POSITIVE_INFINITY; var x1 = Double.NEGATIVE_INFINITY; var z0 = Double.POSITIVE_INFINITY; var z1 = Double.NEGATIVE_INFINITY
                    for (r in fp.rings) { var i = 0; while (i + 1 < r.size) { x0 = Math.min(x0, r[i]); x1 = Math.max(x1, r[i]); z0 = Math.min(z0, r[i + 1]); z1 = Math.max(z1, r[i + 1]); i += 2 } }
                    feature.w = Math.max(4.0, Js.round(x1 - x0))
                    feature.l = Math.max(4.0, Js.round(z1 - z0))
                }
            }
            out += feature
        }
        return Furniture(out, signs, arrestors)
    }

    /** A ring in field feet turned by the objective's own heading, the way its points are (every stock field has 0). */
    private fun turnRing(r: DoubleArray, heading: Double): DoubleArray {
        val c = StrictMath.cos(rad(heading)); val s = StrictMath.sin(rad(heading))
        val out = DoubleArray(r.size and 1.inv())
        var i = 0
        while (i + 1 < r.size) { out[i] = Js.round(r[i] * c + r[i + 1] * s); out[i + 1] = Js.round(-r[i] * s + r[i + 1] * c); i += 2 }
        return out
    }

    /**
     * The arresting cables of each runway, from the "Arrestor System" objects BMS lays across it: each to the runway it
     * lies across — within the strip's width (plus a margin for the housings either side) and along it from 1,500 ft
     * short of one end to 1,500 ft past the other. The distance is measured along the centre line from each end of the
     * runway rectangle. Returns the objects no runway would take.
     */
    private fun assignCables(runways: List<Runway>, arrestors: List<Arrestor>): List<Arrestor> {
        val stray = ArrayList<Arrestor>()
        for (a in arrestors) {
            var best: Runway? = null; var bAlong = 0.0; var bAcross = 0.0; var bLen = 0.0; var bUe = 0.0; var bUn = 0.0; var bP: End? = null
            for (r in runways) {
                val p = r.ends.getOrNull(0) ?: continue; val q = r.ends.getOrNull(1) ?: continue
                val len = span(p.at.e, p.at.n, q.at.e, q.at.n)
                if (len < 1) continue
                val ue = (q.at.e - p.at.e) / len; val un = (q.at.n - p.at.n) / len
                val along = (a.e - p.at.e) * ue + (a.n - p.at.n) * un
                val across = (a.e - p.at.e) * un - (a.n - p.at.n) * ue
                if (Math.abs(across) > r.widthFt / 2 + 60 || along < -1500 || along > len + 1500) continue
                if (best == null || Math.abs(across) < Math.abs(bAcross)) { best = r; bAlong = along; bAcross = across; bLen = len; bUe = ue; bUn = un; bP = p }
            }
            if (best == null) { stray += a; continue }
            // on the centre line, where the cable crosses it
            val c = Cable(Js.round(bP!!.at.e + bUe * bAlong), Js.round(bP.at.n + bUn * bAlong), Js.round(bAlong), Js.round(bLen - bAlong))
            (best.cables ?: ArrayList<Cable>().also { best.cables = it }) += c
        }
        for (r in runways) r.cables?.sortWith { x, y -> val d = x.d0 - y.d0; if (d.isNaN() || d == 0.0) 0 else if (d < 0) -1 else 1 }
        return stray
    }

    /**
     * One taxi network, as authored: the points an aircraft rolls over, how they join, and the ramp spots that hang off
     * them. See the note at the top for why the list order is not the topology.
     */
    private fun buildRoute(header: Hd, points: List<Pt>): Route {
        val nodes = slice(points, header.first, header.first + header.count)
        fun isWay(k: Int) = isWayType(nodes[k].type)
        fun spanK(a: Int, b: Int) = span(nodes[a].e, nodes[a].n, nodes[b].e, nodes[b].n)

        val rootOf = HashMap<Double, Double>()
        for ((k, p) in nodes.withIndex()) {
            if (p.branch != null && p.branch >= 0 && p.branch < nodes.size) rootOf[p.branch] = k.toDouble()
            if (p.root != null && p.root >= 0 && p.root < nodes.size) rootOf[k.toDouble()] = p.root
        }
        fun nodeAt(v: Double): Int? = if (v >= 0 && v < nodes.size && v == Math.floor(v)) v.toInt() else null

        val edges = ArrayList<Double>()
        var prevWay: Int? = null
        for (k in nodes.indices) {
            if (!isWay(k)) continue
            val root = rootOf[k.toDouble()]
            if (root != null && nodeAt(root)?.let { isWay(it) } == true) { edges += root; edges += k.toDouble() }
            else if (prevWay != null) { edges += prevWay.toDouble(); edges += k.toDouble() }
            prevWay = k
        }

        // Some fields step out to a far point and straight back (Athens' 22R route goes 3900 ft west and returns). The
        // point is kept, so the chart still shows the spur, but the two lane points either side are also joined:
        // without that the router drives 7000 ft to cross 200 ft of apron.
        val spurs = LinkedHashSet<Int>()
        val wayList = nodes.indices.filter { isWay(it) }
        for (i in 1 until wayList.size - 1) {
            val a = wayList[i - 1]; val b = wayList[i]; val c = wayList[i + 1]
            if (spanK(a, b) > 2500 && spanK(b, c) > 2500 && spanK(a, c) < 1000) { edges += a.toDouble(); edges += c.toDouble(); spurs += b }
        }

        // A spot is stored between the two taxi points either side of it and belongs to whichever is nearer; one at the
        // end of a run has both list neighbours far away, so the nearest lane point anywhere is taken instead.
        val parking = ArrayList<Spot>()
        for (k in nodes.indices) {
            val p = nodes[k]
            if (!isParkType(p.type)) continue
            var before: Int? = null; var after: Int? = null
            for (j in k - 1 downTo 0) if (isWay(j)) { before = j; break }
            for (j in k + 1 until nodes.size) if (isWay(j)) { after = j; break }
            fun to(q: Int?) = if (q != null) spanK(k, q) else Double.POSITIVE_INFINITY
            var lane = if (to(before) <= to(after)) before else after
            if (to(lane) > 600) for (q in wayList) if (to(q) < to(lane)) lane = q
            if (lane == null) continue
            edges += lane.toDouble(); edges += k.toDouble()
            parking += Spot(
                k = k, l = lane,
                w = if (p.maxWidth != null && Js.truthy(p.maxWidth)) Js.round(p.maxWidth) else 0.0,
                s = if (p.type == T_PARK_SIZED) 1 else 0,
                group = p.group,
                q = if (p.group == -1.0) 1 else 0,     // the alert cell; see the note at the top
            )
        }

        numberParking(nodes, parking)

        // Where the route meets its runway. A dirt strip has no line-up point at all (Al-Muzabin is all on-runway
        // points), so the first point that is on the runway stands in for it.
        val start = nodes.indices.firstOrNull { nodes[it].type == T_TAXI_START }
            ?: nodes.indices.firstOrNull { nodes[it].type == T_ON_RUNWAY }
            ?: nodes.indices.firstOrNull { isWay(it) }
        return Route(
            course = Js.round((header.course ?: 0.0) * 10) / 10,
            rwy = header.runway,
            start = start,
            nodes = nodes.map { p -> Node(Js.round(p.e), Js.round(p.n), p.type, letterOf(p.letter)) },
            ed = edges,
            spurs = spurs.toList(),
            parking = parking,
        )
    }

    /**
     * Numbers the ramp spots the way BMS's Ground controller says them: a plain count of the network's parking points
     * (type 11 and 12, the alert cell included) in **storage order** from the network's first point, starting at 0.
     * Read from the sim's own code (Falcon BMS.pdb: Ground's "park nn", call 517, and `ATCBrain::GetParkingPtNbr`).
     * Every point of type 11 or 12 is counted, including one the chart cannot hang off a lane, so a number can be skipped
     * but never shifted.
     */
    private fun numberParking(nodes: List<Pt>, parking: MutableList<Spot>) {
        var count = -1
        val byPoint = HashMap<Int, Int>()
        for (k in nodes.indices) if (isParkType(nodes[k].type)) byPoint[k] = ++count
        for (s in parking) s.n = byPoint.getValue(s.k).toDouble()
        parking.sortBy { it.n }
    }

    /**
     * A runway end is named for the heading you fly from it, so "16" has to sit on the end measuring about 160. A few
     * fields in the shipped data have the two names on the wrong ends — Skopje's record puts 16 on the end that measures
     * 347.6 — so which end each name belongs to is checked, by seeing whether swapping them agrees better.
     */
    private fun fixEndNames(runway: Runway): Runway {
        val a = runway.ends.getOrNull(0) ?: return runway
        val b = runway.ends.getOrNull(1) ?: return runway
        fun implied(d: String): Double? { val n = Js.parseInt(d); return if (n.isFinite()) (n % 36) * 10 else null }
        fun err(d: String, course: Double): Double { val h = implied(d); return if (h == null) 0.0 else gap(h, course) }
        val asIs = err(a.designator, a.course) + err(b.designator, b.course)
        val swapped = err(b.designator, a.course) + err(a.designator, b.course)
        if (swapped + 20 < asIs) { val tmp = a.designator; a.designator = b.designator; b.designator = tmp }
        return runway
    }

    private fun buildRunways(headers: List<Hd>, points: List<Pt>, ends: List<ExGeoEnd>): List<Runway> {
        fun endsFor(rwyNo: Double): List<ExGeoEnd> { val own = ends.filter { it.rwyNo == rwyNo }; return if (own.isNotEmpty()) own else ends }
        fun named(course: Double, rwyNo: Double): String {
            var best: ExGeoEnd? = null; var bestD = 0.0
            for (e in endsFor(rwyNo)) {
                val d = gap(e.headingTrue, course)
                if (best == null || d < bestD) { best = e; bestD = d }
            }
            return if (best != null && bestD < 20) best.designator else courseName(course)
        }
        fun rnd(p: Pt) = En(Js.round(p.e), Js.round(p.n))
        return headers.filter { it.type == RUNWAY_HEADER }.mapNotNull { h ->
            val sl = slice(points, h.first, h.first + h.count)
            val edge = sl.filter { it.type == T_RUNWAY_EDGE }.take(4)
            if (edge.size < 4) return@mapNotNull null
            val corners = ExAirports.endPairs(edge, { it.e }, { it.n })
            val ae = (corners[0].e + corners[1].e) / 2; val an = (corners[0].n + corners[1].n) / 2
            val be = (corners[2].e + corners[3].e) / 2; val bn = (corners[2].n + corners[3].n) / 2
            val ab = bearing(ae, an, be, bn); val ba = bearing(be, bn, ae, an)
            Runway(
                rwy = h.runway,
                lengthFt = Js.round(span(ae, an, be, bn)),
                widthFt = Js.round(span(corners[0].e, corners[0].n, corners[1].e, corners[1].n)),
                corners = corners.map(::rnd),
                // A runway end is named for the course flown *from* it, so each end is named by the bearing to the other.
                ends = listOf(
                    End(named(ab, h.runway), Js.round(ab * 10) / 10, En(Js.round(ae), Js.round(an))),
                    End(named(ba, h.runway), Js.round(ba * 10) / 10, En(Js.round(be), Js.round(bn))),
                ),
                crossings = sl.filter { it.type == T_RUNWAY_CROSS }.map(::rnd),
            )
        }.map(::fixEndNames)
    }

    /**
     * Everything that could silently produce a wrong chart, as complaints for the log; an empty list means the field
     * agrees with the airport record the rest of the app uses.
     */
    private fun checkField(runways: List<Runway>, routes: List<Route>, airport: ExAirport, geoEnds: List<ExGeoEnd>): List<String> {
        val bad = ArrayList<String>()
        val where = "${airport.name} (${airport.icao?.takeIf { it.isNotEmpty() } ?: Js.str(airport.id)})"
        for (r in runways) for (end in r.ends) {
            // The designator is BMS's own threshold sign, so it is kept whatever the rectangle measures; what is worth
            // knowing is a field where the two sources disagree wildly.
            val stated = geoEnds.firstOrNull { it.designator == end.designator }
            if (stated != null && stated.headingTrue != 0.0 && gap(stated.headingTrue, end.course) > 25) {
                bad += "$where: runway ${end.designator} measures ${Js.toFixed(end.course, 1)} but the airport record states ${Js.str(stated.headingTrue)}"
            }
        }
        for (r in routes) {
            if (r.start == null) { bad += "$where: taxi route for ${r.designator} never meets its runway"; continue }
            val adj = HashMap<Double, MutableList<Double>>()
            var i = 0
            while (i < r.ed.size) {
                val x = r.ed[i]; val y = r.ed.getOrNull(i + 1) ?: Double.NaN
                adj.getOrPut(x) { ArrayList() } += y
                adj.getOrPut(y) { ArrayList() } += x
                i += 2
            }
            val seen = HashSet<Double>(); seen += r.start.toDouble()
            val stack = ArrayList<Double>(); stack += r.start.toDouble()
            while (stack.isNotEmpty()) {
                val at = stack.removeAt(stack.size - 1)
                for (v in adj[at] ?: emptyList<Double>()) if (seen.add(v)) stack += v
            }
            val stranded = r.parking.count { it.k.toDouble() !in seen }
            if (stranded > 0) bad += "$where: $stranded of ${r.parking.size} spots on ${r.designator} cannot be taxied to"

            // A wrongly joined tree shows up as a long edge that also turns away from the lane at both ends. A long edge
            // that carries straight on is a real taxiway sampled sparsely, and rolling from one on-runway point to
            // another is taxiing down the runway, not a jump.
            fun node(v: Double) = r.nodes[v.toInt()]
            i = 0
            while (i + 1 < r.ed.size) {
                val x = r.ed[i]; val y = r.ed[i + 1]
                val a = node(x); val b = node(y)
                i += 2
                if (span(a.e, a.n, b.e, b.n) < 2500) continue
                if (x.toInt() in r.spurs || y.toInt() in r.spurs) continue   // an outlier the router already goes around
                if (a.t == T_ON_RUNWAY && b.t == T_ON_RUNWAY) continue
                val leg = bearing(a.e, a.n, b.e, b.n)
                var straight = false
                var j = 0
                while (j + 1 < r.ed.size && !straight) {
                    val u = r.ed[j]; val v = r.ed[j + 1]
                    j += 2
                    if (u == x && v == y) continue
                    if (v == x) { val nu = node(u); straight = gap(bearing(nu.e, nu.n, a.e, a.n), leg) < 15 }
                    else if (u == y) { val nv = node(v); straight = gap(leg, bearing(b.e, b.n, nv.e, nv.n)) < 15 }
                }
                if (!straight) bad += "$where: taxi route for ${r.designator} jumps ${Js.str(Js.round(span(a.e, a.n, b.e, b.n)))} ft between points ${Js.str(x)} and ${Js.str(y)}"
            }
        }
        return bad
    }

    /** Whether a point is close enough to any of [near] (a flat list of east,north pairs) to be part of the field. */
    private fun nearTheField(e: Double, n: Double, near: DoubleArray, nearN: Int): Boolean {
        val lim = NEAR_FIELD_FT * NEAR_FIELD_FT
        var i = 0
        while (i + 1 < nearN) {
            val de = e - near[i]; val dn = n - near[i + 1]
            if (de * de + dn * dn <= lim) return true
            i += 2
        }
        return false
    }

    /** Whether (e, n) is within [lim] feet of an edge of any of [rings] (each a flat list of east,north pairs, closed). */
    private fun nearAnEdge(e: Double, n: Double, rings: List<DoubleArray>, lim: Double): Boolean {
        val lim2 = lim * lim
        for (r in rings) {
            val k = r.size / 2
            for (i in 0 until k) {
                val ae = r[2 * i]; val an = r[2 * i + 1]
                val j = (i + 1) % k
                val be = r[2 * j]; val bn = r[2 * j + 1]
                val de = be - ae; val dn = bn - an
                val len2 = de * de + dn * dn
                val t = if (len2 > 0) Math.max(0.0, Math.min(1.0, ((e - ae) * de + (n - an) * dn) / len2)) else 0.0
                val pe = ae + t * de - e; val pn = an + t * dn - n
                if (pe * pe + pn * pn <= lim2) return true
            }
        }
        return false
    }

    /**
     * Whether an object stands over a point — a hardened shelter or a hangar over a ramp spot. The point data does not
     * say whether a spot has a roof (its type 11 only means BMS records what size of aircraft fits there); the field's
     * own object list does, standing a shelter or a hangar on the spots that have one. [f] carries a compass heading,
     * with w across it and l along it, so the point is turned into the object's own frame before being tested.
     */
    private fun coveredBy(f: Feature, e: Double, n: Double): Boolean {
        val t = rad(f.h)
        val de = e - f.e; val dn = n - f.n
        val along = de * StrictMath.sin(t) + dn * StrictMath.cos(t)
        val across = de * StrictMath.cos(t) - dn * StrictMath.sin(t)
        val slack = 6
        return Math.abs(across) <= f.w / 2 + slack && Math.abs(along) <= f.l / 2 + slack
    }

    // ---------------------------------------------------------------- one field

    /**
     * `buildAirfields(th, airports, geo, db)`: ground charts for every field of one theater that has authored points.
     * `geo` is the map [ExAirports] hands back (the object class and the runway-end order it worked the designators out
     * from), so the chart names its ends exactly as the rest of the app does. [onField] is told before each airport;
     * [cancelled] is asked between them. A field that throws is logged and left out; the others go on.
     */
    fun build(
        th: ExTheater, airports: ExAirportsResult, db: ExDb, cache: ExAirfieldCaches,
        onField: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        cancelled: () -> Boolean = { false },
    ): Result {
        val fields = ArrayList<Pair<Double, JsonObject>>()
        val warnings = ArrayList<String>()
        var ships = 0; var failed = 0
        val list = airports.airports
        for ((i, airport) in list.withIndex()) {
            if (cancelled()) break
            onField(i, list.size, airport.name)
            try {
                val f = field(th, airport, airports.geo[airport.id] ?: continue, db, cache, warnings) ?: continue
                if (f.second) ships++
                fields += airport.id to f.first
            } catch (e: Throwable) {
                if (e is OutOfMemoryError) System.gc()
                failed++
                th.bms.log.fail("ground chart of ${airport.name}: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        return Result(fields, warnings, ships, failed)
    }

    /** One field's chart (and whether it is a ship), or null when it has no authored points. */
    private fun field(th: ExTheater, airport: ExAirport, g: ExFieldGeo, db: ExDb, cache: ExAirfieldCaches, warnings: MutableList<String>): Pair<JsonObject, Boolean>? {
        val bms = th.bms
        val dir = bms.ocdDir(th, g.ocd) ?: return null
        val id = Js.pad(Js.str(g.ocd), 5)
        val headers = readHeaders(bms, dir, id)
        if (headers.none { it.type == RUNWAY_HEADER }) return null

        val heading = 0.0   // every airfield objective in the stock theaters; checkField catches a theater that differs
        val points = readPoints(bms, dir, id, heading)
        val runways = buildRunways(headers, points, g.ends)
        if (runways.isEmpty()) return null
        val fed = bms.parseRecords(bms.findFileCI(dir, "FED_$id.XML"), "FED")?.records ?: emptyList()
        // A ship is told from a field by having nothing standing on it. BMS types some carriers as "Airbase" (the whole
        // Falklands fleet) and their decks measure longer than a runway, because the same point list carries the
        // approach path — but not one of the fourteen has a single feature, and no airfield anywhere has none.
        val shipLike = airport.type == "Carrier" || fed.isEmpty()

        // A route's name is the runway end it leads to, chosen by the course it states rather than by the order the ends
        // happen to be stored in. Its own runway first — at Osan the two parallel strips share a course, and without the
        // number both of 09L's and 09R's routes ended up called 09L.
        val routes = headers.filter { it.type == ROUTE_HEADER }.map { h ->
            val r = buildRoute(h, points)
            val own = runways.filter { it.rwy == h.runway }.flatMap { it.ends }
            var best: End? = null; var bestD = 0.0
            for (e in (if (own.isNotEmpty()) own else runways.flatMap { it.ends })) {
                val d = gap(e.course, r.course)
                if (best == null || d < bestD) { best = e; bestD = d }
            }
            r.designator = if (best != null && bestD < 25) best.designator else courseName(r.course)
            r
        }.filter { it.nodes.size > 1 }

        val furniture = readFeatures(th, fed, db, heading, cache)
        // the arresting cables, to the runway each lies across
        val strayCables = assignCables(runways, furniture.arrestors)
        cache.strayCables += strayCables.size
        for (a in strayCables) warnings += "${airport.name}: an arresting cable at ${Js.str(a.e)},${Js.str(a.n)} lies across none of its runways"
        run {
            val n = runways.sumOf { it.cables?.size ?: 0 }
            cache.cables += n
            if (n > 0) cache.cableFields++
        }

        // The asphalt: the real triangles out of the field's own 3D models — the taxiways, the aprons, the dispersals
        // and the turnarounds joining the runway ends, none of which the ground network describes.
        var paved: List<DoubleArray>? = null
        run {
            var pe0 = Double.POSITIVE_INFINITY; var pe1 = Double.NEGATIVE_INFINITY; var pn0 = Double.POSITIVE_INFINITY; var pn1 = Double.NEGATIVE_INFINITY
            fun see(e: Double, n: Double) { if (e < pe0) pe0 = e; if (e > pe1) pe1 = e; if (n < pn0) pn0 = n; if (n > pn1) pn1 = n }
            for (r in routes) for (p2 in r.nodes) if (p2.t != T_RUNWAY_END) see(p2.e, p2.n)
            for (r in runways) for (c in r.corners) see(c.e, c.n)
            if (!pe0.isFinite()) return@run
            // the field, with room for pavement that runs past it — but not so much that a stray piece of a model
            // stretches the picture until the airfield is a speck in the middle of it
            val room = 3000.0
            val le = pe0 - room; val re = pe1 + room; val ln = pn0 - room; val rn = pn1 + room
            val tris = ExPavement.fieldTriangles(th, db, fed, heading, cache)
            var qe0 = Double.POSITIVE_INFINITY; var qe1 = Double.NEGATIVE_INFINITY; var qn0 = Double.POSITIVE_INFINITY; var qn1 = Double.NEGATIVE_INFINITY
            var i = 0
            while (i + 1 < tris.size) {
                val e = tris[i]; val n = tris[i + 1]
                i += 2
                if (!e.isFinite() || !n.isFinite()) continue
                if (e < le || e > re || n < ln || n > rn) continue
                if (e < qe0) qe0 = e; if (e > qe1) qe1 = e
                if (n < qn0) qn0 = n; if (n > qn1) qn1 = n
            }
            if (!qe0.isFinite()) return@run
            val b = doubleArrayOf(Math.min(pe0, qe0) - 400, Math.max(pe1, qe1) + 400, Math.min(pn0, qn0) - 400, Math.max(pn1, qn1) + 400)
            // the field's own points, so pavement that reaches none of them can be left off
            val anchors = ArrayList<Double>()
            for (r in routes) for (q in r.nodes) { anchors += q.e; anchors += q.n }
            for (r in runways) for (c in r.corners) { anchors += c.e; anchors += c.n }
            val shapes = ExPavement.pavementShapes(tris, b, anchors.toDoubleArray())
            if (shapes != null && shapes.isNotEmpty()) paved = shapes
        }

        // A ship is drawn as a ship: its own model's flight deck, with the landing area, the catapults, the lifts and the
        // islands where the model has them. No ramp — a carrier turns, and its spot numbers turn with it. See ExShips.
        var ship: JsonElement = JsonNull
        var isShip = false
        if (shipLike) {
            // the parking spots sit on the deck itself, which is what the ship is laid on; the taxi points run out along
            // the approach
            val onDeck = ArrayList<ExShips.Pt>()
            for (r in routes) for (q in r.parking) r.nodes.getOrNull(q.k)?.let { onDeck += ExShips.Pt(it.e, it.n) }
            val allNodes = routes.flatMap { r -> r.nodes.map { ExShips.Pt(it.e, it.n) } }
            val spread = if (onDeck.size >= 4) onDeck else allNodes
            val everything = allNodes + runways.flatMap { r -> r.corners.map { ExShips.Pt(it.e, it.n) } }
            val deckCourse = runways.sortedWith { a2, b2 -> (b2.lengthFt - a2.lengthFt).let { d -> if (d.isNaN() || d == 0.0) 0 else if (d < 0) -1 else 1 } }
                .firstOrNull()?.ends?.getOrNull(0)?.course
            // the full name too: "Carrier Wasp" is LHD-2 only by its full name, "US LHD 2 - WASP"
            val shapes = ExShips.shipShapes("${airport.name} / ${airport.fullName}", spread, everything, deckCourse)
            if (shapes != null) {
                isShip = true
                fun nums(l: List<Double>) = ExJson.arr(l.map { ExJson.num(it) })
                val pairs = arrayListOf(
                    "cls" to ExJson.str(shapes.cls), "hull" to nums(shapes.hull), "islands" to ExJson.arr(shapes.islands.map(::nums)),
                    "strip" to nums(shapes.strip), "stripLine" to nums(shapes.stripLine), "cats" to ExJson.arr(shapes.cats.map(::nums)),
                    "ski" to nums(shapes.ski),
                )
                // a deck drawn from the ship's own model: see ExShips
                if (shapes.marks != null) {
                    pairs += "model" to ExJson.str(shapes.model)
                    pairs += "tone" to (shapes.tone ?: ExJson.num(0.0))
                    pairs += "skiDeg" to (shapes.skiDeg ?: JsonNull)
                    pairs += "marks" to ExJson.arr(shapes.marks)
                }
                ship = ExJson.obj(pairs)
            }
        }

        // Only what stands beside the pavement. The rest is scenery BMS spreads over the countryside, and on a chart it
        // is a box in the dark with nothing to say for it.
        var near = DoubleArray(1024); var nearN = 0
        fun addNear(e: Double, n: Double) { if (nearN + 2 > near.size) near = near.copyOf(near.size * 2); near[nearN++] = e; near[nearN++] = n }
        for (r in routes) for (q in r.nodes) addNear(q.e, q.n)
        for (r in runways) for (c in r.corners) addNear(c.e, c.n)
        for (r in paved ?: emptyList()) { var i = 0; while (i + 1 < r.size) { addNear(r[i], r[i + 1]); i += 2 } }
        // (a control tower by the edges of the runways and the asphalt: TOWER_REACH_FT; a runway's four corners as every
        // pair of them: whichever order they come in, its sides are among the pairs, and a diagonal lies inside)
        val edges = ArrayList<DoubleArray>()
        for (r in runways) for (a in r.corners.indices) for (b in a + 1 until r.corners.size) {
            edges += doubleArrayOf(r.corners[a].e, r.corners[a].n, r.corners[b].e, r.corners[b].n)
        }
        paved?.let { edges += it }
        val kept = furniture.features.filter { f -> nearTheField(f.e, f.n, near, nearN) || (f.k == "tower" && nearAnEdge(f.e, f.n, edges, TOWER_REACH_FT)) }
        for (f in kept) {
            if (f.k != "tower") continue
            cache.towers++
            when (f.src) { "model" -> cache.towerModel++; "box" -> cache.towerBox++; else -> cache.towerKind++ }
        }
        val keptSigns = furniture.signs.filter { nearTheField(it.e, it.n, near, nearN) }

        // Which spots have a roof over them, so the chart can show it and the clearance can say it.
        val roofs = kept.filter { it.k == "shelter" || it.k == "hangar" }
        for (r in routes) for (q in r.parking) {
            val node = r.nodes.getOrNull(q.k)
            q.c = if (node != null && roofs.any { coveredBy(it, node.e, node.n) }) 1 else 0
        }

        warnings += checkField(runways, routes, airport, g.ends)
        val json = ExJson.obj(
            "id" to ExJson.num(airport.id),
            "name" to ExJson.str(airport.name),
            "icao" to ExJson.str(airport.icao),
            // where the campaign puts the field, in theater feet: x north, y east, the frame the app's map and the jet's
            // own position are already in
            "n" to ExJson.num(airport.x),
            "e" to ExJson.num(airport.y),
            "elevationFt" to ExJson.num(airport.elevationFt),
            "runways" to ExJson.arr(runways.map(::runwayJson)),
            "routes" to ExJson.arr(routes.map(::routeJson)),
            "features" to ExJson.arr(kept.map(::featureJson)),
            "signs" to ExJson.arr(keptSigns.map { ExJson.obj("l" to ExJson.str(it.l), "e" to ExJson.num(it.e), "n" to ExJson.num(it.n)) }),
            "paved" to (paved?.let { p -> ExJson.arr(p.map(::ring)) } ?: JsonNull),
            "ship" to ship,
        )
        return json to isShip
    }

    private fun ring(r: DoubleArray): JsonElement = ExJson.arr(r.map { ExJson.num(it) })

    private fun runwayJson(r: Runway): JsonElement = ExJson.obj(
        "rwy" to ExJson.num(r.rwy), "lengthFt" to ExJson.num(r.lengthFt), "widthFt" to ExJson.num(r.widthFt),
        "corners" to ExJson.arr(r.corners.map { it.json() }),
        "ends" to ExJson.arr(r.ends.map { ExJson.obj("designator" to ExJson.str(it.designator), "course" to ExJson.num(it.course), "at" to it.at.json()) }),
        "crossings" to ExJson.arr(r.crossings.map { it.json() }),
        "cables" to (r.cables?.let { cs ->
            ExJson.arr(cs.map { ExJson.obj("e" to ExJson.num(it.e), "n" to ExJson.num(it.n), "d" to ExJson.arr(listOf(ExJson.num(it.d0), ExJson.num(it.d1)))) })
        } ?: ExJson.UNDEFINED),
    )

    private fun routeJson(r: Route): JsonElement = ExJson.obj(
        "course" to ExJson.num(r.course), "rwy" to ExJson.num(r.rwy), "start" to (r.start?.let { ExJson.num(it) } ?: JsonNull),
        "nodes" to ExJson.arr(r.nodes.map { n ->
            ExJson.obj("e" to ExJson.num(n.e), "n" to ExJson.num(n.n), "t" to ExJson.num(n.t), "l" to (n.l?.let { ExJson.str(it) } ?: ExJson.UNDEFINED))
        }),
        "ed" to ExJson.arr(r.ed.map { ExJson.num(it) }),
        "spurs" to ExJson.arr(r.spurs.map { ExJson.num(it) }),
        "parking" to ExJson.arr(r.parking.map { s ->
            ExJson.obj(
                "n" to ExJson.num(s.n), "k" to ExJson.num(s.k), "l" to ExJson.num(s.l), "w" to ExJson.num(s.w), "s" to ExJson.num(s.s),
                // the group has done its job and is not chart data — but -1 is, so it is kept as [q]
                "q" to (if (s.q != 0) ExJson.num(s.q) else ExJson.UNDEFINED),
                "c" to ExJson.num(s.c),
            )
        }),
        "designator" to ExJson.str(r.designator),
    )

    private fun featureJson(f: Feature): JsonElement = ExJson.obj(
        "k" to ExJson.str(f.k), "e" to ExJson.num(f.e), "n" to ExJson.num(f.n), "h" to ExJson.num(f.h), "w" to ExJson.num(f.w), "l" to ExJson.num(f.l),
        "p" to (f.p?.let { p -> ExJson.arr(p.map(::ring)) } ?: ExJson.UNDEFINED),
        "top" to (f.top?.let { p -> ExJson.arr(p.map(::ring)) } ?: ExJson.UNDEFINED),
        "src" to (f.src?.let { ExJson.str(it) } ?: ExJson.UNDEFINED),
        "ht" to (f.ht?.let { ExJson.num(it) } ?: ExJson.UNDEFINED),
    )
}
