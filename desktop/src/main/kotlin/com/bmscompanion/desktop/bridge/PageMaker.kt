package com.bmscompanion.desktop.bridge

import androidx.compose.ui.ImageComposeScene
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.BriefDesign
import com.bmscompanion.app.data.mission.KbAircraft
import com.bmscompanion.app.data.mission.KbFileResult
import com.bmscompanion.app.data.mission.KbKind
import com.bmscompanion.app.data.mission.KbOwner
import com.bmscompanion.app.data.mission.MissionData
import com.bmscompanion.app.data.mission.PagesRun
import com.bmscompanion.app.ui.screens.mission.FuelPrefs
import com.bmscompanion.app.ui.screens.mission.resolveTheater
import com.bmscompanion.app.ui.screens.wdp.BriefSheetDrawing
import com.bmscompanion.app.ui.screens.wdp.BriefSheets
import com.bmscompanion.app.ui.screens.wdp.KneeboardPages
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

/**
 * The briefing pages on the cockpit kneeboard, made at every PRINT in BMS briefing mode (1.5.1): **Package & comms** and
 * **Steerpoints & weather** ([BriefSheets]), drawn here in the design and on the paper the pilot chose ([Look]) and
 * written by [KneeboardPrint.printPage] (the file's own format, a temporary file and an atomic move, no page ever
 * created):
 * - the F-16's page [Look.page], left and right knee;
 * - the F-15C's pages [Look.page] and the next (its right leg), where the theater has them.
 *
 * The folders are those the theater's jets read ([Theaters.TheaterSet.kneeboardDirs]), so no list of theaters has to
 * be kept up. Nothing but Falcon BMS is needed.
 *
 * In Planner mode nothing is made here (`MissionSource.suspended`: the Planner's Upd Kneeboard prints the pages). A
 * cartridge saved after the PRINT, another fuel plan, another design, the other paper or another page number makes them
 * again ([outdated]), never while the pilot is in 3D, and never by itself over a page another tool wrote since ([ours]).
 */
object PageMaker {
    /** One making at a time; a PRINT that comes during another waits for its turn, so it is never lost. */
    private val turn = ReentrantLock()
    @Volatile var running = false; private set

    /** The last making of the pages since the program started, for the Kneeboards page. */
    @Volatile var lastRun: PagesRun? = null; private set

    /** How the pages are to look and where they go. */
    data class Look(val design: BriefDesign = BriefDesign.DEFAULT, val dark: Boolean = false, val page: Int = 1) {
        /** the F-15C's first page: two are needed */
        val f15: Int get() = page.coerceIn(1, KneeboardPrint.PAGES - 1)
    }

    /** The pilot's choices as they are now, with the paper the mission's hour asks for ([MissionNight]). */
    fun lookNow(): Look = Bridge.settings.value.let { s ->
        Look(BriefDesign.of(s.BriefDesign), s.BriefDark || s.BriefNightAuto && MissionNight.now.night == true, s.BriefPage.coerceIn(1, KneeboardPrint.PAGES))
    }

    /** What the pages said when they were last made, for which PRINT, and how they looked. */
    private class Last(val print: Long, val text: String, val look: Look)
    @Volatile private var made: Last? = null

    /** The look of the pages made for the briefing printed at [print], or null when none were. */
    fun lookOf(print: Long): Look? = made?.takeIf { it.print == print }?.look

    /** the last making could not write the F-16's page (in use, read-only): worth another try a little later */
    @Volatile var refused = false; private set

    /** The key of a kneeboard folder in [BridgeSettings.BriefPagesAt]: its full path, so two installs stay apart. */
    private fun keyOf(at: KneeboardPrint.Place): String? = at.dir?.let { Theaters.canonical(it) }

    /**
     * Whether the F-16's page [page] still holds the briefing pages in the cockpit of the theater named [theater]: HTML
     * Briefing, Upd Kneeboard or another tool may have written it since, and what wrote last stays. Where the theater's
     * jets read two folders, both must hold them.
     */
    fun ours(root: File?, theater: String?, page: Int): Boolean = root != null && runCatching {
        KneeboardPrint.place(root, theater, KbAircraft.F16).all.mapNotNull { KneeboardPrint.ownersOf(it, page) }.let { all ->
            all.isNotEmpty() && all.all { o ->
                o.left == KbOwner.COMPANION && o.leftKind in KbKind.AT_PRINT || o.right == KbOwner.COMPANION && o.rightKind in KbKind.AT_PRINT
            }
        }
    }.getOrDefault(false)

    /**
     * At the program's start: pages already in the cockpit for the briefing printed at [print] (the program was closed
     * after making them) are known again, so the Kneeboards page says they are made and a cartridge saved later still
     * changes them. Writes nothing.
     */
    fun recall(root: File?, theater: String?, data: MissionData?, look: Look, print: Long) {
        if (root == null || data == null || print <= 0L || !ours(root, theater, look.page)) return
        val time = KneeboardPrint.place(root, theater, KbAircraft.F16).page(look.page)?.lastModified() ?: return
        if (time < print || !turn.tryLock()) return
        try {
            if (made != null || lastRun != null) return
            val s = runCatching { sheets(data, theater) }.getOrNull() ?: return
            made = Last(print, s.text(), look)
            lastRun = PagesRun(time = time, ok = true, message = "Kneeboard pages made for ${s.callsign}.", auto = true)
        } finally {
            turn.unlock()
        }
    }

    /** The pilot's fuel plan settings as any device last left them, and when they changed (PC time). */
    private fun fuel() = MissionSyncStore.item(FuelPrefs.KEY)?.let { FuelPrefs.parse(it.value) } ?: FuelPrefs.settings
    fun fuelChanged(): Long = MissionSyncStore.item(FuelPrefs.KEY)?.at ?: 0L

    /** The halves these pages take, as `KbSlot.printLeft`/`printRight` mark them: "1L", "1R" (F-16), "1R", "2R" (F-15C). */
    fun claims(ac: String, page: Int): Set<String> =
        if (KbAircraft.rightOnly(ac)) Look(page = page).f15.let { setOf("${it}R", "${it + 1}R") } else setOf("${page}L", "${page}R")

    class Made(val ok: Boolean, val message: String, val log: List<String>)

    /** The two pages of [data] as pictures, left knee first. Null without a briefing. */
    fun draw(data: MissionData?, theater: String?, look: Look): Pair<BriefSheets, List<BufferedImage>>? {
        val sheets = sheets(data, theater) ?: return null
        return sheets to listOf(KbKind.PACKAGE, KbKind.ROUTE_SHEET).map { picture(sheets, it, look.design, look.dark) }
    }

    private fun sheets(data: MissionData?, theater: String?): BriefSheets? =
        runBlocking { BriefSheets.load(data, null, resolveTheater(Repo.index().theaters, theater)?.id, fuel()) }

    /** One page at the size a device draws it at. Compose draws on Swing's thread, as the window does. */
    fun picture(sheets: BriefSheets, kind: String, design: BriefDesign, dark: Boolean): BufferedImage {
        var out: BufferedImage? = null
        val work = Runnable {
            val scene = ImageComposeScene(KneeboardPrint.PAGE_W, KneeboardPrint.PAGE_H, KneeboardPages.density) { BriefSheetDrawing(sheets, kind, design, dark) }
            try {
                scene.render().use { img -> out = ImageIO.read(ByteArrayInputStream(img.encodeToData()!!.bytes)) }
            } finally {
                scene.close()
            }
        }
        if (SwingUtilities.isEventDispatchThread()) work.run() else SwingUtilities.invokeAndWait(work)
        return out!!
    }

    /**
     * [make], timed, logged and kept as [lastRun]. [data] and [look] are read when its turn comes, so a PRINT that waited
     * makes the pages of the briefing as it is then. [refused]: a reason not to write at all, said as the answer.
     */
    fun run(root: File?, theater: String?, data: () -> MissionData?, look: () -> Look, auto: Boolean, refused: String? = null): PagesRun {
        if (!turn.tryLock(60, TimeUnit.SECONDS)) return PagesRun(time = System.currentTimeMillis(), ok = false, message = "The pages are being made already.", auto = auto)
        try {
            val time = System.currentTimeMillis()
            val r = if (refused != null) Made(false, refused, emptyList()) else make(root, theater, data(), look())
            val run = PagesRun(time = time, ok = r.ok, durationMs = System.currentTimeMillis() - time, message = r.message, log = r.log, auto = auto)
            lastRun = run
            BridgeLog.info("Kneeboard pages: ${if (r.ok) "OK" else "FAILED"} - ${r.message} (${run.durationMs} ms)")
            return run
        } finally {
            turn.unlock()
        }
    }

    /** Makes the pages of [data] in the BMS folder [root] for the theater named [theater]. Never throws. */
    fun make(root: File?, theater: String?, data: MissionData?, look: Look): Made {
        if (root == null) return Made(false, "Falcon BMS was not found on this PC.", emptyList())
        if (!turn.tryLock(60, TimeUnit.SECONDS)) return Made(false, "The pages are being made already.", emptyList())
        running = true
        refused = false
        return try {
            val (sheets, pics) = draw(data, theater, look) ?: return Made(false, "No briefing yet: press PRINT on the BMS briefing screen.", emptyList())
            val log = ArrayList<String>()
            var good = 0
            var bad: String? = null
            var bad15: String? = null
            var partly: String? = null
            fun put(at: KneeboardPrint.Place, n: Int, left: Int?, right: Int?) {
                val kinds = listOf(KbKind.PACKAGE, KbKind.ROUTE_SHEET)
                val done = KneeboardPrint.printPage(at, n, arrayOf(left?.let { pics[it] }, right?.let { pics[it] }), arrayOf(left?.let { kinds[it] }, right?.let { kinds[it] }))
                val r = done.result
                if (done.partly && at.ac == KbAircraft.F16) { refused = true; partly = r.reason }
                log += "${KbAircraft.name(at.ac)} page $n (${r.file}): ${r.status}" + (r.reason?.let { " — $it" } ?: "")
                if (r.status == KbFileResult.REFUSED) { if (at.ac == KbAircraft.F16) { bad = r.reason; refused = true } else bad15 = r.reason } else good++
            }
            log += "${look.design.title}, ${if (look.dark) "dark" else "light"} paper"
            val f16 = KneeboardPrint.place(root, theater, KbAircraft.F16)
            log += "Folder: ${f16.foldersLabel ?: f16.error}"
            if (f16.error != null) bad = f16.error else put(f16, look.page, 0, 1)
            // the F-15C's pages: not every theater has them, which is no failure of a flight in an F-16
            val f15 = KneeboardPrint.place(root, theater, KbAircraft.F15)
            if (f15.all.any { it.error == null && it.page(look.f15)?.isFile == true }) { put(f15, look.f15, null, 0); put(f15, look.f15 + 1, null, 1) }
            // these folders' pages from before the pilot moved them; another theater's folder waits for its own next pages
            val folders = (f16.all + f15.all).filter { it.error == null }.groupBy { keyOf(it) }
            if (good > 0) for ((key, places) in folders) {
                if (key == null) continue
                val had = Bridge.settings.value.BriefPagesAt[key].orEmpty()
                val stay = had.filter { it != look.page }.filterNot { from -> bad == null && places.map { tidy(it, from, look.page, log) }.all { it } }
                val now = (stay + look.page).distinct()
                if (now != had) Bridge.update(reapply = false) { it.copy(BriefPagesAt = it.BriefPagesAt + (key to now)) }
            }
            made = Last(data?.briefingModified ?: 0L, sheets.text(), look)
            when {
                bad != null -> Made(false, bad!!, log)
                good == 0 -> Made(false, "This theater has no kneeboard pages to write.", log)
                else -> Made(true, "Kneeboard pages made for ${sheets.callsign}." + (partly?.let { " $it" } ?: "") + (bad15?.let { " The F-15C's were not: $it" } ?: ""), log)
            }
        } catch (e: Throwable) {
            Made(false, "The pages could not be made: ${e.message ?: e::class.java.simpleName}", listOf(e.toString()))
        } finally {
            running = false
            turn.unlock()
        }
    }

    /**
     * After the pilot moved the pages from page [from] to [page]: the halves they held get Falcon BMS's own page back, or an
     * old copy of them would stay in the cockpit. Only halves still marked as those two pages, and only where the theater
     * keeps BMS's originals. False when a page could not be written now: it is tried again the next time.
     */
    private fun tidy(at: KneeboardPrint.Place, from: Int, page: Int, log: MutableList<String>): Boolean {
        val old = claims(at.ac, from) - claims(at.ac, page)
        var done = true
        for ((n, halves) in old.groupBy({ it.dropLast(1).toInt() }, { if (it.last() == 'L') 0 else 1 })) {
            val o = KneeboardPrint.ownersOf(at, n) ?: continue
            val sides = halves.filter { s -> (if (s == 0) o.left else o.right) == KbOwner.COMPANION && (if (s == 0) o.leftKind else o.rightKind) in KbKind.AT_PRINT }.toSet()
            if (sides.isEmpty()) continue
            val name = "${KbAircraft.name(at.ac)} page $n (${at.name(n)})"
            if (at.shippedPage(n) == null) { log += "$name: the briefing pages moved; this theater keeps no copy of BMS's own page, so the old one stays until another is printed on it"; continue }
            val r = KneeboardPrint.putShippedHalves(at, n, sides)
            if (r.status == KbFileResult.REFUSED) { done = false; log += "$name: the briefing pages moved; BMS's own page could not be put back — ${r.reason}" }
            else log += "$name: the briefing pages moved, BMS's own page is back"
        }
        return done
    }

    // ---------------------------------------------------------------- the pictures the Kneeboards page chooses by

    /** a picture's key → its PNG; the page a design makes of the briefing now, at the width a device asked for */
    private val previews = object : LinkedHashMap<String, ByteArray>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 48
    }
    private var previewOf: Pair<String, BriefSheets>? = null

    /**
     * Page [kind] in [design], [w] pixels wide, as a PNG: of [data] (its [key] says when that changes), or of the sample
     * briefing while none is printed. One at a time; the last ones are kept in memory.
     */
    @Synchronized
    fun preview(data: MissionData?, key: String, theater: String?, kind: String, design: BriefDesign, dark: Boolean, w: Int): ByteArray {
        val of = previewOf?.takeIf { it.first == key }
            ?: (key to (sheets(data, theater) ?: sheets(sample, "Korea KTO")!!)).also { previewOf = it; previews.clear() }
        return previews.getOrPut("$kind|${design.id}|$dark|$w") {
            val full = picture(of.second, kind, design, dark)
            val img = if (w >= full.width) full else BufferedImage(w, full.height * w / full.width, BufferedImage.TYPE_INT_RGB).also { small ->
                val g = small.createGraphics()
                g.drawImage(full.getScaledInstance(small.width, small.height, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null)
                g.dispose()
            }
            java.io.ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
        }
    }

    /** Both pages in [design] side by side as on the knees, each [w] pixels wide, nothing between them: the large preview on a wide screen. */
    @Synchronized
    fun previewPair(data: MissionData?, key: String, theater: String?, design: BriefDesign, dark: Boolean, w: Int): ByteArray {
        val pages = listOf(KbKind.PACKAGE, KbKind.ROUTE_SHEET).map { ImageIO.read(ByteArrayInputStream(preview(data, key, theater, it, design, dark, w))) }
        val gap = w / 32
        val both = BufferedImage(pages.sumOf { it.width } + gap, pages.maxOf { it.height }, BufferedImage.TYPE_INT_ARGB)
        val g = both.createGraphics()
        g.drawImage(pages[0], 0, 0, null)
        g.drawImage(pages[1], pages[0].width + gap, 0, null)
        g.dispose()
        return java.io.ByteArrayOutputStream().also { ImageIO.write(both, "png", it) }.toByteArray()
    }

    /** The briefing parser's fixture (names taken out), so the designs can be looked at before the first PRINT. */
    private val sample: MissionData by lazy {
        val text = PageMaker::class.java.getResource("/bridge/sample_briefing.txt")!!.readText()
        MissionData(version = "sample", briefing = BriefingParser.parse(text), dtc = null)
    }

    /** Whether the pages made for this PRINT would come out otherwise now: a cartridge or a fuel plan changed since, or another [look]. */
    fun outdated(theater: String?, data: MissionData?, look: Look): Boolean {
        val was = made ?: return false
        if (data == null || data.briefingModified != was.print) return false
        if (look != was.look) return true
        val now = runCatching { sheets(data, theater) }.getOrNull() ?: return false
        return now.text() != was.text
    }
}
