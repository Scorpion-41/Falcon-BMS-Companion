package com.bmscompanion.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.Kneeboard
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.max
import kotlin.math.min

/** Maps theater coordinates (x = north ft, y = east ft) to screen space for the current pan/zoom. */
class MapProjection(val left: Float, val top: Float, val side: Float, val sizeFt: Double, val scale: Float) {
    fun toScreen(xFt: Double, yFt: Double) = Offset(left + (yFt / sizeFt * side).toFloat(), top + ((1 - xFt / sizeFt) * side).toFloat())
    fun toTheater(p: Offset): Pair<Double, Double> = Pair((1 - (p.y - top) / side) * sizeFt, ((p.x - left) / side) * sizeFt)
    /** screen pixels per nautical mile */
    val pxPerNm get() = (side / (sizeFt / 6076.12)).toFloat()
}

class MapState {
    var scale by mutableFloatStateOf(1f)
    var panX by mutableFloatStateOf(0f)
    var panY by mutableFloatStateOf(0f)
    var initialized by mutableStateOf(false)
    /** (xFt, yFt, scale) to centre on at the next layout */
    var pendingFocus by mutableStateOf<Triple<Double, Double, Float>?>(null)
    fun flyTo(xFt: Double, yFt: Double, scale: Float) { pendingSpanNm = null; pendingFocus = Triple(xFt, yFt, scale) }
    /** nautical miles across the map's narrower side, for [flyToSpan]: made a scale at the next layout */
    internal var pendingSpanNm: Double? = null
    /** Centres on (xFt, yFt) with [nm] nautical miles across the map's narrower side. */
    fun flyToSpan(xFt: Double, yFt: Double, nm: Double) { pendingSpanNm = nm; pendingFocus = Triple(xFt, yFt, 1f) }
    /** set by the map while it is shown: its own gliding zoom about its middle ([ZoomMath]) */
    internal var zoomHook: ((Float) -> Unit)? = null
    /** Zooms by [factor] about the middle of the map, gliding as its own + and − keys do (a page that draws its own keys). */
    fun zoomBy(factor: Float) {
        zoomHook?.let { it(factor); return }
        val s = (scale * factor).coerceAtLeast(1f)
        panX *= s / scale; panY *= s / scale; scale = s; initialized = true
    }
}

@Composable
fun rememberMapState() = remember { MapState() }

@Composable
fun TheaterMap(
    imagePath: String?,
    sizeFt: Double,
    modifier: Modifier = Modifier,
    state: MapState = rememberMapState(),
    maxScale: Float = 10f,
    focus: Pair<Double, Double>? = null,
    focusScale: Float = 4f,
    /** start zoomed so the (square) map fills the width of a wide viewport instead of leaving side bands */
    fillWidth: Boolean = false,
    onTap: ((xFt: Double, yFt: Double, proj: MapProjection) -> Unit)? = null,
    /** called when the user pans or zooms (e.g. to stop following a moving aircraft) */
    onUserGesture: (() -> Unit)? = null,
    /** borders, provinces, country/region names and towns (MapLook settings) */
    landmarks: Boolean = true,
    /** a map style for this map alone, leaving the pilot's own choice for every other map untouched */
    style: String? = null,
    /** false on a map that is not the mission map: no target ring, no towns picked out of a briefing */
    mission: Boolean = true,
    /**
     * Cover the box rather than fit inside it: the theater square is never smaller than the widest side, so
     * however far you zoom out the map still fills the frame. On for a dashboard card, which is wider than it
     * is tall and showed black down both sides at the widest zoom; off for a full page, where seeing the whole
     * theater with space round it is the point.
     */
    fillBox: Boolean = false,
    /** + / − buttons (bottom right, above a map's own corner button) */
    zoomButtons: Boolean = true,
    overlay: DrawScope.(MapProjection) -> Unit = {},
) {
    // map style overview + zoom-level tiles, and the landmark layers (MapBase.kt)
    val base = rememberMapBase(imagePath)
    // Read during composition, not only inside the draw: a map that nobody touches — the little one on an
    // airfield page — stayed black until a finger brushed it, because the tiles arrive after the first frame and
    // nothing asked to be drawn again. Counting them here is what asks.
    @Suppress("UNUSED_VARIABLE") val tilesReady = base.images.size
    val geo = if (landmarks) rememberGeo(imagePath, sizeFt) else null
    // close in, every field drawn as its own ground chart (AirfieldDiagrams)
    val diagrams = rememberAirfieldDiagrams(imagePath)
    val landmarkText = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 192)
    // the border and province lines as a picture kept on the GPU between frames (LandmarkLayer)
    val lineGraphics = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val lineLayer = remember(lineGraphics) { LandmarkLayer(lineGraphics) }
    // the airfield diagrams' fills and strokes, kept the same way (DiagramLayer)
    val diagramGraphics = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val diagramLayer = remember(diagramGraphics) { DiagramLayer(diagramGraphics) }
    // bumped a moment after the scale last changed: the lines, drawn scaled while zooming, are then drawn sharp again
    var zoomRest by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.scale }.collectLatest { kotlinx.coroutines.delay(160); zoomRest++ }
    }
    val legacy by produceState<Bitmap?>(null, imagePath) { value = imagePath?.takeIf { mapIdOf(it) == null }?.let { Repo.bitmap(it) } }
    // Callers pass fresh lambdas on every recomposition (live data); keying the gesture detectors on them
    // would restart detection mid-tap, so read the latest callbacks through state instead.
    val tapCb = androidx.compose.runtime.rememberUpdatedState(onTap)
    val gestureCb = androidx.compose.runtime.rememberUpdatedState(onUserGesture)
    // under a dark map the ground stays dark in the light look too: tiles still loading must not flash pale
    BoxWithConstraints(modifier.clipToBounds().background(if (Hud.screenLight && !MapLook.isLight(style ?: MapLook.style)) androidx.compose.ui.graphics.Color(0xFF0F110F) else Hud.Bg)) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        // A board is tall and a theater is square: fitted inside the box, a third of the board would be blank paper.
        // On a board the map covers its box instead, and the smallest zoom becomes the fit rather than the cover, so
        // zooming out still shows the whole theater. A dashboard card asks for the same treatment: it is a wide
        // box, and fitting a square inside it leaves a black band down each side at the widest zoom.
        // Since 1.4.4 every map does (the pilot's request): zoomed out as far as it goes, the theater fills the window,
        // never a black band beside or above it — the smallest zoom is the one at which the square covers the box, and
        // the pan is held inside it. [fillBox] is kept for the callers that asked for it before.
        @Suppress("UNUSED_VARIABLE") val asked = fillBox || Kneeboard.on
        val coverBox = true
        val cover = if (coverBox) max(w, h) else min(w, h)
        // A board is all map: the square never shrinks below the page, or the widest zoom step leaves a band of bare
        // board down one side. (It used to zoom out to the whole theater, which is what put that band there.)
        val minScale = 1f
        // a theater's own map zooms on past the bundled levels to the PC's deepest (MapDeep), whatever the page asked
        @Suppress("NAME_SHADOWING") val maxScale = MapDeep.maxScale(imagePath, cover, maxScale)
        // Nothing but map on a board. The theater is drawn as a square, so panning towards its edge — which is where
        // a mission near the top of the map puts it — slid the square off the page and left a band of bare board
        // above it. The pan is held inside the square whenever the square is big enough to cover the page.
        // The pan is held inside the square so the square always covers the page. This is applied when the
        // projection is worked out, never written back into the state during composition: following the jet moves
        // the pan four times a second, and a clamp that writes state each time it does invalidates the composition,
        // which then re-clamps — the map and the bare board alternated down one edge several times a second.
        /** the pan as it is drawn at [scale]: on a board or a card, held so the square covers the box */
        fun drawnPan(scale: Float): Offset {
            val side = cover * scale
            var px = state.panX
            var py = state.panY
            if (coverBox && w > 0f && h > 0f) {
                px = px.coerceIn(-((side - w) / 2f).coerceAtLeast(0f), ((side - w) / 2f).coerceAtLeast(0f))
                py = py.coerceIn(-((side - h) / 2f).coerceAtLeast(0f), ((side - h) / 2f).coerceAtLeast(0f))
            }
            return Offset(px, py)
        }
        fun proj(): MapProjection {
            val side = cover * state.scale
            val p = drawnPan(state.scale)
            return MapProjection((w - side) / 2 + p.x, (h - side) / 2 + p.y, side, sizeFt, state.scale)
        }
        /**
         * Zooms by [factor] after moving by [by], keeping the point under [p] (canvas pixels) in place; answers the
         * factor applied. It starts from the pan as drawn, not as stored: on a board or a card the stored pan can lie
         * past the edge the drawing holds it to, and anchoring on that made the map jump sideways as it zoomed. (Called
         * from gestures and the glide, never during composition, so writing the held pan back is safe here.)
         */
        fun zoomAt(p: Offset, factor: Float, by: Offset = Offset.Zero): Float {
            val old = state.scale
            val newScale = (old * factor).coerceIn(minScale, maxScale)
            val f = newScale / old
            val np = ZoomMath.keep(Offset(p.x - w / 2, p.y - h / 2), drawnPan(old) + by, f)
            state.panX = np.x
            state.panY = np.y
            state.scale = newScale
            state.initialized = true
            return f
        }
        val glide = rememberZoomGlide { f, at -> gestureCb.value?.invoke(); zoomAt(at, f) }
        androidx.compose.runtime.SideEffect { state.zoomHook = { f -> glide.by(f, Offset(w / 2, h / 2)) } }
        androidx.compose.runtime.DisposableEffect(state) { onDispose { state.zoomHook = null } }
        if (!state.initialized && focus != null && w > 0) {
            state.scale = focusScale
            val side = cover * focusScale
            state.panX = -((focus.second / sizeFt) * side - side / 2).toFloat()
            state.panY = -(((1 - focus.first / sizeFt)) * side - side / 2).toFloat()
            state.initialized = true
        }
        if (!state.initialized && focus == null && fillWidth && w > h * 1.15f && h > 0) {
            state.scale = (w / h).coerceIn(minScale, maxScale)
            state.initialized = true
        }
        state.pendingFocus?.let { (fx, fy, fs) ->
            if (w > 0) {
                val sc = (state.pendingSpanNm?.let { nm -> (sizeFt / 6076.12 / nm * min(w, h) / cover).toFloat() } ?: fs).coerceIn(minScale, maxScale)
                state.pendingSpanNm = null
                val side = cover * sc
                state.scale = sc
                state.panX = -((fy / sizeFt) * side - side / 2).toFloat()
                state.panY = -(((1 - fx / sizeFt)) * side - side / 2).toFloat()
                state.initialized = true
                state.pendingFocus = null
            }
        }
        Canvas(
            Modifier.fillMaxSize()
                // the wheel, a touchpad, a browser's pinch on a pad: measured and glided (ZoomMath)
                .wheelZoom(glide)
                .pointerInput(state, sizeFt, w, h, coverBox, maxScale) {
                    // a pinch or a drag follows the fingers exactly, and takes over from a glide in flight
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        glide.stop()
                        gestureCb.value?.invoke()
                        zoomAt(centroid, ZoomMath.pinch(zoom), pan)
                    }
                }
                .pointerInput(state, sizeFt, w, h) {
                    detectTapGestures(
                        // (not on a kneeboard: OpenKneeboard's cursor double-clicks by accident, and it only zooms in)
                        onDoubleTap = if (com.bmscompanion.app.ui.Kneeboard.on) null else { p -> glide.by(ZoomMath.DOUBLE_TAP, p) },
                        onTap = { p -> tapCb.value?.let { cb -> val pr = proj(); val (x, y) = pr.toTheater(p); cb(x, y, pr) } },
                    )
                },
        ) {
            val pr = proj()
            // a map is drawn exactly as in the dark look whatever the app's: its target ring, landmarks and diagrams, and
            // every caller's symbols (those drawn inside inMapInks keep the maps' inks either way)
            com.bmscompanion.app.ui.theme.onGlass {
            drawMapBase(pr, base, legacy?.asImageBitmap(), style)
            diagramLayer.settled = zoomRest
            diagrams?.let { drawAirfieldDiagrams(pr, it, landmarkText, style?.takeIf { s -> MapLook.styles.any { m -> m.first == s } } ?: MapLook.style, diagramLayer) }
            lineLayer.settled = zoomRest
            geo?.let { drawLandmarks(pr, it, landmarkText, mission, lineLayer, styleOverride = style?.takeIf { s -> MapLook.styles.any { m -> m.first == s } }) }
            overlay(pr)
            }
        }
        if (zoomButtons) MapZoomButtons(
            onZoom = { factor -> glide.by(factor, Offset(w / 2, h / 2)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 17.dp, bottom = 70.dp),
        )
    }
}
