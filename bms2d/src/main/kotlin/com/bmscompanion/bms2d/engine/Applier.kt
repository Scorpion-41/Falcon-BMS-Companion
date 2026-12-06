package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Mockups.Theme
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Applies a style to an install and puts BMS's own files back.
 *
 * Its folder is `<BMS>\Tools\BMS 2D Modernization Mod\` (inside the install, so it survives a reinstall of this program):
 * - `Backup\<path>`: BMS's original of every file a style replaced, **only those, and only until restored**:
 *   - a small file (font, script, bundle index) as a whole copy;
 *   - a bundle's `.rsc` (up to 75 MB) as `<name>.rsc.original` of three lines: its length, its first 8 bytes and its
 *     SHA-256. A style keeps the original `.rsc` bytes as the start of the new one (only the header's size field
 *     changes) and adds its pictures after them, so cutting the file back and putting the header back gives BMS's
 *     original exactly; the SHA-256 checks it.
 * - A README beside the backup says how to restore by hand.
 * - `state.txt`: the style applied and, per file, the SHA-256 of what was written.
 *
 * A style is always made from the originals, so applying another never builds on the last. Every write goes to a temp
 * file beside the target and is moved over it atomically. Restoring a file deletes its backup; when nothing is left,
 * the folder goes too. A file BMS changed since (a BMS update: neither what was written nor the original) is BMS's
 * new original: its old backup is dropped. Nothing here throws; every problem comes back as a sentence.
 */
class Applier(val install: Install, val log: (String) -> Unit = {}) {
    val home: File = File(install.tools(), "BMS 2D Modernization Mod")
    private val backup = File(home, "Backup")
    private val stateFile = File(home, "state.txt")

    /** [settings]: the choices the files were made from ([Options.fingerprint]), to tell whether anything changed since. */
    /**
     * [style]/[settings]/[at]: the interface style applied (its name, its choices, when); [map]/[mapSettings]/[mapAt]: the
     * same for the 2D maps. Each part is applied and restored on its own; [written] holds both parts' files.
     */
    data class State(val style: String?, val version: String?, val at: String?, val written: Map<String, String>, val settings: String? = null,
                     val map: String? = null, val mapSettings: String? = null, val mapAt: String? = null) {
        /** The files of [part] this program wrote. */
        fun of(part: Part): Map<String, String> = written.filterKeys { Part.of(it) == part }
    }

    /**
     * What the pilot chose besides the default style, per interface folder by its key ("" = the base): which to restyle
     * ([roots], null = all), its style ([styles], else the default), its main-menu picture and its 2D map ([maps]:
     * a [MapPart.STYLES] or [MapGen.KINDS] id, "original" when absent); and for every folder the accent ([Looks.ACCENTS]),
     * rounded corners and larger text.
     */
    data class Options(
        val roots: Set<String>? = null,
        val pictures: Map<String, String> = emptyMap(),
        val styles: Map<String, String> = emptyMap(),
        val maps: Map<String, String> = emptyMap(),
        val accent: String = "style",
        val rounded: Boolean = false,
        val largerText: Boolean = false,
    ) {
        /** One line naming every interface choice that changes a file, in a fixed order (with the default style's id). */
        fun fingerprint(defaultStyle: String): String = listOf(
            "default=$defaultStyle", "roots=" + (roots?.sorted()?.joinToString(",") ?: "*"),
            "styles=" + styles.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" },
            "pictures=" + pictures.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}:${File(it.value).let { f -> f.length().toString() + "/" + f.lastModified() }}" },
            "accent=$accent", "rounded=$rounded", "larger=$largerText",
        ).joinToString(";")

        /** The 2D maps chosen, one line ("" when every folder keeps BMS's own). */
        fun mapFingerprint(): String = maps.filterValues { it != "original" }.filterKeys { roots == null || it in roots }
            .toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" }
    }

    fun state(): State = runCatching {
        if (!stateFile.isFile) return State(null, null, null, emptyMap())
        val lines = stateFile.readLines()
        fun v(k: String) = lines.firstOrNull { it.startsWith("$k=") }?.substringAfter('=')
        val written = lines.filter { it.startsWith("file=") }.associate { l ->
            val s = l.removePrefix("file="); s.substringBeforeLast('|') to s.substringAfterLast('|') }
        // (a record from before 0.7.8 named both parts in one style line, its maps inside "settings")
        val oldMaps = v("settings")?.split(';')?.firstOrNull { it.startsWith("maps=") }
        val legacy = v("mapsettings") == null && oldMaps != null
        val hasMap = written.keys.any { Part.of(it) == Part.MAP }
        State(v("style")?.takeIf { written.keys.any { Part.of(it) == Part.INTERFACE } }, v("version"), v("at"), written,
            v("settings")?.split(';')?.filterNot { it.startsWith("maps=") }?.joinToString(";"),
            v("map") ?: if (legacy && hasMap) oldMaps!!.removePrefix("maps=").split(',').map { it.substringAfterLast(':') }
                .filter { it.isNotEmpty() }.distinct().joinToString(", ") { MapGen.KINDS[it]?.first ?: it }.ifEmpty { "2D maps" } else null,
            v("mapsettings") ?: if (legacy && hasMap) oldMaps!!.removePrefix("maps=") else null,
            v("mapat") ?: if (legacy && hasMap) v("at") else null)
    }.getOrDefault(State(null, null, null, emptyMap()))

    private fun saveState(s: State) {
        if (s.written.isEmpty()) { stateFile.delete(); return }
        val text = buildString {
            appendLine("# BMS 2D Modernization Mod: what is applied to this Falcon BMS. Do not edit.")
            s.style?.let { appendLine("style=$it") }; s.version?.let { appendLine("version=$it") }; s.at?.let { appendLine("at=$it") }
            s.settings?.let { appendLine("settings=$it") }
            s.map?.let { appendLine("map=$it") }; s.mapSettings?.let { appendLine("mapsettings=$it") }; s.mapAt?.let { appendLine("mapat=$it") }
            s.written.forEach { (k, v) -> appendLine("file=$k|$v") }
        }
        writeAtomic(stateFile, text.toByteArray())
    }

    private fun isRsc(f: File) = f.extension.equals("rsc", true)
    private fun copyOf(f: File) = File(backup, install.rel(f))
    private fun recordOf(f: File) = File(backup, install.rel(f) + ".original")

    /** The file to read as BMS's original of [f] (not for a `.rsc`: see [originalBytes]). */
    fun original(f: File): File = when {
        isRsc(f) -> f
        // (a file outside the install, such as the preview's, is its own original)
        !f.canonicalPath.startsWith(install.root.canonicalPath, ignoreCase = true) -> f
        else -> copyOf(f).takeIf { it.isFile } ?: f
    }

    private class RscRecord(val length: Long, val head: ByteArray, val sha: String)
    private fun rscRecord(f: File): RscRecord? = runCatching {
        val l = recordOf(f).readLines(); RscRecord(l[0].trim().toLong(), hex(l[1].trim()), l[2].trim())
    }.getOrNull()

    /** The original first 8 bytes and length of [f] (a `.rsc`'s from its record once it has one). */
    fun originalHead(f: File): ByteArray = rscRecord(f)?.head ?: ByteArray(8).also { h -> RandomAccessFile(f, "r").use { it.readFully(h) } }
    fun originalLength(f: File): Long = rscRecord(f)?.length ?: f.length()

    /** Writes BMS's original of the `.rsc` [f] into [out] (streamed): its original length, its original header. */
    private fun writeOriginalRsc(f: File, r: RscRecord, out: File) {
        out.outputStream().buffered(1 shl 20).use { os -> f.inputStream().buffered(1 shl 20).use { inp ->
            var left = r.length; val buf = ByteArray(1 shl 20)
            while (left > 0) { val n = inp.read(buf, 0, minOf(buf.size.toLong(), left).toInt()); if (n < 0) error("shorter than its original"); os.write(buf, 0, n); left -= n }
        } }
        RandomAccessFile(out, "rw").use { it.seek(0); it.write(r.head) }
    }

    /** BMS's original bytes of [f]: a `.rsc` cut back to its original length with its original header. */
    fun originalBytes(f: File): ByteArray {
        if (!isRsc(f)) return original(f).readBytes()
        val r = rscRecord(f) ?: return f.readBytes()
        val b = ByteArray(r.length.toInt())
        RandomAccessFile(f, "r").use { it.readFully(b) }
        r.head.copyInto(b, 0)
        return b
    }

    /**
     * Applies [parts] of [opt] ([theme] for the interface, [Options.maps] for the 2D maps); the other part's files stay
     * exactly as they are. Returns what happened, sentence by sentence.
     */
    fun apply(theme: Theme, version: String, opt: Options = Options(), parts: Set<Part> = Part.ALL): List<String> {
        val msgs = ArrayList<String>()
        try {
            if (Install.bmsRunning()) return listOf("Falcon BMS is running. Close it first: its files are in use.")
            val st = state()
            msgs += takeUpdates(st)
            com.bmscompanion.bms2d.art.Spill.reset()
            val plan = Plan(install, theme, ::original, ::originalBytes, opt, log, parts).make()
            log("Writing the files…")
            val out = plan.outputs(::originalHead, ::originalLength).filter { Part.of(install.rel(it.target)) in parts }
            ensureReadme()
            val face = Part.INTERFACE in parts; val maps = Part.MAP in parts
            // this apply's part(s) replace the last apply's of the same part(s); the other part's record is kept as it is
            val prior = st.written.filterKeys { Part.of(it) in parts }
            val kept = st.written.filterKeys { Part.of(it) !in parts }
            val written = LinkedHashMap<String, String>()
            // the record on disk follows every write, so a stop half way (a crash, the power) still knows every file
            // this program changed: the earlier apply's files plus each one written now
            val record = LinkedHashMap(st.written)
            val summary = summaryOf(theme, opt)
            val mapSummary = mapSummaryOf(opt)
            fun stateWith(files: Map<String, String>, done: Boolean): State {
                val hasFace = files.keys.any { Part.of(it) == Part.INTERFACE }; val hasMap = files.keys.any { Part.of(it) == Part.MAP }
                return State(
                    if (face) summary.takeIf { hasFace } else st.style, version, if (face) now() else st.at, files,
                    if (face) opt.fingerprint(theme.id).takeIf { done && hasFace } else st.settings,
                    if (maps) mapSummary.takeIf { hasMap } else st.map,
                    if (maps) opt.mapFingerprint().takeIf { done && hasMap } else st.mapSettings,
                    if (maps) now() else st.mapAt)
            }
            var n = 0
            for (o in out) {
                val rel = install.rel(o.target)
                val notBacked = backupOnce(o.target)
                if (notBacked != null) { msgs += notBacked; continue }
                val err = writeAtomic(o.target, o.write)
                if (err != null) { msgs += "$rel: $err"; continue }
                written[rel] = sha(o.target); record[rel] = written.getValue(rel); n++
                saveState(stateWith(record, false))
                if (n % 10 == 0) log("Written $n of ${out.size} files…")
            }
            msgs += plan.notes
            // files the last apply of this part changed that this one does not (a theater left out now, a map put back
            // to BMS's own): BMS's own back (one that could not be put back stays recorded, so Restore tries it again)
            var back = 0
            for (rel in prior.keys - written.keys) restoreOne(rel, prior.getValue(rel))?.let { msgs += it; written[rel] = prior.getValue(rel) } ?: back++
            if (msgs.any { it.contains("denied", true) })
                msgs += "Windows refused some writes. When Falcon BMS is installed under Program Files, start this program with right-click → Run as administrator."
            saveState(stateWith(LinkedHashMap(kept).also { it.putAll(written) }, true))
            tidy()
            msgs.add(0, when {
                face -> "Interface style $summary applied: ${written.size} files."
                written.isNotEmpty() -> "2D maps applied ($mapSummary): ${written.size} files."
                back > 0 -> "BMS's own 2D maps put back: $back files."
                else -> "Every theater keeps BMS's own 2D map: nothing to write."
            })
        } catch (e: Throwable) {
            msgs += "Stopped: ${e.message ?: e.javaClass.simpleName}. Restore puts BMS's own files back."
        } finally {
            // the restyled pictures waited in a temporary file: gone once the files are written
            com.bmscompanion.bms2d.art.Spill.release()
        }
        return msgs
    }

    /** "Carbon", or "Carbon; Balkans: Slate" when a folder has a style of its own. */
    fun summaryOf(theme: Theme, opt: Options): String {
        val own = opt.styles.filter { (k, v) -> v != theme.id && (opt.roots == null || k in opt.roots) }
            .mapNotNull { (k, v) -> com.bmscompanion.bms2d.Mockups.ALL.firstOrNull { it.id == v }?.let { t -> "${install.theatersOf(install.uiRoots.firstOrNull { install.keyOf(it) == k }).firstOrNull()?.name ?: k.ifEmpty { "base" }}: ${t.name}" } }
        return (listOf(theme.name) + own).joinToString("; ")
    }

    /** The maps chosen, named: "Relief", or "Relief, Topographic" when theaters differ; null when none. */
    fun mapSummaryOf(opt: Options): String? = opt.maps.filter { (k, v) -> v != "original" && (opt.roots == null || k in opt.roots) }
        .values.distinct().map { MapGen.KINDS[it]?.first ?: it }.takeIf { it.isNotEmpty() }?.joinToString(", ")

    /**
     * Puts every file of [parts] this program wrote back to BMS's original, and deletes each backup once restored; the
     * other part's files stay as they are.
     */
    fun restore(parts: Set<Part> = Part.ALL): List<String> {
        val msgs = ArrayList<String>()
        val what = when (parts) { setOf(Part.INTERFACE) -> "interface"; setOf(Part.MAP) -> "2D maps"; else -> "interface and 2D maps" }
        try {
            if (Install.bmsRunning()) return listOf("Falcon BMS is running. Close it first: its files are in use.")
            val st = state()
            val mine = st.written.filterKeys { Part.of(it) in parts }
            if (mine.isEmpty()) return listOf("BMS's own $what ${if (what == "2D maps") "are" else "is"} in place; nothing to restore.")
            var n = 0
            val left = LinkedHashMap<String, String>()
            val record = LinkedHashMap(st.written)
            fun stateOf(files: Map<String, String>): State {
                val hasFace = files.keys.any { Part.of(it) == Part.INTERFACE }; val hasMap = files.keys.any { Part.of(it) == Part.MAP }
                return State(st.style.takeIf { hasFace }, st.version, st.at, files, st.settings.takeIf { hasFace && Part.INTERFACE !in parts },
                    st.map.takeIf { hasMap }, st.mapSettings.takeIf { hasMap && Part.MAP !in parts }, st.mapAt)
            }
            for ((rel, sum) in mine) {
                val e = restoreOne(rel, sum)
                if (e != null) { msgs += e; left[rel] = sum } else { n++; record.remove(rel); saveState(stateOf(record)) }
            }
            saveState(stateOf(record))
            tidy()
            msgs.add(0, "BMS's own $what restored: $n files.")
        } catch (e: Throwable) {
            msgs += "Stopped: ${e.message ?: e.javaClass.simpleName}."
        }
        return msgs
    }

    /** One file back to BMS's original; its backup deleted. Null when done; else why not. */
    private fun restoreOne(rel: String, writtenSum: String): String? {
        val target = File(install.root, rel)
        if (target.isFile && sha(target) != writtenSum) { dropBackup(target); return "$rel: changed since (a BMS update?); kept as it is." }
        if (isRsc(target)) {
            val r = rscRecord(target) ?: return "$rel: no backup record; left as it is."
            var ok = true
            writeAtomic(target) { tmp -> writeOriginalRsc(target, r, tmp); ok = sha(tmp) == r.sha; require(ok) { "the original could not be rebuilt" } }?.let { return "$rel: $it; left as it is." }
        } else {
            val c = copyOf(target)
            if (!c.isFile) return "$rel: no backed-up original; left as it is."
            writeAtomic(target, c.readBytes())?.let { return "$rel: $it" }
        }
        dropBackup(target)
        return null
    }

    private fun dropBackup(f: File) { copyOf(f).delete(); recordOf(f).delete() }

    /** A file BMS changed since it was backed up and since this program wrote it: that version is the original now. */
    private fun takeUpdates(st: State): List<String> {
        val msgs = ArrayList<String>()
        for ((rel, written) in st.written) {
            val cur = File(install.root, rel)
            if (!cur.isFile) continue
            val curSum = sha(cur)
            if (curSum == written) continue
            // neither what was written: BMS (an update) replaced it, so that version is the original now
            dropBackup(cur); msgs += "$rel was replaced by a BMS update: that version is the original now."
        }
        return msgs
    }

    /** Backs up [f] the first time it is replaced. Null when done or already there; else why not. */
    private fun backupOnce(f: File): String? {
        if (!f.isFile) return null
        return runCatching {
            if (isRsc(f)) {
                val rec = recordOf(f)
                if (rec.isFile) return null
                val head = ByteArray(8); RandomAccessFile(f, "r").use { it.readFully(head) }
                writeAtomic(rec, "${f.length()}\r\n${head.joinToString("") { "%02x".format(it) }}\r\n${sha(f)}\r\n".toByteArray())?.let { error(it) }
            } else {
                val b = copyOf(f)
                if (b.isFile) return null
                b.parentFile.mkdirs()
                val tmp = File(b.parentFile, b.name + ".bms2d-tmp")
                Files.copy(f.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING)
                require(sha(tmp) == sha(f)) { "the copy does not match" }
                Files.move(tmp.toPath(), b.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            }
            null
        }.getOrElse { "${install.rel(f)}: could not back it up (${it.message}); left as it is." }
    }

    /** Empty folders under the backup go; with nothing applied the program's folder goes too. */
    private fun tidy() {
        if (backup.isDirectory) backup.walkBottomUp().filter { it.isDirectory && it.listFiles()?.isEmpty() == true }.forEach { it.delete() }
        if (!stateFile.isFile && !backup.exists()) home.deleteRecursively()
    }

    /** Writes through a temp file beside [f] and an atomic move. Null when written; else why not. */
    private fun writeAtomic(f: File, bytes: ByteArray): String? = writeAtomic(f) { it.writeBytes(bytes); require(it.length() == bytes.size.toLong()) { "short write" } }

    /** [fill] writes the temp file beside [f], which then replaces [f] atomically. Null when written; else why not. */
    private fun writeAtomic(f: File, fill: (File) -> Unit): String? {
        val tmp = File(f.parentFile, f.name + ".bms2d-tmp")
        return runCatching {
            f.parentFile.mkdirs()
            fill(tmp)
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            null
        }.getOrElse { tmp.delete(); it.message ?: it.javaClass.simpleName }
    }

    private fun ensureReadme() {
        home.mkdirs()
        val r = File(home, "README.txt")
        if (!r.isFile) r.writeText("""
            BMS 2D Modernization Mod
            ========================
            This folder belongs to the BMS 2D Modernization Mod, which restyles Falcon BMS's 2D screens. The program's
            Restore button puts everything back and then deletes this folder.

            Backup\   BMS's originals of the files the mod replaced, at the same path as in the Falcon BMS folder
                      (Backup\Data\Art\Fonts\Zur14.bft is Data\Art\Fonts\Zur14.bft). Do not delete it while a style is applied.

            To put Falcon BMS back without the program, close Falcon BMS, then:
              1. Copy every file inside Backup\ (but not the .original files) over the Falcon BMS folder.
              2. For each "<name>.rsc.original" file: its first line is the original length in bytes. Cut the file
                 <name>.rsc in the Falcon BMS folder back to that length (the mod only added data at its end), and
                 write the 8 bytes of the second line (hexadecimal) back over its first 8 bytes. The third line is the
                 original's SHA-256, to check. (Or simply run Falcon BMS's own repair/update to restore the file.)

            state.txt  records what the program wrote; do not edit it.
        """.trimIndent().replace("\n", "\r\n") + "\r\n")
    }

    companion object {
        fun now(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        fun sha(f: File): String = f.inputStream().use { s -> val md = MessageDigest.getInstance("SHA-256"); val buf = ByteArray(1 shl 20)
            while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) }; md.digest().joinToString("") { "%02x".format(it) } }
        fun sha(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
        private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
}
