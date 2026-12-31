# The Command section: campaign editor {#command}

The Command section edits Falcon BMS campaigns, TEs and trainings and the theater data they use. It is part of the PC window only: a rail entry between the MISSION sections (Plan, Brief, Fly) and Reference, shown while the window reads Falcon BMS on that PC. A window linked to another PC does not show it.

> CAUTION: The Command section is new. Keep a copy of a campaign you value before editing it, and report anything unexpected on the project's GitHub page or in the forum thread, with the save and what you did.

## Opening a file

1. Open [[COMMAND]] on the rail.
2. Press [[Open…]]. Every theater's campaign folder is listed, newest first, with campaign starts and BMS's own files marked; [[Show BMS's own files (starts, shipped TEs and trainings)]] hides or shows them. The keys [[All]], [[Campaign]], [[TE]], [[Training]] and [[Quick save]] show one kind of file, each with its count; Quick save is BMS's `Auto Save`. Recent files are listed too. [[Browse…]] opens Windows' file dialog, and a file dropped on the window opens as well.
3. Pick a campaign (`.cam`), TE (`.tac`) or training (`.trn`) save.

![The Command section's Open window](images/command-open.jpg)

The first time a theater's campaign folder is opened, BMS's own files there are copied once into `Campaign\BMS Companion Backup\Command\` in the BMS folder, with a README on restoring them by hand.

## The workspace

| Part | What it holds |
|---|---|
| Toolbar | [[Open…]], [[Save as…]], [[Overwrite…]], [[Undo]], [[Redo]], [[Reload]] (Ctrl+O, Ctrl+S, Ctrl+Z, Ctrl+Y) |
| Identity line | theater, file, version, kind and edits; whether the file is BMS's own; [[Edit BMS's campaign start]] and [[Restore BMS's original]] where they apply |
| Page strip | [[Map]], [[Units]], [[ATO]], [[Objectives]], [[Teams]], [[Campaign]], [[Pilots]], [[Stats]], [[Checks]], [[Files]] |
| Left panel | layers and filters, each with its legend |
| Centre | the map, or the page's own view |
| Right panel | the inspector of whatever is selected |
| Drawer | the page's table, resizable |

Side panels and the drawer fold and resize. Every edit can be undone and redone.

![The Command section's map](images/command-map.jpg)

## The map

The map shows every side: objectives by type and owner, units with their routes, links, front lines and air-defence rings. Symbols are BMS's own icons or the app's symbols; [[Fewer symbols when zoomed out]] keeps it readable. The **BMS chart** style is Falcon BMS's own 2D campaign map, read from the install.

| Tool | Key | What it does |
|---|---|---|
| Select | S | select an item |
| Area | A | select everything in a box |
| Move | M | move a unit or objective |
| Clone | C | clone a unit |
| Link + / Link − | L / K | add or remove a link between objectives |
| Owner | O | give an objective to a team |
| Ruler | R | measure |
| Assign | G | give orders: select battalions or brigades, then click the objective |

[[Find]] searches by name or CampId, [[Save picture…]] saves the map as drawn to a PNG, and a right-click opens a menu for every kind of item (the same lines as a table row's right-click).

## What can be edited

- **Flights**: callsign (any free one of the theater's), mission, the [[Aircraft type]] (any allied squadron flying another type, the flight moved to it), seats and pilots, laser code, fuel, skins; waypoints, with times recalculated from locked points; loadouts per hardpoint, limited to the aircraft's legal stores. [[View in 3D]] opens the jet with that loadout in the Hangar. A store the squadron has none of can still be loaded; it is marked **none in stock**, because BMS may launch the flight without it.
- **Packages, squadrons and ground units**: squadrons with base moves (their flights follow), roster, aircraft type, the 48 pilots and stores (a store set to 0 is saved as set, but the campaign may refill it in a future supply cycle); battalions, brigades and task forces. [[Add…]] on the Units page adds a squadron at an airbase, on a carrier or **off the map**, a flight, a battalion, brigade or task force; clone and delete clean up every reference. **Orders** and **Halt** for ground units; the **NoPlan** and **Set by HQ** planning flags, each with a line on what it does. An air-defence battalion is not offered Reserve, because Falcon BMS turns that order into Air Defense.
  - **Off the map**: the squadron has no airbase in the theater, as BMS keeps its own far-off squadrons. Its flights enter from the map's edge, and NoPlan is set because BMS needs it there.
  - **Missions it takes** (in the squadron's inspector): a bar per role from 0 to 100. BMS passes over a squadron with 0 or 1 for a role. A bar can lower the aircraft's own rating but not raise it. [[Only SEAD]] and [[Back to normal]] set them at once.
  - **NoPlan**: Falcon BMS {{bms}} reads it for squadrons only. Off, BMS may relocate the squadron to another base; on, it never does (a carrier's squadron still moves when the task force falls below half strength). A squadron with no airbase in the theater needs it on to be tasked at all. On a ground unit it changes nothing: **Set by HQ** off is what holds a unit where it is.
- **Bulk operations**: resupply all, full rosters, reset spotting, a team's units to another, every unit of a class to another, air defences on every objective of a type, [[Hold air defence and artillery where they are]] (Set by HQ off for a team's air-defence or artillery battalions, or back to their HQ), **Order brigades** (one order for many brigades of a team, their battalions with them) and **Loose battalions into brigades** (battalions without a brigade gathered into brigades of up to five).
- **Objectives**: in a save, what BMS records (owner, supply, fuel, losses, building damage). A campaign start can be edited in full (name, class, owner, priority, position, links, radar coverage worked out from the terrain, adding and deleting objectives) only after [[Edit BMS's campaign start]].
- **Teams**: stances, name, colour and flag, experience, priorities (below), ground and air actions, air tasking requests and airbase schedules; adding a team.
- **Campaign**: the header (clock, start and end, campaign period, bullseye, TE settings), the squadron list, the territory map shown and painted, events and primary objectives. [[Shift Times]] moves every time in the save later or earlier by days, hours and minutes; the button names the shift and the page shows the clock before and after. A flight's route shifts the same way in its inspector. A flight already in the air is placed where it would be at the new time, at its planned altitude.
- **Pilots**: pilot and callsign usage, with recount and clear.
- **Checks**: one report of ids, references, rosters, objective changes BMS would not read, links, air-defence spots, callsign usage and team settings, each with a [[Fix]] button, and [[Fix all]].
- **Stats** per team and type.
- **Files**: the theater's campaign database files as tables: `Stations+Ils.dat` (out-of-band frequencies in red, each ILS slot named by its runway end), `RadioMap.dat`, `TePlanes.lst`, `TeUnits.lst`, `TeNavalUnits.lst`, `InvalidAcTypes.XML`, every `MissionData_*.xml` and `CampObjData.XML`. `MissionData` opens in plain words (below). Edits wait until [[Save]]; [[Read again]], [[Add row]], [[Delete row]] and [[Restore BMS's original]] are on the page.

Units and objectives can be exported with [[Export CSV…]].

### What BMS's planner works from {#cmdplanning}

Three pages set what the campaign's headquarters goes for.

**Team priorities.** Teams → **What <team> attacks first** lists the target types, unit types and mission types with their names, each with a bar from 0 to 100. BMS scores every mission it considers with them: 0 rules a target or a mission type out, 100 puts it first. [[Reset to the start's values]] puts back what the campaign's start has.

![Team priorities](images/command-priorities.jpg)

**MissionData in plain words.** Files → `MissionData_*.xml` shows one mission per row: how many aircraft, how high, how far apart, which escort and so on. Choose the team at the top. **Default** counts for every team without values of its own; [[Copy Default to <team>]] gives a team its own, and what differs from Default is shown in amber. The full table is there under [[Every value of the file]].

![MissionData in plain words](images/command-missiondata.jpg)

> CAUTION: A `MissionData` file belongs to the theater, not to one save: a change counts in every campaign that uses it. [[Restore BMS's original]] puts it back.

**PAKs** (primary areas of knowledge). A PAK is a city of high priority with every objective that answers to it, and BMS plans its campaign by them. They are drawn by the map's [[PAKs]] layer and listed on Campaign → **PAKs**, with each team's priority for each one:

- **Headquarters**: BMS works the priority out by itself;
- **Set by the player**: added to the score of every air mission against a target there; 0 allows none;
- **Set by an event**: what the headquarters works from.

![PAKs on the map](images/command-paks.jpg)

The page also shows the theater's `.pak` file. BMS reads it only to know which PAK a click in its own Tasking priorities window means, and every campaign of the folder shares it. [[Fill it from this campaign]] works it out again, and [[Paint it]] changes it by hand.

![The Units page](images/command-units.jpg)

![The Checks page](images/command-checks.jpg)

## Saving safely

1. Press [[Save as…]]. Saving as a copy is the default: the name offered is `<name> (edited)` beside the original (for a file named like BMS's own, `Edited <name>`), at most 39 characters. Companion files (`.ini`, `.twx`, `.fmap` and the others) are copied with it, and the program asks before replacing any file.
2. To write over the open file instead, press [[Overwrite…]]. It always asks first, works only for your own saves, and is refused when the file changed on disk since it was read.
3. In BMS, load the copy you saved.

**BMS's own files are only saved as a copy.** Campaign starts, the TEs and trainings that ship with BMS and add-on missions are recognised from the install itself (by name, by their dates and by the backup record), never from a list shipped with the app. A file of your own taken for BMS's can be claimed with [[This file is mine]], and given back with [[Not mine after all]].

**Campaign starts.** [[Edit BMS's campaign start]] writes a start in place only once its backup copy is there; [[Restore BMS's original]] puts it back. The page warns which saves use that start, since editing a start's objectives in place affects them.

> WRITES: The Command section writes `.cam`, `.tac` and `.trn` saves, the theater's campaign database files and its `.pak` file. Every file is written the way Falcon BMS's own save writes it, read back and verified before it replaces the old one, and a file saved without edits is identical to the original. BMS's files are copied once into `Campaign\BMS Companion Backup\Command\` with a README and a backup record; after a Falcon BMS update the copies are refreshed and the earlier ones kept in `Older copies`.
