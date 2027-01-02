package com.bmscompanion.desktop

import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.update.Installer
import com.bmscompanion.app.data.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * Updating BMS Companion on Windows: fetch the file of a newer release that fits this copy (the MSI for the installed
 * one, the zip for a portable folder: [PcUpdate.kind]), check it, and have it put in place ([PcUpdate]).
 *
 * The file is kept in `%APPDATA%\BMS Companion\updates` rather than a temporary folder, deliberately — a download
 * interrupted by a closed laptop or a dropped connection is worth keeping, because the next attempt hashes what is
 * there and skips a few hundred megabytes if it is sound. It is thrown away once the new version runs.
 */
object PcInstaller : Installer {
    override val canInstall = true
    override val assetSuffix: String get() = if (PcUpdate.kind == PcUpdate.Kind.PORTABLE) ".zip" else ".msi"
    override val how: String? get() = PcUpdate.how
    override val canShowFile = true
    override fun byHand(name: String): String? = PcUpdate.byHand(name)

    /** Closes the program, as Exit in the tray does (Main.kt). */
    var exit: () -> Unit = { kotlin.system.exitProcess(0) }

    private val dir: File get() = File(Repo.settingsFolder, "updates").apply { mkdirs() }
    private fun file(name: String) = File(dir, name.substringAfterLast('/').substringAfterLast('\\'))

    override suspend fun cachedHash(name: String): String? = withContext(Dispatchers.IO) {
        val f = file(name)
        if (!f.isFile || f.length() == 0L) return@withContext null
        runCatching { sha256(f) }.getOrNull()
    }

    override fun cachedFiles(): List<String> =
        runCatching { dir.listFiles()?.filter { it.isFile && it.name.endsWith(assetSuffix, ignoreCase = true) }?.map { it.name }.orEmpty() }.getOrDefault(emptyList())

    override suspend fun download(url: String, name: String, size: Long, onProgress: (done: Long, total: Long) -> Unit): String =
        withContext(Dispatchers.IO) {
            val target = file(name)
            val part = File(target.path + ".part")
            part.delete()
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "BMS Companion")
            c.setRequestProperty("Accept", "application/octet-stream")
            try {
                val total = if (size > 0) size else c.contentLengthLong.coerceAtLeast(1)
                c.inputStream.use { input ->
                    part.outputStream().buffered(1 shl 16).use { out ->
                        val buf = ByteArray(1 shl 16)
                        var done = 0L
                        var lastReport = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            // a progress bar that repaints on every 64 KB is a progress bar that costs more than the download
                            if (done - lastReport > total / 400 + 1) {
                                lastReport = done
                                onProgress(done, total)
                            }
                        }
                    }
                }
            } finally {
                runCatching { c.disconnect() }
            }
            target.delete()
            check(part.renameTo(target)) { "Could not save the download to ${target.path}" }
            onProgress(part.length(), part.length())
            target.name
        }

    override suspend fun install(name: String): String? = install(name) {}

    override suspend fun install(name: String, progress: (String) -> Unit): String? = withContext(Dispatchers.IO) {
        val f = file(name)
        check(f.isFile) { "The downloaded file is missing." }
        com.bmscompanion.desktop.ui.command.CommandSession.doc?.takeIf { it.editing?.unsaved == true }?.let {
            throw IOException("Nothing was installed: ${it.file.name} has edits in the Command section that are not saved, and the update closes the program. Save them or reload the file, then install again.")
        }
        try {
            PcUpdate.start(f, name.substringBefore('-'), progress)
        } catch (e: Exception) {
            PcLog.write("update: ${f.name} was not installed", e)
            throw IOException("${e.message ?: e.javaClass.simpleName} ${PcUpdate.steps(f.name)}")
        }
        PcLog.write("update: ${f.name} handed over (${PcUpdate.kind.name.lowercase()})", null)
        if (PcUpdate.kind == PcUpdate.Kind.PORTABLE) {
            thread(isDaemon = true, name = "update-exit") {
                Thread.sleep(1500) // long enough to read the line
                exit()
                Thread.sleep(8000)
                Runtime.getRuntime().halt(0) // the helper waits for this process to be gone
            }
            return@withContext "BMS Companion closes now and opens again as the new version."
        }
        // Windows Installer closes the program itself, once it has permission. Until then it is still here to say that
        // it did not get it.
        thread(isDaemon = true, name = "update-result") {
            repeat(1800) {
                Thread.sleep(1000)
                PcUpdate.takeResult()?.let { r -> Updates.dismissProgress(); Updates.sayLast(r); return@thread }
            }
        }
        "Windows asks for permission now: look for the shield on the taskbar if you don't see it. BMS Companion then closes and opens again as the new version."
    }

    override fun showFile(name: String) {
        runCatching { ProcessBuilder("explorer.exe", "/select,", file(name).path).start() }
    }

    override fun clearCache(keep: String?) {
        runCatching {
            dir.listFiles()?.forEach { f -> if (keep == null || !f.name.equals(keep, true)) f.delete() }
        }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().buffered(1 shl 16).use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { b -> ((b.toInt() and 0xff) + 0x100).toString(16).substring(1) }
    }
}

/** Reads a URL as text: the release list, and the checksums beside it. */
suspend fun fetchTextFromWeb(url: String): String = withContext(Dispatchers.IO) {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000
    c.readTimeout = 20_000
    c.setRequestProperty("User-Agent", "BMS Companion")
    c.setRequestProperty("Accept", "application/vnd.github+json")
    try {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.use { it.readBytes().decodeToString() }.orEmpty()
        if (code !in 200..299) error("HTTP $code")
        text
    } finally {
        runCatching { c.disconnect() }
    }
}
