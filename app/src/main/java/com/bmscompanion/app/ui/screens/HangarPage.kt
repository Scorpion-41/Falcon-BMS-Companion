package com.bmscompanion.app.ui.screens

import com.bmscompanion.app.ui.components.markBar
import com.bmscompanion.app.ui.components.bandHead
import com.bmscompanion.app.ui.components.BandedRows
import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Surface
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import com.bmscompanion.app.ui.components.SearchField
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.AircraftVariant
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.TheaterLabels
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.app.data.hangar.HangarClient
import com.bmscompanion.app.data.hangar.HangarFigures
import com.bmscompanion.app.data.hangar.HangarHolder
import com.bmscompanion.app.data.hangar.rememberHangar
import com.bmscompanion.app.data.wdp.Engines
import com.bmscompanion.app.data.wdp.PerformanceLoadout
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.HangarCamera
import com.bmscompanion.app.ui.components.HangarView
import com.bmscompanion.app.ui.components.isWide
import com.bmscompanion.app.ui.components.rememberHangarCamera
import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.screens.wdp.LoadoutInks
import com.bmscompanion.app.ui.screens.wdp.LoadoutPreview
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra

/**
 * Where the `hangar?aircraft=&load=&theater=&skin=` route lands: what a link carried (the Arsenal's aircraft page, the
 * Planner's Loadout window, the Briefing's Loadout card; the Command section's flights with their file's theater and
 * the jet's paint), taken once by the page.
 */
object HangarEntry {
    class Link(val aircraft: String, val load: String?, val theater: String?, val skin: Int)

    var link: Link? = null

    /** How a link outside a page's own navigation (the Planner's windows) goes to the Hangar: set by `AppRoot`. */
    var opener: ((aircraft: String, load: String, theater: String, skin: Int) -> Unit)? = null

    /** Each aircraft's last loadout on the page, for this run of the app only (never written anywhere). */
    val lastLoads = HashMap<String, String>()

    fun open(aircraft: String, load: String, theater: String = "", skin: Int = 0) { opener?.invoke(aircraft, load, theater, skin) }

    fun take(): Link? = link.also { link = null }
}

/** The `hangar` route: the Reference section on its Hangar page, on what the link carried. */
@Composable
fun HangarScreen(nav: NavHostController, aircraft: String, load: String, theater: String = "", skin: Int = 0) {
    remember(aircraft, load, theater, skin) {
        if (aircraft.isNotEmpty()) HangarEntry.link = HangarEntry.Link(aircraft, load.ifEmpty { null }, theater.ifEmpty { null }, skin)
        0
    }
    ReferenceScreen(nav, ReferenceTab.HANGAR)
}

/** The Hangar's own preferences: the aircraft on show, each device its own (Reference is not synced: `hangar_` in MissionPrefs). */
/** the aircraft last picked here, per theater (`hangar_aircraft@<theater id>`): a theater never seen opens on its own F-16 */
private fun prefAircraft(theaterId: String) = "hangar_aircraft@$theaterId"

/**
 * Each theater's own F-16, the one the Hangar opens on: the jet its campaigns put the player in where BMS has one of
 * that air arm (Hellas the HAF Block 52+, the Balkans the Aviano Block 40, Israel the Sufa, the Falklands the FAC
 * Block 50), else the USAF F-16CM-52 every theater carries; then any F-16C, then any F-16.
 */
internal fun defaultF16(theaterId: String, list: List<Aircraft>): Aircraft? {
    val own = when (theaterId) {
        "hellas", "hellas-wcp", "lhto" -> listOf("f-16c-b52plus-haf", "f-16c-b52m-haf")
        "balkans", "ef2000-bto" -> listOf("f-16cg-40", "f-16cm-40")
        "israel" -> listOf("f-16i-52plus")
        "falklands" -> listOf("f-16c-50-fac")
        else -> emptyList()
    }
    for (k in own + "f-16cm-52") list.firstOrNull { it.key == k }?.let { return it }
    return list.firstOrNull { it.key.startsWith("f-16c") } ?: list.firstOrNull { it.key.startsWith("f-16") }
}

/**
 * **The Hangar** (Reference's page after Arsenal): an aircraft in 3-D as Falcon BMS draws it — its own model, in one
 * of its skins, with the loadout's pylons, racks and stores on its hardpoints, drawn by the BMS PC ([rememberHangar])
 * and turned, zoomed and tapped here ([HangarView]) — beside the loadout, station by station, and the Planner's
 * weights, drag and performance figures for it ([HangarFigures]). A store tapped in the view picks its station; a
 * station picked in the panel lights its store in the view. Without the PC (or with an older one, or a model it does
 * not have) the panel still works and the view is the Planner's 2-D picture of the jet ([LoadoutPreview], F-16s).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HangarPage(nav: NavHostController) {
    val entry = remember { HangarEntry.take() }
    // the theater a link named holds until another is picked in the section's bar
    val section = Repo.selectedTheater.value
    var linked by rememberSaveable { mutableStateOf(entry?.theater) }
    var sectionThen by rememberSaveable { mutableStateOf(section) }
    if (section != sectionThen) { sectionThen = section; linked = null }
    val theaterId = linked ?: section
    // from the pilot's own BMS where the PC answers (LiveStores), else the bundled data
    val tables by produceState<com.bmscompanion.app.data.wdp.StoreTables?>(null, theaterId, com.bmscompanion.app.data.wdp.LiveStores.version) {
        value = com.bmscompanion.app.data.wdp.LiveStores.tables(theaterId)
    }
    val all = tables?.aircraft
    val weapons = tables?.weapons
    val racks = tables?.racks
    val engines by produceState<Map<Int, com.bmscompanion.app.data.wdp.Engine>?>(null) { value = runCatching { Engines.load() }.getOrNull() ?: emptyMap() }
    // null: the theater's own F-16 ([defaultF16]); a theater change starts again from its own pick
    var key by rememberSaveable(theaterId) { mutableStateOf(entry?.takeIf { it.theater == linked }?.aircraft ?: Repo.getString(prefAircraft(theaterId))) }
    // the loadout a link carried, for its aircraft, once
    val pendingLoad = remember { arrayOf(entry) }
    val everything = all
    val wmap = weapons
    if (everything == null || wmap == null || racks == null) { com.bmscompanion.app.ui.components.LoadingBox(); return }
    val list = remember(everything, theaterId) {
        everything.filter { a -> a.variants.any { theaterId in it.theaters } }.ifEmpty { everything }
    }
    val a = list.firstOrNull { it.key == key } ?: everything.firstOrNull { it.key == key }
        ?: defaultF16(theaterId, list) ?: list.firstOrNull()
    if (a == null) { com.bmscompanion.app.ui.components.EmptyState("No aircraft in this theater's data."); return }
    val v = HangarFigures.variantFor(a, theaterId)
    if (v == null) { com.bmscompanion.app.ui.components.EmptyState("No data for the ${a.name}."); return }
    val lo = remember(a.key, v, wmap, racks) {
        HangarFigures.loadoutOf(a, v, wmap, racks, theaterId).also { l ->
            // a link's loadout (the Planner's window, the Briefing's card, hangar?load=), else the one this aircraft
            // had last in this run of the app, else none: an aircraft picked here starts clean
            val p = pendingLoad[0]
            val text = if (p != null && p.aircraft == a.key) { pendingLoad[0] = null; p.load } else HangarEntry.lastLoads[a.key]
            for (ld in HangarClient.parseLoad(text)) l.set(0, ld.n, ld.key, ld.count)
        }
    }
    // bumped by every change of the loadout: what reads it draws again
    var rev by remember(lo) { mutableIntStateOf(0) }
    var selected by remember(a.key) { mutableIntStateOf(0) }
    var skin by remember(a.key) { mutableIntStateOf(entry?.takeIf { it.aircraft == a.key }?.skin ?: 0) }
    var gearDown by remember(a.key) { mutableStateOf(true) }
    val camera = rememberHangarCamera()
    val loadText = remember(lo, rev) {
        HangarClient.loadText(lo.seats[0].map { (hp, l) -> HangarClient.Load(hp, l.key, l.count) }).also { HangarEntry.lastLoads[a.key] = it }
    }
    val wide = isWide()
    val hangar = rememberHangar(theaterId, a.key, skin, gearDown, loadText, if (wide) 4096 else 2048)
    val changed: () -> Unit = { rev++ }
    val pick: (String) -> Unit = { k ->
        if (k != a.key) {
            key = k
            Repo.putString(prefAircraft(theaterId), k)
            camera.reset()
        }
    }

    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified, letterSpacing = 0.sp)) {
        Column(Modifier.fillMaxSize()) {
            // from the Command section: the file's theater named, and the way back to its flight
            val theaterName by produceState("", linked) { value = linked?.let { Repo.theater(it) }?.let { TheaterLabels.of(it.name) }.orEmpty() }
            HangarBar(if (linked != null) { { nav.popBackStack(); Unit } } else null, theaterName, list, a, hangar, skin, { skin = it }, gearDown, { gearDown = it }, camera, pick)
            val view: @Composable (Modifier) -> Unit = { m ->
                HangarViewArea(a, lo, rev, hangar, camera, selected, m) { hp -> selected = if (hp == selected) 0 else hp }
            }
            val panel: @Composable (Modifier) -> Unit = { m ->
                HangarPanel(nav, a, v, lo, rev, changed, selected, { selected = it }, racks, engines, theaterId, tables?.source.orEmpty(), m)
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    view(Modifier.weight(1f).fillMaxHeight())
                    panel(Modifier.width(370.dp).fillMaxHeight().hudGround())
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val viewH = maxHeight * 0.55f
                    Column(Modifier.fillMaxSize()) {
                        view(Modifier.fillMaxWidth().height(viewH))
                        panel(Modifier.fillMaxWidth().weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * The slim bar over the view, always one row: the aircraft, its skins, the gear, and the view put back. Under 600 dp
 * the skins are one drop-down ("Skin 2 of 6") and the gear and the view are icon keys; wider, the skins are chips while
 * there are up to six of them and they fit beside the rest (an upright tablet with six skins took the gear and view keys off the bar), else the drop-down too.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HangarBar(
    onBack: (() -> Unit)?, theaterName: String, list: List<Aircraft>, a: Aircraft, hangar: HangarHolder, skin: Int, onSkin: (Int) -> Unit,
    gearDown: Boolean, onGear: (Boolean) -> Unit, camera: HangarCamera, onPick: (String) -> Unit,
) {
    val info = hangar.info
    BoxWithConstraints(Modifier.fillMaxWidth().hudGround()) {
        val narrow = maxWidth < 600.dp
        val room = maxWidth
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) HangarChip("‹ Back", false, onBack)
            AircraftPicker(list, a, onPick, if (narrow) Modifier.weight(1f) else Modifier, fill = narrow)
            if (onBack != null && !narrow) Text(theaterName, color = Hud.TextDim, fontSize = 13.sp, maxLines = 1, softWrap = false)
            val skins = info?.skins ?: 1
            if (skins > 1) {
                if (narrow || skins > 6 || room < (560 + (if (onBack != null) 200 else 0) + skins * 84).dp) SkinPicker(skins, skin, onSkin)
                else for (i in 0 until skins) HangarChip("Skin ${i + 1}", skin == i) { onSkin(i) }
            }
            if (info != null && info.gearDown) {
                if (narrow) IconKey(if (gearDown) Icons.Default.FlightLand else Icons.Default.FlightTakeoff, if (gearDown) "Gear down: put it up" else "Gear up: put it down", gearDown) { onGear(!gearDown) }
                else HangarChip(if (gearDown) "Gear down" else "Gear up", gearDown) { onGear(!gearDown) }
            }
            if (narrow) IconKey(Icons.Default.SwapVert, if (camera.invert) "View axis inverted: put it back" else "Invert view axis", camera.invert) { camera.chooseInvert(!camera.invert) }
            else HangarChip("Invert view axis", camera.invert) { camera.chooseInvert(!camera.invert) }
            if (narrow) IconKey(Icons.Default.CenterFocusStrong, "Put the view back", false) { camera.reset() }
            else Row(
                Modifier.height(chipHeight()).clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp))
                    .clickable(onClickLabel = "Put the view back") { camera.reset() }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.CenterFocusStrong, null, tint = Hud.TextDim, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("RESET VIEW", style = LocalExtra.current.legend, color = Hud.TextDim, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** The skins as one drop-down key: "Skin 2 of 6 ▾". */
@Composable
private fun SkinPicker(skins: Int, skin: Int, onSkin: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.height(chipHeight()).clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp))
                .clickable(onClickLabel = "Pick a skin") { open = true }.padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("SKIN ${skin + 1} OF $skins", style = LocalExtra.current.legend, color = Hud.Text, maxLines = 1, softWrap = false)
            Icon(Icons.Default.ArrowDropDown, null, tint = Hud.TextDim)
        }
        DropdownMenu(open, { open = false }) {
            for (i in 0 until skins) DropdownMenuItem(
                { Text("Skin ${i + 1}", color = if (i == skin) Hud.Amber else Hud.Text, fontSize = 14.sp) },
                { open = false; onSkin(i) },
                modifier = Modifier.heightIn(min = 32.dp),
            )
        }
    }
}

/** A square key with an icon, lit amber while [on]. */
@Composable
private fun IconKey(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(chipHeight()).clip(RoundedCornerShape(3.dp))
            .border(1.dp, if (on) Hud.Amber else Hud.OutlineStrong, RoundedCornerShape(3.dp))
            .background(if (on) Hud.Amber.copy(alpha = 0.12f) else Hud.Bg)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (on) Hud.Amber else Hud.TextDim, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun chipHeight() = if (Platform.touchFirst) 44.dp else 34.dp

@Composable
private fun HangarChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(chipHeight()).clip(RoundedCornerShape(3.dp))
            .border(1.dp, if (on) Hud.Amber else Hud.OutlineStrong, RoundedCornerShape(3.dp))
            .background(if (on) Hud.Amber.copy(alpha = 0.12f) else Hud.Bg)
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = LocalExtra.current.legend, color = if (on) Hud.Amber else Hud.TextDim, maxLines = 1, softWrap = false)
    }
}

/**
 * The aircraft on show; a press opens the theater's aircraft in a window with a search at its top (by name, family or
 * key: "f16", "52+", "viper"), grouped by family, the one on show first and lit. The search takes the keyboard at once
 * with a mouse; by finger it waits for a tap, so the keyboard does not cover the list.
 */
@Composable
private fun AircraftPicker(list: List<Aircraft>, a: Aircraft, onPick: (String) -> Unit, modifier: Modifier, fill: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.height(chipHeight()).then(if (fill) Modifier.fillMaxWidth() else Modifier.widthIn(min = 160.dp, max = 320.dp)).clip(RoundedCornerShape(3.dp))
                .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)).clickable { open = true }
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(a.name, color = Hud.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Default.Search, "Find another aircraft", tint = Hud.TextDim, modifier = Modifier.padding(start = 6.dp).size(18.dp))
        }
    }
    if (open) AircraftSearch(list, a, { open = false }) { k -> open = false; onPick(k) }
}

@Composable
private fun AircraftSearch(list: List<Aircraft>, a: Aircraft, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val finger = Platform.touchFirst
    LaunchedEffect(Unit) { if (!finger) runCatching { focus.requestFocus() } }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Hud.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.widthIn(max = 520.dp).heightIn(max = 680.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AIRCRAFT · ${list.size}", style = LocalExtra.current.overline, color = Hud.Head, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.Close, "Close", tint = Hud.TextDim, modifier = Modifier.size(if (finger) 32.dp else 22.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onDismiss))
                }
                Spacer(Modifier.height(8.dp))
                SearchField(q, { q = it }, "Search aircraft (F-16, 52+, MiG-29…)", Modifier.focusRequester(focus))
                Spacer(Modifier.height(6.dp))
                val nq = q.norm()
                val shown = remember(list, nq) {
                    list.filter { nq.isEmpty() || it.name.norm().contains(nq) || it.familyTitle.norm().contains(nq) || it.key.norm().contains(nq) }
                }
                // the family on show first, then the rest as the list has them
                val groups = remember(shown, a.key) {
                    shown.groupBy { it.familyTitle }.entries.sortedBy { if (it.key == a.familyTitle) 0 else 1 }
                }
                if (shown.isEmpty()) Text("Nothing matches \u201c$q\u201d.", color = Hud.TextDim, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                // opened on the aircraft on show (two rows above it in view), back to the top at every search
                val listState = rememberLazyListState(remember {
                    var i = 0
                    var at = 0
                    for ((_, acs) in groups) {
                        i++
                        val k = acs.indexOfFirst { it.key == a.key }
                        if (k >= 0) { at = maxOf(0, i + k - 2); break }
                        i += acs.size
                    }
                    at
                })
                LaunchedEffect(nq) { if (nq.isNotEmpty()) listState.scrollToItem(0) }
                LazyColumn(Modifier.fillMaxWidth(), state = listState) {
                    for ((family, acs) in groups) {
                        item(key = "h|$family") {
                            Text(
                                family.ifBlank { "Other" }.uppercase(), style = LocalExtra.current.overline, color = Hud.LabelFaint,
                                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
                            )
                        }
                        items(acs, key = { "a|" + it.key }) { x ->
                            val on = x.key == a.key
                            Text(
                                x.name,
                                Modifier.fillMaxWidth().heightIn(min = if (finger) 44.dp else 30.dp).clip(RoundedCornerShape(4.dp))
                                    .background(if (on) Hud.Amber.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { onPick(x.key) }.padding(start = 12.dp, top = if (finger) 12.dp else 6.dp, bottom = if (finger) 12.dp else 6.dp),
                                fontSize = 14.sp, color = if (on) Hud.Amber else Hud.Text,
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
 * The view: the 3-D scene when the PC has drawn one, else the Planner's 2-D picture of the jet (an F-16) with one line
 * saying why there is no 3-D, else that line alone. A spinner while the PC works; the help line at the foot.
 */
@Composable
private fun HangarViewArea(
    a: Aircraft, lo: PerformanceLoadout, rev: Int, hangar: HangarHolder, camera: HangarCamera, selected: Int,
    modifier: Modifier, onTap: (Int) -> Unit,
) {
    Box(modifier.hudGround().clip(RoundedCornerShape(0.dp))) {
        val scene = hangar.scene
        if (scene != null && hangar.missing == null) {
            HangarView(scene, hangar.atlas, Modifier.fillMaxSize(), camera, selected) { hp -> onTap(hp) }
            Text(
                if (Platform.touchFirst) "Drag to turn · pinch to zoom · double tap to reset · tap a store"
                else "Drag to turn · wheel to zoom · right-drag to move · double click to put it back · click a store to pick its station",
                fontSize = 11.sp, color = Hud.TextFaint,
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            )
        } else if (!hangar.asking) {
            val why = hangar.missing?.let { m -> hangar.why?.takeIf { it.isNotBlank() } ?: m.line } ?: hangar.error ?: ""
            @Suppress("UNUSED_VARIABLE") val r = rev
            if (a.name.contains("F-16", ignoreCase = true) && lo.stations.isNotEmpty()) {
                Column(Modifier.fillMaxSize().padding(12.dp)) {
                    LoadoutPreview(lo, 0, Modifier.fillMaxWidth().weight(1f), inks = if (Hud.screenLight) LoadoutInks.LIGHT else LoadoutInks.DARK) { hp -> onTap(hp) }
                    if (why.isNotEmpty()) Text(why, fontSize = 12.sp, color = Hud.TextDim, modifier = Modifier.padding(top = 6.dp))
                }
            } else {
                Text(
                    why.ifEmpty { "No 3-D view for the ${a.name}." }, fontSize = 13.sp, color = Hud.TextDim,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 480.dp),
                )
            }
        }
        if (hangar.asking || hangar.loading) {
            CircularProgressIndicator(
                Modifier.align(if (scene == null) Alignment.Center else Alignment.TopEnd).padding(12.dp).size(22.dp),
                color = Hud.Amber, strokeWidth = 2.dp,
            )
        }
        val err = hangar.error
        if (scene != null && err != null) {
            Text(err, fontSize = 12.sp, color = Hud.Caution, modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
        }
    }
}

/** The side panel (under the view on a phone): the loadout station by station, the weights and drag, the performance. */
@Composable
private fun HangarPanel(
    nav: NavHostController, a: Aircraft, v: AircraftVariant, lo: PerformanceLoadout, rev: Int, changed: () -> Unit,
    selected: Int, onSelect: (Int) -> Unit, racks: PerformanceLoadout.Racks?, engines: Map<Int, com.bmscompanion.app.data.wdp.Engine>?,
    theaterId: String, source: String, modifier: Modifier,
) {
    val scroll = rememberScrollState()
    Column(modifier.verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.name, color = Hud.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(listOf(a.familyTitle, a.role).filter { it.isNotBlank() }.joinToString(" · "), color = Hud.TextDim, fontSize = 12.sp)
            }
            Link("ARSENAL PAGE ›") { nav.go(Routes.aircraft(a.key)) }
        }
        Head("Loadout")
        if (source.isNotEmpty()) Note(source)
        val f16 = a.name.contains("F-16", ignoreCase = true)
        @Suppress("UNUSED_VARIABLE") val r = rev
        if (lo.stations.isEmpty()) Text("Falcon BMS's data gives no hardpoints for this aircraft.", fontSize = 12.sp, color = Hud.TextDim)
        BandedRows {
            lo.stations.sortedBy { if (f16) PerformanceLoadout.ORDER.indexOf(it.n).let { i -> if (i < 0) 100 + it.n else i } else it.n }.forEach { s ->
                StationRow(nav, lo, s, f16, selected == s.n, { onSelect(if (selected == s.n) 0 else s.n) }, changed)
            }
        }
        if (lo.stations.isNotEmpty()) Row(Modifier.padding(top = 6.dp)) {
            Link("CLEAR ALL") { lo.clear(); changed() }
        }
        Head("Weight & drag")
        BandedRows { HangarFigures.weights(a, v, lo).forEach { FigureRow(it) } }
        if (lo.mounts.isEmpty() && lo.stations.isNotEmpty()) {
            Note("Pylons and racks are counted for the F-16s only (the Planner's data); this is the stores alone.")
        }
        Head("Performance")
        val eng = engines
        val perf = if (eng == null) null else remember(a.key, v, lo, rev, eng) { runCatching { HangarFigures.performance(eng, a, v, lo, racks, theaterId) }.getOrNull() }
        if (perf != null) {
            Note("Weapon Delivery Planner's figures: standard day at sea level, calm, a 12,000 ft runway, full internal and external fuel at brake release, full afterburner.")
            BandedRows { perf.forEach { FigureRow(it) } }
        } else {
            BandedRows { HangarFigures.specLines(v).forEach { FigureRow(it) } }
            Note("Weapon Delivery Planner's take-off, climb and ceiling figures exist for the F-16 only; these are Falcon BMS's aircraft data.")
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** One station: its number, the store on it (a tap opens the store's Arsenal page), a list of what it takes, a count. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StationRow(
    nav: NavHostController, lo: PerformanceLoadout, s: com.bmscompanion.app.data.Station, f16: Boolean, picked: Boolean,
    onPick: () -> Unit, changed: () -> Unit,
) {
    val load = lo.seats[0][s.n]
    val w = load?.let { lo.weapons[it.key] }
    val req = remember { BringIntoViewRequester() }
    LaunchedEffect(picked) { if (picked) runCatching { req.bringIntoView() } }
    var menu by remember { mutableStateOf(false) }
    val rowH = if (Platform.touchFirst) 48.dp else 40.dp
    Row(
        Modifier.fillMaxWidth().heightIn(min = rowH).bringIntoViewRequester(req).markBar(picked)
            .background(if (picked) Hud.Amber.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent)
            // the whole row picks the station and opens what it takes (a tap on the row did nothing on a tablet)
            .clickable(onClickLabel = "Choose the store") { onPick(); if (!s.fixed && s.weapons.isNotEmpty()) menu = true }.padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (f16) PerformanceLoadout.hpName(s.n) else s.n.toString(), style = LocalExtra.current.mono.copy(fontSize = 13.sp),
            color = if (picked) Hud.Amber else Hud.TextDim, modifier = Modifier.width(30.dp),
        )
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            if (w != null) {
                Text(w.name, color = Hud.Text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Text(if (s.fixed) "Fixed" else "Empty", color = Hud.TextFaint, fontSize = 14.sp)
            s.label.takeIf { it.isNotBlank() }?.let { Text(it, color = Hud.TextFaint, fontSize = 11.sp, maxLines = 1) }
        }
        if (!s.fixed && s.weapons.isNotEmpty()) {
            Box {
                Box(
                    Modifier.size(rowH - 8.dp).clip(RoundedCornerShape(3.dp)).clickable(onClickLabel = "Choose the store") { menu = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.ArrowDropDown, "Choose the store", tint = Hud.TextDim) }
            }
            if (menu) StoreChooser(
                title = "Station " + (if (f16) PerformanceLoadout.hpName(s.n) else s.n.toString()) + (s.label.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                fits = lo.fits(s.n), current = load?.key, onDismiss = { menu = false },
                onArsenal = w?.let { ww -> { menu = false; nav.go(Routes.weapon(ww.key)) } },
            ) { k, max ->
                menu = false
                if (k == null) lo.clearStation(0, s.n) else lo.set(0, s.n, k, max)
                changed()
            }
        }
        if (load != null && !s.fixed) {
            val max = lo.max(s.n, load.key)
            StepKey("−", true) { if (lo.step(0, s.n, -1)) changed() }
            Text("${load.count}", style = LocalExtra.current.mono.copy(fontSize = 14.sp), color = Hud.Text, modifier = Modifier.width(28.dp), maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            StepKey("+", load.count < max) { if (lo.step(0, s.n, 1)) changed() }
        }
    }
}

/**
 * What a station takes, in a window in the middle of the screen (a drop-down beside the panel's right edge ran off the
 * screen, the owner 12-06): Empty first, then each store with how many it carries, the one on it lit; a search at the
 * top when the list is long.
 */
@Composable
private fun StoreChooser(
    title: String, fits: List<Pair<Weapon, Int>>, current: String?, onDismiss: () -> Unit,
    /** the store on the station's Arsenal page, when it has one */
    onArsenal: (() -> Unit)? = null,
    onPick: (String?, Int) -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val finger = Platform.touchFirst
    val rowPad = if (finger) 12.dp else 7.dp
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Hud.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.widthIn(max = 480.dp).heightIn(max = 640.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title.uppercase(), style = LocalExtra.current.overline, color = Hud.Amber, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (onArsenal != null) Text(
                        "ARSENAL PAGE ›", style = LocalExtra.current.overline, color = Hud.Amber,
                        modifier = Modifier.padding(end = 10.dp).clip(RoundedCornerShape(3.dp)).clickable(onClick = onArsenal).padding(horizontal = 6.dp, vertical = if (finger) 10.dp else 4.dp),
                    )
                    Icon(Icons.Default.Close, "Close", tint = Hud.TextDim, modifier = Modifier.size(if (finger) 32.dp else 22.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onDismiss))
                }
                if (fits.size > 10) {
                    Spacer(Modifier.height(8.dp))
                    SearchField(q, { q = it }, "Search stores")
                }
                Spacer(Modifier.height(6.dp))
                val nq = q.norm()
                val shown = remember(fits, nq) { fits.filter { (w, _) -> nq.isEmpty() || w.name.norm().contains(nq) || w.key.norm().contains(nq) } }
                LazyColumn(Modifier.fillMaxWidth()) {
                    if (nq.isEmpty()) item(key = "empty") {
                        Text(
                            "Empty", color = if (current == null) Hud.Amber else Hud.TextDim, fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).clickable { onPick(null, 0) }.padding(start = 12.dp, top = rowPad, bottom = rowPad),
                        )
                    }
                    items(shown, key = { it.first.key }) { (w, max) ->
                        val on = w.key == current
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                .background(if (on) Hud.Amber.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { onPick(w.key, max) }.padding(start = 12.dp, end = 8.dp, top = rowPad, bottom = rowPad),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(w.name, color = if (on) Hud.Amber else Hud.Text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (max > 1) Text("×$max", style = LocalExtra.current.mono.copy(fontSize = 13.sp), color = Hud.TextDim)
                        }
                    }
                    if (shown.isEmpty()) item(key = "none") { Text("Nothing matches.", color = Hud.TextDim, fontSize = 13.sp, modifier = Modifier.padding(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun StepKey(text: String, enabled: Boolean, onClick: () -> Unit) {
    val k = if (Platform.touchFirst) 40.dp else 28.dp
    Box(
        Modifier.size(k).clip(RoundedCornerShape(3.dp)).border(1.dp, if (enabled) Hud.OutlineStrong else Hud.Outline, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) Hud.Text else Hud.TextFaint, fontSize = 15.sp) }
}

@Composable
private fun Head(text: String) {
    Text(
        text.uppercase(), style = LocalExtra.current.overline, color = Hud.Head,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 11.sp, color = Hud.TextFaint, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text(
        text, fontSize = 11.sp, color = Hud.Amber, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

@Composable
private fun FigureRow(l: HangarFigures.Line) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(l.label, fontSize = 13.sp, color = Hud.TextDim, modifier = Modifier.weight(0.46f))
        Text(
            l.value, style = LocalExtra.current.mono.copy(fontSize = 13.sp), color = if (l.warn) Hud.Red else Hud.Text,
            modifier = Modifier.weight(0.54f),
        )
    }
}
