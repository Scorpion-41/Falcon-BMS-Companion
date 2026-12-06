# The Command section: campaign editor {#command}

The Command section edits Falcon BMS campaigns, TEs and trainings and the theater data they use. It is part of the PC window only: a rail entry between Mission and Reference, shown while the window reads Falcon BMS on that PC. A window linked to another PC does not show it.

> CAUTION: The Command section is new. Keep a copy of a campaign you value before editing it, and report anything unexpected on the project's GitHub page or in the forum thread, with the save and what you did.

## Opening a file

1. Open [[Command]] in the rail.
2. Press [[Open…]]. Every theater's campaign folder is listed, newest first, with campaign starts and BMS's own files marked; [[Show BMS's own files (starts, shipped TEs and trainings)]] hides or shows them. Recent files are listed too. [[Browse…]] opens Windows' file dialog, and a file dropped on the window opens as well.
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

- **Flights**: callsign, mission, the [[Aircraft type]] (any allied squadron flying another type, the flight moved to it), seats and pilots, laser code, fuel, skins; waypoints, with times recalculated from locked points; loadouts per hardpoint, limited to the aircraft's legal stores.
- **Packages, squadrons and ground units**: squadrons with base moves (their flights follow), roster, aircraft type, the 48 pilots and stores (a store set to 0 is saved as set, but the campaign may refill it in a future supply cycle); battalions, brigades and task forces. [[Add…]] on the Units page adds a squadron at an airbase or carrier, a flight, a battalion, brigade or task force; clone and delete clean up every reference. **Orders** and **Halt** for ground units; the **NoPlan** and **Set by HQ** planning flags, each with a line on what it does. NoPlan is BMS's 2D squadron **relocate** switch the other way round: on, BMS never moves the squadron to another base (a carrier's squadron still moves when the task force falls below half strength), and a squadron with no airbase in the theater needs it to be tasked at all. Missions are planned from a squadron either way. On a ground unit NoPlan changes nothing in Falcon BMS {{bms}}; **Set by HQ** off is what holds a unit where it is.
- **Bulk operations**: resupply all, full rosters, reset spotting, a team's units to another, every unit of a class to another, air defences on every objective of a type, and [[Hold air defence and artillery where they are]] (Set by HQ off for a team's air-defence or artillery battalions, or back to their HQ).
- **Objectives**: in a save, what BMS records (owner, supply, fuel, losses, building damage). A campaign start can be edited in full (name, class, owner, priority, position, links, radar coverage worked out from the terrain, adding and deleting objectives) only after [[Edit BMS's campaign start]].
- **Teams**: stances, name, colour and flag, experience, priorities, ground and air actions, air tasking requests and airbase schedules; adding a team.
- **Campaign**: the header (clock, start and end, campaign period, bullseye, TE settings), [[Shift Times]] for every time in the save (days, hours and minutes in their own boxes, each with arrows, the wheel and the arrow keys, presets, Later or Earlier; the button names the shift and the page shows the clock before and after; a flight's route shifts the same way in its inspector), the squadron list, the territory map shown and painted, events, primary objectives.
- **Pilots**: pilot and callsign usage, with recount and clear.
- **Checks**: one report of ids, references, rosters, objective changes BMS would not read, links, air-defence spots, callsign usage and team settings, each with a [[Fix]] button, and [[Fix all]].
- **Stats** per team and type.
- **Files**: the theater's campaign database files as tables: `Stations+Ils.dat` (out-of-band frequencies in red, each ILS slot named by its runway end), `RadioMap.dat`, `TePlanes.lst`, `TeUnits.lst`, `TeNavalUnits.lst`, `InvalidAcTypes.XML`, every `MissionData_*.xml` and `CampObjData.XML`. Edits wait until [[Save]]; [[Read again]], [[Add row]], [[Delete row]] and [[Restore BMS's original]] are on the page.

Units and objectives can be exported with [[Export CSV…]].

![The Units page](images/command-units.jpg)

## Saving safely

1. Press [[Save as…]]. Saving as a copy is the default: the name offered is `<name> (edited)` beside the original (for a file named like BMS's own, `Edited <name>`), at most 39 characters. Companion files (`.ini`, `.twx`, `.fmap` and the others) are copied with it, and the program asks before replacing any file.
2. To write over the open file instead, press [[Overwrite…]]. It always asks first, works only for your own saves, and is refused when the file changed on disk since it was read.
3. In BMS, load the copy you saved.

**BMS's own files are only saved as a copy.** Campaign starts, the TEs and trainings that ship with BMS and add-on missions are recognised from the install itself (by name, by their dates and by the backup record), never from a list shipped with the app. A file of your own taken for BMS's can be claimed with [[This file is mine]], and given back with [[Not mine after all]].

**Campaign starts.** [[Edit BMS's campaign start]] writes a start in place only once its backup copy is there; [[Restore BMS's original]] puts it back. The page warns which saves use that start, since editing a start's objectives in place affects them.

> WRITES: The Command section writes `.cam`, `.tac` and `.trn` saves and the theater's campaign database files. Every file is written the way Falcon BMS's own save writes it, read back and verified before it replaces the old one, and a file saved without edits is identical to the original. BMS's files are copied once into `Campaign\BMS Companion Backup\Command\` with a README and a backup record; after a Falcon BMS update the copies are refreshed and the earlier ones kept in `Older copies`.

![The Checks page](images/command-checks.jpg)
