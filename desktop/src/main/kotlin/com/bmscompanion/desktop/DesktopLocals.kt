package com.bmscompanion.desktop

import androidx.compose.runtime.staticCompositionLocalOf

/** Window actions the app screens can trigger in the PC program. */
class PcActions(
    /** Turns the window into the light server page. */
    val switchToServer: () -> Unit,
    /** Borderless full screen on the window's monitor (F11). */
    val toggleFullscreen: () -> Unit,
    val isFullscreen: () -> Boolean,
    /** Ends the program, server and all; asks first where somebody would lose the PC ([com.bmscompanion.desktop.ui.exitCosts]). */
    val exit: () -> Unit,
)

val LocalPcActions = staticCompositionLocalOf { PcActions({}, {}, { false }, {}) }
