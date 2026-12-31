package com.bmscompanion.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.hangar.HangarFormat
import com.bmscompanion.app.ui.theme.Hud
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the Hangar's camera stands: turned [yaw] about the aircraft's vertical axis (0 = seen from behind, as Falcon
 * BMS's own frame looks down its z axis), tilted [pitch] (positive = from above), [zoom] times the fit, and moved [panX],
 * [panY] pixels on the screen. Compose state: the view draws again when any of them changes, and only then.
 */
@Stable
class HangarCamera {
    var yaw by mutableFloatStateOf(DEFAULT_YAW)
    var pitch by mutableFloatStateOf(DEFAULT_PITCH)
    var zoom by mutableFloatStateOf(1f)
    var panX by mutableFloatStateOf(0f)
    var panY by mutableFloatStateOf(0f)

    /** The drag turns the view rather than the aircraft: on until the pilot turns it off, the device's own (`hangar_invert_axis`). */
    var invert by mutableStateOf(Repo.getInt(INVERT, 1) == 1)
        private set

    fun chooseInvert(on: Boolean) { invert = on; Repo.putInt(INVERT, if (on) 1 else 0) }

    fun reset() { yaw = DEFAULT_YAW; pitch = DEFAULT_PITCH; zoom = 1f; panX = 0f; panY = 0f }

    /** Turns the view by a drag of [dx], [dy] pixels in a view [span] pixels across (a drag across it turns 200°). */
    fun rotate(dx: Float, dy: Float, span: Float) {
        val k = (if (invert) -3.5f else 3.5f) / span.coerceAtLeast(1f)
        yaw = ((yaw + dx * k) % TWO_PI + TWO_PI) % TWO_PI
        pitch = (pitch + dy * k).coerceIn(-MAX_PITCH, MAX_PITCH)
    }

    /** Zooms by [f] about [anchor] (pixels from the view's middle), held to [MIN_ZOOM]..[MAX_ZOOM]: the factor applied. */
    fun zoomBy(f: Float, anchor: Offset): Float {
        val z = (zoom * f).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val got = z / zoom
        zoom = z
        val p = ZoomMath.keep(anchor, Offset(panX, panY), got)
        panX = p.x; panY = p.y
        return got
    }

    companion object {
        /** a three-quarter view from the front left, a little from above: the showroom's */
        val DEFAULT_YAW = (PI * 1.2).toFloat()
        const val DEFAULT_PITCH = 0.32f
        const val MIN_ZOOM = 0.35f
        const val MAX_ZOOM = 25f
        private const val MAX_PITCH = 1.5f
        private const val INVERT = "hangar_invert_axis"
        private val TWO_PI = (2 * PI).toFloat()
    }
}

/**
 * The Hangar's renderer, apart from Compose so a check can run it: one [scene] turned and lit for a camera, its
 * triangles culled and sorted back to front (the painter's algorithm: a primitive [LongArray] of quantised depth and
 * index, no boxed lists), and laid into [pos] (x, y in pixels), [tex] (u, v in the atlas's pixels) and [col] (ARGB, the
 * scene's colour times the light) in drawing order, for one `Platform.drawMesh` call of [drawn] triangles.
 *
 * The scene's frame is Direct3D's (left-handed: x starboard, y up, z forward), and so is the camera's: x right, y up,
 * z away from the viewer. Turned by proper rotations, then laid on the screen with y down, nothing is mirrored, and a
 * front face — clockwise seen from its front, as BMS's models wind them — has a positive cross product on the screen
 * (`--hangarrender` checks it on a closed box against the faces' normals).
 */
class HangarMesh(val scene: HangarFormat.Scene) {
    val triangles = scene.triangles
    /** drawing order: x, y per vertex, three vertices a triangle */
    val pos = FloatArray(triangles * 6)
    val tex = FloatArray(triangles * 6)
    val col = IntArray(triangles * 3)
    /** each vertex's depth in drawing order (larger = farther), for the still ([HangarStill]) */
    val depth = FloatArray(triangles * 3)
    /** the texture size the last layout's [tex] is in */
    var texW = 0
        private set
    var texH = 0
        private set
    /** the scene's triangle drawn in each place */
    val order = IntArray(triangles)
    /** triangles laid out by the last [render] */
    var drawn = 0
        private set
    /** how long the last [render] took that worked anything out, in milliseconds (the check's timing) */
    var lastMs = 0.0
        private set
    /** triangles culled as back faces by the last [render] */
    var culled = 0
        private set

    private val keys = LongArray(triangles)
    private val sx = FloatArray(triangles * 3)
    private val sy = FloatArray(triangles * 3)
    private val sz = FloatArray(triangles * 3)
    /** each triangle's hardpoint (0 = the airframe), from its part */
    private val triHp = IntArray(triangles) { scene.parts.getOrNull(scene.triPart[it].toInt() and 0xFFFF)?.hardpoint ?: 0 }
    private val triKind = IntArray(triangles) { scene.parts.getOrNull(scene.triPart[it].toInt() and 0xFFFF)?.kind ?: 0 }

    private var lastKey: List<Any?>? = null
    // the last camera, for [project]
    private var cY = 1f; private var sY = 0f; private var cP = 1f; private var sP = 0f
    private var scale = 1f; private var midX = 0f; private var midY = 0f; private var dist = 1f

    /**
     * Lays the scene out for a view [w] x [h] pixels and the camera's figures, the texture [texW] x [texH] pixels (0 for
     * none), the parts on hardpoint [selected] tinted (0 for none). Works nothing out again when nothing changed.
     */
    fun render(
        w: Float, h: Float, yaw: Float, pitch: Float, zoom: Float, panX: Float, panY: Float,
        texW: Int, texH: Int, selected: Int, tint: Int = TINT,
    ): Int {
        val key = listOf(w, h, yaw, pitch, zoom, panX, panY, texW, texH, selected, tint)
        if (key == lastKey) return drawn
        lastKey = key
        val t0 = Platform.nowMillis()
        val r = scene.radius.takeIf { it.isFinite() && it > 0f } ?: 1f
        cY = cos(yaw); sY = sin(yaw); cP = cos(pitch); sP = sin(pitch)
        // a wide, short box (a card, a window) lets the width count up to 1.5 heights: a jet is longer than it is tall
        scale = zoom * min(w, h * 1.5f) * 0.46f / r
        midX = w / 2f + panX; midY = h / 2f + panY
        dist = r * PERSPECTIVE
        val p = scene.pos
        val nv = triangles * 3
        for (v in 0 until nv) {
            val x = p[v * 3] - scene.cx; val y = p[v * 3 + 1] - scene.cy; val z = p[v * 3 + 2] - scene.cz
            val x1 = x * cY + z * sY
            val z1 = -x * sY + z * cY
            val y2 = y * cP + z1 * sP
            val z2 = -y * sP + z1 * cP
            val f = dist / (dist + z2).coerceAtLeast(dist * 0.05f)
            sx[v] = midX + x1 * scale * f
            sy[v] = midY - y2 * scale * f
            sz[v] = z2
        }
        // cull and key: the farthest first
        var n = 0
        var back = 0
        val flags = scene.triFlags
        val depthSpan = 2f * r
        for (t in 0 until triangles) {
            val fl = flags[t].toInt()
            if (fl and HangarFormat.TRI_ADDITIVE != 0) continue
            val a = t * 3
            val cross = (sx[a + 1] - sx[a]) * (sy[a + 2] - sy[a]) - (sx[a + 2] - sx[a]) * (sy[a + 1] - sy[a])
            if (abs(cross) < 1e-6f) continue
            if (cross < 0f && fl and HangarFormat.TRI_DOUBLE == 0) { back++; continue }
            val depth = (sz[a] + sz[a + 1] + sz[a + 2]) / 3f
            val q = (((depth / depthSpan) + 1f) * 0.5f).coerceIn(0f, 1f) * Q_MAX
            keys[n++] = ((Q_MAX - q.toLong()) shl 32) or t.toLong()
        }
        keys.sort(0, n)
        culled = back
        // lay out in drawing order, lit
        val nrm = scene.nrm
        val uv = scene.uv
        val c = scene.color
        this.texW = texW; this.texH = texH
        val tw = texW.toFloat(); val th = texH.toFloat()
        for (i in 0 until n) {
            val t = (keys[i] and 0xFFFFFFFFL).toInt()
            order[i] = t
            val a = t * 3
            val cross = (sx[a + 1] - sx[a]) * (sy[a + 2] - sy[a]) - (sx[a + 2] - sx[a]) * (sy[a + 1] - sy[a])
            val flip = if (cross < 0f) -1f else 1f
            val tinted = selected != 0 && triHp[t] == selected && triKind[t] != HangarFormat.PART_AIRFRAME
            for (k in 0 until 3) {
                val v = a + k
                val o = i * 3 + k
                pos[o * 2] = sx[v]; pos[o * 2 + 1] = sy[v]
                depth[o] = sz[v]
                tex[o * 2] = uv[v * 2] * tw; tex[o * 2 + 1] = uv[v * 2 + 1] * th
                // the normal turned with the scene (no perspective), towards the viewer on a face seen from behind
                val nx = nrm[v * 3]; val ny = nrm[v * 3 + 1]; val nz = nrm[v * 3 + 2]
                val nx1 = nx * cY + nz * sY
                val nz1 = -nx * sY + nz * cY
                var ny2 = ny * cP + nz1 * sP
                var nz2 = -ny * sP + nz1 * cP
                var nx2 = nx1
                val len = sqrt(nx2 * nx2 + ny2 * ny2 + nz2 * nz2)
                if (len > 1e-4f) { nx2 /= len; ny2 /= len; nz2 /= len }
                if (flip < 0f) { nx2 = -nx2; ny2 = -ny2; nz2 = -nz2 }
                col[o] = lit(c[v], nx2, ny2, nz2, if (tinted) tint else 0)
            }
        }
        drawn = n
        lastMs = (Platform.nowMillis() - t0).toDouble()
        return n
    }

    /** The scene's triangle drawn front-most under ([x], [y]) in the last [render], or -1. */
    fun hit(x: Float, y: Float): Int {
        for (i in drawn - 1 downTo 0) {
            val o = i * 6
            if (inside(x, y, pos[o], pos[o + 1], pos[o + 2], pos[o + 3], pos[o + 4], pos[o + 5])) return order[i]
        }
        return -1
    }

    /** The hardpoint (BMS's number, the app's `Station.n`) of the part drawn front-most under ([x], [y]), 0 for the airframe or nothing. */
    fun hardpointAt(x: Float, y: Float): Int = hit(x, y).let { if (it < 0) 0 else triHp[it] }

    /** Whether any triangle of hardpoint [n] other than the airframe's is in the scene (a pylon, a rack, a store). */
    fun hasParts(n: Int): Boolean = scene.parts.any { it.hardpoint == n && it.kind != HangarFormat.PART_AIRFRAME }

    /** A point of the model's frame where the last [render] put it on the screen. */
    fun project(x0: Float, y0: Float, z0: Float): Offset {
        val x = x0 - scene.cx; val y = y0 - scene.cy; val z = z0 - scene.cz
        val x1 = x * cY + z * sY
        val z1 = -x * sY + z * cY
        val y2 = y * cP + z1 * sP
        val z2 = -y * sP + z1 * cP
        val f = dist / (dist + z2).coerceAtLeast(dist * 0.05f)
        return Offset(midX + x1 * scale * f, midY - y2 * scale * f)
    }

    companion object {
        /** the depth key's range (30 bits: the triangle's index fills the low 32) */
        private const val Q_MAX = 1L shl 30
        /** the camera stands this many radii from the middle: a mild perspective */
        const val PERSPECTIVE = 4.5f
        /** the selected hardpoint's parts, half towards amber */
        const val TINT = 0xFFFFB020.toInt()
        // towards the light, in the camera's frame (x right, y up, z away): from the upper left, a little from the viewer
        private const val LX = -0.48f
        private const val LY = 0.67f
        private const val LZ = -0.57f
        private const val AMBIENT = 0.46f
        private const val DIFFUSE = 0.66f
        private const val RIM = 0.26f

        private fun lit(c: Int, nx: Float, ny: Float, nz: Float, tint: Int): Int {
            val d = (nx * LX + ny * LY + nz * LZ).coerceAtLeast(0f)
            val e = 1f - abs(nz)
            val k = AMBIENT + DIFFUSE * d + RIM * e * e
            var r = (c ushr 16 and 0xFF).toFloat(); var g = (c ushr 8 and 0xFF).toFloat(); var b = (c and 0xFF).toFloat()
            if (tint != 0) {
                r = r * 0.45f + (tint ushr 16 and 0xFF) * 0.55f
                g = g * 0.45f + (tint ushr 8 and 0xFF) * 0.55f
                b = b * 0.45f + (tint and 0xFF) * 0.55f
            }
            val ri = (r * k).toInt().coerceIn(0, 255)
            val gi = (g * k).toInt().coerceIn(0, 255)
            val bi = (b * k).toInt().coerceIn(0, 255)
            return (c and 0xFF000000.toInt()) or (ri shl 16) or (gi shl 8) or bi
        }

        private const val EDGE_EPS = 0.01f

        private fun inside(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Boolean {
            val d1 = (px - bx) * (ay - by) - (ax - bx) * (py - by)
            val d2 = (px - cx) * (by - cy) - (bx - cx) * (py - cy)
            val d3 = (px - ax) * (cy - ay) - (cx - ax) * (py - ay)
            // a point on an edge two triangles share (a quad's diagonal) belongs to both, rounding or not
            val e = EDGE_EPS
            val neg = d1 < -e || d2 < -e || d3 < -e
            val pos = d1 > e || d2 > e || d3 > e
            return !(neg && pos)
        }
    }
}

/** A still and the view it was drawn for (camera and size). */
private class Still(val key: List<Any>, val image: ImageBitmap)

/** How long the view rests before its still is drawn. */
private const val STILL_REST_MS = 150L

/** A [HangarCamera] for this composition. */
@Composable
fun rememberHangarCamera(): HangarCamera = remember { HangarCamera() }

/**
 * The Hangar's 3-D view: [scene] as Falcon BMS draws it, textured with [texture] (its atlas; null while it loads: the
 * scene's colours alone), turned by a drag (with the right or middle button, or Shift, a drag moves it instead), zoomed
 * by the wheel or a pinch ([ZoomMath]'s conventions; two fingers also move it), put back by a double tap. A tap hands
 * [onTap] the hardpoint whose part is front-most under it (0 for the airframe or nothing). The parts on hardpoint
 * [selected] are tinted, and an empty one gets a ring at its slot. Drawn again only when the camera, the size, the
 * scene, the texture or the selection changes; one `Platform.drawMesh` call a frame.
 */
@Composable
fun HangarView(
    scene: HangarFormat.Scene?,
    texture: ImageBitmap?,
    modifier: Modifier = Modifier,
    camera: HangarCamera = rememberHangarCamera(),
    selected: Int = 0,
    onTap: ((Int) -> Unit)? = null,
) {
    val mesh = remember(scene) { scene?.let { HangarMesh(it) } }
    val meshNow by rememberUpdatedState(mesh)
    val tapNow by rememberUpdatedState(onTap)
    val glide = rememberZoomGlide { f, at -> camera.zoomBy(f, at) }
    val draw = Platform.drawMesh
    // the still (HangarStill): once the view has rested, the same frame drawn exactly on the processor, shown until
    // the next move; the atlas's pixels are read once for it
    var viewPx by remember { mutableStateOf(IntSize.Zero) }
    val texels = remember(texture) { arrayOfNulls<HangarTexels>(1) }
    var still by remember(mesh, texture, selected) { mutableStateOf<Still?>(null) }
    fun keyNow(): List<Any> = listOf(camera.yaw, camera.pitch, camera.zoom, camera.panX, camera.panY, viewPx.width, viewPx.height)
    LaunchedEffect(mesh, texture, selected) {
        val m = mesh ?: return@LaunchedEffect
        if (Platform.imageFromArgb == null) return@LaunchedEffect
        snapshotFlow { keyNow() }.collectLatest { key ->
            val w = viewPx.width; val h = viewPx.height
            if (w <= 0 || h <= 0) return@collectLatest
            kotlinx.coroutines.delay(STILL_REST_MS)
            // this very frame's layout (the canvas laid it out with the same figures: nothing is worked out again)
            m.render(w.toFloat(), h.toFloat(), camera.yaw, camera.pitch, camera.zoom, camera.panX, camera.panY, texture?.width ?: 0, texture?.height ?: 0, selected)
            val snap = HangarStill.snapshot(m)
            val img = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val tx = texture?.let { t -> texels[0] ?: HangarTexels.read(t).also { texels[0] = it } }
                val r = HangarStill.draw(snap, tx, w, h)
                Platform.imageFromArgb?.invoke(r.argb, r.w, r.h)
            }
            if (img != null) still = Still(key, img)
        }
    }
    Box(modifier) {
        Canvas(
            Modifier.matchParentSize()
                .onSizeChanged { viewPx = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { glide.stop(); camera.reset() },
                        onTap = { p -> meshNow?.let { m -> tapNow?.invoke(m.hardpointAt(p.x, p.y)) } },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var moved = false
                        var acc = Offset.Zero
                        val slop = viewConfiguration.touchSlop
                        while (true) {
                            val e = awaitPointerEvent()
                            val down = e.changes.filter { it.pressed }
                            if (down.isEmpty()) break
                            val mid = Offset(size.width / 2f, size.height / 2f)
                            if (down.size >= 2) {
                                glide.stop()
                                val c = e.calculateCentroid(useCurrent = true)
                                camera.zoomBy(ZoomMath.pinch(e.calculateZoom()), c - mid)
                                val pan = e.calculatePan()
                                camera.panX += pan.x; camera.panY += pan.y
                                moved = true
                                e.changes.forEach { it.consume() }
                            } else {
                                val ch = down[0]
                                val d = ch.positionChange()
                                if (!moved) { acc += d; if (acc.getDistance() > slop) moved = true }
                                if (moved) {
                                    val move = e.buttons.isSecondaryPressed || e.buttons.isTertiaryPressed || e.keyboardModifiers.isShiftPressed
                                    if (move) { camera.panX += d.x; camera.panY += d.y }
                                    else camera.rotate(d.x, d.y, maxOf(size.width, size.height).toFloat())
                                    ch.consume()
                                }
                            }
                        }
                    }
                }
                .wheelZoom(glide),
        ) {
            // the showroom's floor: lighter under the aircraft, darker at the edges
            drawRect(Brush.verticalGradient(listOf(Hud.Surface2, Hud.Bg), startY = 0f, endY = size.height))
            val m = mesh ?: return@Canvas
            if (draw == null) return@Canvas
            val tw = texture?.width ?: 0
            val th = texture?.height ?: 0
            val n = m.render(size.width, size.height, camera.yaw, camera.pitch, camera.zoom, camera.panX, camera.panY, tw, th, selected)
            val st = still
            if (st != null && st.key == keyNow()) {
                drawImage(st.image, IntOffset.Zero, IntSize(st.image.width, st.image.height), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()))
            } else {
                drawIntoCanvas { c -> draw(c, m.pos, if (texture != null) m.tex else null, m.col, n * 3, texture) }
            }
            // an empty hardpoint picked in the panel: a ring where its store would hang
            if (selected != 0 && !m.hasParts(selected)) {
                m.scene.hardpoints.firstOrNull { it.n == selected }?.let { h ->
                    val p = m.project(h.x, h.y, h.z)
                    val r = 7.dp.toPx()
                    drawCircle(Color(HangarMesh.TINT), r, p, style = Stroke(2.dp.toPx()))
                    drawCircle(Color(HangarMesh.TINT), 2.dp.toPx(), p)
                }
            }
        }
        if (draw == null && scene != null) {
            Text(
                "This device has no way to draw the 3-D view.", fontSize = 12.sp, color = Hud.TextDim,
                modifier = Modifier.align(Alignment.Center).padding(16.dp),
            )
        }
    }
}
