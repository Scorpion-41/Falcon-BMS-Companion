package com.bmscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.hangar.HangarClient
import com.bmscompanion.app.data.hangar.rememberHangar
import com.bmscompanion.app.data.wdp.PerformanceLoadout
import com.bmscompanion.app.ui.components.HangarView
import com.bmscompanion.app.ui.components.rememberHangarCamera
import com.bmscompanion.app.ui.screens.wdp.LoadoutInks
import com.bmscompanion.app.ui.screens.wdp.LoadoutPreview
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.hudRound

/** A loadout as the Hangar's routes take it (`n:key:count,…`): seat [seat] of [l]. */
fun hangarLoadText(l: PerformanceLoadout, seat: Int): String =
    HangarClient.loadText(l.seats.getOrNull(seat).orEmpty().map { (hp, s) -> HangarClient.Load(hp, s.key, s.count) })

/**
 * The loadout preview of the Planner's Loadout window and the Briefing's Loadout card: the jet in 3-D with seat
 * [seat]'s stores on it, as the Hangar draws it ([HangarView], the BMS PC's scene of [aircraft] in [theater]), while
 * the PC can draw it; else — no PC, an older one, a jet it has no model of, or no aircraft known — the schematic
 * ([LoadoutPreview], drawn with [inks]). [rev] is bumped by every change of the loadout. A store tapped in either picks
 * its station ([onStation]); **OPEN IN HANGAR ›** takes the aircraft and this loadout to Reference → Hangar
 * ([HangarEntry.open]), shown only where an aircraft is known.
 */
@Composable
fun HangarLoadoutPreview(
    theater: String?, aircraft: String?, l: PerformanceLoadout, seat: Int, rev: Int, modifier: Modifier,
    inks: LoadoutInks = LoadoutInks.LIGHT, onOpened: (() -> Unit)? = null, onStation: ((Int) -> Unit)? = null,
) {
    val load = remember(l, seat, rev) { hangarLoadText(l, seat) }
    val h = rememberHangar(theater.orEmpty(), if (theater == null) "" else aircraft.orEmpty(), 0, true, load, 2048)
    val camera = rememberHangarCamera()
    Box(modifier) {
        val scene = h.scene
        if (scene != null && h.missing == null) {
            HangarView(scene, h.atlas, Modifier.fillMaxSize(), camera, 0, onStation?.let { f -> { hp: Int -> if (hp > 0) f(hp) } })
            if (h.loading) CircularProgressIndicator(
                Modifier.align(Alignment.TopStart).padding(10.dp).size(18.dp), color = Hud.Amber, strokeWidth = 2.dp,
            )
        } else {
            @Suppress("UNUSED_VARIABLE") val r = rev
            LoadoutPreview(l, seat, Modifier.fillMaxSize().padding(12.dp), inks, onStation)
        }
        if (!aircraft.isNullOrEmpty() && HangarEntry.opener != null) {
            val onDark = scene != null && h.missing == null || inks == LoadoutInks.DARK
            Text(
                "OPEN IN HANGAR ›", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = if (onDark) Hud.Amber else androidx.compose.ui.graphics.Color(0xFF8A5A00),
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(hudRound(6))
                    .background(if (onDark) Hud.Bg.copy(alpha = 0.6f) else androidx.compose.ui.graphics.Color(0x14000000))
                    .clickable { onOpened?.invoke(); HangarEntry.open(aircraft, load) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}
