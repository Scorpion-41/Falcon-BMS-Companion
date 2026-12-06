package com.bmscompanion.desktop.ui.command.inspectors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.ui.command.MiniChip
import com.bmscompanion.desktop.ui.command.MiniWrap
import com.bmscompanion.desktop.ui.command.Tip

// How much to shift a time by, the way a pilot thinks of it: later or earlier, then days, hours and minutes each in
// its own box with arrows (and the mouse wheel), and a row of common amounts. Replaces the typed "+2h" box, which
// read only one unit at a time ("+2h25m" did not read — a tester's video).

/** The amount being chosen; [ms] is signed. */
@Stable
class ShiftAmount(hours: Int = 0, minutes: Int = 0) {
    var later by mutableStateOf(true)
    var days by mutableIntStateOf(0)
    var hours by mutableIntStateOf(hours)
    var minutes by mutableIntStateOf(minutes)

    val ms: Long get() = (if (later) 1L else -1L) * (days * 86_400_000L + hours * 3_600_000L + minutes * 60_000L)

    fun set(totalMinutes: Int) {
        later = totalMinutes >= 0
        val a = kotlin.math.abs(totalMinutes)
        days = a / 1440; hours = (a % 1440) / 60; minutes = a % 60
    }

    fun clear() { days = 0; hours = 0; minutes = 0 }

    /** "2 h 25 min later", "1 day 30 min earlier", or "no change". */
    fun words(): String {
        if (days == 0 && hours == 0 && minutes == 0) return "no change"
        val parts = buildList {
            if (days > 0) add(if (days == 1) "1 day" else "$days days")
            if (hours > 0) add("$hours h")
            if (minutes > 0) add("$minutes min")
        }
        return parts.joinToString(" ") + if (later) " later" else " earlier"
    }

    companion object {
        /** The common amounts, in minutes. */
        val PRESETS = listOf(-60, -30, 15, 30, 60, 120, 360, 1440)
        fun presetText(m: Int): String {
            val s = if (m < 0) "−" else "+"
            val a = kotlin.math.abs(m)
            return s + when { a % 1440 == 0 -> "${a / 1440} d"; a % 60 == 0 -> "${a / 60} h"; else -> "$a min" }
        }
    }
}

/** The picker: Later/Earlier, the three boxes, then the common amounts. */
@Composable
internal fun ShiftAmountPicker(amount: ShiftAmount, presets: Boolean = true) {
    Column {
        MiniWrap {
            MiniChip("Later  +", amount.later) { amount.later = true }
            MiniChip("Earlier  −", !amount.later) { amount.later = false }
        }
        MiniWrap {
            UnitBox(amount.days, 0..30, "d", "days") { amount.days = it }
            UnitBox(amount.hours, 0..23, "h", "hours (0-23)") { amount.hours = it }
            UnitBox(amount.minutes, 0..59, "min", "minutes (0-59)") { amount.minutes = it }
        }
        if (presets) MiniWrap {
            for (p in ShiftAmount.PRESETS) {
                val on = amount.ms == p * 60_000L
                MiniChip(ShiftAmount.presetText(p), on) { amount.set(p) }
            }
        }
    }
}

/** One unit: ▾ [n] ▴ and its name; typing takes digits only, the arrows and the wheel step, wrapping at the ends. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun UnitBox(value: Int, range: IntRange, unit: String, tip: String, set: (Int) -> Unit) {
    fun step(by: Int) {
        val span = range.last - range.first + 1
        set(((value - range.first + by) % span + span) % span + range.first)
    }
    Tip("$tip — type, use the arrows, or turn the mouse wheel") {
        Row(
            Modifier.clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.Outline.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                .onPointerEvent(PointerEventType.Scroll) { e ->
                    val dy = e.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (dy < 0) step(1) else if (dy > 0) step(-1)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                if (value == 0) "0" else value.toString(),
                { t ->
                    val d = t.filter { it.isDigit() }.takeLast(3)
                    set((d.toIntOrNull() ?: 0).coerceIn(range))
                },
                singleLine = true,
                textStyle = TextStyle(color = if (value != 0) Hud.Amber else Hud.Text, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Hud.Amber),
                modifier = Modifier.width(30.dp).background(Hud.Bg.copy(alpha = 0.6f)).padding(vertical = 3.dp)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) false
                        else when (e.key) { Key.DirectionUp -> { step(1); true }; Key.DirectionDown -> { step(-1); true }; else -> false }
                    },
            )
            // a spinner: ▴ over ▾ beside the number (the two either side made a row wider than the Campaign page's column)
            androidx.compose.foundation.layout.Column {
                Arrow("▴") { step(1) }
                Arrow("▾") { step(-1) }
            }
            Text(unit, color = Hud.TextDim, fontSize = 11.5.sp, modifier = Modifier.padding(start = 2.dp, end = 6.dp))
        }
    }
}

@Composable
private fun Arrow(glyph: String, onClick: () -> Unit) =
    Text(glyph, color = Hud.TextDim, fontSize = 9.sp, lineHeight = 10.sp, modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp))
