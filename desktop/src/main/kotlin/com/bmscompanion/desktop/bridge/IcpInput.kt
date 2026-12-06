package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.mission.IcpBinding
import com.bmscompanion.app.data.mission.IcpKeys
import com.bmscompanion.app.data.mission.IcpKeysState
import com.bmscompanion.app.data.mission.IcpPress
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary

/**
 * The pilot's ICP keypad for the wind triangle (after 1.4.4; opt-in, `BridgeSettings.IcpKeysOn`). Reads the inputs the
 * pilot assigned — a keyboard key (`GetAsyncKeyState`, wherever the focus is) or a game controller's button or hat
 * direction (winmm `joyGetPosEx`: up to sixteen controllers, 32 buttons each, the way most ICP button boxes show
 * themselves) — and numbers every press for the devices showing a wind triangle (`GET /api/icpkeys`).
 *
 * Nothing is read while no device has asked in the last [WATCH_MS] and no key is being assigned: the loop then sleeps.
 * Nothing is sent anywhere and nothing is swallowed — Falcon BMS sees the same presses ([IcpKeys.BMS_SEES]).
 * Never throws: a controller that cannot be read is skipped.
 */
object IcpInput {
    private const val WATCH_MS = 3_000L
    private const val LEARN_MS = 10_000L
    private const val TICK_MS = 15L
    private const val IDLE_MS = 250L
    private const val VK_ESCAPE = 0x1B

    private val lock = Object()
    private val presses = ArrayDeque<IcpPress>()
    private var counter = 0L
    @Volatile private var lastWatch = 0L
    @Volatile private var learning: String? = null
    private var learned: IcpBinding? = null
    private var thread: Thread? = null
    /** test hook: inputs pressed now, in place of the real devices (`--icpkeystest`) */
    @Volatile internal var fakeDown: (() -> Set<String>)? = null

    private fun settings() = Bridge.settings.value

    /** `GET /api/icpkeys`: the presses after [since] (none when it is negative), and a watching device keeps it reading. */
    fun state(since: Long, watch: Boolean): IcpKeysState {
        if (watch) { lastWatch = System.currentTimeMillis(); ensureThread() }
        val s = settings()
        val after = synchronized(lock) { if (since < 0) emptyList() else presses.filter { it.n > since } }
        return IcpKeysState(
            on = s.IcpKeysOn, bindings = ordered(s.IcpBindings), presses = after, last = synchronized(lock) { counter },
            note = if (s.IcpKeysOn) elevationNote() else null,
        )
    }

    /**
     * `POST /api/icpkeys/learn?key=`: the next input pressed (within [LEARN_MS]) becomes [key]'s, taken off any other
     * key; Escape on the keyboard cancels. Answers with [IcpKeysState.learned], or a sentence why not.
     */
    fun learn(key: String): IcpKeysState {
        if (key !in IcpKeys.KEYS) return state(-1, false).copy(note = "There is no ICP key \"$key\".")
        synchronized(lock) { learned = null; learning = key }
        ensureThread()
        val until = System.currentTimeMillis() + LEARN_MS
        synchronized(lock) {
            while (learning == key && learned == null) {
                val left = until - System.currentTimeMillis()
                if (left <= 0) break
                lock.wait(left)
            }
        }
        val got = synchronized(lock) { val g = learned; learning = null; learned = null; g }
        if (got == null) return state(-1, false).copy(note = "Nothing was pressed: press Assign again, then the key or button.")
        if (got.input == "cancel") return state(-1, false).copy(note = "Cancelled.")
        Bridge.update(reapply = false) { s -> s.copy(IcpBindings = s.IcpBindings.filter { it.key != key && it.input != got.input } + got) }
        BridgeLog.info("ICP key ${IcpKeys.name(key)} assigned to ${got.label}")
        return state(-1, false).copy(learned = got)
    }

    /** `POST /api/icpkeys/clear?key=` (`all` clears every one). */
    fun clear(key: String): IcpKeysState {
        Bridge.update(reapply = false) { s -> s.copy(IcpBindings = if (key == "all") emptyList() else s.IcpBindings.filter { it.key != key }) }
        return state(-1, false)
    }

    private fun ordered(b: List<IcpBinding>) = IcpKeys.KEYS.mapNotNull { k -> b.firstOrNull { it.key == k } }

    private fun elevationNote(): String? = runCatching { BmsKeys.bmsBlocked() }.getOrNull()?.let {
        "Falcon BMS runs as administrator: while it is in front Windows may hide its keyboard from this program. " +
            "Joystick buttons are not affected; for keys, run BMS Companion as administrator too."
    }

    private fun ensureThread() {
        synchronized(lock) {
            if (thread?.isAlive == true) return
            thread = Thread(::loop, "icp-input").apply { isDaemon = true; start() }
        }
    }

    private fun loop() {
        var prev: Set<String>? = null
        while (true) {
            val active = (settings().IcpKeysOn && System.currentTimeMillis() - lastWatch < WATCH_MS) || learning != null
            if (!active) { prev = null; Thread.sleep(IDLE_MS); continue }
            val now = runCatching { fakeDown?.invoke() ?: readDown() }.getOrDefault(emptySet())
            // the first reading is the baseline: a key already held when the wind triangle opened is no press
            val fresh = if (prev == null) emptySet() else now - prev
            prev = now
            if (fresh.isNotEmpty()) take(fresh)
            Thread.sleep(TICK_MS)
        }
    }

    private fun take(fresh: Set<String>) {
        synchronized(lock) {
            val key = learning
            if (key != null) {
                val input = fresh.firstOrNull { it == "kb:$VK_ESCAPE" }?.let { "cancel" } ?: fresh.first()
                learned = if (input == "cancel") IcpBinding(key, "cancel", "") else IcpBinding(key, input, labelOf(input))
                lock.notifyAll()
                return
            }
            val map = settings().IcpBindings.associate { it.input to it.key }
            for (input in fresh) {
                val k = map[input] ?: continue
                presses.addLast(IcpPress(++counter, k))
                while (presses.size > 32) presses.removeFirst()
            }
        }
    }

    // ---------------------------------------------------------------- reading the devices

    private var joyIds: List<Int> = emptyList()
    private var joyIdsAt = 0L
    private val joyInfo = Memory(52)

    private fun readDown(): Set<String> {
        val down = HashSet<String>()
        val u = U.INSTANCE
        if (u != null) for (vk in 0x08..0xFE) {
            // the mouse buttons and the generic Shift/Ctrl/Alt (their left and right keys are read instead)
            if (vk in 0x10..0x12) continue
            if (u.GetAsyncKeyState(vk).toInt() and 0x8000 != 0) down += "kb:$vk"
        }
        val w = W.INSTANCE ?: return down
        val now = System.currentTimeMillis()
        if (now - joyIdsAt > 2_000) { joyIds = (0 until 16).filter { read(w, it) }; joyIdsAt = now }
        for (id in joyIds) {
            if (!read(w, id)) continue
            val buttons = joyInfo.getInt(32)
            for (b in 0 until 32) if (buttons and (1 shl b) != 0) down += "joy:$id:${b + 1}"
            val pov = joyInfo.getInt(40) and 0xFFFF
            if (pov != 0xFFFF) {
                // a hat held between two directions counts as both, as BMS reads it
                val dirs = listOf(0 to "up", 9000 to "right", 18000 to "down", 27000 to "left")
                for ((deg, name) in dirs) {
                    val d = Math.abs(((pov - deg) % 36000 + 54000) % 36000 - 18000)
                    if (d <= 4500) down += "joy:$id:pov-$name"
                }
            }
        }
        return down
    }

    private fun read(w: W, id: Int): Boolean {
        joyInfo.clear()
        joyInfo.setInt(0, 52)
        joyInfo.setInt(4, 0x80 or 0x40) // JOY_RETURNBUTTONS | JOY_RETURNPOV
        return runCatching { w.joyGetPosEx(id, joyInfo) == 0 }.getOrDefault(false)
    }

    /** "Key F5", "Num 7", "Throttle button 12" — the controller's own name where Windows gives one. */
    internal fun labelOf(input: String): String {
        val parts = input.split(':')
        return when (parts.getOrNull(0)) {
            "kb" -> "Key " + keyName(parts.getOrNull(1)?.toIntOrNull() ?: 0)
            "joy" -> {
                val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
                val what = parts.getOrNull(2).orEmpty()
                val dev = joyName(id) ?: "Controller ${id + 1}"
                if (what.startsWith("pov-")) "$dev hat ${what.removePrefix("pov-")}" else "$dev button $what"
            }
            else -> input
        }
    }

    private fun keyName(vk: Int): String = when (vk) {
        in 0x30..0x39, in 0x41..0x5A -> vk.toChar().toString()
        in 0x60..0x69 -> "Num ${vk - 0x60}"
        in 0x70..0x87 -> "F${vk - 0x6F}"
        0x6A -> "Num *"; 0x6B -> "Num +"; 0x6D -> "Num -"; 0x6E -> "Num ."; 0x6F -> "Num /"
        0x0D -> "Enter"; 0x08 -> "Backspace"; 0x09 -> "Tab"; 0x20 -> "Space"; 0x2E -> "Delete"; 0x2D -> "Insert"
        0x21 -> "Page Up"; 0x22 -> "Page Down"; 0x23 -> "End"; 0x24 -> "Home"
        0x25 -> "Left"; 0x26 -> "Up"; 0x27 -> "Right"; 0x28 -> "Down"
        0xA0 -> "Left Shift"; 0xA1 -> "Right Shift"; 0xA2 -> "Left Ctrl"; 0xA3 -> "Right Ctrl"; 0xA4 -> "Left Alt"; 0xA5 -> "Right Alt"
        else -> runCatching {
            val u = U.INSTANCE ?: return@runCatching null
            val scan = u.MapVirtualKeyW(vk, 0)
            val buf = CharArray(64)
            val n = u.GetKeyNameTextW(scan shl 16, buf, buf.size)
            if (n > 0) String(buf, 0, n) else null
        }.getOrNull() ?: "0x%02X".format(vk)
    }

    private fun joyName(id: Int): String? = runCatching {
        val w = W.INSTANCE ?: return null
        val caps = Memory(728)
        caps.clear()
        if (w.joyGetDevCapsW(id.toLong(), caps, 728) != 0) return null
        caps.getWideString(4).take(32).trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    @Suppress("FunctionName")
    private interface U : StdCallLibrary {
        fun GetAsyncKeyState(vk: Int): Short
        fun MapVirtualKeyW(code: Int, mapType: Int): Int
        fun GetKeyNameTextW(lParam: Int, buf: CharArray, size: Int): Int

        companion object {
            val INSTANCE: U? = runCatching { Native.load("user32", U::class.java) }.getOrNull()
        }
    }

    @Suppress("FunctionName")
    private interface W : StdCallLibrary {
        fun joyGetPosEx(id: Int, info: Pointer): Int
        fun joyGetDevCapsW(id: Long, caps: Pointer, size: Int): Int

        companion object {
            val INSTANCE: W? = runCatching { Native.load("winmm", W::class.java) }.getOrNull()
        }
    }
}
