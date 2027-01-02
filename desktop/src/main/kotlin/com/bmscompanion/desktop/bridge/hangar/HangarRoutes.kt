package com.bmscompanion.desktop.bridge.hangar

import com.bmscompanion.app.data.hangar.HangarFormat
import com.bmscompanion.app.data.hangar.HangarInfo
import com.bmscompanion.desktop.bridge.ApiRequest
import com.bmscompanion.desktop.bridge.ApiResponse
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.BridgeLog
import kotlinx.serialization.builtins.serializer

/**
 * `/api/hangar/...` (docs/PROTOCOL.md "The Hangar"): read only, never throwing; every answer `Cache-Control:
 * no-store` (PcServer gives it to every `/api` answer but the map tiles').
 *
 * - `info?theater=&aircraft=` → [HangarInfo];
 * - `scene?theater=&aircraft=&skin=&gear=1|0&atlas=2048|4096&load=n:key:count,...` → [HangarFormat.encode];
 * - `atlas?key=` → the atlas picture (WebP, or PNG).
 * A refusal is a JSON `{"error": sentence}` with 404.
 */
object HangarRoutes {
    /** One scene at a time: a model and its stores in memory, bounded. */
    private val sceneLock = Any()

    @Volatile private var asked = 0L
    private const val IDLE_MS = 90_000L

    /** A minute and a half after the last device asked, the models and atlases are let go (looked at once a second). */
    fun idle() { val at = asked; if (at != 0L && System.currentTimeMillis() - at > IDLE_MS) forget() }

    fun forget() { asked = 0L; HangarAtlas.forget(); HangarModels.forget() }

    fun handle(req: ApiRequest): ApiResponse = try {
        asked = System.currentTimeMillis()
        val q = req.query
        when (req.path.trimEnd('/')) {
            "/api/hangar/info" -> {
                val info = synchronized(sceneLock) { HangarScene.info(q["theater"], q["aircraft"].orEmpty()) }
                ApiResponse.json(Bridge.json.encodeToString(HangarInfo.serializer(), info))
            }
            "/api/hangar/scene" -> {
                val atlas = if (q["atlas"] == "4096") 4096 else 2048
                val r = synchronized(sceneLock) {
                    HangarScene.build(q["theater"], q["aircraft"].orEmpty(), q["skin"]?.toIntOrNull() ?: 0, q["gear"] != "0", atlas, HangarScene.parseLoads(q["load"]))
                }
                val s = r.scene
                if (s == null) refuse(r.why ?: "The scene could not be put together.")
                else ApiResponse(200, "application/octet-stream", HangarFormat.encode(s))
            }
            "/api/hangar/atlas" -> {
                val a = HangarAtlas.image(q["key"].orEmpty())
                val b = a.bytes
                if (b == null) refuse(a.why ?: "The atlas could not be made.") else ApiResponse(200, a.type, b)
            }
            else -> ApiResponse.notFound()
        }
    } catch (e: Throwable) {
        BridgeLog.warn("${req.path}: ${e.message}")
        refuse("The Hangar could not answer (${e.message ?: e.javaClass.simpleName}).", 500)
    }

    private fun refuse(why: String, status: Int = 404) =
        ApiResponse.json("""{"error":${Bridge.json.encodeToString(String.serializer(), why)}}""", status)
}
