package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudGround
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.components.keptVerticalScroll
import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.bmscompanion.app.data.Repo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.bmscompanion.app.ui.screens.goSetup
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.PagesRun
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.ui.screens.wdp.PlannerPopulate
import com.bmscompanion.app.ui.components.CollapsibleCard
import com.bmscompanion.app.ui.components.Masonry
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Everything that gets printed, carried or pinned in the headset, on one page.
 *
 * It was three places: a Boards tab for the generated sheets, a VR boards tab for the OpenKneeboard addresses, and a
 * card on Briefing for the HTML Briefing pages — three names for the same job. Here the page opens with what a pilot
 * actually has to do in BMS (print, then save the DTC), says plainly whether the kneeboards came out of it, and keeps
 * the manual button underneath as the fallback it is. The two sections below fold, and remember being folded.
 */
@Composable
fun MissionBoardsPane(env: MissionEnv, onSetup: () -> Unit, onOpenTab: ((MissionTab) -> Unit)? = null) {
    val info by MissionLink.info.collectAsState()
    // the noteboards' mission, for the line under Edit notes (1.4.1)
    androidx.compose.runtime.LaunchedEffect(info?.briefing?.modified, info?.mission?.populated?.at) { com.bmscompanion.app.data.mission.Noteboards.load() }

    // Upd Kneeboard and the Noteboard editor open over this page (1.4.1): the Planner's windows, hosted here too
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().keptVerticalScroll().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Looking at them first (1.4.1): every kneeboard of the mission, as BMS will show it in the cockpit, the HTML
        // Briefing pages — the page opened on the explanation, and the pages were a scroll away
        KneeboardViewSection(env.nav, onSetup = onSetup) { HtmlBriefPages(env.nav) }

        // then making them. Each mode shows only its own makers (the owner's request): in Planner mode the briefing
        // pages and HTML Briefing are paused on the PC (both would write over the Planner's pages), so their cards are not drawn
        // at all rather than greyed; the printer works in both modes. html_brief's exported pages stay viewable above.
        val wdp = info.wdpMode
        Text("MAKING THE KNEEBOARDS", style = LocalExtra.current.overline, color = if (Hud.onPaper) Hud.TextFaint else Hud.Head, modifier = Modifier.padding(start = 2.dp, top = 6.dp))
        if (!wdp) BriefPagesCard(env.nav)
        UpdKneeboardCard()

        // html_brief is somebody else's tool: folded shut for everyone who does not use it, and open ever after for
        // everyone who does. Its pages are read above; here it is set up and started (BMS briefing mode only).
        if (!wdp) CollapsibleCard(
            "HTML Briefing",
            initiallyOpen = false,
            accent = Hud.Amber,
            rememberKey = "kb_html",
            preview = "UOAF's HTML Briefing tool: start its export from here. Nothing here needs you if you do not use it.",
        ) { HtmlBriefRun() }

        // The VR board addresses are set up once, so they live on Setup › VR boards (the review, #17; PC only): one line here
        if (vrBoardsPane != null) {
            val boards by produceState<Int?>(null) { value = MissionLink.boards()?.slots?.size }
            com.bmscompanion.app.ui.components.TextLink(
                "VR boards: " + (boards?.let { if (it == 0) "none set up" else "$it set up" } ?: "for OpenKneeboard") + " · open in Setup",
            ) { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.VR) }
        }

        // read once: at the foot, folded
        WhichKneeboard(wdp)
    }
    // only the windows this page opens (and the guide Upd Kneeboard's Help opens): the Planner's others stay the Planner's
    val window = com.bmscompanion.app.ui.screens.wdp.PlannerWindows.open
    com.bmscompanion.app.ui.screens.wdp.PlannerWindowHost(
        open = window?.takeIf { it == com.bmscompanion.app.ui.screens.wdp.PlannerWindow.PRINT || it == com.bmscompanion.app.ui.screens.wdp.PlannerWindow.NOTES || it == com.bmscompanion.app.ui.screens.wdp.PlannerWindow.GUIDE },
    )
    }
}

/**
 * Brief → **Cockpit pages** (the overhaul): the cockpit kneeboard as BMS will show it, read at briefing time — the same
 * view Plan → Kneeboards keeps at its top for checking after a print ([KneeboardViewSection]), here alone and unfolded,
 * with its HTML Briefing view.
 */
@Composable
fun CockpitPagesPane(env: MissionEnv, onSetup: () -> Unit) {
    Column(Modifier.fillMaxSize().keptVerticalScroll().padding(horizontal = 12.dp, vertical = 10.dp)) {
        KneeboardViewSection(env.nav, folding = false, onSetup = onSetup) { HtmlBriefPages(env.nav) }
    }
}

/**
 * **Briefing pages**: whether the two pages are made, how they look ([BriefPagesLook]: design, paper, page), what to do in
 * BMS, and the manual way out.
 *
 * The button used to be the whole card, which put the least-used path first: with the switch on, printing the briefing
 * is all a pilot ever does, and the button is for the times that went wrong. So the state of the kneeboards comes first,
 * then their look, and the button sits under a rule with its own explanation.
 *
 * **BMS briefing mode only**: in Planner mode the PC makes no pages at PRINT and this card draws nothing.
 */
@Composable
fun BriefPagesCard(nav: androidx.navigation.NavHostController) {
    val info by MissionLink.info.collectAsState()
    val here by MissionLink.pagesRun.collectAsState()
    val link by MissionLink.state.collectAsState()
    val pages = info?.pages
    val latest: PagesRun? = listOfNotNull(here.result, pages?.lastRun).maxByOrNull { it.time }
    // a run from before the briefing now printed says nothing of this mission's pages (PRINT with the switch off, or
    // printed in Planner mode); both times are the PC's
    // (a press that never reached the PC is said whatever this device's clock)
    val last = latest?.takeIf { it.time >= (info?.briefing?.modified ?: 0L) || !it.ok && it === here.result }
    val running = here.running || pages?.running == true
    val printed = info?.briefing?.available == true
    // the PC says so (PagesStatus.suspended); a PC that knows the modes but not the flag is suspended by Planner mode alone
    if (info.wdpMode || pages?.suspended == true) return
    val online = link is LinkState.Online
    val auto = pages?.autoOnPrint == true
    val n = pages?.page ?: 1

    // (no mode tag: the Mission bar's source tag says which mode this is)
    SectionCard("Briefing pages", accent = Hud.Amber) {
        Text(
            "Two pages of the cockpit kneeboard, made from your briefing when you press PRINT: the package, your flight and the " +
                "comm ladder on the left knee; steerpoints with minimum fuel, targets and weather on the right. They are page $n in the " +
                "F-16, and pages ${n.coerceAtMost(15)} and ${n.coerceAtMost(15) + 1} on the F-15C's one knee.",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
        )

        Spacer(Modifier.height(12.dp))
        KneeboardState(last, running, printed, info?.briefing?.generated, auto, if (last?.ok == true && writtenOver(n, last.time)) n else null)

        // the choices are the PC's: from one that is not linked, or older than 1.5.1, there is nothing to choose
        val older = online && pages != null && pages.design.isEmpty()
        if (older) {
            Spacer(Modifier.height(10.dp))
            Text("The PC runs an older BMS Companion. Update it there (About → Update) to make and choose the pages from here.", color = Hud.Amber, fontSize = 12.sp)
        } else if (online && pages != null) {
            Spacer(Modifier.height(14.dp))
            BriefPagesLook(pages, info?.briefing) { d -> nav.go("m/briefdesign?d=${d.id}") }
        }

        Spacer(Modifier.height(14.dp))
        // the how-to folds shut by itself once the pages were made (a pilot who saw it work needs the page, not the
        // explanation); a fold the pilot chose is kept (`open_kb_howto`)
        HowItWorks(foldedWhenDone = last?.ok == true) {
            // Only tell the pilot that PRINT does it by itself when it actually will.
            // The order is the one docs/KNEEBOARDS.md gives: the pages show the cartridge as well as the briefing.
            Step(
                "1", "Save the DTC",
                "On the DTC screen press SAVE. That supplies the steerpoints, radio presets, IFF and weapon target names, " +
                    "and your position before you are in the aircraft. Do it before PRINT: the pages show it too.",
            )
            Step(
                "2", "Print the briefing",
                (
                    if (auto) "On the briefing screen press PRINT (top right). BMS Companion sees the printed briefing and makes the pages itself."
                    else "On the briefing screen press PRINT (top right). That is what writes the briefing BMS Companion reads. " +
                        "It will not make the pages on its own until you switch that on below."
                ) + " Weather of your own is picked and saved in BMS before this: the briefing words the weather loaded when you PRINT.",
            )
            Step(
                "3", "Nothing else",
                "Save the DTC again after PRINT and the pages are made again by themselves when it changes them. Then TAKEOFF in BMS: " +
                    "the cockpit reads the pages as you enter it.",
            )
        }

        Spacer(Modifier.height(14.dp))
        androidx.compose.material3.HorizontalDivider(color = Hud.Outline.copy(alpha = 0.5f))
        Spacer(Modifier.height(12.dp))
        val enabled = online && pages?.configured == true && !running && !older
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.bmscompanion.app.ui.components.KeyButton(
                onClick = { MissionLink.makePages() }, enabled = enabled,
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                if (running) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = Hud.TextDim, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (running) "MAKING THEM…" else "MAKE THE PAGES NOW", maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Text("Only needed if PRINT did not make them.", Modifier.weight(1f), color = Hud.TextDim, fontSize = 12.sp)
        }
        when {
            !online -> Text("Not linked to the BMS PC.", color = Hud.Caution, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            older -> {}
            pages?.configured != true -> Text("Falcon BMS was not found on the PC.", color = Hud.Caution, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            else -> {
                // The switch that makes step 2 true: the PC's, but this is the page that explains it
                Spacer(Modifier.height(12.dp))
                PagesSwitch(
                    auto, "Make the pages when you press PRINT",
                    if (!auto) "Printing the briefing makes no pages." else "The switch is the PC's: it is the same on every device.",
                    if (auto) Hud.TextDim else Hud.Caution,
                ) { MissionLink.setPagesOnPrint(it) }
            }
        }

        last?.let { ResultBanner(it) }
    }
}

/** One of the card's switches: its name, a line under it, the switch at the right ([com.bmscompanion.app.ui.components.PanelSwitch]). */
@Composable
internal fun PagesSwitch(on: Boolean, title: String, note: String, noteInk: Color, onSet: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Hud.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(note, color = noteInk, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        com.bmscompanion.app.ui.components.PanelSwitch(on, onSet)
    }
}

/**
 * Whether another writer — the Planner's Upd Kneeboard, HTML Briefing — has put its own page where the briefing pages
 * made at [made] stood ([page]), as the page files say; false until they have been read after that.
 */
private fun writtenOver(page: Int, made: Long): Boolean {
    val st = CockpitKneeboards.state ?: return false
    val f15 = st.aircraft == com.bmscompanion.app.data.mission.KbAircraft.F15
    val slot = st.pages.firstOrNull { it.n == if (f15) page.coerceAtMost(15) else page }?.takeIf { !it.missing && it.modified > made } ?: return false
    return "LR".none { com.bmscompanion.app.data.mission.KbCockpit.kind(slot, it) in com.bmscompanion.app.data.mission.KbKind.AT_PRINT }
}

/** One line that says whether the kneeboards for this mission exist, and how they came to; [over] = the page something else holds now. */
@Composable
private fun KneeboardState(last: PagesRun?, running: Boolean, printed: Boolean, printedAt: String?, auto: Boolean, over: Int?) {
    val done = last != null && last.ok
    val col = when {
        running -> Hud.Cyan
        over != null -> Hud.Caution
        done -> Hud.Green
        last != null -> Hud.Red
        else -> Hud.Caution
    }
    val title = when {
        running -> "Running…"
        over != null -> "Page $over holds other pages now"
        done -> "Kneeboard pages made"
        last != null -> "The last run did not finish"
        printed -> "Briefing printed, no kneeboards yet"
        else -> "No briefing printed yet"
    }
    val detail = when {
        running -> "The PC is writing them now."
        over != null -> "They were written after the briefing pages. MAKE THE PAGES NOW below puts the briefing's back."
        done -> listOfNotNull(
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(last!!.time)),
            if (last.auto) "by itself, from your briefing" else "by MAKE THE PAGES NOW",
        ).joinToString(" · ")
        last != null -> last.message
        printed -> listOfNotNull(printedAt?.let { "Briefing $it" }, if (auto) "press PRINT again, or MAKE THE PAGES NOW below" else "MAKE THE PAGES NOW below makes them").joinToString(" · ")
        auto -> "They are made when you press PRINT on the BMS briefing screen."
        else -> "Print the briefing in BMS, then MAKE THE PAGES NOW below."
    }
    Row(
        // a state line (the overhaul): its lamp, the words in the panel's ink, a hairline under it; no tinted box
        Modifier.fillMaxWidth().ruledRow().padding(horizontal = 2.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.bmscompanion.app.ui.components.Lamp(col)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(detail, color = Hud.TextDim, fontSize = 12.sp)
        }
    }
}

/**
 * The numbered steps of the evening under a fold, **HOW IT WORKS**: open until the pilot folds it, or folded by itself
 * once [foldedWhenDone] (the pages were made) while the pilot never chose; the choice is `open_kb_howto`.
 */
@Composable
private fun HowItWorks(foldedWhenDone: Boolean, steps: @Composable () -> Unit) {
    var chosen by com.bmscompanion.app.data.mission.rememberPrefState("open_kb_howto") { Repo.getInt("open_kb_howto", -1) }
    val open = if (chosen < 0) !foldedWhenDone else chosen == 1
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp))
            .clickable { chosen = if (open) 0 else 1; Repo.putInt("open_kb_howto", chosen) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("HOW IT WORKS", style = LocalExtra.current.overline, color = Hud.Label, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Fold" else "Unfold", tint = Hud.TextDim, modifier = Modifier.size(20.dp))
    }
    if (open) steps()
}

/** A numbered thing to do, in BMS rather than here. */
@Composable
private fun Step(n: String, title: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(
            n,
            Modifier.clip(RoundedCornerShape(2.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(2.dp)).padding(horizontal = 7.dp, vertical = 1.dp),
            color = Hud.TextDim, style = LocalExtra.current.monoSmall,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(text, color = Hud.TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ResultBanner(r: PagesRun) {
    var open by remember(r.time) { mutableStateOf(!r.ok) }
    val col = if (r.ok) Hud.Green else Hud.Red
    Spacer(Modifier.height(12.dp))
    // the last run as a state line (the overhaul): its lamp, the words in the panel's ink, a hairline; no tinted box
    Column(Modifier.fillMaxWidth().ruledRow().clip(RoundedCornerShape(3.dp)).clickable { open = !open }.padding(horizontal = 2.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.bmscompanion.app.ui.components.Lamp(col)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.message, color = if (r.ok) Hud.Text else Hud.Red, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(
                        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(r.time)),
                        r.durationMs.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f s", it / 1000.0) },
                        if (r.auto) "auto after PRINT" else null,
                        if (r.log.isNotEmpty()) (if (open) "hide log" else "show log") else null,
                    ).joinToString(" · "),
                    fontSize = 11.sp, color = Hud.TextDim,
                )
            }
        }
        AnimatedVisibility(open && r.log.isNotEmpty()) {
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(3.dp)).hudGround().border(1.dp, Hud.Outline, RoundedCornerShape(3.dp)).padding(8.dp).horizontalScroll(rememberScrollState())) {
                r.log.forEach { Text(it, style = LocalExtra.current.monoSmall.copy(fontSize = 11.sp), color = Hud.TextDim, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/**
 * Which kneeboard is which, and in what order to make them.
 *
 * Four things around BMS are called a kneeboard and only one of them is the one on your knee in the pit: BMS's own
 * sixteen pages a knee (`KoreaObj/7982-7997.dds`). Three things write those same files — PRINT (the briefing pages, page 1
 * unless moved, BMS briefing mode only), the Planner's Upd Kneeboard (the pages the pilot picks; any half may be a picture of
 * the pilot's own) and the
 * HTML Briefing tool when it exports (its own pages, 1-3 by default) — and whichever wrote a page last is the one in
 * the cockpit. The VR boards and this app's pages are read outside the sim. What also matters is the order, because
 * all three writers take a snapshot of things the Planner and BMS's saved weather can change, and BMS reads the pages
 * only as the pilot enters the cockpit. Weather comes first: a map from the Weather tab reaches a mission only once it
 * is picked under Map Model and saved in BMS; the Planner's Open mission…, Populate and Upd Kneeboard read the weather
 * BMS has saved, and PRINT words the weather loaded at that moment (docs/WEATHER.md).
 *
 * Folded shut, because it is a thing you read once, and worded for the mode in force only. The long version is
 * docs/KNEEBOARDS.md.
 */
@Composable
private fun WhichKneeboard(wdp: Boolean) {
    // worded for the mode in force only (the owner's request): what the other mode does is not this page's business
    CollapsibleCard("Which kneeboard should I use?", initiallyOpen = false, accent = Hud.TextDim, rememberKey = "kb_which") {
        KbLine(
            "In the cockpit, on your knee",
            if (wdp) "BMS's own pages, sixteen a knee. In Planner mode the kneeboard printer writes them (the Planner's Upd " +
                "Kneeboard), on the pages you choose there (1, 2 and 3 unless you pick others; Browse picture… puts a " +
                "picture of your own on one). Whichever wrote a page last is what you see, and the printer shows who " +
                "made each one."
            else "BMS's own pages, sixteen a knee. The briefing pages are made at every PRINT (above); " +
                "the kneeboard printer fills the pages you choose there (Browse picture… puts a picture " +
                "of your own on one); and the HTML Briefing tool writes pages 1-3 when it exports. Whichever wrote a page " +
                "last is what you see, and the printer shows who made each one.",
        )
        KbLine("In VR", "This app's VR boards, through OpenKneeboard. They are live and follow the jet, and a bound button turns the pages.")
        KbLine("On a tablet beside you", "This app's own pages. Nothing to generate and nothing to go stale.")
        if (!wdp) KbLine("A PDF to print", "UOAF's HTML Briefing tool (a separate download), below. It reads the campaign save and your cartridge, not the printed briefing.")
        Spacer(Modifier.height(8.dp))
        Text(
            "Order matters. Everything below takes a snapshot, so the weather comes first and the kneeboards last. " +
                "Weather of your own: make it on Plan › Weather maker, then in BMS pick it (Weather → Map Model) and save it " +
                "(SAVE WTH in a TE, the campaign save in a campaign) before anything else reads it. " +
                (if (wdp) "In BMS pick your flight, SAVE the DTC and the mission, and PRINT; in the Planner " +
                    "Open mission…, plan and Save to DTC; LOAD in BMS's DTC window; Populate from Planner, Upd " +
                    "Kneeboard, then TAKEOFF in BMS. Weather " +
                    "changed after that? Save it in BMS, Open mission… the same flight again, then Upd Kneeboard and " +
                    "Populate from Planner."
                else "Plan and SAVE the DTC in BMS, press PRINT (the briefing pages are made then), " +
                    "export in HTML Briefing if you use it, " +
                    "then TAKEOFF. Weather changed after PRINT? Save it in BMS and PRINT again.") +
                " BMS reads the pages as you enter the cockpit: anything printed while you are in the cockpit shows the next time you enter.",
            color = Hud.TextDim, fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Leave HTML Briefings unticked in BMS. The HTML Briefing tool does not need it, and turning it on costs " +
                "you the text briefing that " + (if (wdp) "this app reads." else "this app reads."),
            color = Hud.TextFaint, fontSize = 11.5.sp,
        )
    }
}

@Composable
private fun KbLine(what: String, how: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(what, Modifier.width(150.dp), color = Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(how, color = Hud.TextDim, fontSize = 12.sp)
    }
}
