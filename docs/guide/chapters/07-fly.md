# Fly: the mission in the jet {#fly}

Fly is what you look at with the jet running: [[DASHBOARD]], [[MAP]], [[TAXI]], [[RADIO]] and, when turned on, [[AWACS]]. Its bar carries the BMS and link lamps, the Zulu clock in 3D and the [[BMS]] or [[PLANNER]] tag, which only informs: the source is changed on Plan ({{ref:modes}}). The VR boards, which carry these pages into the headset, close the chapter ({{ref:vr}}).

## The Dashboard {#dashboard}

The Dashboard is your own pages of cards: five pages, switched with the small numbered buttons (a page with no cards has its number dimmed). The defaults are page 1 map and picture, page 2 MFDs, page 3 flight data, pages 4 and 5 free. Phones and wide screens keep separate layouts, and each device keeps its own Dashboard. Before 3D one line, [[NOT IN 3D · LIVE FIGURES START AT TAKEOFF]], stands in for the live figures.

![The Dashboard before take-off: page 4, arranged by the pilot with the live map, weather and support](images/mission-dash-preflight.jpg)

To arrange a page:

1. Open the page with its numbered button.
2. Press [[EDIT]].
3. Under [[ADD CARDS TO PAGE n]], add cards; move them, set each card's width (S, M or L) and remove the ones you do not want, or pick one of the [[PRESETS]] (Pilot, Cockpit, Navigator, In flight, Pre-flight). [[CLEAR ALL]] empties the page.
4. Press [[DONE]].

The square key beside [[EDIT]] gives the page the whole screen (the bar and the rail step aside); press it again to leave. It is not remembered between launches.

While the jet stands on a parking spot, a line under the page numbers says which one: [[ON SPOT]] and the number, as BMS's Ground controller counts it. A tap opens the Taxi page.

> TIP: For larger figures in the cockpit, set the text size of this device on Setup → Display ({{ref:display}}).

![The Dashboard in flight (page 3): ownship, RWR, DED and fuel](images/mission-dash-flying.jpg)

{{needspace:60}}
| Card | What it shows |
|---|---|
| Live map | the theater map with route, threat rings and the AWACS picture ([[Full map]] opens Fly → Map) |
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
| Kneeboards | the cockpit kneeboard pages as BMS will show them, one page at a time ({{ref:cockpitpages}}) |
| DTC settings | your cartridge's laser codes, bingo, ALOW, MSL floor and EWS programs |
| Fuel plan | Bingo, Joker, playtime and the minimum fuel at each steerpoint ({{ref:fuelplan}}) |

![The DED card: highlighted cells in inverse video, and the PFL showing faults](images/mission-dash-ded.jpg)

## Live MFDs {#mfd}

The MFDs card shows the live MFD pictures from Falcon BMS in an F-16 bezel. The 20 buttons and the BRT and GAIN rockers press BMS's own keys; SYM and CON have no BMS command and are shown inactive. In an F-15 the MPCD comes first and the VSD beside it, and the buttons follow BMS's F-15 key file (the VSD has no buttons in BMS; its BRT sets the VSD's brightness).

1. Turn on BMS's RTT export in the Launcher ({{ref:rtt}}).
2. Put the MFDs card on a Dashboard page (page 2 by default).
3. Enter 3D. Until pictures arrive, the glass says in one line what is missing (not linked, BMS not running, not in 3D, export off, no MFDs).
4. Tap a button on the bezel: it is pressed in the cockpit. Hold a half of the BRT or GAIN rocker for as long as the value should change; a tap gives one step.
5. Choose side by side or stacked on the card's title row, or press the full-page button to give the displays the whole screen. Back, Escape or the card's Dashboard button leave the full page.

> NOTE: In BMS 4.38.2 the BRT and GAIN rockers change their value only while the key is held. The stock key file binds GAIN only for the left MFD; an unbound rocker half is faded and names the callback to bind in your key file.

> CAUTION: When Falcon BMS runs as administrator and BMS Companion does not, Windows silently blocks the key presses. Run both with the same rights; the card says so when it happens.

Setup → Falcon BMS → [[COCKPIT DISPLAYS (MFDS)]] has the guide, the live picture switch on its title (off stops reading the pictures) and the frame rate (5 to 30 per second). An unchanged display is not sent. There is no MFD VR board: in VR the cockpit's own displays are in front of you.

![The MFD card (right display: a test picture)](images/mission-mfds.jpg)

## The Map {#map}

The Mission map (Fly → [[MAP]]), the VR map board and the Planner's Map page draw the same mission picture:

- the route and steerpoints, before 3D too;
- tanker and AWACS tracks, as the box about the leg they hold on;
- the mission's threats: the sites the printed briefing's threat analysis names, placed from the save and ringed in red (friendly SAMs blue), plus the cartridge's PPTs. Sites your side has not spotted are never shown;
- the flight's own airfields (departure, arrival, alternate); [[All airfields]] shows the rest;
- bullseye, DTC lines, and the current attack;
- in 3D, your jet and live traffic from BMS's Tacview stream.

Tap anything for BRAA, bullseye and aspect. A tap on an airfield opens its **airfield card**: runways, the flight's steerpoints there, coordinates, elevation and every frequency, with [[Airfield page ›]] for the rest.

![The Mission map with its layers bar](images/mission-map.jpg)

### The layers bar

The map's layers and options are a bar down its left edge, headed [[MAP LAYERS]], in four sections: MAP, ON THE MAP, TRAFFIC and YOUR JET. Each layer is a row with a small lamp, filled while it is on; the map style and your jet's look are drop-down buttons; bearings are a [[MAG]] / [[TRUE]] switch. The bar scrolls on a short screen and folds to a slim handle with its arrow. It starts open on tablets and PCs and folded on phones.

| Section | Layers |
|---|---|
| MAP | [[Style]]: the map style (Relief, Satellite, Dark, Chart, Topographic, and BMS's own styles), with the landmarks, towns and label size |
| ON THE MAP | [[Route and steerpoints]], [[SAMs and threat rings]], [[Tanker and AWACS]], [[All airfields]], [[Labels]], [[Sun]] (in 3D), and [[Lines]], [[Plan]] and [[Attack profile]] when the mission has them |
| TRAFFIC | [[Friendlies]], [[Hostiles]] (two separate switches; Hostiles only while hostile contacts are shown) |
| YOUR JET | [[Follow]], [[Show my jet]], [[Jet look]] (size, shape and colour), [[Ownship box]], and **Bearings** ([[MAG]] / [[TRUE]]) |

### The flight details

On a tablet or the PC, a panel at the right shows your jet's figures, the hostile picture (while hostile contacts are shown) and the steerpoints with bearing and range. It starts folded: press the handle in the map's top right corner to open it, and the arrow in its title to fold it again. While it is folded, your jet's main figures are a small strip on the map, and the card of whatever you tap floats at the bottom.

### Map styles and zoom

- **Relief** (shaded terrain from BMS's height map), **Satellite** (the sim's own photoreal textures), **Dark** (muted, for a busy picture), **Chart** (light, like paper) and **Topographic** (contours labelled in feet, their interval following the zoom). All styles line up exactly.
- **BMS GNC chart**, **BMS hillshade** and **BMS elevation**: the pictures Falcon BMS 4.38.2 ships for the F-16's moving map (Korea, Balkans, Hellas), read from your install while the PC has them.
- **BMS chart**: Falcon BMS's own 2D campaign map, read from the install.
- Zoom with the + and − buttons, pinch, double tap or the mouse wheel. The first levels are in the app (about 125 m a pixel). Deeper, to about half a metre a pixel, the PC draws the map on demand from BMS's own files; nothing is downloaded from the internet or stored on the device. Without the PC the built-in levels are enlarged.
- Zoomed in, each airfield is drawn as its ground chart.
- Map labels can be made larger on each device, 100 to 200 %: **LABEL SIZE** in the style menu, and [[Aa]] on the Taxi chart.
- Landmarks: country borders, provinces and towns. Towns → **Mission** (the default) keeps the towns that matter to the mission and rings the target town in amber.

### Bearings and your jet

Bullseye and BRA figures are magnetic by default, as the F-16's HSD and FCR show them; [[MAG]] / [[TRUE]] switches. Your own jet is white with a dark outline by default; choose its size, shape (Jet, Arrow, Dot, Classic) and colour with [[Jet look]]. In 3D a small sun shows the sun's direction and elevation ([[Sun]]).

![The airfield card on the Mission map, with a tanker track, an AWACS station and two lines](images/mission-airfield-card.jpg)

> NOTE: [[Friendlies]] is your own side (friendly, neutral, your flight) and [[Hostiles]] is the enemy. [[Hostiles]] has an effect only while [[Show hostile contacts (live)]] is on ({{ref:optins}}).

## The Taxi page {#taxi}

The Taxi page draws the ground chart of the field the jet is on: runways, every taxiway with its letter, hold short points, the pavement, buildings, control towers, arresting cables and every parking spot with the number BMS's Ground controller gives it ("park 04"). Every airfield of every theater is charted in the app: 724 fields in all, a field that several theaters share counted once.

1. Open Fly → [[TAXI]] (or the rail shortcut Field). With Falcon BMS running, the page knows the field and the spot the jet is on.
2. Press the key of the runway in use, for example [[RWY 09L]], with [[TAXI OUT]] selected (on a phone [[OUT]]). BMS parks the jet on the half of the ramp nearest the active runway, so the spot usually decides it; a ● marks the runway the spot points to.
3. Pick the parking spot on the chart or in the list.
4. Read the clearance, for example *"Taxi to runway 09L via A. Hold short runway 09L."*, with the route drawn, the turn at each junction and the length of each leg.
5. After landing, press [[TAXI IN]]: it draws the way from the runway to the spot Ground gave, using the numbering Ground uses after landing.

The chart's keys sit at its edge: [[North up]] and the two turn keys above the zoom keys, the night chart (dark; again for the day chart, whose colours follow the app's look), [[My jet]] (your jet on it) and [[Aa]] (label size). On a phone a [[More]] key holds turn, zoom, night chart and my jet. Under the cards, the fold [[AIRFIELD INFO]] holds the airfield's Info box: coordinates as BMS shows them, elevation, runways and every frequency.

![The Taxi page with a route and its clearance](images/taxi.jpg)

| On the chart | Meaning |
|---|---|
| Number in a circle | a stand for a small aircraft |
| Number in a square | a stand with no size limit |
| Red number, red outline | the alert cell, kept for a scramble |
| Filled bay with a domed back | under a hardened shelter or hangar |
| Violet shape with TWR | the control tower |
| Amber line across a runway | an arresting cable |
| Small figure beside a runway number, such as 084°T | the runway's true heading, as the Info box prints it |

With BMS's radio subtitles in the debug log, the page selects the runway and the parking spot from Ground's and Tower's calls by itself ({{ref:radio}}).

**Carriers.** 19 carriers and assault ships (HMS Invincible in three refits among them) are drawn from the 3D model BMS flies: outline, angled deck, wires, catapults, lifts, island and hull number. With ACMI recording on, the jet is shown at its place on the deck, following the ship. A carrier page has no runway keys or taxi route, since a ship steams into wind.

![The Taxi page on a carrier's deck](images/mission-taxi-ship.jpg)

## Radio {#radio}

With Falcon BMS's debug mode on, BMS writes its radio subtitles to a debug log, which the PC reads.

1. Turn on BMS's debug log with radio subtitles ({{ref:debuglog}}).
2. Fly the mission. The [[RADIO]] page appears under Fly by itself while the PC has a debug log (Setup → Falcon BMS → [[RADIO LOG & AUTOMATIC TAXI]] → [[Always show the Radio page]] keeps it there), and lists every call of the session, grouped ATC, AWACS, Tanker, My flight, Flights and Other, with sim time and search. Newest calls are at the bottom.

**Radio strip.** Under every mission page the last calls can run as a strip of 1 to 6 lines (off by default; the Radio page's header or Setup → [[RADIO LOG & AUTOMATIC TAXI]], each device its own). A tap opens the Radio page.

**Automatic taxi.** The Taxi page and the Live taxi VR board follow Ground and Tower: the runway cleared to before departure, and the parking spot assigned after landing. A pick of your own afterwards wins.

**Delete old debug logs.** Setup → [[RADIO LOG & AUTOMATIC TAXI]] can move older debug logs to the Recycle Bin, keeping the last sessions (5 by default) or days. It is off until you turn it on, never touches the newest session or a log being read, and also has a **Delete old logs now** key.

![The Radio page](images/mission-radio.jpg)

## AWACS {#awacs}

The AWACS page is a GCI console for a human controller in multiplayer. Turn it on with Setup → Preferences → [[OPTIONAL FEATURES]] → [[Show the AWACS page]]; it then appears under Fly.

| Panel | What it does |
|---|---|
| Picture | picture call, hostile groups, friendlies with fuel |
| Contact | details, bullseye and BRAA calls; [[CONTROL THIS FLIGHT]], [[MEASURE FROM HERE]] |
| Control | the flight you control: threats with BRAA, aspect, closure and merge time, intercept vectors, nearest field and fuel |
| Measure | bearing and range from A to B, closure, intercept, fuel |
| Calc | time and fuel for a distance, bullseye to BRAA, time to merge |
| Layers | filters, altitude band, vector length, group radius, commit range |

Alerts flag merges, commit range, radar spikes, missiles and low fuel. Hostile contacts follow the [[Show hostile contacts (live)]] setting ({{ref:optins}}).

## VR boards with OpenKneeboard {#vr}

The browser version doubles as an OpenKneeboard web dashboard, laid out for a board a few hundred pixels across. Each **VR board** is its own address, so several OpenKneeboard tabs show different things. The boards follow the mission's source and the [[Show hostile contacts (live)]] setting.

![VR boards in OpenKneeboard](images/vr-boards.jpg)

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
| Cockpit kneeboard pages | every cockpit kneeboard page BMS will show, whoever wrote it (the briefing pages, the Kneeboard printer, HTML Briefing), one board page each |

1. Install OpenKneeboard (and the WebView2 runtime if Windows asks).
2. In BMS Companion on the PC open Setup → [[VR BOARDS]] (Plan → Kneeboards links there too). [[ADD A BOARD]], choose what each board shows, and press [[CONFIGURE]] on a row for its options (day or night chart, which fields, which way up, how close, map style, layers, your jet's look); [[PREVIEW]] opens it in a browser, [[REMOVE]] deletes it.
3. In OpenKneeboard: Settings → Tabs → Add a tab → **Web Dashboard**, with the address `http://localhost:47474/kneeboard/1`; then `/2`, `/3` for the next boards. [[COPY ADDRESS]] and [[COPY EVERY ADDRESS]] put them on the clipboard. The page names its own tab.
4. Bind *next page* and *previous page* in OpenKneeboard (HOTAS, keyboard or StreamDeck). There is no mouse in VR: those buttons turn a board's pages, and on the map and Live taxi boards they zoom. A double tap on a board does nothing, so a touch of the VR cursor never changes the map's zoom.

The page also sets every board's light (Daylight paper or Night) and print size, and [[REBUILD PAGES]] lays the boards' pages out afresh.

**The pen (experimental).** With Setup → Preferences → [[OPTIONAL FEATURES]] → [[Pen on the VR boards (experimental)]] on, each board has a small pen button at its bottom left (OpenKneeboard 1.9 or later). Press it to draw on the board with the VR cursor or a tablet pen. While drawing, OpenKneeboard gives the board no clicks, so your *next page* or *previous page* button ends the drawing, and still turns the page: one press is always one page. A board can be set to draw all the time (PEN → Always drawing on its row). The drawings are OpenKneeboard's: each stays on its page, there again when you turn back, until the board lays out new pages (a new mission, a board that changes its number of pages).

> TIP: The board pages lay down a run of pages and cycle through them, so a bound button always has somewhere to go. Print size and board shape are on the board's ☰ menu.

> NOTE: `/kneeboard` without a number is the whole app as paper, in the board layout of earlier versions: ☰ opens the sections and pages, ⋯ the page's options (both fade when the mouse stops), and the button beside ☰ gives a night look.
