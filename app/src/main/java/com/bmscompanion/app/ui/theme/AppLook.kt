package com.bmscompanion.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.bmscompanion.app.data.Repo

/** Setup's Display page: the screen's panel dark, olive (field green, a dark look), sand (parchment, a light one), light, or as the device's system is set. */
enum class LookMode(val key: String, val label: String) {
    DARK("dark", "Dark"), OLIVE("olive", "Olive"), SAND("sand", "Sand"), LIGHT("light", "Light"), SYSTEM("system", "Follow system"),
}

/**
 * Which look the screen has ([HudSkin.light], and [HudSkin.sand] for the parchment one, which is a light look with its own
 * palette, [HudSkin.olive] for the green one, a dark look with its own). Each device keeps its own (pref [PREF], not synced: a tablet in a sunlit room and the PC's window at night
 * are the usual pair), dark until chosen. Each platform's entry point calls [load] before its first frame, feeds
 * [systemLight] and sets [onApplied] for what Compose does not draw (system bars, the title bar, the page behind the
 * canvas), painting it in [ground]. A kneeboard is never light or dark by this.
 */
object AppLook {
    const val PREF = "app_look"

    var mode by mutableStateOf(LookMode.DARK)
        private set

    /** Whether the device's system asks for a light look; told by the platform ([systemChanged]). */
    var systemLight by mutableStateOf(false)
        private set

    var onApplied: (light: Boolean) -> Unit = {}

    val light: Boolean get() = HudSkin.light

    /** The panel's ground in use, for what a platform paints before or behind the app. */
    val ground: Int get() = HudSkin.panel.bg.toArgb()

    fun load() {
        val saved = Repo.getString(PREF)
        mode = LookMode.entries.firstOrNull { it.key == saved } ?: LookMode.DARK
        apply()
    }

    fun choose(m: LookMode) {
        mode = m
        Repo.putString(PREF, m.key)
        apply()
    }

    fun systemChanged(light: Boolean) {
        if (systemLight == light) return
        systemLight = light
        apply()
    }

    /** A developer check's look: never read from, or written to, the prefs. */
    fun forCheck(m: LookMode) {
        mode = m
        apply()
    }

    fun forCheck(light: Boolean) = forCheck(if (light) LookMode.LIGHT else LookMode.DARK)

    private fun apply() {
        val sand = mode == LookMode.SAND
        val light = sand || mode == LookMode.LIGHT || (mode == LookMode.SYSTEM && systemLight)
        val olive = mode == LookMode.OLIVE
        if (HudSkin.sand != sand) HudSkin.sand = sand
        if (HudSkin.olive != olive) HudSkin.olive = olive
        if (HudSkin.light != light) HudSkin.light = light
        onApplied(light)
    }
}
