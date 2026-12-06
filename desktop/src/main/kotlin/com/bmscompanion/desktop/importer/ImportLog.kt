package com.bmscompanion.desktop.importer

import java.io.File

/**
 * The record of one theater import (after 1.4.4): what each stage read, made, skipped and why — written so a developer
 * without the theater installed can see what went wrong and improve the importer for it. Kept beside the imported data
 * (`import-log.txt`) and saved by the pilot as a zip with the small raw inputs ([ImportJob.saveLogZip]); never sent
 * anywhere by the program.
 *
 * **No personal data**: every line goes through [scrub], which puts `<BMS>` for the Falcon BMS folder and `<HOME>` for
 * the user's profile folder; nothing writes the pilot's callsign. Bounded: at most [MAX_LINES] lines (the rest
 * counted), each cut at [MAX_LINE].
 *
 * Thread safe. Never throws.
 */
class ImportLog(private val bmsBase: File?) {
    private val lines = ArrayList<String>()
    private var dropped = 0
    private var stage = "-"
    private var stageAt = System.currentTimeMillis()
    private val started = System.currentTimeMillis()
    /** small raw inputs to put in the zip: relative name in the zip → bytes */
    val inputs = LinkedHashMap<String, ByteArray>()
    /** counts per stage and kind ("warn", "fail"), for the summary */
    val counts = LinkedHashMap<String, Int>()

    private val home = System.getProperty("user.home")?.takeIf { it.length > 3 }

    /** The text with the BMS folder and the profile folder replaced, so a log carries no user name. */
    fun scrub(text: String): String {
        var t = text
        bmsBase?.let { b ->
            for (form in listOf(b.path, b.path.replace('\\', '/'), b.absolutePath)) if (form.length > 3) t = t.replace(form, "<BMS>", ignoreCase = true)
        }
        home?.let { h -> for (form in listOf(h, h.replace('\\', '/'))) t = t.replace(form, "<HOME>", ignoreCase = true) }
        System.getenv("USERNAME")?.takeIf { it.length >= 3 }?.let { u -> t = t.replace(Regex("(?i)(?<=[\\\\/])" + Regex.escape(u) + "(?=[\\\\/])"), "<USER>") }
        return t
    }

    /** The most heap seen in use, sampled at every line and stage (a lower bound of the true peak; a stage's own
     *  progress ticks are not sampled). */
    @Volatile private var peakMb = 0L
    fun sampleHeap() { Runtime.getRuntime().let { r -> peakMb = maxOf(peakMb, (r.totalMemory() - r.freeMemory()) / 1_048_576) } }

    private fun add(kind: String, text: String) = synchronized(lines) {
        sampleHeap()
        if (kind != "  ") counts.merge("$stage $kind", 1, Int::plus)
        if (lines.size >= MAX_LINES) { dropped++; return }
        val s = scrub(text).let { if (it.length > MAX_LINE) it.take(MAX_LINE) + " …" else it }
        lines += if (kind == "  ") "  $s" else "[$stage] $kind $s"
    }

    /** Starts a stage; the time since the last one is logged with it. */
    fun stage(name: String) = synchronized(lines) {
        val now = System.currentTimeMillis()
        sampleHeap()
        if (stage != "-") lines += "[$stage] done in ${(now - stageAt) / 1000.0} s, heap seen up to $peakMb MB"
        stage = name; stageAt = now
        lines += ""
        lines += "== $name"
    }

    fun info(text: String) = add("·", text)
    fun warn(text: String) = add("WARN", text)
    fun fail(text: String) = add("FAIL", text)
    /** A detail line under the last one (not counted). */
    fun detail(text: String) = add("  ", text)
    /** A failure with its exception's class, message and the top of its stack, for the developer. */
    fun fail(text: String, e: Throwable) {
        fail("$text: ${e.javaClass.simpleName}: ${e.message}")
        e.stackTrace.take(8).forEach { detail("at $it") }
    }

    /** Keeps a small input file for the zip (at most [MAX_INPUT] bytes, at most [MAX_INPUTS] bytes in all). */
    fun keepInput(name: String, file: File?) {
        if (file == null || !file.isFile) return
        runCatching {
            val n = file.length()
            synchronized(lines) {
                val total = inputs.values.sumOf { it.size.toLong() }
                if (n > MAX_INPUT || total + n > MAX_INPUTS) { lines += "  (input $name not kept: ${n / 1024} KB)"; return }
                inputs[name] = file.readBytes()
            }
        }
    }

    fun keepText(name: String, text: String) = synchronized(lines) {
        val b = scrub(text).toByteArray()
        if (inputs.values.sumOf { it.size.toLong() } + b.size <= MAX_INPUTS) inputs[name] = b
    }

    fun text(header: String): String = synchronized(lines) {
        buildString {
            appendLine(scrub(header))
            appendLine("time: ${(System.currentTimeMillis() - started) / 1000} s, most heap seen in use ${sampleHeap().let { peakMb }} MB of ${Runtime.getRuntime().maxMemory() / 1_048_576} MB")
            if (counts.isNotEmpty()) appendLine("counts: " + counts.entries.joinToString(", ") { "${it.key} ${it.value}" })
            lines.forEach { appendLine(it) }
            if (dropped > 0) appendLine("(… $dropped more lines not kept)")
        }
    }

    companion object {
        const val MAX_LINES = 60_000
        const val MAX_LINE = 600
        const val MAX_INPUT = 4L shl 20
        const val MAX_INPUTS = 24L shl 20
    }
}
