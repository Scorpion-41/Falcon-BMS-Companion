# The Reference section {#reference}

The Reference section works with no PC and no connection: it is all in the app, except the in-game pictures and the deepest map levels, which the BMS PC draws. It has four pages, drawn as buttons, [[Airfields]] | [[Map]] | [[Threats]] | [[Arsenal]], with the theater picker beside them. The picker chooses which theater's data every page shows; a theater imported on the PC ({{ref:theaters}}) has a small green arrow beside its name, there and in the Arsenal's theater filter.

## Airfields {#airfields}

Every field of every theater, with a pinned search over the list. On a wide screen the list sits beside the field until you pick one, then folds away; the field's back arrow brings it back.

1. Open Reference → [[Airfields]] and choose the theater.
2. Search by name or ICAO, or scroll the list (the A-Z strip jumps through it).
3. Pick a field. Its page shows the ground chart first, then the [[Info]] box under it, then runways, ILS, ATC patterns, nearest diverts, navaids and the instrument charts of the theaters that ship them.
4. Tap the ground chart to open the full chart, the same page as Mission → Taxi.
5. Tap an instrument chart to open the chart viewer: swipe turns the page while it is fitted; pinch or drag once zoomed.

![An airfield page](images/route-airport-korea-kto-1784.jpg)

### The Info box

The Info box is the field's divert card, under the ground chart:

- the coordinates as BMS shows them (LAT, LNG) and the elevation;
- one line per runway: its length in feet (bold), in metres, and its width;
- every frequency the field has, in divert order: Approach, TACAN, Tower (with its VHF), Ground, ILS, ATIS, Base Ops, LSO.

Tap any figure to copy it. A carrier's position "moves with the ship".

While the device reaches the PC, the radios, TACAN and ILS are read live from the theater's `Stations+Ils.dat` in your Falcon BMS installation, so a frequency you edited there shows as edited, here and wherever the app gives a field's frequencies (the Mission map's airfield card, the Planner, the kneeboards). Without the PC the app's own Falcon BMS {{bms}} figures are shown.

> NOTE: The coordinates and runway lengths are BMS's own figures: the latitude and longitude as BMS prints them, and the runway length BMS's ground charts print. Navaids and Radio are sub-tabs of the Airfields page.

### Ground charts

Every ground chart is generated from Falcon BMS's own airfield data and the airfield's 3D model: the pavement, runways with numbers, taxiways with their letters where BMS places its signs, hold short points, buildings, control towers, arresting cables, and every parking spot with BMS Ground's number. The chart's spot shapes are those of BMS's own parking charts ({{ref:taxi}}).

![A ground chart](images/route-groundchart-korea-kto-1784.jpg)

## Map

The theater map with its airfields. Its search keeps suggestions open as you type; pick one (or use ↓, ↑ and Enter) and the map flies to it, close enough for an airfield's diagram. All the map styles of {{ref:map}} are available.

## Threats

SAMs, AAA, radars, MANPADS, aircraft, AAMs and ships, each with:

- RWR symbols as the scope draws them, for both the ALR-56M and the ALR-93; alternating symbols flash between their parts;
- HARM/ALIC codes and engagement envelopes;
- **ECM programs**: the system's radars with their bands per mode, and the ALQ-131/184 program that covers them;
- **In-game pictures** of each air-defence system's battalion and of ships, drawn by the BMS PC from BMS's 3-D models (folded until opened);
- a photograph where a checked public-domain or freely licensed one exists, credited under it.

The page also leads to [[HARM & RWR]] (ALIC codes, RWR emitters and symbols; a row opens its threat), [[Encyclopedia]] and [[Range chart]].

![The Threats page](images/reference-threats.jpg)

## Arsenal

Every flyable aircraft type (KTO and every add-on) and every store:

- aircraft: per-theater variants (a drop-down), specs, station-by-station loadouts with rack capacity;
- stores: picture, Tactical reference and General info, then **Carried by** (one row per aircraft family, opening to its variants), Data and the other TacRef sections.

![The Arsenal page](images/reference-arsenal.jpg)

## Cockpit and training

The **Cockpit** section holds training aids that need no PC:

- **HOTAS** illustrations for the F-16C/D and F-15C; tap a switch to see what it does, including the 4.38.2 targeting pod functions;
- **Checklists** with check-off and [[Previous]] / [[Next]]; one Starting Engine checklist for the F-16 Block 40/42/50/52, and a complete warning and caution light index with first actions (F-16 and F-15C);
- **Comms and brevity**, calculators and converters;
- the **Bullseye Trainer**: five game modes, three difficulty levels.

**Global search** on the Home page finds anything in the reference, and favourites keep what you use most at hand.

![HOTAS](images/route-hotas-f16.jpg)
