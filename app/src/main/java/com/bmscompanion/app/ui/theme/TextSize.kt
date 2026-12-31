package com.bmscompanion.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bmscompanion.app.data.Repo

/**
 * The size of the app's text and buttons, on every platform (Setup › Display): the density the whole app is drawn at,
 * so a larger size also means the layouts of a narrower screen. Each device its own (pref [PREF], on the PC the older
 * `pc_ui_scale`; both left out of MissionSync). The PC and the browser apply [factor] round the app; Android takes it
 * into the activity's own configuration (menus and dialogs read that, not the app's density), so there [onChosen]
 * makes the activity again. The Planner's form pages always fit the window, whatever it is.
 */
object TextSize {
    const val PREF = "ui_scale_pct"
    val key: String get() = if (Repo.deviceKind == "PC") "pc_ui_scale" else PREF

    /** The sizes offered; the PC's Ctrl keys go in steps of ten between [MIN] and [MAX]. */
    val CHOICES = listOf(90, 100, 110, 125, 150)
    const val MIN = 70
    const val MAX = 200

    /** A choice that would leave less than this many dp across is not offered (a phone at 150 %). */
    const val NARROWEST = 300

    var percent by mutableIntStateOf(100)
        private set
    val factor: Float get() = percent / 100f

    var onChosen: () -> Unit = {}

    fun load() { percent = Repo.getInt(key, 100).coerceIn(MIN, MAX) }

    fun choose(p: Int) {
        val n = p.coerceIn(MIN, MAX)
        if (n == percent) return
        percent = n
        Repo.putInt(key, n)
        onChosen()
    }
}
