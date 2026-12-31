package com.bmscompanion.desktop.ui.command.inspectors

import androidx.compose.foundation.lazy.itemsIndexed
import com.bmscompanion.app.ui.components.rowBand
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.ui.screens.editor.Rule
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.bridge.CampaignArchive
import com.bmscompanion.desktop.bridge.command.CampaignDbFiles
import com.bmscompanion.desktop.bridge.command.MissionDataFields
import com.bmscompanion.desktop.bridge.command.TeamOps
import com.bmscompanion.desktop.ui.command.CMD_BAR
import com.bmscompanion.desktop.ui.command.CmdContext
import com.bmscompanion.desktop.ui.command.CmdHBar
import com.bmscompanion.desktop.ui.command.CmdVBar
import com.bmscompanion.desktop.ui.command.DeskButton
import com.bmscompanion.desktop.ui.command.MiniChip
import com.bmscompanion.desktop.ui.command.Strip
import com.bmscompanion.desktop.ui.command.Tip
import com.bmscompanion.desktop.ui.command.VRule
import com.bmscompanion.desktop.ui.command.shiftWheel
import com.bmscompanion.desktop.ui.command.teamInk
import com.bmscompanion.desktop.ui.command.teamLead

/**
 * The Files page's readable view of a `MissionData_*.xml`: one team at a time (Default stands for every team without a
 * block of its own), a mission type a row, one group of its values across ([MissionDataFields]), edited in place; what
 * differs from Default is amber. **One mission** shows every value of the chosen mission instead.
 */
internal object MissionDataView {
    private const val DEFAULT = CampaignDbFiles.DEFAULT_TEAM

    /** The team shown ("-1": Default) and the group across; kept while the section is open. */
    internal var team by mutableStateOf(DEFAULT)
    internal var group by mutableStateOf(MissionDataFields.Group.FLIGHT)

    /** Every value of the mission chosen instead of the table. */
    internal var one by mutableStateOf(false)
    private var lastMission = 0

    /** One mission as the table shows it: its row, Default's row of the same mission, the mission's number. */
    private class Line(val row: FilesPage.PRow, val default: CampaignDbFiles.Row?, val mission: Int)

    private fun teamName(ctx: CmdContext, t: String): String =
        if (t == DEFAULT) "Default" else t.toIntOrNull()?.let { n -> if (n in ctx.core.teams.indices) ctx.core.teamName(n) else "Team $n" } ?: "Team $t"

    /** The teams of the open file, and any the file has a block for. */
    private fun teams(ctx: CmdContext, s: FilesPage.Session): List<String> {
        val inFile = s.rows.map { it.row.cells.first() }.toSet()
        return listOf(DEFAULT) + (0..7).filter { n -> "$n" in inFile || ctx.world.teams.any { it.n == n && it.inUse } }.map { "$it" }
    }

    /** The missions of the team shown; a team without a block shows Default's (read only). Unused types are left out. */
    private fun lines(s: FilesPage.Session): List<Line> {
        val ti = s.table.col("MisType")
        val rows = s.rows.map { it.row }
        val def = CampaignDbFiles.teamRows(rows, DEFAULT).associateBy { it.cells.getOrElse(1) { "" } }
        val shown = if (rows.any { it.cells.first() == team }) team else DEFAULT
        return s.rows.filter { it.row.cells.first() == shown }.mapNotNull { r ->
            val m = r.row.cells.getOrElse(ti) { "" }.trim().toIntOrNull() ?: return@mapNotNull null
            if (m !in 1 until TeamOps.MISSION_WORDS.size) null else Line(r, def[r.row.cells.getOrElse(1) { "" }].takeIf { shown != DEFAULT }, m)
        }
    }

    private fun missionName(ctx: CmdContext, m: Int) = ctx.core.string(CampaignArchive.MISSION_STRINGS + m)?.trim()?.ifEmpty { null } ?: "Mission $m"

    @Composable
    fun Table(ctx: CmdContext, s: FilesPage.Session) {
        val all = teams(ctx, s)
        if (team !in all) team = DEFAULT
        val own = s.rows.any { it.row.cells.first() == team }
        Strip {
            Text("Team", color = Hud.TextFaint, fontSize = 11.sp)
            all.forEach { t ->
                val n = t.toInt()
                val has = s.rows.any { it.row.cells.first() == t }
                MiniChip(teamName(ctx, t) + if (n >= 0 && has) " •" else "", team == t, ctx.core.teams.getOrNull(n)?.let { teamInk(it.team.teamColor) }, lead = if (n in ctx.core.teams.indices) ctx.core.teamLead(n) else null) { team = t }
            }
            if (team != DEFAULT) {
                VRule()
                if (!own) DeskButton("Copy Default to ${teamName(ctx, team)}", strong = true, tip = "Gives the team its own values, to begin with Default's: change them without touching the other teams") {
                    s.replaceRows(CampaignDbFiles.copyDefaultTo(s.rows.map { it.row }, team))
                } else DeskButton("Remove ${teamName(ctx, team)}'s own values", danger = true, tip = "The team uses Default again (Undo brings its values back)") {
                    s.replaceRows(s.rows.map { it.row }.filter { it.cells.first() != team })
                }
            }
        }
        EdNote(
            when {
                team == DEFAULT -> "Default counts for every team without values of its own (• marks a team that has them)."
                own -> "${teamName(ctx, team)} has its own values; amber differs from Default."
                else -> "${teamName(ctx, team)} has no values of its own: Falcon BMS uses Default's, shown below."
            },
            if (own) Hud.TextFaint else Hud.TextDim,
        )
        Rule(0.2f)
        val shown = lines(s)
        Strip {
            MissionDataFields.Group.entries.forEach { g -> MiniChip(g.label, !one && group == g) { group = g; one = false } }
            VRule()
            Tip("Every value of the mission chosen in the table") { MiniChip("One mission", one) { one = true } }
        }
        Rule(0.4f)
        if (one) { One(ctx, s, shown, own); return }
        val fields = MissionDataFields.of(group)
        val hs = rememberScrollState()
        val list = rememberLazyListState()
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val nameWidth = if (maxWidth < 600.dp) 180.dp else 214.dp
        Column(Modifier.fillMaxSize().shiftWheel(hs)) {
            Row(Modifier.fillMaxWidth().height(34.dp).background(Hud.Surface.copy(alpha = 0.7f)).padding(end = CMD_BAR), verticalAlignment = Alignment.CenterVertically) {
                Head("Mission", "", nameWidth, TextAlign.Start)
                Row(Modifier.weight(1f).horizontalScroll(hs), verticalAlignment = Alignment.CenterVertically) {
                    fields.forEach { f -> Tip(f.tip) { Head(f.label, f.unit, width(f), align(f)) } }
                }
            }
            Rule(0.5f)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(Modifier.fillMaxSize().padding(end = CMD_BAR), state = list) {
                    itemsIndexed(shown, key = { _, it -> it.row.uid }) { row, l ->
                        val on = s.picked == l.row.uid
                        val differs = l.default != null && l.row.row.cells.drop(2) != l.default.cells.drop(2)
                        Row(
                            Modifier.fillMaxWidth().height(27.dp).then(if (on) Modifier.background(Hud.Amber.copy(alpha = 0.10f)) else Modifier.rowBand(row)).clickable { s.picked = l.row.uid },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(Modifier.width(nameWidth).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(missionName(ctx, l.mission), color = if (differs) Hud.Amber else Hud.Text, fontSize = 11.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(TeamOps.MISSION_WORDS[l.mission], color = Hud.TextFaint, fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (own && differs) BackToDefault(s, l)
                            }
                            Row(Modifier.weight(1f).horizontalScroll(hs), verticalAlignment = Alignment.CenterVertically) {
                                fields.forEach { f -> Box(Modifier.width(width(f)).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) { Value(s, l, f, own) } }
                            }
                        }
                    }
                }
                CmdVBar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
            CmdHBar(hs, Modifier.fillMaxWidth().padding(start = nameWidth, end = CMD_BAR))
        }
        }
    }

    @Composable
    private fun Head(text: String, unit: String, width: Dp, align: TextAlign) = Column(Modifier.width(width).padding(horizontal = 6.dp)) {
        Text(if (unit.isEmpty()) text else "$text ($unit)", Modifier.fillMaxWidth(), color = Hud.Label, fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = align)
    }

    private fun tick(f: MissionDataFields.Field) = f.flag != 0L
    private fun align(f: MissionDataFields.Field) = when { tick(f) -> TextAlign.Center; f.options != null -> TextAlign.Start; else -> TextAlign.End }
    private fun width(f: MissionDataFields.Field): Dp = when { tick(f) -> 74.dp; f.options != null -> 128.dp; else -> 84.dp }

    @Composable
    private fun BackToDefault(s: FilesPage.Session, l: Line) {
        val d = l.default ?: return
        Tip("Default's values for this mission again") {
            Text("Back to Default", color = Hud.Amber, fontSize = 10.5.sp, maxLines = 1, modifier = Modifier.clickable {
                s.replaceRows(s.rows.map { if (it.uid == l.row.uid) CampaignDbFiles.Row(it.row.key, it.row.cells.take(2) + d.cells.drop(2)) else it.row })
            }.padding(start = 6.dp, top = 4.dp, bottom = 4.dp))
        }
    }

    /** The value of [f] in [l], edited in place: a tick, a menu or a number; amber where it differs from Default. */
    @Composable
    private fun Value(s: FilesPage.Session, l: Line, f: MissionDataFields.Field, enabled: Boolean, wide: Boolean = false) {
        val c = s.table.col(f.tag)
        val cell = l.row.row.cells.getOrElse(c) { "" }
        val v = f.shown(cell)
        if (c < 0 || v == null) { Text("—", color = Hud.TextFaint, fontSize = 12.sp); return }
        val was = l.default?.let { f.shown(it.cells.getOrElse(c) { "" }) }
        val ink = if (was != null && was != v) Hud.Amber else null
        fun set(nv: Int) = s.set(l.row.uid, c, f.put(cell, nv))
        val body: @Composable () -> Unit = {
            when {
                tick(f) -> Text(
                    if (wide) words(f, v) else if (v != 0) "✓" else "·", color = if (v == 0) (ink ?: Hud.TextFaint) else ink ?: Hud.Text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                    modifier = (if (wide) Modifier.width(40.dp) else Modifier.fillMaxWidth()).clickable(enabled = enabled) { set(1 - v) }.padding(horizontal = if (wide) 5.dp else 0.dp, vertical = 3.dp),
                )
                f.options != null -> EdMenu(v, f.options, enabled, ink = { x -> ink.takeIf { x == v } }) { set(it) }
                else -> EdField("$v", enabled, mono = true, width = 72.dp, align = TextAlign.End, ink = ink) { t ->
                    val n = t.trim().replace(",", "").toIntOrNull()
                    if (n == null || n !in f.range) com.bmscompanion.desktop.ui.command.CommandSession.status = "${f.label} goes from ${f.range.first} to ${f.range.last}${if (f.unit.isEmpty()) "" else " ${f.unit}"}." else set(n)
                }
            }
        }
        if (ink != null) Tip("Default: ${words(f, was!!)}") { body() } else body()
    }

    private fun words(f: MissionDataFields.Field, v: Int): String = when {
        tick(f) -> if (v != 0) "yes" else "no"
        f.options != null -> f.options.firstOrNull { it.first == v }?.second ?: "$v"
        else -> "$v" + if (f.unit.isEmpty()) "" else " ${f.unit}"
    }

    /** Every value of one mission, by group, as many columns of groups as fit. */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun One(ctx: CmdContext, s: FilesPage.Session, shown: List<Line>, own: Boolean) {
        // (another team's rows are other rows: the same mission is kept)
        val l = shown.firstOrNull { it.row.uid == s.picked } ?: shown.firstOrNull { it.mission == lastMission } ?: shown.firstOrNull() ?: return
        lastMission = l.mission
        val scroll = rememberScrollState()
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(end = CMD_BAR).verticalScroll(scroll).padding(bottom = 8.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    EdMenu(l.mission, shown.map { it.mission to missionName(ctx, it.mission) }, true) { m -> shown.firstOrNull { it.mission == m }?.let { s.picked = it.row.uid } }
                    Text("  " + TeamOps.MISSION_WORDS[l.mission].replaceFirstChar { it.uppercase() }, color = Hud.TextDim, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (own && l.default != null && l.row.row.cells.drop(2) != l.default.cells.drop(2)) BackToDefault(s, l)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (g in MissionDataFields.Group.entries) EdColumn(330.dp) {
                        EdHeading(g.label)
                        for (f in MissionDataFields.of(g)) EdRow(f.label, f.tip, labelWidth = 128.dp) {
                            Value(s, l, f, own, wide = true)
                            if (f.unit.isNotEmpty()) Text("  ${f.unit}", color = Hud.TextFaint, fontSize = 11.sp)
                        }
                    }
                }
                EdHeading("Not used")
                EdNote("Falcon BMS 4.38.2 loads these and never reads them: " + MissionDataFields.UNUSED.joinToString { t -> "$t ${l.row.row.cells.getOrElse(s.table.col(t)) { "—" }}" } + ".")
            }
            CmdVBar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}
