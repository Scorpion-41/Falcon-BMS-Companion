# The Mission section {#mission}

The Mission section is the live part of the app: what the PC reads from Falcon BMS, on every device. On the rail it is three sections under one **MISSION** bracket, in the order a mission is flown:

| Section | Pages | For |
|---|---|---|
| **Plan** | [[PLANNER]] (Planner mode only), [[KNEEBOARDS]], [[WEATHER MAKER]] | getting the mission ready: the Planner, the cockpit kneeboards, weather of your own (chapters {{chap:plan}} and {{chap:planner}}) |
| **Brief** | [[BRIEFING]], [[COMMS]], [[WEATHER]], [[COCKPIT PAGES]], [[FILES]] | reading the mission before you step: the briefing and fuel plan, the comm ladder, the weather it flies, the kneeboard pages BMS will show, files of the BMS PC (chapter {{chap:brief}}) |
| **Fly** | [[DASHBOARD]], [[MAP]], [[TAXI]], [[RADIO]], [[AWACS]] | in the jet: your own cards, the mission map, the ground chart, the radio calls, the optional GCI console (chapter {{chap:fly}}) |

On a narrow screen [[WEATHER MAKER]] reads [[WX MAKER]] and [[COCKPIT PAGES]] reads [[COCKPIT]]. [[FILES]] can be hidden (Setup → Preferences → [[PAGES AND SHORTCUTS]]); [[RADIO]] shows by itself while the PC has a debug log ({{ref:radio}}); [[AWACS]] is an optional feature ({{ref:optins}}).

## The mission bar {#missionbar}

Every mission page has the same bar across its top:

- the section's name (PLAN, BRIEF or FLY) and its pages as keys, the page on show with a brass bar under it;
- the **BMS lamp**: [[BMS OFF]], [[BMS 2D]] (BMS's 2D screens) or [[BMS 3D]];
- the **link lamp**: [[NOT LINKED]], [[LINK…]] while connecting, then green [[LINK]] on a phone, tablet or browser, [[THIS PC]] in the BMS PC's own window or [[LAN]] on a PC that is a client of another; [[NO LINK]] in red when the link is lost, with the reason under the mouse;
- the Zulu clock while BMS is in 3D, and a search key.

What the bar says about the mission's source depends on the section:

- **Plan** shows the source line and the [[SOURCE]] switch ({{ref:modes}}).
- **Brief** and **Fly** show a small tag: [[BMS]] in BMS briefing mode, [[PLANNER]] in Planner mode ({{ref:modes}}). A tap on it shows the source line; in Brief it also offers [[OPEN PLAN]], which takes you to Plan to change it. Fly's tag only informs.

![The Plan bar with the SOURCE switch](images/mission-bar.jpg)

## Two modes: BMS briefing mode and Planner mode {#modes}

The [[SOURCE]] switch on the Plan bar (also Setup → [[PREFERENCES]] → [[MISSION SOURCE]]) decides where every mission page gets its data: Dashboard, Map, Taxi, Briefing, Comms, Weather, AWACS, Kneeboards and the VR boards. Its two keys name what fills the Mission section: [[BMS BRIEFING]] is **BMS briefing mode** (filled from the briefing BMS prints), [[PLANNER]] is **Planner mode** (filled from the Planner). Up to version 1.5.0 the app called them EZBoards mode and WDP mode. The choice is kept on the PC, so every device shows the same source. The source line beside it says where the data comes from, for example "BMS briefing · printed 22:40" or "Planner · populated".

| | BMS briefing mode (the default) | Planner mode |
|---|---|---|
| Pick it when | you plan in BMS and want the app to follow BMS's briefing | you plan in the Planner (WDP) and want the app to show that plan |
| What fills the mission pages | the briefing BMS prints when you press PRINT, and your cartridge | the flight opened in the Planner and your cartridge as saved, when you press [[Populate from Planner]] |
| Cockpit kneeboards | the app's briefing pages, made at every PRINT ({{ref:briefpages}}); the Kneeboard printer adds pages of your own beside them | the Planner's [[Upd Kneeboard]]; the pages made at PRINT and HTML Briefing are paused |
| The Planner page | not offered: Plan has no Planner key | the first page of Plan |

Each mode shows only what works in it. In Planner mode the Kneeboards page has no [[BRIEFING PAGES]] card and no [[RUN HTML BRIEFING]]; in BMS briefing mode Plan has no Planner page, and a link to the Planner opens Plan → Kneeboards instead.

When BMS printed a briefing of the same flight that you populate, Planner mode shows exactly that printed briefing, so one flight reads the same in both modes.

> NOTE: Planner mode updates only when you press [[Populate from Planner]]. Before the first Populate, the mission pages say **Not populated yet**, with the three steps (Open mission…, Save to DTC, Populate from Planner) and [[OPEN THE PLANNER]], or [[POPULATE]] when the Planner already has a flight open. After changing the plan, press [[Populate from Planner]] again.

![Planner mode before the first Populate](images/mission-wdp-notpopulated.jpg)

### Switching the source

1. On the Plan bar, press the position you want: [[BMS BRIEFING]] or [[PLANNER]].
2. The key now reads [[PRESS AGAIN]], and the line under it says what will happen, for example "SWITCH TO PLANNER · CLEARS PLANNER LEFTOVERS · PRESS AGAIN".
3. Press it again within four seconds. The switch takes effect at once on every device, and can be reversed at any time. The last Populate stays on the PC and your setting for the briefing pages is kept.

Setup → Preferences → [[MISSION SOURCE]] switches the same way.

### Each mission starts clean

Falcon BMS keeps lines, PPTs, targets and nav offsets in the cartridge until something overwrites them, so an earlier mission's points would show on the next one's map. BMS Companion removes them silently when a new mission begins (a PRINT of another flight in BMS briefing mode; another flight opened or populated in Planner mode) and at a switch of source:

- from the cartridge and the TE's mission file, whatever the Planner saved for an earlier flight and is still unchanged;
- at a switch of source, also the other source's cockpit kneeboard pages from an earlier flight, which get BMS's own pages back.

Anything BMS or you changed since is kept.

> WRITES: These clean-ups write your cartridge (`User\Config\<callsign>.ini`) and the TE's own mission file directly, with no backup, the way the Planner writes them (chapter {{chap:writes}}).

## Sync between devices {#sync}

The Mission section follows you between the PC, the browser and Android. Change something on the PC, move to the tablet, and it continues where you left off.

- Settings and choices (map style and layers, weather view, Taxi, fuel plan, kneeboard view, target pictures, Files) are kept on the PC, the last change winning.
- The Planner's work on a flight (DataCard boxes, Briefing text, Performance, attack inputs, unsaved DTC edits), the open flight and seat, the Upd Kneeboard plan and the Steps are kept on the PC too.
- Where you were (section, page, Planner page, open window) is taken over only when you switch to a device, never while you use it.
- A box being typed in is never overwritten.
- The design, paper and page number of the briefing pages are the PC's own, so they are the same for every device.
- What stays per device: the Dashboard layout, the look and the text size ({{ref:display}}), and the hardware options.
