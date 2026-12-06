# Plan: kneeboards and weather {#plan}

Plan is where the mission is made ready before you brief it. Its pages:

- [[PLANNER]]: WDP for Falcon BMS, in WDP mode only. It has a chapter of its own (chapter {{chap:planner}}).
- [[KNEEBOARDS]]: the cockpit kneeboard pages, and the tools that make them ({{ref:kneeboards}}).
- [[WEATHER MAKER]]: weather maps of your own for BMS ({{ref:weathermaker}}).

The Plan bar also holds the [[SOURCE]] switch ({{ref:modes}}).

## Kneeboards {#kneeboards}

Several things around Falcon BMS are called a kneeboard. Three tools can write the one on your knee in the cockpit, onto the same page files, and each takes a snapshot of the mission when it runs, so the order of the steps matters.

| What | Where you see it | What makes it |
|---|---|---|
| The cockpit kneeboard | in the pit, on your knee | EZBoards at PRINT (EZBoards mode), the Kneeboard printer (the Planner's [[Upd Kneeboard]]), and the HTML Briefing tool when it exports. Whichever wrote a page last is what you see. |
| HTML Briefing pages | this app, and OpenKneeboard | UOAF's HTML Briefing tool, reading the campaign save and your cartridge |
| VR boards | OpenKneeboard, in the headset | this app, live ({{ref:vr}}) |
| App pages | phone, tablet, browser, PC | this app |

> NOTE: BMS reads the cockpit pages as you enter the cockpit. A page written while you are in it shows the next time you enter. To see kneeboards in the cockpit at all, the 3D pilot model must be on (BMS: Setup → Graphics → Pilot Model).

The Kneeboards page opens on [[COCKPIT PAGES]], a fold showing what BMS will show in 3D (the same view as Brief → Cockpit pages, {{ref:cockpitpages}}). Below it, [[MAKING THE KNEEBOARDS]] holds, in order:

| Card | What it does |
|---|---|
| [[EZBOARDS]] | EZBoards mode only: [[RUN EZBOARDS]], the switch [[Run EZBoards when you press PRINT]], the last run and its log (below) |
| [[KNEEBOARD PRINTER]] | [[OPEN THE PRINTER]] for pages of your own, and [[NOTEBOARD]] to write your notes ({{ref:updkb}}) |
| [[HTML BRIEFING]] | EZBoards mode only: [[RUN HTML BRIEFING]] and its exported pages (below) |
| VR boards | on the PC, a line saying how many VR boards are set up, opening Setup → VR boards ({{ref:vr}}) |
| [[WHICH KNEEBOARD SHOULD I USE?]] | a folded explanation of the kneeboards above, worded for the current source |

While EZBoards runs on the PC, or this device's printer prints, a small amber pill at the top of every page says the kneeboard is being made.

![Plan → Kneeboards in EZBoards mode](images/plan-kneeboards.jpg)

### The order of the steps {#printorder}

**Weather first, in either source.** If you want weather of your own, make it on Plan → Weather maker, pick it in BMS and save it ({{ref:weathermaker}}) before anything below reads it.

**In EZBoards mode:**

1. In BMS, plan the flight and SAVE the DTC.
2. Press PRINT on BMS's Briefing screen. EZBoards runs by itself when [[Run EZBoards when you press PRINT]] is on (the default).
3. If the DTC was saved again after PRINT, press [[RUN EZBOARDS]] on the Kneeboards page.
4. Optional: [[OPEN THE PRINTER]] for pages of the app's own beside EZBoards'.
5. Export in HTML Briefing if you use it.
6. Press TAKEOFF in BMS.

**In WDP mode:** follow the Planner's steps ({{ref:plannersteps}}): the kneeboards come last, after [[Save to DTC]], LOAD and SAVE in BMS's DTC window, and [[Populate from Planner]].

> CAUTION: Changed the weather after PRINT? Save it in BMS and PRINT again (in WDP mode also [[Open mission…]] the same flight again), then make the kneeboards again. Each tool takes a snapshot and does not follow later changes.

### EZBoards {#ezboards}

EZBoards (a separate tool by Logic) generates BMS's cockpit kneeboard from the printed briefing and your cartridge. BMS Companion runs it hidden on the PC from any device and shows the result and the log. Its card is on the Kneeboards page in EZBoards mode only.

1. Download EZBoards from the Falcon BMS forum and install the .NET 8 runtime. BMS Companion finds it in `Tools\EZBoards`, or set the EZBoards folder in the Falcon BMS settings (the card's [[SET THE FOLDER]] leads there).
2. Leave [[Run EZBoards when you press PRINT]] on (on the PC's settings card it reads *Generate kneeboards automatically when the briefing is printed*), or press [[RUN EZBOARDS]] after PRINT. The card's three lines say the same: save the DTC, print the briefing, and after the cartridge changes run EZBoards again.
3. EZBoards' own settings (which pages, which kneeboard halves) are in its `CONFIG_USER.BAT`. [[HOW IT WORKS]] on the card unfolds the details.

In WDP mode EZBoards is paused so it cannot overwrite the Planner's pages: its card is not shown and nothing runs at PRINT. Your EZBoards setting is kept for when you switch back.

### HTML Briefing {#htmlbrief}

UOAF's HTML Briefing tool (a separate download, looked for in `Tools\html_brief_win`) turns a briefing into kneeboard pages of its own. In EZBoards mode, press [[RUN HTML BRIEFING]] to open it and export; the pages appear in the Cockpit pages view under HTML Briefing on every device, and can get a VR board of their own. In WDP mode the key is not offered, because its export writes cockpit pages 1 to 3 over the Planner's; pages already exported are still shown.

## The Kneeboard printer (Upd Kneeboard) {#updkb}

The Kneeboard printer writes the cockpit kneeboard's page files directly. It is the window the Planner calls [[Upd Kneeboard]]: on the Planner's toolbar in WDP mode, and on Plan → Kneeboards → [[KNEEBOARD PRINTER]] → [[OPEN THE PRINTER]] in either source. In EZBoards mode it opens once EZBoards has made its pages for your PRINT (the card says why while it waits).

The window lists the sixteen page files with who made each one now (BMS, EZBoards, HTML Briefing, WDP or this app, worked out from the file itself), and lets you choose what goes on each half.

![The Kneeboard printer](images/planner-upd-kneeboard.jpg)

1. Open the printer (Plan → Kneeboards → [[OPEN THE PRINTER]], or the Planner's [[Upd Kneeboard]]).
2. Choose the aircraft with the [[F-16]] / [[F-15C]] switch at the top. The F-15C's kneeboard is on the right leg only, so each of its pages is one right half. Each aircraft keeps its own plan, and the switch follows the mission's aircraft until you choose by hand.
3. The window opens on its default set, laid for the source:
   - **WDP mode**, the [[Mission set]]: Briefing (left) and Weather (right) on page 1, the DataCard on page 2, the Coordination Card on page 3. EZBoards is paused in this mode.
   - **EZBoards mode**: your Noteboard beside Target pictures, then the Route map beside the departure ground chart, on the first two pages EZBoards does not claim (2 and 3 on a stock setup). Page 1 is left to EZBoards.
4. To change a half, open its menu and pick a kind of page (list below). Press [[Mission set]] to lay the default again.
5. For a picture of your own, press [[Browse picture…]], pick a `.jpg`, `.png`, `.bmp` or `.dds` on the BMS PC, then [[← Insert left]] or [[Insert right →]].
6. Press [[Print]] (the button names how many pages it will write, for example Print 5 pages). Each chosen page file is written; the half not printed stays exactly as it was.
7. In BMS, enter the cockpit: the pages show from then on.

To undo a page, select it and press [[Put BMS's page back]]: BMS's own shipped page is restored.

| Kind of page | What it holds |
|---|---|
| Briefing, Weather | the Planner's briefing page and its weather list (WDP mode) |
| DataCard, Coordination Card | the Planner's cards, as paper (WDP mode) |
| Target list | steerpoints and target points (left), threats, lines and weapon target points (right) (WDP mode) |
| Route map, Route map, dark | the route over the map, in your map style and layers |
| Weather map | the mission weather map with your fill and overlays, and the take-off, target and landing figures |
| Attack profile | the attack page on show, else the card's choice (WDP mode) |
| Airport Schedule | the flights leaving your field, earliest first (WDP mode) |
| Departure, Arrival, Alternate | the ground chart of each field |
| Target pictures | up to four of the mission's targets, drawn by the PC from BMS's 3-D models |
| Radio presets | UHF/VHF presets, TACAN/ILS and the comm ladder |
| Chart | one instrument chart page, from the chart viewer's [[Add to kneeboard]] |
| Noteboard 1, Noteboard 2 | your own notes (below) |
| Picture | a picture file of your own |
| Blank, Test | an empty page, a test page |

> NOTE: In EZBoards mode the window offers no page of the Planner's, and every half EZBoards writes stays EZBoards' page: it cannot be changed there. Each source keeps its own plan, and the plan is kept between launches.

> WRITES: The printer writes the chosen page files (`7982.dds` to `7997.dds` for the F-16, `1403.dds` to `1418.dds` for the F-15C, in the theater's `KoreaObj` folder) directly, with no backup, as WDP does. Each file keeps its own format, a file that does not exist is never created, and [[Put BMS's page back]] restores BMS's original.

### The Noteboard {#noteboard}

[[Noteboard 1]] and [[Noteboard 2]] are pages of your own, put together like a small Dashboard: blocks added, moved and taken out.

| Block | Contents |
|---|---|
| Notes | free text |
| Laser codes | rows of a label and a four-digit code; TGP and LST are filled from your cartridge |
| Figures | rows of figures of your own |
| Comms, Steerpoints | filled by the app from the mission when the page is drawn |
| Fuel plan | the fuel plan's table ({{ref:fuelplan}}) |

1. Plan → Kneeboards → [[KNEEBOARD PRINTER]] → [[NOTEBOARD]], or in the printer choose a Noteboard for a half, or press [[Edit notes…]] under its preview.
2. Add blocks and fill them in. The page is drawn beside the editor (on a phone, Edit and Preview take turns).
3. The notes are kept on the PC for the current mission. Tick [[Keep for the next mission]] to carry them to the next mission that has none of its own.
4. Print the Noteboard with the printer, or show it on a VR **Notes** board.

![The Noteboard editor, with the page drawn beside it as it will print](images/noteboard-editor.jpg)

### Charts on the kneeboard

1. Open an instrument chart (Reference → Airfields → a field → its chart).
2. Press [[Add to kneeboard]]. The printer opens over the chart viewer on a page chooser.
3. Pick a page and press [[← Insert left]] or [[Insert right →]]. A landscape chart page is turned when that makes it larger.
4. Press [[Print]].

## The weather maker {#weathermaker}

Plan → [[WEATHER MAKER]] writes Falcon BMS weather maps of your own beside BMS's. (The weather the mission flies is read on Brief → Weather, {{ref:weather}}.) Its model is WeatherGen's (Craig Andera's tool, ported under its MIT licence): moving highs and lows, BMS's four weather types placed by pressure, wind that follows the systems and veers with height, cloud, visibility and temperature that follow the fronts.

![The weather maker](images/weather-generator.jpg)

1. Open Plan → [[WEATHER MAKER]]. Pick your theater at the top (it opens on the one BMS is running; an imported theater is marked as in Reference).
2. In the Save panel press [[BACK UP THIS THEATER AND ENABLE]] (on a theater without BMS's ready-made maps, [[ENABLE THIS THEATER]]). Nothing is written before this.
3. Pick a preset (Clear high pressure, Summer fair, Frontal day, Low cloud and drizzle, Afternoon storms, Winter, Desert haze), or set the parameters, type weights and seed yourself.
4. Look at it: colour the cells by type, pressure or temperature, overlay wind, cloud or visibility, and [[Step ▶]] or [[▶ Animate]] through time. Tap a cell, or type an airfield, for its forecast.
5. For a storm where you want one, long-press the map to place an override region, drag it into place, and let it fade in and out over time. Shift- or Ctrl-click several regions (by finger: [[Select several]]) to change them together.
6. [[SAVE MAP AS "BMSC <name>"]] writes `BMSC <name>.fmap`. The series key ([[SAVE SERIES: n MAPS, EVERY x MIN]]) also writes an update map every step; start it at your mission's own hour (**Mission clock**: the save open in the Planner, else the printed briefing's save, else typed).
7. **In BMS**, with the campaign or TE loaded (save a TE once first): Weather → WEATHER tab → Weather Model **Map Model** → click `BMSC <name>` → MAPS AUTO UPDATE on for a series, off for a single map → **SAVE WTH**, then save the TE or campaign. The Save panel ends with these steps.

> CAUTION: Until you pick the map under Map Model and save in BMS, nothing changes: a campaign flies BMS's own weather and reads no map. Do it before PRINT and before the Planner's [[Open mission…]], which read the weather BMS has loaded and saved.

> WRITES: The weather maker writes new `BMSC <name>.fmap` maps in the theater's campaign folder, and update maps for a series. BMS's own Sunny, Fair, Poor and Inclement maps are never changed; the update maps a series replaces are copied first into `Campaign\BMS Companion Backup` with a README on restoring them by hand, and [[RESTORE UPDATE MAPS (n)]] puts them back. [[Open]] beside a map the app wrote brings back the settings it was made from; [[Remove]] deletes it.

Each theater keeps its own settings on your device, so switching theater never lays one theater's weather over another.
