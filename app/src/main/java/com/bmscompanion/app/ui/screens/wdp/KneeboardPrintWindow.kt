package com.bmscompanion.app.ui.screens.wdp

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.PcFiles
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.KbAircraft
import com.bmscompanion.app.data.mission.KbFileResult
import com.bmscompanion.app.data.mission.KbFileSend
import com.bmscompanion.app.data.mission.ownFlight
import com.bmscompanion.app.data.mission.KbHalf
import com.bmscompanion.app.data.mission.KbKind
import com.bmscompanion.app.data.mission.KbOwner
import com.bmscompanion.app.data.mission.KbPrintState
import com.bmscompanion.app.data.mission.KbSlot
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.data.mission.MissionModeWire
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/**
 * What the Print window keeps (R3-PLAN A15): what goes on each half page, the half shown in the preview, and what the
 * last print or restore answered. Reopening the window finds the plan as it was left, so printing again after a change
 * on the card is two presses. **The plan and each half's picture are kept on the device between launches** (its own
 * settings, [SAVED_KEY]), as WDP keeps its kneeboard choices and picture files in its Setup.ini: a picture page set
 * once — a checklist, say — is still planned the next evening.
 *
 * The first time the PC's pages are known the plan is the **Mission set** ([MISSION_SET], 1.3.9: three page pairs —
 * Briefing on the left and Weather on the right, then the DataCard's two halves, then the Coordination Card's), laid
 * for the Mission section's mode on the PC ([KbPrintState.mode]):
 * - **Planner mode** (where the Planner is used): pages 1, 2 and 3 — the first three that can be printed. PRINT makes no
 *   pages in Planner mode, so they are all the Planner's.
 * - **BMS briefing mode** (1.4.1: Upd Kneeboard opens from the Kneeboards page in either mode): not the Mission set but the
 *   window's default there, [BRIEFING_SET] — Noteboard 1 and the Target pictures (the Briefing page where the PC can
 *   draw no target, [briefingDefault]), the route map and the departure chart — on the first two pages PRINT does not
 *   write (2 and 3 beside the briefing's page 1, which is left as it was made). The **Mission set**
 *   button lays the Mission set itself in either mode (pages 2, 3 and 4 in BMS briefing mode), and an untouched plan is
 *   laid again as what laid it ([byButton]).
 * A theater with fewer such pages gets the first pairs that fit.
 *
 * Every other half is left as it is. A Mission set the pilot has not touched since is laid again when the mode it was
 * laid for is no longer the PC's ([laidFor]), or when an earlier build laid it in an older layout ([layout] below
 * [LAYOUT]), and the window says so ([relaid]); a plan changed by hand is kept, with a quiet line saying which mode it
 * was made in.
 *
 * **Pictures** (Browse picture…, WDP's Browse Picture): a half of kind [KbKind.PICTURE] shows the file [pictures] names
 * for it, a path on the BMS PC ([KneeboardPictures]); [browse] is the chooser while it is open. A half keeps its
 * picture's path when it is set to another kind, as WDP keeps `m_Left[n].File`, so its Picture… opens the chooser on
 * that picture again rather than the file window.
 */
object KneeboardPrintSession {
    /** Where the plan is kept between launches, in the device's own settings: one JSON object ([Saved]). */
    const val SAVED_KEY = "kb_print_plan"

    /**
     * The Mission set, page pair by page pair (left kind, right kind): Briefing + Weather, the DataCard, the
     * Coordination Card (1.3.9; 1.3.8 laid the DataCard and the Coordination Card alone, [LAYOUT] 1).
     */
    val MISSION_SET: List<Pair<String, String>> = listOf(
        KbKind.BRIEFING to KbKind.WEATHER,
        KbKind.DATACARD_LEFT to KbKind.DATACARD_RIGHT,
        KbKind.COORDINATION_LEFT to KbKind.COORDINATION_RIGHT,
    )

    /**
     * The window's **default plan in BMS briefing mode** (1.4.1, when Upd Kneeboard opened from the Kneeboards page): Noteboard
     * 1 beside the Target pictures, then the route map beside the departure ground chart, on the first pages PRINT
     * does not write. The briefing's own page already carries the briefing, the comm ladder, the steerpoints and the weather
     * from the same printed briefing, so the default brings what is not on it — the pilot's own notes and laser
     * codes, pictures of the targets, a map and the field — rather than the same briefing twice. Where the mission has no
     * target the PC can draw (an install without the models, no target known), the Target pictures' half is left as it
     * is ([briefingDefault]), so the default never holds a half the PC would refuse. In BMS briefing mode the **Mission set** button
     * lays this default (never a page of the Planner's); in Planner mode the [MISSION_SET].
     */
    val BRIEFING_SET: List<Pair<String, String>> = listOf(
        KbKind.NOTES to KbKind.TARGET_PICTURES,
        KbKind.ROUTE_MAP to KbKind.DEPARTURE,
    )

    /** [BRIEFING_SET] as laid now: Target pictures only while the mission's list holds a target the PC can draw, else left as it is. */
    fun briefingDefault(): List<Pair<String, String>> {
        val drawable = KneeboardTargets.set?.let { KneeboardTargets.entries(it).isNotEmpty() } == true
        return BRIEFING_SET.map { (l, r) ->
            (if (l == KbKind.TARGET_PICTURES && !drawable) KbKind.LEAVE else l) to (if (r == KbKind.TARGET_PICTURES && !drawable) KbKind.LEAVE else r)
        }
    }

    /**
     * The kinds the window offers **in BMS briefing mode** (1.4.1): nothing of the Planner's (the DataCard, the Coordination
     * Card, its Briefing and Weather pages, the target list, the Airport Schedule, the attack profile), only what is drawn
     * from the Mission section's own data ([KneeboardBriefingSource]), the PC or the pilot: the Noteboards, the Target pictures,
     * the route maps, the ground charts, a picture, Blank, Test and Leave as it is.
     */
    val BRIEFING_KINDS: Set<String> = setOf(
        KbKind.LEAVE, KbKind.PICTURE, KbKind.NOTES, KbKind.NOTES_2, KbKind.BLANK, KbKind.TEST, KbKind.TARGET_PICTURES,
        KbKind.ROUTE_MAP, KbKind.ROUTE_MAP_DARK, KbKind.WEATHER_MAP, KbKind.DEPARTURE, KbKind.ARRIVAL, KbKind.ALTERNATE,
        // 1.4.2: the radio presets (the Comms page's) and a chart page from the chart viewer
        KbKind.RADIO, KbKind.CHART,
        // 1.5.1: the app's own briefing pages
        KbKind.PACKAGE, KbKind.ROUTE_SHEET,
    )

    /**
     * The F-15C's default plans (1.4.2): its kneeboard is the right leg's alone, so each page is one half. Planner mode: the
     * Briefing, the Weather and the Radio presets on the first three pages; BMS briefing mode: the Noteboard, the route map
     * and the departure chart on the first pages PRINT does not write (it writes two of them).
     */
    val F15_WDP_SET: List<Pair<String, String>> = listOf(KbKind.LEAVE to KbKind.BRIEFING, KbKind.LEAVE to KbKind.WEATHER, KbKind.LEAVE to KbKind.RADIO)
    val F15_BRIEFING_SET: List<Pair<String, String>> = listOf(KbKind.LEAVE to KbKind.NOTES, KbKind.LEAVE to KbKind.ROUTE_MAP, KbKind.LEAVE to KbKind.DEPARTURE)

    /**
     * Whose cockpit pages the window plans and prints ([KbAircraft], 1.4.2): the F-16's (the default) or the F-15C's,
     * each with its own plan ([switchAircraft]). Follows the mission's aircraft until the pilot chooses by hand for
     * this mission's aircraft ([chosenFor]).
     */
    var aircraft by mutableStateOf(KbAircraft.F16)
        private set

    /** The mission's aircraft type when the pilot last chose the aircraft by hand; null: the window follows the mission. */
    private var chosenFor: String? = null

    /** The other aircraft's plan as its JSON ([Saved]), kept until the window is switched to it. */
    private var otherJson: String? = null

    private val f15 get() = KbAircraft.rightOnly(aircraft)

    /** Half [side] exists in the cockpit for the aircraft planned ([KbAircraft.sides]). */
    fun hasSide(side: Char) = side in KbAircraft.sides(aircraft)

    /**
     * `"<n><L|R>"` → the chart page that half shows (1.4.2, [KbKind.CHART]); kept when the half is set to another kind,
     * like a picture's path.
     */
    val charts = mutableStateMapOf<String, KbChartPick>()

    /**
     * The chart viewer's Add to kneeboard (1.4.2): the chart page handed over and the half it would go on, while the
     * chart chooser shows in place of the table ([ChartChooser]); nothing changes until its Insert.
     */
    var chartBrowse by mutableStateOf<ChartBrowse?>(null)

    class ChartBrowse(val pick: KbChartPick) {
        /** 0 until the pages are read and the next free half is offered ([suggestChart]) */
        var page by mutableStateOf(0)
        var side by mutableStateOf<Char?>(null)
    }

    /** Where the last chart inserted went, until the plan is next changed. */
    var chartNotice by mutableStateOf<String?>(null)

    /** A kind the window offers in the mode of [st]: every kind in Planner mode, [BRIEFING_KINDS] in BMS briefing mode. */
    fun offered(kind: String, st: KbPrintState? = state): Boolean = wdpMode(st) || kind in BRIEFING_KINDS

    /**
     * BMS briefing mode: a half PRINT writes every time ([KbSlot.printLeft]): it is the briefing's page, shown as
     * the file holds it, never planned or printed by this window, whatever a saved plan says.
     */
    fun madeAtPrint(n: Int, side: Char, st: KbPrintState? = state): Boolean =
        !wdpMode(st) && st?.pages?.firstOrNull { it.n == n }?.let { if (side == 'L') it.printLeft else it.printRight } == true

    /** The window's default plan for [mode]: the Mission set in Planner mode, [briefingDefault] in BMS briefing mode; the F-15C's own sets. */
    fun setFor(mode: String): List<Pair<String, String>> =
        if (f15) (if (mode == MissionMode.WDP) F15_WDP_SET else F15_BRIEFING_SET)
        else if (mode == MissionMode.WDP) MISSION_SET else briefingDefault()

    /**
     * The untouched plan was laid by the **Mission set** button ([missionSet]) rather than as the window's default
     * ([layDefault]): it is laid again as the Mission set, not as the default of the mode now. The same in Planner mode.
     */
    var byButton by mutableStateOf(false)

    /** Why a kind cannot be printed now, or null: in BMS briefing mode a page of the Planner's ([offered]). */
    fun unavailable(kind: String, st: KbPrintState? = state): String? =
        if (offered(kind, st)) null else "A page of the Planner's: printed in Planner mode only."

    /** The Mission set's layout this build lays; an untouched set kept with an older one is laid again. */
    const val LAYOUT = 2

    /** `"<n><L|R>"` → a [KbKind]; a half not in the map is left as it is */
    val plan = mutableStateMapOf<String, String>()

    /** `"<n><L|R>"` → the picture file on the BMS PC that half shows or last showed (WDP's `m_Left[n].File`) */
    val pictures = mutableStateMapOf<String, String>()

    /** What is kept between launches. */
    @Serializable
    private data class Saved(
        val plan: Map<String, String> = emptyMap(),
        val pictures: Map<String, String> = emptyMap(),
        val planned: Boolean = false,
        @Serializable(with = MissionModeWire::class) val laidFor: String? = null,
        @Serializable(with = MissionModeWire::class) val madeIn: String? = null,
        /** the Mission set's layout ([LAYOUT]) an untouched set was laid in; absent (0) from a build before 1.3.9 */
        val layout: Int = 0,
        /** the Target pictures halves' own choices ([KneeboardTargets.choices], 1.4.0); absent from an earlier build */
        val targets: Map<String, KbTargetChoice> = emptyMap(),
        /** the untouched plan was laid by the Mission set button ([byButton], 1.4.1); absent (false) from an earlier build */
        val byButton: Boolean = false,
        /** the mode ([MissionMode]) the plan above is of (1.4.1); absent from an earlier build: its laidFor, else madeIn */
        @Serializable(with = MissionModeWire::class) val planMode: String? = null,
        /** the other mode's plan, kept for when the PC is switched back to it (1.4.1, one plan per mode) */
        val other: Map<@Serializable(with = MissionModeWire::class) String, ModePlan> = emptyMap(),
        /** the halves' chart pages ([charts], 1.4.2); absent from an earlier build */
        val charts: Map<String, KbChartPick> = emptyMap(),
        /**
         * the aircraft the window is on ([KbAircraft], 1.4.2); absent: the F-16. Everything above is always the F-16's
         * plan, so an earlier build reads the F-16's; the F-15C's own plan is [f15], a Saved of its own as JSON.
         */
        val aircraft: String? = null,
        val f15: String? = null,
        /** the mission's aircraft type when the pilot last chose the aircraft by hand ([chosenFor]) */
        val chosenFor: String? = null,
    )

    /** One mode's plan, kept while the PC is in the other mode ([Saved.other]). */
    @Serializable
    internal class ModePlan(
        val plan: Map<String, String> = emptyMap(),
        val planned: Boolean = false,
        @Serializable(with = MissionModeWire::class) val laidFor: String? = null,
        @Serializable(with = MissionModeWire::class) val madeIn: String? = null,
        val layout: Int = 0,
        val byButton: Boolean = false,
    )

    /** The mode ([MissionMode]) [plan] is of; null before one was laid. */
    var planMode by mutableStateOf<String?>(null)

    /** The other mode's plan, by mode, kept until the PC is switched back to it. */
    private val stashed = HashMap<String, ModePlan>()

    /**
     * The PC is in [now]: the plan of the mode it was in is put aside and [now]'s own comes back (none yet: the window
     * lays [now]'s default), so a Planner-mode plan of the Planner's pages never prints in BMS briefing mode and comes back
     * with Planner mode.
     */
    private fun planFor(now: String) {
        val was = planMode
        if (was == null || was == now) { planMode = now; return }
        stashed[was] = ModePlan(plan.toMap(), planned, laidFor, madeIn, layout, byButton)
        val back = stashed.remove(now)
        plan.clear(); plan.putAll(back?.plan.orEmpty().filter { (k, v) -> halfKey(k) && v != KbKind.LEAVE && KneeboardPages.of(v) != null })
        planned = back?.planned ?: false
        laidFor = back?.laidFor
        madeIn = back?.madeIn
        layout = back?.layout ?: 0
        byButton = back?.byButton ?: false
        relaid = null
        planMode = now
        save()
    }

    /** The plan as the device kept it; nothing (a fresh start) when there is none or it cannot be read. */
    private fun restore() {
        val s = decode(runCatching { Repo.getString(SAVED_KEY) }.getOrNull()) ?: return
        // the top level is the F-16's plan; the F-15C's is its own Saved inside it (1.4.2)
        aircraft = KbAircraft.of(s.aircraft)
        chosenFor = s.chosenFor
        if (aircraft == KbAircraft.F16) { applySaved(s); otherJson = s.f15 }
        else { applySaved(decode(s.f15) ?: Saved()); otherJson = encode(s.copy(aircraft = null, f15 = null, chosenFor = null)) }
        if (!hasSide(selSide)) selSide = KbAircraft.sides(aircraft).first()
    }

    private fun decode(v: String?): Saved? = v?.let { runCatching { Repo.json.decodeFromString(Saved.serializer(), it) }.getOrNull() }
    private fun encode(s: Saved): String = Repo.json.encodeToString(Saved.serializer(), s)

    /** This aircraft's plan as it is now, as kept ([Saved], without the other aircraft's). */
    private fun current() = Saved(plan.toMap(), pictures.toMap(), planned, laidFor, madeIn, layout, KneeboardTargets.choices.toMap(), byButton, planMode, stashed.toMap(), charts.toMap())

    /** One aircraft's kept plan put into the window's state. */
    private fun applySaved(s: Saved) {
        // a kind this build does not draw (kept by another version) is left out: it would never be drawn for the PC
        plan.clear(); plan.putAll(s.plan.filter { (k, v) -> halfKey(k) && v != KbKind.LEAVE && KneeboardPages.of(v) != null })
        pictures.clear(); pictures.putAll(s.pictures.filter { (k, v) -> halfKey(k) && v.isNotBlank() })
        planned = s.planned
        laidFor = s.laidFor
        madeIn = s.madeIn
        layout = s.layout
        byButton = s.byButton
        planMode = s.planMode ?: s.laidFor ?: s.madeIn
        stashed.clear(); stashed.putAll(s.other.filterKeys { it != planMode })
        KneeboardTargets.choices.clear(); KneeboardTargets.choices.putAll(s.targets.filter { (k, v) -> halfKey(k) && v.ids.isNotEmpty() })
        charts.clear(); charts.putAll(s.charts.filter { (k, v) -> halfKey(k) && v.file.isNotBlank() })
    }

    /** Everything one aircraft's plan holds, emptied (before the other aircraft's is put in). */
    private fun clearPlan() {
        plan.clear(); pictures.clear(); charts.clear()
        planned = false; laidFor = null; madeIn = null; relaid = null; layout = 0; byButton = false
        planMode = null; stashed.clear()
        browse = null; KneeboardTargets.choices.clear(); KneeboardTargets.picking = null
    }

    /**
     * The window on [to]'s pages (1.4.2): this aircraft's plan put aside, [to]'s own back (none yet: the next read of
     * the pages lays its default). [byHand]: the pilot's choice, which holds for the mission's aircraft now; else the
     * window followed the mission ([followMission]).
     */
    fun switchAircraft(to: String, byHand: Boolean) {
        val want = KbAircraft.of(to)
        if (byHand) chosenFor = missionAircraftType().orEmpty()
        if (want == aircraft) { if (byHand) save(strong = true); return }
        val cur = encode(current())
        val other = decode(otherJson)
        clearPlan()
        aircraft = want
        if (other != null) applySaved(other)
        otherJson = cur
        state = null; results = emptyList(); chartNotice = null
        // a chart being placed is offered the new aircraft's next free half
        chartBrowse?.let { it.page = 0; it.side = null }
        selN = 1; selSide = KbAircraft.sides(want).first()
        stamp++
        save(strong = byHand)
    }

    /** The mission's aircraft type ("F-16CM-52", "F-15C"), from the briefing of the mission the Mission section shows, else BMS's files. */
    fun missionAircraftType(): String? {
        fun of(d: com.bmscompanion.app.data.mission.MissionData?) = d?.briefing?.let { b -> runCatching { b.ownFlight()?.aircraft }.getOrNull() }?.ifBlank { null }
        return of(MissionLink.mission.value) ?: of(MissionLink.bmsFiles.value)
    }

    /**
     * Follows the mission's aircraft (an F-15C flight → the F-15C's pages) unless the pilot chose by hand while the
     * mission's aircraft was the same as now. Called before the pages are read.
     */
    private fun followMission() {
        val type = missionAircraftType() ?: return
        val want = KbAircraft.forType(type) ?: return
        val hand = chosenFor
        if (hand != null && hand == type) return
        if (hand != null) chosenFor = null
        if (want != aircraft) switchAircraft(want, byHand = false)
    }

    private fun halfKey(k: String) = k.length in 2..3 && k.last() in "LR" && k.dropLast(1).toIntOrNull() in 1..16

    /**
     * Keeps the plan on the device, for the next launch, and on the PC for every device (PlannerSync.KNEEBOARD, 1.4.2):
     * [strong] when the pilot changed it ([touched], the Mission set button), weak when the window laid it by itself, so
     * a tablet's first default never replaces the plan made on the PC. Never throws.
     */
    private fun save(strong: Boolean = pilotLay) {
        runCatching {
            // the top level is always the F-16's plan (what an earlier build reads); the F-15C's is kept inside it
            val cur = current()
            val top = if (aircraft == KbAircraft.F16) cur.copy(f15 = otherJson, chosenFor = chosenFor)
            else (decode(otherJson) ?: Saved()).copy(aircraft = KbAircraft.F15, f15 = encode(cur), chosenFor = chosenFor)
            Repo.putString(SAVED_KEY, encode(top))
        }
        com.bmscompanion.app.data.mission.PlannerSync.changed(com.bmscompanion.app.data.mission.PlannerSync.KNEEBOARD, strong)
    }

    /** the Mission set button is laying the plan: its save is the pilot's ([save]) */
    private var pilotLay = false

    /** The plan as every device shares it: what the device keeps in [SAVED_KEY]. */
    fun sharedValue(): String? = runCatching { Repo.getString(SAVED_KEY) }.getOrNull()

    /** Takes another device's plan ([sharedValue]): kept here as this device's, then read as a launch reads it. */
    fun adoptShared(v: String): Boolean {
        runCatching { Repo.json.decodeFromString(Saved.serializer(), v) }.getOrNull() ?: return false
        runCatching { Repo.putString(SAVED_KEY, v) }
        reloadSaved()
        return true
    }

    /** Forgets the plan here and on the device: the next time the pages are read, the window opens on the Mission set. */
    fun forget() {
        plan.clear(); pictures.clear()
        planned = false; laidFor = null; madeIn = null; relaid = null; browse = null; layout = 0; byButton = false
        planMode = null; stashed.clear()
        KneeboardTargets.choices.clear(); KneeboardTargets.picking = null; KneeboardNotes.editing = null
        charts.clear(); chartBrowse = null; chartNotice = null
        aircraft = KbAircraft.F16; otherJson = null; chosenFor = null
        runCatching { Repo.putString(SAVED_KEY, null) }
    }

    /** The plan as the device kept it, read again (what a launch finds): for the checks. */
    fun reloadSaved() {
        plan.clear(); pictures.clear(); planned = false; laidFor = null; madeIn = null; relaid = null; layout = 0; byButton = false
        planMode = null; stashed.clear()
        KneeboardTargets.choices.clear()
        charts.clear(); aircraft = KbAircraft.F16; otherJson = null; chosenFor = null
        restore()
    }

    fun picture(n: Int, side: Char): String? = pictures["$n$side"]

    /** whether the plan has been set once, so the Mission set is only put in by itself the first time */
    var planned by mutableStateOf(false)

    /** the mode ([MissionMode]) the plan is the untouched Mission set of; null once a half was changed by hand */
    var laidFor by mutableStateOf<String?>(null)

    /** the mode in force when the plan was last laid or changed */
    var madeIn by mutableStateOf<String?>(null)

    /** the sentence saying the Mission set was laid again for a new mode, until the plan is next changed */
    var relaid by mutableStateOf<String?>(null)

    /** the layout ([LAYOUT]) the untouched Mission set was laid in; 0 = before 1.3.9 (or none) */
    var layout by mutableStateOf(0)

    /** Browse picture…'s chooser while it is open: the file picked, and the page it would go on. */
    var browse by mutableStateOf<PictureBrowse?>(null)

    class PictureBrowse(val path: String, page: Int, val side: Char?) {
        var page by mutableStateOf(page)
    }

    /** the PC's pages as last read, and the sentence it gave when it could not read them */
    var state by mutableStateOf<KbPrintState?>(null)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)

    /** the half in the preview */
    var selN by mutableStateOf(2)
    var selSide by mutableStateOf('L')

    /** the half being drawn for the PC while a print runs, shown in the preview; null when not printing */
    var printing by mutableStateOf<Pair<Int, Char>?>(null)
    var busy by mutableStateOf(false)
    var progress by mutableStateOf<String?>(null)

    /** what the last Print or Put BMS's page back answered, one line per file, and what it was */
    var results by mutableStateOf<List<KbFileResult>>(emptyList())
    var resultsOf by mutableStateOf<String?>(null)

    /** bumped after anything that changes the files, so the thumbnails are fetched again */
    var stamp by mutableStateOf(0)

    // after every property above: the plan kept on the device is put back into them
    init { restore() }

    /**
     * What half [n] [side] gets: in BMS briefing mode a half PRINT writes is always the briefing's page ([madeAtPrint]: left as
     * it is), and a page of the Planner's left in a plan is never printed ([offered]).
     */
    fun kind(n: Int, side: Char): String {
        if (!hasSide(side) || madeAtPrint(n, side)) return KbKind.LEAVE
        val k = plan["$n$side"] ?: return KbKind.LEAVE
        return if (offered(k)) k else KbKind.LEAVE
    }

    /**
     * Plans [kind] on half [n] [side]. Refused, the plan left as it is, for a half PRINT writes in BMS briefing mode (the
     * simpler and safe choice: the next PRINT would write it again) and for a kind the mode does not offer.
     */
    fun set(n: Int, side: Char, kind: String) {
        if (!hasSide(side) || madeAtPrint(n, side) || !offered(kind)) return
        if (kind == KbKind.LEAVE) plan.remove("$n$side") else plan["$n$side"] = kind
        touched()
    }

    /** A Target pictures half's choice was changed by hand ([KneeboardTargets.choose]): kept like any change of the plan. */
    internal fun keep() = touched()

    /** The plan was changed by hand: it is no longer a Mission set to lay again for another mode. */
    private fun touched() {
        planned = true
        laidFor = null
        byButton = false
        madeIn = mode()
        planMode = madeIn
        relaid = null
        chartNotice = null
        save(strong = true)
    }

    fun slot(n: Int): KbSlot? = state?.pages?.firstOrNull { it.n == n }

    /** a page file the PC can print into: there, readable and in a format it writes */
    fun printable(s: KbSlot?) = s != null && !s.missing && s.problem == null

    /**
     * The Mission section's mode the pages are planned for ([MissionMode.WDP] or [MissionMode.BRIEFING]): the PC's, as
     * the pages came with it ([KbPrintState.mode]); from a PC that does not say, what its `/api/info` said.
     */
    fun mode(st: KbPrintState? = state): String =
        st?.mode?.let { MissionMode.of(it) } ?: MissionLink.info.value?.mission?.mode?.let { MissionMode.of(it) } ?: MissionMode.BRIEFING

    /** Planner mode: PRINT makes no pages, so every one is the Planner's. */
    fun wdpMode(st: KbPrintState? = state): Boolean = mode(st) == MissionMode.WDP

    /**
     * The pages the Mission set uses ([MISSION_SET]: three).
     * - **Planner mode**: the first three pages that exist and can be written (1, 2 and 3 on a stock install): the
     *   making at PRINT is paused there (`PagesStatus.suspended`).
     * - **BMS briefing mode**: the first three page pairs PRINT does not write, that exist and can be written.
     */
    fun missionPages(st: KbPrintState? = state): List<Int> = freePages(st).take(MISSION_SET.size)

    /** The pages the window's default plan uses ([setFor] the mode): the Mission set's in Planner mode, two in BMS briefing mode. */
    fun defaultPages(st: KbPrintState? = state): List<Int> = freePages(st).take(setFor(mode(st)).size)

    /** The pages that can be printed and, in BMS briefing mode, are not made at PRINT ([missionPages]), in order. */
    private fun freePages(st: KbPrintState?): List<Int> {
        val usable = st?.pages.orEmpty().filter { printable(it) }
        val free = if (wdpMode(st)) usable
        else if (f15) usable.filter { !it.printRight }
        else usable.filter { !it.printLeft && !it.printRight }
        return free.map { it.n }.sorted()
    }

    /** [set]'s halves on [pages], pair by pair. */
    private fun planOf(pages: List<Int>, set: List<Pair<String, String>>): Map<String, String> = buildMap {
        pages.zip(set).forEach { (n, kinds) ->
            if (kinds.first != KbKind.LEAVE) put("${n}L", kinds.first)
            if (kinds.second != KbKind.LEAVE) put("${n}R", kinds.second)
        }
    }

    /** The Mission set's halves on [pages] ([MISSION_SET]). */
    private fun missionPlan(pages: List<Int>): Map<String, String> = planOf(pages, MISSION_SET)

    /** The window's default plan for the mode in force ([setFor] on [defaultPages]). */
    fun defaultPlan(): Map<String, String> = planOf(defaultPages(), setFor(mode()))

    /** What the untouched plan would be laid as now: the Mission set when its button laid it (Planner mode), else the default. */
    private fun untouchedPlan(): Map<String, String> = if (byButton && wdpMode() && !f15) missionPlan(missionPages()) else defaultPlan()

    /**
     * The **Mission set** button: in Planner mode [MISSION_SET] (Briefing + Weather, the DataCard, the Coordination Card) on
     * pages 1, 2 and 3; in BMS briefing mode the window's default there ([layDefault]), never a page of the Planner's.
     * In place of whatever was planned. Answers the pages it used.
     */
    /** [missionSet] from its button: the pilot's choice, which every device takes (PlannerSync, 1.4.2). */
    fun missionSetPressed(): List<Int> {
        pilotLay = true
        try { return missionSet() } finally { pilotLay = false }
    }

    fun missionSet(): List<Int> {
        // the F-15C's pages are one half each: its own set ([setFor]) in either mode
        if (!wdpMode() || f15) return layDefault()
        val pages = missionPages()
        lay(missionPlan(pages), button = true)
        return pages
    }

    /** The window's default plan, in place of whatever was planned: the Mission set in Planner mode, [briefingDefault] in BMS briefing mode. */
    fun layDefault(): List<Int> {
        val pages = defaultPages()
        lay(planOf(pages, setFor(mode())), button = false)
        return pages
    }

    private fun lay(p: Map<String, String>, button: Boolean) {
        plan.clear()
        plan.putAll(p)
        p.keys.mapNotNull { it.dropLast(1).toIntOrNull() }.minOrNull()?.let { selN = it; selSide = KbAircraft.sides(aircraft).first() }
        planned = true
        laidFor = mode()
        madeIn = laidFor
        planMode = laidFor
        byButton = button
        relaid = null
        layout = LAYOUT
        save()
    }

    /** The untouched plan laid again as it was laid: by the button, the Mission set; else the default of the mode now. */
    private fun layAgain() { if (byButton) missionSet() else layDefault() }

    fun leaveAll() { plan.clear(); touched() }

    // ---------------------------------------------------------------- Browse picture… (WDP's Browse Picture)

    /**
     * WDP's Browse Picture: the Open picture window on the BMS PC, starting at [from] when given (the picture the
     * chooser shows), else at the picture this half last had, else at the last picture opened, else in the Falcon BMS
     * folder, as WDP does; then the chooser ([browse]) on page [n] with [side] offered first. Nothing changes until the
     * chooser's Insert.
     */
    suspend fun browsePicture(n: Int, side: Char? = null, from: String? = null) {
        if (busy) return
        val start = from ?: side?.let { pictures["$n$it"] } ?: WdpFiles.last(KneeboardPictures.LAST_FILE)
        val startName = WdpFiles.nameOf(start)
        val f = PcFiles.open(
            "Open picture",
            startDir = start?.dropLast(startName.length)?.trimEnd('\\', '/')?.ifEmpty { null } ?: "@bms",
            filters = KneeboardPictures.FILTERS,
            fileName = startName.ifEmpty { null },
        ) ?: return
        WdpFiles.remember(KneeboardPictures.LAST_FILE, f)
        browse = PictureBrowse(f.path, n.coerceIn(1, 16), side)
        KneeboardPictures.load(f.path, fresh = true)
    }

    /**
     * A half's own **Picture…**: when the half has had a picture (it keeps its path when set to another kind, as WDP's
     * `m_Left[n].File` stays), the chooser opens on that picture again, with Insert, the page buttons and Another
     * picture… as ever; a half that never had one opens the Open picture window ([browsePicture]).
     */
    suspend fun pictureFor(n: Int, side: Char) {
        if (busy) return
        val had = pictures["$n$side"]
        if (had == null) { browsePicture(n, side); return }
        browse = PictureBrowse(had, n.coerceIn(1, 16), side)
        KneeboardPictures.load(had, fresh = true)
    }

    /** The chooser's Insert: the picture on page [PictureBrowse.page]'s [side] half (WDP's `<- Insert` / `Insert ->`). */
    fun insertPicture(side: Char): Boolean {
        val b = browse ?: return false
        if (!hasSide(side) || !printable(slot(b.page)) || madeAtPrint(b.page, side) || KneeboardPictures.cached(b.path)?.image == null) return false
        pictures["${b.page}$side"] = b.path
        set(b.page, side, KbKind.PICTURE)
        selN = b.page; selSide = side
        browse = null
        return true
    }

    fun cancelPicture() { browse = null }

    /**
     * The untouched Mission set [missionSet] would lay now differs from the plan: the pages that can be printed changed
     * (another theater with fewer page files, the briefing's page moved). A plan changed by hand is never laid again. Halves
     * planned onto a page file that cannot take them now are kept, not dropped — [jobs] and the table leave them out —
     * so a theater without the pages, or a page held open for a moment, does not cost the pilot the plan (WDP keeps its
     * sixteen pages whatever the theater).
     */
    private fun missionSetMoved(): Boolean {
        if (laidFor == null) return false
        val want = untouchedPlan()
        if (want.isEmpty()) return false
        return want != plan.toMap()
    }

    /** The files a print would write: page n with its left and right kinds, for every page with anything on it. */
    fun jobs(): List<Triple<Int, String, String>> = (1..16).mapNotNull { n ->
        // a kind this mode cannot fill ([unavailable]) is left as it is, never printed empty
        val l = kind(n, 'L').let { if (unavailable(it) != null) KbKind.LEAVE else it }
        val r = kind(n, 'R').let { if (unavailable(it) != null) KbKind.LEAVE else it }
        if (l == KbKind.LEAVE && r == KbKind.LEAVE || !printable(slot(n))) null else Triple(n, l, r)
    }

    /** Reads the PC's pages again. */
    suspend fun load() {
        loading = true
        // the plan (and the Planner's flight, whose targets a page lists) made on another device first: the PC's when it
        // is newer than this device's, before anything below would lay a default (PlannerShared, 1.4.2)
        PlannerShared.sync()
        // the mission's aircraft: an F-15C flight's pages unless the pilot chose by hand (1.4.2)
        followMission()
        val ac = aircraft
        val a = MissionLink.kbState(ac)
        // a refusal may still carry the state (no page folder for this theater): both are kept
        // (a PC before 1.4.2 knows the F-16's pages only, and answers with them whatever is asked: never planned on)
        val older = ac != KbAircraft.F16 && a.value != null && a.value.aircraft != ac
        state = if (older) null else a.value
        error = if (older) "BMS Companion on the PC is older than this device's: it writes the F-16's pages only. Update it for the F-15C's."
        else a.error ?: a.value?.error
        if (older) { loading = false; return }
        if (a.value != null && a.value.pages.isNotEmpty()) {
            val now = mode(a.value)
            // one plan per mode (1.4.1): the other mode's put aside, this mode's own back
            planFor(now)
            // BMS briefing mode's default holds the Target pictures only where the mission has a target the PC can draw:
            // the list is read before the default is laid or compared (briefingDefault)
            if (now != MissionMode.WDP && (!planned || laidFor != null)) {
                try { KneeboardTargets.load(force = true) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
            }
            val what = "your Noteboard" + (if (briefingDefault().any { it.second == KbKind.TARGET_PICTURES }) ", the target pictures" else "") +
                ", the route map and the departure chart, on the pages PRINT leaves free."
            when {
                !planned -> layDefault()
                // an untouched plan of the other mode is laid again: page 1 is the Planner's in Planner mode
                laidFor != null && laidFor != now -> {
                    layAgain()
                    relaid = if (now == MissionMode.WDP) "Mission set laid again for Planner mode: the Planner's pages start at page 1."
                    else "Laid again for the BMS briefing: $what"
                }
                // an untouched plan an earlier build laid in its older layout (1.3.8: the two cards alone)
                laidFor != null && layout < LAYOUT -> {
                    layAgain()
                    relaid = if (now == MissionMode.WDP) "Mission set laid again: Briefing and Weather first, then the DataCard and the Coordination Card."
                    else "Laid again: $what"
                }
                // an untouched plan whose pages moved (another theater, the briefing's page moved): laid on the pages now
                missionSetMoved() -> layAgain()
                // anything else is the pilot's plan, kept as it is
                else -> Unit
            }
        }
        loading = false
    }

    /**
     * The half the chart chooser offers first: the first that can be printed and has nothing planned — on the pages
     * the default plan uses first (in BMS briefing mode never a half PRINT writes), then any other — so a second chart
     * never takes the first one's place unless the pilot picks that page. With every half planned, the first page that
     * can be printed, its planned half named in the chooser.
     */
    fun suggestChart(b: ChartBrowse) {
        val at = freeHalf()
        b.page = at.first; b.side = at.second
    }

    /** The next half with nothing planned, on a page that can be printed; else the first that can. */
    private fun freeHalf(): Pair<Int, Char> {
        val sides = KbAircraft.sides(aircraft)
        val first = freePages(state)
        val order = first + (1..16).filter { it !in first }
        val halves = order.asSequence().flatMap { n -> sides.asSequence().map { n to it } }
            .filter { (n, side) -> printable(slot(n)) && !madeAtPrint(n, side) }
        return halves.firstOrNull { (n, side) -> plan["$n$side"] == null } ?: halves.firstOrNull() ?: (1 to sides.first())
    }

    /** The Briefing's **Put on kneeboard** (1.5.1): the window opens with the target picker, once its pages are read. */
    var targetsWanted by mutableStateOf(false)

    /** The picker on the half already planned for the target pictures, else on the next free one; it is planned by the picker's Done. */
    fun pickTargets() {
        targetsWanted = false
        val at = (1..16).firstNotNullOfOrNull { n ->
            KbAircraft.sides(aircraft).firstOrNull { kind(n, it) == KbKind.TARGET_PICTURES }?.let { n to it }
        } ?: freeHalf()
        selN = at.first; selSide = at.second
        KneeboardTargets.pick(at.first, at.second)
    }

    /** The chart chooser's Insert: the chart on its page's [side] half, which shows in the preview; then the table. */
    fun insertChart(side: Char): Boolean {
        val b = chartBrowse ?: return false
        if (b.page !in 1..16 || !hasSide(side) || !printable(slot(b.page)) || madeAtPrint(b.page, side)) return false
        charts["${b.page}$side"] = b.pick
        set(b.page, side, KbKind.CHART)
        selN = b.page; selSide = side
        chartBrowse = null
        chartNotice = "Chart placed on page ${b.page}, ${KneeboardPages.knee(side)}: ${b.pick.title}. Press Print to put it in the cockpit."
        return true
    }

    fun cancelChart() { chartBrowse = null }

    /**
     * Draws every planned half in [layer]'s page host, one after another, and sends each page file to the PC as soon as
     * both its halves are drawn. One answer per file comes back; the pages are read again at the end.
     */
    suspend fun print(layer: GraphicsLayer) {
        if (busy) return
        val jobs = jobs()
        if (jobs.isEmpty()) return
        busy = true
        resultsOf = "Print"
        results = emptyList()
        val out = ArrayList<KbFileResult>()
        try {
            // the Planner's pages hold the mission of now before any is drawn (Planner not on screen)
            if (wdpMode()) { progress = "Reading the mission…"; KneeboardPlannerPrep.ensure() }
            val halves = jobs.sumOf { (_, l, r) -> (if (l != KbKind.LEAVE) 1 else 0) + (if (r != KbKind.LEAVE) 1 else 0) }
            var done = 0
            for ((n, l, r) in jobs) {
                val file = slot(n)?.file?.ifBlank { null } ?: KneeboardPages.fileOf(n)
                val sent = arrayOfNulls<KbHalf>(2)
                var failed: String? = null
                var skipped = 0
                for ((i, side) in listOf('L', 'R').withIndex()) {
                    val kind = if (i == 0) l else r
                    if (kind == KbKind.LEAVE) continue
                    done++
                    if (kind == KbKind.PICTURE) {
                        // not drawn here: the PC reads the file at this print, as WDP reads it at its save, and draws the
                        // half from the file's own pixels; a picture gone or unreadable by then leaves its half as it is
                        val path = picture(n, side)
                        if (path == null) {
                            out += KbFileResult("$file, ${KneeboardPages.knee(side)}", KbFileResult.REFUSED,
                                "Page $n, ${KneeboardPages.knee(side)}, was left as it is: no picture was chosen for it.")
                            results = out.toList()
                            skipped++
                            continue
                        }
                        sent[i] = KbHalf(kind, "Picture: ${KneeboardPictures.nameOf(path)}", picture = path)
                        continue
                    }
                    if (kind == KbKind.TARGET_PICTURES) {
                        // every picture of the half drawn by the PC before the page is captured: a half whose list or
                        // pictures cannot be had is left as it is, never printed with blanks
                        progress = "Drawing the target pictures for page $n, ${KneeboardPages.knee(side)} ($done of $halves)…"
                        val why = KneeboardTargets.prepare(n, side)
                        if (why != null) {
                            out += KbFileResult("$file, ${KneeboardPages.knee(side)}", KbFileResult.REFUSED, why)
                            results = out.toList()
                            skipped++
                            continue
                        }
                    }
                    progress = "Drawing page $n, ${KneeboardPages.knee(side)} ($done of $halves)…"
                    KneeboardPages.preload(kind)
                    KneeboardPages.fresh()
                    printing = n to side
                    // the composition hears of the page to draw now, not whenever the next global snapshot is sent: a
                    // half set from here was sometimes never composed, and the half before it was captured in its place
                    androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                    KneeboardPages.settle()
                    // captured only once the host has drawn this very page, never the one before it
                    if (!KneeboardPages.awaitDrawn(layer, kind, n, side)) {
                        failed = "This device did not draw page $n (${KneeboardPages.knee(side)}) in time, so nothing was sent for it: press Print again."
                        break
                    }
                    // a Target pictures half drew every picture it was given ([KneeboardTargets.prepare] fetched them)
                    if (kind == KbKind.TARGET_PICTURES) {
                        val want = KneeboardTargets.itemsFor(n, side).size * 2
                        val said = KneeboardTargets.drawn["$n$side"].orEmpty()
                        if (want == 0 || !said.contains(" $want of $want pictures")) {
                            out += KbFileResult("$file, ${KneeboardPages.knee(side)}", KbFileResult.REFUSED,
                                "Page $n, ${KneeboardPages.knee(side)}, was left as it is: its target pictures were not all on the page when it was drawn.")
                            results = out.toList()
                            skipped++
                            continue
                        }
                    }
                    val png = KneeboardPages.capturePng(layer)
                    if (png == null) { failed = "This device could not draw page $n (${KneeboardPages.knee(side)}): ${KneeboardPages.lastError ?: "no picture"}."; break }
                    sent[i] = KbHalf(kind, KneeboardPages.label(kind), KneeboardPages.base64(png))
                }
                printing = null
                if (failed != null) {
                    out += KbFileResult(file, KbFileResult.REFUSED, failed)
                } else if (sent.all { it == null }) {
                    // every half planned here was a picture with none chosen: the file is not touched
                    if (skipped == 0) out += KbFileResult(file, KbFileResult.UNCHANGED)
                } else {
                    val pics = sent.mapNotNull { it?.picture?.ifBlank { null } }
                    progress = if (pics.isEmpty()) "Writing $file…"
                    else "Writing $file (the PC reads ${pics.joinToString(" and ") { KneeboardPictures.nameOf(it) }})…"
                    val a = MissionLink.kbPrintFile(KbFileSend(n, sent[0].takeIf { hasSide('L') }, sent[1], aircraft = aircraft))
                    val v = a.value
                    // a Picture half the PC could not read is its own line, as the window names a half
                    val halfWhy = listOf('L' to v?.leftRefused, 'R' to v?.rightRefused).filter { it.second != null }
                    for ((side, why) in halfWhy) out += KbFileResult("$file, ${KneeboardPages.knee(side)}", KbFileResult.REFUSED, why)
                    val onlyThose = halfWhy.isNotEmpty() && v?.status == KbFileResult.REFUSED &&
                        sent.indices.all { i -> sent[i] == null || (if (i == 0) v.leftRefused else v.rightRefused) != null }
                    if (!onlyThose) {
                        out += v?.let { if (a.error != null && it.reason == null) it.copy(reason = a.error) else it }
                            ?: KbFileResult(file, KbFileResult.REFUSED, a.error ?: "The PC did not answer.")
                    }
                }
                results = out.toList()
            }
            // the pages are read back while still busy, so the window shows the new owners the moment it is free
            printing = null
            results = out.toList()
            stamp++
            progress = "Reading the pages back…"
            load()
        } finally {
            printing = null
            progress = null
            results = out.toList()
            stamp++
            busy = false
        }
    }

    /** Puts BMS's own page back on page [n], or on every page when null. */
    suspend fun putBack(n: Int?) {
        if (busy) return
        busy = true
        resultsOf = if (n == null) "Put BMS's pages back" else "Put BMS's page back"
        progress = if (n == null) "Putting BMS's pages back…" else "Putting BMS's page $n back…"
        try {
            val a = MissionLink.kbShipped(n, aircraft)
            results = a.value ?: listOf(KbFileResult(n?.let { KneeboardPages.fileOf(it) } ?: "All pages", KbFileResult.REFUSED, a.error ?: "The PC did not answer."))
            stamp++
            progress = "Reading the pages back…"
            load()
        } finally {
            progress = null
            stamp++
            busy = false
        }
    }
}

/**
 * Upd Kneeboard: the cockpit's kneeboard pages, and what goes on each (R3-PLAN A15-A18).
 *
 * The F-16's pages are sixteen files, each holding page n of the left knee in its left half and page n of the right
 * knee in its right half. The window lists the sixteen pages with, for each half, what is on it now (a picture from the
 * PC and who made it) and what to put there; **Print** draws every chosen half on this device ([KneeboardPages]) and
 * sends it to the PC, which writes it into the page file in the file's own format, with no backup: a page is made
 * again at will, by a PRINT in BMS or here. **Put BMS's page back** restores BMS's own page where BMS ships one.
 *
 * It needs the PC: not linked, it says so and does nothing else. In BMS briefing mode the pages PRINT makes
 * are marked and left alone, since the next PRINT writes them again; in Planner mode every page is the Planner's.
 *
 * **Browse picture…** (WDP's Browse Picture) opens the Open picture window on the BMS PC, then a chooser in place of the
 * table: the picture as it will fill the half, a page number, **← Insert left** and **Insert right →**, and Cancel.
 */
@Composable
fun ColumnScope.KneeboardPrintWindow(onClose: () -> Unit) {
    val link by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    val linked = link is LinkState.Online
    val s = KneeboardPrintSession
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    // read again when the Mission section's mode changes on the PC (from any device): the Mission set follows it
    val modeNow = info?.mission?.mode
    LaunchedEffect(linked, modeNow) { if (linked && !s.busy) s.load() }
    // the Planner's pages (the DataCard, the target list, the route map, the charts…) filled from BMS's own files when
    // the window is opened outside the Planner: in BMS briefing mode, or before the Planner was first shown (1.4.1)
    val bms by MissionLink.bmsFiles.collectAsState()
    // (Planner mode only: in BMS briefing mode the window offers no page of the Planner's and never fills its pages; the
    // pages it offers read the Mission section's own mission and fields, KneeboardBriefingSource)
    val missionNow by MissionLink.mission.collectAsState()
    LaunchedEffect(linked, modeNow, bms, missionNow?.version, PlannerMissionState.changes) {
        if (!linked || s.busy) return@LaunchedEffect
        if (modeNow?.let { MissionMode.of(it) } == MissionMode.WDP) KneeboardPlannerPrep.ensure() else KneeboardBriefingSource.prepare()
    }
    // the briefing pages were made while the window is open: the pages are read again, so their halves show what has just
    // been written, their owner read from the files
    val lastMade = info?.pages?.lastRun?.time
    val pagesRunning = info?.pages?.running
    LaunchedEffect(lastMade, pagesRunning, info?.pages?.page) { if (linked && !s.busy && s.state != null) { s.load(); s.stamp++ } }
    // the Briefing's Put on kneeboard: the target picker, when the pages and the mission's list have been read
    LaunchedEffect(linked, s.targetsWanted, s.loading, s.state) {
        if (linked && s.targetsWanted && !s.loading && s.state != null) { KneeboardTargets.load(force = true); s.pickTargets() }
    }
    // the window always opens on its page table: a Noteboard editor left open when it closed closes with it, and opens
    // again only when the pilot chooses a Noteboard for a half or presses Edit notes…
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { KneeboardNotes.editing = null } }

    if (!linked) {
        NotLinked(link)
        return
    }
    val st = s.state
    // whose pages: the F-16's or the F-15C's (1.4.2), each with its own plan; the status line beside it
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlannerSegments(
            KbAircraft.ALL.map { KbAircraft.name(it) }, KbAircraft.ALL.map { "Print/Aircraft/$it" }, KbAircraft.ALL.indexOf(s.aircraft),
        ) { i ->
            if (!s.busy) { s.switchAircraft(KbAircraft.ALL[i], byHand = true); scope.launch { s.load() } }
        }
        Box(Modifier.weight(1f)) { StatusLine(st, s.error, s.loading) }
    }
    s.chartBrowse?.let { b ->
        ChartChooser(b, Modifier.weight(1f).fillMaxWidth())
        return
    }
    s.browse?.let { b ->
        PictureChooser(b, Modifier.weight(1f).fillMaxWidth(), scope)
        return
    }
    KneeboardTargets.picking?.let { p ->
        TargetPicker(p, Modifier.weight(1f).fillMaxWidth())
        return
    }
    // a Noteboard half's Edit notes…: the editor and the page beside it, in place of the table (1.4.1)
    KneeboardNotes.editing?.let { e ->
        NoteboardEditor(e.board, Modifier.weight(1f).fillMaxWidth(), n = e.n, side = e.side, probe = "Print/Notes", onDone = { KneeboardNotes.editing = null })
        return
    }
    // the mission's target list, read once a Target pictures half is planned (the cells name what goes on each)
    val wantsTargets = s.plan.values.any { it == KbKind.TARGET_PICTURES }
    LaunchedEffect(wantsTargets, modeNow, info?.mission?.populated?.at, s.stamp) { if (wantsTargets) KneeboardTargets.load(force = true) }
    // a half's Picture… runs in the window's scope: the table (and its cells' scopes) leave as the chooser opens
    val browse: (Int, Char) -> Unit = { n, side -> scope.launch { s.pictureFor(n, side) } }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val wide = maxWidth >= 560.dp
        // the preview is a whole 2:3 page under its two-line caption: as wide as the height allows, up to a third of
        // the window, so a bigger window shows a bigger page (and never less than the 230 dp it had)
        val previewW = minOf(maxWidth * 0.34f, maxOf(200.dp, (maxHeight - 40.dp) * (2f / 3f)))
        // a tall window (a tablet held upright): the table across the whole width, the preview under it
        val tall = wide && maxHeight > maxWidth * 1.2f
        val previewH = minOf(maxHeight * 0.3f, 360.dp)
        if (tall) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PageTable(st, Modifier.weight(1f).fillMaxWidth(), browse)
                Preview(layer, Modifier.fillMaxWidth().height(previewH), across = true)
            }
        } else if (wide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PageTable(st, Modifier.weight(1f).fillMaxHeight(), browse)
                Preview(layer, Modifier.width(previewW).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PageTable(st, Modifier.weight(1f).fillMaxWidth(), browse)
                Preview(layer, Modifier.fillMaxWidth().height(130.dp), across = true)
            }
        }
    }
    Warnings(st)
    Results()
    // (when BMS reads the pages, and the keys that turn them, are Print's tooltip and the guide's: not a footer)
    Buttons(st, layer, scope)
}

// ---------------------------------------------------------------- parts

@Composable
private fun NotLinked(link: LinkState) {
    Text(
        when (link) {
            is LinkState.Offline -> "Lost the link to BMS Companion on the PC (${link.host})."
            is LinkState.Connecting -> "Connecting to BMS Companion on the PC…"
            else -> "Printing to the cockpit kneeboard is done by BMS Companion on the PC, where Falcon BMS runs."
        },
        color = Hud.Text, fontSize = 14.sp, lineHeight = 19.sp,
    )
    Text(
        when (link) {
            is LinkState.Offline -> "The pages you chose are kept, and the window comes back with the link."
            else -> "Connect this device to it in Setup. The pages you choose are kept while the link is down."
        },
        color = Hud.TextDim, fontSize = 12.sp, lineHeight = 16.sp,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Help", probe = "Print/Help") { PlannerGuide.open("print") }
        Spacer(Modifier.weight(1f))
        Btn("Print", enabled = false, primary = true, probe = "Print/Print") { }
    }
}

@Composable
private fun StatusLine(st: KbPrintState?, error: String?, loading: Boolean) {
    // one muted line (where the pages are, then the quiet notes; the whole of it is its tooltip and a tap's), and an
    // amber line only for what needs saying
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val where = listOfNotNull(
            st?.theater?.trim()?.ifBlank { null },
            st?.folder?.ifBlank { null }?.let { f -> "Pages folder: $f" + (st.sharedWith?.let { " (shared with ${it.trim()})" } ?: "") },
        ).joinToString(" · ")
        val s = KneeboardPrintSession
        val wdp = s.wdpMode(st)
        val notes = buildList {
            s.chartNotice?.let { add(it) }
            if (st?.bmsIn3d == true) add("Falcon BMS is in the cockpit now: a page printed now shows the next time you enter it.")
            if (st?.twin == true) add("The high-resolution copies (KoreaObj_HiRes) are written too.")
            // the card prints its own profile, the attack page the Planner's latest attack (AttackFocus): say when they differ
            val kinds = s.plan.values.toSet()
            if (KbKind.ATTACK in kinds && (KbKind.DATACARD_LEFT in kinds || KbKind.DATACARD_RIGHT in kinds))
                KneeboardExtraPages.cardAttackNotice()?.let { add(it) }
        }
        // quiet lines only
        val quiet = buildList {
            if (KbAircraft.rightOnly(s.aircraft)) add("F-15C: its kneeboard is on the right leg only, so each page is the right half of ${KbAircraft.fileOf(s.aircraft, 1)}-${KbAircraft.fileOf(s.aircraft, 16)}.")
            s.relaid?.let { add(it) }
            val made = s.madeIn
            if (st != null && s.planned && s.laidFor == null && made != null && made != s.mode(st))
                add("This plan was made in ${if (made == MissionMode.WDP) MissionMode.WDP_NAME else MissionMode.BRIEFING_NAME}: Mission set lays it out for ${if (wdp) MissionMode.WDP_NAME else MissionMode.BRIEFING_NAME}.")
        }
        val first = when {
            where.isNotEmpty() -> where
            loading -> "Reading the kneeboard pages on the PC…"
            else -> "The kneeboard pages on the PC"
        }
        OneLine((listOf(first) + quiet).joinToString("  ·  "), Hud.TextDim, "Print/Status")
        for ((i, n) in notes.withIndex()) OneLine(n, Hud.Amber, "Print/Note/$i")
        // a plan of this device's own put aside for a newer one from another device (PlannerSync, 1.4.2): never silently
        val sync = com.bmscompanion.app.data.mission.PlannerSync.client
        if (sync.noticeOf == com.bmscompanion.app.data.mission.PlannerSync.KNEEBOARD) sync.notice?.let { said ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1f)) { OneLine(said, Hud.Amber, "Print/Taken") }
                Btn("Use this device's plan", probe = "Print/UseOwn") { com.bmscompanion.app.data.mission.PlannerSync.useAsideSoon(com.bmscompanion.app.data.mission.PlannerSync.KNEEBOARD) }
                Btn("OK", probe = "Print/TakenOk") { sync.dismiss() }
            }
        }
        error?.let { Text(it, color = Hud.Red, fontSize = 12.sp, lineHeight = 15.sp) }
    }
}

/** A line of the window's small print: one line, the rest on a tap (and in its tooltip). */
@Composable
private fun OneLine(text: String, color: Color, probe: String) {
    var full by remember(text) { mutableStateOf(false) }
    Text(
        text, color = color, fontSize = fingerSp(11f), lineHeight = 14.sp, maxLines = if (full) 6 else 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clickable { full = !full }.wdpTip("planner/$probe", text, touch = true),
    )
}

@Composable
private fun PageTable(st: KbPrintState?, modifier: Modifier, browse: (Int, Char) -> Unit) {
    val s = KneeboardPrintSession
    val pages = st?.pages.orEmpty()
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Page", Modifier.width(34.dp), color = Hud.TextFaint, fontSize = 10.sp)
            if (s.hasSide('L')) Text("Left knee", Modifier.weight(1f), color = Hud.TextFaint, fontSize = 10.sp)
            Text(if (s.hasSide('L')) "Right knee" else "Right knee (the F-15C's only kneeboard)", Modifier.weight(1f), color = Hud.TextFaint, fontSize = 10.sp)
        }
        if (pages.isEmpty()) {
            Text(
                if (s.loading) "Reading…" else "No kneeboard pages to show.",
                color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
            return@Column
        }
        Hairline()
        LazyColumn(Modifier.fillMaxSize()) {
            items(pages, key = { it.n }) { slot -> PageRow(slot, browse) }
        }
    }
}

@Composable
private fun PageRow(slot: KbSlot, browse: (Int, Char) -> Unit) {
    val s = KneeboardPrintSession
    val usable = s.printable(slot)
    // a flat row, ruled off from the next (no card per page)
    Row(
        Modifier.fillMaxWidth()
            .drawBehind { drawLine(Hud.Outline.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(0f, size.height - 0.5f), androidx.compose.ui.geometry.Offset(size.width, size.height - 0.5f), 1f) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${slot.n}", color = if (usable) Hud.Text else Hud.TextFaint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
            Text(slot.file.removeSuffix(".dds"), color = Hud.TextFaint, fontSize = 8.sp, lineHeight = 9.sp)
        }
        if (!usable) {
            Text(
                if (slot.missing) "No page file ${slot.file} in this theater: BMS Companion never makes one."
                else slot.problem ?: "This page cannot be printed.",
                color = Hud.TextDim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
        } else {
            // the F-15C's pages are their right halves alone (1.4.2)
            if (s.hasSide('L')) {
                HalfCell(slot, 'L', Modifier.weight(1f), browse)
                Spacer(Modifier.width(4.dp))
            }
            HalfCell(slot, 'R', Modifier.weight(1f), browse)
        }
    }
}

/** [browse] opens Browse picture… for a half, in the window's own scope: the table leaves the screen while the chooser is up. */
@Composable
private fun HalfCell(slot: KbSlot, side: Char, modifier: Modifier, browse: (Int, Char) -> Unit) {
    val s = KneeboardPrintSession
    val kind = s.kind(slot.n, side)
    val selected = s.selN == slot.n && s.selSide == side
    // in BMS briefing mode a half PRINT writes is the briefing's page: shown as the file holds it, no kind to choose (1.4.1)
    val claimed = s.madeAtPrint(slot.n, side)
    val owner = if (side == 'L') slot.left else slot.right
    val ownerKind = if (side == 'L') slot.leftKind else slot.rightKind
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.clip(RoundedCornerShape(3.dp))
            .border(1.dp, if (selected) Hud.Amber.ink(0.7f) else Color.Transparent, RoundedCornerShape(3.dp))
            .clickable(enabled = !s.busy) { s.selN = slot.n; s.selSide = side }
            .padding(2.dp)
            .plannerProbe("Print/Half/${slot.n}$side"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KbThumb(slot.n, side, slot.modified, Modifier.width(24.dp).aspectRatio(2f / 3f).plannerProbe("Print/Thumb/${slot.n}$side"))
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f)) {
            val leave = kind == KbKind.LEAVE
            // what goes on the half (the choice) over who wrote what is on it now, in one box a finger's height
            Row(
                Modifier.fillMaxWidth().height(if (WdpTouch.device) 40.dp else 34.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (leave) Hud.Surface3 else Hud.tint(Hud.Amber, 0.18f))
                    .clickable(enabled = !s.busy) { s.selN = slot.n; s.selSide = side; open = !claimed }
                    .padding(horizontal = 6.dp)
                    .plannerProbe("Print/Pick/${slot.n}$side"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (claimed) "Made at PRINT"
                        else if (kind == KbKind.PICTURE) KneeboardPictures.nameOf(s.picture(slot.n, side)).ifEmpty { "Picture" }
                        else if (kind == KbKind.TARGET_PICTURES) targetsCell(slot.n, side)
                        else if (kind == KbKind.CHART) s.charts["${slot.n}$side"]?.title ?: "Chart"
                        else KneeboardPages.of(kind)?.short ?: kind,
                        color = if (leave) Hud.TextDim else Hud.Amber, fontSize = fingerSp(11.5f), lineHeight = 14.sp,
                        fontWeight = if (leave) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (claimed) "made at every PRINT · now: " + ownerText(owner, ownerKind) else "now: " + ownerText(owner, ownerKind),
                        color = if (claimed) Hud.Amber else Hud.TextFaint, fontSize = fingerSp(9.5f), lineHeight = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!claimed) Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Hud.TextDim, modifier = Modifier.size(16.dp))
            }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    // only the kinds this mode offers: in BMS briefing mode none of the Planner's pages (1.4.1)
                    // a chart page is offered on a half that has had one (the chart viewer's Add to kneeboard puts it there)
                    for (k in KneeboardPages.kinds.filter { s.offered(it.id) && (it.id != KbKind.CHART || s.charts.containsKey("${slot.n}$side")) }) {
                        val why = s.unavailable(k.id)
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(k.label, fontSize = 13.sp, color = if (why != null) Hud.TextFaint else if (k.id == kind) Hud.Amber else Hud.Text)
                                    if (why != null) Text(why, fontSize = 11.sp, color = Hud.TextFaint)
                                }
                            },
                            enabled = why == null,
                            onClick = {
                                open = false
                                // Picture opens Browse picture… for this half: the picture goes on it with Insert;
                                // Target pictures opens the picker on the mission's next targets, and goes on the half with Done;
                                // a Noteboard opens its editor, the page beside it (1.4.1)
                                if (k.id == KbKind.PICTURE) browse(slot.n, side)
                                else if (k.id == KbKind.TARGET_PICTURES) KneeboardTargets.pick(slot.n, side)
                                else if (k.id in KneeboardNotes.ids) { s.set(slot.n, side, k.id); KneeboardNotes.editing = KneeboardNotes.Editing(KneeboardNotes.boardOf(k.id), slot.n, side) }
                                else s.set(slot.n, side, k.id)
                            },
                            modifier = Modifier.plannerProbe("Print/Kind/${k.id}"),
                        )
                    }
                }
        }
    }
}

/** What is on a half page now, as the PC reads it from the file. */
@Composable
private fun KbThumb(n: Int, side: Char, modified: Long, modifier: Modifier, width: Int = 96) {
    val stamp = KneeboardPrintSession.stamp
    val ac = KneeboardPrintSession.aircraft
    val img by produceState<ImageBitmap?>(null, n, side, modified, stamp, width, ac) {
        value = MissionLink.fetchBytes(MissionLink.kbThumbPath(n, side, width, ac))?.let { Repo.decodeBitmap(it) }?.asImageBitmap()
    }
    Box(modifier.clip(RoundedCornerShape(2.dp)).background(Color(0xFF30353C))) {
        img?.let { Image(it, contentDescription = "Page $n, ${KneeboardPages.knee(side)}, now", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    }
}

private fun ownerText(owner: String, kind: String?): String = when (owner) {
    KbOwner.BMS -> "BMS's own page"
    KbOwner.HTMLBRIEF -> "html_brief"
    KbOwner.WDP -> "Weapon Delivery Planner"
    KbOwner.COMPANION -> "BMS Companion" + (kind?.let { ": " + (KneeboardPages.of(it)?.short ?: it) } ?: "")
    KbOwner.MISSING -> "No page file"
    else -> "Another tool"
}

/**
 * The half picked in the table, as it will be printed; a half left as it is shows what is on it now. While a print
 * runs it shows each half as it is drawn: this is where the page is captured ([KneeboardPageHost] records into [layer]).
 */
@Composable
private fun Preview(layer: GraphicsLayer, modifier: Modifier, across: Boolean = false) {
    val s = KneeboardPrintSession
    val at = s.printing
    val n = at?.first ?: s.selN
    val side = at?.second ?: s.selSide
    val kind = KneeboardPages.of(s.kind(n, side)) ?: KneeboardPages.LEAVE
    val slot = s.slot(n)
    // worked out apart: `if (kind.draw == null) … else if (kind.id == KbKind.PICTURE) …` is miscompiled by Kotlin/Wasm
    // into a string switch on `kind.draw` (a lambda), which trapped and froze the browser (CLAUDE.md, Gotchas)
    val leftAsIs = kind.draw == null
    val picture = kind.id == KbKind.PICTURE
    val caption = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                "Page $n · ${KneeboardPages.knee(side)}  " + (
                    if (leftAsIs) "Left as it is: " + ownerText((if (side == 'L') slot?.left else slot?.right) ?: KbOwner.OTHER, if (side == 'L') slot?.leftKind else slot?.rightKind)
                    else if (picture) "Picture: " + KneeboardPictures.nameOf(s.picture(n, side)).ifEmpty { "none chosen" } + ", stretched to fill the half page"
                    else kind.label),
                color = if (kind.draw == null) Hud.TextDim else Hud.Amber, fontSize = fingerSp(11f), lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            s.progress?.let { Text(it, color = Hud.Cyan, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            // a Noteboard half is composed in its editor (1.4.1)
            if (kind.id in KneeboardNotes.ids && at == null) Btn("Edit notes…", enabled = !s.busy, probe = "Print/EditNotes") {
                KneeboardNotes.editing = KneeboardNotes.Editing(KneeboardNotes.boardOf(kind.id), n, side)
            }
        }
    }
    val page = @Composable { m: Modifier ->
        Box(m.clip(RoundedCornerShape(3.dp)).background(Color(0xFF30353C)).plannerProbe("Print/Preview"), contentAlignment = Alignment.Center) {
            if (kind.draw == null) KbThumb(n, side, slot?.modified ?: 0, Modifier.fillMaxSize(), width = 384)
            else KneeboardPageHost(kind, n, side, Modifier.fillMaxSize(), layer)
        }
    }
    if (across) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            page(Modifier.fillMaxHeight().aspectRatio(2f / 3f))
            Box(Modifier.weight(1f)) { caption() }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            caption()
            page(Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(2f / 3f))
        }
    }
}

@Composable
private fun Warnings(st: KbPrintState?) {
    val s = KneeboardPrintSession
    val wdp = s.wdpMode(st)
    // in Planner mode PRINT makes no pages: nothing is replaced
    val atPrint = if (wdp) emptyList() else (1..16).flatMap { n ->
        val slot = s.slot(n) ?: return@flatMap emptyList()
        listOfNotNull(
            "${n} left".takeIf { slot.printLeft && s.kind(n, 'L') != KbKind.LEAVE },
            "${n} right".takeIf { slot.printRight && s.kind(n, 'R') != KbKind.LEAVE },
        )
    }
    // the Planner keeps a save's flight until another is opened: said where its pages are about to be printed
    val files by MissionLink.bmsFiles.collectAsState()
    val since = if (wdp) PlannerMissionState.printedSince(files) else null
    if (since != null) {
        val open = PlannerMissionState.flight?.row?.callsign.orEmpty()
        Box(Modifier.fillMaxWidth().plannerProbe("Print/OtherFlight")) {
            OneLine("These pages are for $open. BMS has printed another flight since ($since): open it with Open mission… in the Planner first.", Hud.Amber, "Print/OtherFlight")
        }
    }
    if (atPrint.isNotEmpty()) {
        OneLine("PRINT in BMS makes page ${atPrint.joinToString(", ")} again and replaces what you print there.", Hud.Amber, "Print/AtPrint")
    }
    if (st != null && st.error == null && st.pages.isNotEmpty() && s.defaultPages(st).size < s.setFor(s.mode(st)).size && s.jobs().isEmpty()) {
        OneLine(
            if (wdp) "Fewer pages here can be printed than the Mission set needs: choose the pages yourself."
            else "Fewer pages here are free than the Mission set needs: choose the pages yourself.",
            Hud.TextDim, "Print/Few",
        )
    }
}

@Composable
private fun Results() {
    val s = KneeboardPrintSession
    val r = s.results
    if (r.isEmpty()) return
    val written = r.count { it.status == KbFileResult.WRITTEN }
    val same = r.count { it.status == KbFileResult.UNCHANGED }
    val refused = r.filter { it.status == KbFileResult.REFUSED }
    // flat, under a hairline: a line for the answer, and only the files that were not written under it
    var more by remember(r) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().heightIn(max = if (more) 160.dp else 72.dp).clickable { more = !more }
            .drawBehind { drawLine(Hud.Outline.copy(alpha = 0.55f), androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1f) }
            .padding(top = 4.dp)
            .plannerProbe("Print/Results"),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        val summary = listOfNotNull(
            "$written written".takeIf { written > 0 },
            "$same unchanged".takeIf { same > 0 },
            "${refused.size} not written".takeIf { refused.isNotEmpty() },
        ).joinToString(", ")
        // the files that went, named on the same line when there are a few
        val went = r.filter { it.status != KbFileResult.REFUSED }
        val named = if (went.size in 1..4) " (" + went.joinToString(", ") { it.file + if (it.status == KbFileResult.UNCHANGED) " unchanged" else "" } + ")" else ""
        Text(
            "${s.resultsOf ?: "Done"}: $summary$named", color = if (refused.isEmpty()) Hud.Green else Hud.Amber, fontSize = fingerSp(11.5f),
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (more) for (x in went.filter { it.reason != null }.take(2)) {
            Text("${x.file}: ${x.reason}", color = Hud.TextDim, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        for (x in refused.take(if (more) 6 else 2)) {
            Text("${x.file}: ${x.reason ?: "not written"}", color = Hud.Red, fontSize = 11.sp, lineHeight = 14.sp, maxLines = if (more) 3 else 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons(st: KbPrintState?, layer: GraphicsLayer, scope: CoroutineScope) {
    val s = KneeboardPrintSession
    val ready = st != null && st.error == null && st.pages.isNotEmpty() && !s.busy
    val jobs = s.jobs()
    var backMenu by remember { mutableStateOf(false) }
    // one bar: the plan's buttons (sideways on a phone), and Print at its end
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn("Mission set", enabled = ready, probe = "Print/MissionSet") { s.missionSetPressed() }
            Btn("Browse picture…", enabled = ready, probe = "Print/Browse") { scope.launch { s.browsePicture(s.selN, s.selSide) } }
            Btn("Test page", enabled = ready && s.printable(s.slot(s.selN)), probe = "Print/TestPage") {
                s.set(s.selN, 'L', KbKind.TEST); s.set(s.selN, 'R', KbKind.TEST)
            }
            Btn("Leave all", enabled = ready && jobs.isNotEmpty(), probe = "Print/LeaveAll") { s.leaveAll() }
            Box {
                Btn("Put BMS's page back", enabled = ready && st?.shipped == true, probe = "Print/PutBack") { backMenu = true }
                DropdownMenu(expanded = backMenu, onDismissRequest = { backMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (s.hasSide('L')) "Page ${s.selN} (both knees)" else "Page ${s.selN}", fontSize = 13.sp) },
                        onClick = { backMenu = false; scope.launch { s.putBack(s.selN) } },
                        modifier = Modifier.plannerProbe("Print/PutBackPage"),
                    )
                    DropdownMenuItem(
                        text = { Text("All 16 pages", fontSize = 13.sp) },
                        onClick = { backMenu = false; scope.launch { s.putBack(null) } },
                        modifier = Modifier.plannerProbe("Print/PutBackAll"),
                    )
                }
            }
            PlannerIconButton(Icons.Default.MenuBook, "Help", "Print/Help") { PlannerGuide.open("print") }
        }
        Spacer(Modifier.width(8.dp))
        Btn(
            when {
                s.busy -> "Printing…"
                jobs.isEmpty() -> "Print"
                else -> "Print ${jobs.size} page${if (jobs.size == 1) "" else "s"}"
            },
            enabled = ready && jobs.isNotEmpty() && Platform.encodePng != null,
            primary = true, probe = "Print/Print",
        ) { scope.launch { s.print(layer) } }
    }
    // a dark button says why, right under the bar
    val why = when {
        s.busy || st == null || st.error != null -> null
        st.pages.isEmpty() -> "Nothing can be printed: no kneeboard page files were found in ${st.folder ?: "the theater's folder"}."
        else -> listOfNotNull(
            "Print: no page is planned. Choose a page above, or press Mission set.".takeIf { jobs.isEmpty() },
            (st.noShipped ?: "Falcon BMS ships no copy of these pages.").takeIf { !st.shipped }?.let { "Put BMS's page back: $it" },
        ).joinToString("  ·  ").ifEmpty { null }
    }
    why?.let { OneLine(it, Hud.TextDim, "Print/Why") }
}

/**
 * The chart viewer's Add to kneeboard, in place of the table (as Browse picture…'s chooser): the chart page fitted to a
 * half, the page it goes on (the next half with nothing planned to begin with), **← Insert left** / **Insert right →**
 * — a half already planned is named, and Insert there replaces it — and Cancel, which leaves the plan as it was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartChooser(b: KneeboardPrintSession.ChartBrowse, modifier: Modifier) {
    val s = KneeboardPrintSession
    val file = b.pick.file
    LaunchedEffect(file) { KneeboardMorePages.loadChart(file) }
    // the next free half, once the pages are read (and again for another aircraft)
    LaunchedEffect(b, s.state, s.aircraft, b.page) { if (b.page == 0 && s.state != null) s.suggestChart(b) }
    val img = KneeboardMorePages.chartImages[file]
    val failed = KneeboardMorePages.chartFailed[file] == true
    val ready = b.page in 1..16
    val slot = if (ready) s.slot(b.page) else null
    val usable = s.printable(slot)
    fun canInsert(side: Char) = ready && usable && !s.busy && !s.madeAtPrint(b.page, side)
    fun taken(side: Char) = s.kind(b.page, side) != KbKind.LEAVE
    Column(modifier.plannerProbe("Print/Chart"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Add to kneeboard  ·  " + b.pick.title, color = Hud.Text, fontSize = fingerSp(12f), fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.wdpTip("planner/Print/Chart/Title", b.pick.title, touch = true),
        )
        Text(
            "Choose the page and the knee. The chart is fitted to the half page, a landscape page turned when that makes it larger.",
            color = Hud.TextDim, fontSize = fingerSp(11f), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 480.dp
            val preview = @Composable { m: Modifier ->
                Box(m.clip(RoundedCornerShape(3.dp)).background(Color.White).plannerProbe("Print/Chart/Preview"), contentAlignment = Alignment.Center) {
                    if (img != null) Image(img, contentDescription = b.pick.title, modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                    else Text(if (failed) "The chart page could not be read" else "Reading…", color = Color(0xFF8A8A8A), fontSize = 12.sp)
                }
            }
            val controls = @Composable { m: Modifier ->
                Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Page", color = Hud.TextFaint, fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("−", enabled = ready && b.page > 1, probe = "Print/Chart/Prev") { b.page -= 1 }
                        Text(if (ready) "${b.page}" else "…", Modifier.width(34.dp), color = Hud.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Btn("+", enabled = ready && b.page < 16, probe = "Print/Chart/Next") { b.page += 1 }
                    }
                    Text(
                        when {
                            !ready -> "Reading the pages on the PC…"
                            slot == null -> "Page ${b.page} is not known on the PC."
                            !usable -> if (slot.missing) "No page file ${slot.file} in this theater: BMS Companion never makes one." else slot.problem ?: "This page cannot be printed."
                            !s.hasSide('L') -> "Planned now: ${planned(b.page, 'R')}."
                            else -> "Planned now: left knee ${planned(b.page, 'L')}, right knee ${planned(b.page, 'R')}."
                        },
                        color = if (usable || !ready) Hud.TextDim else Hud.Amber, fontSize = 11.sp, lineHeight = 14.sp,
                    )
                    val replaced = KbAircraft.sides(s.aircraft).filter { ready && usable && taken(it) && !s.madeAtPrint(b.page, it) }
                    if (replaced.isNotEmpty()) Text(
                        replaced.joinToString(" ") { "Insert ${if (it == 'L') "left" else "right"} replaces ${planned(b.page, it)}." } +
                            " Pick another page to keep it.",
                        color = Hud.Amber, fontSize = 11.sp, lineHeight = 14.sp,
                    )
                    val claimed = KbAircraft.sides(s.aircraft).filter { ready && s.madeAtPrint(b.page, it) }
                    if (claimed.isNotEmpty()) Text(
                        "BMS Companion makes the ${claimed.joinToString(" and ") { KneeboardPages.knee(it) }} of this page again at every PRINT.",
                        color = Hud.TextDim, fontSize = 11.sp, lineHeight = 14.sp,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (s.hasSide('L')) Btn("← Insert left", enabled = canInsert('L'), primary = b.side != 'R', probe = "Print/Chart/InsertL") { s.insertChart('L') }
                        Btn("Insert right →", enabled = canInsert('R'), primary = b.side == 'R' || !s.hasSide('L'), probe = "Print/Chart/InsertR") { s.insertChart('R') }
                        Btn("Cancel", probe = "Print/Chart/Cancel") { s.cancelChart() }
                    }
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    preview(Modifier.fillMaxHeight().aspectRatio(2f / 3f, matchHeightConstraintsFirst = true))
                    controls(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    preview(Modifier.weight(1f).aspectRatio(2f / 3f, matchHeightConstraintsFirst = true))
                    controls(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * Browse picture…'s chooser, in place of the table (WDP's Preview group over its window): the picture as it will fill a
 * half page, the page it goes on, WDP's **← Insert left** and **Insert right →**, another picture, and Cancel, which
 * leaves the plan as it was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PictureChooser(b: KneeboardPrintSession.PictureBrowse, modifier: Modifier, scope: CoroutineScope) {
    val s = KneeboardPrintSession
    val pic = KneeboardPictures.cached(b.path)
    val reading = pic == null || KneeboardPictures.isLoading(b.path)
    // a read cut short (the window closed while it ran) is started again when the chooser shows
    if (pic == null && !KneeboardPictures.isLoading(b.path)) LaunchedEffect(b.path) { KneeboardPictures.load(b.path) }
    val slot = s.slot(b.page)
    val usable = s.printable(slot)
    val canInsert = pic?.image != null && usable && !s.busy
    Column(modifier.plannerProbe("Print/Pic"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // one line for the file, one for what it is
        Text(
            "Browse picture  ·  " + b.path, color = Hud.Text, fontSize = fingerSp(12f), fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.wdpTip("planner/Print/Pic/Path", b.path, touch = true),
        )
        val info = pic?.info
        when {
            pic?.error != null && !reading -> Text("${KneeboardPictures.nameOf(b.path)} cannot go on a page: ${pic.error}.", color = Hud.Red, fontSize = 12.sp, lineHeight = 15.sp)
            info != null && pic.image != null -> Text(
                "${info.format}, ${info.width} × ${info.height} px, stretched to fill the half page, as WDP does.",
                color = Hud.TextDim, fontSize = fingerSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            else -> Text("Reading the picture on the PC…", color = Hud.Cyan, fontSize = 11.sp)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 480.dp
            val preview = @Composable { m: Modifier ->
                Box(m.clip(RoundedCornerShape(3.dp)).background(Color.White).plannerProbe("Print/Pic/Preview"), contentAlignment = Alignment.Center) {
                    val img = pic?.image
                    if (img != null) Image(img, contentDescription = KneeboardPictures.nameOf(b.path), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                    else Text(if (reading) "Reading…" else "No picture", color = Color(0xFF8A8A8A), fontSize = 12.sp)
                }
            }
            val controls = @Composable { m: Modifier ->
                Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Page", color = Hud.TextFaint, fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("−", enabled = b.page > 1, probe = "Print/Pic/Prev") { b.page -= 1 }
                        Text("${b.page}", Modifier.width(34.dp), color = Hud.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Btn("+", enabled = b.page < 16, probe = "Print/Pic/Next") { b.page += 1 }
                    }
                    Text(
                        when {
                            slot == null -> "Page ${b.page} is not known on the PC."
                            !usable -> if (slot.missing) "No page file ${slot.file} in this theater: BMS Companion never makes one." else slot.problem ?: "This page cannot be printed."
                            !s.hasSide('L') -> "Planned now: ${planned(b.page, 'R')}."
                            else -> "Planned now: left knee ${planned(b.page, 'L')}, right knee ${planned(b.page, 'R')}."
                        },
                        color = if (usable) Hud.TextDim else Hud.Amber, fontSize = 11.sp, lineHeight = 14.sp,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (s.hasSide('L')) Btn("← Insert left", enabled = canInsert, primary = b.side != 'R', probe = "Print/Pic/InsertL") { s.insertPicture('L') }
                        Btn("Insert right →", enabled = canInsert, primary = b.side == 'R' || !s.hasSide('L'), probe = "Print/Pic/InsertR") { s.insertPicture('R') }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Btn("Another picture…", enabled = !s.busy, probe = "Print/Pic/Browse") { scope.launch { s.browsePicture(b.page, b.side, from = b.path) } }
                        Btn("Cancel", probe = "Print/Pic/Cancel") { s.cancelPicture() }
                    }
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    preview(Modifier.fillMaxHeight().aspectRatio(2f / 3f, matchHeightConstraintsFirst = true))
                    controls(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    preview(Modifier.weight(1f).aspectRatio(2f / 3f, matchHeightConstraintsFirst = true))
                    controls(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** A Target pictures half in a cell: "Targets: T-72, SA-5 (S-200) +2". */
private fun targetsCell(n: Int, side: Char): String {
    val items = KneeboardTargets.itemsFor(n, side)
    if (items.isEmpty()) return "Target pics"
    return "Targets: " + items.take(2).joinToString(", ") { it.item.name } + if (items.size > 2) " +${items.size - 2}" else ""
}

/** What the plan puts on page [n]'s [side] half, in a few words ("DataCard L", "as it is", "photo.jpg"). */
private fun planned(n: Int, side: Char): String {
    val s = KneeboardPrintSession
    val k = s.kind(n, side)
    return when (k) {
        KbKind.LEAVE -> "as it is"
        KbKind.PICTURE -> KneeboardPictures.nameOf(s.picture(n, side)).ifEmpty { "a picture" }
        KbKind.CHART -> s.charts["$n$side"]?.title ?: "a chart"
        else -> KneeboardPages.of(k)?.short ?: k
    }
}

@Composable
internal fun Btn(text: String, enabled: Boolean = true, primary: Boolean = false, probe: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = toolHeight).clip(RoundedCornerShape(3.dp))
            .border(1.dp, if (primary && enabled) Hud.Amber.ink(0.8f) else Hud.OutlineStrong, RoundedCornerShape(3.dp))
            .plannerPress(enabled) { onClick() }
            .padding(horizontal = 11.dp, vertical = 4.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .plannerProbe(probe),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = if (primary && enabled) Hud.Amber else Hud.Text, fontSize = fingerSp(13f),
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
        )
    }
}
