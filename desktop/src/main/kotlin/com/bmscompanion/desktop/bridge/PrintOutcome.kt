package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.mission.KbFileResult
import com.bmscompanion.app.data.mission.KbKind
import com.bmscompanion.app.data.mission.KbOwner
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.ui.screens.wdp.KneeboardNotes
import com.bmscompanion.app.ui.screens.wdp.KneeboardPageHost
import com.bmscompanion.app.ui.screens.wdp.KneeboardPages
import com.bmscompanion.app.ui.screens.wdp.KneeboardPictures
import com.bmscompanion.app.ui.screens.wdp.KneeboardTargets
import com.bmscompanion.app.ui.screens.wdp.KneeboardPrintSession
import com.bmscompanion.app.ui.screens.wdp.PlannerWindow
import com.bmscompanion.app.ui.screens.wdp.PlannerWindowHost
import com.bmscompanion.app.ui.screens.wdp.PlannerWindows
import com.bmscompanion.app.ui.screens.wdp.WdpProbe
import com.bmscompanion.app.ui.screens.wdp.WdpSession
import com.bmscompanion.app.ui.theme.Hud
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import org.jetbrains.skia.EncodedImageFormat
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import javax.imageio.ImageIO

/**
 * `--planneroutcome print <outDir> <a copy of a BMS folder> [briefing.txt] [cartridge.ini]`: the Upd Kneeboard
 * window, in-process, against a copy (R3-PLAN K2).
 *
 * 1. **The capture** (U10): a page laid out at 1024 x 1536 and shown at a fifth of that is captured from its graphics
 *    layer at full size — the test page and a DataCard half, checked pixel by pixel where the test page puts its
 *    circle, and timed.
 * 2. **Not linked**: the window says the PC does it, draws no table, and its Print does nothing.
 * 3. **Linked** (This PC, the bridge running on the copy, BMS briefing mode): sixteen pages with their owners, page 1
 *    marked as made at PRINT, and the Mission set (1.3.9: Briefing + Weather, DataCard, Coordination Card) on the first
 *    three pages PRINT leaves alone.
 * 4. **Print** through the window's own button: exactly those three files change (SHA of every file in the copy before
 *    and after), each half the window drew is in the file (decoded, compared with what was captured), the owners read
 *    back as BMS Companion with the kind printed, and printing again changes nothing.
 * 5. **A test page** on one more page, through the Test page button, decoded to a picture at the pad's shape.
 * 6. **The link drops**: the window turns into the note and Print does nothing; the link back brings the plan back.
 * 7. **Put BMS's page back** on one of the printed pages: BMS's own page again, by SHA.
 * 8. **Browse picture…**: the Open picture window (answered by `PcFiles.testAnswer`) with WDP's title and types, the
 *    chooser on the page picked, ← Insert left with a `.png` and the half's own Picture… with a `.dds`, its page buttons,
 *    Another picture… and Cancel; a half set to Blank keeping its picture for its Picture… to open again; the plan and
 *    the pictures kept on the device between launches; the print holds each picture stretched over its half, drawn by
 *    the PC from the file (no capture on the device), a 1024 x 2048 picture of one-pixel rules pixel for pixel, the
 *    owner reads back as Picture, and a picture gone by print time leaves its half as it is with the reason.
 * 9. **Planner mode**: the Mission set on pages 1, 2 and 3 (on pages 2, 3 and 4 in BMS briefing mode, page 1 being the
 *    briefing's), an untouched Mission set of BMS briefing mode laid again when the PC switches, the first
 *    opening in Planner mode, Print writing page 1, and a plan changed by hand kept across a switch.
 * 10. **Every control in the window** pressed, in a window tall enough for the whole kind menu: none may throw, and
 *    each must do what it is for.
 *
 * Pictures go to `<outDir>/print/`. The copy is written (that is the point); nothing else is. With the briefing and the
 * cartridge (default: the copy's `User/Briefings/briefing.txt` and the one cartridge in `User/Config`) the card is
 * filled as the Planner fills it.
 */
object PrintOutcome {
    private const val SCENE_W = 1280
    private const val SCENE_H = 800

    /**
     * `--planneroutcome second <outDir> <a copy of a BMS folder>`: a second mission in one run of the app, printed from
     * the Kneeboards page without the Planner being opened again (GP1508's report on 1.5.1: the first mission's card came
     * out again). Planner mode; the copy's briefing printed once, then again as another flight's; then a save's flight
     * open while BMS prints another (the window must say so).
     */
    fun second(outDir: File, more: List<String>): String {
        val out = StringBuilder()
        fun line(s: String) { out.appendLine(s) }
        fun check(ok: Boolean, what: String, detail: String = "") = line((if (ok) "PASS " else "FAIL ") + what + if (detail.isNotEmpty()) " ($detail)" else "")
        val root = more.getOrNull(0)?.let(::File)?.takeIf { it.isDirectory } ?: return "FAIL: --planneroutcome second <outDir> <copy>\n"
        DevGuard.why(root)?.let { return "FAIL: $it\n" }
        val briefing = File(root, "User/Briefings/briefing.txt")
        val first = briefing.readText(Charsets.ISO_8859_1)
        val oldEncode = Platform.encodePng
        Platform.encodePng = { com.bmscompanion.desktop.skiaPng(it) }
        WdpProbe.on = true
        KneeboardPrintSession.forget()
        val s = KneeboardPrintSession
        val planner = com.bmscompanion.app.ui.screens.wdp.PlannerMissionState
        PlannerWindows.show(PlannerWindow.PRINT)
        val stage = Stage(SCENE_W, SCENE_H)
        fun flightNow() = MissionLink.bmsFiles.value?.briefing?.overview?.flight?.trim()
        fun applied() = WdpSession.appliedMission?.briefing?.overview?.flight?.trim()
        fun print(): Map<String, String> {
            stage.onUi { s.results = emptyList() }
            check(stage.click("Print/Print"), "Print is pressed")
            stage.until(120_000) { !s.busy && s.progress == null && s.results.isNotEmpty() }
            s.results.forEach { line("  ${it.file}: ${it.status}${it.reason?.let { r -> " — $r" } ?: ""}") }
            return s.results.associate { it.file to it.status }
        }
        /** BMS's PRINT of the same briefing under another callsign. */
        fun printAs(name: String): String {
            val own = flightNow().orEmpty().takeWhile { it.isLetter() }
            val text = briefing.readText(Charsets.ISO_8859_1).replace(own, name)
            Thread.sleep(1100)
            briefing.writeText(text, Charsets.ISO_8859_1)
            stage.until(30_000) { flightNow()?.startsWith(name) == true }
            return flightNow().orEmpty()
        }
        try {
            Bridge.update { it.copy(BmsDirOverride = root.path, PagesOnPrint = true, MissionSource = MissionMode.WDP) }
            Bridge.startForCheck()
            MissionLink.useThisPc()
            MissionLink.acquire()
            check(stage.until(30_000) { MissionLink.state.value is LinkState.Online && s.state != null && !s.loading && flightNow() != null }, "linked, Planner mode, the pages read", "${s.state?.mode}")
            val one = flightNow()
            check(stage.until(60_000) { applied() == one }, "the Planner's pages hold the first mission", "${applied()}")
            val card = KneeboardPrint.pageName(2)
            val r1 = print()
            check(r1[card] in listOf(KbFileResult.WRITTEN, KbFileResult.UNCHANGED), "mission 1's DataCard is on its page", "${r1[card]}")
            val again = print()
            check(again[card] == KbFileResult.UNCHANGED, "printed again, nothing of it changes")
            // the Planner has been on screen in this run, and is not now: where 1.5.1 stopped filling its pages
            WdpSession.started = true
            val two = printAs("Panther")
            check(two != one && two.startsWith("Panther"), "BMS prints another flight", "$one, then $two")
            val r2 = print()
            check(applied() == two, "the pages hold the second mission when they are printed", "${applied()}")
            check(r2[card] == KbFileResult.WRITTEN, "mission 2's DataCard is written")
            KneeboardPrint.halfImage(KneeboardPrint.place(root, Bridge.install.theater).page(2)!!.readBytes(), 0, 512)?.let { ImageIO.write(it, "png", File(outDir, "second-card-left.png")) }
            check(!WdpProbe.rects.containsKey("planner/Print/OtherFlight"), "planning from BMS's briefing: no line about another flight")
            // a save's flight open, then BMS prints another
            val theater = Bridge.install.theater.orEmpty()
            val file = kotlinx.coroutines.runBlocking { MissionLink.campaignFiles() }.value?.theaters.orEmpty().flatMap { t -> t.files.map { t.name to it } }.firstOrNull { !it.second.start }
            val ato = file?.let { (t, f) -> kotlinx.coroutines.runBlocking { MissionLink.campaignAto(t, f.name) }.value }
            val row = ato?.packages.orEmpty().flatMap { it.flights }.firstOrNull { it.callsign.isNotBlank() && it.aircraft.startsWith("F-16") }
            val ref = if (file != null && row != null) com.bmscompanion.app.data.mission.CampRef(file.first, file.second.name, row.id) else null
            val flight = ref?.let { kotlinx.coroutines.runBlocking { MissionLink.campaignFlight(it) }.value }
            if (ref == null || flight == null) line("FAIL no flight of a save could be opened ($theater, ${file?.second?.name})") else {
                stage.onUi { planner.plan(ref.theater, ref, flight, 0, file?.second, false) }
                stage.until(5_000) { false }
                check(!WdpProbe.rects.containsKey("planner/Print/OtherFlight"), "a save's flight just opened: no line about another flight", flight.row.callsign)
                printAs("Mustang")
                check(stage.until(10_000) { WdpProbe.rects.containsKey("planner/Print/OtherFlight") }, "BMS prints another flight after it: the window says whose pages these are", "${planner.printedSince(MissionLink.bmsFiles.value)}")
                stage.shot(File(outDir, "second-other-flight.png"))
            }
        } finally {
            stage.close()
            briefing.writeText(first, Charsets.ISO_8859_1)
            Platform.encodePng = oldEncode
            WdpSession.started = false
        }
        return out.toString()
    }

    /** The Mission set's halves on [pages], pair by pair (Briefing + Weather, DataCard, Coordination Card). */
    private fun missionPlan(pages: List<Int>): Map<String, String> =
        pages.zip(KneeboardPrintSession.MISSION_SET).flatMap { (n, k) -> listOf("${n}L" to k.first, "${n}R" to k.second) }.toMap()

    fun run(outDir: File, more: List<String>): String {
        val out = StringBuilder()
        var fails = 0
        fun line(s: String) { out.appendLine(s) }
        fun check(ok: Boolean, what: String, detail: String = "") {
            if (!ok) fails++
            line((if (ok) "PASS " else "FAIL ") + what + if (!ok && detail.isNotEmpty()) " — $detail" else if (detail.isNotEmpty()) " ($detail)" else "")
        }
        val pics = File(outDir, "print").apply { mkdirs() }
        val root = more.getOrNull(0)?.let(::File) ?: Bridge.settings.value.BmsDirOverride?.let(::File)
        if (root == null || !root.isDirectory) return "FAIL: give a copy of a BMS folder: --planneroutcome print <outDir> <copy>\n"
        DevGuard.why(root)?.let { return "FAIL: $it — the print check writes its BMS folder, so it runs on a copy only.\n" }
        val briefing = more.getOrNull(1)?.let(::File) ?: File(root, "User/Briefings/briefing.txt")
        val cartridge = more.getOrNull(2)?.let(::File)
            ?: File(root, "User/Config").listFiles { f -> f.isFile && f.name.endsWith(".ini", true) && !f.name.endsWith("_Def.ini", true) }
                ?.firstOrNull { f -> runCatching { f.readText(Charsets.ISO_8859_1).contains("[STPT]") }.getOrDefault(false) }

        line("Upd Kneeboard, in-process (K2)")
        line("copy: ${root.name}; briefing: ${if (briefing.isFile) "read" else "none"}; cartridge: ${if (cartridge?.isFile == true) "read" else "none"}")
        line("")

        // every PNG the window encodes, kept to compare with what reaches the file
        val captures = CopyOnWriteArrayList<Triple<Int, Int, ByteArray>>()
        val encodeMs = CopyOnWriteArrayList<Long>()
        val oldEncode = Platform.encodePng
        Platform.encodePng = { img ->
            val t0 = System.nanoTime()
            val b = com.bmscompanion.desktop.skiaPng(img)
            encodeMs += (System.nanoTime() - t0) / 1_000_000
            if (b != null) captures += Triple(img.width, img.height, b)
            b
        }
        val before = Bridge.settings.value
        // what this device kept (the plan and the last picture opened), put back at the end: the check forgets both
        val keptKeys = listOf(KneeboardPrintSession.SAVED_KEY, "wdp_file_" + com.bmscompanion.app.ui.screens.wdp.KneeboardPictures.LAST_FILE)
        val kept = keptKeys.associateWith { k -> runCatching { com.bmscompanion.app.data.Repo.getString(k) }.getOrNull() }
        val wasRunning = Bridge.running
        val wasProbe = WdpProbe.on
        var acquired = 0
        WdpProbe.on = true
        WdpProbe.clear()
        try {
            // ---------------------------------------------------------------- 1. the capture
            line("== 1. Capture (U10): a page laid out at 1024 x 1536, shown at a fifth")
            val spike = Spike()
            try {
                for (kind in listOf(KbKind.TEST, KbKind.DATACARD_LEFT)) {
                    val k = KneeboardPages.of(kind)!!
                    val t0 = System.nanoTime()
                    val png = spike.capture(k)
                    val ms = (System.nanoTime() - t0) / 1_000_000
                    val img = png?.let { runCatching { ImageIO.read(ByteArrayInputStream(it)) }.getOrNull() }
                    check(img != null && img.width == 1024 && img.height == 1536, "$kind: captured at 1024 x 1536 from a preview ${spike.shownW} x ${spike.shownH} px",
                        "${img?.width}x${img?.height}, ${png?.size ?: 0} bytes, $ms ms with the frames it waited" + (KneeboardPages.lastError?.let { "; $it" } ?: "") + (spike.error?.let { "; $it" } ?: ""))
                    if (png != null) File(pics, "capture-$kind.png").writeBytes(png)
                    if (img != null && kind == KbKind.TEST) {
                        // the circle: radius 150 units = 341 px about the middle, red; the page white between the grid lines
                        val r = (150 * 1024.0 / 450).toInt()
                        val hits = listOf(512 to 768 - r, 512 to 768 + r, 512 - r to 768, 512 + r to 768).count { (x, y) ->
                            (y - 3..y + 3).any { yy -> (x - 3..x + 3).any { xx -> red(img.getRGB(xx, yy)) } }
                        }
                        check(hits == 4, "the test page's circle is where the layout puts it, on all four sides (round at 1024 x 1536)", "$hits of 4")
                        val white = img.getRGB(512 + 20, 768 - 60) and 0xFFFFFF
                        check(white == 0xFFFFFF, "the page is white paper between its lines", "%06x".format(white))
                    }
                    if (img != null && kind == KbKind.DATACARD_LEFT) {
                        val inked = (0 until 1536 step 8).sumOf { y -> (0 until 1024 step 8).count { x -> (img.getRGB(x, y) and 0xFFFFFF) != 0xFFFFFF } }
                        val share = inked * 100 / ((1536 / 8) * (1024 / 8))
                        check(share in 3..95, "the DataCard half has the card on it ($share% of the page inked)", "$share%")
                    }
                }
                line("  preview on screen: ${spike.shownW} x ${spike.shownH} px; PNG encode: ${encodeMs.joinToString("/")} ms")
            } finally { spike.close() }
            line("")

            // the card, filled as the Planner fills it
            val data = WdpFixtureMission.data(briefing.takeIf { it.isFile }, cartridge?.takeIf { it.isFile })
            val theater = kotlinx.coroutines.runBlocking { com.bmscompanion.app.ui.screens.wdp.plannerTheater(com.bmscompanion.app.data.Repo.index().theaters, System.getenv("BMSC_DEV_THEATER")?.takeIf { it.isNotBlank() } ?: "Korea KTO") }
            val mission = WdpFixtureMission.mission(data, theater)
            runCatching { WdpWirings.feed(WdpSession.dataCard, mission, cartridge) }
                .onFailure { line("  (the card could not be filled: ${it.message})") }
            line("the card: ${WdpFixtureMission.describe(mission)}")
            line("")

            // ---------------------------------------------------------------- 2. not linked
            line("== 2. Not linked")
            MissionLink.forget()
            // a plan an earlier run left in this device's settings is forgotten: the window opens as it does the first time
            KneeboardPrintSession.forget()
            KneeboardPrintSession.state = null
            KneeboardPrintSession.results = emptyList()
            PlannerWindows.show(PlannerWindow.PRINT)
            val stage = Stage(SCENE_W, SCENE_H)
            try {
                stage.frames(10)
                check(MissionLink.state.value !is LinkState.Online, "the link is down", "${MissionLink.state.value}")
                check(WdpProbe.rects.keys.none { it.startsWith("planner/Print/Half/") }, "no page table is drawn", "")
                check(WdpProbe.rects.containsKey("planner/Print/Help"), "the note's Help button is there", "")
                stage.shot(File(pics, "window-not-linked.png"))
                stage.click("Print/Print")
                stage.frames(5)
                check(KneeboardPrintSession.state == null && KneeboardPrintSession.results.isEmpty() && !KneeboardPrintSession.busy,
                    "Print does nothing while not linked", "state ${KneeboardPrintSession.state != null}, results ${KneeboardPrintSession.results.size}")
                line("")

                // ---------------------------------------------------------------- 3. linked
                line("== 3. Linked (This PC, the bridge on the copy)")
                // BMS briefing mode first (page 1 is the briefing's, so the Mission set keeps off it); Planner mode is part 9
                Bridge.update { it.copy(BmsDirOverride = root.path, PagesOnPrint = true, BriefPage = 1, MissionSource = MissionMode.BRIEFING) }
                Bridge.startForCheck()
                MissionLink.useThisPc()
                MissionLink.acquire(); acquired++
                val online = stage.until(20_000) { MissionLink.state.value is LinkState.Online && KneeboardPrintSession.state != null && !KneeboardPrintSession.loading }
                check(online, "the window reads the pages once the link is up", "${MissionLink.state.value}")
                val st = KneeboardPrintSession.state
                check(st != null && st.error == null && st.pages.size == 16, "sixteen pages, no error", "${st?.pages?.size} ${st?.error ?: ""}")
                line("  theater ${st?.theater}; folder ${st?.folder}")
                st?.pages?.forEach { p ->
                    line("  page %2d %s: L %s%s, R %s%s%s".format(p.n, p.file, p.left, if (p.printLeft) " (made at PRINT)" else "", p.right, if (p.printRight) " (made at PRINT)" else "",
                        if (p.missing) " MISSING" else p.problem?.let { " — $it" } ?: ""))
                }
                val claims = st?.pages.orEmpty().flatMap { p -> listOfNotNull("${p.n}L".takeIf { p.printLeft }, "${p.n}R".takeIf { p.printRight }) }
                line("  made at PRINT: ${claims.ifEmpty { listOf("none") }.joinToString()}")
                val set = KneeboardPrintSession.missionPages()
                check(set.size == 3 && set.none { n -> claims.any { it.startsWith("$n") && it.length == "$n".length + 1 } },
                    "the Mission set is on the first three pages PRINT leaves alone: ${set.joinToString(", ")}", "$set")
                // nothing made at PRINT: page 1 is free too
                val unknown = KneeboardPrintSession.state?.let { st -> st.copy(pages = st.pages.map { it.copy(printLeft = false, printRight = false) }) }
                val setUnknown = KneeboardPrintSession.missionPages(unknown)
                check(setUnknown == listOf(1, 2, 3), "with nothing made at PRINT, the Mission set starts at page 1", "$setUnknown")
                // BMS briefing mode (1.4.1): the window opens on its page table, on its default — Noteboard 1 beside
                // the target pictures (the Briefing page where the PC can draw no target of the mission), the route map
                // beside the departure chart — on the first two pages PRINT leaves alone; no half the PC would refuse
                val dflt = KneeboardPrintSession.defaultPages()
                val drawable = KneeboardTargets.set?.let { KneeboardTargets.entries(it).isNotEmpty() } == true
                val wantDefault = dflt.zip(listOf(KbKind.NOTES to (if (drawable) KbKind.TARGET_PICTURES else KbKind.LEAVE), KbKind.ROUTE_MAP to KbKind.DEPARTURE))
                    .flatMap { (n, k) -> listOf("${n}L" to k.first, "${n}R" to k.second) }.filter { it.second != KbKind.LEAVE }.toMap()
                val opened = KneeboardPrintSession.plan.toMap()
                check(dflt.size == 2 && dflt.none { n -> claims.any { it.startsWith("$n") && it.length == "$n".length + 1 } } && opened == wantDefault,
                    "the window opened on its default: Noteboard 1" + (if (drawable) " + Target pictures" else " (the right half left as it is: no target the PC can draw)") +
                        " on page ${dflt.getOrNull(0)}, Route map + Departure chart on page ${dflt.getOrNull(1)}, the briefing's page left alone", "$opened")
                // no page of the Planner's in BMS briefing mode (1.4.1): the kind menu offers none, and the halves made at PRINT are the briefing's
                val planner = listOf(KbKind.DATACARD_LEFT, KbKind.DATACARD_RIGHT, KbKind.COORDINATION_LEFT, KbKind.COORDINATION_RIGHT, KbKind.BRIEFING,
                    KbKind.WEATHER, KbKind.TARGETS_LEFT, KbKind.TARGETS_RIGHT, KbKind.SCHEDULE, KbKind.ATTACK)
                check(planner.none { KneeboardPrintSession.offered(it) } && KneeboardPages.kinds.count { KneeboardPrintSession.offered(it.id) } == KneeboardPrintSession.BRIEFING_KINDS.size,
                    "BMS briefing mode offers no page of the Planner's: ${KneeboardPages.kinds.filter { KneeboardPrintSession.offered(it.id) }.joinToString { it.id }}")
                check(claims.all { c -> KneeboardPrintSession.kind(c.dropLast(1).toInt(), c.last()) == KbKind.LEAVE && KneeboardPrintSession.madeAtPrint(c.dropLast(1).toInt(), c.last()) },
                    "every half made at PRINT (${claims.joinToString()}) is the briefing's page, nothing else planned on it")
                stage.frames(20, 30)
                check(KneeboardNotes.editing == null && WdpProbe.rects.containsKey("planner/Print/Pick/${dflt.firstOrNull() ?: 2}L"),
                    "it opens on the page table, not in the Noteboard editor", "editing ${KneeboardNotes.editing?.board}")
                stage.shot(File(pics, "window-linked-default.png"))
                // the Mission set button in BMS briefing mode lays its default, never a page of the Planner's
                check(stage.click("Print/LeaveAll") && KneeboardPrintSession.plan.isEmpty(), "Leave all empties the plan")
                check(stage.click("Print/MissionSet"), "Mission set is pressed")
                val plan = KneeboardPrintSession.plan.toMap()
                check(plan == wantDefault, "Mission set in BMS briefing mode lays its default again, no page of the Planner's", "$plan")
                // the picker: a claimed half opens no menu
                claims.firstOrNull()?.let { c ->
                    stage.click("Print/Pick/$c")
                    check(!WdpProbe.rects.keys.any { it.startsWith("planner/Print/Kind/") }, "a half made at PRINT ($c) opens no kind menu")
                }
                stage.frames(20, 30)   // the thumbnails
                stage.shot(File(pics, "window-linked.png"))
                // the picker: a half set by its menu, then set back to what the Mission set had there (since 1.3.9 the
                // Coordination Card's left half, so the print below is still the whole set)
                val was4L = KneeboardPrintSession.kind(4, 'L')
                if (stage.click("Print/Pick/4L") && stage.click("Print/Kind/${KbKind.BLANK}")) {
                    check(KneeboardPrintSession.kind(4, 'L') == KbKind.BLANK, "the picker sets a half (page 4 left: Blank)", KneeboardPrintSession.kind(4, 'L'))
                    stage.shot(File(pics, "window-picked.png"))
                    stage.click("Print/Pick/4L"); stage.click("Print/Kind/$was4L")
                    stage.frames(12)
                    check(KneeboardPrintSession.kind(4, 'L') == was4L, "and back to what it was ($was4L)", KneeboardPrintSession.kind(4, 'L'))
                } else check(false, "the picker opens and offers the kinds", "no rectangle for Print/Pick/4L or Print/Kind/blank")
                line("")

                // ---------------------------------------------------------------- 4. print
                line("== 4. Print (BMS briefing mode's default plan)")
                // what is printed: the plan's halves (1.4.1: BMS briefing mode's default, never a half made at PRINT)
                val printedJobs = KneeboardPrintSession.jobs()
                val printedPages = printedJobs.map { it.first }
                val halves = printedJobs.sumOf { (_, l, r) -> (if (l != KbKind.LEAVE) 1 else 0) + (if (r != KbKind.LEAVE) 1 else 0) }
                line("  planned: " + printedJobs.joinToString { (n, l, r) -> "$n: $l / $r" })
                check(printedPages.isNotEmpty() && claims.none { c -> c.dropLast(1).toInt() in printedPages && KneeboardPrintSession.kind(c.dropLast(1).toInt(), c.last()) != KbKind.LEAVE },
                    "nothing is printed on a half made at PRINT", printedJobs.joinToString())
                val here = KneeboardPrint.place(root, Bridge.install.theater)
                val shaBefore = shaTree(root)
                captures.clear()
                stage.onUi { KneeboardPrintSession.results = emptyList() }
                val t0 = System.currentTimeMillis()
                check(stage.click("Print/Print"), "the Print button is pressed", "")
                val trace = ArrayList<String>()
                var lastP: String? = ""
                val done = stage.until(180_000) {
                    val p = KneeboardPrintSession.progress
                    if (p != lastP) { trace += "${System.currentTimeMillis() - t0} ms: ${p ?: "(none)"}"; lastP = p }
                    !KneeboardPrintSession.busy && KneeboardPrintSession.results.isNotEmpty()
                }
                trace.forEach { line("  $it") }
                val took = System.currentTimeMillis() - t0
                val res = KneeboardPrintSession.results
                check(done, "the print finishes", "busy ${KneeboardPrintSession.busy}, ${res.size} answers")
                res.forEach { line("  ${it.file}: ${it.status}${it.reason?.let { r -> " — $r" } ?: ""}") }
                line("  took $took ms for ${captures.size} halves (capture, encode, send, write)")
                val files = printedPages.map { KneeboardPrint.pageName(it) }
                check(res.map { it.file }.sorted() == files.sorted() && res.all { it.status == KbFileResult.WRITTEN },
                    "the plan writes ${files.size} files: ${files.joinToString()}", res.joinToString { "${it.file} ${it.status}" })
                check(captures.size == halves && captures.all { it.first == 1024 && it.second == 1536 }, "$halves halves were drawn at 1024 x 1536", captures.joinToString { "${it.first}x${it.second}" })
                val shaAfter = shaTree(root)
                val changed = (shaBefore.keys + shaAfter.keys).filter { shaBefore[it] != shaAfter[it] }.sorted()
                check(changed.map { it.substringAfterLast('/') }.sorted() == files.sorted(), "only those files changed in the copy, and nothing new appeared", changed.joinToString())
                // each half in the file is the half the window drew (in the print's own order: page by page, left first)
                val order = printedJobs.flatMap { (n, l, r) -> listOfNotNull((n to 0).takeIf { l != KbKind.LEAVE }, (n to 1).takeIf { r != KbKind.LEAVE }) }
                for ((i, pr) in order.withIndex()) {
                    val (n, side) = pr
                    val f = here.page(n) ?: continue
                    val bytes = f.readBytes()
                    val info = Dds.header(bytes)
                    val cap = captures.getOrNull(i)?.third?.let { ImageIO.read(ByteArrayInputStream(it)) } ?: continue
                    val want = KneeboardPrint.raster(cap, info.width / 2, info.height)
                    val got = Dds.decode(bytes, info, 0, side * info.width / 2, 0, info.width / 2, info.height)
                    val db = Dds.psnr(want, got)
                    check(db >= 30.0, "page $n ${if (side == 0) "left" else "right"}: the file holds the half the window drew (%.1f dB, ${info.format})".format(db), "%.1f dB".format(db))
                }
                for (n in printedPages) {
                    val f = here.page(n) ?: continue
                    val bytes = f.readBytes()
                    runCatching { ImageIO.write(Dds.image(bytes, Dds.header(bytes)), "png", File(pics, "done-${f.nameWithoutExtension}.png")) }
                    for (side in 0..1) KneeboardPrint.halfImage(bytes, side, 512)?.let { ImageIO.write(it, "png", File(pics, "done-${f.nameWithoutExtension}-${if (side == 0) "left" else "right"}-as-seen.png")) }
                }
                val st2 = KneeboardPrintSession.state
                val owners = printedJobs.map { (n, _, _) -> st2?.pages?.firstOrNull { it.n == n } }
                check(owners.size == printedJobs.size && owners.zip(printedJobs).all { (o, j) ->
                        (j.second == KbKind.LEAVE || (o?.left == KbOwner.COMPANION && o.leftKind == j.second)) &&
                            (j.third == KbKind.LEAVE || (o?.right == KbOwner.COMPANION && o.rightKind == j.third)) },
                    "the owners read back: BMS Companion, with the kind printed on each half (" + printedJobs.joinToString { (n, l, r) -> "$n: $l/$r" } + ")",
                    owners.joinToString { "${it?.n}: ${it?.left}/${it?.leftKind} ${it?.right}/${it?.rightKind}" })
                // the briefing's halves are as they were: this window printed nothing there
                check(claims.all { c -> st2?.pages?.firstOrNull { it.n == c.dropLast(1).toInt() }?.let { (if (c.last() == 'L') it.leftKind else it.rightKind).let { k -> k == null || k in KbKind.AT_PRINT } } != false },
                    "the halves made at PRINT hold nothing of this window's after the print (${claims.joinToString()})")
                stage.frames(20, 30)
                stage.shot(File(pics, "window-printed.png"))
                // again: the same pages drawn again are the same pages
                val shaMid = shaTree(root)
                stage.onUi { KneeboardPrintSession.results = emptyList() }
                stage.click("Print/Print")
                stage.until(180_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.results.isNotEmpty() && KneeboardPrintSession.progress == null }
                val again = KneeboardPrintSession.results
                // the halves drawn the second time against the first: where they differ, when they do
                if (captures.size == 2 * halves) for (i in 0 until halves) {
                    val a = ImageIO.read(ByteArrayInputStream(captures[i].third)) ?: continue
                    val b = ImageIO.read(ByteArrayInputStream(captures[i + halves].third)) ?: continue
                    if (a.width != b.width || a.height != b.height) { line("  half ${order[i]}: drawn at another size the second time"); continue }
                    var n = 0; var x0 = Int.MAX_VALUE; var y0 = Int.MAX_VALUE; var x1 = -1; var y1 = -1
                    for (y in 0 until a.height) for (x in 0 until a.width) if (a.getRGB(x, y) != b.getRGB(x, y)) {
                        n++; x0 = minOf(x0, x); y0 = minOf(y0, y); x1 = maxOf(x1, x); y1 = maxOf(y1, y)
                    }
                    if (n > 0) {
                        line("  half ${order[i]}: $n pixels differ the second time, within x $x0-$x1, y $y0-$y1")
                        ImageIO.write(a, "png", File(pics, "again-${order[i].first}-${order[i].second}-first.png"))
                        ImageIO.write(b, "png", File(pics, "again-${order[i].first}-${order[i].second}-second.png"))
                    }
                }
                val sameFiles = shaTree(root) == shaMid
                check(again.size == files.size && again.all { it.status == KbFileResult.UNCHANGED } && sameFiles, "printing again changes nothing (the same page draws the same picture)",
                    again.joinToString { "${it.file} ${it.status}" } + if (sameFiles) "" else "; files changed")
                line("")

                // ---------------------------------------------------------------- 5. a test page
                line("== 5. Test page")
                val tn = (1..16).firstOrNull { n -> n !in set && KneeboardPrintSession.printable(KneeboardPrintSession.slot(n)) && KneeboardPrintSession.slot(n)?.printLeft == false && KneeboardPrintSession.slot(n)?.printRight == false }
                if (tn != null) {
                    stage.click("Print/LeaveAll")
                    // the half is picked by its picture: the middle of the cell is its kind's menu
                    stage.click("Print/Thumb/${tn}L")
                    check(KneeboardPrintSession.selN == tn && KneeboardPrintSession.selSide == 'L', "a half's picture picks it for the preview (page $tn left)",
                        "${KneeboardPrintSession.selN}${KneeboardPrintSession.selSide}")
                    stage.click("Print/TestPage")
                    check(KneeboardPrintSession.jobs().map { it.first } == listOf(tn) && KneeboardPrintSession.kind(tn, 'R') == KbKind.TEST,
                        "Leave all, then Test page on the page picked ($tn): only that page is planned, both knees", KneeboardPrintSession.jobs().toString())
                    val shaT = shaTree(root)
                    stage.onUi { KneeboardPrintSession.results = emptyList() }
                    stage.click("Print/Print")
                    stage.until(120_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.progress == null && KneeboardPrintSession.results.isNotEmpty() }
                    val r = KneeboardPrintSession.results
                    val ch = shaTree(root).let { a -> (a.keys + shaT.keys).filter { a[it] != shaT[it] } }
                    check(r.singleOrNull()?.status == KbFileResult.WRITTEN && ch.size == 1, "the test page is written to ${KneeboardPrint.pageName(tn)} alone", r.joinToString { "${it.file} ${it.status} ${it.reason ?: ""}" } + " changed $ch")
                    val to = KneeboardPrintSession.state?.pages?.firstOrNull { it.n == tn }
                    check(to?.left == KbOwner.COMPANION && to.leftKind == KbKind.TEST && to.rightKind == KbKind.TEST, "its owner reads back: BMS Companion, test page, both knees",
                        "${to?.left}/${to?.leftKind} ${to?.right}/${to?.rightKind}")
                    here.page(tn)?.readBytes()?.let { b ->
                        KneeboardPrint.halfImage(b, 0, 512)?.let { ImageIO.write(it, "png", File(pics, "test-page-$tn-left-as-seen.png")) }
                        runCatching { ImageIO.write(Dds.image(b, Dds.header(b)), "png", File(pics, "test-page-$tn.png")) }
                    }
                } else line("  (no page free for the test page)")
                line("")

                // ---------------------------------------------------------------- 6. the link drops
                line("== 6. The link drops")
                KneeboardPrintSession.missionSet()
                val planKept = KneeboardPrintSession.plan.toMap()
                MissionLink.forget()
                stage.frames(10)
                check(WdpProbe.rects.keys.none { it.startsWith("planner/Print/Half/") }, "the window turns into the note: no page table", "")
                stage.shot(File(pics, "window-link-lost.png"))
                val shaD = shaTree(root)
                stage.click("Print/Print")
                stage.frames(10)
                check(!KneeboardPrintSession.busy && shaTree(root) == shaD, "Print does nothing without the link", "")
                MissionLink.useThisPc()
                MissionLink.acquire(); acquired++
                val back = stage.until(20_000) { MissionLink.state.value is LinkState.Online && WdpProbe.rects.keys.any { it.startsWith("planner/Print/Half/") } }
                check(back && KneeboardPrintSession.plan.toMap() == planKept, "the link back brings the window back with the plan as it was", "${KneeboardPrintSession.plan}")
                line("")

                // ---------------------------------------------------------------- 7. BMS's page back
                line("== 7. Put BMS's page back")
                val bn = set.firstOrNull()
                val shipped = bn?.let { here.shippedPage(it) }
                if (bn != null && shipped != null && st2?.shipped == true) {
                    stage.click("Print/Thumb/${bn}L")
                    stage.onUi { KneeboardPrintSession.results = emptyList() }
                    stage.click("Print/PutBack")
                    stage.click("Print/PutBackPage")
                    stage.until(60_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.results.isNotEmpty() && KneeboardPrintSession.resultsOf?.startsWith("Put") == true }
                    val r = KneeboardPrintSession.results
                    val f = here.page(bn)!!
                    check(r.singleOrNull()?.status == KbFileResult.WRITTEN && sha(f.readBytes()) == sha(shipped.readBytes()), "page $bn is BMS's own again (SHA equal to BMS's shipped copy)",
                        r.joinToString { "${it.file} ${it.status} ${it.reason ?: ""}" })
                    val o = KneeboardPrintSession.state?.pages?.firstOrNull { it.n == bn }
                    check(o?.left == KbOwner.BMS && o.right == KbOwner.BMS, "and its owner reads back as BMS", "${o?.left}/${o?.right}")
                    stage.shot(File(pics, "window-put-back.png"))
                } else line("  (no shipped copy of page $bn in this theater)")
                line("")

                // ---------------------------------------------------------------- 8. Browse picture
                line("== 8. Browse picture (WDP's Browse Picture): a .png and a .dds on one page, stretched over each half")
                val pn = (1..16).firstOrNull { n -> n !in set && n != tn && KneeboardPrintSession.printable(KneeboardPrintSession.slot(n)) && KneeboardPrintSession.slot(n)?.printLeft == false }
                val pictureDir = File(outDir, "print-pictures").apply { mkdirs() }
                val png = File(pictureDir, "quadrants.png")
                val source = quadrants(640, 400)
                ImageIO.write(source, "png", png)
                // a .dds from the copy (read, never written here): a page BMS ships, or the page file itself
                val ddsSrc = listOfNotNull(pn?.let { here.shippedPage(it) }, here.shippedPage(1), here.page(16)).firstOrNull { it.isFile }
                val dds = ddsSrc?.let { s -> File(pictureDir, "picture.dds").also { s.copyTo(it, overwrite = true) } }
                val asked = CopyOnWriteArrayList<com.bmscompanion.app.data.FileRequest>()
                var answer: String? = png.path
                com.bmscompanion.app.data.PcFiles.testAnswer = { r -> asked += r; answer }
                if (pn == null) line("  (no page free for the pictures)") else try {
                    stage.click("Print/LeaveAll")
                    stage.click("Print/Thumb/${pn}L")
                    check(stage.click("Print/Browse"), "the Browse picture… button is there", "")
                    val opened = stage.until(20_000) { KneeboardPrintSession.browse != null && KneeboardPictures.cached(png.path)?.let { it.image != null || it.error != null } == true }
                    val req = asked.lastOrNull()
                    check(req?.title == "Open picture" && req.filters.firstOrNull()?.extensions?.containsAll(listOf("jpg", "png", "bmp", "dds")) == true &&
                        req.filters.drop(1).map { it.extensions.firstOrNull() } == listOf("jpg", "png", "bmp", "dds"),
                        "the Open picture window: WDP's title, every picture type first, then WDP's four", "${req?.title}: ${req?.filters?.joinToString { it.label }}")
                    check(req?.startDir == "@bms" || req?.startDir?.contains("print-pictures") == true, "it starts where the last picture was, else in the Falcon BMS folder", "${req?.startDir}")
                    val loaded = KneeboardPictures.cached(png.path)
                    check(opened && loaded?.image != null && loaded.info?.width == 640 && loaded.info.height == 400 && loaded.info.format == "PNG",
                        "the chooser opens on the picture, read by the PC (${loaded?.info?.format} ${loaded?.info?.width} x ${loaded?.info?.height})", loaded?.error ?: "not read")
                    check(KneeboardPrintSession.browse?.page == pn, "on the page picked in the table ($pn)", "${KneeboardPrintSession.browse?.page}")
                    stage.shot(File(pics, "window-browse-picture.png"))
                    check(stage.click("Print/Pic/InsertL") && KneeboardPrintSession.kind(pn, 'L') == KbKind.PICTURE && KneeboardPrintSession.picture(pn, 'L') == png.path &&
                        KneeboardPrintSession.browse == null, "← Insert left puts it on page $pn's left half and closes the chooser",
                        "${KneeboardPrintSession.kind(pn, 'L')} ${KneeboardPrintSession.picture(pn, 'L')}")
                    // the right half through its own menu: Picture… opens the same window for that half
                    if (dds != null) {
                        answer = dds.path
                        stage.click("Print/Pick/${pn}R")
                        check(stage.click("Print/Kind/${KbKind.PICTURE}"), "the half's menu offers Picture…", "")
                        stage.until(20_000) { KneeboardPrintSession.browse != null && KneeboardPictures.cached(dds.path)?.let { it.image != null || it.error != null } == true }
                        val d = KneeboardPictures.cached(dds.path)
                        check(d?.image != null && d.info?.format?.startsWith("DDS") == true, "a .dds is read by the PC too (${d?.info?.format} ${d?.info?.width} x ${d?.info?.height})", d?.error ?: "not read")
                        check(KneeboardPrintSession.browse?.side == 'R' && KneeboardPrintSession.browse?.page == pn, "the chooser opens for that half (page $pn, right)", "${KneeboardPrintSession.browse?.page}${KneeboardPrintSession.browse?.side}")
                        stage.click("Print/Pic/InsertR")
                        // the half keeps its picture when set to another kind (WDP's m_Right[n].File): its Picture… then
                        // opens the chooser on that picture again, without the file window
                        stage.click("Print/Pick/${pn}R"); stage.click("Print/Kind/${KbKind.BLANK}")
                        val keptPath = KneeboardPrintSession.picture(pn, 'R')
                        val askedNow = asked.size
                        stage.click("Print/Pick/${pn}R"); stage.click("Print/Kind/${KbKind.PICTURE}")
                        stage.until(10_000) { KneeboardPrintSession.browse != null }
                        check(KneeboardPrintSession.kind(pn, 'R') == KbKind.BLANK && keptPath == dds.path && asked.size == askedNow &&
                            KneeboardPrintSession.browse?.path == dds.path && KneeboardPrintSession.browse?.side == 'R',
                            "a half set to Blank keeps its picture, and its Picture… opens the chooser on it again without asking for a file",
                            "kind ${KneeboardPrintSession.kind(pn, 'R')}, kept $keptPath, asked ${asked.size - askedNow}, chooser ${KneeboardPrintSession.browse?.path}")
                        stage.click("Print/Pic/InsertR")
                        check(KneeboardPrintSession.kind(pn, 'R') == KbKind.PICTURE && KneeboardPrintSession.picture(pn, 'R') == dds.path, "and Insert right → puts it back",
                            "${KneeboardPrintSession.kind(pn, 'R')} ${KneeboardPrintSession.picture(pn, 'R')}")
                    }
                    // the plan and the pictures are kept on the device: what the next launch finds is the same plan
                    val planNow = KneeboardPrintSession.plan.toMap()
                    val picsNow = KneeboardPrintSession.pictures.toMap()
                    stage.onUi { KneeboardPrintSession.reloadSaved() }
                    check(KneeboardPrintSession.plan.toMap() == planNow && KneeboardPrintSession.pictures.toMap() == picsNow && KneeboardPrintSession.planned,
                        "the plan and each half's picture are kept on the device between launches (${KneeboardPrintSession.SAVED_KEY})",
                        "kept ${KneeboardPrintSession.plan} ${KneeboardPrintSession.pictures}, was $planNow $picsNow")
                    // Cancel leaves the plan as it was
                    val planBefore = KneeboardPrintSession.plan.toMap()
                    answer = png.path
                    stage.click("Print/Browse")
                    stage.until(10_000) { KneeboardPrintSession.browse != null }
                    // the chooser's page buttons and Another picture… each do what they say
                    val p0 = KneeboardPrintSession.browse?.page ?: 0
                    val step = if (p0 < 16) 1 else -1
                    stage.click(if (step > 0) "Print/Pic/Next" else "Print/Pic/Prev"); stage.frames(3)
                    val p1 = KneeboardPrintSession.browse?.page
                    stage.click(if (step > 0) "Print/Pic/Prev" else "Print/Pic/Next"); stage.frames(3)
                    val p2 = KneeboardPrintSession.browse?.page
                    check(p0 in 1..16 && p1 == p0 + step && p2 == p0, "the chooser's + and − move its page ($p0 → $p1 → $p2)", "$p0 → $p1 → $p2")
                    val askedBefore = asked.size
                    stage.click("Print/Pic/Browse")
                    stage.until(10_000) { asked.size > askedBefore && KneeboardPrintSession.browse?.path == png.path }
                    check(asked.size > askedBefore && asked.last().title == "Open picture" && KneeboardPrintSession.browse?.path == png.path,
                        "Another picture… opens the Open picture window again, and the chooser stays open on what it answers", "${asked.size - askedBefore} asked")
                    stage.click("Print/Pic/Cancel")
                    check(KneeboardPrintSession.browse == null && KneeboardPrintSession.plan.toMap() == planBefore, "Cancel closes the chooser and changes nothing", "${KneeboardPrintSession.plan}")
                    stage.frames(20, 30)
                    stage.shot(File(pics, "window-pictures-planned.png"))
                    // print: the page file holds each picture stretched over its half
                    val shaP = shaTree(root)
                    captures.clear()
                    stage.onUi { KneeboardPrintSession.results = emptyList() }
                    stage.click("Print/Print")
                    stage.until(120_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.progress == null && KneeboardPrintSession.results.isNotEmpty() }
                    val r = KneeboardPrintSession.results
                    val ch = shaTree(root).let { a -> (a.keys + shaP.keys).filter { a[it] != shaP[it] } }
                    check(r.singleOrNull()?.status == KbFileResult.WRITTEN && ch.map { it.substringAfterLast('/') } == listOf(KneeboardPrint.pageName(pn)),
                        "the pictures are written to ${KneeboardPrint.pageName(pn)} alone", r.joinToString { "${it.file} ${it.status} ${it.reason ?: ""}" } + " changed $ch")
                    check(captures.isEmpty(), "no Picture half is captured on the device: the PC draws it from the file", "${captures.size} captured")
                    // the .dds as the PC reads it, whole
                    val ddsImg = dds?.let { (PictureFile.read(it) as? PictureFile.Read.Ok)?.img }
                    // compared at a quarter of the half's size: the stretch, not the finest detail, is what is checked
                    here.page(pn)?.readBytes()?.let { bytes ->
                        val info = Dds.header(bytes)
                        val db = Dds.psnr(small(source), small(halfOf(bytes, info, 0)))
                        check(db >= 24.0, "the left half is the .png stretched over the whole half, as WDP stretches it (%.1f dB against the picture stretched)".format(db), "%.1f dB".format(db))
                        if (dds != null) {
                            val db2 = ddsImg?.let { Dds.psnr(small(it), small(halfOf(bytes, info, 1))) } ?: 0.0
                            check(db2 >= 22.0, "the right half is the .dds stretched over its half (%.1f dB)".format(db2), "%.1f dB".format(db2))
                        }
                        KneeboardPrint.halfImage(bytes, 0, 512)?.let { ImageIO.write(it, "png", File(pics, "picture-page-$pn-left-as-seen.png")) }
                        KneeboardPrint.halfImage(bytes, 1, 512)?.let { ImageIO.write(it, "png", File(pics, "picture-page-$pn-right-as-seen.png")) }
                    }
                    val o = KneeboardPrintSession.state?.pages?.firstOrNull { it.n == pn }
                    check(o?.left == KbOwner.COMPANION && o.leftKind == KbKind.PICTURE && (dds == null || o.rightKind == KbKind.PICTURE),
                        "the owner reads back: BMS Companion, Picture (the header's tag carries the new kind)", "${o?.left}/${o?.leftKind} ${o?.right}/${o?.rightKind}")
                    // full detail: a picture made at the half's own size, with rules one pixel thick, keeps every rule (a
                    // device's 1024 x 1536 capture stretched 4/3 lost a quarter of its rows and blurred the rest)
                    val halfW = here.page(pn)?.let { f -> RandomAccessFile(f, "r").use { raf -> ByteArray(Dds.HEADER).also { raf.readFully(it) } }.let { Dds.header(it, f.length()).width / 2 } } ?: 1024
                    val rules = rules(halfW, halfW * 2)
                    val rulesFile = File(pictureDir, "rules.png").also { ImageIO.write(rules, "png", it) }
                    stage.onUi { KneeboardPrintSession.pictures["${pn}L"] = rulesFile.path }
                    stage.onUi { KneeboardPrintSession.results = emptyList() }
                    stage.click("Print/Print")
                    stage.until(120_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.progress == null && KneeboardPrintSession.results.isNotEmpty() }
                    here.page(pn)?.readBytes()?.let { bytes ->
                        val info = Dds.header(bytes)
                        val got = Dds.decode(bytes, info, 0, 0, 0, info.width / 2, info.height)
                        val want = rules.getRGB(0, 0, rules.width, rules.height, null, 0, rules.width)
                        val db = if (want.size == got.size) Dds.psnr(want, got) else 0.0
                        // every rule's row is dark in the middle of the half, and the rows between are white
                        val x = info.width / 4
                        val ruleRows = (0 until info.height).filter { y -> (rules.getRGB(x, y) and 0xFF) < 128 }
                        val kept = ruleRows.count { y -> (got[y * (info.width / 2) + x] and 0xFF) < 128 }
                        check(db >= 30.0 && kept == ruleRows.size,
                            "a ${rules.width} x ${rules.height} picture of one-pixel rules is in the half pixel for pixel (%.1f dB, $kept of ${ruleRows.size} rules kept)".format(db),
                            "%.1f dB, $kept of ${ruleRows.size} rules; ${KneeboardPrintSession.results.joinToString { "${it.file} ${it.status} ${it.reason ?: ""}" }}".format(db))
                        KneeboardPrint.halfImage(bytes, 0, 512)?.let { ImageIO.write(it, "png", File(pics, "picture-rules-as-seen.png")) }
                    }
                    stage.onUi { KneeboardPrintSession.pictures["${pn}L"] = png.path }
                    stage.onUi { KneeboardPrintSession.results = emptyList() }
                    stage.click("Print/Print")
                    stage.until(120_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.progress == null && KneeboardPrintSession.results.isNotEmpty() }
                    // a picture gone by print time: its half is left as it is, and the window says why
                    val gone = File(pictureDir, "gone.png").also { ImageIO.write(source, "png", it) }
                    stage.onUi { KneeboardPrintSession.pictures["${pn}L"] = gone.path }
                    gone.delete()
                    val shaG = shaTree(root)
                    stage.onUi { KneeboardPrintSession.results = emptyList() }
                    stage.click("Print/Print")
                    stage.until(120_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.progress == null && KneeboardPrintSession.results.isNotEmpty() }
                    val rg = KneeboardPrintSession.results
                    val refused = rg.firstOrNull { it.status == KbFileResult.REFUSED }
                    val leftSame = here.page(pn)?.readBytes()?.let { b -> Dds.psnr(small(source), small(halfOf(b, Dds.header(b), 0))) } ?: 0.0
                    check(refused != null && refused.reason?.contains("gone.png") == true && refused.file.contains("left knee") && leftSame >= 24.0,
                        "a picture gone by print time leaves its half as it is, and the window says why", rg.joinToString { "${it.file} ${it.status}: ${it.reason ?: ""}" })
                    line("  ${refused?.file}: ${refused?.reason}")
                    // the other half is still sent; the file may be rewritten (its three smallest levels are rebuilt from both
                    // halves, the kept one now from its compressed blocks), so what is checked is that the right half is the .dds still
                    if (dds != null) {
                        val rightSame = here.page(pn)?.readBytes()?.let { b -> ddsImg?.let { Dds.psnr(small(it), small(halfOf(b, Dds.header(b), 1))) } } ?: 0.0
                        val chG = shaTree(root).let { a -> (a.keys + shaG.keys).filter { a[it] != shaG[it] } }.map { it.substringAfterLast('/') }
                        check(rg.any { it.file == KneeboardPrint.pageName(pn) && it.status != KbFileResult.REFUSED } && rightSame >= 22.0 &&
                            chG.all { it == KneeboardPrint.pageName(pn) },
                            "the other half is still sent: the right half is the .dds again (%.1f dB), and no other file changed".format(rightSame),
                            rg.joinToString { "${it.file} ${it.status}" } + " changed $chG")
                    }
                    stage.shot(File(pics, "window-picture-gone.png"))
                    stage.onUi { KneeboardPrintSession.pictures["${pn}L"] = png.path }
                } finally {
                    com.bmscompanion.app.data.PcFiles.testAnswer = null
                }
                line("")

                // ---------------------------------------------------------------- 9. Planner mode
                line("== 9. Planner mode: nothing is made at PRINT, the Mission set starts at page 1")
                val claimedNow = KneeboardPrintSession.state?.pages.orEmpty().filter { it.printLeft || it.printRight }.map { it.n }
                line("  made at PRINT: page ${claimedNow.ifEmpty { listOf("none") }.joinToString()}")
                val stock = KneeboardPrintSession.state?.let { s0 -> s0.copy(pages = s0.pages.map { it.copy(printLeft = it.n == 1, printRight = it.n == 1) }) }
                check(KneeboardPrintSession.missionPages(stock?.copy(mode = MissionMode.BRIEFING)) == listOf(2, 3, 4), "BMS briefing mode, page 1 made at PRINT: the Mission set is on pages 2, 3 and 4",
                    "${KneeboardPrintSession.missionPages(stock?.copy(mode = MissionMode.BRIEFING))}")
                check(KneeboardPrintSession.missionPages(stock?.copy(mode = MissionMode.WDP)) == listOf(1, 2, 3), "Planner mode, the same marks: the Mission set is on pages 1, 2 and 3",
                    "${KneeboardPrintSession.missionPages(stock?.copy(mode = MissionMode.WDP))}")
                // a theater with fewer free pages: the pairs that fit, Briefing and Weather first
                val two = stock?.let { s0 -> s0.copy(mode = MissionMode.BRIEFING, pages = s0.pages.map { if (it.n > 3) it.copy(missing = true) else it }) }
                check(KneeboardPrintSession.missionPages(two) == listOf(2, 3), "BMS briefing mode with only pages 1-3 in the theater: the first two pairs that fit (2, 3)",
                    "${KneeboardPrintSession.missionPages(two)}")
                val claims1 = KneeboardPrintSession.slot(1)?.let { it.printLeft && it.printRight } == true
                check(claims1, "page 1 is marked as made at PRINT for this part")
                // an untouched Mission set of BMS briefing mode is laid again when the PC is switched to Planner mode
                stage.onUi { KneeboardPrintSession.missionSet() }
                val briefingSet = KneeboardPrintSession.plan.toMap()
                check(!claims1 || (briefingSet["1L"] == null && briefingSet["1R"] == null), "BMS briefing mode the Mission set leaves page 1 to the briefing", "$briefingSet")
                Bridge.update { it.copy(MissionSource = MissionMode.WDP) }
                stage.load { KneeboardPrintSession.load() }
                stage.frames(10)
                val wdpSet = KneeboardPrintSession.missionPages()
                check(KneeboardPrintSession.state?.mode == MissionMode.WDP, "the PC says it is in Planner mode with the pages", "${KneeboardPrintSession.state?.mode}")
                // (1.4.1: one plan per mode — Planner mode has its own, here its first: the Mission set from page 1)
                check(wdpSet == listOf(1, 2, 3) && KneeboardPrintSession.plan.toMap() == missionPlan(wdpSet) && KneeboardPrintSession.planMode == MissionMode.WDP,
                    "Planner mode has its own plan, the other mode's put aside: the Mission set, Briefing + Weather on page 1, DataCard on 2, Coordination on 3",
                    "before $briefingSet, now ${KneeboardPrintSession.plan}; ${KneeboardPrintSession.relaid}")
                if (claims1) check(briefingSet != KneeboardPrintSession.plan.toMap(), "the switch moved the set: BMS briefing mode had it on pages ${briefingSet.keys.map { it.dropLast(1) }.distinct().sorted().joinToString(", ")}, Planner mode on ${wdpSet.joinToString(", ")}",
                    "before $briefingSet, now ${KneeboardPrintSession.plan}")
                stage.frames(20, 30)
                stage.shot(File(pics, "window-wdp-mode.png"))
                // the window's first opening in Planner mode: the Mission set on page 1
                stage.load { KneeboardPrintSession.planned = false; KneeboardPrintSession.plan.clear(); KneeboardPrintSession.load() }
                check(KneeboardPrintSession.plan.toMap() == missionPlan(listOf(1, 2, 3)) && KneeboardPrintSession.relaid == null,
                    "opened first in Planner mode, the window is on the Mission set: Briefing + Weather on page 1, DataCard on 2, Coordination on 3", "${KneeboardPrintSession.plan}")
                // print in Planner mode: page 1 is written
                val shaW = shaTree(root)
                stage.onUi { KneeboardPrintSession.results = emptyList() }
                stage.click("Print/Print")
                stage.until(180_000) { !KneeboardPrintSession.busy && KneeboardPrintSession.progress == null && KneeboardPrintSession.results.isNotEmpty() }
                val rw = KneeboardPrintSession.results
                val chW = shaTree(root).let { a -> (a.keys + shaW.keys).filter { a[it] != shaW[it] } }.map { it.substringAfterLast('/') }.sorted()
                val p1 = KneeboardPrintSession.state?.pages?.firstOrNull { it.n == 1 }
                check(rw.any { it.file == KneeboardPrint.pageName(1) && it.status == KbFileResult.WRITTEN } && KneeboardPrint.pageName(1) in chW &&
                    p1?.left == KbOwner.COMPANION && p1.leftKind == KbKind.BRIEFING && p1.rightKind == KbKind.WEATHER,
                    "Print writes the Briefing and the Weather on page 1 (${KneeboardPrint.pageName(1)}) in Planner mode", rw.joinToString { "${it.file} ${it.status} ${it.reason ?: ""}" } + "; changed $chW")
                // one plan per mode (1.4.1): Planner mode's plan (with the Planner's pages on page 1) is put aside in BMS
                // briefing mode, whose own comes back with page 1 the briefing's; it comes back with Planner mode
                stage.onUi { KneeboardPrintSession.set(5, 'L', KbKind.BLANK) }
                val handPlan = KneeboardPrintSession.plan.toMap()
                Bridge.update { it.copy(MissionSource = MissionMode.BRIEFING) }
                stage.load { KneeboardPrintSession.load() }
                val s9 = KneeboardPrintSession
                check(s9.plan.toMap() == briefingSet && (!claims1 || (s9.kind(1, 'L') == KbKind.LEAVE && s9.kind(1, 'R') == KbKind.LEAVE)) &&
                    (1..16).none { n -> listOf('L', 'R').any { side -> !s9.offered(s9.kind(n, side)) } } && s9.jobs().none { it.first == 1 && claims1 },
                    "switched to BMS briefing mode: BMS briefing mode's own plan back, page 1 the briefing's, no page of the Planner's", "${s9.plan}")
                stage.frames(20, 30)
                stage.shot(File(pics, "window-briefing-after-planner.png"))
                Bridge.update { it.copy(MissionSource = MissionMode.WDP) }
                stage.load { s9.load() }
                check(s9.plan.toMap() == handPlan && s9.madeIn == MissionMode.WDP && s9.relaid == null,
                    "switched back to Planner mode: the WDP-mode plan changed by hand comes back as it was", "${s9.plan}")
                Bridge.update { it.copy(MissionSource = MissionMode.BRIEFING) }
                stage.load { s9.load() }
                // a plan kept by a build before 1.3.9 (no layout): its untouched Mission set (the two cards on 2 and 3) is
                // laid again in the three-pair layout; one the pilot changed by hand is kept as it is
                val oldCards = """{"2L":"${KbKind.DATACARD_LEFT}","2R":"${KbKind.DATACARD_RIGHT}","3L":"${KbKind.COORDINATION_LEFT}","3R":"${KbKind.COORDINATION_RIGHT}"}"""
                stage.load {
                    com.bmscompanion.app.data.Repo.putString(KneeboardPrintSession.SAVED_KEY, """{"plan":$oldCards,"planned":true,"laidFor":"${MissionMode.BRIEFING}","madeIn":"${MissionMode.BRIEFING}"}""")
                    KneeboardPrintSession.reloadSaved()
                    KneeboardPrintSession.load()
                }
                val relaidOld = KneeboardPrintSession.plan.toMap()
                // (1.4.1: in BMS briefing mode an untouched default is laid again as BMS briefing mode's default, the Noteboard first)
                check(relaidOld == KneeboardPrintSession.defaultPlan() && relaidOld.containsValue(KbKind.NOTES) && KneeboardPrintSession.layout == KneeboardPrintSession.LAYOUT &&
                    KneeboardPrintSession.relaid?.contains("Noteboard") == true,
                    "an untouched Mission set an earlier build kept (DataCard 2, Coordination 3) is laid again as BMS briefing mode's default (the Noteboard first), and the window says so",
                    "$relaidOld; ${KneeboardPrintSession.relaid}")
                stage.load {
                    com.bmscompanion.app.data.Repo.putString(KneeboardPrintSession.SAVED_KEY, """{"plan":$oldCards,"planned":true,"madeIn":"${MissionMode.BRIEFING}"}""")
                    KneeboardPrintSession.reloadSaved()
                    KneeboardPrintSession.load()
                }
                check(KneeboardPrintSession.plan.toMap().size == 4 && KneeboardPrintSession.plan["2L"] == KbKind.DATACARD_LEFT && KneeboardPrintSession.plan["3R"] == KbKind.COORDINATION_RIGHT,
                    "an earlier build's plan changed by hand is kept as it is", "${KneeboardPrintSession.plan}")
                check(KneeboardPrintSession.jobs().isEmpty(), "and in BMS briefing mode its Planner pages are not printed (left as they are)", "${KneeboardPrintSession.jobs()}")
                stage.onUi { KneeboardPrintSession.missionSet() }
                stage.load { KneeboardPrintSession.load() }
                line("")

                // the narrow layout, for the picture
                PlannerWindows.show(PlannerWindow.PRINT)
            } finally {
                stage.close()
            }
            // ---------------------------------------------------------------- 10. every control in the window
            // a window tall enough for the whole kind menu to show without scrolling
            line("== 10. Every control in the window, pressed (none may throw; each does what it is for)")
            val tall = Stage(SCENE_W, 1400)
            try {
                tall.frames(12)
                sweep(tall, pictureDir = File(outDir, "print-pictures"), line = ::line, check = ::check)
                tall.shot(File(pics, "window-swept.png"))
            } finally { tall.close() }
            line("")
            val phone = Stage(400, 820)
            try {
                phone.frames(20, 30)
                phone.shot(File(pics, "window-phone.png"))
                check(WdpProbe.rects.containsKey("planner/Print/Preview"), "a phone's window shows the table and the preview under it", "")
            } finally { phone.close() }
            line("")
            // ---------------------------------------------------------------- 11. Add to kneeboard from the chart viewer
            line("== 11. Add to kneeboard (the chart viewer): the page chosen in the window, two charts on two halves")
            val cs = Stage(SCENE_W, SCENE_H)
            try {
                val s = KneeboardPrintSession
                val one = "charts/00afc0c9a17f2275-1.webp"
                val two = "charts/00afc0c9a17f2275-2.webp"
                cs.onUi { s.leaveAll() }
                cs.onUi { com.bmscompanion.app.ui.screens.wdp.ChartToKneeboard.add(one, "Check · chart page 1") }
                cs.frames(20, 30)
                val first = s.chartBrowse
                check(PlannerWindows.open == PlannerWindow.PRINT && first != null && WdpProbe.rects.containsKey("planner/Print/Chart/InsertR"),
                    "Add to kneeboard opens the window on the chart chooser", "${PlannerWindows.open} ${first?.page}")
                val p1 = first?.page ?: 0
                val side1 = first?.side ?: 'L'
                check(p1 in 1..16 && s.kind(p1, side1) == KbKind.LEAVE, "the chooser offers a half with nothing planned", "page $p1 $side1")
                cs.shot(File(pics, "chart-chooser.png"))
                cs.click(if (side1 == 'L') "Print/Chart/InsertL" else "Print/Chart/InsertR")
                cs.frames(8)
                check(s.chartBrowse == null && s.plan["$p1$side1"] == KbKind.CHART && s.charts["$p1$side1"]?.file == one,
                    "Insert puts the chart on that half and the table comes back", "${s.plan}")
                cs.onUi { com.bmscompanion.app.ui.screens.wdp.ChartToKneeboard.add(two, "Check · chart page 2") }
                cs.frames(20, 30)
                val second = s.chartBrowse
                check(second != null && "${second.page}${second.side}" != "$p1$side1" && s.kind(second.page, second.side ?: 'L') == KbKind.LEAVE,
                    "a second chart is offered another half, not the first one's", "${second?.page}${second?.side}")
                cs.click(if (second?.side == 'L') "Print/Chart/InsertL" else "Print/Chart/InsertR")
                cs.frames(8)
                // (a half set to another kind keeps its chart pick, as a picture half keeps its path: count the planned ones)
                val chartHalves = s.plan.filterValues { it == KbKind.CHART }.keys
                check(s.charts["$p1$side1"]?.file == one && chartHalves.size == 2 && chartHalves.count { s.charts[it]?.file == two } == 1,
                    "both charts are planned, each on its own half", "${s.plan} ${s.charts}")
                // the same page picked by hand: Insert there replaces the first chart
                cs.onUi { com.bmscompanion.app.ui.screens.wdp.ChartToKneeboard.add(two, "Check · chart page 2 again") }
                cs.frames(20, 30)
                cs.onUi { s.chartBrowse?.page = p1 }
                cs.frames(6)
                cs.click(if (side1 == 'L') "Print/Chart/InsertL" else "Print/Chart/InsertR")
                cs.frames(8)
                check(s.charts["$p1$side1"]?.title == "Check · chart page 2 again", "the same page picked by hand replaces the chart there", "${s.charts}")
                // Cancel leaves the plan as it was
                val planBefore = s.plan.toMap()
                cs.onUi { com.bmscompanion.app.ui.screens.wdp.ChartToKneeboard.add(one, "Check · cancelled") }
                cs.frames(20, 30)
                cs.click("Print/Chart/Cancel")
                cs.frames(6)
                check(s.chartBrowse == null && s.plan.toMap() == planBefore, "Cancel leaves the plan as it was", "${s.plan}")
                cs.shot(File(pics, "chart-placed.png"))
            } finally { cs.close() }
        } catch (e: Throwable) {
            fails++
            line("FAIL: threw ${e::class.java.simpleName}: ${e.message}")
            e.stackTrace.take(14).forEach { line("    at $it") }
        } finally {
            PlannerWindows.close()
            repeat(acquired) { runCatching { MissionLink.release() } }
            Platform.encodePng = oldEncode
            WdpProbe.on = wasProbe
            Bridge.update { before }
            if (!wasRunning) Bridge.stop()
            for ((k, v) in kept) runCatching { com.bmscompanion.app.data.Repo.putString(k, v) }
            runCatching { KneeboardPrintSession.reloadSaved() }
        }
        line("")
        line(if (fails == 0) "ALL PASS" else "$fails FAIL")
        return out.toString()
    }

    /**
     * Part 10: every control the Upd Kneeboard window draws, pressed through its own probe with the state set so that
     * the press has something to do: a half's thumb, cell and kind menu (every kind in it), the buttons under the table,
     * the chooser's controls, Help. A press that throws, or a control whose press does nothing, fails. Print and Put
     * BMS's page back (page) are pressed and checked against the files in parts 4-9; Put BMS's pages back (all 16) is
     * opened but not pressed. (`--wdpclicktest` presses WDP's own forms; this window is the app's, so it is pressed here.)
     */
    private fun sweep(stage: Stage, pictureDir: File, line: (String) -> Unit, check: (Boolean, String, String) -> Unit) {
        val s = KneeboardPrintSession
        val picture = File(pictureDir, "quadrants.png").takeIf { it.isFile }
        var asks = 0
        var askMark = 0
        com.bmscompanion.app.data.PcFiles.testAnswer = { asks++; picture?.path }
        var pressed = 0
        val dead = ArrayList<String>()
        val threw = ArrayList<String>()
        /**
         * Presses [probe] after [setup]; [did] says whether the press did what it is for (waited for up to 5 s). A menu
         * left open is closed first, unless the press is on it ([inMenu]).
         */
        fun press(probe: String, what: String, setup: () -> Unit = {}, inMenu: Boolean = false, did: () -> Boolean) {
            try {
                if (!inMenu && WdpProbe.rects.keys.any { it.startsWith("planner/Print/Kind/") || it == "planner/Print/PutBackPage" }) {
                    stage.click("Print/Preview"); Thread.sleep(100); stage.frames(4)
                }
                if (PlannerWindows.open != PlannerWindow.PRINT) { PlannerWindows.show(PlannerWindow.PRINT); stage.frames(6) }
                stage.onUi { setup() }
                // a menu that just closed takes a moment to leave, and a press while it is there only closes it
                Thread.sleep(80)
                stage.frames(3)
                if (!stage.click(probe)) { dead += "$probe (not on screen)"; return }
                pressed++
                if (!stage.until(5_000) { did() }) dead += "$probe: $what"
            } catch (e: Throwable) {
                val c = (e as? java.util.concurrent.ExecutionException)?.cause ?: e
                threw += "$probe: ${c::class.java.simpleName}: ${c.message}"
            }
        }
        try {
            PlannerWindows.show(PlannerWindow.PRINT)
            stage.onUi { s.missionSet() }
            stage.frames(10)
            // in BMS briefing mode not the pages made at PRINT (they open no menu and take nothing)
            val pages = s.state?.pages.orEmpty().filter { s.printable(it) && !s.madeAtPrint(it.n, 'L') && !s.madeAtPrint(it.n, 'R') }.map { it.n }
            val a = pages.firstOrNull() ?: run { line("  (no page can be printed: nothing to press)"); return }
            val b = pages.firstOrNull { it != a } ?: a
            // the table: a half's picture and its cell pick it for the preview
            press("Print/Thumb/${a}L", "picks page $a left", { s.selN = b; s.selSide = 'R' }) { s.selN == a && s.selSide == 'L' }
            press("Print/Half/${b}R", "picks page $b right", { s.selN = a; s.selSide = 'L' }) { s.selN == b && s.selSide == 'R' }
            // the kind menu of a half, and every kind in it
            for (k in KneeboardPages.kinds) {
                val want = if (k.id == KbKind.LEAVE) KbKind.BLANK else KbKind.LEAVE
                // a chart page (1.4.2) is in a half's menu only once the chart viewer put one there
                if (k.id == KbKind.CHART) s.charts["${b}L"] = com.bmscompanion.app.ui.screens.wdp.KbChartPick("charts/00afc0c9a17f2275-2.webp", "Check · an instrument chart")
                if (!s.offered(k.id)) {
                    // BMS briefing mode (1.4.1): a page of the Planner's is not in the menu at all
                    press("Print/Pick/${b}L", "opens the kind menu, without ${k.id} (a page of the Planner's)", { s.cancelPicture(); KneeboardTargets.picking = null; KneeboardNotes.editing = null; s.set(b, 'L', want) }) {
                        WdpProbe.rects.keys.any { it.startsWith("planner/Print/Kind/") } && !WdpProbe.rects.containsKey("planner/Print/Kind/${k.id}")
                    }
                    continue
                }
                press("Print/Pick/${b}L", "opens the kind menu", { s.cancelPicture(); KneeboardTargets.picking = null; KneeboardNotes.editing = null; s.set(b, 'L', want) }) { WdpProbe.rects.containsKey("planner/Print/Kind/${k.id}") }
                if (k.id in KneeboardNotes.ids) {
                    // a Noteboard (1.4.1): the half takes it and its editor opens in place of the table; Done closes it
                    press("Print/Kind/${k.id}", "sets the half to ${k.id} and opens its editor", {}, inMenu = true) {
                        s.kind(b, 'L') == k.id && KneeboardNotes.editing?.board == KneeboardNotes.boardOf(k.id)
                    }
                    press("Print/Notes/Done", "closes the editor, the table back", {}) { KneeboardNotes.editing == null }
                } else if (k.id == KbKind.PICTURE) {
                    press("Print/Kind/${k.id}", "opens Browse picture for the half", {}, inMenu = true) { s.browse != null }
                    stage.onUi { s.cancelPicture() }
                } else if (k.id == KbKind.TARGET_PICTURES) {
                    press("Print/Kind/${k.id}", "sets the half to target pictures and opens the picker", {}, inMenu = true) {
                        KneeboardTargets.picking?.let { it.n == b && it.side == 'L' } == true
                    }
                    stage.onUi { KneeboardTargets.picking = null }
                } else {
                    press("Print/Kind/${k.id}", "sets the half to ${k.id}", {}, inMenu = true) { s.kind(b, 'L') == k.id }
                }
            }
            // the target pictures picker (1.4.0): its buttons; Default and Done only where the mission names targets
            val t = KneeboardTargets
            kotlinx.coroutines.runBlocking { t.load(force = true) }
            val hasTargets = t.entries().isNotEmpty()
            fun openPicker() { s.set(b, 'L', KbKind.TARGET_PICTURES); t.pick(b, 'L') }
            if (hasTargets) {
                press("Print/Tgt/Clear", "clears the picker's ticks", { openPicker() }) { t.picking?.draft?.isEmpty() == true }
                press("Print/Tgt/Default", "ticks the list's first four again", {}) { t.picking?.draft?.isNotEmpty() == true }
                press("Print/Tgt/Done", "closes the picker with the half's targets", {}) { t.picking == null && s.kind(b, 'L') == KbKind.TARGET_PICTURES }
            } else line("  (the mission names no target with a model: the picker's Default and Done are not pressed)")
            press("Print/Tgt/Cancel", "closes the picker", { openPicker() }) { t.picking == null }
            // the buttons under the table
            press("Print/MissionSet", "lays the Mission set", { s.leaveAll() }) { s.plan.isNotEmpty() && s.laidFor != null && (!s.wdpMode() || s.byButton) && s.plan.values.all { s.offered(it) } }
            // a Noteboard half's Edit notes… under the preview (1.4.1), and the editor's Done
            press("Print/EditNotes", "opens the Noteboard editor", { s.set(a, 'R', KbKind.NOTES_2); s.selN = a; s.selSide = 'R' }) { KneeboardNotes.editing?.board == 1 }
            press("Print/Notes/Done", "closes the editor, the table back", {}) { KneeboardNotes.editing == null }
            press("Print/TestPage", "puts the test page on both knees of page $a", { s.missionSet(); s.selN = a; s.selSide = 'L' }) {
                s.kind(a, 'L') == KbKind.TEST && s.kind(a, 'R') == KbKind.TEST
            }
            press("Print/LeaveAll", "leaves every page as it is", { s.missionSet() }) { s.plan.isEmpty() }
            if (s.state?.shipped == true) {
                press("Print/PutBack", "opens the Put BMS's page back menu", {}) {
                    WdpProbe.rects.containsKey("planner/Print/PutBackPage") && WdpProbe.rects.containsKey("planner/Print/PutBackAll")
                }
                // (the next press closes the menu first: a press outside it only closes it)
            } else line("  Put BMS's page back: disabled here (BMS ships no copy of these pages for this theater)")
            press("Print/Help", "opens the guide", {}) { PlannerWindows.open == PlannerWindow.GUIDE }
            // Browse picture… and its chooser
            if (picture != null) {
                press("Print/Browse", "opens the Open picture window, then the chooser", { s.cancelPicture(); s.selN = a; s.selSide = 'L'; askMark = asks }) {
                    asks > askMark &&
                    s.browse?.path == picture.path && KneeboardPictures.cached(picture.path)?.image != null
                }
                val p0 = s.browse?.page ?: a
                press("Print/Pic/Next", "turns the chooser's page on", { s.browse?.page = minOf(p0, 15) }) { s.browse?.page == minOf(p0, 15) + 1 }
                press("Print/Pic/Prev", "turns the chooser's page back", { s.browse?.page = maxOf(p0, 2) }) { s.browse?.page == maxOf(p0, 2) - 1 }
                press("Print/Pic/Browse", "opens the Open picture window again", { s.browse?.page = a; askMark = asks }) { asks > askMark && s.browse?.path == picture.path }
                press("Print/Pic/InsertL", "puts the picture on page $a left", { s.browse?.page = a }) {
                    s.browse == null && s.kind(a, 'L') == KbKind.PICTURE && s.picture(a, 'L') == picture.path
                }
                press("Print/Browse", "opens the chooser again", {}) { s.browse != null && KneeboardPictures.cached(picture.path)?.image != null }
                press("Print/Pic/InsertR", "puts the picture on page $a right", { s.browse?.page = a }) {
                    s.browse == null && s.kind(a, 'R') == KbKind.PICTURE && s.picture(a, 'R') == picture.path
                }
                press("Print/Browse", "opens the chooser again", {}) { s.browse != null }
                press("Print/Pic/Cancel", "closes the chooser", {}) { s.browse == null }
            } else line("  (no picture from part 8 to browse with)")
            line("  pressed $pressed; did nothing: ${dead.size}; threw: ${threw.size}")
            dead.forEach { line("  DEAD $it") }
            threw.forEach { line("  THREW $it") }
            check(threw.isEmpty(), "no control in the window throws ($pressed pressed)", threw.joinToString("; "))
            check(dead.isEmpty(), "every control in the window does what it is for", dead.joinToString("; "))
        } finally {
            com.bmscompanion.app.data.PcFiles.testAnswer = null
            stage.onUi { s.cancelPicture(); s.missionSet() }
            if (PlannerWindows.open != PlannerWindow.PRINT) PlannerWindows.show(PlannerWindow.PRINT)
        }
    }

    /** A picture of four coloured quarters and a ring, for Browse picture's stretch to show. */
    private fun quadrants(w: Int, h: Int): java.awt.image.BufferedImage {
        val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = java.awt.Color(0xC0, 0x30, 0x30); g.fillRect(0, 0, w / 2, h / 2)
        g.color = java.awt.Color(0x30, 0x90, 0x40); g.fillRect(w / 2, 0, w - w / 2, h / 2)
        g.color = java.awt.Color(0x30, 0x50, 0xC0); g.fillRect(0, h / 2, w / 2, h - h / 2)
        g.color = java.awt.Color(0xE0, 0xC0, 0x30); g.fillRect(w / 2, h / 2, w - w / 2, h - h / 2)
        g.color = java.awt.Color.WHITE
        g.stroke = java.awt.BasicStroke(12f)
        g.drawOval(w / 4, h / 4, w / 2, h / 2)
        g.dispose()
        return img
    }

    /**
     * A white page of black rules one pixel thick, every sixth row, with a few upright ones (never through the middle
     * column, where the check looks): the finest detail a kneeboard picture has, in two colours a DXT block keeps exactly.
     */
    private fun rules(w: Int, h: Int): java.awt.image.BufferedImage {
        val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) {
            val dark = y % 6 == 2 || (x % 64 == 31 && x != w / 2)
            img.setRGB(x, y, if (dark) 0x000000 else 0xFFFFFF)
        }
        return img
    }

    /** One half of a page file as a picture ([side] 0 left, 1 right). */
    private fun halfOf(bytes: ByteArray, info: Dds.Info, side: Int): java.awt.image.BufferedImage =
        Dds.toImage(Dds.decode(bytes, info, 0, side * info.width / 2, 0, info.width / 2, info.height), info.width / 2, info.height)

    /** [img] stretched to 256 x 512, a quarter of a half page. */
    private fun small(img: java.awt.image.BufferedImage): IntArray = KneeboardPrint.raster(img, 256, 512)

    private fun red(argb: Int): Boolean {
        val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
        return r > 120 && g < 90 && b < 90
    }

    private fun sha(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** SHA-256 of every file under [root], by its path relative to it. */
    private fun shaTree(root: File): Map<String, String> =
        root.walkTopDown().filter { it.isFile }.associate { f ->
            // (terrain of a gigabyte or two, nothing the window writes: its size and time say enough)
            f.relativeTo(root).invariantSeparatorsPath to if (f.length() > 64L shl 20) "${f.length()} ${f.lastModified()}" else sha(f.readBytes())
        }

    /** A scene of its own, whose composition, frames and coroutines all run on one thread, as a window's do. */
    private open class Scene(val w: Int, val h: Int) : AutoCloseable {
        private val exec = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "print-ui").apply { isDaemon = true } }
        val ui = exec.asCoroutineDispatcher()
        private var nanos = 0L
        lateinit var scene: ImageComposeScene

        fun <T> onUi(block: () -> T): T = exec.submit(Callable { block() }).get()

        fun start(content: @Composable () -> Unit) {
            scene = onUi { ImageComposeScene(w, h, Density(1f), coroutineContext = ui, content = content) }
        }

        fun frame(): org.jetbrains.skia.Image = onUi {
            Snapshot.sendApplyNotifications()
            nanos += 16_666_667L
            scene.render(nanos)
        }

        fun frames(n: Int, sleepMs: Long = 15) = repeat(n) { frame().close(); Thread.sleep(sleepMs) }

        /** [block] on the UI thread as the window runs it: a load waits for one under way, which needs the thread free. */
        fun load(block: suspend () -> Unit) {
            val job = kotlinx.coroutines.CoroutineScope(ui).launch { block() }
            check(until(120_000) { job.isCompleted }) { "a load did not end in two minutes" }
        }

        fun until(timeoutMs: Long, cond: () -> Boolean): Boolean {
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < timeoutMs) {
                frame().close()
                if (cond()) return true
                Thread.sleep(20)
            }
            return false
        }

        fun shot(file: File) {
            frames(4)
            val img = frame()
            img.encodeToData(EncodedImageFormat.PNG)?.bytes?.let { file.writeBytes(it) }
            img.close()
        }

        override fun close() {
            runCatching { onUi { scene.close() } }
            // a read the scene cancelled still has to end on this thread (its "loading" taken off), as on the app's own
            exec.schedule({ exec.shutdown() }, 60, java.util.concurrent.TimeUnit.SECONDS)
        }
    }

    /** The Planner's window host over a dark page, the Print window open in it. */
    private class Stage(w: Int, h: Int) : Scene(w, h) {
        init {
            start { Box(Modifier.fillMaxSize().hudGround()) { PlannerWindowHost() } }
        }

        /** Presses the control the window named [probe] ("Print/Print"); false when it is not on screen. */
        fun click(probe: String): Boolean {
            frames(2)
            val r = WdpProbe.rects["planner/$probe"] ?: return false
            val at = Offset(r.center.x, r.center.y)
            onUi {
                scene.sendPointerEvent(PointerEventType.Move, at)
                scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            }
            frame().close()
            onUi { scene.sendPointerEvent(PointerEventType.Release, at, buttons = PointerButtons(), button = PointerButton.Primary) }
            frames(8)
            return true
        }
    }

    /** One page host in a small box, recording into a layer, for the capture check. */
    private class Spike : Scene(260, 360) {
        var kind by mutableStateOf(KneeboardPages.LEAVE)
        var layer: GraphicsLayer? = null
        /** the composition's own scope: it carries the frame clock the page waits on */
        var scope: CoroutineScope? = null
        val shownW = 200
        val shownH = 300
        var error: String? = null

        init {
            start {
                val l = rememberGraphicsLayer()
                layer = l
                scope = androidx.compose.runtime.rememberCoroutineScope()
                Box(Modifier.fillMaxSize().hudGround()) {
                    KneeboardPageHost(kind, 7, 'L', Modifier.size(shownW.dp, shownH.dp), l)
                }
            }
        }

        fun capture(k: com.bmscompanion.app.ui.screens.wdp.KbPageKind): ByteArray? {
            onUi { kind = k }
            val job = onUi {
                scope!!.async {
                    KneeboardPages.preload(k.id)
                    KneeboardPages.settle()
                    check(KneeboardPages.awaitDrawn(layer!!, k.id, 7, 'L')) { "the page never came" }   // as the Print window waits
                    KneeboardPages.capturePng(layer!!)
                }
            }
            until(30_000) { job.isCompleted }
            return if (job.isCompleted) runCatching { kotlinx.coroutines.runBlocking { job.await() } }.onFailure { error = "${it::class.simpleName}: ${it.message}" }.getOrNull() else null.also { error = "not done in 30 s" }
        }
    }
}

