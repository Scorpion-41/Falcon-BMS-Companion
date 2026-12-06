package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Draw
import com.bmscompanion.bms2d.Draw.aa
import com.bmscompanion.bms2d.Draw.fill
import com.bmscompanion.bms2d.Draw.mix
import com.bmscompanion.bms2d.Draw.rr
import com.bmscompanion.bms2d.Draw.stroke
import com.bmscompanion.bms2d.art.BundleWriter
import com.bmscompanion.bms2d.art.UiData
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Path
import org.jetbrains.skia.Rect

/**
 * The toolbars' big buttons drawn new (campaign/TE toolbar `TOOL_TAC_*`, campaign `TOOL_CAMP_*`, dogfight `TOOL_DOG_*`,
 * the commit buttons `TOOL_MAIN_*`): BMS's grey photo-icons become monoline icons over their names, each at its
 * original size, with a hover (`_HV`) and a pressed (`_DN`) picture. Takeoff and Commit are the primary action, in the
 * accent. The face is the colour the restyled toolbar gives that spot (BMS's own face colour mapped by the style), so
 * no edge shows against the bar.
 */
class ToolbarPart(private val p: Plan, private val ui: UiData, private val rs: Restyler) {
    private val t = p.theme

    fun addTo() {
        for ((name, spec) in BUTTONS) {
            val idx = ui.bundleOf(name)?.takeIf(p::owns) ?: continue
            val orig = ui.image(name)?.first ?: continue
            // the bar's colour behind the button: the restyled toolbar tile's, else the picture's own corner
            val bar = spec.bar ?: ui.image("TE_TOOL")?.first?.let { it[it.width / 2, it.height / 2] } ?: orig[2, 2]
            val face = rs.color(bar or (0xFF shl 24))
            val e = p.bundle(idx)
            e.replace[name] = draw(orig.width, orig.height, spec, face, State.NORMAL)
            e.add[name + "_HV"] = BundleWriter.NewImage(name + "_HV", draw(orig.width, orig.height, spec, face, State.HOVER))
            e.add[name + "_DN"] = BundleWriter.NewImage(name + "_DN", draw(orig.width, orig.height, spec, face, State.DOWN))
        }
    }

    /** A custom layout's own toolbar pictures ([Layouts.Slim]), with hover and pressed forms, into the bundle of the picture they stand for. */
    fun addLayout(l: Layouts.Layout, anyTicked: Boolean = false) {
        val mine: (java.io.File) -> Boolean = if (anyTicked) { f -> p.selected(p.ownerOf(f)) } else p::owns
        // the bars' own plain backgrounds, beside the toolbar's picture
        ui.bundleOf("TE_TOOL")?.takeIf(mine)?.let { idx ->
            val bar = ui.image("TE_TOOL")?.first?.let { it[it.width / 2, it.height / 2] } ?: 0xFF202020.toInt()
            val face = rs.color(bar or (0xFF shl 24))
            for (f in l.fills) p.bundle(idx).add[f.to] = BundleWriter.NewImage(f.to, Draw.pictureOver(f.w, f.h, face) { c ->
                if (f.edge == "top") c.drawRect(Rect.makeXYWH(0f, 0f, f.w.toFloat(), 1f), fill(t.line)) else c.drawRect(Rect.makeXYWH(0f, 0f, 1f, f.h.toFloat()), fill(t.line))
            })
        }
        // the mode screens' backdrops, beside BMS's photo each replaces
        for (b in l.backdrops) {
            val idx = ui.bundleOf(b.from)?.takeIf(mine) ?: continue
            p.bundle(idx).add[b.to] = BundleWriter.NewImage(b.to, backdrop(b))
        }
        for (s in l.pictures) {
            val spec = BUTTONS[s.from] ?: continue
            val idx = ui.bundleOf(s.from)?.takeIf(mine) ?: continue
            val orig = ui.image(s.from)?.first ?: continue
            val bar = spec.bar ?: ui.image("TE_TOOL")?.first?.let { it[it.width / 2, it.height / 2] } ?: orig[2, 2]
            val face = rs.color(bar or (0xFF shl 24))
            val e = p.bundle(idx)
            for ((suffix, st) in listOf("" to State.NORMAL, "_HV" to State.HOVER, "_DN" to State.DOWN))
                e.add[s.to + suffix] = BundleWriter.NewImage(s.to + suffix, drawLayout(s, spec, face, st))
        }
    }

    /**
     * A mode screen's backdrop: the style's ground with a faint diagonal sheen, a title bar 48 px tall with its rule,
     * and a raised card (fill, hairline, a slightly lighter top edge) behind each group of controls.
     */
    private fun backdrop(b: Layouts.Backdrop) = Draw.picture(b.w, b.h) { c ->
        val w = b.w.toFloat(); val h = b.h.toFloat()
        c.clear(t.bg)
        // a soft light from the top left, so the ground is not one flat colour
        c.drawRect(Rect.makeWH(w, h), org.jetbrains.skia.Paint().apply {
            shader = org.jetbrains.skia.Shader.makeLinearGradient(0f, 0f, w * 0.6f, h,
                intArrayOf(mix(t.bg, t.panel2, 0.55f), t.bg), null, org.jetbrains.skia.GradientStyle.DEFAULT)
        })
        if (b.bar) {
            c.drawRect(Rect.makeXYWH(0f, 0f, w, 48f), fill(t.panel))
            c.drawRect(Rect.makeXYWH(0f, 48f, w, 1f), fill(t.line))
        }
        c.drawRect(Rect.makeXYWH(b.titleX - 40f, 46f, 80f, 2f), fill(t.accent))
        val rad = t.radius + 2f
        for (r in b.cards) {
            val l = r[0].toFloat(); val tp = r[1].toFloat(); val rr = l + r[2]; val bb = tp + r[3]
            c.drawRRect(rr(l + 2, tp + 4, rr + 2, bb + 6, rad), fill(0xFF000000.toInt(), 60))
            c.drawRRect(rr(l, tp, rr, bb, rad), fill(t.panel))
            c.drawRRect(rr(l, tp, rr, bb, rad), stroke(t.line, 1f))
            c.drawRRect(rr(l + rad, tp, rr - rad, tp + 1f, 0.5f), fill(mix(t.panel, t.text, 0.10f)))
        }
    }

    /** A layout's button: [Layouts.Slim.vertical] icon over a short name (a rail), else icon beside the name (a slim bar). */
    private fun drawLayout(s: Layouts.Slim, spec: Spec, face: Int, st: State) = Draw.pictureOver(s.w, s.h, face) { c ->
        val w = s.w.toFloat(); val h = s.h.toFloat()
        val r = Rect.makeLTRB(2f, 2f, w - 2f, h - 2f)
        val rad = t.radius + 1f
        when {
            spec.primary -> c.drawRRect(rr(r.left, r.top, r.right, r.bottom, rad), fill(when (st) { State.HOVER -> mix(t.accent, t.text, 0.14f); State.DOWN -> mix(t.accent, t.bg, 0.2f); else -> t.accent }))
            st == State.HOVER -> c.drawRRect(rr(r.left, r.top, r.right, r.bottom, rad), fill(mix(face, t.text, 0.09f)))
            st == State.DOWN -> c.drawRRect(rr(r.left, r.top, r.right, r.bottom, rad), fill(mix(face, t.accent, 0.22f)))
            else -> {}
        }
        // the pressed (selected) one also gets the accent marker: a bar under a slim button, beside a rail button
        if (!spec.primary && st == State.DOWN) {
            if (s.vertical) c.drawRRect(rr(2f, h * 0.22f, 5f, h * 0.78f, 1.5f), fill(t.accent))
            else c.drawRRect(rr(w * 0.2f, h - 5f, w * 0.8f, h - 2f, 1.5f), fill(t.accent))
        }
        val ink = when { spec.primary -> t.onAccent; st == State.DOWN -> t.text; st == State.HOVER -> t.text; else -> mix(t.text, t.dim, 0.3f) }
        val label = if (s.vertical) SHORT[s.from] ?: spec.label else spec.label
        if (s.vertical) {
            icon(c, spec.icon, w / 2f, h * 0.40f, ink, if (spec.primary) 0.95f else 0.8f)
            var f = aa(if (spec.primary) Draw.semi else Draw.medium, 12.5f)
            while (f.measureTextWidth(label) > w - 8 && f.size > 9) f = aa(f.typeface!!, f.size - 0.5f)
            c.drawString(label, w / 2f - f.measureTextWidth(label) / 2, h - 12f, f, fill(ink))
        } else {
            var f = aa(if (spec.primary) Draw.semi else Draw.medium, if (spec.primary) 17f else 15f)
            val iconW = 34f
            while (iconW + f.measureTextWidth(label) > w - 20 && f.size > 10) f = aa(f.typeface!!, f.size - 0.5f)
            val total = iconW + f.measureTextWidth(label)
            val x0 = (w - total) / 2f
            icon(c, spec.icon, x0 + 14f, h / 2f, ink, 0.68f)
            c.drawString(label, x0 + iconW, h / 2f + f.metrics.capHeight / 2f, f, fill(ink))
        }
    }

    private enum class State { NORMAL, HOVER, DOWN }
    /** [bar]: the colour BMS fills behind the button (RGB), when its toolbar is a script fill rather than TE_TOOL. */
    private class Spec(val label: String, val icon: String, val primary: Boolean = false, val bar: Int? = null)

    private fun draw(w: Int, h: Int, s: Spec, face: Int, st: State) = Draw.pictureOver(w, h, face) { c ->
        val pad = 6f
        val r = Rect.makeLTRB(pad, pad + 2, w - pad, h - pad)
        val small = h < 70
        if (s.primary) {
            val col = when (st) { State.HOVER -> mix(t.accent, t.text, 0.12f); State.DOWN -> mix(t.accent, t.bg, 0.18f); else -> t.accent }
            c.drawRRect(rr(r.left, r.top, r.right, r.bottom, t.radius + 1f), fill(col))
        } else when (st) {
            State.HOVER -> c.drawRRect(rr(r.left, r.top, r.right, r.bottom, t.radius + 1f), fill(mix(face, t.text, 0.08f)))
            State.DOWN -> { c.drawRRect(rr(r.left, r.top, r.right, r.bottom, t.radius + 1f), fill(mix(face, t.bg, 0.55f)))
                c.drawRect(Rect.makeXYWH(w / 2f - 30f, r.bottom - 3f, 60f, 2f), fill(t.accent)) }
            State.NORMAL -> {}
        }
        val ink = when { s.primary -> t.onAccent; st == State.DOWN -> t.accent; st == State.HOVER -> t.text; else -> mix(t.text, t.dim, 0.25f) }
        val down = if (st == State.DOWN) 1f else 0f
        if (small) {
            // the 50 x 67 help button: icon over a short label
            icon(c, s.icon, w / 2f, h * 0.38f + down, ink, 0.85f)
            val f = aa(Draw.medium, 12f); c.drawString(s.label, w / 2f - f.measureTextWidth(s.label) / 2, h - 12f + down, f, fill(ink))
        } else {
            icon(c, s.icon, w / 2f, h * 0.36f + down, ink, 1f)
            var f = aa(if (s.primary) Draw.semi else Draw.medium, 16f)
            while (f.measureTextWidth(s.label) > w - 20 && f.size > 10) f = aa(f.typeface!!, f.size - 1)
            c.drawString(s.label, w / 2f - f.measureTextWidth(s.label) / 2, h - 20f + down, f, fill(ink))
        }
    }

    /** Monoline icons about 28 px, drawn for the style (no BMS art). */
    private fun icon(c: Canvas, kind: String, x: Float, y: Float, col: Int, k: Float) {
        c.save(); c.translate(x, y); c.scale(k, k)
        val pp = stroke(col, 1.9f)
        when (kind) {
            "oob" -> { c.drawRect(Rect.makeXYWH(-5f, -13f, 10f, 7f), pp); c.drawLine(0f, -6f, 0f, -1f, pp); c.drawLine(-11f, -1f, 11f, -1f, pp)
                for (dx in listOf(-11f, 0f, 11f)) { c.drawLine(dx, -1f, dx, 4f, pp); c.drawRect(Rect.makeXYWH(dx - 4, 4f, 8f, 7f), pp) } }
            "ato" -> { c.drawRRect(rr(-10f, -13f, 10f, 13f, 2f), pp); for (k2 in 0..3) c.drawLine(-6f, -7f + k2 * 5f, 6f, -7f + k2 * 5f, pp) }
            "brief" -> { val q = Path().moveTo(-10f, -13f).lineTo(4f, -13f).lineTo(10f, -7f).lineTo(10f, 13f).lineTo(-10f, 13f).closePath(); c.drawPath(q, pp)
                c.drawLine(-6f, -3f, 6f, -3f, pp); c.drawLine(-6f, 2f, 6f, 2f, pp); c.drawLine(-6f, 7f, 2f, 7f, pp) }
            "load" -> { c.drawLine(-12f, -10f, 12f, -10f, pp); c.drawLine(-4f, -10f, -4f, -6f, pp); c.drawLine(4f, -10f, 4f, -6f, pp)
                c.drawRRect(rr(-4f, -6f, 4f, 10f, 4f), pp); c.drawLine(-4f, 10f, -7f, 13f, pp); c.drawLine(4f, 10f, 7f, 13f, pp) }
            "plan" -> { val q = Path().moveTo(-12f, 10f).lineTo(-4f, -4f).lineTo(4f, 4f).lineTo(12f, -10f); c.drawPath(q, pp)
                listOf(-12f to 10f, -4f to -4f, 4f to 4f, 12f to -10f).forEach { (a, b) -> c.drawCircle(a, b, 2.5f, fill(col)) } }
            "dtc" -> { c.drawRRect(rr(-12f, -8f, 8f, 8f, 2f), pp); c.drawLine(8f, -4f, 12f, -4f, pp); c.drawLine(8f, 4f, 12f, 4f, pp)
                for (k2 in 0..2) c.drawLine(-8f + k2 * 5f, -3f, -8f + k2 * 5f, 3f, pp) }
            "help" -> { c.drawCircle(0f, 0f, 12f, pp); val f = aa(Draw.semi, 17f); c.drawString("?", -f.measureTextWidth("?") / 2, 6f, f, fill(col)) }
            "levels" -> { c.drawLine(-12f, 12f, 12f, 12f, pp); listOf(-8f to 6f, -1f to 14f, 6f to 20f).forEach { (bx, bh) -> c.drawRect(Rect.makeXYWH(bx, 12f - bh, 5f, bh), pp) } }
            "replay" -> { c.drawCircle(0f, 0f, 12f, pp); val q = Path().moveTo(-4f, -6f).lineTo(7f, 0f).lineTo(-4f, 6f).closePath(); c.drawPath(q, fill(col)) }
            "wings" -> { val q = Path().moveTo(0f, -4f).lineTo(-14f, -8f).lineTo(-6f, 2f).lineTo(0f, 0f).lineTo(6f, 2f).lineTo(14f, -8f).closePath(); c.drawPath(q, pp)
                c.drawCircle(0f, 6f, 4f, pp) }
            "squadron" -> { for (dy in listOf(-8f, -1f, 6f)) { val q = Path().moveTo(-10f, dy + 6f).lineTo(0f, dy).lineTo(10f, dy + 6f); c.drawPath(q, pp) } }
            "jet" -> { val q = Path().moveTo(16f, 0f).lineTo(5f, -3f).lineTo(-4f, -14f).lineTo(-9f, -14f).lineTo(-5f, -3f).lineTo(-12f, -2f)
                .lineTo(-15f, -7f).lineTo(-17f, -7f).lineTo(-16f, 0f).lineTo(-17f, 7f).lineTo(-15f, 7f).lineTo(-12f, 2f).lineTo(-5f, 3f)
                .lineTo(-9f, 14f).lineTo(-4f, 14f).lineTo(5f, 3f).closePath(); c.drawPath(q, fill(col)) }
            "jets" -> { for (dx in listOf(-9f, 9f)) { c.save(); c.translate(dx, 0f); c.scale(0.7f, 0.7f); icon(c, "jet", 0f, 0f, col, 1f); c.restore() } }
        }
        c.restore()
    }

    companion object {
        /** Shorter names where a rail's button is narrow. */
        private val SHORT = mapOf("TOOL_TAC_FLPH" to "Plan", "TOOL_TAC_DTC" to "DTC", "TOOL_CAMP_SIHO" to "Sierra H.", "TOOL_CAMP_SQND" to "Squadron",
            "TOOL_CAMP_REPL" to "Replay", "TOOL_CAMP_FLEV" to "Forces", "TOOL_TAC_BRIF" to "Briefing")
        private val BUTTONS: Map<String, Spec> = linkedMapOf(
            "TOOL_TAC_OOB" to Spec("OOB", "oob"), "TOOL_TAC_ATO" to Spec("ATO", "ato"), "TOOL_TAC_BRIF" to Spec("Briefing", "brief"),
            "TOOL_TAC_PLOD" to Spec("Loadout", "load"), "TOOL_TAC_FLPH" to Spec("Flight Plan", "plan"), "TOOL_TAC_DTC" to Spec("Data Cartridge", "dtc"),
            "TOOL_TAC_HELP" to Spec("Help", "help"), "TOOL_TAC_FLY" to Spec("Take Off", "jet", primary = true),
            "TOOL_CAMP_FLEV" to Spec("Force Levels", "levels"), "TOOL_CAMP_REPL" to Spec("JSTAR Replay", "replay"),
            "TOOL_CAMP_SIHO" to Spec("Sierra Hotel", "wings"), "TOOL_CAMP_SQND" to Spec("Fighter Squadron", "squadron"),
            "TOOL_DOG_FIGHT" to Spec("Take Off", "jet", primary = true), "TOOL_DOG_HELP" to Spec("Help", "help"),
            "TOOL_MAIN_CPCO" to Spec("Commit Online", "jets", primary = true), "TOOL_MAIN_CPSG" to Spec("Commit", "jets", primary = true),
            "TOOL_MAIN_DFCO" to Spec("Commit Online", "jets", primary = true), "TOOL_MAIN_DFSG" to Spec("Commit", "jets", primary = true),
            "TOOL_MAIN_TECO" to Spec("Commit Online", "jets", primary = true), "TOOL_MAIN_TESG" to Spec("Commit", "jets", primary = true),
            "TOOL_MAIN_HELP" to Spec("Help", "help"),
            // the FHD toolbars of Dogfight, Instant Action, campaign select and TE load (a script fill of 22 53 70 behind them)
            "TAKE_OFF_BUTTON_SP" to Spec("Commit", "jet", primary = true, bar = FHD_BAR),
            "TAKE_OFF_BUTTON_MP" to Spec("Commit MP", "jets", primary = true, bar = FHD_BAR),
            "HELP_BTN" to Spec("Help", "help", bar = FHD_BAR),
        )
        val NAMES: Set<String> get() = BUTTONS.keys
        private const val FHD_BAR = (22 shl 16) or (53 shl 8) or 70
    }
}
