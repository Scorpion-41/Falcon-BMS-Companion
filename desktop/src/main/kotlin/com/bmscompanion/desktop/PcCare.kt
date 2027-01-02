package com.bmscompanion.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bmscompanion.app.data.AppVisible
import com.bmscompanion.app.data.MemoryCare
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.hangar.HangarClient
import com.bmscompanion.app.data.update.Progress
import com.bmscompanion.app.data.update.Updates
import com.bmscompanion.desktop.ui.command.CommandSession
import com.bmscompanion.app.ui.components.TextSprites
import com.bmscompanion.app.ui.screens.wdp.KneeboardPrintSession
import com.bmscompanion.app.ui.screens.wdp.WdpSession
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.BridgeLog
import com.bmscompanion.desktop.bridge.CampaignArchive
import com.bmscompanion.desktop.bridge.KneeboardPrint
import com.bmscompanion.desktop.bridge.MapTiles
import com.bmscompanion.desktop.bridge.PageMaker
import com.bmscompanion.desktop.bridge.TargetPictures
import com.bmscompanion.desktop.bridge.command.CampMap2D
import com.bmscompanion.desktop.bridge.command.CampMapIcons
import com.bmscompanion.desktop.bridge.command.ClassTablesMore
import com.bmscompanion.desktop.bridge.command.SquadronPatches
import com.bmscompanion.desktop.bridge.hangar.HangarRoutes
import com.bmscompanion.desktop.importer.ImportJob
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.platform.win32.BaseTSD
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The PC program stepping back when it is not needed: it beside Falcon BMS is a guest. It gives back the pictures, tiles
 * and tables it only kept to save time ([MemoryCare]) when its window goes to the tray, when it has been minimized for half
 * a minute and when the pilot enters 3D; it stops asking for anything to show while the window is not seen
 * ([AppVisible]); and, when the pilot chose so, it closes itself once in the cockpit ([PcConfig.closeIn3D]). What serves the
 * devices (the server, the page maker, the radio log, the Tacview client) is never touched.
 */
object PcCare {
    /** The window is minimized (set by the window). */
    var minimized by mutableStateOf(false)

    private const val MINIMIZED_MS = 30_000L
    /** seconds in 3D before the memory is handed back, and before the program may close: a moment's misreading is neither */
    private const val TRIM_S = 5
    private const val CLOSE_S = 10
    private const val SWEEP_MS = 60_000L
    /** how long a page or data nobody asked for is kept while the window is in use */
    private const val IDLE_MS = 300_000L

    fun install() {
        MemoryCare.onTrim("labels") { TextSprites.clear() }
        MemoryCare.onTrim("tables") { CampaignArchive.forgetTables(); ClassTablesMore.forget() }
        MemoryCare.onTrim("served pictures") {
            // a device or a VR board is being served from them: kept, they would only be drawn again
            if (!PcServer.serving()) {
                MapTiles.forgetTiles(); CampMap2D.forget(); TargetPictures.forgetMemory(); KneeboardPrint.forgetPictures()
                Bridge.shots.forget(); Bridge.kneeboard.forget(); PcServer.forget()
                CampMapIcons.forget(); SquadronPatches.forget()
            }
        }
        com.bmscompanion.app.data.Platform.releaseMesh = { SkiaMesh.release(); if (!PcServer.serving()) HangarRoutes.forget() }
        HangarClient.localAtlas = { key ->
            if (Bridge.running && com.bmscompanion.app.data.mission.MissionLink.mode.value == com.bmscompanion.app.data.mission.LinkMode.LOCAL)
                com.bmscompanion.desktop.bridge.hangar.HangarAtlas.picture(key) else null
        }
        MemoryCare.after = { why -> giveBack(why) }
    }

    /**
     * Once the stores are empty: Skia's own caches, a collection (twice, a second apart: a picture's memory outside the Java
     * heap is freed by the first and counted by the second), and the pages nobody will touch soon handed to Windows.
     */
    private fun giveBack(why: String) {
        // leaving the Hangar too: a third of the program's memory was its model's, and is touched by nothing any more
        val out = !AppVisible.on || why == IN_3D || why == HangarClient.LEFT
        Thread({
            runCatching { org.jetbrains.skia.Graphics.purgeAllCaches() }
            System.gc()
            runCatching { Thread.sleep(900) }
            System.gc()
            // Windows' own heaps keep what was freed in them for the next time: asked to hand it back (Windows 8.1 on)
            runCatching { kernel.HeapSetInformation(null, HEAP_OPTIMIZE_RESOURCES, Memory(8).apply { setInt(0, 1); setInt(4, 0) }, BaseTSD.SIZE_T(8)) }
            // the tray has no window left to renew
            if (why != IN_TRAY) java.awt.EventQueue.invokeLater { freshSurface() }
            if (out) runCatching {
                Thread.sleep(600) // the page drawn once on its new surface
                val all = BaseTSD.SIZE_T(-1)
                kernel.SetProcessWorkingSetSize(Kernel32.INSTANCE.GetCurrentProcess(), all, all)
            }
            BridgeLog.info("Memory handed back ($why)")
        }, "memory-care").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    /**
     * The window's drawing surface made afresh. The graphics card's memory comes in blocks of up to 256 MB, and Skia's
     * allocator keeps a block it once took: after the Hangar's texture the window held 485 MB of video memory for as long as
     * it was open, where 230 did before. Nothing else gives it back (Skiko has no public call for it); beginning the same
     * renderer again does, at the cost of one drawing of the page. On the window's thread. Never throws (with another Skiko
     * that lacks these names the memory is simply kept); a software renderer has none.
     */
    fun freshSurface() {
        if (PcConfig.rendererInUse == PcRenderer.SOFTWARE) return
        fun layers(c: java.awt.Component): List<org.jetbrains.skiko.SkiaLayer> =
            if (c is org.jetbrains.skiko.SkiaLayer) listOf(c) else (c as? java.awt.Container)?.components?.flatMap(::layers).orEmpty()
        for (w in java.awt.Window.getWindows()) if (w.isDisplayable) for (l in runCatching { layers(w) }.getOrDefault(emptyList()))
            runCatching {
                if ((w as? java.awt.Frame)?.let { it.extendedState and java.awt.Frame.ICONIFIED != 0 } == true) return@runCatching // (renewed when it is next seen)
                // what Skiko itself does when the card's driver was restarted under it: this surface ended, one like it begun
                val manager = org.jetbrains.skiko.SkiaLayer::class.java.getDeclaredField("redrawerManager").apply { isAccessible = true }.get(l)
                fun api() = runCatching { manager.javaClass.getMethod("getRenderApi").invoke(manager)?.toString() }.getOrNull()
                val was = api()
                manager.javaClass.getMethod("findNextWorkingRenderApi", java.lang.Boolean.TYPE).invoke(manager, true)
                if (api() != was) BridgeLog.warn("The window draws with ${api()} now, $was before: the card did not begin it again")
                l.needRedraw()
            }.onFailure { BridgeLog.warn("The window's drawing surface could not be renewed: ${it.message}") }
    }

    private interface Kernel : StdCallLibrary {
        fun HeapSetInformation(heap: WinNT.HANDLE?, what: Int, info: com.sun.jna.Pointer, size: BaseTSD.SIZE_T): Boolean
        fun SetProcessWorkingSetSize(process: WinNT.HANDLE, min: BaseTSD.SIZE_T, max: BaseTSD.SIZE_T): Boolean
    }
    private val kernel by lazy { Native.load("kernel32", Kernel::class.java) }

    private const val HEAP_OPTIMIZE_RESOURCES = 3
    private const val IN_3D = "in 3D"
    private const val IN_TRAY = "in the tray"

    /** The watch, once for the program's life. [windowOpen]: false while it is only in the tray. */
    @Composable
    fun Watch(windowOpen: Boolean, exit: () -> Unit) {
        val seen = windowOpen && !minimized
        LaunchedEffect(seen, windowOpen) {
            AppVisible.set(seen)
            if (seen) return@LaunchedEffect
            delay(if (windowOpen) MINIMIZED_MS else 3_000L)
            MemoryCare.trim(if (windowOpen) "minimized" else IN_TRAY)
        }
        LaunchedEffect(Unit) { while (true) { delay(SWEEP_MS); AppVisible.await(); Repo.sweep(IDLE_MS) } }
        LaunchedEffect(Unit) {
            // only an entry seen from here counts: a program started in the middle of a flight was wanted there
            var outside = false
            var s = 0
            var decided = false
            while (true) {
                delay(1_000)
                if (!PcConfig.readsBms || !Bridge.running) { s = 0; continue }
                val flying = withContext(Dispatchers.IO) { runCatching { Bridge.snapshot().flying }.getOrDefault(false) }
                if (!flying) { outside = true; s = 0; decided = false; continue }
                if (!outside) continue
                s++
                if (s == TRIM_S) MemoryCare.trim(IN_3D)
                if (s < CLOSE_S || decided || !PcConfig.closeIn3D) continue
                val busy = working()
                if (busy != null && s < CLOSE_S + 120) continue // pages being written: looked at again until they are
                decided = true
                val why = busy ?: needed()
                if (why == null) { BridgeLog.info("Closed: in 3D, and nothing uses this PC (Start-up and closing)"); exit(); return@LaunchedEffect }
                BridgeLog.info("In 3D, and kept open: $why")
            }
        }
    }

    /** Work that must be let finish, or null. */
    private fun working(): String? = when {
        PageMaker.running || KneeboardPrintSession.busy -> "the kneeboard pages are being written"
        ImportJob.busy -> "a theater is being imported"
        Updates.state.value.progress?.stage in UPDATE_WORK -> "an update is being downloaded"
        else -> null
    }

    /** an update under way; one that waits for a press, or failed, keeps nothing open */
    private val UPDATE_WORK = setOf(Progress.Stage.CHECKING, Progress.Stage.DOWNLOADING, Progress.Stage.VERIFYING, Progress.Stage.INSTALLING)

    /** Who still needs the program in 3D, or null. */
    private fun needed(): String? {
        val devices = PcServer.recentDevices().size
        return when {
            devices > 0 -> if (devices == 1) "a device is connected" else "$devices devices are connected"
            PcServer.boardSeen() -> "a VR board or a browser on this PC is connected"
            (WdpSession.dtcMadeYet && WdpSession.dtc.unsaved > 0) || (WdpSession.dataCardMadeYet && WdpSession.dataCard.unsavedEntries > 0) -> "the Planner has changes not saved to the DTC"
            CommandSession.doc?.editing?.unsaved == true -> "the Command section has edits not saved"
            else -> null
        }
    }
}
