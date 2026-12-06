package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.engine.Applier
import com.bmscompanion.bms2d.engine.Install
import com.bmscompanion.bms2d.engine.Preview
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * The pictures the program shows, made from the real output in memory (never written into the install). Run when a
 * style or the generators change: `bms2d previews <BMS folder> <scratch folder>`.
 * - `resources/previews/<style id>.png` (640 × 360): every style, the custom layouts too, on **the same page**, the base
 *   main menu, as BMS lays it out with the style applied (a custom layout's own menu).
 * - `resources/textpreviews/<normal|larger>.png`: the Setup tabs in the first style at each text size, so the
 *   Text choice shows what it changes.
 */
object Previews {
    fun run(bms: File, scratch: File) {
        val inst = Install(bms)
        val res = File("bms2d/src/main/resources/previews").apply { mkdirs() }
        for (t in Mockups.ALL) {
            val p = Preview(inst, null, t, Applier.Options(roots = setOf("")))
            try { p.build { }; write(p.screen("Main menu"), 640, 360, File(res, "${t.id}.png")) } finally { p.close() }
            println("${t.name}: preview written")
        }
        val txt = File("bms2d/src/main/resources/textpreviews").apply { mkdirs() }
        for ((name, larger) in listOf("normal" to false, "larger" to true)) {
            val p = Preview(inst, null, Mockups.THEMES[0], Applier.Options(roots = setOf(""), largerText = larger))
            try { p.build { }; val c = TEXT_CROP; write(p.screen(TEXT_SCREEN).crop(c[0], c[1], c[2], c[3]), c[2], c[3], File(txt, "$name.png")) } finally { p.close() }
            println("text $name: preview written")
        }
    }

    /** The screen and the piece of it (x, y, w, h at 1920 × 1080) the text pictures show: set from a look at the renders. */
    var TEXT_SCREEN = "Setup"
    var TEXT_CROP = intArrayOf(280, 62, 560, 110)

    private fun Pixels.crop(x: Int, y: Int, w: Int, h: Int): Pixels = Pixels(w, h).also { o ->
        for (yy in 0 until h) for (xx in 0 until w) o.argb[yy * w + xx] = argb[(y + yy) * width + x + xx] }

    private fun write(px: Pixels, w: Int, h: Int, out: File) {
        val full = px.toImage()
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            drawImage(if (w == px.width && h == px.height) full else full.getScaledInstance(w, h, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null); dispose()
        }
        ImageIO.write(img, "png", out)
    }
}
