# The Mission section {#mission}

The Mission section is the live part of the app: what the PC reads from Falcon BMS, on every device. Its tabs are [[Dashboard]], [[Map]], [[Taxi]], [[Briefing]], [[Comms]], [[Radio]], [[Kneeboards]], [[Weather]], [[Planner]] and [[Files]], with [[AWACS]] as an option.

| Tab | What it shows |
|---|---|
| [[Dashboard]] | Cards on five pages: live map, ownship, RWR, DED, MFDs, picture, fuel, time and TOT, bullseye, threat rings, steerpoints, mission, airbases, comm ladder, weather, tankers and support, radio presets, kneeboards, DTC settings, fuel plan. |
| [[Map]] | The mission picture: route and steerpoints (before 3D too), tanker and AWACS tracks, PPTs, the mission's threats, the flight's airfields, bullseye, DTC lines and, in 3D, your jet and live traffic. |
| [[Taxi]] | The ground chart of the field the jet is on, with the taxi clearance and route. |
| [[Briefing]] | Target pictures, mission, package, bases, flight plan, targets, roster, loadout, threats, support, weather, ROE, emergency procedures, the fuel plan. |
| [[Comms]] | The comm ladder, tankers and support with TACAN and channels, DTC presets, IFF and Link 16. |
| [[Radio]] | Every radio call of the session, from BMS's debug log. |
| [[Kneeboards]] | The cockpit kneeboard pages as BMS will show them, and the tools that make them: EZBoards, Upd Kneeboard, HTML Briefing, the VR boards. |
| [[Weather]] | [[Mission weather]], the weather the mission flies, and [[Make weather]], the weather generator. |
| [[Planner]] | WDP for Falcon BMS (chapter {{chap:planner}}). Works in WDP mode only. |
| [[Files]] | Text files, logs, HTML pages, pictures and PDFs on the BMS PC, read only. |
| [[AWACS]] (optional) | A GCI console for a human controller. Turned on with Setup → [[Show the AWACS page]]. |

## EZBoards mode and WDP mode {#modes}

A switch at the top of the Mission section, [[EZBoards]] | [[WDP]] (also in Setup → [[Mission source]]), decides where the whole section gets its data: Dashboard, Map, Taxi, Briefing, Comms, AWACS, Kneeboards and the VR boards. The choice is kept on the PC, so every device shows the same mode. The line beside the switch names the source, for example "From BMS briefing · printed 22:40" or "From the Planner · populated 22:51".

| | EZBoards mode (the default) | WDP mode |
|---|---|---|
| Pick it when | you plan in BMS and want the app to follow BMS's briefing | you plan in the Planner (WDP) and want the app to show that plan |
| What fills the Mission section | the briefing BMS prints when you press PRINT, and your cartridge | the flight opened in the Planner and your cartridge as saved, when you press [[Populate from Planner]] |
| Cockpit kneeboards | EZBoards, at PRINT or with [[GENERATE NOW]]; [[Upd Kneeboard]] adds pages of its own beside EZBoards' | the Planner's [[Upd Kneeboard]]; EZBoards and [[Run HTML Briefing]] are paused |
| The Planner tab | greyed out, with a lock | open |

When BMS printed a briefing of the same flight that you populate, WDP mode shows exactly that printed briefing, so one flight reads the same in both modes.

### Switching mode

1. Press [[EZBoards]] or [[WDP]] at the top of the Mission section.
2. The switch takes effect at once on every device, and can be reversed at any time. The last Populate stays on the PC and your EZBoards setting is kept.
3. Switching into EZBoards mode opens the Briefing page.

> NOTE: WDP mode updates only when you press [[Populate from Planner]]. Before the first Populate, the Mission pages show *Not populated yet* with the steps. After changing the plan, press [[Populate from Planner]] again.

![WDP mode before the first Populate](images/mission-wdp-notpopulated.jpg)

### Each mission starts clean

Falcon BMS keeps lines, PPTs, targets and nav offsets in the cartridge until they are overwritten, so they used to reach the next mission's map. BMS Companion clears them by itself when a new mission begins: a PRINT of another flight in EZBoards mode, or another flight opened or populated in WDP mode. It removes from the cartridge and the TE's mission file what the Planner saved for an earlier flight, if unchanged since. A mode switch does the same, and puts BMS's own cockpit kneeboard pages back where the other mode's tool wrote them for an earlier flight. Values that BMS or you changed since are kept. Nothing is asked and no notice is shown.

> WRITES: These clean-ups write your cartridge (`User\Config\<callsign>.ini`) and the TE's own mission file directly, with no backup, the way the Planner writes them (chapter {{chap:writes}}).

## The Dashboard {#dashboard}

The Dashboard is your own pages of cards: five pages, switched with the small numbered buttons. The defaults are page 1 map and picture, page 2 MFDs, page 3 flight data, pages 4 and 5 free. Phones and wide screens keep separate layouts, and each device keeps its own Dashboard.

To arrange a page:

1. Open the page with its numbered button.
2. Press [[Customize Dashboard]].
3. Add cards from the list, move them, set each card's width (S, M or L) and remove the ones you do not want, or pick a preset (Pilot, Cockpit, Navigator, Pre-flight, In flight).
4. Press [[Done customizing]].

![The Dashboard before take-off](images/mission-dash-preflight.jpg)

![The Dashboard in flight (page 3): ownship, RWR, DED and fuel](images/mission-dash-flying.jpg)

| Card | What it shows |
|---|---|
| Live map | the theater map with route, threat rings and the AWACS picture |
| Ownship | altitude, speed, heading, fuel, bullseye, TACAN, UHF |
| RWR | the threat scope with launch and lock warnings |
| DED | the data entry display, highlighted cells in inverse video, and the PFL while it shows a fault |
| MFDs | both MFD bezels with working buttons ({{ref:mfd}}) |
| Picture | hostile contacts, nearest first, with BRAA |
| Fuel | fuel against bingo, endurance, fuel needed to get home |
| Time & TOT | Zulu time and countdowns to take-off, push and TOT |
| Bullseye | your bullseye position and the nearest bandit's |
| Threat rings | pre-planned threats: range, and whether you are inside |
| Steerpoints | the flight plan with bearing and range |
| Mission | callsign, task, T/O, push and TOT |
| Airbases | home, recovery and alternate: TACAN, approach, tower, ILS |
| Comm ladder | frequencies, the tuned one highlighted |
| Weather | cloud, visibility, wind and temperature at take-off, target and landing |
| Tankers & support | tankers with TACAN and UHF, AWACS, JSTARS |
| Radio presets | the DTC UHF/VHF presets |
| Kneeboards | the cockpit kneeboard pages as BMS will show them, one page at a time |
| DTC settings | your cartridge's laser codes, bingo, ALOW, MSL floor and EWS programs |
| Fuel plan | Bingo, Joker, playtime and the minimum fuel at each steerpoint ({{ref:fuelplan}}) |

![The DED card: highlighted cells in inverse video, and the PFL showing faults](images/mission-dash-ded.jpg)

## Live MFDs {#mfd}

The [[MFDs]] card shows the live MFD pictures from Falcon BMS in an F-16 bezel. The 20 buttons and the BRT and GAIN rockers press BMS's own keys; SYM and CON have no BMS command and are shown inactive.

1. In the Falcon BMS Launcher's main page set **Export RTT Textures → Enable**, then launch BMS.
2. Put the [[MFDs]] card on a Dashboard page (page 2 by default).
3. Enter 3D. Until pictures arrive, the glass says in one line what is missing (not linked, BMS not running, not in 3D, export off, no MFDs).
4. Tap a button on the bezel: it is pressed in the cockpit. Hold a half of the BRT or GAIN rocker for as long as the value should change; a tap gives one step.
5. Choose side by side or stacked on the card's title row, or press the full-page button to give the displays the whole screen. Back, Escape or the card's Dashboard button leave the full page.

> NOTE: In BMS 4.38.2 the BRT and GAIN rockers change their value only while the key is held. The stock key file binds GAIN only for the left MFD; an unbound rocker half is faded and names the callback to bind in your key file.

> CAUTION: When Falcon BMS runs as administrator and BMS Companion does not, Windows silently blocks the key presses. Run both with the same rights; the card says so when it happens.

Setup → [[Cockpit displays (MFDs)]] has the guide, the [[Live picture]] switch (off stops reading the pictures) and the frame rate (5 to 30 per second). An unchanged display is not sent. There is no MFD VR board: in VR the cockpit's own displays are in front of you.

![The MFD card](images/mission-mfds.jpg)

## The Map {#map}

The Mission map, the VR map board and the Planner's Map page draw the same mission picture:

- the route and steerpoints, before 3D too;
- tanker and AWACS tracks, as the box about the leg they hold on;
- the mission's threats: the sites the printed briefing's threat analysis names, placed from the save and ringed in red (friendly SAMs blue), plus the cartridge's PPTs. Sites your side has not spotted are never shown;
- the flight's own airfields (departure, arrival, alternate); [[All airfields]] shows the rest;
- bullseye, DTC lines, and the current attack;
- in 3D, your jet and live traffic from BMS's Tacview stream.

Tap anything for BRAA, bullseye and aspect. A tap on an airfield opens its **airfield card**: runways, the flight's steerpoints there, coordinates, elevation and every frequency, with [[Airfield page ›]] for the rest.

![The Mission map with its layers bar](images/mission-map.jpg)

### The layers bar

The map's layers and options are a bar down its left edge, in four sections: [[Map]], [[On the map]], [[Traffic]] and [[Your jet]]. Each layer is a button lit while it is on; the map style and your jet's look are drop-down buttons; bearings are [[MAG]] / [[TRUE]] buttons. The bar scrolls on a short screen and folds to a slim handle with its arrow. It starts open on tablets and PCs and folded on phones.

| Section | Layers |
|---|---|
| Map | the map style (Relief, Satellite, Dark, Chart, Topographic, and BMS's own styles) |
| On the map | [[Route and steerpoints]], [[SAMs and threat rings]], [[Tanker and AWACS]], [[All airfields]], [[Labels]], [[Sun]], and [[Lines]] and [[Attack profile]] when the mission has them |
| Traffic | [[Friendlies]], [[Hostiles]] (two separate switches; Hostiles only while hostile contacts are shown) |
| Your jet | [[Follow]], [[Show my jet]], [[Jet look]] (size, shape and colour), [[Ownship box]] |

### Map styles and zoom

- **Relief** (shaded terrain from BMS's height map), **Satellite** (the sim's own photoreal textures), **Dark** (muted, for a busy picture), **Chart** (light, like paper) and **Topographic** (contours labelled in feet, their interval following the zoom). All styles line up exactly.
- **BMS GNC chart**, **BMS hillshade** and **BMS elevation**: the pictures Falcon BMS 4.38.2 ships for the F-16's moving map (Korea, Balkans, Hellas), read from your install while the PC has them.
- **BMS chart**: Falcon BMS's own 2D campaign map, read from the install.
- Zoom with the + and − buttons, pinch, double tap or the mouse wheel. The first levels are in the app (about 125 m a pixel). Deeper, to about half a metre a pixel, the PC draws the map on demand from BMS's own files; nothing is downloaded from the internet or stored on the device. Without the PC the built-in levels are enlarged.
- Zoomed in, each airfield is drawn as its ground chart.
- Map labels can be made larger on each device, 100 to 200 %: [[Label size]] in the map's menu, and [[Aa]] on the Taxi chart.
- Landmarks: country borders, provinces and towns. Towns → **Mission** (the default) keeps the towns that matter to the mission and rings the target town in amber.

### Bearings and your jet

Bullseye and BRA figures are magnetic by default, as the F-16's HSD and FCR show them; [[MAG]] / [[TRUE]] switches. Your own jet is white with a dark outline by default; choose its size, shape (Jet, Arrow, Dot, Classic) and colour under [[Your jet]]. In 3D a small sun shows the sun's direction and elevation ([[Sun]]).

![The airfield card on the Mission map, with a tanker track, an AWACS station and two lines](images/mission-airfield-card.jpg)

> NOTE: [[Friendlies]] is your own side (friendly, neutral, your flight) and [[Hostiles]] is the enemy. [[Hostiles]] has an effect only while Setup → [[Show hostile contacts (live)]] is on.

## The Taxi page {#taxi}

The Taxi page draws the ground chart of the field the jet is on: runways, every taxiway with its letter, hold short points, the pavement, buildings, control towers, arresting cables and every parking spot with the number BMS's Ground controller gives it ("park 04"). 1,968 airfields across all theaters are charted in the app.

1. Open Mission → [[Taxi]]. With Falcon BMS running, the page knows the field and the spot the jet is on.
2. Press the button of the runway in use, for example [[RWY 09L]], with [[Taxi out]] selected. BMS parks the jet on the half of the ramp nearest the active runway, so the spot usually decides it.
3. Pick the parking spot on the chart or in the list.
4. Read the clearance, for example *"Taxi to runway 09L via A. Hold short runway 09L."*, with the route drawn, the turn at each junction and the length of each leg.
5. After landing, press [[Taxi in]]: it draws the way from the runway to the spot Ground gave, using the numbering Ground uses after landing.

The chart turns ([[North up]] and the turn buttons above the zoom buttons); [[Night chart]] gives it a dark look, and [[My jet]] shows your jet on it. Under the cards, the fold [[Airfield info]] holds the airfield's Info box: coordinates as BMS shows them, elevation, runways and every frequency.

| On the chart | Meaning |
|---|---|
| Number in a circle | a stand for a small aircraft |
| Number in a square | a stand with no size limit |
| Red number, red outline | the alert cell, kept for a scramble |
| Filled bay with a domed back | under a hardened shelter or hangar |
| Violet shape with TWR | the control tower |
| Amber line across a runway | an arresting cable |
| Small figure beside a runway number, such as 084°T | the runway's true heading, as the Info box prints it |

![The Taxi page with a route and its clearance](images/taxi.jpg)

With BMS's radio subtitles in the debug log, the page selects the runway and the parking spot from Ground's and Tower's calls by itself ({{ref:radio}}).

**Carriers.** Nineteen ships are drawn from the 3D model BMS flies: outline, angled deck, wires, catapults, lifts, island and hull number. With ACMI recording on, the jet is shown at its place on the deck, following the ship. A carrier page has no runway buttons or taxi route, since a ship steams into wind.

![The Taxi page on a carrier's deck](images/mission-taxi-ship.jpg)

## The Briefing {#briefing}

The Briefing page shows the mission: in EZBoards mode BMS's printed briefing, in WDP mode the populated flight.

- **Target pictures** of the flight's enemy targets and the briefed threat systems, drawn by the PC from BMS's own 3-D models in a targeting-pod look. Each entry has a red × to remove it, [[Add]] puts another target in, and [[Reload]] forgets both. The choice is kept per mission on every device.
- Mission, package and TOT; departure, recovery and alternate with TACAN, tower, ILS and runways.
- The flight plan with TOS and bullseye, word-wrapped so nothing is cut.
- DTC targets, the package and roster (your flight marked YOU), the loadout per jet with each F-16's drag index and load.
- Threats linked to the Threat Guide, tankers and support, weather with a Sun & Moon line and [[MAP ›]] to the Mission weather page, ROE and emergency procedures.
- The [[Fuel plan]] card ({{ref:fuelplan}}).

To fill it in EZBoards mode:

1. In BMS, plan the flight and SAVE the DTC.
2. Save the campaign or TE.
3. Press PRINT on BMS's Briefing screen. The page updates within about a second.

![The Briefing page](images/mission-briefing.jpg)

## The fuel plan {#fuelplan}

The fuel plan works out the minimum fuel at every steerpoint from the flight plan, with Bingo, Joker and playtime over the target. It is on the Briefing page, as a Dashboard card and as a Noteboard block, in both modes.

How it is worked out:

- burns per nautical mile: 15 lb/nm, 20 lb/nm on a leg at or below 5,000 ft, 10 lb/nm on a leg at or above 25,000 ft, 10 lb/nm for the divert to the alternate;
- the minimum on arrival, worked back from the landing: a reserve of 1,000 lb, the divert, a VMC or IMC allowance for approaches and go-arounds, and the burn along the route;
- before a refuelling steerpoint, enough to come home the way the flight came if the tanker is not there;
- **Bingo** = the minimum at the steerpoint farthest from the recovery, plus 1,000 lb for the mission, rounded up to 100 lb; **Joker** = Bingo + 1,000 lb;
- **playtime** = expected fuel minus the minimum at the target area, in minutes of afterburner and minutes at 350 kt.

1. Open the Briefing page (or put the [[Fuel plan]] card on a Dashboard page).
2. Choose [[VMC]] or [[IMC]] at the card's top right: the allowance for approaches and go-arounds at the recovery.
3. Check the table: each steerpoint with the distance to go, the minimum, the fuel expected and the margin.
4. To put Bingo at another steerpoint, tap its row; tap it again to go back to the farthest one.
5. Open the settings fold to change any figure (burn rates, allowances, reserves). They are kept on every device.
6. In 3D the card holds the jet's fuel against the minimum where it is: ON PLAN, AT JOKER, AT BINGO or BELOW MINIMUM.

> TIP: With the Planner open on the same flight, [[Fill Bingo/Joker on the DataCard]] types the plan's figures into the DataCard, asking first if you typed other figures there.

![The fuel plan card](images/fuel-dash-pc.jpg)

## Comms {#comms}

The Comms page holds the comm ladder, grouped, with the tuned UHF highlighted; tankers and support with TACAN (and the channel to tie on), UHF with its preset, location and the briefing notes; the DTC's UHF/VHF presets, IFF and Link 16.

A TACAN marked * is BMS's default channel: the first tanker 92Y, then 126Y, 125Y and so on. A TACAN in the briefing notes wins.

![The Comms page](images/mission-comms.jpg)

## Radio {#radio}

With Falcon BMS's debug mode on, BMS writes its radio subtitles to a debug log, which the PC reads.

1. Turn on debug mode in the BMS Launcher (or the Alternative Launcher).
2. In BMS, SETUP → SIMULATION, tick **Display Radio Subtitles**.
3. Fly. The [[Radio]] tab appears by itself while the PC has a log, and lists every call of the session, grouped [[ATC]], [[AWACS]], [[Tanker]], [[My flight]], [[Flights]], [[Other]], with sim time and search. Newest calls are at the bottom.

**Radio strip.** Under every Mission page the last calls can run as a strip of 1 to 6 lines (off by default; the Radio page's header or Setup → [[Radio log & automatic taxi]], each device its own). A tap opens the Radio page.

**Automatic taxi.** The Taxi page and the Live taxi VR board follow Ground and Tower: the runway cleared to before departure, and the parking spot assigned after landing. A pick of your own afterwards wins.

**Delete old debug logs.** Setup → [[Radio log & automatic taxi]] can move older debug logs to the Recycle Bin, keeping the last sessions (5 by default) or days. It is off until you turn it on, never touches the newest session or a log being read, and also has a [[Delete old logs now]] button.

![The Radio page](images/mission-radio.jpg)
