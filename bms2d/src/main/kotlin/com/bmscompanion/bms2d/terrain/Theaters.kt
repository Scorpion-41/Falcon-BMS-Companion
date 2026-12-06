package com.bmscompanion.bms2d.terrain

import java.io.File

/** Paths inside a Falcon BMS folder, matched without case as BMS's own files spell them (from BMS Companion's Theaters). */
object Theaters {
    fun resolve(base: File, rel: String): File? { return try {
        var at = base
        for (part in rel.replace('/', '\\').split('\\').map { it.trim() }.filter { it.isNotEmpty() && it != "." }) {
            if (part == "..") return null
            val exact = File(at, part)
            at = if (exact.exists()) exact else at.listFiles()?.firstOrNull { it.name.equals(part, ignoreCase = true) } ?: return null
        }
        at.canonicalFile
    } catch (_: Throwable) { null } }

    fun resolveDir(base: File, rel: String): File? = resolve(base, rel)?.takeIf { it.isDirectory }
    fun resolveFile(base: File, rel: String): File? = resolve(base, rel)?.takeIf { it.isFile }
}
