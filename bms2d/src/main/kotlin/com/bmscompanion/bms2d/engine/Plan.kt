package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.FontGen
import com.bmscompanion.bms2d.Mockups
import com.bmscompanion.bms2d.Mockups.Theme
import com.bmscompanion.bms2d.art.Bundle
import com.bmscompanion.bms2d.art.BundleWriter
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.UiData
import java.io.File

/**
 * What one style changes in one install: every file it writes, keyed by where that file is in the install, with its
 * new content. Made from BMS's own files only ([original] gives the backed-up original of a file once a style has been
 * applied), so applying a style never builds on an earlier one. Nothing is written here.
 */
class Plan(
    val install: Install, defaultTheme: Theme, val original: (File) -> File,
    val originalBytes: (File) -> ByteArray = { original(it).readBytes() },
    val options: Applier.Options = Applier.Options(), val log: (String) -> Unit = {},
    /** Which parts to make: the interface style (screens, fonts, layout, main menu) and/or the 2D maps. */
    val parts: Set<Part> = Part.ALL,
) {
    class BundleEdit {
        val replace: MutableMap<String, Pixels> = com.bmscompanion.bms2d.art.PixelMap()
        val add: MutableMap<String, BundleWriter.NewImage> = com.bmscompanion.bms2d.art.NewImageMap()
        /** A paletted picture's new palette (RGB555): the 2D map's style. */
        val palettes = LinkedHashMap<String, IntArray>()
        /** A paletted picture's new 8-bit pixels, streamed (the 2D map drawn anew). */
        val indexed = LinkedHashMap<String, BundleWriter.Indexed>()
    }

    /** One file to write: [write] puts its new content into the temp file it is given (big bundles never sit in memory). */
    class Output(val target: File, val write: (File) -> Unit)

    /** Bundles by their `.idx` in the install. */
    val bundles = LinkedHashMap<File, BundleEdit>()
    /** Whole files (scripts, fonts) by their place in the install. */
    val files = LinkedHashMap<File, ByteArray>()
    val notes = ArrayList<String>()
    /** A preview drawn in memory: a layout is made for the one folder shown, whoever else shares its screens. */
    var previewOnly = false

    // ---------------------------------------------------------------- whose file, which style

    /** The style of the folder being made now (each part reads it when it starts). */
    var theme: Theme = Looks.custom(defaultTheme, options); private set
    /** The folder being made now ("" = the base interface). */
    var current: String = ""; private set

    private val defaultId = defaultTheme.id
    private val SEP = File.separatorChar
    /** Each ticked folder's style: its own choice, else the default, with the accent and corners chosen. */
    fun themeFor(key: String): Theme = Looks.custom(Mockups.ALL.firstOrNull { it.id == options.styles[key] } ?: Mockups.ALL.first { it.id == defaultId }, options)
        .let { t -> if (layoutDecided) t.copy(layout = installLayout) else t }

    /**
     * The custom layout of the whole install, or none: it rearranges screens every theater shares (the base's main menu,
     * mode screens, campaign toolbar…), so it is used only when every interface folder is ticked with the same custom
     * layout; else every folder keeps BMS's layout in its style's colours. A layout used by some folders and not others
     * put one folder's buttons at the other's places (Israel's dock tiles at the base's column positions).
     */
    private var installLayout: String? = null
    private var layoutDecided = false
    private val restylers = HashMap<String, Restyler>()
    fun restylerFor(key: String): Restyler = restylers.getOrPut(key) { Restyler(themeFor(key)) }

    fun selected(key: String?): Boolean = key != null && (options.roots == null || key in options.roots)


    private val rootPaths: List<Pair<String, String>> by lazy {
        install.uiRoots.filterNotNull().map { it.canonicalPath.lowercase().trimEnd(SEP) + SEP to install.keyOf(it) }.sortedByDescending { it.first.length }
    }
    private val dataPath by lazy { install.data.canonicalPath.lowercase().trimEnd(SEP) + SEP }

    /**
     * The interface folder a file belongs to: a theater's own folder when it is inside one, else the base ("") when it is
     * under Data; null outside. A file is restyled only by its own folder, with that folder's style, and only when that
     * folder is ticked: a theater without its own copy of a screen shows the base interface's, as BMS does.
     */
    fun ownerOf(f: File): String? {
        val p = f.canonicalPath.lowercase()
        rootPaths.firstOrNull { p.startsWith(it.first) }?.let { return it.second }
        return if (p.startsWith(dataPath)) "" else null
    }
    /** Whether [f] is the folder being made now's own. */
    fun owns(f: File): Boolean = ownerOf(f) == current

    /** A bundle's edits; a bundle of a folder not ticked is never edited (its edits go nowhere). */
    fun bundle(idx: File): BundleEdit = if (!selected(ownerOf(idx))) BundleEdit() else bundles.getOrPut(idx.canonicalFile) { BundleEdit() }

    /** A whole file to write, when its folder is ticked. */
    fun putFile(f: File, bytes: ByteArray) { if (selected(ownerOf(f))) files[f.canonicalFile] = bytes }

    /** Regions of TGA files to repaint, by the TGA's place in the install. */
    class TgaEdit { val regions = LinkedHashMap<String, Pair<IntArray, Pixels>>()
        fun put(r: UiData.Region, px: Pixels) { regions.putIfAbsent("${r.x},${r.y},${r.w},${r.h}", intArrayOf(r.x, r.y, r.w, r.h) to px) } }
    val tgas = LinkedHashMap<File, TgaEdit>()
    fun tga(at: File): TgaEdit = if (!selected(ownerOf(at))) TgaEdit() else tgas.getOrPut(at.canonicalFile) { TgaEdit() }

    /** The buttons' pictures each restyled script gives a hover picture to (by the script's place). */
    val hovers = HashMap<File, Set<String>>()
    /** The buttons' pictures each restyled script gives a pressed picture to. */
    val downs = HashMap<File, Set<String>>()

    /** The interface as BMS sees it from one theater's folder (null = the base), read from the originals. */
    fun ui(theaterRoot: File?) = uis.getOrPut(theaterRoot?.canonicalPath?.lowercase() ?: "") { UiData(install.root, theaterRoot = theaterRoot, original = original) }
    private val uis = HashMap<String, UiData>()

    /** Runs every part over every ticked interface folder of the install, each with its own style. */
    fun make(): Plan {
        val face = Part.INTERFACE in parts
        if (face) Fonts.addTo(this)
        if (face) run {
            val keys = install.uiRoots.map { install.keyOf(it) }
            val wanted = keys.filter { selected(it) }.map { themeFor(it).layout }.toSet()
            installLayout = if (previewOnly) themeFor(current).layout
                else wanted.singleOrNull()?.takeIf { keys.all { k -> selected(k) && themeFor(k).layout == it } }
            layoutDecided = !previewOnly
            if (!previewOnly && installLayout == null && wanted.any { it != null })
                notes += "Custom layout left out: it rearranges screens every theater shares, so it needs every theater ticked (All) with the same custom style. The style was applied with BMS's layout."
        }
        // every script each folder loads (its own copy, else the base one), and which folders load it — every folder,
        // ticked or not: a hover line in a shared script must find its picture in each of them
        val views = LinkedHashMap<File, MutableList<File?>>()
        if (face) for (root in install.uiRoots) {
            val ui = ui(root)
            for (f in com.bmscompanion.bms2d.Refs.scripts(ui)) {
                if (f.name.equals("Main_Win.scf", true)) continue
                val at = ui.locate(ScreensPart.relOf(f)) ?: continue
                views.getOrPut(at.canonicalFile) { ArrayList() } += root
            }
        }
        for (root in install.uiRoots.filter { selected(install.keyOf(it)) }) {
            val key = install.keyOf(root)
            current = key; theme = themeFor(key)
            val name = install.theatersOf(root).joinToString { it.name }.ifEmpty { if (root == null) "base interface" else key }
            val folderUi = ui(root)
            if (Part.MAP in parts) {
                val map = options.maps[key] ?: "original"
                if (map != "original") { log("2D map: $name"); runCatching { MapPart(this, folderUi, root, map).addTo() }
                    .onFailure { notes += "2D map ($name) left as it is: ${it.message}" } }
            }
            if (!face) continue
            log("Screens: $name (${theme.name})")
            val rs = restylerFor(key)
            runCatching { ScreensPart(this, root, folderUi, rs).addTo(views) }.onFailure { notes += "Screens ($name) left as they are: ${it.message}" }
            runCatching { ToolbarPart(this, folderUi, rs).addTo() }.onFailure { notes += "Toolbars ($name) left as they are: ${it.message}" }
            // a custom layout: its pictures, then its moves over the scripts just written
            Layouts.of(theme.layout)?.let { l ->
                // every folder that loads a script the layout rewrites (ticked or not) must find the layout's pictures in
                // a ticked folder's bundle, where they are then made: else that theater's buttons would be missing
                val viewers = l.edits.map { it.script }.distinct().mapNotNull { folderUi.locate(it) }.filter { owns(it) }
                    .flatMap { views[it.canonicalFile].orEmpty() }.distinct()
                // (a picture the folder does not have at all is no reason: BMS shows nothing there either)
                val blocked = if (previewOnly) emptyList() else viewers.filter { v -> l.sources.any { s -> ui(v).bundleOf(s)?.let { !selected(ownerOf(it)) } == true } }
                // only ticked folders are ever written: when an unticked theater loads these screens with picture files of
                // its own, the layout is left out (BMS's layout in the style's colours, the main menu too) and one line says
                // how to have it
                if (blocked.isNotEmpty()) {
                    theme = theme.copy(layout = null)
                    if (notes.none { it.startsWith("Custom layout") }) notes += "Custom layout left out: theaters you did not tick use the same screens, so the style was applied with BMS's layout. Tick All to have the custom layout."
                }
                else runCatching {
                    for (v in viewers.ifEmpty { listOf(root) }) ToolbarPart(this, ui(v), rs).addLayout(l, anyTicked = true)
                    LayoutPart(this, root, l.edits).addTo()
                }.onFailure { notes += "Layout ($name) left as BMS's: ${it.message}" }
            }
            runCatching { MainMenuPart(this, folderUi, root, options.pictures[key]?.let { File(it) }).addTo() }
                .onFailure { notes += "Main menu ($name) left as it is: ${it.message}" }
        }
        return this
    }

    /**
     * Every file to write. A bundle is two outputs: its new index, and its `.rsc` written as the original bytes
     * ([originalLength] of them, read from the file itself, whose start they are) with the original header [originalHead]
     * and the new data after them.
     */
    fun outputs(originalHead: (File) -> ByteArray, originalLength: (File) -> Long): List<Output> {
        val out = ArrayList<Output>()
        // (a file whose new content is BMS's own, or a bundle or TGA with nothing to change, is not written at all)
        for ((f, bytes) in files) if (!bytes.contentEquals(runCatching { originalBytes(f) }.getOrNull())) out += Output(f) { it.writeBytes(bytes) }
        for ((at, edit) in tgas) if (edit.regions.isNotEmpty()) out += Output(at) { it.writeBytes(com.bmscompanion.bms2d.art.Tga.patch(original(at).readBytes(), edit.regions.values.toList())) }
        for ((idx, edit) in bundles) {
            if (edit.replace.isEmpty() && edit.add.isEmpty() && edit.palettes.isEmpty() && edit.indexed.isEmpty()) continue
            val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
            // made when its index is written and let go once its .rsc is (held for every bundle at once, the new
            // pictures of a whole install outgrew the heap)
            var held: BundleWriter.Built? = null
            fun built(): BundleWriter.Built = held ?: run {
                val src = Bundle.read(original(idx), rsc) ?: error("unreadable bundle ${install.rel(idx)}")
                BundleWriter.plan(src, edit.replace, edit.add.values.toList(), originalLength(rsc), edit.palettes, edit.indexed)
            }.also { held = it }
            out += Output(idx) { it.writeBytes(built().idx) }
            out += Output(rsc) { try { BundleWriter.writeRsc(rsc, originalHead(rsc), built(), it) } finally { held = null } }
        }
        return out
    }
}

/**
 * The two things this program changes, each applied and restored on its own: the interface style (every screen,
 * font, toolbar, layout and main-menu file) and the 2D maps (only the `CampMap` bundles, which nothing else writes).
 */
enum class Part {
    INTERFACE, MAP;
    companion object {
        val ALL: Set<Part> = entries.toSet()
        /** Which part a written file (its path in the install) belongs to. */
        fun of(rel: String): Part = if (File(rel).nameWithoutExtension.equals("campmap", true)) MAP else INTERFACE
    }
}

/**
 * The 2D fonts of the base `Data\Art\Fonts` (no theater carries its own) that a Windows face draws better at one bit a
 * pixel ([FontGen.replaced]: the Arial and OCR sizes), each glyph at the original's exact width. BMS's condensed pixel
 * fonts (Zurich, Haettenschweiler, Bank Gothic) stay as they are: no face narrowed to their widths reads as well.
 */
object Fonts {
    fun addTo(p: Plan) {
        val dir = File(p.install.data, "Art").listFiles()!!.firstOrNull { it.name.equals("Fonts", true) } ?: return
        dir.listFiles()!!.filter { it.extension.equals("bft", true) && FontGen.replaced(it.name) }.forEach { f ->
            runCatching { p.files[f.canonicalFile] = FontGen.bytes(p.original(f), larger = p.options.largerText) }.onFailure { p.notes += "font ${f.name} left as it is: ${it.message}" }
        }
    }
}
