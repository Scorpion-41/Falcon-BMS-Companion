package com.bmscompanion.desktop.bridge.command

import com.bmscompanion.desktop.bridge.DevGuard
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * The primary objectives (PAKs, primary areas of knowledge) of a campaign, by the rules read out of `Falcon BMS.exe`
 * 4.38.2:
 * - a **primary** is a city whose priority is above `PrimaryObjPriority` of the theater's `Falcon4.aii` (80);
 *   BMS keeps them in the order of their ids and shows them as PAK 1, 2, 3…;
 * - an objective belongs to the primary its **parent** chain leads to ([pakOf]);
 * - the save's `.pol` part holds each team's priority for each primary with a flag: **1** the player set it (it is
 *   added to the score of every air mission against a target in that PAK, and 0 rules them out), **2** a campaign
 *   event set it (the headquarters keeps it for air and ground tasking), **0** BMS ignores the value and the
 *   headquarters works it out again;
 * - `<theater>.pak` ([PakFile]) is only the map a click in BMS's Tasking priorities window looks the PAK up in.
 */
object PakOps {
    const val BY_PLAYER = 1
    const val BY_EVENT = 2
    private const val CITY = 8
    private const val TOWN = 28

    class Limits(val primary: Int, val secondary: Int)

    private val limitsCache = ConcurrentHashMap<String, Limits>()

    /** `PrimaryObjPriority` and `SecondaryObjPriority` of the campaign folder's `Falcon4.aii`, else 80 and 15. */
    fun limits(doc: CommandSave): Limits {
        val dir = doc.file.absoluteFile.parentFile
        val f = File(dir, "Falcon4.aii")
        return limitsCache.getOrPut("${f.path}|${f.lastModified()}") {
            val text = runCatching { f.readText(Charsets.ISO_8859_1) }.getOrDefault("")
            fun value(key: String, or: Int) = Regex("(?im)^\\s*$key\\s*=\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: or
            Limits(value("PrimaryObjPriority", 80), value("SecondaryObjPriority", 15))
        }
    }

    fun isPrimary(doc: CommandSave, o: CmdObjective, l: Limits = limits(doc)): Boolean =
        o.priority > l.primary && ObjectiveOps.typeOf(doc, o) == CITY

    /** The primaries in BMS's own order (ascending id): the first is "PAK 1". */
    fun primaries(doc: CommandSave): List<CmdObjective> {
        val l = limits(doc)
        return doc.objectives.filter { isPrimary(doc, it, l) }.sortedWith(compareBy({ it.id.creator }, { it.id.num }))
    }

    /** The primary an objective belongs to: itself, or the one its parents lead to; null when they lead to none. */
    fun pakOf(doc: CommandSave, o: CmdObjective): CmdObjective? {
        val l = limits(doc)
        var at: CmdObjective = o
        repeat(32) {
            if (isPrimary(doc, at, l)) return at
            val type = ObjectiveOps.typeOf(doc, at)
            val parent = doc.objective(at.parent) ?: return null
            if ((type == CITY || type == TOWN) && at.priority > l.secondary) return parent.takeIf { isPrimary(doc, it, l) }
            if (parent === at) return null
            at = parent
        }
        return null
    }

    fun entry(doc: CommandSave, o: CmdObjective): PolEntry? = doc.pol?.entries?.firstOrNull { it.id == o.id }

    /** A primary's setting for a team in the `.pol` part: who set it ([BY_PLAYER], [BY_EVENT], 0 the headquarters) and the value kept. */
    fun setBy(doc: CommandSave, e: PolEntry?, team: Int): Int =
        if (e == null || (doc.pol?.teamMask ?: 0) and (1 shl team) == 0) 0
        else if (e.flags[team] and BY_PLAYER != 0) BY_PLAYER else if (e.flags[team] and BY_EVENT != 0) BY_EVENT else 0

    /** The priority in force for [team], or null where BMS's headquarters works it out. */
    fun priorityInForce(doc: CommandSave, o: CmdObjective, team: Int): Int? = entry(doc, o)?.let { e -> if (setBy(doc, e, team) == 0) null else e.priority[team] }

    /** Sets who decides [team]'s priority for [primaries], and the value (0-100; none for the headquarters). */
    fun setPriority(doc: CommandSave, primaries: List<CmdObjective>, team: Int, by: Int, value: Int): CommandEdit {
        val what = if (primaries.size == 1) ObjectiveOps.displayName(doc, primaries[0]) else "${primaries.size} PAKs"
        val v = value.coerceIn(0, 100)
        val label = "${doc.teamName(team)}'s priority for $what: " + when (by) { BY_PLAYER -> "$v"; BY_EVENT -> "$v, as a campaign event sets it"; else -> "left to the headquarters" }
        return polEdit(doc, label) { list ->
            for (o in primaries) put(list, o) { e -> e.flags[team] = by; e.priority[team] = if (by == 0) -1 else v }
            1 shl team
        }
    }

    /**
     * The list made to name exactly this campaign's primaries, in BMS's order: those it already had keep every team's
     * setting, the others start with the headquarters deciding.
     */
    fun matchList(doc: CommandSave): CommandEdit = polEdit(doc, "Match the primary objective list to the campaign") { list ->
        val had = list.associateBy { it.id }
        list.clear()
        primaries(doc).mapTo(list) { had[it.id] ?: PolEntry(it.id, IntArray(8) { -1 }, IntArray(8)) }
        0
    }

    /** The entry of [o] replaced by a changed copy (added when the list lacks it): the records an earlier edit holds stay as they are. */
    private fun put(list: MutableList<PolEntry>, o: CmdObjective, change: (PolEntry) -> Unit) {
        val i = list.indexOfFirst { it.id == o.id }
        val old = list.getOrNull(i)
        val e = if (old == null) PolEntry(o.id, IntArray(8) { -1 }, IntArray(8)) else PolEntry(old.id, old.priority.copyOf(), old.flags.copyOf())
        change(e)
        if (i < 0) list += e else list[i] = e
    }

    /** An edit of the `.pol` part: [change] works on a copy of the list and answers the team bits the part must keep. */
    private fun polEdit(doc: CommandSave, label: String, change: (MutableList<PolEntry>) -> Int): CommandEdit {
        val pol = doc.pol ?: return Edits.failing(label, "pol", "the file has no primary objective part")
        val old = pol.entries.toList()
        val oldMask = pol.teamMask
        val new = old.toMutableList()
        val mask = oldMask or change(new)
        return object : CommandEdit {
            override val label = label
            override val parts = setOf("pol")
            override fun apply(doc: CommandSave) { pol.teamMask = mask; pol.entries.clear(); pol.entries.addAll(new) }
            override fun undo(doc: CommandSave) { pol.teamMask = oldMask; pol.entries.clear(); pol.entries.addAll(old) }
        }
    }

    /**
     * The areas to show: [map] numbered by [primaries]; [file] the folder's `.pak` and [fits] whether it is numbered for
     * this campaign (else [map] is worked out, [areas]); [why] says which in one line.
     */
    class Shown(val primaries: List<CmdObjective>, val map: PakFile.Map?, val file: File?, val fits: Boolean, val why: String) {
        private val number = primaries.withIndex().associate { it.value.id to it.index + 1 }
        fun numberOf(id: VuId): Int = number[id] ?: 0
        fun at(north: Double, east: Double): CmdObjective? {
            val cell = PakFile.CELL_KM * com.bmscompanion.desktop.bridge.CampaignArchive.FEET_PER_CELL
            return primaries.getOrNull((map?.at((east / cell).toInt(), (north / cell).toInt()) ?: 0) - 1)
        }
    }

    fun shown(doc: CommandSave): Shown {
        val prim = primaries(doc)
        val f = PakFile.fileOf(doc.file.absoluteFile.parentFile)
        val (m, bad) = if (f == null) null to null else PakFile.read(f, sizeKm(doc))
        val own = if (m == null) 0 else prim.withIndex().count { (k, o) -> m.at(o.x / PakFile.CELL_KM, o.y / PakFile.CELL_KM) == k + 1 }
        val fits = m != null && prim.isNotEmpty() && own * 3 >= prim.size * 2
        if (fits) return Shown(prim, m, f, true, "The areas are ${f!!.name}'s, the map BMS looks a click up in.")
        val worked = "the areas are worked out by BMS's rule: each cell's nearest PAK of the side that holds it"
        val why = when {
            prim.isEmpty() -> "This campaign has no primary objectives (cities of a priority above ${limits(doc).primary}), so it has no PAKs."
            f == null -> "The folder has no .pak file; $worked."
            m == null -> "${f.name} cannot be read ($bad); $worked."
            else -> "${f.name} is numbered for another campaign ($own of ${prim.size} primaries lie under their own number); $worked."
        }
        return Shown(prim, if (prim.isEmpty()) null else areas(doc), f?.takeIf { m != null }, false, why)
    }

    fun sizeKm(doc: CommandSave): Int = doc.cmp?.theaterSizeX?.takeIf { it > 0 } ?: 1024

    /** The areas BMS's own map builder gives: each cell the nearest primary of the side that holds the cell (0 none, 1… the PAK). */
    fun areas(doc: CommandSave): PakFile.Map? {
        val h = doc.cmp ?: return null
        val occ = CampaignOps.occMap(doc) ?: return null
        val n = sizeKm(doc) / PakFile.CELL_KM
        val prim = primaries(doc)
        val owners = IntArray(prim.size) { doc.ownerNow(prim[it]) }
        val cells = ByteArray(n * n)
        for (j in 0 until n) for (i in 0 until n) {
            val x = i * PakFile.CELL_KM; val y = j * PakFile.CELL_KM
            val side = occ.get(h.campMap, x / occ.cellKm, y / occ.cellKm)
            if (side < 0 || side == 15) continue
            var best = -1; var bd = Long.MAX_VALUE
            for (k in prim.indices) {
                if (owners[k] != side) continue
                val dx = (prim[k].x - x).toLong(); val dy = (prim[k].y - y).toLong()
                val d = dx * dx + dy * dy
                if (d < bd) { bd = d; best = k }
            }
            if (best >= 0) cells[(n - 1 - j) * n + i] = (best + 1).toByte()
        }
        return PakFile.Map(n, cells)
    }
}

/**
 * `<theater>.pak` in the campaign folder: one byte a cell of 4 grid km, rows from the north, columns from the west —
 * 256 x 256 cells for a 1,024 km theater, 512 x 512 for 2,048 km. 0 is no PAK, k the k-th primary in BMS's order.
 */
object PakFile {
    const val CELL_KM = 4

    class Map(val size: Int, val cells: ByteArray) {
        /** The PAK of the cell [i] from the west and [j] from the south (0 none). */
        fun at(i: Int, j: Int): Int = if (i !in 0 until size || j !in 0 until size) 0 else cells[(size - 1 - j) * size + i].toInt() and 0xFF
    }

    fun fileOf(folder: File): File? = runCatching { folder.listFiles()?.firstOrNull { it.isFile && it.extension.equals("pak", ignoreCase = true) } }.getOrNull()

    /** The map of [folder]'s `.pak` for a theater of [sizeKm], or why it cannot be read. */
    fun read(f: File, sizeKm: Int): Pair<Map?, String?> = try {
        val n = sizeKm / CELL_KM
        val b = f.readBytes()
        if (b.size != n * n) null to "${f.name} holds ${b.size} bytes; a theater of $sizeKm km needs ${n * n}." else Map(n, b) to null
    } catch (e: Throwable) {
        null to CommandFiles.reason(e)
    }

    /**
     * Writes [m] over [f] by the campaign database files' rule: refused when the file no longer holds the bytes of
     * [hash] (what the page read), BMS's original copied once beside it first, written to a temp file and moved. Null
     * when done, else why not.
     */
    fun save(f: File, hash: String, m: Map): String? = try {
        val folder = f.absoluteFile.parentFile ?: return "${f.name} has no folder."
        DevGuard.refusal(folder.path)?.let { return it }
        val disk = f.readBytes()
        when {
            CommandFiles.sha256(disk) != hash -> "${f.name} changed on disk since the page read it. Read it again before saving."
            disk.size != m.cells.size -> "${f.name} holds ${disk.size} bytes, not the ${m.cells.size} of this theater's map, so it is not written."
            disk.contentEquals(m.cells) -> null
            else -> CommandBackup.backupOnce(f, "PAK map, before the Command section's first write")?.let { "${f.name} was not written: its original could not be backed up first ($it)." }
                ?: CommandFiles.writeAtomic(f, m.cells)?.let { "${f.name} could not be written: $it." }
        }
    } catch (e: Throwable) {
        "${f.name} could not be written: ${CommandFiles.reason(e)}."
    }
}
