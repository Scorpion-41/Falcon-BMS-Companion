package com.bmscompanion.desktop.importer

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * **The only thing the theater importer writes with** (after 1.4.4). Every file goes under one folder, [dir] — a
 * staging folder beside the imported theaters ([ImportPaths]) — and a path that would leave it (`..`, an absolute
 * path, a link) is refused; so is a [dir] inside the Falcon BMS folder, which the importer only ever reads (the ground
 * rules). Each file is written to a temp file beside it, forced to the disk, then moved into place.
 *
 * Never throws: a write that fails answers false and says why in [lastError].
 */
class ImportWriter(val dir: File, bmsBase: File?) {
    private val root: String = dir.canonicalFile.path
    @Volatile var lastError: String? = null
        private set
    /** bytes written so far */
    @Volatile var written = 0L
        private set

    init {
        val b = bmsBase?.let { runCatching { it.canonicalFile.path }.getOrNull() }
        require(b == null || !(root + File.separator).startsWith(b + File.separator, ignoreCase = true)) {
            "The importer refuses to write inside the Falcon BMS folder."
        }
    }

    /** The file [rel] would be (forward or back slashes), or null when it would leave [dir]. */
    fun fileOf(rel: String): File? {
        val clean = rel.replace('\\', '/').trim('/')
        if (clean.isEmpty() || clean.split('/').any { it == ".." || it == "." || it.isEmpty() } || ':' in clean) return null
        val f = File(dir, clean)
        val canon = runCatching { f.canonicalFile.path }.getOrNull() ?: return null
        return if ((canon).startsWith(root + File.separator, ignoreCase = true)) f else null
    }

    fun write(rel: String, bytes: ByteArray): Boolean {
        val f = fileOf(rel) ?: run { lastError = "$rel would leave the import folder"; return false }
        return try {
            f.parentFile.mkdirs()
            val tmp = File(f.parentFile, f.name + ".part")
            // on the disk before it is named: a power cut leaves the temp file or the whole new file, never an empty one
            java.io.FileOutputStream(tmp).use { o -> o.write(bytes); o.fd.sync() }
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            written += bytes.size
            true
        } catch (e: Exception) {
            lastError = "$rel could not be written: ${e.message ?: e.javaClass.simpleName}"
            false
        }
    }

    fun writeText(rel: String, text: String): Boolean = write(rel, text.toByteArray(Charsets.UTF_8))
}

/**
 * Where imported theaters live: `%LOCALAPPDATA%\BMS Companion\Theaters\<install tag>\<theater id>\`, laid out as the
 * app's bundled assets (`data/…`, `maps/…`, `img/…`) plus `theater.json` (its index entry), `catalog/…`,
 * `manifest.json` and `import-log.txt`. Never the BMS folder; never the roaming `%APPDATA%` (tens of MB that can be
 * made again). `BMSC_THEATERS_DIR` moves the whole of it (the developer checks).
 */
object ImportPaths {
    val root: File
        get() = System.getenv("BMSC_THEATERS_DIR")?.takeIf { it.isNotBlank() }?.let(::File)
            ?: File(
                System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() } ?: (System.getProperty("user.home") + "\\AppData\\Local"),
                "BMS Companion\\Theaters",
            )

    /** The folder of one Falcon BMS install's imported theaters: a short hash of its folder, so installs never mix. */
    fun installDir(bmsBase: File): File = File(root, tagOf(bmsBase))

    fun tagOf(bmsBase: File): String {
        val p = runCatching { bmsBase.canonicalFile.path }.getOrDefault(bmsBase.path).lowercase().trimEnd('\\', '/')
        val h = java.security.MessageDigest.getInstance("SHA-1").digest(p.toByteArray()).joinToString("") { "%02x".format(it) }
        return "bms-" + h.take(10)
    }
}
