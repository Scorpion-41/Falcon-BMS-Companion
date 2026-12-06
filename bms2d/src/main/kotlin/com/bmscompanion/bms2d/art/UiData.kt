package com.bmscompanion.bms2d.art

import java.io.File

/**
 * Everything the full-HD 2D interface loads, gathered from the install the way BMS loads it: the resource lists
 * (`*_Res_fhd.lst`, else `*_Res.lst`, plus `Images.lst`), their `.irc` files (`[LOADRES]` bundles, `[LOADIMAGE]` TGA
 * files cut by `[ADDIMAGE]`), the strings (`Strings.lst` → `[ADDTEXT] ID "text"`) and the fonts (`Fonts\FontRc.irc`).
 * The first loader of a name wins, as in BMS (cimagerc refuses an ID already used). Read only.
 *
 * [theaterRoot] = a theater's interface folder (`Data<artdir>` from its `.tdf`): BMS opens an interface file there
 * first and falls back to the base (`C_Parser::OpenArtFile`), so every path resolves the same way here. [original] maps
 * a file of the install to the copy of it to read instead (the backed-up original once a style has been applied, so a
 * style is always made from BMS's own files).
 */
class UiData(val bms: File, val overlay: File? = null, val theaterRoot: File? = null, val original: (File) -> File = { it }) {
    val data: File = File(bms, "Data")
    val art: File = data.listFiles()!!.first { it.name.equals("Art", true) }

    /** A picture cut from a TGA: [tga] the file read (the original), [at] where that TGA is in the install. */
    class Region(val tga: File, val at: File, val x: Int, val y: Int, val w: Int, val h: Int, val cx: Int, val cy: Int)
    private class InBundle(val bundle: Bundle.Data, val entry: Bundle.Entry)

    private val regions = HashMap<String, Region>()
    private val bundled = HashMap<String, InBundle>()
    private val whole = HashMap<String, File>()
    val strings = HashMap<String, String>()
    val fontFiles = HashMap<String, File>()
    private val tgaCache = object : LinkedHashMap<File, Pixels?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<File, Pixels?>) = size > 6
    }
    /** Decoded pictures, the most recent first, up to [CACHE_PX] pixels (every theater's reader is kept for a whole apply). */
    private val pixelCache = object : LinkedHashMap<String, Pixels?>(64, 0.75f, true) {
        var px = 0L
        override fun put(key: String, value: Pixels?): Pixels? { px += value?.let { it.width.toLong() * it.height } ?: 0; return super.put(key, value) }
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pixels?>): Boolean {
            if (px <= CACHE_PX) return false
            px -= eldest.value?.let { it.width.toLong() * it.height } ?: 0; return true
        }
    }
    private val fontCache = HashMap<String, Bft?>()
    private val bundles = HashMap<String, Bundle.Data?>()
    // declared before init, which fills it
    private val bundleAt = HashMap<String, File>()

    /** A path as the scripts write it (`art\_fhd\main`), found under Data without case. */
    fun resolve(rel: String): File? = locate(rel)?.let(original)

    /** Where a file is in the install (the theater's own copy, else the base one), before [original] is applied. */
    fun locate(rel: String): File? {
        // a mod folder laid over the install (a preview): its file wins where it has one
        // (the overlay mirrors the install: a theater's own files under its own folder there, the base ones under Data)
        theaterRoot?.let { t ->
            overlay?.let { o -> runCatching { t.canonicalFile.relativeTo(bms.canonicalFile).path }.getOrNull()?.let { findUnder(File(o, it), rel) }?.let { return it } }
            findUnder(t, rel)?.let { return it }
        }
        overlay?.let { o -> findUnder(File(o, "Data"), rel)?.let { return it } }
        return findUnder(data, rel)
    }

    private fun findUnder(root: File, rel: String): File? {
        var f = root
        for (part in rel.replace('/', '\\').split('\\').filter { it.isNotEmpty() }) {
            f = f.listFiles()?.firstOrNull { it.name.equals(part, true) } ?: return null
        }
        return f
    }

    init {
        // the lists by name from the base Art folder, each read where BMS reads it (a theater's own copy first)
        val lists = art.listFiles()!!.filter { it.extension.equals("lst", true) }.map { resolve("art\\" + it.name) ?: it }
        val res = lists.filter { it.name.contains("_res_fhd", true) } +
            lists.filter { it.name.endsWith("_res.lst", true) && lists.none { o -> o.name.equals(it.name.replace(Regex("(?i)_res\\.lst$"), "_Res_fhd.lst"), true) } } +
            lists.filter { it.name.equals("Images.lst", true) || it.name.equals("Strings.lst", true) }
        for (l in res) for (line in l.readLines(Charsets.ISO_8859_1)) {
            val p = line.trim(); if (p.isEmpty() || p.startsWith("#")) continue
            resolve(p)?.let { loadIrc(it) }
        }
        resolve("art\\fonts\\fontrc.irc")?.let { f -> Script.read(f).filter { it.token == "[LOADFONT]" && it.args.size >= 2 }.forEach { l ->
            fontFiles.putIfAbsent(l.args[0].uppercase(), resolve(l.args[1]) ?: return@forEach) } }
    }

    /** Reads one `.irc` (also `[LOADPRIVATERES]` lines found in a screen script). */
    fun loadIrc(file: File) {
        var tga: File? = null
        var tgaAt: File? = null
        for (l in Script.read(file)) when (l.token) {
            "[LOADRES]", "[LOADPRIVATERES]" -> if (l.args.size >= 2) loadBundle(l.args[1])
            "[LOADIMAGE]" -> if (l.args.size >= 2) { tga = resolve(l.args[1]); tgaAt = locate(l.args[1]); tga?.let { whole.putIfAbsent(l.args[0].uppercase(), it) } }
            "[ADDIMAGE]" -> if (l.args.size >= 7 && tga != null) {
                val n = l.args.drop(1).map { it.toIntOrNull() ?: 0 }
                regions.putIfAbsent(l.args[0].uppercase(), Region(tga!!, tgaAt ?: tga!!, n[0], n[1], n[2], n[3], n[4], n[5]))
            }
            "[ADDTEXT]" -> if (l.args.size >= 2) strings.putIfAbsent(l.args[0].uppercase(), l.args[1])
        }
    }

    private fun loadBundle(rel: String) {
        val key = rel.lowercase()
        if (key in bundles) return
        // where the bundle is in the install (the theater's own, else the base), read from its original
        // (the file itself is looked up, not its folder: an overlay can have the folder without the bundle)
        val idxAt = locate("$rel.idx") ?: return run { bundles[key] = null }
        val rscAt = idxAt.parentFile.listFiles()?.firstOrNull { it.name.equals(idxAt.nameWithoutExtension + ".rsc", true) }
        val b = idxAt?.let { Bundle.read(original(it), rscAt) }
        bundles[key] = b
        // the full-HD bundles win over the 1024-era ones of the same names (both are listed; BMS in full-HD mode shows these)
        val fhd = rel.contains("_fhd", ignoreCase = true)
        b?.images?.forEach { e ->
            val n = e.name.uppercase()
            if (fhd || n !in bundled) { bundled[n] = InBundle(b, e); bundleAt[n] = idxAt }
        }
    }


    /** The `.idx` in the install that gives the picture [name] to this theater's interface (its own bundle, else the base one). */
    fun bundleOf(name: String): File? = bundleAt[name.uppercase()]

    /** The TGA region a picture is cut from (for a picture not in a bundle), else null. */
    fun regionOf(name: String): Region? = if (bundleAt.containsKey(name.uppercase())) null else regions[name.uppercase()]

    /**
     * Pictures a plan in memory gives instead of the files (the program's preview): asked with the bundle that holds the
     * name for this interface (null for a picture no bundle has yet, such as a new hover picture) or the TGA region.
     */
    var patch: ((idx: File?, region: Region?, name: String) -> Pixels?)? = null

    /** A named picture, with its hot spot (cx, cy). */
    fun image(name: String): Pair<Pixels, Pair<Int, Int>>? {
        val key = name.uppercase()
        patch?.let { pt ->
            pt(bundleAt[key], if (bundleAt.containsKey(key)) null else regions[key], key)?.let { px ->
                return px to (bundled[key]?.entry?.let { it.cx to it.cy } ?: regions[key]?.let { it.cx to it.cy } ?: (0 to 0))
            }
        }
        // the 2D map (16,384² in a theater's map bundle) is never decoded whole: the map part reads it in rows
        bundled[key]?.let { ib -> if (ib.entry.width.toLong() * ib.entry.height > 4096L * 4096) return null }
        bundled[key]?.let { ib -> return (pixelCache.getOrPut(key) { ib.bundle.pixels(ib.entry) } ?: return null) to (ib.entry.cx to ib.entry.cy) }
        regions[key]?.let { r ->
            val src = tgaCache.getOrPut(r.tga) { Tga.read(r.tga) } ?: return null
            val px = pixelCache.getOrPut(key) {
                Pixels(r.w, r.h).also { p -> for (y in 0 until r.h) for (x in 0 until r.w) if (r.x + x < src.width && r.y + y < src.height) p[x, y] = src[r.x + x, r.y + y] }
            } ?: return null
            return px to (r.cx to r.cy)
        }
        whole[key]?.let { f -> return (tgaCache.getOrPut(f) { Tga.read(f) } ?: return null) to (0 to 0) }
        return null
    }

    fun font(name: String): Bft? = fontCache.getOrPut(name.uppercase()) { fontFiles[name.uppercase()]?.let { Bft.read(it) } }
    fun text(id: String): String? = strings[id.uppercase()]

    companion object { const val CACHE_PX = 6_000_000L }
}
