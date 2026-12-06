package com.bmscompanion.app.data.mission

import kotlinx.serialization.Serializable

/**
 * The pilot's ICP keypad typing into the wind triangle (after 1.4.4, opt-in: `PcOptIns.icpKeys`).
 *
 * The PC reads the keys and joystick buttons the pilot assigned (`IcpInput` on the PC: the keyboard's state and up to
 * sixteen game controllers, 32 buttons each) and numbers every press; a device showing the wind triangle asks
 * `GET /api/icpkeys?since=<n>&watch=1` a few times a second and takes the presses after `n`. The PC reads nothing while
 * no device is watching and no key is being assigned. Falcon BMS sees the same presses: a key bound in BMS also reaches
 * the DED. docs/PROTOCOL.md, "The ICP keypad".
 */
@Serializable
data class IcpKeysState(
    val on: Boolean = false,
    /** every assigned key, in [IcpKeys.KEYS] order */
    val bindings: List<IcpBinding> = emptyList(),
    /** the presses after `since` (at most the last 32) */
    val presses: List<IcpPress> = emptyList(),
    /** the number of the last press, for the next `since` */
    val last: Long = 0,
    /** after `POST /api/icpkeys/learn`: the input just assigned, or null with [note] saying why not */
    val learned: IcpBinding? = null,
    /** a sentence for the page: nothing pressed in time, the keyboard hidden by an elevated Falcon BMS … */
    val note: String? = null,
)

/** One ICP key ([key], one of [IcpKeys.KEYS]) and the input that presses it: `kb:<virtual key>` or `joy:<id>:<button>`. */
@Serializable
data class IcpBinding(val key: String, val input: String, val label: String)

@Serializable
data class IcpPress(val n: Long, val key: String)

object IcpKeys {
    const val CLR = "CLR"
    const val ENTR = "ENTR"
    const val UP = "UP"
    const val DOWN = "DOWN"
    /** what can be assigned: the ICP's digits, CLR, ENTR and the DCS switch up and down */
    val KEYS = (0..9).map { it.toString() } + listOf(CLR, ENTR, UP, DOWN)

    fun name(key: String) = when (key) {
        UP -> "DCS up"
        DOWN -> "DCS down"
        else -> key
    }

    const val TITLE = "ICP keys for the wind triangle"
    const val LINE = "Type into the wind triangle with your ICP keypad or any keys and joystick buttons you assign: " +
        "0-9, CLR, ENTR and the DCS switch up and down between the boxes. The PC reads them only while a wind " +
        "triangle is on screen."
    const val BMS_SEES = "Falcon BMS sees these presses too: a key or button bound in BMS also reaches the DED. Pick " +
        "inputs BMS does not use, or press them with BMS paused or out of 3D."
}
