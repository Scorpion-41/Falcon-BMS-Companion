package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.bandRow
import com.bmscompanion.app.ui.theme.hudPlate
import com.bmscompanion.app.ui.components.markRow
import com.bmscompanion.app.ui.components.quietAccent
import com.bmscompanion.app.ui.components.quietKey
import com.bmscompanion.app.ui.theme.hudRound
import com.bmscompanion.app.ui.screens.goSetup
import com.bmscompanion.app.ui.components.drawDashedLine
import com.bmscompanion.app.ui.components.AttackInks
import com.bmscompanion.app.ui.components.drawAttackModel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import com.bmscompanion.app.ui.components.MapLook
import com.bmscompanion.app.ui.theme.inMapInks
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Airport
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.Contact
import com.bmscompanion.app.data.mission.HostileContacts
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.Kneeboard
import com.bmscompanion.app.ui.KneeboardActionsSlot
import com.bmscompanion.app.ui.KneeboardButton
import com.bmscompanion.app.ui.components.MapLookMenuItems
import com.bmscompanion.app.ui.components.HudChip
import com.bmscompanion.app.ui.components.OwnJetLook
import com.bmscompanion.app.ui.components.drawOwnJet
import com.bmscompanion.app.ui.components.MapProjection
import com.bmscompanion.app.ui.components.MapState
import com.bmscompanion.app.ui.components.Tag
import com.bmscompanion.app.ui.components.TheaterMap
import com.bmscompanion.app.ui.components.isWide
import com.bmscompanion.app.ui.components.safeText
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink
import com.bmscompanion.app.ui.theme.LocalExtra
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

sealed interface MapSel {
    data class Ctc(val id: String) : MapSel
    data class Stp(val n: Int) : MapSel
    data class Field(val id: Int) : MapSel
    data class Ppt(val index: Int) : MapSel
    data class Pt(val x: Double, val y: Double) : MapSel
}

/** A steerpoint this close to an airfield (nm) is on it: the take-off, landing and alternate points. */
internal const val FIELD_STPT_NM = 1.5

/** How far the Attack chip zooms: an attack's cues, a few miles either side of the target, across the map. */
private const val ATTACK_ZOOM = 110f

// An attack's cues are drawn by the one attack drawing (ui/components/AttackDraw.kt), in its own inks.

object MapLayers {
    // every layer follows another device's change too (MissionSync, PrefWatch)
    private fun pref(key: String, def: Int = 1) = com.bmscompanion.app.data.mission.prefState(key) { Repo.getInt(key, def) == 1 }
    var follow by pref("m_follow")
    var route by pref("m_route")
    /**
     * Air defences, under one switch: the mission's threats ([com.bmscompanion.app.data.mission.MissionGround]: the
     * sites the briefing named, else the spotted ones along the route) with the reach of each system, the rings of
     * the pre-planned threats entered in the DTC, and the live ones of the Tacview feed that are one of those. Nothing
     * else: a site the side has not spotted is never on the map, and there is no switch that would put it there.
     */
    var sams by com.bmscompanion.app.data.mission.prefState("m_sams", "m_threats") { Repo.getInt("m_sams", 1) == 1 && Repo.getInt("m_threats", 1) == 1 }
    /** Friendly, neutral and the rest of your own flight. Independent of [hostiles]. */
    var traffic by pref("m_traffic")
    /** The other side, counted by [com.bmscompanion.app.data.mission.Contact.hostile]. Independent of [traffic]. */
    var hostiles by pref("m_hostiles")
    var labels by pref("m_labels")
    /**
     * Every other airfield of the theater. Off by default: the flight's own — where it takes off, lands and its
     * alternate — are always drawn, and the rest only crowded the map (a key of its own, so the old "m_fields",
     * which was on for everyone, does not turn them all back on).
     */
    var fields by pref("m_allfields", 0)
    /** The tanker and AWACS tracks the campaign planned, and the stations the briefing describes in words. */
    var support by pref("m_support")
    /** The attack the plan sent from the Planner carries: VRP or VIP, pull-up point, offsets, the run-in. */
    var attack by pref("m_attack")
    /** The cartridge's lines (LINES STPT 31-54, four groups of six), dashed like the HSD draws them. */
    var lines by pref("m_lines")
    /**
     * Everything a plan puts on the map, at once: its points, PPTs and lines and its attack (Planner mode's populated
     * flight, or a plan an older device still has the PC lay over the briefing). Off, the map is what it would be
     * without it.
     */
    var plan by pref("m_plan")
    /** Your own jet's symbol on the map (Follow still follows it when hidden). */
    var ownship by pref("m_ownship")
    /** The OWNSHIP figures beside the map (or the strip under it on a phone). */
    var ownInfo by pref("m_owninfo")
    /** Where the sun stands from your jet, in 3D (Falcon BMS 4.38.2 publishes its azimuth and elevation). */
    var sun by pref("m_sun")
    fun save() {
        Repo.putInt("m_ownship", if (ownship) 1 else 0); Repo.putInt("m_owninfo", if (ownInfo) 1 else 0); Repo.putInt("m_sun", if (sun) 1 else 0)
        Repo.putInt("m_follow", if (follow) 1 else 0); Repo.putInt("m_route", if (route) 1 else 0)
        Repo.putInt("m_traffic", if (traffic) 1 else 0); Repo.putInt("m_hostiles", if (hostiles) 1 else 0); Repo.putInt("m_labels", if (labels) 1 else 0)
        Repo.putInt("m_allfields", if (fields) 1 else 0)
        // one key for both, and the old one kept in step so an older version reads it the same way
        Repo.putInt("m_sams", if (sams) 1 else 0); Repo.putInt("m_threats", if (sams) 1 else 0)
        Repo.putInt("m_support", if (support) 1 else 0)
        Repo.putInt("m_attack", if (attack) 1 else 0)
        Repo.putInt("m_lines", if (lines) 1 else 0); Repo.putInt("m_plan", if (plan) 1 else 0)
    }
}

// Symbol colours. On a board they come from the skin instead, so a printed page is drawn in printed inks
// rather than in the HUD's cyan and red.
val Friendly: Color get() = if (Hud.paperInks) Hud.Blue else if (Hud.lightGround) Hud.Cyan else Color(0xFF56C8F5)
val Hostile: Color get() = if (Hud.paperInks) Hud.Red else if (Hud.lightGround) Hud.Red else Color(0xFFFF5A5F)
val Neutral: Color get() = if (Hud.paperInks) Hud.Amber else if (Hud.lightGround) Hud.Amber else Color(0xFFFFD27A)

/**
 * What a symbol is outlined with so that it holds on whatever is underneath: dark behind a bright symbol on relief or
 * satellite, white behind a dark one on the chart.
 */
val MapHalo: Color get() = if (Hud.lightGround) Color.White.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.6f)

/**
 * Your own flight. Lime rather than the tanker's mint, and well away from your own amber, so the three read apart at
 * a glance: you, the jets flying on your wing, and everyone else on your side.
 */
val Wingman: Color get() = if (Hud.paperInks) Hud.Green else if (Hud.lightGround) Color(0xFF3F7A00) else Color(0xFFB4F04A)

fun contactColor(c: Contact) = when {
    c.own -> Hud.Amber
    c.wingman -> Wingman
    supportColor(c) != null -> supportColor(c)!!
    c.friendly -> Friendly
    c.neutral || c.coalition.isNullOrBlank() -> Neutral
    else -> Hostile
}

/** Ejected crew in a parachute or on the ground. Older bridges sent them as "air" named "Ejected Crew". */
fun Contact.isCrew() = kind == "crew" || name?.contains("Ejected", ignoreCase = true) == true

/** Everything the live map and its side panels draw, derived once per update of the bridge data. */
class MapData(
    val stpts: List<Stpt>,
    val route: List<Stpt>,
    val ppts: List<Threat>,
    val marks: List<com.bmscompanion.app.data.mission.NavPoint>,
    val live: com.bmscompanion.app.data.mission.Live?,
    val own: Pair<Double, Double>?,
    val ownPos: Pair<Double, Double>?,
    val ownHdg: Double,
    val ctcs: List<Contact>,
    val sams: List<SamSite>,
    val stations: List<SupportStation>,
    val tracks: List<com.bmscompanion.app.data.mission.SupportTrack>,
    val bull: Pair<Double, Double>?,
    val depField: Airport?,
    val arrField: Airport?,
    val altField: Airport?,
    val contactsConnected: Boolean?,
    // 1.3.8: the merged mission (PlanMerge) the rest was drawn from, its lines and its attack
    val merged: com.bmscompanion.app.data.mission.MergedMission = com.bmscompanion.app.data.mission.MergedMission(),
    val lines: List<List<com.bmscompanion.app.data.mission.MergedPoint>> = emptyList(),
    val attack: com.bmscompanion.app.data.mission.AttackOverlay? = null,
    /** [bull] is the save header's bullseye (before 3D), not the live one */
    val bullFromSave: Boolean = false,
    /** a plan is applied, whether or not the Plan layer shows it (the chip is offered while it is) */
    val planAvailable: Boolean = false,
    /** the mission's threat picture ([MissionData.ground]) */
    val ground: com.bmscompanion.app.data.mission.MissionGround? = null,
    /** its air defences and ships, each with its reach, drawn by [drawMissionSites] */
    val groundSites: List<com.bmscompanion.app.data.mission.MissionPicture.Site> = emptyList(),
    /** the route the flight plan joins (feet), for whether a site is named */
    val routeFt: List<Pair<Double, Double>> = emptyList(),
)

/** What of [MapData] changes only with the mission (not with every live tick): worked out once per mission change. */
private class MapBase(
    val merged: com.bmscompanion.app.data.mission.MergedMission,
    val stpts: List<Stpt>,
    val route: List<Stpt>,
    val routeFt: List<Pair<Double, Double>>,
    val ppts: List<Threat>,
    val tracks: List<com.bmscompanion.app.data.mission.SupportTrack>,
    val stations: List<SupportStation>,
    val groundSites: List<com.bmscompanion.app.data.mission.MissionPicture.Site>,
    /** the sites a live air defence must be one of to be drawn: the mission's and the PPTs */
    val known: List<com.bmscompanion.app.data.mission.CampSite>,
)

/** Which of the two roles a briefing station is, in the words the campaign uses. */
private fun role(st: SupportStation) = if (st.role.contains("tanker", true)) "Tanker" else "AWACS"

@Composable
fun rememberMapData(env: MissionEnv): MapData {
    val live by MissionLink.live.collectAsState()
    val contacts by MissionLink.contacts.collectAsState()
    val mission by MissionLink.mission.collectAsState()
    // the threat reference is read once and kept: it is what gives an air defence its ring
    val reference by androidx.compose.runtime.produceState(emptyList<com.bmscompanion.app.data.Threat>()) {
        value = com.bmscompanion.app.data.Repo.threats()
    }
    // the theater's towns, so "20 nm northeast of Larissa" can be turned back into a place
    val geo by androidx.compose.runtime.produceState<com.bmscompanion.app.data.GeoLayers?>(null, env.theater?.mapId) {
        value = env.theater?.mapId?.let { com.bmscompanion.app.data.Repo.geo(it) }
    }
    val showPlan = MapLayers.plan
    // The merge reads only the jet's steerpoints from the live data, so it is worked out again when those change and
    // when the mission does — not on each of the four live ticks a second, which made every frame of a pan wait on it.
    val nav = live?.navPoints
    val base = remember(nav, mission, env.set, reference, geo, showPlan) {
        // the Plan chip off is the map without the plan: the same merge, with nothing sent
        val merged = com.bmscompanion.app.data.mission.PlanMerge.merge(if (showPlan) mission else mission?.copy(plan = null), live)
        val stpts = steerpoints(merged)
        val route = stpts.filter { it.hasPos }
        // the campaign's tanker and AWACS tracks; with no printed briefing, those of the save flight the Planner sent
        val tracks = plannedTracks(mission?.tracks.orEmpty(), merged)
        val ppts = preplannedPoints(merged)
        val groundSites = missionSites(mission?.ground, reference)
        MapBase(
            merged = merged, stpts = stpts, route = route,
            routeFt = route.filter { it.onRoute }.map { it.x!! to it.y!! },
            ppts = ppts, tracks = tracks,
            // the same stations as the Support card: your tanker on the merged route's Refuel steerpoint (the plan's,
            // the cartridge's, BMS's believed route or the save's flight), the others where the briefing says
            stations = plannedStations(merged, env.set, geo, tracks),
            groundSites = groundSites,
            known = groundSites.map { com.bmscompanion.app.data.mission.CampSite(system = it.system, x = it.x, y = it.y, spotted = true) } +
                ppts.filter { !it.marker }.map { com.bmscompanion.app.data.mission.CampSite(system = it.name, x = it.x, y = it.y, spotted = true) },
        )
    }
    // the feed's air defences: only those that are one of the mission's known sites (the PC sends no others either)
    val sams = remember(contacts, base, reference) {
        val all = contacts?.contacts.orEmpty().filter { it.kind == "sam" && it.hostile }
        val known = all.filter { c -> com.bmscompanion.app.data.mission.MissionPicture.knownSite(c.name, c.x, c.y, base.known) }.map { it.id }.toSet()
        if (known.isEmpty()) emptyList() else samSites(all.filter { it.id in known }, reference)
    }
    return remember(live, contacts, base, sams, mission) {
        val merged = base.merged
        val own = ownship(live)
        val ctcs = contacts?.contacts.orEmpty()
        val ownContact = ctcs.firstOrNull { it.own }
        val bases = if (merged.briefing != null) airbases(live, merged, ctcs) else airbases(live, mission?.briefing, ctcs)
        val liveBull = bullseye(live, ctcs)
        // the save's own bullseye stands in before 3D only; in 3D the jet's is the one
        val saveBull = if (liveBull == null && !merged.inJet) merged.saveBullseye
            ?: mission?.ground?.let { g -> if (g.bullseyeX != null && g.bullseyeY != null) g.bullseyeX to g.bullseyeY else null } else null
        MapData(
            stpts = base.stpts,
            route = base.route,
            ppts = base.ppts,
            marks = markpoints(live),
            live = live,
            own = own,
            ownPos = own ?: ownContact?.let { it.x to it.y },
            ownHdg = if (own != null) live!!.hdgTrue else ownContact?.hdg ?: 0.0,
            ctcs = ctcs,
            sams = sams,
            stations = base.stations,
            tracks = base.tracks,
            bull = liveBull ?: saveBull,
            depField = bases.departureIn(env.set),
            arrField = bases.arrivalIn(env.set),
            altField = bases.alternateIn(env.set),
            contactsConnected = contacts?.connected,
            merged = merged,
            lines = merged.lines,
            attack = merged.attack,
            bullFromSave = saveBull != null,
            planAvailable = mission?.plan?.applied == true,
            ground = mission?.ground,
            groundSites = base.groundSites,
            routeFt = base.routeFt,
        )
    }
}

@Composable
fun MissionMapPane(env: MissionEnv, state: MapState, sel: MapSel?, onSel: (MapSel?) -> Unit, onOpenTab: (MissionTab) -> Unit) {
    if (env.theater == null) {
        PaneEmpty("No theater yet", "Connect to the BMS PC to load the mission theater.", "Setup") { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.CONNECTION) }
        return
    }
    val d = rememberMapData(env)
    // on a kneeboard the map is the whole board, so its options move into a ⋯ next to the sections button
    if (Kneeboard.on) KneeboardActionsSlot(Unit) { MapOptionsButton() }
    // A tapped airfield opens its own card straight away (MissionFieldCard), floating over the map: at the map's foot
    // on the left on a tablet or the PC, clear of the zoom buttons and the layer chips; a sheet over the foot of the
    // map on a phone. Everything else keeps its selection card (the side column, or the phone's card).
    val field = (sel as? MapSel.Field)?.let { f -> env.set?.airports?.firstOrNull { it.id == f.id } }
    if (isWide()) {
        // the flight's details at the right (the ownship box, the picture, the steerpoints): folded to a handle in the
        // map's top right corner until opened, as the layers bar at the left (each device's own, m_side_open). Folded,
        // the map has the whole page: the flight's figures are the phone's strip and a tapped point's card floats
        var sideOpen by remember { mutableStateOf(runCatching { Repo.getInt("m_side_open", 0) == 1 }.getOrDefault(false)) }
        val toggleSide = { sideOpen = !sideOpen; runCatching { Repo.putInt("m_side_open", if (sideOpen) 1 else 0) }; Unit }
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                LiveMap(env, d, state, sel, onSel, Modifier.fillMaxSize(), flightStrip = !sideOpen)
                if (!sideOpen) {
                    BarHandle(Icons.Default.Route, "Flight details", "Show the flight's details", Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 8.dp), right = true, onOpen = toggleSide)
                    if (sel != null && field == null) SelectionCard(
                        env, sel, d, Modifier.align(Alignment.BottomEnd).padding(start = 10.dp, end = 72.dp, bottom = 10.dp).widthIn(max = 400.dp).fillMaxWidth(),
                    ) { onSel(null) }
                }
                if (field != null) MissionFieldCard(
                    env, field, d,
                    Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 72.dp, top = 56.dp, bottom = 10.dp).widthIn(max = 470.dp).fillMaxWidth().fieldCardProbe(),
                    onPick = onSel,
                ) { onSel(null) }
            }
            if (sideOpen) {
                Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline.copy(alpha = 0.5f)))
                Column(Modifier.width(400.dp).fillMaxHeight()) {
                    BarHeader(Icons.Default.Route, "Flight details", "Hide the flight's details", right = true, onFold = toggleSide)
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (sel != null && field == null) SelectionCard(env, sel, d, Modifier.fillMaxWidth()) { onSel(null) }
                        if (MapLayers.ownInfo) FlightTiles(d.live, d.bull, compact = true)
                        // the Map tab drops the card while hostile contacts are off (the Dashboard's keeps its note)
                        if (rememberHostilesOn()) PictureCard(d.ctcs, d.ownPos, d.ownHdg, d.bull, onPick = { onSel(MapSel.Ctc(it.id)) })
                        SteerpointList(d.stpts, d.ownPos, d.bull, selected = (sel as? MapSel.Stp)?.n) { s -> onSel(MapSel.Stp(s.n)); state.flyTo(s.x!!, s.y!!, maxOf(state.scale, 4f)); MapLayers.follow = false }
                    }
                }
            }
        }
    } else {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            LiveMap(env, d, state, sel, onSel, Modifier.fillMaxSize(), flightStrip = true)
            if (field != null) MissionFieldCard(
                env, field, d,
                Modifier.align(Alignment.BottomCenter).padding(8.dp).widthIn(max = 560.dp).fillMaxWidth()
                    .heightIn(max = maxHeight * 0.62f).fieldCardProbe(),
                onPick = onSel,
            ) { onSel(null) }
            else if (sel != null) SelectionCard(env, sel, d, Modifier.align(Alignment.BottomCenter).padding(start = 10.dp, end = 64.dp, bottom = 10.dp).widthIn(max = 520.dp).fillMaxWidth()) { onSel(null) }
        }
    }
}

/**
 * The live theater map with its layer chips, recenter button and selection highlight. Used full-screen by the Map tab
 * and as a card on the Dashboard ([compactControls] folds the layer chips behind one button).
 */
@Composable
fun LiveMap(
    env: MissionEnv,
    d: MapData,
    state: MapState,
    sel: MapSel?,
    onSel: (MapSel?) -> Unit,
    modifier: Modifier,
    flightStrip: Boolean,
    compactControls: Boolean = false,
    /** A VR board has no pointer, so it gets the chart and none of the controls. */
    bare: Boolean = false,
    /** Keep the theater covering the frame at every zoom — what a dashboard card wants, not a full page. */
    fillBox: Boolean = false,
) {
    val th = env.theater ?: return
    // the attack is the one Populate from Planner took (Planner mode) or the cartridge's own (BMS briefing mode, 1.3.8:
    // PlanMerge.cartridgeAttack), and only on a map of the theater it was planned in: sim feet from one theater are a
    // place in every other. Every copy of the map — a board's too — reads it from the mission.
    val planAttack = d.attack?.takeIf { it.theater.isEmpty() || it.theater.equals(th.id, ignoreCase = true) }
    val link by MissionLink.state.collectAsState()
    // measuring labels is the most expensive part of a redraw: cache layouts across the 4 Hz updates
    // the same table the Tankers & AWACS page builds: it carries the channel and which one is yours
    val support = rememberSupportAssets(env)
    val tm = rememberTextMeasurer(cacheSize = 256)
    val density = LocalDensity.current
    val hitPx = with(density) { 30.dp.toPx() }
    // where each of the flight's fields was named in the last frame, so a tap on "HOME RKSO" opens the field
    val fieldLabels = remember { HashMap<Int, androidx.compose.ui.geometry.Rect>() }
    // the left bar of layers and options: open or folded, kept per device (the Dashboard's small map starts folded)
    // (open on a tablet or a PC until folded; folded on a phone, whose map it would half cover, until opened)
    val roomy = com.bmscompanion.app.ui.components.isMedium()
    var barOpen by remember { mutableStateOf(!compactControls && runCatching { Repo.getInt("m_bar_open", if (roomy) 1 else 0) == 1 }.getOrDefault(roomy)) }
    // Two independent switches, not one nested in the other: Traffic is your own side, Hostiles is theirs. A pilot who
    // turns Hostiles off wants the enemy off the map and his own flight left on it, and one who turns Traffic off wants
    // the reverse. Nesting them let Traffic quietly govern both, so switching Traffic on brought the enemy back with it.
    // The switch is a second filter: hostile contacts reach a device at all only while the PC's setting is on
    // (HostileContacts, off by default), and the chip is not offered otherwise.
    val hostilesOn = rememberHostilesOn()
    val showHostiles = hostilesOn && MapLayers.hostiles
    val showTraffic = MapLayers.traffic
    val visibleContacts = remember(d.ctcs, showHostiles, showTraffic) {
        d.ctcs.filter { c ->
            c.kind != "bullseye" && c.kind != "sam" && !c.own &&
                if (c.hostile) showHostiles else showTraffic
        }
    }
    // the theater's airfields that are drawn, each with its runways, worked out once per theater rather than on every
    // frame of a pan (a theater has hundreds, and each frame built a list for each)
    val fieldRunways = remember(env.set) {
        env.set?.airports.orEmpty().map { Triple(it, airfieldRunways(it), mapsAirfield(it)) }
    }

    // First view: the route (or ownship) instead of the whole theater.
    // and again after a new mission or a switch of mode (MissionEpoch): the new route, not the last one's
    val epoch = MissionEpoch.n
    var framed by remember(th.id, epoch) { mutableStateOf(MissionEpoch.framed(state, state.initialized)) }
    LaunchedEffect(th.id, epoch, d.route.isNotEmpty(), d.ownPos != null) {
        if (framed) return@LaunchedEffect
        val target = d.ownPos ?: (d.route.firstOrNull { it.onRoute } ?: d.route.firstOrNull())?.let { it.x!! to it.y!! } ?: return@LaunchedEffect
        state.flyTo(target.first, target.second, 3.5f)
        framed = true
        MissionEpoch.markFramed(state)
    }
    LaunchedEffect(d.live?.t, MapLayers.follow) {
        if (MapLayers.follow && d.own != null) state.flyTo(d.own.first, d.own.second, maxOf(state.scale, 3f))
    }

    val selPos: Pair<Double, Double>? = when (sel) {
        is MapSel.Ctc -> d.ctcs.firstOrNull { it.id == sel.id }?.let { it.x to it.y }
        is MapSel.Stp -> d.stpts.firstOrNull { it.n == sel.n && it.hasPos }?.let { it.x!! to it.y!! }
        is MapSel.Field -> env.set?.airports?.firstOrNull { it.id == sel.id }?.let { it.x to it.y }
        is MapSel.Ppt -> d.ppts.getOrNull(sel.index)?.let { it.x to it.y }
        is MapSel.Pt -> sel.x to sel.y
        null -> null
    }


    Box(modifier) {
        TheaterMap(
            // Close enough to read an attack's cues — a pull-up point two or three miles out, offsets a few thousand
            // feet from the target — which at the old limit were one blob. Past the sharpest tiles the ground only
            // magnifies, but the symbols and lines stay sharp, and they are what is looked at that close.
            th.map, th.sizeFt, Modifier.fillMaxSize(), state, maxScale = ATTACK_ZOOM * 1.6f, fillWidth = false, zoomButtons = !bare,
            fillBox = fillBox,
            onUserGesture = { if (MapLayers.follow) { MapLayers.follow = false; MapLayers.save() } },
            onTap = { x, y, pr ->
                val tap = pr.toScreen(x, y)
                fun dist(px: Double, py: Double) = pr.toScreen(px, py).let { hypot((it.x - tap.x).toDouble(), (it.y - tap.y).toDouble()) }
                val cands = buildList<Pair<MapSel, Double>> {
                    visibleContacts.forEach { add(MapSel.Ctc(it.id) to dist(it.x, it.y)) }
                    // The take-off and landing steerpoints sit on the flight's fields: a tap there is the field (its card
                    // lists those steerpoints, one tap away), so a steerpoint on a field yields to it
                    val ownFields = listOfNotNull(d.depField, d.arrField, d.altField)
                    if (MapLayers.route) d.route.forEach { s ->
                        val onField = ownFields.any { rangeNm(it.x, it.y, s.x!!, s.y!!) < FIELD_STPT_NM }
                        add(MapSel.Stp(s.n) to dist(s.x!!, s.y!!) + if (onField) 14 else 4)
                    }
                    if (MapLayers.sams || MapLayers.support) d.ppts.forEachIndexed { i, p -> if (if (p.marker) MapLayers.support || MapLayers.sams else MapLayers.sams) add(MapSel.Ppt(i) to dist(p.x, p.y) + 6) }
                    if (MapLayers.sams) d.sams.forEach { add(MapSel.Ctc(it.id) to dist(it.x, it.y) + 6) }
                    val flightFields = setOfNotNull(d.depField?.id, d.arrField?.id, d.altField?.id)
                    env.set?.airports?.forEach { if (it.id in flightFields || MapLayers.fields && mapsAirfield(it)) add(MapSel.Field(it.id) to dist(it.x, it.y) + 8) }
                    // the flight's fields by their names too ("HOME RKSO" beside the symbol)
                    fieldLabels.forEach { (id, r) -> if (r.inflate(4f).contains(tap)) add(MapSel.Field(id) to hitPx * 0.5) }
                    // close in, a field is its diagram (whichever field it is): a tap anywhere on it is a tap on the
                    // field — but a steerpoint, a contact or a PPT right under the finger still comes first
                    com.bmscompanion.app.ui.components.AirfieldDiagrams.fieldAt(tap)?.let { at ->
                        env.set?.airports?.minByOrNull { a -> pr.toScreen(a.x, a.y).let { hypot((it.x - at.x).toDouble(), (it.y - at.y).toDouble()) } }
                            ?.takeIf { a -> pr.toScreen(a.x, a.y).let { hypot((it.x - at.x).toDouble(), (it.y - at.y).toDouble()) } < 6.0 }
                            ?.let { a -> add(MapSel.Field(a.id) to minOf(dist(a.x, a.y) + 8, hitPx * 0.6)) }
                    }
                }
                val best = cands.minByOrNull { it.second }
                onSel(
                    if (best != null && best.second < hitPx * 1.6) best.first
                    // with an airfield's card up, a tap on nothing in particular closes it (a second one marks a point)
                    else if (sel is MapSel.Field) null
                    else MapSel.Pt(x, y),
                )
            },
        ) { pr -> inMapInks(MapLook.light) {
            // The colours are taken here, inside the pass: remembered once, they kept whatever ink was current when
            // the map first appeared. A label is white with a dark blur behind it on relief, satellite and dark — and
            // the other way about on the chart, where white on white with a black blur was unreadable.
            // Everything here is drawn with the marks every map of the mission shares (MissionMapMarks.kt), so the
            // Planner's Map page draws the same mission the same way; the labels are gathered and placed last, the
            // flight plan's first (MapNames).
            val labelStyle = mapLabelStyle()
            val stptStyle = labelStyle.copy(color = Hud.Amber)
            val placed = ArrayList<androidx.compose.ui.geometry.Rect>()
            val names = MapNames()
            fun on(p: Offset) = onMap(p)

            // Airfields, drawn as airfields: a ring with the field's own runways across it, at their real headings.
            // Where you take off and land is solid, the alternate an open ring, and (only with All airfields on) every
            // other field small and faint — three kinds that read apart without a legend. The symbols themselves are drawn last, over everything
            // else on the map: a take-off steerpoint sits on the field it leaves from, aircraft sit on it on the
            // ground, and either of them hid the airfield underneath. A carrier is drawn only when it is the flight's:
            // the theater's list has it where the campaign started it.
            val fieldSymbols = ArrayList<Triple<Offset, List<Offset>, FieldMark>>()
            fieldLabels.clear()
            fieldRunways.forEach { (a, runways, drawn) ->
                val p = pr.toScreen(a.x, a.y)
                if (!on(p)) return@forEach
                val dep = a.id == d.depField?.id
                val arr = a.id == d.arrField?.id
                val alt = a.id == d.altField?.id
                val tag = fieldTag(dep, arr, alt)
                if (tag == null && (!MapLayers.fields || !drawn)) return@forEach
                fieldSymbols += Triple(p, runways, fieldMark(dep, arr, alt))
                if (tag != null) {
                    nameField(a, tag, p, names)
                    // where nameField puts it (the label is laid out once and kept, so measuring it here costs nothing)
                    val size = com.bmscompanion.app.ui.components.MapText.label(this, tm, "$tag ${a.icao ?: a.name}", labelStyle.copy(color = Hud.Green)).layout.size
                    fieldLabels[a.id] = androidx.compose.ui.geometry.Rect(p + Offset(15f, 3f), androidx.compose.ui.geometry.Size(size.width.toFloat(), size.height.toFloat()))
                }
            }

            // Pre-planned threats: a ring for a threat, and for a marker (AWACS, tanker, a friendly — Ppt.ini gives those
            // a tenth of a foot) a small flag with no ring, which is what the HSD shows. What the plan put there and the
            // jet does not have yet is dashed with a hollow centre; what it cleared is faint.
            if (MapLayers.sams) d.ppts.filter { !it.marker }.forEach { t ->
                val c = pr.toScreen(t.x, t.y)
                val r = (t.rangeNm * pr.pxPerNm).toFloat()
                if (!ringOnMap(c, r)) return@forEach
                drawPptRing(c, r, RING_FILL, plan = t.notInJet, fade = if (t.cleared) 0.35f else 1f)
                names.add(NamePrio.PPT, planLabel(t.name, t.fromPlan, t.notInJet, t.cleared), pptLabelAt(c), labelStyle.copy(color = if (t.notInJet) PlanInk else SamRed))
            }
            if (MapLayers.sams || MapLayers.support) d.ppts.filter { it.marker }.forEach { t ->
                val c = pr.toScreen(t.x, t.y)
                if (!on(c)) return@forEach
                val ink = if (t.notInJet) PlanInk else Friendly
                drawPptMarker(c, ink, dashed = t.notInJet, fade = if (t.cleared) 0.4f else 1f)
                if (MapLayers.labels) names.add(NamePrio.PPT, planLabel(t.name, t.fromPlan, t.notInJet, t.cleared), markerLabelAt(c), labelStyle.copy(color = ink))
            }

            // The cartridge's lines, each joined in its own order and never to another, dashed like the HSD draws
            // them. A plan's line the jet does not have yet is drawn thinner in the Planner's colour.
            if (MapLayers.lines) d.lines.forEach { line ->
                val first = line.firstOrNull() ?: return@forEach
                val pts = line.map { pr.toScreen(it.x, it.y) }
                if (pts.none { on(it) }) return@forEach
                val ink = if (first.notInJet) PlanInk else LineInk
                drawCartridgeLine(pts, ink, plan = first.notInJet, fade = if (first.cleared) 0.35f else 1f)
                if (MapLayers.labels) names.add(NamePrio.LINE, planLabel("LINE ${first.line}", first.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN, first.notInJet, first.cleared), lineLabelAt(pts[0]), labelStyle.copy(color = ink))
            }

            // The air defences BMS is streaming, each with the reach of its own system. Drawn under everything
            // that moves: a ring is a place you do not want to be, not a thing to look at.
            if (MapLayers.sams) d.sams.forEach { site ->
                val c = pr.toScreen(site.x, site.y)
                val ink = if (site.friendly) Friendly else SamRed
                if (!drawLiveSam(c, ((site.rangeNm ?: 0.0) * pr.pxPerNm).toFloat(), ink)) return@forEach
                if (MapLayers.labels) names.add(NamePrio.SITE, site.label, c + Offset(9f, 2f), labelStyle.copy(color = ink))
            }

            // The mission's threats (MissionPicture): the sites the briefing names (else the spotted ones along the
            // route), drawn as the Planner's Map page draws them, so every map of the mission looks the same by default
            if (MapLayers.sams) drawMissionSites(pr, d.groundSites, MapLayers.labels, RING_FILL, names, d.routeFt)

            // What the campaign planned for the tankers and the AWACS, when the mission file gave it to us: only the
            // leg they hold on, drawn as the corridor a pilot goes looking for (their transit is not drawn).
            if (MapLayers.support) d.tracks.forEach { t ->
                // the one your flight was given is the one you will actually fly to: drawn as such, with the
                // channel you tune written where you are looking — the channel comes from the support table, which
                // knows the briefing's TACAN and BMS's own allocation
                val legs = t.points.filter { it.station }
                val asset = support.firstOrNull { a -> a.callsign.equals(t.callsign, true) }
                drawSupportTrack(
                    pr,
                    legs.takeIf { it.size >= 2 }?.first()?.let { com.bmscompanion.app.data.wdp.DtcFromMission.Pt(it.x, it.y) },
                    legs.takeIf { it.size >= 2 }?.last()?.let { com.bmscompanion.app.data.wdp.DtcFromMission.Pt(it.x, it.y) },
                    trackInk(t.role), t.yours,
                    if (MapLayers.labels) trackLabel(t.callsign ?: t.role.uppercase(), asset?.let { it.tieOn ?: it.tacan }, t.yours) else null, names,
                )
            }

            // Where the briefing says the tanker and the AWACS will be — on the map from the moment it is printed,
            // and drawn as an area rather than a point, because a station is an orbit and not a parking space.
            // A role the campaign gave us a real track for needs none of this.
            if (MapLayers.support) d.stations.forEach { st ->
                if (d.tracks.any { it.role.equals(role(st), true) }) return@forEach
                drawSupportStation(
                    pr.toScreen(st.x, st.y), (STATION_NM * pr.pxPerNm).toFloat(), trackInk(st.role),
                    if (MapLayers.labels) "${st.role.uppercase()} ${st.callsign} station" else null, names,
                )
            }

            // bullseye (before 3D possibly the save header's own, which says so)
            d.bull?.let { (bx, by) ->
                val c = pr.toScreen(bx, by)
                drawBullseye(c, pr, rings = 5, ringNm = 20)
                if (d.bullFromSave && MapLayers.labels) names.add(NamePrio.BULL, "BULLSEYE (from the save)", c + Offset(12f, 6f), labelStyle.copy(color = Hud.Cyan))
            }

            // Flight plan: the route line joins flight-plan points only — the briefing's rows and the plan's own points.
            // A precision target (the recon bank, action -1) is marked where it is and never joined: joining it drew a
            // leg from the last route point out to the target area.
            val flightPlan = d.route.filter { it.onRoute }
            if (MapLayers.route && flightPlan.size > 1) drawRouteLegs(
                flightPlan.map { s -> LegPt(pr.toScreen(s.x!!, s.y!!), land = s.isLand, refuel = s.isRefuel, alternate = s.isAlternate) },
                Hud.Amber,
            )
            if (MapLayers.route) d.route.forEach { s ->
                val p = pr.toScreen(s.x!!, s.y!!)
                // Plan and jet disagree: the plan's point is drawn hollow and dashed in the Planner's colour, joined by
                // a thin line to where the jet has it (in 3D the jet's is the one shown; before 3D the plan's is, and
                // the line goes to where the jet would load it)
                val other = if (s.otherX != null && s.otherY != null) pr.toScreen(s.otherX, s.otherY) else null
                if (s.notInJet && other != null && (on(p) || on(other))) {
                    drawDashedLine(PlanInk.copy(alpha = 0.8f), p, other, 1.5f, floatArrayOf(5f, 5f))
                    val planAt = if (s.source == com.bmscompanion.app.data.mission.PlanItemSource.JET) other else p
                    drawCircle(MapHalo, 11f, planAt, style = Stroke(4.5f))
                    drawCircle(PlanInk, 10f, planAt, style = Stroke(2.5f, pathEffect = PlanDash))
                }
                if (!on(p)) return@forEach
                val hollowPlan = s.notInJet && s.source != com.bmscompanion.app.data.mission.PlanItemSource.JET
                val ink = if (hollowPlan || !s.isTarget && s.fromPlan) PlanInk else if (s.isTarget) Hostile else Hud.Amber
                drawSteerpoint(p, s.isTarget, ink, hollow = hollowPlan, fade = if (s.cleared) 0.4f else 1f)
                val base = stptText(s.n, s.desc ?: s.targetName?.takeIf { s.isTarget } ?: if (s.planRow) s.title else null, MapLayers.labels, pr)
                val text = if (MapLayers.labels) planLabel(base, s.fromPlan, s.notInJet, s.cleared) else base
                names.add(NamePrio.STPT, text, stptLabelAt(p), if (s.notInJet || s.fromPlan) stptStyle.copy(color = PlanInk) else stptStyle)
            }
            // The attack the plan carries, around its target (drawAttack, the same on a VR board's map)
            if (MapLayers.attack && planAttack != null) drawAttack(planAttack, pr, tm, labelStyle, placed) { on(it) }
            // markpoints and datalink points
            if (MapLayers.route) d.marks.forEach { m ->
                val p = pr.toScreen(m.x, m.y)
                drawRect(Hud.Magenta, p - Offset(6f, 6f), androidx.compose.ui.geometry.Size(12f, 12f), style = Stroke(2.5f))
                names.add(NamePrio.TRAFFIC, "${m.type} ${m.i}", p + Offset(9f, 2f), labelStyle.copy(color = Hud.Magenta))
            }

            // traffic from the Tacview feed
            visibleContacts.forEach { c ->
                val p = pr.toScreen(c.x, c.y)
                if (!on(p)) return@forEach
                val col = contactColor(c)
                drawContact(c, p, col, pr)
                if (MapLayers.labels && c.kind != "missile") {
                    val who = listOfNotNull(supportLabel(c), c.group ?: c.name ?: c.kind).joinToString(" ")
                    names.add(NamePrio.TRAFFIC, "$who ${flightLevel(c.altFt)}", p + Offset(10f, 4f), labelStyle.copy(color = col))
                }
            }

            // the airfields, over everything the map has drawn so far — your own jet and the selection still win,
            // because where you are is the one thing that must never be covered
            fieldSymbols.forEach { (p, runways, mark) -> drawAirfield(p, runways, mark) }

            // the labels, the flight plan's first
            names.place(this, tm, placed)

            // ownship
            if (MapLayers.ownship) d.ownPos?.let { (ox, oy) -> drawOwnship(pr.toScreen(ox, oy), d.ownHdg, pr) }
            // the sun, from the jet toward its true bearing (only in 3D, and only above the horizon)
            if (MapLayers.sun) d.own?.let { (ox, oy) -> d.live?.let { l -> drawSun(pr.toScreen(ox, oy), l.sunAzDeg, l.sunElDeg, tm) } }

            // selection
            selPos?.let { (sx, sy) ->
                val p = pr.toScreen(sx, sy)
                drawSelection(p)
                if (MapLayers.ownship) d.ownPos?.let { (ox, oy) -> drawDashedLine(Hud.Magenta.ink(0.6f), pr.toScreen(ox, oy), p, 2f, floatArrayOf(10f, 8f)) }
            }
        } }

        // The map's layers and options: a bar down the left edge, scrolling where the map is shorter than it, folded to a
        // small Layers tab by its arrow (MapSideBar; open or folded is each device's own, m_bar_open). The full-screen map
        // on a kneeboard has none: MissionMapPane puts the same options behind the ⋯ button.
        val knee = bare || (Kneeboard.on && !compactControls)
        if (!knee) MapSideBar(barOpen, Modifier.align(Alignment.TopStart), onToggle = {
            barOpen = !barOpen
            if (!compactControls) runCatching { Repo.putInt("m_bar_open", if (barOpen) 1 else 0) }
        }) {
            BarSection("Map")
            MapStyleRow()
            BarSection("On the map")
            BarToggle("Route and steerpoints", MapLayers.route) { MapLayers.route = !MapLayers.route; MapLayers.save() }
            BarToggle("SAMs and threat rings", MapLayers.sams) { MapLayers.sams = !MapLayers.sams; MapLayers.save() }
            BarToggle("Tanker and AWACS", MapLayers.support) { MapLayers.support = !MapLayers.support; MapLayers.save() }
            // the cartridge's lines, offered when there are any
            if (d.lines.isNotEmpty() || (MapLayers.plan && d.merged.planApplied && d.merged.lines.isNotEmpty())) BarToggle("Lines", MapLayers.lines) { MapLayers.lines = !MapLayers.lines; MapLayers.save() }
            // everything the plan put on the map, at once — offered while a plan is applied
            if (d.planAvailable) BarToggle("Plan", MapLayers.plan) { MapLayers.plan = !MapLayers.plan; MapLayers.save() }
            // shown once a plan with an attack was sent; turning it on flies the map to it
            planAttack?.let { a ->
                BarToggle("Attack profile", MapLayers.attack) {
                    MapLayers.attack = !MapLayers.attack; MapLayers.save()
                    if (MapLayers.attack) a.target?.let { t -> MapLayers.follow = false; state.flyTo(t.north, t.east, ATTACK_ZOOM) }
                }
            }
            BarToggle("All airfields", MapLayers.fields) { MapLayers.fields = !MapLayers.fields; MapLayers.save() }
            BarToggle("Labels", MapLayers.labels) { MapLayers.labels = !MapLayers.labels; MapLayers.save() }
            if (d.live?.sunAzDeg != null) BarToggle("Sun", MapLayers.sun) { MapLayers.sun = !MapLayers.sun; MapLayers.save() }
            BarSection("Traffic")
            BarToggle("Friendlies", MapLayers.traffic) { MapLayers.traffic = !MapLayers.traffic; MapLayers.save() }
            if (hostilesOn) BarToggle("Hostiles", MapLayers.hostiles) { MapLayers.hostiles = !MapLayers.hostiles; MapLayers.save() }
            BarSection("Your jet")
            BarToggle("Follow", MapLayers.follow) { MapLayers.follow = !MapLayers.follow; MapLayers.save() }
            BarToggle("Show my jet", MapLayers.ownship) { MapLayers.ownship = !MapLayers.ownship; MapLayers.save() }
            // the jet's size, shape and colour on every map of this device (OwnJetSettings.kt)
            if (MapLayers.ownship) JetLookRow()
            BarToggle("Ownship box", MapLayers.ownInfo) { MapLayers.ownInfo = !MapLayers.ownInfo; MapLayers.save() }
            // the bearings printed (ownship box, cards, steerpoint list): magnetic as the jet, or true
            BearingRow()
        }
        // the flight's figures on a phone: beside the bar, or under the folded tab
        if (flightStrip && MapLayers.ownInfo) Box(
            Modifier.align(Alignment.TopStart).padding(start = if (knee) 8.dp else if (barOpen) MAP_BAR_W + 8.dp else 44.dp, top = 8.dp),
        ) { FlightStrip(d.live, d.bull) }
        // The picture is missing whenever BMS is not recording, and a VR board has no pointer to dismiss a corner
        // pill with, so the warning sits in the middle of the map on every copy of it and leaves when data arrives.
        AcmiCenterNotice(Modifier.align(Alignment.Center), onSetup = if (bare) null else ({ env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.BMS, com.bmscompanion.app.ui.screens.SetupAnchor.LIVE_TRAFFIC) }))
        // recenter
        // the map's square key, as + and − above it: the glyph in plain ink, lit (brass glyph and bar) while following
        // set as the third key of the zoom column (TheaterMap puts + and − at end 17, bottom 70; keys 36 dp, 6 apart,
        // or 48 dp, 10 apart, by finger)
        if (!bare) Box(Modifier.align(Alignment.BottomEnd).padding(end = 17.dp, bottom = if (com.bmscompanion.app.data.Platform.touchFirst) 12.dp else 28.dp)) {
            com.bmscompanion.app.ui.components.SquareZoomKey(Icons.Default.MyLocation, "Center", on = MapLayers.follow) {
                val t = d.ownPos ?: (d.route.firstOrNull { it.onRoute } ?: d.route.firstOrNull())?.let { it.x!! to it.y!! }
                if (t != null) state.flyTo(t.first, t.second, maxOf(state.scale, 4f))
                if (d.own != null) { MapLayers.follow = true; MapLayers.save() }
            }
        }
    }
}

/** The width of the Mission map's left bar ([MapSideBar]). */
private val MAP_BAR_W = 196.dp

/**
 * The Mission map's layers and options as a bar down its left edge (every platform): flush with the edge, the map's
 * height, a hairline on its right, its rows in four sections (Map, On the map, Traffic, Your jet) scrolling where the map
 * is shorter. The arrow in its header folds it to a slim handle on the edge, and the handle opens it again. It replaced
 * the chip row across the top, which scrolled sideways and hid half its chips on a phone.
 */
@Composable
private fun MapSideBar(open: Boolean, modifier: Modifier, onToggle: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    // on paper the page behind is cream too, so the bar needs an edge of its own to be a bar at all
    // opaque: through a see-through bar the map's labels ghosted behind the switches
    val bg = if (Hud.onPaper) Hud.Surface else Hud.Bg
    val edge = Hud.Outline.copy(alpha = if (Hud.onPaper) 1f else 0.7f)
    if (!open) {
        BarHandle(Icons.Default.Layers, "Map layers", "Show the map's layers", modifier.padding(start = 6.dp, top = 8.dp), right = false, onOpen = onToggle)
        return
    }
    Column(
        modifier.fillMaxHeight().width(MAP_BAR_W).background(bg)
            .drawBehind { drawLine(edge, Offset(size.width - 0.5f, 0f), Offset(size.width - 0.5f, size.height), 1f) },
    ) {
        BarHeader(Icons.Default.Layers, "Map layers", "Hide the map's layers", right = false, onFold = onToggle)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp), content = content)
    }
}

/** A folded side of the map ([MapSideBar] at the left, the flight's details at the right): a slim tab in its top corner. */
@Composable
private fun BarHandle(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, says: String, modifier: Modifier, right: Boolean, onOpen: () -> Unit) {
    com.bmscompanion.app.ui.theme.Steady { Column(
        modifier.background(if (Hud.onPaper) Hud.Surface else Hud.Bg, BAR_SHAPE).barButton(false) { onOpen() }.padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, name, tint = Hud.TextDim, modifier = Modifier.size(18.dp))
        Icon(if (right) Icons.Default.ChevronLeft else Icons.Default.ChevronRight, says, tint = Hud.Text, modifier = Modifier.size(18.dp))
    } }
}

/** The title line of an open side of the map, with the arrow that folds it. */
@Composable
private fun BarHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, says: String, right: Boolean, onFold: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp).padding(start = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Hud.TextDim, modifier = Modifier.size(16.dp))
        Text(
            title.uppercase(), color = Hud.Text, style = com.bmscompanion.app.ui.theme.LocalExtra.current.legend.copy(fontSize = 13.sp),
            modifier = Modifier.padding(start = 8.dp).weight(1f),
        )
        com.bmscompanion.app.ui.theme.Steady { Box(Modifier.padding(end = 6.dp).size(if (com.bmscompanion.app.data.Platform.touchFirst) 34.dp else 26.dp).barButton(false) { onFold() }, contentAlignment = Alignment.Center) {
            Icon(if (right) Icons.Default.ChevronRight else Icons.Default.ChevronLeft, says, tint = Hud.Text, modifier = Modifier.size(18.dp))
        } }
    }
    HorizontalDivider(color = Hud.Outline.copy(alpha = if (Hud.onPaper) 1f else 0.7f))
}

/** A section's title in the bar. */
@Composable
private fun BarSection(title: String) {
    Text(
        title.uppercase(), color = Hud.LabelFaint, style = com.bmscompanion.app.ui.theme.LocalExtra.current.overline.copy(fontSize = 12.sp),
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 2.dp),
    )
}

/** The height of a row: a finger's on a touch screen (48 dp), a mouse's otherwise. */
private val barRow: androidx.compose.ui.unit.Dp get() = if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 28.dp

/** The bar's keys' corner. */
private val BAR_SHAPE = RoundedCornerShape(3.dp)

/**
 * A key of the bar that opens something (Style, Jet look, the fold): a quiet 1 dp frame on the bar's own ground, a
 * shade lighter under the mouse. [on] is not drawn: no key in the bar is ever tinted (the review, 2.6).
 */
@Composable
private fun Modifier.barButton(@Suppress("UNUSED_PARAMETER") on: Boolean, onClick: () -> Unit): Modifier {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hover by source.collectIsHoveredAsState()
    return this.clip(BAR_SHAPE).background(if (hover) Hud.Surface3 else Color.Transparent)
        .border(1.dp, Hud.OutlineStrong, BAR_SHAPE)
        .hoverable(source)
        .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), onClick = onClick)
}

/**
 * One layer as a toggle (the review, 2.6): a lamp and a label, no frame and no tint. On: a filled lamp in the legend's
 * ink and the label lit; off: a hollow lamp and a dim label. The whole row takes the press, a shade lighter under the
 * mouse, so the map beside it stays the brightest thing.
 */
@Composable
private fun BarToggle(label: String, on: Boolean, onClick: () -> Unit) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hover by source.collectIsHoveredAsState()
    // as LampToggle: olive for on over the light panel, where the legend's ink reads as a dead lamp
    val lamp = if (Hud.screenLight) (if (on) Hud.Green else Hud.TextDim) else if (on) Hud.Text else Hud.TextFaint
    Row(
        Modifier.padding(horizontal = 6.dp).fillMaxWidth().height(barRow).clip(BAR_SHAPE)
            .background(if (hover) Hud.Surface2 else Color.Transparent)
            .hoverable(source)
            .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), role = androidx.compose.ui.semantics.Role.Switch, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(9.dp).clip(RoundedCornerShape(2.dp))
                .background(if (on) lamp else Color.Transparent)
                .border(1.dp, lamp, RoundedCornerShape(2.dp)),
        )
        Text(
            label, color = if (on || hover) Hud.Text else Hud.TextDim, fontSize = 13.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** A choice as a drop-down button: its name over the framed value and a drop-down arrow. */
@Composable
private fun BarValue(label: String, value: String, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp).fillMaxWidth()) {
        Text(label, color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().height(barRow).barButton(false, onClick).padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value, color = Hud.Text, fontSize = 12.5.sp, maxLines = 1, fontWeight = FontWeight.Medium,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Icon(Icons.Default.ArrowDropDown, null, tint = Hud.TextDim, modifier = Modifier.size(20.dp))
        }
    }
}

/** The map's style and landmarks ([MapLookMenuItems]) from one row. */
@Composable
private fun MapStyleRow() {
    var open by remember { mutableStateOf(false) }
    Box {
        BarValue("Style", com.bmscompanion.app.ui.components.MapLook.styleName(com.bmscompanion.app.ui.components.MapLook.style)) { open = !open }
        DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.hudPlate().widthIn(min = 230.dp)) { MapLookMenuItems() }
    }
}

/** Your jet's size, shape and colour ([OwnJetSettings]) from one row. */
@Composable
private fun JetLookRow() {
    var open by remember { mutableStateOf(false) }
    Box {
        BarValue("Jet look", OwnJetLook.labels[OwnJetLook.preset]) { open = !open }
        DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.hudPlate()) {
            OwnJetSettings(Modifier.padding(horizontal = 14.dp, vertical = 6.dp).width(300.dp))
        }
    }
}

/** Bearings, magnetic (as the F-16 shows them) or true ([BearingPrefs]): a two-position switch, MAG | TRUE. */
@Composable
private fun BearingRow() {
    Column(Modifier.padding(horizontal = 8.dp).padding(top = 6.dp, bottom = 2.dp).fillMaxWidth()) {
        Text("Bearings", color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
        com.bmscompanion.app.ui.components.TwoPosition("Mag", "True", second = !BearingPrefs.magnetic) { trueBearing -> BearingPrefs.set(!trueBearing) }
    }
}

/** Everything the map's chip row holds, behind one ⋯ button, for the kneeboard. */
@Composable
private fun MapOptionsButton() {
    var open by remember { mutableStateOf(false) }
    Box {
        KneeboardButton(Icons.Default.MoreHoriz, "Map options") { open = !open }
        // the panel is painted here rather than left to Material: a menu whose background comes from the theme and
        // whose text comes from the skin can end up the same colour as the page it floats over
        DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.hudPlate().widthIn(min = 210.dp)) {
            LayerRow("Follow ownship", MapLayers.follow) { MapLayers.follow = it }
            LayerRow("Route and steerpoints", MapLayers.route) { MapLayers.route = it }
            LayerRow("SAMs and threat rings", MapLayers.sams) { MapLayers.sams = it }
            LayerRow("Tanker and AWACS stations", MapLayers.support) { MapLayers.support = it }
            LayerRow("Attack profile (Planner)", MapLayers.attack) { MapLayers.attack = it }
            LayerRow("Lines (DTC)", MapLayers.lines) { MapLayers.lines = it }
            LayerRow("Plan sent from the Planner", MapLayers.plan) { MapLayers.plan = it }
            LayerRow("Friendly and neutral traffic", MapLayers.traffic) { MapLayers.traffic = it }
            if (rememberHostilesOn()) LayerRow("Hostile traffic", MapLayers.hostiles) { MapLayers.hostiles = it }
            else Text(HostileContacts.OFF, color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            LayerRow("Labels", MapLayers.labels) { MapLayers.labels = it }
            LayerRow("All airfields", MapLayers.fields) { MapLayers.fields = it }
            LayerRow("My jet", MapLayers.ownship) { MapLayers.ownship = it }
            OwnJetSettings(Modifier.padding(start = 16.dp, end = 14.dp, bottom = 4.dp).width(300.dp))
            BearingChoice(Modifier.padding(start = 16.dp, end = 14.dp, bottom = 4.dp))
            LayerRow("Ownship box", MapLayers.ownInfo) { MapLayers.ownInfo = it }
            LayerRow("Sun (in 3D)", MapLayers.sun) { MapLayers.sun = it }
            HorizontalDivider(color = Hud.Outline.copy(alpha = 0.6f))
            MapLookMenuItems()
        }
    }
}

@Composable
private fun LayerRow(label: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { set(!on); MapLayers.save() }.padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(on, { set(it); MapLayers.save() }, colors = CheckboxDefaults.colors(checkedColor = Hud.Amber))
        Text(label, color = Hud.Text, fontSize = 14.sp)
    }
}

val MapShadow = Shadow(Color.Black, blurRadius = 5f)

/** The same, for a light chart: the label is dark and what stands it off the ground is white. */
val MapGlow = Shadow(Color.White, blurRadius = 5f)

/** A map label with the plan's marks spelt out: "SA-3 · PLAN · NOT IN JET". */
fun planLabel(text: String, fromPlan: Boolean, notInJet: Boolean, cleared: Boolean = false): String = when {
    cleared -> "$text · CLEARED"
    notInJet -> "$text · NOT IN JET"
    fromPlan -> "$text · PLAN"
    else -> text
}

/** Bullseye symbol with range rings every [ringNm] and cardinal spokes. */
fun DrawScope.drawBullseye(c: Offset, pr: MapProjection, rings: Int, ringNm: Int) {
    for (ring in 1..rings) drawCircle(Hud.Cyan.copy(alpha = if (ring % 2 == 0) 0.25f else 0.16f), pr.pxPerNm * ringNm * ring, c, style = Stroke(1.2f))
    drawCircle(Hud.Cyan, 9f, c, style = Stroke(2.5f))
    drawCircle(Hud.Cyan, 3f, c)
    for (a in 0 until 360 step 90) {
        val rad = Math.toRadians(a.toDouble())
        val len = pr.pxPerNm * ringNm * rings
        drawLine(Hud.Cyan.copy(alpha = 0.35f), c, c + Offset((sin(rad) * len).toFloat(), (-cos(rad) * len).toFloat()), 1f)
    }
}

/**
 * The attack, drawn as every map draws it (1.3.8, `drawAttackModel`): the path the jet flies, the dotted leg past the
 * target, the VIP square or the VRP circle (never both, no loose IP), the pull-up point, the mode's offset aimpoints
 * (no dashed lines from them to the target, B15) and the target on top, labelled through the map's own anti-overlap,
 * and under the target the caption — "Pop-up · VRP · TGT STPT 7", with "not in the cartridge — Save to DTC" in amber
 * when the cartridge as saved does not hold it. One drawing for the Mission map, a VR board's map and the Planner's Map
 * page. [captioned] false leaves the caption off.
 */
fun DrawScope.drawAttack(
    attack: com.bmscompanion.app.data.mission.AttackOverlay,
    pr: MapProjection,
    tm: androidx.compose.ui.text.TextMeasurer,
    labelStyle: TextStyle,
    placed: MutableList<androidx.compose.ui.geometry.Rect>,
    captioned: Boolean = true,
    visible: (Offset) -> Boolean,
) {
    val light = Hud.onLightMap || Hud.paperInks
    drawAttackModel(
        attack, { n, e -> pr.toScreen(n, e) }, AttackInks.of(light), notes = MapLayers.labels, visible = visible,
    ) { text, at, ink -> placeText(tm, text, at, labelStyle.copy(color = ink), placed) }
    if (!captioned) return
    val t = attack.target ?: return
    val p = pr.toScreen(t.north, t.east)
    if (!visible(p)) return
    val (cap, warn) = com.bmscompanion.app.data.mission.AttackDrawing.captionWithSaved(attack)
    if (cap.isNotEmpty()) placeText(tm, cap, p + Offset(-12f, 14f), labelStyle.copy(color = if (light) Color.Black else Color.White), placed)
    if (warn != null) placeText(tm, warn, p + Offset(-12f, 30f), labelStyle.copy(color = Hud.Amber), placed)
}

/**
 * Ownship: white, outlined in black, with a cased heading line five miles long — never the route's amber (a pilot
 * could not tell the two apart) — at the size the device chose ([com.bmscompanion.app.ui.components.OwnJetLook]).
 */
/**
 * The sun as seen from your jet: a small sun 70 dp from it toward the sun's true azimuth (the map is north up), a
 * faint line to it, and its elevation. Nothing without the figures (BMS before 4.38.2, or not in 3D) or below the
 * horizon. Azimuth is from true north, clockwise (FlightData2 sunAzimuth, read in degrees as Live.sunAzDeg).
 */
fun DrawScope.drawSun(own: Offset, azDeg: Double?, elDeg: Double?, tm: androidx.compose.ui.text.TextMeasurer) {
    if (azDeg == null || elDeg == null || elDeg < -1.0) return
    val rad = Math.toRadians(azDeg)
    val dist = 70.dp.toPx()
    val c = own + Offset((sin(rad) * dist).toFloat(), (-cos(rad) * dist).toFloat())
    val ink = Color(0xFFFFC233)
    drawDashedLine(ink.copy(alpha = 0.55f), own, c, 1.5f, floatArrayOf(5f, 5f))
    val r = 6.dp.toPx()
    drawCircle(Color.Black.copy(alpha = 0.55f), r + 2f, c)
    drawCircle(ink, r, c)
    for (k in 0 until 8) {
        val a = k * Math.PI / 4
        val d = Offset(sin(a).toFloat(), -cos(a).toFloat())
        drawLine(ink, c + d * (r + 3f), c + d * (r + 3f + 4.dp.toPx()), 2f)
    }
    val label = "SUN " + elDeg.roundToInt() + "°"
    safeText(tm, label, c + Offset(r + 9.dp.toPx(), -7.dp.toPx()), androidx.compose.ui.text.TextStyle(color = ink, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
}

fun DrawScope.drawOwnship(p: Offset, hdg: Double, pr: MapProjection) {
    val jet = OwnJetLook.lengthPx(this)
    val len = (pr.pxPerNm * 5).coerceIn(jet * 1.3f, maxOf(160f, jet * 3f))
    drawOwnJet(p, hdg, len, Hud.onLightMap || Hud.paperInks)
}

fun DrawScope.drawContact(c: Contact, p: Offset, col: Color, pr: MapProjection) {
    // one-minute speed vector
    if (c.gsKts > 30 && c.kind != "ship") {
        val len = (c.gsKts / 60.0 * pr.pxPerNm).toFloat().coerceIn(10f, 120f)
        val rad = Math.toRadians(c.hdg)
        drawLine(col.copy(alpha = 0.85f), p, p + Offset((sin(rad) * len).toFloat(), (-cos(rad) * len).toFloat()), 2f)
    }
    supportRole(c.name)?.takeIf { c.kind == "air" }?.let { role -> drawSupportSymbol(role, p, col, c.hdg); return }
    when (c.kind) {
        "missile" -> {
            drawCircle(Color.Black, 5f, p); drawCircle(col, 3.5f, p)
        }
        "ship" -> {
            drawRect(MapHalo, p - Offset(8f, 8f), androidx.compose.ui.geometry.Size(16f, 16f))
            drawRect(col, p - Offset(6f, 6f), androidx.compose.ui.geometry.Size(12f, 12f), style = Stroke(2.5f))
        }
        else -> if (c.friendly) {
            drawCircle(MapHalo, 9f, p)
            drawCircle(col, 7f, p, style = Stroke(3f))
            if (c.kind == "heli") drawCircle(col, 2.5f, p)
        } else if (c.neutral) {
            // neither side: a square, the way a picture marks a neutral, so it never passes for a threat
            drawRect(MapHalo, p - Offset(8f, 8f), androidx.compose.ui.geometry.Size(16f, 16f))
            drawRect(col, p - Offset(6.5f, 6.5f), androidx.compose.ui.geometry.Size(13f, 13f), style = Stroke(2.5f))
        } else {
            val path = Path().apply { moveTo(p.x, p.y - 9f); lineTo(p.x + 9f, p.y); lineTo(p.x, p.y + 9f); lineTo(p.x - 9f, p.y); close() }
            drawPath(path, MapHalo, style = Stroke(6f))
            drawPath(path, col, style = Stroke(3f))
        }
    }
}

/** Label with simple declutter: skipped if it would overlap one already drawn. */
fun DrawScope.placeText(tm: androidx.compose.ui.text.TextMeasurer, text: String, topLeft: Offset, style: TextStyle, placed: MutableList<androidx.compose.ui.geometry.Rect>) {
    if (topLeft.x > size.width || topLeft.y > size.height || text.isBlank()) return
    val layout = com.bmscompanion.app.ui.components.MapText.label(this, tm, text, style).layout
    val r = androidx.compose.ui.geometry.Rect(topLeft.x, topLeft.y, topLeft.x + layout.size.width, topLeft.y + layout.size.height)
    if (r.right < 0 || r.bottom < 0 || placed.any { it.overlaps(r) }) return
    placed += r
    safeText(tm, text, topLeft, style)
}

@Composable
private fun FlightStrip(live: com.bmscompanion.app.data.mission.Live?, bull: Pair<Double, Double>?) {
    val l = live?.takeIf { it.flying } ?: return
    Row(
        Modifier.clip(hudRound(10)).background(Hud.veil(Hud.Bg, 0.85f)).border(1.dp, Hud.Outline.copy(alpha = 0.6f), hudRound(10))
            .horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StripItem("ALT", "%,d".format(l.altFt.toInt()))
        StripItem("KIAS", "${l.kias.toInt()}")
        StripItem("HDG", "%03d".format(l.hdgMag.toInt()))
        StripItem("FUEL", "%,d".format(l.fuelTotal.toInt()), if (l.bingo > 0 && l.fuelTotal < l.bingo) Hud.Red else Hud.Text)
        bull?.let { StripItem("BULLS", bra(it.first, it.second, l.x, l.y), Hud.Cyan) }
    }
}

@Composable
private fun StripItem(label: String, value: String, color: Color = Hud.Text) {
    Column {
        Text(label, fontSize = 9.sp, color = Hud.Label, fontWeight = FontWeight.SemiBold)
        Text(value, style = LocalExtra.current.monoSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
fun SelectionCard(env: MissionEnv, sel: MapSel, d: MapData, modifier: Modifier, onClose: () -> Unit) {
    // an airfield has its own card: everything the field's page lists first, packed (the Dashboard's map cards too)
    if (sel is MapSel.Field) {
        env.set?.airports?.firstOrNull { it.id == sel.id }?.let { MissionFieldCard(env, it, d, modifier, onClose = onClose) }
        return
    }
    val stpts = d.stpts
    val ppts = d.ppts
    val ctcs = d.ctcs
    val own = d.ownPos
    val bull = d.bull
    var title = ""
    var subtitle: String? = null
    val rows = ArrayList<Pair<String, String>>()
    var accent = Hud.Magenta
    var field: Airport? = null
    var pos: Pair<Double, Double>? = null
    // a threat names a system the app's Threat Guide describes: the card offers that entry
    var guide: com.bmscompanion.app.data.Threat? = null
    val reference by androidx.compose.runtime.produceState(emptyList<com.bmscompanion.app.data.Threat>()) { value = Repo.threats() }
    when (sel) {
        is MapSel.Ctc -> {
            val c = ctcs.firstOrNull { it.id == sel.id } ?: return
            // an air defence is not a contact to intercept: what is wanted is the system, its reach and where it is
            if (c.kind == "sam") {
                val site = d.sams.firstOrNull { it.id == c.id }
                accent = if (c.friendly) Friendly else if (c.neutral) Neutral else Hostile
                title = site?.label ?: c.name ?: "Air defence"
                subtitle = listOfNotNull(c.name?.takeIf { it != title }, c.coalition).joinToString(" · ").ifBlank { null }
                rows += "RING" to (site?.rangeNm?.let { "${it.toInt()} nm engagement" } ?: "range not known")
                own?.let { rows += "BRAA" to bra(it.first, it.second, c.x, c.y) }
                // (BULLS is added below for every card with a position; adding it here too listed it twice)
                pos = c.x to c.y
                guide = site?.threatId?.let { id -> reference.firstOrNull { it.id == id } } ?: threatGuideEntry(c.name, reference)
            } else {
            accent = contactColor(c)
            title = c.group ?: c.name ?: "Contact"
            subtitle = listOfNotNull(c.name?.takeIf { it != title }, c.pilot, c.coalition).joinToString(" · ")
            rows += "ALT" to "%,d ft".format(c.altFt.toInt())
            rows += "HDG" to "%03d°T".format(c.hdg.toInt())
            if (c.gsKts > 0) rows += "GS" to "${c.gsKts.toInt()} kt"
            own?.let { rows += "BRAA" to "${bra(it.first, it.second, c.x, c.y)} · ${flightLevel(c.altFt)} · ${aspect(c.hdg, c.x, c.y, it.first, it.second)}" }
            pos = c.x to c.y
            }
        }
        is MapSel.Stp -> {
            val s = stpts.firstOrNull { it.n == sel.n } ?: return
            accent = if (s.notInJet || s.fromPlan) PlanInk else if (s.isTarget) Hostile else Hud.Amber
            title = "STPT ${s.n} · ${s.title}"
            subtitle = listOfNotNull(s.action, s.comments).joinToString(" · ").ifBlank { null }
            s.time?.let { rows += "TOS" to it }
            s.altText?.let { rows += "ALT" to it }
            s.cas?.let { rows += "CAS" to "$it kt" }
            s.targetName?.let { rows += "TGT" to it }
            // where the point came from: tapping a plan item says so
            rows += "FROM" to sourceText(s.source, s.notInJet)
            if (s.notInJet) rows += "!" to "Not in the jet yet: Save to DTC in the Planner, then LOAD in BMS's DTC window"
            if (s.cleared) rows += "!" to "Cleared in the Planner — still in the jet until saved"
            if (!s.onRoute && s.isTarget) rows += "NOTE" to "A precision target: marked, not part of the route"
            if (s.hasPos) pos = s.x!! to s.y!!
            // takeoff / landing steerpoints sit on an airfield: offer its charts too
            if (s.hasPos) field = env.set?.airports?.minByOrNull { rangeNm(it.x, it.y, s.x!!, s.y!!) }?.takeIf { rangeNm(it.x, it.y, s.x!!, s.y!!) < 3 }
        }
        is MapSel.Ppt -> {
            val t = ppts.getOrNull(sel.index) ?: return
            accent = if (t.notInJet) PlanInk else if (t.marker) Friendly else SamRed
            title = (if (t.marker) "PPT ${t.n} · " else "Threat · ") + t.name
            if (!t.marker) rows += "RANGE" to "%.0f nm".format(t.rangeNm)
            t.code?.let { rows += "CODE" to it }
            rows += "FROM" to sourceText(t.source, t.notInJet)
            if (t.notInJet) rows += "!" to "Not in the jet yet: Save to DTC in the Planner, then LOAD in BMS's DTC window"
            if (t.cleared) rows += "!" to "Cleared in the Planner — still in the jet until saved"
            own?.let { if (!t.marker && rangeNm(it.first, it.second, t.x, t.y) < t.rangeNm) rows += "!" to "You are inside this ring" }
            pos = t.x to t.y
            if (!t.marker) guide = threatGuideEntry(t.name, reference)
        }
        is MapSel.Field -> {
            val a = env.set?.airports?.firstOrNull { it.id == sel.id } ?: return
            field = a
            accent = Hud.Green
            title = a.name
            subtitle = listOfNotNull(a.icao, airportKindShort(a)).joinToString(" · ")
            a.tacan?.let { rows += "TACAN" to it.label }
            a.freqs?.approachUhf?.takeIf { it.isNotBlank() }?.let { rows += "APPROACH" to it }
            a.freqs?.towerUhf?.let { rows += "TOWER" to (it + (a.freqs.towerVhf?.let { v -> " / $v" } ?: "")) }
            a.freqs?.groundUhf?.takeIf { it.isNotBlank() }?.let { rows += "GROUND" to it }
            a.runways.flatMap { r -> r.ends.filter { it.ils != null } }.takeIf { it.isNotEmpty() }?.let { ils -> rows += "ILS" to ils.joinToString("  ") { "${it.designator} ${it.ils}" } }
            if (a.runways.isNotEmpty()) rows += "RWY" to a.runways.joinToString("  ") { it.name }
            pos = a.x to a.y
        }
        is MapSel.Pt -> {
            title = "Map point"
            pos = sel.x to sel.y
            // a point on an airfield (a weapon target on a runway, a tap near a field) offers its charts
            field = env.set?.airports?.minByOrNull { rangeNm(it.x, it.y, sel.x, sel.y) }?.takeIf { rangeNm(it.x, it.y, sel.x, sel.y) < 3 }
        }
    }
    pos?.let { (px, py) ->
        bull?.let { rows += "BULLS" to bra(it.first, it.second, px, py) }
        if (sel !is MapSel.Ctc) own?.let { rows += "FROM YOU" to bra(it.first, it.second, px, py) }
    }

    Column(
        modifier.clip(hudRound(14)).background(Hud.Surface.copy(alpha = 0.97f)).border(1.dp, accent.copy(alpha = 0.6f), hudRound(14)).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.Close, "Close", tint = Hud.TextDim, modifier = Modifier.size(22.dp).clickable(onClick = onClose))
        }
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.layout.BoxWithConstraints { val boxW = maxWidth; Column {
        // two columns when the card is wide (tablet side panel), one on phones
        val perRow = if (boxW >= 460.dp) 2 else 1
        rows.chunked(perRow).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { (k, v) ->
                    Row(Modifier.weight(1f).padding(vertical = 2.dp)) {
                        Text(k, fontSize = 11.sp, color = if (k == "!") Hostile else Hud.TextDim, modifier = Modifier.width(72.dp))
                        Text(v, style = if (k == "FROM" || k == "NOTE" || k == "!") MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp) else LocalExtra.current.monoSmall.copy(fontSize = 13.sp), color = if (k == "!") Hostile else Hud.Text, maxLines = 2)
                    }
                }
                if (pair.size < perRow) Spacer(Modifier.weight(1f))
            }
        }
        } }
        field?.let { a ->
            Spacer(Modifier.height(8.dp))
            Text(
                if (sel is MapSel.Field) "Airfield details & charts ›" else "${a.name}: details & charts ›",
                Modifier.quietKey().clickable { env.theater?.let { th -> env.nav.go(missionAirportRoute(th.id, a.id)) } }.padding(horizontal = 10.dp, vertical = 6.dp),
                color = Hud.TextDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        guide?.let { t ->
            Spacer(Modifier.height(8.dp))
            Text(
                "Threats: ${t.name} ›",
                Modifier.quietKey().clickable { env.nav.go("m/threat/${android.net.Uri.encode(t.id)}") }.padding(horizontal = 10.dp, vertical = 6.dp),
                color = quietAccent(Hostile), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun missionAirportRoute(theater: String, id: Int) = "m/airport/${android.net.Uri.encode(theater)}/$id"

private fun airportKindShort(a: Airport) = com.bmscompanion.app.ui.screens.airportKind(a)

/** AWACS-style picture: nearest hostile air contacts first, ejected crews last, with bullseye position and BRAA. */
@Composable
fun PictureCard(ctcs: List<Contact>, own: Pair<Double, Double>?, ownHdg: Double, bull: Pair<Double, Double>?, onPick: (Contact) -> Unit) {
    val hostiles = ctcs.filter { it.hostile && (it.kind in setOf("air", "heli", "missile") || it.isCrew()) }
    val ref = own ?: bull
    val sorted = hostiles.sortedWith(compareBy({ it.isCrew() }, { c -> ref?.let { rangeNm(it.first, it.second, c.x, c.y) } ?: 0.0 }))
    val threats = hostiles.count { !it.isCrew() }
    // hostile contacts come from the live feed only while the PC's setting is on (HostileContacts, off by default)
    if (!rememberHostilesOn()) {
        com.bmscompanion.app.ui.components.SectionCard("Picture", accent = Hostile) {
            Text(HostileContacts.OFF + ": the enemy is what the briefing and the cockpit show.", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
        }
        return
    }
    com.bmscompanion.app.ui.components.SectionCard("Picture", accent = Hostile, trailing = {
        Text("$threats hostile", fontSize = 11.sp, color = Hud.TextDim)
        // same setting as the map's Hostiles chip
        Box(Modifier.padding(start = 6.dp).clip(hudRound(8)).clickable { MapLayers.hostiles = !MapLayers.hostiles; MapLayers.save() }.padding(4.dp)) {
            Tag("HOSTILES", if (MapLayers.hostiles) Hostile else Hud.TextDim, filled = MapLayers.hostiles)
        }
    }) {
        if (ctcs.isEmpty()) {
            Text("No live traffic. It comes from BMS's ACMI stream (Setup › Falcon BMS has the steps).", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
            return@SectionCard
        }
        if (!MapLayers.hostiles) { Text("Hostiles hidden. Tap HOSTILES to show them.", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim); return@SectionCard }
        if (sorted.isEmpty()) { Text("Picture clean", color = Hud.Green, style = LocalExtra.current.mono); return@SectionCard }
        sorted.take(10).forEach { c ->
            val crew = c.isCrew()
            Row(Modifier.bandRow().fillMaxWidth().clickable { onPick(c) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(if (crew) "CREW" else if (c.kind == "missile") "MSL" else "HOST", if (crew) Hud.TextDim else Hostile, filled = !crew)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(listOfNotNull(c.group, c.name).distinct().joinToString(" · "), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (crew) Hud.TextDim else Hud.Text)
                    Text(
                        listOfNotNull(
                            bull?.let { "BULLS ${bra(it.first, it.second, c.x, c.y)}" },
                            own?.let { "BRAA ${bra(it.first, it.second, c.x, c.y)} ${aspect(c.hdg, c.x, c.y, it.first, it.second)}" },
                        ).joinToString("  "),
                        style = LocalExtra.current.monoSmall, color = Hud.TextDim,
                    )
                }
                Text(flightLevel(c.altFt), style = LocalExtra.current.mono, color = if (crew) Hud.TextDim else Hostile)
            }
        }
    }
}

@Composable
fun SteerpointList(stpts: List<Stpt>, own: Pair<Double, Double>?, bull: Pair<Double, Double>?, selected: Int?, onPick: (Stpt) -> Unit) {
    if (stpts.isEmpty()) return
    // the card's title is tagged like THREATS / PRESETS / COMMS when any row is the plan's or not in the jet yet
    val fromPlan = stpts.any { it.fromPlan }
    val notInJet = stpts.any { it.notInJet }
    com.bmscompanion.app.ui.components.SectionCard(
        "Steerpoints", accent = Hud.Amber,
        trailing = if (fromPlan || notInJet) ({ PlanTags(fromPlan || notInJet, notInJet, compact = true) }) else null,
    ) {
        stpts.forEach { s ->
            Row(
                Modifier.bandRow().fillMaxWidth().markRow(selected == s.n)
                    .clickable(enabled = s.hasPos) { onPick(s) }.padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("%2d".format(s.n), style = LocalExtra.current.mono, color = if (s.isTarget) Hostile else if (selected == s.n) Hud.Amber else Hud.TextDim, modifier = Modifier.width(30.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (s.isTarget) Hostile else Hud.Text)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlanTags(s.fromPlan, s.notInJet, Modifier.padding(end = 6.dp), compact = true)
                        if (s.cleared) ClearedTag(Modifier.padding(end = 6.dp))
                        // the Briefing's Flight plan row's words (the comment too: a CAP's "(Departure: …)"), wrapped, never cut
                        Text(
                            listOfNotNull(
                                s.time, s.altText, s.action?.takeIf { it != s.title }, s.cas?.let { "$it kt" },
                                s.comments?.takeIf { it != s.desc },
                            ).joinToString(" · "),
                            Modifier.weight(1f, fill = false), fontSize = 11.sp, lineHeight = 14.sp, color = Hud.TextDim,
                        )
                    }
                }
                if (s.hasPos) {
                    val ref = own ?: bull
                    ref?.let { Text(bra(it.first, it.second, s.x!!, s.y!!), Modifier.padding(start = 12.dp), style = LocalExtra.current.monoSmall, color = if (own != null) Hud.Text else Hud.Cyan) }
                }
            }
        }
        Text((if (own != null) "Bearing/range from you" else "Bearing/range from bullseye") + ", ${BearingPrefs.word}", fontSize = 10.sp, color = Hud.TextFaint)
    }
}
