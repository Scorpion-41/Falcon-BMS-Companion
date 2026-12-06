package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.engine.LayoutPart.Edit
import com.bmscompanion.bms2d.engine.LayoutPart.Header

/**
 * The custom layouts: BMS's 2D screens laid out anew, every control keeping its name (BMS's code finds it by name,
 * wherever it is) and every button its label. Each layout is
 * - the **main menu** arranged anew ([Nav]: a bar along the top, a rail down the left, a dock along the foot), its
 *   buttons drawn at the layout's sizes ([MainMenuPart]);
 * - the **mode screens** (Instant Action, Dogfight, Tactical Engagement and Campaign select) fitted to the room the
 *   menu leaves: each header window moved and resized, BMS's photo behind it replaced by a backdrop of the layout's
 *   own ([Backdrop]: a title bar and a card behind each group of controls), the windows on it placed anew;
 * - the **campaign and TE screens**: the side panel, the map and the toolbar rearranged, the toolbar's buttons drawn
 *   at the layout's sizes ([Slim]).
 * Scripts are named as the lists name them (`art\_fhd\campaign\cp_tool.scf`).
 */
object Layouts {
    /** A toolbar button's picture drawn for a layout: [from] the BMS picture it stands for, [to] its name, [w] x [h]. */
    class Slim(val from: String, val to: String, val w: Int, val h: Int, val vertical: Boolean = false)

    /** A plain background for a layout's bar: [to] its name, [w] x [h], a hairline along its [edge] ("top", "left", "bottom"). */
    class Fill(val to: String, val w: Int, val h: Int, val edge: String)

    /**
     * A mode screen's backdrop, [to], drawn [w] x [h] into the bundle of BMS's picture [from] it replaces: the layout's
     * ground, a title bar 48 px tall, and a card behind each of [cards] (x, y, w, h in the window).
     */
    class Backdrop(val from: String, val to: String, val w: Int, val h: Int, val cards: List<IntArray>, val bar: Boolean = true, val titleX: Int = w / 2)

    /**
     * The main menu: [kind] "top", "rail" or "dock"; [buttons] each `MAIN_*` picture's place and size (x, y, w, h);
     * [photo] the area the theater's photo fills (x, y, w, h); [bar] the menu's own panel (x, y, w, h).
     */
    class Nav(val kind: String, val buttons: Map<String, IntArray>, val photo: IntArray, val bar: IntArray)

    class Layout(val edits: List<Edit>, val pictures: List<Slim>, val fills: List<Fill> = emptyList(),
                 val backdrops: List<Backdrop> = emptyList(), val nav: Nav? = null) {
        /** Every BMS picture whose bundle a layout's own pictures go into. */
        val sources: List<String> get() = pictures.map { it.from } + backdrops.map { it.from }
    }

    fun of(id: String?): Layout? = when (id) {
        "command" -> command()
        "horizon" -> horizon()
        "deck" -> deck()
        else -> null
    }

    // ---------------------------------------------------------------- the main menu

    /** The main menu's buttons in BMS's order, its groups: fly, reference, settings; Exit apart. */
    private val FLY = listOf("MAIN_IA", "MAIN_DGFT", "MAIN_TE", "MAIN_CAMP", "MAIN_COMMS")
    private val REF = listOf("MAIN_TR", "MAIN_LOGBOOK", "MAIN_ACMI")
    private val SET = listOf("MAIN_THEATER", "MAIN_SETUP")

    /** A bar along the top, 72 px: each button its icon beside its name, at its name's width; Exit at the right end. */
    private fun topNav(): Nav {
        val b = LinkedHashMap<String, IntArray>()
        var x = 28
        for ((gi, group) in listOf(FLY, REF, SET).withIndex()) {
            if (gi > 0) x += 22
            for (n in group) { val w = NavButtons.topWidth(n); b[n] = intArrayOf(x, 12, w, 48); x += w + 4 }
        }
        val ew = NavButtons.topWidth("MAIN_EXIT"); b["MAIN_EXIT"] = intArrayOf(1920 - 24 - ew, 12, ew, 48)
        return Nav("top", b, photo = intArrayOf(0, 72, 1920, 952), bar = intArrayOf(0, 0, 1920, 72))
    }

    /** A rail down the left, 112 px: each button its icon over its name; Exit at the foot. */
    private fun railNav(): Nav {
        val b = LinkedHashMap<String, IntArray>()
        var y = 14
        for ((gi, group) in listOf(FLY, REF, SET).withIndex()) {
            if (gi > 0) y += 18
            for (n in group) { b[n] = intArrayOf(8, y, 96, 78); y += 82 }
        }
        b["MAIN_EXIT"] = intArrayOf(8, 1024 - 14 - 64, 96, 64)
        return Nav("rail", b, photo = intArrayOf(112, 0, 1808, 1024), bar = intArrayOf(0, 0, 112, 1024))
    }

    /** A dock along the foot: tiles, icon over name, in one row from the left. */
    private fun dockNav(): Nav {
        val b = LinkedHashMap<String, IntArray>()
        // from the left, ending short of x 1440: campaign select keeps BMS's toolbar at 1470,900, over the foot
        val w = 112; val step = 118; val gap = 20
        var x = 40
        for ((gi, group) in listOf(FLY, REF, SET, listOf("MAIN_EXIT")).withIndex()) {
            if (gi > 0) x += gap
            for (n in group) { b[n] = intArrayOf(x, 920, w, 92); x += step }
        }
        return Nav("dock", b, photo = intArrayOf(0, 0, 1920, 908), bar = intArrayOf(0, 908, 1920, 116))
    }

    // ---------------------------------------------------------------- the mode screens

    /** A window of a mode screen: its script, name, BMS's place, size, and the box its controls fill (x, y, w, h in it). */
    private class Win(val script: String, val name: String, val x: Int, val y: Int, val w: Int, val h: Int, val box: IntArray = intArrayOf(0, 0, w, h))

    private class ModeScreen(val header: String, val window: String, val photo: String, val close: String, val wins: Map<String, Win>)

    private const val FHD = "art\\_fhd\\"
    private val IA = ModeScreen("${FHD}instant\\ia_hdr.scf", "IA_HEADER_WIN", "BG_INSTANT_ACTION", "CLOSE_WINDOW", mapOf(
        "set" to Win("${FHD}instant\\ia_set.scf", "IA_SETTINGS_WIN", 320, 165, 300, 500, intArrayOf(0, 0, 300, 440)),
        "sua" to Win("${FHD}instant\\ia_sua.scf", "IA_SUA", 320, 611, 346, 75),
        "map" to Win("${FHD}instant\\ia_map.scf", "IA_MAP_WIN", 700, 165, 516, 547),
        "sh" to Win("${FHD}instant\\ia_sh.scf", "IA_SH_WIN", 1360, 165, 344, 350),
        "tool" to Win("${FHD}instant\\ia_tool.scf", "IA_TOOLBAR_WIN", 1470, 900, 380, 83),
    ))
    private val DF = ModeScreen("${FHD}dgft\\load\\df_head.scf", "DF_HEADER_WIN", "BG_DOGFIGHT_LOAD", "CLOSE_WINDOW", mapOf(
        "load" to Win("${FHD}dgft\\load\\df_load.scf", "DF_LOAD_WIN", 430, 70, 350, 540, intArrayOf(0, 0, 350, 540)),
        "sua" to Win("${FHD}dgft\\load\\df_sua.scf", "DF_SUA_WIN", 920, 160, 325, 41),
        "tool" to Win("${FHD}dgft\\load\\df_tool.scf", "DF_TOOLBAR_WIN", 1470, 900, 380, 83),
    ))
    private val TE = ModeScreen("${FHD}taceng\\tac_load\\tac_head.scf", "TAC_HEADER_WIN", "BG_TE_SEL", "CLOSE_WINDOW", mapOf(
        "list" to Win("${FHD}taceng\\tac_load\\tac_load.scf", "TAC_MISSION_WIN", 350, 120, 600, 700),
        "sua" to Win("${FHD}taceng\\tac_load\\tac_sua.scf", "TAC_SUA_WIN", 1200, 120, 600, 300),
        "pua" to Win("${FHD}taceng\\tac_load\\tac_pua.scf", "TAC_PUA_WIN", 1100, 500, 600, 270),
        "tool" to Win("${FHD}taceng\\tac_load\\tac_ltul.scf", "TAC_LOAD_TOOLBAR", 1100, 900, 820, 83),
    ))
    private val CS = ModeScreen("${FHD}campaign\\select\\cs_head.scf", "CS_HEADER_WIN", "BG_CAMP_SEL", "SELECT_CLOSE_WINDOW", mapOf(
        "list" to Win("${FHD}campaign\\select\\cs_load.scf", "CS_SELECT_WIN", 317, 50, 634, 801),
        "pua" to Win("${FHD}campaign\\select\\cs_pua.scf", "CS_PUA_WIN", 960, 50, 700, 840),
        "map" to Win("${FHD}campaign\\select\\cs_map.scf", "CS_MAP_WIN", 1100, 540, 344, 344),
        "sua" to Win("${FHD}campaign\\select\\cssuawin.scf", "CS_SUA_WIN", 960, 500, 520, 390),
        "tool" to Win("${FHD}campaign\\select\\cs_tool.scf", "CS_TOOLBAR_WIN", 1470, 900, 380, 83),
    ))

    /**
     * A mode screen laid out in the area [area] (x, y, w, h: the header window's new place): each window of [moves]
     * (its key to a new screen place) moved by the offset of its group, every card ([cards], screen x, y, w, h) drawn
     * on the backdrop.
     */
    private fun mode(s: ModeScreen, tag: String, area: IntArray, moves: Map<String, Pair<Int, Int>>, cards: List<IntArray>): Pair<List<Edit>, Backdrop> {
        // campaign select keeps BMS's places (BMS draws nothing of it once one of its windows has moved): no title bar,
        // the title at the left, beside the list
        val fixed = s === CS
        val titleX = if (fixed) 200 - area[0] else area[2] / 2
        val e = ArrayList<Edit>()
        val bd = "${s.photo}_$tag"
        e += Edit(s.header, s.window, header = Header(area[0], area[1], area[2], area[3], bd, s.close, titleX))
        for ((k, at) in moves) { val w = s.wins[k] ?: continue; e += Edit(w.script, w.name, at = at) }
        return e to Backdrop(s.photo, bd, area[2], area[3], cards.map { intArrayOf(it[0] - area[0], it[1] - area[1], it[2], it[3]) }, bar = !fixed, titleX = titleX)
    }

    /** A card round a window at its new place [at], from its controls' box, [pad] px of room. */
    private fun card(s: ModeScreen, key: String, at: Pair<Int, Int>, pad: Int = 18): IntArray {
        val w = s.wins.getValue(key)
        return intArrayOf(at.first + w.box[0] - pad, at.second + w.box[1] - pad, w.box[2] + 2 * pad, w.box[3] + 2 * pad)
    }
    /** One card round several windows' boxes. */
    private fun cardAround(vararg r: IntArray): IntArray {
        val l = r.minOf { it[0] }; val t = r.minOf { it[1] }; val rr = r.maxOf { it[0] + it[2] }; val b = r.maxOf { it[1] + it[3] }
        return intArrayOf(l, t, rr - l, b - t)
    }

    /**
     * The four mode screens for a layout whose header windows fill [area]. [arrange] gives, per screen, the windows'
     * new places and the cards behind them.
     */
    private fun modes(tag: String, area: IntArray, arrange: (ModeScreen) -> Pair<Map<String, Pair<Int, Int>>, List<IntArray>>): Pair<List<Edit>, List<Backdrop>> {
        val e = ArrayList<Edit>(); val b = ArrayList<Backdrop>()
        for (s in listOf(IA, DF, TE, CS)) {
            val (m, c) = if (s === CS) CS_FIXED else arrange(s)
            val (ee, bd) = mode(s, tag, area, m, c); e += ee; b += bd
        }
        return e to b
    }

    /**
     * Campaign select as BMS places it (moving any of its windows, even only its toolbar, made BMS draw none of the screen,
     * seen in BMS 4.38.2): a card behind the list and its buttons, one behind the campaign's details.
     */
    private val CS_FIXED: Pair<Map<String, Pair<Int, Int>>, List<IntArray>> = emptyMap<String, Pair<Int, Int>>() to
        // no cards: each theater lists its own campaigns (Israel six, Korea five) and frames its lists itself
        emptyList()

    /** Every window of a screen moved by one offset (BMS's arrangement kept, placed in the new area). */
    private fun shifted(s: ModeScreen, dx: Int, dy: Int, except: Set<String> = emptySet()) =
        s.wins.filterKeys { it !in except }.mapValues { (_, w) -> (w.x + dx) to (w.y + dy) }

    // ---------------------------------------------------------------- the campaign and TE screens

    private const val CP_TOOL = "${FHD}campaign\\cp_tool.scf"
    private const val CP_MAP = "${FHD}campaign\\cp_mspua.scf"
    private const val CP_MAIN = "${FHD}campaign\\cp_main.scf"
    private const val TE_TOOL = "${FHD}taceng\\tac_play\\tacptool.scf"
    private const val TE_MAP = "${FHD}taceng\\tac_schd\\tac_smap.scf"

    /** The campaign toolbar's buttons (control, picture), in BMS's order; the Intel page's four share the first slots. */
    private val CAMP_BUTTONS = listOf(
        "CAMP_OOB_BUTTON" to "TOOL_TAC_OOB", "ATO_BUTTON" to "TOOL_TAC_ATO", "BRIEF_BUTTON" to "TOOL_TAC_BRIF",
        "MUNITIONS_BUTTON" to "TOOL_TAC_PLOD", "FLIGHT_PLAN_BUTTON" to "TOOL_TAC_FLPH", "BI_SHOW_DTC" to "TOOL_TAC_DTC",
    )
    private val TE_BUTTONS = listOf("OOB_BUTTON" to "TOOL_TAC_OOB") + CAMP_BUTTONS.drop(1)
    private val INTEL_BUTTONS = listOf(
        "SIERRA_HOTEL" to "TOOL_CAMP_SIHO", "SQUADRON_BUTTON" to "TOOL_CAMP_SQND", "CAMP_HISTORY_BUTTON" to "TOOL_CAMP_REPL",
        "FORCE_LEVELS_BUTTON" to "TOOL_CAMP_FLEV",
    )

    /** A button given a layout picture [pic]: its pressed and hover forms named in the script (BMS's give state 1 the same picture). */
    private fun states(pic: String) = listOf("[BUTTONIMAGE] C_STATE_1 ${pic}_DN", "[BUTTONIMAGE] C_STATE_MOUSE ${pic}_HV")

    /**
     * A slim horizontal toolbar: the window [win] of [script] at ([x], [y]) [w] x 48, its two tiles a plain fill, its
     * buttons 152 x 40 from [x0] (each its icon beside its name), Help and Take Off (250 wide) at the right end.
     */
    private fun slimBar(script: String, win: String, x: Int, y: Int, w: Int, buttons: List<Pair<String, String>>, intel: Boolean, pics: MutableList<Slim>, edge: String): List<Edit> {
        val e = ArrayList<Edit>(); val bh = 48
        e += Edit(script, win, at = x to y, size = w to bh)
        e += Edit(script, "NID", at = 0 to 0, wh = 0 to 0, occurrence = 0)
        e += Edit(script, "NID", at = 0 to 0, wh = 0 to 0, occurrence = 1)
        val bw = 150; val gap = 6; var bx = 14
        for ((ctl, pic) in buttons) { e += Edit(script, ctl, at = bx to 4, rename = mapOf(pic to pic + "_SL"), lines = states(pic + "_SL")); pics += Slim(pic, pic + "_SL", bw, 40); bx += bw + gap }
        if (intel) { bx = 14
            for ((ctl, pic) in INTEL_BUTTONS) { e += Edit(script, ctl, at = bx to 4, rename = mapOf(pic to pic + "_SL", "HISTORY_DISABLED" to pic + "_SL"), lines = states(pic + "_SL")); pics += Slim(pic, pic + "_SL", bw, 40); bx += bw + gap }
        }
        e += Edit(script, "UI_HELP_GUIDE", at = (w - 14 - 250 - 8 - 112) to 4, rename = mapOf("TOOL_TAC_HELP" to "TOOL_TAC_HELP_SL"), lines = states("TOOL_TAC_HELP_SL"))
        pics += Slim("TOOL_TAC_HELP", "TOOL_TAC_HELP_SL", 112, 40)
        for (ctl in listOf("SINGLE_FLY_CTRL", "COMMS_FLY_CTRL")) e += Edit(script, ctl, at = (w - 14 - 250) to 4, rename = mapOf("TOOL_TAC_FLY" to "TOOL_TAC_FLY_SL"), lines = states("TOOL_TAC_FLY_SL"))
        pics += Slim("TOOL_TAC_FLY", "TOOL_TAC_FLY_SL", 250, 40)
        // the bar's face and its hairline (fills, after every NID edit above: they are NID blocks too)
        val line = when (edge) { "top" -> "0 0 $w 1"; else -> "0 ${bh - 1} $w 1" }
        e += Edit(script, win, lines = listOf("", "[FILL]", "[SETUP] NID C_TYPE_NORMAL", "[XYWH] 0 0 $w $bh", "[COLOR] {bar}", "[FLAGBITON] C_BIT_ABSOLUTE", "",
            "[FILL]", "[SETUP] NID C_TYPE_NORMAL", "[XYWH] $line", "[COLOR] {line}", "[FLAGBITON] C_BIT_ABSOLUTE", ""))
        return e
    }

    /** The map window [win] of [script] at ([x], [y]), [w] x [h]: its frame resized, its controls along the right and foot following. */
    private fun map(script: String, win: String, x: Int, y: Int, w: Int, h: Int): List<Edit> = listOf(
        Edit(script, win, at = x to y, size = w to h, client = mapOf(0 to intArrayOf(0, 0, w - 37, h - 18))),
        Edit(script, "NID", wh = w to h, occurrence = 0),
        Edit(script, "*", shift = LayoutPart.Shift(script, minX = 1200, dx = w - 1512, minY = 900, dy = h - 938)),
    )

    /** The campaign's side panel (408 wide, BMS's left) moved to [x]: its windows and the picture behind it. */
    private fun panelAt(x: Int): List<Edit> = listOf(
        Edit("${FHD}campaign\\cp_sua.scf", "CP_SUA", at = x to 55),
        Edit("${FHD}campaign\\mission\\cp_miss.scf", "CB_MISSION_SCREEN", at = x to 300),
        Edit("${FHD}campaign\\intel\\int_win.scf", "CB_INTEL_WIN", at = x to 125),
        Edit("${FHD}campaign\\intel\\int_rvnts.scf", "RVNTS_WIN", at = x to 730),
        Edit(CP_MAIN, "NID", at = x to 47, occurrence = 1),
    )

    // ---------------------------------------------------------------- the three layouts

    /**
     * Command: the main menu a bar along the top; the mode screens below it, their windows in a centred row of cards,
     * the action under the last; the campaign's side panel on the right, the map on the left down to a slim toolbar.
     */
    private fun command(): Layout {
        val e = ArrayList<Edit>(); val pics = ArrayList<Slim>()
        val area = intArrayOf(0, 72, 1920, 952)
        val (me, bds) = modes("CM", area) { s ->
            when (s) {
                IA -> { val m = mapOf("map" to (240 to 172), "set" to (836 to 172), "sua" to (836 to 618), "sh" to (1236 to 172), "tool" to (1200 to 852))
                    m to listOf(card(s, "map", m.getValue("map")), cardAround(card(s, "set", m.getValue("set")), card(s, "sua", m.getValue("sua"))), card(s, "sh", m.getValue("sh"))) }
                DF -> { val m = mapOf("load" to (560 to 172), "sua" to (1000 to 190), "tool" to (1000 to 652))
                    m to listOf(card(s, "load", m.getValue("load")), card(s, "sua", m.getValue("sua"))) }
                TE -> { val m = shifted(s, -140, 80, setOf("tool")) + ("tool" to (960 to 852))
                    m to listOf(card(s, "list", m.getValue("list"), 10), cardAround(card(s, "sua", m.getValue("sua")), card(s, "pua", m.getValue("pua")))) }
                else -> CS_FIXED
            }
        }
        e += me
        // campaign: the panel on the right, the map from the left edge down to the bar
        val mapW = 1512; val barY = 1032
        e += panelAt(1920 - 408)
        e += map(CP_MAP, "CP_PUA_MAP", 0, 55, mapW, barY - 55)
        e += slimBar(CP_TOOL, "CP_TOOLBAR", 0, barY, mapW, CAMP_BUTTONS, intel = true, pics = pics, edge = "top")
        // TE: the bar along the foot, the map down to it (the TE's panel stays on the left)
        e += map(TE_MAP, "TAC_PUA_MAP", 408, 55, mapW, barY - 55)
        e += slimBar(TE_TOOL, "TAC_TOOLBAR_WIN", 408, barY, mapW, TE_BUTTONS, intel = false, pics = pics, edge = "top")
        return Layout(e, pics.distinctBy { it.to }, backdrops = bds, nav = topNav())
    }

    /**
     * Horizon: the main menu a rail down the left; the mode screens beside it, BMS's arrangement moved left; the
     * campaign's toolbar a rail down the right edge, the map the full height between the panel and the rail.
     */
    private fun horizon(): Layout {
        val e = ArrayList<Edit>(); val pics = ArrayList<Slim>()
        val area = intArrayOf(112, 0, 1808, 1024)
        val (me, bds) = modes("HZ", area) { s ->
            when (s) {
                IA -> { val m = mapOf("set" to (200 to 120), "sua" to (200 to 566), "map" to (600 to 120), "sh" to (1200 to 120), "tool" to (1500 to 912))
                    m to listOf(cardAround(card(s, "set", m.getValue("set")), card(s, "sua", m.getValue("sua"))), card(s, "map", m.getValue("map")), card(s, "sh", m.getValue("sh"))) }
                DF -> { val m = mapOf("load" to (240 to 120), "sua" to (680 to 120), "tool" to (1500 to 912))
                    m to listOf(card(s, "load", m.getValue("load")), card(s, "sua", m.getValue("sua"))) }
                TE -> { val m = shifted(s, -150, 0, setOf("tool")) + ("tool" to (1060 to 912))
                    m to listOf(card(s, "list", m.getValue("list"), 10), cardAround(card(s, "sua", m.getValue("sua")), card(s, "pua", m.getValue("pua")))) }
                else -> CS_FIXED
            }
        }
        e += me
        e += rail(CP_TOOL, "CP_TOOLBAR", CAMP_BUTTONS, intel = true, pics = pics)
        val mapW = 1920 - 92 - 408; val mapH = 1080 - 55
        e += map(CP_MAP, "CP_PUA_MAP", 408, 55, mapW, mapH)
        e += rail(TE_TOOL, "TAC_TOOLBAR_WIN", TE_BUTTONS, intel = false, pics = pics)
        e += map(TE_MAP, "TAC_PUA_MAP", 408, 55, mapW, mapH)
        return Layout(e, pics.distinctBy { it.to }, backdrops = bds, nav = railNav())
    }

    /** The right-edge rail of [script]'s toolbar window [win]: square buttons (icon over name), Take Off at the foot. */
    private fun rail(script: String, win: String, buttons: List<Pair<String, String>>, intel: Boolean, pics: MutableList<Slim>): List<Edit> {
        val e = ArrayList<Edit>()
        val railW = 92; val top = 55; val railH = 1080 - top
        e += Edit(script, win, at = (1920 - railW) to top, size = railW to railH)
        e += Edit(script, "NID", at = 0 to 0, wh = 0 to 0, occurrence = 0)
        e += Edit(script, "NID", at = 0 to 0, wh = 0 to 0, occurrence = 1)
        val bw = 80; val bh = 72; val gap = 6; var y = 8
        for ((ctl, pic) in buttons) { e += Edit(script, ctl, at = 6 to y, rename = mapOf(pic to pic + "_RL"), lines = states(pic + "_RL")); pics += Slim(pic, pic + "_RL", bw, bh, vertical = true); y += bh + gap }
        val helpY = y
        if (intel) { y = 8
            for ((ctl, pic) in INTEL_BUTTONS) { e += Edit(script, ctl, at = 6 to y, rename = mapOf(pic to pic + "_RL", "HISTORY_DISABLED" to pic + "_RL"), lines = states(pic + "_RL")); pics += Slim(pic, pic + "_RL", bw, bh, vertical = true); y += bh + gap }
        }
        e += Edit(script, "UI_HELP_GUIDE", at = 6 to helpY, rename = mapOf("TOOL_TAC_HELP" to "TOOL_TAC_HELP_RL"), lines = states("TOOL_TAC_HELP_RL")); pics += Slim("TOOL_TAC_HELP", "TOOL_TAC_HELP_RL", bw, bh, vertical = true)
        for (ctl in listOf("SINGLE_FLY_CTRL", "COMMS_FLY_CTRL")) e += Edit(script, ctl, at = 6 to railH - 96 - 8, rename = mapOf("TOOL_TAC_FLY" to "TOOL_TAC_FLY_RL"), lines = states("TOOL_TAC_FLY_RL"))
        pics += Slim("TOOL_TAC_FLY", "TOOL_TAC_FLY_RL", bw, 96, vertical = true)
        e += Edit(script, win, lines = listOf("", "[FILL]", "[SETUP] NID C_TYPE_NORMAL", "[XYWH] 0 0 $railW $railH",
            "[COLOR] {bar}", "[FLAGBITON] C_BIT_ABSOLUTE", "", "[FILL]", "[SETUP] NID C_TYPE_NORMAL", "[XYWH] 0 0 1 $railH", "[COLOR] {line}", "[FLAGBITON] C_BIT_ABSOLUTE", ""))
        return e
    }

    /**
     * Deck: the main menu a dock of tiles along the foot; the mode screens above it, the action at the top right
     * under the title; the campaign's toolbar a slim bar along the top of the map, under the tabs.
     */
    private fun deck(): Layout {
        val e = ArrayList<Edit>(); val pics = ArrayList<Slim>()
        val area = intArrayOf(0, 0, 1920, 908)
        val (me, bds) = modes("DK", area) { s ->
            when (s) {
                IA -> { val m = mapOf("sh" to (140 to 110), "set" to (560 to 110), "sua" to (560 to 556), "map" to (960 to 110), "tool" to (1500 to 4 + 48 + 12))
                    // the action at the top right: the cards start under it
                    val m2 = m.mapValues { (k, v) -> if (k == "tool") v else v.first to v.second + 50 }
                    m2 to listOf(card(s, "sh", m2.getValue("sh")), cardAround(card(s, "set", m2.getValue("set")), card(s, "sua", m2.getValue("sua"))), card(s, "map", m2.getValue("map"))) }
                DF -> { val m = mapOf("load" to (420 to 160), "sua" to (860 to 160), "tool" to (1500 to 64))
                    m to listOf(card(s, "load", m.getValue("load")), card(s, "sua", m.getValue("sua"))) }
                TE -> { val m = shifted(s, -260, 20, setOf("tool")) + ("tool" to (1060 to 64))
                    m to listOf(card(s, "list", m.getValue("list"), 10), cardAround(card(s, "sua", m.getValue("sua")), card(s, "pua", m.getValue("pua")))) }
                else -> CS_FIXED
            }
        }
        e += me
        // campaign and TE: the toolbar along the top of the map (under the tabs), the map below it to the foot
        val barY = 49; val mapY = barY + 48; val mapW = 1512
        e += slimBar(CP_TOOL, "CP_TOOLBAR", 408, barY, mapW, CAMP_BUTTONS, intel = true, pics = pics, edge = "bottom")
        e += map(CP_MAP, "CP_PUA_MAP", 408, mapY, mapW, 1080 - mapY)
        e += slimBar(TE_TOOL, "TAC_TOOLBAR_WIN", 408, barY, mapW, TE_BUTTONS, intel = false, pics = pics, edge = "bottom")
        e += map(TE_MAP, "TAC_PUA_MAP", 408, mapY, mapW, 1080 - mapY)
        return Layout(e, pics.distinctBy { it.to }, backdrops = bds, nav = dockNav())
    }
}
