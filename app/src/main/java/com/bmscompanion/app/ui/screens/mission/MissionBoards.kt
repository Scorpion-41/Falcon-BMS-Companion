package com.bmscompanion.app.ui.screens.mission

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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.BoardTable
import com.bmscompanion.app.data.mission.EzRun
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
 * It was three places: a Boards tab for the EZBoards sheets, a VR boards tab for the OpenKneeboard addresses, and a
 * card on Briefing for the HTML Briefing pages — three names for the same job. Here the page opens with what a pilot
 * actually has to do in BMS (print, then save the DTC), says plainly whether the kneeboards came out of it, and keeps
 * the manual button underneath as the fallback it is. The two sections below fold, and remember being folded.
 */
@Composable
fun MissionBoardsPane(env: MissionEnv, onSetup: () -> Unit, onOpenTab: ((MissionTab) -> Unit)? = null) {
    val info by MissionLink.info.collectAsState()
    val mission by MissionLink.mission.collectAsState()
    val board = mission?.board
    val ezInfo = info?.ezBoards
    // the noteboards' mission, for the line under Edit notes (1.4.1)
    androidx.compose.runtime.LaunchedEffect(info?.briefing?.modified, info?.mission?.populated?.at) { com.bmscompanion.app.data.mission.Noteboards.load() }

    // Upd Kneeboard and the Noteboard editor open over this page (1.4.1): the Planner's windows, hosted here too
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Looking at them first (1.4.1): every kneeboard of the mission, as BMS will show it in the cockpit, the HTML
        // Briefing pages and EZBoards' tables — the page opened on the explanation, and the pages were a scroll away
        val tables = board?.tables.orEmpty()
        KneeboardViewSection(env.nav, tables, onSetup = onSetup) { HtmlBriefPages(env.nav) }
        if (tables.none { it.rows.isNotEmpty() } && ezInfo?.configured == true && info?.briefing?.available == true && !info.wdpMode) {
            Text("EZBoards' table preview unavailable (xbrief could not read the briefing).", color = Hud.TextFaint, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        }

        // then making them
        Text("MAKING THE KNEEBOARDS", style = LocalExtra.current.overline, color = Hud.TextFaint, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        EzGenerateCard(onSetup, onOpenTab)
        UpdKneeboardCard()

        // html_brief is somebody else's tool: folded shut for everyone who does not use it, and open ever after for
        // everyone who does. Its pages are read above; here it is set up and started.
        CollapsibleCard(
            "HTML Briefing",
            initiallyOpen = false,
            accent = Hud.Amber,
            rememberKey = "kb_html",
            preview = "UOAF's HTML Briefing tool: start its export from here. Nothing here needs you if you do not use it.",
        ) { HtmlBriefRun(onOpenTab) }

        // The VR board addresses are set up once, so they live on Setup › VR boards (the review, #17; PC only): one line here
        if (vrBoardsPane != null) {
            val boards by produceState<Int?>(null) { value = MissionLink.boards()?.slots?.size }
            com.bmscompanion.app.ui.components.TextLink(
                "VR boards: " + (boards?.let { if (it == 0) "none set up" else "$it set up" } ?: "for OpenKneeboard") + " · Setup › VR boards",
            ) { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.VR) }
        }

        // read once: at the foot, folded
        WhichKneeboard(info.wdpMode)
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
 * with its HTML Briefing and EZBoards tables views.
 */
@Composable
fun CockpitPagesPane(env: MissionEnv, onSetup: () -> Unit) {
    val mission by MissionLink.mission.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp)) {
        KneeboardViewSection(env.nav, mission?.board?.tables.orEmpty(), folding = false, onSetup = onSetup) { HtmlBriefPages(env.nav) }
    }
}

/**
 * What to do in BMS, whether it worked, and the manual way out.
 *
 * The button used to be the whole card, which put the least-used path first: with auto-generate on, printing the
 * briefing is all a pilot ever does, and the button is for the times that went wrong. So the two steps come first, the
 * state of the kneeboards is stated rather than implied, and the button sits under a rule with its own explanation.
 *
 * **In WDP mode** (1.3.8) EZBoards is suspended on the PC: GENERATE NOW is greyed out with the reason, the switch for
 * PRINT shows the pilot's setting as kept but suspended, and beside the greyed button is **Populate from Planner**
 * ([onOpenTab] reaches the Planner when the press needs it). The steps are WDP mode's: the Planner, Save to DTC,
 * Populate, Upd Kneeboard.
 */
@Composable
fun EzGenerateCard(onSetup: () -> Unit, onOpenTab: ((MissionTab) -> Unit)? = null) {
    val info by MissionLink.info.collectAsState()
    val ez by MissionLink.ez.collectAsState()
    val link by MissionLink.state.collectAsState()
    val ezInfo = info?.ezBoards
    val last: EzRun? = listOfNotNull(ez.result, ezInfo?.lastRun).maxByOrNull { it.time }
    val running = ez.running || ezInfo?.running == true
    val printed = info?.briefing?.available == true
    val wdp = info.wdpMode
    // the PC says so (EzStatus.suspended); a PC that knows the modes but not the flag is suspended by WDP mode alone
    val suspended = wdp || ezInfo?.suspended == true

    // (no mode tag: the Mission bar's source tag says which mode this is)
    SectionCard("BMS kneeboards", accent = Hud.Amber) {
        Text(
            if (suspended) "The sheets BMS shows in the cockpit. In WDP mode they come from the Planner's Upd " +
                "Kneeboard, and EZBoards (by Logic) is paused."
            else "The sheets BMS shows in the cockpit, written from your briefing by EZBoards (by Logic).",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
        )

        Spacer(Modifier.height(12.dp))
        if (suspended) {
            // WDP mode: the button that matters first (on a phone the steps would push it off the screen), then the
            // evening in the Planner, where nothing waits on PRINT
            SuspendedState(ezInfo?.autoOnPrint == true)
            Spacer(Modifier.height(12.dp))
            GenerateAndPopulate(onOpenTab, onSetup)
            Spacer(Modifier.height(14.dp))
            androidx.compose.material3.HorizontalDivider(color = Hud.Outline.copy(alpha = 0.5f))
            Spacer(Modifier.height(12.dp))
            HowItWorks(foldedWhenDone = false) {
            Step("1", "Open your flight in the Planner", "Open mission…, then pick your flight and seat. Weather of your own is picked and saved in BMS before this (Weather → Map Model, SAVE WTH or the campaign save). PRINT in BMS is optional.")
            Step("2", "Save to DTC", "In the Planner. Then press LOAD in BMS's DTC window, so the jet has it.")
            Step("3", MissionMode.POPULATE, "Fills the Mission section, on every device, from that flight and your cartridge as saved.")
            Step("4", "Upd Kneeboard", "In the Planner: your DataCard and the pages you choose, on the cockpit kneeboard. Then press TAKEOFF in BMS.")
            }
            return@SectionCard
        }
        KneeboardState(last, running, printed, info?.briefing?.generated, ezInfo?.autoOnPrint == true)

        Spacer(Modifier.height(14.dp))
        // the how-to folds shut by itself once EZBoards has worked (a pilot who saw it work needs the page, not the
        // explanation); a fold the pilot chose is kept (`open_kb_howto`)
        val auto = ezInfo?.autoOnPrint == true
        HowItWorks(foldedWhenDone = last?.ok == true) {
        // Only tell the pilot that PRINT does it by itself when it actually will. The setting lived on the PC and
        // defaults to off, so this page used to promise something that did not happen and gave no reason why.
        // The order is the one docs/KNEEBOARDS.md gives: EZBoards reads the cartridge as well as the briefing, so
        // the DTC is saved before PRINT, and a Planner save (which needs the printed briefing, so comes after it)
        // has to be followed by another run.
        Step(
            "1", "Save the DTC",
            "On the DTC screen press SAVE. That supplies the steerpoints, radio presets, IFF and weapon target names, " +
                "and your position before you are in the aircraft. Do it before PRINT: EZBoards reads it too.",
        )
        Step(
            "2", "Print the briefing",
            (
                if (auto) {
                    "On the briefing screen press PRINT (top right). BMS Companion sees the printed briefing and generates " +
                        "the kneeboards itself."
                } else {
                    "On the briefing screen press PRINT (top right). That is what writes the briefing BMS Companion reads. " +
                        "It will not generate the kneeboards on its own until you switch that on below."
                }
            ) + " Weather of your own is picked and saved in BMS before this: the briefing words the weather loaded when you PRINT.",
        )
        Step(
            "3", "After the cartridge changes, generate again",
            "EZBoards reads the cartridge as it was when it ran, so kneeboards made before a later SAVE of the DTC do " +
                "not show it. Press GENERATE NOW below, then TAKEOFF in BMS.",
        )
        }

        Spacer(Modifier.height(14.dp))
        androidx.compose.material3.HorizontalDivider(color = Hud.Outline.copy(alpha = 0.5f))
        Spacer(Modifier.height(12.dp))
        val enabled = link is LinkState.Online && ezInfo?.configured == true && !running
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(hudRound(12)).background(if (enabled) Hud.Surface3 else Hud.Surface2)
                    .border(1.dp, if (enabled) Hud.Amber.copy(alpha = 0.7f) else Hud.Outline.copy(alpha = 0.6f), hudRound(12))
                    .clickable(enabled = enabled) { MissionLink.generateBoards() }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (running) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = Hud.Amber, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(if (running) "GENERATING…" else "GENERATE NOW", color = if (enabled || running) Hud.Amber else Hud.TextFaint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Use it after the DTC was saved again, or if the kneeboards were not produced on their own — the " +
                        "briefing was printed before BMS Companion was running, or the print went unnoticed.",
                    color = Hud.TextDim, fontSize = 12.sp,
                )
                when {
                    link !is LinkState.Online -> Text("Not connected to the BMS PC", color = Hud.Red, fontSize = 12.sp)
                    ezInfo?.configured != true -> Text("EZBoards folder not set on the PC", color = Hud.Amber, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onSetup))
                    else -> {}
                }
            }
        }

        // The switch that makes step 1 true. It lives on the BMS PC, but this is the page that explains it, and a
        // pilot reading it on a tablet had no way to turn it on from here.
        if (link is LinkState.Online && ezInfo?.configured == true) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(hudRound(10))
                    .clickable { MissionLink.setBoardsOnPrint(!auto) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(width = 38.dp, height = 22.dp).clip(hudRound(11))
                        .background(if (auto) Hud.Surface3 else Hud.Surface2)
                        .border(1.dp, if (auto) Hud.Green.copy(alpha = 0.6f) else Hud.Outline, hudRound(11)),
                    contentAlignment = if (auto) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(Modifier.padding(horizontal = 3.dp).size(16.dp).clip(hudRound(8))
                        .background(if (auto) Hud.Green else Hud.TextFaint))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Generate them the moment you press PRINT", color = Hud.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (auto) "On. Printing the briefing in BMS writes the kneeboards by itself."
                        else "Off. Printing the briefing does nothing here until you turn this on.",
                        color = if (auto) Hud.TextDim else Hud.Amber, fontSize = 12.sp,
                    )
                }
            }
        }

        last?.let { ResultBanner(it) }
    }
}

/**
 * WDP mode: GENERATE NOW greyed out with its reason inside it ([WdpPausedBox], [MissionMode.EZ_SUSPENDED]), **Open the
 * Planner** and **Populate from Planner** beside it, and EZBoards' PRINT switch as the pilot left it, marked suspended rather than changed.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GenerateAndPopulate(onOpenTab: ((MissionTab) -> Unit)?, onSetup: () -> Unit) {
    val info by MissionLink.info.collectAsState()
    val ezInfo = info?.ezBoards
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // greyed out and unpressable, and says why in its own box: the PC refuses it in WDP mode anyway
        WdpPausedBox("GENERATE NOW", MissionMode.EZ_SUSPENDED)
        if (onOpenTab != null) OpenPlannerButton(onOpenTab)
        PopulateButton(onOpenTab ?: { _ -> onSetup() }, showResult = false)
    }
    PlannerPopulate.current(info?.mission)?.let { r ->
        Text(
            PlannerPopulate.resultLine(r), color = if (r.ok) Hud.Green else Hud.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
        )
    }
    if (ezInfo?.configured == true) {
        val auto = ezInfo.autoOnPrint
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 38.dp, height = 22.dp).clip(hudRound(11)).background(Hud.Surface2)
                    .border(1.dp, Hud.Outline.copy(alpha = 0.5f), hudRound(11)),
                contentAlignment = if (auto) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.padding(horizontal = 3.dp).size(16.dp).clip(hudRound(8)).background(Hud.TextFaint.copy(alpha = 0.6f)))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Generate them the moment you press PRINT", color = Hud.TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    (if (auto) "On" else "Off") + " — suspended in WDP mode. Your setting is kept, and applies again in EZBoards mode.",
                    color = Hud.TextFaint, fontSize = 12.sp,
                )
            }
        }
    }
}

/**
 * A button WDP mode greys out — GENERATE NOW (EZBoards writes cockpit page 1) and Run HTML Briefing (its export writes
 * pages 1-3), either of which would overwrite the pages the Planner's Upd Kneeboard made: [label] faint, nothing to
 * press, and [reason] inside the same box in plain words ([MissionMode.EZ_SUSPENDED], [MissionMode.HTML_BRIEF_SUSPENDED]).
 */
@Composable
fun WdpPausedBox(label: String, reason: String) {
    Column(
        Modifier.widthIn(max = 460.dp).heightIn(min = 44.dp).clip(hudRound(12)).background(Hud.Surface2)
            .border(1.dp, Hud.Outline.copy(alpha = 0.5f), hudRound(12))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label, color = Hud.TextFaint.copy(alpha = 0.7f), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(reason, color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/** **Open the Planner** beside a [WdpPausedBox]: the Planner tab, where Upd Kneeboard makes the cockpit boards. */
@Composable
fun OpenPlannerButton(onOpenTab: (MissionTab) -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(hudRound(12)).background(Hud.Surface3)
            .border(1.dp, modeInk(MissionMode.WDP).copy(alpha = 0.6f), hudRound(12))
            .clickable { onOpenTab(MissionTab.PLANNER) }.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(MissionMode.OPEN_PLANNER, color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1) }
}

/** WDP mode's line in place of [KneeboardState]: EZBoards is paused, and where the cockpit's kneeboards come from. */
@Composable
private fun SuspendedState(auto: Boolean) {
    val col = modeInk(MissionMode.WDP)
    Row(
        Modifier.fillMaxWidth().clip(hudRound(12)).background(col.copy(alpha = 0.08f))
            .border(1.dp, col.copy(alpha = 0.4f), hudRound(12)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.PauseCircle, null, tint = col, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("EZBoards is paused in WDP mode", color = col, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                "The cockpit kneeboards come from the Planner's Upd Kneeboard." +
                    if (auto) " Nothing runs when you press PRINT until you switch back to EZBoards mode." else "",
                color = Hud.TextDim, fontSize = 12.sp,
            )
        }
    }
}

/** One line that says whether the kneeboards for this mission exist, and how they came to. */
@Composable
private fun KneeboardState(last: EzRun?, running: Boolean, printed: Boolean, printedAt: String?, auto: Boolean) {
    val done = last != null && last.ok
    val col = when {
        running -> Hud.Cyan
        done -> Hud.Green
        last != null -> Hud.Red
        else -> Hud.Amber
    }
    val title = when {
        running -> "Generating…"
        done -> if (last!!.auto) "Kneeboards generated automatically" else "Kneeboards generated"
        last != null -> "The last run did not finish"
        printed -> "Briefing printed, no kneeboards yet"
        else -> "No briefing printed yet"
    }
    val detail = when {
        running -> "EZBoards is writing them now."
        done -> listOfNotNull(
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(last!!.time)),
            if (last.auto) "as soon as you printed the briefing" else "from the button on this page",
        ).joinToString(" · ")
        last != null -> last.message
        printed -> listOfNotNull(printedAt?.let { "Briefing $it" }, "press PRINT again, or generate them below").joinToString(" · ")
        auto -> "They are generated the moment you press PRINT on the BMS briefing screen."
        else -> "Print the briefing in BMS, then generate them below."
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
 * once [foldedWhenDone] (EZBoards has run successfully) while the pilot never chose; the choice is `open_kb_howto`.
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
        Text("HOW IT WORKS", style = LocalExtra.current.overline, color = Hud.TextDim, modifier = Modifier.weight(1f))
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
private fun ResultBanner(r: EzRun) {
    var open by remember(r.time) { mutableStateOf(!r.ok) }
    val col = if (r.ok) Hud.Green else Hud.Red
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth().clip(hudRound(12)).background(col.copy(alpha = 0.10f)).border(1.dp, col.copy(alpha = 0.45f), hudRound(12)).clickable { open = !open }.padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (r.ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline, null, tint = col, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.message, color = col, fontWeight = FontWeight.SemiBold)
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
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(hudRound(8)).background(Color(0xFF05090C)).padding(8.dp).horizontalScroll(rememberScrollState())) {
                r.log.forEach { Text(it, style = LocalExtra.current.monoSmall.copy(fontSize = 11.sp), color = Hud.TextDim, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** An xbrief table rendered natively: own flight rows highlighted, wide tables scroll sideways on phones. */
@Composable
internal fun BoardTableCard(t: BoardTable) {
    val accent = when {
        t.title.startsWith("Package") -> Hud.Cyan
        t.title.startsWith("Comm") -> Hud.Amber
        t.title.startsWith("Steer") -> Hud.Amber
        t.title.startsWith("Target") -> Hostile
        t.title.startsWith("Weather") -> Hud.Cyan
        else -> Hud.Green
    }
    val cols = maxOf(t.header.size, t.rows.maxOfOrNull { it.cells.size } ?: 0)
    val widths = (0 until cols).map { c ->
        val longest = (listOfNotNull(t.header.getOrNull(c)) + t.rows.mapNotNull { it.cells.getOrNull(c) }).maxOfOrNull { it.length } ?: 4
        (longest * 7.2f + 14).coerceIn(34f, 190f).dp
    }
    SectionCard(t.title.ifBlank { "Board" }, accent = accent) {
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Column {
                if (t.header.isNotEmpty()) Row(Modifier.padding(bottom = 4.dp)) {
                    t.header.forEachIndexed { i, h -> Text(h, Modifier.width(widths[i]), fontSize = 10.sp, color = Hud.TextFaint, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
                t.rows.forEach { r ->
                    val own = r.kind?.startsWith("own") == true
                    Row(
                        Modifier.clip(RoundedCornerShape(4.dp)).background(if (own) Hud.Amber.copy(alpha = 0.10f) else Color.Transparent).padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        r.cells.forEachIndexed { i, cell ->
                            Text(
                                cell, Modifier.width(widths.getOrElse(i) { 60.dp }).padding(end = 4.dp),
                                style = LocalExtra.current.monoSmall.copy(fontSize = 12.sp),
                                color = when { own && i == 0 -> Hud.Amber; i == 0 -> Hud.Text; cell == "--" -> Hud.TextFaint; else -> Hud.Text },
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * Which kneeboard is which, and in what order to make them.
 *
 * Four things around BMS are called a kneeboard and only one of them is the one on your knee in the pit: BMS's own
 * sixteen pages a knee (`KoreaObj/7982-7997.dds`). Three tools write those same files — EZBoards at every PRINT (page 1
 * as it ships), the Planner's Upd Kneeboard (the pages the pilot picks; 1 and 2 unless told otherwise, EZBoards being
 * paused in WDP mode; any half may be a picture of the pilot's own) and the
 * HTML Briefing tool when it exports (its own pages, 1-3 by default) — and whichever wrote a page last is the one in
 * the cockpit. The VR boards and this app's pages are read outside the sim. What also matters is the order, because
 * all three writers take a snapshot of things the Planner and BMS's saved weather can change, and BMS reads the pages
 * only as the pilot enters the cockpit. Weather comes first: a map from the Weather tab reaches a mission only once it
 * is picked under Map Model and saved in BMS; the Planner's Open mission…, Populate and Upd Kneeboard read the weather
 * BMS has saved, and PRINT words the weather loaded at that moment (docs/WEATHER.md).
 *
 * Folded shut, because it is a thing you read once. The long version is docs/KNEEBOARDS.md.
 */
@Composable
private fun WhichKneeboard(wdp: Boolean) {
    CollapsibleCard("Which kneeboard should I use?", initiallyOpen = false, accent = Hud.TextDim, rememberKey = "kb_which") {
        KbLine(
            "In the cockpit, on your knee",
            "BMS's own pages, sixteen a knee. Three tools can write them: EZBoards, below, at every PRINT in EZBoards " +
                "mode (page 1 as it is set up; paused in WDP mode); the Planner's Upd Kneeboard in WDP mode, on the " +
                "pages you choose there (1, 2 and 3 unless you pick others; Browse picture… puts a picture of your own " +
                "on one); and the HTML Briefing tool when it exports " +
                "(pages 1-3; in WDP mode it is not started from here, so it does not overwrite the Planner's pages). " +
                "Whichever wrote a page last is what you see, and Upd Kneeboard shows who made each one.",
        )
        KbLine("In VR", "This app's VR boards, through OpenKneeboard. They are live and follow the jet, and a bound button turns the pages.")
        KbLine("On a tablet beside you", "This app's own pages. Nothing to generate and nothing to go stale.")
        KbLine("A PDF to print", "UOAF's HTML Briefing tool (a separate download), below. It reads the campaign save and your cartridge, not the printed briefing.")
        Spacer(Modifier.height(8.dp))
        Text(
            "Order matters. Everything below takes a snapshot, so the weather comes first and the kneeboards last. " +
                "Weather of your own: make it on the Weather tab, then in BMS pick it (Weather → Map Model) and save it " +
                "(SAVE WTH in a TE, the campaign save in a campaign) before anything else reads it. " +
                (if (wdp) "In WDP mode: in BMS pick your flight, SAVE the DTC and the mission, and PRINT; in the Planner " +
                    "Open mission…, plan and Save to DTC; LOAD in BMS's DTC window; Populate from Planner, Upd " +
                    "Kneeboard, then TAKEOFF in BMS (EZBoards and HTML Briefing stay paused here: both " +
                    "would write over the Planner's pages; the VR boards work as always). Weather " +
                    "changed after that? Save it in BMS, Open mission… the same flight again, then Upd Kneeboard and " +
                    "Populate from Planner."
                else "In EZBoards mode: plan and SAVE the DTC in BMS, press PRINT (EZBoards runs if it is set to), " +
                    "press GENERATE NOW if the DTC was saved again after it, export in HTML Briefing if you use it, " +
                    "then TAKEOFF. Weather changed after PRINT? Save it in BMS and PRINT again (and GENERATE NOW if kneeboards are not made at PRINT).") +
                " BMS reads the pages as you enter the cockpit: anything printed while you are in the cockpit shows the next time you enter.",
            color = Hud.TextDim, fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Leave HTML Briefings unticked in BMS. The HTML Briefing tool does not need it, and turning it on costs " +
                "you the text briefing that EZBoards and this app both read.",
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
