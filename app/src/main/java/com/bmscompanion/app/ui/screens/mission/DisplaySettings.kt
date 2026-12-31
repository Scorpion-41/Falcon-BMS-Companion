package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.headBand
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.ui.theme.AppLook
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.ui.theme.LookMode
import com.bmscompanion.app.ui.theme.PanelDark
import com.bmscompanion.app.ui.theme.PanelLight
import com.bmscompanion.app.ui.theme.PanelOlive
import com.bmscompanion.app.ui.theme.PanelSand
import com.bmscompanion.app.ui.theme.Skin
import com.bmscompanion.app.ui.theme.TextSize

/**
 * Setup › Display: how the app looks on this device — its colours ([AppLook]), each choice a miniature of the app drawn
 * in that look, and the size of its text and buttons ([TextSize]), each key's letters at their own size. Applied at
 * once and kept by each device for itself. A page of its own, in the open rather than in a card: as small chips among
 * the preferences they were missed.
 */
@Composable
fun DisplaySettings() {
    if (Hud.onPaper) return
    Column(Modifier.fillMaxWidth()) {
        Heading("Appearance")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 620.dp) 5 else if (maxWidth >= 460.dp) 3 else 2
            val gap = if (columns == 5) 12.dp else 8.dp
            Column(Modifier.widthIn(max = 980.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                for (row in LookMode.entries.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (m in row) LookTile(m, AppLook.mode == m, Modifier.weight(1f)) { AppLook.choose(m) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Olive is a softer dark, Sand a softer light. Airfield diagrams follow the look; maps, cockpit displays and the VR boards keep their own colours.",
            fontSize = 12.5.sp, color = Hud.TextDim,
        )
        Spacer(Modifier.height(22.dp))
        Heading("Text size")
        TextSizeKeys()
        Spacer(Modifier.height(8.dp))
        Text(
            "Text of the whole app and the keys that carry it, at once; keys with only an icon keep their size. The Planner's form pages always fit the window." +
                if (com.bmscompanion.app.data.Repo.deviceKind == "PC") " Also Ctrl and + or − on any page, Ctrl 0 for 100 %." else "",
            fontSize = 12.5.sp, color = Hud.TextDim,
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Heading(title: String) {
    Box(Modifier.fillMaxWidth().then(Modifier.headBand()).padding(horizontal = 8.dp, vertical = 5.dp)) {
        Text(title.uppercase(java.util.Locale.US), style = com.bmscompanion.app.ui.components.headingStyle(), color = Hud.Head)
    }
    Spacer(Modifier.height(12.dp))
}

private val TILE = RoundedCornerShape(3.dp)

/** One look: a miniature of the app in that look over its name; the chosen one in a brass frame with a tick. */
@Composable
private fun LookTile(m: LookMode, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(TILE).border(if (on) 2.dp else 1.dp, if (on) Hud.Amber else Hud.OutlineStrong, TILE)
            .clickable(onClickLabel = "Use the ${m.label} look", role = Role.RadioButton, onClick = onClick)
            .padding(if (on) 2.dp else 1.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(92.dp)) {
            when (m) {
                LookMode.DARK -> miniature(PanelDark)
                LookMode.OLIVE -> miniature(PanelOlive)
                LookMode.SAND -> miniature(PanelSand)
                LookMode.LIGHT -> miniature(PanelLight)
                LookMode.SYSTEM -> {
                    miniature(PanelDark)
                    val half = Path().apply { moveTo(size.width * 0.62f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width * 0.38f, size.height); close() }
                    clipPath(half) { miniature(PanelLight) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(34.dp).background(Hud.Surface).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(m.label.uppercase(java.util.Locale.US), Modifier.weight(1f), style = LocalExtra.current.legend, color = if (on) Hud.Amber else Hud.Text, maxLines = 1, softWrap = false)
            if (on) Icon(Icons.Default.Check, null, tint = Hud.Amber, modifier = Modifier.size(16.dp))
        }
    }
}

/** The app in small, in [s]'s own colours: the rail, a page's title and two plates, a line of lamps. */
private fun DrawScope.miniature(s: Skin) {
    val d = density
    drawRect(s.bg)
    val rail = 22f * d
    drawRect(s.surface, size = Size(rail, size.height))
    drawRect(s.outline, topLeft = Offset(rail, 0f), size = Size(d, size.height))
    for (i in 0..3) drawRoundRect(if (i == 0) s.amber else s.textFaint, Offset(7f * d, (12f + i * 18f) * d), Size(8f * d, 8f * d), CornerRadius(1.5f * d))
    drawRect(s.amber, topLeft = Offset(0f, 9f * d), size = Size(2f * d, 14f * d))
    val x = rail + 10f * d
    val w = size.width - x - 10f * d
    drawRect(s.text, Offset(x, 10f * d), Size(w * 0.42f, 5f * d))
    val gap = 7f * d
    val pw = (w - gap) / 2
    for (i in 0..1) {
        val px = x + i * (pw + gap)
        val at = Offset(px, 23f * d)
        val sz = Size(pw, 40f * d)
        drawRoundRect(s.surface, at, sz, CornerRadius(2f * d))
        drawRoundRect(s.outline, at, sz, CornerRadius(2f * d), Stroke(d))
        drawRect(s.text, Offset(px + 6f * d, 31f * d), Size(pw * 0.55f, 3.5f * d))
        drawRect(s.textDim, Offset(px + 6f * d, 41f * d), Size(pw * 0.72f, 2.5f * d))
        drawRect(s.textFaint, Offset(px + 6f * d, 49f * d), Size(pw * 0.4f, 2.5f * d))
    }
    listOf(s.green, s.amber, s.cyan, s.red).forEachIndexed { i, c -> drawRect(c, Offset(x + i * 13f * d, 74f * d), Size(7f * d, 7f * d)) }
}

/** The sizes offered here: none that would leave the screen narrower than the app's narrowest layout. */
@Composable
private fun sizes(): List<Int> {
    val c = LocalConfiguration.current
    val narrow = minOf(c.screenWidthDp, c.screenHeightDp) * TextSize.factor // at 100 %
    return TextSize.CHOICES.filter { it <= 100 || it == TextSize.percent || narrow * 100f / it >= TextSize.NARROWEST }
}

@Composable
private fun TextSizeKeys() {
    val sizes = sizes()
    Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().height(62.dp).clip(TILE).border(1.dp, Hud.OutlineStrong, TILE)) {
        sizes.forEachIndexed { i, p ->
            val on = TextSize.percent == p
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline))
            Box(
                Modifier.weight(1f).fillMaxHeight().background(if (on) Hud.Surface3 else Hud.Surface)
                    .clickable(onClickLabel = "Text at $p %", role = Role.RadioButton) { TextSize.choose(p) },
            ) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    // the letters at that size whatever the size in use
                    val sp = 15f * p / 100f / TextSize.factor
                    Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                        Text("Aa", fontSize = sp.sp, lineHeight = (sp * 1.2f).sp, color = if (on) Hud.Amber else Hud.Text, maxLines = 1, softWrap = false)
                    }
                    Text("$p %", fontSize = 12.sp, lineHeight = 14.sp, color = if (on) Hud.Amber else Hud.TextDim, maxLines = 1, softWrap = false)
                }
                if (on) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(Hud.Amber))
            }
        }
    }
    if (TextSize.percent !in sizes) Text("Now ${TextSize.percent} %", Modifier.padding(top = 6.dp), fontSize = 12.5.sp, color = Hud.TextDim)
}
