package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.compose.rememberNavController
import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.mission.BmsStatus
import com.bmscompanion.app.data.mission.BridgeInfo
import com.bmscompanion.app.data.mission.TacviewStatus
import com.bmscompanion.app.data.update.Installer
import com.bmscompanion.app.data.update.UpdateResult
import com.bmscompanion.app.data.update.Updates
import com.bmscompanion.app.ui.AppRoot
import com.bmscompanion.app.ui.screens.SetupNav
import com.bmscompanion.app.ui.screens.SetupPage
import com.bmscompanion.app.ui.theme.BmsTheme
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.ui.ExitDialog
import com.bmscompanion.desktop.ui.PcStatus
import com.bmscompanion.desktop.ui.ServerScreen
import com.bmscompanion.desktop.ui.SetupChecklistCard
import com.bmscompanion.desktop.ui.StartupCard
import com.bmscompanion.desktop.ui.UpdateCard
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * `--pcpagesrender <out folder>` â€” the PC's own pages drawn headless: the server page, Setup and About at 1600 x 1000
 * and in a small window, the exit's question, the Start-up and closing card, the checklist's Live traffic step with the
 * Launcher's ACMI switch on, off and unknown, and the update card for an installed copy, a portable one, one that
 * cannot update itself, and after an update that worked and one that did not. The release and the installer are made up.
 */
internal object PcPagesRender {
    private class Owner : LifecycleOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore = ViewModelStore()
    }

    private class Fake(override val how: String?, val hand: String? = null, val cached: Boolean = false, val fails: String? = null) : Installer {
        override val canInstall = true
        override val assetSuffix = ".zip"
        override val canShowFile = true
        override fun byHand(name: String) = hand
        override suspend fun cachedHash(name: String): String? = null
        override fun cachedFiles() = if (cached) listOf("9.9.9-BMS-Companion-PC.zip") else emptyList()
        override suspend fun download(url: String, name: String, size: Long, onProgress: (Long, Long) -> Unit) = name
        override suspend fun install(name: String): String? = fails?.let { error(it) }
        override fun clearCache(keep: String?) {}
    }

    private const val INSTALLED = "Installed: Windows will ask for permission. Look for the shield on the taskbar if you don't see it."
    private const val PORTABLE = "Portable copy: updates in this folder."
    private const val HAND = "Close BMS Companion, unzip 9.9.9-BMS-Companion-PC.zip and copy what is in its BMS Companion folder over D:\\Tools\\BMS Companion."

    /** The update card's state: a newer release out ([newer]), the copy this is, and what the last update came to. */
    private fun updates(newer: Boolean, installer: Installer, last: UpdateResult? = null) = runBlocking {
        Platform.installer = installer
        val asset = """{"name":"BMS-Companion-PC.zip","browser_download_url":"https://example.invalid/pc.zip","size":386000000}"""
        Platform.fetchText = { """[{"tag_name":"v${if (newer) "9.9.9" else AppVersion.NAME}","name":"BMS Companion 9.9.9","body":"What is new.","assets":[$asset]}]""" }
        Updates.dismissProgress()
        Updates.check(force = true)
        Updates.sayLast(last)
    }

    /**
     * Rests the mouse on a key at the bottom of the window until its tooltip shows, then clicks: the click must reach the
     * key (up to 1.5.1's first builds the tooltip flipped up under the pointer there and took the click).
     */
    private fun StringBuilder.tipClicks(out: File) {
        val density = Density(1f)
        fun press(name: String, w: Int, h: Int, x: Float, y: Float, content: @Composable (() -> Unit) -> Unit) {
            var clicks = 0
            var scene: ImageComposeScene? = null
            fun <T> edt(f: () -> T): T {
                var r: Result<T>? = null
                javax.swing.SwingUtilities.invokeAndWait { r = runCatching(f) }
                return r!!.getOrThrow()
            }
            try {
                scene = edt { ImageComposeScene(w, h, density) { BmsTheme { Box(Modifier.fillMaxSize().hudGround()) { content { clicks++ } } } } }
                var t = 0L
                fun frames(n: Int) = repeat(n) { edt { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); scene.render(t).close() }; t += 50_000_000; Thread.sleep(40) }
                fun mouse(type: androidx.compose.ui.input.pointer.PointerEventType, down: Boolean) = edt {
                    scene.sendPointerEvent(
                        type, androidx.compose.ui.geometry.Offset(x, y),
                        buttons = androidx.compose.ui.input.pointer.PointerButtons(isPrimaryPressed = down),
                        button = if (type == androidx.compose.ui.input.pointer.PointerEventType.Move) null else androidx.compose.ui.input.pointer.PointerButton.Primary,
                    )
                }
                frames(5)
                val before = edt { scene.render(t).use { it.encodeToData(EncodedImageFormat.PNG)?.bytes } }
                mouse(androidx.compose.ui.input.pointer.PointerEventType.Move, false)
                frames(25)
                val shown = edt { scene.render(t).use { it.encodeToData(EncodedImageFormat.PNG)?.bytes } }
                shown?.let { File(out, "tip-$name.png").writeBytes(it) }
                mouse(androidx.compose.ui.input.pointer.PointerEventType.Press, true); frames(2)
                mouse(androidx.compose.ui.input.pointer.PointerEventType.Release, false); frames(4)
                appendLine((if (clicks == 1 && !shown.contentEquals(before)) "ok" else "FAIL") + ": tooltip up on $name, one click pressed the key $clicks time(s)")
            } catch (e: Throwable) { appendLine("FAIL: tip-$name: ${e.javaClass.simpleName} ${e.message}") } finally { runCatching { edt { scene?.close() } } }
        }
        @Composable
        fun Rail(exit: () -> Unit) {
            val a = com.bmscompanion.desktop.PcActions(exit = exit, switchToServer = exit, toggleFullscreen = {}, isFullscreen = { false })
            CompositionLocalProvider(com.bmscompanion.desktop.LocalPcActions provides a) {
                Column(Modifier.align0(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { com.bmscompanion.desktop.railServerPage() }
            }
        }
        press("exit", 1200, 800, 40f, 780f) { Rail(it) }
        press("exit-top", 1200, 800, 40f, 762f) { Rail(it) }
        press("server", 1200, 800, 40f, 700f) { Rail(it) }
        for ((n, x, y) in listOf(Triple("bottom-left", 20f, 790f), Triple("bottom-right", 1190f, 790f), Triple("top-right", 1190f, 10f), Triple("middle", 600f, 400f)))
            press("key-$n", 1200, 800, x, y) { hit ->
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.offset((x - 60).coerceIn(0f, 1080f).dp, (y - 12).coerceIn(0f, 776f).dp)) {
                        com.bmscompanion.desktop.ui.command.Tip("What this key does, in a sentence long enough to take two lines of the tooltip's own width on the screen.") {
                            Box(Modifier.size(120.dp, 24.dp).background(Hud.Outline).clickable(onClick = hit))
                        }
                    }
                }
            }
    }

    @Composable
    private fun Modifier.align0(): Modifier = fillMaxSize().wrapContentSize(androidx.compose.ui.Alignment.BottomStart).width(80.dp)

    fun run(out: File): String = buildString {
        out.mkdirs()
        tipClicks(out)
        if (System.getenv("BMSC_PCPAGES_ONLY") == "tips") return@buildString
        val portable = Fake(PORTABLE)
        updates(true, portable, UpdateResult("The update to 9.9.9 failed: another program had app in the program's folder open. ${AppVersion.NAME} was put back.", false))
        shot(out, "server-1600", 1600, 1000) { ServerScreen({}, {}, {}, {}) }
        updates(false, portable, UpdateResult("Updated from 1.5.0 to ${AppVersion.NAME}.", true))
        shot(out, "server-small", 600, 1000) { ServerScreen({}, {}, {}, {}) }
        shot(out, "exit-asked", 900, 600) {
            ServerScreen({}, {}, {}, {})
            ExitDialog("2 devices are connected and Falcon BMS is running. Tablets, browsers and VR boards lose this PC until BMS Companion is started again.", {}, {})
        }
        for ((name, on) in listOf("on" to true, "off" to false, "unknown" to null)) shot(out, "checklist-$name", 480, 900) {
            val info = BridgeInfo(bms = BmsStatus(installed = true), tacview = TacviewStatus(enabled = true, launcherAcmi = on))
            Column(Modifier.padding(12.dp)) { SetupChecklistCard(PcStatus(info, emptyList(), true, mapOf("g_bTacviewRealTime" to "1", "g_bTacviewAcmi" to "1"))) }
        }
        shot(out, "startup-card", 480, 520) { Column(Modifier.padding(12.dp)) { StartupCard() } }
        val cards = listOf(
            "installed" to Fake(INSTALLED), "portable" to portable, "portable-ready" to Fake(PORTABLE, cached = true),
            "byhand" to Fake(null, HAND), "byhand-ready" to Fake(null, HAND, cached = true), "failed" to Fake(PORTABLE, cached = true, fails = "9.9.9-BMS-Companion-PC.zip could not be unpacked. Nothing was changed. $HAND"),
        )
        for ((name, i) in cards) {
            updates(true, i)
            if (i.fails != null) runBlocking { Updates.install(Updates.state.value.latest!!) }
            shot(out, "update-$name", 480, 330) { Column(Modifier.padding(12.dp)) { UpdateCard {} } }
            shot(out, "about-$name", 1100, 620, route = "about")
        }
        updates(false, portable, UpdateResult("Updated from 1.5.0 to ${AppVersion.NAME}.", true))
        shot(out, "about-updated", 1100, 620, route = "about")
        SetupNav.open(SetupPage.DISPLAY)
        shot(out, "setup-preferences-1600", 1600, 1000, route = "setup")
        SetupNav.open(SetupPage.BMS)
        shot(out, "setup-bms-1600", 1600, 1000, route = "setup")
        shot(out, "setup-bms-small", 700, 800, route = "setup")
    }

    private fun StringBuilder.shot(out: File, name: String, w: Int, h: Int, route: String? = null, content: @Composable () -> Unit = {}) {
        val owner = Owner()
        // the navigation insists on the main thread, which on the desktop is Swing's
        fun <T> edt(f: () -> T): T {
            var r: Result<T>? = null
            javax.swing.SwingUtilities.invokeAndWait { r = runCatching(f) }
            return r!!.getOrThrow()
        }
        var scene: ImageComposeScene? = null
        var nav: androidx.navigation.NavHostController? = null
        try {
            scene = edt {
                ImageComposeScene(w, h, Density(1f)) {
                    CompositionLocalProvider(
                        LocalLifecycleOwner provides owner,
                        LocalViewModelStoreOwner provides owner,
                        LocalConfiguration provides Configuration(w, h),
                    ) {
                        BmsTheme {
                            Box(Modifier.fillMaxSize().hudGround()) {
                                if (route == null) content() else AppRoot(null, rememberNavController().also { nav = it })
                            }
                        }
                    }
                }
            }
            var t = 0L
            repeat(50) { i ->
                val at = t
                edt {
                    if (i == 5 && route != null) nav?.navigate(route)
                    androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                    scene.render(at).close()
                }
                t += 50_000_000; Thread.sleep(40)
            }
            val bytes = edt { scene.render(t).use { it.encodeToData(EncodedImageFormat.PNG)?.bytes } }
            if (bytes != null) { File(out, "$name.png").writeBytes(bytes); appendLine("$name.png") } else appendLine("FAIL: $name: nothing drawn")
        } catch (e: Throwable) {
            appendLine("FAIL: $name: ${e.javaClass.simpleName} ${e.message}")
        } finally {
            runCatching { edt { scene?.close() } }
        }
    }
}
