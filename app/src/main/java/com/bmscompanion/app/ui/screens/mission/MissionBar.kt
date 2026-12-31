package com.bmscompanion.app.ui.screens.mission

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.MissionMode
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.Lamp
import com.bmscompanion.app.ui.screens.wdp.PlannerPopulate
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import java.util.Locale

/**
 * The Mission bar (the overhaul, pilot review 2.4): the one strip above every Mission page, in place of the status line,
 * the source bar and the page strip that stood there up to 1.4.5.
 *
 * One row of 44 dp where the pane is wide enough: the group's name, a hairline, the page keys as legends (no icons; the
 * page shown has its legend lit and a 2 dp brass bar on the rule), then on the right two lamps with a word each — BMS
 * (OFF / 2D / 3D) and the link —, the source (Plan: the SOURCE switch and the source line; Brief and Fly: the tag BMS or
 * PLANNER, with the whole source line under the mouse), the zulu clock while in 3D, and the search key. Narrower, two rows
 * (group and the right-hand cluster, then the page keys sharing the width), and Plan a third for the switch.
 *
 * The tag opens Plan only in Brief (a stray tap in flight must not take the pilot to the planning pages); in Fly it
 * informs only. The source switch is Plan's alone. [badge] is the link's word when it is up ("THIS PC" on the PC window
 * reading BMS itself); [extraKeys] go at the very end (the PC window's pin).
 */
@Composable
fun MissionBar(
    tab: MissionTab,
    onTab: (MissionTab) -> Unit,
    badge: String?,
    idleText: String,
    onSetup: () -> Unit,
    extraKeys: @Composable RowScope.() -> Unit = {},
) {
    val state by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    val g = MissionGroup.of(tab)
    val online = state is LinkState.Online && info != null
    val plan = g == MissionGroup.PLAN
    val rule = Hud.Outline
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth
        val oneRow = width >= 760.dp
        val phone = width < 600.dp
        Column(Modifier.fillMaxWidth()) {
            if (oneRow) {
                Row(
                    Modifier.fillMaxWidth().height(barHeight()).drawBehind { hairline(rule) }.padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GroupName(g)
                    VRule()
                    Row(Modifier.weight(1f).fillMaxHeight().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        g.tabs.forEach { t -> BarKey(t, t == tab, phone = false, onClick = { onTab(t) }) }
                    }
                    if (plan && online) {
                        Text(
                            sourceLine(info) + installSuffix(info), Modifier.widthIn(max = 300.dp).padding(horizontal = 10.dp),
                            color = sourceInk(), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        SourceSwitch(info?.mission, enabled = true)
                        Spacer(Modifier.width(12.dp))
                    }
                    StatusCluster(g, state, badge, idleText, onSetup, showTag = !plan)
                    extraKeys()
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(barHeight()).padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GroupName(g)
                    Spacer(Modifier.weight(1f))
                    StatusCluster(g, state, badge, idleText, onSetup, showTag = !plan)
                    extraKeys()
                }
                // the page keys share the width; a key never narrower than its legend (it scrolls then)
                Row(
                    Modifier.fillMaxWidth().height(barHeight()).drawBehind { hairline(rule) }.horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val share = (width - 12.dp) / g.tabs.size.coerceAtLeast(1)
                    g.tabs.forEach { t -> BarKey(t, t == tab, phone = phone, onClick = { onTab(t) }, minWidth = share) }
                }
                if (plan && online) Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourceSwitch(info?.mission, enabled = true)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        sourceLine(info) + installSuffix(info), Modifier.weight(1f),
                        color = sourceInk(), fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            BarNotes(state, plan)
        }
    }
}

private fun barHeight() = if (Platform.touchFirst) 48.dp else 44.dp

private fun androidx.compose.ui.graphics.drawscope.DrawScope.hairline(c: androidx.compose.ui.graphics.Color) {
    val h = 1.dp.toPx()
    drawRect(c, topLeft = Offset(0f, size.height - h), size = size.copy(height = h))
}

/** The source line's ink: caution only while Planner mode waits for its first Populate (something to do). */
@Composable
private fun sourceInk() = MissionLink.info.collectAsState().value?.mission?.let { if (it.wdp && it.populated == null) Hud.Caution else null } ?: Hud.TextDim

@Composable
private fun GroupName(g: MissionGroup) {
    Text(
        g.label.uppercase(Locale.US), style = LocalExtra.current.legend.copy(fontSize = 18.sp), color = Hud.Text,
        maxLines = 1, softWrap = false,
    )
}

@Composable
private fun VRule() {
    Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(20.dp).background(Hud.OutlineStrong))
}

/** A page key of the bar: the legend alone, lit with a brass bar on the rule when shown; the greyed Planner faint, with a lock. */
@Composable
private fun BarKey(t: MissionTab, selected: Boolean, phone: Boolean, onClick: () -> Unit, minWidth: androidx.compose.ui.unit.Dp = 0.dp) {
    val info by MissionLink.info.collectAsState()
    val locked = t == MissionTab.PLANNER && !info.wdpMode
    val ink = when {
        locked -> Hud.TextFaint
        selected -> Hud.Text
        else -> Hud.TextDim
    }
    val bar = Hud.Amber
    Row(
        Modifier.widthIn(min = minWidth).fillMaxHeight()
            .then(if (selected) Modifier.drawBehind {
                val h = 2.dp.toPx()
                val inset = 6.dp.toPx()
                drawRect(bar, topLeft = Offset(inset, size.height - h), size = size.copy(width = size.width - 2 * inset, height = h))
            } else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = if (phone) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (locked) {
            Icon(Icons.Default.Lock, null, tint = ink, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            (if (phone) t.short else t.label).uppercase(Locale.US), style = LocalExtra.current.legend, color = ink,
            maxLines = 1, softWrap = false,
        )
    }
}

/** The right-hand cluster: BMS lamp, link lamp, the source tag (Brief, Fly), the zulu clock in 3D, the search key. */
@Composable
private fun StatusCluster(g: MissionGroup, state: LinkState, badge: String?, idleText: String, onSetup: () -> Unit, showTag: Boolean) {
    val info by MissionLink.info.collectAsState()
    val online = state is LinkState.Online && info != null
    Row(verticalAlignment = Alignment.CenterVertically) {
        // BMS: OFF (unlit), 2D or 3D, with the theater under the mouse
        if (online) {
            val b = info?.bms
            val (lit, word) = when {
                b == null || !b.running -> false to "OFF"
                b.flying -> true to "3D"
                else -> true to "2D"
            }
            val theater = com.bmscompanion.app.data.TheaterLabels.ui(b?.theater)
            Tipped(
                "Falcon BMS " + when (word) { "OFF" -> "is not running"; "3D" -> "is in 3D"; else -> "is in its 2D screens" } +
                    (theater?.let { " · $it" } ?: ""),
            ) { LampWord(Hud.Green, lit, "BMS $word") }
            Spacer(Modifier.width(4.dp))
        }
        // the link to the PC; a press opens Setup → Connection
        val (ink, lit, word, tip) = when (state) {
            LinkState.Idle -> LinkLook(Hud.TextFaint, false, "NOT LINKED", idleText)
            LinkState.Connecting -> LinkLook(Hud.TextDim, true, "LINK…", "Connecting to " + (MissionLink.host ?: "the PC") + "…")
            is LinkState.Online -> LinkLook(Hud.Green, true, badge ?: "LINK", "Linked to BMS Companion on " + (if (badge == "THIS PC") "this PC" else state.host))
            is LinkState.Offline -> LinkLook(Hud.Red, true, "NO LINK", state.reason)
        }
        Tipped(tip, Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onSetup)) { LampWord(ink, lit, word) }
        if (showTag && online) {
            Spacer(Modifier.width(4.dp))
            SourceTag(withPlanKey = g == MissionGroup.BRIEF)
        }
        ZuluClock(state)
        // a lookup from any Mission page (pilot review #15): the Search screen, the reference and the handbook
        com.bmscompanion.app.ui.theme.Steady { Box(
            Modifier.size(if (Platform.touchFirst) 48.dp else 40.dp).clip(RoundedCornerShape(3.dp))
                .clickable { MissionNav.openRoute?.invoke(Routes.search()) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Search, "Search", tint = Hud.TextDim, modifier = Modifier.size(20.dp)) } }
    }
}

private data class LinkLook(val ink: androidx.compose.ui.graphics.Color, val lit: Boolean, val word: String, val tip: String)

@Composable
private fun LampWord(ink: androidx.compose.ui.graphics.Color, lit: Boolean, word: String) {
    Row(Modifier.height(36.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Lamp(ink, on = lit)
        Spacer(Modifier.width(6.dp))
        Text(
            word, style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = if (lit) Hud.Text else Hud.TextDim,
            maxLines = 1, softWrap = false,
        )
    }
}

/**
 * BMS or PLANNER in a hairline frame; the source line (and the install, with two or more) under the mouse.
 * A press — a finger has no hover — pins the same line under the tag on every page until the next tap or for six
 * seconds; in Brief ([withPlanKey]) it also carries an OPEN PLAN key. The tag itself never switches pages, so a stray
 * tap in Fly only shows the line (the independent QA, item a).
 */
@Composable
private fun SourceTag(withPlanKey: Boolean) {
    val info by MissionLink.info.collectAsState()
    val src = info?.mission ?: return
    val shape = RoundedCornerShape(3.dp)
    val line = sourceLine(info) + installSuffix(info)
    var pinned by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pinned) { if (pinned) { kotlinx.coroutines.delay(6000); pinned = false } }
    Box {
        Tipped(if (pinned) null else line, Modifier.clip(shape).clickable { pinned = !pinned }) {
            Box(Modifier.height(36.dp).widthIn(min = 44.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (src.wdp) "PLANNER" else "BMS",
                    Modifier.border(1.dp, Hud.OutlineStrong, shape).padding(horizontal = 6.dp, vertical = 1.dp),
                    style = LocalExtra.current.legend.copy(fontSize = 12.5.sp),
                    color = if (src.wdp && src.populated == null) Hud.Caution else Hud.TextDim,
                    maxLines = 1, softWrap = false,
                )
            }
        }
        // focusable: a tap outside only closes it, and is not handed to the page under it
        if (pinned) Popup(
            popupPositionProvider = BelowAnchor, onDismissRequest = { pinned = false },
            properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        ) {
            Column(
                Modifier.widthIn(max = 420.dp).background(Hud.Surface2, RoundedCornerShape(3.dp))
                    .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)).clickable { pinned = false }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text("SOURCE", style = LocalExtra.current.overline, color = Hud.LabelFaint)
                Spacer(Modifier.height(2.dp))
                Text(line, color = Hud.Text, fontSize = 13.sp, lineHeight = 17.sp)
                if (withPlanKey) {
                    Spacer(Modifier.height(8.dp))
                    com.bmscompanion.app.ui.components.KeyOutlinedButton(
                        onClick = { pinned = false; MissionNav.openGroup(MissionGroup.PLAN, src.wdp) },
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) { Text("OPEN PLAN", maxLines = 1) }
                }
            }
        }
    }
}

/** The zulu clock while the jet is in 3D. Its own scope: the live readings come four times a second. */
@Composable
private fun ZuluClock(state: LinkState) {
    val live by MissionLink.live.collectAsState()
    val l = live
    if (state !is LinkState.Online || l == null || l.timeSec <= 0 || !l.flying) return
    Text(zulu(l.timeSec), Modifier.padding(horizontal = 6.dp), style = LocalExtra.current.monoSmall, color = Hud.Text, maxLines = 1)
}

/** Under the bar, only when there is something to act on: a refused switch or Populate, an armed switch, a lost link. */
@Composable
private fun BarNotes(state: LinkState, plan: Boolean) {
    val info by MissionLink.info.collectAsState()
    val src = info?.mission
    val failed = src?.let { s -> PlannerPopulate.current(s)?.takeIf { !it.ok && s.wdp } }
    val lines = buildList {
        if (state is LinkState.Offline) add(state.reason to Hud.Red)
        if (state is LinkState.Online) {
            ModeSwitching.error?.let { add(it to Hud.Red) }
            if (plan) ModeSwitching.armedLine()?.let { add(it to Hud.Caution) }
            failed?.let { add(PlannerPopulate.resultLine(it) to Hud.Red) }
        }
    }
    lines.forEach { (text, ink) ->
        Text(
            text, Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 3.dp, bottom = 2.dp),
            color = ink, fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * [content] with [tip] shown under it while the mouse rests on it (a finger has no hover: what a tip says is also said
 * where it matters — Setup, the Plan bar's source line).
 */
@Composable
private fun Tipped(tip: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    Box(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent()
                    when (e.type) {
                        PointerEventType.Enter -> shown = true
                        PointerEventType.Exit, PointerEventType.Press -> shown = false
                    }
                }
            }
        },
    ) {
        content()
        if (shown && !tip.isNullOrBlank()) Popup(popupPositionProvider = BelowAnchor) {
            Text(
                tip,
                Modifier.widthIn(max = 420.dp).background(Hud.Surface2, RoundedCornerShape(3.dp))
                    .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                color = Hud.Text, fontSize = 12.sp, lineHeight = 15.sp,
            )
        }
    }
}

/** A tip under its anchor, its right edge kept on the window. */
private object BelowAnchor : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val below = anchorBounds.bottom + 4
        val y = if (below + popupContentSize.height > windowSize.height) (anchorBounds.top - popupContentSize.height - 4).coerceAtLeast(0) else below
        return IntOffset(x, y)
    }
}
