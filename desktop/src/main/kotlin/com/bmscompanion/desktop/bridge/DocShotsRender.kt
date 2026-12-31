package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import com.bmscompanion.app.ui.screens.mission.ordnanceType
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.compose.rememberNavController
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.mission.Live
import com.bmscompanion.app.data.mission.MissionData
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.AppRoot
import com.bmscompanion.app.ui.screens.mission.DashCard
import com.bmscompanion.app.ui.screens.mission.DashItem
import com.bmscompanion.app.ui.screens.mission.DashLayouts
import com.bmscompanion.app.ui.screens.mission.DashWidth
import com.bmscompanion.app.ui.screens.mission.MissionTab
import com.bmscompanion.app.ui.screens.mission.MissionTabRequest
import com.bmscompanion.app.ui.theme.BmsTheme
import com.bmscompanion.app.ui.theme.Hud
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * `--docshots <a copy of the BMS folder> <out folder> [shot…]` — the whole app (navigation rail, Mission header, the
 * BMS BRIEFING | PLANNER switch, the tab strip) drawn headless the way the PC window draws it, for the README's and the release
 * posts' pictures: Home, every Mission tab that reads the copy (Dashboard, Map, Briefing, Comms, Radio, Kneeboards), the
 * Reference pages and a phone. The copy is read through the built-in [Bridge] as on "This PC"; nothing is written into
 * it. Live flight data is made up (a jet on the route, no contacts), since no Falcon BMS is running.
 */
internal object DocShotsRender {
    private val client = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }

    private class Owner : LifecycleOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore = ViewModelStore()
    }

    private class Size(val name: String, val w: Int, val h: Int, val d: Float)

    private val PC = Size("pc", 1280, 800, 1.25f)
    private val PHONE = Size("phone", 393, 852, 2f)
    private val TABLET = Size("tablet", 800, 1280, 2f)

    fun run(root: File, out: File, only: List<String>): String = buildString {
        out.mkdirs()
        Platform.encodePng = { com.bmscompanion.desktop.skiaPng(it) }
        Platform.encodeJpeg = { img, q -> com.bmscompanion.desktop.skiaJpeg(img, q) }
        Platform.decodeImage = { com.bmscompanion.desktop.skiaDecode(it) }
        Platform.nowMillis = { System.currentTimeMillis() }
        // the bundled data the pages ask for first, loaded before the first frame
        kotlinx.coroutines.runBlocking { com.bmscompanion.app.data.Repo.index() }
        Bridge.startForCheck()
        MissionLink.useThisPc()
        val m = runCatching {
            client.decodeFromString(MissionData.serializer(), Bridge.handle(ApiRequest("GET", "/api/mission")).body.toString(Charsets.UTF_8))
        }.getOrNull()
        val route = (m?.route?.steerpoints ?: m?.dtc?.steerpoints).orEmpty().filter { it.x != 0.0 || it.y != 0.0 }
        appendLine("mission: ${if (m?.briefing != null) "printed briefing" else "no briefing"}, ${route.size} route points")
        // a jet two thirds of the way from STPT 2 to 3, at the CAP's altitude: what the flying cards show
        // (seg=<n>: on the leg from route point n+1 to n+2 instead)
        val seg = only.firstOrNull { it.startsWith("seg=") }?.substringAfter('=')?.toIntOrNull() ?: 1
        val a = route.getOrNull(seg)
        val b = route.getOrNull(seg + 1) ?: a
        val live: Live? = if (a != null && b != null) {
            val x = a.x + (b.x - a.x) * 0.66
            val y = a.y + (b.y - a.y) * 0.66
            val hdg = Math.toDegrees(kotlin.math.atan2(b.y - a.y, b.x - a.x)).let { if (it < 0) it + 360 else it }
            Live(
                t = System.currentTimeMillis(), flying = true, theater = "Korea KTO", aircraft = "F-16CM-40",
                x = x, y = y, altFt = 21_040.0, hdgTrue = hdg, hdgMag = (hdg + 8.5) % 360, kias = 302.0, mach = 0.71, gsKts = 418.0,
                vviFpm = 0.0, gLoad = 1.0, aoa = 4.1, fuelInternal = 5_820.0, fuelExternal = 1_900.0, fuelFlow = 4_350.0, bingo = 2_400.0,
                chaff = 60, flares = 30, timeSec = 4 * 3600 + 29 * 60 + 12, tacan = "92Y", tacanUfc = "94X", uhfPreset = 6, uhfFreq = 384875,
                ded = listOf(
                    "  UHF  384.87   STPT A  3 ",
                    "                04:29:12  ",
                    "  VHF   15        ",
                    "                  M34   4",
                    "  M1  43  M3 0554   T 94X",
                ),
                // the UHF frequency highlighted, as BMS's Invert lines mark a selected field
                dedInvert = listOf("       ######"),
            )
        } else null
        val wanted = only.filter { '=' !in it }.toSet()
        hover = only.firstOrNull { it.startsWith("hover=") }?.substringAfter('=')?.split(',')?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 2 }?.let { androidx.compose.ui.geometry.Offset(it[0], it[1]) }
        fun want(n: String) = wanted.isEmpty() || n in wanted

        // (the Radio tab reads the newest *_xlog.txt in the copy's User\Logs, put there by the caller)
        if (want("home")) shot(out, "home", PC, "home")
        // Home (the ready room) at the three shapes, linked to the copy, and as a device that has never been linked
        if (want("homes")) {
            for (sz in listOf(PC, TABLET, PHONE)) shot(out, "home-${sz.name}", sz, "home")
            unlinked = true
            for (sz in listOf(PC, PHONE)) shot(out, "home-unlinked-${sz.name}", sz, "home")
            unlinked = false
        }
        // Setup's four pages at the three shapes
        if (want("setups")) for (pg in com.bmscompanion.app.ui.screens.SetupPage.entries) for (sz in listOf(PC, TABLET, PHONE)) {
            com.bmscompanion.app.ui.screens.SetupNav.open(pg)
            shot(out, "setup-${pg.name.lowercase()}-${sz.name}", sz, "setup")
        }
        // the Dashboard: page 4 laid out for before take-off, page 3 (the flying) with the made-up jet
        DashLayouts.state("wide", 3).value = listOf(
            DashItem(DashCard.MAP, DashWidth.M, 2), DashItem(DashCard.WEATHER), DashItem(DashCard.SUPPORT),
            DashItem(DashCard.AIRBASES), DashItem(DashCard.STEERPOINTS),
        )
        if (want("dash-preflight")) { DashLayouts.choose(3); shot(out, "mission-dash-preflight", PC, "mission", MissionTab.DASH) }
        if (want("dash-flying")) { DashLayouts.choose(2); shot(out, "mission-dash-flying", PC, "mission", MissionTab.DASH, live) }
        if (want("dash-map")) { DashLayouts.choose(0); shot(out, "mission-dash-map", PC, "mission", MissionTab.DASH, live) }
        // the jet standing on a ramp spot of the field nearest STPT 1: the Dashboard's ON SPOT line and the Taxi page
        // must name the same number (the spot put under the jet is in the picture's name)
        if (want("dash-spot") && live != null) {
            val th = kotlinx.coroutines.runBlocking { com.bmscompanion.app.data.Repo.index() }.theaters
                .firstOrNull { t -> t.name.equals(System.getenv("BMSC_DEV_THEATER") ?: "Korea KTO", true) }
            val at = route.first()
            val af = th?.airfieldSet?.let { set ->
                kotlinx.coroutines.runBlocking {
                    val charted = com.bmscompanion.app.data.Repo.airfieldIndex(set).keys
                    com.bmscompanion.app.data.Repo.airportSet(th.airportSet).airports.filter { it.id.toString() in charted }
                        .minByOrNull { kotlin.math.hypot(it.x - at.x, it.y - at.y) }?.let { com.bmscompanion.app.data.Repo.airfield(set, it.id) }
                }
            }
            val s = af?.routes?.firstOrNull()?.parking?.getOrNull(7)
            appendLine("jet put on spot ${s?.n} of ${af?.name}")
            if (af != null && s != null) {
                val p = af.routes.first().nodes[s.k]
                val parked = live.copy(x = af.n + p.n, y = af.e + p.e, altFt = 100.0, gsKts = 0.0, kias = 0.0, mach = 0.0)
                DashLayouts.choose(2)
                for (sz in listOf(PC, PHONE)) shot(out, "dash-spot-${s.n}-${sz.name}", sz, "mission", MissionTab.DASH, parked)
                shot(out, "taxi-spot-${s.n}", PC, "mission", MissionTab.TAXI, parked)
            }
        }
        // the DED with highlighted cells and a fault list, beside the airbases (APP) and the weather (page 5)
        if (want("dash-ded") && live != null) {
            val cards = listOf(
                DashItem(DashCard.DED, DashWidth.M), DashItem(DashCard.AIRBASES, DashWidth.M), DashItem(DashCard.WEATHER), DashItem(DashCard.COMMS),
            )
            DashLayouts.state("wide", 4).value = cards
            DashLayouts.state("narrow", 4).value = cards
            DashLayouts.choose(4)
            val ded = live.copy(
                ded = listOf(" UHF  BOTH         ", "  *251.00 *     12   ", "  243.000  ", "  DIAL  TOD ", " "),
                dedInvert = listOf("", "  ########", "", "", ""),
                pfl = listOf("", " ENG 1 OIL PRESS FAULT", "", "  FLCS BUS FAIL ", ""),
                pflInvert = listOf("", " ######################"),
            )
            shot(out, "mission-dash-ded", PC, "mission", MissionTab.DASH, ded)
            shot(out, "phone-dash-ded", PHONE, "mission", MissionTab.DASH, ded)
        }
        // the Fuel plan card (MissionFuelPlan.kt) on page 5 of the Dashboard: before take-off at PC, tablet and phone
        // sizes, its settings open, and in flight with the made-up jet; then the Briefing page that carries it too
        if (want("fuel")) {
            val cards = listOf(DashItem(DashCard.FUEL_PLAN, DashWidth.L))
            DashLayouts.state("wide", 4).value = cards
            DashLayouts.state("narrow", 4).value = cards
            DashLayouts.choose(4)
            val open = "open_fuel_settings"
            com.bmscompanion.app.data.Repo.putInt(open, 0)
            shot(out, "fuel-dash-pc", PC, "mission", MissionTab.DASH)
            shot(out, "fuel-dash-tablet", TABLET, "mission", MissionTab.DASH)
            shot(out, "fuel-dash-phone", PHONE, "mission", MissionTab.DASH)
            if (live != null) {
                shot(out, "fuel-dash-flying-pc", PC, "mission", MissionTab.DASH, live)
                shot(out, "fuel-dash-flying-phone", PHONE, "mission", MissionTab.DASH, live)
                // short of fuel: the state word, and nothing louder
                shot(out, "fuel-dash-flying-low", PC, "mission", MissionTab.DASH, live.copy(fuelInternal = 1_800.0, fuelExternal = 0.0))
            }
            com.bmscompanion.app.data.Repo.putInt(open, 1)
            // (tall windows: the settings sit under the table, the card far down the Briefing page)
            shot(out, "fuel-settings-pc", Size("pc-tall", 1280, 1500, 1.25f), "mission", MissionTab.DASH)
            shot(out, "fuel-settings-phone", Size("phone-tall", 393, 2300, 2f), "mission", MissionTab.DASH)
            com.bmscompanion.app.data.Repo.putInt(open, 0)
            shot(out, "fuel-briefing-pc", Size("pc-tall", 1280, 3000, 1f), "mission", MissionTab.BRIEF)
            shot(out, "fuel-briefing-tablet", Size("tablet-tall", 800, 4200, 1f), "mission", MissionTab.BRIEF)
            val plan = com.bmscompanion.app.ui.screens.mission.fuelPlanOf(
                com.bmscompanion.app.data.mission.PlanMerge.merge(MissionLink.mission.value), null, null, null,
                com.bmscompanion.app.ui.screens.mission.FuelPrefs.settings,
            )
            // the Noteboard's Fuel plan block as Upd Kneeboard prints it (450 x 675 units, paper)
            runCatching {
                var said = ""
                val board = com.bmscompanion.app.data.mission.Noteboard(
                    "Fuel", listOf(com.bmscompanion.app.data.mission.NoteBlock("f", com.bmscompanion.app.data.mission.NoteBlock.FUEL, max = 12)),
                )
                fun <T> edt(f: () -> T): T { var r: Result<T>? = null; javax.swing.SwingUtilities.invokeAndWait { r = runCatching(f) }; return r!!.getOrThrow() }
                val scene = edt {
                    ImageComposeScene(900, 1350, Density(2f)) {
                        BmsTheme {
                            com.bmscompanion.app.ui.screens.mission.NoteboardSheet(
                                board, 0, MissionLink.mission.value, com.bmscompanion.app.ui.screens.mission.NoteInks.PAPER, "BMS Companion",
                                report = { s, _ -> said = s },
                            )
                        }
                    }
                }
                var t = 0L
                repeat(40) { val at = t; edt { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); scene.render(at).close() }; t += 50_000_000; Thread.sleep(50) }
                val bytes = edt { scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes.also { scene.close() } }
                File(out, "fuel-noteboard.png").writeBytes(bytes)
                appendLine("     picture fuel-noteboard.png: $said")
            }.onFailure { appendLine("FAIL fuel noteboard: $it") }
            appendLine("     fuel plan: " + (plan?.let { com.bmscompanion.app.data.mission.FuelPlan.summary(it) + ", ${it.rows.size} steerpoints" } ?: "none"))
        }
        if (want("map")) shot(out, "mission-map", PC, "mission", MissionTab.MAP)
        if (want("map-live")) shot(out, "mission-map-live", PC, "mission", MissionTab.MAP, live, then = { MissionTabRequest.open(MissionTab.MAP) })
        if (want("briefing")) {
            shot(out, "mission-briefing", PC, "mission", MissionTab.BRIEF)
            // the Loadout card's drag index and load per jet (LoadoutDrag.kt), as the card words them
            val b = m?.briefing
            val tables = kotlinx.coroutines.runBlocking { com.bmscompanion.app.ui.screens.mission.loadoutTables() }
            if (b != null && tables != null) for (f in b.ordnance) for (ac in f.aircraft) {
                val type = b.ordnanceType(f.flight)
                val fig = com.bmscompanion.app.ui.screens.mission.loadoutFigures(tables, type, "korea-kto", ac.stores)
                appendLine("     loadout ${f.flight} ${ac.name} ($type): " + (fig?.let { "drag index ${it.drag}, load ${it.loadLb} lb" } ?: "no figures") +
                    " — " + ac.stores.joinToString { "${it.qty}x ${it.name}" })
            }
        }
        if (want("comms")) shot(out, "mission-comms", PC, "mission", MissionTab.COMMS)
        if (want("radio")) {
            // BMS is not running, so the bridge's tick does not read its log: the copy's newest log is read here
            RadioLog.newestLog(RadioLog.logsDir(Bridge.install))?.let { RadioLog.reader.follow(it); RadioLog.reader.poll() }
            appendLine("     radio calls read: ${RadioLog.reader.all().size}")
            shot(out, "mission-radio", PC, "mission", MissionTab.RADIO)
        }
        if (want("kneeboards")) shot(out, "mission-kneeboards", PC, "mission", MissionTab.BOARDS)
        // Upd Kneeboard over the Kneeboards page, in Planner mode (BMSC_DEV_THEATER picks the theater whose pages it names)
        if (want("kbprint")) {
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "wdp")))
            for (s in listOf(PC, PHONE)) shot(out, "kbprint-${s.name}", s, "mission", MissionTab.BOARDS, then = {
                MissionTabRequest.open(MissionTab.BOARDS)
                com.bmscompanion.app.ui.screens.wdp.PlannerWindows.show(com.bmscompanion.app.ui.screens.wdp.PlannerWindow.PRINT)
            })
            com.bmscompanion.app.ui.screens.wdp.PlannerWindows.close()
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
        }
        // the Kneeboards page's viewing section (In the cockpit from the copy's page files), and its large viewer, in
        // both modes and at the three shapes; the Dashboard's Kneeboards card
        if (want("kneeboards-all")) {
            for (mode in listOf("briefing", "wdp")) {
                Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to mode)))
                for (s in listOf(PC, TABLET, PHONE)) shot(out, "kneeboards-$mode-${s.name}", s, "mission", MissionTab.BOARDS, then = { MissionTabRequest.open(MissionTab.BOARDS) })
            }
            // Planner mode once the Planner has opened the printed flight: the pages are judged by that open
            m?.briefing?.overview?.flight?.let { cs ->
                val f = com.bmscompanion.app.data.mission.LedgerMission(callsign = cs, theater = "Korea KTO", opened = System.currentTimeMillis())
                val r = Bridge.handle(ApiRequest("POST", "/api/mission/opened", mapOf("for" to client.encodeToString(com.bmscompanion.app.data.mission.LedgerMission.serializer(), f))))
                appendLine("     opened $cs in Planner mode: HTTP ${r.status}; since ${KneeboardPrint.missionSince()?.let { "${it.from} ${it.at}" }}")
                shot(out, "kneeboards-wdp-opened-pc", PC, "mission", MissionTab.BOARDS, then = { MissionTabRequest.open(MissionTab.BOARDS) })
            }
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
            shot(out, "kneeboard-viewer-pc", PC, "m/kneeboardview?k=1")
            shot(out, "kneeboard-viewer-phone", PHONE, "m/kneeboardview?k=0")
            // the section's other view
            for (v in listOf("html")) {
                com.bmscompanion.app.data.Repo.putString("kb_view_tab", v)
                shot(out, "kneeboards-$v-pc", PC, "mission", MissionTab.BOARDS, then = { MissionTabRequest.open(MissionTab.BOARDS) })
                shot(out, "kneeboards-$v-phone", PHONE, "mission", MissionTab.BOARDS, then = { MissionTabRequest.open(MissionTab.BOARDS) })
            }
            com.bmscompanion.app.data.Repo.putString("kb_view_tab", "cockpit")
        }
        // the briefing pages' look: the tiles with their PREVIEW keys, folded, and a design large, at the three shapes
        if (want("kb-look")) {
            com.bmscompanion.app.data.Repo.putInt("open_kb_view", 0)
            for (fold in listOf(1, 0)) {
                com.bmscompanion.app.data.Repo.putInt("open_kb_look", fold)
                for (s in listOf(PC, TABLET, PHONE)) shot(out, "kb-look-${if (fold == 1) "open" else "folded"}-${s.name}", s, "mission", MissionTab.BOARDS)
            }
            com.bmscompanion.app.data.Repo.putInt("open_kb_look", 1)
            for (s in listOf(PC, TABLET, PHONE)) shot(out, "kb-look-large-${s.name}", s, "m/briefdesign?d=route")
        }
        if (want("dash-kneeboards")) {
            val cards = listOf(DashItem(DashCard.BOARDS, DashWidth.M), DashItem(DashCard.MISSION), DashItem(DashCard.WEATHER))
            DashLayouts.state("wide", 4).value = cards
            DashLayouts.state("narrow", 4).value = cards
            DashLayouts.choose(4)
            for (mode in listOf("briefing", "wdp")) {
                Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to mode)))
                // (asked again once up: a switch into BMS briefing mode turns the section to Briefing by itself)
                for (s in listOf(PC, TABLET, PHONE)) shot(out, "dash-kneeboards-$mode-${s.name}", s, "mission", MissionTab.DASH, then = { MissionTabRequest.open(MissionTab.DASH) })
            }
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
        }
        // BMS briefing mode does not offer the Planner (the overhaul): asked for, Plan opens on Kneeboards with no Planner key
        // the PC's server page, only when asked for by name
        if ("server" in wanted) for (sz in listOf(PC, Size("server-small", 620, 800, 1.25f))) {
            shot(out, "server-page-${sz.name}", sz, "home", content = { com.bmscompanion.desktop.ui.ServerScreen({}, {}, {}, {}) })
        }
        if (want("planner-locked")) shot(out, "mission-plan-briefing", PC, "mission", MissionTab.PLANNER)
        if (want("reference")) shot(out, "reference-airfields", PC, "reference")
        if (want("threats")) shot(out, "reference-threats", PC, "threats")
        if (want("arsenal")) shot(out, "reference-arsenal", PC, "arsenal")
        if (want("setup")) shot(out, "setup", PC, "setup")
        // the Files tab with a text, a picture, an HTML page and a PDF open (sample files in a folder whose path names no one)
        if (want("files")) {
            val dir = File("C:\\Temp\\bmsc-files").takeIf { runCatching { it.mkdirs() || it.isDirectory }.getOrDefault(false) }
                ?: File(System.getProperty("java.io.tmpdir"), "bmsc-files")
            val f = FileViewTest.samples(dir)
            com.bmscompanion.app.ui.screens.mission.OpenFiles.paths.clear()
            shot(out, "mission-files-start", PC, "mission", MissionTab.FILES)
            for (k in listOf("txt", "png", "html", "pdf")) {
                com.bmscompanion.app.ui.screens.mission.OpenFiles.open(f[k]!!.path)
                shot(out, "mission-files-$k", PC, "mission", MissionTab.FILES)
            }
            shot(out, "phone-files-pdf", PHONE, "mission", MissionTab.FILES)
            com.bmscompanion.app.ui.screens.mission.OpenFiles.open(f["html"]!!.path)
            shot(out, "phone-files-html", PHONE, "mission", MissionTab.FILES)
        }
        // the overhaul's three Mission groups (Plan, Brief, Fly) at the three shapes
        if (want("groups")) for (s in listOf(PC, TABLET, PHONE)) {
            shot(out, "group-plan-${s.name}", s, "mission", MissionTab.BOARDS)
            shot(out, "group-brief-${s.name}", s, "mission", MissionTab.BRIEF)
            shot(out, "group-fly-${s.name}", s, "mission", MissionTab.DASH)
        }
        // Reference's bar at the three shapes, on Airfields and on the Cockpit page (Reference's fifth since the overhaul)
        if (want("refpages")) for (s in listOf(PC, TABLET, PHONE)) {
            com.bmscompanion.app.ui.screens.openAt(com.bmscompanion.app.ui.screens.ReferenceTab.COCKPIT)
            shot(out, "ref-cockpit-${s.name}", s, "reference")
            com.bmscompanion.app.ui.screens.openAt(com.bmscompanion.app.ui.screens.ReferenceTab.AIRFIELDS)
            shot(out, "ref-airfields-${s.name}", s, "reference")
        }
        if (want("phone-briefing")) shot(out, "phone-briefing", PHONE, "mission", MissionTab.BRIEF)
        if (want("phone-map")) shot(out, "phone-map", PHONE, "mission", MissionTab.MAP, live, then = { MissionTabRequest.open(MissionTab.MAP) })
        // the Taxi page with the airfield's Info box among its cards (the departure field, no jet)
        if (want("taxi")) for (s in listOf(PC, TABLET, PHONE)) shot(out, "mission-taxi-${s.name}", s, "mission", MissionTab.TAXI)
        // the Taxi page on a phone by finger: the choices in one row, four chart keys and the rest behind ⋯
        if (want("taxi-phone")) {
            Platform.touchFirst = true
            try { shot(out, "mission-taxi-phone-finger", PHONE, "mission", MissionTab.TAXI) } finally { Platform.touchFirst = false }
        }
        if (want("phone-dash")) { DashLayouts.choose(2); shot(out, "phone-dash-flying", PHONE, "mission", MissionTab.DASH, live, then = { MissionTabRequest.open(MissionTab.DASH) }) }
        // the overhaul: Brief → Cockpit pages, Plan → Weather maker, the Dashboard not in 3D, Fly's text size at 125 %
        if (want("brief-cockpit")) for (s in listOf(PC, PHONE)) shot(out, "brief-cockpit-${s.name}", s, "mission", MissionTab.COCKPIT, then = { MissionTabRequest.open(MissionTab.COCKPIT) })
        if (want("awacs")) for (s in listOf(PC, PHONE)) shot(out, "mission-awacs-${s.name}", s, "mission", MissionTab.AWACS, live, then = { MissionTabRequest.open(MissionTab.AWACS) })
        if (want("wx")) for (s in listOf(PC, PHONE)) shot(out, "mission-weather-${s.name}", s, "mission", MissionTab.WEATHER, then = { MissionTabRequest.open(MissionTab.WEATHER) })
        if (want("wxmaker")) shot(out, "plan-wxmaker", PC, "mission", MissionTab.WXMAKE, then = { MissionTabRequest.open(MissionTab.WXMAKE) })
        if (want("dash-idle")) { DashLayouts.choose(2); for (s in listOf(PC, PHONE)) shot(out, "dash-idle-${s.name}", s, "mission", MissionTab.DASH, then = { MissionTabRequest.open(MissionTab.DASH) }) }
        if (want("fly-text")) {
            com.bmscompanion.app.ui.screens.mission.FlyTextSize.choose(125)
            DashLayouts.choose(2)
            shot(out, "fly-text-125-phone", PHONE, "mission", MissionTab.DASH, live, then = { MissionTabRequest.open(MissionTab.DASH) })
            shot(out, "fly-text-125-tablet", TABLET, "mission", MissionTab.MAP, live, then = { MissionTabRequest.open(MissionTab.MAP) })
            com.bmscompanion.app.ui.screens.mission.FlyTextSize.choose(100)
        }
        // the switch into Planner mode, and the Mission section's page before the first Populate
        if (want("wdp")) {
            val r = Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "wdp")))
            appendLine("switch to Planner mode: HTTP ${r.status}")
            shot(out, "mission-wdp-notpopulated", PC, "mission", MissionTab.BRIEF)
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
        }
        // any other page of the app by its route ("route:hotas/f16" → route-hotas-f16.png)
        for (r in only.filter { it.startsWith("route:") }.map { it.substringAfter(':') }) {
            shot(out, "route-" + r.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-'), PC, r)
        }
        // a page asked for by another device before the app's first frame (a tablet's screen started again): it opens, and
        // the app must not go down with it
        if ("early-mission" in only) {
            com.bmscompanion.app.ui.screens.mission.MissionSyncNav.goMission()
            shot(out, "early-mission", PC, "home")
        }
        // any Planner page in Planner mode, on the printed flight ("planner:DATACARD", "planner:MAP", …; WdpPage names)
        val guideKey = com.bmscompanion.app.ui.screens.wdp.PlannerGuide.SEEN_KEY
        if (want("planner-guide")) {
            // the Guide, as it opens by itself the first time the Planner is opened on a device
            com.bmscompanion.app.data.Repo.putInt(guideKey, 0)
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "wdp")))
            shot(out, "planner-guide", PC, "mission", MissionTab.PLANNER, then = { MissionTabRequest.open(MissionTab.PLANNER) })
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
            // the Guide stays open in the Planner's session: close it, or it covers every Planner shot after this one
            javax.swing.SwingUtilities.invokeAndWait { com.bmscompanion.app.ui.screens.wdp.PlannerWindows.close() }
        }
        for (p in only.filter { it.startsWith("planner:") }.map { it.substringAfter(':') }) {
            com.bmscompanion.app.data.Repo.putInt(guideKey, 1)
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "wdp")))
            shot(out, "planner-${p.lowercase()}", PC, "mission", MissionTab.PLANNER, then = {
                MissionTabRequest.open(MissionTab.PLANNER)
                com.bmscompanion.app.ui.screens.wdp.PlannerWindows.close()
                com.bmscompanion.app.ui.screens.wdp.WdpSession.page = p
            })
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
        }
        // the Planner's ATO Targets page, in Planner mode, on the newest save of the copy's theater
        if (want("planner-ato")) {
            com.bmscompanion.app.data.Repo.putInt(guideKey, 1)
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "wdp")))
            val save = only.firstOrNull { it.startsWith("save=") }?.substringAfter('=') ?: "Auto Save.cam"
            shot(out, "planner-ato", PC, "mission", MissionTab.PLANNER, then = {
                // (asked again once the link says Planner mode: before that the Planner is not offered and the request opens Kneeboards)
                MissionTabRequest.open(MissionTab.PLANNER)
                com.bmscompanion.app.ui.screens.wdp.AtoTargetList.open(com.bmscompanion.app.data.mission.CampRef("Korea KTO", save))
            })
            Bridge.handle(ApiRequest("POST", "/api/mission/source", mapOf("mode" to "briefing")))
        }
        setFlow("_live", null)
        appendLine("done")
    }

    /** The made-up jet, and the PC saying BMS is in 3D (its poll says otherwise every second, so this is said before every frame). */
    /** Home as a device never linked: the link idle and nothing known of the PC, said before every frame. */
    private var unlinked = false

    /** "hover=x,y" on the command line: the mouse rests there (dp) in every picture, so a tooltip is drawn too. */
    private var hover: androidx.compose.ui.geometry.Offset? = null

    private fun flying(live: Live) {
        setFlow("_live", live.copy(t = System.currentTimeMillis()))
        MissionLink.info.value?.let { i -> if (!i.bms.flying) setFlow("_info", i.copy(bms = i.bms.copy(running = true, flying = true))) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun setFlow(field: String, value: Any?) {
        val f = MissionLink::class.java.getDeclaredField(field)
        f.isAccessible = true
        (f.get(MissionLink) as MutableStateFlow<Any?>).value = value
    }

    private fun StringBuilder.shot(
        out: File, name: String, s: Size, route: String, tab: MissionTab? = null, live: Live? = null, then: (() -> Unit)? = null,
        /** drawn in place of the app (the PC's server page) */
        content: (@androidx.compose.runtime.Composable () -> Unit)? = null,
    ) {
        if (tab != null) MissionTabRequest.open(tab)
        val owner = Owner()
        // the navigation's lifecycles insist on the main thread, which on the desktop is Swing's: every step of the
        // scene runs there, and the waiting between frames outside it, so the app's own main-thread work gets its turn
        fun <T> edt(f: () -> T): T {
            var r: Result<T>? = null
            javax.swing.SwingUtilities.invokeAndWait { r = runCatching(f) }
            return r!!.getOrThrow()
        }
        var scene: ImageComposeScene? = null
        var nav: androidx.navigation.NavHostController? = null
        try {
            scene = edt {
                ImageComposeScene((s.w * s.d).toInt(), (s.h * s.d).toInt(), Density(s.d)) {
                    CompositionLocalProvider(
                        LocalLifecycleOwner provides owner,
                        LocalViewModelStoreOwner provides owner,
                        LocalConfiguration provides Configuration(s.w, s.h),
                    ) {
                        val n = rememberNavController().also { nav = it }
                        BmsTheme { Box(Modifier.fillMaxSize().hudGround()) { if (content != null) content() else AppRoot(null, n) } }
                    }
                }
            }
            var t = 0L
            // long enough for the link's first rounds (info, mission, the radio) and the map's tiles
            repeat(140) { i ->
                if (live != null) flying(live)
                if (unlinked) { setFlow("_state", com.bmscompanion.app.data.mission.LinkState.Idle); setFlow("_info", null) }
                val at = t
                edt {
                    // the section is opened once the graph is set (as the PC window opens a route asked for early)
                    if (i == 5 && route != "home") runCatching { nav?.navigate(route) }.onFailure { appendLine("     navigate $route: $it") }
                    // what the page does once it is up (a page turned to, a window opened)
                    hover?.let { h ->
                        if (i == 100 || i == 104) scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, h * s.d + androidx.compose.ui.geometry.Offset((i - 100).toFloat(), 0f), timeMillis = at / 1_000_000)
                    }
                    if (i == 40) then?.let { f -> runCatching(f).onFailure { appendLine("     then: $it") } }
                    androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                    scene.render(at).close()
                }
                t += 50_000_000; Thread.sleep(50)
            }
            val bytes = edt {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                if (live != null) flying(live)
                scene.render(t).close(); t += 50_000_000
                if (live != null) flying(live)
                scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
            }
            File(out, "$name.png").writeBytes(bytes)
            appendLine("     picture $name.png (${s.name})")
        } catch (e: Throwable) {
            appendLine("FAIL picture $name: ${e::class.simpleName}: ${e.message}")
        } finally {
            runCatching { edt { scene?.close() } }
            if (live != null) setFlow("_live", null)
        }
    }
}
