package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.quietKey
import com.bmscompanion.app.ui.theme.hudRound
import com.bmscompanion.app.ui.screens.goSetup
import com.bmscompanion.app.data.mission.ownFlight
import androidx.compose.foundation.background
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.data.mission.LinkState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.ui.components.MapFocus
import com.bmscompanion.app.ui.components.MapMission
import com.bmscompanion.app.ui.components.mapIdOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.AirportSet
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Theater
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.components.rememberMapState
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.theme.Hud

// Shared by the Android and PC MissionScreen: the tab list, tab strip and what each tab shows.

/**
 * What Mission is divided into.
 *
 * Fewer tabs than there were, because several of them were drawing the same figures. There is no **Flight** tab: every
 * panel it had — ownship, RWR, DED, the picture — was already a Dashboard card, so the tab was a second copy of a
 * screen the pilot had arranged himself. The cards stay, and the "In flight" layout puts them out the way the tab did.
 * **Kneeboards** is one page for everything that gets printed or pinned in the headset: the BMS kneeboards, the VR
 * boards ([vrBoardsPane], PC only) and the HTML Briefing pages, which were a tab, a tab and a card on Briefing.
 * **AWACS** is a whole page for a job most pilots never do, so it is off until [MissionTabPrefs.showAwacs] says otherwise.
 * There is no **Setup** tab either: setting the program up is not part of a mission, and a device that cannot reach
 * the PC used to have to open the section that was empty because of it. It is a section of its own now.
 */
enum class MissionTab(val label: String, val icon: ImageVector, val short: String = label) {
    DASH("Dashboard", Icons.Default.Dashboard),
    MAP("Map", Icons.Default.Map),
    TAXI("Taxi", Icons.Default.AltRoute),
    AWACS("AWACS", Icons.Default.SettingsInputAntenna),
    BRIEF("Briefing", Icons.Default.Description),
    COMMS("Comms", Icons.Default.Headset),

    /**
     * The radio calls BMS subtitled, read from its debug log on the PC (1.3.8, `MissionRadio.kt`). Shown by itself while
     * the PC has that log, or always when the pilot asks ([RadioTabPrefs]): without BMS's debug mode it has nothing to show.
     */
    RADIO("Radio", Icons.Default.Radio),
    BOARDS("Kneeboards", Icons.Default.Print),

    /**
     * The one page that changes Falcon BMS's own files rather than reading them: the weather it flies.
     *
     * It was briefly an "Editor" tab holding a cartridge editor and an attack planner as well. Those were the app
     * re-making Weapon Delivery Planner, badly and for years; the planner itself is now brought into the app on
     * the Kneeboards page instead, and this is what is left — which is a weather page, so it says so.
     */
    WEATHER("Weather", Icons.Default.Cloud),

    /**
     * Weapon Delivery Planner, Falcas's program ported into the app (docs/WDP-PORT.md): the same pages,
     * read out of his own layout, running on the phone, the tablet, the browser and the PC alike. It works in **Planner
     * mode** only: in BMS briefing mode its page is not offered at all ([plannerHiddenNow]: no key on the Plan bar, Home's
     * Go to row or anywhere else; a request for it opens Kneeboards). The SOURCE switch is the way to Planner mode.
     */
    PLANNER("Planner", Icons.Default.Calculate),

    /**
     * A file of the BMS PC read on this device: a text or log, an HTML page, a picture, a PDF (1.4.0, `MissionFiles.kt`;
     * read only, through the PC's guarded `/api/files/view`). Shown unless the pilot turns it off ([FilesTabPrefs]).
     */
    FILES("Files", Icons.Default.FolderOpen),

    /**
     * The weather generator (Plan, the overhaul): making a mission's weather is planning, so it is a Plan page of its own
     * rather than the second page of Brief → Weather, which only reads the weather the mission flies.
     */
    WXMAKE("Weather maker", Icons.Default.Air, short = "Wx maker"),

    /**
     * The cockpit kneeboard pages as BMS will show them (Brief, the overhaul): read at briefing time, so they are a Brief
     * page; Plan → Kneeboards keeps the same view at its top for checking after a print ([KneeboardViewSection]).
     */
    COCKPIT("Cockpit pages", Icons.Default.ContentPaste, short = "Cockpit"),
}

/**
 * The three parts of a sortie the rail shows (the overhaul): **Plan** (prepare it), **Brief** (read it), **Fly** (in
 * the cockpit). A grouping of [MissionTab] only: one route, one enum, one saved tab, so MissionSync, [MissionTabRequest]
 * and every "Mission → …" link keep working; the group follows from the tab ([MissionNav.group]).
 */
enum class MissionGroup(val label: String, val icon: ImageVector, val all: List<MissionTab>) {
    PLAN("Plan", Icons.Default.EditNote, listOf(MissionTab.PLANNER, MissionTab.BOARDS, MissionTab.WXMAKE)),
    BRIEF("Brief", Icons.Default.Article, listOf(MissionTab.BRIEF, MissionTab.COMMS, MissionTab.WEATHER, MissionTab.COCKPIT, MissionTab.FILES)),
    FLY("Fly", Icons.Default.Flight, listOf(MissionTab.DASH, MissionTab.MAP, MissionTab.TAXI, MissionTab.RADIO, MissionTab.AWACS));

    /** The pages shown now (AWACS, Radio and Files follow their prefs; the Planner only outside BMS briefing mode). */
    val tabs: List<MissionTab> get() = all.filter { it in missionTabs }

    companion object {
        fun of(t: MissionTab): MissionGroup = entries.first { t in it.all }
    }
}

/**
 * The open Mission page, held outside the screen so the rail can see it (which of Plan, Brief and Fly is lit) and
 * set it. Read once from the prefs, as the screen's own state was; every MissionScreen copy uses it through
 * [rememberMissionTab].
 */
object MissionNav {
    private val holder = mutableStateOf(MissionTab.DASH)
    private var loaded = false

    fun state(): MutableState<MissionTab> {
        if (!loaded) {
            loaded = true
            val raw = Repo.getString("mission_tab")?.let { s -> MissionTab.entries.firstOrNull { it.name == s } }
            // the Planner left open in Planner mode, read back in BMS briefing mode: Plan's Kneeboards page instead
            var saved = raw?.takeIf { it in missionTabs } ?: MissionTab.BOARDS.takeIf { raw == MissionTab.PLANNER }
            // the generator was the Weather page's second page until the overhaul (`weather_tab_page` 1): read once
            if (Repo.getInt("weather_tab_page", 0) == 1) {
                if (saved == MissionTab.WEATHER) saved = MissionTab.WXMAKE
                Repo.putInt("weather_tab_page", 0)
            }
            val start = saved ?: MissionTab.DASH
            // a kneeboard is served by the PC it talks to, and only offers the tabs worth having in the cockpit
            holder.value = if (com.bmscompanion.app.ui.Kneeboard.on && start !in kneeboardMissionTabs) MissionTab.DASH else start
        }
        return holder
    }

    /** The group of the open page (Compose state: the rail follows a page changed inside the section). */
    val group: MissionGroup get() = MissionGroup.of(state().value)

    /** Sets the open page from outside the section ([MissionTabRequest]); a board keeps to its own pages. */
    fun set(t: MissionTab) {
        if (com.bmscompanion.app.ui.Kneeboard.on && t !in kneeboardMissionTabs) return
        state().value = t
    }

    /**
     * A rail press on a group: the page used last in it, else its first. The Planner is passed over in BMS briefing mode
     * (Plan opens on the Kneeboards page then): it is not offered there ([plannerHiddenNow]).
     */
    fun openGroup(g: MissionGroup, wdp: Boolean) {
        val tabs = g.tabs.ifEmpty { g.all }
        val last = Repo.getString("mission_last_" + g.name)
            ?.let { s -> MissionTab.entries.firstOrNull { it.name == s } }
            ?.takeIf { it in tabs && !(it == MissionTab.PLANNER && !wdp) }
        val t = last ?: if (g == MissionGroup.PLAN && !wdp) MissionTab.BOARDS else tabs.first()
        set(t)
        saveMissionTab(t)
    }

    /** Set by AppRoot: opens a route from the Mission section (the bar's search key, Files' Screenshots). */
    var openRoute: ((String) -> Unit)? = null

    /**
     * The groups visited since the section was entered, the one on show last (Android's Back, the independent QA d):
     * Back goes to the group before, and from the first leaves the section (to Home, the start destination).
     */
    private val trail = androidx.compose.runtime.mutableStateListOf<MissionGroup>()

    fun noteGroup(g: MissionGroup) {
        if (trail.lastOrNull() == g) return
        trail.remove(g)
        trail.add(g)
        while (trail.size > 6) trail.removeAt(0)
    }

    val canGoBack: Boolean get() = trail.size >= 2

    /** Back to the group shown before this one, on the page last used there. */
    fun back(wdp: Boolean) {
        if (trail.size < 2) return
        trail.removeAt(trail.lastIndex)
        openGroup(trail[trail.lastIndex], wdp)
    }

    /** The section left: its Back trail starts afresh next time. */
    fun clearTrail() = trail.clear()
}

/**
 * The Mission views that show the mission itself, and so show [NotPopulatedPane] instead in Planner mode before the first
 * Populate from Planner: nothing of the printed briefing may stand in for the Planner's flight. Kneeboards keeps its
 * page (the cockpit pages and the printer); Weather and the Planner are not views of it.
 */
val missionViewTabs = setOf(MissionTab.DASH, MissionTab.MAP, MissionTab.TAXI, MissionTab.AWACS, MissionTab.BRIEF, MissionTab.COMMS)

/**
 * The VR board setup, set by the PC entry point. Null everywhere else. It is a section of the Kneeboards page rather
 * than a tab of its own, so what it returns is laid into that page's scroll and must not scroll itself.
 */
var vrBoardsPane: (@Composable () -> Unit)? = null

/** What the pilot has chosen to see. Kept in the prefs file, which an update never rewrites. */
object MissionTabPrefs {
    private const val AWACS_KEY = "mission_tab_awacs"
    // follows another device's choice (MissionSync); the Config switch below stays this device's (MissionPrefs)
    private var awacs by com.bmscompanion.app.data.mission.prefState(AWACS_KEY) { Repo.getInt(AWACS_KEY, 0) }

    /** The AWACS page: off until it is asked for, on every device and every install. */
    var showAwacs: Boolean
        get() = awacs == 1
        set(v) { awacs = if (v) 1 else 0; Repo.putInt(AWACS_KEY, awacs) }

    private const val CONFIG_KEY = "mission_tab_config"
    private var config by mutableStateOf(Repo.getInt(CONFIG_KEY, 0))

    /**
     * The Config section, which edits Falcon BMS's own settings files. Off until it is asked for, and deliberately
     * so: it is the one part of this program that writes into the BMS folder, and a pilot who has not gone looking
     * for it has no business being shown it.
     */
    var showConfig: Boolean
        get() = config == 1
        set(v) { config = if (v) 1 else 0; Repo.putInt(CONFIG_KEY, config) }

}

/**
 * The Planner's page is not offered while the PC says the Mission section is in BMS briefing mode (the owner's request: in
 * one mode nothing that belongs only to the other). Unknown (not linked yet) keeps it: there the Planner says it needs
 * the link ([com.bmscompanion.app.ui.screens.wdp.WdpPane]), and a section reopened on it in Planner mode stays on it.
 * Read from [MissionLink.info]: every list of pages (the Mission bar, Home) is drawn by a composable that collects it.
 */
val plannerHiddenNow: Boolean get() = MissionLink.info.value?.mission?.let { !it.wdp } == true

/** The tabs this build actually has, now. */
val missionTabs: List<MissionTab> get() = MissionTab.entries.filter {
    (it != MissionTab.AWACS || MissionTabPrefs.showAwacs) && (it != MissionTab.RADIO || RadioTabPrefs.shown) &&
        (it != MissionTab.FILES || FilesTabPrefs.shown) && (it != MissionTab.PLANNER || !plannerHiddenNow)
}


/**
 * The tabs a VR kneeboard offers. Nobody runs a GCI picture from the cockpit, the kneeboards page is for setting up
 * before the flight, and so are the setup guides.
 */
val kneeboardMissionTabs = listOf(MissionTab.DASH, MissionTab.MAP, MissionTab.TAXI, MissionTab.BRIEF, MissionTab.COMMS)

/** Things every Mission pane needs: bundled theater data resolved from the BMS theater name. */
data class MissionEnv(val nav: NavHostController, val theater: Theater?, val set: AirportSet?)

@Composable
fun rememberMissionEnv(nav: NavHostController): MissionEnv {
    val infoState = MissionLink.info.collectAsState()
    val liveState = MissionLink.live.collectAsState()
    val missionState = MissionLink.mission.collectAsState()
    // Only the theater's name is read here, through derivedStateOf: this runs in the Mission section's own scope, and a
    // plain read of the live readings (four a second) recomposed the whole section, the Planner's page included.
    val theaterName by androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf {
            val info = infoState.value
            // Planner mode's snapshot is of the save's own theater, which need not be the one Falcon BMS is set to
            val populatedIn = missionState.value?.populated?.theater?.takeIf { info.wdpMode && it.isNotBlank() }
            populatedIn ?: info?.bms?.theater ?: liveState.value?.theater
        }
    }
    val theater by produceState<Theater?>(null, theaterName, com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) {
        val all = Repo.index().theaters
        value = resolveTheater(all, theaterName) ?: all.firstOrNull { it.id == Repo.selectedTheater.value }
    }
    val set by produceState<AirportSet?>(null, theater) { value = theater?.let { Repo.airportSet(it.airportSet) } }
    val env = remember(nav, theater, set) { MissionEnv(nav, theater, set) }
    PublishMapMission(env)
    return env
}

/** Tells every map which towns this mission uses (Map menu → Towns → Mission). */
@Composable
private fun PublishMapMission(env: MissionEnv) {
    val live by MissionLink.live.collectAsState()
    val mission by MissionLink.mission.collectAsState()
    val navPoints = live?.navPoints
    val voice = live?.voice
    val focus = remember(mission, navPoints, voice, env.theater, env.set) {
        val b = mission?.briefing
        if (b == null && navPoints.isNullOrEmpty()) return@remember null
        val text = buildString {
            b?.sections?.forEach { s -> s.rows.forEach { r -> r.forEach { append(it).append(' ') }; append('\n') } }
            b?.overview?.targetArea?.let { append(it).append('\n') }
            b?.situation?.let { append(it).append('\n') }
        }
        val stpts = steerpoints(mission, live).filter { it.hasPos }
        val bases = airbases(live, b)
        val points = buildList {
            stpts.forEach { add(it.x!! to it.y!!) }
            mission?.dtc?.weaponTargets?.forEach { add(it.x to it.y) }
            preplannedThreats(mission, live).forEach { add(it.x to it.y) }
            // a ship has no fixed position (BMS keeps it at the theater corner), so it has no place in the frame
            listOf(bases.departureIn(env.set), bases.arrivalIn(env.set), bases.alternateIn(env.set)).filterNotNull().filterNot(::afloat).forEach { add(it.x to it.y) }
        }
        val ownFlight = b?.ownFlight()
        val targetText = listOfNotNull(b?.overview?.targetArea, b?.overview?.mission, b?.overview?.packageMission, ownFlight?.target).joinToString("\n")
        val targets = (stpts.filter { it.isTarget }.map { it.x!! to it.y!! } + mission?.dtc?.weaponTargets.orEmpty().map { it.x to it.y }).distinct()
        MapMission(env.theater?.mapId ?: mapIdOf(env.theater?.map), text, points, stpts.filterNot { it.isAlternate }.map { it.x!! to it.y!! }, targetText, targets)
    }
    SideEffect { if (MapFocus.mission != focus && focus != null) MapFocus.mission = focus }
}

/** The open tab, remembered across launches ([MissionNav], so the rail sees it too). */
@Composable
fun rememberMissionTab(): MutableState<MissionTab> = remember { MissionNav.state() }

/** The open tab for the next launch, and the page last used in its group (each device its own: MissionPrefs). */
fun saveMissionTab(t: MissionTab) {
    Repo.putString("mission_tab", t.name)
    Repo.putString("mission_last_" + MissionGroup.of(t).name, t.name)
}

/**
 * The content of the selected tab. State that must survive switching tabs (map position and selection,
 * AWACS tools) lives here rather than inside the panes.
 */
@Composable
fun MissionTabContent(tab: MissionTab, env: MissionEnv, onTab: (MissionTab) -> Unit) {
    // the pages that follow the jet read it four times a second; the others have a clock, a fuel figure or a frequency
    com.bmscompanion.app.data.mission.LiveWanted(
        when (tab) {
            MissionTab.DASH, MissionTab.MAP, MissionTab.TAXI, MissionTab.AWACS -> com.bmscompanion.app.data.mission.LiveNeed.FULL
            else -> com.bmscompanion.app.data.mission.LiveNeed.SLOW
        },
    )
    val mapState = rememberMapState()
    // a new mission or a switch of mode (MissionEpoch) clears the selection and the AWACS tools of the last one
    var mapSel by remember(MissionEpoch.n) { mutableStateOf<MapSel?>(null) }
    var focusVersion by remember { mutableIntStateOf(0) }
    val awacs = remember(MissionEpoch.n) { AwacsState() }
    val info by MissionLink.info.collectAsState()
    val mission by MissionLink.mission.collectAsState()
    val showOnMap: (MapSel, Double, Double) -> Unit = { sel, x, y ->
        mapSel = sel
        mapState.flyTo(x, y, maxOf(mapState.scale, 5f))
        focusVersion++
        onTab(MissionTab.MAP)
    }
    // BMS briefing mode: the Planner is not offered there ([plannerHiddenNow]). A page asked for by name (a link, a rail
    // shortcut, another device) is shown as asked, except the Planner, which opens Plan's Kneeboards page instead; so
    // does a section on the Planner when the mode becomes (or turns out to be) BMS briefing mode
    val pendingTab = MissionTabRequest.pending
    val mode = info?.mission?.mode
    // the Radio tab shows by itself while the PC has BMS's debug log (RadioTabPrefs)
    LaunchedEffect(info?.radio?.state) { com.bmscompanion.app.data.mission.RadioFeed.noteInfo(info) }
    LaunchedEffect(pendingTab, mode, tab) {
        if (com.bmscompanion.app.ui.Kneeboard.on) return@LaunchedEffect
        val briefing = mode == MissionMode.BRIEFING
        val want = MissionTabRequest.take()
        val next = if (want != null && briefing && want == MissionTab.PLANNER) MissionTab.BOARDS else want
        if (next != null) {
            if (next != tab) onTab(next)
        } else if (briefing && tab == MissionTab.PLANNER) onTab(MissionTab.BOARDS)
    }
    // Planner mode before the first Populate: one empty state on every view of the mission, nothing else
    if (tab in missionViewTabs && mission?.awaitingPopulate == true) { NotPopulatedPane(onTab); return }
    // the last radio calls under every page but the Radio page itself (RadioStripPrefs; off until chosen)
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
    // Fly's text size (FlyTextSize, this device's): the Fly pages laid out at a larger density, as a VR board's print size is
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val flyPct = FlyTextSize.pct
    val density = if (flyPct != 100 && !com.bmscompanion.app.ui.Kneeboard.on && MissionGroup.of(tab) == MissionGroup.FLY)
        androidx.compose.ui.unit.Density(baseDensity.density * flyPct / 100f, baseDensity.fontScale) else baseDensity
    Box(Modifier.fillMaxWidth().weight(1f)) {
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides density) {
    when (tab) {
        MissionTab.DASH -> MissionDashboardPane(env, mapState, mapSel, { mapSel = it }, onOpenTab = onTab)
        MissionTab.MAP -> MissionMapPane(env, mapState, mapSel, { mapSel = it }, onOpenTab = onTab)
        MissionTab.TAXI -> MissionTaxiPane(env)
        MissionTab.AWACS -> MissionAwacsPane(env, awacs, onOpenTab = onTab)
        MissionTab.BRIEF -> MissionBriefingPane(env, showOnMap)
        MissionTab.COMMS -> MissionCommsPane(env)
        MissionTab.RADIO -> MissionRadioPane(env)
        MissionTab.BOARDS -> MissionBoardsPane(env, onSetup = { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.BMS) }, onOpenTab = onTab)
        MissionTab.WEATHER -> com.bmscompanion.app.ui.screens.editor.WeatherEditorPane(env, make = false)
        MissionTab.WXMAKE -> com.bmscompanion.app.ui.screens.editor.WeatherEditorPane(env, make = true)
        MissionTab.COCKPIT -> CockpitPagesPane(env, onSetup = { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.BMS) })
        // (in BMS briefing mode the page is on its way to Kneeboards, above: nothing is drawn for that frame)
        MissionTab.PLANNER -> if (info == null || info.wdpMode) {
            // the Plan bar above says what the Mission section shows while online: row B need not say it again
            val linkNow by MissionLink.state.collectAsState()
            androidx.compose.runtime.CompositionLocalProvider(
                com.bmscompanion.app.ui.screens.wdp.LocalSourceShownAbove provides (linkNow is com.bmscompanion.app.data.mission.LinkState.Online && info != null),
            ) { com.bmscompanion.app.ui.screens.wdp.WdpPane(env, onOpenTab = onTab) }
        } else Box(Modifier.fillMaxSize())
        MissionTab.FILES -> MissionFilesPane(env)
    }
    }
    }
    if (tab != MissionTab.RADIO && !com.bmscompanion.app.ui.Kneeboard.on) RadioStrip { onTab(MissionTab.RADIO) }
    }
}

/** Small reusable pill used on map overlays. */
/**
 * In 3D without the AWACS feed: BMS only streams its Tacview telemetry while ACMI recording runs, which is toggled
 * with F in the cockpit (default key). Hidden when the stream is off in the settings, and once dismissed.
 */
@Composable
fun AcmiReminder(modifier: Modifier = Modifier) {
    val info by MissionLink.info.collectAsState()
    val live by MissionLink.live.collectAsState()
    val contacts by MissionLink.contacts.collectAsState()
    val dismissed = rememberSaveable { mutableStateOf(false) }
    val i = info ?: return
    // not connected, or connected but nothing streamed (in 3D with recording on there is at least your own jet)
    val streaming = (contacts?.connected == true || i.tacview.connected) && (contacts?.contacts?.isNotEmpty() == true || i.tacview.objects > 0)
    val missing = i.tacview.enabled && live?.flying == true && !streaming
    if (!missing || dismissed.value) return
    Row(
        modifier.clip(RoundedCornerShape(3.dp)).background(Hud.veil(Hud.Bg, 0.92f)).border(1.dp, Hud.Caution.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
            .padding(start = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("F", Modifier.border(1.dp, Hud.Caution, RoundedCornerShape(3.dp)).padding(horizontal = 7.dp, vertical = 1.dp), color = Hud.Caution, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Text("No live traffic yet", color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Press F in the cockpit: live traffic comes from BMS's ACMI stream, sent only while it records.", color = Hud.TextDim, fontSize = 12.sp)
        }
        Text("✕", Modifier.clickable { dismissed.value = true }.padding(horizontal = 10.dp, vertical = 4.dp), color = Hud.TextDim, fontSize = 13.sp)
    }
}

/**
 * The same warning as [AcmiReminder], but in the middle of the map where it cannot be missed — including on a VR
 * board, where there is no pointer to dismiss anything with. It goes as soon as the first object arrives.
 *
 * Only the *picture* needs the stream: the jet's own position comes from BMS's shared memory, so the Taxi page and
 * the ownship symbol keep working whether or not the recording runs.
 *
 * Three lamps say which link of the chain is missing (the overhaul, pilot review #29): BMS's real-time telemetry in
 * its cfg (`g_bTacviewRealTime`, read by the PC: [com.bmscompanion.app.data.mission.TacviewStatus.realTime]), BMS in
 * 3D, and the ACMI recording — known not running when the PC reaches the stream and it carries nothing, else unknown.
 */
@Composable
fun AcmiCenterNotice(modifier: Modifier = Modifier, onSetup: (() -> Unit)? = null) {
    val info by MissionLink.info.collectAsState()
    val live by MissionLink.live.collectAsState()
    val contacts by MissionLink.contacts.collectAsState()
    val i = info ?: return
    val streaming = (contacts?.connected == true || i.tacview.connected) && (contacts?.contacts?.isNotEmpty() == true || i.tacview.objects > 0)
    if (!i.tacview.enabled || live?.flying != true || streaming) return
    // connected with nothing in it is a recording not started; not connected is the cfg's stream off (or BMS's port)
    val reached = contacts?.connected == true || i.tacview.connected
    val cfg = i.tacview.realTime
    val shape = RoundedCornerShape(3.dp)
    Column(
        modifier.widthIn(max = 440.dp)
            .background(Hud.veil(Hud.Bg, 0.94f), shape)
            .border(1.dp, Hud.OutlineStrong, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text("NO LIVE TRAFFIC", style = LocalExtra.current.legend, color = Hud.Text)
        Text("Live traffic comes from BMS's ACMI stream.", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        NoticeLamp(
            "Telemetry in the cfg",
            when (cfg) { true -> "ON"; false -> "OFF"; null -> "UNKNOWN" },
            when (cfg) { true -> Hud.Green; false -> Hud.Red; null -> Hud.TextFaint },
            lit = cfg != null,
        )
        NoticeLamp("BMS in 3D", "YES", Hud.Green, lit = true)
        NoticeLamp(
            "ACMI recording (F)",
            if (reached) "NOT RECORDING · PRESS F" else "UNKNOWN",
            if (reached) Hud.Caution else Hud.TextFaint,
            lit = reached,
        )
        val fix = when {
            cfg == false -> "Add set g_bTacviewRealTime 1 to Falcon BMS User.cfg and restart BMS."
            reached -> "Press F in the cockpit: BMS streams traffic only while ACMI records."
            else -> "Pressed F and still nothing? Setup has the steps."
        }
        Text(fix, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, modifier = Modifier.padding(top = 8.dp))
        if (!reached && onSetup != null) {
            com.bmscompanion.app.ui.components.KeyOutlinedButton(onClick = onSetup, modifier = Modifier.padding(top = 10.dp)) { Text("SETUP ›") }
        }
    }
}

@Composable
private fun NoticeLamp(label: String, state: String, ink: Color, lit: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        com.bmscompanion.app.ui.components.Lamp(ink, on = lit)
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Hud.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Text(state, style = LocalExtra.current.legend.copy(fontSize = 12.5.sp), color = if (lit) Hud.Text else Hud.TextDim, maxLines = 1, softWrap = false)
    }
}

@Composable
fun OverlayPill(text: String, color: Color = Hud.Text, modifier: Modifier = Modifier) {
    Text(
        text, modifier.clip(hudRound(8)).background(Hud.veil(Hud.Bg, 0.82f)).border(1.dp, Hud.Outline.copy(alpha = 0.7f), hudRound(8)).padding(horizontal = 8.dp, vertical = 4.dp),
        color = color, style = LocalExtra.current.monoSmall, maxLines = 1,
    )
}

/**
 * Which Mission pages this pilot wants. One card on Setup, on the phone and on the PC alike: the Files page and the rail
 * shortcuts. The pages that stay away until asked for (AWACS, Config) are switched in [OptInCard] since after 1.4.4.
 */
@Composable
fun TabsCard() {
    com.bmscompanion.app.ui.components.SectionCard("Pages and shortcuts", accent = Hud.Cyan) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show the Files page", color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Text files and logs, HTML pages, pictures and PDFs on the BMS PC, read on this device. Read only.",
                    color = Hud.TextDim, fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            com.bmscompanion.app.ui.components.PanelSwitch(
                checked = FilesTabPrefs.shown,
                onCheckedChange = { FilesTabPrefs.shown = it },
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
        Spacer(Modifier.height(14.dp))
        com.bmscompanion.app.ui.RailShortcutsChooser()
    }
}

@Composable
fun PaneEmpty(title: String, text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    if (Hud.onPaper) {
        // a kneeboard keeps the page as it was drawn up to 1.4.5
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Hud.Text)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (action != null && onAction != null) {
                    Text(
                        action, Modifier.clip(hudRound(10)).background(Hud.Amber).clickable(onClick = onAction).padding(horizontal = 16.dp, vertical = 9.dp),
                        color = Hud.Bg, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        return
    }
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        // the Panel's empty state: on the ground (no plate), an unlit lamp and the legend, one sentence, at most one key
        Column(
            Modifier.widthIn(max = 440.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            com.bmscompanion.app.ui.components.Lamp(Hud.TextFaint, on = false)
            Text(
                title.uppercase(java.util.Locale.US), style = com.bmscompanion.app.ui.theme.LocalExtra.current.legend, color = Hud.Text,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (action != null && onAction != null) {
                com.bmscompanion.app.ui.components.KeyButton(onClick = onAction) { Text(action) }
            }
        }
    }
}
