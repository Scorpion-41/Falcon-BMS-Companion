package com.bmscompanion.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Whether the pilot can see the app at all: false while the PC's window is minimized, the Android app is in the
 * background (or the screen is off) and the browser's tab is hidden. Every loop that asks the PC for something to show
 * waits for it ([await]) before each round, so an app nobody looks at costs nothing; the first round after it comes back
 * is immediate. What the PC does by itself (the pages at a PRINT, the radio log, serving devices) never asks it.
 *
 * True by default and in every headless check. Never false for a VR board: OpenKneeboard draws it off screen and may call
 * it hidden. The PC's window counts as seen while another program covers it (it may be on show in a headset or a
 * recording through a window capture); only minimized is unseen.
 */
object AppVisible {
    private val state = MutableStateFlow(true)
    val flow: StateFlow<Boolean> = state
    val on: Boolean get() = state.value

    fun set(visible: Boolean) { state.value = visible }

    /** Returns at once while the app is seen, else when it is seen again. */
    suspend fun await() { if (!state.value) state.first { it } }
}

/**
 * The stores of decoded pictures, tiles and data that only save time, and can be handed back whenever the memory is worth
 * more elsewhere: when the window goes to the tray or is minimized, when Falcon BMS enters 3D, when Android asks. Each
 * store says how to empty itself once, from its own `init`, so a store never used is never in the list. What is emptied is
 * read or drawn again the next time a page asks for it, and a page on screen keeps what it holds.
 *
 * Called on the app's main thread. A store the PC's server threads use too takes its own lock.
 */
object MemoryCare {
    private val drops = LinkedHashMap<String, () -> Unit>()

    /** What the platform does once the stores are empty (the PC collects the garbage and returns the memory to Windows). */
    var after: ((why: String) -> Unit)? = null

    fun onTrim(name: String, drop: () -> Unit) { drops[name] = drop }

    /** Empties every store, or only [only]'s. Never throws. */
    fun trim(why: String, only: Collection<String>? = null) {
        for ((name, drop) in drops.entries.toList()) if (only == null || name in only) runCatching { drop() }
        runCatching { after?.invoke(why) }
    }

    const val HANGAR = "hangar"
}

/**
 * The catalogue's repeated words kept once. The aircraft list names the same stores, racks and theaters about a hundred
 * thousand times over, and the decoder makes a new text for each: one text, one store line and one station's list for all
 * that are equal take a fraction of it. What the lists say is unchanged.
 */
object Compact {
    private class Pool {
        private val texts = HashMap<String, String>()
        private val stores = HashMap<StationWeapon, StationWeapon>()
        private val lists = HashMap<List<StationWeapon>, List<StationWeapon>>()
        private val words = HashMap<List<String>, List<String>>()
        fun text(s: String): String = texts.getOrPut(s) { s }
        fun textOrNull(s: String?): String? = if (s == null) null else text(s)
        fun words(l: List<String>): List<String> = if (l.isEmpty()) emptyList() else words.getOrPut(l) { l.map(::text) }
        fun stores(l: List<StationWeapon>): List<StationWeapon> =
            if (l.isEmpty()) emptyList() else lists.getOrPut(l) { l.map { w -> stores.getOrPut(w) { StationWeapon(text(w.key), w.max, textOrNull(w.rack)) } } }
    }

    fun aircraft(list: List<Aircraft>): List<Aircraft> {
        val p = Pool()
        return list.map { a ->
            a.copy(role = p.text(a.role), pic = p.textOrNull(a.pic), tacref = p.textOrNull(a.tacref), variants = a.variants.map { v ->
                v.copy(theaters = p.words(v.theaters), stations = v.stations.map { s -> s.copy(label = p.text(s.label), list = p.textOrNull(s.list), weapons = p.stores(s.weapons)) })
            })
        }
    }

    fun weapons(list: List<Weapon>): List<Weapon> {
        val p = Pool()
        return list.map { w ->
            w.copy(category = p.text(w.category), guidance = p.words(w.guidance), simClass = p.textOrNull(w.simClass), simName = p.textOrNull(w.simName),
                tacref = p.textOrNull(w.tacref), pic = p.textOrNull(w.pic), theaters = p.words(w.theaters), carriedBy = p.words(w.carriedBy))
        }
    }

    fun encyclopedia(list: List<EncyEntry>): List<EncyEntry> {
        val p = Pool()
        return list.map { e ->
            e.copy(catName = p.text(e.catName), subName = p.textOrNull(e.subName), pic = p.textOrNull(e.pic), theaters = p.words(e.theaters),
                sections = e.sections.map { s -> EncySection(p.textOrNull(s.title), p.words(s.lines)) })
        }
    }
}
