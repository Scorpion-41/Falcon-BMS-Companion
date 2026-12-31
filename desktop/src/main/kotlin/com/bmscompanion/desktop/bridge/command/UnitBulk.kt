package com.bmscompanion.desktop.bridge.command

import kotlin.math.hypot

/**
 * The unit editor's operations on many units at once, each one undoable step: resupply every squadron, full
 * rosters, spotting reset, a team's units to another team, every squadron or battalion of a team from one class to
 * another, air-defence battalions on every objective of a kind, a team's air-defence or artillery battalions held where
 * they are, its brigades' orders, its loose battalions put in brigades, and every flight placed by the clock.
 */
object UnitBulk {
    /** Every squadron's stores as its class's template has them. */
    fun resupplyAll(doc: CommandSave): CommandEdit = UnitEdit.mutate("Resupply every squadron", doc) {
        val cls = UnitClasses.of(doc)
        var n = 0
        for (sq in doc.squadrons) { val t = cls.storesTemplate(sq.type) ?: continue; touch(sq); GroundOps.fillStores(sq, t); n++ }
        if (n == 0) UnitEdit.refuse("no squadron's class names a stores template")
    }

    /** Full rosters for every unit of [kinds] (squadrons: their header rows too). */
    fun fullRosters(doc: CommandSave, kinds: Set<UnitKind>): CommandEdit = UnitEdit.mutate("Full rosters", doc, setOf("uni", "cmp")) {
        val cls = UnitClasses.of(doc)
        for (u in doc.units.filter { it.kind in kinds && it.kind != UnitKind.FLIGHT && it.kind != UnitKind.PACKAGE }) {
            val r = cls.maxRoster(u.type)
            if (r == 0 || r == u.roster) continue
            touch(u); u.roster = r
            if (u is CmdSquadron) GroundOps.syncInfo(this, u)
        }
    }

    /** No unit spotted by anyone (BMS spots them again as the campaign runs). */
    fun resetSpotted(doc: CommandSave): CommandEdit = UnitEdit.mutate("Reset spotting", doc) {
        doc.units.filter { it.spotted != 0 || it.spotTime != 0L }.forEach { touch(it); it.spotted = 0; it.spotTime = 0 }
    }

    /** Every unit of team [from] becomes [to]'s (objectives and team relations are not changed). */
    fun changeTeam(doc: CommandSave, from: Int, to: Int): CommandEdit = UnitEdit.mutate("Units of team $from to team $to", doc, setOf("uni", "cmp")) {
        if (from == to) UnitEdit.refuse("choose two different teams")
        val us = doc.units.filter { it.owner == from }
        if (us.isEmpty()) UnitEdit.refuse("team $from has no units")
        us.forEach { touch(it); it.owner = to; if (it is CmdSquadron) GroundOps.syncInfo(this, it) }
    }

    /**
     * Every squadron (with its flights) or battalion of team [owner] (-1: every team) of class [fromType] becomes
     * [toType], at full strength of it.
     */
    fun changeClassAll(doc: CommandSave, kind: UnitKind, owner: Int, fromType: Int, toType: Int): CommandEdit = UnitEdit.mutate("Change every ${kind.name.lowercase()} of a class", doc, setOf("uni", "cmp")) {
        if (fromType == toType) UnitEdit.refuse("choose two different classes")
        val cls = UnitClasses.of(doc)
        val us = doc.units.filter { it.kind == kind && it.type == fromType && (owner < 0 || it.owner == owner) }
        if (us.isEmpty()) UnitEdit.refuse("no ${kind.name.lowercase()} of that class")
        val ft = if (kind == UnitKind.SQUADRON) cls.flightTypeFor(toType) else null
        for (u in us) {
            touch(u)
            u.type = toType; u.entityType = toType; u.roster = cls.maxRoster(toType)
            if (u is CmdSquadron) {
                cls.storesTemplate(toType)?.let { GroundOps.fillStores(u, it) }
                val fl = doc.flights.filter { it.squadronId == u.id }
                if (fl.isNotEmpty() && ft == null) UnitEdit.refuse("no flight class flies ${cls.leadVcd(toType)?.name ?: "the new aircraft"}, so the squadrons' flights could not follow")
                fl.forEach { f -> touch(f); f.type = ft!!; f.entityType = ft; f.roster = AirOps.flightRoster(cls, ft, f.aircraft.coerceAtLeast(1)); f.loadouts.clear(); f.loadouts += cls.bareLoadout(ft) }
                GroundOps.syncInfo(this, u)
            }
        }
    }

    /** What [addAirDefence] would do: the objectives it places on, and those it leaves out with why. */
    class AdPlan(val place: List<Pair<CmdObjective, Int>>, val skipped: List<Pair<CmdObjective, String>>)

    /**
     * Air-defence battalions of [types] (taken in turn) on every objective of class type [objType] team [owner] holds
     * now that has none sent to it yet; with [siteCheck] an objective whose SAM/AAA spots are fewer than the
     * battalion's vehicles is left out.
     */
    fun planAirDefence(doc: CommandSave, owner: Int, objType: Int, types: List<Int>, siteCheck: Boolean): AdPlan {
        val cls = UnitClasses.of(doc)
        val has = doc.battalions.filter { cls.clsOfType(it.type)?.sub == GroundOps.SUB_AIR_DEFENCE }.map { it.aobj }.toSet()
        val place = ArrayList<Pair<CmdObjective, Int>>()
        val skipped = ArrayList<Pair<CmdObjective, String>>()
        if (types.isEmpty()) return AdPlan(place, skipped)
        doc.objectives.filter { doc.ownerNow(it) == owner && cls.clsOfType(it.type)?.type == objType }.forEach { o ->
            if (o.id in has) { skipped += o to "has an air-defence battalion already"; return@forEach }
            val t = types[place.size % types.size]
            val why = if (siteCheck) GroundOps.siteShortfall(doc, t, o) else null
            if (why != null) skipped += o to why else place += o to t
        }
        return AdPlan(place, skipped)
    }

    fun addAirDefence(doc: CommandSave, owner: Int, plan: AdPlan): CommandEdit {
        if (plan.place.isEmpty()) return Edits.failing("Air defence", "uni", "no objective to place on")
        return Edits.group("Air defence on ${plan.place.size} objectives", plan.place.map { (o, t) ->
            val (x, y) = GroundOps.objCell(o)
            UnitLife.addBattalion(doc, t, owner, x, y, o, 9)
        })
    }

    /** The battalions of team [owner] (-1 every team) that are air defence ([artillery] false) or artillery, rockets and missiles. */
    fun battalionsOfRole(doc: CommandSave, owner: Int, artillery: Boolean): List<CmdBattalion> = doc.battalions.filter { b ->
        val sub = GroundOps.subOf(doc, b)
        (owner < 0 || b.owner == owner) && if (artillery) sub in GroundOps.SUB_ARTILLERY else sub == GroundOps.SUB_AIR_DEFENCE
    }

    /**
     * Every air-defence or artillery battalion of a team held where it is ([hold]) or handed back to its headquarters:
     * **Set by HQ** off (0x80 set) — `BattalionClass::SetUnitOrders` returns at once then, so no new orders move it.
     * Up to 1.4.4 this set NoPlan, which Falcon BMS 4.38.2 reads for squadrons only (relocation; GroundOps.U_NO_PLANNING).
     */
    fun holdFor(doc: CommandSave, owner: Int, artillery: Boolean, hold: Boolean): CommandEdit {
        val list = battalionsOfRole(doc, owner, artillery)
        val what = if (artillery) "artillery battalions" else "air-defence battalions"
        if (list.isEmpty()) return Edits.failing("Set by HQ", "uni", "there are no $what${if (owner >= 0) " of that team" else ""}")
        return GroundOps.setFlag(doc, list, GroundOps.U_NOT_BY_HQ, hold, "${if (hold) "Held" else "Back to their HQ"}: ${list.size} $what")
    }

    /** Every flight put where its route has it at the campaign's time, or on the ground when it is not off yet. */
    fun placeFlights(doc: CommandSave): CommandEdit = UnitEdit.mutate("Place every flight by the clock", doc) {
        if (doc.flights.isEmpty()) UnitEdit.refuse("the file has no flights")
        doc.flights.forEach { touch(it); FlightState.settle(doc, it) }
    }

    // ---------------------------------------------------------------- brigades

    /** The orders a team's brigades can be given in one go. */
    val BRIGADE_ORDERS = listOf(2, 6, 1, 0)

    private val CITY_TYPES = setOf(8, 28)
    /** `SecondaryObjPriority` of every theater's Falcon4.aii */
    private const val SECONDARY_PRIORITY = 15

    /**
     * The objectives BMS's ground tasking takes for [orders] (GroundTaskingManagerClass::GetAddBits): a linked one;
     * Secure and Defend a city or town of the team's own on the front or second line (Defend: the third too); Reserve
     * one behind the lines; Capture an enemy's on the lines.
     */
    fun objectivesFor(doc: CommandSave, owner: Int, orders: Int): List<CmdObjective> {
        val (front, second, third) = ObjectiveBulk.lines(doc)
        val near = front + second
        fun city(o: CmdObjective) = UnitClasses.of(doc).clsOfType(o.type)?.type in CITY_TYPES && o.priority > SECONDARY_PRIORITY
        return doc.objectives.filter { o ->
            val own = doc.ownerNow(o) == owner
            o.links.isNotEmpty() && when (orders) {
                2 -> own && city(o) && o in near
                6 -> own && city(o) && (o in near || o in third)
                1 -> !own && o in front && atWar(doc, owner, doc.ownerNow(o))
                else -> own && city(o) && o !in near && o !in third
            }
        }
    }

    private fun atWar(doc: CommandSave, a: Int, b: Int): Boolean = (doc.teams.getOrNull(a)?.team?.stance?.getOrNull(b) ?: 0) >= 5

    class BrigadePlan(val give: List<Pair<CmdBrigade, CmdObjective>>, val without: Int)

    /**
     * What [orderBrigades] would give: each brigade of team [owner] the objective it is sent to now when [keep] (and
     * its owner fits the orders), else the nearest that suits them — an objective a brigade of the plan has already
     * counts as [SPREAD] cells farther, so they spread out.
     */
    fun planBrigades(doc: CommandSave, owner: Int, orders: Int, keep: Boolean): BrigadePlan {
        val fit = objectivesFor(doc, owner, orders)
        val sent = HashMap<VuId, Int>()
        var without = 0
        val give = ArrayList<Pair<CmdBrigade, CmdObjective>>()
        for (b in doc.brigades.filter { it.owner == owner && it.unitFlags and GroundOps.U_INACTIVE == 0 }) {
            val now = doc.objective(b.aobj)?.takeIf { keep && (doc.ownerNow(it) == owner) == (orders != 1) }
            val o = now ?: fit.minByOrNull { val (x, y) = GroundOps.objCell(it); hypot((x - b.x).toDouble(), (y - b.y).toDouble()) + SPREAD * (sent[it.id] ?: 0) }
            if (o == null) { without++; continue }
            sent.merge(o.id, 1, Int::plus)
            give += b to o
        }
        return BrigadePlan(give, without)
    }
    private const val SPREAD = 15

    fun orderBrigades(doc: CommandSave, plan: BrigadePlan, orders: Int, battalionsToo: Boolean): CommandEdit {
        val label = "${GroundOps.ORDERS[orders]} for ${plan.give.size} brigade${if (plan.give.size == 1) "" else "s"}"
        if (plan.give.isEmpty()) return Edits.failing(label, "uni", "no brigade of that team has an objective for those orders")
        return Edits.group(label, plan.give.map { (b, o) -> GroundOps.giveOrders(doc, b, orders, o, battalionsToo) })
    }

    /** The battalions that fight on the ground: airmobile, armour, cavalry, infantry, marines, mechanised, reconnaissance. */
    private val COMBAT = setOf(2, 3, 4, 7, 8, 9, 15)
    const val BRIGADE_SIZE = 5

    /** [join]: battalions for brigades that have room; [fresh]: groups for brigades of their own; [left] battalions with none near. */
    class LoosePlan(val join: List<Pair<CmdBattalion, CmdBrigade>>, val fresh: List<List<CmdBattalion>>, val left: Int)

    /**
     * Where the loose combat battalions of team [owner] would go: the nearest brigade of the team within [reach] cells
     * that has room; with [make], those left are grouped (two to five within [reach] of the first) for new brigades.
     * Air defence, artillery, engineers and supply stay on their own, as do inactive battalions and those held from
     * their HQ.
     */
    fun planLoose(doc: CommandSave, owner: Int, reach: Int, make: Boolean): LoosePlan {
        fun d(a: CmdUnit, b: CmdUnit) = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
        val room = doc.brigades.filter { it.owner == owner && it.unitFlags and GroundOps.U_INACTIVE == 0 && GroundOps.subOf(doc, it) in COMBAT }
            .associateWithTo(LinkedHashMap()) { BRIGADE_SIZE - it.elements.size }
        val loose = doc.battalions.filter {
            it.owner == owner && it.parentId.isNone && it.cargoId.isNone && it.unitFlags and GroundOps.U_INACTIVE == 0 && GroundOps.setByHq(it) && GroundOps.subOf(doc, it) in COMBAT
        }
        val join = ArrayList<Pair<CmdBattalion, CmdBrigade>>()
        val rest = ArrayList<CmdBattalion>()
        for (b in loose) {
            val br = room.filterValues { it > 0 }.keys.filter { d(it, b) <= reach }.minByOrNull { d(it, b) }
            if (br == null) rest += b else { join += b to br; room[br] = room.getValue(br) - 1 }
        }
        val fresh = ArrayList<List<CmdBattalion>>()
        var left = 0
        while (rest.isNotEmpty()) {
            val first = rest.removeAt(0)
            val with = if (make) rest.filter { d(first, it) <= reach }.sortedBy { d(first, it) }.take(BRIGADE_SIZE - 1) else emptyList()
            if (with.isEmpty()) left++ else { fresh += listOf(first) + with; rest.removeAll(with.toSet()) }
        }
        return LoosePlan(join, fresh, left)
    }

    /**
     * The plan carried out. A new brigade is of its first battalion's kind (else mechanised or whatever combat brigade
     * the theater has), stands where that battalion does and takes its orders, objective and division.
     */
    fun gatherLoose(doc: CommandSave, plan: LoosePlan): CommandEdit {
        val n = plan.join.size + plan.fresh.sumOf { it.size }
        val label = "$n loose battalion${if (n == 1) "" else "s"} into brigades"
        if (n == 0) return Edits.failing(label, "uni", "no loose battalion of that team has a brigade or others of its side near it")
        return UnitEdit.mutate(label, doc) {
            for ((b, br) in plan.join) GroundOps.join(this, b, br)
            if (plan.fresh.isNotEmpty()) {
                val cls = UnitClasses.of(doc)
                val types = cls.typesOf(UnitKind.BRIGADE).filter { it.sub in COMBAT }
                for (group in plan.fresh) {
                    val lead = group[0]
                    val type = types.firstOrNull { it.sub == GroundOps.subOf(doc, lead) } ?: types.firstOrNull() ?: UnitEdit.refuse("the theater has no class for a combat brigade")
                    val br = UnitLife.newBrigade(this, type.type, lead.owner, lead.x, lead.y)
                    br.orders = lead.orders; br.aobj = lead.aobj; br.destX = lead.destX; br.destY = lead.destY; br.division = lead.division
                    group.forEach { GroundOps.join(this, it, br) }
                }
            }
        }
    }
}

/**
 * What the unit records hold that BMS would trip over or that contradicts itself, each with its Fix: an undoable edit.
 * The Checks page lists them ([run]); every fix is its own edit, and [fixAll] ties them into one.
 */
object UnitChecks {
    enum class Severity { ERROR, WARNING }

    class Issue(val severity: Severity, val unit: VuId?, val text: String, val fixLabel: String?, val fix: ((CommandSave) -> CommandEdit)?) {
        /** the Checks page's group */
        var group = "Units"
        /** the Checks page finds this already ([CommandChecks]'s own checks): not handed to it again */
        var shared = false
    }

    class Tag(val group: String, val shared: Boolean)
    private fun tag(group: String, shared: Boolean) = Tag(group, shared)
    private operator fun Tag.plus(i: Issue): Issue = i.also { it.group = group; it.shared = shared }

    /**
     * Hands the unit editor's findings to the Checks page ([CommandChecks.providers]) — those its own checks do not
     * already make — each with its fix.
     */
    fun install() {
        if (installed) return
        installed = true
        CommandChecks.providers += { doc ->
            run(doc).filter { !it.shared }.map { i ->
                val u = i.unit?.let { doc.unit(it) }
                val kind = when (u?.kind) {
                    UnitKind.FLIGHT -> "flight"; UnitKind.PACKAGE -> "package"; UnitKind.SQUADRON -> "squadron"
                    UnitKind.BATTALION -> "battalion"; UnitKind.BRIGADE -> "brigade"; UnitKind.TASKFORCE -> "taskforce"; null -> null
                }
                CheckIssue(i.group, if (i.severity == Severity.ERROR) CheckSeverity.ERROR else CheckSeverity.WARNING, i.text,
                    if (kind != null && i.unit != null) CheckRef(kind, i.unit.toString()) else null, i.fixLabel, i.fix?.let { f -> { f(doc) } })
            }
        }
    }
    @Volatile private var installed = false

    fun run(doc: CommandSave): List<Issue> {
        val out = ArrayList<Issue>()
        if (doc.uni?.editable != true) return out
        val ids = doc.units.associateBy { it.id }
        val objIds = doc.objectives.mapTo(HashSet()) { it.id }
        fun name(u: CmdUnit) = AirOps.nameOf(doc, u)
        val cls = UnitClasses.of(doc)

        // packages
        for (p in doc.packages) {
            if (p.elements.size > 5) out += tag("Packages", false) + Issue(Severity.ERROR, p.id, "Package ${p.campId} has ${p.elements.size} flights; BMS takes five.", "Give the extra flights packages of their own") { d ->
                Edits.group("Split package ${p.campId}", doc.flightsOf(p).drop(5).map { AirOps.ownPackage(d, it) })
            }
            val missing = p.elements.filter { ids[it] !is CmdFlight }
            if (missing.isNotEmpty()) out += tag("Packages", true) + Issue(Severity.ERROR, p.id, "Package ${p.campId} names ${missing.size} flight${if (missing.size == 1) "" else "s"} not in the file.", "Take them out of the package") { d ->
                UnitEdit.mutate("Tidy package ${p.campId}", d) { touch(p); p.elements.removeAll { ids[it] !is CmdFlight }; if (p.elements.isEmpty()) units.remove(p) }
            }
            if (p.elements.isEmpty()) out += tag("Packages", false) + Issue(Severity.WARNING, p.id, "Package ${p.campId} has no flights.", "Delete it") { d -> UnitLife.delete(d, p) }
        }
        // flights
        val seenCall = HashMap<Pair<Int, Int>, CmdFlight>()
        for (f in doc.flights) {
            val p = ids[f.packageId] as? CmdPackage
            if (p == null) out += tag("Packages", false) + Issue(Severity.ERROR, f.id, "${name(f)} is in no package (BMS keeps every flight in one).", "Give it a package of its own") { d -> AirOps.ownPackage(d, f) }
            else if (f.id !in p.elements) out += tag("Packages", false) + Issue(Severity.ERROR, f.id, "${name(f)} names package ${p.campId}, which does not list it.", "Put it in that package's list") { d ->
                if (p.elements.size >= 5) AirOps.ownPackage(d, f) else UnitEdit.mutate("List ${name(f)} in package ${p.campId}", d) { touch(p); p.elements += f.id }
            }
            if (ids[f.squadronId] !is CmdSquadron) {
                val other = doc.squadrons.firstOrNull { cls.flightTypeFor(it.type) == f.type && it.owner == f.owner }
                out += tag("References", true) + Issue(Severity.ERROR, f.id, "${name(f)} names no squadron of the file.", other?.let { "Give it to ${name(it)}" }, other?.let { o -> { d -> AirOps.field(d, f, "Squadron of ${name(f)}") { squadronId = o.id } } })
            }
            val key = f.callsignId to f.callsignNum
            seenCall[key]?.let { first ->
                out += tag("Callsigns", false) + Issue(Severity.WARNING, f.id, "${name(f)} and another flight share the callsign ${doc.callsign(first)}.", "Give it a free number") { d ->
                    val (id, num) = UnitLife.freeCallsign(d, f.type, prefer = f.callsignId) ?: (f.callsignId to f.callsignNum)
                    AirOps.setCallsign(d, f, id, num)
                }
            } ?: run { seenCall[key] = f }
            val plt = doc.plt
            if (plt != null && f.callsignId in plt.callsigns.indices && f.callsignNum in 1..8 && plt.callsigns[f.callsignId] and (1 shl (f.callsignNum - 1)) == 0)
                out += tag("Callsigns", true) + Issue(Severity.WARNING, f.id, "${doc.callsign(f)} is flown but not marked in use in the pilots' part.", "Mark every flown callsign") { d ->
                    UnitEdit.mutate("Mark the callsigns in use", d, setOf("plt")) { val pl = plt; touch(pl); d.flights.forEach { x -> if (x.callsignId in pl.callsigns.indices && x.callsignNum in 1..8) pl.callsigns[x.callsignId] = pl.callsigns[x.callsignId] or (1 shl (x.callsignNum - 1)) } }
                }
            val lp = AirOps.loadoutProblems(doc, f)
            if (lp.isNotEmpty()) out += tag("Loadouts", false) + Issue(Severity.WARNING, f.id, "${name(f)}: ${lp.first()}${if (lp.size > 1) " (+${lp.size - 1} more)" else ""}.", "Take those stores off") { d ->
                UnitEdit.mutate("Legal loadout for ${name(f)}", d) {
                    touch(f)
                    val hps = cls.hardpoints(f.type)
                    f.loadouts.forEach { l -> for (k in 0 until 16) { val id = l.weapons[k]; if (id > 0 && l.counts[k] > 0) { val m = hps[k].max(id); if (m == 0) { l.weapons[k] = 0; l.counts[k] = 0 } else if (l.counts[k] > m) l.counts[k] = m } } }
                }
            }
            if (FlightState.misplaced(doc, f)) out += tag("Routes", false) + Issue(Severity.WARNING, f.id, "${name(f)} is under way at the campaign's time, but BMS would read it as standing on the ground there.", "Place it by the clock") { d -> AirOps.placeByClock(d, f) }
            // a flight under way has its stores already: only one still to be loaded
            val short = if (FlightState.phase(doc, f) == FlightState.Phase.PARKED) AirOps.outOfStock(doc, f) else emptyMap()
            if (short.isNotEmpty()) out += tag("Loadouts", false) + Issue(Severity.WARNING, f.id,
                "${name(f)} carries ${short.entries.joinToString { (id, n) -> "$n × ${cls.weaponName(id)}" }}; its squadron has none in stock.", "Add them to the squadron's stores") { d ->
                val sq = d.squadronOf(f)!!
                Edits.group("Stores for ${name(f)}", short.map { (id, n) -> GroundOps.setStore(d, sq, id, n.coerceAtMost(255)) })
            }
            val back = (1 until f.waypoints.size).firstOrNull { f.waypoints[it].arrive in 1 until f.waypoints[it - 1].depart }
            if (back != null) out += tag("Routes", false) + Issue(Severity.WARNING, f.id, "${name(f)} arrives at waypoint ${back + 1} before it leaves waypoint $back.", "Time the route again from waypoint $back") { d ->
                // timed again from the last locked time before the late leg: from waypoint [back] itself the retime would
                // keep its (late) time as an anchor and change nothing between two locked waypoints
                val from = (back - 1 downTo 0).firstOrNull { AirOps.timeLocked(f.waypoints[it]) } ?: (back - 1)
                AirOps.waypoint(d, f, from, "Retime", retimeAfter = true) {}
            }
        }
        // squadrons and their header rows, pilots
        val cmp = doc.cmp
        for (sq in doc.squadrons) {
            val si = cmp?.squadInfoOf(sq.id)
            val stale = si != null && (si.country != sq.owner || si.descriptionIndex != sq.type - 100 || si.currentStrength != UnitClasses.rosterTotal(sq.roster) || si.nameId != sq.nameId)
            if (cmp != null && (si == null || stale)) out += tag("Squadron list", si == null) + Issue(if (si == null) Severity.ERROR else Severity.WARNING, sq.id,
                if (si == null) "${name(sq)} is missing from the header's squadron list (BMS names and lists squadrons from it)." else "${name(sq)}'s row in the header's squadron list is out of date.",
                "Write its row again") { d -> GroundOps.squadron(d, sq, "Header row of ${name(sq)}") {} }
            val flying = doc.flights.filter { it.squadronId == sq.id }.flatMap { f -> f.pilots.take(4).filterIndexed { i, p -> p != AirOps.NO_PILOT && f.planeStats[i] != 0 } }.toSet()
            val wrong = sq.pilots.indices.count { i -> (i in flying) != (sq.pilots[i].status == AirOps.PILOT_IN_USE) && sq.pilots[i].status in setOf(0, 4) }
            if (wrong > 0) out += tag("Pilots", false) + Issue(Severity.WARNING, sq.id, "${name(sq)}: $wrong pilot${if (wrong == 1) "'s" else "s'"} \"flying\" mark does not match the flights' seats.", "Mark them by the seats") { d ->
                UnitEdit.mutate("Pilots of ${name(sq)} by the seats", d) { touch(sq); sq.pilots.forEachIndexed { i, p -> if (p.status in setOf(0, 4)) p.status = if (i in flying) AirOps.PILOT_IN_USE else AirOps.PILOT_FREE } }
            }
            val offMap = GroundOps.offMap(doc, sq)
            if (!offMap && sq.airbaseId !in objIds && ids[sq.airbaseId] !is CmdTaskForce) out += tag("References", true) + Issue(Severity.WARNING, sq.id, "${name(sq)}'s base is not an objective or a task force of the file.", null, null)
            // a squadron based off the map must not be planned from (the campaign designers' rule: BMS's air tasking
            // would plan missions from a base it cannot fly from)
            if (offMap && sq.unitFlags and GroundOps.U_NO_PLANNING == 0) out += tag("Squadrons", false) + Issue(Severity.ERROR, sq.id,
                "${name(sq)} is based off the map but NoPlan is not set (every off-map squadron needs it).", "Set NoPlan") { d ->
                GroundOps.setFlag(d, listOf(sq), GroundOps.U_NO_PLANNING, true, "NoPlan for ${name(sq)}")
            }
        }
        cmp?.squadInfo?.filter { ids[it.id] !is CmdSquadron }?.forEach { si ->
            out += tag("Squadron list", true) + Issue(Severity.ERROR, si.id, "The header lists a squadron (${si.squadronName.text.ifBlank { "id ${si.id}" }}) the units do not have.", "Take the row out") { d ->
                UnitEdit.mutate("Remove a stale squadron row", d, setOf("cmp")) { cmp.also { touch(it) }.squadInfo.removeAll { it.id == si.id } }
            }
        }
        // brigades and battalions
        for (b in doc.battalions) {
            val br = ids[b.parentId]
            if (!b.parentId.isNone && br !is CmdBrigade) out += tag("References", true) + Issue(Severity.ERROR, b.id, "${name(b)} names a brigade that is not in the file.", "Make it independent") { d -> GroundOps.setBrigade(d, b, null) }
            else if (br is CmdBrigade && b.id !in br.elements) out += tag("Brigades", false) + Issue(Severity.ERROR, b.id, "${name(b)} names brigade ${br.nameId}, which does not list it.",
                if (br.elements.size < 5) "List it in the brigade" else "Make it independent") { d ->
                if (br.elements.size < 5) UnitEdit.mutate("List ${name(b)} in brigade ${br.nameId}", d) { touch(br); br.elements += b.id } else GroundOps.setBrigade(d, b, null)
            }
        }
        for (br in doc.brigades) {
            val bad = br.elements.filter { e -> (ids[e] as? CmdBattalion)?.parentId != br.id }
            if (bad.isNotEmpty()) out += tag("Brigades", false) + Issue(Severity.ERROR, br.id, "Brigade ${br.nameId} lists ${bad.size} element${if (bad.size == 1) "" else "s"} that are not its battalions.", "Take them out of its list") { d ->
                UnitEdit.mutate("Tidy brigade ${br.nameId}", d) { touch(br); br.elements.removeAll { e -> (ids[e] as? CmdBattalion)?.parentId != br.id } }
            }
            if (br.elements.size > 5) out += tag("Brigades", false) + Issue(Severity.WARNING, br.id, "Brigade ${br.nameId} has ${br.elements.size} battalions; BMS's brigades take five.", null, null)
        }
        // references to nothing
        for (u in doc.units) {
            val dead = (listOf(u.targetId, u.cargoId).filter { !it.isNone && it !in ids && it !in objIds }) +
                u.waypoints.filter { it.hasTarget && !it.targetId.isNone && it.targetId !in ids && it.targetId !in objIds }.map { it.targetId }
            if (dead.isNotEmpty()) out += tag("References", false) + Issue(Severity.WARNING, u.id, "${name(u)} points at ${dead.size} thing${if (dead.size == 1) "" else "s"} not in the file (target, cargo or a waypoint's target).", "Clear those") { d ->
                UnitEdit.mutate("Clear dangling targets of ${name(u)}", d) {
                    touch(u)
                    if (u.targetId in dead) u.targetId = VuId.NONE
                    if (u.cargoId in dead) u.cargoId = VuId.NONE
                    u.waypoints.forEach { w -> if (w.hasTarget && w.targetId in dead) w.setTarget(null) }
                }
            }
            if (u !is CmdFlight && u !is CmdPackage) {
                val max = cls.maxRoster(u.type)
                if (max != 0 && (0 until 16).any { UnitClasses.slotCount(u.roster, it) > UnitClasses.slotCount(max, it) })
                    out += tag("Rosters", true) + Issue(Severity.WARNING, u.id, "${name(u)} has more vehicles than its class allows.", "Full roster of its class") { d -> GroundOps.fullRoster(d, u) }
            }
        }
        return out
    }

    /** Every issue with a fix, fixed in one step (each fix made against the state its predecessors left). */
    fun fixAll(doc: CommandSave): CommandEdit = object : CommandEdit {
        override val label = "Fix every unit issue"
        override val parts = setOf("uni", "cmp", "plt").filter { p -> when (p) { "cmp" -> doc.cmp != null; "plt" -> doc.plt != null; else -> true } }.toSet()
        private val done = ArrayList<CommandEdit>()
        override fun apply(doc: CommandSave) {
            done.clear()
            repeat(3) {
                val fixes = run(doc).mapNotNull { it.fix }
                if (fixes.isEmpty()) return
                for (f in fixes) { val e = f(doc); runCatching { e.apply(doc); done += e } }
            }
        }
        override fun undo(doc: CommandSave) { done.asReversed().forEach { runCatching { it.undo(doc) } }; done.clear() }
    }
}
