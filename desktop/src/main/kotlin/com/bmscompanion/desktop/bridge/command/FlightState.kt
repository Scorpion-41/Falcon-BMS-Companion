package com.bmscompanion.desktop.bridge.command

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where a flight is at the campaign's clock, written the way Falcon BMS 4.38.2 writes it. Read from its code (the
 * flight constructor, ResetCurrentWP, MoveUnit, GetMoveTime, AssignPilots) and held against 1,416 airborne and 3,190
 * parked flights of BMS's own saves:
 *
 * - the current waypoint counts **from 1**: 1 is the take-off, so a flight on its first leg flies to 2; it is the first
 *   timed waypoint whose departure has not passed, and while the flight holds there it stands on its cell;
 * - the altitude is kept twice, and BMS takes the second ([CmdFlight.z2Bits]) over the first when it reads the file:
 *   one written without the other leaves the flight on the ground in the sim ([setAltitude] writes both);
 * - under way: moving, emitting, tactic 9, last moved, checked and in combat at the clock, fuel burnt since take-off;
 * - parked: none of these, on the take-off's cell at altitude 0, its three times ahead of the clock, at the moment BMS
 *   next has to look at it: 30 minutes before take-off to give it pilots, or the take-off once it has them.
 */
object FlightState {
    /** SetPilots: every seat with an aircraft has its pilot; without it BMS picks the pilots 30 minutes before take-off. */
    const val U_HAS_PILOTS = 0x200000
    private const val B_EMITTING = 0x1
    /** engaged, losses, returning, fired: what a flight picks up in the air */
    private const val AIR_FLAGS = 0x40 or 0x2000 or 0x8000 or 0x800000
    private const val TACTIC_EN_ROUTE = 9
    private const val DIRECTION_HERE = 8
    private const val PILOT_WINDOW_MS = 1_800_000L
    private const val CHECK_LEAD_MS = 4_999L
    /** BMS climbs and descends by this much a cell flown */
    private const val FT_PER_CELL = 1640.0
    /** the lowest a flight under way is put: at 0 BMS takes it for one on the ground */
    private const val MIN_AIRBORNE_FT = 1000.0

    private const val FIELD_CELLS = 10

    enum class Phase { PARKED, AIRBORNE, OVER }

    fun altitudeFt(f: CmdFlight): Int = (-f.z).roundToInt()

    /** The altitude in feet, in both places BMS keeps it. */
    fun setAltitude(f: CmdFlight, ft: Double) {
        f.z = -max(0.0, ft).toFloat()
        f.z2Bits = f.zBits
    }

    /** Whether the route says the flight is parked, under way or finished at the campaign's clock. */
    fun phase(doc: CommandSave, f: CmdFlight): Phase {
        val now = doc.cmp?.currentTime ?: 0L
        val ws = f.waypoints
        return when {
            ws.isEmpty() || ws[0].depart >= now -> Phase.PARKED
            next(ws, now) == null -> Phase.OVER
            else -> Phase.AIRBORNE
        }
    }

    private fun timed(ws: List<CmdWaypoint>, i: Int) = i == 0 || ws[i].arrive != 0L

    /** The route's end: its first timed landing (an alternate comes after it), else its last timed waypoint. */
    private fun end(ws: List<CmdWaypoint>): Int =
        (1 until ws.size).firstOrNull { timed(ws, it) && ws[it].action == AirOps.ACTION_LAND } ?: ws.indices.last { timed(ws, it) }

    /** The waypoint flown to (or held at) at [now], from 0; null once the route is over. */
    private fun next(ws: List<CmdWaypoint>, now: Long): Int? = (1..end(ws)).firstOrNull { timed(ws, it) && ws[it].depart >= now }

    private fun ft(w: CmdWaypoint) = abs(w.gridZ) * 10.0

    /** Puts the flight where its route has it at the campaign's clock, in the state BMS would have saved it in. */
    fun settle(doc: CommandSave, f: CmdFlight) {
        val ws = f.waypoints
        if (ws.isEmpty()) return
        val now = doc.cmp?.currentTime ?: 0L
        if (ws[0].depart >= now) { park(f, now); return }
        val k = next(ws, now)
        val i = k ?: end(ws)
        if (i <= 0) { park(f, now); return } // (no timed waypoint after the take-off: nowhere else to be)
        val from = ws[(0 until i).last { timed(ws, it) }]
        val to = ws[i]
        f.currentWp = i + 1
        val alt: Double
        if (now >= to.arrive || to.arrive <= from.depart) {
            f.x = to.gridX; f.y = to.gridY
            alt = ft(to)
        } else {
            val frac = (now - from.depart).toDouble() / (to.arrive - from.depart)
            f.x = (from.gridX + (to.gridX - from.gridX) * frac).roundToInt()
            f.y = (from.gridY + (to.gridY - from.gridY) * frac).roundToInt()
            val cells = max(abs(to.gridX - from.gridX), abs(to.gridY - from.gridY))
            val climb = ft(to) - ft(from)
            alt = if (to.flags and AirOps.HOLD_CURRENT != 0L) ft(to) - climb.sign() * min(abs(climb), cells * (1 - frac) * FT_PER_CELL)
            else ft(from) + climb.sign() * min(abs(climb), cells * frac * FT_PER_CELL)
        }
        setAltitude(f, max(alt, MIN_AIRBORNE_FT))
        val hdg = Math.toDegrees(atan2((to.gridX - from.gridX).toDouble(), (to.gridY - from.gridY).toDouble())).let { if (it < 0) it + 360 else it }
        f.lastDirection = ((hdg + 22.5) / 45).toInt() % 8
        if (f.unitFlags and GroundOps.U_MOVING == 0) { f.unitFlags = f.unitFlags and AIR_FLAGS.inv(); f.tactic = TACTIC_EN_ROUTE; f.evalFlags = 0 }
        f.unitFlags = f.unitFlags or GroundOps.U_MOVING
        f.baseFlags = f.baseFlags or B_EMITTING
        markPilots(f)
        f.lastMove = now; f.lastCheck = now; f.lastCombat = now
        f.fuelBurnt = burnt(doc, f, now)
    }

    private fun Double.sign() = if (this < 0) -1.0 else 1.0

    private fun park(f: CmdFlight, now: Long) {
        val w = f.waypoints[0]
        f.currentWp = 1
        f.x = w.gridX; f.y = w.gridY
        setAltitude(f, 0.0)
        f.baseFlags = f.baseFlags and B_EMITTING.inv()
        f.unitFlags = f.unitFlags and (GroundOps.U_MOVING or AIR_FLAGS).inv()
        f.tactic = 0; f.moved = 0; f.lastDirection = DIRECTION_HERE; f.fuelBurnt = 0; f.evalFlags = 0
        for (k in 0 until 4) if (f.planeStats[k] == SEAT_RETURNING) f.planeStats[k] = AirOps.SEAT_AVAILABLE
        markPilots(f)
        parkedTimes(f, now)
    }

    private const val SEAT_RETURNING = 3

    private fun markPilots(f: CmdFlight) {
        // a lost aircraft (states 1 and 2) has none left to have
        val all = (0 until 4).all { f.planeStats[it] < SEAT_RETURNING || f.pilots[it] != AirOps.NO_PILOT }
        f.unitFlags = if (all) f.unitFlags or U_HAS_PILOTS else f.unitFlags and U_HAS_PILOTS.inv()
    }

    private fun parkedTimes(f: CmdFlight, now: Long) {
        val off = f.waypoints[0].depart
        val at = max(now, if (f.unitFlags and U_HAS_PILOTS != 0) off else off - PILOT_WINDOW_MS)
        f.lastMove = at; f.lastCombat = at
        f.lastCheck = max(now, at - CHECK_LEAD_MS)
    }

    /**
     * After a change of the route whose take-off was [before]: a parked flight is looked at by BMS in time for its new
     * take-off; one the change sends off or brings back is placed by the clock. One under way stays where it is.
     */
    fun routeChanged(doc: CommandSave, f: CmdFlight, before: Long?) {
        val off = f.waypoints.firstOrNull()?.depart ?: return
        if (before == null || off == before) return
        val now = doc.cmp?.currentTime ?: 0L
        if (off >= now && before >= now) parkedTimes(f, now)
        else if (off >= now || before >= now) settle(doc, f)
    }

    /** After a change of its pilots: the mark BMS keeps of them, and when it next looks at a parked flight. */
    fun pilotsChanged(doc: CommandSave, f: CmdFlight) {
        val had = f.unitFlags and U_HAS_PILOTS
        markPilots(f)
        if (had != f.unitFlags and U_HAS_PILOTS && phase(doc, f) == Phase.PARKED && f.waypoints.isNotEmpty()) parkedTimes(f, doc.cmp?.currentTime ?: 0L)
    }

    /**
     * The fuel each aircraft has burnt since take-off, pounds: BMS's own sum, the class's burn rate a minute by the
     * altitude flown (its figures; a helicopter's does not change with it). At most 80 % of what it took off with —
     * BMS takes a flight without fuel down.
     */
    private fun burnt(doc: CommandSave, f: CmdFlight, now: Long): Int {
        val ucd = UnitClasses.of(doc).ucd(f) ?: return f.fuelBurnt
        val rate = ucd.int("FuelRate").takeIf { it > 0 } ?: return f.fuelBurnt
        val heli = ucd.int("MoveType") == MOVE_HELICOPTER
        fun use(ms: Long, alt: Double) = max(0L, ms) / 60_000.0 * rate * (if (heli) 1.0 else burnFactor(alt))
        val ws = f.waypoints
        var sum = 0.0
        var a = ws[0]
        for (i in 1..end(ws)) {
            if (!timed(ws, i)) continue
            val b = ws[i]
            sum += use(min(now, b.arrive) - a.depart, if (b.flags and AirOps.HOLD_CURRENT != 0L) ft(a) else (ft(a) + ft(b)) / 2)
            if (now <= b.arrive) break
            sum += use(min(now, b.depart) - b.arrive, ft(b))
            a = b
        }
        val most = (0 until 4).filter { f.planeStats[it] != 0 }.minOfOrNull { f.fuelInitial[it] } ?: 0
        return min(sum, most * 0.8).roundToInt()
    }

    private const val MOVE_HELICOPTER = 4

    private fun burnFactor(alt: Double): Double = when {
        alt < 500 -> 1.3
        alt < 15_000 -> 1.3 - (alt - 500) * 2.069e-5
        alt < 25_000 -> 1.0 - (alt - 15_000) * 3.3e-5
        alt < 35_000 -> 0.67 - (alt - 25_000) * 2.5e-5
        alt < 45_000 -> 0.42 - (alt - 35_000) * 1.5e-5
        else -> 0.17
    }

    /** What the inspector says of it: "Airborne at start, FL 250, flying to waypoint 4". */
    fun words(doc: CommandSave, f: CmdFlight): String {
        val ft = altitudeFt(f)
        val level = if (ft < 10_000) "%,d ft".format(java.util.Locale.US, ft) else "FL ${(ft + 50) / 100}"
        return when (phase(doc, f)) {
            Phase.PARKED -> f.waypoints.firstOrNull()?.let { "On the ground at start, takes off ${AirOps.clock(it.depart)}" } ?: "No route"
            Phase.OVER -> "Its route is over at the campaign's time"
            Phase.AIRBORNE -> if (ft <= 0) "Past its take-off time, still on the ground"
            else "Airborne at start, $level, " + (f.waypoints.getOrNull(f.currentWp - 1)?.let { w ->
                (if (w.gridX == f.x && w.gridY == f.y) "at" else "flying to") + " waypoint ${f.currentWp}"
            } ?: "no waypoint")
        }
    }

    /**
     * Whether BMS would read this flight as standing on the ground somewhere along its route: past its take-off, away
     * from it and its landing, at altitude 0 where BMS looks (or at another altitude than the one shown). BMS never
     * writes one so; the Command section did up to 1.5.0 when a flight's times were shifted into the past.
     */
    fun misplaced(doc: CommandSave, f: CmdFlight): Boolean {
        if (f.z2Bits != f.zBits && f.z != Float.fromBits(f.z2Bits)) return true
        if (phase(doc, f) != Phase.AIRBORNE || Float.fromBits(f.z2Bits) < 0f) return false
        // taking off or landing: BMS has it at 0 close to the field
        return f.waypoints.none { (it === f.waypoints[0] || it.action == AirOps.ACTION_LAND) && max(abs(it.gridX - f.x), abs(it.gridY - f.y)) <= FIELD_CELLS }
    }
}
