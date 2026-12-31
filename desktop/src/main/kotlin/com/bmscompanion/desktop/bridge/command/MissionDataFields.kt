package com.bmscompanion.desktop.bridge.command

/**
 * What the values of a `MissionData_*.xml` mean, for the Files page's readable view: each XML tag with its words, unit
 * and range, read out of `Falcon BMS.exe` 4.38.2 (`LoadMissionDataXml`, the MissionDataType structure and every place
 * the planner reads it). No manual describes the file; a value whose effect the program does not show plainly says so.
 */
object MissionDataFields {
    enum class Group(val label: String) {
        FLIGHT("Flight"), TIMES("Times and altitudes"), LOITER("On station"), SUPPORT("Support asked for"),
        RULES("Planning rules"), FORMATION("Formations"), OTHER("Other flags"),
    }

    /**
     * One value of a mission: [options] when it is a choice; [scale] when the file holds it in a larger unit (altitudes
     * in hundreds of feet); [flag] when it is one bit of `Flags` or `SpecialCapabilities` ([lossRate]: the four bits of
     * the accepted threat, of which BMS takes the first set).
     */
    class Field(
        val tag: String, val group: Group, val label: String, val tip: String, val unit: String = "", val range: IntRange = 0..32767,
        val scale: Int = 1, val options: List<Pair<Int, String>>? = null, val flag: Long = 0, val lossRate: Boolean = false,
    ) {
        val key: String get() = if (lossRate) "$tag loss" else if (flag != 0L) "$tag $flag" else tag

        /** The value in a cell as the page shows it (a flag: 0 or 1), null when the cell is no number. */
        fun shown(cell: String): Int? {
            val v = cell.trim().toLongOrNull() ?: return null
            return when {
                lossRate -> LOSS_BITS.indexOfFirst { v and it != 0L } + 1
                flag != 0L -> if (v and flag != 0L) 1 else 0
                else -> (v * scale).toInt()
            }
        }

        /** The cell with [value] (as [shown]) put into it. */
        fun put(cell: String, value: Int): String {
            val v = cell.trim().toLongOrNull() ?: 0L
            return when {
                lossRate -> LOSS_BITS.fold(v) { a, b -> a and b.inv() }.or(if (value == 0) 0L else LOSS_BITS[value - 1]).toString()
                flag != 0L -> (if (value != 0) v or flag else v and flag.inv()).toString()
                else -> Math.floorDiv(value + (if (scale > 1) scale / 2 else 0), scale).toString()
            }
        }
    }

    private val LOSS_BITS = listOf(0x1000L, 0x2000L, 0x4000L, 0x8000L)

    private fun flag(bit: Long, group: Group, label: String, tip: String) = Field("Flags", group, label, tip, flag = bit)
    private fun cap(bit: Long, label: String, tip: String) = Field("SpecialCapabilities", Group.FLIGHT, label, tip, flag = bit)
    private fun other(bit: Long, name: String, label: String, tip: String? = null) =
        flag(bit, Group.OTHER, label, (tip?.let { "$it " } ?: "") + "BMS's flag $name; what exactly it changes is not documented.")

    private val ROLES = listOf(
        0 to "None", 1 to "Air to air", 2 to "Tactical transport", 3 to "Strike", 4 to "Ground attack", 5 to "Strategic bombing", 6 to "ECM", 7 to "SEAD",
        8 to "Anti-submarine", 9 to "Anti-ship", 10 to "Reconnaissance", 11 to "Transport", 12 to "AWACS", 13 to "JSTARS", 14 to "Tanker", 15 to "FAC", 16 to "Other",
    )
    private val ESCORTS = listOf(0 to "None", 3 to "HAVCAP", 4 to "TARCAP", 5 to "RESCORT", 7 to "SWEEP", 10 to "ESCORT", 11 to "DEAD", 12 to "SEAD")

    /** The waypoint actions the planner gives (Strings 350 + action). */
    private val ACTIONS = listOf(
        0 to "Nothing", 1 to "Takeoff", 2 to "Push", 3 to "Split", 4 to "Refuel", 5 to "Rearm", 6 to "Pickup", 7 to "Land", 8 to "Holding point", 9 to "Contact",
        10 to "Escort", 11 to "Sweep", 12 to "CAP", 13 to "Intercept", 14 to "Ground attack", 15 to "Surface attack", 16 to "Search and destroy", 17 to "Strike",
        18 to "Bomb", 19 to "SEAD", 20 to "ELINT", 21 to "Recon", 22 to "Rescue", 23 to "ASW", 24 to "Fuel", 25 to "Air drop", 26 to "Jamming", 30 to "FAC", 50 to "None",
    )
    private val FORMATIONS = AirOps.FORMATIONS.mapIndexed { i, n -> i to n }

    private fun formation(phase: String, label: String, where: String) = listOf(
        Field("FormationType$phase", Group.FORMATION, label, "The formation flown $where", options = FORMATIONS),
        Field("FormationSpacing$phase", Group.FORMATION, "$label spacing", "How wide that formation is flown: 0 as designed, negative closer, positive wider", range = -4..4),
    )

    val FIELDS: List<Field> = listOf(
        Field("MisStrength", Group.FLIGHT, "Aircraft", "How many aircraft the flight has", range = 0..4),
        Field("MisRole", Group.FLIGHT, "Role", "The role a squadron is rated for when BMS picks one for this mission", options = ROLES),
        Field("TgtType", Group.FLIGHT, "Target is", "What the mission is sent against", options = listOf(0 to "Nothing", 1 to "An objective", 2 to "A unit", 3 to "A place")),
        Field("TgtWpAction", Group.FLIGHT, "Task at target", "The action of the target steerpoint", options = ACTIONS),
        Field("RouteWpAction", Group.FLIGHT, "Task en route", "The action the steerpoints of the route carry", options = ACTIONS),
        cap(0x10, "All weather", "Only aircraft that fly in any weather are picked"),
        cap(0x40, "Night", "Only aircraft that fly at night are picked"),
        cap(0x20, "Stealth", "Only stealth aircraft are picked"),
        cap(0x80, "Lands vertically", "Only aircraft that take off and land vertically are picked"),
        cap(0x1, "Air Force", "Only aircraft of an air force are picked"),
        cap(0x2, "Navy", "Only aircraft of a navy are picked"),
        cap(0x4, "Marines", "Only aircraft of the marines are picked"),
        cap(0x8, "Army", "Only aircraft of an army are picked"),

        Field("MinPlanTime", Group.TIMES, "Plan at least", "A mission is planned this long before its time on target at the latest", "min", 0..255),
        Field("MaxPlanTime", Group.TIMES, "Plan at most", "A mission is planned this long before its time on target at the earliest", "min", 0..255),
        Field("SeparationTime", Group.TIMES, "Behind the main flight", "How long after the package's main flight this one is over the target; negative: before it", "s", -32768..32767),
        Field("MisProfile", Group.TIMES, "Way in", "How the flight goes to the target", options = listOf(0 to "Not set", 1 to "Low", 2 to "High", 3 to "BMS chooses")),
        Field("MisAltHighProfile", Group.TIMES, "High way in", "The altitude of a high way in", "ft", 0..60000, 100),
        Field("TgtMinAlt", Group.TIMES, "Lowest at target", "The lowest altitude over the target", "ft", 0..60000, 100),
        Field("TgtMaxAlt", Group.TIMES, "Highest at target", "The highest altitude over the target", "ft", 0..60000, 100),
        Field(
            "TgtProfile", Group.TIMES, "At the target", "How the steerpoints round the target are laid out",
            options = listOf(0 to "Nothing", 1 to "Attack", 2 to "High attack", 3 to "Loiter", 4 to "Target only", 5 to "Avoid", 6 to "Sweep", 7 to "Fly by", 8 to "Search", 9 to "Land", 10 to "One way"),
        ),
        Field(
            "TgtDescription", Group.TIMES, "Altitudes held", "Over which part of the route the altitudes at the target apply. BMS's own names are kept: what each means is not documented.",
            options = listOf(0 to "None", 1 to "TTL", 2 to "ATA", 3 to "TAO"),
        ),

        Field("LoiterTime", Group.LOITER, "Time on station", "How long the flight stays on station", "min"),
        Field("LoiterTimeMinimum", Group.LOITER, "At least", "The shortest time on station the planner accepts", "min"),
        Field("LoiterDist", Group.LOITER, "Leg length", "The length of the racetrack's leg (helicopters fly half of it)", "km"),
        Field(
            "LoiterDirection", Group.LOITER, "Leg direction", "How the leg lies, seen from the direction toward friendly territory",
            options = listOf(0 to "Along it", 1 to "Across it", 2 to "Opposite", 3 to "Across, reversed"),
        ),
        Field("LoiterOffset", Group.LOITER, "Moved", "How far the station is moved from its point, along the direction toward friendly territory", "km", -32768..32767),
        flag(0x800000, Group.LOITER, "Figure of eight", "The station is flown as a figure of eight, not as a racetrack"),

        Field("EscortType", Group.SUPPORT, "Escort is", "The mission the escort of this flight is given", options = ESCORTS),
        flag(0x10, Group.SUPPORT, "Escort", "Asks for an escort"),
        flag(0x20, Group.SUPPORT, "SEAD", "Asks for a flight against the air defences on the way"),
        flag(0x4, Group.SUPPORT, "ECM", "Asks for a jamming flight"),
        flag(0x1, Group.SUPPORT, "AWACS", "Asks for an AWACS"),
        flag(0x2, Group.SUPPORT, "JSTARS", "Asks for a JSTARS"),
        flag(0x200, Group.SUPPORT, "Tanker", "Asks for a tanker"),
        flag(0x400, Group.SUPPORT, "Needs a tanker", "The mission is marked as needing a tanker"),
        flag(0x800, Group.SUPPORT, "FAC", "Asks for a forward air controller"),
        flag(0x100, Group.SUPPORT, "OCA strike", "Asks for a strike on the enemy airbases near the target"),
        flag(0x8, Group.SUPPORT, "Damage check", "Asks for a flight that looks at the damage afterwards (BDA)"),
        flag(0x40, Group.SUPPORT, "Enemy BARCAP", "Makes the enemy ask for a barrier patrol against it"),
        flag(0x80, Group.SUPPORT, "Enemy sweep", "Makes the enemy ask for a fighter sweep against it"),

        Field(
            "Flags", Group.RULES, "Accepted threat", "A flight is diverted to this mission only where BMS's threat score at the target is at most this. No limit: 100, whatever is there.",
            options = listOf(0 to "No limit", 1 to "Low (1)", 2 to "Moderate (3)", 3 to "Significant (20)", 4 to "High (50)"), lossRate = true,
        ),
        Field("MinDistSimilar", Group.RULES, "Like mission within", "A mission is not planned when one like it is both nearer than this and sooner than the time beside it", "km"),
        Field("MinTimeSimilar", Group.RULES, "and sooner than", "A mission is not planned when one like it is both nearer than the distance beside it and sooner than this", "min"),
        flag(0x200000, Group.RULES, "No helicopters", "Helicopter squadrons are not picked"),
        flag(0x400000, Group.RULES, "No aeroplanes", "Squadrons of fixed-wing aircraft are not picked"),
        flag(0x20000, Group.RULES, "Match speed", "Only aircraft at least as fast as the request asks for are picked"),
        flag(0x8000000, Group.RULES, "Distance ignored", "The target's distance from the front does not count in the mission's score; the mission's own priority counts double instead"),
        flag(0x40000000, Group.RULES, "No external stores", "The flight is planned without external stores"),
    ) + formation("PrePush", "To the push", "before the push point") + formation("PreTgt", "To the target", "from the push point to the target") +
        formation("PostTgt", "From the target", "after the target") + formation("PostSplit", "After the split", "after the split point") + listOf(
        other(0x10000, "ADJUST_ALT", "Adjust altitudes"),
        other(0x40000, "TARGET_ONLY", "Target only"),
        other(0x80000, "NO_BREAKPT", "No break point"),
        other(0x100000, "DONT_COORD", "Not coordinated"),
        other(0x1000000, "FUDGE_RANGE", "Range stretched"),
        other(0x2000000, "EXPECT_DIVERT", "Expects a divert", "The flight is one that may be sent to another target in the air."),
        other(0x4000000, "ASSIGNED_TAR", "Assigned target"),
        other(0x10000000, "NO_TARGETABORT", "No target abort"),
        other(0x20000000, "FLYALWAYS", "Fly always"),
    )

    /** In the file, loaded, and never read again by Falcon BMS 4.38.2. */
    val UNUSED = listOf("MisAltLowProfile", "LoiterTrackDist", "LoiterTimeOnEscort", "HoldingTime", "HoldingDist", "MaxAirThreat", "MaxGndThreat", "MinDistToFlot", "MaxDistToFlot")

    fun of(group: Group) = FIELDS.filter { it.group == group }

    /** Which campaigns read [fileName], from the names Falcon BMS builds. */
    fun readBy(fileName: String): String = when (val which = fileName.substringBeforeLast('.').substringAfterLast('_').uppercase()) {
        "XX" -> "Falcon BMS reads this file with the theater: TEs and every campaign without a file of its own use it."
        else -> which.toIntOrNull()?.takeIf { it in 0..5 }?.let { "Falcon BMS reads this file when a campaign started from Save$it is loaded, saved games included." }
            ?: "Falcon BMS does not read a file of this name."
    }
}
