# Troubleshooting and FAQ {#troubleshooting}

## Connection

| Symptom | What to do |
|---|---|
| "timed out", or the link lamp says [[NO LINK]] | Is BMS Companion running on the BMS PC? Allowed through the firewall ([[ALLOW THROUGH WINDOWS FIREWALL]])? Same network, not guest Wi-Fi? Enter the address by hand on the device. |
| "connection refused" | Nothing listens on the port: BMS Companion is closed on the BMS PC, or its network port was changed (set the same port on the devices). |
| "Port 47474 is in use" on the server page | Another program uses the port, often an old `BMSCompanionBridge.exe` from version 1.2: exit it from its tray icon and delete it. Or choose another port in the settings and on the devices. |
| The browser says it is too old | Update to Safari 18.2 or newer, or use a current Chrome, Edge or Firefox. |
| The browser page does not load | Browser access off, wrong address or port, or the firewall key not pressed. |
| Nothing happens when starting BMS Companion | It is already running: look for its tray icon. A second start brings the running window forward. |
| The Planner says the device is not linked | Link it in Setup → [[CONNECTION]] ([[FIND BMS PC]]): the Planner works through the PC. |

## Mission data

| Symptom | What to do |
|---|---|
| Brief → Briefing is empty | Press PRINT in BMS; check that Briefing Output to File is ticked and HTML Briefings unticked; if the briefing folder is redirected, start BMS so its real path can be read. In Planner mode, press [[Populate from Planner]]. |
| Steerpoints not on the map before 3D | Save the campaign or TE, then PRINT: the route comes from the mission file BMS writes beside the save, or the save, once it matches the briefing. In 3D positions come from shared memory. |
| No live traffic (no other aircraft on the map or the AWACS page) | In 3D the map's **NO LIVE TRAFFIC** notice says which link is missing, each with a lamp: **Telemetry in the cfg** (the two cfg lines of {{ref:livetraffic}} in `Falcon BMS User.cfg`, then restart BMS), **BMS in 3D** and **ACMI recording (F)** (press F in the cockpit, or switch ACMI Recording on in the BMS Launcher: BMS streams only while it records). Its [[SETUP ›]] key opens Setup → Falcon BMS → [[LIVE TRAFFIC]], whose lamps are the cfg telemetry, the Launcher's ACMI Recording switch and the **Stream** (the PC's connection to BMS's stream). In multiplayer the host must allow the stream. |
| No enemy aircraft on the map | Hostile contacts are off by default: Setup → Preferences → [[OPTIONAL FEATURES]] → [[Show hostile contacts (live)]], then the map's [[Hostiles]]. |
| Plan has no Planner page | The app is in BMS briefing mode: on the Plan bar press [[PLANNER]], then [[PRESS AGAIN]]. |
| The [[BRIEFING PAGES]] card or [[RUN HTML BRIEFING]] is missing from Plan → Kneeboards | The app is in Planner mode: the Planner's [[Upd Kneeboard]] makes the cockpit pages there. Switch the source to [[BMS BRIEFING]] to have the pages made at PRINT. |
| PRINT makes no briefing pages | Is [[Make the pages when you press PRINT]] on (Plan → Kneeboards → [[BRIEFING PAGES]])? Is BMS Companion running on the BMS PC, in BMS briefing mode? [[MAKE THE PAGES NOW]] makes them at once and says why when it cannot. |
| The card says "Page n holds other pages now" | The printer, HTML Briefing or another tool wrote that page after the briefing pages. [[MAKE THE PAGES NOW]] puts the briefing's back. |
| My own EZBoards pages are overwritten | Move the briefing pages to another page, or turn [[Make the pages when you press PRINT]] off ({{ref:briefpages}}). |
| Kneeboard pages do not show in the cockpit | BMS reads the pages as you enter the cockpit: leave and enter again. The 3D pilot model must be on. The printer names the folder it writes to. |
| Lines or PPTs from an old mission stay on the HSD | Clear them once on the Planner's DTC page (Clear All on the Lines and PPT tabs) and [[Save to DTC]], then LOAD in BMS. |
| The jet flies the old route after Save to DTC | In BMS's DTC window press LOAD, then SAVE, before TAKEOFF. |
| The MFD glass says the export is off | Falcon BMS Launcher, main page: Export RTT Textures → Enable, then restart BMS ({{ref:rtt}}). |
| MFD buttons do nothing | BMS runs as administrator and BMS Companion does not: run both with the same rights. |
| Fly → Radio is empty or missing | Turn on debug mode in the Launcher and tick Display Radio Subtitles in BMS ({{ref:debuglog}}). |

## Maps and display

| Symptom | What to do |
|---|---|
| The map is too busy | Map style **Dark**; landmarks: Towns → **Mission**, **Cities** or **Off**; provinces off. |
| The satellite map shows clouds or seams | That is the sim's own ground texture, as BMS ships it. Use Relief or Chart. |
| The deep zoom levels do not load | They are drawn by the BMS PC: link the device. Without the PC the built-in levels are shown enlarged. |
| The PC window is slow | [[GRAPHICS]] card (Setup → Preferences on the PC): try Renderer **OpenGL** (restart), and [[Go easy on this machine]]. |
| Text too small or too large | Setup → [[DISPLAY]] → Text size, on every device; on the PC also Ctrl +, Ctrl − and Ctrl 0. |
| The app is too dark or too bright | Setup → [[DISPLAY]] → Appearance ({{ref:display}}). |

## Theaters

| Symptom | What to do |
|---|---|
| A theater of your Falcon BMS is not in the theater picker | The app does not ship it: Setup → Falcon BMS → [[THEATERS]] → [[IMPORT]] ({{ref:theaters}}). The device must be linked to the PC. |
| An imported theater's map has no borders | Its row says [[borders left out]]: none of its airfields matched a real airport, so the importer could not place borders safely. Towns, airfields and charts are still there. |
| An imported theater shows a wrong chart or a misplaced border | Press [[SAVE LOG…]] on its row and attach the zip to a report. |
| An imported theater is marked [[CHANGED SINCE]] | Its files changed after the import (a new version of the theater): press [[IMPORT AGAIN]]. |
| A field's frequency is not the one you expected | With the PC linked, the app reads your installation's `Stations+Ils.dat`, edits included; without it, the app's own figures for Falcon BMS {{bms}}. |

## Questions

**Does it cost frame rate?** No: the PC program reads BMS's shared memory and files and sends plain data, never screen captures.

**Does it need the internet?** Only to check for updates. Maps, charts and the reference are in the app or drawn by the PC from BMS's own files.

**Is it a cheat in multiplayer?** No: hostile contacts from the live feed are off by default ({{ref:optins}}) and held back whenever other pilots are online, unspotted enemy sites never leave the PC, and the map shows only the threats your briefing names and your PPTs.

**Can I use it without Falcon BMS running?** Yes: Reference with its Handbook, and the ground charts, work offline on every device. The Planner and the Command section read BMS's saved files and work with BMS closed.

**Which Falcon BMS versions are supported?** Only the current one, Falcon BMS {{bms}}.

**Where are my settings?** On the PC in `%APPDATA%\BMS Companion`; an update keeps them. Each browser and Android device keeps its own device settings; the Mission section's choices are shared through the PC.

**Where did Media, Config, the Cockpit section and About go?** The table in {{ref:moved}} lists every page that moved in version 1.5.

**Do I still need EZBoards?** No. The app makes the briefing pages itself, and needs no .NET runtime. A set of pages you made for EZBoards keeps working if you run EZBoards yourself ({{ref:briefpages}}).

## When reporting a problem

1. Note the version: About (Setup → Help), or the Home page's foot. A device linked to a PC of another version shows the PC's own version in Setup.
2. On the PC, the program's error log is `%APPDATA%\BMS Companion\error.log`. An imported theater's row has [[SAVE LOG…]].
3. Report it on the project's GitHub page (Issues) or in the Falcon BMS forum thread, with what you did, what you expected and, for the Command section, the save. Look through a log or a save first: they can hold your callsign, your Windows user name and folder paths.
