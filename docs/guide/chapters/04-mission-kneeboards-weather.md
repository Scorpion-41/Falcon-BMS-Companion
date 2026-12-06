## Kneeboards {#kneeboards}

Several things around Falcon BMS are called a kneeboard. Three tools can write the one on your knee in the cockpit, onto the same page files, and each takes a snapshot of the mission when it runs, so the order of the steps matters.

| What | Where you see it | What makes it |
|---|---|---|
| The cockpit kneeboard | in the pit, on your knee | EZBoards at PRINT (EZBoards mode), the Planner's or the Kneeboards page's [[Upd Kneeboard]], and the HTML Briefing tool when it exports. Whichever wrote a page last is what you see. |
| HTML Briefing pages | this app, and OpenKneeboard | UOAF's HTML Briefing tool, reading the campaign save and your cartridge |
| VR boards | OpenKneeboard, in the headset | this app, live ({{ref:vr}}) |
| App pages | phone, tablet, browser, PC | this app |

> NOTE: BMS reads the cockpit pages as you enter the cockpit. A page written while you are in it shows the next time you enter. To see kneeboards in the cockpit at all, the 3D pilot model must be on (BMS: Setup → Graphics → Pilot Model).

### Seeing the kneeboards

Mission → [[Kneeboards]] opens on [[Kneeboards for this mission]], with three views:

- [[In the cockpit]] (the default): what BMS will show in 3D, read from the page files themselves. Each page is shown as its two halves, left knee and right knee, with who made each half, what BMS Companion put there and when. A page written since this mission began is marked **this mission**; an older one **earlier mission**, greyed, because it is still what the cockpit shows. An [[F-16]] / [[F-15C]] switch chooses the aircraft. A tap opens the half large: zoom, swipe or arrow keys through the pages, Escape to close.
- [[HTML Briefing]]: the pages UOAF's tool exported.
- [[EZBoards tables]]: what EZBoards read from the briefing and the cartridge, as tables.

Below it, **MAKING THE KNEEBOARDS** holds the EZBoards card ([[GENERATE NOW]]), Upd Kneeboard, HTML Briefing, the VR boards and a folded explanation of which kneeboard is which.

![The Kneeboards page, In the cockpit](images/kneeboards-ezboards-pc.jpg)

### The order of the steps

**Weather first, in either mode.** If you want weather of your own, make it on the Weather tab, pick it in BMS and save it ({{ref:weather}}) before anything below reads it.

**In EZBoards mode:**

1. In BMS, plan the flight and SAVE the DTC.
2. Press PRINT on BMS's Briefing screen. EZBoards runs by itself when [[Generate kneeboards automatically when the briefing is printed]] is on (the default).
3. If the DTC was saved again after PRINT, press [[GENERATE NOW]] on the Kneeboards page.
4. Optional: Mission → Kneeboards → [[Upd Kneeboard]] for pages of the app's own beside EZBoards'.
5. Export in HTML Briefing if you use it.
6. Press TAKEOFF in BMS.

**In WDP mode:**

1. In BMS pick your flight, SAVE the DTC and the mission, and PRINT.
2. In the Planner: [[Open mission…]], plan, [[Save to DTC]].
3. In BMS's DTC window: LOAD, then SAVE.
4. [[Populate from Planner]], then [[Upd Kneeboard]].
5. Press TAKEOFF in BMS.

> CAUTION: Changed the weather after PRINT? Save it in BMS and PRINT again (in WDP mode also [[Open mission…]] the same flight again), then make the kneeboards again. Each tool takes a snapshot and does not follow later changes.

### EZBoards

EZBoards (a separate tool by Logic) generates BMS's cockpit kneeboard from the printed briefing and your cartridge. BMS Companion runs it hidden on the PC from any device and shows the result and the log.

1. Download EZBoards from the Falcon BMS forum and install the .NET 8 runtime. BMS Companion finds it in `Tools\EZBoards`, or set [[EZBoards folder]] in the Falcon BMS settings.
2. Leave [[Generate kneeboards automatically when the briefing is printed]] on, or press [[GENERATE NOW]] after PRINT.
3. EZBoards' own settings (which pages, which kneeboard halves) are in its `CONFIG_USER.BAT`.

While EZBoards runs on the PC, or this device's Upd Kneeboard prints, a small amber pill at the top of every page says the kneeboard is being made.

In WDP mode EZBoards is paused so it cannot overwrite the Planner's pages: [[GENERATE NOW]] is greyed out with the reason and [[Open the Planner]] beside it, and nothing runs at PRINT. Your EZBoards setting is kept for when you switch back.

### HTML Briefing

UOAF's HTML Briefing tool (a separate download, looked for in `Tools\html_brief_win`) turns a briefing into kneeboard pages of its own. Press [[Run HTML Briefing]] to open it, export, and the pages appear on the Kneeboards page on every device and can get a VR board of their own. In WDP mode [[Run HTML Briefing]] is greyed out, because its export writes cockpit pages 1 to 3 over the Planner's; pages already exported are still shown.

## Upd Kneeboard and the Noteboard {#updkb}

[[Upd Kneeboard]] writes the cockpit kneeboard's page files directly. It is on the Planner's toolbar in WDP mode, and on Mission → Kneeboards in either mode.

The window lists the sixteen page files with who made each one now (BMS, EZBoards, HTML Briefing, WDP or this app, worked out from the file itself), and lets you choose what goes on each half.

1. Open [[Upd Kneeboard]] (Planner toolbar, or Mission → Kneeboards).
2. Choose the aircraft with the [[F-16]] / [[F-15C]] switch at the top. The F-15C's kneeboard is on the right leg only, so each of its pages is one right half. Each aircraft keeps its own plan, and the switch follows the mission's aircraft until you choose by hand.
3. The window opens on its default set, laid for the mode:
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
| Weather map | the Mission weather map with your fill and overlays, and the take-off, target and landing figures |
| Attack profile | the attack page on show, else the card's choice (WDP mode) |
| Airport Schedule | the flights leaving your field, earliest first (WDP mode) |
| Departure, Arrival, Alternate | the ground chart of each field |
| Target pictures | up to four of the mission's targets, drawn by the PC from BMS's 3-D models |
| Radio presets | UHF/VHF presets, TACAN/ILS and the comm ladder |
| Chart | one instrument chart page, from the chart viewer's [[Add to kneeboard]] |
| Noteboard 1, Noteboard 2 | your own notes ({{ref:noteboard}}) |
| Picture | a picture file of your own |
| Blank, Test | an empty page, a test page |

> NOTE: In EZBoards mode the window offers no page of the Planner's, and every half EZBoards writes stays EZBoards' page: it cannot be changed there. Each mode keeps its own plan, and the plan is kept between launches.

> WRITES: Upd Kneeboard writes the chosen page files (`7982.dds` to `7997.dds` for the F-16, `1403.dds` to `1418.dds` for the F-15C, in the theater's `KoreaObj` folder) directly, with no backup, as WDP does. Each file keeps its own format, a file that does not exist is never created, and [[Put BMS's page back]] restores BMS's original.

![Upd Kneeboard](images/planner-upd-kneeboard.jpg)

### The Noteboard {#noteboard}

[[Noteboard 1]] and [[Noteboard 2]] are pages of your own, put together like a small Dashboard: blocks added, moved and taken out.

| Block | Contents |
|---|---|
| Notes | free text |
| Laser codes | rows of a label and a four-digit code; TGP and LST are filled from your cartridge |
| Figures | rows of figures of your own |
| Comms, Steerpoints | filled by the app from the mission when the page is drawn |
| Fuel plan | the fuel plan's table ({{ref:fuelplan}}) |

1. Mission → Kneeboards → [[Edit notes]], or in Upd Kneeboard choose a Noteboard for a half, or press [[Edit notes…]] under its preview.
2. Add blocks and fill them in. The page is drawn beside the editor (on a phone, Edit and Preview take turns).
3. The notes are kept on the PC for the current mission. Tick [[Keep for the next mission]] to carry them to the next mission that has none of its own.
4. Print the Noteboard with Upd Kneeboard, or show it on a VR **Notes** board.

### Charts on the kneeboard

1. Open an instrument chart (Reference → Airfields → a field → its chart).
2. Press [[Add to kneeboard]]. Upd Kneeboard opens over the chart viewer on a page chooser.
3. Pick a page and press [[← Insert left]] or [[Insert right →]]. A landscape chart page is turned when that makes it larger.
4. Press [[Print]].

## Weather {#weather}

The [[Weather]] tab has two pages, switched at its top: [[Mission weather]] and [[Make weather]].

### Mission weather

A read-only picture of the weather the mission flies, drawn over the theater with the route and the flight's fields.

- Under **Map Model**: the save's map and, with MAPS AUTO UPDATE on, the update maps through the flight on a time line marking SAVE, T/O, TGT and LDG.
- Under **Probabilistic** or **Deterministic**: the weather type BMS applies to the whole theater, with the four types' table and their chances.
- Fills (one at a time): [[Weather type]] (the default), Cloud coverage, Cloud base, Cloud size, Towering cumulus, Precipitation, Shower, Fog altitude, Visibility, Pressure, Wind speed, Temperature, each with a colour scale. Overlays: wind barbs at any of ten levels, isobars, cloud circles, smoothing.
- A **Vertical profile** strip under the map along the route (or a line you draw with [[Draw line]]): weather type, fog, cloud base, precipitation, the ground and the planned altitude. Tap or drag it to read the figures at a point.
- **Sun & Moon**: sunrise, sunset, civil twilight, moonrise, moonset and the moon's phase for the mission's date at the take-off field.

The Briefing's and Dashboard's Weather cards have [[MAP ›]] to open this page.

![Mission weather under Map Model](images/mission-weather.jpg)

![Mission weather under the Deterministic model, with Sun & Moon](images/mission-weather-type.jpg)

### Make weather: the weather generator

[[Make weather]] writes Falcon BMS weather maps of its own beside BMS's. Its model is WeatherGen's (Craig Andera's tool, ported under its MIT licence): moving highs and lows, BMS's four weather types placed by pressure, wind that follows the systems and veers with height, cloud, visibility and temperature that follow the fronts.

1. Mission → Weather → [[Make weather]]. Pick your theater at the top (it opens on the one BMS is running).
2. In the Save panel press [[Back up this theater and enable]]. Nothing is written before this.
3. Pick a preset (Clear high pressure, Summer fair, Frontal day, Low cloud and drizzle, Afternoon storms, Winter, Desert haze), or set the parameters, type weights and seed yourself.
4. Look at it: colour the cells by type, pressure or temperature, overlay wind, cloud or visibility, and [[Step]] or [[Animate]] through time. Tap a cell, or type an airfield, for its forecast.
5. For a storm where you want one, long-press the map to place an override region, drag it into place, and let it fade in and out over time. Shift- or Ctrl-click several regions (by finger: [[Select several]]) to change them together.
6. [[Save map]] writes `BMSC <name>.fmap`. [[Save series]] also writes an update map every step; start it at your mission's own hour ([[Mission clock]]).
7. **In BMS**, with the campaign or TE loaded (save a TE once first): Weather → WEATHER tab → Weather Model **Map Model** → click `BMSC <name>` → MAPS AUTO UPDATE on for a series, off for a single map → **SAVE WTH**, then save the TE or campaign.

> CAUTION: Until you pick the map under Map Model and save in BMS, nothing changes: a campaign flies BMS's own weather and reads no map. Do it before PRINT and before the Planner's [[Open mission…]], which read the weather BMS has loaded and saved.

> WRITES: The generator writes new `BMSC <name>.fmap` maps in the theater's campaign folder, and update maps for a series. BMS's own Sunny, Fair, Poor and Inclement maps are never changed; the update maps a series replaces are copied first into `Campaign\BMS Companion Backup` with a README on restoring them by hand. [[Open]] beside a map the app wrote brings back the settings it was made from.

Each theater keeps its own generator settings on your device, so switching theater never lays one theater's weather over another.

![The weather generator](images/weather-generator.jpg)

## VR boards with OpenKneeboard {#vr}

The browser version doubles as an OpenKneeboard web dashboard, laid out for a board a few hundred pixels across. Each **VR board** is its own address, so several OpenKneeboard tabs show different things. The boards follow the Mission section's mode and the [[Show hostile contacts (live)]] setting.

| Board kind | What it shows |
|---|---|
| Live map | the Mission map; its pages are zoom steps |
| Live taxi | the field you are actually on, your jet on it, heading up; its pages are zoom steps |
| Ground chart | one page per runway of the departure, arrival and alternate fields |
| Briefing, Comms | the mission's briefing and comms |
| HARM table | the HARM codes |
| Instrument charts | the charts of the briefed fields |
| Exported kneeboard | the HTML Briefing pages |
| Notes | your Noteboard |
| Dashboard | the Dashboard |
| Cockpit kneeboard pages | every cockpit kneeboard page BMS will show, whoever wrote it (EZBoards, Upd Kneeboard, HTML Briefing), one board page each |

1. Install OpenKneeboard (and the WebView2 runtime if Windows asks).
2. In BMS Companion on the PC: Mission → Kneeboards → VR boards. Choose what each board shows, and press [[Configure]] on a row for its options (day or night chart, which fields, your jet's look).
3. In OpenKneeboard: Settings → Tabs → Add a tab → **Web Dashboard**, with the address `http://localhost:47474/kneeboard/1`; then `/2`, `/3` for the next boards. [[Copy address]] and [[Copy every address]] put them on the clipboard. The page names its own tab.
4. Bind *next page* and *previous page* in OpenKneeboard (HOTAS, keyboard or StreamDeck). There is no mouse in VR: those buttons turn a board's pages, and on the map and Live taxi boards they zoom.

**The pen (experimental).** With Setup → [[Opt-in features]] → [[Pen on the VR boards (experimental)]] on, each board has a small pen button at its bottom left (OpenKneeboard 1.9 or later). Press it to draw on the board with the VR cursor or a tablet pen. While drawing, OpenKneeboard gives the board no clicks, so your *next page* or *previous page* button ends the drawing, and still turns the page: one press is always one page. A board can be set to draw all the time (the PEN choice on its row of the VR boards page). The drawings are OpenKneeboard's: each stays on its page, there again when you turn back, until the board lays out new pages (a new mission, a board that changes its number of pages).

> TIP: The board pages lay down a run of pages and cycle through them, so a bound button always has somewhere to go. Print size and board shape are on the board's ☰ menu.

> NOTE: `/kneeboard` without a number is the whole app in a board layout: a small ☰ opens the sections and Mission tabs, a ⋯ the page's options, and both fade when the mouse stops. It is drawn as paper, with a night look on the button beside the ☰.

![VR boards in OpenKneeboard](images/vr-boards.jpg)

## Files {#files}

The [[Files]] tab opens a file of the BMS PC on any device: text files and logs, HTML pages, pictures and PDFs. It is read only, and opens only those kinds of file, never a program or a script.

1. Open Mission → [[Files]].
2. Press [[Open file…]] (Windows' own dialog on the PC's window, a folder browser elsewhere), or one of the start page's places: the BMS folder, Documents, Desktop, Downloads.
3. Each file opens as a sub-tab (up to 12). Text has find, A− and A+ and wrapping; a long log shows its end. Pictures and PDF pages zoom and pan.
4. A relative link in an HTML page opens the linked file as another sub-tab; a web link opens the browser.

The tab is shown by default; Setup → [[Mission pages]] → [[Show the Files page]] hides it.

![The Files tab with a PDF open](images/mission-files-pdf.jpg)

## AWACS {#awacs}

The AWACS page is a GCI console for a human controller in multiplayer. Turn it on with Setup → [[Opt-in features]] → [[Show the AWACS page]].

| Panel | What it does |
|---|---|
| Picture | picture call, hostile groups, friendlies with fuel |
| Contact | details, bullseye and BRAA calls |
| Control | the flight you control: threats with BRAA, aspect, closure and merge time, intercept vectors, nearest field and fuel |
| Measure | bearing and range from A to B, closure, intercept, fuel |
| Calc | time and fuel for a distance, bullseye to BRAA, time to merge |
| Layers | filters, altitude band, vector length, group radius, commit range |

Alerts flag merges, commit range, radar spikes, missiles and low fuel. Hostile contacts follow the [[Show hostile contacts (live)]] setting.

## Sync between devices {#sync}

The Mission section follows you between the PC, the browser and Android. Change something on the PC, move to the tablet, and it continues where you left off.

- Settings and choices (map style and layers, weather view, Taxi, fuel plan, kneeboard view, target pictures, Files tab) are kept on the PC, the last change winning.
- The Planner's work on a flight (DataCard boxes, Briefing text, Performance, attack inputs, unsaved DTC edits), the open flight and seat, the Upd Kneeboard plan and the Steps are kept on the PC too.
- Where you were (tab, Planner page, open window) is taken over only when you switch to a device, never while you use it.
- A box being typed in is never overwritten.
- What stays per device: the Dashboard layout, the display settings of that device, and the hardware options.
