package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Bft
import com.bmscompanion.bms2d.art.Bundle
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.Script
import com.bmscompanion.bms2d.art.Tga
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/**
 * The BMS 2D tools. Everything reads the Falcon BMS folder given and writes only into the output folder. Where a
 * command takes <BMS folder>, the word bms stands for the folder in the environment variable BMS2D_BMS.
 *
 *   inventory <BMS folder> <out.txt>            every screen list, script, bundle, picture and font of the 2D interface
 *   fonts <BMS folder> <out folder>             each .bft as a PNG sheet (the glyphs as BMS stores them)
 *   bundle <file.idx> <out folder> [regex]      a bundle's pictures as PNG
 *   applytest <copy> <real BMS folder> <out>   apply, switch, restore on a copy (BMS2D_COPY = the copy's path)
 *   mockups <BMS folder> <out folder>           the candidate styles on the main menu and the campaign screen
 *   screen <BMS folder> <out.png> <script>…     BMS's scripts drawn in order onto one 1920 x 1080 picture (art_fhd… paths)
 */
fun main(raw: Array<String>) {
    // "bms" stands for the folder in BMS2D_BMS (a path with spaces cannot pass through Gradle --args)
    val args = raw.map { if (it == "bms") System.getenv("BMS2D_BMS") ?: error("set BMS2D_BMS to the Falcon BMS folder") else it }.toTypedArray()
    val cmd = args.getOrNull(0)
    when (cmd) {
        "inventory" -> Inventory.run(File(args[1]), File(args[2]))
        "fonts" -> fonts(File(args[1]), File(args[2]))
        "bundle" -> bundle(File(args[1]), File(args[2]), args.getOrNull(3))
        "screen" -> screen(File(args[1]), File(args[2]), args.drop(3))
        "mockups" -> Mockups.run(File(args[1]), File(args[2]))
        "fontcompare" -> fontCompare(File(args[1]), File(args[2]), File(args[3]))
        "uishot" -> uiShot(File(args[1]))
        "mapsample" -> MapSample.run(File(args[1]), File(args[2]))
        "mappalette" -> MapPalette.run(File(args[1]), File(args[2]))
        "flags" -> FlagSurvey.run(File(args[1]), File(args[2]))
        "fontlab" -> FontLab.run(File(args[1]), File(args[2]), args.drop(3).map { it.lowercase() })
        "allscreens" -> exitProcess(com.bmscompanion.bms2d.engine.AllScreens.run(File(System.getenv("BMS2D_COPY") ?: args[1]), File(args[2]), (args.getOrNull(3)?.toIntOrNull() ?: 1) - 1))
        "mapkinds" -> MapKinds.run(File(args[1]), File(args[2]), args.getOrNull(3)?.toIntOrNull(), args.getOrNull(4)?.toIntOrNull())
        "updatecheck" -> println(com.bmscompanion.bms2d.engine.UpdateCheck.newer(args.getOrElse(1) { Product.TAG_PREFIX }, args.getOrElse(2) { Product.VERSION })?.let { "${it.version} ${it.page}" } ?: "nothing newer")
        "previewtest" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1]))
            val opt = com.bmscompanion.bms2d.engine.Applier.Options(roots = setOf(""), rounded = args.getOrNull(4) == "rounded", accent = args.getOrNull(5) ?: "style")
            val t0 = System.currentTimeMillis()
            val p = com.bmscompanion.bms2d.engine.Preview(inst, null, Mockups.THEMES[(args.getOrNull(6)?.toIntOrNull() ?: 1) - 1], opt).also { it.build { } }
            println("plan ${System.currentTimeMillis() - t0} ms"); println(p.probe("MAIN_SCRN"))
            for (sc in args[3].split(",")) p.screen(sc.replace("_", " ")).png(File(args[2].replace(".png", "-" + sc + ".png"))); println(p.lastLog.lines().distinct().take(15).joinToString("\n")); p.close(); println("preview -> ${args[2]}")
        }
        // apply <BMS folder> <style id> [accent=…,rounded=true,larger=true,map=gen-topo]   restore <BMS folder>
        "apply" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1]))
            val kv = args.getOrNull(3)?.split(",")?.filter { '=' in it }?.associate { it.substringBefore('=') to it.substringAfter('=') } ?: emptyMap()
            val opt = com.bmscompanion.bms2d.engine.Applier.Options(accent = kv["accent"] ?: "style", rounded = kv["rounded"] == "true",
                largerText = kv["larger"] == "true", roots = kv["roots"]?.split("+")?.map { if (it == "base") "" else it }?.toSet(), maps = kv["map"]?.let { m -> mapOf("" to m) } ?: emptyMap())
            val theme = Mockups.ALL.first { it.id == args[2] }
            com.bmscompanion.bms2d.engine.Applier(inst) { println(it) }.apply(theme, Product.VERSION, opt).forEach(::println)
            println("peak heap " + java.lang.management.ManagementFactory.getMemoryPoolMXBeans().filter { it.type == java.lang.management.MemoryType.HEAP }.sumOf { it.peakUsage.used } / 1048576 + " MB")
        }
        // fontwidths <BMS folder>: each font's text width, original against the new one, on typical strings
        "fontwidths" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1])); val ap = com.bmscompanion.bms2d.engine.Applier(inst)
            val dir = File(inst.root, "Data\\Art\\Fonts")
            val samples = listOf("Takeoff", "MISSION SCHEDULE", "10:00:00", "Not available", "Realistic", "TR_BMS_01_GroundOPS", "Dedicated IVC Password")
            fun w(b: com.bmscompanion.bms2d.art.Bft, s: String) = s.sumOf { c -> b.glyphs.getOrNull(c.code - b.first)?.let { it[1] + it[2] + it[3] } ?: 0 }
            for (f in dir.listFiles()!!.filter { it.extension.equals("bft", true) }.sortedBy { it.name }) {
                val o = com.bmscompanion.bms2d.art.Bft.read(ap.original(f)) ?: continue
                val n = com.bmscompanion.bms2d.art.Bft.read(File.createTempFile("bft", ".bft").also { it.writeBytes(FontGen.bytes(ap.original(f))) }) ?: continue
                println("${f.name.padEnd(16)} h${o.height} kern=${o.kern.size / 6} " + samples.joinToString(" ") { "${w(o, it)}/${w(n, it)}" })
            }
        }
        // fontsheet <BMS folder> <out.png> [larger]: every font, BMS's original line above the new one, enlarged 2x
        "fontsheet" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1])); val ap = com.bmscompanion.bms2d.engine.Applier(inst)
            val fonts = File(inst.root, "Data\\Art\\Fonts").listFiles()!!.filter { it.extension.equals("bft", true) }.sortedBy { it.name.lowercase() }
            val sample = "In an effort Intelligence IVC Il li 1I|  P |Takeoff| Role | PKG |Status   Day 1, 1:00:00 Z (10:00:00 LT)   Trees Range (8-32KM)"
            val ui = com.bmscompanion.bms2d.art.UiData(inst.root, original = ap::original)
            val r = com.bmscompanion.bms2d.art.ScreenRender(ui, 1100, fonts.size * 2 * 30 + 20)
            r.canvas.argb.fill(0xFF22272C.toInt()); var y = 6
            val tmp = File.createTempFile("bms2d", ".bft")
            val larger = args.getOrNull(3) == "larger"
            for (f in fonts) {
                val a = com.bmscompanion.bms2d.art.Bft.read(ap.original(f)) ?: continue
                tmp.writeBytes(FontGen.bytes(ap.original(f), larger = larger)); val b = com.bmscompanion.bms2d.art.Bft.read(tmp)!!
                r.text(a, f.nameWithoutExtension, 4, y, 0xFF8A929B.toInt()); r.text(a, sample, 110, y, -1); y += a.height + 4
                r.text(b, "new", 4, y, 0xFF6F9FBA.toInt()); r.text(b, sample, 110, y, 0xFFE8EBEE.toInt()); y += b.height + 10
            }
            val s = r.canvas; val big = com.bmscompanion.bms2d.art.Pixels(s.width * 2, y * 2)
            for (yy in 0 until big.height) for (xx in 0 until big.width) big.argb[yy * big.width + xx] = s.argb[(yy / 2) * s.width + xx / 2]
            big.png(File(args[2]))
            fonts.forEach { println(FontGen.make(ap.original(it), larger = larger).second) }
        }
        // mappiece <BMS folder> <out.png> <kind>…: the middle of the base 2D map in each kind, as written (from the originals)
        // mapcheck <BMS folder>: the installed 2D map bundle as BMS will read it (entry, sizes, palette, a piece as written)
        "mapcheck" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1]))
            val ui = com.bmscompanion.bms2d.art.UiData(inst.root)
            val idx = ui.bundleOf(com.bmscompanion.bms2d.engine.MapPart.MAP)!!
            val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
            val b = com.bmscompanion.bms2d.art.Bundle.read(idx, rsc)!!
            val hdr = java.nio.ByteBuffer.wrap(rsc.inputStream().use { s -> ByteArray(8).also { s.read(it) } }).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val idxHdr = java.nio.ByteBuffer.wrap(idx.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            println("idx ${idx.length()} B, header size ${idxHdr.getInt(0)} (+8 = ${idxHdr.getInt(0) + 8}), version ${idxHdr.getInt(4)}")
            println("rsc ${rsc.length()} B, header size ${hdr.getInt(0)} (+8 = ${hdr.getInt(0).toLong() + 8}), version ${hdr.getInt(4)}")
            for (e in b.images) {
                val end = 8L + e.offset + e.width.toLong() * e.height * (if (e.paletted) 1 else 2)
                println("${e.name} ${e.width}x${e.height} flags 0x${e.flags.toString(16)} offset ${e.offset} pal ${e.paletteSize}@${e.paletteOffset} end $end ${if (end > rsc.length()) "PAST END" else "ok"}")
            }
        }
        // screens <BMS folder> <out dir> <style id | original> [Screen_name,…]: whole screens (Preview.SCREENS) drawn offline
        "screens" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1]))
            val orig = args[3] == "original"
            com.bmscompanion.bms2d.engine.Layouts.of(Mockups.ALL.firstOrNull { it.id == args[3] }?.layout)?.nav?.buttons?.forEach { (k, v) -> println("nav $k centre ${v[0] + v[2] / 2},${v[1] + v[3] / 2}") }
            if (args.getOrNull(4) == "nav") return
            val theme = Mockups.ALL.firstOrNull { it.id == args[3] } ?: Mockups.THEMES[2]
            // BMS2D_ROOT = part of a theater folder's key (e.g. "Israel"): that folder's screens
            val root = System.getenv("BMS2D_ROOT")?.let { k -> inst.uiRoots.firstOrNull { it != null && inst.keyOf(it).contains(k, true) } }
            val p = com.bmscompanion.bms2d.engine.Preview(inst, root, theme, com.bmscompanion.bms2d.engine.Applier.Options(roots = setOf(inst.keyOf(root)), largerText = System.getenv("BMS2D_LARGER") == "1"))
            if (!orig) p.build { }
            val names = args.getOrNull(4)?.split(",")?.map { it.replace("_", " ") } ?: com.bmscompanion.bms2d.engine.Preview.SCREENS.map { it.first }
            for (n in names) p.screen(n, original = orig).png(File(args[2], "${args[3]}-${n.replace(" ", "_")}.png"))
            println(p.lastLog.lines().distinct().filter { it.isNotBlank() }.take(20).joinToString("\n")); p.close()
        }
        // mappreviews <BMS folder> <out dir>: the program's 2D map cards (resources/mappreviews): a 1280 x 960 piece of the
        // base map (BMS2D_AT=x,y, else round Seoul) in BMS's own and every drawn style, halved
        "mappreviews" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1]))
            for (k in listOf("original") + com.bmscompanion.bms2d.engine.MapGen.KINDS.keys) {
                val t0 = System.currentTimeMillis()
                val px = com.bmscompanion.bms2d.engine.Preview.map(inst, null, k, false, 800, 600) ?: continue
                val img = Draw.image(px)
                val s = org.jetbrains.skia.Surface.makeRasterN32Premul(400, 300)
                s.canvas.drawImageRect(img, org.jetbrains.skia.Rect.makeWH(800f, 600f), org.jetbrains.skia.Rect.makeWH(400f, 300f), org.jetbrains.skia.SamplingMode.MITCHELL, null, true)
                val bytes = s.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
                File(args[2]).mkdirs(); File(args[2], "$k.png").writeBytes(bytes)
                px.png(File(args[2], "full-$k.png"))
                println("$k ${System.currentTimeMillis() - t0} ms")
            }
        }
        "mappiece" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1]))
            for (k in args.drop(3)) com.bmscompanion.bms2d.engine.Preview.map(inst, null, k, true, 900, 500)?.png(File(args[2].replace(".png", "-$k.png")))
        }
        // piccheck <BMS folder> <name>…: each picture's size, bundle, colours, busyness and kind (from the originals)
        "piccheck" -> {
            val inst = com.bmscompanion.bms2d.engine.Install(File(args[1])); val ap = com.bmscompanion.bms2d.engine.Applier(inst)
            val ui = com.bmscompanion.bms2d.art.UiData(inst.root, original = ap::original)
            val rs = com.bmscompanion.bms2d.engine.Restyler(Mockups.THEMES[2])
            val names = if (args.getOrNull(2) == "bg") Refs.scripts(ui).flatMap { f -> var c = ""; var pic: String? = null; val out = ArrayList<String>()
                for (l in com.bmscompanion.bms2d.art.Script.read(f)) { if (l.token in com.bmscompanion.bms2d.art.ScreenRender.CONTROLS) { c = l.token; pic = null }
                    if (c != "[TILE]" && c != "[BITMAP]") continue; if (l.token == "[SETUP]") pic = l.args.lastOrNull()?.uppercase()
                    if ((l.token == "[XYWH]" || l.token == "[XY]") && l.args.size >= 2 && l.args[0] == "0" && l.args[1] == "0") pic?.let { out += it } }; out }.distinct() else args.drop(2)
            for (n in names) { val img = ui.image(n)?.first; if (img == null) { println("$n: none"); continue }
                val cols = img.argb.filter { it ushr 24 != 0 }.map { ((it shr 9) and 0x7C00) or ((it shr 6) and 0x3E0) or ((it shr 3) and 0x1F) }.toSet().size
                val top = img.argb.filter { it ushr 24 != 0 }.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
                println("$n ${img.width}x${img.height} pal=${ui.bundleOf(n)?.let { com.bmscompanion.bms2d.art.Bundle.read(ap.original(it), it.parentFile.listFiles()!!.first { r -> r.name.equals(it.nameWithoutExtension + ".rsc", true) })?.images?.firstOrNull { e -> e.name.equals(n, true) }?.paletted }} top ${"%.2f".format(top.toFloat() / img.argb.count { it ushr 24 != 0 }.coerceAtLeast(1))} colours $cols busy ${"%.2f".format(rs.busy(img))} kind ${rs.classify(n, img)}") }
        }
        "restore" -> com.bmscompanion.bms2d.engine.Applier(com.bmscompanion.bms2d.engine.Install(File(args[1]))).restore().forEach(::println)
        "refs" -> Refs.run(File(args[1]), File(args[2]))
        "previews" -> Previews.run(File(args[1]), File(args[2]))
        "applytest" -> exitProcess(com.bmscompanion.bms2d.engine.ApplyTest.run(File(System.getenv("BMS2D_COPY") ?: args[1]), File(args[2]), File(args[3])))
        else -> { System.err.println("commands: inventory | fonts | bundle (see Main.kt)"); exitProcess(2) }
    }
}

fun Pixels.toImage(): BufferedImage = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, width, height, argb, 0, width) }
fun Pixels.png(file: File) { file.parentFile.mkdirs(); ImageIO.write(toImage(), "png", file) }

/** The Art folder of an install (`Data\Art`), found without case. */
fun artDir(bms: File): File = File(bms, "Data").listFiles()!!.first { it.name.equals("Art", true) }

private fun fonts(bms: File, out: File) {
    val dir = File(artDir(bms), "Fonts")
    out.mkdirs()
    dir.listFiles()!!.filter { it.extension.equals("bft", true) }.sortedBy { it.name.lowercase() }.forEach { f ->
        val font = Bft.read(f) ?: return@forEach println("${f.name}: unreadable")
        val cell = font.bytesPerRow * 8 + 4
        val cols = 16; val rows = (font.glyphs.size + cols - 1) / cols
        val px = Pixels(cols * cell, rows * (font.height + 4)) .also { it.argb.fill(0xFF1A2230.toInt()) }
        font.glyphs.forEachIndexed { i, g ->
            val ox = (i % cols) * cell + 2; val oy = (i / cols) * (font.height + 4) + 2
            for (y in 0 until font.height) for (x in 0 until font.bytesPerRow * 8)
                if (font.bit(i, x, y)) px[ox + x, oy + y] = if (x < g[1]) 0xFFFFFFFF.toInt() else 0xFFFF6060.toInt()
        }
        px.png(File(out, f.nameWithoutExtension + ".png"))
        println("${f.name}: '${font.name}' height ${font.height}, chars ${font.first}-${font.last}, ${font.bytesPerRow * 8} px wide cells, ${font.kern.size / 6} kerning pairs")
    }
}

/** Each of BMS's fonts beside its replacement from a built mod folder, drawn as BMS draws text (one bit a pixel). */
private fun fontCompare(bms: File, modArg: File, out: File) {
    // a style's name stands for its built folder (bms2d/build/mod/<mod> - <Style>), whose name has spaces
    val mod = if (modArg.exists()) modArg else File("bms2d/build/mod/${Product.NAME} - ${modArg.name.replaceFirstChar { it.uppercase() }}")
    val orig = File(artDir(bms), "Fonts").listFiles()!!.filter { it.extension.equals("bft", true) }.sortedBy { it.name.lowercase() }
    val sample = "Mission Schedule  Package 2991 OCA Strike  06:42:15  F-16CM-52 x4"
    val ui = com.bmscompanion.bms2d.art.UiData(bms)
    val r = com.bmscompanion.bms2d.art.ScreenRender(ui, 1500, orig.size * 64 + 20)
    r.canvas.argb.fill(0xFF1A1E22.toInt())
    var y = 10
    for (f in orig) {
        val a = Bft.read(f) ?: continue
        val b = Bft.read(File(mod, "Data/Art/Fonts/" + f.name)) ?: continue
        r.text(a, f.nameWithoutExtension, 10, y, 0xFF8A929B.toInt())
        r.text(a, sample, 110, y, -1)
        r.text(b, sample, 110, y + 30, 0xFFC4A052.toInt())
        y += 64
    }
    r.canvas.png(out); println("fonts compared -> $out")
}

/** The program's window drawn headless (no window opens) at 1440 x 860, for a check. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun uiShot(out: File) {
    val (w, h) = (System.getenv("BMS2D_UISIZE") ?: "1480x920").split("x").map { it.toInt() }
    val scene = androidx.compose.ui.ImageComposeScene(w, h, androidx.compose.ui.unit.Density(1f), content = { App() })
    repeat(3) { scene.render(it * 100_000_000L) }
    val img = scene.render(400_000_000L)
    out.parentFile?.mkdirs(); out.writeBytes(img.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
    scene.close(); println("window -> $out")
}

private fun screen(bms: File, out: File, scripts: List<String>) {
    // BMS2D_MOD = a style name: that built mod is laid over the install, as OVGME would
    val mod = System.getenv("BMS2D_MOD")?.let { File("bms2d/build/mod/${Product.NAME} - ${it.replaceFirstChar { c -> c.uppercase() }}") }
    val ui = com.bmscompanion.bms2d.art.UiData(bms, mod)
    val r = com.bmscompanion.bms2d.art.ScreenRender(ui, showClusters = System.getenv("BMS2D_CLUSTERS")?.split(",")?.toSet().orEmpty())
    for (s in scripts) { val f = ui.resolve(s) ?: run { println("missing $s"); null } ?: continue; r.drawScript(f) }
    r.canvas.png(out)
    println("screen -> $out (" + ui.strings.size + " strings, " + ui.fontFiles.size + " fonts)")
    if (r.log.isNotEmpty()) println(r.log.toString().lines().distinct().take(30).joinToString("\n"))
}

private fun bundle(idx: File, out: File, filter: String?) {
    val b = Bundle.read(idx) ?: return println("unreadable: $idx")
    val re = filter?.let { Regex(it, RegexOption.IGNORE_CASE) }
    var n = 0
    for (e in b.images) if (re == null || re.containsMatchIn(e.name)) { b.pixels(e).png(File(out, e.name + ".png")); n++ }
    println("$n of ${b.images.size} pictures written")
}

/** What the 2D interface is made of, read from the install. */
object Inventory {
    fun run(bms: File, out: File) {
        val art = artDir(bms)
        val sb = StringBuilder()
        fun line(s: String) { sb.appendLine(s) }
        line("BMS 2D inventory of $art")
        // screen lists: which scripts and resources each part of the UI loads (the _fhd ones are used, InternalUIResolutionMode 1)
        val lists = art.listFiles()!!.filter { it.extension.equals("lst", true) }.sortedBy { it.name.lowercase() }
        line("\n== Lists (${lists.size})")
        val scripts = linkedSetOf<String>()
        for (l in lists) {
            val names = l.readLines(Charsets.ISO_8859_1).map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            line("${l.name}: ${names.size}")
            if (l.name.contains("_fhd", true) || !File(art, l.name.replace(Regex("(?i)(_scf|_res)\\.lst$"), "$1_fhd.lst")).exists())
                names.forEach { scripts += it.lowercase() }
        }
        // every script reachable, with its controls by kind
        line("\n== Scripts the FHD interface loads (${scripts.size})")
        val tokens = sortedMapOf<String, Int>()
        val images = linkedSetOf<String>()
        for (s in scripts) {
            val f = resolve(bms, s) ?: run { line("  missing: $s"); null } ?: continue
            val lines = Script.read(f)
            lines.forEach { tokens[it.token] = (tokens[it.token] ?: 0) + 1 }
            lines.filter { it.token in setOf("[BUTTONIMAGE]", "[SETUP]", "[BITMAP]") }.forEach { l -> l.args.lastOrNull()?.let { images += it.uppercase() } }
            val kinds = lines.filter { it.token in CONTROLS }.groupingBy { it.token }.eachCount()
            line("  $s: ${kinds.entries.joinToString { "${it.key.trim('[', ']')} ${it.value}" }}")
        }
        line("\n== Tokens used"); tokens.forEach { (k, v) -> line("  $k $v") }
        // bundles and loose pictures
        line("\n== Bundles")
        var total = 0; var pixels = 0L
        art.walkTopDown().filter { it.isFile && it.extension.equals("idx", true) }.sortedBy { it.path.lowercase() }.forEach { idx ->
            val b = Bundle.read(idx) ?: return@forEach line("  unreadable ${idx.relativeTo(art)}")
            val im = b.images; total += im.size; pixels += im.sumOf { it.width.toLong() * it.height }
            line("  ${idx.relativeTo(art)}: ${im.size} pictures, ${im.count { it.paletted }} paletted, largest ${im.maxByOrNull { it.width * it.height }?.let { "${it.name} ${it.width}x${it.height}" }}")
        }
        val tgas = art.walkTopDown().filter { it.isFile && it.extension.equals("tga", true) }.toList()
        line("  $total pictures in bundles, ${pixels / 1_000_000} Mpx; ${tgas.size} loose TGA files")
        val fonts = File(art, "Fonts").listFiles()!!.filter { it.extension.equals("bft", true) }
        line("\n== Fonts (${fonts.size}, one bit a pixel)")
        fonts.forEach { f -> Bft.read(f)?.let { line("  ${f.name}: ${it.name}, height ${it.height}") } }
        out.parentFile?.mkdirs(); out.writeText(sb.toString())
        println("inventory: ${scripts.size} scripts, $total bundle pictures, ${tgas.size} TGA, ${fonts.size} fonts -> $out")
    }

    val CONTROLS = setOf("[WINDOW]", "[BUTTON]", "[TEXT]", "[EDITBOX]", "[LISTBOX]", "[SCROLLBAR]", "[TREELIST]", "[BITMAP]", "[IMAGE]",
        "[LINE]", "[BOX]", "[SLIDER]", "[POPUPMENU]", "[PANNER]", "[ANIM]", "[TILE]", "[FILL]", "[CLOCK]", "[MARQUE]", "[LOCATOR]")

    /** A script path as the lists write it (`art\_fhd\main\main_win.scf`), found under Data without case. */
    fun resolve(bms: File, rel: String): File? {
        var f = File(bms, "Data")
        for (part in rel.replace('/', '\\').split('\\').filter { it.isNotEmpty() }) {
            f = f.listFiles()?.firstOrNull { it.name.equals(part, true) } ?: return null
        }
        return f
    }
}
