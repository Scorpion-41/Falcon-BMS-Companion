package com.bmscompanion.app.ui

import com.bmscompanion.app.ui.theme.hudGround
import com.bmscompanion.app.ui.theme.hudPlate
import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import com.bmscompanion.app.ui.components.keyboardLift
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Density
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.screens.AboutScreen
import com.bmscompanion.app.ui.screens.AircraftDetailRoute
import com.bmscompanion.app.ui.screens.AirportDetailRoute
import com.bmscompanion.app.ui.screens.GroundChartRoute
import com.bmscompanion.app.ui.screens.AirportsScreen
import com.bmscompanion.app.ui.screens.ArsenalScreen
import com.bmscompanion.app.ui.screens.BullseyeScreen
import com.bmscompanion.app.ui.screens.ChecklistScreen
import com.bmscompanion.app.ui.screens.ChecklistsScreen
import com.bmscompanion.app.ui.screens.CockpitHubScreen
import com.bmscompanion.app.ui.screens.CommsScreen
import com.bmscompanion.app.ui.screens.EncyDetailRoute
import com.bmscompanion.app.ui.screens.EncyclopediaScreen
import com.bmscompanion.app.ui.screens.FavoritesScreen
import com.bmscompanion.app.ui.screens.HarmRwrScreen
import com.bmscompanion.app.ui.screens.HomeScreen
import com.bmscompanion.app.ui.screens.HotasScreen
import com.bmscompanion.app.ui.screens.SearchScreen
import com.bmscompanion.app.ui.screens.ThreatDetailRoute
import com.bmscompanion.app.ui.screens.ThreatsScreen
import com.bmscompanion.app.ui.screens.ToolsScreen
import com.bmscompanion.app.ui.screens.WeaponDetailRoute
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.screens.mission.MissionGroup
import com.bmscompanion.app.ui.screens.mission.MissionNav
import com.bmscompanion.app.ui.screens.mission.wdpMode
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.flow.first

object Routes {
    const val HOME = "home"
    const val ARSENAL = "arsenal"
    const val THREATS = "threats"
    const val AIRPORTS = "airports"
    const val REFERENCE = "reference"
    const val COCKPIT = "cockpit"
    const val MISSION = "mission"
    const val MEDIA = "media"
    const val SETUP = "setup"
    const val CONFIG = "config"
    const val COMMAND = "command"
    fun aircraft(key: String) = "aircraft/${Uri.encode(key)}"
    const val HANGAR = "hangar"
    /**
     * The Reference section's Hangar on [aircraft] (an app aircraft key) with [load] (`n:storeKey:count,…`) on it, in
     * skin [skin]; with a [theater] (the Command section's open file's) in that one, with a way back.
     */
    fun hangar(aircraft: String, load: String = "", theater: String = "", skin: Int = 0) =
        "hangar?aircraft=${Uri.encode(aircraft)}&load=${Uri.encode(load)}&theater=${Uri.encode(theater)}&skin=$skin"
    fun weapon(key: String) = "weapon/${Uri.encode(key)}"
    fun threat(id: String) = "threat/${Uri.encode(id)}"
    fun airport(theater: String, id: Int) = "airport/${Uri.encode(theater)}/$id"
    fun groundChart(theater: String, id: Int) = "groundchart/${Uri.encode(theater)}/$id"
    fun ency(key: String) = "ency/${Uri.encode(key)}"
    fun hotas(ac: String) = "hotas/$ac"
    fun checklist(id: String) = "checklist/${Uri.encode(id)}"
    fun search(q: String = "") = "search?q=${Uri.encode(q)}"
    const val CHECKLISTS = "checklists"
    const val COMMS = "comms"
    const val HARM = "harm"
    /** the galley microwave (an easter egg: search "microwave") */
    const val GALLEY = "galley"
    const val ENCY = "encyclopedia"
    const val BULLSEYE = "bullseye"
    const val TOOLS = "tools"
    const val FAVORITES = "favorites"
    const val ABOUT = "about"
}

/**
 * What the window itself puts at the top and the foot of the navigation rail, set by the PC entry point and null
 * everywhere else: full screen at the top, the server page at the bottom. They are the window's own controls, not
 * places to go, so they sit outside the list of sections with a gap either side.
 */
var railTop: (@Composable () -> Unit)? = null
var railBottom: (@Composable () -> Unit)? = null

/**
 * The same window keys where there is no rail (a PC window narrower than 600 dp): set by the PC entry point, drawn at
 * the end of the bottom bar. Null everywhere else.
 */
var barWindowKeys: (@Composable () -> Unit)? = null

/**
 * The Command section (the campaign and TE editor), set by the PC entry point only. It reads and writes the BMS PC's
 * own files in-process, so Android and the browser never set it and never list the section.
 */
var commandSection: (@Composable (NavHostController) -> Unit)? = null

/** Whether the Command section is listed now: the PC sets it while its window reads Falcon BMS on this PC ("This PC"). */
val commandShown = androidx.compose.runtime.mutableStateOf(true)

/**
 * A place on the rail. [group] marks the Mission section's three (Plan, Brief, Fly): one route, [Routes.MISSION], and
 * which of them is lit follows the page open in it ([MissionNav]).
 */
/** Each section's icon carries a little of its own ink (the owner, 12-06: some colour, never vibrant); legends stay grey. */
@Composable
private fun railInk(key: String): androidx.compose.ui.graphics.Color = when (key) {
    "home" -> Hud.Green
    "plan" -> Hud.Amber
    "brief" -> Hud.Cyan
    "fly" -> Hud.Green
    "command" -> Hud.Red
    "reference" -> Hud.Blue
    else -> Hud.TextDim
}

private data class Tab(
    val key: String, val route: String, val label: String, val icon: ImageVector,
    val group: MissionGroup? = null,
)

private val allTabs = listOf(
    Tab("home", Routes.HOME, "Home", Icons.Default.Home),
    // the Mission section as the three parts of a sortie, drawn as one bracket labelled MISSION (the overhaul)
    Tab("plan", Routes.MISSION, "Plan", MissionGroup.PLAN.icon, MissionGroup.PLAN),
    Tab("brief", Routes.MISSION, "Brief", MissionGroup.BRIEF.icon, MissionGroup.BRIEF),
    Tab("fly", Routes.MISSION, "Fly", MissionGroup.FLY.icon, MissionGroup.FLY),
    // the campaign editor: listed only where the platform set commandSection (the PC's own window)
    Tab("command", Routes.COMMAND, "Command", Icons.Default.Flag),
    // Airfields, the map, Threats, Arsenal and the Cockpit handbook are one section: all reference rather than anything
    // live. See ReferenceScreen.
    Tab("reference", Routes.REFERENCE, "Reference", Icons.Default.LocalLibrary),
    Tab("setup", Routes.SETUP, "Setup", Icons.Default.Settings),
)

/**
 * The sections this pilot has. Media (Screenshots) is reached from Brief's page strip and Config from Setup, so
 * neither is a rail entry any more; the Command section only where the platform has it.
 */
private val tabs: List<Tab>
    get() = allTabs.filter { it.route != Routes.COMMAND || (commandSection != null && commandShown.value) }

/** What a VR board's ☰ offers: the sections as they were before the overhaul (the board's layout is unchanged). */
private val kneeTabs = listOf(
    Tab("mission", Routes.MISSION, "Mission", Icons.Default.MyLocation),
    Tab("reference", Routes.REFERENCE, "Reference", Icons.Default.LocalLibrary),
    Tab("cockpit", Routes.COCKPIT, "Handbook", Icons.Default.MenuBook),
)

/** The pages of the Cockpit handbook, Reference's fifth page (and a VR board's Cockpit section). */
private val cockpitHeads = setOf("cockpit", "hotas", "checklists", "checklist", "comms", "bullseye", "tools", "favorites", "galley")

private val tabOwner = mapOf(
    "aircraft" to Routes.REFERENCE, "weapon" to Routes.REFERENCE, "arsenal" to Routes.REFERENCE,
    "threat" to Routes.REFERENCE, "harm" to Routes.REFERENCE, "encyclopedia" to Routes.REFERENCE,
    "ency" to Routes.REFERENCE, "threats" to Routes.REFERENCE, "hangar" to Routes.REFERENCE,
    "airport" to Routes.REFERENCE, "groundchart" to Routes.REFERENCE, "airports" to Routes.REFERENCE,
    // the Cockpit handbook is Reference's fifth page; search lives there too (its icon on Reference's bar)
    "cockpit" to Routes.REFERENCE, "hotas" to Routes.REFERENCE, "checklists" to Routes.REFERENCE, "checklist" to Routes.REFERENCE,
    "comms" to Routes.REFERENCE, "bullseye" to Routes.REFERENCE, "tools" to Routes.REFERENCE, "favorites" to Routes.REFERENCE,
    "search" to Routes.REFERENCE, "galley" to Routes.REFERENCE,
    // "m/..." = reference pages opened from the Mission section; they stay under the Mission tab
    "m" to Routes.MISSION,
    // Screenshots: Brief's link key (and "media/view", the picture viewer)
    "media" to Routes.MISSION,
    // BMS config and About: reached from Setup
    "config" to Routes.SETUP, "about" to Routes.SETUP,
)

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

@Composable
fun AppRoot(startRoute: String? = null, nav: NavHostController = rememberNavController()) {
    // (only once the NavHost has its graph: it is laid in a layout pass that can come after this effect, and navigating
    // before it throws)
    androidx.compose.runtime.LaunchedEffect(startRoute) { if (startRoute != null) { nav.currentBackStackEntryFlow.first(); nav.navigate(startRoute) } }
    // Ask once, quietly, when the app starts. Nothing is shown unless there is a newer version, and nothing is
    // downloaded: the pilot decides that on the About page.
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { com.bmscompanion.app.data.update.Updates.check() } }
    // a new mission or a switch of mode starts this device's view of the mission afresh (MissionEpoch)
    com.bmscompanion.app.ui.screens.mission.MissionEpochWatcher()
    // the planning made on another device (the Planner's flight, the Upd Kneeboard plan, the Steps), taken from the PC
    // as this device links (PlannerShared, 1.4.2)
    com.bmscompanion.app.ui.screens.wdp.PlannerSharedWatcher()
    // the theaters imported on the BMS PC: this device's data follows them (after 1.4.4)
    com.bmscompanion.app.ui.screens.mission.ImportedTheatersWatcher()
    // Reference shows the theater Falcon BMS is set to while linked, unless the pilot pinned one (review #13)
    com.bmscompanion.app.ui.screens.TheaterFollow()
    // the Hangar from a place with no navigation of its own (the Planner's Loadout window's preview)
    androidx.compose.runtime.DisposableEffect(nav) {
        com.bmscompanion.app.ui.screens.HangarEntry.opener = { a, l, t, s -> nav.go(Routes.hangar(a, l, t, s)) }
        onDispose { com.bmscompanion.app.ui.screens.HangarEntry.opener = null }
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Routes.HOME
    val head = route.substringBefore('/').substringBefore('?')
    val ownerRoute = tabs.firstOrNull { it.route == head }?.route ?: tabOwner[head] ?: Routes.HOME
    // which of the rail's places is lit: in the Mission section, the group of the open page (Screenshots is Brief's
    // whatever page the section was on)
    val missionGroup = if (head == "media") MissionGroup.BRIEF else MissionNav.group
    val currentKey = if (ownerRoute == Routes.MISSION) missionGroup.name.lowercase() else tabs.firstOrNull { it.route == ownerRoute }?.key ?: "home"
    val linkInfo by com.bmscompanion.app.data.mission.MissionLink.info.collectAsState()
    // (the MFDs' full page takes the rail's width too: two bezels side by side are bounded by the width)
    val immersive = head == "bullseye" || head == "chart" || route.startsWith("media/view") ||
        (com.bmscompanion.app.ui.screens.mission.MfdFull.on && head == Routes.MISSION)
    // A screen that took the keyboard (chart viewer, bullseye) can leave focus on a composable that is gone,
    // and then a search field cannot be clicked into. Clearing focus on every navigation keeps the fields clickable.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(route) { focusManager.clearFocus(force = true) }
    val knee = Kneeboard.on
    val rail = isMedium() && !immersive && !knee

    // a section by its route, the way every rail press went before the overhaul; [current] is the section on show
    val goRoute: (String, String) -> Unit = { r, current ->
        if (r == Routes.HOME) {
            // Home is the start destination, so this pops the sections off and shows it. It is one navigate and no
            // more: popBackStack + clearBackStack took entries out from under the NavHost while it was still showing
            // them, and navigation-compose then asked a destroyed entry for its ViewModel store. restoreState is off
            // here on purpose â the stack saved under Home is whatever section was open, and restoring it would put
            // that section straight back instead of showing Home.
            nav.navigate(Routes.HOME) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        } else if (r == current) {
            // Re-selecting the current section returns to its main page.
            if (head != r && !nav.popBackStack(r, inclusive = false)) {
                nav.navigate(r) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = false }
                    launchSingleTop = true
                }
            }
        } else {
            nav.navigate(r) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // The Mission section, showing whatever page MissionNav holds now: from one of its own sub-pages (m/…, Screenshots)
    // back to it, else into it. One navigate at most (the NavBackStackEntry gotcha in CLAUDE.md).
    val goMission: (Boolean) -> Unit = { restore ->
        if (ownerRoute == Routes.MISSION) {
            if (head != Routes.MISSION && !nav.popBackStack(Routes.MISSION, inclusive = false)) {
                nav.navigate(Routes.MISSION) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = false }
                    launchSingleTop = true
                }
            }
        } else {
            nav.navigate(Routes.MISSION) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = restore
            }
        }
    }

    val onTab: (Tab) -> Unit = { t ->
        val g = t.group
        if (g == null) goRoute(t.route, ownerRoute)
        else {
            // the section left as it was (an airfield opened from Brief) comes back only to the group it was left in
            val sameGroup = g == MissionNav.group
            if (t.key != currentKey || head != Routes.MISSION) MissionNav.openGroup(g, linkInfo.wdpMode)
            goMission(sameGroup && ownerRoute != Routes.MISSION)
        }
    }
    SideEffect { MissionNav.openRoute = { r -> nav.go(r) } }

    // What the kneeboard's â° offers: the reference sections. The Home hub only leads to them, and nobody browses
    // screenshots from the cockpit, so both are left out.
    // the Mission section as the pilot left it on another device: its settings and the Planner's entries live, where the
    // pilot was when this device becomes active (MissionSync, 1.4.2)
    // (the page the other device was on is already MissionNav's: only the section is opened here)
    com.bmscompanion.app.ui.screens.mission.MissionSyncWatcher(ownerRoute == Routes.MISSION, ready = entry != null) { goMission(false) }

    // a board's sections are the ones it always had: Mission, Reference, Cockpit
    val kneeCurrent = if (head in cockpitHeads) Routes.COCKPIT else ownerRoute
    val kneeSections = kneeTabs.map { t -> KneeboardSection(t.route, t.label, t.icon) { goRoute(t.route, kneeCurrent) } }

    // The sections, as pages the VR program can flip between, and the flipping followed back into the app. Both are
    // no-ops outside a VR board: publishPages is only set where the program offers the API.
    // Only the board with the menu on it publishes the sections as pages; a numbered board publishes its own.
    if (knee && Kneeboard.slot == null) {
        val sections = rememberUpdatedState(kneeSections)
        val shape = Kneeboard.shapes[Kneeboard.shape]
        LaunchedEffect(shape, kneeSections.size) {
            // board 0: the one with the menu on it, whose pages are the sections rather than a board's sheets
            Kneeboard.publishPages?.invoke(0, sections.value.size, shape.w, shape.h)
        }
        LaunchedEffect(Unit) {
            while (true) {
                delay(200)
                val i = Kneeboard.takePage?.invoke() ?: -1
                if (i >= 0) sections.value.getOrNull(i)?.go?.invoke()
            }
        }
    }

    val density = LocalDensity.current
    // How wide the board really is, measured before anything is scaled. On a board the page is then laid out at a
    // few hundred points however many pixels that is (Kneeboard.densityFor), which is what makes the print readable
    // through a headset; everywhere else the platform's own density is used untouched.
    // The system's bars and the camera cut-out, but never the on-screen keyboard (which safeDrawing includes): the
    // keyboard is laid over the app instead of shrinking it, and a field it would cover lifts the app (keyboardLift).
    // (held as they were while the keyboard is up: Android shows its navigation bar with it, rememberSteadyBars)
    val noKeyboard = com.bmscompanion.app.ui.components.rememberSteadyBars()
    BoxWithConstraints(Modifier.fillMaxSize().keyboardLift()) {
    val boardPx = with(density) { maxWidth.toPx() }
    CompositionLocalProvider(
        LocalContentColor provides Hud.Text,
        LocalDensity provides if (knee) Density(Kneeboard.densityFor(boardPx, density.density), density.fontScale) else density,
    ) {
    Row(Modifier.fillMaxSize().hudGround()) {
        if (rail) {
            Column(
                // the insets are this padding's alone: the rail's own would follow the bar the keyboard brings with it
                Modifier.width(76.dp).fillMaxHeight().hudGround()
                    .windowInsetsPadding(noKeyboard.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // What the window itself offers, kept apart from the sections: full screen at the top, where it is
                // out of the way of the list, and the server page at the foot. Neither is a place to navigate to,
                // so neither belongs among the sections — and the gap is what says so.
                val top = railTop
                if (top != null) {
                    Spacer(Modifier.height(6.dp))
                    top()
                    Spacer(Modifier.height(18.dp))
                }
                // By finger the sections are centred in the height, where a thumb reaches them on a tablet; with a
                // mouse they stack from the top under the window keys (the review, 2.10: centred, a tall PC window left
                // 160 px of nothing between Full screen and Home). It scrolls rather than squashes on a short window.
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = if (com.bmscompanion.app.data.Platform.touchFirst) Arrangement.Center else Arrangement.Top,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Plan, Brief and Fly sit in one bracket labelled MISSION: three parts of one section
                    val shown = tabs
                    var i = 0
                    while (i < shown.size) {
                        val t = shown[i]
                        if (t.group != null) {
                            val run = shown.drop(i).takeWhile { it.group != null }
                            // a heading between two hairlines, not a box: the panel groups with rules
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.width(56.dp).height(1.dp).background(Hud.Outline))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "MISSION", color = Hud.TextFaint, fontSize = 12.sp, letterSpacing = 1.2.sp,
                                fontFamily = com.bmscompanion.app.ui.theme.HudFonts.legend, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            )
                            run.forEach { m -> RailItem(m, currentKey == m.key) { onTab(m) } }
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.width(56.dp).height(1.dp).background(Hud.Outline))
                            Spacer(Modifier.height(6.dp))
                            i += run.size
                        } else {
                            RailItem(t, currentKey == t.key) { onTab(t) }
                            i++
                        }
                    }
                    // the pilot's shortcuts (Setup → Mission pages), none until chosen; a Mission page lands in its group
                    RailShortcutItems { r -> if (r == Routes.MISSION) goMission(false) else nav.go(r) }
                }
                val foot = railBottom
                if (foot != null) {
                    Spacer(Modifier.height(18.dp))
                    foot()
                    Spacer(Modifier.height(10.dp))
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline))
        }
        Column(Modifier.weight(1f)) {
            Box(
                Modifier.weight(1f).windowInsetsPadding(noKeyboard.only(WindowInsetsSides.Top))
                    .windowInsetsPadding(noKeyboard.only(if (rail || immersive) WindowInsetsSides.End + WindowInsetsSides.Bottom + (if (immersive) WindowInsetsSides.Start else WindowInsetsSides.End) else WindowInsetsSides.Horizontal)),
            ) {
              // On a kneeboard the page gets the whole board: the â° sections button and the page's own â¯ options
              // float over it and fade out with the mouse. Everywhere else this just draws the page.
              // A numbered board has no chrome at all: the â° is a button, and a board has nothing to press it with.
              KneeboardFrame(enabled = knee, chrome = !immersive && Kneeboard.slot == null, sections = kneeSections, current = kneeCurrent) {
                val slot = Kneeboard.slot
                if (slot != null) {
                    com.bmscompanion.app.ui.board.VrBoardScreen(nav, slot)
                    return@KneeboardFrame
                }
                NavHost(
                    navController = nav,
                    startDestination = Routes.HOME,
                    // No transitions between sections, and that is deliberate. While one fades out, AnimatedContent
                    // goes on composing the page that has just been popped, and navigation-compose then asks that
                    // entry for its ViewModel store: "You cannot access the NavBackStackEntry's ViewModels until it is
                    // added to the NavController's back stack" â an error dialog on the PC, a dead page in a browser,
                    // for anyone who clicked through the sections at a normal pace. Switching instantly cannot race.
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None },
                ) {
                    composable(Routes.HOME) { HomeScreen(nav) }
                    composable(Routes.REFERENCE) { com.bmscompanion.app.ui.screens.ReferenceScreen(nav) }
                    // still their own routes, so every link that opens an aircraft, a threat or an airfield works
                    composable(Routes.ARSENAL) { ArsenalScreen(nav) }
                    composable(Routes.THREATS) { ThreatsScreen(nav) }
                    composable(
                        "hangar?aircraft={aircraft}&load={load}&theater={theater}&skin={skin}",
                        arguments = listOf("aircraft", "load", "theater", "skin").map { navArgument(it) { defaultValue = "" } },
                    ) {
                        fun arg(k: String) = it.arguments?.getString(k).orEmpty()
                        com.bmscompanion.app.ui.screens.HangarScreen(nav, arg("aircraft"), arg("load"), arg("theater"), arg("skin").toIntOrNull() ?: 0)
                    }
                    composable(Routes.AIRPORTS) { AirportsScreen(nav) }
                    composable(Routes.COCKPIT) { CockpitHubScreen(nav) }
                    composable(Routes.MISSION) { com.bmscompanion.app.ui.screens.mission.MissionScreen(nav) }
                    composable(Routes.MEDIA) { com.bmscompanion.app.ui.screens.MediaScreen(nav) }
                    composable(Routes.SETUP) { com.bmscompanion.app.ui.screens.SetupScreen(nav) }
                    composable(Routes.CONFIG) { com.bmscompanion.app.ui.screens.ConfigScreen(nav) }
                    composable(Routes.COMMAND) { commandSection?.invoke(nav) }
                    composable("media/view?name={name}", arguments = listOf(navArgument("name") { defaultValue = "" })) {
                        com.bmscompanion.app.ui.screens.MediaViewerScreen(nav, it.arguments?.getString("name").orEmpty())
                    }
                    composable(
                        "m/airport/{theater}/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { AirportDetailRoute(nav, it.arguments?.getString("theater").orEmpty(), it.arguments?.getInt("id") ?: 0) }
                    composable(
                        "m/groundchart/{theater}/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { GroundChartRoute(nav, it.arguments?.getString("theater").orEmpty(), it.arguments?.getInt("id") ?: 0) }
                    composable("m/weapon/{key}") { WeaponDetailRoute(nav, it.arguments?.getString("key").orEmpty()) }
                    composable("m/threat/{id}") { ThreatDetailRoute(nav, it.arguments?.getString("id").orEmpty()) }
                    // one half of the cockpit kneeboard, large (the Kneeboards page and the Dashboard's card open it)
                    composable("m/kneeboardview?k={k}", arguments = listOf(navArgument("k") { defaultValue = "0" })) {
                        com.bmscompanion.app.ui.screens.mission.CockpitKneeboardViewer(nav, it.arguments?.getString("k")?.toIntOrNull() ?: 0)
                    }
                    // a design of the briefing pages, large (the Kneeboards page's PREVIEW keys open it)
                    composable("m/briefdesign?d={d}", arguments = listOf(navArgument("d") { defaultValue = "" })) {
                        com.bmscompanion.app.ui.screens.mission.BriefDesignViewer(nav, it.arguments?.getString("d").orEmpty())
                    }
                    composable("aircraft/{key}") { AircraftDetailRoute(nav, it.arguments?.getString("key").orEmpty()) }
                    composable("weapon/{key}") { WeaponDetailRoute(nav, it.arguments?.getString("key").orEmpty()) }
                    composable("threat/{id}") { ThreatDetailRoute(nav, it.arguments?.getString("id").orEmpty()) }
                    composable("ency/{key}") { EncyDetailRoute(nav, it.arguments?.getString("key").orEmpty()) }
                    composable(
                        "airport/{theater}/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { AirportDetailRoute(nav, it.arguments?.getString("theater").orEmpty(), it.arguments?.getInt("id") ?: 0) }
                    composable(
                        "groundchart/{theater}/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { GroundChartRoute(nav, it.arguments?.getString("theater").orEmpty(), it.arguments?.getInt("id") ?: 0) }
                    composable("hotas/{ac}") { HotasScreen(nav, it.arguments?.getString("ac") ?: "f16") }
                    composable(Routes.CHECKLISTS) { ChecklistsScreen(nav) }
                    composable("checklist/{id}") { ChecklistScreen(nav, it.arguments?.getString("id").orEmpty()) }
                    composable(Routes.COMMS) { CommsScreen(nav) }
                    composable(Routes.HARM) { HarmRwrScreen(nav) }
                    // a tab of it by number (0 ALIC codes, 1 HARM modes, 2 RWR emitters, 3 RWR symbols, 4 RWR controls)
                    composable("${Routes.HARM}/{tab}") { HarmRwrScreen(nav, it.arguments?.getString("tab")?.toIntOrNull() ?: 0) }
                    composable(Routes.GALLEY) { com.bmscompanion.app.ui.screens.GalleyScreen(nav) }
                    composable(Routes.ENCY) { EncyclopediaScreen(nav) }
                    composable(Routes.BULLSEYE) { BullseyeScreen(nav) }
                    composable(Routes.TOOLS) { ToolsScreen(nav) }
                    composable(Routes.FAVORITES) { FavoritesScreen(nav) }
                    composable(Routes.ABOUT) { AboutScreen(nav) }
                    composable(
                        "chart?file={file}&title={title}&pages={pages}&start={start}&set={set}&id={id}",
                        arguments = listOf(
                            navArgument("file") { defaultValue = "" },
                            navArgument("title") { defaultValue = "" },
                            navArgument("pages") { defaultValue = "0" },
                            navArgument("start") { defaultValue = "1" },
                            navArgument("set") { defaultValue = "" },
                            navArgument("id") { defaultValue = "0" },
                        ),
                    ) {
                        com.bmscompanion.app.ui.screens.ChartViewerScreen(
                            nav,
                            it.arguments?.getString("file").orEmpty(),
                            it.arguments?.getString("title").orEmpty(),
                            it.arguments?.getString("pages")?.toIntOrNull() ?: 0,
                            it.arguments?.getString("start")?.toIntOrNull() ?: 1,
                            it.arguments?.getString("set").orEmpty(),
                            it.arguments?.getString("id")?.toIntOrNull() ?: 0,
                        )
                    }
                    composable("search?q={q}", arguments = listOf(navArgument("q") { defaultValue = "" })) {
                        SearchScreen(nav, it.arguments?.getString("q").orEmpty())
                    }
                }
              }
              // the cockpit's kneeboard pages being written (at PRINT, Upd Kneeboard), top middle, on every page
              if (!immersive && !knee) KneeboardBusyPill(Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
              // A newer version, said once in the corner and nowhere else until it is wanted.
              if (!immersive && !knee) {
                com.bmscompanion.app.ui.components.UpdateIcon(
                    onClick = { nav.go(Routes.ABOUT) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 10.dp),
                )
              }
            }
            if (!rail && !immersive && !knee) {
                // the phone's bar: a rule on top, one item per section, the lit one amber with a bar on its top edge
                Column(Modifier.fillMaxWidth().hudPlate()) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
                    Row(
                        Modifier.fillMaxWidth().windowInsetsPadding(noKeyboard.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).height(56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEach { t -> BarItem(t, currentKey == t.key, Modifier.weight(1f)) { onTab(t) } }
                        barWindowKeys?.invoke()
                    }
                }
            }
        }
    }
    // the Planner's file windows on a device that is not the BMS PC's own window: the PC's folders, over everything
    com.bmscompanion.app.ui.screens.wdp.PcFileWindowHost()
}
}
}

/**
 * One place on the rail: icon over legend. Lit = a thin brass bar at the rail's outer edge and a brighter icon and
 * legend; no plate and no filled colour (the panel stays flat and muted).
 */
@Composable
private fun RailItem(t: Tab, selected: Boolean, onClick: () -> Unit) {
    val ink = if (selected) Hud.Text else Hud.TextDim
    val iconInk = androidx.compose.ui.graphics.lerp(ink, railInk(t.key), if (selected) 0.7f else 0.45f)
    val bar = Hud.Amber
    Column(
        Modifier.padding(vertical = 2.dp).width(64.dp).heightIn(min = 56.dp)
            .clip(RoundedCornerShape(3.dp))
            .then(
                if (selected) Modifier.drawBehind {
                    drawRect(bar, size = size.copy(width = 2.dp.toPx()))
                } else Modifier,
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(t.icon, t.label, tint = iconInk, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        // seven sections across a phone leave ~56 dp each: a legend wider than its item steps down half a point at a
        // time (to 10.5 sp) rather than running into the next one ("COMMAND REFERENCE")
        val sp = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(12f) }
        Text(
            t.label.uppercase(), color = ink, style = railLegend().copy(fontSize = sp.floatValue.sp, letterSpacing = 0.4.sp), maxLines = 1, softWrap = false,
            onTextLayout = { if (it.hasVisualOverflow && sp.floatValue > 10.5f) sp.floatValue -= 0.5f },
        )
    }
}

/**
 * The rail's and the phone bar's legends: Barlow Condensed 600 capitals at 12 sp, tracked 0.8 (the review, 2.8) — engraved
 * like the page keys, and narrow enough that seven fit a phone's bar without two touching ("COMMAND" beside "REFERENCE").
 */
@Composable
fun railLegend(): androidx.compose.ui.text.TextStyle =
    com.bmscompanion.app.ui.theme.LocalExtra.current.legend.copy(fontSize = 12.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold)

/** One place on the phone's bar: icon over legend; lit = a thin brass bar on the top edge and a brighter legend. */
@Composable
private fun BarItem(t: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (selected) Hud.Text else Hud.TextDim
    val iconInk = androidx.compose.ui.graphics.lerp(ink, railInk(t.key), if (selected) 0.7f else 0.45f)
    val bar = Hud.Amber
    Column(
        modifier.fillMaxHeight()
            .then(
                if (selected) Modifier.drawBehind {
                    drawRect(bar, size = size.copy(height = 2.dp.toPx()))
                } else Modifier,
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(t.icon, t.label, tint = iconInk, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        // seven sections across a phone leave ~56 dp each: a legend wider than its item steps down half a point at a
        // time (to 10.5 sp) rather than running into the next one ("COMMAND REFERENCE")
        val sp = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(12f) }
        Text(
            t.label.uppercase(), color = ink, style = railLegend().copy(fontSize = sp.floatValue.sp, letterSpacing = 0.4.sp), maxLines = 1, softWrap = false,
            onTextLayout = { if (it.hasVisualOverflow && sp.floatValue > 10.5f) sp.floatValue -= 0.5f },
        )
    }
}
