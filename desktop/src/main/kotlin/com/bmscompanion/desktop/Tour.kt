package com.bmscompanion.desktop

import androidx.navigation.NavHostController
import com.bmscompanion.app.ui.screens.mission.MissionTab
import com.bmscompanion.app.ui.screens.mission.MissionTabRequest
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.management.ManagementFactory

/**
 * A developer's measuring tour of the real window: what each page costs in memory and processor time, on one fixed route
 * so that two builds can be compared. Off unless `BMSC_TOUR` names the file to write; `BMSC_TOUR_STEPS` is the route, a
 * comma-separated list of `<step>:<seconds>`, where a step is a route of [com.bmscompanion.app.ui.Routes], `tab=<MissionTab>`,
 * `tray` (the window closed, the program in the tray), `show`, `minimize`, `restore` or `gc` (a full collection, to see
 * what is really held). One line per step: the figures at its end, and the processor time it used. Then the program exits.
 * Nothing of it runs in a pilot's copy. Run it with a scratch APPDATA and BMSC_DEV_GUARD=1, like every check.
 */
object Tour {
    private val out: String? = System.getenv("BMSC_TOUR")
    val on: Boolean get() = out != null

    private interface Psapi : StdCallLibrary {
        fun K32GetProcessMemoryInfo(process: WinNT.HANDLE, info: Pointer, size: Int): Boolean
    }

    private val psapi by lazy { Native.load("kernel32", Psapi::class.java) }

    /** Working set, private bytes, private working set (Task Manager's "Memory"), in bytes. */
    private fun memory(): Triple<Long, Long, Long> {
        val m = Memory(96)
        m.clear()
        m.setInt(0, 96)
        if (!psapi.K32GetProcessMemoryInfo(Kernel32.INSTANCE.GetCurrentProcess(), m, 96)) return Triple(0, 0, 0)
        return Triple(m.getLong(16), m.getLong(72), m.getLong(80))
    }

    suspend fun run(nav: NavHostController, window: (Boolean) -> Unit, exit: () -> Unit) {
        val file = File(out ?: return)
        val steps = (System.getenv("BMSC_TOUR_STEPS") ?: "home:10").split(',').filter { it.isNotBlank() }
        val os = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
        val rt = Runtime.getRuntime()
        fun mb(b: Long) = "%.0f".format(b / 1048576.0)
        file.writeText("step\tseconds\ttaskman_mb\tprivate_mb\tworkingset_mb\theap_used_mb\theap_committed_mb\tcpu_percent_of_one_core\n")
        delay(1500)
        for (s in steps) {
            val step = s.substringBeforeLast(':').trim()
            val secs = s.substringAfterLast(':').trim().toDoubleOrNull() ?: 5.0
            val c0 = os.processCpuTime
            val n0 = System.nanoTime()
            when {
                step == "tray" -> window(false)
                step == "show" -> window(true)
                step == "minimize" || step == "restore" -> java.awt.Window.getWindows().filterIsInstance<java.awt.Frame>().filter { it.isVisible }
                    .forEach { it.extendedState = if (step == "minimize") java.awt.Frame.ICONIFIED else java.awt.Frame.NORMAL }
                step == "gc" -> withContext(Dispatchers.Default) { repeat(2) { System.gc(); Thread.sleep(300) } }
                step == "surface" -> PcCare.freshSurface()
                step == "stay" -> Unit
                step.startsWith("tab=") -> {
                    MissionTabRequest.open(MissionTab.valueOf(step.removePrefix("tab=")))
                    if (nav.currentDestination?.route?.startsWith("mission") != true) nav.navigate("mission") { launchSingleTop = true }
                }
                else -> runCatching { nav.navigate(step) { launchSingleTop = true } }.onFailure { file.appendText("$step\tfailed: $it\n") }
            }
            delay((secs * 1000).toLong())
            val cpu = (os.processCpuTime - c0) * 100.0 / (System.nanoTime() - n0)
            val (ws, priv, pws) = memory()
            file.appendText("$step\t$secs\t${mb(pws)}\t${mb(priv)}\t${mb(ws)}\t${mb(rt.totalMemory() - rt.freeMemory())}\t${mb(rt.totalMemory())}\t${"%.1f".format(cpu)}\n")
        }
        exit()
    }
}
