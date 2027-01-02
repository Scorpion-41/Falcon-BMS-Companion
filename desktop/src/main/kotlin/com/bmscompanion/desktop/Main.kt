package com.bmscompanion.desktop

import com.bmscompanion.app.ui.theme.hudGround
import com.bmscompanion.app.ui.theme.hudPlate
import com.bmscompanion.app.ui.theme.TextSize
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.AppRoot
import com.bmscompanion.app.ui.theme.BmsTheme
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.bridge.SelfTest
import com.bmscompanion.desktop.ui.ExitDialog
import com.bmscompanion.desktop.ui.ServerScreen
import com.bmscompanion.desktop.ui.exitCosts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

/**
 * BMS Companion for Windows: one program with the app, the part that reads Falcon BMS, and the server for phones, tablets,
 * browsers and client PCs. One window that is either the light server page or the full app, plus a tray icon.
 *
 * Arguments: `--autostart` (what Start with Windows registers: the Start minimized setting decides, and a copy already
 * running is left alone), `--minimized` (the window starts minimized on the taskbar; so does Windows' own `start /min`
 * or a shortcut set to Run: Minimized), `--show` (shown, whatever Start minimized says), `--tray` (no window, only the
 * tray icon; what Start with Windows registered before 1.4.1); `--route <route>` (or env BMSC_ROUTE) opens a route in
 * the app, shown. See [AutoStart.launch]. Developer checks: `--selftest out.txt`, `--dumpstrings out.txt` (`SelfTest`).
 */
fun main(args: Array<String>) {
    Repo.init()
    // before anything has drawn: Skia builds its graphics context with the first window and never revisits it
    PcConfig.applyRenderer()
    // the VR board page is the PC's own: it exists only where there is a mouse to set the boards up with
    com.bmscompanion.app.ui.screens.mission.vrBoardsPane = { com.bmscompanion.app.ui.screens.mission.MissionVrBoardsPane() }
    com.bmscompanion.app.ui.railTop = railFullScreen
    com.bmscompanion.app.ui.railBottom = railServerPage
    // a window narrowed under 600 dp has no rail: the same three keys behind a ⋮ at the end of the bottom bar
    com.bmscompanion.app.ui.barWindowKeys = barWindowKeys
    // the campaign editor: a section of the PC's own window only (it works on this PC's files in-process)
    com.bmscompanion.app.ui.commandSection = { nav -> com.bmscompanion.desktop.ui.command.CommandSection(nav) }
    // the Planner's type in Arial hinted onto whole pixels, as GDI sets WDP's (WdpType); the headless checks draw it so too
    com.bmscompanion.app.ui.screens.wdp.WdpType.face = com.bmscompanion.desktop.bridge.wdpFace()
    com.bmscompanion.app.ui.screens.wdp.WdpType.platform = com.bmscompanion.desktop.bridge.crispType()
    // the screen's faces (Barlow, from the app's assets on the classpath); before the checks, so the renders show them
    loadHudFonts()
    // dark, light or as Windows is set (Setup's Appearance), before the first window; a check draws dark (SelfTest)
    com.bmscompanion.app.ui.theme.AppLook.systemChanged(DarkTitleBar.systemLight())
    com.bmscompanion.app.ui.theme.AppLook.load()
    com.bmscompanion.app.ui.theme.TextSize.load()
    PcLog.install() // there is no console here: a failure that reaches nobody goes to the log in the settings folder
    if (SelfTest.run(args)) exitProcess(0)
    val startRoute = args.indexOf("--route").takeIf { it >= 0 }?.let { args.getOrNull(it + 1) } ?: System.getenv("BMSC_ROUTE")
    // shown, minimized on the taskbar or only in the tray: the arguments, Windows' STARTUPINFO, then Start minimized
    val launch = AutoStart.launch(args, startRoute)
    val trayStart = launch.show == AutoStart.Show.TRAY
    // one copy per user: a second start shows the running one (one asked to stay out of the way — a start with
    // Windows, --minimized, start /min — leaves it alone)
    if (!SingleInstance.acquire(quiet = launch.quiet) { ShowRequests.value++ }) { PcUpdate.alive(); exitProcess(0) }
    // what the last update came to; one that was cut short is undone first, by the helper, which starts the program again
    com.bmscompanion.app.data.update.Updates.sayLast(PcUpdate.atStart { exitProcess(0) })
    AutoStart.startMinimizedOnce(launch.show == AutoStart.Show.MINIMIZED)
    // Start with Windows: the Run value points at this copy (the portable zip can be moved)
    AutoStart.refreshAtStart()
    if (launch.show != AutoStart.Show.SHOWN) com.bmscompanion.desktop.bridge.BridgeLog.info("Started ${launch.show.name.lowercase()}: ${launch.why}")

    // Once per version, and only now that this is known to be the only copy running: what the version being
    // replaced left behind is thrown out (its cached installer, its stale lock, its rendered pages), while
    // everything the pilot set up — the Dashboard layouts, the VR boards, the folders — is left exactly as it is.
    Housekeeping.sweep()

    com.bmscompanion.app.data.Platform.imageActions = pcImageActions(PcConfig.readsBms)
    com.bmscompanion.app.data.Platform.openUrl = { SystemTools.openUrl(it) }
    com.bmscompanion.app.data.Platform.fetchText = { url -> fetchTextFromWeb(url) }
    com.bmscompanion.app.data.Platform.installer = PcInstaller
    com.bmscompanion.app.data.Platform.nowMillis = { System.currentTimeMillis() }
    com.bmscompanion.app.data.Platform.encodePng = ::skiaPng
    com.bmscompanion.app.data.Platform.encodeJpeg = ::skiaJpeg
    com.bmscompanion.app.data.Platform.decodeImage = ::skiaDecode
    // the Hangar's 3-D view: its triangles in one Skia call
    com.bmscompanion.app.data.Platform.drawMesh = SkiaMesh::draw
    com.bmscompanion.app.data.Platform.imageFromArgb = SkiaMesh::imageFromArgb
    PcCare.install()
    // the Planner's Open and Save: Windows' own file dialog while this window reads Falcon BMS on this PC
    com.bmscompanion.app.data.PcFiles.native = PcFileDialogs
    // an installer left behind by an update that has already happened is a few hundred megabytes of nothing
    com.bmscompanion.app.data.update.Updates.tidyCache()
    runCatching { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()) } // native folder dialogs
    PcServices.apply()

    application {
        var windowOpen by remember { mutableStateOf(!trayStart) }
        LaunchedEffect(Unit) { PcUpdate.alive() }
        val showRequest by ShowRequests.collectAsState()
        LaunchedEffect(showRequest) { if (showRequest > 0) windowOpen = true }
        val tray = rememberTrayState()
        // the Command section is listed only while this window reads Falcon BMS on this PC
        LaunchedEffect(Unit) {
            com.bmscompanion.app.data.mission.MissionLink.mode.collect { com.bmscompanion.app.ui.commandShown.value = it == com.bmscompanion.app.data.mission.LinkMode.LOCAL }
        }
        var trayNoticeShown by remember { mutableStateOf(false) }

        PcInstaller.exit = ::exitApplication

        // the tray's Exit, and the window's × where it ends the program: at once, unless edits would be lost
        fun exitOrAsk() {
            val lost = com.bmscompanion.desktop.ui.editsLost()
            if (lost == null) exitApplication()
            else { ExitAsked.value = lost; windowOpen = true; ShowRequests.value++ }
        }

        fun closeWindow() {
            if (PcConfig.closeToTray) {
                ExitAsked.value = null // a question left open is answered: not now
                windowOpen = false
                if (!trayNoticeShown) {
                    trayNoticeShown = true
                    tray.sendNotification(Notification("BMS Companion is still running", "It keeps serving your devices. Use the tray icon to open it or exit.", Notification.Type.Info))
                }
            } else exitOrAsk()
        }

        Tray(
            icon = rememberVectorPainter(AppIcon),
            state = tray,
            tooltip = "BMS Companion ${com.bmscompanion.app.AppVersion.NAME}",
            onAction = { windowOpen = true; ShowRequests.value++ },
            menu = {
                Item("Open BMS Companion", onClick = { windowOpen = true; ShowRequests.value++ })
                Separator()
                CheckboxItem("Server page", checked = PcConfig.mode == PcMode.SERVER, onCheckedChange = { PcConfig.switchTo(PcMode.SERVER); windowOpen = true; ShowRequests.value++ })
                CheckboxItem("Full app", checked = PcConfig.mode == PcMode.APP, onCheckedChange = { PcConfig.switchTo(PcMode.APP); windowOpen = true; ShowRequests.value++ })
                Separator()
                CheckboxItem("Browser access", checked = PcConfig.webEnabled, onCheckedChange = { PcConfig.setWeb(it) })
                Separator()
                Item("Exit", onClick = ::exitOrAsk)
            },
        )

        // kept outside the window so leaving or entering full screen (which recreates the window) keeps the app's place
        val nav = rememberNavController()
        val owner = remember { WindowOwner() }
        // a developer's measuring tour (BMSC_TOUR); nothing in a pilot's copy
        if (Tour.on) LaunchedEffect(Unit) { Tour.run(nav, window = { windowOpen = it }, exit = ::exitApplication) }
        PcCare.Watch(windowOpen, exit = ::exitApplication)
        if (windowOpen) MainWindow(startRoute, nav, owner, showRequest, onClose = ::closeWindow)
    }
}

/** Incremented to bring the window to the front (second start, tray icon). */
private val ShowRequests = MutableStateFlow(0)

/** What an exit asked for now would cost: the window asks with it ([ExitDialog]); null while nothing is asked. */
private val ExitAsked = MutableStateFlow<String?>(null)

/**
 * A picture the app drew, as PNG bytes, through Skia (Platform.encodePng: the Planner's Upd Kneeboard draws each
 * page and hands it to the kneeboard writer this way). The developer checks that print set the same function.
 */
fun skiaPng(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray? = runCatching {
    org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap()).use { it.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes }
}.getOrNull()

/** A picture as JPEG bytes (Platform.encodeJpeg: the Planner's Save Map and the airport schedule, as WDP saves them). */
fun skiaJpeg(image: androidx.compose.ui.graphics.ImageBitmap, quality: Int): ByteArray? = runCatching {
    org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap()).use { it.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, quality.coerceIn(0, 100))?.bytes }
}.getOrNull()

/** A picture file's bytes as a picture (Platform.decodeImage: a plan picture picked on the PC). */
fun skiaDecode(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

/** Lifecycle and view models of the app, shared by the window before and after switching full screen. */
private class WindowOwner : LifecycleOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore = ViewModelStore()
}

@Composable
private fun ApplicationScope.MainWindow(startRoute: String?, nav: NavHostController, owner: WindowOwner, showRequest: Int, onClose: () -> Unit) {
    // A minimized start (AutoStart.launch): only the first window of this run, never one reopened from the tray or
    // recreated for full screen. It is made minimized while still hidden, told not to take the focus, and only then
    // shown, so Windows puts it on the taskbar (SW_SHOWMINNOACTIVE) and the program in front keeps the keyboard.
    val startMinimized = remember { AutoStart.consumeMinimized() }
    var visibleNow by remember { mutableStateOf(!startMinimized) }
    if (startMinimized) LaunchedEffect(Unit) {
        // the window's own effect below shows it; this is only the safety net should that never run
        kotlinx.coroutines.delay(3000)
        visibleNow = true
    }
    val normalState = rememberWindowState(
        placement = if (Repo.getInt("pc_win_max", 0) == 1) WindowPlacement.Maximized else WindowPlacement.Floating,
        isMinimized = startMinimized,
        position = Repo.getInt("pc_win_x", Int.MIN_VALUE).let { x ->
            val y = Repo.getInt("pc_win_y", 0)
            // (a window last closed on a screen that is no longer there opens in the middle of the one that is)
            if (x == Int.MIN_VALUE || !onAScreen(x, y, Repo.getInt("pc_win_w", 1360))) WindowPosition(Alignment.Center) else WindowPosition(x.dp, y.dp)
        },
        size = DpSize(Repo.getInt("pc_win_w", 1360).dp, Repo.getInt("pc_win_h", 880).dp),
    )
    var fullscreenBounds by remember { mutableStateOf<java.awt.Rectangle?>(null) }
    var fullscreen by remember { mutableStateOf(false) }

    key(fullscreen) {
        val fsBounds = fullscreenBounds
        val state = if (fullscreen && fsBounds != null) {
            rememberWindowState(placement = WindowPlacement.Floating, position = WindowPosition(fsBounds.x.dp, fsBounds.y.dp), size = DpSize(fsBounds.width.dp, fsBounds.height.dp))
        } else normalState
        var windowRef by remember { mutableStateOf<java.awt.Window?>(null) }

        fun toggleFullscreen() {
            if (!fullscreen) fullscreenBounds = windowRef?.graphicsConfiguration?.bounds ?: return
            fullscreen = !fullscreen
        }

        Window(
            onCloseRequest = onClose,
            state = state,
            visible = visibleNow,
            title = "BMS Companion ${com.bmscompanion.app.AppVersion.NAME}",
            icon = rememberVectorPainter(AppIcon),
            undecorated = fullscreen,
            resizable = !fullscreen,
            alwaysOnTop = WindowControls.alwaysOnTop,
            onPreviewKeyEvent = { e ->
                when {
                    e.type == KeyEventType.KeyDown && e.key == Key.F11 -> { toggleFullscreen(); true }
                    // the MFDs' full page is left first, then the window's full screen
                    e.type == KeyEventType.KeyDown && e.key == Key.Escape && com.bmscompanion.app.ui.screens.mission.MfdFull.on -> {
                        com.bmscompanion.app.ui.screens.mission.MfdFull.on = false; true
                    }
                    // Escape in full screen closes what is open in the Planner first, as it does in a window: one of
                    // WDP's own windows or message boxes takes it itself (its Cancel), a Planner window (Open mission,
                    // Print, the Guide…) is closed here; only then does Escape leave full screen
                    e.type == KeyEventType.KeyDown && e.key == Key.Escape && fullscreen -> when {
                        // the file window of a PC linked to another is a dialog, and Escape is its Cancel
                        com.bmscompanion.app.data.PcFiles.isBrowsing -> false
                        com.bmscompanion.app.ui.screens.wdp.WdpDialogs.stack.isNotEmpty() -> false
                        com.bmscompanion.app.ui.screens.wdp.PlannerWindows.isOpen -> { com.bmscompanion.app.ui.screens.wdp.PlannerWindows.close(); true }
                        // the Mission weather page's profile line being drawn: Escape finishes it
                        com.bmscompanion.app.ui.screens.editor.WxProfile.drawing -> { com.bmscompanion.app.ui.screens.editor.WxProfile.escape(); true }
                        else -> { toggleFullscreen(); true }
                    }
                    else -> UiScale.handleKey(e)
                }
            },
        ) {
            LaunchedEffect(Unit) {
                windowRef = window
                window.minimumSize = java.awt.Dimension(560, 600)
                if (!fullscreen) DarkTitleBar.apply(window, !com.bmscompanion.app.ui.theme.HudSkin.light)
                // what shows before the first frame and while the window is resized
                if (com.bmscompanion.app.ui.theme.HudSkin.light || com.bmscompanion.app.ui.theme.HudSkin.olive) window.background = java.awt.Color(com.bmscompanion.app.ui.theme.AppLook.ground)
                if (!visibleNow) {
                    // AWT shows an iconified frame SW_SHOWMINNOACTIVE when it may not ask for the focus
                    window.isAutoRequestFocus = false
                    visibleNow = true
                    kotlinx.coroutines.delay(1500)
                    // from now on a second start or the tray brings it to the front as before
                    window.isAutoRequestFocus = true
                }
            }
            // the look changed while the window shows (Setup's Appearance): its title bar follows at once
            LaunchedEffect(Unit) {
                var first = true
                androidx.compose.runtime.snapshotFlow { com.bmscompanion.app.ui.theme.HudSkin.light to com.bmscompanion.app.ui.theme.AppLook.ground }.collect { (light, ground) ->
                    if (first) { first = false; return@collect }
                    if (!fullscreen) DarkTitleBar.apply(window, !light, redraw = true)
                    window.background = java.awt.Color(ground)
                }
            }
            // Follow system: Windows' own app mode, looked at now and then while that is the choice
            val lookMode = com.bmscompanion.app.ui.theme.AppLook.mode
            LaunchedEffect(lookMode) {
                while (lookMode == com.bmscompanion.app.ui.theme.LookMode.SYSTEM) {
                    com.bmscompanion.app.ui.theme.AppLook.systemChanged(DarkTitleBar.systemLight())
                    kotlinx.coroutines.delay(5_000)
                }
            }
            DisposableEffect(Unit) { onDispose { PcCare.minimized = false } }
            LaunchedEffect(state) { snapshotFlow { state.isMinimized }.collect { PcCare.minimized = it } }
            LaunchedEffect(showRequest) {
                if (showRequest == 0) return@LaunchedEffect
                if (state.isMinimized) state.isMinimized = false
                // Windows only lets a background program take focus briefly on top
                window.isAlwaysOnTop = true
                window.toFront()
                window.requestFocus()
                window.isAlwaysOnTop = WindowControls.alwaysOnTop
            }
            if (!fullscreen) LaunchedEffect(state) {
                // remember size, position and maximized state (debounced while the user drags)
                snapshotFlow { Triple(state.placement, state.position, state.size) }.debounce(500).collect { (placement, pos, size) ->
                    // minimized, Windows parks a window far off screen: nothing worth keeping
                    if (state.isMinimized) return@collect
                    Repo.putInt("pc_win_max", if (placement == WindowPlacement.Maximized) 1 else 0)
                    if (placement == WindowPlacement.Floating) {
                        if (pos is WindowPosition.Absolute) { Repo.putInt("pc_win_x", pos.x.value.toInt()); Repo.putInt("pc_win_y", pos.y.value.toInt()) }
                        Repo.putInt("pc_win_w", size.width.value.toInt()); Repo.putInt("pc_win_h", size.height.value.toInt())
                    }
                }
            }
            var pendingRoute by remember { mutableStateOf<String?>(null) }
            val exitAsked by ExitAsked.collectAsState()
            val scope = rememberCoroutineScope()
            val actions = remember(fullscreen) {
                PcActions(
                    switchToServer = { PcConfig.switchTo(PcMode.SERVER) }, toggleFullscreen = ::toggleFullscreen, isFullscreen = { fullscreen },
                    exit = { scope.launch { exitCosts().let { if (it == null) exitApplication() else ExitAsked.value = it } } },
                )
            }
            CompositionLocalProvider(
                LocalLifecycleOwner provides owner,
                LocalViewModelStoreOwner provides owner,
                LocalPcActions provides actions,
                // follows where Falcon BMS runs (download on a client, open the folder with BMS here)
                com.bmscompanion.app.data.LocalImageActions provides pcImageActions(PcConfig.readsBms),
            ) {
                Scaled {
                    when (PcConfig.mode) {
                        PcMode.SERVER -> ServerScreen(
                            onOpenApp = { PcConfig.switchTo(PcMode.APP) },
                            // "What's new" on the update card: the full app, opened on About, where the release notes are
                            onOpenAbout = { pendingRoute = "about"; PcConfig.switchTo(PcMode.APP) },
                            // the app's navigation graph only exists in APP mode, so the route is opened once it is composed
                            onUseAsClient = { PcConfig.useBmsOnThisPc(false); pendingRoute = "mission"; PcConfig.switchTo(PcMode.APP) },
                            onHide = onClose,
                        )
                        PcMode.APP -> AppMode(startRoute, nav, pendingRoute) { pendingRoute = null }
                    }
                    exitAsked?.let { ExitDialog(it, onExit = ::exitApplication, onCancel = { ExitAsked.value = null }) }
                }
            }
        }
    }
}

/** The full app, with the window's own buttons at the bottom of the navigation rail. */
@Composable
private fun AppMode(startRoute: String?, nav: NavHostController, pendingRoute: String? = null, onRouteOpened: () -> Unit = {}) {
    val actions = LocalPcActions.current
    // a route asked for while the server page was showing (e.g. "use this PC as a client"): open it now that AppRoot set the graph
    LaunchedEffect(pendingRoute) {
        val r = pendingRoute ?: return@LaunchedEffect
        runCatching { nav.navigate(r) { launchSingleTop = true } }.onFailure { println("navigate $r failed: $it") }
        onRouteOpened()
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val immersive = route.startsWith("bullseye") || route.startsWith("chart") || route.startsWith("media/view")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        AppRoot(startRoute, nav)
    }
}

/**
 * The window's own buttons, which live in the navigation rail: full screen at the top, the server page at the foot.
 *
 * Set once, at startup, and never reassigned — they read what they need themselves, so the rail has nothing to
 * subscribe to and nothing to rebuild. Stacked in the bottom corner they used to sit right under the last section
 * and read as two more sections; at the two ends of the rail, with a gap either side, they read as what they are.
 */
/**
 * The window's own keys at the top of the rail, one group (the review, 2.16): full screen and keep on top, side by
 * side as icon keys, each named under the mouse with its keyboard key. They are the window's controls, not places to
 * go, so they sit apart from the sections; the Mission header no longer repeats them.
 */
private val railFullScreen: @Composable () -> Unit = {
    val actions = LocalPcActions.current
    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        val full = actions.isFullscreen()
        RailIconKey(
            if (full) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
            if (full) "Leave full screen (F11)" else "Full screen (F11)",
            lit = false, onClick = actions.toggleFullscreen,
        )
        val onTop = WindowControls.alwaysOnTop
        RailIconKey(
            if (onTop) Icons.Filled.PushPin else Icons.Outlined.PushPin,
            if (onTop) "Kept on top of other windows: press to release" else "Keep this window on top of other windows",
            lit = onTop, onClick = { WindowControls.toggleOnTop() },
        )
    }
}

internal val railServerPage: @Composable () -> Unit = {
    val actions = LocalPcActions.current
    com.bmscompanion.desktop.ui.command.Tip("Server page: the light page that keeps serving your devices", beside = true) {
        RailButton(Icons.Default.Dns, "Server page", actions.switchToServer)
    }
    com.bmscompanion.desktop.ui.command.Tip("Exit: stops BMS Companion and its server. Your devices lose this PC.", beside = true) {
        RailButton(Icons.Default.PowerSettingsNew, "Exit", actions.exit)
    }
}

/**
 * The rail's window keys where the window is too narrow for a rail (under 600 dp, the window's least is 560): one ⋮ key
 * of a finger's size at the end of the bottom bar, opening full screen, keep on top, the server page and Exit as a menu.
 */
private val barWindowKeys: @Composable () -> Unit = {
    val actions = LocalPcActions.current
    var open by remember { mutableStateOf(false) }
    Box {
        com.bmscompanion.desktop.ui.command.Tip("Window: full screen, keep on top, server page, exit") {
            Box(
                // slim: the PC is worked with a mouse, and the seven section keys beside it need their legends
                Modifier.width(30.dp).height(48.dp).clip(RoundedCornerShape(3.dp)).clickable { open = !open },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.MoreVert, "Window", tint = if (open) Hud.Text else Hud.TextDim, modifier = Modifier.size(22.dp)) }
        }
        androidx.compose.material3.DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.hudPlate()) {
            val full = actions.isFullscreen()
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(if (full) "Leave full screen (F11)" else "Full screen (F11)") },
                leadingIcon = { Icon(if (full) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, null, tint = Hud.TextDim) },
                onClick = { open = false; actions.toggleFullscreen() },
            )
            val onTop = WindowControls.alwaysOnTop
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(if (onTop) "Release keep on top" else "Keep on top of other windows") },
                leadingIcon = { Icon(if (onTop) Icons.Filled.PushPin else Icons.Outlined.PushPin, null, tint = if (onTop) Hud.Text else Hud.TextDim) },
                onClick = { open = false; WindowControls.toggleOnTop() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Server page") },
                leadingIcon = { Icon(Icons.Default.Dns, null, tint = Hud.TextDim) },
                onClick = { open = false; actions.switchToServer() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Exit") },
                leadingIcon = { Icon(Icons.Default.PowerSettingsNew, null, tint = Hud.TextDim) },
                onClick = { open = false; actions.exit() },
            )
        }
    }
}

/** A window key on the rail: an icon in a 32 dp cell, lit (on) in the legend's ink with a brass foot, else dim. */
@Composable
private fun RailIconKey(icon: ImageVector, tip: String, lit: Boolean, onClick: () -> Unit) {
    val bar = Hud.Amber
    com.bmscompanion.desktop.ui.command.Tip(tip, beside = true) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(3.dp))
                .then(if (lit) Modifier.drawBehind { drawRect(bar, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()), size = size.copy(height = 2.dp.toPx())) } else Modifier)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, tip, tint = if (lit) Hud.Text else Hud.TextDim, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = Hud.TextDim, modifier = Modifier.size(22.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.size(3.dp))
        // two words at most, one under the other where the rail is too narrow for both ("SERVER PAGE")
        Text(label.uppercase(java.util.Locale.US), style = com.bmscompanion.app.ui.railLegend(), color = Hud.TextDim, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Applies the UI zoom and tells the shared screens the window width in dp (phone or tablet layouts, as on Android). */
@Composable
private fun Scaled(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * UiScale.factor, base.fontScale)) {
        BoxWithConstraints(Modifier.fillMaxSize().hudGround()) {
            CompositionLocalProvider(LocalConfiguration provides Configuration(maxWidth.value.toInt(), maxHeight.value.toInt())) {
                BmsTheme { content() }
            }
        }
    }
}

/** Keep-on-top toggle (the pin key at the rail's top). */
object WindowControls {
    var alwaysOnTop by mutableStateOf(Repo.getInt("pc_on_top", 0) == 1)
        private set

    fun toggleOnTop() {
        alwaysOnTop = !alwaysOnTop
        Repo.putInt("pc_on_top", if (alwaysOnTop) 1 else 0)
    }
}

/**
 * The size of the window's text and buttons, for high-resolution or distant screens: Setup → Display → Text size
 * ([TextSize], shared with the other platforms) or Ctrl + / Ctrl - / Ctrl 0, remembered on this PC (`pc_ui_scale`).
 */
object UiScale {
    val factor: Float get() = TextSize.factor

    fun handleKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return false
        val next = when (e.key) {
            Key.Equals, Key.Plus, Key.NumPadAdd -> TextSize.percent + 10
            Key.Minus, Key.NumPadSubtract -> TextSize.percent - 10
            Key.Zero, Key.NumPad0 -> 100
            else -> return false
        }
        TextSize.choose(next)
        return true
    }
}

/** The Android launcher icon (res/drawable/ic_launcher_fg.xml on its background colour) as window, tray and web icon. */
val AppIcon: ImageVector by lazy {
    val green = SolidColor(Color(0xFF5BE38A))
    ImageVector.Builder("BmsCompanion", 108.dp, 108.dp, 108f, 108f)
        .addPath(addPathNodes("M0,0 H108 V108 H0 Z"), fill = SolidColor(Color(0xFF0B1218)))
        .addPath(addPathNodes("M54,24 A30,30 0 1,1 53.99,24 Z"), stroke = green, strokeLineWidth = 2.2f)
        .addPath(addPathNodes("M54,44 A10,10 0 1,1 53.99,44 Z"), stroke = green, strokeLineWidth = 1.6f)
        .addPath(addPathNodes("M54,18 L54,26 M54,82 L54,90 M18,54 L26,54 M82,54 L90,54"), stroke = green, strokeLineWidth = 2.2f)
        .addPath(
            addPathNodes("M54,30 L57,44 L57,52 L72,62 L72,66 L57,62 L56.5,70 L62,75 L62,78 L54,76 L46,78 L46,75 L51.5,70 L51,62 L36,66 L36,62 L51,52 L51,44 Z"),
            fill = SolidColor(Color(0xFFFFB547)),
        )
        .build()
}

/**
 * The screen's faces (Barlow, SIL Open Font Licence) from `fonts/` in the app's assets, which are on the classpath.
 * A face that cannot be read stays the platform's; nothing throws.
 */
private fun loadHudFonts() {
    fun family(vararg faces: Pair<String, androidx.compose.ui.text.font.FontWeight>) = runCatching {
        androidx.compose.ui.text.font.FontFamily(faces.map { (file, w) ->
            val bytes = PcLog::class.java.getResourceAsStream("/fonts/$file.ttf")!!.use { it.readBytes() }
            androidx.compose.ui.text.platform.Font("Hud-$file", bytes, w)
        })
    }.getOrNull()
    val w = androidx.compose.ui.text.font.FontWeight
    com.bmscompanion.app.ui.theme.HudFonts.text = family("Barlow-Regular" to w.Normal, "Barlow-Medium" to w.Medium, "Barlow-SemiBold" to w.SemiBold)
    com.bmscompanion.app.ui.theme.HudFonts.title = family("BarlowSemiCondensed-SemiBold" to w.SemiBold)
    com.bmscompanion.app.ui.theme.HudFonts.legend = family("BarlowCondensed-Medium" to w.Medium, "BarlowCondensed-SemiBold" to w.SemiBold)
}

/** Whether the title bar of a window at [x], [y] (Java's points), [w] wide, can be reached on one of the screens there are. */
private fun onAScreen(x: Int, y: Int, w: Int): Boolean = runCatching {
    val bar = java.awt.Rectangle(x + 8, y + 8, (w - 16).coerceAtLeast(40), 24)
    java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { d -> d.defaultConfiguration.bounds.intersection(bar).let { it.width >= 80 && it.height >= 8 } }
}.getOrDefault(true)
