package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportLog
import java.io.File
import java.nio.charset.CodingErrorAction
import java.util.TreeMap

/**
 * One Falcon BMS install as the extractor reads it (`util.mjs`): its folders, and the readers every part shares —
 * text with the BOM stripped, case-insensitive paths, the flat record XML of the class tables — with the caches the
 * extractor keeps at module level, kept here per install and bounded (the extractor holds every text it read; a
 * 512 MB program cannot).
 *
 * **Read only**: nothing here opens a file for writing. Paths are strings joined as Node's `path.join` joins them
 * ([Js.join]), so keys and relative names come out exactly as the extractor's.
 *
 * [log] gets a warn where the extractor would `console.warn`; nothing here throws.
 */
class ExBms(root: File, val log: ImportLog) {
    /** the install's folder, normalised as `path.join(BMS_ROOT)` */
    val root: String = Js.join(root.path)
    /** `DATA` = `<root>\Data` */
    val data: String = Js.join(this.root, "Data")

    // ---------------------------------------------------------------- caches (bounded)

    private val textCache = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        var chars = 0L
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
            if (chars > TEXT_CACHE_CHARS && eldest != null) { chars -= eldest.value.length; return true }
            return false
        }
    }
    private val dirCache = object : LinkedHashMap<String, Array<String>?>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Array<String>?>?) = size > DIR_CACHE
    }
    /** loadDb's cache (db.mjs), the last few databases (each holds its class tables: tens of MB) */
    internal val dbCache = object : LinkedHashMap<String, ExDb>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ExDb>?) = size > DB_CACHE
    }
    /** tld.mjs's levelling, per folder */
    internal val levellingCache = HashMap<String, ExLevelling?>()

    fun exists(p: String?): Boolean = p != null && File(p).exists()
    fun isDir(p: String?): Boolean = p != null && File(p).isDirectory

    /** `fs.readdirSync(dir)` (names in the folder's own order), or null when it is not a folder. Cached. */
    fun list(dir: String?): Array<String>? {
        if (dir == null) return null
        val key = dir.lowercase()
        synchronized(dirCache) { if (dirCache.containsKey(key)) return dirCache[key] }
        val names = runCatching { File(dir).takeIf { it.isDirectory }?.list() }.getOrNull()
        synchronized(dirCache) { dirCache[key] = names }
        return names
    }

    /**
     * `readText(file, encoding)`: a text file with a leading BOM (U+FEFF) taken off; null when missing. [latin1] reads
     * bytes as ISO-8859-1 (Node's 'latin1'), else UTF-8 with bad bytes as U+FFFD (Node's 'utf8').
     */
    fun readText(file: String?, latin1: Boolean = false): String? {
        if (file == null) return null
        val key = file + if (latin1) "|latin1" else "|utf8"
        synchronized(textCache) { textCache[key]?.let { return it } }
        val f = File(file)
        if (!f.isFile) return null
        val bytes = try { f.readBytes() } catch (e: Exception) { log.warn("could not read $file: ${e.message}"); return null }
        var t = if (latin1) String(bytes, Charsets.ISO_8859_1) else decodeUtf8(bytes)
        if (t.isNotEmpty() && t[0] == '﻿') t = t.substring(1)
        if (t.length <= TEXT_CACHE_FILE) synchronized(textCache) { textCache[key] = t; textCache.chars += t.length }
        return t
    }

    private fun decodeUtf8(b: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE)
        .decode(java.nio.ByteBuffer.wrap(b)).toString()

    /** `resolveCI(base, rel)`: each part as given where it exists, else the folder's entry of that name in any case. */
    fun resolveCI(base: String, rel: String): String {
        val parts = rel.replace('\\', '/').split('/').filter { it.isNotEmpty() }
        var cur = base
        for (p in parts) {
            val direct = Js.join(cur, p)
            if (exists(direct)) { cur = direct; continue }
            // as the extractor does: the rest from the first part spelled like this one
            if (!exists(cur) || !isDir(cur)) return Js.join(cur, *parts.drop(parts.indexOf(p)).toTypedArray())
            val hit = list(cur)?.firstOrNull { it.lowercase() == p.lowercase() }
            cur = Js.join(cur, hit ?: p)
        }
        return cur
    }

    /** `findFileCI(dir, name)`: the folder's entry of that name in any case, or null. */
    fun findFileCI(dir: String?, name: String): String? {
        if (dir == null || !exists(dir)) return null
        val hit = list(dir)?.firstOrNull { it.lowercase() == name.lowercase() } ?: return null
        return Js.join(dir, hit)
    }

    /**
     * `parseRecords(file, tag)`: flat Falcon record XML (`<XRecords><X Num="n"><Field>v</Field>…</X>…`), keyed by Num
     * (sparse, in Num order as a JS array iterates). Null when the file is missing.
     */
    fun parseRecords(file: String?, tag: String): ExRecords? {
        val x = readText(file) ?: return null
        val out = ExRecords()
        val re = Regex("<${Regex.escape(tag)}${Js.S}+Num=\"(\\d+)\"${Js.S}*>([\\s\\S]*?)</${Regex.escape(tag)}>", RegexOption.IGNORE_CASE)
        // Held compactly (a class table is ~10 MB of XML): one field list per distinct order of fields, shared by the
        // records, and each value text once per table.
        val strings = HashMap<String, String>()
        fun share(s: String) = if (s.length <= 40) strings.getOrPut(s) { s } else s
        val schemas = HashMap<List<String>, ExRec.Schema>()
        val keys = ArrayList<String>(); val vals = ArrayList<String>()
        for (m in re.findAll(x)) {
            val num = m.groupValues[1].trimStart('0').ifEmpty { "0" }
            val n = num.toLongOrNull() ?: continue
            keys.clear(); vals.clear()
            for (k in FIELD.findAll(m.groupValues[2])) {
                val key = share(k.groupValues[1]); val v = share(decodeEntities(k.groupValues[2]))
                val at = keys.indexOf(key) // a field given twice keeps its first place and its last value, as in JS
                if (at >= 0) vals[at] = v else { keys += key; vals += v }
            }
            val schema = schemas.getOrPut(ArrayList(keys)) { ExRec.Schema(keys.toTypedArray()) }
            out.put(n, ExRec(n, schema, vals.toTypedArray()))
        }
        return out
    }

    /**
     * `ocdDir(th, ocd)`: a theater's `OCD_nnnnn` folder (its OCD, FED, PHD and PDX files) where BMS reads it: the
     * `objectdir`'s `ObjectiveRelatedData`, and only when that folder does not exist the base theater's
     * (`g_bUseDbFallback`; read out of `Falcon BMS.exe`, `LoadClassTable`). Never the `3ddatadir` (3D models): Mideast's
     * names Korea's, and EF2000 BTO's, LHTO's, the LKTOs' and KTO 80s' name a theater whose objectives differ — up to
     * 1.4.4 their fields were read from it.
     */
    fun ocdDir(th: ExTheater, ocd: Double): String? {
        val id = Js.pad(Js.str(ocd), 5)
        val own = findFileCI(th.objectDir, "ObjectiveRelatedData")
        return findFileCI(own ?: findFileCI(Js.join(data, "TerrData/Objects"), "ObjectiveRelatedData"), "OCD_$id")
    }

    companion object {
        private val FIELD = Regex("<(\\w+)>([^<]*)</\\1>")
        const val TEXT_CACHE_CHARS = 24_000_000L
        const val TEXT_CACHE_FILE = 4_000_000
        const val DIR_CACHE = 4096
        const val DB_CACHE = 1

        /** `decodeEntities(s)` */
        fun decodeEntities(s: String): String {
            if ('&' !in s) return s
            var t = s.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
            t = Regex("&#(\\d+);").replace(t) { m -> (Js.number(m.groupValues[1]).let { d -> if (d.isNaN() || d.isInfinite()) 0L else d.toLong() } and 0xFFFF).toInt().toChar().toString() }
            return t.replace("&amp;", "&")
        }

        /** `slug(s)` */
        fun slug(s: String): String = s.lowercase().replace("+", "plus").replace(Regex("[^a-z0-9]+"), "-").replace(Regex("^-|-$"), "")
    }
}

/** One record of a class table: its Num and its fields as the file gives them (strings), in the file's order. */
class ExRec(val num: Long, private val schema: Schema, private val values: Array<String>) {
    /** The field names of records written in one order, shared by them. */
    class Schema(val keys: Array<String>) {
        val index: Map<String, Int> = keys.withIndex().associate { it.value to it.index }
    }

    /** the fields in the file's order */
    val fields: Map<String, String> get() = LinkedHashMap<String, String>().also { m -> schema.keys.forEachIndexed { i, k -> m[k] = values[i] } }
    private fun field(k: String): String? = schema.index[k]?.let { values[it] }
    /** `rec.Field` (undefined = null); `Num` is the record's number unless a field of that name overrides it */
    operator fun get(k: String): String? = field(k) ?: if (k == "Num") num.toString() else null
    /** `+rec.Field` (NaN when missing) */
    fun n(k: String): Double = if (k == "Num" && field("Num") == null) num.toDouble() else Js.number(field(k))

    /** The record as the extractor's object: `{ Num, …fields }`. */
    fun toJson(): kotlinx.serialization.json.JsonObject {
        val pairs = ArrayList<Pair<String, kotlinx.serialization.json.JsonElement>>()
        pairs += "Num" to (field("Num")?.let { ExJson.str(it) } ?: ExJson.num(num))
        schema.keys.forEachIndexed { i, k -> if (k != "Num") pairs += k to ExJson.str(values[i]) }
        return ExJson.obj(pairs)
    }
}

/** A sparse array of records indexed by Num, as `parseRecords` builds it (`out[o.Num] = o`). */
class ExRecords {
    private val map = TreeMap<Long, ExRec>()
    internal fun put(n: Long, r: ExRec) { map[n] = r }
    /** `arr[i]` for an index given as a number (undefined for NaN, a fraction or a negative) */
    operator fun get(i: Double): ExRec? = if (i.isNaN() || i < 0 || i != Math.floor(i) || i > 4.294967294E9) null else map[i.toLong()]
    operator fun get(i: Int): ExRec? = map[i.toLong()]
    /** `arr.length` */
    val length: Long get() = if (map.isEmpty()) 0 else map.lastKey() + 1
    /** `arr.filter(Boolean)`, in index order */
    val records: Collection<ExRec> get() = map.values
    /** `arr.slice(start, end).filter(Boolean)` with JS's reading of the bounds (NaN as 0, negative from the end) */
    fun slice(start: Double, end: Double): List<ExRec> {
        val len = length.toDouble()
        fun bound(v: Double): Long {
            val x = if (v.isNaN()) 0.0 else if (v.isInfinite()) v else (if (v < 0) Math.ceil(v) else Math.floor(v))
            return (if (x < 0) maxOf(len + x, 0.0) else minOf(x, len)).toLong()
        }
        val a = bound(start); val b = bound(end)
        return if (a >= b) emptyList() else map.subMap(a, b).values.toList()
    }
    /** the extractor's array as JSON (holes as null), for the parity hashes */
    fun toJson(): kotlinx.serialization.json.JsonArray {
        val out = ArrayList<kotlinx.serialization.json.JsonElement>()
        var next = 0L
        for ((k, v) in map) {
            while (next < k) { out += kotlinx.serialization.json.JsonNull; next++ }
            out += v.toJson(); next = k + 1
        }
        return ExJson.arr(out)
    }
}
