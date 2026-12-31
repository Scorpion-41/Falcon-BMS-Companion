@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudPlate
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.BoardConfig
import com.bmscompanion.app.data.mission.BoardSlot
import androidx.compose.runtime.collectAsState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.Kneeboard
import com.bmscompanion.app.ui.board.BoardKind
import com.bmscompanion.app.ui.components.MapLook
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.KeyOutlinedButton
import com.bmscompanion.app.ui.components.Lamp
import com.bmscompanion.app.ui.components.LampToggle
import com.bmscompanion.app.ui.components.OptionKey
import com.bmscompanion.app.ui.components.markBar
import com.bmscompanion.app.ui.components.ruledRow
import androidx.compose.foundation.layout.heightIn
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.desktop.PcConfig
import com.bmscompanion.desktop.SystemTools
import com.bmscompanion.desktop.serverPort
import kotlinx.coroutines.launch

/**
 * Opens one board in a browser window of its own, shaped like the board.
 *
 * A tab among the pilot's other tabs tells them nothing: a board is a tall sheet, and what a preview is for is
 * seeing whether the page fills it. The window is as tall as the screen sensibly allows and as wide as the chosen
 * board shape makes it. A browser that will not take a window of its own opens a tab, which is still a preview.
 */
private fun previewBoard(slot: Int) {
    val shape = Kneeboard.shapes[Kneeboard.shape]
    val screen = runCatching { java.awt.Toolkit.getDefaultToolkit().screenSize.height }.getOrDefault(1080)
    val h = (screen - 180).coerceIn(600, 1200)
    val w = (h.toLong() * shape.w / shape.h).toInt()
    SystemTools.openUrlInWindow("http://127.0.0.1:${serverPort()}/kneeboard/$slot", w, h)
}

/**
 * Setting up the boards a pilot flies with, on the PC, because the cockpit is no place to set anything up.
 *
 * Each row here is one OpenKneeboard tab. The row says what that board shows and hands over the address to paste into
 * OpenKneeboard; the board itself has no controls, which is the point — in a headset there is nothing to press with.
 * OpenKneeboard supports graphics tablets and nothing else, so everything a finger would have done is decided here
 * and the pilot's own next/previous page binding does the rest.
 *
 * The configuration lives on the PC (bridge-settings.json), so it survives a browser cache, a new headset and a
 * reinstall, and every board agrees about the light and the print size.
 */
@Composable
fun MissionVrBoardsPane() {
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf<BoardConfig?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { cfg = MissionLink.boards() ?: BoardConfig() }

    fun push(next: BoardConfig, note: String? = null) {
        cfg = next
        saved = note
        scope.launch { MissionLink.saveBoards(next) }
    }

    val port = serverPort()
    val address = remember(port) { SystemTools.lanAddresses().firstOrNull()?.let { "http://$it:$port" } }
    // the boards' own address (1.4.2): this PC serves the pages and OpenKneeboard runs on it beside Falcon BMS, so a
    // board is pasted as localhost — a LAN address can change (DHCP) and break every tab; the LAN one is for devices
    val boardBase = "http://localhost:$port"
    val c = cfg
    val boards = c?.slots?.size ?: 0

    // A section of the Kneeboards page now, not a page of its own: the scroll belongs to the page around it, and a
    // second one inside it would be an error rather than a nicety.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Step 1. Nothing else here works until the headset PC can reach this one, so it is the first thing
        // asked and the first thing fixed — with the switch here rather than a sentence pointing at another page.
        SectionCard("1 · This PC", accent = if (PcConfig.webEnabled) Hud.Green else Hud.Amber) {
            Ready(
                ok = PcConfig.webEnabled,
                okText = "Browser access is on: the boards can reach this PC.",
                fixText = "Browser access is off. The boards are web pages served by this PC, so nothing will load without it.",
                fix = "Turn browser access on" to { PcConfig.setWeb(true) },
            )
            Ready(
                ok = true,
                okText = "The boards' addresses use $boardBase: OpenKneeboard runs on this PC, so they never change " +
                    "when the network gives this PC another address." +
                    (address?.let { " Phones, tablets and browsers use $it." } ?: ""),
                fixText = "",
            )
            Ready(
                ok = boards > 0,
                okText = "$boards board${if (boards == 1) "" else "s"} set up — that is $boards tab${if (boards == 1) "" else "s"} to add in OpenKneeboard.",
                fixText = "No boards yet. Add one below.",
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PcButton("Preview board 1 here", Icons.Default.Refresh) { previewBoard(1) }
                if (boards > 0) PcButton("Copy every address", Icons.Default.ContentCopy) {
                    SystemTools.copyToClipboard((1..boards).joinToString("\n") { "$boardBase/kneeboard/$it" })
                    saved = "Copied $boards addresses, one to a line."
                }
            }
            Text(
                "Preview opens a board in a window of its own, in the shape the headset will see it — worth doing " +
                    "once before putting the headset on.",
                fontSize = 12.sp, color = Hud.TextFaint, modifier = Modifier.padding(top = 4.dp),
            )
        }

        SectionCard("2 · What each board shows", accent = Hud.Amber) {
            if (c == null) { Text("Reading the configuration…", fontSize = 13.sp, color = Hud.TextDim); return@SectionCard }
            c.slots.sortedBy { it.n }.forEach { slot ->
                BoardRow(
                    slot = slot,
                    address = boardBase,
                    onKind = { k -> push(c.copy(slots = c.slots.map { if (it.n == slot.n) it.copy(kind = k.id, options = emptyMap()) else it })) },
                    onOptions = { o -> push(c.copy(slots = c.slots.map { if (it.n == slot.n) it.copy(options = o) else it })) },
                    onRemove = { push(c.copy(slots = c.slots.filter { it.n != slot.n })) },
                )
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PcButton("Add a board", Icons.Default.Add) {
                    val n = (c.slots.maxOfOrNull { it.n } ?: 0) + 1
                    push(c.copy(slots = c.slots + BoardSlot(n, BoardKind.FLIGHT.id)))
                }
                PcButton("Rebuild pages", Icons.Default.Refresh) {
                    push(c.copy(rev = c.rev + 1), "Every board rebuilds its pages within a few seconds.")
                }
            }
            saved?.let { Spacer(Modifier.height(6.dp)); Text(it, fontSize = 12.sp, color = Hud.Green) }
        }

        SectionCard("3 · How the boards read", accent = Hud.Green) {
            if (c == null) return@SectionCard
            Text("LIGHT", style = LocalExtra.current.overline, color = Hud.LabelFaint)
            FlowRow(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Daylight paper", !c.night) { push(c.copy(night = false)) }
                Choice("Night", c.night) { push(c.copy(night = true)) }
            }
            Text("Pages that are pictures — the map and the charts — are printed as they are either way.", fontSize = 12.sp, color = Hud.TextFaint)
            Spacer(Modifier.height(8.dp))
            Text("PRINT SIZE", style = LocalExtra.current.overline, color = Hud.LabelFaint)
            FlowRow(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kneeboard.textSizes.forEachIndexed { i, t -> Choice(t.label, c.print == i) { push(c.copy(print = i)) } }
            }
            Text("A board is drawn at its full resolution whichever of these you pick; this is how large that resolution is used.", fontSize = 12.sp, color = Hud.TextFaint)
        }

        SectionCard("4 · Adding them to OpenKneeboard", accent = Hud.Cyan) {
            Step(1, "In OpenKneeboard: Settings → Tabs → Add a tab → Web Dashboard.")
            Step(2, "Paste the address from the row you want (http://localhost:$port/kneeboard/<n>: OpenKneeboard runs on this PC, so localhost always reaches it), and give the tab that row's name. One tab per row: board 1 is one tab, board 2 is another.")
            Step(3, "Repeat for each row. The order of the tabs in OpenKneeboard is yours to choose.")
            Step(4, "Boards follow the mission on their own. After printing a new briefing, give them a few seconds; Rebuild pages above forces it.")
            Spacer(Modifier.height(6.dp))
            Text(
                "There is no cursor on a kneeboard in VR — OpenKneeboard says so itself: \"Mice are not supported in-game\". " +
                    "That is why these boards have no buttons, and why what they show is chosen here.",
                fontSize = 12.sp, color = Hud.TextFaint,
            )
        }

        SectionCard("5 · The four bindings that fly it", accent = Hud.Cyan) {
            Text(
                "OpenKneeboard: Settings → Input → your controller → Bindings. Four is all it takes, and without them " +
                    "a board with eight pages shows page one for the whole flight.",
                fontSize = 13.sp, color = Hud.TextDim,
            )
            Spacer(Modifier.height(8.dp))
            Bind("Next page", "Turns to the next sheet of the board you are looking at: the next chart, the next threat, the next section of the briefing.")
            Bind("Previous page", "Back a sheet.")
            Bind("Next tab", "Moves to the next board — from the map to the flight plan to the charts.")
            Bind("Previous tab", "Back a board.")
            Spacer(Modifier.height(6.dp))
            Text(
                "Two more are worth having: Toggle visibility, to put the board away in the merge, and Recentre, " +
                    "for when it has drifted. Bind them to a hat or to spare pinky-switch positions — anything you " +
                    "can find without looking, because you will be using them with the headset on.",
                fontSize = 12.sp, color = Hud.TextFaint,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "The page counter at the bottom of every board (\"3 / 12\") is there to tell you the next-page " +
                    "binding is working.",
                fontSize = 12.sp, color = Hud.TextFaint,
            )
        }
    }
}

/** One board: its number, what it shows, its address, and the settings that kind of page understands. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoardRow(
    slot: BoardSlot,
    address: String?,
    onKind: (BoardKind) -> Unit,
    onOptions: (Map<String, String>) -> Unit,
    onRemove: () -> Unit,
) {
    val kind = BoardKind.of(slot.kind)
    var open by remember { mutableStateOf(false) }
    var tuning by remember { mutableStateOf(false) }
    var copied by remember(slot.n) { mutableStateOf(false) }
    val url = address?.let { "$it/kneeboard/${slot.n}" }
    val penOn = MissionLink.info.collectAsState().value?.optIns?.vrPen == true
    // a ruled row (sign-off M6): no plate, no fill; the hairline under it does the separating
    Column(Modifier.fillMaxWidth().ruledRow().padding(horizontal = 2.dp, vertical = 8.dp)) {
        // everything about a board on one line: which board, what it shows, and the three things you do with it.
        // It wraps rather than clipping, so a narrow window loses no buttons.
        // the kind picker gives up width first, so a board with Configure keeps its keys on one line at a tablet's width
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pickerMax = if (maxWidth < 760.dp) 168.dp else 220.dp
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier.align(Alignment.CenterVertically).size(28.dp).clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("${slot.n}", color = Hud.Text, style = LocalExtra.current.legend.copy(fontSize = 13.sp)) }
            Box(Modifier.align(Alignment.CenterVertically)) {
                // the outlined picker (as the theater's on the Reference bar): a 1 dp edge, no fill
                Row(
                    Modifier.height(if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 34.dp).clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp))
                        .clickable { open = true }
                        .padding(horizontal = 10.dp).widthIn(min = 140.dp, max = pickerMax),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(kind.label, Modifier.weight(1f), color = Hud.Text, fontSize = 13.sp, maxLines = 1)
                    Icon(Icons.Default.ExpandMore, null, tint = Hud.TextDim, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.hudPlate()) {
                    BoardKind.entries.forEach { k ->
                        Column(
                            Modifier.fillMaxWidth().markBar(k == kind).clickable { onKind(k); open = false }.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(k.label, color = Hud.Text, fontSize = 13.sp, fontWeight = if (k == kind) FontWeight.SemiBold else FontWeight.Normal)
                            Text(k.hint, color = Hud.TextFaint, fontSize = 11.sp)
                        }
                    }
                }
            }
            PcButton(if (copied) "Copied" else "Copy address", Icons.Default.ContentCopy) {
                url?.let { SystemTools.copyToClipboard(it); copied = true }
            }
            PcButton("Preview", Icons.Default.OpenInBrowser) { previewBoard(slot.n) }
            if (kind.configurable) PcButton(if (tuning) "Done" else "Configure", Icons.Default.Tune) { tuning = !tuning }
            PcButton("Remove", Icons.Default.Delete) { onRemove() }
        }
        }
        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(url ?: "/kneeboard/${slot.n}", style = LocalExtra.current.monoSmall, color = Hud.Cyan)
            Spacer(Modifier.width(10.dp))
            // what the next-page binding has to work with on this board
            Text(
                if (kind.pages > 1) "up to ${kind.pages} pages" else "one page",
                style = LocalExtra.current.monoSmall, color = Hud.TextFaint,
            )
        }
        if (tuning && kind == BoardKind.MAP) MapOptions(slot.options, onOptions)
        if (tuning && kind == BoardKind.RUNWAYS) GroundChartOptions(slot.options, onOptions)
        if (tuning && kind == BoardKind.PLATES) Column(Modifier.padding(top = 8.dp)) { FieldsOption(slot.options, onOptions, "Every page of every instrument chart of each field, departure first.") }
        if (tuning && kind == BoardKind.LIVETAXI) LiveTaxiOptions(slot.options, onOptions)
        if (tuning && kind == BoardKind.NOTES) NotesOptions(slot.options, onOptions)
        // the pen (Setup → Opt-in features): a button on the board, or a board that is always drawn on
        if (penOn) Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("PEN", style = LocalExtra.current.overline, color = Hud.LabelFaint)
            Spacer(Modifier.width(4.dp))
            Choice("Button on the board", slot.options["draw"] != "1") { onOptions(slot.options - "draw") }
            Choice("Always drawing", slot.options["draw"] == "1") { onOptions(slot.options + ("draw" to "1")) }
        }
    }
}

/** The Notes board shows Noteboard 1, Noteboard 2, or both as two pages (1.4.1). */
@Composable
private fun NotesOptions(options: Map<String, String>, onChange: (Map<String, String>) -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("WHICH NOTEBOARD", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Noteboard 1" to "1", "Noteboard 2" to "2", "Both (two pages)" to "both").forEach { (label, key) ->
                Choice(label, (options["board"] ?: "1") == key) { onChange(options + ("board" to key)) }
            }
        }
        Text(
            "Written on any device: Plan › Kneeboards › Edit notes, or a Noteboard page in Upd Kneeboard. The board "
                + "reads them again every few seconds.",
            fontSize = 11.sp, color = Hud.TextFaint,
        )
    }
}

/**
 * The live taxi board has only one thing to choose: the light it is read in. It is always turned to the jet's
 * heading, and the pages are the zoom, so there is nothing else to set.
 */
@Composable
private fun LiveTaxiOptions(options: Map<String, String>, onChange: (Map<String, String>) -> Unit) {
    fun set(key: String, value: String) = onChange(options + (key to value))
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("CHART", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Night" to "night", "Day" to "day").forEach { (label, key) ->
                Choice(label, (options["chart"] ?: "night") == key) { set("chart", key) }
            }
        }
        Text(
            "Always turned to your heading, so what is ahead of you is up the page. Turning a page zooms in, the "
                + "page before zooms out — the whole field down to a couple of stands either side.",
            fontSize = 11.sp, color = Hud.TextFaint,
        )
    }
}

/**
 * What the ground chart board is told before the flight.
 *
 * Its pages are one per runway, so the things worth setting are how it is printed and which way up it is drawn.
 */
@Composable
private fun GroundChartOptions(options: Map<String, String>, onChange: (Map<String, String>) -> Unit) {
    fun set(key: String, value: String) = onChange(options + (key to value))
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldsOption(options, onChange, "One page per runway of each field, departure first; on the ground at another field, that field comes first.")
        Text("CHART", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Night" to "night", "Day" to "day").forEach { (label, key) ->
                Choice(label, (options["chart"] ?: "night") == key) { set("chart", key) }
            }
        }
        Text("Night by default: a page of pale concrete is a lamp in the face in a dark cockpit.", fontSize = 11.sp, color = Hud.TextFaint)
        Text("WHICH WAY UP", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Best fit" to "fit", "Heading up" to "heading", "North up" to "north").forEach { (label, key) ->
                Choice(label, (options["up"] ?: "fit") == key) { set("up", key) }
            }
        }
        Text(
            "Best fit turns the whole field to whatever angle fills the page — a kneeboard is far taller than it is "
                + "wide, so a field lying east-west is drawn twice the size stood upright. Heading up turns the chart "
                + "with the jet instead, for taxiing.",
            fontSize = 11.sp, color = Hud.TextFaint,
        )
        Text("HOW CLOSE", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Very close" to "1800", "Close" to "3600", "Wide" to "7000", "The ramp" to "12000").forEach { (label, key) ->
                Choice(label, (options["span"] ?: "3600") == key) { set("span", key) }
            }
        }
        Text("How much ground fits across the page while it follows you.", fontSize = 11.sp, color = Hud.TextFaint)
    }
}

/**
 * Which of the mission's fields a chart board draws (the `fields` option: `dep`, `arr`, `alt`, all three by
 * default; at least one stays chosen). A field that is two of them is drawn once.
 */
@Composable
private fun FieldsOption(options: Map<String, String>, onChange: (Map<String, String>) -> Unit, note: String) {
    val on = (options["fields"] ?: "dep,arr,alt").split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    Text("FIELDS", style = LocalExtra.current.overline, color = Hud.LabelFaint)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Departure" to "dep", "Arrival" to "arr", "Alternate" to "alt").forEach { (label, key) ->
            Toggle(label, key in on) {
                val next = if (key in on) on - key else on + key
                if (next.isNotEmpty()) onChange(options + ("fields" to listOf("dep", "arr", "alt").filter { it in next }.joinToString(",")))
            }
        }
    }
    Text(note, fontSize = 11.sp, color = Hud.TextFaint)
}

/** What the map board is told before the flight, because in the cockpit there is nothing to tell it with. */
@Composable
private fun MapOptions(options: Map<String, String>, onChange: (Map<String, String>) -> Unit) {
    fun set(key: String, value: String) = onChange(options + (key to value))
    fun flag(key: String, default: Boolean = true) = options[key]?.let { it == "1" } ?: default
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("MAP STYLE", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MapLook.styles.forEach { (key, name) ->
                Choice(name, (options["style"] ?: MapLook.style) == key) { set("style", key) }
            }
        }
        Text("ZOOM", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Theater" to "1", "Wide" to "2", "Route" to "4", "Close" to "8", "Very close" to "16").forEach { (label, z) ->
                Choice(label, (options["zoom"] ?: "4") == z) { set("zoom", z) }
            }
        }
        Text("The board opens at this zoom and stays there, centred on your jet.", fontSize = 11.sp, color = Hud.TextFaint)
        Text("LAYERS", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // hostile traffic is a choice only while the PC sends hostile contacts at all (HostileContacts, off by default)
            val hostilesOn = rememberHostilesOn()
            listOf("route" to "Route", "sams" to "SAMs and threat rings", "traffic" to "Friendly and neutral traffic", "hostiles" to "Hostile traffic")
                .filter { it.first != "hostiles" || hostilesOn }.forEach { (key, label) ->
                    Toggle(label, flag(key)) { set(key, if (flag(key)) "0" else "1") }
                }
        }
        if (!rememberHostilesOn()) Text(com.bmscompanion.app.data.mission.HostileContacts.OFF + ": no hostile traffic on any board.", fontSize = 11.sp, color = Hud.TextFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("support" to "Tanker/AWACS tracks").forEach { (key, label) ->
                Toggle(label, flag(key)) { set(key, if (flag(key)) "0" else "1") }
            }
        }
        // what the mission puts on the map besides the route: the DTC's lines, the attack (Planner mode's populated one), and
        // a plan a PC still lays over the briefing (off = the briefing and the cartridge as BMS has them)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("lines" to "Lines", "attack" to "Attack", "plan" to "Planner's plan").forEach { (key, label) ->
                Toggle(label, flag(key)) { set(key, if (flag(key)) "0" else "1") }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("labels" to "Labels", "borders" to "Borders").forEach { (key, label) ->
                Toggle(label, flag(key)) { set(key, if (flag(key)) "0" else "1") }
            }
            // the flight's own fields are always drawn; this adds every other one
            Toggle("All airfields", flag("allfields", false)) { set("allfields", if (flag("allfields", false)) "0" else "1") }
            Toggle("Follow the jet", flag("follow")) { set("follow", if (flag("follow")) "0" else "1") }
        }
        Text("YOUR JET", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.bmscompanion.app.ui.components.OwnJetLook.names.forEachIndexed { i, name ->
                Choice(name, (options["jet"] ?: "1") == i.toString()) { set("jet", i.toString()) }
            }
        }
        // the jet's shape and colour on this board (OwnJetLook; the board's own, never the device's)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.bmscompanion.app.ui.components.OwnJetLook.shapes.forEachIndexed { i, name ->
                Choice(name, (options["jetshape"] ?: "0") == i.toString()) { set("jetshape", i.toString()) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.bmscompanion.app.ui.components.OwnJetLook.colorNames.forEachIndexed { i, name ->
                Choice(name, (options["jetcolor"] ?: "0") == i.toString()) { set("jetcolor", i.toString()) }
            }
        }
        Text("TOWNS", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MapLook.placeOptions.forEach { (i, name) ->
                Choice(name, (options["towns"] ?: MapLook.places.toString()) == i.toString()) { set("towns", i.toString()) }
            }
        }
    }
}

/** One of several (sign-off M6): the option key — capitals, no box, the brass bar under the one in force. */
@Composable
private fun Choice(label: String, on: Boolean, onClick: () -> Unit) = OptionKey(label, on, onClick = onClick)

/** A layer or a field that is on or off, any number at once: a lamp and a label (the design's toggle). */
@Composable
private fun Toggle(label: String, on: Boolean, onClick: () -> Unit) = LampToggle(label, on, onClick = onClick)

/** A key of this page (sign-off M6): the panel's outlined key, legend in capitals, its icon dim — never brass. */
@Composable
private fun PcButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    KeyOutlinedButton(
        onClick = onClick,
        // a row of these on every board: 34 dp by mouse (a finger gets 48), lighter than the page's one key of 40
        modifier = if (com.bmscompanion.app.data.Platform.touchFirst) Modifier.heightIn(min = 48.dp) else Modifier.height(34.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
    ) {
        Icon(icon, null, tint = Hud.TextDim, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), maxLines = 1, softWrap = false)
    }
}

/** One thing that has to be true before any of this works, with the switch that makes it true. */
@Composable
private fun Ready(ok: Boolean, okText: String, fixText: String, fix: Pair<String, () -> Unit>? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        // the app's square lamp (sign-off M6): green when it is so, caution when it asks for something
        Lamp(if (ok) Hud.Green else Hud.Caution, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(if (ok) okText else fixText, fontSize = 13.sp, color = if (ok) Hud.Text else Hud.Caution, lineHeight = 17.sp)
            if (!ok && fix != null) {
                Spacer(Modifier.height(4.dp))
                PcButton(fix.first, Icons.Default.Tune) { fix.second() }
            }
        }
    }
}

/** One OpenKneeboard binding and what it does to these boards. */
@Composable
private fun Bind(name: String, what: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        // the binding's name as OpenKneeboard words it, in the panel's legend (no plate, no brass: it is not a key here)
        Text(
            name.uppercase(),
            Modifier.width(112.dp).padding(top = 1.dp),
            color = Hud.Text, style = LocalExtra.current.legend.copy(fontSize = 12.sp),
        )
        Spacer(Modifier.width(8.dp))
        Text(what, color = Hud.TextDim, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        // the digit is centred on the circle, not on its line box: a text box is as tall as its line height, so
        // the number sat high in the disc until the line height was brought down to the size of the digit
        Box(
            // square, as the boards' numbers (sign-off M6: no round bullets)
            Modifier.padding(top = 1.dp).size(20.dp).clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$n",
                color = Hud.Text,
                fontSize = 11.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                // centre the digit itself, not the line it sits on: a line box carries leading above and below the
                // glyph, and centring that put the number low in the disc
                style = LocalTextStyle.current.copy(
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
                ),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(text, color = Hud.Text, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
