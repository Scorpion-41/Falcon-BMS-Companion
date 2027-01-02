# Changelog

## 1.5.3 (BMS 4.38.2) — January 2027

### Fixed

- **Kneeboards:** in Israel, OFM KTO and the Korea 2012 theaters, printed pages did not show in some aircraft, among them the Israeli F-16s. Aircraft in these theaters read their kneeboard from two different folders and only one was written. The app now finds the folders every flyable aircraft of a theater reads and writes the pages in all of them, for the F-16 and F-15C pages alike. Reported by **GP1508**.

## 1.5.2 (BMS 4.38.2) — January 2027

Lighter app, uses less memory, processor time and video memory, and a review of the whole program removed many small faults.

- **Memory goes back when it is not needed.** On the PC this happens when the window is minimized or in the tray, when you enter 3D and when you leave the Hangar. The Hangar's video memory is given back too: 165 MB in use after it, where 1.5.1 kept 476 MB.
- **No work for a page nobody sees.** A minimized window, a tablet in the background and a hidden browser tab stop asking the PC for data. Pages that show nothing live no longer read the jet four times a second, which also lightens the VR boards.
- **Close when I enter 3D** (Setup → Preferences → Start-up and closing, off by default): for flying with the printed kneeboards alone. The program stays open while a tablet, phone, browser or VR board is connected.
- **Android:** less memory on every page and in the background. Home's animation rests after a minute without a touch.

### Memory before and after

| Memory in use | 1.5.1 | 1.5.2 |
|---|---|---|
| PC: Dashboard | 382 MB | 293 MB |
| PC: Map | 408 MB | 364 MB |
| PC: Hangar | 834 MB | 574 MB |
| PC: Home, after the Hangar | 663 MB | 194 MB |
| PC: minimized | 664 MB | 108 MB |
| PC: in the tray | 626 MB | 148 MB |
| Android: Map | 442 MB | 369 MB |
| Android: Home, after the Hangar | 432 MB | 222 MB |
| Android: in the background | 388 MB | 251 MB |


### Fixed

- **Kneeboards:** with the Planner already used once, Upd Kneeboard on the Kneeboards page could print the cards, maps, notes or target pictures of the previous mission. The printer now also says when BMS has printed another flight than the one open in the Planner. Reported by **GP1508**.
- **Kneeboards:** changing a setting on the PC could be taken for a new PRINT and write the briefing pages over yours.
- **DTC and DataCard:** the Pop-up, HADB and TOSS buttons of the NAV OFFSETS tab could clear the saved attack. Edits made while a save was under way, airfields, runways and tankers chosen on the DataCard, and conformal tanks chosen for one seat are now kept.
- **Tankers:** the channel to set is right for a TACAN given in the briefing, and the DataCard finds the tankers on station after the first campaign day.
- **Mission map:** the route, threats and tanker tracks no longer disappear when a newer save than the one you fly lies in the campaign folder.
- **Maps:** the satellite map of Balkans, Hellas and Israel no longer turns darker when you zoom in.
- **Fuel plan:** on the ramp it takes the jet's own fuel, and never an earlier flight's.
- **Command:** a waypoint's time can no longer be moved past a locked one, undo and redo keep later edits, and opening another file or closing the program asks first when edits are not saved.
- **Airfields:** the runways of Sabiha Gokcen (Hellas), Korce and Novo Mesto (Balkans, EF2000) have their right length and heading.
- **Reference and Files:** the search finds frequencies and warning lights, an aircraft opens with its own theater's figures, and pages, pictures and charts that did not load can be asked for again.
- **Updates:** a download goes on when you leave the About page.

## 1.5.1 (BMS 4.38.2) — December 2026

## Note: 
**_Portable zip_** needs to be updated by hand one last time:  the updater in 1.5.0 always runs the Windows installer instead of zip when updating from the app, so download the 1.5.1 zip and unzip it over your copy. Later updates install in that folder by themselves.

## The app now makes its own kneeboards

This app started as a simple HARM code lookup with a button to run **EZBoards** in the background, which I used for years, but EZBoards sends the pages of some theaters to a folder the jet never looks in, so the app now makes its own kneeboards, in the right place and with five layouts to choose from.

### Briefing pages without EZBoards

These pages and their five designs belong to **BMS briefing mode**. In Planner mode (WDP) nothing is made at PRINT: there you print the Planner's own pages with **Upd Kneeboard**, as before.

- **Two pages, made by the PC program at PRINT.** The left knee has the times, the package, your flight and the comm ladder. The right knee has the steerpoints with the minimum fuel at each, Bingo and Joker, target steerpoints, weather, support and the briefed threats. The F-16 gets both on page 1; the F-15C, which has one kneeboard, on pages 1 and 2. EZBoards and the .NET 8 runtime are no longer needed.
- **Five designs:** Classic, Line-up card, By airfield, Route line and Plain, on light or dark paper. Plan → Kneeboards → **Briefing pages** shows your own two pages in each design, and **PREVIEW** opens one large. The section folds to one line once it is set. The choice is kept on the PC and can be made from any device.
- **Dark paper on night missions:** chosen by the mission's date, times and place. The switch is on to begin with.
- **The page number is yours.** When the pages move, the old page gets BMS's own picture back.
- **Kept up to date:** the pages are made again when the DTC or the fuel plan changes what they say, but never while you are in 3D, and never over a page another tool has written since.
- **All twenty shipped theaters,** each in the folder its jets read.

### Looks and text size

- **Setup → Display** is a new page with the app's look and its text size. Both are kept per device.
- **Looks:** Dark (the default), **Olive**, **Sand**, **Light**, or Follow system. Olive and Sand have a light fabric texture. Ground charts and the Planner's pages follow the look. Map styles, cockpit displays, target pictures, VR boards and printed pages keep their own colours.
- **Headings, labels and values are easier to tell apart** in every look and on every platform. Section headings stand on a quiet band, labels are plain and slightly muted, and values are bold with their units smaller beside them. Every list of values and every table shades every second row slightly, so a value is read against its own label.
- **Planner tooltips** are readable in every look. On the PC, a tooltip near the bottom of the window no longer covers the button it describes.
- **Text size:** 90, 100, 110, 125 or 150 % on every platform, on the PC also with Ctrl +, Ctrl − and Ctrl 0. Keys that show only a symbol keep their size.

### The PC program

- **Updates install where the program is.** Up to 1.5.0 every update ran the Windows installer, so a portable copy stayed old and a second copy appeared in Program Files. A portable copy is now updated in its own folder, and the old version comes back if the update cannot be completed. An installed copy keeps its folder. Where the folder cannot be written, the update is downloaded and the steps are shown. Reported by **TheTurbs** (GitHub issue #17).
- **Exit** is on the rail, on the server page and in Setup. Closing the window still keeps the program in the tray. Exit asks first when devices are connected or Falcon BMS is running.
- **ACMI Recording in the BMS Launcher** is shown on the setup checklist and the Live traffic card, because live traffic needs a recording. Reported by **TheTurbs** (GitHub issue #16).

### Planner and kneeboards

- **DataCard headings, true or magnetic:** press the heading column's title, **HDG T** or **HDG M**. The printed card follows. A saved card always holds the true headings. Magnetic needs the PC.
- **Stores, weights and drag from your own Falcon BMS:** the Loadout window, the Performance page, the Hangar and the Briefing's drag figures read the PC's own files, so a theater update counts at once. Without the PC the built-in list is used, and the page says which of the two it is.
- **Target pictures → Put on kneeboard** opens the Kneeboard printer with the pictures on the next free page.
- **The printer names the folder** it writes to, and the theater it is shared with.

### Fly, Hangar and Reference

- **Mission map:** the panel at the right (your jet's figures and the steerpoints) folds into the corner like the layers at the left, and starts folded. Folded, the figures are a small strip on the map.
- **ON SPOT** on the Dashboard: in 3D, while the jet is parked, a line under the page numbers gives the number of its parking spot. It opens the Taxi page.
- **Invert view axis** in the Hangar sets which way a drag turns the aircraft. It is on to begin with and kept per device.
- **Magnetic variation** at the top of an airfield's page in Reference is now BMS's own figure for that field. It showed 0° for every field.

### Command

- **Open window:** All, Campaign, TE, Training or Quick save. Requested by **karpiyon** (GitHub issue #18).
- **View in 3D** on a flight's loadout. Requested by **karpiyon** (GitHub issue #14).
- **Any free callsign** of the theater can be given to a flight.
- **Squadrons off the map:** a base choice of its own when a squadron is added, for units that enter from the edge of the theater.
- **The missions a squadron takes:** a bar per role, which can lower the aircraft's own rating but not raise it.
- **MissionData in plain words:** one mission per row, with the team chosen at the top. The full table is still there.
- **Team priorities** have names and bars, and **Reset** returns them to the campaign's start.
- **PAKs:** the areas round a campaign's primary objectives, as a list, on the map and as a page, with each team's priority. `<theater>.pak` can be filled from the open campaign and restored.
- **Brigades in bulk:** one order for many brigades, and loose battalions gathered into brigades.
- **A store with none in stock** can be loaded, with a warning. Requested by **karpiyon** (GitHub issue #20).
- **Reserve** is no longer offered to air-defence battalions: Falcon BMS turns it into Air Defense. Reported by **karpiyon** (GitHub issue #19).

### Theater data

- **Hellas for HTO 1.0.5,** with LHTO and Hellas WCP: Corfu's runways 16/34, HARMs on stations 4 and 6 of the HAF Block 52+ and 52M, 320 Squadron (was 321), ground levels and parking.
- **Falklands for 4.38.2:** 18 TACAN channels, 23 airport codes, 6 aircraft, new stores and pictures, and Ark Royal's angled deck.
- **Weights and drag** in the built-in list were out of date for the Balkans, Hellas, Hellas WCP and Israel, and missing for MidEast.

### Fixes

- **Kneeboard pages did not show in the cockpit** in some theaters, because they were written to a folder the jet does not read. The folder is now read from each jet's own model. The F-16 in Israel, and both jets in the six Korea 2012 theaters and OFM KTO, use Korea's pages, so a page printed there also shows in Korea.
- **LOAD in BMS could miss lines and PPTs** when the flight was in two saves. Save to DTC now writes both saves and names them.
- **Pilot name and callsign** could end in letters of an older name.
- **Flights shifted in time** (Command) that are already in the air are now at their planned altitude, position and state.
- **Speeds under 30 kt** can be set for ships and ground units (Command).
- **Imported theaters:** US Southwest and theaters like it got Korea's airbases. Import the theater again.
- **VR boards** no longer zoom on a double tap, and say how their pages turn. Reported by **TheTurbs** (GitHub issue #16).
- **Dark kneeboard pages** are no longer framed in white in the page viewer and on the VR board.
- **The weather maker** opens on the theater BMS is set to while BMS is closed too.
- **Delete old debug logs:** the switch and its buttons react at once.
- **Android's Back** closes an open Planner window. It used to leave the Planner.
- **Setup's status** could show an error when Setup was the first page opened.
- **Map style names** in the Planner's map options were cut to two letters, and the Map's steerpoint text ran into the bullseye figure.

## 1.5.0 (BMS 4.38.2) — December 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **Setup → Help → About → Download**, or the update icon at the top right, then **Install**; existing settings are kept. The user guide, `BMS-Companion-User-Guide-1.5.0.pdf`, is published beside them and has been rewritten for the new layout.

The whole app has been redesigned: how it is organised, how it looks and how it is worded. Every feature (1.4.4's, and the new ones listed under 1.4.5 below) has a place in the new layout, and the table at the end of these notes lists where each one went. The redesign was checked against the previous build feature by feature, and with the same developer checks.

Built for Falcon BMS 4.38.2.

### A new layout, following the mission

- **The rail:** **Home**, then **MISSION** in three sections, **Plan · Brief · Fly**, then **Command** (PC), **Reference** and **Setup**. It has six entries in place of eight. The Mission section's eleven tabs are now spread over the three steps of a sortie:
  - **Plan:** Planner, Kneeboards, Weather maker. What is done in 2D before the flight.
  - **Brief:** Briefing, Comms, Weather, Cockpit pages, Files. What is read before stepping to the jet; **Cockpit pages** shows exactly the kneeboard pages BMS will show on your knee.
  - **Fly:** Dashboard, Map, Taxi, Radio and, when switched on, AWACS. What is used in the cockpit.
- **One Mission bar** replaces the four rows that stood above each Mission page. It holds the group's name, its page keys, the BMS and link lamps, a Zulu clock, the mission's source tag (tap it for the full line) and search.
- **The source switch** is renamed **SOURCE: BMS BRIEFING | PLANNER** (formerly EZBoards | WDP). It sits only in Plan's bar and Setup → Preferences, and takes two presses, so a stray tap in the cockpit can no longer change the mission's source.
- **Each mode shows only its own controls.** In BMS BRIEFING mode there is no Planner page, and no Populate or "Open the Planner" button. In PLANNER mode the EZBoards card, HTML Briefing's Run button, the EZBoards tables view and the "EZBoards is paused" lines are gone; HTML Briefing's exported pages stay viewable. Each mode's explanations are worded for that mode. Switching into BMS BRIEFING mode while on the Planner opens Kneeboards; otherwise you stay where you are, with the switch in view.
- **Reference takes in the Cockpit section**, now called **Handbook**: HOTAS, checklists, comms and brevity, the bullseye trainer, tools, and HARM & RWR.
- **Reference follows Falcon BMS's theater** by default (" · BMS" beside the theater's name), or the theater you pin. The choice is beside the picker on Home and Reference.
- **Moved:**
  - **Screenshots (Media):** Brief → Files → Screenshots.
  - **Config:** Setup → Falcon BMS, still switched off until you turn it on.
  - **About:** Setup → Help, as well as the update icon.
  - **The VR boards' setup:** Setup → VR boards on the PC, with a pointer from Plan → Kneeboards.
- **Setup in five pages:** Connection, Falcon BMS, VR boards (PC), Preferences and Help, in place of one long page of about 25 cards. Each setting is marked **THIS DEVICE** or **EVERY DEVICE**, so it is clear which ones a phone changes for everyone. The setup checklist marks each step REQUIRED or OPTIONAL.
- **Theater import** stays on Setup → Falcon BMS → **Theaters**, now right under the installs. An imported theater appears in every theater list like a shipped one, with its small green arrow. This includes a theater flying a shipped theater's terrain, which before was folded under that theater and could not be picked.
- **The rail's shortcuts** can now also be Cockpit pages, Checklists, Threats, Search and AWACS.
- **On the PC,** pin and full screen sit at the top of the rail and the server page at its foot. In a window narrower than 600 dp they are in the bottom bar's ⋮ menu.
- **Android's Back** walks back through Setup's pages and the Mission groups.

### Home

- **A situation display** across the top: the world's land as a dot matrix over a 15° grid, every theater as a node, and brass links running from the Reference theater to the others with pulses along them. The Reference theater is bracketed with its name and coordinates, and a Zulu clock ticks above. It follows the theater you pick.
- **The rest of the page:** the title with the Falcon BMS version and theater counts; search and the Reference theater; **REFERENCE** (Airfields, Threats, Arsenal, HARM & RWR, Encyclopedia, Favorites) and **HANDBOOK** (F-16 and F-15C HOTAS, Checklists, Comms & Brevity, Bullseye Trainer, Tools) as framed modules; About. **Get started** shows only on a device's first start: one compact strip of the three steps (the PC, linking, PRINT) with the next step's note and key. It goes away for good once the device is linked, or with its ✕.
- **Light on battery and processor:** the display's still parts are drawn once and reused. It moves at 20 frames a second, and stops while it is scrolled out of view, while the window is in the background or the screen is off, and when easy graphics is on.

### A new look

- **A muted, military palette:** a gunmetal-olive ground, off-white text, desaturated brass for selection, olive green for "go", brick red for warnings, and a separate amber for caution. Each section has its own quiet colour on its rail icon and headings. Nothing bright.
- **No cards:** sections are a heading in grey capitals over a hairline rule, with no boxes or tinted panels.
- **Selection is a thin brass bar,** never a filled block: the rail, page keys, option keys, list rows, the Planner's toolbar and the Command section.
- **Type:** Barlow, with condensed capitals for headings, keys and the rail, centred optically in their keys.
- **One kind of each control:** outlined keys, option keys, two-position switches, square lamps, one zoom key and one link style.
- **Plainer wording:**
  - RUN EZBOARDS (formerly GENERATE NOW);
  - OPEN THE PRINTER and the **Kneeboard printer** window (Upd Kneeboard as reached from the Kneeboards page);
  - NOTEBOARD (formerly Edit notes);
  - Threats (formerly Threat guide);
  - Live traffic for the stream of other aircraft, on Setup and the map's notice (formerly AWACS feed / live picture).
  
  The Planner's toolbar keeps its names.
- **Drawn as before, on purpose:** the maps, the paper kneeboard pages, the VR boards and the WDP forms inside the Planner.

### In flight and before it

- **Fly text size:** 100, 125 or 150 % for the Fly pages, set per device.
- **No live traffic, explained:** when other aircraft are missing, the notice says why with two lamps, whether BMS's cfg has its real-time telemetry on and whether the stream is arriving, and opens the exact Setup line that fixes it.
- **Checklists** are grouped by their section prefix, with repeated items numbered.
- **The Planner's pages** fit whole with a margin; their last row of pixels was sometimes cut. When the room allows, a page is drawn at an exact whole scale, so WDP's text and the DataCard's printed captions land on whole pixels.
- **The Planner's Map and ATO Targets pages** set their small text like the WDP pages around them (Arial, on whole pixels). The Map page's side bar was soft on the PC.

### Hangar (Reference)

- **A new Reference page: Hangar.** It shows an aircraft as Falcon BMS draws it: its own 3D model, in any of its skins, with the pylons, racks and stores of a loadout on their hardpoints, the way BMS's loadout screen hangs them. Rotate, zoom, tap a store to pick its station, and change the loadout on the spot. A side panel lists the loadout and gives the load's weight, drag index and external fuel, and for the F-16 the Planner's take-off, climb and cruise figures. The model and textures are read from your BMS install on the PC and sent to phones, tablets and browsers when asked; nothing is stored on them. Each theater opens on its own F-16 (Hellas the HAF Block 52+, the Balkans the F-16CG-40, Israel the F-16I, the Falklands the FAC Block 50, elsewhere the F-16CM-52), and the aircraft list has a search. Also opened from an aircraft's Arsenal page, the Planner's Loadout window (**Preview**) and the Briefing's Loadout card. Requested by **karpiyon** (GitHub issue #14).

### From GitHub issues

- **The F-15C's MFD card** (requests by **Prime-AP**, GitHub issues #8 and #9): in the F-15C the card now presses the MPCD's buttons with the bindings BMS uses for that jet (the `-F15ABCD` key file), where it sent the F-16's keys and nothing happened. The MPCD is drawn on the left and the VSD on the right, as in the cockpit, and they are named so. The VSD has no buttons in BMS; its BRT rocker works when bound.
- **The OSBs line up with BMS's labels** (request by **Prime-AP**, GitHub issue #12): the bezel's buttons sat on a different spacing from the labels BMS draws on the glass, so only the middle button of each row was under its label. All twenty are now where BMS puts them.
- **Live hostile contacts in multiplayer** (request by **Prime-AP**, GitHub issue #13): while other pilots are online in Falcon BMS, hostile contacts from the live feed are held back even when the opt-in is on, and the pages say why. Alone, the opt-in works as before.
- **The PC's API refuses other web sites** (after a pull request by **ethanrich**, GitHub #1): a web page open on the PC or a device can no longer read the mission or send commands to BMS Companion behind your back. The browser version, the VR boards, OpenKneeboard and the apps are unaffected.
- **Threat pictures** (report by **TheTurbs**, GitHub issue #10): a threat with no picture of its own, such as the SA-20's Tombstone radar, showed the previous threat's picture. It now shows none.

### Fixes

- **Stutter on a tablet or phone:** while the Planner's cartridge edits from another device were waiting to be taken, the app rebuilt the cartridge text every two seconds, which froze the screen for over half a second each time (most visible in the Home banner). It is now worked out only when the edits change.
- **Briefing text in the Windows code page:** a briefing BMS writes in the Windows code page instead of UTF-8 was garbled ("T'osan-up"). It is now read correctly.
- **The airfield page's Info box** lines up with the ground chart's edge.

### Where every feature went

| Before | 1.5.0 |
|---|---|
| Mission → Dashboard, Map, Taxi, Radio, AWACS | Fly |
| Mission → Briefing, Comms, Weather (the mission's), Files | Brief |
| Mission → Planner, Kneeboards | Plan |
| Mission → Weather → Make weather | Plan → Weather maker |
| Kneeboards → Kneeboards for this mission | Brief → Cockpit pages (also at the top of Plan → Kneeboards) |
| Kneeboards → VR boards | Setup → VR boards (PC) |
| The EZBoards \| WDP switch above every Mission page | SOURCE: BMS BRIEFING \| PLANNER in Plan's bar and Setup → Preferences |
| The source line above every Mission page | The source tag on the Mission bar |
| Cockpit (rail) | Reference → Handbook |
| Media (rail) | Brief → Files → Screenshots |
| Config (rail) | Setup → Falcon BMS |
| About (Home) | Setup → Help, and the update icon |
| Setup (one page) | Setup's five pages |
| Home's tiles | Home's REFERENCE and HANDBOOK modules |

## 1.4.5 (BMS 4.38.2) — December 2026

**Not released on its own:** everything below ships in 1.5.0.

Theaters the app does not ship can now be imported from the pilot's own Falcon BMS installation. Also in this release:
Israel for ITO 1.08.2, airfield frequencies read live from `Stations+Ils.dat`, an **Opt-in features** card (with ICP
keys for the wind triangle and a pen for the VR boards), shortcuts on the navigation rail, a label size for the maps,
true runway headings on the ground charts, a VR board of the cockpit's kneeboard pages, and clearer tools in the Command
section.

Built for Falcon BMS 4.38.2.

### Theater import

- **Import a theater the app does not ship.** Setup → **Theaters** lists every theater of the PC's Falcon BMS
  installation. For one the app does not carry (a community theater, or an add-on released after this version),
  **Import** makes the PC build its data from the installed files: the theater itself, airports with runways, navaids,
  ILS, TACAN and radios, PPT types, ground charts, borders, provinces and towns, the Reference section's aircraft, stores
  and encyclopedia entries with their TacRef pictures, and map pictures in all five styles. The imported theater then
  works as a shipped one does: the Mission map, the Planner's maps and coordinates, the kneeboard route maps, the Taxi
  page and the Reference section. Nothing is downloaded.
- **The same data as a shipped theater.** The import follows the same rules as the data the app ships, now part of the
  PC program; on the 20 shipped theaters it produces the same theater, airport and ground-chart files, byte for byte.
- **Placed on the globe, and checked.** Before drawing borders, the importer compares the theater's airfields with real
  airports (a public-domain airport list packed into the program). **Verified**: the terrain's own projection fits.
  **Fitted**: a grid fitted to the airfields carries the borders, as MidEast needed. **Unverified**: nothing matches, so
  towns are drawn but borders are left out, and the card says so.
- **Map pictures** are built only for a theater whose terrain no shipped theater uses. A theater on a shared terrain
  (Korea's, for example) uses that terrain's maps, and the card names the terrain.
- **Progress:** a bar weighted by the work each stage takes, the stage it is on, the time so far and the time left;
  **Cancel** stops it. A theater on a known terrain takes seconds; one with its own terrain a few minutes.
- **Safe for the installation and for an earlier import.** The Falcon BMS folder is only read. An import is built apart
  and swapped in whole once it is complete, so an import cut off by a crash, a closed program or a restart leaves the
  previous import as it was, and what it left half done is put right at the next start. Imports are kept in
  `%LOCALAPPDATA%\BMS Companion\Theaters`.
- **On every device.** Android copies an imported theater from the PC; the browser reads it there. An imported theater
  has a small green arrow beside its name in the theater picker, the Arsenal's theater filter and the Theaters card.
- **Import again, Remove, Save log…** A theater whose files changed since its import is marked CHANGED SINCE and offers
  **Import again**. **Remove** deletes the import and nothing else. **Save log…** writes a zip of the import's log
  (what was read, what was missing, each decision with its figures) and the small input files it read.
- **The shipped data always wins:** a theater, file or catalogue entry the app ships is used in place of an imported one
  of the same name, so a theater shipped by a later version replaces its import.
- **Limits:** instrument charts, reference photographs and the hand-made tables (threat guide, HOTAS, checklists,
  carrier deck drawings beyond the ship classes the app knows) are not imported. A theater whose airfields match no
  real airport gets no borders. A theater with an unusual layout may still show a wrong chart or a misplaced border;
  its log is what a correction starts from.

### Theaters and reference data

- **Israel for ITO 1.08.2:** 131 airports with their runways, frequencies, ILS and PPT types; 131 ground charts, 117 of
  them with the pavement of the field's own model; the new aircraft and stores (Nesher, MiG-21MF and MiG-21F-13, F-15C
  Baz, F-15C+ Baz Beshupar, F-15I Raam; Gahem, Spice-250); the maps redrawn from the new terrain (coastline, Sinai), with
  their borders and towns. ITO 1.08.2 ships moving-map pictures, so on the PC Israel also offers **BMS GNC chart**,
  **BMS hillshade** and **BMS elevation**. ITO 1.08.2 has no 16K photoreal layer: zoomed in, the satellite map is
  enlarged from its 4K tiles.
- **Frequencies from the installation's own `Stations+Ils.dat`.** While a device reaches the PC, every airfield's radios,
  TACAN and ILS are read live from the theater's `Stations+Ils.dat`, so an edited frequency shows as edited on the
  airfield page's Info box, the Mission map's airfield card, the Planner's DTC and DataCard pages and the kneeboard
  pages. Without the PC, the bundled 4.38.2 figures are used.
- **About → Credits** names Natural Earth (borders and place names) and OurAirports (the airport positions an import is
  checked against).

### Maps and charts

- **Label size.** Map labels can be made larger on each device: 100, 125, 150, 175 or 200 % under **LABEL SIZE** in the
  map's menu, and the **Aa** button on the taxi chart steps through the same sizes. Place names, steerpoints, fields,
  spot numbers and taxiway and runway plates all grow; printed kneeboard pages keep their size.
- **True runway headings on the ground charts.** Each runway end's number has its true heading beside it ("09L 084°T"),
  the same figure the Info box prints, wherever a ground chart is drawn: the Taxi page, the airfield page, the Ground
  chart and Live taxi VR boards and printed kneeboard charts. It is left out where there is no room, and on carriers.

### Mission section

- **Shortcuts on the navigation rail.** Setup → Mission pages → **Shortcuts on the rail** adds small buttons under the
  rail's sections for any of Field (the Taxi page at the mission's field), Map, Dash, Brief, Comms, Radio, Wx, Boards and
  Wind (the wind triangle). None are on until chosen; each device keeps its own.
- **Radio strip.** The last radio calls can run as a strip of one line each under every Mission page except the Radio
  page itself: off, 1, 2, 3, 4 or 6 lines, chosen on the Radio page's header or Setup's radio card. Off by default; a
  tap opens the Radio page.
- **"No live picture" explained.** When the PC cannot reach BMS's real-time Tacview stream, the empty map says the stream
  is off, names the line to add to `Falcon BMS User.cfg` (`set g_bTacviewRealTime 1`) and has a **Setup** button. With
  the stream reached and no traffic yet, it still says to start ACMI recording (F).

### Planner

- **Change flight ▾.** The strip under the Planner's toolbar (theater › file › package › flight) ends in an amber
  **Change flight ▾** button ("Change ▾" when narrow) that opens Pick a flight.
- **Loadout: free hardpoints first.** A store added in the Performance page's Loadout window goes on a free hardpoint
  first, in the order 1, 9, 2, 8, 3, 7, 4, 6, 5, and is stacked on a rack only when no free station takes it: two Mk-84s
  go on stations 3 and 7 instead of one TER.

### Command section (PC window)

- **Time shifts in days, hours and minutes.** Shift Times (Campaign page) and a flight's route shift use one picker:
  **Later +** / **Earlier −**, boxes for days, hours and minutes (arrows, mouse wheel, arrow keys) and preset chips. The
  button says what it will do ("Shift 2 h 25 min later") and the Campaign page shows the clock before and after. A
  typed shift also takes combinations such as `1d2h30m`. Requested by **Prime-AP** (GitHub issue #7).
- **A flight's aircraft type.** The flight inspector's **Aircraft type** line lists every other allied squadron flying
  another type ("<type> — <squadron> at <base>"); picking one moves the flight to that squadron. In BMS a flight's
  aircraft are its squadron's, so this changes one flight without changing its squadron. The loadout is cleared.
  Requested by **Prime-AP** (GitHub issue #6).
- **NoPlan as Falcon BMS 4.38.2 reads it.** NoPlan is read for squadrons only: it is the 2D screens' relocate switch the
  other way round. With it, a squadron at an airbase is never moved to another base (a carrier's squadron still moves
  when its task force falls under half strength), and a squadron based off the map flies only with it. Missions are
  planned either way. On ground units it changes nothing, and their inspectors say so.
- **Hold air defence and artillery where they are.** The bulk tool now turns **Set by HQ** off for a team's air-defence
  or artillery battalions, so BMS's headquarters gives them no new orders; **Give them back to their HQ** undoes it. It
  used to set NoPlan, which BMS ignores on ground units. **Halt** says the same: turn Set by HQ off to keep a unit halted.
- **Squadron stores:** the stores fold notes that a store set to 0 is saved as set, but the campaign may refill it in a
  later supply cycle.

### Kneeboards and VR boards

- **Cockpit kneeboard pages board.** A new VR board kind shows every cockpit kneeboard page Falcon BMS will show,
  whoever wrote it (EZBoards, Upd Kneeboard, HTML Briefing), one OpenKneeboard page per half. BMS's untouched original
  pages are left out, and the board follows each page as it changes.
- **A pen on the VR boards (experimental, opt-in).** With Setup → **Opt-in features** → **Pen on the VR boards
  (experimental)** on, each board has a pen button at its bottom left inside OpenKneeboard 1.9 or later. It hands the VR
  cursor or tablet pen to OpenKneeboard's own drawing; the next page turn ends the drawing and still turns the page. A board can be kept in drawing mode (its **PEN** choice on the PC's VR boards list: **Always
  drawing**). The drawings are OpenKneeboard's and stay with its pages until the board lays out new ones. Credit to
  **oakdesign**, whose OpenKneeboard drawing-toggle demonstration this switch is built on. Limit: not yet tried in a
  headset.
- **Kneeboard being made:** a small amber pill at the top of every page while EZBoards runs on the PC or this device's
  Upd Kneeboard prints.

### Setup and devices

- **Opt-in features.** One card on the Setup page of every device holds every switch for something the app does only
  when asked, each marked **this device** or **every device**: the AWACS page, the Config section, hostile contacts
  from the live feed, the VR boards' pen and the ICP keys. The every-device switches are kept on the PC and are greyed
  while the device is not linked. Setup → Mission pages keeps the Files page and the rail shortcuts.
- **ICP keys for the wind triangle (opt-in).** **Assign keys…** gives the ICP keys (0-9, CLR, ENTR, DCS up and down) any
  key on the PC's keyboard or any button or hat direction of a game controller. While a wind triangle (Tools → Wind) is
  on screen on any device, the digits type into the marked box, CLR takes back or empties it, and ENTR and DCS move
  between the boxes. The PC reads the inputs only while a wind triangle is shown or a key is being assigned. Falcon BMS
  sees the same presses; while BMS is in 3D a line under the triangle says so.
- **Update icon.** While a newer version is out, a small round icon at the top right of every page opens About, whose
  first card downloads it. Requested by **salgomriv1** (GitHub issue #3).
- **User guide (PDF):** a guide to every section, with pictures and an index, published with each release from this
  one on.

### Fixes

- **Fuel plan: take-off fuel per theater.** An aircraft name can be a different jet in another theater (the F-16CJ-50
  carries 10,700 lb internal in EF2000 BTO and 7,162 lb in the Balkans). The fuel plan and the DataCard's Loadout window
  take the variant of the mission's theater, and the name as written first, so the F-5A+ is no longer taken for the
  F-5A.
- **Ground charts: each field's own pavement.** A field's taxiway model was recognised by its number alone, so a field
  could be drawn with the pavement of another theater's model of the same number. Many Balkans fields, and some of Korea
  TvT's, Hellas's and Israel's, now show their own pavement.

## 1.4.4 (BMS 4.38.2) — November 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install**; existing settings are kept.

Support for Falcon BMS 4.38.2 and for the Balkans and Hellas theaters as updated for it, and a new theater, MidEast.
Everything since 1.4.2 is in this release: 1.4.3 was not published separately.

**Built for Falcon BMS 4.38.2, and for 4.38.2 only.** Earlier versions of Falcon BMS are no longer supported. BMS
4.38.2 does not carry campaign saves and TEs over from earlier versions, so start new campaigns and missions after
updating BMS. Saves, cartridges and mission files left from 4.38.1 may show an incomplete or wrong route, briefing,
threats or lines; if lines or PPTs from an old mission stay on the HSD, clear them once on the Planner's DTC page
(Clear All on the Lines and PPT tabs) and Save to DTC.

### Falcon BMS 4.38.2

- **MFD rockers: press and hold.** In 4.38.2 the BRT and GAIN rockers change their value only while the key is held
  (after half a second, end to end in about five seconds); a short press does nothing. On the MFD card a rocker half is
  now held for as long as it is pressed, and a tap gives one step. Devices running an older version of the app also
  get one step per tap.
- **MFD GAIN for each display.** 4.38.2 gives each MFD its own GAIN callbacks (A-G radar, the HSD's moving map, the
  targeting pod in MGC). The card presses the display's own binding; the stock key file binds only the left MFD's, and
  the right card names the callback to bind.
- **Reference data from 4.38.2:** the F-2A, Su-30SM and F-15C+ IAF CFT; the AAM-5B, the F-2's tanks, the J/AAQ-2 and
  Sorbtsiya pods; the SA-20's new 80.56 nm PPT ring; updated Korea TvT tables.
- **Ground charts:** Gunsan's taxiway signs and stands, Kalma's hangar, Panghyon's UAV hangars, and the taxi networks
  of Gangneung and Seoul, as 4.38.2 lays them out. Parking numbers are unchanged.
- **The Planner's pylons and racks** follow 4.38.2's rack table (the F-15I's new pylons and racks among them).
- **HARM ALIC table** as the 4.38.2 Dash-34 prints it: SA-8 "8T", SA-15 "15T", SA-19 "19T", and the SA-20 system
  (120 "20", Tombstone 220 "20T", Big Bird 620 "BB").
- **F-16 HOTAS (Reference):** the 4.38.2 targeting pod functions: TMS left steps WHOT, BHOT and TV; the pinky's XR
  double press; MSL STEP held to step the A-G weapon type; the MAN RNG knob as GMT target gain.
- **Config page:** the 273 options of 4.38.2's `Falcon BMS.cfg`, the new graphics, VR and multiplayer options among
  them. The settings written by the new Launcher (its own block and its VR block) are left in place.
- **Sun position in 3D:** 4.38.2 publishes where the sun stands; the Briefing's Weather card shows its elevation over
  the jet while flying.
- **Tacview feed:** while BMS Companion's own Tacview settings are left at their defaults, it follows the Tacview
  port, password and IPv6 settings of BMS's configuration.
- **After a BMS update:** the Command section's copies of BMS's campaign starts and missions are refreshed from the
  updated files (the earlier copies are kept in `Older copies`), so **Restore BMS's original** restores the 4.38.2
  file. A mission file the update rewrote is no longer taken for the pilot's newest save.

### New with Falcon BMS 4.38.2

- **BMS's own aeronautical chart as a map style.** 4.38.2 ships the GNC chart, a hillshade and a coloured elevation map
  for the F-16's moving map (Korea, Balkans and Hellas). **BMS GNC chart**, **BMS hillshade** and **BMS elevation** are
  map styles on every map while the PC has them, read from your Falcon BMS installation (nothing is shipped). The
  kneeboard's route map can be printed on them too.
- **F-15 SIT lines** (Planner → Options → **F-15 SIT lines…**): name, colour, dash and show or hide the four steerpoint
  lines on the F-15C's SIT display, and add up to seven lines of your own, filled from the mission (tanker and AWACS
  tracks, CAP and station boxes) or from a steerpoint line. Saved into your cartridge; LOAD it in BMS to fly them.
- **Ground elevation for lines and PPTs.** The Planner now writes the ground's height under every line point and PPT
  it places, as 4.38.2 does itself, so the cartridge is complete before BMS has opened it.
- **Mission map: the layers in a bar on the left**, on every device. The chips across the top are now a panel down the
  map's left edge, in sections (Map, On the map, Traffic, Your jet): each layer a toggle button lit while it is on, the
  map style and your jet's look as drop-down buttons, bearings as MAG / TRUE buttons. It scrolls on a short screen and
  folds away to a slim handle with its arrow (open on tablets and PCs, folded on phones until opened).
- **The sun on the Mission map.** In 3D a small sun shows the sun's direction from your jet and its elevation (**Sun**
  on the map).
- **One-step MFD rocker keys.** If your key file binds 4.38.2's one-step BRT/GAIN callbacks (`SimCBKNOB_*`), the MFD
  card uses them: a tap is one step and holding repeats it.

### Theaters

- **MidEast (new):** the Add-On Mideast128 theater for 4.38 — Kuwait, Iraq, Iran, the Persian Gulf, Saudi Arabia and
  the Gulf states over 2,048 km. Its maps in every style and the PC's deeper levels, borders and provinces laid on the
  terrain's own grid, 129 airfields with their ground charts, runways and frequencies, its aircraft, stores, PPT types
  and campaigns, in the Mission section, the Planner, the weather pages and the Command section, named MidEast throughout
  the app (BMS lists it as "Mideast4_38"). MidEast ships no
  instrument charts and no 16K or high-resolution photoreal tiles: the satellite map is enlarged from its 4K tiles
  when zoomed in.
- **Balkans and Hellas for 4.38.2:** their new and changed airfields (the Balkans' Villafranca, Ronchi Legionari,
  S. Angelo, Peretola, Ampugnano, Ladevci, Nis, Pristina, Dolac, Nikola Tesla, Taszar, Amendola and six airstrips;
  Vlora removed), ground charts, runways, frequencies and ILS, aircraft and stores, Tactical Reference entries and PPT
  types are read from the updated theaters, and both maps are redrawn from their rebuilt
  terrain. Without the separate 16K photoreal download, the satellite map is enlarged from the 4K tiles when zoomed in.
- **Add-on theaters that share another theater's 3D data** (EF2000 BTO, LHTO, the LKTOs, KTO 80s and MidEast): their
  airfields — ground charts, runways and ILS — are read from the theater's own objective data, as Falcon BMS reads
  them, instead of from the theater whose 3D models it borrows.

### Fixes

- **Tacview password.** With a password set for BMS's Tacview server, BMS Companion could not connect: the password
  is now sent as Tacview's protocol requires.
- **Route before 3D for strike flights (EZBoards mode).** A flight whose route has a Pre IP, IP or Turn Pt steerpoint
  now shows its route on the map before 3D, as soon as a campaign save holds the flight (BMS writes one at TAKEOFF).
- **Bases from an earlier mission.** Before 3D the Briefing, Taxi page and support cards no longer take the departure,
  arrival, tanker and AWACS of the last flight flown; they follow the printed briefing until the jet is in 3D.
- **PC: folder selection.** The EZBoards, HTML Briefing, Falcon BMS and screenshots folders are chosen in Windows' own
  folder dialog, and a screenshot's **Save a copy…** uses Windows' own save dialog. This fixes a crash that could
  close the program while browsing for a folder.
- **Fuel plan: high-altitude legs.** A leg planned at or above 25,000 ft burns 10 lb/nm instead of the 15 lb/nm cruise
  figure, which overstated the fuel needed for a high egress; the minimums now agree closely with the Planner's engine
  tables. The rate and the altitude are settings.
- **Fuel plan: the Bingo steerpoint.** Tap a steerpoint in the table to put Bingo there, and again to go back to the
  steerpoint farthest from the recovery; the Bingo figure says which. The settings' boxes keep what is typed until
  they are left.
- **Two fingers in the browser** (iPad, phones): a pinch zoomed nothing and a two-finger pan was lost, on every map, the
  taxi chart's twist and the Planner's pages. Pinch and pan now work; Safari's own page zoom no longer takes the gesture.
- **Flight plan rows are no longer cut.** The Briefing's Flight plan and the map's steerpoint list wrap a long name or
  comment (a CAP's departure time) instead of ending it with "…".
- **Reference pictures:** the Add-On Israel aircraft pictures that were upside down (the A-4s, Kfir, Lavi, the Syrian
  and Egyptian MiGs) are the right way up.
- **VR board addresses** are `http://localhost:47474/kneeboard/<n>` (Copy address, Copy every address, the server page
  and the Setup guide): OpenKneeboard runs on the BMS PC, so the tabs keep working when the PC's LAN address changes.
  The LAN address is still shown for phones, tablets and browsers.
- **Command section:** a squadron's NoPlan flag was labelled "Planned by BMS"; it is shown as NoPlan, apart from Set by
  HQ (below).

### Kneeboards

- **VR chart boards for every field.** The Ground chart and Instrument charts boards draw the departure, arrival and
  alternate fields, each once, departure first; **Configure** chooses which. On the ground at another field, that
  field comes first.
- **F-15C cockpit kneeboard.** Upd Kneeboard and Mission → Kneeboards have an F-16 / F-15C switch. The F-15C's pages
  are its right-leg kneeboard (`1403-1418.dds`), each aircraft with its own plan, following the mission's aircraft.
- **Radio presets page:** UHF and VHF presets, TACAN/ILS and the comm ladder on one page, in both modes.
- **Charts on the cockpit kneeboard.** The chart viewer's **Add to kneeboard** opens Upd Kneeboard on a page chooser,
  so several instrument charts can go on different pages; a landscape page is turned when that makes it larger.

### Maps

- **Every map fills its window.** Zoomed all the way out, a map now covers its box edge to edge and can no longer be
  dragged away from an edge to show empty space beside it: the Mission map, the Reference map, the weather maps, the
  Planner's maps, the Command section's map and the small maps on cards.
- **Magnetic bearings.** Bullseye and BRA figures (the map's box, cards and steerpoint list, the Dashboard, the AWACS
  page, the VR boards) are magnetic by default, as the F-16's HSD and FCR show them: the jet's own variation in 3D,
  BMS's variation map before. **BRG MAG / BRG TRUE** on the map switches. The Planner's DataCard keeps WDP's true
  figures.
- **Your own jet:** a size slider, four shapes (Jet, Arrow, Dot, Classic) and six colours, from the map's **Jet ›** chip
  or the kneeboard's menu, and per VR map board.
- **Fuel** figures take the cockpit's totalizer.
- **Taxi page:** the airfield's Info box (coordinates as BMS shows them, elevation, runways, every frequency) under the
  cards, in a fold.
- **By finger:** the maps' + and − are 48 dp, and the taxi chart's keys larger and further apart, so a finger reaching
  for + no longer turns the chart.
- **The Planner's DataCard and attack maps** have a **Map** button: WDP's white map, the Mission map's style or any map
  style, and the towns the briefing places threats by.

### Reference

- **RWR symbols as the scope draws them.** The Threats list shows both the ALR-56M and the ALR-93 symbol; the hat over
  aircraft, and on the ALR-93 the SAM arrow, AAA box and search-radar stroke (TO 1F-16CMAM-34-1-1, 2.7.3.4.2).
  Alternating symbols such as KS-19's A/S flash between their parts instead of being crowded into the circle.
- **HARM & RWR:** a row of the ALIC codes or the RWR emitters opens that system's threat page; the symbols tab draws
  each symbol.
- **ECM programs** on each air-defence threat: its radars with their bands per mode from BMS's radar data, and the
  ALQ-131/184 program that covers them.
- The Briefing's **Loadout** card gives each F-16's drag index and load, as the Planner's Performance page counts them.

### Command section (PC window)

- **NoPlan** and **Set by HQ** are the two separate flags BMS reads, each with what it does, in the squadron, battalion
  and brigade inspectors and the Units table; **Advanced** names every unit flag.
- **Orders** for battalions and brigades, given as BMS gives them (a brigade's battalions with it, or left for it to
  hand out), and the map's **Assign** tool (G): select ground units, click the objective. **Halt** stops the selected
  ground units where they stand.
- **Add…** on the Units page: a squadron at an airbase or carrier, a two-ship of a squadron, a battalion, brigade or
  task force, in any save (units live in the save, not only in a campaign start); an airbase's inspector has **Add
  squadron to this airbase…**.
- Bulk: NoPlan on or off for a team's air-defence or artillery battalions.
- Checks: a squadron off the map without NoPlan is an error with a Fix; a squadron whose base is neither an objective
  nor a task force is reported.

## 1.4.2 (BMS 4.38) — October 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install**; existing settings are kept.

This release adds the **Command section**, a new section of BMS Companion for editing campaigns, TEs and their
theater data on the PC. The Mission section now follows you between the PC, the browser and Android; Mission weather
gains a weather-type map and a vertical profile; kneeboards are shown first on their page and can follow the map
style; the fuel plan works out Bingo, Joker and playtime; and the PC program can start with Windows.

### Command section (PC window)

A new section for editing Falcon BMS campaigns, TEs and trainings, and the theater data they use. It is a rail entry
between **Mission** and **Reference** in the PC window (while it reads Falcon BMS on that PC) and opens any campaign,
TE or training save of every theater: **Open…** lists each theater's campaign folder with BMS's own files marked, the
recent files, Windows' file dialog, or a file dropped on the window.

This is the first release of the Command section; some issues may still turn up. Keep a copy of a campaign you value
before editing it. If you find a bug, please report it on GitHub
(https://github.com/Scorpion-41/Falcon-BMS-Companion/issues) or in the forum thread, with the save and what you did.

- **Workspace.** A map of the theater with every side's objectives, units, routes, links, front lines and air-defence
  rings; layers and filters on the left, each with its legend; the inspector of whatever is selected on the right;
  the page's table in a drawer below. Side panels and the drawer fold and resize, and every row of buttons wraps on a
  small window. Pages: Map, Units, ATO, Objectives, Teams, Campaign, Pilots, Checks, Stats and Files.
- **Map.** BMS's own icons or the app's symbols (a shape per objective type and aircraft role, battalion, brigade and
  division marks), with fewer symbols when zoomed out. Tools: Select, Area, Move, Clone, Link +, Link −, Owner and
  Ruler, plus Find (name or CampId) and **Save picture…**; a hover box and a right-click menu for every kind of item.
- **BMS chart.** Falcon BMS's own 2D campaign map, read from the install (nothing shipped), is a map style here and on
  every map of the app while the PC can read it.
- **Tables.** Units with BMS's squadron patches, team flags, callsigns, home base, elements, times, UHF/VHF and state;
  the ATO as a package and flight tree; Objectives with their changes in the save. Sortable, with key columns kept in
  place, a right-click menu per row, and **Export CSV…** of units and objectives. Team and country flags are from
  flag-icons (MIT licence), credited under About → Credits.
- **Flights.** Callsign, mission, aircraft, seats and pilots, laser code, fuel, skins; waypoints with times
  recalculated from locked points; loadouts per hardpoint limited to the aircraft's legal stores.
- **Packages, squadrons and ground units.** Packages; squadrons with base moves (their flights follow), roster,
  aircraft type, the 48 pilots and stores; battalions, brigades and task forces (a carrier's move takes its
  squadrons). Add, clone and delete with new ids, free callsigns and free pilots, and every reference cleaned up.
  Bulk operations: resupply all, full rosters, reset spotting, move a team's units to another, change every unit of a
  class, and air defences on every objective of a type.
- **Objectives.** In a save, what BMS records: owner, supply, fuel, losses and building damage. A campaign start can
  be edited in full after **Edit BMS's campaign start**, which backs the file up once: name, class, owner, priority,
  position, links (costs fitted to the theater's own, auto-link), radar coverage worked out from the terrain, and
  adding or deleting objectives, with a warning naming the saves that use that start.
- **Teams.** Stances between teams, name, colour and flag, experience, priorities, ground and air actions, the air
  tasking requests and airbase schedules; adding a team.
- **Campaign.** The header: clock, start and end, campaign period, bullseye, TE settings; **Shift Times** for every
  time in the save; the squadron list; the territory (occupation) map, shown and painted; events; primary objectives.
- **Pilots and callsigns** checked against the squadrons and flights, with recount and clear.
- **Checks.** One report of ids, references, rosters, objective changes BMS would not read, links, air-defence spots,
  callsign usage and team settings, each with a **Fix** button, and **Fix all**.
- **Stats** per team and type.
- **Files.** The theater's campaign database files, one table each: `Stations+Ils.dat` (out-of-band frequencies in
  red, each ILS slot named by the runway end it serves), `RadioMap.dat`, `TePlanes.lst`, `TeUnits.lst`,
  `TeNavalUnits.lst`, `InvalidAcTypes.XML`, every `MissionData_*.xml` and `CampObjData.XML`. Unedited rows are
  written back unchanged; each file is backed up once before its first write, with **Restore BMS's original**.
- **Saving safely.**
  - **Save as** a copy is the default; **Overwrite** is a separate choice that always asks first and is refused when
    the file changed on disk since it was read.
  - BMS's own files — campaign starts, the TEs and trainings that ship with BMS, add-on missions — are recognised
    from the install itself and only ever saved as a copy (**This file is mine** marks a file of your own that was
    taken for BMS's).
  - The first time a theater's campaign folder is opened, BMS's files there are copied once into
    `BMS Companion Backup\Command\` in the BMS folder, with a README on restoring them by hand.
  - Every file is written the way Falcon BMS's own save writes it, then read back and verified before it replaces
    the old one; a file saved without edits is identical to the original.
  - Every edit can be undone and redone.

### Mission section on every device

- **Follows you between devices.** The Mission section's settings and choices (map style and layers, weather, Taxi,
  fuel plan, kneeboard view, target pictures, Files tab), the Planner's work on the flight (DataCard boxes, Briefing
  text, Performance, attack inputs, unsaved DTC edits) and where you were (tab, Planner page, open window) are kept
  on the PC and taken over by the PC window, the browser and Android, the last change winning. The page you were on
  is taken over when you switch to a device, never while you use it, and a box being typed in is never overwritten.
  The Dashboard keeps its own layout on each device.
- **Planning on the PC carries over.** The Planner's open flight and seat, the Upd Kneeboard plan and the Steps are
  kept on the PC, so a tablet or browser opened after planning on the PC continues the same flight.

### Mission weather

- **Weather type** is the default fill: Sunny, Fair, Poor and Inclement in their own colours. New fills: Cloud base,
  Cloud size, Towering cumulus, Shower and Fog altitude (Clouds is now **Cloud coverage**). The cloud circles are an
  optional overlay, off by default.
- **Vertical profile.** A strip under the map along the route from take-off to landing, 0-40,000 ft: the weather
  type, fog, cloud base, towering cumulus, precipitation, the ground and the planned altitude; a tap or drag sets a
  cursor ringed on the map. **Draw line** draws the profile along a line of your own.
- On short windows the fill choices take one line and the profile starts folded, so the map keeps most of the height.

### Kneeboards

- **Viewing first.** Mission → Kneeboards opens on **Kneeboards for this mission**: **In the cockpit** shows what BMS
  will show in 3D, read from the page files themselves, each half with who wrote it and whether it belongs to this
  mission or an earlier one; html_brief's pages and the EZBoards tables are views beside it. A tap opens a large
  viewer (zoom, swipe or arrow keys through the pages). Making the kneeboards follows below.
- **Kneeboards Dashboard card** showing the cockpit pages one at a time.
- **Route map in your map style.** Upd Kneeboard's route map follows the map's style, labels and layers (the
  Planner's Map page in WDP mode, the Mission map in EZBoards mode), including Satellite, Topographic and BMS chart.
- **Weather map page.** A new Upd Kneeboard page: the Mission weather map with your fill and overlays, its legend,
  and the take-off, target and landing figures.
- Upd Kneeboard's pages work from the flight open in the Planner, without Populate from Planner.

### Maps

- **Your own jet** is larger and white with a dark outline and a heading line on every map and style, so it is no
  longer confused with the route. **Jet size** Small, Medium or Large (Mission map chip, kneeboard menu, VR map board
  option).

### Fuel plan

- **Bingo, Joker and playtime** worked out from the route: burns per nautical mile (higher on low legs), the divert
  to the alternate, a VMC or IMC allowance and a reserve, worked back from the landing to give the minimum fuel at
  every steerpoint. Before a tanker the plan keeps enough to come home if the tanker is not there. Playtime over the
  target in minutes of afterburner and at 350 kt. In 3D the jet's fuel is held against the minimum where it is (on
  plan, Joker, Bingo, below minimum). On the Briefing page, as a Dashboard card and as a Noteboard block; every
  figure can be set.
- **Fill Bingo/Joker on the DataCard** when the Planner has the same flight open.

### PC program

- **Start with Windows** and **Start minimized** (Start-up and closing card, server page and Setup; both off by
  default). A shortcut set to start minimized, `start /min` and `--minimized` now open the window minimized on the
  taskbar, and a second start brings the running window to the front.

### Planner

- **Sharper text.** On the PC the Planner draws its text in Arial, WDP's own font, fully hinted and placed on whole
  pixels, so letters are crisp instead of soft; nothing moves on the pages. The browser gets the same pixel placing.

### Fixed

- The browser's Mission weather page froze on "Reading the mission's weather on the PC…" with a Map Model save, and
  the Files tab and Upd Kneeboard's preview caption could freeze it the same way (a compiler fault in the browser
  version, worked around).
- Tab characters in text files showed as boxes in the browser's Files tab.
- The Home page's header picture was missing since 1.4.0.
- The Planner's Map page read building damage four to a byte, so a destroyed radar building could show as working;
  each building is one byte in 4.38.
- After a reload of the browser or a restart of the app, a tablet went back to the briefing instead of the flight
  open on the PC.
- Kneeboard map pages could print with missing tiles when two were drawn at once.
- The kneeboard weather map's legend could cover the target.

## 1.4.1 (BMS 4.38) — October 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install**; existing settings are kept.

This release adds a Noteboard for the cockpit kneeboard and Upd Kneeboard in both mission modes, quick switching
between several Falcon BMS installs, runway lengths in the airfield Info box, Mission weather colour scales and a
Sun & Moon block, and asks before Open mission… clears lines and PPTs.

### Kneeboards

- **Upd Kneeboard in both modes.** Mission → Kneeboards has **Upd Kneeboard** and **Edit notes** in EZBoards mode as
  well as WDP mode. In EZBoards mode it becomes available once EZBoards has made its pages for the printed briefing
  (straight away when EZBoards is not set up). The halves EZBoards writes (page 1 on a stock setup) show as EZBoards'
  own pages and are never printed over; the default set adds a Noteboard, Target pictures, the route map and the
  departure chart on the next free pages, drawn from the printed briefing. The Planner's pages (DataCard, Coordination
  Card, its Briefing and Weather, target list, schedule, attack profile) are offered in WDP mode only, and each mode
  keeps its own page plan.
- **Noteboard.** A kneeboard page composed from blocks: free notes (a blank page when it is the only block), laser
  codes (TGP and LST from the callsign file, wingman and buddy codes typed), figures such as joker, bingo and push time,
  the comm ladder and the steerpoints. Blocks are added, ordered and removed in the Upd Kneeboard window beside the
  printed page; two Noteboards can share one page. The notes are kept on the PC per flight, shared by every device,
  and **Keep for the next mission** carries them on.
- **Notes VR board.** A VR kneeboard tab shows Noteboard 1, Noteboard 2 or both, updated as they are edited.

### Setup

- **Several Falcon BMS installs.** Every Falcon BMS version in the Windows registry is listed by itself, other folders
  can be added, and one tap switches the install in use, from the server page or any device's Setup page. A switch
  reads everything again from the new folder; unsaved Planner edits are dropped so nothing is saved into the other
  install, and notes are kept per install. The install in use is named in the Mission section's source line when more
  than one is listed. Older BMS versions are not specially supported.

### Airfields

- **Runway lengths in the Info box.** Each runway's length in feet and metres, with its width, under the coordinates
  on the airfield page and in the Mission map's airfield card. The figures are BMS's own runway outlines and match
  BMS's ground charts to within 3 ft.

### Mission weather

- **Colour scales.** Clouds, Precipitation, Pressure, Wind speed, Temperature and Visibility each fill the map with
  their own colour scale and a labelled scale bar. Cloud cover runs from a pale veil to dark slate; rain, showers and
  snow are told apart by colour and pattern; pressure and wind speed are colour fields with isobars and wind barbs
  over them. The legend explains the cloud symbols: the share of the circle filled is the sky covered (FEW, SCT, BKN,
  OVC), the number the cloud base in hundreds of feet, ▲ towering cumulus. **Smooth** blends the fills between cells.
- **Sun & Moon.** Sunrise, sunset, civil twilight, moonrise, moonset and the moon's phase for the mission's date at
  the take-off field, in local and Zulu time, with BMS's own printed sunrise and sunset beside them; one line of it on
  the Briefing's and Dashboard's Weather card. BMS draws the moon from the same date, so the phase shown is the
  one in the sim.

### Planner

- **Open mission… asks before it clears.** The first time it would clear lines, PPTs and Open 1/Open 2 steerpoints
  left from earlier missions, the Planner asks **Clear them** or **Keep them**; the answer becomes the default for
  every device and can be changed, or asked again, under Options → Settings…. With Keep, they also stay when a new
  mission is printed or the mission mode is switched.

### Fixed

- Upd Kneeboard's Target pictures page listed nothing in WDP mode until **Populate from Planner** had been pressed,
  and targets could only be added on the Briefing page. It now takes the flight open in the Planner and has its own
  **Add…**.
- The control tower was missing from the ground charts of Songwhan, Yonghung, Kilchu and Okpyongni highway strips and
  of Larissa, Andravida, Agrinio, Aktion, Istrana, Kalamata and Sigonella, among 26 fields; 27 towers added.
- Sangwon highway strip was shown as a second "Songwhan" (a comment in BMS's station file); Kilchu, Tanchon and
  Hyangsan are now listed as highway strips.
- The Planner's steps, guide and tooltips told the pilot to press FLY or COMMIT in BMS; the button that enters the
  cockpit is **TAKEOFF**.
- The 2A18 (D-30) howitzer was listed under SAM launchers in the target pictures' Add list.
- ILS frequencies were assigned to the wrong runway ends at many fields: Cheongju's single ILS showed on 06R instead
  of 24L, and Gimpo's and Incheon's four were each on another end. BMS groups a field's runway ends by runway number
  and swaps the two ends within each group; the airfield pages, the DataCard and the DTC's ILS now follow it (checked
  against BMS's own code and its theater documents, 226 runway/frequency pairs). Credit to **Havhingstor**, who found
  the rule by decompiling Mission Commander and documented it in a GitHub issue; this fix is built on that work.
- At 121 Balkans runway ends, some in the Falklands, and Skopje and Tanagra in Hellas, a runway end carried its
  opposite end's name (Aviano's 050° end was called 23) and its ATC pattern; each end now takes its own.
- Runway lengths came from an estimate that was often far short of BMS's runways (Souda 8,800 ft against 10,990,
  Hatzor 5,950 against 7,928; Hellas a median 1,700 ft short). Every runway now takes BMS's own length and width, so
  the Planner's Performance page (take-off and landing distance available), the airfield pages and the VR runway
  table are corrected.

## 1.4.0 (BMS 4.38) — October 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install**; existing settings are kept.

This release adds a Mission weather page, target pictures drawn from Falcon BMS's own 3-D models and a Files tab;
the maps zoom much further, gain a topographic style and draw each airfield's diagram; the Planner's DataCard handles
tankers, conformal tanks, bingo and joker.

### Mission

- **Mission weather.** The Weather tab opens on a new **Mission weather** page, on every device: the weather of the
  save BMS flies, drawn over the theater with the route and airfields. Under Map Model it shows the save's map and,
  with Maps Auto Update, the update maps through the flight on a time line marking take-off, target and landing.
  Layers: clouds, precipitation, visibility, temperature, wind at any of BMS's ten levels, and isobars; a tap gives a
  cell's full column. Probabilistic and Deterministic weather is shown as the type BMS applies to the whole theater,
  with the four types' tables. The Weather card's **MAP** button opens the page; the generator is the tab's second
  page, **Make weather**.
- **Target pictures.** A **Target pictures** card on the Briefing shows the flight's enemy targets, each threat system of
  the briefing with its radars and the other vehicles of its battalion, and spotted enemy ships, drawn by the PC from
  Falcon BMS's own 3-D models in two views (front right and rear left, from above, as a targeting pod sees them). Only
  what an enemy team holds is listed: never the take-off, landing or alternate field, nor anything of the flight's own
  or an allied side. The pictures are in black and white, like a targeting pod image. **Add** picks any vehicle, ship
  or building from a list by category; the red ✕ on each entry removes it, and **Reload** restores the mission's own
  list. Additions and removals are kept per mission on each device. Pictures are drawn on demand and kept in a 50 MB
  cache on the PC. Works in both mission modes.
- **Files tab.** Opens text files and logs, HTML pages, pictures and PDFs on the BMS PC from any device, read only,
  several at once as tabs. Programs and scripts are never served. It can be hidden under Setup → Mission pages.
- **Airfield card on the map.** A tap on an airfield on the Mission map — its symbol, its name, or anywhere on its
  diagram when zoomed in — opens a compact card at once: ICAO, runways with their lengths, bearing and range from the
  jet and the bullseye, the flight's steerpoints on the field, coordinates and elevation, and every frequency in divert
  order (tap to copy), with a small chart of the field (runways and pavement only) on a tablet or PC and **Airfield
  page ›** for the rest. It floats over the map on a tablet or PC and is a sheet on a phone; a tap elsewhere or ✕
  closes it.
- **DED highlighting.** The Dashboard's DED card draws highlighted fields in inverse video, as the cockpit does, and
  shows the Pilot Fault List below the DED while it lists a fault.
- **Approach frequency.** The Airbases card (Dashboard and Briefing) and the map's airfield card list the approach
  frequency with tower and ground.
- **Version number** in the PC window's title, on the server page, on the Setup page and in the browser tab.

### Planner

- **Conformal fuel tanks.** The Loadout window has a **CFT** switch for jets that can carry them: the tanks' 3,060 lb
  of fuel, their weight and drag count in the Performance page and in the DataCard's take-off and block fuel. A save's
  aircraft start with or without them as BMS loaded them, seat by seat.
- **Tankers on the DataCard.** The Tanker 1/Tanker 2 lists offer every tanker of your side, those on station during
  the flight first; a row's notes give each tanker's time on station. The Map page's tanker, AWACS and JSTARS cards
  have **Put on DataCard as Tanker 1 / Tanker 2 / AWACS / JSTARS**.
- **Bingo and Joker.** JOKER is worked out as BINGO + 500 lb, as the BMS User Manual defines it, unless typed. The
  route's bingo (the DataCard's Min Fuel at the turn for home) is shown in the BINGO box's tip; emptying the box uses
  it.
- **Upd Kneeboard pages.** Two new kinds: **Airport Schedule** (the DataCard's departures from your field) and **Route
  map, dark** (light inks on a dark map, for sun glare).
- **Target pictures on the kneeboard.** An Upd Kneeboard page kind with up to four of the mission's targets on a half
  page, two views each, as on the Briefing's Target pictures card; the targets are ticked per half (by default the
  next four of the card's list) and kept with the plan.
- **Briefing page text.** Situation, Intel, Mission Objective and Notes are all set at one size: a long line wraps onto
  the next lines instead of being shrunk, on screen and on the kneeboard page. Typing wraps as in a word processor:
  the word that no longer fits moves to the next line and the caret follows, deleting pulls text back up, and
  Backspace at the start of a line joins it to the line above.

### Maps

- **Deeper zoom.** Every theater map zooms down to about half a metre a pixel, enough to see the terrain round a
  runway. The first levels are built into the app; the deeper ones are drawn by the PC program from Falcon BMS's own
  files: the height map for Relief, Dark, Chart and Topographic, and BMS's photoreal textures, down to its
  high-resolution airbase imagery, for Satellite, laid where the sim lays its terrain, so an airfield's runways sit on
  the runways in the imagery (where BMS's imagery has them: Mount Pleasant's are painted out of the Falklands'
  textures).
  - **On demand, on every device.** On a phone, tablet or browser the PC program streams these levels to the device
    as the map is zoomed and panned, only for the part on screen, and the map sharpens as they arrive; nothing has to
    be downloaded or set up first, and nothing comes from the internet or is stored on the device.
  - **Without the PC.** With the PC off or out of reach, the map works as before on the levels built into the app
    (down to about 125 m a pixel; 250 m in the Falklands, twice the size), enlarged past them.
- **Topographic style.** A fifth map style: contour lines whose interval follows the zoom (labelled in feet),
  hillshade and water, from BMS's height map. Its first levels are in the app (about 13 MB for the five terrains).
- **Airfield diagrams.** Zoomed in, each airfield is drawn as its ground chart (asphalt, runways with their numbers,
  taxiways with their letters, shelters and buildings) in place of its symbol, on the Reference map, the Mission map
  and the Planner's Map page.

### Reference and Threats

- **Threat pictures.** Each air-defence and ship page under Reference → Threats shows the system and the vehicles of
  its battalion drawn from BMS's 3-D models, with the same views and targeting-pod look as the Briefing's card, in a
  card folded until opened.
- **North up on ground charts.** The Taxi page and an airfield's chart have an **N** button, lit while the chart is
  north up, that puts north at the top as on the map and undoes a two-finger turn.
- **Reference map.** The Topographic style, the deeper zoom and the airfield diagrams above; a place found by the
  search is centred and marked.

### Fixed

- Upd Kneeboard's **Target list** pages printed empty rows instead of the list.
- Upd Kneeboard could print the Coordination Card's left half without the card's printed form (title, headings and
  grid) when the form's picture had not finished loading; a page is now captured only once all of it has drawn.
- The DataCard's Tanker 1/Tanker 2 lists offered only "No tanker" for a flight later in the day than the save's
  planned tanker tracks.
- Tanker and AWACS tracks of the other side were drawn on the Mission map and the Planner's Map page and offered to
  the DataCard; only those of your side and its allies (the campaign's team table) are shown now.
- Weather read from a save (WDP mode's weather block, the DataCard's ATIS and weather list) gave a sunny day a
  5,000 ft cloud base; it is now the high layer BMS prints, and WDP mode's block has the contrail layer row.
- A suggestion in the Reference map's search could not be picked with the mouse. Suggestions can now be clicked or
  tapped, ↓/↑ move through them and Enter picks the highlighted one.
- Airfield elevations and the ground under a point (the attack pages' ELEV, the Map page's readout, the PC's map
  tiles) now include BMS's terrain levelling at airbases (`TerrainRelatedData/TLD_*.TPB`); Hellas fields such as
  Graf Ignatievo were up to 490 ft too low. Credit to **oakdesign**, who found the cause and documented BMS's
  terrain-levelling files in a GitHub issue; this fix is built on that work. Ground heights are now also read at the
  true position on BMS's terrain, which up to 1.3.9 was up to 880 ft away in a theater's north-east.

## 1.3.9 (BMS 4.38) — October 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install**; existing settings are kept.

This release reworks how the Planner's lines, threat rings and steerpoints reach the jet, adds towers, arresting
cables and free rotation to the ground charts, and replaces many Reference pictures with checked photographs.

### Lines, PPTs and steerpoints: from the Planner to the HSD

Falcon BMS keeps the HSD's four lines, the threat rings (PPTs), the precision targets and the Open 1/Open 2
steerpoints (STPT 81-99) in two places: the pilot's **callsign file** (`User\Config\<callsign>.ini`) and, in a
campaign, the save's **mission file** (`Data\Campaign\<save name>.ini`). In a campaign, the DTC window's **LOAD** reads
lines, PPTs and targets from the mission file; **SAVE** writes BMS's copy to both files; **FLY** writes BMS's copy to
the callsign file. In 1.3.8 the Planner wrote only the callsign file, so LOAD followed by SAVE replaced what had been
planned with the mission file's contents, and lines and threat rings disappeared from BMS and from the Planner.

How it works in 1.3.9:

- **Open mission… starts clean.** When Open mission… or Pick a flight plans another flight, every line, PPT and
  Open 1/Open 2 steerpoint is removed from the callsign file and the save's mission file. Kept: the route, precision
  and Recon targets (STPT 15-22), weapon targets, what the Planner already saved for that flight, and everything in a
  TE's or a training's own file. The setting **Start each opened mission with clean lines, PPTs and Open 1/2
  steerpoints** (Planner → Options → Settings) is on by default; turn it off to keep lines drawn in BMS from mission to
  mission.
- **The maps suggest; the pilot chooses.** After opening, the Mission map still draws the briefed threats and the
  tanker and AWACS tracks, and the Planner's Map page offers each as a one-tap **Add as PPT** or **Add as line**.
  Nothing is added to the DTC until the pilot adds it.
- **Save to DTC writes both files.** Lines, PPTs and target steerpoints go to the callsign file and the open save's
  mission file, so BMS's LOAD finds them.
- **Then in BMS:** open the DTC window, press **LOAD**, check the tabs, press **SAVE**, then FLY. FLY without LOAD
  writes BMS's earlier copy over the callsign file. In the cockpit, a line shows on the HSD while its LINE1-4 option
  is selected on the HSD control page.
- **Until the next Open mission…** everything stays as saved, including the pilot's own additions. A PRINT or a mode
  switch removes only items the Planner saved for other flights.

### Planner

- **Open 1 and Open 2 from the Map page.** **Add to Open bank…** on any point, airfield, threat or navaid places it in
  STPT 81-99 with a chosen slot and steerpoint type. An airfield goes in as Land with its name and elevation, ready as
  an alternate; the point appears on the DTC page's Open 1/Open 2 tab and is saved with Save to DTC.
- **Upd Kneeboard's Mission set** is three pages: Briefing and Weather, the DataCard, then the Coordination Card
  (pages 1-3 in WDP mode; the first three pages EZBoards does not use in EZBoards mode). An unchanged plan from an
  earlier version is laid again in the new order; a plan changed by hand is kept.

### Ground charts and airfields

- **Control towers** are drawn as their shape from above, from each tower's BMS 3D model, with a **TWR** label that
  never covers a spot number.
- **Arresting cables** are drawn across the runway where BMS places them and listed with their distance from each
  runway end, on the Taxi page and in the airfield page's runway cards. BMS does not identify the type of gear.
- **Turning the chart.** Two buttons turn the field to fill the screen or by 90°, and two fingers turn it freely on a
  touch screen; labels stay upright and the north arrow returns the chart to north up. Held upright, the chart opens
  turned to fill the page, and a carrier's deck always does (bow up or across).
- **Larger chart in portrait.** On a tablet or phone held upright the chart takes most of the page; the clearance and
  ramp spots sit in a panel below it that can be dragged up or folded away.
- **Nothing drawn over the chart.** The field's name, runways, cables and ramp details are a card under the chart.
- **Hide your own jet.** **My jet** on the Mission map and the Taxi page hides the ownship symbol; **Ownship box**
  hides the ownship figures beside the map.
- **Reference on wide screens.** Picking an airfield folds the list away so the airfield uses the full width; the back
  arrow brings the list back with its search intact. A frequency the field does not have reads "none".

### Reference

- **Photographs.** Many aircraft, helicopters, air defences and stores, including most that had no picture, show a
  higher-resolution photograph of the same type and air arm from Wikimedia Commons (public domain or Creative
  Commons), with a credit line under it; About → Credits lists every photograph with its author and licence.
- **Pictures match their own entry.** An entry shows the picture BMS links to it, one of the same type in the same air
  arm's markings, or none; it no longer borrows another nation's or variant's. The add-on theaters' own TacRef pictures
  are included.
- **Arsenal.** BMS's empty placeholder slots ("*free", "--Free Slot--") no longer appear. The search field stays at the
  top of every Reference list. A store's page shows its picture, Tactical reference and General info first, then
  **Carried by** as a folded tree of aircraft families. An aircraft's theater variant is chosen from a drop-down, and
  its stations wrap instead of running off the card.

### Fixed

- **Lines and PPTs disappeared after LOAD and SAVE in BMS's DTC window** in a campaign (see above).
- **The DataCard's Alt column** showed the ground elevation under each steerpoint instead of its planned altitude
  whenever the cartridge held the route; the Performance page's cruise altitude and fuel figures followed it.
- **Hellenic F-16s showed a Turkish F-16** in the Reference section, and several other entries showed another type's
  or nation's picture.

## 1.3.8 (BMS 4.38) — October 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install**; existing settings are kept.

This release adds **WDP for Falcon BMS 4.38.1**, a port of Falcas's Weapon Delivery Planner that runs on the PC,
Android and in the browser on BMS 4.38.1's own data, and a choice of source for the Mission section: **EZBoards mode**
(BMS's printed briefing) or **WDP mode** (the flight planned in the Planner). It also adds live MFDs, Dashboard pages,
a weather generator, carrier decks drawn from BMS's models, a Radio page with automatic taxi, and a Reference section.

---

### New: EZBoards mode and WDP mode

- **Mode switch.** **EZBoards | WDP** at the top of the Mission section and on Setup selects where the section's data
  comes from. The choice is kept on the PC and applies to every device and VR board; a line under the switch names
  the current source.
- **EZBoards mode** (the default). The Mission section shows the briefing BMS prints at **PRINT**, and EZBoards makes
  the cockpit kneeboards, as before. The Planner is locked in this mode.
- **WDP mode.** The Mission section shows the flight planned in the Planner — route, targets, loadout, package, tanker
  and AWACS tracks, radios, the saved cartridge, the attack and the save's weather — as taken by **Populate from
  Planner**. When BMS printed a briefing of the same flight, that briefing is used, so the flight reads the same in
  both modes.
- **Populate from Planner** runs only when pressed (Planner toolbar, Save to DTC menu, Kneeboards page, and the
  Mission pages before the first Populate). Unsaved Planner edits prompt to save first. The result is kept on the PC
  across restarts.
- **EZBoards and the HTML Briefing tool are paused in WDP mode**, since both write the cockpit pages the Planner
  writes. Their buttons are disabled with the reason; the EZBoards setting is kept for EZBoards mode.
- **Each new mission starts clean.** When a new mission begins (a PRINT of another flight, or another flight opened or
  populated in the Planner), lines, PPTs, targets and nav offsets the Planner saved for an earlier flight are removed
  from the cartridge and the TE's mission file, provided they are unchanged. A mode switch does the same, and restores
  BMS's own cockpit pages where the other mode's tool wrote them for an earlier flight. Values changed since by BMS or
  the pilot are kept. Load the DTC in BMS as usual afterwards.

### New: WDP for Falcon BMS 4.38.1 — Mission → Planner

A port of Falcas's **Weapon Delivery Planner** with every control in its original place, using BMS 4.38.1's
airports, radios, HARM codes, PPT types, aircraft, stores, pylons and racks. It is available in WDP mode on every
device and works through the PC, which holds the saves, the cartridge and the kneeboard pages.

Typical order: in BMS, save the DTC and the mission, then **PRINT**; in the Planner, **Open mission…**, plan, **Save
to DTC**; in BMS, **LOAD** and **SAVE** the DTC; then **Populate from Planner** and **Upd Kneeboard**, and **FLY**.

- **Open mission… and Pick a flight.** Campaign, TE and training saves of every installed theater, newest first, with
  search and a list of recent files. BMS's campaign starts are listed but never opened. Pick a flight shows the save's
  full ATO by team and package, then the seat. WDP's question "Did you save Precision STPT in the DTC for THIS
  flight?" decides whether steerpoints come from the save (No, the default) or from the cartridge (Yes).
- **Steps and Guide.** Steps lists the ten steps from BMS to the cockpit and marks the current one. The Guide covers
  every page, planning on a phone or in a browser, and multiplayer; it can be read without a PC link.
- **DataCard, Coordination Card and Briefing.** WDP's card filled from the save: airbases, flight plan with times and
  fuel, targets, support flights, comm card, Link 16, ATIS, Config rows, laser codes and bullseye. Situation, intel,
  ROE and emergency procedures come from the printed briefing of the same flight, or are worded from the save as BMS
  words them. Weather is read from the save's own weather file at the departure, target and landing fields;
  **Reload WX** reads any weather map. The card stays on the planned flight; other flights are planned with Pick a
  flight.
- **Map** (new page). The cartridge as the HSD will show it, unsaved edits included, beside what the mission provides
  and the cartridge does not yet hold (tracks, threats, fields). A tap adds an item to the DTC; **Move** and **Take
  out** edit placed items. Includes an **HSD preview** and WDP's MAP tab: lat/long grid, bullseye rings, airfields by
  side, a readout of position, ground height and magnetic variation, Measure, Auto PPT, Clear PPT, Clear Lines, Change
  Area and Save Map.
- **DTC.** All sixteen tabs, filled from the cartridge, with BMS 4.38.1's defaults and HARM codes. **From mission…**
  on nine tabs fills a tab from the mission: tracks as lines, support aircraft and spotted threats as PPTs, the flight
  plan, targets, TACAN, ILS, the comm plan, laser codes and HARM tables. Clear All lists what it would remove and asks
  first.
- **Attack: Pop-up, HADB and TOSS** in one tab, with a rail beside the page to switch between them. **TGT STPT**
  selects the target and, in VIP mode, **IP STPT** the IP (VRP needs no IP; HADB plans from a VRP only). **IP STPT at
  the VRP** places a steerpoint at the VRP and plans the attack as VIP from it. **Save to DTC** on an attack page also
  fills the DataCard's Delivery section once the cartridge is saved, so the card and the cartridge agree. The attack last changed
  is drawn the same way on every map (Planner Map page, kneeboard attack page, Mission map after Populate). Target
  elevation comes from BMS's height map, and every ELEV can be typed.
- **Performance.** Take-off, climb, cruise and refusal from WDP's engine tables for all five engines, with BMS's
  pylons and racks and the mission's weather. A new **Loadout** window with a grouped store list, search, Mirror and
  totals writes the DataCard's Config rows.
- **ATO Targets.** WDP's ATO Target List: every target of the side's flights, in sortable Units and Objectives lists
  with latitude and longitude.
- **Save to DTC.** One toolbar button for every page, showing the number of unsaved edits; WDP's own cartridge buttons
  remain on their pages. As in WDP, the cartridge is written directly, without a backup, and only the changed lines
  are touched. With a TE open, the TE's mission file is written as well, since BMS loads it over the cartridge.
- **Upd Kneeboard.** Writes BMS's cockpit kneeboard pages, keeping each file's format and the half not printed. The
  default set is the DataCard and Coordination Card on pages 1-2 in WDP mode (2-3 in EZBoards mode). Other pages:
  briefing and weather, target list, route map, attack profile, ground charts of the departure, arrival and alternate,
  or a picture file (`.jpg`, `.png`, `.bmp`, `.dds`). Each page shows which tool wrote it, and BMS's original can be
  restored.
- **Options.** Settings (BMS folder and theater, weather files, Planner folders, tooltips, auto-load of the last
  mission) and About WDP. Every control has a tooltip.
- **Files.** File buttons always work on the BMS PC: Windows' own dialog on the PC, a folder browser on other
  devices. Files use WDP's formats and are kept in `User\BMS Companion Planner` inside the BMS folder, laid out like
  WDP's program folder.
- **Touch and window sizes.** Pages scale to the window and never scroll. By finger, a text box is edited in a bar
  above the keyboard with − / +, Next and Done; other controls open large editors. With a mouse, every tab and toolbar
  button stays visible in windows from 1024 pixels wide.
- **Compared with WDP 3.7.24** (details in `docs/WDP-PORT.md`):
  - *The same as WDP:* pages and controls laid out as in WDP; the attack geometry, ballistics and performance tables
    give WDP's results, checked against WDP itself; latitude and longitude as WDP prints them, which match BMS's own
    ACMI recordings and AIPs to within 2 m.
  - *Corrected:* BMS 4.38 weather files (`.twx` version 8) could not be read; some training and TE missions did not
    load; precision steerpoints were lost or shifted on save, and a campaign save cleared BMS's route; ILS
    frequencies below 109.00 were altered; HARM codes were missing or wrong; IFF codes lost leading zeros; offset aim
    points on steerpoints 24-25 were never read back; a cartridge could carry VIP and VRP lines for one attack;
    the card's TGT in HUD ignored the check's result; TOSS VIP bearings had north and east swapped; pressure altitude
    had the wrong sign; HADB and TOSS heights assumed a sea-level target; the ATO Target List printed no
    coordinates; Korea TvT had none either.
  - *New in the Planner:* runs on the PC, Android and in a browser; BMS 4.38.1 data throughout; Open mission… and
    Pick a flight from any device; the Map page; From mission… on the DTC tabs; the Attack rail, IP STPT and IP STPT
    at the VRP; Save to DTC filling the DataCard; the Loadout window; Upd Kneeboard keeping each page's format, with
    pictures; Populate from Planner; Steps and the Guide; a TE's mission file written with the cartridge.
  - WDP's Threats and Munition pages are not included; the Reference section covers them.
- **Credit.** The Planner is a port of Falcas's Weapon Delivery Planner (WDP) to Falcon BMS 4.38.1; its pages, attack
  geometry, ballistics and performance planning are his work. He is credited on every Planner page, in About and in
  the Guide.

### New: one mission picture on every map

The Mission map, the VR map board and the Planner's Map page draw the same mission: route and steerpoints, tanker and
AWACS tracks, PPT rings, the mission's threats, departure, arrival and alternate fields, the bullseye and, in 3D, live
traffic.

- **Mission threats only.** The sites named in the printed briefing's threat analysis, placed from the save, plus the
  PPTs; in WDP mode without a printed briefing, spotted sites whose rings reach the route. Enemy sites the side has not
  spotted are never shown, including from the live feed.
- **Hostile SAM rings use one red on every map**; friendly SAMs stay blue.
- **Less clutter by default.** Only the flight's own airfields (**All airfields** shows the rest), and tanker and
  AWACS tracks without their transit legs. The Planner's Map page adds **All known SAMs** and **WDP's look**.
- **DTC lines** are drawn, with a **Lines** switch; a threat opens its Threat Guide page.
- **Route and tracks before 3D in EZBoards mode**, from BMS's mission file or the save when either matches the
  briefing.

### New: live MFDs

- **MFDs Dashboard card.** The actual MFD pictures from Falcon BMS in an F-16 bezel. The 20 buttons and the BRT and
  GAIN rockers press BMS's own keys (SYM and CON have no BMS command and are shown inactive). Side by side or stacked,
  with a full-page view.
- **Setup.** Requires **Export RTT Textures → Enable** on the Falcon BMS Launcher's main page. The display states what
  is missing; **Setup → Cockpit displays** has the guide. **Live picture** off keeps the buttons without reading the
  pictures.
- **Administrator rights.** When Falcon BMS runs as administrator and BMS Companion does not, Windows blocks the button
  presses. The card reports this and how to resolve it: run both with the same rights.
- There is no MFD VR board; in VR the cockpit's own displays are in view.

### New: Dashboard pages and a Weather card

- **Five Dashboard pages**, switched with numbered buttons, with default pages for the map, the MFDs and flight data.
  Customize Dashboard works per page; the 1.3.7 layout becomes page 1.
- **Weather card**: cloud, visibility, wind and temperature at take-off, target and landing.

### New: weather generator (Mission → Weather)

A port of Craig Andera's **WeatherGen** (MIT licence, credited on the About page): moving pressure systems, BMS's four
weather types placed by pressure, wind that follows the systems and veers with height, and cloud, visibility and
temperature that follow the fronts.

- **Preview and panels.** The map shows type, pressure or temperature, wind, cloud and visibility, with a forecast per
  cell or airfield. Presets, parameters, type weights, override regions and a time bar, in WeatherGen's order. Each
  theater keeps its own settings.
- **Save map** writes a new map (`BMSC <name>`) beside BMS's own; **Save series** also writes an update map for each
  time step, starting at the mission's clock. **Open** restores the settings a map was made from.
- **Use in BMS.** A map takes effect once selected under Weather → Map Model and saved in BMS (SAVE WTH, then save the
  TE or campaign), before PRINT. The Save panel lists the steps.
- **Every BMS theater** is supported. BMS's ready-made maps are never changed; update maps a series replaces are backed
  up first and can be restored.
- Three WeatherGen errors are corrected: wind aloft turning the long way round, random temperatures and wind aloft, and
  pressure colours below 28.5 inHg.

### New: carrier decks from BMS's models

Carrier decks are drawn from the 3D model BMS flies: outline, angled landing area, wires, catapults, deflectors, ski
jump, lifts, island and hull number, for nineteen ships. With ACMI recording on, the jet is shown at its position on
the deck on the Taxi page and the ground-chart VR boards, following the ship.

### New: parking spot types

Spots are drawn as on the theaters' parking charts: a ring for small-aircraft stands, a box for stands without a size
limit, the alert cell in red, and a roofed bay for shelters and hangars. The spot list and the clearance say the same.

### New: Reference section

- **One Reference entry** with **Airfields | Map | Threats | Arsenal** and the theater picker. Existing links still
  open the same pages.
- **Info** box under the ground chart on every airfield page, in every theater: latitude and longitude as BMS shows
  them, elevation, and the field's frequencies in divert order. Tap a value to copy it.

### New: Radio page and automatic taxi

Requires Falcon BMS debug mode and **Display Radio Subtitles** (SETUP → SIMULATION). Without them, nothing changes.

- **Radio page.** Every radio call of the session, grouped (ATC, AWACS, Tanker, My flight, Flights, Other), with sim
  time and search.
- **Automatic taxi.** The Taxi page and the Live taxi VR board follow Ground and Tower: the runway cleared to before
  departure, and the parking spot assigned after landing.
- **Delete old debug logs** (Setup, off by default) moves older BMS debug logs to the Recycle Bin, keeping a chosen
  number of recent sessions.

### New: Graphics setting (PC)

A **Graphics** card on the server page and in Setup selects **OpenGL** or **Software** rendering for PCs without a
Direct3D 12 driver (applies after a restart). **Go easy on this machine** reads the jet once a second instead of four
times.

### Improved

- **Parking numbers match BMS Ground** ("park 04") on the Taxi page, the VR ground charts and kneeboard charts;
  about one spot in five was numbered differently before. **Taxi in** uses the numbering Ground uses after landing.
- **Smooth zoom** on every map and chart: mouse wheel, + / − and double tap zoom smoothly about the pointer; touchpads
  zoom proportionally.
- **Faster maps on Android**, with smooth panning on 60 Hz and 120 Hz screens, including older devices.
- **On-screen keyboard** no longer resizes the app; a covered field is moved into view.
- **Briefing** marks the player's flight as YOU and the package lead as PRIMARY.
- **Checklists**: Previous / Next on each checklist; one Starting Engine procedure for the F-16 Block 40/42/50/52 with
  per-engine figures; a complete warning and caution light index with first actions and links to the procedures
  (F-16 and F-15C).
- **Android** keeps the screen on while the Mission section is open.
- **Setup** shows the mission mode, the MFD guide and the Graphics card.
- **Kneeboards page** states which tool writes the cockpit pages in each mode, and the order of steps.
- **Hostile contacts from the live feed are off by default**: the map, Dashboard, AWACS page and VR boards show only
  what the pilot is briefed or sees in the cockpit, until **Show hostile contacts (live)** is turned on in Setup.

### Fixed

- **Korea: tanker and AWACS tracks and friend/foe** were read from the wrong file. Saves, aircraft tables and names now
  come from BMS's theater definitions, which also adds the six Korea 2012 theaters and LKTO Papa.
- **Tanker and AWACS tracks** appeared only in 3D; they now appear once the briefing is printed.
- **Recon targets** (steerpoints 15-22 in a 4.38.1 cartridge) were drawn as part of the route, and the Taxi page could
  open on a recon target's field instead of steerpoint 1's.
- **AWACS and tanker PPTs** were drawn as small threat rings and PPTs showed codes; they are now markers, named from the
  theater's PPT table ("SA-3", "AWACS").
- **Traffic and Hostiles** map switches depended on each other; they are now independent (Traffic is **Friendlies**).
- **US carriers in Korea** were all identified as the Carl Vinson, with her radios and deck. In Israel, the Carl Vinson
  carried the Liaoning's radios; she is 10X, 270.2 again.
- **Briefing** treated the package lead's flight as the player's when the player was not leading.
- **Kneeboards on PRINT** occasionally did not run.
- **Taxi page** clearance and spot list were out of reach on a tablet held sideways; chart and cards now sit side by
  side whenever the page is wider than tall.
- **Browser version**: one mouse-wheel step zoomed the map fully in, and arrows, ticks and menu symbols showed as empty
  boxes.

---

## 1.3.7 (BMS 4.38) — September 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install** — everything you have set up carries over.

Two big new things — a **Taxi page** with a ground chart for every airfield in the sim, and a **Config** section that edits Falcon BMS's own settings files — plus a general tidy-up of where things live.

---

### New: Taxi — a ground chart for every airfield BMS flies

**What it is.** A new page in the Mission section, next to Map, and the same chart under Airfields for any field in any theater. It shows you the airfield from above: the runways, every taxiway with its letter, the hold short points, the pavement, the buildings, and every parking spot with the number BMS gives it. **1,840 charted airfields across all nineteen theaters**, drawn in the app itself — no Falcon BMS install needed on your phone or tablet.

**Where the charts come from.** They are not drawings, and they are not the pictures in BMS's docs folder. Every chart is generated from **Falcon BMS's own game files**: the airfield data the sim itself uses to taxi its AI aircraft, and — for the asphalt — the airfield's actual 3D model, read straight out of the game. So what you see is the field as the sim has it: the taxiways run where the sim drives, the aprons and dispersals are the real shapes with straight edges and square corners, and the parking numbers are the ones the tower gives you. They were checked field by field against the parking charts the theaters ship, which print a latitude and longitude for every spot.

**How to use it.**

1. Open **Mission → Taxi** (or **Airfields → any field → Ground chart → Open**).
2. If Falcon BMS is running, the page already knows where you are: it opens on your field and shows the spot you spawned on.
3. Press the **RWY** button for the runway in use. (In a mission it is usually chosen for you — the sim parks you on the half of the ramp nearest the active runway, so the spot you are sitting on tells the app which one it is.)
4. Pick your parking spot — tap it on the chart, or tap its number in the list.
5. Read the clearance: *"Taxi to runway 26 via B, A, H. Hold short runway 26."* The way is drawn on the chart in blue, with the turn at each junction and the distance of every leg written out beside it.
6. Landing instead? Press **Taxi in** and pick the spot you have been given; it draws the way in from the runway.

Press the same **RWY** button again to clear it and put the chart back to plain. Nothing is drawn until you ask for it, so looking a field up before a flight shows you the field, not somebody else's clearance.

**The rest of it.**

- **Day or night chart**, whichever suits the light you are flying in, remembered between launches.
- **Zoom** with the wheel, a pinch, or the buttons on the chart.
- **You can see which spots have a roof** — a hardened shelter or a hangar is drawn as a bay you taxi into nose-first, open ramp as a thin stand box. The clearance says which kind you are leaving from or heading to.
- **Taxiway letters sit where BMS puts its own signs**, on yellow boards like the real thing, and the spot numbers move aside and draw a line back to their spot rather than piling up on each other.
- **Works with nothing running.** Tap a spot, pick a runway, read the clearance — all of it works from an armchair with BMS closed.
- **And it is on your kneeboard in VR.** The same charts are two of the VR board kinds — see *In the headset* below.

### New: Carriers are charted too

Every deck in the sim — the Nimitz class and Enterprise, Kuznetsov and Liaoning, Hermes, the Invincibles and Ark Royal, Queen Elizabeth and Prince of Wales, Clemenceau, 25 de Mayo, Tarawa, Wasp and Ocean — **133 decks across the theaters, 51 distinct ships**.

Falcon BMS publishes nothing usable for a carrier: its deck points run a mile past the bow because the approach path is in the same list, and its "runways" are that approach path, a catapult, and sometimes a rectangle of no width at all. So a carrier is drawn from the **published dimensions of the real ship**: the flight deck outline with its angled-deck sponson, the landing area at its real angle, the catapults, the ski jump where the class has one, and the island on the starboard side. BMS supplies the one thing only it knows — where the ship is and which way it lies.

A carrier page is just the deck and the day/night switch. There is no ramp, no runway button and no taxi route on it, because a carrier steams into wind: the runway BMS names it and the numbers it gives its deck spots turn with the ship.

### New: Config — Falcon BMS's own settings, with three profiles

**What it is.** Falcon BMS keeps several hundred settings in a text file its own screens never show you. This page lists all of them, tells you what each one does, and writes only the ones you change.

**It is off until you ask for it:** **Setup → Mission pages → Show the Config section**. It then appears as a section of its own, on the PC, in the browser and on a tablet alike — so you can change a setting from the sofa for the flight about to start.

**How to use it.**

1. Turn it on in Setup, then open **Config**.
2. Press **Click to Back Up and Enable**. Your `Falcon BMS User.cfg` is copied into a `BackUp` folder beside it. That copy is taken **once and never replaced**, so there is always a way back to exactly what you had.
3. Three profiles are laid down at the same time. **Profile 1** is a copy of what you already had; **2** and **3** start empty, which in a config file means every setting at its Falcon BMS default.
4. Pick a file (**User**, or **VR** if you fly in a headset) and a profile, and change what you like. Switches for switches, a list for the settings that take named choices, a box for the rest.
5. **Search** by name or by what a setting does — the box never scrolls away, and the group you are looking at stays under it.
6. Press **⋯** to make a profile the one BMS reads, to copy one profile's settings into another, or to put a profile back to your original file.

**What it shows you.** The settings your file actually holds are listed **first and marked**; everything else is shown dim at its Falcon BMS default. Change one and it moves up into the first list — which is exactly what it does in the file, because a setting left at its default is not written at all. 219 settings, grouped (VR, graphics, terrain, cockpit and avionics, views, sound, multiplayer, campaign), each described in BMS's own words, read out of the stock config the version ships with — so the list is right for the version you have.

**What it never touches.** The lines your BMS launcher writes at the end of the file: they are shown, carried across untouched when you switch profiles, and anything new is written above them. Nothing outside `User/Config` is written at all, and no file is written over in place — the new one is written beside it and moved across, so a failed write can never leave you with half a config. If Windows will not let it write (Falcon BMS in Program Files, say), the page tells you so in a sentence you can act on.

There is a red warning on that page and it is meant: these are Falcon BMS's own settings, and a wrong one can stop BMS starting. That is what the backup is for.

### In the headset

The new ground charts are on your kneeboards too — two new board kinds you can put on any OpenKneeboard tab.

- **Live taxi board.** It draws the field you are **actually standing on**, briefed or not, with your jet on it and what is ahead of you up the page — the chart turns with you, the way you read the world through the canopy. **Its pages are zoom steps**, so the *next page* and *previous page* buttons you already have bound zoom the chart in and out: from the whole field down to a couple of stands either side. There is no mouse in VR, so a bound button is the only control there is. Airborne, the board says so and waits for you to land.
- **Ground chart board** (this replaces the old Airfield plates board). One page per runway end, drawn from the field's own data instead of the pictures in BMS's docs folder, with your own position marked on it. Flip pages with the same buttons. It is the chart to read before start-up or on the way in; the way to taxi is the Live taxi board's job. (The instrument charts board is untouched.)
- **Ground charts turn to fit the page.** A kneeboard is far taller than it is wide and most airfields are long and thin, so the field is turned to whatever angle fills the page — a runway lying east-west is drawn upright, at roughly twice the size. The north arrow says which way it ended up; heading-up and north-up are still there.
- **Both boards are dark by default** and have a **Configure** button on their row: day or night, and which way up.
- **Radio presets stand out**: a channel is boxed — C15 — beside its frequency instead of running together as one number.
- **The hostile picture reads at a glance**: BRAA off your own jet in red, the bullseye call in cyan, with bearing, range and altitude each in their own weight.
- **The weather is a table.** It used to read "Fair Fair Fair" with nothing to say which was which; now each figure sits under the part of the flight it belongs to.
- **Your airfields are on the briefing board**: departure, recovery and alternate, each with its TACAN, tower, ground and approach frequencies, and every runway with its true heading, length and ILS.
- **No live picture? The map says so in the middle of the page**, where you can read it in VR: press F in the cockpit to start ACMI recording, and the notice leaves the moment traffic arrives.

### Elsewhere

- **The Airfields page shows the chart** instead of offering it: the field is drawn on the page at the size it takes to recognise the place, and tapping it opens the full chart.
- **The app is 52 MB smaller.** The flat pictures of the ground, parking and end-of-runway charts from BMS's docs folder are gone — the app draws all three itself now, from the field's own data, at any zoom and with your position on it. **Instrument charts are untouched**: every approach, SID and STAR plate is still there.
- **Setup is its own section** beside Home, Mission and the rest, instead of a tab inside Mission. It is what you do once, before any mission — and a device that could not reach the PC used to have to open the very section that was empty because of it to find out why.
- **Demo mode is gone**, on the PC and in the app. Everything BMS Companion shows now comes from Falcon BMS, so no screen can quietly be showing a made-up mission and there is no setting to remember to turn off.
- **Kneeboards are generated when you press PRINT, by default.** It only runs the EZBoards folder you have configured, so with none set it does nothing.
- **The navigation rail reads better**: an instrument face for Cockpit instead of a gamepad, room between one section's label and the next section's icon, and on the PC the window's own buttons out of the list — full screen at the top, the server page at the foot.

### Fixed

- **Kneeboards on PRINT, from wherever you are.** The Kneeboards page told every reader that pressing PRINT in BMS generates them by itself. That is only true when the setting is on, it was off to begin with, and it could only be changed on the PC — so following those instructions from a tablet did nothing and said nothing. The page now says which it is and has the switch on it.
- **The live map flickered down one edge on a VR board** — a strip alternating between the map and the bare board several times a second, at some zoom steps only. The map now always covers the page, and the pan is held in place without fighting the jet it is following.
- **Map labels were a smudge on the Chart style.** Names and figures were drawn as white text with a dark blur behind them, which works on dark terrain and disappears into pale terrain. The map now knows when the ground under it is light and turns its labels dark with a white glow; every symbol's halo turns white with them, and the tanker's mint and the AWACS's lilac go deeper so they still read.
- **Airfield symbols could be hidden** behind a steerpoint ring or an aircraft parked on the field. They are drawn above everything else on the map now — only your own jet and whatever you have selected sit on top.
- **Other aircraft sat slightly off.** Everyone else's position comes from the ACMI feed, which uses a reference of its own, and your own comes from BMS directly — so every contact could be displaced by the same small amount. Invisible on a theater map, but enough to matter now that the app draws the ground. They are anchored to your own aircraft, which is exact.


## 1.3.5 (BMS 4.38) — September 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. Update from **About → Download**, then **Install** — everything you have set up carries over.

### Friend and foe, by alliance
- **Allies from other nations are friendly.** BMS reports an aircraft's country, not its side, so an American jet flying for Greece used to be drawn as an enemy. The app now reads who is allied with whom from the campaign itself — in every theater.
- **Neutrals are neither**: drawn as a square in their own colour, and no longer counted as threats in the Picture, the Dashboard, VR boards or the AWACS page.
- **Your wingmen stand out** in lime green: you in amber, your flight in lime, the rest of your side in blue.

### The map
- **Airfields look like airfields** — a ring with the field's runways drawn across it at their real headings. Your home base is solid, your alternate an open ring, every other field small and faint. They are drawn above everything else on the map, so a steerpoint or an aircraft on the field no longer hides them.
- **Readable on every map style.** The live map on a VR board was drawn in the board's muted paper colours and sank into the terrain. Symbols and labels now take their colours from the ground they are on: light on the relief, satellite and dark styles, and dark with a white outline on the chart, where white labels with a dark blur behind them were unreadable. The rest of the board keeps its paper look.

### Fixed
- **Tanker and AWACS showed as a circle instead of their planned track** in campaign packs such as Hellas WCP, which borrow their aircraft from another theater. The app now finds them there.
- **Tankers and AWACS from other times of day could appear** as if they were on station during your mission.

## 1.3.4 (BMS 4.38) — September 2026

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. iPhone, iPad and any other browser need nothing installed — they open the PC's address. Installing over 1.3.3 keeps everything you have set up.

### The map knows where the threats and the tankers are

- **Air defences, with the reach of each system drawn round them.** The systems your briefing names are matched against the app's own threat reference, so an SA-6 draws its 13 nm and a Shilka its mile and a half. Hostile red, your own side blue, one marker per site rather than one per launcher. Tap one for its range, BRAA and bullseye. What the campaign has not briefed you on stays off the map.
- **The tanker and AWACS tracks the campaign actually planned.** BMS publishes no flight plan for anyone else's aircraft, so BMS Companion reads the mission it is flying and draws the leg the tanker holds on as a twelve-mile corridor, with the transit thin behind it. Only the ones airborne while you are; several if there are several; the one assigned to your flight drawn boldly and labelled with its TACAN ("Texaco1 · TCN 92Y"). The file is only read, and only believed when it also contains your own flight plan.
- **One switch for all of it.** **SAMs** covers the briefed sites and your own DTC threat rings together.

### The Mission section, tidied

- **Six pages instead of nine, and nothing lost.** The **Flight** page is gone — ownship, RWR, DED and the picture were each already a Dashboard card, so it was a second copy of a screen you had arranged yourself. The cards stay, and the new **In flight** layout lays them out the way that page did, in one tap.
- **One Kneeboards page** for everything you print or pin in the headset: the BMS kneeboards, the VR boards and the HTML Briefing pages, which used to be a page, a page and a card on Briefing. It opens by saying what to do in BMS — print the briefing, save the DTC — states whether this mission's kneeboards exist and whether they were made automatically, and keeps **Generate now** underneath as the fallback it is. HTML Briefing starts folded away and stays however you leave it.
- **The AWACS page is off until you ask for it**, in Setup → Mission pages.
- **Your Dashboard is untouched**: every card, every layout, exactly as you left it — with a **Customize Dashboard** button across the top of it now, because the small "Edit" in the corner was read by nobody and that page is the one thing in the app you build yourself.

### Updating from inside the app

- **You decide when it installs.** **Download** fetches the new version and stops there, saying so; the button then reads **Install**, and only that closes BMS Companion and hands the file to Windows. Nothing installs itself while you are in the middle of a mission.
- **A download that is already on the disk is used.** It says which version is waiting, and the installer is deleted once the new version runs.
- **Fixed: the installer used to close itself.** The MSI closes any running copy first — by process tree, which included the installer itself when it had been started from inside the app. It closes the app alone now.
- **Fixed: an interrupted update downloaded everything again.** The MSI was clearing the update folder mid-install, which is where the file it was installing from sat.

### What this PC needs, checked for you

The first run of a new version says whether the optional runtimes are there — **.NET 8** for EZBoards, **WebView2** and **OpenKneeboard** for the VR boards — and each missing one has a button to its maker's own page. Nothing is installed on your behalf.

### Fixed

- **"Generate kneeboards" said it had failed when it had worked** — a run was judged by a line the stock `EZBOARDS.BAT` prints, so anyone who had rewritten that file got an error every time while their boards were written perfectly well. The exit code decides now.
- **Browsing for the EZBoards folder threw an exception.** The dialog no longer goes anywhere near the Windows shell.
- **Planned tracks sat a quarter of a mile out.** A campaign waypoint is a grid *cell* and the aircraft flies to the middle of it; the corner was being used. Measured against 381 known airfields, the error is now zero.

### Every build from here on

Installable straight from **About → check for updates**, and **keeps what you have set up**: Dashboard cards and layouts, favourites, VR boards, folded sections and the BMS, EZBoards, HTML Briefing and screenshot folders all carry across.

## 1.3.3 (BMS 4.38) — September 2026

Everything since 1.3.1. The headline is **VR kneeboards**: BMS Companion now serves numbered boards that OpenKneeboard shows on your knee in the cockpit, with your own controller buttons turning the pages. Alongside that: **instrument charts** for Korea and the Falklands, the **kneeboard exported by UOAF's HTML Briefing tool** shown inside the app and in VR, **updating from inside the app**, **ACMI clean-up**, and a long list of fixes — the Android 9/10 crash, the folder picker that closed the PC app, and every installer problem reported since 1.3.

**Files:** `BMS-Companion-PC.msi` (or the portable `.zip`) for the PC that runs Falcon BMS, `BMS-Companion.apk` for Android. iPhone, iPad and any other browser need nothing installed — they open the PC's address. The APK and the PC package are larger this time: the instrument charts are bundled so they work with no connection and no BMS installed.

---

### New: VR kneeboards through OpenKneeboard

A **board** is one page of BMS Companion served at its own address — `http://<your-pc>:47474/kneeboard/1`, `/kneeboard/2` and so on — showing exactly one thing: the live map, the briefing, the flight plan, the comm ladder, your airfield plates, the hostile picture. You add each address to [OpenKneeboard](https://openkneeboard.com) as a *Web Dashboard* tab, and OpenKneeboard puts it on your knee in the headset.

**OpenKneeboard is required for the in-cockpit part, and it is free.** It also works **outside VR** — it can draw the same kneeboard into the flat 2D window — so this is worth setting up even if you do not fly in a headset.

**How to set it up**

1. On the BMS PC, open BMS Companion → **Mission → VR boards**.
2. **Add a board** for each thing you want on your knee, and choose what it shows from the drop-down. Each row hands you its address; **Copy address** puts it on the clipboard, **Preview** opens it in a window shaped like the board so you can see it before the headset goes on.
3. In OpenKneeboard: **Settings → Tabs → Add a tab → Web Dashboard**, paste the address, and give the tab a name. The name is filled in for you — the page arrives titled `BMS KB 1 (Live map)`, `BMS KB 4 (Briefing)` and so on, so a stack of tabs is readable at a glance.
4. One tab per board. Repeat for each row.
5. In OpenKneeboard: **Settings → Input → your controller → Bindings**, and bind **Next page**, **Previous page**, **Next tab** and **Previous tab**. **Toggle visibility** and **Recentre** are worth having too.

**Why there are no buttons on a board.** OpenKneeboard supports graphics tablets and nothing else in game — its own documentation says "Mice are not supported in-game" — so a board covered in controls would be a board you cannot use. Everything a finger would have done is decided beforehand on the PC, and the only interaction in the cockpit is your own **next page / previous page** binding. BMS Companion publishes each board's sheets to OpenKneeboard as pages, so that binding walks through them with nothing to aim at.

- **The pages come round again.** OpenKneeboard stops at the last page it was handed; turn past the last sheet on a BMS Companion board and the first one comes back, in either direction, for as long as you keep pressing.
- **On a map board, next page is the zoom.** A map is one sheet, so the page binding steps through five zooms instead — the whole theater down to close enough to read a taxiway, and round again.
- **A small panel names what you turned to** for a couple of seconds after every press — the chart, the section, or the zoom step ("Zoom · Wide") — then fades. In a headset it is the only confirmation that the button did what you meant.
- **What a board can show:** live map (with its own style, zoom, layers and towns), briefing, flight plan, comms ladder, tankers & AWACS, mission threats, HARM/ALIC codes, airfield plates, instrument charts, hostile picture, and the HTML Briefing kneeboard.
- **They follow the mission.** The chart boards show the field *this* mission takes off from, the threat board has a page for each system the briefing names, the briefing board is this briefing. Print a new briefing and the boards fill themselves in; **Rebuild pages** forces it.
- **Set once, for every board:** day or night ink, and the print size (Small / Normal / Large / Very large). A board is drawn at its full resolution whichever you pick.

**How the boards read.** The page is set like a kneeboard, not like a web page: the sheet's name is large in the board's accent ink, section headings carry a bar of that ink, and the figures you reach for — TACAN channel, UHF, VHF, bullseye — sit in raised boxes, found by shape rather than by reading. Tables are ruled, with every other row shaded. Every page keeps a margin from the tablet's frame, and the page counter is a faint number in the corner instead of a strip taken off the board.

### New: the kneeboard from UOAF's HTML Briefing tool, in the app and in VR

UOAF's **HTML Briefing** tool is a separate download (BMS Companion looks for it in `Tools\html_brief_win`). You run it yourself and press its own export button, and it writes a kneeboard as PDF (or PNG) pages. BMS Companion does not replace it and does not automate it — **it reads what that tool last exported and shows those pages**:

- **Mission → Briefing → HTML Briefing generated kneeboard**: the exported pages as cards; tap one to open it in the chart viewer, with zoom, arrows, swipe and Esc.
- **As a VR board**: choose *HTML Briefing kneeboards* for any board and its pages are one OpenKneeboard tab away, turned with your page binding.
- **Run HTML Briefing** on that same card starts the tool on the BMS PC — a shortcut, nothing more, because the tool has no headless export. You still press export in its window.
- The card says when BMS has printed a newer briefing than the export, so you are never reading last flight's pages by accident.
- **If you do not use that tool, ignore the card.** Nothing else depends on it.

**Setup:** BMS Companion finds the tool in your BMS install automatically. If you keep it somewhere else, set **Settings → Falcon BMS settings → HTML Briefing folder**. Nothing in that folder is ever written or changed.

### New: instrument charts (Korea and the Falklands)

The approach, departure and arrival plates those theaters ship as PDFs are now in the app, beside the BMS ground plates: **Instrument charts** on any airfield page, and an **Instrument charts** VR board that follows your departure field.

- **244 charts, 988 pages**, rendered at 150 dpi so they stay sharp when you zoom.
- **Every chart is named for what it is** — `09L · ILS or LOC/DME`, `09L · RNAV (GPS)`, `DRAGGIN departure` — with the runway first, so one runway's charts sit together.
- **145 blank pages are dropped, and 176 sideways pages are turned upright** for you, decided from the printed table itself rather than guessed.
- **The arrows carry on into the next chart, and round**: an airfield's eight approach plates read straight through without closing anything.
- **Only Korea and the Falklands ship instrument charts.** Other theaters have none — that is BMS, not the app — and their airfield pages show the BMS ground and parking plates as before.
- **This is why the downloads are bigger.** The charts are bundled rather than fetched, so they work on a tablet with no network and on a PC with no BMS installed.

### New: updating from inside the app

**About** (at the bottom of the Home screen) checks for a newer version on Android, on the PC and in the browser.

- **What's new** shows the release notes of *every* version between yours and the newest.
- **Download and install** shows how much has arrived of how much, the transfer rate and the time left (`131 MB of 277 MB · 6.4 MB/s · 2 min 8 s left`). The Windows app hands the installer to Windows; the Android app hands the APK to Android, which asks once for permission to install apps.
- **Nothing is installed without being checked** against the checksum the release publishes; a download that does not match is thrown away.
- **An interrupted download is not a wasted one** — the part already fetched is kept and verified on the next attempt.

### New: clearing ACMI recordings

Flying with the AWACS picture on means BMS is recording, and `User\Acmi` grows by a file a flight. **Settings → Falcon BMS settings** now shows how many recordings there are and how much room they take, with **Clear (to Recycle Bin)** beside it — to the Recycle Bin, so a tape you wanted back is a right-click away. BMS's own `.vhs` training tapes are never touched.

### New: the kneeboard layout, and the board as an object

Open the browser version at `/kneeboard` and the page is laid out for a kneeboard: the content gets the whole board, a small **☰** opens the sections, the page's own options sit behind **⋯**, and both fade when the mouse stops.

- **Printed, not displayed**: warm paper, black ink, hairline rules, serif headings, and one muted family of inks so nothing on the board is brighter than anything else in a lit cockpit.
- **A day/night button**, remembered between flights.
- **☰ → Print size** and **☰ → Board shape** (5:8 kneeboard, 3:4, tall, square, landscape). OpenKneeboard reshapes the tab to the shape the page asks for.
- **A keyboard on the page** when you tap a search field, so you can search with the mouse while wearing a helmet.
- The **Dashboard** on a board is laid out for the board: the cards take the lines they need and the map takes all the rest.

### New: smaller things

- **A-Z strip** down the side of the Airfields and Encyclopedia lists: tap or drag it to jump.
- **About**: what BMS Companion is, the version you are running, the repository, the releases page — and **Credits** naming Benchmark Sims and the Falcon BMS team, EZBoards, OpenKneeboard and Tacview.
- **Chart viewer**: big page buttons, arrow keys and page up/down on a PC, swipe on a tablet (only while the page is fitted, so panning a zoomed plate never turns it), a turn button for a sideways page, **+ / − / fit** buttons, and **Esc** to close. The wheel now zooms in small glided steps.
- **The Windows installer** has its own banner and welcome artwork.

---

### Fixed

**Crashes**

- **Android 9 and 10 crashed** opening Mission or an airfield (`NoSuchMethodError … LinkedHashSet.reversed()`). The app is built against Android 15, where Java 21's sequenced collections exist; Kotlin bound a method older Android does not have. The call is gone, and every release APK is now scanned for this class of mistake before it ships. Thanks to the pilot who sent the crash log.
- **The PC app closed when you pressed Browse** for the EZBoards folder — and for the BMS and screenshots folders. Windows' folder chooser was walking the shell for icons and the "This PC" list, which fails on plenty of ordinary machines (OneDrive, mapped or removable drives). It no longer goes near the shell, it opens in a folder you already have set, and if it fails anyway it fails quietly — every one of those folders can also be typed into Settings. Thanks to the two pilots who reported it.
- **"You cannot access the NavBackStackEntry's ViewModels…"** while clicking through Home and the sections. Home is now reached with a single navigation and sections switch without a cross-fade, which is where that error came through.

**Installing and updating**

- **"You do not have sufficient privileges to complete this installation for all users of the machine."** The installer was built to install into your own profile and then told Windows to register it for the whole machine — a contradiction Windows answers by refusing, and elevating does not help. It is built for the machine throughout now: **double-clicking raises the ordinary Windows consent prompt by itself**, and it installs into Program Files like any other program.
- **"Another version of this product is already installed."** Every build of one version carried the same product code; each installer now carries its own.
- **The same version installed twice**, leaving two entries in Installed apps. The installer now replaces whatever is there, same version or not, and the old copy is closed and removed before the new one lands.
- **An update wiped what you had set up.** An earlier build cleared `%APPDATA%\BMS Companion` while installing. It now clears only what belongs to the copy it is replacing — and this version also sweeps up after older ones on its first run (cached installers, stale lock files, the pre-1.3 bridge's own folders). **Your Dashboard layouts, VR boards, and BMS, EZBoards, HTML Briefing and screenshot folders survive this and every future update.**
- **One desktop shortcut, not one per install.**
- **The browser version would not update.** Every build of one version tagged its files the same way, so a browser went on running the old app however often you reloaded. The tag now follows the files themselves, and the first run of a new version throws away what an older one cached (your settings stay).
- **The address your devices use stays put.** Right after an update the copy being replaced can still be holding the network port for a few seconds; BMS Companion now waits for its own port and says so, instead of failing and inviting you to change it — which would have broken every address you had written down, every OpenKneeboard tab and every bookmark.

**VR boards**

- **Next page did nothing.** Three separate faults: the page API was asked for before the experimental feature that provides it was enabled; page identifiers were generated with a call that does not exist on a plain-HTTP LAN address; and a board published a placeholder count before the PC had said what it was. All fixed and tested against OpenKneeboard 1.12.10 — paging, wrap-around and the map zoom all work with a bound controller button.
- **A board lost its pages when it published twice** (a count that grew as the mission arrived, or a kind changed on the PC): OpenKneeboard answers a second "enable this feature" with an error. It is asked for once per page now, and a publish that fails is retried rather than given up on for the flight.
- **Page counts were wrong** — a briefing with three sections still offered twelve pages, and the counter walked off the end ("9 / 5") into blank sheets. Boards publish the number of sheets they actually have.
- **Boards were mostly empty.** The briefing put each section on a page of its own, and tables broke after a fixed number of rows whatever the size of the page. Every board of print now measures what it is holding and breaks where the sheet runs out: the briefing is one or two pages instead of six, the ALIC table is one sheet, and the flight plan and comm ladder fill the page they are on.
- **The map is all map.** Panning towards the edge of the theater used to slide the map off the page and leave a band of bare board; and the strip along the foot that carried the page title is gone.
- **Every board asked you to press PRINT** over a briefing you had already printed: nothing was polled unless a screen asked for it, and the boards never asked.
- **The corners of a board were filled, not empty**, so the rounded tablet sat in a square of page colour.

**Everywhere else**

- **A search box you could not click into** after closing a chart or the bullseye page.
- **Search bars were different heights** from one section to the next.
- **The section rail is centred**, instead of starting in the very corner of the screen.
- **Towns appeared twice on the map** where a city is several campaign objectives of the same name.
- **Something to send when it goes wrong**: failures now go to `error.log` next to the settings, with **Open the error log** under Falcon BMS settings.

---

### Upgrading

Install over what you have — the installer closes the running copy, removes the old version and keeps your settings. On Android, install the new APK over the old one. Browsers pick the new version up on the next load.

If you added OpenKneeboard tabs before this version, they keep the names you gave them; rename them in OpenKneeboard, or remove and add them again to get the new `BMS KB n (…)` names.

## 1.3.1 (BMS 4.38) — September 2026

Fixes and a much smaller memory footprint, on top of 1.3.

### Fixes
- **"Use this PC as a client" on the server page did nothing but show an error.** It now switches to the full app and opens Mission → Setup with **On another PC** selected, ready for **Find BMS PC**.
- **"Allow through Windows Firewall" did nothing.** The rules are now added properly (one administrator prompt), the button reports progress and the result, and the checklist turns green. If Windows refuses, the button says so and names the ports to open by hand (TCP 47474, UDP 47475).
- **Towns appearing twice on the map**: a city is often several campaign objectives with the same name, which put the same label on the map two or three times. Objectives of one name closer than 25 nm are now one town. Same names further apart are kept: they are different towns (Greece really does have several Pyrgos).

### Less memory
- **PC**: about **270 MB on the server page and 340–380 MB in the full app**, where 1.3 used 450 MB and more the longer you browsed. The Java heap is capped and hands memory back to Windows, the image cache is a quarter of its old size, the map keeps only the tiles it needs, and screenshot previews and the browser's gzip cache are bounded.
- **Android**: the image cache is now sized from the memory the device gives the app (at most 40 MB instead of a fixed 96 MB), the map keeps fewer tiles, and cached images are released when Android asks for memory back.
- **Old tablets and phones**: on devices with little memory the maps load **half-size tiles** automatically: slightly softer, about a third less memory in total (measured 289 MB → 215 MB on a test tablet).
- **Browser**: the same smaller caches.

## 1.3 (BMS 4.38) — September 2026

The biggest update so far. **BMS Companion for Windows** is now one program that reads Falcon BMS, serves all your devices and is the full app itself. **iPhone, iPad and any browser** get the whole app running in the browser. New in every version: a **customizable Dashboard**, an **AWACS/GCI page** for a human controller, **maps in four styles** with sharp zoom levels, **country borders, provinces and towns**, a **mission towns view** that highlights the target town, a **Tankers & support** board with TACAN, frequencies and channels, and **Media** for your BMS screenshots. The separate `BMSCompanionBridge.exe` is gone.

### Which files do I download?

| Your setup | BMS PC | Other device |
|---|---|---|
| One PC only (second monitor) | `BMS-Companion-PC.msi` | — |
| PC + Android phone/tablet | `BMS-Companion-PC.msi` | `BMS-Companion.apk` |
| PC + iPhone/iPad | `BMS-Companion-PC.msi` | nothing: scan the QR code on the PC (iOS 18.2+) |
| PC + any web browser (Mac, Linux, Chromebook…) | `BMS-Companion-PC.msi` | nothing: open the address shown on the PC |
| 2 PCs (BMS PC + laptop with the full app) | `BMS-Companion-PC.msi` | `BMS-Companion-PC.msi` (use **On another PC**) |
| Reference only, no PC | — | `BMS-Companion.apk` |

`BMS-Companion-PC.zip` is the same Windows program as the MSI, portable (unzip and run `BMS Companion.exe`). Pick one of the two.

### New: BMS Companion for Windows (replaces the bridge)
- **The whole app on Windows**, with the same screens and features as the Android app, in a resizable window that switches to tablet layouts when wide.
- **Reads Falcon BMS itself**: shared memory, the printed briefing, the DTC, BMS's Tacview real-time stream, EZBoards and screenshots. It **replaces `BMSCompanionBridge.exe`**: same port (47474), same settings, same API, so Android devices still on 1.2 keep working.
- **One window, two faces**, remembered between runs:
  - **Server page** (first start): one light page for a PC that serves your devices. Status tiles (Falcon BMS, AWACS feed, briefing, connected devices); **Connect your devices** with the browser address and a **QR code**, plus Android and laptop instructions, the browser access switch and a firewall button; the **setup checklist** with live ✓/✕ checks and a fix button per step (BMS found, firewall, briefing export settings, DTC, AWACS feed configuration, EZBoards and .NET 8); Falcon BMS settings; recent activity; start-up options. The full app isn't loaded here, so memory use stays low.
  - **Full app**: every section. A big **Open the full app** button on the server page; a **Server** button in the app (bottom of the navigation rail and in the Mission header) switches back.
- **Client mode** for a laptop or second PC: the full app (not a web page) with the live mission from the BMS PC (**On another PC** in Mission → Setup, or **Use this PC as a client** on the server page). A client also passes the data on to browsers near it.
- **Borderless full screen** with **F11** or the full-screen button: fills the monitor the window is on and keeps your place; **F11** or **Esc** to leave. Made for a second screen next to the sim.
- **Only one copy runs**: starting it again brings the running window forward, also from the tray.
- **Tray icon**: Open, Server page, Full app, Browser access on/off, Exit. Close to tray keeps serving devices; **start with Windows** (in the tray) is optional.
- **Falcon BMS settings in the app**: BMS, EZBoards and screenshot folders, generate EZBoards automatically on PRINT, Tacview stream on/off with host, port and password, demo mode, network port, **Edit Falcon BMS User.cfg**, open the screenshot folder.
- **Firewall rules in one administrator prompt**, limited to the local subnet (TCP 47474 and UDP 47475; old bridge rules are replaced).
- PC extras: mouse-wheel zoom on maps and charts, keep window on top (pin), UI zoom with **Ctrl + / Ctrl − / Ctrl 0**, dark title bar, remembered window size and position.
- One installer with its own Java runtime and the browser version inside. BMS Companion itself needs no .NET (EZBoards still needs the .NET 8 runtime).

### New: browser version (iPhone, iPad, any browser)
- Open the address shown on the PC, or scan its QR code, and **the whole app runs in the browser itself** (compiled to WebAssembly). Scrolling, zooming, typing and the phone keyboard are local and smooth: it is not a video stream of the PC.
- Every section: Mission (Dashboard, Map, AWACS, Flight, Briefing, Comms, Boards), Media and the full offline reference with the airport charts.
- **Share → Add to Home Screen** on iPhone/iPad (or Android Chrome) gives a full-screen app icon. `?route=mission` in the address opens the Mission section directly.
- Each browser keeps its own settings (dashboard layout, map layers, favorites, theater).
- Media in the browser: **Download to this device** and **Share** (the system share sheet).
- Served by BMS Companion for Windows on the same port as everything else. Needs Safari / iOS 18.2 or newer, or a current Chrome, Edge or Firefox.

### New: Mission → Dashboard
- Build your own page from cards: **live map, ownship, RWR, DED, AWACS picture, fuel** (endurance, time to bingo, fuel to get home), **time & TOT** countdowns, **bullseye**, **threat rings**, **steerpoints**, **mission**, **airbases**, **comm ladder**, **radio presets**, **tankers & support**, **kneeboards**.
- **Edit** to add, move, resize (S / M / L) and remove cards, or start from a preset: **Pilot**, **Cockpit**, **Navigator**, **Pre-flight**.
- Small cards stack beside a wide map. Phones and wide screens keep separate layouts.

### New: Mission → AWACS (for a human AWACS / GCI)
- The whole air picture with smooth motion, trails, **speed vectors** that show where each aircraft will be in **1, 2 or 3 minutes**, hostile group circles, radar-lock lines and labelled bullseye rings.
- **Picture**: a ready-to-read picture call, hostile groups, friendlies with altitude, speed and fuel.
- **Contact**: details with bullseye and BRAA calls for anything you tap.
- **Control**: pick the flight you control to get its threats with BRAA, aspect, closure and time to merge, BRAA and intercept **vector** calls, the nearest field and the fuel to reach it.
- **Measure** A→B between contacts or map points: bearing/range, closure, intercept heading, time and fuel.
- **Calc**: time and fuel for a distance, bullseye → BRAA converter, time to merge.
- **Layers**: filters, altitude band, vector length, group radius, commit range.
- **Alerts** for merges, commit range, radar spikes, missiles and low fuel.
- Other aircraft now carry indicated airspeed, Mach, fuel and radar locks when BMS sends them, and ejected crews show as crews.

### New: maps
Every map (Mission map, Dashboard map, AWACS, Airfields) has a new **Map ▾** menu and **+ / −** zoom buttons (besides pinch, double-tap and the mouse wheel; the buttons make zooming easy in browsers).
- **Four map styles**, all lined up exactly with each other and with the campaign grid, so switching never moves anything:
  - **Relief**: shaded terrain rendered from the BMS heightmap (land below sea level such as the Jordan valley stays land; only real water is blue);
  - **Satellite**: the sim's own photoreal ground texture;
  - **Dark**: muted land and sea, easiest to read under a busy AWACS picture;
  - **Chart**: light and paper-like, like an aviation chart.
- **Sharp when zoomed in**: an overview first, then 512 px tiles as you zoom, up to 8192 px across a theater (was one 1024 px image). Included in every download, nothing extra to install.
- **Landmarks**, each switchable:
  - **Country borders** as a clear line with a dark casing, disputed lines dashed, and large faint country names;
  - **Provinces and governorates** as faint dashed lines with small italic names;
  - **Towns** as a faint, see-through area with a dashed circle and the name. **Towns** options: **Mission** (default), **Cities**, **Cities and towns**, **All places**, **Off**. Smaller places appear as you zoom in, and labels never overlap.
- **Towns → Mission** (default): only the towns that matter for your mission, so the briefing and the map make sense together. A town counts when the briefing names it (target area, situation, support notes, comm ladder), when it is the nearest town to a steerpoint, target, threat or mission airbase, or when a city or town sits right beside your route. Without a mission it shows cities.
- **The target town stands out**: the town in the target area or task (e.g. "destroy the S-60 AAA above X"), or the town at your target steerpoint, gets a solid amber ring with a target mark and its name in bold capitals.
- **Tankers and AWACS on the maps**: tankers in green with a refuelling boom, AWACS and JSTARS in purple with a rotodome, labelled **TANKER** / **AWACS**, on the Map, Dashboard and AWACS pages.
- **Press F reminder**: in 3D with no air picture arriving, the Map and AWACS pages remind you to press **F** in the cockpit (ACMI recording). BMS only streams the Tacview picture while it records.
- Borders and names come from Natural Earth (public domain) and are projected with each theater's own map projection; checked against real airport positions (median error under 0.4 nm) for Korea, Balkans, Hellas, Israel and the Falklands.

### New: Tankers & support
- One board, like a support table, with every **tanker, AWACS, JSTARS and FAC** of the mission: role, callsign and aircraft type.
- **TACAN** with the channel to **set to tie on** (63 apart). Taken from the briefing when printed there, otherwise BMS's default tanker channels from the -34 manual (first tanker 92Y, then 126Y, 125Y…, marked *; AWACS "Vector to tanker" confirms it in flight).
- **UHF** with its preset channel, and a **COMMS** line with every channel the briefing gives for that callsign, for example AWACS **Check-In 342.275 ch 5** and **Tactical 399.125 ch 6**, **Tanker 325.475 ch 13**. Preset numbers are also matched against your DTC presets. Without a ladder entry, the frequency comes from the theater's radio plan (in BMS a callsign always has the same frequency).
- **Location** from bullseye and altitude when the aircraft is airborne on the AWACS feed; **YOURS** marks your assigned tanker/AWACS; **AIRBORNE** when it's in the air. Briefing notes are shown too.
- Shown as a **Dashboard card** (also in the Pre-flight preset) and on the **Briefing** and **Comms** tabs.

### New: Media (BMS screenshots)
- The screenshots you take in BMS (`User\Pictures` or `g_sPicturesDirectory`), on every device, in a gallery grouped by day. It is the last section of the navigation.
- Full-screen viewer with zoom and previous/next; multi-select.
- **Delete** moves them to the Recycle Bin on the BMS PC, so it can be undone.
- **Share** and **download to the device**: Android to Pictures/BMS Companion, a laptop client to Downloads\BMS Companion, browsers to the browser's downloads (with the system share sheet where supported). On the BMS PC: copy to the clipboard, save a copy, open the folder.

### Also new
- **Setup guides** for every kind of device (same PC, Android, iPhone/iPad/browser, laptop client), the BMS configuration and troubleshooting.
- **Demo mode** now includes a tanker, so every Mission screen can be tried without BMS.

### Fixes and changes
- **TACAN** on the Flight tab showed the airbase TACAN from the DTC instead of the channel tuned in the aircraft. It now shows the tuned air-to-air or Y-band channel, with both the UFC and AUX COMM channels listed.
- The Mission tabs are now Dashboard, Map, AWACS, Flight, Briefing, Comms, Boards and Setup.
- Airfields map: the **Towns** switch is replaced by the **Map** menu (styles, borders, provinces, towns).
- The Android APK is larger (about 180 MB, was 64 MB) because it carries every map style and zoom level. The Windows download is about 280 MB with its own Java runtime.
- Wording: "Find bridge" is now **Find BMS PC**, and texts refer to BMS Companion on the PC instead of the bridge.

### Removed
- **`BMSCompanionBridge.exe`** and its setup window: BMS Companion for Windows reads Falcon BMS and serves your devices itself.

### Upgrading from 1.2
- **PC**: exit `BMSCompanionBridge.exe` (tray icon → Exit) and delete it. Install `BMS-Companion-PC.msi` (or unzip the portable zip). Your bridge settings (folders, Tacview, EZBoards) are kept. Press **Allow through Windows Firewall** once more.
- **Android**: install the new APK over the old one; settings and favorites stay.
- **iPhone / iPad / browsers**: nothing to install; open the address shown on the PC's server page.
- The installer isn't code-signed yet, so Windows SmartScreen may ask to confirm (**More info → Run anyway**).

### For developers
- API v1 unchanged; additions: `live.tacanUfc`/`tacanAux`, contact `ias`/`mach`/`fuelLb`/`locked`, kind `crew`, `info.media`, `/api/media…` endpoints, and the browser version's `/assets` routes (maps, tiles, `data/geo`). See `docs/PROTOCOL.md`.
- The C# bridge was ported to Kotlin (`desktop/.../bridge/`); its output was compared field by field with the C# version on demo data and on a real BMS install.
- New `web/` module (Kotlin/Wasm, Compose for Web) compiled from the same `app/src/main/java`.
- Maps: `tools/extractor/src/maps.mjs` renders `app/src/main/assets/maps/<theater>/<style>.webp` and `<style>/<z>/<row>_<col>.webp` tiles (z2–z4) from `NewTerrain/HeightMaps/HeightMap.raw` (water = flat areas, see `heightmap.mjs`) and `NewTerrain/Photoreal/GlobalColorMap.dds`; `geo.mjs` writes `data/geo/<theater>.json` (Natural Earth borders, provinces, labels) projected with `NewTerrain/Theater.txt`. Drawing and the mission towns logic are in `app/.../ui/components/MapBase.kt`.
- Developer checks moved to the PC program: `--selftest`, `--dumpstrings`, `--eztest`, `--api`, and the new `--maprender`. Env `BMSC_DEMO=1`, `BMSC_PORT`, `BMSC_ROUTE`.

## 1.2 (BMS 4.38) — September 2026
- AWACS picture list: **Hostiles** toggle; nearest hostiles and threats first, ejected crews last.
- App 1.2 (versionCode 3), bridge 1.2.0.

## 1.0 (BMS 4.38)
- First release: Android app (live Mission section with map, AWACS picture, flight data, RWR, DED, briefing, comms, EZBoards; offline reference) and the Windows bridge.
