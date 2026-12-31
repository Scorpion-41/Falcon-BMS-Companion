# The Reference section {#reference}

The Reference section works with no PC and no connection: it is all in the app, except the in-game pictures, the deepest map levels and the Hangar's 3D aircraft, which the BMS PC draws. It has six pages, [[AIRFIELDS]] | [[MAP]] | [[THREATS]] | [[ARSENAL]] | [[HANGAR]] | [[HANDBOOK]], with the theater picker and a search key beside them. The search is the Home page's: one search over the reference, the Handbook and the airfields.

The picker chooses which theater's data every page shows. While the device is linked, Reference **follows the theater Falcon BMS is set to** (marked · BMS in the picker); picking another theater pins it, and the Home page's [[FOLLOW BMS]] goes back to following ({{ref:home}}). A theater imported on the PC ({{ref:theaters}}) has a small green arrow beside its name, there and in the Arsenal's theater filter.

## Airfields {#airfields}

Every field of every theater, with a pinned search over the list. On a wide screen the list sits beside the field until you pick one, then folds away; the field's back arrow brings it back.

1. Open Reference → [[AIRFIELDS]] and choose the theater.
2. Search by name or ICAO, or scroll the list (the A-Z strip jumps through it).
3. Pick a field. Its page shows the ground chart first, then the [[Info]] box under it, then runways, ILS, ATC patterns, nearest diverts, navaids and the instrument charts of the theaters that ship them.
4. Tap the ground chart to open the full chart, the same page as Fly → Taxi.
5. Tap an instrument chart to open the chart viewer: swipe turns the page while it is fitted; pinch or drag once zoomed.

![An airfield page](images/route-airport-korea-kto-1784.jpg)

### The Info box

The Info box is the field's divert card, under the ground chart:

- the coordinates as BMS shows them (LAT, LNG) and the elevation;
- one line per runway: its length in feet (bold), in metres, and its width;
- every frequency the field has, in divert order: Approach, TACAN, Tower (with its VHF), Ground, ILS, ATIS, Base Ops, LSO.

Tap any figure to copy it. A carrier's position "moves with the ship".

While the device reaches the PC, the radios, TACAN and ILS are read live from the theater's `Stations+Ils.dat` in your Falcon BMS installation, so a frequency you edited there shows as edited, here and wherever the app gives a field's frequencies (the Mission map's airfield card, the Planner, the kneeboards). Without the PC the app's own Falcon BMS {{bms}} figures are shown.

> NOTE: The coordinates and runway lengths are BMS's own figures: the latitude and longitude as BMS prints them, and the runway length BMS's ground charts print. The magnetic declination at the head of the page (Mag var) is BMS's own for the field, read through the PC. Navaids and Radio are sub-tabs of the Airfields page.

### Ground charts

Every ground chart is generated from Falcon BMS's own airfield data and the airfield's 3D model: the pavement, runways with numbers, taxiways with their letters where BMS places its signs, hold short points, buildings, control towers, arresting cables, and every parking spot with BMS Ground's number. The chart's spot shapes are those of BMS's own parking charts ({{ref:taxi}}).

## Map

The theater map with its airfields. Its search keeps suggestions open as you type; pick one (or use ↓, ↑ and Enter) and the map flies to it, close enough for an airfield's diagram. All the map styles of {{ref:map}} are available.

## Threats

SAMs, AAA, radars, MANPADS, aircraft, AAMs and ships, each with:

- RWR symbols as the scope draws them, for both the ALR-56M and the ALR-93; alternating symbols flash between their parts;
- HARM/ALIC codes and engagement envelopes;
- **ECM programs**: the system's radars with their bands per mode, and the ALQ-131/184 program that covers them;
- **In-game pictures** of each air-defence system's battalion and of ships, drawn by the BMS PC from BMS's 3-D models (folded until opened);
- a photograph where a checked public-domain or freely licensed one exists, credited under it.

The page also leads to [[HARM & RWR]] (ALIC codes, RWR emitters and symbols; a row opens its threat) and [[Encyclopedia]], and [[RANGE CHART]] draws the systems' ranges side by side.

![The Threats page](images/reference-threats.jpg)

## Arsenal

Every flyable aircraft type (KTO and every add-on) and every store.

![The Arsenal page](images/reference-arsenal.jpg)

The Arsenal has two lists:

- aircraft ([[Aircraft]]): per-theater variants (a drop-down), specs, station-by-station loadouts with rack capacity;
- stores ([[Weapons & Stores]]): picture, Tactical reference and General info, then **Carried by** (one row per aircraft family, opening to its variants), Data and the other TacRef sections.

## Hangar {#hangar}

An aircraft as Falcon BMS draws it: its own 3D model, in any of its skins, with the pylons, racks and stores of a loadout on their hardpoints, placed the way BMS's loadout screen places them.

![The Hangar](images/reference-hangar.jpg)

- **The aircraft:** each theater opens on its own F-16 (Hellas the HAF Block 52+, the Balkans the F-16CG-40, Israel the F-16I, the Falklands the FAC Block 50, elsewhere the F-16CM-52) and remembers the last one picked there. Press its name to search the theater's aircraft by name or type; [[OPEN IN HANGAR ›]] on an aircraft's Arsenal page opens it here.
- **Skins** are BMS's texture sets for that model, shown as Skin 1, Skin 2 …: BMS gives them no names. [[GEAR DOWN]] shows the jet parked, where the model's gear pose is known.
- **The view:** drag to turn it, the wheel or a pinch to zoom, a double tap (or [[RESET VIEW]]) to put it back. [[INVERT VIEW AXIS]] sets which way a drag turns the aircraft; it is on to begin with, and each device keeps its own. Tap a store to pick its station in the panel.
- **The panel:** one row per station, its store and how many; tap a row to choose from what the station takes (a window in the middle of the screen, with a search when the list is long, and [[ARSENAL PAGE ›]] for the store on it); [[CLEAR ALL]]. Under it the load's weight, drag index and external fuel, the aircraft's empty, gross and maximum weights, and for the F-16 the Planner's Performance figures (take-off, MIL and MAX climbs, cruise and ceilings) on a standard day at sea level. The stores, weights and drag are your own BMS's ([[From your BMS]]), or the built-in list when no PC is linked.

The model and its textures are read from your Falcon BMS install on the PC and sent to the device when you open the page. Nothing is stored on the device. With no PC linked, the panel still works and the view shows a flat drawing of the stations. The same 3D view opens from the Planner's Loadout window ([[Preview]]), the Briefing's Loadout card and a flight's loadout in the Command section ([[View in 3D]]).

## Handbook {#handbook}

Reference → [[HANDBOOK]] holds the training aids and tools that need no PC. The same tiles are the Home page's HANDBOOK modules.

| Tile | What it holds |
|---|---|
| F-16 HOTAS, F-15C HOTAS | illustrations of the real stick and throttle; tap a switch to see what it does, including the 4.38.2 targeting pod functions |
| Checklists | normal and emergency checklists with check-off and [[Previous]] / [[Next]]; one Starting Engine checklist for the F-16 Block 40/42/50/52, and a complete warning and caution light index with first actions (F-16 and F-15C) |
| Comms & Brevity | 9-line, ATC and tanker phraseology and the brevity words |
| Bullseye Trainer | an orientation game: five game modes, three difficulty levels, your best score on the tile |
| Tools | flight-planning calculators (below) |
| HARM & RWR | ALIC codes, RWR emitters and symbols |
| Encyclopedia | BMS's TacRef database |
| Favorites | what you starred anywhere in the reference |

![Reference → Handbook](images/reference-handbook.jpg)

![The F-16 HOTAS](images/route-hotas-f16.jpg)

### Tools {#tools}

Handbook → **Tools** (also the rail shortcut Wind) holds flight-planning calculators that work with no PC: bearing and distance between airfields, a descent planner, the **wind triangle**, turn performance, fuel and bingo, a unit converter, and TAS, Mach and CAS.

The wind triangle takes your true airspeed, the course you want over the ground and the wind (the direction it blows from and its speed), and gives the heading to fly, the wind correction, the ground speed and the head- and crosswind components.

**Typing with your ICP keypad.** Turn on Setup → Preferences → [[OPTIONAL FEATURES]] → [[ICP keys for the wind triangle]], press [[ASSIGN KEYS]] and give each key an input: press [[ASSIGN]], then the key on the PC's keyboard or the button on any game controller (a button box, a throttle, a hat direction). Escape cancels; [[CLEAR ALL]] forgets them all, and [[DONE]] closes. Then, while a wind triangle is on screen on any device:

| ICP key | In the wind triangle |
|---|---|
| 0-9 | types into the marked box; the first digit replaces what it held |
| CLR | takes back what you typed, or empties the box |
| ENTR, DCS down | the next box |
| DCS up | the box before |

The PC reads the assigned keys only while a wind triangle is shown or a key is being assigned.

> CAUTION: Falcon BMS sees the same presses. A key or button bound in BMS also reaches the DED, so pick inputs BMS does not use, or use them with BMS paused or out of 3D. If Falcon BMS runs as administrator, Windows may hide its keyboard from BMS Companion while BMS is in front; joystick buttons are not affected.
