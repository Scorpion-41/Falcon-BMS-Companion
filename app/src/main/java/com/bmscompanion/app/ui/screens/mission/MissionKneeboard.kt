package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudRound
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.ui.components.KeyButton
import com.bmscompanion.app.ui.components.KeyOutlinedButton
import com.bmscompanion.app.ui.components.Tag
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.screens.KNEEBOARD_SCHEME
import com.bmscompanion.app.ui.screens.chartRoute
import com.bmscompanion.app.ui.theme.Hud
import kotlinx.coroutines.launch

/**
 * The kneeboard UOAF's html_brief exported on the BMS PC, read here as a chart.
 *
 * That tool turns a printed BMS briefing into kneeboard pages — package and weather, roster and loadout, the flight
 * plan, targets, the map, the airfield and comms — and puts them in the cockpit. The same pages are worth having on
 * the tablet, so the PC renders whatever it last exported and this shows them: page cards that open in the **chart
 * viewer**, with its zoom buttons, its arrows, its swipe and Esc to close, because a kneeboard page is a chart in
 * every way that matters. Nothing here writes to that tool's folder.
 *
 * This is also where html_brief is started from: it has no headless export, so the button puts its window up on the
 * BMS PC for the pilot to export in. When BMS has printed a newer briefing than the export, the card says so rather
 * than quietly showing last flight's pages. When nobody has told BMS Companion where the tool is, the card says what
 * it is and what setting it up would buy, instead of vanishing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HtmlBriefPages(nav: NavHostController) {
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val kb = info?.kneeboard
    if (link !is com.bmscompanion.app.data.mission.LinkState.Online || kb == null) {
        Text("Connect this device to BMS Companion on the BMS PC to see the HTML Briefing pages.", color = Hud.TextDim, fontSize = 13.sp)
        return
    }
    if (!kb.configured) {
        Text(
            "UOAF's HTML Briefing tool is not set up: its exported pages show here once it is (see HTML Briefing under " +
                "Making the kneeboards, below). If you do not use it, nothing here needs your attention.",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
        )
        return
    }
    if (!kb.available) {
        Text(kb.message ?: "Nothing exported yet.", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
        return
    }
    if (kb.stale) Box(Modifier.padding(bottom = 8.dp)) { Tag("briefing is newer", Hud.Caution) }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(kb.pages) { i ->
            Column(
                Modifier.width(142.dp).clip(hudRound(10)).background(Hud.Surface2)
                    .clickable { nav.go(chartRoute("$KNEEBOARD_SCHEME:1", "HTML Briefing kneeboard", kb.pages, i + 1)) },
            ) {
                Box(Modifier.fillMaxWidth().height(160.dp).background(Color.White)) {
                    KneeboardThumb(i, kb.exported)
                }
                Text("Page ${i + 1}", Modifier.padding(8.dp), fontSize = 12.sp)
            }
        }
    }
    Text(
        if (kb.stale) "The briefing has been printed since these were exported" +
            (if (kb.runSuspended || info.wdpMode) "." else ": export again in HTML Briefing to bring them up to date (RUN HTML BRIEFING, below).")
        else "Tap a page to open it. html_brief exported these for this mission: its document pages, which its export " +
            "also puts on the cockpit kneeboard (In the cockpit shows which pages hold them now).",
        style = MaterialTheme.typography.bodySmall,
        color = if (kb.stale) Hud.Caution else Hud.TextFaint,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/**
 * The making half of html_brief, under **Making the kneeboards** (1.4.1): what the tool is when it is not set up, and
 * **Run HTML Briefing** (greyed in WDP mode); its pages are viewed in the section above ([HtmlBriefPages]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HtmlBriefRun(onOpenTab: ((MissionTab) -> Unit)? = null) {
    val info by MissionLink.info.collectAsState()
    val kb = info?.kneeboard
    var note by remember { mutableStateOf<String?>(null) }
    if (kb == null) return
    // WDP mode (1.3.8): its export writes cockpit pages 1-3 over the Planner's, so the run button is greyed out (the PC
    // refuses it too, KneeboardInfo.runSuspended); the pages it already exported are still shown
    val paused = kb.runSuspended || info.wdpMode

    // Not set up. A pilot who has never heard of html_brief cannot be expected to guess that one folder in the
    // settings is all that stands between them and these pages, so the section says it.
    if (!kb.configured) {
        Text(
            "These are the kneeboard pages exported by UOAF's HTML Briefing tool (a separate download; BMS Companion " +
                "looks for it in Tools\\html_brief_win). You run it yourself and it exports PDFs of its own — if you do " +
                "not use it, nothing in this section needs your attention. Point BMS Companion at its folder and its " +
                "pages appear here, on every device, and as a board in VR.",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
        )
        Text(
            "On the BMS PC: Settings → Falcon BMS settings → HTML Briefing folder.",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint,
            modifier = Modifier.padding(top = 6.dp),
        )
        return
    }
    Text(
        when {
            !kb.available -> kb.message ?: "Nothing exported yet."
            kb.stale -> "The briefing has been printed since its last export" + if (paused) "." else ": export again to bring its pages up to date."
            else -> "Its last export is up to date with the printed briefing; its pages are in the section above."
        } + " html_brief has no headless export: the button puts its window up on the BMS PC for you to export in.",
        style = MaterialTheme.typography.bodySmall, color = if (kb.stale) Hud.Caution else Hud.TextDim,
    )
    RunExporter(!kb.available || kb.stale, paused, onOpenTab) { note = it }
    note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Hud.Green) }
}

/**
 * The button that puts the HTML Briefing window up on the BMS PC.
 *
 * It belongs here rather than in the settings because this is where its pages are read: exporting is part of preparing
 * a briefing, not part of setting the program up. It is only a shortcut — html_brief has no headless export, so the
 * pilot still presses its own buttons.
 *
 * **In WDP mode** ([paused]) it is greyed out with its reason ([MissionMode.HTML_BRIEF_SUSPENDED]) and **Open the
 * Planner** beside it: its export writes cockpit pages 1-3, which would overwrite the Planner's Upd Kneeboard pages.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunExporter(urgent: Boolean, paused: Boolean, onOpenTab: ((MissionTab) -> Unit)?, onNote: (String?) -> Unit) {
    val scope = rememberCoroutineScope()
    if (paused) {
        Box(Modifier.padding(top = 8.dp)) {
            WdpPausedBox("RUN HTML BRIEFING", MissionMode.HTML_BRIEF_SUSPENDED) {
                if (onOpenTab != null) OpenPlannerButton(onOpenTab)
            }
        }
        return
    }
    Box(Modifier.padding(top = 8.dp)) {
        val run = { scope.launch { onNote(MissionLink.openKneeboardExporter()) }; Unit }
        if (urgent) KeyButton(onClick = run) { Text("RUN HTML BRIEFING") }
        else KeyOutlinedButton(onClick = run) { Text("RUN HTML BRIEFING") }
    }
}

/** A page at card size. A plain picture, so the tap belongs to the card and opens it — a zoomable one ate it. */
@Composable
private fun KneeboardThumb(index: Int, exported: Long) {
    val bmp by produceState<Bitmap?>(null, index, exported) {
        value = MissionLink.fetchBytes(kneeboardPagePath(index, 420))?.let { Repo.decodeBitmap(it) }
    }
    val b = bmp
    if (b != null) {
        Image(b.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit)
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Hud.Amber, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        }
    }
}

/** Where a page comes from. The PC renders it; every device simply shows the picture. */
fun kneeboardPagePath(index: Int, max: Int) = "/api/kneeboard/page?i=$index&max=$max"
