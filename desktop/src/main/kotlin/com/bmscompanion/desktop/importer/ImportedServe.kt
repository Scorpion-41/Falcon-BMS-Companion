package com.bmscompanion.desktop.importer

import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.DataIndex
import com.bmscompanion.app.data.EncyEntry
import com.bmscompanion.app.data.ImportedList
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.desktop.bridge.ApiRequest
import com.bmscompanion.desktop.bridge.ApiResponse
import com.bmscompanion.desktop.bridge.Bridge
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The imported theaters as the PC hands them to devices (after 1.4.4):
 * - the browser reads the data through `/assets/…` (PcServer): [merged] answers the four files the imported theaters
 *   change — the index and the three catalogue lists, merged by the PC's Repo as the app merges them — and the
 *   imported files themselves come from [ImportedTheaters.fileFor];
 * - Android keeps its bundled data and fetches only what it lacks: `GET /api/theaters/imported` (the list, its stamp,
 *   every file) and `GET /api/theaters/file?path=` (one file), answered by [handle] whatever the browser switch says.
 *
 * With nothing imported, [merged] answers null and the bundled files are served exactly as before.
 */
object ImportedServe {
    private val json = Json { encodeDefaults = false; explicitNulls = false }
    @Volatile private var cache: Pair<String, Map<String, ByteArray>> = "" to emptyMap()

    /** The merged bytes for [rel] (`data/index.json`, `data/aircraft.json`, `data/weapons.json`, `data/encyclopedia.json`), or null. */
    fun merged(rel: String): ByteArray? {
        if (rel !in MERGED) return null
        val stamp = runCatching { ImportedTheaters.stamp() }.getOrDefault("")
        if (stamp.isEmpty()) return null
        cache.takeIf { it.first == stamp }?.second?.get(rel)?.let { return it }
        val bytes = runCatching {
            runBlocking {
                when (rel) {
                    "data/index.json" -> json.encodeToString(DataIndex.serializer(), Repo.index())
                    "data/aircraft.json" -> json.encodeToString(ListSerializer(Aircraft.serializer()), Repo.aircraft())
                    "data/weapons.json" -> json.encodeToString(ListSerializer(Weapon.serializer()), Repo.weapons())
                    else -> json.encodeToString(ListSerializer(EncyEntry.serializer()), Repo.encyclopedia())
                }
            }.toByteArray()
        }.getOrNull() ?: return null
        synchronized(this) {
            val m = if (cache.first == stamp) cache.second.toMutableMap() else mutableMapOf()
            m[rel] = bytes
            cache = stamp to m
        }
        return bytes
    }

    private val MERGED = setOf("data/index.json", "data/aircraft.json", "data/weapons.json", "data/encyclopedia.json")

    /** `/api/theaters/…` (Bridge). */
    fun handle(req: ApiRequest): ApiResponse = try { route(req) } catch (e: Throwable) {
        ApiResponse.json("""{"error":"The imported theaters could not be read: ${(e.message ?: e.javaClass.simpleName).replace("\"", "'")}"}""", 500)
    }

    private fun route(req: ApiRequest): ApiResponse = when (req.path) {
        "/api/theaters/imported" -> ApiResponse.json(Bridge.json.encodeToString(ImportedList.serializer(), ImportedTheaters.listForDevices()))
        "/api/theaters/file" -> {
            val rel = req.query["path"].orEmpty()
            val f: File? = ImportedTheaters.fileFor(rel)
                ?: rel.takeIf { it.startsWith("catalog/") }?.let { name ->
                    // catalog/<theater id>/<aircraft|weapons|encyclopedia>.json
                    val parts = name.split('/')
                    if (parts.size == 3 && parts[2] in setOf("aircraft.json", "weapons.json", "encyclopedia.json"))
                        ImportedTheaters.list().firstOrNull { it.id == parts[1] }?.folder?.let { File(it, "catalog/${parts[2]}") }?.takeIf { it.isFile }
                    else null
                }
            if (f == null) ApiResponse.json("""{"error":"no such file"}""", 404)
            else ApiResponse(200, typeOf(f.name), f.readBytes())
        }
        else -> ImportJob.handle(req)
    }

    fun typeOf(name: String) = when (name.substringAfterLast('.').lowercase()) {
        "json" -> "application/json; charset=utf-8"
        "webp" -> "image/webp"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "txt" -> "text/plain; charset=utf-8"
        else -> "application/octet-stream"
    }
}
