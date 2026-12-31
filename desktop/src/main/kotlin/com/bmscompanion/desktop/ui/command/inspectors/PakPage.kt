package com.bmscompanion.desktop.ui.command.inspectors

import com.bmscompanion.app.ui.components.rowBand
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.screens.editor.Rule
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.bridge.command.CampaignDbFiles
import com.bmscompanion.desktop.bridge.command.CmdObjective
import com.bmscompanion.desktop.bridge.command.CommandBackup
import com.bmscompanion.desktop.bridge.command.CommandFiles
import com.bmscompanion.desktop.bridge.command.ObjectiveOps
import com.bmscompanion.desktop.bridge.command.PakFile
import com.bmscompanion.desktop.bridge.command.PakOps
import com.bmscompanion.desktop.ui.command.CmdContext
import com.bmscompanion.desktop.ui.command.CmdGrid
import com.bmscompanion.desktop.ui.command.CmdKind
import com.bmscompanion.desktop.ui.command.CmdRef
import com.bmscompanion.desktop.ui.command.CommandSession
import com.bmscompanion.desktop.ui.command.DeskButton
import com.bmscompanion.desktop.ui.command.GridCol
import com.bmscompanion.desktop.ui.command.MiniChip
import com.bmscompanion.desktop.ui.command.MiniWrap
import com.bmscompanion.desktop.ui.command.PakPicture
import com.bmscompanion.desktop.ui.command.Strip
import com.bmscompanion.desktop.ui.command.Tip
import com.bmscompanion.desktop.ui.command.teamInk
import com.bmscompanion.desktop.ui.command.teamLead
import java.io.File

/**
 * The Campaign page's PAKs: the primaries with who holds them, how many objectives each has and every team's priority;
 * the priorities of the one selected, editable (an undoable edit of the open file's `.pol` part); and the map of the
 * areas, which is the folder's `.pak` file where it is numbered for this campaign and can then be painted — kept on
 * the page until **Save**, under the campaign database files' backup rule.
 */
internal object PakPage {
    /** What is painted of one `.pak` and not saved yet: the bytes read, the strokes before each one, the map now. */
    private class Paint(val file: File, val hash: String, val read: ByteArray, val size: Int) {
        val back = ArrayList<ByteArray>()
        var map by mutableStateOf(PakFile.Map(size, read))
        val changed: Boolean get() = !map.cells.contentEquals(read)
        fun change(cells: ByteArray) { back += map.cells; map = PakFile.Map(size, cells) }
        fun undo() { if (back.isNotEmpty()) map = PakFile.Map(size, back.removeAt(back.size - 1)) }
    }

    /** the painting under way of each `.pak`, by path (another file opened meanwhile loses nothing) */
    private val paints = mutableStateMapOf<String, Paint>()

    private var team by mutableIntStateOf(0)
    private var brush by mutableIntStateOf(1)
    /** painting takes the area off instead of giving it to the PAK selected */
    private var erase by mutableStateOf(false)

    /** Starts painting the open file's `.pak` (a render check calls it too). Null when started, else why not. */
    fun startPaint(ctx: CmdContext, shown: PakOps.Shown): String? {
        val f = shown.file ?: return "This folder has no .pak file to paint."
        val bytes = runCatching { f.readBytes() }.getOrElse { return "${f.name} could not be read: ${CommandFiles.reason(it)}." }
        val n = PakOps.sizeKm(ctx.core) / PakFile.CELL_KM
        if (bytes.size != n * n) return "${f.name} does not hold this theater's map."
        paints[f.path] = Paint(f, CommandFiles.sha256(bytes), bytes, n)
        return null
    }

    private fun selected(ctx: CmdContext, shown: PakOps.Shown): CmdObjective? =
        ctx.selection.primary?.takeIf { it.kind == CmdKind.OBJECTIVE }?.let { ctx.objective(it) }?.let { PakOps.pakOf(ctx.core, it) }?.takeIf { shown.numberOf(it.id) > 0 }

    @Composable
    fun Content(ctx: CmdContext) {
        val core = ctx.core
        val pol = core.pol
        val shown = ctx.doc.paks().shown
        val teams = ctx.world.teams.filter { it.inUse && it.n > 0 }
        val sel = selected(ctx, shown)
        Column(Modifier.fillMaxSize()) {
            Strip {
                Text(
                    if (shown.primaries.isEmpty()) shown.why
                    else "${shown.primaries.size} PAKs (primary areas of knowledge): each is a city of a priority above ${PakOps.limits(core).primary} with every objective that answers to it.",
                    color = Hud.TextDim, fontSize = 11.5.sp, modifier = Modifier.weight(1f),
                )
                if (pol != null && shown.primaries.isNotEmpty()) {
                    val listed = pol.entries.mapTo(HashSet()) { it.id }
                    val missing = shown.primaries.count { it.id !in listed }
                    val extra = listed.size - (shown.primaries.size - missing)
                    if (missing + extra > 0) DeskButton(
                        "Match the file's list", enabled = core.partEditable("pol"),
                        tip = "The file's own list of primaries differs from this campaign's: $extra of its entries are no longer primaries (BMS skips them) and $missing primaries are missing. Those that stay keep their priorities.",
                    ) { ctx.edit(PakOps.matchList(core)) }
                }
            }
            Rule(0.3f)
            if (pol == null) { EdNote("This file has no primary objective part, so there are no priorities to set."); return@Column }
            if (shown.primaries.isEmpty()) return@Column
            val counts = remember(ctx.world) { HashMap<Any, Int>().also { m -> core.objectives.forEach { o -> PakOps.pakOf(core, o)?.let { m.merge(it.id, 1, Int::plus) } } } }
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val mapWidth = if (maxWidth < 1100.dp) 380.dp else 430.dp
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f)) {
                    CmdGrid(
                        rows = shown.primaries.withIndex().toList(),
                        cols = listOf(
                            GridCol<IndexedValue<CmdObjective>>("PAK", 38.dp, numeric = true, sort = { it.index }) { "${it.index + 1}" },
                            GridCol("Primary", 136.dp) { ObjectiveOps.displayName(core, it.value) },
                            GridCol("Held by", 84.dp, ink = { ctx.teamInkOf(core.ownerNow(it.value)) }, lead = { ctx.teamFlag(core.ownerNow(it.value)) }) { core.teamName(core.ownerNow(it.value)) },
                            GridCol("Obj.", 44.dp, numeric = true) { "${counts[it.value.id] ?: 0}" },
                        ) + teams.map { t ->
                            GridCol<IndexedValue<CmdObjective>>(t.name, 47.dp, numeric = true, sort = { PakOps.priorityInForce(core, it.value, t.n) ?: -1 }, ink = { if (PakOps.priorityInForce(core, it.value, t.n) == null) Hud.TextFaint else null }) {
                                PakOps.priorityInForce(core, it.value, t.n)?.toString() ?: "HQ"
                            }
                        } + GridCol("City priority", 78.dp, numeric = true) { "${it.value.priority}" },
                        key = { it.value.id.toString() },
                        selected = { it.value === sel },
                        onClick = { e, _ -> ctx.selection.set(CmdRef(CmdKind.OBJECTIVE, e.value.id.toString())) },
                        modifier = Modifier.weight(1f),
                        frozen = 2,
                        scrollTo = sel?.id?.toString(),
                    )
                    Rule(0.4f)
                    Priorities(ctx, shown, sel)
                }
                Column(Modifier.width(mapWidth).verticalScroll(rememberScrollState()).padding(start = 10.dp, end = 8.dp)) { AreaMap(ctx, shown, sel) }
            }
            }
        }
    }

    private val WHO = listOf(0 to "Headquarters", PakOps.BY_PLAYER to "Set by the player", PakOps.BY_EVENT to "Set by an event")

    /** The selected PAK's priority for every team: who decides it and, where not the headquarters, the figure. */
    @Composable
    private fun Priorities(ctx: CmdContext, shown: PakOps.Shown, sel: CmdObjective?) {
        val core = ctx.core
        if (sel == null) { EdNote("Select a PAK in the table or on the map to set each team's priority for it."); return }
        val can = core.partEditable("pol")
        val e = PakOps.entry(core, sel)
        Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            EdHeading("PAK ${shown.numberOf(sel.id)} · ${ObjectiveOps.displayName(core, sel)}: priorities")
            ctx.world.teams.filter { it.inUse && it.n > 0 }.forEachIndexed { row, t ->
                val by = PakOps.setBy(core, e, t.n)
                val value = PakOps.priorityInForce(core, sel, t.n)
                Row(Modifier.fillMaxWidth().rowBand(row).height(26.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.width(120.dp), verticalAlignment = Alignment.CenterVertically) {
                        core.teamLead(t.n)()
                        Text(t.name, color = Hud.Text, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    EdMenu(by, WHO, can, modifier = Modifier.width(150.dp)) { b -> if (b != by) ctx.edit(PakOps.setPriority(core, listOf(sel), t.n, b, value ?: 50)) }
                    if (value == null) Text("worked out by BMS", color = Hud.TextFaint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    else {
                        PriorityBar(value, can, Modifier.weight(1f)) { ctx.edit(PakOps.setPriority(core, listOf(sel), t.n, by, it)) }
                        Spacer(Modifier.width(8.dp))
                        EdField("$value", can, mono = true, width = 44.dp, align = TextAlign.End) { s ->
                            s.trim().toIntOrNull()?.takeIf { it in 0..100 }?.let { ctx.edit(PakOps.setPriority(core, listOf(sel), t.n, by, it)) } ?: run { CommandSession.status = "A priority is a number from 0 to 100." }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    DeskButton("All PAKs", enabled = can, tip = "Gives every PAK of ${t.name} this setting") { ctx.edit(PakOps.setPriority(core, shown.primaries, t.n, by, value ?: 0)) }
                }
            }
            EdNote("Set by the player: added to the score of every air mission against a target in this PAK; 0 allows no air missions there. Set by an event: what the headquarters works from for its air and ground tasking. Headquarters: BMS ignores any figure in the file and works the priority out itself, so none is shown.")
        }
    }

    @Composable
    private fun AreaMap(ctx: CmdContext, shown: PakOps.Shown, sel: CmdObjective?) {
        val core = ctx.core
        val f = shown.file
        val paint = f?.let { paints[it.path] }
        EdHeading("Areas")
        EdNote(if (paint != null) "${paint.file.name}, as painted here${if (paint.changed) " (not saved)" else ""}." else shown.why)
        val picture = if (paint != null) remember(paint.map) { PakPicture(paint.map) } else ctx.doc.paks().picture
        if (picture == null) return
        val fill = remember(picture, team, ctx.world) { picture.fill(core, shown, team) }
        val relief by produceState<ImageBitmap?>(null, ctx.doc) { value = runCatching { ctx.doc.mapId?.let { Repo.bitmap("maps/$it/relief.webp", 2)?.asImageBitmap() } }.getOrNull() }
        val lit = sel?.let { shown.numberOf(it.id) } ?: 0
        val pick by rememberUpdatedState<(Int, Int) -> Unit> { i, j ->
            shown.primaries.getOrNull(((paint?.map ?: shown.map)?.at(i, j) ?: 0) - 1)?.let { ctx.selection.set(CmdRef(CmdKind.OBJECTIVE, it.id.toString())) }
        }
        val n = (paint?.map ?: shown.map)?.size ?: return
        var stroke by remember(paint) { mutableStateOf<PakFile.Map?>(null) }
        val number = if (erase) 0 else lit
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().border(1.dp, Hud.Outline).background(Color.Black.copy(alpha = 0.25f))
                .pointerInput(paint, n, number, brush, erase) {
                    fun cell(p: Offset) = (p.x / size.width * n).toInt() to n - 1 - (p.y / size.height * n).toInt()
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val (i0, j0) = cell(down.position)
                        if (paint == null || (number == 0 && !erase)) { pick(i0, j0); return@awaitEachGesture }
                        val cells = paint.map.cells.copyOf()
                        fun dab(p: Offset) {
                            val (i, j) = cell(p)
                            for (a in i - brush..i + brush) for (b in j - brush..j + brush) if (a in 0 until n && b in 0 until n) cells[(n - 1 - b) * n + a] = number.toByte()
                            stroke = PakFile.Map(n, cells)
                        }
                        dab(down.position)
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            dab(c.position); c.consume()
                            if (!c.pressed) break
                        }
                        stroke = null
                        paint.change(cells)
                    }
                },
        ) {
            relief?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), alpha = 0.55f) }
            with(picture) { drawPaks(fill, Offset.Zero, size.width, false, lit) }
            val k = size.width / n
            stroke?.let { m ->
                val was = paint?.map ?: return@let
                for (r in 0 until n) for (c in 0 until n) if (m.cells[r * n + c] != was.cells[r * n + c]) drawRect(Hud.Amber.copy(alpha = 0.7f), Offset(c * k, r * k), androidx.compose.ui.geometry.Size(k + 0.5f, k + 0.5f))
            }
            shown.primaries.forEachIndexed { i, o ->
                val at = Offset(o.x.toFloat() / PakFile.CELL_KM * k, size.height - o.y.toFloat() / PakFile.CELL_KM * k)
                drawCircle(teamInk(ctx.world.team(core.ownerNow(o))?.colour ?: 0), 3f, at)
                drawCircle(if (i + 1 == lit) Hud.Amber else Color(0xE0101418), if (i + 1 == lit) 5.5f else 3.5f, at, style = Stroke(if (i + 1 == lit) 2f else 1f))
            }
        }
        Text("Shade by the priorities of", color = Hud.TextFaint, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp, top = 6.dp))
        Column(Modifier.padding(horizontal = 6.dp)) {
            MiniWrap {
                MiniChip("No team", team == 0) { team = 0 }
                ctx.world.teams.filter { it.inUse && it.n > 0 }.forEach { t -> MiniChip(t.name, team == t.n, teamInk(t.colour), lead = core.teamLead(t.n)) { team = t.n } }
            }
        }
        if (team > 0) EdNote("Amber: the higher the priority, the stronger. Red: no air missions. Grey: the headquarters decides.")
        if (f != null) PaintTools(ctx, shown, sel, f, paint)
    }

    @Composable
    private fun PaintTools(ctx: CmdContext, shown: PakOps.Shown, sel: CmdObjective?, f: File, paint: Paint?) {
        val core = ctx.core
        val folder = f.absoluteFile.parentFile
        EdHeading("The file ${f.name}")
        EdNote("BMS reads this file only to know which PAK a click in its Tasking priorities window means; no mission planning reads it. It is shared by every campaign of this folder.")
        if (paint == null) {
            val hasCopy = remember(f, shown) { CommandBackup.copyOf(folder, f.name) != null }
            EdButtons {
                DeskButton("Paint it", enabled = shown.fits, tip = if (shown.fits) "Give parts of the map to another PAK" else "It is numbered for another campaign: fill it from this one first") { startPaint(ctx, shown)?.let(ctx::say) }
                DeskButton("Fill it from this campaign", tip = "Each cell the nearest PAK of the side that holds it, as BMS's own map builder does") {
                    startPaint(ctx, shown)?.let(ctx::say) ?: PakOps.areas(core)?.let { m -> paints[f.path]?.change(m.cells) } ?: ctx.say("This file has no occupation map to work the areas out from.")
                }
                if (hasCopy) DeskButton("Restore BMS's original", danger = true) {
                    EdDialogs.ask = EdAsk("Restore ${f.name}?", "The copy taken before the first change is put back in ${folder.path}.", "Restore", true) {
                        CampaignDbFiles.restore(f).also { why -> if (why == null) written(ctx, "${f.name} is BMS's original again.") }
                    }
                }
            }
            return
        }
        Column(Modifier.padding(horizontal = 6.dp)) {
            MiniWrap { listOf(0 to "1 cell", 1 to "3 x 3", 3 to "7 x 7", 6 to "13 x 13").forEach { (b, w) -> MiniChip(w, brush == b) { brush = b } } }
            MiniWrap {
                Tip("Drag on the map to give the area to the PAK selected in the table") { MiniChip(sel?.let { "PAK ${shown.numberOf(it.id)} ${ObjectiveOps.displayName(core, it)}" } ?: "Select a PAK", !erase) { erase = false } }
                MiniChip("No PAK", erase) { erase = true }
            }
        }
        EdButtons {
            DeskButton("Save ${f.name}", enabled = paint.changed, strong = true, tip = "Written at once; the original is copied beside it first") {
                when (val why = PakFile.save(f, paint.hash, paint.map)) {
                    null -> { paints.remove(f.path); written(ctx, "${f.name} saved.") }
                    else -> CommandSession.error = why
                }
            }
            DeskButton("Undo stroke", enabled = paint.back.isNotEmpty()) { paint.undo() }
            DeskButton(if (paint.changed) "Discard" else "Stop painting", danger = paint.changed) { paints.remove(f.path) }
        }
    }

    private fun written(ctx: CmdContext, text: String) {
        ctx.doc.forgetPaks()
        ctx.changed()
        CommandSession.done(text)
    }
}
