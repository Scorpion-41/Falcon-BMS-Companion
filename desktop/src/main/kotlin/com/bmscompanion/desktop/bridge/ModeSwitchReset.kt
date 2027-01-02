package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.mission.KbFileResult
import com.bmscompanion.app.data.mission.KbOwner
import com.bmscompanion.app.data.mission.LedgerMission
import com.bmscompanion.app.data.mission.Leftovers
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.data.mission.SwitchReset
import java.io.File

/**
 * What a switch of the Mission section's mode resets by itself (docs/DATA-STORES.md, "What a switch resets"), so that
 * no leftover of one mission reaches the next. The rule the pilot asked for: **every** leftover goes at every switch
 * and at every new mission, silently; only what BMS or the pilot changed since the Planner wrote it is never touched.
 *
 * - **The cartridge and the TEs' own mission files** ([CartridgeStore.resetForSwitch]): at a switch, every key the
 *   ledger says the Planner wrote (lines, PPTs, steerpoints and targets, weapon targets, nav offsets) that still holds
 *   the Planner's value, whatever flight it was saved for and whenever — the current flight's too; cleared the way
 *   Clear clears them, kept in the ledger for the Undo route.
 * - **The cockpit kneeboard pages** (unchanged): to BMS briefing mode, every half Upd Kneeboard made; to Planner mode, every
 *   half made at PRINT or by html_brief — each given Falcon BMS's own shipped page back
 *   ([KneeboardPrint.putShippedHalves]) when it was written before the current flight began ([start]: printed or
 *   opened in the Planner), only where the theater ships one; no file is ever created, each keeps its format.
 * - **Planner mode's snapshot**: kept on a switch to BMS briefing mode (it is not shown there); on a switch to Planner mode,
 *   discarded when it is not the current flight's (the Planner's open flight on the switching device, `for=`, else the
 *   printed briefing's), so the Mission section says "not populated yet" instead.
 *
 * The switch never asks first and no device shows anything of it (the pilot asked for no notice); the summary
 * ([SwitchReset]) is still served with the mode for [SHOWN_MS] and the Undo route still answers, for compatibility.
 * Nothing here throws; a developer run writes only into a copy ([DevGuard]).
 *
 * **A new mission** (1.3.8) clears the cartridge and the TEs' files by itself: a PRINT of another flight in BMS briefing
 * mode ([printed], from the tick, and once at start), another flight opened in the Planner in Planner mode ([opened],
 * `POST /api/mission/opened`, which also discards another flight's snapshot) or populated ([opened] from the
 * Populate). It clears everything the Planner saved for **any other flight**, whenever (a key saved with no flight
 * known is kept), and never touches the cockpit pages.
 *
 * Both also clear **BMS's copies** of the Planner's items (1.3.9): what BMS's DTC memory wrote back into the cartridge,
 * the mission file its LOAD reads now ([loadIni]) and `Auto Save.ini` — recognised by value, a line only whole
 * ([CartridgeStore.resetForSwitch]).
 *
 * **Start each opened mission with clean lines, PPTs and Open 1/2 steerpoints** (1.3.9, the Planner's Settings,
 * `BridgeSettings.OpenedLeftovers`; since 1.4.1 the Planner asks once, Clear them / Keep them, and the answer is the
 * setting) is not one of these: it runs only when the Planner plans another flight (Open mission… or Pick a flight,
 * `POST /api/mission/opened?clean=1`, [cleanOpened]) and the choice is `clean`, never at a PRINT or a switch of mode.
 * With `keep`, these resets keep every line, PPT and Open 1/2 steerpoint as well ([keepCarried]).
 */
object ModeSwitchReset {
    /** How long `/api/info` keeps carrying the last switch's summary, so a device that looks a little later sees it too. */
    const val SHOWN_MS = 30 * 60_000L

    @Volatile private var last: SwitchReset? = null

    /** The last switch's summary while the mode is still the one it switched to, and not older than [SHOWN_MS]. */
    fun shown(mode: String): SwitchReset? = last?.takeIf { it.to == mode && System.currentTimeMillis() - it.at in 0 until SHOWN_MS }

    /** Forgets the last summary (a developer check). */
    internal fun forget() { last = null; lastPrinted = null; lastOpened = null; openedAt = 0 }

    /**
     * Resets what the switch to [to] at [at] owes the pilot: the device's Planner flight is [planner] (`for=`; null when
     * it has none open). Called by [MissionSource] before the mode changes. Never throws.
     */
    fun run(to: String, at: Long, planner: LedgerMission?): SwitchReset {
        val r = try {
            reset(to, at, planner)
        } catch (e: Throwable) {
            BridgeLog.warn("Mode switch: the reset did not run: ${e.message}")
            SwitchReset(at = at, to = to, left = listOf("Nothing was reset: ${e.message ?: e.javaClass.simpleName}"))
        }
        last = r
        // the flight the switch reset for is the one a new-mission check compares the next PRINT or Open with
        if (to == MissionMode.BRIEFING) r.now?.let { lastPrinted = it }
        else planner?.let { if (lastOpened?.sameFlight(it) != true) openedAt = System.currentTimeMillis(); lastOpened = it }
        return r
    }

    /** Undo of switch [at]'s cartridge keys; the summary as it then is, or null when that switch is not the last. */
    fun undo(at: Long): SwitchReset? {
        val r = last?.takeIf { it.at == at } ?: return null
        if (!r.undo) return r
        val callsign = r.cartridge?.substringBeforeLast('.')
        val back = try {
            Bridge.cartridge.undoSwitch(callsign, at)
        } catch (e: Throwable) {
            CartridgeStore.SwitchCleared(r.cartridge, emptyList(), listOf("Nothing was put back: ${e.message}"))
        }
        val said = (if (back.keys.isNotEmpty()) "Put back ${Leftovers.summary(back.keys)}. LOAD the DTC in BMS for the jet to have them again." else "Nothing was put back.") +
            back.left.joinToString("") { " $it" }
        val next = r.copy(undo = false, undone = System.currentTimeMillis(), undoMessage = said)
        last = next
        return next
    }

    // ------------------------------------------------------------------------------------------------ a new mission

    /** The flight the last new-mission check was made for: BMS briefing mode's printed flight, Planner mode's opened one. */
    @Volatile private var lastPrinted: LedgerMission? = null
    @Volatile private var lastOpened: LedgerMission? = null

    /** When (this PC's clock) the flight [lastOpened] names was first opened in the Planner in Planner mode; 0 before any. */
    @Volatile private var openedAt: Long = 0

    /**
     * Planner mode's flight as the Planner last opened it, and when it was first opened ([openedAt]), for the Kneeboards
     * page's "written for this mission" ([KneeboardPrint.missionSince]); null before any open since the program started.
     */
    internal fun openedFlight(): Pair<LedgerMission, Long>? = lastOpened?.let { m -> openedAt.takeIf { it > 0 }?.let { m to it } }

    /** Forgets which flights were last looked at, as a restart of the program does (a developer check). */
    internal fun forgetFlights() { lastPrinted = null; lastOpened = null; openedAt = 0 }

    /**
     * BMS briefing mode: BMS printed a briefing (the tick saw a new `briefing.txt`), or the program started with one. A
     * **new mission** when it is another flight than the last print looked at — a PRINT of the same flight again
     * clears nothing. Clears what the Planner saved for any other flight ([newMission]); the answer, or null when
     * nothing was cleared. Never throws.
     */
    @Synchronized
    fun printed(): SwitchReset? = try {
        val now = LedgerMission.ofBriefing(Bridge.currentBriefing(), Bridge.printedAt(), Bridge.install.theater)
        val prev = lastPrinted
        if (now != null) lastPrinted = now
        if (now == null || (prev != null && prev.sameFlight(now))) null
        else {
            // the TE the printed flight is in (BMS's mission file beside its save, when provably that flight's): its
            // delivery data goes with the cartridge's
            val teSave = safe(null) { MissionDtcFile.current()?.save?.takeIf { it.isNotBlank() } }
            newMission(MissionMode.BRIEFING, now, null, teSave)
        }
    } catch (e: Throwable) {
        BridgeLog.warn("New mission: the check after PRINT did not run: ${e.message}")
        null
    }

    /**
     * Planner mode: the Planner on a device opened [planner] (Open mission… or Pick a flight; `POST /api/mission/opened`),
     * or is populating it. A **new mission** when it is another flight than the last one opened: what the Planner saved
     * for any other flight is cleared from the cartridge and the TEs' files, and Planner mode's snapshot is discarded when
     * it is another flight's, so nothing of the last mission stays on the Mission map, the VR boards or in their attack
     * ([discardSnapshot] false for a Populate, which replaces it anyway). The answer, or null when nothing was done.
     * Never throws.
     */
    @Synchronized
    fun opened(planner: LedgerMission, discardSnapshot: Boolean = true): SwitchReset? = try {
        if (MissionSource.mode() != MissionMode.WDP) null
        else {
            val prev = lastOpened
            lastOpened = planner
            // on this PC's clock, as the page files' times are: when the flight now planned was first opened
            if (prev == null || !prev.sameFlight(planner)) openedAt = System.currentTimeMillis()
            if (prev != null && prev.sameFlight(planner)) null
            else {
                var dropped: String? = null
                if (discardSnapshot) {
                    val p = safe(null) { MissionSource.populated() }
                    val pm = p?.let { LedgerMission.ofPopulated(it) }
                    if (p != null && pm != null && !pm.sameFlight(planner) && MissionSource.discardSnapshot()) dropped = describe(pm, p.at)
                }
                newMission(MissionMode.WDP, planner, dropped, planner.save)
            }
        }
    } catch (e: Throwable) {
        BridgeLog.warn("New mission: the check after Open mission did not run: ${e.message}")
        null
    }

    /**
     * A new mission's reset: the cartridge and the TEs' own mission files — everything the Planner saved for **any other
     * flight** than [now] that still holds its value, whenever it was saved — never the cockpit pages (the mode's own
     * tool rewrites them). Kept as the last summary (served, drawn by no device; its Undo route kept), only when
     * something was done.
     */
    private fun newMission(mode: String, now: LedgerMission, dropped: String?, teSave: String?): SwitchReset? {
        val at = maxOf(System.currentTimeMillis(), (last?.at ?: 0L) + 1)
        val cart = Bridge.cartridge.resetForSwitch(null, now, at, teSave, now.theater?.takeIf { it.isNotBlank() } ?: Bridge.install.theater, loadIni(), keepCarried())
        // what a Planner before 1.3.8 posted by itself to the VR boards' map goes with the mission (never drawn now)
        runCatching { Bridge.forgetPostedAttack() }
        val done = ArrayList<String>()
        if (dropped != null) done += "Planner mode's last Populate ($dropped) was for another flight and was discarded: populate ${now.label} from the Planner."
        if (cart.keys.isNotEmpty()) {
            val from = cart.keys.groupBy { it.from?.label }.maxByOrNull { it.value.size }?.value?.firstOrNull()?.from
            val files = cart.keys.map { it.file.ifEmpty { cart.file ?: "the cartridge" } }.distinct().joinToString(" and ")
            done += "Cleared ${Leftovers.summary(cart.keys)} the Planner saved for ${from?.label ?: "another flight"} from $files. LOAD the DTC in BMS."
        }
        if (done.isEmpty()) return null
        BridgeLog.info("New mission (${now.label}): " + (done + cart.left).joinToString(" "))
        val r = SwitchReset(
            at = at, to = mode, now = now, keys = cart.keys, cartridge = cart.file, snapshot = dropped,
            done = done, left = cart.left, undo = cart.keys.isNotEmpty(), kind = SwitchReset.MISSION,
        )
        last = r
        return r
    }

    // ---------------------------------------------------------------------------------------------------------------

    private fun reset(to: String, at: Long, planner: LedgerMission?): SwitchReset {
        val install = Bridge.install
        val theater = install.theater
        val printed = safe(0L) { Bridge.printedAt() }
        val brief = safe(null) { LedgerMission.ofBriefing(Bridge.currentBriefing(), printed, theater) }
        // when a flight began: what the cockpit pages are judged by (a page written since is that flight's)
        fun start(m: LedgerMission?): Long {
            if (m == null) return 0L
            val times = listOfNotNull(
                m.printed.takeIf { it > 0 }, m.opened.takeIf { it > 0 },
                brief?.takeIf { b -> b.printed > 0 && b.sameFlight(m) }?.printed,
                // printed again since: its pages are the flight's from its first PRINT on
                brief?.takeIf { b -> b.printed > 0 && b.sameFlight(m) }?.let { KneeboardPrint.printedFirst() }?.takeIf { it > 0 },
            )
            return times.minOrNull() ?: 0L
        }
        val done = ArrayList<String>()
        val left = ArrayList<String>()

        // ---- Planner mode's snapshot
        var dropped: String? = null
        var kept: LedgerMission? = null
        if (to == MissionMode.WDP) {
            val p = safe(null) { MissionSource.populated() }
            val pm = p?.let { LedgerMission.ofPopulated(it) }
            val cur = planner ?: brief
            if (p != null && pm != null) {
                // not the current flight's (whenever it was taken): discarded; no current flight known: kept
                if (cur != null && !pm.sameFlight(cur)) {
                    if (MissionSource.discardSnapshot()) {
                        dropped = describe(pm, p.at)
                        done += "Planner mode's last Populate ($dropped) was for another flight and was discarded: populate ${cur.label} from the Planner."
                    } else left += "Planner mode's last Populate (${describe(pm, p.at)}) is another flight's but could not be discarded."
                } else kept = pm
            }
        }
        val now = if (to == MissionMode.WDP) planner ?: kept ?: brief else brief
        val s = start(now)

        // ---- the cartridge and the TEs' own mission files: every leftover of the Planner's, whatever its flight
        // the current flight's TE file too, for its delivery data (the printed flight's TE when it is the briefing's)
        val teSave = now?.save?.takeIf { it.isNotBlank() }
            ?: if (now != null && now === brief) safe(null) { MissionDtcFile.current()?.save?.takeIf { it.isNotBlank() } } else null
        val cart = Bridge.cartridge.resetForSwitch(null, null, at, teSave, now?.theater?.takeIf { it.isNotBlank() } ?: theater, loadIni(), keepCarried())
        runCatching { Bridge.forgetPostedAttack() }
        if (cart.keys.isNotEmpty()) {
            val files = cart.keys.map { it.file.ifEmpty { cart.file ?: "the cartridge" } }.distinct().joinToString(" and ")
            done += "Cleared ${Leftovers.summary(cart.keys)} the Planner had saved from $files. LOAD the DTC in BMS."
        }
        left += cart.left

        // ---- the cockpit kneeboard pages
        val pages = ArrayList<String>()
        val base = install.baseDir
        val gone = if (to == MissionMode.BRIEFING) setOf(KbOwner.COMPANION) else setOf(KbOwner.HTMLBRIEF)
        val whose = if (to == MissionMode.BRIEFING) "Upd Kneeboard's" else "the BMS briefing's"
        if (base != null) {
            // every folder a jet of the theater reads its pages from (two in Israel, OFM KTO and the Korea 2012 theaters)
            for (place in safe(null) { KneeboardPrint.place(File(base), theater) }?.all.orEmpty()) {
                if (place.error != null) continue
                val noOriginal = ArrayList<Int>()
                val current = ArrayList<Int>()
                val written = ArrayList<String>()
                for (n in 1..KneeboardPrint.PAGES) {
                    val o = KneeboardPrint.ownersOf(place, n) ?: continue
                    // the app's own briefing pages (made at PRINT, 1.5.1) are the BMS briefing's
                    val sides = (0..1).filter {
                        val owner = if (it == 0) o.left else o.right
                        val atPrint = owner == KbOwner.COMPANION && (if (it == 0) o.leftKind else o.rightKind) in com.bmscompanion.app.data.mission.KbKind.AT_PRINT
                        if (atPrint) to != MissionMode.BRIEFING else owner in gone
                    }.toSet()
                    if (sides.isEmpty()) continue
                    val f = place.page(n) ?: continue
                    if (now == null || s <= 0L || safe(Long.MAX_VALUE) { f.lastModified() } >= s) { current += n; continue }
                    if (place.shippedPage(n) == null) { noOriginal += n; continue }
                    val guard = DevGuard.refusal(f.path)
                    if (guard != null) { left += "Page $n was left: $guard"; continue }
                    val r = KneeboardPrint.putShippedHalves(place, n, sides)
                    when (r.status) {
                        KbFileResult.WRITTEN -> {
                            val h = sides.sorted().joinToString(" and ") { if (it == 0) "left" else "right" }
                            if ("page $n, $h" !in pages) pages += "page $n, $h"
                            written += "$n ($h)"
                            BridgeLog.info("Mode switch: BMS's own page put back on ${r.file} ($h)" + (r.reason?.let { " — $it" } ?: ""))
                        }
                        KbFileResult.UNCHANGED -> Unit
                        else -> left += "Page $n was left as it is: ${r.reason ?: "it could not be written."}"
                    }
                }
                if (written.isNotEmpty()) done += "Put Falcon BMS's own cockpit kneeboard back on ${plural(written, "page", "pages")}: " +
                    (if (written.size == 1) "it" else "they") + " held $whose pages from an earlier flight."
                if (noOriginal.isNotEmpty()) left += "${plural(noOriginal.map { "$it" }, "Page", "Pages")} still hold $whose pages: left, as Falcon BMS ships no original of " +
                    "them for ${place.theater?.name ?: "this theater"} to put back."
                if (current.isNotEmpty()) left += "${plural(current.map { "$it" }, "Page", "Pages")} ($whose) " +
                    (if (now == null || s <= 0L) "kept: which flight is current is not known." else "kept: made for ${now.label}.")
            }
        }

        if (done.isEmpty()) done += "Nothing was left to clear."
        BridgeLog.info("Mode switch to $to: " + (done + left).joinToString(" "))
        return SwitchReset(
            at = at, to = to, now = now, keys = cart.keys, cartridge = cart.file, pages = pages, snapshot = dropped,
            done = done, left = left, undo = cart.keys.isNotEmpty(),
        )
    }

    /**
     * The mission file Falcon BMS's DTC LOAD reads now: `<SaveFile>.ini` beside the newest save of the theater BMS is
     * on ([MissionDtcFile]), where a reset also clears BMS's copies of what the Planner saved for another flight
     * (1.3.9, [CartridgeStore.resetForSwitch]). Null when there is none.
     */
    private fun loadIni(): File? = safe(null) { MissionDtcFile.verdict().ini?.takeIf { it.isFile } }

    /**
     * The pilot chose **Keep them** for the opened mission's leftovers (`BridgeSettings.OpenedLeftovers` `keep`, 1.4.1):
     * a new mission or a switch of mode then keeps every line, PPT and Open 1/2 steerpoint too, the Planner's and BMS's
     * copies of them ([CartridgeStore.resetForSwitch]'s `keepCarried`) — "keep" must not be undone by the next PRINT.
     */
    private fun keepCarried(): Boolean = safe(false) { Bridge.settings.value.leftoversChoice == com.bmscompanion.app.data.mission.PlannerPcSettings.KEEP }

    // ------------------------------------------- Start each opened mission with clean lines, PPTs and Open 1/2 steerpoints (1.3.9)

    /**
     * The Planner planned [planner], another flight than it had (Open mission… or Pick a flight; `POST
     * /api/mission/opened?clean=1`): with the setting on, every line and every PPT, whoever wrote them, cleaned from the
     * cartridge and the mission file BMS's LOAD reads for that flight ([openFiles], [CartridgeStore.cleanForOpen]) — never
     * a line or PPT the Planner saved for that flight, never a target or weapon target, never in a TE or a training.
     * Kept as the last summary (kind [SwitchReset.MISSION], so the Planner reads its cartridge again); null when nothing
     * was cleaned. In either mode. Never throws.
     */
    @Synchronized
    fun cleanOpened(planner: LedgerMission): SwitchReset? = try {
        val files = openFiles(planner)
        if (files == null) null
        else {
            val at = maxOf(System.currentTimeMillis(), (last?.at ?: 0L) + 1)
            val c = Bridge.cartridge.cleanForOpen(null, planner, at, files)
            if (c.keys.isEmpty()) null
            else {
                val where = c.keys.map { it.file.ifEmpty { c.file ?: "the cartridge" } }.distinct().joinToString(" and ")
                val r = SwitchReset(
                    at = at, to = MissionSource.mode(), now = planner, keys = c.keys, cartridge = c.file,
                    done = listOf("Cleaned ${Leftovers.summary(c.keys)} from $where for ${planner.label}: each opened mission starts with clean lines, PPTs and Open 1/2 steerpoints. LOAD the DTC in BMS."),
                    left = c.left, undo = true, kind = SwitchReset.MISSION,
                )
                last = r
                r
            }
        }
    } catch (e: Throwable) {
        BridgeLog.warn("Opened mission: the lines and PPTs were not cleaned: ${e.message}")
        null
    }

    /**
     * Which mission file BMS's LOAD reads the lines and PPTs from for the flight [now] — and whether to clean any at all:
     * - the setting not `clean` (`BridgeSettings.OpenedLeftovers`: `keep`, or `ask` — not chosen yet, which a device that
     *   asks has settled before it sends `clean=1`; an older device that never asks then cleans nothing) → null;
     * - **a TE or a training** (the save holding the flight is a `.tac`/`.trn`) → null, the cartridge too. Falcon BMS
     *   builds a TE's lines itself: when its 2D map is built (`C_Map::AddListsToWindow`) it empties the four lines, loads
     *   them from the TE's own `<TE>.ini` and saves the cartridge, and in a TE the DTC's LOAD reads lines and PPTs from
     *   that cartridge — so cleaning the cartridge after the map was built (the briefing's PRINT comes after it) would
     *   take the TE's authored lines and threats from the jet;
     * - a campaign: the cartridge, and the mission file beside the save holding the flight (`<SaveFile>.ini`, the file
     *   LOAD reads in a campaign whenever it exists and the 2D map loads the lines from) — the save the Planner opened,
     *   else the newest one holding the flight (callsign, package and flight number), so `Auto Save.ini` when that is it,
     *   and the newest other save of that same flight ([otherSave]), which may be the one BMS has loaded;
     *   not when a save of the same name and another kind was saved later (`Auto Save.tac`: the file is then that TE's);
     * - no save holding the flight found: the cartridge alone when the newest save is a campaign's, else null.
     */
    internal fun openFiles(now: LedgerMission?): List<File>? = safe(null) {
        if (Bridge.settings.value.leftoversChoice != com.bmscompanion.app.data.mission.PlannerPcSettings.CLEAN) return@safe null
        val install = Bridge.install
        val set = Theaters.of(install) ?: return@safe null
        val t = now?.theater?.takeIf { it.isNotBlank() }?.let { set.byName(it) } ?: set.current(install.theater) ?: return@safe null
        val saves = set.saves(t)
        val names = CampaignArchive.names(set, t)
        val named = now?.save?.trim()?.takeIf { it.isNotEmpty() }?.let { n -> saves.firstOrNull { it.name.equals(n, ignoreCase = true) } }
        val holding = named ?: now?.let { m ->
            saves.filter { CampaignStarts.byName(it.name) == null }.take(HOLDING_LOOK).firstOrNull { f -> holds(CampaignArchive.cached(f, names), names, m) }
        }
        val kindOf = holding ?: MissionDtcFile.verdict().save ?: return@safe null
        if (CampaignArchive.kindOfName(kindOf.name) != com.bmscompanion.app.data.mission.CampKind.CAMPAIGN) {
            BridgeLog.info("Opened mission: ${kindOf.name} is a TE or a training, so its own lines and PPTs are kept (BMS loads them itself)")
            return@safe null
        }
        if (holding == null) return@safe emptyList()
        if (CampaignStarts.byName(holding.name) != null) return@safe emptyList()
        val twin = saves.any { !it.name.equals(holding.name, true) && it.nameWithoutExtension.equals(holding.nameWithoutExtension, true) && it.lastModified() > holding.lastModified() }
        if (twin) return@safe emptyList()
        listOfNotNull(
            MissionDtcFile.iniFor(CampaignArchive.cached(holding, names)),
            now?.let { otherSave(set, t, holding, it) }?.let { MissionDtcFile.iniFor(CampaignArchive.cached(it, names)) },
        ).distinctBy { it.path.lowercase() }
    }

    /**
     * The newest **other** campaign save of [t] that holds the same flight as [file]: [m]'s callsign, package and flight
     * number, on the same route cell for cell (1.5.1). BMS's LOAD reads the mission file of the save the pilot has
     * loaded, and nothing outside BMS says which that is: a campaign saved by hand and its `Auto Save.cam` hold one flight
     * under two names, so a Save to DTC made with one open never reached the other. Null for a TE, and when [m] does not
     * name its package and flight.
     */
    internal fun otherSave(set: Theaters.TheaterSet, t: Theaters.Theater, file: File, m: LedgerMission): File? = safe(null) {
        fun campaign(f: File) = CampaignArchive.kindOfName(f.name) == com.bmscompanion.app.data.mission.CampKind.CAMPAIGN
        if (!campaign(file) || m.callsign.isBlank() || m.packageId == null) return@safe null
        val names = CampaignArchive.names(set, t)
        val route = flightOf(CampaignArchive.cached(file, names), names, m)?.waypoints?.map { it.north to it.east } ?: return@safe null
        set.saves(t).filter { campaign(it) && !it.nameWithoutExtension.equals(file.nameWithoutExtension, ignoreCase = true) && CampaignStarts.byName(it.name) == null }
            .take(HOLDING_LOOK).firstOrNull { f -> flightOf(CampaignArchive.cached(f, names), names, m)?.waypoints?.map { it.north to it.east } == route }
    }

    /** How many of the newest saves are looked through for the one holding the flight. */
    private const val HOLDING_LOOK = 8

    /** [save] holds the flight [m]: its callsign, and its package and flight number where [m] says them. */
    private fun holds(save: CampaignArchive.Save, names: CampaignArchive.Names, m: LedgerMission): Boolean = flightOf(save, names, m) != null

    private fun flightOf(save: CampaignArchive.Save, names: CampaignArchive.Names, m: LedgerMission): CampaignArchive.Flight? =
        if (m.callsign.isBlank()) null else save.flights.firstOrNull { f ->
            names.callsign(f)?.trim()?.equals(m.callsign.trim(), ignoreCase = true) == true &&
                (m.packageId == null || save.packageOf(f)?.campId == m.packageId) && (m.flightId == null || f.campId == m.flightId)
        }

    private fun plural(items: List<String>, one: String, many: String): String = when (items.size) {
        0 -> many
        1 -> "$one ${items[0]}"
        else -> "$many " + items.dropLast(1).joinToString(", ") + " and " + items.last()
    }

    private fun describe(m: LedgerMission, at: Long): String =
        m.label + Leftovers.date(at).let { if (it.isEmpty()) "" else ", populated $it" }

    private inline fun <T> safe(fallback: T, body: () -> T): T = try { body() } catch (_: Throwable) { fallback }
}
