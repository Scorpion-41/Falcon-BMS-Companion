package com.bmscompanion.desktop.bridge.command

import com.bmscompanion.desktop.bridge.Theaters
import java.io.File

/**
 * The unit editor's part of `--cmdroundtrip` (on a **copy**): what the saves of the copy hold, counted the way the
 * editor relies on (how a flight's roster follows its aircraft, what a squadron's header row carries…), then a
 * handful of unit edits — add, clone and delete a flight, a waypoint's time with the route retimed, a squadron moved
 * with its flights — each written, read back and compared, and undone back to the original bytes.
 */
object CommandUnitsCheck {
    fun run(set: Theaters.TheaterSet, folders: List<File>): String = facts(set, folders) + edits(set, folders)

    /** The modelled parts' bytes as the model has them now. */
    private fun parts(doc: CommandSave): Map<String, ByteArray> = buildMap {
        doc.uni?.let { put("uni", it.encode()) }
        doc.cmp?.let { put("cmp", it.encode()) }
        doc.plt?.let { put("plt", it.encode()) }
    }

    private fun same(a: Map<String, ByteArray>, b: Map<String, ByteArray>): String? =
        a.keys.firstOrNull { k -> b[k]?.contentEquals(a[k]) != true }?.let { ".$it differs" }

    /** Written as a file and read back: every modelled part walks exactly and reads back to what the model holds. */
    private fun rereads(doc: CommandSave, set: Theaters.TheaterSet): String? {
        val (bytes, _, why) = CommandWriter.build(doc, null)
        if (bytes == null) return why ?: "not put together"
        CommandWriter.verify(doc, bytes, doc.file)?.let { return it }
        val back = CommandSave.fromBytes(doc.file, bytes, set, withStart = false)
        if (!back.partEditable("uni")) return "the unit part does not walk exactly (${back.problems.firstOrNull()})"
        return same(parts(doc), parts(back))
    }

    fun edits(set: Theaters.TheaterSet, folders: List<File>): String = buildString {
        appendLine("## unit edits")
        val doc = folders.asSequence().flatMap { d -> d.listFiles()?.filter { it.isFile && ShippedSaves.isSave(it) && it.extension.equals("cam", true) }.orEmpty().sortedBy { it.name.lowercase() }.asSequence() }
            .map { CommandSave.open(it, set) }
            .firstOrNull { d -> d.uni?.editable == true && d.obj == null && d.flights.size > 20 && d.squadrons.isNotEmpty() && d.brigades.isNotEmpty() }
        if (doc == null) { appendLine("FAIL: no played campaign save with flights, squadrons and brigades"); return@buildString }
        appendLine("save: ${doc.file.name} (${doc.flights.size} flights, ${doc.squadrons.size} squadrons, ${doc.battalions.size} battalions)")
        val orig = parts(doc)
        var step = 0
        fun check(what: String, e: () -> CommandEdit, verify: () -> String? = { null }) {
            step++
            val before = parts(doc)
            val why = doc.edits.run(e())
            if (why != null) { appendLine("FAIL $step $what: refused: $why"); return }
            val bad = verify() ?: rereads(doc, set)
            appendLine((if (bad == null) "PASS" else "FAIL") + ": $step $what — written and read back exactly${bad?.let { " ($it)" } ?: ""}")
            val after = parts(doc)
            doc.edits.undo()
            val u = same(before, parts(doc))
            doc.edits.redo()
            val r = same(after, parts(doc))
            doc.edits.undo()
            appendLine((if (u == null && r == null) "PASS" else "FAIL") + ": $step undo gives the parts back byte for byte, redo the edit again${u?.let { " (undo: $it)" } ?: ""}${r?.let { " (redo: $it)" } ?: ""}")
        }
        fun refused(what: String, e: () -> CommandEdit) {
            val before = parts(doc)
            val why = doc.edits.run(e())
            appendLine((if (why != null && same(before, parts(doc)) == null) "PASS" else "FAIL") + ": $what is refused, nothing changed (${why ?: "it was done"})")
            if (why == null) doc.edits.undo()
        }
        val sq = doc.squadrons.first { s -> doc.flights.any { it.squadronId == s.id } && UnitClasses.of(doc).flightTypeFor(s.type) != null }
        val now = doc.cmp?.currentTime ?: 0L
        check("add a flight to ${AirOps.nameOf(doc, sq)}", { UnitLife.addFlight(doc, sq, 2, 0, now + AirOps.HOUR_MS) }) {
            val f = doc.flights.lastOrNull { it.squadronId == sq.id && it.waypoints.size == 2 } ?: return@check "no new flight"
            val p = doc.packageOf(f) ?: return@check "the new flight has no package"
            when {
                f.id !in p.elements -> "its package does not list it"
                CommandIds.callsignTaken(doc, f.callsignId, f.callsignNum, except = f) != null -> "its callsign is taken"
                f.pilots.take(2).any { it == AirOps.NO_PILOT } -> "it has no pilots"
                f.pilots.take(2).any { sq.pilots[it].status != AirOps.PILOT_IN_USE } -> "its pilots are not marked flying"
                else -> null
            }
        }
        val multi = doc.packages.firstOrNull { it.elements.size in 2..4 }
        val fl = multi?.let { doc.flightsOf(it).first() } ?: doc.flights.first()
        check("clone ${doc.callsign(fl)}", { UnitLife.clone(doc, fl) }) {
            val c = doc.flights.last { it !== fl && it.type == fl.type && it.waypoints.size == fl.waypoints.size && it.campId != fl.campId && it.id.num > fl.id.num }
            when {
                c.callsignId == fl.callsignId && c.callsignNum == fl.callsignNum -> "the clone has the same callsign"
                c.pilots.take(4).any { p -> p != AirOps.NO_PILOT && p in fl.pilots } -> "the clone shares pilots"
                doc.packageOf(c)?.elements?.contains(c.id) != true -> "the clone is in no package"
                else -> null
            }
        }
        check("delete ${doc.callsign(fl)} (package of ${multi?.elements?.size ?: 1})", { UnitLife.delete(doc, fl) }) {
            if (doc.unit(fl.id) != null) "still there" else if (multi != null && fl.id in multi.elements) "still in its package" else null
        }
        val lone = doc.packages.firstOrNull { it.elements.size == 1 }?.let { doc.flightsOf(it).firstOrNull() }
        if (lone != null) check("delete ${doc.callsign(lone)}, alone in its package", { UnitLife.delete(doc, lone) }) {
            if (doc.packages.any { lone.id in it.elements }) "its package is still there" else null
        }
        val fw = doc.flights.firstOrNull { f -> f.waypoints.size >= 5 && f.waypoints.any { AirOps.timeLocked(it) } } ?: doc.flights.first { it.waypoints.size >= 4 }
        val locked = fw.waypoints.mapIndexedNotNull { i, w -> if (AirOps.timeLocked(w) && i != 2) i to w.arrive else null }
        // (later by 10 minutes, or half of what the next locked waypoint leaves)
        val lockAfter = fw.waypoints.indices.firstOrNull { it > 2 && AirOps.timeLocked(fw.waypoints[it]) }
        val later = minOf(600_000L, lockAfter?.let { (fw.waypoints[it].arrive - fw.waypoints[2].depart) / 2 / 1000 * 1000 } ?: 600_000L).coerceAtLeast(0)
        if (lockAfter != null) refused("waypoint 3 past the locked waypoint ${lockAfter + 1}") { AirOps.setArrival(doc, fw, 2, fw.waypoints[lockAfter].arrive + 60_000, true) }
        check("waypoint 3 of ${doc.callsign(fw)} ${later / 1000} s later, route retimed (${locked.size} locked)", { AirOps.setArrival(doc, fw, 2, fw.waypoints[2].arrive + later, true) }) {
            val moved = locked.filter { (i, t) -> fw.waypoints[i].arrive != t }
            when {
                moved.isNotEmpty() -> "locked waypoints moved: ${moved.map { it.first + 1 }}"
                (1 until fw.waypoints.size).any { fw.waypoints[it].arrive in 1 until fw.waypoints[it - 1].depart && fw.waypoints[it - 1].depart > 0 } -> "the times run backwards"
                else -> null
            }
        }
        // an added flight, then two edits of it: undone to the start and redone, the later ones must find the same flight
        run {
            val before = parts(doc)
            val had = doc.flights.toSet()
            val whys = ArrayList<String>()
            doc.edits.run(UnitLife.addFlight(doc, sq, 2, 0, now + AirOps.HOUR_MS))?.let { whys += it }
            val nf = doc.flights.firstOrNull { it !in had }
            if (nf == null) whys += "no new flight" else {
                doc.edits.run(AirOps.setAircraft(doc, nf, 4))?.let { whys += it }
                if (nf.fuelInitial.take(4).any { it <= 0 }) whys += "a new aircraft has no fuel"
                doc.edits.run(AirOps.setMission(doc, nf, 3))?.let { whys += it }
            }
            val after = parts(doc)
            repeat(3) { doc.edits.undo() }
            same(before, parts(doc))?.let { whys += "undo: $it" }
            repeat(3) { doc.edits.redo() }
            same(after, parts(doc))?.let { whys += "redo: $it" }
            repeat(3) { doc.edits.undo() }
            appendLine((if (whys.isEmpty()) "PASS" else "FAIL") + ": a flight added, then changed twice: undone and redone as a whole${whys.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""}")
        }
        // every flight's route: a time, a place, a speed, a station and a new waypoint; the times never run backwards
        run {
            var made = 0; var no = 0
            val bad = ArrayList<String>()
            fun cells(f: CmdFlight) = f.waypoints.map { Triple(it.arrive, it.gridX, it.gridY) }
            for (f in doc.flights.filter { it.waypoints.size >= 4 && AirOps.runsForward(it.waypoints) }) {
                val ws = f.waypoints
                val n = (1 until ws.size).firstOrNull { ws[it].arrive == 0L } ?: ws.size
                for (i in listOf(1, 2, n / 2, n - 1).distinct().filter { it in 1 until n }) {
                    val w = ws[i]
                    val kts = (AirOps.legKts(ws, i) ?: 350.0).coerceIn(60.0, 1500.0)
                    val edits = listOf<Pair<String, () -> CommandEdit>>(
                        "time" to { AirOps.setArrival(doc, f, i, w.arrive + 120_000, true) }, "place" to { AirOps.moveWaypoint(doc, f, i, w.gridX + 4, w.gridY + 3, true) },
                        "speed" to { AirOps.setLegSpeed(doc, f, i, kts * 1.1) }, "station" to { AirOps.setStation(doc, f, i, 300_000) }, "new" to { AirOps.insertWaypoint(doc, f, i) },
                    )
                    for ((what, e) in edits) {
                        val was = cells(f)
                        val locks = ws.withIndex().filter { AirOps.timeLocked(it.value) && it.index != i }.map { it.value to it.value.arrive }
                        val tail = ws.drop(n).map { it to it.arrive }
                        val speeds = AirOps.legSpeeds(ws)
                        if (doc.edits.run(e()) != null) { no++; if (cells(f) != was) bad += "$what ${i + 1} of ${doc.callsign(f)}: refused, yet changed"; continue }
                        made++
                        val free = locks.isEmpty() && what != "new"
                        val now2 = AirOps.legSpeeds(ws)
                        val why = when {
                            !AirOps.runsForward(ws) -> "backwards"
                            locks.any { (x, t) -> x.arrive != t } -> "a locked time moved"
                            tail.any { (x, t) -> x.arrive != t } -> "an untimed waypoint got a time"
                            what == "speed" && kotlin.math.abs(now2[i] - kts * 1.1) > kts * 0.01 -> "flown at ${now2[i]}, not ${kts * 1.1}"
                            free && (1 until n).any { k -> (what != "speed" || k != i) && ws[k].arrive > 0 && speeds[k] > 60 && kotlin.math.abs(now2[k] - speeds[k]) > speeds[k] * 0.02 } -> "a free leg's speed changed"
                            else -> null
                        }
                        if (why != null) bad += "$what ${i + 1} of ${doc.callsign(f)}: $why"
                        doc.edits.undo()
                        if (cells(f) != was) bad += "$what ${i + 1} of ${doc.callsign(f)}: not undone"
                    }
                }
            }
            appendLine((if (bad.isEmpty() && made > 0) "PASS" else "FAIL") + ": $made route edits on every flight keep the locks and run forward, $no refused${if (bad.isNotEmpty()) " (${bad.size} bad: ${bad.take(6)})" else ""}")
        }
        check("shift ${doc.callsign(fw)} by +30 min", { AirOps.shiftTimes(doc, listOf(fw), 1_800_000, "Shift") })
        val ld = doc.flights.firstOrNull { f -> UnitClasses.of(doc).hardpoints(f.type).any { it.loadable } }
        if (ld != null) {
            val h = UnitClasses.of(doc).hardpoints(ld.type).first { it.loadable }
            val (w, max) = h.allowed.first()
            check("hardpoint ${h.n} of ${doc.callsign(ld)} carries ${UnitClasses.of(doc).weaponName(w)} × $max", { AirOps.setStore(doc, ld, (0 until ld.aircraft).toSet(), h.n, w, max) })
            refused("99 of weapon 1 on hardpoint ${h.n}") { AirOps.setStore(doc, ld, setOf(0), h.n, 1, 99) }
            val taken = doc.flights.first { it !== ld }
            refused("a callsign another flight flies") { AirOps.setCallsign(doc, ld, taken.callsignId, taken.callsignNum) }
        }
        val cls = UnitClasses.of(doc)
        val other = doc.objectives.firstOrNull { o -> cls.clsOfType(o.type)?.type == 1 && o.id != sq.airbaseId && AirOps.allied(doc, sq.owner, doc.ownerNow(o)) }
        if (other != null) check("move ${AirOps.nameOf(doc, sq)} to ${GroundOps.objName(doc, other)} with its flights", { GroundOps.moveBase(doc, sq, other) }) {
            val (x, y) = GroundOps.objCell(other)
            val si = doc.squadInfo(sq)
            val f = doc.flights.filter { it.squadronId == sq.id }
            when {
                sq.x != x || sq.y != y -> "the squadron is not on it"
                f.any { it.waypoints.firstOrNull()?.let { w -> w.gridX != x || w.gridY != y || w.targetId != other.id } == true } -> "a flight's take-off did not follow"
                si == null || si.airbaseName.text != GroundOps.objName(doc, other) -> "the header's row did not follow"
                else -> null
            }
        }
        check("resupply every squadron", { UnitBulk.resupplyAll(doc) })
        val bde = doc.brigades.first { it.elements.size < 5 }
        val free = doc.battalions.firstOrNull { it.parentId.isNone && AirOps.allied(doc, it.owner, bde.owner) && cls.clsOfType(it.type)?.sub != GroundOps.SUB_AIR_DEFENCE }
        if (free != null) check("battalion ${free.nameId} joins brigade ${bde.nameId}", { GroundOps.setBrigade(doc, free, bde) }) {
            if (free.id !in bde.elements || free.parentId != bde.id || free.unitFlags and GroundOps.U_PARENT != 0) "the link is not both ways" else null
        }
        val type = cls.typesOf(UnitKind.BATTALION).first().type
        check("add a battalion", { UnitLife.addBattalion(doc, type, bde.owner, bde.x + 2, bde.y, null) })
        check("delete brigade ${bde.nameId}, keeping its battalions", { UnitLife.delete(doc, bde) }) {
            if (doc.battalions.any { it.parentId == bde.id }) "a battalion still names it" else null
        }
        check("clone task force", { UnitLife.clone(doc, doc.taskForces.first(), doc.taskForces.first().x + 3 to doc.taskForces.first().y) })
        // orders, halt and the planning flags
        val walker = doc.battalions.firstOrNull { it.waypoints.size >= 2 } ?: doc.battalions.first()
        check("halt ${AirOps.nameOf(doc, walker)} (${walker.waypoints.size} waypoints)", { GroundOps.halt(doc, listOf(walker)) }) {
            when {
                walker.waypoints.isNotEmpty() || walker.currentWp != 0 -> "its route is still there"
                walker.destX != walker.x + 1 || walker.destY != walker.y + 1 -> "its destination is not its own cell"
                walker.unitFlags and (GroundOps.U_MOVING or GroundOps.U_TEMP_DEST) != 0 -> "still moving or with a temporary destination"
                else -> null
            }
        }
        val bde2 = doc.brigades.firstOrNull { b -> doc.battalionsOf(b).size >= 2 }
        val own = bde2?.let { b -> doc.objectives.filter { doc.ownerNow(it) == b.owner }.minByOrNull { o -> GroundOps.objCell(o).let { (x, y) -> kotlin.math.hypot((x - b.x).toDouble(), (y - b.y).toDouble()) } } }
        if (bde2 != null && own != null) {
            check("brigade ${bde2.nameId} ordered to defend ${GroundOps.objName(doc, own)}, its battalions too", { GroundOps.giveOrders(doc, bde2, 6, own, battalionsToo = true) }) {
                val els = doc.battalionsOf(bde2)
                when {
                    bde2.aobj != own.id || bde2.orders != 6 || bde2.unitFlags and GroundOps.U_ORDERED == 0 -> "the brigade's orders are not set"
                    els.any { GroundOps.setByHq(it) && (it.aobj != own.id || it.unitFlags and GroundOps.U_ORDERED == 0) } -> "a battalion set by HQ did not take them"
                    bde2.waypoints.isNotEmpty() -> "the brigade kept its old route"
                    else -> null
                }
            }
            check("brigade ${bde2.nameId} ordered as BMS does (its battalions left for it to hand out)", { GroundOps.giveOrders(doc, bde2, 3, own, battalionsToo = false) }) {
                if (doc.battalionsOf(bde2).any { it.unitFlags and GroundOps.U_ASSIGNED != 0 }) "a battalion is still assigned" else null
            }
            val enemy = doc.objectives.firstOrNull { doc.ownerNow(it) != bde2.owner && doc.ownerNow(it) != 0 }
            if (enemy != null) refused("Defend for an objective of another team") { GroundOps.giveOrders(doc, bde2, 6, enemy, battalionsToo = false) }
        }
        val ad = UnitBulk.battalionsOfRole(doc, -1, artillery = false)
        if (ad.isNotEmpty()) {
            val on = ad.any { GroundOps.setByHq(it) }
            check("${if (on) "Held" else "Back to their HQ"}: every air-defence battalion (${ad.size})", { UnitBulk.holdFor(doc, -1, artillery = false, hold = on) }) {
                if (ad.any { GroundOps.setByHq(it) == on }) "a battalion was left out" else null
            }
        }
        check("Set by HQ off for ${AirOps.nameOf(doc, sq)}", { GroundOps.setFlag(doc, listOf(sq), GroundOps.U_NOT_BY_HQ, GroundOps.setByHq(sq), "Set by HQ") }) {
            if (doc.squadInfo(sq)?.flags != sq.unitFlags) "the header's row did not follow" else null
        }
        // an off-map squadron without NoPlan: found by the checks, and their fix sets it
        val off = doc.squadrons.firstOrNull { GroundOps.offMap(doc, it) }
        if (off == null) appendLine("note: no off-map squadron in ${doc.file.name}: the off-map NoPlan check not exercised on it")
        else {
            val start = parts(doc)
            if (off.unitFlags and GroundOps.U_NO_PLANNING != 0) doc.edits.run(GroundOps.setFlag(doc, listOf(off), GroundOps.U_NO_PLANNING, false, "NoPlan off"))
            val found = UnitChecks.run(doc).firstOrNull { it.unit == off.id && it.text.contains("off the map") }
            val why = found?.fix?.let { doc.edits.run(it(doc)) }
            appendLine((if (found != null && why == null && off.unitFlags and GroundOps.U_NO_PLANNING != 0) "PASS" else "FAIL") + ": an off-map squadron without NoPlan is found (${found?.text ?: "not found"}) and its fix sets NoPlan${why?.let { " ($it)" } ?: ""}")
            while (same(start, parts(doc)) != null && doc.edits.undo()) Unit
        }
        // where a flight is at the clock: sent off by a shift, brought back, an altitude typed
        val parked = doc.flights.firstOrNull { f -> FlightState.phase(doc, f) == FlightState.Phase.PARKED && f.waypoints.size >= 4 && f.waypoints[0].depart > now && f.currentWp == 1 && f.waypoints[2].arrive > f.waypoints[1].depart && f.waypoints[2].gridZ != 0 }
        if (parked == null) appendLine("FAIL: no parked flight to shift")
        else {
            val w = parked.waypoints
            val off = -(w[0].depart - now) - ((w[1].depart - w[0].depart) + (w[2].arrive - w[1].depart) / 2)
            fun state() = listOf(parked.currentWp, parked.x, parked.y, parked.zBits, parked.z2Bits, parked.unitFlags, parked.baseFlags, parked.tactic, parked.moved, parked.lastDirection, parked.fuelBurnt, parked.evalFlags, parked.lastMove, parked.lastCheck, parked.lastCombat)
            val was = state()
            check("shift ${doc.callsign(parked)} so it is on its third leg at the start", { AirOps.shiftTimes(doc, listOf(parked), off, "Shift") }) {
                when {
                    parked.currentWp != 3 -> "it flies to waypoint ${parked.currentWp}"
                    parked.z >= 0 || parked.zBits != parked.z2Bits -> "altitude ${-parked.z} / ${-Float.fromBits(parked.z2Bits)}"
                    parked.unitFlags and GroundOps.U_MOVING == 0 || parked.baseFlags and 1 == 0 || parked.tactic != 9 -> "not marked under way"
                    listOf(parked.lastMove, parked.lastCheck, parked.lastCombat).any { it != now } -> "its times are not the clock"
                    parked.fuelBurnt <= 0 -> "no fuel burnt"
                    parked.x == w[0].gridX && parked.y == w[0].gridY -> "still at its base"
                    else -> null.also { appendLine("  ${FlightState.words(doc, parked)}; ${parked.fuelBurnt} lb burnt") }
                }
            }
            check("shift it off and back again", { Edits.group("Shift", listOf(AirOps.shiftTimes(doc, listOf(parked), off, "Shift"), AirOps.shiftTimes(doc, listOf(parked), -off, "Shift"))) }) {
                if (state() == was) null else "it differs from the parked flight BMS wrote: ${was.zip(state()).withIndex().filter { it.value.first != it.value.second }.map { "${it.index}: ${it.value.first} → ${it.value.second}" }}"
            }
            check("an altitude typed for it in the air", { Edits.group("Altitude", listOf(AirOps.shiftTimes(doc, listOf(parked), off, "Shift"), AirOps.field(doc, parked, "Altitude") { FlightState.setAltitude(this, 12_300.0) }, AirOps.setLegSpeed(doc, parked, 4.coerceAtMost(w.size - 1), 400.0))) }) {
                if (FlightState.altitudeFt(parked) != 12_300 || parked.zBits != parked.z2Bits) "it reads ${FlightState.altitudeFt(parked)}" else null
            }
        }
        check("every flight placed by the clock (${doc.flights.size})", { UnitBulk.placeFlights(doc) }) { doc.flights.firstOrNull { FlightState.misplaced(doc, it) }?.let { "${doc.callsign(it)} is misplaced" } }

        // speeds: ships and ground units crawl, aircraft do not
        doc.units.filter { (it is CmdTaskForce || it is CmdGroundUnit) && it.waypoints.size >= 2 && AirOps.legNm(it.waypoints, 1) > 1 }.groupBy { it.kind }.values.map { it.first() }.forEach { u ->
            check("${AirOps.nameOf(doc, u)} (${u.kind.name.lowercase()}) at 6 kt", { AirOps.setLegSpeed(doc, u, 1, 6.0) }) {
                val k = AirOps.legKts(u.waypoints, 1)
                if (k == null || k !in 5.8..6.1) "the leg is flown at $k kt" else null
            }
        }
        doc.battalions.firstOrNull { it.waypoints.size < 2 && GroundOps.subOf(doc, it) !in setOf(GroundOps.SUB_AIR_DEFENCE) }?.let { b ->
            check("a two-point route for ${AirOps.nameOf(doc, b)}, flown at 3 kt", { Edits.group("Route", listOf(AirOps.insertWaypoint(doc, b, -1, b.x to b.y), AirOps.insertWaypoint(doc, b, 0, b.x + 6 to b.y), AirOps.setLegSpeed(doc, b, 1, 3.0))) }) {
                val k = AirOps.legKts(b.waypoints, 1)
                if (k == null || k !in 2.9..3.1) "the leg is at $k kt" else null
            }
        }
        refused("20 knots for an aircraft") { AirOps.setLegSpeed(doc, fw, 1, 20.0) }

        // callsigns: any word of the theater
        val usual = cls.callsignRange(fw.type)
        val words = CommandIds.callsignWords(doc)
        val far = words.lastOrNull { (id, _) -> (usual == null || id !in usual) && CommandIds.callsignNumber(doc, id) != null }
        if (far != null) check("${doc.callsign(fw)} flies as \"${far.second}\" (word ${far.first} of ${words.size}, outside its class's $usual)", { AirOps.setCallsign(doc, fw, far.first, CommandIds.callsignNumber(doc, far.first)!!) }) {
            if (doc.plt!!.callsigns[far.first] and (1 shl (fw.callsignNum - 1)) == 0) "not marked in use in the pilots' part" else null
        }
        refused("a callsign word the theater does not have") { AirOps.setCallsign(doc, fw, 250, 1) }

        // a store the squadron has run out of: allowed, found, its fix stocks it
        val armed = doc.flights.firstOrNull { f -> val s = doc.squadronOf(f); s != null && AirOps.outOfStock(doc, f).isEmpty() && AirOps.loadoutOf(f, 0)?.let { l -> cls.hardpoints(f.type).any { h -> h.fixed == null && l.counts[h.n] > 0 && (cls.storesTemplate(s.type)?.get(l.weapons[h.n]) ?: 0) > 0 } } == true }
        if (armed == null) appendLine("note: no flight with a tracked store: the none-in-stock check not exercised")
        else {
            val s = doc.squadronOf(armed)!!
            val l = AirOps.loadoutOf(armed, 0)!!
            val h = cls.hardpoints(armed.type).first { h -> h.fixed == null && l.counts[h.n] > 0 && (cls.storesTemplate(s.type)?.get(l.weapons[h.n]) ?: 0) > 0 }
            val w = l.weapons[h.n]
            check("${doc.callsign(armed)} loads ${cls.weaponName(w)} its squadron has none of", { Edits.group("No stock", listOf(GroundOps.setStore(doc, s, w, 0), AirOps.setStore(doc, armed, setOf(0), h.n, 0, 0), AirOps.setStore(doc, armed, setOf(0), h.n, w, l.counts[h.n]))) }) {
                val found = UnitChecks.run(doc).firstOrNull { it.unit == armed.id && it.text.contains("none in stock") }
                if (w !in AirOps.outOfStock(doc, armed)) "not found out of stock" else if (found?.fix == null) "the checks do not say so" else null.also { appendLine("  ${found.text}") }
            }
            check("its fix", { Edits.group("Stock", listOf(GroundOps.setStore(doc, s, w, 0), object : CommandEdit by Edits.failing("", "uni", "") {
                var e: CommandEdit? = null
                override fun apply(doc: CommandSave) { e = UnitChecks.run(doc).first { it.unit == armed.id && it.text.contains("none in stock") }.fix!!(doc).also { it.apply(doc) } }
                override fun undo(doc: CommandSave) { e?.undo(doc) }
            })) }) { if (AirOps.outOfStock(doc, armed).isNotEmpty() || s.store(w) == 0) "still none in stock" else null }
        }

        // a squadron off the map and a flight of it
        check("add a squadron off the map", { UnitLife.addSquadron(doc, sq.type, UnitLife.OffMap, sq.owner) }) {
            val n = doc.squadrons.last { it.type == sq.type && it.airbaseId.isNone }
            val si = doc.squadInfo(n)
            when {
                !GroundOps.offMap(doc, n) || !GroundOps.outside(doc, n.x, n.y) -> "it stands at ${n.x},${n.y}"
                n.unitFlags and GroundOps.U_NO_PLANNING == 0 -> "NoPlan is not set"
                n.destX != n.x || n.destY != n.y -> "its destination is ${n.destX},${n.destY}"
                n.pilots.size != 48 || n.stores.all { it.toInt() == 0 } -> "no pilots or stores"
                si == null || si.flags != n.unitFlags -> "its header row does not follow"
                UnitChecks.run(doc).any { it.unit == n.id } -> UnitChecks.run(doc).first { it.unit == n.id }.text
                else -> null.also { appendLine("  at ${n.x},${n.y} of ${doc.cmp?.theaterSizeX}, flags 0x${n.unitFlags.toString(16)}, \"${si.airbaseName.text}\"") }
            }
        }
        doc.edits.run(UnitLife.addSquadron(doc, sq.type, UnitLife.OffMap, sq.owner))
        doc.squadrons.last { it.type == sq.type && it.airbaseId.isNone }.let { n ->
            check("add a flight to it", { UnitLife.addFlight(doc, n, 2, 0, now + AirOps.HOUR_MS) }) {
                val f = doc.flights.last { it.squadronId == n.id }
                val a = f.waypoints.first()
                if (GroundOps.outside(doc, a.gridX, a.gridY) || a.targetId != n.id || a.gridZ == 0) "it starts at ${a.gridX},${a.gridY} ${a.gridZ * 10} ft" else null
            }
        }
        doc.edits.undo()

        // the missions a squadron takes
        val hot = doc.squadrons.firstOrNull { it.ver >= 101 && GroundOps.classRating(doc, it, GroundOps.ROLE_SEAD) >= GroundOps.LEAST_RATING }
        if (hot == null) appendLine("FAIL: no squadron rated for SEAD")
        else {
            check("only SEAD for ${AirOps.nameOf(doc, hot)}", { GroundOps.onlyRole(doc, hot, GroundOps.ROLE_SEAD) }) {
                val r = (1 until GroundOps.ROLES.size).associateWith { GroundOps.rating(doc, hot, it) }
                if (r.any { (k, v) -> (k == GroundOps.ROLE_SEAD) != (v >= GroundOps.LEAST_RATING) } || r[GroundOps.ROLE_SEAD] != GroundOps.classRating(doc, hot, GroundOps.ROLE_SEAD)) "$r" else null
            }
            check("SEAD at 30, then back to normal", { Edits.group("Ratings", listOf(GroundOps.setRating(doc, hot, GroundOps.ROLE_SEAD, 30), GroundOps.clearRatings(doc, hot))) }) {
                if (hot.campSpecificRating.any { it.toInt() and 0xFF != GroundOps.NO_RATING }) "a rating stayed" else null
            }
        }
        doc.squadrons.firstOrNull { GroundOps.classRating(doc, it, GroundOps.ROLE_SEAD) < GroundOps.LEAST_RATING }?.let { s -> refused("only SEAD for ${AirOps.nameOf(doc, s)}, not rated for it") { GroundOps.onlyRole(doc, s, GroundOps.ROLE_SEAD) } }

        // brigades in bulk
        for (team in doc.brigades.map { it.owner }.distinct()) for (o in UnitBulk.BRIGADE_ORDERS) {
            val plan = UnitBulk.planBrigades(doc, team, o, keep = false)
            if (plan.give.isEmpty()) { appendLine("note: ${doc.teamName(team)}, ${GroundOps.ORDERS[o]}: no suitable objective (${plan.without} brigades)"); continue }
            check("${doc.teamName(team)}: ${GroundOps.ORDERS[o]} for ${plan.give.size} brigades on ${plan.give.map { it.second.id }.distinct().size} objectives", { UnitBulk.orderBrigades(doc, plan, o, battalionsToo = true) }) {
                val bad = plan.give.firstOrNull { (b, ob) -> b.orders != o || b.aobj != ob.id || (doc.ownerNow(ob) == b.owner) == (o == 1) }
                bad?.let { "brigade ${it.first.nameId} did not take them" }
            }
        }
        // (the save's battalions are mostly in brigades: two brigades a team are emptied first)
        val emptied = doc.brigades.filter { it.elements.size >= 2 }.groupBy { it.owner }.values.flatMap { it.take(2) }
        doc.edits.run(Edits.group("Brigades emptied", emptied.flatMap { b -> b.elements.mapNotNull { doc.unit(it) as? CmdBattalion }.map { GroundOps.setBrigade(doc, it, null) } }))?.let { appendLine("FAIL: emptying brigades: $it") }
        for (team in doc.battalions.map { it.owner }.distinct()) {
            val plan = UnitBulk.planLoose(doc, team, 40, make = true)
            if (plan.join.isEmpty() && plan.fresh.isEmpty()) continue
            val moved = plan.join.map { it.first } + plan.fresh.flatten()
            check("${doc.teamName(team)}: ${plan.join.size} loose battalions join a brigade, ${plan.fresh.sumOf { it.size }} make ${plan.fresh.size} new, ${plan.left} left", { UnitBulk.gatherLoose(doc, plan) }) {
                when {
                    doc.brigades.any { it.elements.size > UnitBulk.BRIGADE_SIZE } -> "a brigade has more than five"
                    moved.any { b -> val br = doc.unit(b.parentId) as? CmdBrigade; br == null || b.id !in br.elements || br.owner != b.owner } -> "a link is not both ways"
                    moved.any { GroundOps.subOf(doc, it) == GroundOps.SUB_AIR_DEFENCE } -> "an air-defence battalion was taken"
                    else -> UnitChecks.run(doc).firstOrNull { it.group == "Brigades" }?.text
                }
            }
        }
        if (emptied.isNotEmpty()) doc.edits.undo()
        val issues = UnitChecks.run(doc)
        appendLine("unit checks: ${issues.size} issues (${issues.count { it.fix != null }} with a fix): " + issues.groupBy { it.group }.entries.joinToString { "${it.key} ${it.value.size}" })
        if (issues.any { it.fix != null }) {
            val before = issues.count { it.fix != null }
            val why = doc.edits.run(UnitChecks.fixAll(doc))
            val after = UnitChecks.run(doc).count { it.fix != null }
            val bad = rereads(doc, set)
            appendLine((if (why == null && after < before && bad == null) "PASS" else "FAIL") + ": fix all: $before fixable → $after${why?.let { " ($it)" } ?: ""}${bad?.let { " ($it)" } ?: ""}")
            doc.edits.undo()
            appendLine((if (same(orig, parts(doc)) == null) "PASS" else "FAIL") + ": undo of fix all gives the parts back")
        }
        // all at once, saved as a copy and read from disk
        val target = File(doc.file.absoluteFile.parentFile, "RT units.cam")
        listOf(UnitLife.addFlight(doc, sq, 4, 0, now + 2 * AirOps.HOUR_MS), UnitLife.clone(doc, fl), AirOps.setArrival(doc, fw, 2, fw.waypoints[2].arrive + later / 2, true), UnitBulk.resetSpotted(doc))
            .forEach { e -> doc.edits.run(e)?.let { appendLine("FAIL: $it") } }
        val r = CommandWriter.saveAs(doc, target, replace = true)
        if (!r.ok) appendLine("FAIL: save as ${target.name}: ${r.message}")
        else {
            val back = CommandSave.open(target, set)
            val d = same(parts(doc).filterKeys { it != "cmp" }, parts(back).filterKeys { it != "cmp" })
            appendLine((if (d == null && back.flights.size == doc.flights.size) "PASS" else "FAIL") + ": four edits saved as ${target.name} and read from disk: ${back.flights.size} flights${d?.let { ", $it" } ?: ", parts as edited"}")
            r.companions.forEach { File(target.parentFile, it).delete() }
            target.delete()
        }
        while (doc.edits.undo()) Unit
        appendLine((if (same(orig, parts(doc)) == null) "PASS" else "FAIL") + ": every edit undone gives the original parts")
    }

    fun facts(set: Theaters.TheaterSet, folders: List<File>): String = buildString {
        appendLine("## unit facts")
        val rosterByCount = HashMap<Int, HashMap<Int, Int>>()
        val notDepartedWp = HashMap<Int, Int>()
        val notDepartedAtWp0 = intArrayOf(0, 0)
        val fuelInit = HashMap<Int, Int>()
        val loadouts = HashMap<Int, Int>()
        val strength = intArrayOf(0, 0)
        val sqPos = intArrayOf(0, 0)
        val battDest = HashMap<String, Int>()
        val battParentFlag = HashMap<String, Int>()
        val skills = HashMap<Int, Int>()
        val status = HashMap<Int, Int>()
        val pltBits = intArrayOf(0, 0)
        val fuelRatio = ArrayList<Double>()
        val names = ArrayList<String>()
        val forms = HashMap<Int, Int>()
        val locks = intArrayOf(0, 0)
        val zs = ArrayList<String>()
        // the planning flags by kind: NoPlan (0x10), not set by HQ (0x80), temporary destination / locked (0x1000000)
        val planFlags = java.util.TreeMap<String, IntArray>()
        val offMapSq = intArrayOf(0, 0)
        val offMapNames = ArrayList<String>()
        val groundOrders = java.util.TreeMap<String, Int>()
        // BMS's own flights placed by the clock as the editor does it, against what BMS wrote
        val placed = java.util.TreeMap<String, Int>()
        val cellsOff = ArrayList<Double>(); val ftOff = ArrayList<Int>(); val burntRatio = ArrayList<Double>()
        val texSets = java.util.TreeMap<Int, Int>()
        val findings = java.util.TreeMap<String, Int>()
        var saves = 0
        for (dir in folders) for (f in dir.listFiles()?.filter { it.isFile && ShippedSaves.isSave(it) }.orEmpty().sortedBy { it.name.lowercase() }) {
            val doc = CommandSave.open(f, set)
            if (doc.uni?.editable != true) continue
            saves++
            val now = doc.cmp?.currentTime ?: 0L
            val cls = UnitClasses.of(doc)
            for (fl in doc.flights) {
                val n = fl.aircraft
                rosterByCount.getOrPut(n) { HashMap() }.merge(fl.roster, 1, Int::plus)
                fl.waypoints.forEach { w -> forms.merge(w.formation, 1, Int::plus); if (w.flags and 0x4000L != 0L) locks[0]++; if (w.flags and 0x8000L != 0L) locks[1]++ }
                if (zs.size < 8) zs += "z=${fl.z} wp${fl.currentWp} gz=${fl.waypoints.getOrNull(fl.currentWp - 1)?.gridZ}"
                loadouts.merge(fl.loadouts.size, 1, Int::plus)
                fl.fuelInitial.take(n).forEach { fuelInit.merge((it / 500) * 500, 1, Int::plus) }
                val w0 = fl.waypoints.firstOrNull()
                if (w0 != null && w0.depart > now) {
                    notDepartedWp.merge(fl.currentWp, 1, Int::plus)
                    notDepartedAtWp0[if (fl.x == w0.gridX && fl.y == w0.gridY) 0 else 1]++
                }
            }
            if (now > 0) for (fl in doc.flights) {
                fl.texSet.take(fl.aircraft).forEach { texSets.merge(it, 1, Int::plus) }
                val phase = FlightState.phase(doc, fl)
                // BMS moves a flight only every so often: one it has not looked at since its take-off is still parked
                if (fl.waypoints.isEmpty() || phase == FlightState.Phase.OVER || (phase == FlightState.Phase.AIRBORNE) != (fl.unitFlags and GroundOps.U_MOVING != 0)) { placed.merge("$phase, not compared", 1, Int::plus); continue }
                val was = listOf(fl.currentWp, fl.unitFlags, fl.baseFlags, fl.tactic, fl.evalFlags, fl.lastMove, fl.lastCheck, fl.lastCombat)
                val x = fl.x; val y = fl.y; val alt = FlightState.altitudeFt(fl); val burnt = fl.fuelBurnt
                placed.merge("$phase", 1, Int::plus)
                if (doc.edits.run(AirOps.placeByClock(doc, fl)) != null) { placed.merge("$phase refused", 1, Int::plus); continue }
                val names = listOf("current wp", "unit flags", "base flags", "tactic", "eval flags", "last move", "last check", "last combat")
                was.zip(listOf(fl.currentWp, fl.unitFlags, fl.baseFlags, fl.tactic, fl.evalFlags, fl.lastMove, fl.lastCheck, fl.lastCombat)).forEachIndexed { i, (a, b) -> if (if (i >= 5) kotlin.math.abs(a.toLong() - b.toLong()) > 60_000 else a != b) placed.merge("$phase: ${names[i]} differs", 1, Int::plus) }
                val d = kotlin.math.hypot((fl.x - x).toDouble(), (fl.y - y).toDouble())
                if (phase == FlightState.Phase.PARKED) { if (d > 0 || FlightState.altitudeFt(fl) != alt || fl.fuelBurnt != burnt) placed.merge("$phase: place, altitude or fuel differs", 1, Int::plus) }
                else { cellsOff += d; ftOff += kotlin.math.abs(FlightState.altitudeFt(fl) - alt); if (burnt > 0) burntRatio += fl.fuelBurnt.toDouble() / burnt }
                doc.edits.undo()
            }
            UnitChecks.run(doc).groupBy { it.group + ": " + (if (it.text.contains("none in stock")) "none in stock" else if (it.text.contains("under way")) "misplaced" else "other") }.forEach { (k, v) -> findings.merge(k, v.size, Int::plus) }
            for (sq in doc.squadrons) {
                val si = doc.squadInfo(sq)
                if (si != null) {
                    strength[if (si.currentStrength == UnitClasses.rosterTotal(sq.roster)) 0 else 1]++
                    val cx = (si.y / CELL).toInt(); val cy = (si.x / CELL).toInt()
                    sqPos[if (cx == sq.x && cy == sq.y) 0 else 1]++
                    if (names.size < 6) names += "${si.squadronName.text} @ ${si.airbaseName.text} icon ${si.airbaseIcon} desc ${si.descriptionIndex} type ${sq.type} flags ${si.flags.toString(16)}/${sq.unitFlags.toString(16)}"
                }
                cls.ucd(sq)?.int("Fuel")?.takeIf { it > 0 }?.let { if (fuelRatio.size < 30) fuelRatio += sq.fuel.toDouble() / it }
                sq.pilots.forEach { p -> skills.merge(p.skillAndRating, 1, Int::plus); status.merge(p.status, 1, Int::plus) }
            }
            for (u in doc.units) {
                val c = planFlags.getOrPut(u.kind.name.lowercase()) { IntArray(4) }
                c[0]++
                if (u.unitFlags and GroundOps.U_NO_PLANNING != 0) c[1]++
                if (u.unitFlags and GroundOps.U_NOT_BY_HQ != 0) c[2]++
                if (u.unitFlags and GroundOps.U_TEMP_DEST != 0) c[3]++
                if (u is CmdGroundUnit) groundOrders.merge("${u.kind.name.lowercase()} ${GroundOps.ORDERS.getOrElse(u.orders) { "${u.orders}" }}${if (u.aobj.isNone) "" else " +obj"}", 1, Int::plus)
            }
            for (sq in doc.squadrons) if (GroundOps.offMap(doc, sq)) {
                offMapSq[if (sq.unitFlags and GroundOps.U_NO_PLANNING != 0) 0 else 1]++
                if (offMapNames.size < 6) offMapNames += "${f.name}: ${AirOps.nameOf(doc, sq)} \"${doc.squadInfo(sq)?.airbaseName?.text}\" icon ${doc.squadInfo(sq)?.airbaseIcon} cell ${sq.x},${sq.y} base ${sq.airbaseId} flags 0x${sq.unitFlags.toString(16)}"
            }
            for (b in doc.battalions) {
                battDest.merge("${b.destX - b.x},${b.destY - b.y}", 1, Int::plus)
                battParentFlag.merge("${if (b.parentId.isNone) "free" else "inBrigade"} parent=${b.unitFlags and 0x20 != 0}", 1, Int::plus)
            }
            val plt = doc.plt
            if (plt != null) {
                val want = CommandIds.callsignUsage(doc)
                pltBits[if (want.contentEquals(plt.callsigns)) 0 else 1]++
            }
        }
        appendLine("saves read: $saves")
        appendLine("flight roster by aircraft count: " + rosterByCount.toSortedMap().entries.joinToString { (n, m) -> "$n ac → " + m.entries.sortedByDescending { it.value }.take(4).joinToString("/") { "${it.key}×${it.value}" } })
        appendLine("loadouts per flight: $loadouts")
        appendLine("fuel_initial per seat (500 lb bins): " + fuelInit.toSortedMap().entries.take(20).joinToString { "${it.key}:${it.value}" })
        appendLine("not departed: current_wp $notDepartedWp; at wp0 cell ${notDepartedAtWp0[0]}, elsewhere ${notDepartedAtWp0[1]}")
        appendLine("squad info strength = roster total: ${strength[0]} yes / ${strength[1]} no; position = cell: ${sqPos[0]} / ${sqPos[1]}")
        names.forEach { appendLine("  squad info: $it") }
        appendLine("squadron fuel / UCD Fuel: " + fuelRatio.joinToString { "%.3f".format(it) })
        appendLine("battalion dest − cell: " + battDest.entries.sortedByDescending { it.value }.take(6).joinToString { "${it.key}×${it.value}" })
        appendLine("battalion parent flag: $battParentFlag")
        appendLine("pilot skill: " + skills.entries.sortedByDescending { it.value }.take(12).joinToString { "${it.key}×${it.value}" } + "; status $status")
        appendLine("waypoint formation bytes: " + forms.entries.sortedByDescending { it.value }.take(12).joinToString { "${it.key}×${it.value}" } + "; time locks ${locks[0]}, speed locks ${locks[1]}")
        appendLine("flight z: " + zs.joinToString("; "))
        fun <T : Comparable<T>> q(l: List<T>) = if (l.isEmpty()) "-" else l.sorted().let { "median ${it[it.size / 2]}, 90 % ${it[it.size * 9 / 10]}, most ${it.last()}" }
        appendLine("BMS's flights placed by the clock: $placed")
        appendLine("  airborne: cells off ${q(cellsOff)}; ft off ${q(ftOff)}; fuel burnt / BMS's ${q(burntRatio)}")
        appendLine("aircraft paint: $texSets")
        appendLine("unit checks on every save: $findings")
        appendLine("plt callsign bits as the flights say: ${pltBits[0]} yes / ${pltBits[1]} no")
        appendLine("planning flags (units / NoPlan / not set by HQ / temp dest·locked): " + planFlags.entries.joinToString { (k, c) -> "$k ${c[0]}/${c[1]}/${c[2]}/${c[3]}" })
        appendLine("off-map squadrons: ${offMapSq[0]} with NoPlan, ${offMapSq[1]} without")
        offMapNames.forEach { appendLine("  off map: $it") }
        appendLine("ground orders: " + groundOrders.entries.sortedByDescending { it.value }.take(16).joinToString { "${it.key}×${it.value}" })
    }

    private const val CELL = com.bmscompanion.desktop.bridge.CampaignArchive.FEET_PER_CELL
}
