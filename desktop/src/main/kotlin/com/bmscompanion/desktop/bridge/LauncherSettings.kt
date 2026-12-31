package com.bmscompanion.desktop.bridge

import java.io.File

/**
 * What the Falcon BMS Launcher (and the Alternative Launcher) keeps for the pilot, read only: .NET user settings,
 * `%LOCALAPPDATA%\Benchmark_Sims\FalconBMS…_Url_<hash>\<version>\user.config`, one file per launcher version; the one
 * written last is the launcher in use.
 */
object LauncherSettings {
    private const val RECHECK_MS = 5_000L
    private val ACMI = Regex("<setting name=\"CMD_ACMI\"[^>]*>\\s*<value>([^<]*)</value>")
    private var checkedAt = 0L
    private var key = ""
    private var value: Boolean? = null

    /**
     * The Launcher's **ACMI Recording** (Display & Output): it starts BMS with `-acmi`, which records from entering 3D.
     * A setting never changed is not in the file and is off. Null without a Launcher's file.
     */
    @Synchronized
    fun acmi(): Boolean? {
        val now = System.currentTimeMillis()
        if (now - checkedAt < RECHECK_MS) return value
        checkedAt = now
        runCatching {
            val file = System.getenv("LOCALAPPDATA")?.let { File(it, "Benchmark_Sims") }
                ?.listFiles { f -> f.isDirectory && f.name.startsWith("FalconBMS", ignoreCase = true) }.orEmpty()
                .flatMap { it.listFiles().orEmpty().toList() }.map { File(it, "user.config") }.filter { it.isFile }
                .maxByOrNull { it.lastModified() }
            val k = "$file|${file?.lastModified()}"
            if (k != key) {
                value = file?.let { ACMI.find(it.readText())?.groupValues?.get(1)?.trim().equals("True", ignoreCase = true) }
                key = k
            }
        }
        return value
    }
}
