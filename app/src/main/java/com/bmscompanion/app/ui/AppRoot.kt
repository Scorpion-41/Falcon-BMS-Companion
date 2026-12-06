package com.bmscompanion.app.ui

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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Density
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
 * The Command section (the campaign and TE editor), set by the PC entry point only. It reads and writes the BMS PC's
 * own files in-process, so Android and the browser never set it and never list the section.
 */
var commandSection: (@Composable (NavHostController) -> Unit)? = null

/** Whether the Command section is listed now: the PC sets it while its window reads Falcon BMS on this PC ("This PC"). */
val commandShown = androidx.compose.runtime.mutableStateOf(true)

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val allTabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Default.Home),
    Tab(Routes.MISSION, "Mission", Icons.Default.MyLocation),
    // the campaign editor: listed only where the platform set commandSection (the PC's own window)
    Tab(Routes.COMMAND, "Command", Icons.Default.Flag),
    // Arsenal, Threats and Airfields are one section: all three are reference rather than anything live, and three
    // rail entries for them crowded out the sections that do change. See ReferenceScreen.
    Tab(Routes.REFERENCE, "Reference", Icons.Default.MenuBook),
    Tab(Routes.COCKPIT, "Cockpit", Icons.Default.Speed),
    Tab(Routes.MEDIA, "Media", Icons.Default.PhotoLibrary),
    Tab(Routes.SETUP, "Setup", Icons.Default.Settings),
    Tab(Routes.CONFIG, "Config", Icons.Default.Tune),
)

/**
 * The sections this pilot has. Config edits Falcon BMS's own settings files, so it is off until it is asked for on
 * Setup → Mission pages: nobody meets it by wandering into it. (The weather and the data cartridge live on the
 * Mission section's Editor tab instead, each behind its own backup.)
 */
private val tabs: List<Tab>
    get() = allTabs.filter {
        (it.route != Routes.CONFIG || com.bmscompanion.app.ui.screens.mission.MissionTabPrefs.showConfig) &&
            (it.route != Routes.COMMAND || (commandSection != null && commandShown.value))
    }

private val tabOwner = mapOf(
    "aircraft" to Routes.REFERENCE, "weapon" to Routes.REFERENCE, "arsenal" to Routes.REFERENCE,
    "threat" to Routes.REFERENCE, "harm" to Routes.REFERENCE, "encyclopedia" to Routes.REFERENCE,
    "ency" to Routes.REFERENCE, "threats" to Routes.REFERENCE,
    "airport" to Routes.REFERENCE, "groundchart" to Routes.REFERENCE, "airports" to Routes.REFERENCE,
    "hotas" to Routes.COCKPIT, "checklists" to Routes.COCKPIT, "checklist" to Routes.COCKPIT, "comms" to Routes.COCKPIT,
    "bullseye" to Routes.COCKPIT, "tools" to Routes.COCKPIT,
    // "m/..." = reference pages opened from the Mission section; they stay under the Mission tab
    "m" to Routes.MISSION,
)

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

@Composable
fun AppRoot(startRoute: String? = null, nav: NavHostController = rememberNavController()) {
    androidx.compose.runtime.LaunchedEffect(startRoute) { if (startRoute != null) nav.navigate(startRoute) }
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
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Routes.HOME
    val head = route.substringBefore('/').substringBefore('?')
    val currentTab = tabs.firstOrNull { it.route == head }?.route ?: tabOwner[head] ?: Routes.HOME
    // (the MFDs' full page takes the rail's width too: two bezels side by side are bounded by the width)
    val immersive = head == "bullseye" || head == "chart" || route.startsWith("media/view") ||
        (com.bmscompanion.app.ui.screens.mission.MfdFull.on && head == Routes.MISSION)
    // A screen that took the keyboard (chart viewer, bullseye) can leave focus on a composable that is gone,
    // and then a search field cannot be clicked into. Clearing focus on every navigation keeps the fields clickable.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(route) { focusManager.clearFocus(force = true) }
    val knee = Kneeboard.on
    val rail = isMedium() && !immersive && !knee

    val onTab: (String) -> Unit = { r ->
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
        } else if (r == currentTab) {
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

    // What the kneeboard's â° offers: the reference sections. The Home hub only leads to them, and nobody browses
    // screenshots from the cockpit, so both are left out.
    // the Mission section as the pilot left it on another device: its settings and the Planner's entries live, where the
    // pilot was when this device becomes active (MissionSync, 1.4.2)
    com.bmscompanion.app.ui.screens.mission.MissionSyncWatcher(currentTab == Routes.MISSION) { onTab(Routes.MISSION) }

    val kneeSections = tabs.filter { it.route != Routes.HOME && it.route != Routes.MEDIA && it.route != Routes.CONFIG && it.route != Routes.SETUP }
        .map { t -> KneeboardSection(t.route, t.label, t.icon) { onTab(t.route) } }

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
    Row(Modifier.fillMaxSize().background(Hud.Bg)) {
        if (rail) {
            NavigationRail(
                containerColor = Hud.Surface,
                // the insets are this padding's alone: the rail's own would follow the bar the keyboard brings with it
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.fillMaxHeight().windowInsetsPadding(noKeyboard.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)),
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
                // Centred, not stacked from the top. Top-aligned, the first section sits in the very corner of the
                // screen — the hardest place on a display to hit with a mouse and the easiest to miss with a thumb —
                // and the rail is mostly empty below it. Centring puts every section within reach of the middle.
                // It scrolls rather than squashes on a short window, where the sections need more height than there is.
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    tabs.forEach { t ->
                        NavigationRailItem(
                            // Room between one section and the next: the label of one sat directly under the icon
                            // of the next, and on a rail of eight sections that reads as one column of text.
                            modifier = Modifier.padding(vertical = 5.dp),
                            selected = currentTab == t.route,
                            onClick = { onTab(t.route) },
                            icon = { Icon(t.icon, t.label) },
                            label = { Text(t.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = Hud.Bg, indicatorColor = Hud.Amber,
                                selectedTextColor = Hud.Amber, unselectedIconColor = Hud.TextDim, unselectedTextColor = Hud.TextDim,
                            ),
                        )
                    }
                    // the pilot's shortcuts (Setup → Mission pages), none until chosen
                    RailShortcutItems { r -> if (r == Routes.MISSION) onTab(r) else nav.go(r) }
                }
                val foot = railBottom
                if (foot != null) {
                    Spacer(Modifier.height(18.dp))
                    foot()
                    Spacer(Modifier.height(10.dp))
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline.copy(alpha = 0.5f)))
        }
        Column(Modifier.weight(1f)) {
            Box(
                Modifier.weight(1f).windowInsetsPadding(noKeyboard.only(WindowInsetsSides.Top))
                    .windowInsetsPadding(noKeyboard.only(if (rail || immersive) WindowInsetsSides.End + WindowInsetsSides.Bottom + (if (immersive) WindowInsetsSides.Start else WindowInsetsSides.End) else WindowInsetsSides.Horizontal)),
            ) {
              // On a kneeboard the page gets the whole board: the â° sections button and the page's own â¯ options
              // float over it and fade out with the mouse. Everywhere else this just draws the page.
              // A numbered board has no chrome at all: the â° is a button, and a board has nothing to press it with.
              KneeboardFrame(enabled = knee, chrome = !immersive && Kneeboard.slot == null, sections = kneeSections, current = currentTab) {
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
              // the cockpit's kneeboard pages being written (EZBoards, Upd Kneeboard), top middle, on every page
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
                NavigationBar(containerColor = Hud.Surface, tonalElevation = 0.dp, windowInsets = noKeyboard.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = currentTab == t.route,
                            onClick = { onTab(t.route) },
                            icon = { Icon(t.icon, t.label) },
                            label = { Text(t.label, maxLines = 1, softWrap = false, fontSize = 11.sp, letterSpacing = 0.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Hud.Bg, indicatorColor = Hud.Amber,
                                selectedTextColor = Hud.Amber, unselectedIconColor = Hud.TextDim, unselectedTextColor = Hud.TextDim,
                            ),
                        )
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
