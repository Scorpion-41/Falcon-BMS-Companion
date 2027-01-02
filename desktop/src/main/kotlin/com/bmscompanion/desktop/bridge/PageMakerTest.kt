package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.mission.BriefDesign
import com.bmscompanion.app.data.mission.KbAircraft
import com.bmscompanion.app.data.mission.KbKind
import com.bmscompanion.app.data.mission.MissionData
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.data.mission.MissionSourceInfo
import com.bmscompanion.app.data.mission.NightFlight
import com.bmscompanion.app.data.mission.TextBlock
import com.bmscompanion.app.data.mission.ownFlight
import com.bmscompanion.app.ui.screens.wdp.SheetTrace
import kotlinx.serialization.json.Json
import java.io.File
import javax.imageio.ImageIO

/**
 * `--pagemaker <a copy of a BMS folder> <out folder> [briefing.txt|cartridge.ini …]`: the app's own briefing pages
 * ([PageMaker]). Every briefing given (the built-in sample always) is drawn in every design on both papers into
 * `<name>-<design>-<light|dark>-<package|stpts>.png` with what is printed beside it as text, and held to the briefing row
 * by row; the day-or-night rule; then the pages are made for every theater of the copy and read back from the files the
 * jets' models name, F-16 and F-15C, owner and all, and put back; then a PRINT, a change of design and a change of page
 * through the bridge. Writes only into the copy.
 */
object PageMakerTest {
    fun run(root: File, out: File, more: List<String>): String = buildString {
        out.mkdirs()
        fun check(ok: Boolean, what: String) = appendLine((if (ok) "ok    " else "FAIL  ") + what)
        if (File(root, "Bin/x64/Falcon BMS.exe").exists()) { appendLine("FAIL  $root is a Falcon BMS install: give a copy"); return@buildString }
        val dtc = more.map(::File).firstOrNull { it.extension.equals("ini", true) }?.let { DtcParser.parse(it) }
        val theater = more.firstOrNull { it.startsWith("--theater=") }?.substringAfter('=') ?: "Korea KTO"
        val given = more.map(::File).filter { it.extension.equals("txt", true) }
        val sample = PageMakerTest::class.java.getResource("/bridge/sample_briefing.txt")!!.readText()
        val all = listOf("sample" to sample) + given.map { it.nameWithoutExtension to it.readText() }

        appendLine("== the pages against the briefing")
        // a .json is an answer of /api/mission, whole (its own cartridge and route with it)
        val json = Json { ignoreUnknownKeys = true }
        val missions = all.map { (n, t) -> n to MissionData(briefingModified = 1L, briefing = BriefingParser.parse(t), dtc = dtc) } +
            more.map(::File).filter { it.extension.equals("json", true) }.map { it.nameWithoutExtension to json.decodeFromString<MissionData>(it.readText()) } +
            ("crowded" to crowded(MissionData(briefingModified = 1L, briefing = BriefingParser.parse(sample), dtc = dtc)))
        for ((name, data) in missions) {
            val b = data.briefing ?: continue
            val sheets = PageMaker.draw(data, theater, PageMaker.Look())?.first ?: run { check(false, "$name: no pages"); null } ?: continue
            File(out, "$name.txt").writeText(sheets.text())
            check(sheets.flights.size == b.`package`.size, "$name: ${sheets.flights.size} of ${b.`package`.size} package flights ")
            check(sheets.steerpoints.size == b.steerpoints.size, "$name: ${sheets.steerpoints.size} of ${b.steerpoints.size} steerpoints")
            fun bare(s: String?) = s?.trim()?.trimEnd('z')?.takeUnless { it == "--" }.orEmpty()
            check(sheets.steerpoints.zip(b.steerpoints).all { (a, c) -> a.n == c.n && a.time == bare(c.time) && a.dist == bare(c.dist) && a.alt == bare(c.alt) }, "$name: every steerpoint's time, distance and altitude as briefed")
            val spoken = b.comms.filter { bare(it.uhf).isNotEmpty() && !it.uhf.equals("None", true) || bare(it.vhf).isNotEmpty() && !it.vhf.equals("None", true) }
            check(sheets.ladder.size == spoken.size, "$name: ${sheets.ladder.size} of ${spoken.size} ladder rows with a frequency")
            check(sheets.weather.size == b.weather?.rows.orEmpty().size, "$name: ${sheets.weather.size} weather rows")
            for (d in BriefDesign.entries) for (dark in listOf(false, true)) for ((what, kind) in listOf("package" to KbKind.PACKAGE, "stpts" to KbKind.ROUTE_SHEET)) {
                val rows = ArrayList<FloatArray>()
                SheetTrace.rows = rows
                val t0 = System.nanoTime()
                val p = PageMaker.picture(sheets, kind, d, dark)
                val ms = (System.nanoTime() - t0) / 1_000_000
                SheetTrace.rows = null
                // no table row over another, none past the page's edges
                val over = rows.indices.sumOf { i -> (0 until i).count { j -> val (a, c) = rows[i] to rows[j]; a[0] < c[0] + c[2] - 0.5f && c[0] < a[0] + a[2] - 0.5f && a[1] < c[1] + c[3] - 0.5f && c[1] < a[1] + a[3] - 0.5f } }
                if (over > 0 || rows.isEmpty() || rows.any { it[0] < 4f || it[0] + it[2] > 446f || it[1] < 4f }) check(false, "$name: ${d.title}, $what: $over of ${rows.size} table rows lie over another or off the page")
                ImageIO.write(p, "png", File(out, "$name-${d.id}-${if (dark) "dark" else "light"}-$what.png"))
                // print reaches down the page but never the foot line: the row above it is paper alone
                val paper = p.getRGB(4, 1505)
                val foot = (24 until p.width - 24).count { x -> far(p.getRGB(x, 1505), paper) }
                val lum = (paper shr 16 and 0xFF) + (paper shr 8 and 0xFF) + (paper and 0xFF)
                check(p.width == KneeboardPrint.PAGE_W && p.height == KneeboardPrint.PAGE_H && foot == 0 && (lum < 200) == dark, "$name: ${d.title}, ${if (dark) "dark" else "light"}, $what ends above its foot line ($ms ms)" + if (foot > 0) " — $foot px over it" else "")
            }
        }

        appendLine()
        appendLine("== day or night")
        night(sample, ::check, ::appendLine)

        appendLine()
        appendLine("== made in every theater of the copy")
        val data = MissionData(briefingModified = 1L, briefing = BriefingParser.parse(sample), dtc = dtc)
        val look = PageMaker.Look()
        for (t in Theaters.at(root).all) {
            val f16 = KneeboardPrint.place(root, t.name, KbAircraft.F16)
            if (f16.error != null || f16.page(1)?.isFile != true) { appendLine("--    ${t.name}: its pages are not in the copy"); continue }
            val f15 = KneeboardPrint.place(root, t.name, KbAircraft.F15).takeIf { it.error == null && it.page(1)?.isFile == true }
            // every folder a jet of the theater reads its pages from
            val files = (f16.all.map { it.page(1) } + f15?.all.orEmpty().flatMap { listOf(it.page(1), it.page(2)) }).filterNotNull().filter { it.isFile }.distinct()
            val were = files.associateWith { it.readBytes() }
            val head = were.mapValues { it.value.copyOfRange(0, 128) }
            val r = PageMaker.make(root, t.name, data, look)
            check(r.ok, "${t.name}: ${r.message}  ${r.log.joinToString("; ")}")
            for (f in files) {
                val now = f.readBytes()
                fun same(range: IntRange) = range.all { now[it] == head[f]!![it] }
                // height, width, mip count and pixel format are the file's own; only the tag may differ
                check(now.size == were[f]!!.size && same(12..19) && same(28..31) && same(76..107), "${t.name}: ${f.name} keeps its format and size")
            }
            val st = KneeboardPrint.state(f16, false)
            val one = st.pages.firstOrNull { it.n == 1 }
            check(one?.leftKind == KbKind.PACKAGE && one.rightKind == KbKind.ROUTE_SHEET, "${t.name}: page 1 reads as ours (${one?.leftKind} | ${one?.rightKind})")
            check(st.pages.filter { it.printLeft || it.printRight }.map { it.n } == listOf(1), "${t.name}: page 1 is marked as made at PRINT")
            check(f16.all.all { p -> p.page(1)?.isFile != true || KneeboardPrint.ownersOf(p, 1)?.leftKind == KbKind.PACKAGE } &&
                f15?.all.orEmpty().all { p -> p.page(1)?.isFile != true || KneeboardPrint.ownersOf(p, 1)?.rightKind == KbKind.PACKAGE && KneeboardPrint.ownersOf(p, 2)?.rightKind == KbKind.ROUTE_SHEET },
                "${t.name}: made in all ${files.map { it.parentFile.path }.distinct().size} of its page folders (${files.size} files)")
            for ((f, bytes) in were) f.writeBytes(bytes)
        }
        val at = KneeboardPrint.place(root, "Korea KTO", KbAircraft.F16)
        at.page(1)?.takeIf { it.isFile }?.let { f ->
            val was = f.readBytes()
            PageMaker.make(root, "Korea KTO", data, look)
            val pic = (PictureFile.read(f) as PictureFile.Read.Ok).img
            ImageIO.write(pic, "png", File(out, "korea-page1-as-bms-shows-it.png"))
            appendLine("--    page 1 of Korea read back: ${pic.width} x ${pic.height}, drawn at ${KneeboardPrint.PAGE_W} x ${KneeboardPrint.PAGE_H} a half")
            // a read-only page: the reason, no exception
            f.writeBytes(was)
            f.setWritable(false)
            val r = PageMaker.make(root, "Korea KTO", data, look)
            check(!r.ok && r.message.contains("read-only") && f.readBytes().contentEquals(was), "a page file set read-only is left alone and says so: ${r.message}")
            f.setWritable(true)
            f.writeBytes(was)
        }
        twoFolders(root, data, look, ::check, ::appendLine)
        // moved while another theater is flown: each folder's old page is tidied when pages are next made there
        val places = Theaters.at(root).all.map { KneeboardPrint.place(root, it.name, KbAircraft.F16) }
            .filter { it.error == null && it.page(1)?.isFile == true && it.page(3)?.isFile == true && it.shippedPage(1) != null }.distinctBy { it.dir }
        if (places.size >= 2) {
            val (one, two) = places
            val files = listOf(one, two).flatMap { p -> listOf(1, 2, 3, 4).flatMap { n -> listOf(KbAircraft.F16, KbAircraft.F15).mapNotNull { ac -> KneeboardPrint.place(root, p.theater!!.name, ac).page(n)?.takeIf { it.isFile } } } }.distinct()
            val were = files.associateWith { it.readBytes() }
            Bridge.update(reapply = false) { it.copy(BriefPagesAt = emptyMap()) }
            fun mine(p: KneeboardPrint.Place, n: Int) = PageMaker.ours(root, p.theater!!.name, n)
            PageMaker.make(root, one.theater!!.name, data, look)
            PageMaker.make(root, two.theater!!.name, data, look.copy(page = 3))
            check(mine(one, 1) && mine(two, 3), "pages on page 1 in ${one.theater.name}, then moved to page 3 and made in ${two.theater.name}")
            PageMaker.make(root, one.theater.name, data, look.copy(page = 3))
            check(!mine(one, 1) && mine(one, 3), "back in ${one.theater.name}: made on page 3, and its old page 1 is BMS's own again")
            check(Bridge.settings.value.BriefPagesAt.values.toList() == listOf(listOf(3), listOf(3)), "each folder is known to hold them on page 3 (${Bridge.settings.value.BriefPagesAt.values})")
            for ((f, bytes) in were) f.writeBytes(bytes)
            Bridge.update(reapply = false) { it.copy(BriefPagesAt = emptyMap()) }
        } else appendLine("--    only one kneeboard folder with BMS's originals in the copy: moving across theaters is not checked")
        val none = PageMaker.make(root, "Korea KTO", MissionData(), look)
        check(!none.ok && none.message.contains("PRINT"), "no briefing: ${none.message}")
        check(File(root, "Data").walkTopDown().none { it.name.endsWith(".bmsc-new") }, "no temporary file left behind")

        appendLine()
        appendLine("== by itself at a PRINT, through the bridge")
        settingsStep(::check)
        prints(root, sample, ::check)
    }

    /** A mission far fuller than BMS prints one: nine flights, 24 steerpoints, a ladder of 28, six support flights, 16 threats. */
    private fun crowded(m: MissionData): MissionData {
        val b = m.briefing ?: return m
        fun <T> many(l: List<T>, n: Int, make: (T, Int) -> T): List<T> = if (l.isEmpty()) l else List(n) { i -> if (i < l.size) l[i] else make(l[i % l.size], i) }
        val stpts = many(b.steerpoints, 24) { s, _ -> s }.mapIndexed { i, s -> s.copy(n = i + 1) }
        return m.copy(briefing = b.copy(
            `package` = many(b.`package`, 9) { f, i -> f.copy(callsign = "Thunderbolt${i + 1}", count = 4, primary = false) },
            steerpoints = stpts,
            comms = many(b.comms, 28) { c, i -> c.copy(agency = "Alt ${c.agency.substringAfter(' ')} $i", callsign = "Kwangju International ${c.agency.substringAfter(' ')}") },
            support = many(b.support, 6) { s, i -> s.copy(callsign = "Texaco${i + 1}") },
            threats = b.threats + TextBlock(lines = List(16) { "SA-${it + 2} (2K22M Tunguska) missile launchers ${it + 3} nm southwest of Chongju International" }),
        ))
    }

    private fun far(a: Int, b: Int) = listOf(16, 8, 0).any { kotlin.math.abs((a shr it and 0xFF) - (b shr it and 0xFF)) > 24 }

    /** Settings of an earlier build, read as the program reads them: what the pilot had chosen is kept under its new name. */
    private fun settingsStep(check: (Boolean, String) -> Unit) {
        val json = Json { ignoreUnknownKeys = true }
        fun read(text: String) = BridgeSettings.migrate(json.decodeFromString(BridgeSettings.serializer(), text), save = false)
        val off = read("""{"SettingsVersion":6,"AutoEzBoardsOnPrint":false,"MissionSource":"ezboards","EzBoardsDir":"X:\\\\x","BoardsMaker":"ezboards"}""")
        check(!off.PagesOnPrint && off.MissionSource == MissionMode.BRIEFING, "settings of 1.5.0: PRINT's switch off stays off, its mode is BMS briefing mode (${off.PagesOnPrint}, ${off.MissionSource})")
        val wdp = read("""{"SettingsVersion":6,"AutoEzBoardsOnPrint":true,"MissionSource":"wdp"}""")
        check(wdp.PagesOnPrint && wdp.MissionSource == MissionMode.WDP, "Planner mode stays Planner mode (${wdp.MissionSource})")
        // the word BMS briefing mode has between devices and in what a device kept is 1.5.0's; inside it is never seen
        val said = json.encodeToString(MissionSourceInfo.serializer(), MissionSourceInfo(mode = MissionMode.BRIEFING, line = "x"))
        val heard = json.decodeFromString(MissionSourceInfo.serializer(), """{"mode":"ezboards"}""")
        check(heard.mode == MissionMode.BRIEFING && !heard.wdp && (!said.contains("mode") || said.contains("\"ezboards\"")), "a 1.5.0 tablet and this PC mean the same mode ($said)")
        check(json.decodeFromString(MissionSourceInfo.serializer(), """{"mode":"wdp"}""").wdp && json.decodeFromString(MissionSourceInfo.serializer(), """{"mode":"briefing"}""").mode == MissionMode.BRIEFING, "Planner mode and the new word are read too")
        val new = BridgeSettings()
        check(new.PagesOnPrint && BriefDesign.of(new.BriefDesign) == BriefDesign.DEFAULT && !new.BriefDark && new.BriefNightAuto && new.BriefPage == 1, "a new install: Classic, light, dark by itself at night, page 1, at every PRINT")
    }

    /** The day-or-night rule on the sample briefing with its hours moved, and on made-up hours. */
    private fun night(sample: String, check: (Boolean, String) -> Unit, line: (String) -> Unit) {
        val b = BriefingParser.parse(sample)
        val a = MissionNight.of(b, null, null)
        line("--    the sample: sunrise ${b.overview.sunrise}, sunset ${b.overview.sunset}, take-off ${b.ownFlight()?.takeoff ?: b.steerpoints.firstOrNull()?.time} → night ${a.night}: ${a.why}")
        fun with(rise: String?, set: String?) = MissionNight.of(b.copy(overview = b.overview.copy(sunrise = rise, sunset = set)), null, null)
        val off = NightFlight.hours(b.ownFlight()?.takeoff ?: b.steerpoints.firstOrNull { !it.time.isNullOrBlank() }?.time) ?: return check(false, "the sample has a take-off time")
        fun at(h: Double) = NightFlight.wrap(h).let { "%02d:%02d:00z".format(java.util.Locale.ROOT, it.toInt(), ((it - it.toInt()) * 60).toInt()) }
        check(with(at(off - 5), at(off + 6)).night == false, "take-off 5 h after sunrise, 6 h before sunset: a day mission — ${with(at(off - 5), at(off + 6)).why}")
        check(with(at(off + 9), at(off - 3)).night == true, "take-off 3 h after sunset: a night mission — ${with(at(off + 9), at(off - 3)).why}")
        check(with(null, null).night == null, "no sunrise or sunset anywhere: not guessed — ${with(null, null).why}")
        check(NightFlight.night(19.0, 21.0, 5.5, 18.5), "19:00-21:00 with last light at 18:30 is night")
        check(!NightFlight.night(17.0, 19.0, 5.5, 18.5), "17:00-19:00 with last light at 18:30 is day (a quarter of it dark)")
        check(NightFlight.night(23.0, 1.0, 5.5, 18.5), "23:00-01:00, over midnight, is night")
        check(NightFlight.night(3.0, 5.0, 20.0, 9.5) == false && NightFlight.night(12.0, 14.0, 20.0, 9.5), "zulu hours of a theater 9 h east: 03:00-05:00z is its midday, 12:00-14:00z its night")
    }

    private fun page(briefing: File) = briefing.lastModified()

    private fun prints(root: File, sample: String, check: (Boolean, String) -> Unit) {
        val saved = Bridge.settings.value
        val file = File(root, "User/Briefings/briefing.txt")
        val touched = ArrayList<Pair<File, ByteArray?>>()
        fun keep(f: File) { touched += f to f.takeIf { it.isFile }?.readBytes() }
        try {
            keep(file)
            file.parentFile.mkdirs()
            file.writeText(sample)
            file.setLastModified(System.currentTimeMillis() - 3_600_000)
            Bridge.update { it.copy(BmsDirOverride = root.path, PagesOnPrint = true, BriefDesign = BriefDesign.DEFAULT.id, BriefDark = false, BriefNightAuto = false, BriefPage = 1, MissionSource = MissionMode.BRIEFING, TacviewEnabled = false) }
            Bridge.update(reapply = false) { it.copy(BriefPagesAt = emptyMap()) }
            Bridge.startForCheck()
            val at = KneeboardPrint.place(root, Bridge.install.theater, KbAircraft.F16)
            val page = at.page(1)?.takeIf { it.isFile } ?: return check(false, "the copy has page 1 of ${Bridge.install.theater}")
            for (ac in listOf(KbAircraft.F16, KbAircraft.F15)) KneeboardPrint.place(root, Bridge.install.theater, ac).let { p -> listOfNotNull(p.page(1), p.page(2), p.page(3), p.page(4), p.page(5)).filter { it.isFile }.forEach(::keep) }
            fun tickAndWait(): Boolean {
                val t0 = page.lastModified()
                Bridge.tickForCheck()
                val until = System.currentTimeMillis() + 12_000
                while (System.currentTimeMillis() < until) { if (page.lastModified() != t0) { while (PageMaker.running) Thread.sleep(50); return true }; if (System.currentTimeMillis() > until - 9_000 && !PageMaker.running) break; Thread.sleep(50) }
                return false
            }
            fun print() { Thread.sleep(1100); file.writeText(sample); file.setLastModified(System.currentTimeMillis()) }
            tickAndWait()
            check(!tickAndWait(), "nothing printed, nothing made")
            // no briefing.txt at all (a new BMS install, a cleaned folder): the first one to appear is a PRINT too
            file.delete(); Bridge.tickForCheck()
            print()
            check(tickAndWait(), "the first briefing ever printed makes the pages")
            val first = Bridge.info().pages.lastRun?.time ?: 0L
            print(); tickAndWait()
            check((Bridge.info().pages.lastRun?.time ?: 0L) > first, "every PRINT makes the pages; a page that would say the same is not written again")
            val run = Bridge.info().pages
            check(run.lastRun?.ok == true && run.configured, "the page says so: ${run.lastRun?.message}")
            val cart = Bridge.callsignIni?.let(::File)?.takeIf { it.isFile }
            if (cart == null) check(false, "the copy has the pilot's cartridge") else {
                keep(cart)
                val text = cart.readText(Charsets.ISO_8859_1)
                Thread.sleep(1100); cart.writeText(text, Charsets.ISO_8859_1); cart.setLastModified(System.currentTimeMillis())
                check(!tickAndWait(), "the cartridge saved again with nothing new on the pages: not made again")
                val laser = Regex("(?i)(LaserTGP=)\\d+").find(text)
                val moved = if (laser != null) text.replaceRange(laser.range, laser.groupValues[1] + "1533") else text.replace(Regex("(?i)ILS Freq=\\d+"), "ILS Freq=11110")
                check(moved != text, "the cartridge has a figure to change")
                Thread.sleep(1100); cart.writeText(moved, Charsets.ISO_8859_1); cart.setLastModified(System.currentTimeMillis())
                check(tickAndWait(), "the cartridge saved with another figure: the pages are made again")
                // another tool wrote page 1 since (here BMS's own page stands in for it): its page is not taken by itself
                touched.first { it.first == page }.second?.takeIf { at.shippedPage(1) != null }?.let {
                    val mine = page.readBytes()
                    page.writeBytes(at.shippedPage(1)!!.readBytes())
                    Thread.sleep(1100); cart.writeText(text, Charsets.ISO_8859_1); cart.setLastModified(System.currentTimeMillis())
                    check(!tickAndWait(), "the cartridge saved after another tool wrote page 1: that page is left alone")
                    page.writeBytes(mine)
                }
            }
            // the fuel plan set on a tablet while the PC shows its server page: the pages take it once the figures rest
            fun ticksFor(ms: Long): Boolean {
                val t = page.lastModified(); val end = System.currentTimeMillis() + ms
                while (System.currentTimeMillis() < end) { Bridge.tickForCheck(); Thread.sleep(300); if (page.lastModified() != t) { while (PageMaker.running) Thread.sleep(50); return true } }
                return false
            }
            val syncDir = File(root, "User/sync-check").also { it.mkdirs() }
            MissionSyncStore.reset(); MissionSyncStore.folderOverride = syncDir
            try {
                fun bingo() = kotlinx.coroutines.runBlocking { com.bmscompanion.app.ui.screens.wdp.BriefSheets.load(Bridge.json.decodeFromString(MissionData.serializer(), Bridge.handle(ApiRequest("GET", "/api/mission")).body.decodeToString()), null, null,
                    com.bmscompanion.app.ui.screens.mission.FuelPrefs.parse(MissionSyncStore.item("fuel_plan")?.value)) }?.bingo
                val before = bingo()
                fun shown() = Bridge.handle(ApiRequest("GET", "/api/pages/preview", mapOf("design" to "classic", "side" to "R", "w" to "600"))).body
                val shownBefore = shown()
                val set = com.bmscompanion.app.data.mission.FuelPlan.Settings(missionAllowance = 3500)
                MissionSyncStore.post(com.bmscompanion.app.data.mission.SyncPost("Android", listOf(com.bmscompanion.app.data.mission.SyncChange("fuel_plan", Bridge.json.encodeToString(com.bmscompanion.app.data.mission.FuelPlan.Settings.serializer(), set), "s"))))
                Thread.sleep(1100)
                check(ticksFor(8_000) && bingo() != before, "a fuel plan set on a tablet is on the pages by itself (Bingo $before, then ${bingo()})")
                check(!shown().contentEquals(shownBefore), "and on the pictures the design is chosen by")
            } finally {
                MissionSyncStore.reset(); MissionSyncStore.folderOverride = null; syncDir.deleteRecursively()
            }
            // a page file in use at PRINT: tried again by itself
            page.setReadOnly()
            print(); Bridge.tickForCheck(); Thread.sleep(1500); while (PageMaker.running) Thread.sleep(50)
            check(Bridge.info().pages.lastRun?.ok == false, "a page file that cannot be written: the page says so (${Bridge.info().pages.lastRun?.message})")
            page.setWritable(true)
            check(ticksFor(9_000) && Bridge.info().pages.lastRun?.ok == true, "and the pages are made once it can be written again")
            // two makings at once: the second waits for its turn and is made too
            val pair = (1..2).map { java.util.concurrent.CompletableFuture.supplyAsync { Bridge.handle(ApiRequest("POST", "/api/pages/generate")).status } }.map { it.get() }
            check(pair == listOf(200, 200), "a making that comes during another waits for its turn and is not lost ($pair)")
            Bridge.update(reapply = false) { it.copy(MissionSource = MissionMode.WDP) }
            print()
            check(!tickAndWait(), "Planner mode: a PRINT leaves the cockpit pages to the Planner")
            Bridge.update(reapply = false) { it.copy(MissionSource = MissionMode.BRIEFING, PagesOnPrint = false) }
            print()
            check(!tickAndWait(), "the PRINT switch off: nothing made by itself")
            // BMS's own page put back first: pages that already say the same are left as they are
            touched.first { it.first == page }.second?.let { page.writeBytes(it) }
            Thread.sleep(1100)
            val t0 = page.lastModified()
            val r = Bridge.handle(ApiRequest("POST", "/api/pages/generate"))
            val until = System.currentTimeMillis() + 10_000
            while (System.currentTimeMillis() < until && (page.lastModified() == t0 || PageMaker.running)) Thread.sleep(50)
            check(r.status == 200 && page.lastModified() != t0, "Make the pages now makes them (${r.status})")
            Bridge.handle(ApiRequest("POST", "/api/pages/look", mapOf("design" to "plain")))
            check(tickAndWait(), "the switch off, pages made by hand: another design still changes them")
            Bridge.handle(ApiRequest("POST", "/api/pages/look", mapOf("design" to BriefDesign.DEFAULT.id))); tickAndWait()
            // the look, from any device: another design is made by itself, once
            Bridge.update(reapply = false) { it.copy(PagesOnPrint = true) }
            tickAndWait()
            fun look(vararg q: Pair<String, String>) = Bridge.handle(ApiRequest("POST", "/api/pages/look", mapOf(*q)))
            check(look("design" to "airfield").status == 200 && Bridge.settings.value.BriefDesign == "airfield", "the design is kept by the PC")
            check(tickAndWait() && PageMaker.lookOf(page(file))?.design == BriefDesign.AIRFIELD, "another design: the pages are made again by themselves")
            check(!tickAndWait(), "and only once")
            check(look("dark" to "1").status == 200 && tickAndWait() && Bridge.info().pages.darkNow, "dark paper: made again")
            look("dark" to "0"); tickAndWait()
            check(look("design" to "nope").status == 400 && look("page" to "17").status == 400, "a design or a page that is not there is refused")
            // another writer's page stands there since: a look only tried does not put the briefing's over it; the button does
            // (the copy's own page may be the briefing's from an earlier run: without the tag it is another tool's)
            touched.first { it.first == page }.second?.let { page.writeBytes(it.copyOf().also { b -> b.fill(0, 32, 76) }) }
            val theirs = page.readBytes()
            check(look("design" to "plain").status == 200 && !tickAndWait() && page.readBytes().contentEquals(theirs), "another page stands there: choosing a design leaves it")
            Bridge.handle(ApiRequest("POST", "/api/pages/generate"))
            val made = System.currentTimeMillis() + 10_000
            while (System.currentTimeMillis() < made && (page.readBytes().contentEquals(theirs) || PageMaker.running)) Thread.sleep(50)
            check(PageMaker.lookOf(page(file))?.design == BriefDesign.PLAIN && !page.readBytes().contentEquals(theirs), "Make the pages now puts them back, in the design chosen")
            look("design" to "airfield"); tickAndWait()
            // moved to page 4: page 1 gets BMS's own page back, page 4 holds the briefing
            val four = at.page(4)?.takeIf { it.isFile }
            if (four != null && at.shippedPage(1) != null) {
                val t4 = four.lastModified()
                // stepped there with the plus key at a pilot's pace, the PC ticking meanwhile: 2 and 3 are only passed over
                val passed = listOf(2, 3).map { at.page(it)?.readBytes() }
                for (n in 2..4) { look("page" to "$n"); repeat(3) { Bridge.tickForCheck(); Thread.sleep(400) } }
                check(four.lastModified() == t4 && listOf(2, 3).map { at.page(it)?.readBytes() }.zip(passed).all { (a, b) -> a.contentEquals(b) }, "stepped from 1 to 4 slowly: nothing is written on the way")
                val end = System.currentTimeMillis() + 12_000
                while (System.currentTimeMillis() < end && (four.lastModified() == t4 || PageMaker.running)) { Bridge.tickForCheck(); Thread.sleep(200) }
                val st = KneeboardPrint.state(at, false, page = 4)
                check(st.pages[3].leftKind == KbKind.PACKAGE && st.pages[3].rightKind == KbKind.ROUTE_SHEET && st.pages[3].printLeft, "moved to page 4: it holds the two pages")
                check(listOf(2, 3).map { at.page(it)?.readBytes() }.zip(passed).all { (a, b) -> a.contentEquals(b) } && Bridge.settings.value.BriefPagesAt.values.toList() == listOf(listOf(4)), "pages 2 and 3 are as they were, nothing left to tidy (${Bridge.settings.value.BriefPagesAt.values})")
                check(st.pages[0].leftKind == null && st.pages[0].rightKind == null, "and page 1 is not theirs any more (${st.pages[0].left}/${st.pages[0].right})")
            } else check(false, "the copy has page 4 and BMS's own page 1")
            // the pictures the Kneeboards page chooses by
            for (d in BriefDesign.entries) {
                val r1 = Bridge.handle(ApiRequest("GET", "/api/pages/preview", mapOf("design" to d.id, "side" to "L", "w" to "300")))
                val img = ImageIO.read(r1.body.inputStream())
                check(r1.status == 200 && img?.width == 300 && img.height == 450, "a picture of ${d.title} for the chooser (${r1.body.size / 1024} KB)")
                // the large preview on a wide screen: the same two pages side by side, a clear gap between them
                val r2 = Bridge.handle(ApiRequest("GET", "/api/pages/preview", mapOf("design" to d.id, "side" to "B", "w" to "320")))
                val both = ImageIO.read(r2.body.inputStream())
                val one = ImageIO.read(Bridge.handle(ApiRequest("GET", "/api/pages/preview", mapOf("design" to d.id, "side" to "R", "w" to "320"))).body.inputStream())
                check(
                    r2.status == 200 && both?.width == 650 && both.height == 480 && both.getRGB(325, 240) ushr 24 == 0 &&
                        (0 until 480 step 7).all { y -> (0 until 320 step 7).all { x -> both.getRGB(330 + x, y) == one.getRGB(x, y) } },
                    "both pages of ${d.title} side by side for the large preview",
                )
            }
            check(Bridge.handle(ApiRequest("POST", "/api/ezboards/generate")).status == 200, "a device of 1.5.0 pressing its old button gets the pages")
        } catch (e: Throwable) {
            check(false, "through the bridge: $e at ${e.stackTrace.firstOrNull()}")
        } finally {
            Bridge.update { saved }
            Bridge.stop()
            for ((f, bytes) in touched.asReversed()) if (bytes == null) f.delete() else f.writeBytes(bytes)
        }
    }

    /**
     * A theater whose jets read two page folders (Israel, Korea 2012): both are written and given back, each in its own
     * format; one that cannot be written is named and tried again; another tool's page in one of them is not written over.
     */
    private fun twoFolders(root: File, data: MissionData, look: PageMaker.Look, check: (Boolean, String) -> Unit, say: (String) -> Unit) {
        val both = Theaters.at(root).all.map { KneeboardPrint.place(root, it.name, KbAircraft.F16) }
            .filter { p -> p.error == null && p.all.count { it.page(1)?.isFile == true && it.page(3)?.isFile == true } == 2 }.distinctBy { it.dir }
        if (both.isEmpty()) { say("--    no theater with two page folders in the copy"); return }
        for (at in both) {
            val name = at.theater!!.name
            val files = (at.all + KneeboardPrint.place(root, name, KbAircraft.F15).all).flatMap { p -> (1..4).mapNotNull { n -> p.page(n)?.takeIf { it.isFile } } }.distinct()
            val were = files.associateWith { it.readBytes() }
            fun kind(p: KneeboardPrint.Place, n: Int) = KneeboardPrint.ownersOf(p, n)?.leftKind
            try {
                Bridge.update(reapply = false) { it.copy(BriefPagesAt = emptyMap()) }
                PageMaker.make(root, name, data, look)
                check(PageMaker.ours(root, name, 1), "$name: both folders hold the pages (${at.foldersLabel})")
                // moved to page 3: made in both, and each folder that has BMS's originals gets page 1 back
                PageMaker.make(root, name, data, look.copy(page = 3))
                check(at.all.all { kind(it, 3) == KbKind.PACKAGE } && at.all.all { p -> p.shippedPage(1) == null || p.page(1)!!.readBytes().contentEquals(p.shippedPage(1)!!.readBytes()) },
                    "$name: moved to page 3 in both, page 1 BMS's own where it ships one (${at.all.map { kind(it, 1) ?: "BMS" }})")
                val back = KneeboardPrint.putShipped(at, listOf(3)).single()
                check(at.all.all { p -> (kind(p, 3) == null) == (p.shippedPage(3) != null) } && (back.status == com.bmscompanion.app.data.mission.KbFileResult.WRITTEN) == at.all.any { it.shippedPage(3) != null },
                    "$name: BMS's page put back where there is one: ${back.status} ${back.reason ?: ""}")
                // one folder read-only
                val second = at.all[1].page(3)!!
                second.setWritable(false)
                val r = PageMaker.make(root, name, data, look.copy(page = 3))
                check(r.ok && PageMaker.refused && r.message.contains("read-only") && r.message.contains(at.all[1].folderLabel!!) && kind(at.all[0], 3) == KbKind.PACKAGE,
                    "$name: one folder read-only, the other still made, and it is said: ${r.message}")
                second.setWritable(true)
                check(PageMaker.make(root, name, data, look.copy(page = 3)).let { it.ok && !PageMaker.refused } && PageMaker.ours(root, name, 3), "$name: writable again, both hold them")
                // another tool's page in one folder
                at.all[1].page(3)!!.writeBytes(were.getValue(at.all[1].page(3)!!))
                check(!PageMaker.ours(root, name, 3), "$name: another page in one folder: the pages are not made again over it by themselves")
            } finally {
                for ((f, bytes) in were) { f.setWritable(true); f.writeBytes(bytes) }
                Bridge.update(reapply = false) { it.copy(BriefPagesAt = emptyMap()) }
            }
        }
    }
}
