package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.bandRow
import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.theme.hudRound
import com.bmscompanion.app.ui.screens.goSetup
import com.bmscompanion.app.data.mission.ownFlight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.Live
import com.bmscompanion.app.ui.components.MapState
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.Kneeboard
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink
import com.bmscompanion.app.ui.theme.LocalExtra
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

// Dashboard: a Mission page the pilot builds from cards (map, RWR, DED, picture, fuel, comms, …).

/**
 * Full screen for the Dashboard, inside the app.
 *
 * Not a window mode: it hides the mission header and the tab strip so the cards get the whole pane. The
 * Dashboard is the one page that is read rather than navigated — a second monitor beside the sim, or a tablet
 * propped on the desk — and on a small screen the two strips above it are a third of the height.
 *
 * It is deliberately not remembered between launches: a pilot who left it on and forgot would open the app to a
 * page with no way back that they did not recognise. The way out is always on screen.
 */
object DashFocus {
    var on by mutableStateOf(false)
}

/** Everything that can go on the dashboard. [tall] cards also have a height setting. */
enum class DashCard(val title: String, val desc: String, val icon: ImageVector, val tall: Boolean = false) {
    MAP("Live map", "Theater map with route, threat rings and the AWACS picture", Icons.Default.Map, tall = true),
    OWNSHIP("Ownship", "Altitude, speed, heading, fuel, bullseye, TACAN, UHF", Icons.Default.Flight),
    RWR("RWR", "Threat scope with launch and lock warnings", Icons.Default.Radar, tall = true),
    DED("DED", "Data entry display replica", Icons.Default.Terminal),
    MFDS("MFDs", "Both MFD bezels with working buttons: tap one and it is pressed in the cockpit", Icons.Default.Dashboard, tall = true),
    PICTURE("Picture", "Hostile contacts, nearest first, with BRAA", Icons.Default.Adjust),
    FUEL("Fuel", "Fuel vs bingo, endurance, fuel needed to get home", Icons.Default.LocalGasStation),
    TIME("Time & TOT", "Zulu time and countdowns to take-off, push and TOT", Icons.Default.AccessTime),
    BULLSEYE("Bullseye", "Your bullseye position and the nearest bandit's", Icons.Default.Adjust),
    THREATS("Threat rings", "Pre-planned threats: range, and whether you are inside", Icons.Default.Warning),
    STEERPOINTS("Steerpoints", "Flight plan with bearing and range", Icons.Default.Route),
    MISSION("Mission", "Callsign, task, T/O, push and TOT", Icons.Default.Description),
    AIRBASES("Airbases", "Home, recovery and alternate: TACAN, approach, tower, ILS", Icons.Default.FlightLand),
    COMMS("Comm ladder", "Frequencies with the tuned one highlighted", Icons.Default.Headset),
    WEATHER("Weather", "Cloud, visibility, wind and temperature at take-off, target and landing; the QNH in Planner mode", Icons.Default.Cloud),
    SUPPORT("Tankers & support", "Tankers with TACAN and UHF, AWACS, JSTARS; airborne position from bullseye", Icons.Default.Hub),
    PRESETS("Radio presets", "DTC UHF/VHF presets", Icons.Default.Radio),
    BOARDS("Kneeboards", "The cockpit kneeboard pages, as BMS will show them in 3D", Icons.Default.Assignment),
    PLAN("DTC settings", "Your cartridge's laser codes, bingo, ALOW, MSL floor and EWS programs", Icons.Default.EditNote),
    // new kinds go at the end: a layout is kept by the kind's name
    FUEL_PLAN("Fuel plan", "Bingo, Joker, playtime over the target and the minimum fuel at each steerpoint, from the flight plan", Icons.Default.LocalGasStation),
}

/** Card width relative to the dashboard: S = one column, M = two thirds, L = full width. */
enum class DashWidth(val label: String) { S("S"), M("M"), L("L") }

data class DashItem(val card: DashCard, val width: DashWidth = DashWidth.S, val height: Int = 1)

/**
 * Saved layouts: five pages, each with one layout for narrow screens (phones) and one for wide ones (tablets, PC,
 * browser on a desktop).
 *
 * Pages rather than one long page because a dashboard worth having is longer than a screen, and scrolling it in
 * flight to find the MFDs is the thing it exists to spare. The first three come filled — the map with the picture,
 * the two MFDs, the flying — and the last two are the pilot's. They are numbered, not named: a row of small numbered
 * buttons costs the page one line, where named tabs took a band of it. Up to 1.3.8 there was one layout per shape; it
 * becomes the first page on the first launch after the update, exactly as it was, so nobody loses what they built.
 */
object DashLayouts {
    const val PAGES = 5
    private val states = HashMap<String, MutableState<List<DashItem>>>()

    /** The page on screen, 0-based, remembered between launches. */
    var page by mutableStateOf((Repo.getString("dash_page")?.toIntOrNull() ?: 0).coerceIn(0, PAGES - 1))
        private set

    fun choose(p: Int) {
        page = p.coerceIn(0, PAGES - 1)
        Repo.putString("dash_page", page.toString())
    }

    /** What each page holds until the pilot changes it: the map and the picture, the MFDs, the flying, then nothing. */
    fun defaultPage(p: Int): List<DashItem> = when (p) {
        0 -> listOf(DashItem(DashCard.MAP, DashWidth.M, 2), DashItem(DashCard.PICTURE))
        1 -> listOf(DashItem(DashCard.MFDS, DashWidth.L, 1))
        2 -> listOf(
            DashItem(DashCard.OWNSHIP, DashWidth.L), DashItem(DashCard.RWR, DashWidth.S, 1), DashItem(DashCard.DED),
            DashItem(DashCard.FUEL), DashItem(DashCard.TIME), DashItem(DashCard.STEERPOINTS),
        )
        else -> emptyList()
    }

    val presets: List<Pair<String, List<DashItem>>> = listOf(
        "Pilot" to listOf(
            DashItem(DashCard.MAP, DashWidth.M, 1), DashItem(DashCard.OWNSHIP), DashItem(DashCard.RWR), DashItem(DashCard.PICTURE),
            DashItem(DashCard.FUEL), DashItem(DashCard.DED), DashItem(DashCard.STEERPOINTS),
        ),
        "Cockpit" to listOf(
            DashItem(DashCard.MAP, DashWidth.M, 2), DashItem(DashCard.RWR, DashWidth.S, 1), DashItem(DashCard.DED), DashItem(DashCard.FUEL),
            DashItem(DashCard.OWNSHIP, DashWidth.L),
        ),
        "Navigator" to listOf(
            DashItem(DashCard.MAP, DashWidth.M, 1), DashItem(DashCard.TIME), DashItem(DashCard.BULLSEYE), DashItem(DashCard.STEERPOINTS),
            DashItem(DashCard.AIRBASES), DashItem(DashCard.THREATS), DashItem(DashCard.COMMS),
        ),
        // what the Flight tab used to show, for anyone who lived on it
        "In flight" to listOf(
            DashItem(DashCard.OWNSHIP, DashWidth.L), DashItem(DashCard.RWR, DashWidth.S, 2), DashItem(DashCard.DED),
            DashItem(DashCard.PICTURE), DashItem(DashCard.FUEL),
        ),
        "Pre-flight" to listOf(
            DashItem(DashCard.MISSION), DashItem(DashCard.TIME), DashItem(DashCard.AIRBASES), DashItem(DashCard.COMMS, DashWidth.M),
            DashItem(DashCard.SUPPORT, DashWidth.M), DashItem(DashCard.PRESETS), DashItem(DashCard.PLAN), DashItem(DashCard.BOARDS), DashItem(DashCard.STEERPOINTS),
        ),
    )

    fun state(key: String, p: Int): MutableState<List<DashItem>> = states.getOrPut("$key/$p") {
        val saved = Repo.getString("dash_${key}_p${p + 1}")
        mutableStateOf(
            when {
                saved != null -> decode(saved)
                // the one layout 1.3.8 and earlier kept becomes the first page, as it was
                p == 0 -> Repo.getString("dash_$key")?.let(::decode)?.takeIf { it.isNotEmpty() } ?: defaultPage(0)
                else -> defaultPage(p)
            },
        )
    }

    fun set(key: String, p: Int, items: List<DashItem>) {
        state(key, p).value = items
        // "-" is a page the pilot emptied, which must stay empty rather than come back as the default
        Repo.putString("dash_${key}_p${p + 1}", if (items.isEmpty()) "-" else encode(items))
    }

    private fun encode(items: List<DashItem>) = items.joinToString(",") { "${it.card.name}:${it.width.name}:${it.height}" }

    private fun decode(s: String): List<DashItem> = s.split(',').mapNotNull { part ->
        val f = part.split(':')
        val card = DashCard.entries.firstOrNull { it.name == f.getOrNull(0) } ?: return@mapNotNull null
        DashItem(card, DashWidth.entries.firstOrNull { it.name == f.getOrNull(1) } ?: DashWidth.S, f.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 2) ?: 1)
    }.distinctBy { it.card }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissionDashboardPane(env: MissionEnv, mapState: MapState, mapSel: MapSel?, onSel: (MapSel?) -> Unit, onOpenTab: (MissionTab) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // a VR board is a tall, narrow page: wider cards running down it read better than a third column with
        // nothing under it
        val tallBoard = Kneeboard.on && maxHeight > maxWidth * 1.3f
        val cols = when {
            maxWidth < 600.dp -> 1
            maxWidth < 1000.dp -> if (tallBoard) 1 else 2
            maxWidth < 1700.dp -> if (tallBoard) 2 else 3
            else -> if (tallBoard) 3 else 4
        }
        val key = if (cols == 1) "narrow" else "wide"
        val page = DashLayouts.page
        val layout = DashLayouts.state(key, page)
        val items = layout.value
        var editing by remember { mutableStateOf(false) }
        val d = rememberMapData(env)
        fun update(list: List<DashItem>) = DashLayouts.set(key, page, list)

        if (Kneeboard.on) {
            BoardDashboard(items, env, d, mapState, mapSel, onSel, onOpenTab, tall = maxHeight > maxWidth * 1.15f, columns = cols, boardW = maxWidth, boardH = maxHeight)
            return@BoxWithConstraints
        }

        // The MFDs card's full page: the two bezels and nothing else (MissionScreen and AppRoot hide their chrome too)
        if (MfdFull.on) {
            MfdFullPage(d.live, onSetup = { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.BMS) }, onExit = { MfdFull.on = false })
            return@BoxWithConstraints
        }

        // How tall the header above the cards is, so a card that sizes itself to the window (the MFDs) knows how much
        // of the page is left below it on screen: the page's height less the header and the column's padding.
        var headPx by remember { mutableStateOf(0) }
        val room = maxHeight - with(androidx.compose.ui.platform.LocalDensity.current) { headPx.toDp() } - 16.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (Kneeboard.on) 6.dp else 12.dp, vertical = if (Kneeboard.on) 4.dp else 8.dp)) {
            // A kneeboard shows the cards and nothing else. Everywhere else one row (the overhaul, pilot review #19): the
            // page numbers, then EDIT and the focus key at the right; a sentence only while editing, and one line for the
            // page while BMS is not in 3D instead of "Not in 3D" on every live card.
            val flying = d.live?.flying == true
            if (!Kneeboard.on) Column(Modifier.onSizeChanged { headPx = it.height }.fillMaxWidth().padding(bottom = 8.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                // The two keys at the right keep their size whatever the row (a phone at Fly's 125 % or 150 % text has
                // about 300 dp of it): under 360 dp EDIT keeps its pencil and drops its word, and the page numbers take
                // what is left, never less than 30 dp a cell (the sign-off, M9).
                val slim = maxWidth < 360.dp
                val keysW = (if (slim) 40.dp else 92.dp) + 6.dp + 40.dp
                val gap = if (cols == 1) 2.dp else 6.dp
                val cell = ((maxWidth - keysW - 8.dp - gap * (DashLayouts.PAGES - 1)) / DashLayouts.PAGES).coerceIn(30.dp, if (cols == 1) 36.dp else 40.dp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // switching pages is what a pilot does in flight, so the numbers stay in full screen too
                    PageButtons(key, page, narrow = cols == 1, cell = cell)
                    Spacer(Modifier.weight(1f))
                    DashEditKey(editing, iconOnly = slim) { editing = !editing }
                    // full screen for the page, not the window: the bar steps aside and the cards take the lot
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.requiredSize(40.dp).clip(RoundedCornerShape(3.dp))
                            .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp))
                            .clickable { DashFocus.on = !DashFocus.on },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (DashFocus.on) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            if (DashFocus.on) "Leave full screen" else "Full screen",
                            tint = if (DashFocus.on) Hud.Text else Hud.TextDim,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                }
                if (editing) {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Page ${page + 1} · add, move, resize or remove cards",
                            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        // the layouts are each device's own (MissionPrefs: dash_*; the review, #27)
                        ScopeTag(SettingScope.THIS_DEVICE, Modifier.padding(start = 8.dp))
                    }
                    FlyTextSizeRow(Modifier.padding(top = 6.dp))
                } else if (!flying && items.any { it.card in LIVE_CARDS }) {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.bmscompanion.app.ui.components.Lamp(Hud.TextFaint, on = false)
                        Spacer(Modifier.width(8.dp))
                        Text("NOT IN 3D · LIVE FIGURES START AT TAKEOFF", style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = Hud.TextDim, maxLines = 2)
                    }
                } else if (flying && !editing) SpotLine(env, d.live) { onOpenTab(MissionTab.TAXI) }
            }
            if (items.isEmpty() && !editing) {
                PaneEmpty("Page ${page + 1} is empty", "Put the cards you want on this page.", "Add cards") { editing = true }
            }
            CompositionLocalProvider(LocalMfdRoom provides room.coerceAtLeast(200.dp), LocalNotIn3DSaid provides !Kneeboard.on) {
            SpanMasonry(
                spans = items.map { spanOf(it.width, cols) },
                columns = cols,
            ) {
                items.forEachIndexed { i, item ->
                    Column {
                        if (editing) EditBar(
                            item, cols,
                            onUp = if (i > 0) ({ update(items.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }) else null,
                            onDown = if (i < items.lastIndex) ({ update(items.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }) else null,
                            onWidth = { w -> update(items.toMutableList().also { l -> l[i] = item.copy(width = w) }) },
                            onHeight = { h -> update(items.toMutableList().also { l -> l[i] = item.copy(height = h) }) },
                            onRemove = { update(items.filterIndexed { j, _ -> j != i }) },
                        )
                        DashCardContent(item, env, d, mapState, mapSel, onSel, onOpenTab)
                    }
                }
            }
            }
            if (editing) {
                Spacer(Modifier.height(12.dp))
                SectionCard("Add cards to page ${page + 1}", accent = Hud.Green) {
                    val missing = DashCard.entries.filter { c -> items.none { it.card == c } }
                    if (missing.isEmpty()) Text("Every card is on this page.", color = Hud.TextDim, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        missing.forEach { c ->
                            Row(
                                Modifier.widthIn(max = 320.dp).clip(hudRound(10)).background(Hud.Surface2)
                                    .border(1.dp, Hud.Outline.copy(alpha = 0.6f), hudRound(10))
                                    .clickable { update(items + DashItem(c, defaultWidthOf(c), 1)) }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Add, null, tint = Hud.Green, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(c.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(c.desc, fontSize = 11.sp, color = Hud.TextDim, maxLines = 2)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("PRESETS", style = LocalExtra.current.overline, color = Hud.LabelFaint)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashLayouts.presets.forEach { (name, preset) -> SmallButton(name, null, primary = false) { update(preset) } }
                        SmallButton("Clear all", null, primary = false) { update(emptyList()) }
                    }
                }
            }
        }
    }
}

/** The cards whose figures come from the jet in 3D: the page says "not in 3D" once for them ([LocalNotIn3DSaid]). */
private val LIVE_CARDS = setOf(DashCard.OWNSHIP, DashCard.RWR, DashCard.DED, DashCard.FUEL)

/**
 * True where the page above the cards has said "NOT IN 3D" once (the Dashboard on a screen): a live card then shows a
 * dash, not the words again. A VR board has no such line, so its cards keep saying it.
 */
val LocalNotIn3DSaid = androidx.compose.runtime.staticCompositionLocalOf { false }

/** What a live card shows before 3D: a dash where the page said why, else the words. */
@Composable
fun NotIn3DText(fontSize: androidx.compose.ui.unit.TextUnit = 12.sp) =
    Text(if (LocalNotIn3DSaid.current) "—" else "Not in 3D", color = Hud.TextDim, fontSize = fontSize)

/**
 * A live card out of 3D (the sign-off, S11): its heading row and rule only, in the faint ink, so three idle cards are
 * three quiet lines rather than three headings over a lone dash. Where the page has not said "NOT IN 3D" (the Map
 * page's side column) the heading says it at its right. On paper (a VR board) the card keeps its words instead.
 */
@Composable
fun LiveCardIdle(title: String) {
    val said = LocalNotIn3DSaid.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp).padding(top = 2.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(Locale.US), style = LocalExtra.current.legend, color = Hud.TextFaint, modifier = Modifier.weight(1f), maxLines = 1)
            if (!said) Text("NOT IN 3D", style = LocalExtra.current.legend.copy(fontSize = 11.sp), color = Hud.TextFaint, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(Hud.Outline.copy(alpha = 0.6f)))
    }
}

/** EDIT / DONE: the pencil and the word; "Edit this page" under the mouse. */
@Composable
private fun DashEditKey(editing: Boolean, iconOnly: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.height(40.dp).then(if (iconOnly) Modifier.requiredWidth(40.dp) else Modifier).clip(RoundedCornerShape(3.dp))
            .border(1.dp, if (editing) Hud.Amber.ink(0.75f) else Hud.OutlineStrong, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (iconOnly) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(if (editing) Icons.Default.Check else Icons.Default.Edit, if (editing) "Done" else "Edit this page", tint = if (iconOnly) Hud.Text else Hud.TextDim, modifier = Modifier.size(if (iconOnly) 20.dp else 17.dp))
        if (!iconOnly) {
            Spacer(Modifier.width(7.dp))
            Text(if (editing) "DONE" else "EDIT", color = Hud.Text, style = LocalExtra.current.legend, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Fly's text size (the overhaul, pilot review #33): 100, 125 or 150 % on every Fly page of this device (a tablet read
 * at arm's length), applied by [MissionTabContent] through `LocalDensity`. Each device its own (MissionPrefs).
 */
object FlyTextSize {
    private const val KEY = "fly_text_pct"
    val CHOICES = listOf(100, 125, 150)
    var pct: Int by com.bmscompanion.app.data.mission.prefState(KEY) { Repo.getInt(KEY, 100).takeIf { it in CHOICES } ?: 100 }
        private set

    fun choose(p: Int) {
        pct = p
        Repo.putInt(KEY, p)
    }
}

/** The Dashboard's edit row: TEXT SIZE 100 % 125 % 150 % as option keys (the one shown with the brass bar). */
@Composable
private fun FlyTextSizeRow(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("FLY TEXT SIZE", style = LocalExtra.current.overline, color = Hud.LabelFaint)
        Spacer(Modifier.width(10.dp))
        val bar = Hud.Amber
        FlyTextSize.CHOICES.forEach { p ->
            val on = p == FlyTextSize.pct
            Box(
                Modifier.height(36.dp).clip(RoundedCornerShape(3.dp)).clickable { FlyTextSize.choose(p) }
                    .drawBehind { if (on) drawRect(bar, topLeft = androidx.compose.ui.geometry.Offset(6.dp.toPx(), size.height - 2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 12.dp.toPx(), 2.dp.toPx())) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text("$p %", style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = if (on) Hud.Text else Hud.TextDim, maxLines = 1, softWrap = false) }
        }
        Spacer(Modifier.width(8.dp))
        Text("this device", style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint)
    }
}

/**
 * The dashboard's five pages, as small numbered buttons. The page on screen is lit; a page with no cards has its
 * number dimmed, so the empty ones are plain at a glance. While the page is being customized they still switch
 * pages, so cards can be set out page after page in one go.
 */
@Composable
private fun PageButtons(key: String, page: Int, modifier: Modifier = Modifier, narrow: Boolean = false, cell: androidx.compose.ui.unit.Dp = if (narrow) 36.dp else 40.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (narrow) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (p in 0 until DashLayouts.PAGES) {
            val on = p == page
            val empty = DashLayouts.state(key, p).value.isEmpty()
            // flat keys (the overhaul): the page shown has a brighter legend and a thin brass bar under it
            val bar = Hud.Amber
            Box(
                Modifier.size(cell).clip(RoundedCornerShape(3.dp))
                    .clickable { DashLayouts.choose(p) }
                    .drawBehind {
                        if (on) {
                            val h = 2.dp.toPx()
                            val inset = 8.dp.toPx()
                            drawRect(bar, topLeft = androidx.compose.ui.geometry.Offset(inset, size.height - h), size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, h))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${p + 1}",
                    color = when { on -> Hud.Text; empty -> Hud.TextFaint; else -> Hud.TextDim },
                    style = LocalExtra.current.legend.copy(fontSize = 17.sp),
                )
            }
        }
    }
}

/**
 * How wide a card is the first time it is added.
 *
 * Most cards are a column wide. The map wants two thirds. The MFDs want the lot: it is two bezels side by side,
 * each with a square display and a column of legends either side, and in one column of a dashboard the buttons
 * come out too small to hit with a thumb — which is the whole point of the card.
 */
private fun defaultWidthOf(c: DashCard) = when (c) {
    DashCard.MFDS -> DashWidth.L
    DashCard.MAP -> DashWidth.M
    // the steerpoint table's six columns
    DashCard.FUEL_PLAN -> DashWidth.M
    else -> DashWidth.S
}

private fun spanOf(w: DashWidth, cols: Int) = when (w) {
    DashWidth.S -> 1
    DashWidth.M -> ceil(cols * 2 / 3.0).toInt().coerceIn(1, cols)
    DashWidth.L -> cols
}

/**
 * The Dashboard on a VR board.
 *
 * A window is as tall as the reading needs; a board is whatever shape the pilot strapped to their thigh, and on a 5:8
 * one the cards ran out halfway down and left the rest of the board blank. So the board is divided rather than
 * filled: the map takes the larger share and the cards scroll in the smaller one, which means every shape — 5:8,
 * 3:4, square, landscape — is used from edge to edge, whatever the data happens to be. A tall board splits top and
 * bottom (the map wants width, the cards are lines of text); a square or landscape one splits left and right.
 *
 * The map is drawn bare rather than in a card: a heading and a rule across the top of it is a line of board spent on
 * something the ☰ already says.
 */
@Composable
private fun BoardDashboard(
    items: List<DashItem>,
    env: MissionEnv,
    d: MapData,
    mapState: MapState,
    mapSel: MapSel?,
    onSel: (MapSel?) -> Unit,
    onOpenTab: (MissionTab) -> Unit,
    tall: Boolean,
    columns: Int,
    boardW: Dp,
    boardH: Dp,
) {
    val hasMap = items.any { it.card == DashCard.MAP } && env.theater != null
    val rest = items.filter { it.card != DashCard.MAP }

    @Composable
    fun Map(modifier: Modifier) = Box(modifier.clip(hudRound(8))) {
        LiveMap(env, d, mapState, mapSel, onSel, Modifier.fillMaxSize(), flightStrip = false, compactControls = true, fillBox = true)
        if (mapSel != null) SelectionCard(env, mapSel, d, Modifier.align(Alignment.BottomStart).padding(start = 6.dp, end = 56.dp, bottom = 6.dp).widthIn(max = 380.dp).fillMaxWidth()) { onSel(null) }
    }

    @Composable
    fun Cards(modifier: Modifier) = Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (columns > 1) SpanMasonry(spans = rest.map { spanOf(it.width, columns) }, columns = columns, spacing = 8.dp) {
            rest.forEach { item -> DashCardContent(item, env, d, mapState, mapSel, onSel, onOpenTab) }
        } else rest.forEach { item -> DashCardContent(item, env, d, mapState, mapSel, onSel, onOpenTab) }
    }

    val pad = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp)
    when {
        !hasMap -> Cards(pad)
        rest.isEmpty() -> Map(pad)
        // the map gets the larger share, because it is the only thing that reads better the more board it is given
        // the cards take what they need up to about half the board and the map takes the rest, so the page is
        // full whether the jet is on the ramp with nothing to report or airborne with everything
        tall -> Column(pad, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Map(Modifier.fillMaxWidth().weight(1f))
            Cards(Modifier.fillMaxWidth().heightIn(max = boardH * 0.46f))
        }
        else -> Row(pad, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Map(Modifier.fillMaxHeight().weight(1f))
            Cards(Modifier.fillMaxHeight().widthIn(max = boardW * 0.42f))
        }
    }
}

/**
 * Masonry with column spans: each card goes to the lowest place where its span fits, so small cards
 * stack beside a wide map instead of leaving a gap under it. Order is kept as far as the layout allows.
 */
@Composable
private fun SpanMasonry(spans: List<Int>, columns: Int, spacing: Dp = 12.dp, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val width = constraints.maxWidth
        val colW = (width - gap * (columns - 1)) / columns
        val heights = IntArray(columns)
        val placed = measurables.mapIndexed { i, m ->
            val span = spans.getOrElse(i) { 1 }.coerceIn(1, columns)
            val w = colW * span + gap * (span - 1)
            val p = m.measure(Constraints.fixedWidth(w))
            // lowest start column; ties go left
            var bestCol = 0
            var bestY = Int.MAX_VALUE
            for (c in 0..columns - span) {
                val y = (c until c + span).maxOf { heights[it] }
                if (y < bestY) { bestY = y; bestCol = c }
            }
            for (c in bestCol until bestCol + span) heights[c] = bestY + p.height + gap
            Triple(p, bestCol, bestY)
        }
        val total = (heights.maxOrNull() ?: 0).let { if (it > 0) it - gap else 0 }
        layout(width, total) { placed.forEach { (p, c, y) -> p.placeRelative(c * (colW + gap), y) } }
    }
}

@Composable
private fun EditBar(item: DashItem, cols: Int, onUp: (() -> Unit)?, onDown: (() -> Unit)?, onWidth: (DashWidth) -> Unit, onHeight: (Int) -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(hudRound(10)).background(Hud.Surface2)
            .border(1.dp, Hud.OutlineStrong, hudRound(10)).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.card.title, color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
        IconBox(Icons.Default.ArrowUpward, "Move up", onUp)
        IconBox(Icons.Default.ArrowDownward, "Move down", onDown)
        if (cols > 1) Segmented(DashWidth.entries.map { it.label }, item.width.ordinal) { onWidth(DashWidth.entries[it]) }
        if (item.card.tall) { Spacer(Modifier.width(4.dp)); Segmented(listOf("▁", "▃", "▅"), item.height) { onHeight(it) } }
        IconBox(Icons.Default.Close, "Remove", onRemove, tint = Hud.Red)
    }
}

@Composable
private fun IconBox(icon: ImageVector, desc: String, onClick: (() -> Unit)?, tint: Color = Hud.Text) { com.bmscompanion.app.ui.theme.Steady {
    Box(
        Modifier.size(34.dp).clip(hudRound(8)).clickable(enabled = onClick != null) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = if (onClick != null) tint else Hud.TextFaint, modifier = Modifier.size(18.dp)) }
} }

/**
 * Compact segmented control (e.g. S/M/L). On screen a hairline frame of keys, the chosen one lit with a thin brass bar
 * along its foot (the review, 2.6: selection is never a fill); paper keeps the filled segment.
 */
@Composable
fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val paper = Hud.onPaper
    val bar = Hud.Amber
    Row(Modifier.clip(hudRound(8)).border(1.dp, Hud.Outline, hudRound(8)), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            Text(
                l,
                Modifier
                    .then(if (paper) Modifier.background(if (on) Hud.Amber else Color.Transparent) else Modifier.drawBehind {
                        if (on) { val h = 2.dp.toPx(); drawRect(bar, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - h), size = size.copy(height = h)) }
                    })
                    .clickable { onSelect(i) }.padding(horizontal = 9.dp, vertical = 5.dp),
                color = if (paper) { if (on) Hud.Bg else Hud.TextDim } else { if (on) Hud.Text else Hud.TextDim },
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun SmallButton(text: String, icon: ImageVector?, primary: Boolean, onClick: () -> Unit) {
    // On screen a key as KeyButton/KeyOutlinedButton draw it: no fill, a hairline edge (brass and a brass legend for
    // the primary one), 48 dp high by finger; paper keeps the filled key.
    val paper = Hud.onPaper
    val fill = if (paper) { if (primary) Hud.Amber else Hud.Surface2 } else Color.Transparent
    val edge = if (paper) { if (primary) Color.Transparent else Hud.Amber.ink(0.55f) } else if (primary) Hud.Amber.ink(0.8f) else Hud.OutlineStrong
    val ink = if (paper) { if (primary) Hud.Bg else Hud.Amber } else if (primary) Hud.Amber else Hud.Text
    val shape = if (paper) hudRound(10) else RoundedCornerShape(3.dp)
    Row(
        Modifier
            .then(if (paper) Modifier else Modifier.heightIn(min = if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 32.dp))
            .clip(shape).background(fill)
            .border(1.dp, edge, shape)
            .clickable(onClick = onClick).padding(horizontal = if (paper) 12.dp else 11.dp, vertical = if (paper) 7.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (paper) ink else Hud.TextDim, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        // on screen the panel's legend (sign-off M7): condensed capitals, caps-centred, as every other key of the app
        if (paper) Text(text, color = ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        else Text(text.uppercase(Locale.US), color = ink, style = LocalExtra.current.legend.copy(fontSize = 13.sp), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun DashCardContent(item: DashItem, env: MissionEnv, d: MapData, mapState: MapState, mapSel: MapSel?, onSel: (MapSel?) -> Unit, onOpenTab: (MissionTab) -> Unit) {
    // Every card reads the merged mission (PlanMerge): the printed briefing, or the save's flight the Planner sent when
    // there is none, with BMS's route and the plan merged in and marked. The map's Plan chip hides the plan on the map
    // only; the cards always show what the pilot is flying with.
    val merged = rememberMerged()
    val brief = merged.briefing
    val l = d.live
    when (item.card) {
        DashCard.MAP -> SectionCard("Live map", accent = Hud.Cyan, trailing = { com.bmscompanion.app.ui.components.TextLink("Full map") { onOpenTab(MissionTab.MAP) } }) {
            val h = when (item.height) { 0 -> 300.dp; 2 -> 640.dp; else -> 440.dp }
            if (env.theater == null) Text("Connect to the BMS PC to load the theater.", color = Hud.TextDim, fontSize = 13.sp)
            else Box(Modifier.fillMaxWidth().height(h).clip(hudRound(10))) {
                LiveMap(env, d, mapState, mapSel, onSel, Modifier.fillMaxSize(), flightStrip = false, compactControls = true)
                if (mapSel != null) SelectionCard(env, mapSel, d, Modifier.align(Alignment.BottomStart).padding(start = 8.dp, end = 64.dp, bottom = 8.dp).widthIn(max = 440.dp).fillMaxWidth()) { onSel(null) }
            }
        }
        DashCard.OWNSHIP -> FlightTiles(l, d.bull, compact = item.width == DashWidth.S)
        DashCard.RWR -> if ((l == null || !l.flying) && !Hud.onPaper) LiveCardIdle("RWR") else SectionCard("RWR", accent = Hud.Green, trailing = { l?.let { Text("${it.rwr.size} emitters", fontSize = 11.sp, color = Hud.TextDim) } }) {
            if (l == null || !l.flying) { NotFlying(); return@SectionCard }
            val max = when (item.height) { 0 -> 220.dp; 2 -> 520.dp; else -> 340.dp }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RwrScope(l, Modifier.widthIn(max = max).fillMaxWidth().aspectRatio(1f)) }
            if (item.height > 0) RwrList(l)
        }
        DashCard.DED -> if ((l == null || !l.flying) && !Hud.onPaper) LiveCardIdle("DED") else SectionCard("DED", accent = Hud.Green) { if (l == null || !l.flying) NotFlying() else DedPanel(l) }
        DashCard.MFDS -> MfdCard(
            l, item.width, onSetup = { env.nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.BMS) },
            // a VR board has nothing to press it with, and is the whole board already
            onFull = if (Kneeboard.on) null else ({ MfdFull.on = true }),
        )
        DashCard.PICTURE -> PictureCard(d.ctcs, d.ownPos, d.ownHdg, d.bull, onPick = { c -> onSel(MapSel.Ctc(c.id)); mapState.flyTo(c.x, c.y, maxOf(mapState.scale, 4f)) })
        DashCard.FUEL -> FuelCard(l, env, d, merged)
        DashCard.TIME -> TimeCard(l, brief)
        DashCard.BULLSEYE -> BullseyeCard(d)
        DashCard.THREATS -> ThreatRingsCard(d, merged) { t -> env.nav.go("m/threat/${android.net.Uri.encode(t.id)}") }
        DashCard.STEERPOINTS -> {
            val stpts = remember(merged) { steerpoints(merged) }
            SteerpointList(stpts, d.ownPos, d.bull, selected = (mapSel as? MapSel.Stp)?.n) { s ->
                onSel(MapSel.Stp(s.n)); mapState.flyTo(s.x!!, s.y!!, maxOf(mapState.scale, 4f)); MapLayers.follow = false
            }
            if (stpts.isEmpty()) EmptyCard(item.card, fillHint("No flight plan yet: PRINT the briefing or save the DTC.", "The flight populated from the Planner has no steerpoints."))
        }
        DashCard.MISSION -> brief?.let {
            Column {
                OverviewCard(it, l?.voice?.flight)
                // Planner mode's flight is the save's too, but the source line says so: nothing to mark
                if (merged.fromSave && merged.plan?.source != com.bmscompanion.app.data.mission.PlanSource.POPULATED) SaveNote(merged)
            }
        } ?: EmptyCard(item.card, fillHint("Press PRINT on the BMS briefing screen."))
        DashCard.AIRBASES -> {
            val bases = airbases(l, merged)
            if (bases.departure == null && bases.arrival == null && bases.alternate == null) EmptyCard(item.card, fillHint("Press PRINT on the BMS briefing screen."))
            else AirbasesCard(env, bases)
        }
        DashCard.COMMS -> brief?.comms?.takeIf { it.isNotEmpty() }?.let { LadderCard(it, l?.uhfFreq ?: 0, merged.presets) }
            ?: EmptyCard(item.card, fillHint(if (merged.fromSave) "Your save holds no comm ladder: press PRINT on the BMS briefing screen." else "Press PRINT on the BMS briefing screen.", "Your save holds no comm ladder."))
        // The weather is a planning figure — the QNH to set, the base to expect on the approach — so it belongs on
        // the page a pilot builds for planning and not only at the foot of the briefing.
        DashCard.WEATHER -> brief?.takeIf { it.weather?.rows?.isNotEmpty() == true }?.let { WeatherCard(it) }
            ?: EmptyCard(item.card, fillHint("Press PRINT on the BMS briefing screen.", wdpNoWeather()))
        DashCard.PRESETS -> if (merged.presets.isNotEmpty()) PresetCard(merged, l?.uhfPreset ?: 0) else EmptyCard(item.card, fillHint("Save the DTC in BMS.", "No presets in your cartridge as saved: Save to DTC in the Planner, then Populate from Planner."))
        // the cockpit kneeboard of this mission to look at (1.4.1); making it is on the Kneeboards page
        DashCard.BOARDS -> CockpitKneeboardCard(env.nav, onOpenTab)
        DashCard.SUPPORT -> SupportCard(rememberSupportAssets(env))
        DashCard.PLAN -> DashPlanCard(merged)
        DashCard.FUEL_PLAN -> FuelPlanCard(merged, env, compact = item.width == DashWidth.S)
    }
}

/** Under the Mission card when the briefing is the save's own: where it came from, and what PRINT adds. */
@Composable
private fun SaveNote(merged: com.bmscompanion.app.data.mission.MergedMission) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        PlanTags(true, false, compact = true)
        Text(
            "From your save" + (merged.saveFile?.let { " $it" } ?: "") + ". PRINT in BMS for the situation, weather, comm ladder and ROE.",
            Modifier.padding(start = 6.dp), fontSize = 11.sp, color = Hud.TextDim,
        )
    }
}

/**
 * The DTC settings card on the Dashboard: what the cartridge carries besides points (the Briefing page's own card),
 * and — where a PC still serves a plan laid over the briefing — what of it the jet does not have yet. Since 1.3.8
 * nothing is laid over a printed briefing (Send to Mission is gone), and Planner mode's populated flight marks nothing as
 * the plan's, so in either mode this is the cartridge's settings.
 */
@Composable
private fun DashPlanCard(merged: com.bmscompanion.app.data.mission.MergedMission) {
    val plan = merged.plan?.takeIf { it.source != com.bmscompanion.app.data.mission.PlanSource.POPULATED }
    val parked = merged.parked
    if (plan == null && merged.settings.isEmpty()) {
        EmptyCard(
            DashCard.PLAN,
            parked?.let { "A plan is set aside: " + (it.note ?: "the briefing is for another flight") + "." }
                ?: fillHint("Save the DTC in BMS: its laser codes, bingo, ALOW and EWS programs show here.", "No settings in your cartridge as saved."),
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (merged.settings.isNotEmpty()) PlanCard(merged)
        if (plan != null) SectionCard(if (merged.settings.none { it.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN }) "Plan" else "Not in the jet", accent = PlanInk, trailing = { PlanTags(true, merged.notInJet.isNotEmpty(), compact = true) }) {
            val sent = listOfNotNull(plan.from?.let { "from " + com.bmscompanion.app.data.mission.PlanMerge.deviceWord(it) }, planClock(plan.id).takeIf { it.isNotEmpty() }).joinToString(", ")
            if (sent.isNotEmpty()) Text("Sent $sent.", fontSize = 12.sp, color = Hud.TextDim)
            if (merged.notInJet.isEmpty()) Text("All of it is in the jet.", fontSize = 13.sp, color = Hud.Green)
            else {
                Text(merged.notInJet.joinToString(" · "), style = LocalExtra.current.monoSmall, color = PlanInk)
                Text("Save to DTC in the Planner, then LOAD in BMS's DTC window.", fontSize = 12.sp, color = Hud.TextDim, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

@Composable
private fun EmptyCard(card: DashCard, text: String) {
    SectionCard(card.title, accent = Hud.TextDim) { Text(text, color = Hud.TextDim, fontSize = 13.sp) }
}

@Composable
private fun NotFlying() = NotIn3DText()

@Composable
fun SmallLink(text: String, onClick: () -> Unit) {
    // brass only on paper: on screen brass is selection and the one primary key (the overhaul's palette)
    Text(text, color = if (Hud.onPaper) Hud.Amber else Hud.TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp))
}

/** Big value with a small label, for glanceable cards. */
@Composable
fun BigStat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Hud.Text, sub: String? = null) {
    Column(modifier.then(if (Hud.onPaper) Modifier.clip(hudRound(10)).background(Hud.Surface2) else Modifier.ruledRow()).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(label, fontSize = 10.sp, color = Hud.Label, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(value, style = LocalExtra.current.mono.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = color, maxLines = 1)
        if (sub != null) Text(sub, fontSize = 11.sp, color = Hud.TextFaint, maxLines = 1)
    }
}

private fun hm(hours: Double): String {
    if (hours.isNaN() || hours.isInfinite() || hours < 0) return "—"
    val min = (hours * 60).roundToInt()
    return String.format(Locale.US, "%d:%02d", min / 60, min % 60)
}

@Composable
private fun FuelCard(l: Live?, env: MissionEnv, d: MapData, merged: com.bmscompanion.app.data.mission.MergedMission) {
    // the bingo the cartridge will set: the plan's when the Planner sent one, else the cartridge's (a WDP key)
    val planned = merged.settings.firstOrNull { it.key == "bingo" }
    val plannedLb = merged.plan?.dtc?.bingoLbs?.takeIf { it > 0 }
    if ((l == null || !l.flying) && planned == null && !Hud.onPaper) { LiveCardIdle("Fuel"); return }
    SectionCard("Fuel", accent = Hud.Amber, trailing = { if (planned?.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN) PlanTags(true, planned.notInJet, compact = true) }) {
        if (l == null || !l.flying) {
            // (a page that said NOT IN 3D needs no dash above the one figure the card has)
            if (!LocalNotIn3DSaid.current) NotFlying()
            // before 3D the plan's bingo is the one figure this card can give
            if (planned != null) KV("Bingo", planned.value + if (planned.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN) " (plan)" else " (DTC)", mono = true, labelWidth = 60.dp,
                color = if (planned.source == com.bmscompanion.app.data.mission.PlanItemSource.PLAN) PlanInk else Hud.Text)
            return@SectionCard
        }
        // in 3D the jet's bingo is the one that counts; a plan that says otherwise is not in the jet
        if (plannedLb != null && l.bingo > 0 && kotlin.math.abs(l.bingo - plannedLb) >= 1) Text(
            "The plan's bingo is $plannedLb lb; the jet has ${l.bingo.toInt()} lb.", fontSize = 11.sp, color = PlanInk, modifier = Modifier.padding(bottom = 6.dp),
        )
        val fuel = l.fuelTotal
        val low = l.bingo > 0 && fuel <= l.bingo
        val ff = l.fuelFlow.coerceAtLeast(1.0)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigStat("TOTAL lb", "%,d".format(Locale.US, fuel.toInt()), Modifier.weight(1f), if (low) Hud.Red else Hud.Green)
            BigStat("OVER BINGO", if (l.bingo > 0) "%+,d".format(Locale.US, (fuel - l.bingo).toInt()) else "—", Modifier.weight(1f), if (low) Hud.Red else Hud.Text)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigStat("ENDURANCE", hm(fuel / ff), Modifier.weight(1f), sub = "at ${"%,d".format(Locale.US, ff.toInt())} pph")
            BigStat("TO BINGO", if (l.bingo > 0) hm((fuel - l.bingo) / ff) else "—", Modifier.weight(1f), if (low) Hud.Red else Hud.Text)
        }
        // fuel to get home at the current ground speed and fuel flow (a pessimistic estimate: cruise burns less)
        // a ship has no fixed position to give a range to
        val home = airbases(l, merged).arrivalIn(env.set)?.takeUnless(::afloat)
        if (home != null && l.gsKts > 50) {
            val dist = rangeNm(l.x, l.y, home.x, home.y)
            val need = dist / l.gsKts * ff
            Spacer(Modifier.height(8.dp))
            KV("Home", "${home.icao ?: home.name} · ${bra(l.x, l.y, home.x, home.y)} nm", mono = true, labelWidth = 60.dp)
            KV("Needed", "≈ ${"%,d".format(Locale.US, need.toInt())} lb (${hm(dist / l.gsKts)} at ${l.gsKts.toInt()} kt)", mono = true, labelWidth = 60.dp,
                color = if (fuel - need < l.bingo * 0.5) Hud.Red else Hud.Text)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (fuel / maxOf(fuel, 7200.0 + l.fuelExternal)).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = if (low) Hud.Red else Hud.Green, trackColor = Hud.Surface3,
        )
    }
}

/** "03:43:00z" → seconds of day. */
fun zuluSeconds(s: String?): Int? {
    val m = Regex("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?").find(s ?: return null) ?: return null
    return m.groupValues[1].toInt() * 3600 + m.groupValues[2].toInt() * 60 + (m.groupValues[3].toIntOrNull() ?: 0)
}

@Composable
private fun TimeCard(l: Live?, b: com.bmscompanion.app.data.mission.Briefing?) {
    val mine = b?.ownFlight(l?.voice?.flight)
        ?: b?.`package`?.firstOrNull { it.callsign == b.overview.flight }
    // a briefing the PC built from a save may have no package table: the flight plan's own times stand in
    fun rowTime(vararg words: String) = b?.steerpoints?.firstOrNull { s -> words.any { w -> s.action?.contains(w, true) == true || s.desc?.contains(w, true) == true } }?.time
    SectionCard("Time & TOT", accent = Hud.Cyan) {
        val now = l?.timeSec?.takeIf { it > 0 }
        // the jet's clock only once there is one: out of 3D the page has said so, and a lone dash says nothing (S11)
        if (now != null || !LocalNotIn3DSaid.current) BigStat("ZULU", now?.let { zulu(it) } ?: "—", Modifier.fillMaxWidth(), Hud.Text)
        val events = listOfNotNull(
            (mine?.takeoff ?: rowTime("Takeoff", "Take off"))?.let { "T/O" to it },
            mine?.push?.let { "PUSH" to it },
            (b?.overview?.tot ?: mine?.target ?: rowTime("Strike", "Attack", "Bomb", "SEAD"))?.let { "TOT" to it },
        )
        if (events.isEmpty()) { Spacer(Modifier.height(6.dp)); Text(fillHint("Press PRINT on the BMS briefing screen for T/O, push and TOT.", "The flight populated from the Planner carries no T/O, push or TOT."), color = Hud.TextDim, fontSize = 12.sp) }
        events.forEach { (label, t) ->
            val sec = zuluSeconds(t)
            val delta = if (now != null && sec != null) ((sec - now + 43200).mod(86400)) - 43200 else null
            Row(Modifier.bandRow().fillMaxWidth().then(if (Hud.onPaper) Modifier.padding(top = 6.dp) else Modifier.padding(vertical = 4.dp)), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(52.dp), fontSize = 12.sp, color = Hud.Label, fontWeight = FontWeight.SemiBold)
                Text(t.removeSuffix("z").removeSuffix("Z"), style = LocalExtra.current.mono, color = Hud.Text, fontWeight = com.bmscompanion.app.ui.components.valueWeight(), modifier = Modifier.weight(1f))
                if (delta != null) {
                    val abs = kotlin.math.abs(delta)
                    val txt = (if (delta >= 0) "in " else "+") + String.format(Locale.US, "%d:%02d", abs / 60, abs % 60)
                    Text(txt, style = LocalExtra.current.mono, color = when { delta < 0 -> Hud.TextFaint; delta < 120 -> Hud.Red; delta < 600 -> Hud.Amber; else -> Hud.Green })
                }
            }
        }
    }
}

@Composable
private fun BullseyeCard(d: MapData) {
    SectionCard("Bullseye", accent = Hud.Cyan) {
        val bull = d.bull
        val own = d.ownPos
        if (bull == null) { Text("No bullseye yet (in 3D, or from the live traffic).", color = Hud.TextDim, fontSize = 13.sp); return@SectionCard }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigStat("YOU FROM BULLS", own?.let { bra(bull.first, bull.second, it.first, it.second) } ?: "—", Modifier.weight(1f), Hud.Cyan)
            BigStat("BULLS FROM YOU", own?.let { bra(it.first, it.second, bull.first, bull.second) } ?: "—", Modifier.weight(1f))
        }
        val nearest = d.ctcs.filter { it.hostile && it.kind in setOf("air", "heli") && !it.isCrew() }
            .minByOrNull { c -> own?.let { rangeNm(it.first, it.second, c.x, c.y) } ?: rangeNm(bull.first, bull.second, c.x, c.y) }
        if (nearest != null) {
            Spacer(Modifier.height(8.dp))
            Text("NEAREST BANDIT", style = LocalExtra.current.overline, color = Hud.LabelFaint)
            Text(
                "${nearest.group ?: nearest.name ?: "Group"} · BULLS ${bra(bull.first, bull.second, nearest.x, nearest.y)} · ${flightLevel(nearest.altFt)}" +
                    (own?.let { " · BRAA ${bra(it.first, it.second, nearest.x, nearest.y)} ${aspect(nearest.hdg, nearest.x, nearest.y, it.first, it.second)}" } ?: ""),
                style = LocalExtra.current.monoSmall.copy(fontSize = 13.sp), color = Hostile,
            )
        }
    }
}

@Composable
private fun ThreatRingsCard(d: MapData, merged: com.bmscompanion.app.data.mission.MergedMission, onThreat: (com.bmscompanion.app.data.Threat) -> Unit) {
    // the rings only: a marker (AWACS, tanker, a friendly) is a pre-planned point, not a threat
    val threats = remember(merged) { preplannedPoints(merged).filter { !it.marker && it.rangeNm > 0 } }
    // each ring names a system: tapping the row opens its Threat Guide entry
    val reference by androidx.compose.runtime.produceState(emptyList<com.bmscompanion.app.data.Threat>()) { value = Repo.threats() }
    val fromPlan = threats.any { it.fromPlan }
    SectionCard("Threat rings", accent = Hostile, trailing = { if (fromPlan) PlanTags(true, threats.any { it.notInJet }, compact = true) }) {
        if (threats.isEmpty()) { Text("No pre-planned threats: set PPTs in the DTC and save it.", color = Hud.TextDim, fontSize = 13.sp); return@SectionCard }
        val own = d.ownPos
        val rows = threats.map { t -> t to own?.let { rangeNm(it.first, it.second, t.x, t.y) } }.sortedBy { (t, r) -> r?.minus(t.rangeNm) ?: 0.0 }
        rows.take(8).forEach { (t, r) ->
            val inside = r != null && r < t.rangeNm
            val entry = threatGuideEntry(t.name, reference)
            Row(Modifier.bandRow().fillMaxWidth().clickable(enabled = entry != null) { entry?.let(onThreat) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                // the name takes what the figures leave, and its marks sit right after it
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.name + if (entry != null) " ›" else "", Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, color = if (inside) Hostile else if (t.cleared) Hud.TextFaint else Hud.Text, maxLines = 1)
                    if (t.fromPlan || t.notInJet) PlanTags(t.fromPlan, t.notInJet, Modifier.padding(start = 6.dp), compact = true)
                    if (t.cleared) ClearedTag(Modifier.padding(start = 6.dp))
                }
                Text("%.0f nm ring".format(Locale.US, t.rangeNm), style = LocalExtra.current.monoSmall, color = Hud.TextDim)
                if (own != null && r != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (inside) "INSIDE" else "%.0f nm out".format(Locale.US, r - t.rangeNm),
                        style = LocalExtra.current.monoSmall.copy(fontWeight = FontWeight.Bold), color = if (inside) Hud.Red else if (r - t.rangeNm < 10) Hud.Amber else Hud.Green,
                    )
                }
            }
        }
    }
}
