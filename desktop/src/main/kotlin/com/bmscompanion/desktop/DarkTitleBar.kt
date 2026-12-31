package com.bmscompanion.desktop

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference

/**
 * Asks Windows 10 (1809+) / 11 for a dark title bar so the window frame matches the dark UI, or the ordinary light one
 * for the light look (Setup's Appearance). No-op elsewhere.
 */
object DarkTitleBar {
    @Suppress("FunctionName")
    private interface DwmApi : Library {
        fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, value: IntByReference, size: Int): Int
    }

    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    private const val DWMWA_USE_IMMERSIVE_DARK_MODE_OLD = 19 // Windows 10 before 20H1

    /** [redraw]: the look changed under a window already shown; Windows 10 repaints its caption only on a frame change. */
    fun apply(window: java.awt.Window, dark: Boolean = true, redraw: Boolean = false) {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) return
        runCatching {
            val hwnd = Native.getWindowPointer(window) ?: return
            val dwm = Native.load("dwmapi", DwmApi::class.java)
            val on = IntByReference(if (dark) 1 else 0)
            if (dwm.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, on, 4) != 0)
                dwm.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE_OLD, on, 4)
            if (redraw) com.sun.jna.platform.win32.User32.INSTANCE.SetWindowPos(
                com.sun.jna.platform.win32.WinDef.HWND(hwnd), null, 0, 0, 0, 0,
                0x0001 or 0x0002 or 0x0004 or 0x0010 or 0x0020, // SWP_NOSIZE, NOMOVE, NOZORDER, NOACTIVATE, FRAMECHANGED
            )
        }
    }

    /** Windows' own choice for apps (Settings, Personalisation, Colours): true when it is the light mode. Never throws. */
    fun systemLight(): Boolean = runCatching {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) return false
        val key = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"
        val hkcu = com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER
        com.sun.jna.platform.win32.Advapi32Util.registryValueExists(hkcu, key, "AppsUseLightTheme") &&
            com.sun.jna.platform.win32.Advapi32Util.registryGetIntValue(hkcu, key, "AppsUseLightTheme") == 1
    }.getOrDefault(false)
}
