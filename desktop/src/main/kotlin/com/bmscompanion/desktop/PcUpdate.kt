package com.bmscompanion.desktop

import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.update.UpdateResult
import com.sun.jna.Function
import com.sun.jna.Native
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import kotlin.concurrent.thread

/**
 * Putting a downloaded version in the place of the copy that is running.
 *
 * Which place that is depends on the copy ([kind]): the one Windows Installer registered is updated by the MSI, into
 * the folder it is in; any other folder is a **portable copy** and is updated in place from the zip. A running program
 * cannot replace its own files, so both are finished by a helper outside the program's folder
 * (`resources/update/bmsc-update.ps1`, written to [work]) that starts the program again and leaves what happened in
 * `result.txt`, which the next start says once ([atStart]).
 *
 * **A portable copy**: the zip is unpacked into `.update\new` inside the program's folder (so everything after is a
 * rename on one drive, and only that folder has to be writable), checked to be a whole program ([missing]), and given
 * the files the pilot added to `app` and `runtime`; anything he added beside them is never touched. The helper then
 * exchanges the four parts, the old ones waiting in `.update\old` until the new program has started. Cut short at any
 * point, the next start puts the old version back.
 *
 * Nothing here is tried where it cannot work ([byHand]): the pilot is then told where the download is and what to do.
 */
object PcUpdate {
    enum class Kind { INSTALLED, PORTABLE, SOURCE }

    /** In the zip only (`pc/publish-desktop.ps1`), naming the program's own files. */
    const val MARKER = "portable.txt"
    /** Every InstallLocation is found through this, whatever version put it there (`finish-msi.ps1` keeps it). */
    private const val UPGRADE_CODE = "{D7EFB8C6-DB9F-4616-A751-7C1559F17056}"
    private const val EXE = "BMS Companion.exe"

    private val exe: File? = SystemTools.appExe?.let(::File)
    val folder: File? = exe?.parentFile
    private val staging: File? = folder?.let { File(it, ".update") }
    private val work: File = File(System.getenv("LOCALAPPDATA")?.let { File(it, "BMS Companion") } ?: Repo.settingsFolder, "Update")

    val kind: Kind by lazy {
        when (val f = folder) {
            null -> Kind.SOURCE
            else -> if (installedFolders().any { it.sameAs(f) }) Kind.INSTALLED else Kind.PORTABLE
        }
    }

    private fun File.sameAs(o: File) = runCatching { canonicalPath.equals(o.canonicalPath, ignoreCase = true) }.getOrDefault(false)

    @Suppress("FunctionName")
    private interface Msi : StdCallLibrary {
        fun MsiEnumRelatedProductsW(upgradeCode: WString, reserved: Int, index: Int, product: CharArray): Int
        fun MsiGetProductInfoW(product: WString, property: WString, value: CharArray, size: IntByReference): Int
    }

    /** Where Windows Installer put BMS Companion (one entry, unless copies piled up). */
    private fun installedFolders(): List<File> = runCatching {
        val msi = Native.load("msi", Msi::class.java)
        val found = ArrayList<File>()
        var i = 0
        while (i < 32) {
            val product = CharArray(40)
            if (msi.MsiEnumRelatedProductsW(WString(UPGRADE_CODE), 0, i++, product) != 0) break
            val value = CharArray(1024)
            if (msi.MsiGetProductInfoW(WString(Native.toString(product)), WString("InstallLocation"), value, IntByReference(value.size)) != 0) continue
            Native.toString(value).trim().takeIf { it.isNotEmpty() }?.let { found += File(it) }
        }
        found
    }.getOrDefault(emptyList())

    /** Wine (Linux, macOS) exports this from its ntdll; Windows does not. */
    private val wine: Boolean by lazy { runCatching { Function.getFunction("ntdll", "wine_get_version") }.isSuccess }

    private val writable: Boolean by lazy {
        val f = folder ?: return@lazy false
        val probe = File(f, ".bmsc-write-test")
        runCatching { probe.mkdir() && probe.delete() }.getOrDefault(false)
    }

    /** What the card says an update does to this copy. */
    val how: String? get() = when {
        kind == Kind.SOURCE || wine -> null
        kind == Kind.INSTALLED -> "Installed: Windows will ask for permission. Look for the shield on the taskbar if you don't see it."
        writable -> "Portable copy: updates in this folder."
        else -> null
    }

    /** What to do with the downloaded [name] where this copy cannot update itself; null where it can. */
    fun byHand(name: String): String? = when {
        kind == Kind.SOURCE -> "Started from source: open $name to install it."
        wine || (kind == Kind.PORTABLE && !writable) -> steps(name)
        else -> null
    }

    /** The same by hand, for after a failure. */
    fun steps(name: String): String =
        if (kind == Kind.PORTABLE) "Close BMS Companion, unzip $name and copy what is in its BMS Companion folder over $folder."
        else "Close BMS Companion and open $name to install it."

    // ---------------------------------------------------------------- doing it

    /**
     * Starts putting [file] in place. Returns when the helper has taken over: the program is then to close
     * ([Kind.PORTABLE]) or is closed by Windows Installer. Throws with a sentence when it cannot, nothing changed.
     */
    fun start(file: File, version: String, progress: (String) -> Unit) {
        val folder = folder ?: throw IOException("This copy was started from source.")
        work.mkdirs()
        if (helperRunning()) throw IOException("An update is already running.")
        File(work, "result.txt").delete()
        if (kind == Kind.INSTALLED) {
            helper("msi", version, "-Msi", file.path)
            return
        }
        try {
            unpack(file, folder, progress)
            helper("swap", version)
        } catch (e: Throwable) {
            staging?.deleteRecursively()
            throw e
        }
    }

    private fun unpack(zip: File, folder: File, progress: (String) -> Unit) {
        val up = File(folder, ".update")
        up.deleteRecursively()
        if (up.exists()) throw IOException("The last update's files in $up are in use. Restart the PC and try again.")
        val new = File(up, "new").apply { mkdirs() }
        File(up, "old").mkdirs()
        try {
            ZipFile(zip).use { z ->
                val files = z.entries().toList().filter { !it.isDirectory }
                val need = files.sumOf { it.size }
                if (up.usableSpace < need + 50_000_000) throw NoRoom("There is not enough room on the drive for the new version (${need / 1_000_000} MB).")
                val root = new.canonicalFile.toPath()
                files.forEachIndexed { i, e ->
                    if (i % 10 == 0) progress("Unpacking: ${i * 100 / files.size} %")
                    // the zip holds one folder, "BMS Companion"
                    val to = File(new, e.name.replace('\\', '/').substringAfter('/')).canonicalFile
                    if (!to.toPath().startsWith(root)) throw IOException("bad entry ${e.name}")
                    to.parentFile.mkdirs()
                    z.getInputStream(e).use { i -> to.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }
                }
            }
        } catch (e: NoRoom) {
            throw e
        } catch (e: Exception) {
            PcLog.write("update: unpacking ${zip.name}", e)
            throw IOException("${zip.name} could not be unpacked. Nothing was changed.")
        }
        missing(new)?.let { throw IOException("${zip.name} is not a whole program ($it is missing). Nothing was changed.") }
        progress("Unpacking: checked")
        keepAdded(folder, new)
        // the helper exchanges the same four parts every time
        for (f in listOf(File(new, MARKER), File(folder, MARKER))) if (!f.isFile) f.writeText("BMS Companion, portable copy.\r\n")
    }

    private class NoRoom(m: String) : IOException(m)

    /** The first thing a program unpacked into [dir] lacks, or null when it is whole. */
    internal fun missing(dir: File): String? {
        val cfg = File(dir, "app/BMS Companion.cfg")
        val fixed = listOf(EXE, "app/BMS Companion.cfg", "runtime/lib/modules", "runtime/bin/server/jvm.dll")
        fixed.firstOrNull { File(dir, it).length() == 0L }?.let { return it }
        val jars = cfg.readLines().filter { it.startsWith("app.classpath=") }
            .map { it.substringAfter('=').replace("\$APPDIR", "app").replace('\\', '/') }
        jars.firstOrNull { File(dir, it).length() == 0L }?.let { return it }
        return listed(dir).firstOrNull { !File(dir, it).isFile }
    }

    /** Copies what the pilot put into the old copy's own two folders into the new one; never over a file of its own. */
    private fun keepAdded(old: File, new: File) {
        val own = ownFiles(old)
        for (part in listOf("app", "runtime")) File(old, part).walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = f.relativeTo(old).path.replace('\\', '/')
            if (own(rel)) return@forEach
            val to = File(new, rel)
            if (!to.exists()) { to.parentFile.mkdirs(); f.copyTo(to) }
        }
    }

    /** The files of `app` and `runtime` the marker in [dir] names; empty without one. */
    private fun listed(dir: File): List<String> = runCatching { File(dir, MARKER).readLines() }.getOrDefault(emptyList())
        .map { it.trim() }.filter { it.startsWith("app/") || it.startsWith("runtime/") }

    /** Is a file under `app` or `runtime` the program's? By the list in its marker; without one, by what jpackage puts there. */
    private fun ownFiles(dir: File): (String) -> Boolean {
        val listed = listed(dir).mapTo(HashSet()) { it.lowercase() }
        if (listed.isNotEmpty()) return { it.lowercase() in listed }
        val ext = setOf("jar", "cfg", "dll", "xml", "dat", "sha256", "ico")
        return { it.startsWith("runtime/") || it.startsWith("app/resources/") || it.substringAfterLast('.').lowercase() in ext }
    }

    private fun helper(mode: String, version: String, vararg more: String) {
        val script = File(work, "bmsc-update.ps1")
        script.writeBytes(PcUpdate::class.java.getResourceAsStream("/update/bmsc-update.ps1")!!.use { it.readBytes() })
        val started = File(work, "started").apply { delete() }
        // the permission prompt and the new window may then come to the front
        runCatching { SingleInstance.allowForeground() }
        val pb = ProcessBuilder(
            listOf(
                "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", script.path,
                "-Mode", mode, "-Exe", exe!!.path, "-Work", work.path, "-From", AppVersion.NAME, "-To", version,
            ) + more,
        )
        // the launcher marks its own child process so; with that inherited the program would start without its options
        pb.environment().keys.removeAll { it.startsWith("_JPACKAGE", ignoreCase = true) }
        pb.directory(work).redirectErrorStream(true).redirectOutput(File(work, "helper.out")).redirectInput(ProcessBuilder.Redirect.from(File("NUL")))
        val p = pb.start()
        repeat(150) {
            if (started.exists()) return
            if (!p.isAlive) throw IOException("The update helper did not start (Windows PowerShell may be blocked on this PC). Nothing was changed.")
            Thread.sleep(200)
        }
        p.destroyForcibly()
        throw IOException("The update helper did not start. Nothing was changed.")
    }

    /** The helper keeps its lock file open for as long as it runs. */
    private fun helperRunning(): Boolean {
        val f = File(work, "helper.lock")
        return f.exists() && !f.delete()
    }

    // ---------------------------------------------------------------- what came of it

    /** The program is up (its window's first frame is being laid out): the helper that started it after a swap waits for this. */
    fun alive() {
        File(work, "waiting").delete()
    }

    /**
     * What the update before this start came to (once), after clearing up behind it. An update cut short while the parts
     * were being exchanged is undone first, by the helper: [restoring] then ends this start.
     */
    fun atStart(restoring: () -> Unit): UpdateResult? = runCatching {
        val busy = helperRunning()
        val result = takeResult()
        val up = staging
        if (!busy && up != null && up.isDirectory) {
            val cut = runCatching { File(up, "state").readText() }.getOrNull() == "swapping"
            val half = cut && File(up, "old").list().orEmpty().isNotEmpty()
            val tried = File(up, "restored")
            if (half && !tried.exists()) {
                tried.createNewFile()
                helper("restore", result?.version ?: "")
                restoring()
                return null
            }
            if (half) return UpdateResult("The last update was cut short. Unzip BMS-Companion-PC.zip again over $folder.", false)
            thread(isDaemon = true, name = "update-tidy") { File(folder, "Put the old version back.cmd").delete(); up.deleteRecursively() }
            if (cut && result == null) return UpdateResult("The last update was cut short. Nothing was changed.", false)
        }
        if (!busy) listOf("started", "helper.out", "bmsc-update.ps1").forEach { File(work, it).delete() }
        result
    }.onFailure { PcLog.write("update: clearing up after the last one", it) }.getOrNull()

    /** The helper's result, read once. While the program is still open (a refused permission) this is asked again and again. */
    fun takeResult(): UpdateResult? {
        val f = File(work, "result.txt")
        val (state, from, to, why) = runCatching { f.readLines() }.getOrNull()?.takeIf { it.size >= 3 }?.let { it + "" } ?: return null
        f.delete()
        if (state == "ok") return UpdateResult("Updated from $from to $to.", true, to)
        val name = if (to.isEmpty()) "The update" else "The update to $to"
        val reason = when {
            why == "msi 1602" -> "was cancelled. Nothing was changed."
            why.startsWith("msi ") -> "failed: Windows Installer stopped with error ${why.substringAfter(' ')}."
            why == "open" -> "failed: BMS Companion did not close. Nothing was changed."
            why.startsWith("locked ") -> "failed: another program had ${why.substringAfter(' ')} in the program's folder open. $from was put back."
            why == "start" -> "failed: the new version did not start. $from was put back."
            why == "interrupted" -> "was cut short. ${AppVersion.NAME} was put back."
            else -> "failed. The reason is in ${File(work, "update.log")}."
        }
        return UpdateResult("$name $reason", false, to)
    }
}
