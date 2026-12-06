package com.bmscompanion.bms2d

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.engine.Applier
import com.bmscompanion.bms2d.engine.Install
import com.bmscompanion.bms2d.engine.Looks
import com.bmscompanion.bms2d.engine.MapGen
import com.bmscompanion.bms2d.engine.MapPart
import com.bmscompanion.bms2d.engine.Part
import com.bmscompanion.bms2d.engine.Preview
import com.bmscompanion.bms2d.engine.UpdateCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.prefs.Preferences
import kotlin.system.exitProcess

/** The program: pick the Falcon BMS folder, the styles and maps, preview, Apply, or Restore BMS's own interface. */
fun main() = application {
    val icon = remember { Mockups::class.java.getResourceAsStream("/icon.png")?.use { androidx.compose.ui.graphics.painter.BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) } }
    Window(onCloseRequest = ::exitApplication, title = "${Product.NAME} ${Product.VERSION}", icon = icon,
        state = rememberWindowState(size = DpSize(1480.dp, 920.dp))) { App() }
}

private object Ink {
    val bg = Color(0xFF101214); val panel = Color(0xFF171A1D); val panel2 = Color(0xFF1E2226); val line = Color(0xFF2A2F35)
    val text = Color(0xFFE2E5E9); val dim = Color(0xFF8A929B); val accent = Color(0xFFC4A052); val onAccent = Color(0xFF101214)
    val bad = Color(0xFFE0574F); val good = Color(0xFF7FB77E)
}

private val prefs: Preferences = Preferences.userRoot().node("bms2d-modernization-mod")
private fun readMap(k: String): Map<String, String> = prefs.get(k, "").split('|').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
private fun saveMap(k: String, m: Map<String, String>) = prefs.put(k, m.entries.joinToString("|") { "${it.key}=${it.value}" })

/** BMS's map recoloured, then the kinds drawn from the terrain: id to the name shown. */
private fun mapName(id: String): String = if (id == "original") "BMS's own" else MapGen.KINDS[id]?.first ?: "BMS's own"

/** The 2D maps offered: BMS's own, then BMS Companion's five styles drawn from the terrain. */
private val MAP_CHOICES = listOf("original") + MapGen.KINDS.keys

/** The window's two pages, each applied and restored on its own. */
private enum class Page { STYLE, MAP }

@Composable
internal fun App() {
    val scope = rememberCoroutineScope()
    var path by remember { mutableStateOf(prefs.get("bms", null) ?: Install.detect()?.path ?: "") }
    var style by remember { mutableStateOf(prefs.get("style", Mockups.THEMES[0].id)) }
    var larger by remember { mutableStateOf(prefs.getBoolean("larger", false)) }
    var page by remember { mutableStateOf(if (System.getenv("BMS2D_UIPAGE") == "map" || prefs.get("page", "") == "map") Page.MAP else Page.STYLE) }
    var busy by remember { mutableStateOf(false) }
    val log = remember { mutableStateListOf<String>() }
    var refresh by remember { mutableStateOf(0) }
    val install = remember(path) { File(path).takeIf { it.isDirectory }?.let { Install(it) }?.takeIf { it.looksLikeBms() } }
    val applied = remember(install, refresh) { install?.let { Applier(it).state() } }
    val version = remember(install) { install?.version }
    // the interface folders and the pilot's choices for each (kept between runs)
    val roots = remember(install) { install?.uiRoots.orEmpty() }
    // the family tree: each folder's main theater (the add-on owning the terrain it flies on, the base for Korea's), and
    // the list in families: each main, then its daughters under it
    val mainKey = remember(install) { install?.let { i -> roots.associate { i.keyOf(it) to i.keyOf(i.mainOf(it)) } }.orEmpty() }
    val family: List<Pair<java.io.File?, Boolean>> = remember(install, mainKey) {
        val i = install ?: return@remember emptyList()
        roots.filter { mainKey[i.keyOf(it)] == i.keyOf(it) }.flatMap { m ->
            listOf(m to false) + roots.filter { r -> i.keyOf(r) != i.keyOf(m) && mainKey[i.keyOf(r)] == i.keyOf(m) }.map { it to true }
        }
    }
    // one main-menu picture for every theater (none = each theater's own)
    var menuPicture by remember { mutableStateOf(prefs.get("menupicture", null)?.takeIf { File(it).isFile }) }
    var maps by remember { mutableStateOf(readMap("maps")) }
    // per folder: the drawn maps its terrain allows, and whether it carries a 2D map of its own (worked out once, away
    // from the window's thread)
    val kinds = remember(install) { mutableStateMapOf<String, List<String>>() }
    val ownMap = remember(install) { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(install) {
        val inst = install ?: return@LaunchedEffect
        for (r in inst.uiRoots) {
            ownMap[inst.keyOf(r)] = withContext(Dispatchers.IO) { MapPart.ownsMap(inst, r) }
            kinds[inst.keyOf(r)] = withContext(Dispatchers.IO) { runCatching { MapGen.available(inst, r) }.getOrDefault(emptyList()) }
        }
    }
    var update by remember { mutableStateOf<UpdateCheck.Release?>(null) }
    // Falcon BMS running: its files are in use, so nothing can be applied or restored until it is closed
    var bmsOn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { bmsOn = withContext(Dispatchers.IO) { runCatching { Install.bmsRunning() }.getOrDefault(false) }; kotlinx.coroutines.delay(2000) } }
    LaunchedEffect(Unit) { update = withContext(Dispatchers.IO) { UpdateCheck.newer() } }

    val theme = Mockups.ALL.firstOrNull { it.id == style } ?: Mockups.THEMES[0]
    val allKeys = install?.let { i -> roots.map { i.keyOf(it) } }.orEmpty()
    // the interface: one style for every installed theater (they all load most of their screens from the base: a style
    // for some and not others showed two styles in one window, and a custom layout needs them all)
    val styleOpt = Applier.Options(pictures = menuPicture?.let { p -> allKeys.associateWith { p } }.orEmpty(), largerText = larger)
    // the 2D maps: every folder with a map of its own, each its own choice ("original" = BMS's own)
    val mapped = install?.let { i -> roots.map { i.keyOf(it) } }.orEmpty().filter { ownMap[it] == true }
    fun mapFor(k: String) = (maps[k] ?: "original").let { v -> if (v in kinds[k].orEmpty()) v else "original" }
    val mapOpt = Applier.Options(maps = mapped.associateWith { mapFor(it) }.filterValues { it != "original" })
    val styleFiles = applied?.of(Part.INTERFACE).orEmpty()
    val mapFiles = applied?.of(Part.MAP).orEmpty()
    // after an Apply, as long as nothing is changed, the main button starts BMS instead
    val styleUnchanged = styleFiles.isNotEmpty() && applied?.settings == styleOpt.fingerprint(theme.id)
    val mapWanted = mapOpt.mapFingerprint()
    val mapUnchanged = mapWanted == (applied?.mapSettings ?: "") && (mapFiles.isNotEmpty() || mapWanted.isEmpty())

    fun run(work: (Applier) -> List<String>) {
        val inst = install ?: return
        busy = true; log.clear()
        scope.launch {
            val msgs = withContext(Dispatchers.IO) { work(Applier(inst) { m -> scope.launch { log.add(m) } }) }
            log.addAll(msgs); log.add(DONE); busy = false; refresh++
        }
    }

    var showStatus by remember { mutableStateOf(System.getenv("BMS2D_UISTATUS") == "1") }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Ink.bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Product.NAME, color = Ink.text, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(12.dp))
            Text("${Product.VERSION} · for Falcon BMS ${Product.BMS}", color = Ink.dim, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.weight(1f))
            update?.let { u ->
                Text("Version ${u.version} is available", color = Ink.accent, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp, end = 10.dp))
                SmallBtn("Release page", true) { openPage(u.page) }
            }
        }
        Section("FALCON BMS FOLDER") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicTextField(path, { path = it; prefs.put("bms", it) }, singleLine = true, enabled = !busy,
                    textStyle = TextStyle(color = Ink.text, fontSize = 15.sp), cursorBrush = SolidColor(Ink.accent),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(Ink.panel2).border(1.dp, Ink.line, RoundedCornerShape(4.dp)).padding(horizontal = 12.dp, vertical = 10.dp))
                Btn("Find it", enabled = !busy) { Install.detect()?.let { path = it.path; prefs.put("bms", it.path) } ?: log.add("No Falcon BMS 4.x install found in the registry. Press Browse… and pick its folder.") }
                Btn("Browse…", enabled = !busy) { scope.launch { withContext(Dispatchers.IO) { chooseFolder(path) }?.let { path = it; prefs.put("bms", it) } } }
                Btn("Status", enabled = !busy && install != null) { showStatus = true }
            }
            Spacer(Modifier.height(6.dp))
            when {
                path.isBlank() -> Text("Find it looks for the newest Falcon BMS installed; or press Browse… and pick the folder that holds Bin and Data.", color = Ink.dim, fontSize = 13.sp)
                install == null -> Text("This is not a Falcon BMS folder (no Data\\Art or Bin\\x64\\Falcon BMS.exe).", color = Ink.bad, fontSize = 13.sp)
                else -> {
                    val ok = version?.startsWith(Product.BMS) == true
                    Text(if (ok) "Falcon BMS $version · ${install.theaters.size} theaters" else "Falcon BMS ${version ?: "(version unknown)"}: this mod is made for ${Product.BMS} only.",
                        color = if (ok) Ink.good else Ink.bad, fontSize = 13.sp)
                }
            }
        }
        // the two pages: each says what is in place now
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PageTab("INTERFACE STYLE", when {
                styleFiles.isEmpty() -> "now: BMS's own"
                styleUnchanged -> "now: ${applied?.style}"
                else -> "now: ${applied?.style} · changed, not applied"
            }, page == Page.STYLE, Modifier.weight(1f)) { page = Page.STYLE; prefs.put("page", "style") }
            PageTab("2D MAP", when {
                mapFiles.isEmpty() -> "now: BMS's own map" + if (mapWanted.isNotEmpty()) " · changed, not applied" else ""
                mapUnchanged -> "now: ${applied?.map}"
                else -> "now: ${applied?.map} · changed, not applied"
            }, page == Page.MAP, Modifier.weight(1f)) { page = Page.MAP; prefs.put("page", "map") }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // the choices scroll when the window is short, so Apply and Restore below always show
                val choices = rememberScrollState()
                LaunchedEffect(page) { choices.scrollTo(0) }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.fillMaxSize().padding(end = 18.dp).verticalScroll(choices), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (page == Page.STYLE) {
                            Section("BMS LAYOUT  ·  every window where BMS puts it, restyled") {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    for (t in Mockups.THEMES) StyleCard(t, t.id == style, Modifier.weight(1f)) { if (!busy) { style = t.id; prefs.put("style", t.id) } }
                                }
                            }
                            Section("CUSTOM LAYOUT  ·  BMS's screens laid out anew") {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    for (t in Mockups.CUSTOM) StyleCard(t, t.id == style, Modifier.weight(1f)) { if (!busy) { style = t.id; prefs.put("style", t.id) } }
                                    // the row keeps the BMS layout row's card width
                                    repeat((Mockups.THEMES.size - Mockups.CUSTOM.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            Section("TEXT SIZE  ·  titles, tabs, button labels and values (BMS's Bank Gothic and OCR text); the narrow fonts stay as BMS made them") {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextCard("normal", "Normal", !larger, Modifier.weight(1f), !busy) { larger = false; prefs.putBoolean("larger", false) }
                                    TextCard("larger", "Larger", larger, Modifier.weight(1f), !busy) { larger = true; prefs.putBoolean("larger", true) }
                                }
                            }
                            Section("MAIN MENU PICTURE") {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(menuPicture?.let { File(it).name } ?: "Each theater's own", color = if (menuPicture != null) Ink.accent else Ink.text, fontSize = 13.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    SmallBtn("Choose…", !busy) { scope.launch { withContext(Dispatchers.IO) { choosePicture() }?.let { menuPicture = it; prefs.put("menupicture", it) } } }
                                    if (menuPicture != null) SmallBtn("Each theater's own", !busy) { menuPicture = null; prefs.remove("menupicture") }
                                }
                            }
                            Text("The style is applied to every installed theater: they all load most of their screens from the base interface, so one style keeps every window in one look.",
                                color = Ink.dim, fontSize = 13.sp)
                        } else {
                            Section("MAP STYLE  ·  click one to use it for every theater (each can still pick its own on the right)") {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    for (m in MAP_CHOICES) MapCard(m, mapped.isNotEmpty() && mapped.all { mapFor(it) == m }, Modifier.weight(1f), !busy) {
                                        maps = maps + mapped.filter { m == "original" || m in kinds[it].orEmpty() }.associateWith { m }; saveMap("maps", maps)
                                    }
                                }
                            }
                            Text("The 2D map is the campaign and Tactical Engagement map. Drawn from each theater's own terrain, with only the borders added: " +
                                "BMS draws its own town names over it (its map options). A theater flown on another's terrain shows that theater's map.",
                                color = Ink.dim, fontSize = 13.sp)
                        }
                    }
                    // a scroll bar that can be seen: a 10 dp track, the thumb in the accent while the pointer is on it
                    androidx.compose.foundation.VerticalScrollbar(androidx.compose.foundation.rememberScrollbarAdapter(choices),
                        Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(10.dp).clip(RoundedCornerShape(5.dp)).background(Ink.panel2),
                        style = androidx.compose.foundation.ScrollbarStyle(minimalHeight = 40.dp, thickness = 10.dp, shape = RoundedCornerShape(5.dp),
                            hoverDurationMillis = 200, unhoverColor = Ink.dim.copy(alpha = 0.75f), hoverColor = Ink.accent))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (page == Page.STYLE) {
                        if (styleUnchanged) Btn("Close and run BMS", primary = true, enabled = !busy && install != null) { install?.let { runBms(it) } }
                        else Btn("Apply style", primary = true, enabled = !busy && !bmsOn && install != null) {
                            run { it.apply(theme, Product.VERSION, styleOpt, setOf(Part.INTERFACE)) }
                        }
                        Btn("Restore BMS's own interface", enabled = !busy && !bmsOn && styleFiles.isNotEmpty()) { run { it.restore(setOf(Part.INTERFACE)) } }
                        Spacer(Modifier.weight(1f))
                        Text("The 2D map is not changed here (2D map page).", color = Ink.dim, fontSize = 12.sp)
                    } else {
                        if (mapUnchanged && mapFiles.isNotEmpty()) Btn("Close and run BMS", primary = true, enabled = !busy && install != null) { install?.let { runBms(it) } }
                        else Btn("Apply maps", primary = true, enabled = !busy && !bmsOn && install != null && !mapUnchanged) {
                            run { it.apply(theme, Product.VERSION, mapOpt, setOf(Part.MAP)) }
                        }
                        Btn("Restore BMS's own maps", enabled = !busy && !bmsOn && mapFiles.isNotEmpty()) { run { it.restore(setOf(Part.MAP)) } }
                        Spacer(Modifier.weight(1f))
                        Text("The interface style is not changed here.", color = Ink.dim, fontSize = 12.sp)
                    }
                }
                when {
                    bmsOn -> Text("Falcon BMS is running: close it first. Its files are in use, so nothing can be applied or restored.", color = Ink.bad, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    applied?.written?.isNotEmpty() == true && !busy -> Text("Close this program before you start Falcon BMS (Close and run BMS does both).", color = Ink.dim, fontSize = 12.sp)
                    else -> {}
                }
            }
            // the map page's list: each theater's 2D map
            if (page == Page.MAP) Column(Modifier.width(470.dp).fillMaxHeight()) {
                Text("EACH THEATER'S 2D MAP", color = Ink.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Ink.panel).border(1.dp, Ink.line, RoundedCornerShape(4.dp))) {
                    if (install == null) Text("Choose the Falcon BMS folder first.", color = Ink.dim, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    else LazyColumn(Modifier.fillMaxSize()) {
                        if (ownMap.size < roots.size) item { Text("Finding each theater's map…", color = Ink.dim, fontSize = 13.sp, modifier = Modifier.padding(12.dp)) }
                        // the folders with a map of their own; the theaters each one serves named under it
                        items(family.filter { (r, _) -> ownMap[install.keyOf(r)] == true }) { (root, child) ->
                            val key = install.keyOf(root)
                            val users = roots.filter { r -> ownMap[install.keyOf(r)] != true && install.keyOf(install.mainOf(r)) == key }
                                .flatMap { r -> install.theatersOf(r).map { it.name } }
                            MapRow(
                                title = if (root == null) "Korea KTO" else install.theatersOf(root).joinToString { it.name }.ifEmpty { key },
                                sub = if (users.isEmpty()) "" else "also shown in " + users.joinToString(),
                                child = child && ownMap[mainKey[key]] == true, busy = busy,
                                label = mapName(mapFor(key)) + if (kinds[key] == null) " (finding the maps…)" else "",
                                options = (listOf("original") + kinds[key].orEmpty()).map { it to mapName(it) },
                                onPick = { m -> maps = maps + (key to m); saveMap("maps", maps) },
                            )
                        }
                    }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = Ink.accent, trackColor = Ink.panel2)
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(4.dp)).background(Ink.panel).border(1.dp, Ink.line, RoundedCornerShape(4.dp))) {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                val st = rememberLazyListState()
                LaunchedEffect(log.size) { if (log.isNotEmpty()) st.scrollToItem(log.size - 1) }
                if (log.isEmpty()) Text("Close Falcon BMS first. The interface style and the 2D map are applied separately, each on its own page; " +
                    "each one's Restore puts BMS's own files back at any time without touching the other. While anything is applied, BMS's originals " +
                    "are kept in Tools\\BMS 2D Modernization Mod\\Backup (with a README saying how to restore by hand); restoring deletes them.",
                    color = Ink.dim, fontSize = 13.sp)
                LazyColumn(state = st) { items(log) { Text(it, color = Ink.text, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) } }
            }
        }
    }
    if (showStatus && install != null) StatusPanel(install, applied, busy || bmsOn, onClose = { showStatus = false }) {
        showStatus = false
        run { it.restore(Part.ALL) }
    }
    }
}

/** One of the window's two pages: its name and what is in place now. */
@Composable
private fun PageTab(title: String, now: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(4.dp)).background(if (selected) Ink.panel2 else Ink.panel)
        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Ink.accent else Ink.line), RoundedCornerShape(4.dp))
        .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, color = if (selected) Ink.text else Ink.dim, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Text(now, color = if (selected) Ink.accent else Ink.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * What the install holds now: the interface style and the 2D maps, and every interface folder with what is changed in it
 * (from the apply's record), each folder named by its theaters; and one button that puts every file back to BMS's own.
 */
@Composable
private fun StatusPanel(install: Install, state: Applier.State?, busy: Boolean, onClose: () -> Unit, onRestore: () -> Unit) {
    val written = state?.written.orEmpty().keys
    // each changed file's folder: the theater folder it is inside (the longest match), else the base interface
    val folders = remember(install, written) {
        val roots = install.uiRoots.filterNotNull().map { install.rel(it).trimEnd('\\', '/') + "\\" to it }.sortedByDescending { it.first.length }
        val face = LinkedHashMap<java.io.File?, Int>(); val map = HashSet<java.io.File?>()
        for (r in written) {
            val root = roots.firstOrNull { r.startsWith(it.first, true) }?.second
            if (Part.of(r) == Part.MAP) map += root else face[root] = (face[root] ?: 0) + 1
        }
        install.uiRoots.map { Triple(it, face[it] ?: 0, it in map) }
    }
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
        Column(Modifier.width(640.dp).heightIn(max = 680.dp).clip(RoundedCornerShape(6.dp)).background(Ink.panel).border(1.dp, Ink.line, RoundedCornerShape(6.dp))
            .clickable(enabled = false) {}.padding(20.dp)) {
            Text("Current status", color = Ink.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            val face = state?.of(Part.INTERFACE).orEmpty(); val map = state?.of(Part.MAP).orEmpty()
            Text(if (face.isEmpty()) "Interface: BMS's own." else "Interface: ${state?.style ?: "-"}, applied ${state?.at ?: "-"} (${face.size} files).", color = Ink.dim, fontSize = 13.sp)
            Text(if (map.isEmpty()) "2D maps: BMS's own." else "2D maps: ${state?.map ?: "-"}, applied ${state?.mapAt ?: "-"} (${map.size} files).", color = Ink.dim, fontSize = 13.sp)
            if (written.isNotEmpty()) Text("BMS's originals are in Tools\\BMS 2D Modernization Mod\\Backup.", color = Ink.dim, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(4.dp)).background(Ink.panel2)) {
                items(folders) { (root, n, m) ->
                    val names = install.theatersOf(root).map { it.name }
                    val changed = n > 0 || m
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(RoundedCornerShape(5.dp)).background(if (changed) Ink.accent else Ink.line))
                        Spacer(Modifier.width(10.dp))
                        Text(if (root == null) "Base interface (Korea KTO and every theater without its own)" else names.joinToString().ifEmpty { install.keyOf(root) },
                            color = if (changed) Ink.text else Ink.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(listOfNotNull(if (n > 0) "style · $n files" else null, if (m) "2D map" else null).joinToString(" + ").ifEmpty { "BMS's own" },
                            color = if (changed) Ink.accent else Ink.dim, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Restore everything to BMS's original", primary = true, enabled = !busy && written.isNotEmpty(), onClick = onRestore)
                Spacer(Modifier.weight(1f))
                Btn("Close", onClick = onClose)
            }
        }
    }
}


private const val MAP_SCREEN = "2D map"

/** The log's last line after an apply or a restore. */
private const val DONE = "Done. Close this program before you start Falcon BMS."

/** Windows' folder dialog for the Falcon BMS folder, in a process of its own (no modal dialog on the window's thread). */
private fun chooseFolder(start: String): String? = runCatching {
    val s = start.replace("'", "''")
    val script = "Add-Type -AssemblyName System.Windows.Forms; " +
        "\$f = New-Object System.Windows.Forms.Form -Property @{TopMost=\$true}; " +
        "\$d = New-Object System.Windows.Forms.FolderBrowserDialog; \$d.Description = 'The Falcon BMS folder (the one that holds Bin and Data)'; " +
        "if (Test-Path '$s') { \$d.SelectedPath = '$s' }; " +
        "if (\$d.ShowDialog(\$f) -eq 'OK') { \$d.SelectedPath }"
    val p = ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command", script).redirectErrorStream(true).start()
    val out = p.inputStream.bufferedReader().readText().trim(); p.waitFor()
    out.lines().lastOrNull { it.isNotBlank() && File(it.trim()).isDirectory }?.trim()
}.getOrNull()

/** Windows' own Open dialog for a picture, in a process of its own (no modal dialog on the window's thread). */
private fun choosePicture(): String? = runCatching {
    val script = "Add-Type -AssemblyName System.Windows.Forms; " +
        "\$f = New-Object System.Windows.Forms.Form -Property @{TopMost=\$true}; " +
        "\$d = New-Object System.Windows.Forms.OpenFileDialog; \$d.Title = 'Main menu picture'; " +
        "\$d.Filter = 'Pictures (*.jpg;*.jpeg;*.png;*.bmp)|*.jpg;*.jpeg;*.png;*.bmp'; " +
        "if (\$d.ShowDialog(\$f) -eq 'OK') { \$d.FileName }"
    val p = ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command", script).redirectErrorStream(true).start()
    val out = p.inputStream.bufferedReader().readText().trim(); p.waitFor()
    out.lines().lastOrNull { it.isNotBlank() && File(it.trim()).isFile }?.trim()
}.getOrNull()

/** Starts Falcon BMS's Launcher through Windows' shell (it may ask for administrator rights itself), then closes. */
private fun runBms(install: Install) {
    // the Alternative Launcher when it is installed, else BMS's own; always as administrator: a launcher started without
    // those rights cannot write the theater it is switched to into the registry (BMS's Launcher V3 then closes with a
    // SecurityException), and BMS started from it cannot either
    // (4.38.2's launcher is Launcher\FalconBMS.Launcher.exe; the root Launcher.exe is an old stub; an older install may
    // still carry the Alternative Launcher)
    val dir = File(install.root, "Launcher").listFiles().orEmpty()
    val launcher = dir.firstOrNull { it.name.equals("FalconBMS.Launcher.exe", true) }
        ?: dir.firstOrNull { it.name.equals("FalconBMS_Alternative_Launcher.exe", true) }
        ?: install.root.listFiles()?.firstOrNull { it.name.equals("Launcher.exe", true) } ?: install.exe()
    if (launcher != null) runCatching {
        val p = launcher.absolutePath.replace("'", "''"); val d = launcher.parentFile.absolutePath.replace("'", "''")
        ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", "Start-Process -FilePath '$p' -WorkingDirectory '$d' -Verb RunAs").start().waitFor()
    }
    exitProcess(0)
}

private fun openPage(url: String) { runCatching { ProcessBuilder("cmd", "/c", "start", "\"\"", url).start() } }

/** A theater with a 2D map of its own: its name, the theaters that show the same map, and its map. */
@Composable
private fun MapRow(title: String, sub: String, child: Boolean, busy: Boolean, label: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        if (child) { Spacer(Modifier.width(18.dp)); Box(Modifier.width(2.dp).fillMaxHeight().background(Ink.line)) }
        Row(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, color = Ink.dim, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Drop(label, options, !busy, onPick)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(if (child) Ink.line.copy(alpha = 0.45f) else Ink.line))
}

@Composable
private fun Tick(on: Boolean) {
    Box(Modifier.size(16.dp).clip(RoundedCornerShape(3.dp)).background(if (on) Ink.accent else Color.Transparent)
        .border(1.5.dp, if (on) Ink.accent else Ink.dim, RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
        if (on) Text("✓", color = Ink.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CheckLine(label: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.clickable(enabled = enabled, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Tick(on); Spacer(Modifier.width(8.dp)); Text(label, color = if (on) Ink.text else Ink.dim, fontSize = 13.sp)
    }
}

/** A drop-down: the current choice as a button, the options in a menu. */
@Composable
private fun Drop(label: String, options: List<Pair<String, String>>, enabled: Boolean, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.clip(RoundedCornerShape(3.dp)).background(Ink.panel2).border(1.dp, Ink.line, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled) { open = true }.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text("$label  ▾", color = if (enabled) Ink.text else Ink.dim, fontSize = 12.sp, maxLines = 1)
        }
        DropdownMenu(open, { open = false }, Modifier.background(Ink.panel2)) {
            for ((id, name) in options) DropdownMenuItem(text = { Text(name, color = Ink.text, fontSize = 13.sp) }, onClick = { open = false; onPick(id) })
        }
    }
}

@Composable
private fun Swatch(c: Color, name: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) Ink.text else Color.Transparent, CircleShape)
        .clickable(enabled = enabled, onClick = onClick).padding(4.dp).clip(CircleShape).background(c))
    // the name under the mouse would need a tooltip; the selected one is named beside the row instead
    if (selected) Text(name, color = Ink.dim, fontSize = 11.sp)
}

@Composable
private fun Choice(label: String, selected: Boolean, enabled: Boolean, small: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(if (selected) Ink.panel2 else Ink.panel)
        .border(1.dp, if (selected) Ink.accent else Ink.line, RoundedCornerShape(4.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = if (small) 9.dp else 14.dp, vertical = if (small) 5.dp else 7.dp)) {
        Text(label, color = if (selected) Ink.text else Ink.dim, fontSize = if (small) 12.sp else 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun SmallBtn(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(3.dp)).background(Ink.panel2).border(1.dp, Ink.line, RoundedCornerShape(3.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(label, color = if (enabled) Ink.text else Ink.dim, fontSize = 12.sp)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, color = Ink.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(7.dp))
        content()
    }
}

/** A 2D map style: a piece of Korea's map in it (made by `bms2d mappreviews`), and its name. */
@Composable
private fun MapCard(id: String, selected: Boolean, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val img = remember(id) {
        Mockups::class.java.getResourceAsStream("/mappreviews/$id.png")?.use { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() }
    }
    Column(modifier.clip(RoundedCornerShape(6.dp)).background(if (selected) Ink.panel2 else Ink.panel)
        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Ink.accent else Ink.line), RoundedCornerShape(6.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(3.dp)).background(Ink.panel2)) {
            if (img != null) Image(img, mapName(id), Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        Spacer(Modifier.height(5.dp))
        Text(mapName(id), color = if (selected) Ink.text else Ink.dim, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}

/** A text size: the same piece of a screen drawn at that size (made by `bms2d previews`), and its name. */
@Composable
private fun TextCard(id: String, name: String, selected: Boolean, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val img = remember(id) {
        Mockups::class.java.getResourceAsStream("/textpreviews/$id.png")?.use { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() }
    }
    Column(modifier.clip(RoundedCornerShape(6.dp)).background(if (selected) Ink.panel2 else Ink.panel)
        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Ink.accent else Ink.line), RoundedCornerShape(6.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(6.dp)) {
        // shown pixel for pixel (scaled down it would not show the difference): the piece is cut to the card's width
        Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(3.dp)).background(Ink.panel2)) {
            if (img != null) Image(img, name, Modifier.fillMaxSize(), alignment = Alignment.TopStart, contentScale = ContentScale.None)
        }
        Spacer(Modifier.height(5.dp))
        Text(name, color = if (selected) Ink.text else Ink.dim, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun StyleCard(t: Mockups.Theme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val img = remember(t.id) {
        Mockups::class.java.getResourceAsStream("/previews/${t.id}.png")?.use { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() }
    }
    Column(modifier.clip(RoundedCornerShape(6.dp)).background(if (selected) Ink.panel2 else Ink.panel)
        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Ink.accent else Ink.line), RoundedCornerShape(6.dp))
        .clickable(onClick = onClick).padding(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(3.dp)).background(Color(t.bg))) {
            if (img != null) Image(img, t.name, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(Color(t.accent)))
            Spacer(Modifier.width(8.dp))
            Text(t.name, color = if (selected) Ink.text else Ink.dim, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

@Composable
private fun Btn(label: String, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val bg = when { !enabled -> Ink.panel; primary -> Ink.accent; else -> Ink.panel2 }
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(bg).border(1.dp, if (primary && enabled) Ink.accent else Ink.line, RoundedCornerShape(4.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp)) {
        Text(label, color = when { !enabled -> Ink.dim; primary -> Ink.onAccent; else -> Ink.text }, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
