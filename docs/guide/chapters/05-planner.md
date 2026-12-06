# The Planner: WDP for Falcon BMS {#planner}

The Planner is Mission → [[Planner]]: a port of Falcas's Weapon Delivery Planner (WDP) to Falcon BMS {{bms}}. Its pages, attack geometry, ballistics and performance planning are his work. The port keeps WDP's pages and controls in their places and uses BMS {{bms}}'s own data in place of WDP's tables: airports, runways, ILS, TACAN, charts, HARM codes, PPT types, radios, theaters, aircraft, stores, pylons and racks. Calculations agree with WDP itself, except where WDP was wrong; those fixes are listed in the project's records.

It runs on the PC, on Android and in the browser, in WDP mode only. In EZBoards mode the tab is greyed out with a lock.

> NOTE: On a phone, a tablet or in a browser the Planner works through the PC, where your saves, cartridge and cockpit pages are: the device must be linked. On the BMS PC's own window it works straight away.

## From BMS to the cockpit {#plannersteps}

1. Switch the Mission section to [[WDP]] (at its top, or Setup → [[Mission source]]). The Planner tab unlocks; EZBoards and Run HTML Briefing pause.
2. **In BMS:** open the campaign or TE, pick your flight and seat, set the loadout.
3. **In BMS:** open the DTC, set what you want, SAVE; then save the campaign or TE.
4. **In BMS:** PRINT the briefing.
5. **In the Planner:** press [[Open mission…]]. Pick your save, then your flight and seat in [[Pick a flight]], and press [[Plan this flight]]. It asks WDP's question "Did you save Precision STPT in the DTC for THIS flight in BMS?": **No** (the default) plans every steerpoint from the save, **Yes** from your cartridge.
6. **Plan** on the pages you need: DataCard, DTC, Attack, Map, Performance.
7. Press [[Save to DTC]].
8. **In BMS:** open the DTC again, press LOAD, then SAVE. Without LOAD, TAKEOFF saves BMS's old copy over the Planner's.
9. Press [[Populate from Planner]]: the Mission section and the VR boards show your flight on every device.
10. Press [[Upd Kneeboard]]: your cards on the cockpit kneeboard ({{ref:updkb}}).
11. **In BMS:** press TAKEOFF (the button at the bottom right of the 2D screens; its tooltip says Fly), and in the cockpit LOAD on the DTE page.

> TIP: The toolbar's [[Steps]] button shows these steps beside the page and marks the current one. The [[Guide]] covers each step and each page, opens by itself the first time, and can be read without the PC.

![The Planner's Guide](images/planner-guide.jpg)

## The toolbar

The toolbar is the same on every page:

| Button | What it does |
|---|---|
| [[Open mission…]] | your saves, grouped by theater, newest first ({{ref:openmission}}) |
| [[Save to DTC]] | writes your cartridge; shows how many edits are not saved yet. Its menu has [[Re-read DTC from BMS]] and [[Save to DTC and populate]] |
| [[Populate from Planner]] | fills the Mission section in WDP mode with the flight open in the Planner |
| [[Upd Kneeboard]] | writes the cockpit kneeboard pages ({{ref:updkb}}) |
| [[Steps]] | the ten steps, beside the page or as a sheet |
| [[Guide]] | the Planner's own guide |
| [[Options]] | [[Settings…]], [[F-15 SIT lines…]] and [[About WDP (Falcas)]] |
| Full window | gives the Planner the whole window |

Under the toolbar a strip says what you are planning: theater, file or BMS briefing, package, flight and seat, and where each steerpoint comes from. It ends in [[Change flight ▾]], which opens the flight picker (so does a press anywhere on the strip). With a mouse, rest it on any control for a line on what it does; by finger, hold the control.

## Open mission… and Pick a flight {#openmission}

1. Press [[Open mission…]]. Every theater's campaign, TE and training saves are listed, the current theater first, newest first; [[Show BMS's own missions]] adds BMS's shipped TEs and trainings. Recent lists the last five.
2. Pick a save. **Pick a flight** opens: team, package, flight, with [[Find package]], [[Expand all]], [[Collapse all]] and the [[ATO Target List]]. The right side shows the chosen flight: mission, aircraft, base, times, waypoints and loadout.
3. Pick your flight and your seat.
4. Press [[Plan this flight]] and answer the Precision STPT question.

BMS's campaign starts (Save0, Save1 and so on, Te_New, Instant) are listed greyed with the reason: they are never opened.

### Lines and PPTs from earlier missions

The first time you open another campaign flight, the Planner asks once what to do with lines, PPTs and Open 1/2 steerpoints left in the cartridge: [[Clear them]] or [[Keep them]] (the default). The answer is kept on the PC for every device; Options → [[Settings…]] shows and changes it, and [[Ask me again]] asks again next time.

- **Clear them**: when another flight is planned, every line, every PPT and every Open 1/Open 2 steerpoint (STPT 81 to 99) is cleaned from the cartridge and the campaign mission file BMS's LOAD reads, whoever made them. Never BMS's route, a precision target or a weapon target; never anything of a TE or training.
- **Keep them**: they stay, also at a new mission and a switch of mode.

![Pick a flight](images/planner-pick-flight.jpg)

## The pages

| Page | What it does |
|---|---|
| [[Briefing]] · [[DataCard]] · [[Coordination Card]] | WDP's card: airbases (TACAN, elevation, runway into the wind, ILS, tower), flight and package, flight plan with times, headings, distances, speeds and fuel, targets, tankers and AWACS, Link 16, comm card, ATIS and take-off figures. Without a printed briefing, situation, intel, ROE and emergency procedures are worded from the save as BMS words them. [[Reload WX]] reads a weather map or weather file. |
| [[Map]] | your cartridge as the HSD will show it, beside what the mission knows; one tap to add it ({{ref:mappage}}) |
| [[DTC]] | all sixteen tabs of your cartridge, each with its Change window; [[From mission…]] fills a tab from the mission |
| Attack: [[Pop-up]] · [[HADB]] · [[TOSS]] | WDP's attack planning: pull-up point, offset aim points, VRP/VIP figures for the DED, target-in-HUD check, the map around the target |
| [[Performance]] | take-off, climb, cruise and refusal figures from WDP's engine tables, with BMS's pylons and racks and the mission's weather |
| [[ATO Targets]] | every target your side's flights are tasked against in the save, in Units and Objectives lists with twelve sortable columns |

![The DataCard](images/planner-datacard.jpg)

### DataCard

The DataCard stays on the flight you plan: the package's other flights are greyed, your own callsign opens the Loadout window, and another flight is planned with [[Pick a flight]] (the card's [[Different Flight]] opens it). The Briefing page's prose wraps as you type. Weather comes from the save's weather file, or from the printed briefing of the same flight when that is newer. The card's own [[Get DTC File]] and [[Save DTC]] buttons and its "Callsign.ini saved" lamp stay where WDP has them.

### DTC page

All sixteen tabs of your cartridge (STPT, Targets, Lines, PPT, Open 1, Open 2, RADIO/NAV, SYSTEMS, HARM and the others), each with its Change window. On nine of them [[From mission…]] fills the tab from what the app knows: tanker and AWACS tracks as lines, the spotted air defences as PPTs, the flight plan, targets, the comm plan, a TACAN or an ILS, laser codes, HARM tables. It counts in Save to DTC and replaces a placed item only after asking.

> CAUTION: [[Clear All]] on a DTC tab asks before it wipes a point that has a position, and Save to DTC asks once before it would set a placed point to 0,0,0. Read those questions: a cleared Recon target is gone from the cartridge.

![The DTC page, STPT tab](images/planner-dtc.jpg)

### Attack pages

Pop-up, HADB and TOSS share one Attack tab with a slim rail to switch between them. [[TGT STPT]] selects the target and, in VIP mode, [[IP STPT]] the IP (by default the steerpoint before the target). [[IP STPT at the VRP]] places a steerpoint at the VRP and plans the attack as VIP from it. Target elevation comes from BMS's height map; every ELEV can be typed. [[Save to DTC]] on an attack page also fills the DataCard's Delivery block. The attack last changed is drawn the same way on every map.

![The Pop-up attack page](images/planner-popup.jpg)

### Performance and the Loadout window

Pick any F-16 [[Type]] and load it in the [[Loadout]] window: a card per hardpoint, every store in a grouped list with search, then a station (or a station, then a store), [[Mirror]], the totals, [[Cancel]] and [[Apply]]. A store goes on a free hardpoint first, in the order 1, 9, 2, 8, 3, 7, 4, 6, 5, and onto a rack beside another only when no free station takes it: two Mk-84s go on stations 3 and 7. Its OK fills the DataCard's Config rows.

![The Performance page](images/planner-performance.jpg)

### ATO Targets

The list WDP calls the ATO Target List: every target your side's flights are tasked against in the save, as Units and Objectives, with WDP's twelve sortable columns (target, TOT, latitude and longitude, package, flight, aircraft, type, squadron, airbase, take-off and more). The flight selection of the DataCard turns to it.

![The ATO Targets page](images/planner-ato.jpg)

## The Map page {#mappage}

The Map page shows your cartridge on the theater map the way the HSD will show it (unsaved edits too), beside what the mission knows and the cartridge does not carry: tanker and AWACS tracks, stations, the mission's threats, your fields.

1. Tap a track, a threat, a field or a point on the map.
2. Its card offers what it can become: a line, a PPT ([[Add as PPT…]]), a steerpoint, or [[Add to Open bank…]] (STPT 81 to 99, with the slot and the type chosen).
3. A tanker's, AWACS's or JSTARS's card also has [[Put on DataCard as Tanker 1]] / Tanker 2 / AWACS / JSTARS.
4. Move or take out what you placed in the same way. Every change is the DTC page's own edit, so it counts in [[Save to DTC]].
5. The **HSD preview** shows the cartridge north up, centred on a steerpoint, at the HSD's ranges and colours.

The [[Map options]] panel beside the map (with [[HSD list]] beside it) holds WDP's layers in WDP's order: Map, Airfields & navaids, Flight plan, Package, SAMs & intel, Tools, Lines. Over the map a readout strip shows position, latitude and longitude, the ground and the magnetic variation; a right-click opens the point card; Measure and Fit are there too. [[All known SAMs]] shows every spotted site instead of the mission's.

![The Map page](images/planner-map.jpg)

## F-15 SIT lines

Options → [[F-15 SIT lines…]] names, colours, dashes and shows or hides the four steerpoint lines on the F-15C's SIT display, and adds up to seven lines of your own, filled from the mission (tanker and AWACS tracks, CAP and station boxes) or from a steerpoint line. They are saved into your cartridge; LOAD it in BMS to fly them.

## Settings and files

Options → [[Settings…]] holds the folders the Planner uses, [[Show tooltips]], the answer about lines and PPTs from earlier missions, and Auto load last mission.

The file buttons (Load and Save DataCard, Callsign.ini, codewords, timing, the DTC's backups, saved pictures) always work on the BMS PC: Windows' own Open or Save dialog in the PC's window, a folder browser on a phone, tablet or browser. Files use WDP's formats, so either program opens the other's files. They are kept in `User\BMS Companion Planner` inside the BMS folder, laid out like WDP's program folder. The DataCards folder can be moved.

> WRITES: [[Save to DTC]] writes your cartridge, `User\Config\<callsign>.ini`, the way WDP does: straight away, with no question and no backup, touching only the keys you changed. With a save open it also writes the save's own mission file (`<save>.ini`) for targets, lines and PPTs, because BMS's DTC window loads them from there. A mission file that does not exist is never created, and BMS's campaign starts are never written. Chapter {{chap:writes}} has the full list.

## By finger

On a phone or tablet the Planner fits each page whole and never scrolls it; pinch or double tap to zoom. A text box is edited in a bar docked on the keyboard: its name, the value, − and + for a number, [[Next]], [[Done]] and ×. Lists and sliders open as large editors, and a long press on a control is its right-click.
