package com.bmscompanion.app.ui.screens.mission

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.BriefDesign
import com.bmscompanion.app.data.mission.BriefingStatus
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.PagesStatus
import com.bmscompanion.app.data.mission.rememberPrefState
import com.bmscompanion.app.ui.components.BmsTopBar
import com.bmscompanion.app.ui.components.KeyButton
import com.bmscompanion.app.ui.components.KeyOutlinedButton
import com.bmscompanion.app.ui.components.Lamp
import com.bmscompanion.app.ui.components.LoadingBox
import com.bmscompanion.app.ui.components.OptionKey
import com.bmscompanion.app.ui.screens.ZoomableBitmap
import com.bmscompanion.app.ui.screens.wdp.plannerProbe
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.hudGround
import com.bmscompanion.app.ui.theme.hudPlate
import com.bmscompanion.app.ui.theme.LocalExtra
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * How the briefing pages look (1.5.1, [BriefDesign]): the five designs as pictures of the pilot's own two pages, light or
 * dark paper, dark paper by itself on night missions, and the page they are written on. The PC draws the pictures
 * (`/api/pages/preview`) with the very drawing that goes onto the kneeboard, from the briefing printed now or, before the
 * first PRINT, from a sample one. Every choice is the PC's, so all devices show the same, and pages already made are made
 * again with it.
 */
@Composable
internal fun BriefPagesLook(pages: PagesStatus, briefing: BriefingStatus?, onPreview: (BriefDesign) -> Unit) {
    val stamp = lookStamp(briefing)
    val dark = pages.darkNow
    // folded, one line says what is chosen; the fold is the pilot's (`open_kb_look`), open until folded
    var chosen by rememberPrefState("open_kb_look") { Repo.getInt("open_kb_look", 1) }
    val open = chosen != 0
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { chosen = if (open) 0 else 1; Repo.putInt("open_kb_look", chosen) }
                .plannerProbe("Kneeboards/LookFold").heightIn(min = if (Platform.touchFirst) 44.dp else 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("LOOK", style = LocalExtra.current.overline, color = Hud.Label)
                if (!open) Text("${pages.look.title} · ${if (dark) "dark" else "light"} paper · kneeboard page ${pages.page}", color = Hud.Text, fontSize = 13.sp)
            }
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Fold the look" else "Show the look", tint = Hud.TextDim, modifier = Modifier.size(20.dp))
        }
        if (open) LookChoices(pages, briefing, dark, stamp, onPreview)
    }
}

@Composable
private fun LookChoices(pages: PagesStatus, briefing: BriefingStatus?, dark: Boolean, stamp: String, onPreview: (BriefDesign) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            if (briefing?.available == true) "Your own two pages in each design. Tap one to use it; pages already made are made again. PREVIEW shows it large."
            else "Shown with a sample briefing until you press PRINT. Tap one to use it; PREVIEW shows it large.",
            color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 10.dp
            val cols = ((maxWidth + gap) / (176.dp + gap)).toInt().coerceIn(2, BriefDesign.entries.size)
            // whole pixels, rounded down: rounded up, the last tile of a row had less room than the others
            val w = with(LocalDensity.current) { ((constraints.maxWidth - gap.roundToPx() * (cols - 1)) / cols).toDp() }.coerceAtMost(250.dp)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                BriefDesign.entries.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { d -> DesignTile(d, d == pages.look, dark, stamp, w, { onPreview(d) }) { MissionLink.setPagesLook(design = d.id) } }
                    }
                }
            }
        }
        Text(pages.look.note, color = Hud.Text, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Paper", Modifier.width(64.dp), color = Hud.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            // light by hand on a night mission means light: the switch below goes off with it
            OptionKey("Light", !dark, Modifier.plannerProbe("Kneeboards/Paper/light")) {
                MissionLink.setPagesLook(dark = false, nightAuto = if (pages.nightAuto && pages.night == true) false else null)
            }
            Spacer(Modifier.width(10.dp))
            OptionKey("Dark", dark, Modifier.plannerProbe("Kneeboards/Paper/dark")) { MissionLink.setPagesLook(dark = true) }
        }
        PagesSwitch(
            pages.nightAuto, "Dark paper by itself on night missions",
            listOfNotNull(
                pages.nightWhy ?: "Day or night is worked out from the briefing's times when you press PRINT.",
                if (pages.night == true && pages.nightAuto) "The pages are on dark paper." else null,
            ).joinToString(" "),
            Hud.TextDim,
        ) { MissionLink.setPagesLook(nightAuto = it) }

        PageNumber(pages.page)
    }
}

/**
 * The page the two are written on. The number is stepped here and sent once it rests (and when the page is left): the PC
 * writes the page it is told, so a number only passed on the way must never reach it.
 */
@Composable
private fun PageNumber(page: Int) {
    // the pilot's number until the PC has taken it: the PC's answer to an earlier press must not undo a later one
    var picked by remember { mutableStateOf<Int?>(null) }
    val n = picked ?: page
    val pcs = rememberUpdatedState(page)
    LaunchedEffect(picked) {
        val p = picked ?: return@LaunchedEffect
        if (p != pcs.value) {
            delay(900)
            MissionLink.setPagesLook(page = p)
            withTimeoutOrNull(6_000) { snapshotFlow { pcs.value }.first { it == p } }
        }
        picked = null
    }
    DisposableEffect(Unit) { onDispose { picked?.let { p -> if (p != pcs.value) MissionLink.setPagesLook(page = p) } } }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Kneeboard page", color = Hud.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "BMS opens the kneeboard on page 1. Moved, whatever is on the new page is replaced, and the old one gets BMS's own picture back where BMS ships one.",
                color = Hud.TextDim, fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Step(Icons.Default.Remove, "Page before", n > 1, "Kneeboards/PageDown") { picked = n - 1 }
        Text("$n", Modifier.width(40.dp), color = Hud.Text, style = LocalExtra.current.mono, textAlign = TextAlign.Center)
        Step(Icons.Default.Add, "Page after", n < 16, "Kneeboards/PageUp") { picked = n + 1 }
    }
}

/** What the pictures are drawn from: they are asked for again when it changes. */
private fun lookStamp(briefing: BriefingStatus?) = "${briefing?.modified}-${briefing?.dtcModified}"

/**
 * A design: its two pages side by side as on the knees, its name under them, a brass frame round the one in use. A tap
 * uses it; its PREVIEW key opens it large ([BriefDesignViewer]) and changes nothing — beside the name where the tile has
 * room for both, else under it.
 */
@Composable
private fun DesignTile(design: BriefDesign, selected: Boolean, dark: Boolean, stamp: String, width: androidx.compose.ui.unit.Dp, onPreview: () -> Unit, onPick: () -> Unit) {
    // (a larger text size makes the words wider, not the tile)
    val beside = width >= 214.dp * LocalDensity.current.fontScale
    Column(
        Modifier.width(width).clip(RoundedCornerShape(3.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) Hud.Amber else Hud.Outline, RoundedCornerShape(3.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onPick)
            .plannerProbe("Kneeboards/Design/${design.id}")
            .padding(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf('L', 'R').forEach { side -> Page(design, side, dark, stamp, 360, Modifier.weight(1f)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) { Lamp(Hud.Amber); Spacer(Modifier.width(6.dp)) }
            Text(design.title, Modifier.weight(1f), color = if (selected) Hud.Text else Hud.TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (beside) PreviewKey(design, Modifier, onPreview)
        }
        if (!beside) PreviewKey(design, Modifier.fillMaxWidth().padding(top = 2.dp), onPreview)
    }
}

@Composable
private fun PreviewKey(design: BriefDesign, modifier: Modifier, onClick: () -> Unit) {
    KeyOutlinedButton(
        onClick = onClick, modifier = modifier.height(if (Platform.touchFirst) 40.dp else 32.dp).plannerProbe("Kneeboards/Preview/${design.id}"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
    ) {
        Icon(Icons.Default.ZoomIn, null, Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text("PREVIEW", fontSize = 12.sp, maxLines = 1, softWrap = false)
    }
}

/**
 * The designs large (`m/briefdesign?d=<id>`, a tile's PREVIEW): the two pages side by side where the screen is wide, one
 * knee at a time where it is upright, zoomed and dragged like every picture ([ZoomableBitmap]). A swipe or ← → goes on to
 * the next page or design; Escape and Back close. Looking changes nothing: **USE THIS DESIGN** does.
 */
@Composable
fun BriefDesignViewer(nav: NavHostController, start: String) {
    val info by MissionLink.info.collectAsState()
    val pages = info?.pages
    var design by remember { mutableStateOf(BriefDesign.of(start)) }
    var knee by remember { mutableStateOf('L') }
    val dark = pages?.darkNow == true
    val stamp = lookStamp(info?.briefing)
    val close = { nav.popBackStack(); Unit }
    val focus = remember { FocusRequester() }
    LaunchedEffect(design, knee) { runCatching { focus.requestFocus() } }
    BoxWithConstraints(Modifier.fillMaxSize().hudGround()) {
        val both = maxWidth >= 600.dp && maxWidth >= maxHeight
        val step = { d: Int ->
            val all = BriefDesign.entries
            if (both) design = all[(design.ordinal + d + all.size) % all.size]
            else {
                val k = (design.ordinal * 2 + (if (knee == 'R') 1 else 0) + d + all.size * 2) % (all.size * 2)
                design = all[k / 2]; knee = if (k % 2 == 1) 'R' else 'L'
            }
        }
        Column(
            Modifier.fillMaxSize().focusRequester(focus).focusable().onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.DirectionLeft, Key.PageUp -> { step(-1); true }
                    Key.DirectionRight, Key.PageDown, Key.Spacebar -> { step(1); true }
                    Key.Escape -> { close(); true }
                    else -> false
                }
            },
        ) {
            BmsTopBar(design.title, if (info?.briefing?.available == true) "Your briefing in this design" else "A sample briefing in this design", onBack = close) {
                IconButton(onClick = close) { Icon(Icons.Default.Close, "Close", tint = Hud.Text) }
            }
            if (!both) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OptionKey("Left knee", knee == 'L', Modifier.plannerProbe("Kneeboards/Viewer/L")) { knee = 'L' }
                OptionKey("Right knee", knee == 'R', Modifier.plannerProbe("Kneeboards/Viewer/R")) { knee = 'R' }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp)) {
                val side = if (both) 'B' else knee
                val path = "/api/pages/preview?design=${design.id}&side=$side&dark=${if (dark) 1 else 0}&w=1024&v=${stamp.hashCode()}"
                var shown by remember(design, side) { mutableStateOf<android.graphics.Bitmap?>(null) }
                var failed by remember(design, side) { mutableStateOf(false) }
                LaunchedEffect(path) {
                    val b = MissionLink.fetchBytes(path, timeoutMs = 30_000)?.let { Repo.decodeBitmap(it) }
                    if (b != null) { shown = b; failed = false } else if (shown == null) failed = true
                }
                val b = shown
                if (b != null) ZoomableBitmap(b, Modifier.fillMaxSize(), background = Color.Transparent, onSwipe = { step(it) })
                else if (failed) Text("The BMS PC did not send the picture.", Modifier.align(Alignment.Center), color = Hud.Caution, fontSize = 13.sp)
                else LoadingBox()
            }
            Column(Modifier.fillMaxWidth().hudPlate().padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(design.note, Modifier.weight(1f).padding(start = 4.dp), color = Hud.Text, fontSize = 13.sp)
                    Spacer(Modifier.width(12.dp))
                    if (pages?.look == design) { Lamp(Hud.Amber); Spacer(Modifier.width(6.dp)); Text("IN USE", color = Hud.Text, style = LocalExtra.current.overline, modifier = Modifier.padding(vertical = 14.dp)) }
                    else KeyButton(
                        onClick = { MissionLink.setPagesLook(design = design.id) }, enabled = pages != null,
                        modifier = Modifier.heightIn(min = 44.dp).plannerProbe("Kneeboards/Viewer/Use"),
                    ) { Text("USE THIS DESIGN", maxLines = 1) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepKey(Icons.Default.ChevronLeft, if (both) "Previous design" else "Previous page") { step(-1) }
                    // where the names do not all fit (a phone), the one on show is scrolled to
                    val names = rememberScrollState()
                    LaunchedEffect(design, names.maxValue) {
                        if (names.maxValue in 1 until Int.MAX_VALUE) names.animateScrollTo(names.maxValue * design.ordinal / (BriefDesign.entries.size - 1))
                    }
                    Row(Modifier.weight(1f).horizontalScroll(names), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BriefDesign.entries.forEach { d -> OptionKey(d.title, d == design, Modifier.plannerProbe("Kneeboards/Viewer/${d.id}")) { design = d } }
                    }
                    StepKey(Icons.Default.ChevronRight, if (both) "Next design" else "Next page") { step(1) }
                }
            }
        }
    }
}

/** One page as the PC draws it; the last one stays while the next is on its way. */
@Composable
private fun Page(design: BriefDesign, side: Char, dark: Boolean, stamp: String, w: Int, modifier: Modifier) {
    val path = "/api/pages/preview?design=${design.id}&side=$side&dark=${if (dark) 1 else 0}&w=$w"
    var img by remember(design, side, w) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(design, side, w) { mutableStateOf(false) }
    LaunchedEffect(path, stamp) {
        val b = MissionLink.fetchBytes("$path&v=${stamp.hashCode()}")?.let { Repo.decodeBitmap(it) }?.asImageBitmap()
        if (b != null) { img = b; failed = false } else if (img == null) failed = true
    }
    Box(modifier.aspectRatio(2f / 3f).background(if (dark) Color(0xFF14181C) else Color.White), contentAlignment = Alignment.Center) {
        val i = img
        when {
            i != null -> Image(i, "${design.title}, ${if (side == 'L') "left" else "right"} knee", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
            failed -> Text("Cannot be shown", color = Color(0xFF7A7A7A), fontSize = 11.sp, textAlign = TextAlign.Center)
            else -> CircularProgressIndicator(Modifier.size(16.dp), color = Hud.Amber, strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun Step(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, probe: String, onClick: () -> Unit) {
    KeyOutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp).plannerProbe(probe), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Icon(icon, label, Modifier.size(18.dp))
    }
}
