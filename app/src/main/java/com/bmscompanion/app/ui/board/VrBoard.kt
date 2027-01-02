package com.bmscompanion.app.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Airport
import com.bmscompanion.app.data.ChartRef
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Threat
import com.bmscompanion.app.data.mission.BoardConfig
import com.bmscompanion.app.data.mission.BoardSlot
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.Kneeboard
import com.bmscompanion.app.ui.components.AssetImage
import com.bmscompanion.app.ui.screens.chartPage
import com.bmscompanion.app.data.mission.Live
import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot
import kotlin.math.roundToInt
import com.bmscompanion.app.data.mission.TaxiSelection
import com.bmscompanion.app.data.airfield.AfSpot
import com.bmscompanion.app.data.airfield.TaxiPath
import com.bmscompanion.app.data.airfield.TaxiClearance
import com.bmscompanion.app.data.airfield.clearanceFor
import com.bmscompanion.app.data.airfield.landingRouteFor
import com.bmscompanion.app.data.airfield.routeForPosition
import com.bmscompanion.app.data.airfield.routeShown
import com.bmscompanion.app.data.airfield.AfRoute
import com.bmscompanion.app.data.airfield.Airfield
import com.bmscompanion.app.data.airfield.TaxiNet
import com.bmscompanion.app.data.airfield.ON_DECK_FT
import com.bmscompanion.app.data.airfield.deckPosition
import com.bmscompanion.app.data.airfield.fieldOffset
import com.bmscompanion.app.ui.components.AirfieldChart
import com.bmscompanion.app.ui.screens.fieldTraffic
import com.bmscompanion.app.ui.components.ChartInks
import com.bmscompanion.app.ui.screens.mission.AcmiCenterNotice
import com.bmscompanion.app.ui.screens.mission.LiveMap
import com.bmscompanion.app.ui.screens.mission.MapLayers
import com.bmscompanion.app.ui.screens.mission.MapSel
import com.bmscompanion.app.ui.screens.mission.MissionEnv
import com.bmscompanion.app.ui.screens.mission.airbases
import com.bmscompanion.app.ui.screens.mission.flightLevel
import com.bmscompanion.app.ui.screens.mission.rangeNm
import com.bmscompanion.app.ui.screens.mission.bra
import com.bmscompanion.app.ui.screens.mission.bullseye
import com.bmscompanion.app.ui.screens.mission.ownship
import com.bmscompanion.app.ui.screens.mission.rememberMapData
import com.bmscompanion.app.ui.screens.mission.rememberMissionEnv
import com.bmscompanion.app.ui.components.rememberMapState
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import kotlinx.coroutines.delay

/**
 * A VR board: one OpenKneeboard tab, one kind of page, nothing to press.
 *
 * In a headset there is no pointer — OpenKneeboard supports graphics tablets and nothing else — so a board built like
 * a web page is a board a pilot can look at and not use. These pages are built the other way round: each one is a
 * printed sheet, the pilot's own next/previous page binding turns them, and everything that would need a finger is
 * decided beforehand on the PC (Mission -> Kneeboards) rather than in the cockpit.
 *
 * Each board answers on its own address, `/kneeboard/<n>`, so one OpenKneeboard tab is one board. What board 3 shows
 * is [BoardSlot] number 3 in the configuration the PC serves; change it there and the board follows on its next
 * refresh, mid-flight if need be.
 */
enum class BoardKind(
    val id: String,
    val label: String,
    val hint: String,
    /**
     * How many pages this kind of board is given in the VR program.
     *
     * Fixed, and larger than the content usually needs, because the number cannot be changed afterwards: a tab's
     * pages are set once and its next-page binding turns those. Ask for one page while a chart set is still loading
     * and the binding has nowhere to go for the rest of the flight. Pages past the end of the content say so.
     */
    val pages: Int,
    val configurable: Boolean = false,
) {
    MAP("map", "Live map", "The mission map: route, threat rings, traffic. Follows the jet.", 1, configurable = true),
    BRIEFING("briefing", "Briefing", "The whole briefing, packed onto a sheet or two.", 2),
    FLIGHT("flight", "Flight plan", "Steerpoints with time, heading, distance and altitude.", 2),
    COMMS("comms", "Comms ladder", "Agencies, callsigns and preset channels.", 2),
    SUPPORT("support", "Tankers & AWACS", "Who is on station, with TACAN and frequencies.", 1),
    THREATS("threats", "Mission threats", "Every threat the briefing names, packed onto a sheet.", 3),
    HARM("harm", "HARM / ALIC codes", "The ALIC table, for typing into the HARM.", 1),
    RUNWAYS("runways", "Ground chart", "The departure, arrival and alternate fields (Configure chooses), drawn from BMS's own data: taxiways, hold shorts and every ramp spot. One page per runway, turned to fill the page.", 16, configurable = true),
    LIVETAXI(
        "livetaxi", "Live taxi",
        "Where you are on the field, with what is ahead of you up the page. Turning a page zooms in and out.",
        TAXI_SPANS.size, configurable = true,
    ),
    // No MFD board: in VR the cockpit's own MFDs are in front of the pilot, and a board has no pointer to press them
    // with. A board saved with the old "mfds" kind opens as the live map (BoardKind.of).
    PLATES("plates", "Instrument charts", "Approach, departure and arrival plates for the departure, arrival and alternate fields (Configure chooses).", 60, configurable = true),
    PICTURE("picture", "Hostile picture", "The AWACS picture: what is out there, nearest first.", 1),

    /**
     * The kneeboard html_brief exported on the BMS PC, page for page. Twelve pages: its own layout is six, and a
     * pilot who has put their own PDFs in its folder gets those too.
     */
    EXPORTED("exported", "HTML Briefing kneeboards", "The pages UOAF's HTML Briefing tool exported, as it made them.", 12),

    /**
     * The pilot's Noteboard (1.4.1): the notes, laser codes and figures composed on the Kneeboards page or in Upd
     * Kneeboard, read from the PC every few seconds. One page per noteboard ("board" option: 1, 2 or both).
     */
    NOTES("notes", "Notes", "Your Noteboard: notes, laser codes and figures, as you wrote them on any device.", 2, configurable = true),

    /**
     * The cockpit's own kneeboard pages, half by half in BMS's order (page 1 left knee, page 1 right knee, …), as the
     * files in KoreaObj hold them now — whoever wrote them: Upd Kneeboard (the Planner's DataCard, briefing and
     * coordination card, the Noteboard, target pictures…), the briefing pages, html_brief. A forum wish: the WDP pages in
     * OpenKneeboard for a VR pilot. Pages that are BMS's own on both knees are left out; refreshed when a writer runs.
     * Thirty-two pages: sixteen page files of two halves.
     */
    COCKPIT("cockpit", "Cockpit kneeboard pages", "The kneeboard pages BMS shows in 3D, half by half, whoever made them.", 32),

    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: MAP
    }
}

/**
 * How much ground a live taxi board shows, widest first.
 *
 * A taxi chart that follows the jet is one page, so the pages OpenKneeboard turns are put to the only use it has
 * for them: the next-page binding zooms in, the previous-page zooms out. There is nothing in a headset to pinch
 * with. The widest shows the field and where you are on it; the closest is a couple of stands either side, for
 * threading a line of revetments.
 */
/**
 * Below this the jet is taxiing or rolling out rather than flying.
 *
 * A landing rollout is still above a hundred knots when it passes the first turn-off, and a pilot wants the chart
 * by then, so the line is drawn above that rather than at walking pace.
 */
private const val ON_GROUND_KTS = 150.0

/** And how near a field the jet has to be to be on it: two miles covers the longest runway and its approach end. */
private const val ON_FIELD_FT = 2 * 6076.12

val TAXI_SPANS = listOf(12000.0, 6000.0, 3000.0, 1500.0, 800.0)
val TAXI_SPAN_LABELS = listOf("whole field", "wide", "close", "closer", "stand")

/** The same five steps on a carrier: the whole deck down to the wire or the catapult the jet is on. */
val DECK_SPANS = listOf(1400.0, 900.0, 550.0, 320.0, 180.0)
val DECK_SPAN_LABELS = listOf("whole deck", "wide", "close", "closer", "spot")

/**
 * The zoom steps a map board walks through, widest first.
 *
 * A map is one sheet, so the pages OpenKneeboard turns are put to the only use a map has for them: the pilot's
 * next-page binding zooms in, previous-page zooms out. The numbers are the map's own scale — 1 is the whole
 * theater, 16 is close enough to read a taxiway.
 */
val MAP_ZOOMS = listOf(1f, 2f, 4f, 8f, 16f)

/** What each step is called under the map, so a turn says what it did. */
val MAP_ZOOM_LABELS = listOf("Theater", "Wide", "Route", "Close", "Very close")

/**
 * The margin a page keeps from the tablet's own frame.
 *
 * A sheet that begins at the bezel reads like a page that has been cut short, and through a lens the first line is
 * the hardest one to find. Every page of print keeps the same margin at the head, the foot and the sides; a picture
 * — a plate, an exported kneeboard page — keeps a thinner one, because there what matters is how big it is drawn.
 */
private val SHEET_SIDE = 14.dp
private val SHEET_HEAD = 26.dp
private val SHEET_FOOT = 22.dp
private val PLATE_MARGIN = 8.dp

/** One printed page of a board. */
class BoardPage(val title: String, val content: @Composable () -> Unit)

/**
 * The board at `/kneeboard/<n>`.
 *
 * The configuration is re-read every few seconds, so changing a board on the PC reaches the headset without anyone
 * taking it off; the pages themselves are rebuilt from the mission whenever the briefing changes, which is what makes
 * "the charts for where I am taking off from" mean this mission's field rather than the one it meant last night.
 */
@Composable
fun VrBoardScreen(nav: NavHostController, slot: Int) {
    // Nothing polls the PC unless a screen asks it to, and a board is a screen like any other: without this the
    // mission never arrives and every page says "press PRINT" over a briefing that was printed half an hour ago.
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
    val env = rememberMissionEnv(nav)
    val config by produceState<BoardConfig?>(null) {
        while (true) {
            MissionLink.boards()?.let { value = it }
            delay(5_000)
        }
    }
    val cfg = config
    val board = cfg?.slots?.firstOrNull { it.n == slot }
    // a board of print asks for nothing live; five boards in a headset used to read the jet twenty times a second
    com.bmscompanion.app.data.mission.LiveWanted(
        when (board?.let { BoardKind.of(it.kind) }) {
            BoardKind.MAP, BoardKind.LIVETAXI, BoardKind.PICTURE -> com.bmscompanion.app.data.mission.LiveNeed.FULL
            null, BoardKind.HARM, BoardKind.EXPORTED, BoardKind.NOTES, BoardKind.COCKPIT -> com.bmscompanion.app.data.mission.LiveNeed.NONE
            else -> com.bmscompanion.app.data.mission.LiveNeed.SLOW
        },
    )
    LaunchedEffect(cfg?.night, cfg?.print) {
        cfg ?: return@LaunchedEffect
        Kneeboard.useNight(cfg.night)
        Kneeboard.chooseTextSize(cfg.print)
    }

    var page by remember(slot) { mutableIntStateOf(0) }

    // What the tab is given, and what a turn of it means.
    //
    // The count is the number of sheets this board actually has — publish more and the binding walks into pages
    // that are not there ("9 / 5"), publish fewer and the rest are unreachable. It is republished whenever the
    // count changes, which is how a briefing that grows a section, or a board whose kind is changed on the PC,
    // keeps a binding that works. Nothing is published before the PC has said what this board is.
    //
    // The map is the exception: it is one sheet, so its pages are **zoom steps** instead. Next page zooms in,
    // previous page zooms out — the only two controls that matter on a map, and the pilot already has them bound.
    val shape = Kneeboard.shapes[Kneeboard.shape]
    val kind = board?.let { BoardKind.of(it.kind) }
    // Planner mode before the first Populate from Planner: a board of the mission says so, and shows nothing of the
    // printed briefing in its place (the live boards — taxi, MFDs, the picture — have nothing of either to mix)
    val mission by MissionLink.mission.collectAsState()
    val waiting = mission?.awaitingPopulate == true && kind != null && kind in MISSION_KINDS

    val zoomSteps = if (waiting) 0 else when (kind) {
        BoardKind.MAP -> MAP_ZOOMS.size
        BoardKind.LIVETAXI -> TAXI_SPANS.size
        else -> 0
    }

    // What this board is called, so a stack of tabs in OpenKneeboard reads "Kneeboard 2 (Live map)" rather than
    // five lines of "BMS Companion". The name is set again when the board's kind is changed on the PC.
    LaunchedEffect(slot, kind) {
        val what = kind?.label
        Kneeboard.setTitle?.invoke(if (what == null) "BMS KB $slot" else "BMS KB $slot ($what)")
    }

    // Rebuild pages on the PC bumps the revision; keying on it throws away what was built and builds it again.
    // The map is built for the step it is on, so the sheets are made after the page is known.
    val pages = key(cfg?.rev ?: 0) {
      when {
        cfg == null -> listOf(BoardPage("") { BoardNotice("Looking for the PC…", "This board reads what to show from BMS Companion on the BMS PC.") })
        board == null -> listOf(BoardPage("") { BoardNotice("Board $slot is not set up", "Open Setup › VR boards on the PC and give board $slot something to show.") })
        waiting -> listOf(BoardPage(kind?.label.orEmpty()) {
            BoardNotice("Not populated yet", "Planner mode: open your flight in the Planner and press Populate from Planner, and this board fills itself in.")
        })
        else -> boardPages(BoardKind.of(board.kind), board, env, if (zoomSteps > 0) page.coerceIn(0, zoomSteps - 1) else -1)
      }
    }
    val want = when {
        kind == null -> null
        zoomSteps > 0 -> zoomSteps
        else -> pages.size.coerceAtLeast(1)
    }
    LaunchedEffect(want, shape) {
        // Publishing can fail on something passing — OpenKneeboard still starting, a tab still loading — and a board
        // that gave up then has no pages for the rest of the flight, with nothing in a headset to press to retry.
        if (want == null) return@LaunchedEffect
        repeat(5) { attempt ->
            Kneeboard.publishPages?.invoke(slot, want, shape.w, shape.h)
            delay(if (attempt == 0) 2000L else 5000L)
            if (Kneeboard.lastError?.invoke().isNullOrEmpty()) return@LaunchedEffect
        }
    }
    val index = if (zoomSteps > 0) 0 else page.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    // What the last turn did, said once and then gone: the board is read at a glance, and a label that stays is a
    // label that is in the way. The map says the zoom it moved to, everything else says the sheet it turned to.
    val turnedTo = if (zoomSteps > 0) {
        "Zoom · " + MAP_ZOOM_LABELS.getOrNull(page.coerceIn(0, zoomSteps - 1)).orEmpty()
    } else {
        pages.getOrNull(index)?.title?.takeIf { it.isNotBlank() } ?: "Page ${index + 1}"
    }
    var bubble by remember(slot) { mutableStateOf<String?>(null) }

    // The turn, and the bubble that answers it, both come out of this one loop.
    //
    // A bubble is raised by a press and by nothing else: it was hung on the page title before, and a board whose
    // title arrived a moment after it opened — the mission landing, the sheets being measured — put up a bubble
    // nobody had asked for and then had no second title to take it down again. It is also taken down here rather
    // than by a waiting coroutine, so it cannot outlive the thing that put it up.
    val title = rememberUpdatedState(turnedTo)
    // The pen: OpenKneeboard's own doodles drawn over the board (Kneeboard.setDraw), opt-in on the PC (PcOptIns.vrPen,
    // Setup → Opt-in features). While drawing OpenKneeboard sends the page no clicks, so no button on it can end the
    // drawing: the pilot's page binding does — **one press is still one page turn**, and the turn that ends the
    // drawing also turns the page (OpenKneeboard has already moved to its next page, so staying put would show the old
    // sheet on the new page and skip a sheet at the next press). A board option "draw" = "1" keeps the board drawing.
    // The drawings belong to OpenKneeboard's pages (kept per page by OpenKneeboard, there again on turning back) and go
    // when the board lays out new pages.
    val penInfo by MissionLink.info.collectAsState()
    val penOn = penInfo?.optIns?.vrPen == true
    val canDraw = penOn && Kneeboard.canDraw?.invoke() == true
    val drawBoard = canDraw && board?.options?.get("draw") == "1"
    var drawing by remember(slot) { mutableStateOf(false) }
    LaunchedEffect(slot, canDraw, drawBoard) {
        when {
            // the cursor mode outlives the page in OpenKneeboard: a board that starts, or a pen turned off on the PC,
            // hands the cursor back to the board, so a view left drawing by an earlier load never stays deaf
            drawBoard -> { Kneeboard.setDraw?.invoke(true); drawing = true }
            canDraw || drawing -> { Kneeboard.setDraw?.invoke(false); drawing = false }
        }
    }
    val keepsDrawing = rememberUpdatedState(drawBoard) // (the loop below outlives a change of the board's options)
    LaunchedEffect(slot, want) {
        var showing = 0
        var announce = false
        var penEnded = false
        while (true) {
            delay(150)
            val turned = Kneeboard.takePage?.invoke() ?: -1
            if (turned >= 0 && drawing && !keepsDrawing.value) {
                Kneeboard.setDraw?.invoke(false)
                drawing = false
                penEnded = true
            }
            // a ring: past the last sheet is the first one again, which is what a pilot expects of a kneeboard
            if (turned >= 0 && want != null && want > 0) {
                page = ((turned % want) + want) % want
                announce = true
            } else if (announce) {
                // a tick later, so the title is the one the turn arrived at rather than the one it left
                announce = false
                bubble = if (penEnded) "Pen off · " + title.value else title.value
                penEnded = false
                showing = 15
            } else if (showing > 0 && --showing == 0) {
                bubble = null
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        val sheet = pages.getOrNull(index)
        // the tab has more pages than this board is using: say so rather than showing the last one again
        if (sheet != null) sheet.content() else BoardNotice("Nothing on this page", "Turn back for what this board has.")
        PageBubble(bubble)
        // the pen button: only with the PC's opt-in on and inside OpenKneeboard 1.9+, which has the switch
        if (canDraw && !drawBoard && !drawing) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 6.dp).size(30.dp).clip(RoundedCornerShape(15.dp))
                    .background(Hud.Bg.copy(alpha = 0.55f)).clickable {
                        Kneeboard.setDraw?.invoke(true)
                        drawing = true
                        bubble = "Drawing · the next page turn ends it"
                    },
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(Icons.Default.Edit, "Draw on the board", tint = Hud.Text.copy(alpha = 0.7f), modifier = Modifier.size(16.dp)) }
        }

        // Which sheet of how many, because nothing else on the board says so and the binding that turns them is the
        // pilot's own — but it is a corner of the page, not a strip taken off the board for it. On the map it is the
        // zoom step, for the same reason.
        val trouble = Kneeboard.lastError?.invoke().orEmpty()
        val counter = when {
            zoomSteps > 0 -> "${page.coerceIn(0, zoomSteps - 1) + 1} / $zoomSteps"
            pages.size > 1 -> "${index + 1} / ${pages.size}"
            else -> ""
        }
        // how the pages are turned, beside the counter for the board's first seconds: nothing on it can be clicked
        var hint by remember(slot) { mutableStateOf(true) }
        if (counter.isNotEmpty()) LaunchedEffect(slot) { delay(15_000); hint = false }
        if (counter.isNotEmpty()) Text(
            if (hint) (if (zoomSteps > 0) "Next Page / Previous Page zooms  ·  " else "Next Page / Previous Page turns the page  ·  ") + counter else counter,
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 6.dp),
            color = Hud.Text.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        // the one thing worth a line of the board: the reason the pilot's page binding is doing nothing
        if (trouble.isNotEmpty()) Text(
            trouble,
            Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 6.dp, end = 60.dp),
            color = Hud.Red,
            fontSize = 11.sp,
            maxLines = 2,
        )
    }
}

/**
 * The kinds of board drawn from the mission (the briefing, the cartridge, the populated flight): in Planner mode they wait
 * for Populate from Planner. The live ones (taxi, MFDs, the picture) and html_brief's pages do not.
 */
private val MISSION_KINDS = setOf(
    BoardKind.MAP, BoardKind.BRIEFING, BoardKind.FLIGHT, BoardKind.COMMS, BoardKind.SUPPORT, BoardKind.THREATS,
    BoardKind.RUNWAYS, BoardKind.PLATES,
)

/** What this kind of board shows, as pages. */
@Composable
private fun boardPages(kind: BoardKind, slot: BoardSlot, env: MissionEnv, step: Int = -1): List<BoardPage> = when (kind) {
    BoardKind.MAP -> listOf(BoardPage("Map") { BoardMap(env, slot, step) })
    BoardKind.BRIEFING -> briefingPages(env)
    BoardKind.FLIGHT -> flightPages()
    BoardKind.COMMS -> commsPages()
    BoardKind.SUPPORT -> supportPages(env)
    BoardKind.THREATS -> threatPages()
    BoardKind.HARM -> harmPages()
    BoardKind.RUNWAYS -> groundChartPages(env, slot)
    BoardKind.LIVETAXI -> liveTaxiPages(env, slot, step)
    BoardKind.PLATES -> chartPages(env, slot)
    BoardKind.PICTURE -> picturePages(env)
    BoardKind.EXPORTED -> exportedPages()
    BoardKind.NOTES -> notesPages(slot)
    BoardKind.COCKPIT -> cockpitPages()
}

/**
 * The Noteboard on a VR board (1.4.1): each noteboard the board shows ("board" option: "1", "2" or "both", Noteboard 1
 * by default) is one page, drawn as the cockpit page is but in the board's own skin, from the notes the PC keeps
 * (`/api/notes`), read again every four seconds so a change typed on a tablet reaches the headset by itself. Works in
 * both modes, with or without a printed briefing (the comm ladder and steerpoint blocks fill from it when there is one).
 */
@Composable
private fun notesPages(slot: BoardSlot): List<BoardPage> {
    LaunchedEffect(Unit) {
        while (true) {
            if (!com.bmscompanion.app.data.mission.Noteboards.dirty) com.bmscompanion.app.data.mission.Noteboards.load()
            delay(4_000)
        }
    }
    val mission by MissionLink.mission.collectAsState()
    val boards = when (slot.options["board"]) { "2" -> listOf(1); "both" -> listOf(0, 1); else -> listOf(0) }
    return boards.map { i ->
        BoardPage("Noteboard ${i + 1}") {
            val b = com.bmscompanion.app.data.mission.Noteboards.board(i)
            Box(Modifier.fillMaxSize().padding(start = SHEET_SIDE - 12.dp, end = SHEET_SIDE - 12.dp, top = SHEET_HEAD - 10.dp, bottom = SHEET_FOOT - 5.dp)) {
                com.bmscompanion.app.ui.screens.mission.NoteboardSheet(
                    b, i, mission, com.bmscompanion.app.ui.screens.mission.NoteInks.hud, foot = null, modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * The merged mission (PlanMerge) for a board's sheets: the printed briefing, or the save's flight the Planner sent,
 * with BMS's route and the plan merged in. Only the jet's own navigation points take part from the live data, and
 * only a change to them redraws: a sheet of print is measured block by block, and doing that at the live data's four
 * times a second would be work for nothing.
 */
@Composable
private fun rememberBoardMerged(): com.bmscompanion.app.data.mission.MergedMission {
    val mission by MissionLink.mission.collectAsState()
    val liveState = MissionLink.live.collectAsState()
    val nav by remember { androidx.compose.runtime.derivedStateOf { liveState.value?.navPoints } }
    return remember(mission, nav) { com.bmscompanion.app.data.mission.PlanMerge.merge(mission, liveState.value) }
}

/**
 * One sheet of a board of [kind], as the headset shows it, with no page publishing and no configuration fetched: for
 * the developer checks' pictures (`--planviewsrender`). [page] is the sheet (or, on a map, the zoom step).
 * The caller provides the board's skin and density, as the browser's board page does.
 */
@Composable
fun BoardSheetPreview(kind: BoardKind, slot: BoardSlot, env: MissionEnv, page: Int = 0) {
    val zoomed = kind == BoardKind.MAP || kind == BoardKind.LIVETAXI
    val pages = boardPages(kind, slot, env, if (zoomed) page else -1)
    // clamped as the board itself clamps it: the sheets are only counted once the first one has been measured
    val index = if (zoomed) 0 else page.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    Box(Modifier.fillMaxSize()) {
        val sheet = pages.getOrNull(index)
        if (sheet != null) sheet.content() else BoardNotice("Nothing on this page", "Turn back for what this board has.")
        if (!zoomed && pages.size > 1) Text(
            "${index + 1} / ${pages.size}",
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 6.dp),
            color = Hud.Text.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold,
        )
    }
}


// ---------------------------------------------------------------- the pages

/** The map, drawn with the layers and the zoom the PC page chose, and no controls at all. */
@Composable
private fun BoardMap(env: MissionEnv, slot: BoardSlot, step: Int = -1) {
    val state = rememberMapState()
    val d = rememberMapData(env)
    // the options are applied to the shared map settings, because that is what the map draws from
    LaunchedEffect(slot.options) {
        slot.options["style"]?.let { com.bmscompanion.app.ui.components.MapLook.chooseStyle(it) }
        slot.options["towns"]?.toIntOrNull()?.let { com.bmscompanion.app.ui.components.MapLook.showPlaces(it) }
        slot.options["borders"]?.let { com.bmscompanion.app.ui.components.MapLook.showBorders(it == "1") }
        fun layer(key: String, set: (Boolean) -> Unit) = slot.options[key]?.let { set(it == "1") }
        layer("route") { MapLayers.route = it }
        // "threats" is what the older boards called it, and boards saved then still say it
        layer("threats") { MapLayers.sams = it }
        layer("traffic") { MapLayers.traffic = it }
        layer("hostiles") { MapLayers.hostiles = it }
        layer("labels") { MapLayers.labels = it }
        // every other airfield (the flight's own are always drawn); "fields", the old all-or-nothing switch, is not read
        MapLayers.fields = slot.options["allfields"] == "1"
        layer("sams") { MapLayers.sams = it }
        layer("support") { MapLayers.support = it }
        // the plan sent from the Planner: its lines, its attack, and everything of it at once (on unless a board says)
        layer("lines") { MapLayers.lines = it }
        layer("attack") { MapLayers.attack = it }
        layer("plan") { MapLayers.plan = it }
        // the mission's threats come under "sams" (MissionPicture): the briefed sites and the PPTs, nothing else
        MapLayers.follow = slot.options["follow"] != "0"
        MapLayers.save()
        // the jet's size (0/1/2 = Small/Medium/Large, or dp), shape and colour for this board, not saved over the device's own
        com.bmscompanion.app.ui.components.OwnJetLook.board(slot.options["jet"], slot.options["jetshape"], slot.options["jetcolor"])
    }
    // The zoom the board opens at — and, once the pilot turns a page, the step they have zoomed to. There is
    // nothing in a headset to pinch with, so the page binding is the zoom control.
    val chosen = slot.options["zoom"]?.toFloatOrNull()
    val zoom = if (step >= 0) MAP_ZOOMS.getOrNull(step) ?: chosen else chosen
    // keyed on the map's first framing too: the map frames the route itself the first time it is laid out, which
    // used to overwrite the step chosen here on a board opened before 3D (nothing moves then to set it again)
    LaunchedEffect(zoom, d.ownPos, d.route.size, state.initialized) {
        val z = zoom ?: return@LaunchedEffect
        val t = d.ownPos ?: d.route.firstOrNull()?.let { it.x!! to it.y!! } ?: return@LaunchedEffect
        state.flyTo(t.first, t.second, z)
    }
    // The plan sent from the Planner comes with the mission (/api/mission), like everything else on the board: its
    // points, PPTs, lines and attack are in the map data (PlanMerge), drawn under the same Plan layer as the app's map.
    // Nothing is asked of /api/attack any more: the attack reaches a board only when the pilot sends the plan.
    LiveMap(env, d, state, null as MapSel?, {}, Modifier.fillMaxSize(), flightStrip = false, bare = true)
    // a board has no chips to say it: one line at the foot, only while the plan puts something on this map
    if (MapLayers.plan && d.planAvailable && d.merged.anyFromPlan) PlanMapLegend(d.merged)
}

/** The foot of a map board while a plan is on it: what the plan's ink means, and how much of it the jet lacks. */
@Composable
private fun PlanMapLegend(merged: com.bmscompanion.app.data.mission.MergedMission) {
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 8.dp, end = 70.dp)
                .clip(RoundedCornerShape(4.dp)).background(Hud.Bg.copy(alpha = 0.78f)).padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(14.dp).height(3.dp).background(com.bmscompanion.app.ui.screens.mission.PlanInk))
            Spacer(Modifier.width(5.dp))
            Text(
                "Planner's plan" + if (merged.notInJet.isEmpty()) "" else " · hollow/dashed: not in the jet (${merged.notInJet.size})",
                color = Hud.Text, fontSize = 10.sp, maxLines = 1,
            )
        }
    }
}

/** One thing that goes on a sheet: a section, a row of a table, a threat — named for the page it lands on. */
private class BoardBlock(val name: String? = null, val content: @Composable ColumnScopeLike.() -> Unit)

/**
 * The sheets a list of blocks makes — measured, not guessed.
 *
 * A board has no scrollbar and nothing in the cockpit to drag one with, so a sheet shows what fits on it and the
 * rest goes on the next one. Guessing how much that was — characters to a line, lines to a page — was wrong in both
 * directions at once: sections were held back from a page that had room for them, and the page still ended in an
 * inch of empty board. Every block is measured at the width of the sheet instead, and the break falls where the
 * sheet actually runs out. The measurement is what decides how many pages there are, which is also the number
 * published to OpenKneeboard, so the pilot's binding turns exactly the sheets that exist.
 *
 * [header] is printed again at the top of every sheet — the header row of a table, which is no use on page one only.
 * [maxSheets], where it is set, is the number of sheets the board may run to before the print is set smaller to make
 * it fit: a briefing is read at a glance and a page turn, not five.
 */
@Composable
private fun packedPages(
    sheet: String,
    blocks: List<BoardBlock>,
    maxSheets: Int = 0,
    header: (@Composable ColumnScopeLike.() -> Unit)? = null,
): List<BoardPage> {
    if (blocks.isEmpty()) return emptyList()
    // where each page starts, as the last measurement found it; one page until the board has measured itself
    var cuts by remember(sheet) { mutableStateOf(listOf(0)) }
    val safe = cuts.filter { it in blocks.indices }.distinct().sorted().ifEmpty { listOf(0) }
    return safe.indices.map { p ->
        val from = safe[p]
        val to = safe.getOrNull(p + 1) ?: blocks.size
        val names = blocks.subList(from, to.coerceAtLeast(from)).mapNotNull { it.name }
        // the bubble on a page turn names what is on the sheet: its sections, or the sheet and its number
        val title = when {
            // the counter at the foot already says which sheet of how many, so the title is just what it is
            names.isEmpty() -> sheet
            names.size <= 2 -> names.joinToString(" · ")
            else -> names[0] + " · " + names[1] + " …"
        }
        BoardPage(title) {
            PackedSheet(sheet, blocks, p, header, safe, maxSheets) { found -> if (found != cuts) cuts = found }
        }
    }
}

/**
 * One sheet of a packed board: measures every block at the sheet's width, places the ones belonging to this page.
 *
 * The blocks of the other pages are composed and measured here too — a briefing is a page of print, so that costs
 * nothing worth saving, and it is what lets any page work out where all the breaks fall rather than depending on
 * the pages before it having been looked at.
 */
@Composable
private fun PackedSheet(
    title: String,
    blocks: List<BoardBlock>,
    page: Int,
    header: (@Composable ColumnScopeLike.() -> Unit)?,
    cuts: List<Int>,
    maxSheets: Int,
    onCuts: (List<Int>) -> Unit,
) {
    val scope = remember { ColumnScopeLike() }
    SubcomposeLayout(
        Modifier.fillMaxSize().padding(start = SHEET_SIDE, end = SHEET_SIDE, top = SHEET_HEAD, bottom = SHEET_FOOT),
    ) { constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val full = Density(density, fontScale)

        /** Everything on the sheet, measured with the print set [set] times smaller than the pilot chose. */
        fun laidOut(set: Float): Triple<Placeable, Placeable?, List<Placeable>> {
            fun one(slot: Any, content: @Composable () -> Unit): Placeable {
                val ink = if (set <= 1.001f) full else Density(full.density / set, full.fontScale)
                return subcompose(slot to set) {
                    CompositionLocalProvider(LocalDensity provides ink) {
                        Column(Modifier.fillMaxWidth()) { content() }
                    }
                }.first().measure(loose)
            }
            val head = one("title") { SheetTitle(title) }
            val hdr = header?.let { h -> one("header") { h(scope) } }
            return Triple(head, hdr, blocks.mapIndexed { i, b -> one(i) { b.content(scope) } })
        }

        /** Where the sheets break, for print of this size. */
        fun breaks(body: Int, parts: List<Placeable>): List<Int> {
            val found = mutableListOf(0)
            var used = 0
            parts.forEachIndexed { i, part ->
                // a block that will not fit starts the next sheet; one taller than any sheet has one to itself
                if (used > 0 && used + part.height > body) { found += i; used = 0 }
                used += part.height
            }
            return found
        }

        // The print is set at the size the pilot chose, and only smaller if that is what it takes to keep the board
        // to [maxSheets] sheets — a step at a time, stopping at the first size that fits, and never past about a
        // quarter down, which is still the "Small print" setting. A board that will not fit even then runs on
        // rather than becoming unreadable.
        // A table of rows gains height and nothing else from smaller print — a row does not reflow — so the ladder
        // goes down as far as the "Small print" setting before it gives up and lets the board run on.
        val sizes = if (maxSheets > 0) listOf(1f, 1.08f, 1.16f, 1.26f, 1.36f, 1.48f, 1.6f) else listOf(1f)
        var (head, hdr, parts) = laidOut(sizes.first())
        var body = (constraints.maxHeight - head.height - (hdr?.height ?: 0)).coerceAtLeast(1)
        var found = breaks(body, parts)
        for (set in sizes.drop(1)) {
            if (found.size <= maxSheets) break
            val smaller = laidOut(set)
            val smallerBody = (constraints.maxHeight - smaller.first.height - (smaller.second?.height ?: 0)).coerceAtLeast(1)
            val smallerBreaks = breaks(smallerBody, smaller.third)
            // a size that gains nothing is not worth the smaller print
            if (smallerBreaks.size < found.size) {
                head = smaller.first; hdr = smaller.second; parts = smaller.third
                body = smallerBody; found = smallerBreaks
            }
        }
        if (found != cuts) onCuts(found.toList())

        val from = cuts.getOrElse(page) { 0 }
        val to = (cuts.getOrNull(page + 1) ?: parts.size).coerceAtMost(parts.size)
        val sheet = parts
        val title0 = head
        val header0 = hdr
        layout(constraints.maxWidth, constraints.maxHeight) {
            var y = 0
            title0.place(0, y); y += title0.height
            header0?.let { it.place(0, y); y += it.height }
            for (i in from until to) { sheet[i].place(0, y); y += sheet[i].height }
        }
    }
}

/**
 * The mission briefing, filled onto as few sheets as it takes — one or two for most missions.
 *
 * A section to a page was a page of six lines and then five inches of empty board: the flight, the package, the
 * threats, the ROE, the emergencies and the weather are each short, and a pilot reaching for the briefing in the
 * cockpit wants it in a glance and a page turn, not six presses.
 */
@Composable
private fun briefingPages(env: MissionEnv): List<BoardPage> {
    // the merged mission's briefing: the printed one, or — when the Planner sent a flight of a save and BMS printed
    // none for it — the save's own (PlanMerge)
    val merged = rememberBoardMerged()
    val b = merged.briefing ?: return listOf(BoardPage("Briefing") {
        BoardNotice("No briefing yet", com.bmscompanion.app.ui.screens.mission.fillHint("Press PRINT on the BMS briefing screen and this board fills itself in.", "The flight populated from the Planner carries no briefing."))
    })
    val blocks = mutableListOf<BoardBlock>()
    val populated = MissionLink.mission.value?.populated
    // Planner mode: one line saying where it all comes from, as the Mission section's source line does
    if (populated != null) blocks += BoardBlock {
        Note(listOfNotNull("From the Planner", populated.save.takeIf { it.isNotBlank() }, populated.callsign).joinToString(" · "))
    } else if (merged.fromSave) blocks += BoardBlock {
        Callout(
            "From your save" + (merged.saveFile?.let { " $it" } ?: ""),
            "Built from the flight the Planner sent. PRINT in BMS for the situation, weather, comm ladder and ROE.",
            com.bmscompanion.app.ui.screens.mission.PlanInk,
        )
    }
    val o = b.overview
    val facts = listOfNotNull(
        o.flight?.let { "Flight" to it },
        o.mission?.let { "Mission" to it },
        o.packageId?.let { "Package" to it },
        o.targetArea?.let { "Target area" to it },
        o.tot?.let { "TOT" to it },
        o.sunrise?.let { "Sunrise" to it },
        o.sunset?.let { "Sunset" to it },
    )
    blocks += BoardBlock("Mission") {
        Head("Mission")
        Facts(facts)
        b.situation?.takeIf { it.isNotBlank() }?.let { Para(it) }
    }
    if (b.`package`.isNotEmpty()) blocks += BoardBlock("Package") {
        Head("Package")
        Table(
            weights = listOf(1.2f, 1.7f, 1f, 1f, 1f),
            header = listOf("Flight", "Aircraft", "T/O", "Push", "Target"),
            rows = b.`package`.map { f ->
                listOf(
                    f.callsign.orEmpty(),
                    f.aircraft.orEmpty(),
                    f.takeoff.orEmpty(),
                    f.push.orEmpty(),
                    f.target.orEmpty(),
                )
            },
        )
    }
    // The fields this flight uses, so the pilot has the TACAN and the runway headings without leaving the board.
    run {
        val bases = airbases(null, b)
        val dep = bases.departureIn(env.set)
        val arr = bases.arrivalIn(env.set)?.takeIf { it.id != dep?.id }
        val alt = bases.alternateIn(env.set)?.takeIf { it.id != dep?.id && it.id != arr?.id }
        if (dep != null || arr != null || alt != null) blocks += BoardBlock("Airfields") {
            Head("Airfields")
            AirfieldFacts("Departure", dep)
            AirfieldFacts("Recovery", arr)
            AirfieldFacts("Alternate", alt)
        }
    }

    if (b.threats.isNotEmpty()) blocks += BoardBlock("Threats") {
        Head("Threats")
        b.threats.forEach { t -> t.title?.let { Head(it) }; t.lines.forEach { Para(it) } }
    }
    if (b.roe.isNotEmpty()) blocks += BoardBlock("ROE") {
        Head("Rules of engagement")
        b.roe.forEach { Para(it) }
    }
    if (b.emergency.isNotEmpty()) blocks += BoardBlock("Emergency") {
        Head("Emergency")
        b.emergency.forEach { t -> t.title?.let { Head(it) }; t.lines.forEach { Para(it) } }
    }
    b.weather?.takeIf { it.rows.isNotEmpty() }?.let { w ->
        blocks += BoardBlock("Weather") {
            Head("Weather")
            // BMS gives one figure per phase of the flight, and run together they read "Fair  Fair  Fair" with
            // nothing to say which is which. Ruled into its own columns, each figure sits under the phase it
            // belongs to — take-off, the target, the landing.
            val phases = w.columns.ifEmpty { listOf("Take off", "Target", "Landing") }
            val weights = listOf(2.2f) + phases.map { 2f }
            Cols(listOf("" to 2.2f) + phases.map { it to 2f }, header = true)
            w.rows.forEachIndexed { i, r ->
                Cols(
                    listOf(r.label to 2.2f) + phases.indices.map { (r.values.getOrNull(it) ?: "–") to 2f },
                    row = i,
                )
            }
            // Planner mode: which save's weather file, as of when
            w.source?.let { Note(it) }
            if (weights.isEmpty()) Unit
        }
    }
    // Planner mode with no weather from Populate: the board says why, as the Dashboard and the Briefing page do
    if (b.weather?.rows.isNullOrEmpty() && MissionLink.mission.value?.mode == com.bmscompanion.app.data.mission.MissionMode.WDP) {
        blocks += BoardBlock("Weather") {
            Head("Weather")
            Note(com.bmscompanion.app.ui.screens.mission.wdpNoWeather())
        }
    }
    return packedPages("Briefing", blocks, maxSheets = 2)
}

/**
 * A field, packed: what a pilot wants about the place they are leaving from or going to.
 *
 * The briefing names the bases but says almost nothing about them, and in a headset there is no second screen to
 * look them up on. Everything here is the app's own airport record — the TACAN, the tower and ground frequencies,
 * and every runway with its real heading and its ILS.
 */
@Composable
private fun ColumnScopeLike.AirfieldFacts(role: String, a: Airport?) {
    if (a == null) return
    // a.fullName carries whatever the theater author typed, often with the ILS order in brackets; the short name
    // is what a pilot calls the place
    Title(a.name.ifBlank { a.fullName }, role)
    val bits = ArrayList<Pair<String, String>>()
    a.icao?.let { bits += "ICAO" to it }
    a.elevationFt?.let { bits += "Elevation" to "$it ft" }
    a.tacan?.let { bits += "TACAN" to it.label }
    a.freqs?.towerUhf?.let { bits += "Tower" to it }
    a.freqs?.groundUhf?.let { bits += "Ground" to it }
    a.freqs?.approachUhf?.let { bits += "Approach" to it }
    a.freqs?.atisVhf?.let { bits += "ATIS" to it }
    if (bits.isNotEmpty()) Facts(bits)
    val ends = a.runways.flatMap { r -> r.ends.map { r to it } }
    if (ends.isNotEmpty()) {
        Cols(listOf("RWY" to 1.1f, "TRUE" to 1.1f, "LENGTH" to 1.4f, "ILS" to 1.6f), header = true)
        ends.forEachIndexed { i, (r, e) ->
            Cols(
                listOf(
                    e.designator to 1.1f,
                    (((e.headingTrue.roundToInt() % 360) + 360) % 360).toString().padStart(3, '0') to 1.1f,
                    (r.lengthFt?.let { (if (r.lenEst) "≈ " else "") + "$it ft" } ?: "–") to 1.4f,
                    (e.ils ?: "–") to 1.6f,
                ),
                row = i,
            )
        }
    }
}

/**
 * The mark a board gives what the plan sent from the Planner changed or added: a small raised P in the plan's ink,
 * P* when the jet does not have it yet. A board is print: a tag in a box is what a screen does, a superscript is what
 * a page does — and the sheet's legend ([planLegend]) says what the two mean.
 */
@Composable
private fun RowScope.PMark(notInJet: Boolean) {
    Text(
        if (notInJet) "P*" else "P",
        Modifier.align(Alignment.Top).padding(start = 1.dp, end = 2.dp),
        color = com.bmscompanion.app.ui.screens.mission.PlanInk, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1,
    )
}

/** The one line at the foot of a sheet with P marks on it. */
private fun planLegend(notInJet: Boolean): BoardBlock = BoardBlock {
    Note(
        "P  from the Planner's plan." +
            if (notInJet) "   P*  not in the jet yet: Save to DTC in the Planner, then LOAD in BMS's DTC window." else "",
    )
}

/**
 * The flight plan, a row at a time, filling each sheet: the briefing's rows as printed, and the steerpoints the plan
 * sent from the Planner added (P), each moved or new point marked — P* while the jet does not have it yet.
 */
@Composable
private fun flightPages(): List<BoardPage> {
    val merged = rememberBoardMerged()
    val printed = merged.briefing?.steerpoints.orEmpty().associateBy { it.n }
    // the briefing's rows and the plan's own; with no briefing at all, every flight-plan point there is
    val pts = merged.allSteerpoints.filter { it.n in printed || it.planRow || (printed.isEmpty() && it.onRoute) }
    if (pts.isEmpty()) return listOf(BoardPage("Flight plan") {
        BoardNotice("No flight plan yet", com.bmscompanion.app.ui.screens.mission.fillHint("Press PRINT on the BMS briefing, or save the DTC, and this board fills itself in.", "The flight populated from the Planner has no steerpoints."))
    })
    val marked = pts.any { it.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN || it.notInJet || it.cleared }
    val blocks = pts.mapIndexed { r, p ->
        val s = printed[p.n]
        // a row the briefing does not have is given what the briefing would: the leg to it from the point before
        val prev = if (s == null && p.onRoute && p.hasPos) pts.take(r).lastOrNull { it.onRoute && it.hasPos } else null
        val leg = prev?.let { bra(it.x, it.y, p.x, p.y).split('/') }
        val fromPlan = p.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN
        BoardBlock {
            RichCols(
                listOf<Pair<Float, @Composable RowScope.() -> Unit>>(
                    3f to {
                        Text("${p.n}", color = Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (fromPlan || p.notInJet) PMark(p.notInJet)
                        Text(
                            "  " + (if (s != null) s.desc.orEmpty() else p.title) + if (p.cleared) " (cleared in plan)" else "",
                            color = if (p.cleared) Hud.TextDim else Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                        )
                    },
                    2.5f to { Text(s?.time.orEmpty(), color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                    1.2f to { Text(s?.heading ?: leg?.getOrNull(0).orEmpty(), color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                    1.4f to { Text(s?.dist ?: leg?.getOrNull(1).orEmpty(), color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                    1.7f to { Text(s?.alt ?: if (p.altFt > 0) p.altFt.roundToInt().toString() else "", color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                    1.4f to { Text(s?.cas.orEmpty(), color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                ),
                row = r,
            )
        }
    } + if (marked) listOf(planLegend(pts.any { it.notInJet })) else emptyList()
    return packedPages("Flight plan", blocks) {
        Cols(listOf("STPT" to 3f, "TIME" to 2.5f, "HDG" to 1.2f, "DIST" to 1.4f, "ALT" to 1.7f, "CAS" to 1.4f), header = true)
    }
}

/**
 * The comm ladder, the same way: the briefing's rows as printed, a row whose preset the plan moved marked P with
 * where it went, and the presets the plan changed in a table of their own.
 */
@Composable
private fun commsPages(): List<BoardPage> {
    val merged = rememberBoardMerged()
    val comms = merged.briefing?.comms.orEmpty()
    val changed = merged.presets.filter { it.changed }
    if (comms.isEmpty() && changed.isEmpty()) return listOf(BoardPage("Comms") {
        BoardNotice("No comm plan yet", com.bmscompanion.app.ui.screens.mission.fillHint("Press PRINT on the BMS briefing, or save the DTC, and this board fills itself in.", "The flight populated from the Planner carries no comm ladder."))
    })
    fun moved(band: String, ch: Int?) = ch != null && changed.any { it.band == band && it.ch == ch }
    fun star(band: String, ch: Int?) = changed.any { it.band == band && it.ch == ch && it.notInJet }
    val blocks = comms.mapIndexed { r, c ->
        val note = com.bmscompanion.app.ui.screens.mission.presetNote(c, merged.presets)
        BoardBlock {
            RichCols(
                listOf<Pair<Float, @Composable RowScope.() -> Unit>>(
                    2.5f to { Text(c.agency, color = Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2) },
                    2.4f to { Text(c.callsign.orEmpty(), color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                    2.7f to { Channel(c.uhfCh, c.uhf); if (note != null && moved("UHF", c.uhfCh)) PMark(star("UHF", c.uhfCh)) },
                    2.6f to { Channel(c.vhfCh, c.vhf); if (note != null && moved("VHF", c.vhfCh)) PMark(star("VHF", c.vhfCh)) },
                ),
                row = r,
            )
            note?.let { Text(it, color = com.bmscompanion.app.ui.screens.mission.PlanInk, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(start = 4.dp, bottom = 1.dp)) }
        }
    }.toMutableList()
    if (changed.isNotEmpty()) blocks += BoardBlock("Presets") {
        Head("Presets the plan changed")
        Table(
            weights = listOf(1.2f, 1.4f, 2.2f, 1.4f),
            header = listOf("Preset", "Now", "Comment", "Cartridge"),
            rows = changed.map { p -> listOf("${p.band} ${p.ch}" + if (p.notInJet) " P*" else " P", p.freq, p.comment.orEmpty(), p.was ?: "—") },
            labels = setOf(0),
        )
    }
    if (changed.isNotEmpty()) blocks += planLegend(changed.any { it.notInJet })
    return packedPages("Comms", blocks) {
        if (comms.isNotEmpty()) Cols(listOf("AGENCY" to 2.5f, "CALLSIGN" to 2.4f, "UHF" to 2.7f, "VHF" to 2.6f), header = true)
    }
}

@Composable
private fun supportPages(env: MissionEnv): List<BoardPage> {
    // the same table the app builds — briefing, comm ladder, radio plan, the AWACS feed and BMS's default tanker
    // channels — rather than the four fields the briefing prints, because a board is where it is actually needed
    val assets = com.bmscompanion.app.ui.screens.mission.rememberSupportAssets(env)
    if (assets.isEmpty()) return listOf(BoardPage("Support") {
        BoardSheet("Tankers & AWACS") { Para("Nothing in the briefing about tankers or AWACS.") }
    })
    val blocks = assets.map { a ->
        BoardBlock(a.callsign ?: a.role) {
            // the callsign is what is called on the radio, so it is the name of the block, not a word in a line
            Title(a.callsign ?: a.role.orEmpty(), tag = if (a.yours) "yours" else null)
            Note(listOfNotNull(a.role, a.aircraft).joinToString(" · "))
            // a channel and a frequency are reached for with the eyes outside: they are boxed and set large
            Chips(
                listOfNotNull(
                    a.tacan?.let { "TACAN" to it + if (a.tacanDefault) "*" else "" },
                    a.tieOn?.let { "Tie-on (set)" to it },
                    a.uhf?.let { "UHF" to (a.uhfCh?.let { c -> "$c · " }.orEmpty() + it) },
                    a.vhf?.let { "VHF" to it },
                    a.loc?.let { "Bullseye" to it },
                    // before anybody is airborne: where the station is planned, from bullseye
                    a.stationLoc?.takeIf { a.loc == null }?.let { "Station" to it },
                ) + a.radios.map { r -> r.label to listOfNotNull(r.ch?.let { c -> "ch $c" }, r.uhf ?: r.vhf).joinToString(" · ") },
            )
            a.station?.let { Note("Station: " + it.fromText) }
            if (a.uhfChFromPlan) Note("The plan changed the briefed preset for ${a.uhf ?: "this frequency"}: " + (a.uhfCh?.let { "preset $it holds it now." } ?: "no preset holds it now."))
            a.notes?.takeIf { it.isNotBlank() }?.let { Para(it) }
        }
    } + if (assets.any { it.tacanDefault }) {
        listOf(BoardBlock { Para("* BMS's default channel, not printed in the briefing.") })
    } else {
        emptyList()
    }
    return packedPages("Tankers & AWACS", blocks)
}

/**
 * Every threat the briefing names, matched against the threat reference and laid down the sheet — after the
 * pre-planned threats of the cartridge (the PPT rings), where the plan sent from the Planner's are marked P.
 */
@Composable
private fun threatPages(): List<BoardPage> {
    val merged = rememberBoardMerged()
    val all by produceState<List<Threat>>(emptyList()) { value = Repo.threats() }
    val said = merged.briefing?.threats.orEmpty()
    val text = said.flatMap { it.lines }.joinToString(" ").lowercase()
    // the rings only: a marker (an AWACS, a tanker) is a pre-planned point, not a threat
    val rings = remember(merged) { com.bmscompanion.app.ui.screens.mission.preplannedPoints(merged).filter { !it.marker && it.rangeNm > 0 } }
    // the bullseye the calls are made from: the jet's in 3D, the save's before; read so that only a moved bullseye
    // redraws the sheet, not every live reading
    val liveState = MissionLink.live.collectAsState()
    val bull by remember { androidx.compose.runtime.derivedStateOf { bullseye(liveState.value, null) } }
    val from = bull ?: merged.saveBullseye
    val ppts = if (rings.isEmpty()) emptyList() else {
        val star = rings.any { it.notInJet }
        // a ruled table like the others, a row a ring, the plan's marked with the same raised P as the flight plan
        listOf(
            BoardBlock("Pre-planned") {
                Head("Pre-planned threats (DTC)")
                Cols(listOf("PPT" to 0.9f, "SYSTEM" to 2.4f, "RING" to 1.3f, "BULLSEYE" to 1.8f), header = true)
                rings.forEachIndexed { r, t ->
                    RichCols(
                        listOf<Pair<Float, @Composable RowScope.() -> Unit>>(
                            0.9f to { Text("${t.n}", color = Hud.TextDim, fontSize = 11.sp, maxLines = 1) },
                            2.4f to {
                                Text(t.name, color = if (t.cleared) Hud.TextDim else Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                if (t.fromPlan || t.notInJet) PMark(t.notInJet)
                                if (t.cleared) Text(" cleared", color = Hud.TextDim, fontSize = 10.sp, maxLines = 1)
                            },
                            1.3f to { Text("${t.rangeNm.roundToInt()} nm", color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                            1.8f to { Text(from?.let { b -> bra(b.first, b.second, t.x, t.y) } ?: "—", color = Hud.Text, fontSize = 12.sp, maxLines = 1) },
                        ),
                        row = r,
                    )
                }
            },
        ) + if (rings.any { it.fromPlan || it.notInJet }) listOf(planLegend(star)) else emptyList()
    }
    if (text.isBlank()) return packedPages("Threats", ppts).ifEmpty {
        listOf(BoardPage("Threats") { BoardNotice("No threats listed yet", "The briefing's threat section fills this board in.") })
    }
    // the briefing's own lines always, then what the guide has on the systems they name: a system the guide does not know
    // is a threat all the same (up to 1.5.1 one known system hid every unknown one)
    val named = com.bmscompanion.app.ui.screens.mission.briefedGuides(merged.briefing, all)
    val lines = said.map { t -> BoardBlock(t.title) { t.title?.let { Head(it) }; t.lines.forEach { Para(it) } } }
    // a system is a heading and a handful of figures, so a page each was a page each of empty board
    val blocks = ppts + lines + named.map { t ->
        BoardBlock(t.name) {
            Head(t.name)
            Rows(
                listOfNotNull(
                    t.type?.let { "Type" to it },
                    "Category" to t.category,
                    t.harmAlic?.let { "HARM ALIC" to it },
                    t.rwr["symbol"]?.let { sym -> "RWR" to sym },
                ) + t.stats.take(8).map { it.label to it.value },
            )
        }
    }
    return packedPages("Threats", blocks)
}

/**
 * The ALIC codes: one table, and one page unless the print is set large enough to need two.
 *
 * A row for each system — the site code, the tracking radar and its code, the search radar and its code — because
 * three pages that each said "SA-2" were three pages of a board for one number a pilot types into the HARM.
 */
@Composable
private fun harmPages(): List<BoardPage> {
    val harm by produceState<com.bmscompanion.app.data.HarmFile?>(null) { value = Repo.harm() }
    val codes = harm?.alicCodes.orEmpty()
    if (codes.isEmpty()) return listOf(BoardPage("HARM") { BoardNotice("HARM codes", "Loading the ALIC table…") })
    val rows = mutableListOf<List<Pair<String, Float>>>()
    codes.groupBy { it.system }.forEach { (system, group) ->
        val site = group.firstOrNull { it.category == "SAM" }
        val fcr = group.firstOrNull { it.category == "FCR" }
        val ewr = group.firstOrNull { it.category == "EWR" }
        val other = group.filter { it.category != "SAM" && it.category != "FCR" && it.category != "EWR" }
        if (site != null || fcr != null || ewr != null) rows += listOf(
            system to 1.7f,
            (site?.alic ?: "–") to 0.9f,
            listOfNotNull(fcr?.alic, fcr?.radar).joinToString(" ").ifBlank { "–" } to 3.3f,
            listOfNotNull(ewr?.alic, ewr?.radar).joinToString(" ").ifBlank { "–" } to 3.2f,
        )
        // AAA and the odd one out have no three-radar shape: they get their own line rather than a column
        other.forEach { c ->
            rows += listOf(
                system to 1.7f,
                c.alic to 0.9f,
                listOfNotNull(c.radar, c.category).joinToString(" ") to 6.5f,
            )
        }
    }
    val blocks = rows.mapIndexed { r, cells -> BoardBlock { Cols(cells, row = r) } }
    // one sheet: the table is read while typing a code into the HARM, and a page turn in the middle of that is
    // a page turn too many. The print is set down a step if that is what it takes.
    return packedPages("HARM ALIC codes", blocks, maxSheets = 1) {
        Cols(listOf("SYSTEM" to 1.7f, "SITE" to 0.9f, "TRACK (FCR)" to 3.3f, "SEARCH (EWR)" to 3.2f), header = true)
    }
}

/**
 * Every page of every instrument chart for the field this mission takes off from.
 *
 * Instrument charts only, because they are the only ones left: the pictures BMS ships in its docs folder are gone
 * and the RUNWAYS board draws that chart from the field's own data instead.
 */
@Composable
private fun chartPages(env: MissionEnv, slot: BoardSlot): List<BoardPage> {
    val live by MissionLink.live.collectAsState()
    val merged = rememberBoardMerged()
    val fields = boardFields(env, slot, airbases(live, merged))
    val setId = env.theater?.airportSet
    val charts by produceState<Map<Int, List<ChartRef>>?>(null, setId, fields.map { it.second.id }) {
        val all = if (setId == null) emptyMap() else Repo.charts(setId)
        value = fields.associate { (_, a) -> a.id to all[a.id.toString()].orEmpty() }
    }
    val what = "Instrument charts"
    if (fields.isEmpty()) return listOf(BoardPage(what) {
        BoardNotice(what, "This board follows the mission's departure, arrival and alternate fields. " + com.bmscompanion.app.ui.screens.mission.fillHint("Press PRINT on the BMS briefing and it fills itself in.", "The flight populated from the Planner names none."))
    })
    val byField = charts ?: return listOf(BoardPage(what) { BoardNotice(what, "Loading charts…") })
    val pages = fields.flatMap { (role, field) ->
        byField[field.id].orEmpty().filter { it.pages.isNotEmpty() }.flatMap { c ->
            val files = List(c.pages.size) { chartPage(c.pages[0], it + 1) }
            files.mapIndexed { i, file ->
                BoardPage("$role ${field.icao ?: field.name} · " + (if (files.size > 1) "${c.title} ${i + 1}" else c.title)) {
                    Box(Modifier.fillMaxSize().padding(PLATE_MARGIN)) { AssetImage(file, Modifier.fillMaxSize()) }
                }
            }
        }
    }
    if (pages.isEmpty()) return listOf(BoardPage(what) {
        BoardNotice(what, fields.joinToString(", ") { it.second.name } + (if (fields.size == 1) " has" else " have") + " no instrument charts in this theater.")
    })
    return pages
}

/**
 * The fields a chart board draws, in order: departure, arrival, alternate (the board's `fields` option, a list of
 * `dep`, `arr`, `alt`; all three by default), each once, with the role it is listed under. [here], a field the jet
 * stands on that is none of them (a divert), comes first.
 */
private fun boardFields(env: MissionEnv, slot: BoardSlot, bases: com.bmscompanion.app.ui.screens.mission.Airbases, here: Airport? = null): List<Pair<String, Airport>> {
    val wanted = (slot.options["fields"] ?: "dep,arr,alt").split(',').map { it.trim() }.toSet()
    val out = ArrayList<Pair<String, Airport>>()
    fun add(role: String, a: Airport?) { if (a != null && out.none { it.second.id == a.id }) out += role to a }
    if ("dep" in wanted) add("DEP", bases.departureIn(env.set))
    if ("arr" in wanted) add("ARR", bases.arrivalIn(env.set))
    if ("alt" in wanted) add("ALT", bases.alternateIn(env.set))
    if (here != null && out.none { it.second.id == here.id }) out.add(0, "HERE" to here)
    return out
}

/**
 * The field's ground chart, which replaces the plates BMS ships in its docs folder.
 *
 * The first page is the one to bind a button to: it follows the jet, turned so what is ahead of the pilot is up the
 * page — a board has no pointer, so a chart that cannot be panned is only useful if it moves itself. The rest are
 * the whole field, one page per runway, north up, for working out where you are going before you start rolling.
 *
 * The taxi route it draws comes from the Taxi page when that is open — the two are different programs, so the
 * choice travels through the PC — and otherwise from where the jet is standing, which is what a pilot wants the
 * moment they spawn without having touched anything.
 */
@Composable
private fun groundChartPages(env: MissionEnv, slot: BoardSlot): List<BoardPage> {
    val live by MissionLink.live.collectAsState()
    val merged = rememberBoardMerged()
    val contacts by MissionLink.contacts.collectAsState()
    val setId = env.theater?.airfieldSet

    // Follow the pilot: the field they are standing on, then the one the briefing departs from.
    val index by produceState(emptyMap<String, String>(), setId) { value = setId?.let { Repo.airfieldIndex(it) }.orEmpty() }
    val onGround = (live?.gsKts ?: 999.0) < 150
    val nearest = remember(live?.x, live?.y, onGround, env.set, index) {
        val jet = live?.takeIf { (it.x != 0.0 || it.y != 0.0) && onGround } ?: return@remember null
        env.set?.airports.orEmpty()
            .filter { index.containsKey(it.id.toString()) }
            .minByOrNull { hypot(it.x - jet.x, it.y - jet.y) }
            ?.takeIf { hypot(it.x - jet.x, it.y - jet.y) < 4 * 6076 }
    }
    // the ship the jet stands on names itself by its hull number in the Tacview picture
    val bases = airbases(live, merged, contacts?.contacts)
    // the departure, arrival and alternate fields (the board's `fields` option), and a field the jet stands on first
    val airports = boardFields(env, slot, bases, nearest)
    val loaded by produceState<List<Pair<String, Airfield>>?>(null, setId, airports.map { it.second.id }) {
        value = if (setId == null) emptyList() else airports.mapNotNull { (role, a) -> runCatching { Repo.airfield(setId, a.id) }.getOrNull()?.let { role to it } }
    }

    val what = "Ground chart"
    if (airports.isEmpty()) return listOf(BoardPage(what) {
        BoardNotice(what, "This board draws the mission's departure, arrival and alternate fields, one page per runway. " + com.bmscompanion.app.ui.screens.mission.fillHint("Press PRINT on the BMS briefing and it fills itself in.", "The flight populated from the Planner names none.") + " For where you are on the field while you taxi, put a Live taxi board on another kneeboard.")
    })
    val fields = loaded ?: return listOf(BoardPage(what) { BoardNotice(what, "Loading " + airports.joinToString(", ") { it.second.name } + "…") })
    val pages = fields.flatMap { (role, f) ->
        val tag = if (airports.size > 1) "$role " else ""
        when {
            f.routes.isEmpty() -> emptyList()
            // A carrier is one page: it steams into wind, so the runway BMS names it and the numbers on its deck turn
            // with the ship, and a page headed "RWY 36R" would be right for about a minute.
            f.ship != null -> listOf(BoardPage(tag + (f.icao ?: f.name)) { BoardGroundChart(f, null, slot, live) })
            // One page per runway and nothing else. The page that followed the jet, with its route and its clearance,
            // is the Live taxi board's whole job now, and having it here as well put a route across a chart a pilot
            // opens to find something else.
            else -> f.routes.map { route -> BoardPage("$tag${f.icao ?: f.name} RWY ${route.designator}") { BoardGroundChart(f, route, slot, live) } }
        }
    }
    if (pages.isEmpty()) return listOf(BoardPage(what) {
        BoardNotice(what, fields.joinToString(", ") { it.second.name } + " — no taxiways in BMS's own data (a strip).")
    })
    return pages
}

/**
 * The live taxi board: where the jet is on the field, with what is ahead of it up the page.
 *
 * The same field-finding as the ground chart board, but one page rather than one per runway, and the pages are
 * spent on zoom instead. The chart is always turned to the jet's heading, because a pilot taxiing reads a chart
 * the way they read the world through the canopy.
 */
@Composable
private fun liveTaxiPages(env: MissionEnv, slot: BoardSlot, step: Int): List<BoardPage> {
    val live by MissionLink.live.collectAsState()
    val setId = env.theater?.airfieldSet
    val index by produceState(emptyMap<String, String>(), setId) { value = setId?.let { Repo.airfieldIndex(it) }.orEmpty() }

    // Which field the jet is standing on — whichever one it is. This board is not the briefing's: a pilot who
    // diverts, or lands somewhere they were not sent, wants the chart for the place they are actually on, so the
    // whole theater is searched and the nearest field wins.
    val onTheGround = live != null && (live?.gsKts ?: 999.0) < ON_GROUND_KTS
    val nearest = remember(live?.x, live?.y, onTheGround, env.set, index) {
        val jet = live?.takeIf { (it.x != 0.0 || it.y != 0.0) && onTheGround } ?: return@remember null
        env.set?.airports.orEmpty()
            .filter { index.containsKey(it.id.toString()) }
            .minByOrNull { hypot(it.x - jet.x, it.y - jet.y) }
            ?.takeIf { hypot(it.x - jet.x, it.y - jet.y) < ON_FIELD_FT }
    }
    // A ship is never where the airport list puts it — it moves — so a jet standing on one is found through the
    // Tacview feed instead: there is a ship under it, and the briefing's own carrier (which that ship's hull number
    // picks out) is the chart to open.
    val contacts by MissionLink.contacts.collectAsState()
    val merged = rememberBoardMerged()
    val afloat = nearest == null && onTheGround && live?.let { l ->
        contacts?.contacts.orEmpty().any { it.kind == "ship" && hypot(it.x - l.x, it.y - l.y) < ON_DECK_FT }
    } == true
    val carrier = if (!afloat) null else airbases(live, merged, contacts?.contacts)
        .let { b -> b.departureIn(env.set) ?: b.arrivalIn(env.set) }
        ?.takeIf { index.containsKey(it.id.toString()) }
    val here = nearest ?: carrier

    val what = "Live taxi"
    if (live == null) return listOf(BoardPage(what) {
        BoardNotice(what, "Waiting for BMS. This board draws the field you are on, as soon as there is a jet to put on it.")
    })
    if (here == null) return listOf(BoardPage(what) {
        BoardNotice(
            what,
            if (onTheGround) "No airfield within two miles. The chart appears as soon as you are on one."
            else "You are airborne. The chart appears when you land, and follows you round whichever field you are on.",
        )
    })

    val field by produceState<Airfield?>(null, setId, here.id) {
        value = if (setId == null) null else Repo.airfield(setId, here.id)
    }

    var chosen by remember { mutableStateOf<TaxiSelection?>(null) }
    // the controller's last call to the flight, when the PC heard it after the Taxi page's last choice (BMS's debug log)
    var radio by remember { mutableStateOf<com.bmscompanion.app.data.mission.RadioTaxi?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            // an empty answer is "no choice for this mission" (the PC forgets one made for another): follow the jet again
            runCatching { MissionLink.taxiSelection() }.getOrNull()?.let { chosen = it.takeIf { s -> s.runway.isNotEmpty() }; radio = it.radio }
            delay(1500)
        }
    }

    val f = field ?: return listOf(BoardPage(what) { BoardNotice(what, "Loading ${here.name}…") })
    val pick = radio?.let { r -> radioPick(f, r) } ?: chosen?.takeIf { it.airportId == f.id }
    // a deck is a fifth of a mile long, so its zoom steps are a deck's, not an airfield's
    val span = (if (f.ship != null) DECK_SPANS else TAXI_SPANS).getOrNull(step) ?: 3000.0
    val label = (if (f.ship != null) DECK_SPAN_LABELS else TAXI_SPAN_LABELS).getOrNull(step) ?: ""
    return listOf(BoardPage("${f.icao ?: f.name} live") { BoardLiveTaxi(f, slot, live, pick, span, label) })
}

@Composable
private fun BoardLiveTaxi(f: Airfield, slot: BoardSlot, live: Live?, pick: TaxiSelection?, span: Double, zoomLabel: String) {
    val contacts by MissionLink.contacts.collectAsState()
    // on a ship, through the ship's own position and heading from the feed: see deckPosition
    val deck = if (f.ship != null) deckPosition(f, live, contacts?.contacts, contacts?.t ?: 0L) else null
    val here = if (f.ship != null) deck?.let { it.e to it.n } else live?.let { fieldOffset(f, it.x, it.y) }
    val heading = if (f.ship != null) deck?.heading else live?.hdgTrue
    val traffic = remember(f.id, contacts) { fieldTraffic(f, contacts?.contacts.orEmpty()) }
    val taxi = rememberBoardTaxi(f, here, pick)
    Column(Modifier.fillMaxSize().padding(PLATE_MARGIN)) {
        SheetTitle("${f.name} — live" + (taxi.runway?.takeIf { f.ship == null && taxi.route != null }?.let { " RWY $it" } ?: ""))
        Text(
            listOfNotNull(
                taxi.clearance?.line,
                taxi.spot?.takeIf { f.ship == null }?.let { "spot ${it.label}" },
                if (here == null) (if (f.ship != null) "no place on the deck without ACMI recording (F)" else "no live position") else null,
                zoomLabel.takeIf { it.isNotEmpty() },
            ).joinToString("  ·  "),
            color = Hud.TextDim, fontSize = 9.sp,
        )
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            AirfieldChart(
                field = f,
                route = taxi.route?.takeIf { f.ship == null },
                inks = boardInks(slot),
                modifier = Modifier.fillMaxSize(),
                path = taxi.path?.nodes,
                you = here?.let { Offset(it.first.toFloat(), it.second.toFloat()) },
                youHeading = heading,
                traffic = traffic,
                selectedSpot = if (taxi.outbound) taxi.spot?.n else null,
                destinationSpot = if (taxi.outbound) null else taxi.spot?.n,
                interactive = false,
                labelScale = 0.8f,
                follow = here?.let { Offset(it.first.toFloat(), it.second.toFloat()) },
                followSpanFt = span,
                // Always heading up: this is the board for taxiing, and what is ahead of the jet belongs up the page.
                // On a deck that is the jet's heading on the ship, since the ship's bow is the chart's north.
                upHeading = heading,
            )
            // Nothing in a headset to dismiss a corner pill with, so the same middle-of-the-page notice the live
            // map uses, and it leaves of its own accord when the feed arrives.
            AcmiCenterNotice(Modifier.align(Alignment.Center))
        }
        taxi.clearance?.let { c ->
            Spacer(Modifier.height(4.dp))
            c.steps.take(3).forEachIndexed { i, stp ->
                Text(
                    "${i + 1}.  ${stp.text}" + (stp.ft?.let { ft -> "   ${ft.toInt()} ft" } ?: ""),
                    color = Hud.Text, fontSize = 10.sp,
                )
            }
        }
    }
}

/**
 * The inks this board is printed in.
 *
 * Dark unless the pilot asks otherwise. The rest of a kneeboard is printed on paper, but a ground chart is read in
 * a dark cockpit at night as often as by day, and a page of pale concrete in a headset is a lamp in the face. The
 * setting is on the board's own row on the PC.
 */
private fun boardInks(slot: BoardSlot): ChartInks = when (slot.options["chart"]) {
    "day" -> ChartInks.day
    else -> ChartInks.night
}

/**
 * A controller's call to the flight as the board's choice on [f]: the runway to taxi to, or the way in (the runway
 * landed on when a landing clearance named it, else the network the jet stands in) with the spot Ground gave. Null when
 * the call names a runway this field does not have.
 */
private fun radioPick(f: Airfield, r: com.bmscompanion.app.data.mission.RadioTaxi): TaxiSelection? {
    if (f.ship != null) return null
    val a = com.bmscompanion.app.data.mission.RadioCalls.applyTo(r, f.routes.map { it.designator }) ?: return null
    return TaxiSelection(f.id, a.runway.orEmpty(), a.outbound, a.spot, r.at)
}

/** Everything the board knows about the taxi: the route, the spot and the way between them. */
private class BoardTaxi(
    val route: AfRoute?, val spot: AfSpot?, val outbound: Boolean, val path: TaxiPath?, val clearance: TaxiClearance?,
    /** the runway taxied to, or landed on for the way in (whose taxi-in network [route] is) */
    val runway: String?,
)

@Composable
private fun rememberBoardTaxi(f: Airfield, here: Pair<Double, Double>?, pick: TaxiSelection?): BoardTaxi {
    val outbound = pick?.outbound ?: true
    // the page's runway (landed on, for the way in) and the network it shows, whose numbers the spot is in: see routeShown
    val route = pick?.let { routeShown(f, it.runway, outbound) }
        ?: here?.let { routeForPosition(f, it.first, it.second) }
        ?: f.routes.firstOrNull()
    val net = remember(f.id, route?.designator) { route?.let { TaxiNet(f, it) } }
    val liveSpot = here?.let { net?.nearestSpot(it.first, it.second) }?.takeIf { it.second < 220 }?.first
    val spot = pick?.spot?.let { n -> route?.parking?.firstOrNull { it.n == n } } ?: liveSpot
    val runway = pick?.runway?.takeIf { p -> f.routes.any { it.designator == p } } ?: route?.designator
    val path = remember(net, spot?.n, outbound) {
        val n = net ?: return@remember null
        val start = route?.start ?: return@remember null
        val s = spot ?: return@remember null
        if (outbound) n.path(s.k, start) else n.path(start, s.k)
    }
    val clearance = remember(path, outbound, spot?.n) {
        val n = net ?: return@remember null
        path?.let { clearanceFor(n, it, outbound, spot, runway = runway ?: n.route.designator) }
    }
    return BoardTaxi(route, spot, outbound, path, clearance, runway)
}

/** The live page: the jet in the middle, the chart turned to its heading, and the next turns under it. */
@Composable
private fun BoardGroundChart(f: Airfield, route: AfRoute?, slot: BoardSlot, live: Live?) {
    val contacts by MissionLink.contacts.collectAsState()
    val deck = if (f.ship != null) deckPosition(f, live, contacts?.contacts, contacts?.t ?: 0L) else null
    val here = if (f.ship != null) deck?.let { it.e to it.n } else live?.let { fieldOffset(f, it.x, it.y) }
    val heading = if (f.ship != null) deck?.heading else live?.hdgTrue
    val spot = route?.let { r -> here?.let { (e, n) -> TaxiNet(f, r).nearestSpot(e, n) } }?.takeIf { it.second < 220 }?.first
    Column(Modifier.fillMaxSize().padding(PLATE_MARGIN)) {
        SheetTitle(if (route == null) f.name else "${f.name} — runway ${route.designator}")
        Text(
            listOfNotNull(
                f.ship?.cls ?: f.runways.joinToString("  ") { "${it.name} ${it.lengthFt}×${it.widthFt} ft" },
                f.ship?.skiDeg?.let { "${it.toInt()}° ski jump" },
                f.elevationFt?.takeIf { f.ship == null }?.let { "ELEV $it ft" },
                route?.let { "${it.parking.size} spots" },
                // the numbers are BMS's for this network, which is also the one Ground counts in after landing the other way
                route?.let { r -> landingRouteFor(f, r).takeIf { it !== r }?.let { "Ground's numbers after landing on ${it.designator}" } },
                spot?.let { "you are on ${it.label}" },
            ).joinToString("  ·  "),
            color = Hud.TextDim, fontSize = 9.sp,
        )
        Spacer(Modifier.height(4.dp))
        // The chart takes the room the text above it leaves, and no more. Given fillMaxSize it measured the whole
        // page instead, so it believed the page was a different shape than it is — and a board that turns the
        // field to fit the page has to know the shape of the page.
        Box(Modifier.fillMaxWidth().weight(1f)) {
            AirfieldChart(
                field = f,
                route = route,
                inks = boardInks(slot),
                modifier = Modifier.fillMaxSize(),
                // No route here. This board is the field itself, one page per runway, to be read before start-up
                // or on the way in; the way to taxi is the Live taxi board's job and drawing it on both only puts
                // a line across a chart the pilot is using to find something else.
                you = here?.let { Offset(it.first.toFloat(), it.second.toFloat()) },
                youHeading = heading,
                selectedSpot = spot?.n,
                interactive = false,
                labelScale = 0.8f,
                // A kneeboard page is far taller than it is wide and most airfields are long and thin, so the field
                // is turned to whatever angle fills the page unless the pilot has asked for north or heading up.
                upHeading = if (slot.options["up"] == "heading") heading else null,
                fitRotation = (slot.options["up"] ?: "fit") == "fit",
            )
        }
    }
}

@Composable
private fun picturePages(env: MissionEnv): List<BoardPage> {
    val contacts by MissionLink.contacts.collectAsState()
    val live by MissionLink.live.collectAsState()
    val all = contacts?.contacts.orEmpty()
    val hostiles = all.filter { it.hostile && it.kind == "air" }
    // the PC sends no hostile contact unless the pilot turned them on (HostileContacts, off by default)
    if (!com.bmscompanion.app.ui.screens.mission.rememberHostilesOn()) return listOf(BoardPage("Picture") {
        BoardNotice("Hostile contacts are off", "Enemy live traffic is shown only when Show hostile contacts (live) is on in Setup.")
    })
    if (hostiles.isEmpty()) return listOf(BoardPage("Picture") {
        BoardNotice("No hostile air", "The picture comes from BMS's Tacview feed — press F in the cockpit to start ACMI recording.")
    })
    val own = ownship(live)
    val bull = bullseye(live, all)
    // What a pilot does with this list is call it: BRAA off their own jet, bullseye for everyone else, and the
    // altitude. Nearest first, because that is the one that matters.
    val sorted = hostiles.sortedBy { c -> own?.let { rangeNm(it.first, it.second, c.x, c.y) } ?: Double.MAX_VALUE }
    val blocks = sorted.map { c ->
        BoardBlock {
            RichCols(
                listOf<Pair<Float, @Composable RowScope.() -> Unit>>(
                    3.0f to {
                        Text(
                            listOfNotNull(c.name, c.group).joinToString(" · ").ifBlank { "Contact" },
                            color = Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                        )
                    },
                    // off your own nose, in the red the threats themselves wear: this is the one to react to
                    1.9f to { Bearing(own?.let { bra(it.first, it.second, c.x, c.y) } ?: "–", Hud.Red) },
                    // and off the bullseye, in cyan — the call you make to everyone else, not the one you fly
                    1.9f to { Bearing(bull?.let { bra(it.first, it.second, c.x, c.y) } ?: "–", Hud.Cyan) },
                    1.2f to {
                        Text(flightLevel(c.altFt), color = Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    },
                    1f to {
                        if (c.gsKts > 0) {
                            Text("${c.gsKts.toInt()}", color = Hud.Text, fontSize = 12.sp, maxLines = 1)
                            Text(" kt", color = Hud.TextFaint, fontSize = 8.5.sp)
                        }
                    },
                ),
                row = sorted.indexOf(c),
            )
        }
    }
    return packedPages("Hostile picture", blocks) {
        Cols(listOf("CONTACT" to 3.0f, "BRAA off you" to 1.9f, "BULLSEYE" to 1.9f, "ALT" to 1.2f, "SPEED" to 1f), header = true)
    }
}

// ---------------------------------------------------------------- the paper

/** A printed sheet: a heading, a rule, and the lines under it. */
@Composable
private fun BoardSheet(title: String, content: @Composable ColumnScopeLike.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = SHEET_SIDE, end = SHEET_SIDE, top = SHEET_HEAD, bottom = SHEET_FOOT),
    ) {
        SheetTitle(title)
        ColumnScopeLike().content()
    }
}

/**
 * What the sheet is: the one thing on the page set larger than the print, in the board's accent ink.
 *
 * Everything on a board used to be within a size and a shade of everything else, and through a headset lens that
 * reads as one grey block: the pilot has to work out what they are looking at before they can look for anything.
 * The page now has three voices — this title, the section headings under it, and the print itself.
 */
@Composable
private fun SheetTitle(title: String) {
    Text(
        title.uppercase(),
        color = Hud.Amber,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.6.sp,
        maxLines = 1,
    )
    Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 5.dp).height(2.dp).background(Hud.Amber.copy(alpha = 0.55f)))
}

/** The little vocabulary a page is written in, so every board reads the same way. */
class ColumnScopeLike {
    @Composable
    fun Head(text: String) {
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(11.dp).background(Hud.Amber))
            Text(
                text.uppercase(),
                Modifier.padding(start = 5.dp),
                color = Hud.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(3.dp))
    }

    /**
     * The figures a pilot is actually reaching for — a TACAN channel, a frequency, a bullseye call — each in a
     * raised box of its own.
     *
     * On a kneeboard these are what the hand goes to while the eyes are outside: printed in the line with everything
     * else they have to be found by reading, which is exactly what there is no time for. Boxed and set large, they
     * are found by shape.
     */
    @Composable
    fun Chips(pairs: List<Pair<String, String>>, columns: Int = 3) {
        if (pairs.isEmpty()) return
        pairs.chunked(columns).forEach { line ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                line.forEach { (label, value) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(4.dp))
                            .background(Hud.Amber.copy(alpha = 0.10f))
                            .border(1.dp, Hud.Amber.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text(label.uppercase(), color = Hud.TextFaint, fontSize = 9.sp, letterSpacing = 0.8.sp, maxLines = 1)
                        Text(
                            value,
                            color = Hud.Text,
                            fontSize = if (value.length > 12) 12.sp else 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    /** The name of the thing the block is about: a filled strip, so a list of them reads as a list. */
    @Composable
    fun Title(text: String, tag: String? = null) {
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(Hud.Amber.copy(alpha = 0.16f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f), color = Hud.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            tag?.let { Text(it.uppercase(), color = Hud.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp) }
        }
        Spacer(Modifier.height(3.dp))
    }

    /**
     * A row of columns at the given weights: what a table on a board is made of.
     *
     * Data rows are banded and their first column is bold, because a board is read at arm's length through a
     * headset lens, in one glance, while flying — the band keeps the eye on the line and the bold name is what the
     * eye is looking for. Pass [row] the row's index for the banding.
     */
    /**
     * The same ruled, banded row as [Cols], but each cell draws itself.
     *
     * For the tables where a figure needs more than one weight of type to be read at a glance — a channel apart
     * from its frequency, a bearing apart from its range.
     */
    @Composable
    fun RichCols(cells: List<Pair<Float, @Composable RowScope.() -> Unit>>, row: Int = -1) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                .background(if (row >= 0 && row % 2 == 1) Hud.Text.copy(alpha = 0.09f) else Color.Transparent),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cells.forEachIndexed { i, (w, cell) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline))
                Row(
                    Modifier.weight(w).padding(horizontal = 3.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { cell() }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
    }

    /**
     * A radio channel: the preset, boxed, then what it is tuned to.
     *
     * A pilot reaching for a preset is looking for the number, not the megahertz, and on a board the two used to
     * run together as "15 345.950". The preset now sits in its own box, so the eye finds it without reading.
     */
    @Composable
    fun RowScope.Channel(ch: Int?, freq: String?) {
        if (ch != null) {
            Text(
                "C" + ch,
                Modifier.clip(RoundedCornerShape(3.dp)).background(Hud.Amber.copy(alpha = 0.20f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                color = Hud.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(freq.orEmpty(), color = Hud.Text, fontSize = 12.sp, maxLines = 1)
    }

    /**
     * A bearing and a range, told apart: the bearing in its own ink with a degree sign, the range after it.
     *
     * BRAA and bullseye are the same three digits and a number, and on a board they used to be two identical
     * columns a pilot had to read the heading of to tell apart. Giving each its own colour means a glance is
     * enough.
     */
    @Composable
    fun RowScope.Bearing(text: String, ink: Color) {
        val parts = text.split('/')
        if (parts.size != 2) { Text(text, color = Hud.TextDim, fontSize = 12.sp, maxLines = 1); return }
        Text(parts[0], color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("°", color = ink.copy(alpha = 0.7f), fontSize = 9.sp)
        Spacer(Modifier.width(3.dp))
        Text(parts[1], color = Hud.Text, fontSize = 12.sp, maxLines = 1)
        Text(" nm", color = Hud.TextFaint, fontSize = 8.5.sp)
    }

    @Composable
    fun Cols(cells: List<Pair<String, Float>>, header: Boolean = false, row: Int = -1) {
        // a hairline under every row and between every column: a table on a kneeboard is ruled, and a figure is
        // found by the cell it sits in rather than by reading along the line
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                .background(if (!header && row >= 0 && row % 2 == 1) Hud.Text.copy(alpha = 0.09f) else Color.Transparent)
                .padding(vertical = if (header) 2.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cells.forEachIndexed { i, (text, w) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline))
                Text(
                    text,
                    Modifier.weight(w).padding(horizontal = 3.dp, vertical = 2.dp),
                    color = if (header) Hud.TextFaint else Hud.Text,
                    fontSize = if (header) 9.sp else 12.sp,
                    fontWeight = when {
                        header -> FontWeight.SemiBold
                        i == 0 && row >= 0 -> FontWeight.Bold
                        else -> FontWeight.Normal
                    },
                    // the first column is the name the eye searches for — it wraps rather than being cut short
                    maxLines = if (i == 0) 2 else 1,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline.copy(alpha = if (header) 0.7f else 1f)))
    }

    /**
     * Something that must not be read past: a bingo fuel, a ROE line, a threat that is already up. Boxed and with a
     * rule down its side, so it is found without reading the page.
     */
    @Composable
    fun Callout(title: String, text: String, accent: Color = Hud.Amber) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp)
                .background(accent.copy(alpha = 0.10f))
                .padding(start = 1.dp),
        ) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(accent))
            Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                Text(title.uppercase(), style = LocalExtra.current.overline, color = accent)
                Text(text, color = Hud.Text, fontSize = 12.sp, lineHeight = 15.sp)
            }
        }
    }

    /**
     * Short facts side by side — frequencies, channels, TACANs. Two columns of pairs fit where one column of lines
     * would have run onto a second page, and nothing here is long enough to need the width.
     */
    @Composable
    fun Grid(pairs: List<Pair<String, String>>, columns: Int = 2) {
        pairs.chunked(columns).forEachIndexed { r, chunk ->
            Row(
                Modifier.fillMaxWidth()
                    .background(if (r % 2 == 1) Hud.Text.copy(alpha = 0.055f) else Color.Transparent)
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                chunk.forEach { (k, v) ->
                    Row(Modifier.weight(1f).padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(k, Modifier.weight(1f), color = Hud.TextDim, fontSize = 11.sp, maxLines = 1)
                        Text(v, style = LocalExtra.current.monoSmall, color = Hud.Text, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    /**
     * A ruled table: a box around it, a hairline between every cell, and a header row that is part of the box.
     *
     * This is what a kneeboard looks like and what the pilot's eye is trained on — a figure sits in a cell of its
     * own, so it can be found by position rather than by reading the line. [weights] gives the columns their share
     * of the width; [header] is optional, and a cell that is blank still holds its place.
     */
    @Composable
    fun Table(
        weights: List<Float>,
        rows: List<List<String>>,
        header: List<String>? = null,
        labels: Set<Int> = emptySet(),
    ) {
        if (rows.isEmpty() && header == null) return
        val rule = Hud.Outline
        Column(
            Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 5.dp)
                .border(1.dp, rule, RoundedCornerShape(3.dp)),
        ) {
            @Composable
            fun line(cells: List<String>, head: Boolean, band: Boolean) {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                        .background(if (band) Hud.Text.copy(alpha = 0.05f) else Color.Transparent),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // a row with fewer cells than the table has columns spans the rest with its last cell, so a
                    // long value takes the width of the line instead of leaving empty boxes beside it
                    val spread = weights.mapIndexed { i, w ->
                        if (i == cells.size - 1) weights.drop(i).sum() else w
                    }.take(maxOf(cells.size, 1))
                    spread.forEachIndexed { i, w ->
                        if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(rule))
                        val label = head || i in labels
                        Text(
                            cells.getOrElse(i) { "" },
                            Modifier.weight(w).padding(horizontal = 5.dp, vertical = 3.dp),
                            color = if (label) Hud.TextDim else Hud.Text,
                            fontSize = if (head) 10.sp else if (label) 11.sp else 12.sp,
                            fontWeight = if (label) FontWeight.Normal else FontWeight.Bold,
                            letterSpacing = if (head) 0.6.sp else 0.sp,
                            maxLines = 2,
                        )
                    }
                }
            }
            header?.let {
                line(it.map { c -> c.uppercase() }, head = true, band = false)
                Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
            }
            rows.forEachIndexed { r, cells ->
                if (r > 0 || header != null) Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
                line(cells, head = false, band = r % 2 == 1)
            }
        }
    }

    /** Facts two to a line, each in its own cell: the densest way to print a dozen figures a pilot glances at. */
    @Composable
    fun Facts(pairs: List<Pair<String, String>>) {
        if (pairs.isEmpty()) return
        // Two facts to a line where they fit, one where the value is long: a figure broken across two lines inside
        // a cell is the one thing worse than a half-empty row, and a board is read in a glance.
        val rows = mutableListOf<List<String>>()
        var held: Pair<String, String>? = null
        fun long(p: Pair<String, String>) = p.first.length + p.second.length > 26
        pairs.forEach { p ->
            when {
                long(p) -> {
                    held?.let { rows += listOf(it.first, it.second); held = null }
                    rows += listOf(p.first, p.second)
                }
                held == null -> held = p
                else -> {
                    rows += listOf(held!!.first, held!!.second, p.first, p.second)
                    held = null
                }
            }
        }
        held?.let { rows += listOf(it.first, it.second) }
        Table(listOf(1f, 1.3f, 1f, 1.3f), rows, labels = setOf(0, 2))
    }

    @Composable
    fun Para(text: String) {
        Text(text, color = Hud.Text, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 3.dp))
    }

    /** A note in the margin: what this page is, or what to do about it. Never mistaken for the briefing itself. */
    @Composable
    fun Note(text: String) {
        Text(text, color = Hud.TextFaint, fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 3.dp))
    }

    @Composable
    fun Line(left: String, right: String, bold: Boolean = false) {
        Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(left, Modifier.weight(1f), color = Hud.Text, fontSize = 12.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 2)
            if (right.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(right, style = LocalExtra.current.monoSmall, color = Hud.TextDim, maxLines = 1)
            }
        }
    }

    @Composable
    fun Rows(pairs: List<Pair<String, String>>) {
        pairs.forEach { (k, v) -> Line(k, v) }
    }
}

/**
 * The pages html_brief exported, each one drawn as it was made.
 *
 * Nothing is re-typeset: this is the tool's own kneeboard, rendered on the PC and shown here, which is the point of
 * having it. A board with no export behind it says so, and a board whose briefing has moved on says that instead.
 */
@Composable
private fun exportedPages(): List<BoardPage> {
    val info by MissionLink.info.collectAsState()
    val kb = info?.kneeboard
    if (kb == null || !kb.available) return listOf(BoardPage("HTML Briefing") {
        BoardNotice(
            "No HTML Briefing kneeboard",
            kb?.message ?: "This board shows the pages UOAF's HTML Briefing tool exports. Run it on the BMS PC and export, " +
                "or give this board something else to show — nothing else depends on that tool.",
        )
    })
    return (0 until kb.pages).map { i ->
        BoardPage("Page ${i + 1}") { ExportedPage(i, kb.exported, kb.stale && i == 0) }
    }
}

/** [BoardKind.COCKPIT]: one board page per half of the cockpit's kneeboard pages that is not BMS's own. */
@Composable
private fun cockpitPages(): List<BoardPage> {
    com.bmscompanion.app.ui.screens.mission.PollCockpitKneeboards()
    val c = com.bmscompanion.app.ui.screens.mission.CockpitKneeboards
    val st = c.state
    val halves = com.bmscompanion.app.data.mission.KbCockpit.halves(st, skipOriginal = true)
    if (halves.isEmpty()) return listOf(BoardPage("Cockpit kneeboard") {
        BoardNotice(
            "No kneeboard pages of this mission yet",
            c.error ?: if (!c.loaded) "Reading the page files on the PC…"
            else "Every page file is BMS's own. Print pages with Upd Kneeboard (the Planner, or Plan › Kneeboards), or press PRINT in BMS for the briefing pages.",
        )
    })
    return halves.map { (n, side) ->
        val slot = st!!.pages.first { it.n == n }
        BoardPage("Page $n " + if (side == 'L') "left" else "right") {
            CockpitHalfPage(com.bmscompanion.app.data.mission.KbCockpit.picturePath(slot, side, 1024, st.aircraft ?: com.bmscompanion.app.data.mission.KbAircraft.F16))
        }
    }
}

@Composable
private fun CockpitHalfPage(path: String) {
    val bmp by produceState<android.graphics.Bitmap?>(null, path) {
        value = MissionLink.fetchBytes(path, timeoutMs = 20_000)?.let { Repo.decodeBitmap(it) }
    }
    Box(Modifier.fillMaxSize().padding(PLATE_MARGIN)) {
        val b = bmp
        if (b != null) com.bmscompanion.app.ui.screens.ZoomableBitmap(b, Modifier.fillMaxSize(), background = remember(b) { com.bmscompanion.app.ui.screens.mission.paperOf(b) })
        else BoardNotice("Kneeboard page", "Fetching it from the PC…")
    }
}

@Composable
private fun ExportedPage(index: Int, exported: Long, warn: Boolean) {
    val bmp by produceState<android.graphics.Bitmap?>(null, index, exported) {
        value = com.bmscompanion.app.data.mission.MissionLink
            .fetchBytes(com.bmscompanion.app.ui.screens.mission.kneeboardPagePath(index, 1600), timeoutMs = 20_000)
            ?.let { Repo.decodeBitmap(it) }
    }
    Box(Modifier.fillMaxSize().padding(PLATE_MARGIN)) {
        val b = bmp
        if (b != null) {
            com.bmscompanion.app.ui.screens.ZoomableBitmap(b, Modifier.fillMaxSize(), background = androidx.compose.ui.graphics.Color.White)
        } else {
            BoardNotice("Page ${index + 1}", "Fetching it from the PC…")
        }
        if (warn) Text(
            "The briefing has been printed again since this was exported",
            Modifier.align(Alignment.BottomCenter).padding(6.dp),
            color = Hud.Red, fontSize = 11.sp,
        )
    }
}

/**
 * The bubble that appears when a page is turned, and fades.
 *
 * Modelled on the little panel a tablet shows for the volume: it says what just happened, over the page rather
 * than beside it, and it is gone before it becomes furniture. In a headset it is the only confirmation a pilot
 * gets that the button they pressed did what they wanted, so it is large enough to read in a glance and dim
 * enough not to be read twice.
 */
@Composable
private fun BoxScope.PageBubble(text: String?) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(text) { shown.animateTo(if (text == null) 0f else 1f, tween(if (text == null) 450 else 160)) }
    var fading by remember { mutableStateOf<String?>(null) }
    if (text != null && text != fading) fading = text
    val label = text ?: fading ?: return
    if (shown.value <= 0.01f) return
    Box(
        Modifier.align(Alignment.TopCenter).padding(top = 10.dp).graphicsLayer { alpha = shown.value }
            .clip(RoundedCornerShape(50))
            .background(Hud.Bg.copy(alpha = 0.72f))
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(label, color = Hud.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}


/** When there is nothing to print yet, the board says why rather than showing an empty sheet. */
@Composable
private fun BoardNotice(title: String, text: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Hud.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(text, color = Hud.TextDim, fontSize = 13.sp)
    }
}

