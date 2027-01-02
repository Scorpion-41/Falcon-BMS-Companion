package com.bmscompanion.web

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toComposeImageBitmap

/**
 * `Platform.drawMesh` in the browser (the Hangar's 3-D view): Skia's `drawVertices`, the texture as an image shader with
 * linear filtering, the vertex colours multiplied with it (MODULATE). The shader is kept for the last textures handed
 * in, so the GPU's copy of a 4096-pixel atlas is made once rather than at every frame. The PC has the same
 * function (desktop `SkiaMesh.kt`).
 */
object SkiaMesh {
    private class Held(val bitmap: ImageBitmap, val image: org.jetbrains.skia.Image, val shader: org.jetbrains.skia.Shader)
    private val held = ArrayList<Held>(2)

    /** `Platform.releaseMesh`: the textures and the graphics card's copies of them let go. Called when no view draws them. */
    fun release() {
        paint.shader = null
        for (h in held) runCatching { h.shader.close(); h.image.close(); h.bitmap.asSkiaBitmap().close() }
        held.clear()
    }

    // white: MODULATE multiplies the vertex colours with the shader, and with no shader (no atlas yet) with the
    // paint's own colour, which is opaque black by default
    private val paint = org.jetbrains.skia.Paint().apply { color = 0xFFFFFFFF.toInt() }

    private fun shaderOf(t: ImageBitmap): org.jetbrains.skia.Shader? {
        held.firstOrNull { it.bitmap === t }?.let { return it.shader }
        val img = runCatching { org.jetbrains.skia.Image.makeFromBitmap(t.asSkiaBitmap()) }.getOrNull() ?: return null
        val sh = img.makeShader(
            org.jetbrains.skia.FilterTileMode.CLAMP, org.jetbrains.skia.FilterTileMode.CLAMP,
            org.jetbrains.skia.SamplingMode.LINEAR, null,
        )
        // the texture before this one: not drawn any more once this one is
        while (held.size >= 1) held.removeAt(0).let { runCatching { if (paint.shader === it.shader) paint.shader = null; it.shader.close(); it.image.close() } }
        held += Held(t, img, sh)
        return sh
    }

    fun draw(
        canvas: androidx.compose.ui.graphics.Canvas, positions: FloatArray, texCoords: FloatArray?, colors: IntArray,
        vertexCount: Int, texture: ImageBitmap?,
    ) {
        val n = (vertexCount / 3) * 3
        if (n <= 0) return
        val shader = texture?.let { shaderOf(it) }
        val pos = if (positions.size == n * 2) positions else positions.copyOf(n * 2)
        val col = if (colors.size == n) colors else colors.copyOf(n)
        val tex = if (shader == null || texCoords == null) null else if (texCoords.size == n * 2) texCoords else texCoords.copyOf(n * 2)
        paint.shader = if (tex != null) shader else null
        canvas.nativeCanvas.drawVertices(
            org.jetbrains.skia.VertexMode.TRIANGLES, pos, col, tex, null, org.jetbrains.skia.BlendMode.MODULATE, paint,
        )
    }

    /** `Platform.imageFromArgb`: ARGB ints (not premultiplied) as a Skia raster image; little-endian ints are BGRA bytes. */
    fun imageFromArgb(argb: IntArray, width: Int, height: Int): ImageBitmap? = runCatching {
        val n = width * height
        val bytes = ByteArray(n * 4)
        for (i in 0 until n) {
            val c = argb[i]
            val o = i * 4
            bytes[o] = c.toByte(); bytes[o + 1] = (c shr 8).toByte(); bytes[o + 2] = (c shr 16).toByte(); bytes[o + 3] = (c ushr 24).toByte()
        }
        val info = org.jetbrains.skia.ImageInfo(width, height, org.jetbrains.skia.ColorType.BGRA_8888, org.jetbrains.skia.ColorAlphaType.UNPREMUL)
        org.jetbrains.skia.Image.makeRaster(info, bytes, width * 4).toComposeImageBitmap()
    }.getOrNull()
}
