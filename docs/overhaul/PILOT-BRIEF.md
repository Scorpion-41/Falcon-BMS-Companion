# BMS Companion: the pilot's handbook brief

Written 2026-12-06 for a design advisor reviewing the UI overhaul (`docs/overhaul/OVERHAUL-PLAN.md`).
It describes BMS Companion 1.4.5 as a Falcon BMS pilot meets it, feature by feature, and the evening a pilot spends with it.
It assumes nothing: the reader has never seen the app, nor necessarily flown Falcon BMS.

**How to use this brief.** Read Part 1 (who the pilots are and what Falcon BMS gives them) and Part 2 (the two mission modes) first: everything else depends on them.
Part 3 is the new structure in one page. Part 4 is the complete inventory, section by section.
Part 5 says when each feature is used and with which hands. Part 6 walks eleven real evenings through the new structure.
Part 7 lists what pilots have actually reported. Part 8 is the constraints the overhaul must respect. Part 9 suggests what to look at.

**Conventions.**
- A **button or label** as the app shows it is in bold or quoted.
- `Code` is a file, folder or value in a file.
- "Plan → Kneeboards" is a path through the new structure (rail section, then page).
- **BMS** always means Falcon BMS 4.38.2, the flight simulator. **The app** is BMS Companion.
- Phases of the evening are lettered (a) to (h) as in Part 5.
- "Reads" and "writes" refer to files in the Falcon BMS installation unless stated otherwise.

---

## Contents

1. The setting
2. The two mission modes
3. The new structure at a glance
4. The complete inventory
5. When each feature is used, and with which hands
6. Scenario walkthroughs
7. What pilots have reported
8. Design constraints
9. What to look at in the review

Appendix A. What exists on which platform
Appendix B. How each section adapts to the screen

---

# Part 1. The setting

## 1.1 Who the pilots are

Falcon BMS is a free, community-built F-16 simulator (with a flyable F-15C and many AI aircraft) running on the old Falcon 4.0 engine, rebuilt over twenty years.
Its users are hobbyists who want a study-level jet: they learn the real Dash-1 and Dash-34 procedures, fly with a real-style HOTAS, and talk on simulated radios.
The current version, and the only one the app supports, is **4.38.2**.

| Kind of pilot | What they fly | What they need from the app |
|---|---|---|
| **Campaign pilot, single player** | BMS's dynamic campaign: a war runs by itself, the pilot takes one flight a night from the Air Tasking Order (ATO). Korea (KTO) is the base theater; add-on theaters are the Balkans, Hellas (Greece), Israel, the Falklands, MidEast and several Korea variants. | The briefing in readable form, the route and threats on a map, the ground chart of the departure field, the kneeboard in the cockpit, the fuel plan, a way to plan the attack precisely (the Planner). |
| **TE and training pilot** | Tactical Engagements (TEs, `.tac`): hand-made scenarios, BMS's own or the community's; BMS's training missions (`.trn`). | The same as the campaign pilot, plus making weather and editing TEs. |
| **Multiplayer pilot** | Squadrons (virtual wings) fly together on a host's campaign or TE, often weekly, with a flight lead, wingmen, sometimes a human AWACS or GCI controller. | The same mission on every member's devices; a flight lead's planning (DTC, lines, PPTs, kneeboards) done in good time; nothing that counts as cheating (hostile contacts are off by default). |
| **VR pilot** | A headset (Quest, Pico, Index, Reverb…) with **OpenKneeboard** (OKB), a separate program that floats web pages and documents as kneeboards inside the cockpit. | Kneeboard boards that are readable at a glance, turned by a bound button (there is no mouse in VR), and correct for this flight. Some use a tablet in passthrough, or a drawing tablet's pen through OKB. |
| **Tablet-on-the-knee pilot** | A 2D monitor or VR with passthrough, an Android tablet or iPad strapped to the leg or on a stand. | A live moving map, the briefing, comms and the taxi chart in reach of one hand, readable in a glance. |
| **Second-monitor pilot** | One PC, BMS full screen on the main monitor, the app on a second monitor or a small touch screen. | The same live pages, driven with the mouse or touch between sim inputs. |
| **Campaign maker** | Builds or tunes campaigns and TEs (formerly with Mission Commander, a separate editor). | The Command section: a campaign editor on the PC. |
| **Theater maker or add-on user** | Installs community theaters the app does not ship. | Theater import. |

Typical pilot traits that matter for design:
- They are adults, often ex-military or aviation enthusiasts, many 35 to 65 years old, reading small text at arm's length.
- They value precision and authenticity (BMS's own figures, the real procedure wording) and dislike anything "gamey" or childish.
- They fly in a dim room, often at night, with a dark cockpit view; a bright UI ruins night adaptation and VR passthrough.
- They switch between "desk mode" (planning with a mouse, long sessions, dense information welcome) and "cockpit mode" (hands on HOTAS, a glance only).
- Many are not native English speakers (the forum has Japanese, Korean, Greek, German, Dutch, French, Italian, Spanish pilots).
- They read the BMS manuals and the forum; they will report precisely what confused them.

## 1.2 What Falcon BMS itself gives them

A pilot's evening in BMS goes through BMS's own screens. The app has to fit around them, not replace them.

### The 2D screens (before flight)

| BMS screen | What the pilot does there | What it leaves on disk that the app reads |
|---|---|---|
| **Campaign / TE / Training selection** | Picks a theater (the BMS Launcher or the theater list), a campaign start, a TE or a training, or loads a save. | The save: `<campaigndir>\<name>.cam` (campaign), `.tac` (TE), `.trn` (training). |
| **The 2D map and ATO** | Sees the war, the packages and flights of the Air Tasking Order, picks a flight and seat. | Nothing until saved. |
| **Mission planning (2D)** | Moves steerpoints, sets the loadout, the flight's formation. | Saved into the campaign save. |
| **The DTC window** (Data Transfer Cartridge) | Sets targets, lines, PPTs (pre-planned threats), radios, IFF, EWS chaff/flare programs, HARM tables, laser codes; **LOAD** reads the cartridge, **SAVE** writes it. | The cartridge `User\Config\<callsign>.ini`, and for campaign saves the mission file `<save>.ini` beside the save (targets, lines and PPTs live there in 4.38.2). |
| **Weather screen** | Picks the weather model: Probabilistic, Deterministic (one of four types: Sunny, Fair, Poor, Inclement) or Map Model (a weather map, `.fmap`). **SAVE WTH** in a TE. | `<save>.twx` (the model and type tables), `<save>.fmap` (its copy of the map). |
| **Briefing screen** | Reads the mission briefing. **PRINT** writes it to a text file. | `User\Briefings\briefing.txt` (CRLF text, needs "Briefing Output to File" in the Launcher). |
| **TAKEOFF** | The button at the bottom right of the 2D screens (its tooltip says "Fly") that enters the 3D cockpit. | BMS may write a campaign save at this point. |

### The 3D cockpit (in flight)

| Cockpit element | What it is | What the app gets from it |
|---|---|---|
| **HUD, MFDs, DED, ICP, HSD** | Head-up display; two Multi-Function Displays (each with 20 buttons, the OSBs, and BRT/GAIN/SYM/CON rockers); the Data Entry Display (5 lines of 26 characters) typed with the ICP keypad; the HSD (horizontal situation display) on an MFD. | Shared memory: position, heading, speed, fuel, steerpoints, DED and PFL text with highlights, OSB labels, RWR contacts, TACAN, radios. With "Export RTT Textures" on, the MFD pictures themselves. |
| **The cockpit kneeboard** | The pilot model's kneeboard, two pages (left and right knee) at a time, turned with keys. It shows sixteen texture files per aircraft: `KoreaObj\7982.dds` to `7997.dds` for the F-16 (left half = left knee, right half = right knee), `1403-1418.dds` for the F-15C (right leg only). BMS reads them when the pilot enters the cockpit. | The app reads and writes those page files. |
| **Radios** | Simulated ATC, AWACS, tanker and flight radio calls, voiced, with optional subtitles. | With debug mode and "Display Radio Subtitles" on, every subtitle is written to `User\Logs\<date>_xlog.txt`, which the app follows. |
| **ACMI recording** (key F) | Records the flight in Tacview's format. While on, BMS's built-in Tacview real-time server streams every aircraft, ship and ground unit. | The app connects to that stream (TCP 42674) for traffic, AWACS picture, carrier positions. |
| **Screenshots** | A key saves a picture to `User\Pictures`. | The app lists and shows them. |

### What BMS does not give, which is why the app exists

- **The briefing is a long text screen** in 2D only; nothing of it is visible in the cockpit except what the pilot printed onto the kneeboard.
- **No moving map** for anything but the jet's own HSD; no tanker or AWACS track drawn anywhere; no picture of the whole flight plan with threats.
- **No airfield diagrams** in the cockpit; BMS ships some charts as PDFs/pictures in its Docs folder, not for every field, and not live.
- **No kneeboard maker of its own**: the community uses EZBoards (by Logic, a separate download that turns the printed briefing into kneeboard pages) and UOAF's HTML Briefing tool (html_brief); WDP (Weapon Delivery Planner, by Falcas) was the standard precise planner and its own kneeboard printer, but it was made for older BMS versions and is no longer maintained for 4.38.
- **No way to see the cockpit's MFDs, DED or RWR on a second screen**, except BMS's own RTTRemote tool.
- **No campaign editor**: Mission Commander was the community tool; it is not maintained for 4.38.
- **No offline reference** of every airfield, frequency, weapon, threat and RWR symbol across theaters; pilots dig through PDFs.

## 1.3 The hardware set-ups

Every set-up has one **BMS PC**: the Windows PC that runs Falcon BMS. BMS Companion for Windows must run there: it reads the sim and serves every other device on the home network (one port, 47474).

| Set-up | Devices | What each device does | Notes |
|---|---|---|---|
| **BMS PC alone** | One PC, one or two monitors | The app's window ("full app") on a second monitor, or beside a windowed BMS, or alt-tabbed. F11 gives borderless full screen; a pin keeps it on top. | Mouse and keyboard. While flying, the pilot's hands are on HOTAS; the second monitor is glanced at. A small second touch screen is common. |
| **BMS PC + Android tablet or phone** | PC + tablet on the knee or a stand | PC: the program runs as a **server page** (a light status page) or the full app. Tablet: the full Android app, linked to the PC (Setup → Find BMS PC). | The most common "pilot" set-up. Finger only. Reference works offline on the tablet. |
| **BMS PC + iPad/iPhone or any browser** | PC + iPad (or Mac, Chromebook, a TV) | Browser version: the whole app as WebAssembly, loaded from the PC (`http://<pc>:47474`, QR code on the server page). "Add to Home Screen" gives a full-screen icon. | Needs Safari 18.2+, Chrome/Edge 119+, Firefox 120+. Each browser keeps its own device settings. |
| **BMS PC + client PC or laptop** | Two PCs | The laptop runs BMS Companion for Windows as a **client** ("On another PC" / "Is Falcon BMS on another PC?"), the full app, with mission data from the BMS PC. | A laptop beside the cockpit, or a second seat for an AWACS controller. The Command section is not shown on a client. |
| **VR headset + OpenKneeboard** | PC + headset | OKB, on the BMS PC, shows **VR boards**: web pages the PC serves at `http://localhost:47474/kneeboard/<n>`, one OKB tab each. | No mouse; a bound HOTAS or keyboard button turns OKB's pages. The boards are drawn as paper (day or night). Some VR pilots also use a tablet in passthrough. |
| **Reference only** | A phone or tablet, no PC | The Android app with its bundled data: airfields, ground charts, threats, arsenal, cockpit handbook, tools. | No live data, no Planner, no deep map zoom. |

Any mix works at once: a PC window, a tablet on the knee, an iPad for a friend acting as AWACS, and two VR boards.

**The PC program has two faces in one window**, remembered between runs:
- the **server page**: light, little memory, status tiles, connect devices (QR code), setup checklist, BMS settings, activity log, start-up options;
- the **full app**: every section. The rail's **Server** button and the server page's **Open the full app** switch between them.

## 1.4 Where the app's data comes from

| Source | What it is | What the app takes from it | Needs |
|---|---|---|---|
| **Shared memory** | BMS's published memory areas (FlightData, FlightData2, OSB data, StringData) | The jet: position, heading, speed, altitude, fuel (totalizer), steerpoints in 3D, DED/PFL text and highlights, OSB legends, RWR, TACAN, radios, voice helpers (departure/arrival/tanker/AWACS names), magnetic variation, sun position. | BMS running; most only in 3D. |
| **RTT textures** | BMS's render-to-texture export | The MFD pictures for the live MFD card. | Launcher: Export RTT Textures = Enable. |
| **The printed briefing** | `User\Briefings\briefing.txt` | The whole briefing in EZBoards mode: mission, package, steerpoint table, comm ladder, threats, weather, ROE, emergency procedures. | PRINT pressed; Launcher: Briefing Output to File on, HTML Briefings off. |
| **The cartridge** | `User\Config\<callsign>.ini` | Targets, lines, PPTs, radios, laser codes, bingo, EWS, IFF, HARM, nav offsets (the attack). | DTC SAVE in BMS, or Save to DTC in the Planner. |
| **The mission file** | `<campaigndir>\<SaveFile>.ini` beside each save | BMS's route before 3D; targets, lines and PPTs BMS's DTC LOAD reads. | Written by BMS at saves. |
| **The campaign save** | `.cam`, `.tac`, `.trn` | Every flight, package, squadron, unit, objective, team; waypoints; spotted air defences; tanker/AWACS tracks; teams' stances. | Read whole by the PC, read only (except the Command section). |
| **Weather files** | `<save>.twx`, `.fmap` maps | Mission weather, weather on the DataCard, Sun & Moon date. | Weather saved in BMS. |
| **The Tacview real-time stream** | BMS's built-in server, port 42674 | Every other aircraft, ships (carriers), ground units, SAMs, weapons. | `set g_bTacviewRealTime 1` in the cfg, and ACMI recording on (F) in 3D; in multiplayer the host allows it. |
| **The debug log** | `User\Logs\<date>_xlog.txt` | Every radio subtitle: the Radio page, the radio strip, automatic taxi selection. | Debug mode in the Launcher; "Display Radio Subtitles" in BMS. |
| **BMS's install files, read at run time** | Terrain height map, photoreal textures, moving-map pictures, 2D campaign map, 3D models, `Stations+Ils.dat`, class tables, key files | Deep map zoom (drawn by the PC), BMS chart styles, target pictures (drawn from 3D models), live frequencies, MFD key bindings. | The PC; nothing is downloaded from the internet. |
| **The bundled data** | Generated from BMS's files by the project's extractor and shipped in the app | Every theater's airfields, runways, frequencies, ground charts (1,968 airfields), map tiles (z2-z4), aircraft, stores, threats, RWR/HARM tables, HOTAS, checklists, brevity. | Nothing: works offline on every device. |
| **Imported theaters** | Built on the PC from the pilot's own install | The same data for a theater the app does not ship. | Setup → Falcon BMS → Theaters → Import. |

The app sends plain data, never screen captures (except the MFD pictures), so it costs no frame rate in BMS.

## 1.5 Words the advisor will meet

| Term | Meaning |
|---|---|
| ACMI | BMS's flight recording; while on, it also feeds the live Tacview stream. Key F in 3D. |
| ALIC | The HARM's code for an emitter type. |
| ATO | Air Tasking Order: the packages and flights a side flies. |
| AWACS, GCI | Airborne early warning aircraft; ground-controlled intercept (a controller vectoring fighters). |
| Bingo, Joker | Fuel to go home now; fuel to start planning to go home (Bingo + 1,000 lb in the fuel plan). |
| BRAA, bullseye | Bearing/range/altitude/aspect from you; a pre-briefed reference point from which positions are called. |
| Campaign start | BMS's file a campaign begins from (Save0…Save5, Te_New, Instant). Never written outside the Command section. |
| DataCard | WDP's mission card (airbases, flight plan, targets, comms, take-off figures); also a kneeboard page. |
| DED, ICP, PFL | Data Entry Display; Integrated Control Panel keypad; Pilot Fault List. |
| DTC, cartridge | Data Transfer Cartridge; the `<callsign>.ini` file. LOAD and SAVE are BMS's DTC window buttons. |
| EZBoards | Logic's tool that makes cockpit kneeboard pages from the printed briefing. |
| EZBoards mode, WDP mode | The app's two mission modes (Part 2). |
| HADB, Pop-up, TOSS | The Planner's three attack-delivery pages (high-angle dive bomb, pop-up, toss). |
| HSD | The F-16's horizontal situation display (its moving map, without terrain). |
| IP, VIP, VRP | Initial Point; Visual Initial Point and Visual Reference Point, the F-16's two offset-attack modes. |
| OKB | OpenKneeboard, the VR kneeboard program. |
| PPT | Pre-Planned Threat: a threat point and ring in the cartridge, shown on the HSD. |
| PRINT | BMS's Briefing-screen button that writes `briefing.txt`. |
| Populate | The Planner's **Populate from Planner**: hands its flight to the Mission section in WDP mode. |
| STPT | Steerpoint. STPT 1-24 is the route, 81-99 the "Open 1/Open 2" bank. |
| TAKEOFF | BMS's button that enters 3D. |
| TE | Tactical Engagement (`.tac`). |
| Theater | A BMS map and its data: Korea KTO, Balkans, Hellas, Israel, Falklands, MidEast, and variants. |
| TOS, TOT | Time over steerpoint, time on target. |
| Upd Kneeboard | The app's tool that writes cockpit kneeboard pages (named after WDP's button). |
| VR board | One numbered page `/kneeboard/<n>` for one OKB tab. |
| WDP | Weapon Delivery Planner, Falcas's planning program; "the Planner" is its port inside the app. |

---

# Part 2. The two mission modes

The whole Mission part of the app (Plan, Brief, Fly in the new structure) and the VR boards follow one of two **sources**, chosen by the **EZBoards | WDP** switch. The choice is kept on the PC, so every device shows the same mode.

## 2.1 What each is for, and who picks which

| | **EZBoards mode** (the default) | **WDP mode** |
|---|---|---|
| In one line | "The app follows BMS's briefing." | "The app follows the Planner's plan." |
| Picked by | Most pilots: they plan in BMS's own 2D screens, press PRINT, and want the app to show that mission live. New users, VR pilots who only want boards, tablet pilots, multiplayer wingmen. | Pilots who plan precisely: strike attacks with offset aim points, a full DataCard, exact take-off performance, a curated cartridge. Flight leads, ex-WDP users, campaign pilots who want WDP's cards on the kneeboard. |
| What fills Brief and Fly | BMS's printed briefing (`briefing.txt`) plus the cartridge, the route from the mission file or save, live data in 3D. | A **snapshot** the Planner takes on **Populate from Planner**: the flight opened in the Planner, the cartridge as saved, the save's weather, threats and tracks. When BMS printed a briefing of the same flight, that printed briefing is used, so one flight reads the same in both modes. |
| Updates | By itself, within a second of PRINT. | Only when the pilot presses **Populate from Planner** again (never by itself). |
| Cockpit kneeboard made by | EZBoards at PRINT (if installed; auto-generation on by default), plus optionally the app's Upd Kneeboard on the pages EZBoards leaves free. | The Planner's Upd Kneeboard. EZBoards and HTML Briefing are paused (greyed with the reason). |
| The Planner | Greyed out with a lock (`PlannerLockedPane`) explaining WDP mode. | Open. |
| Before the first data | Pages say no briefing yet; press PRINT. | Pages show "Not populated yet" with the steps and a **Populate** button (`NotPopulatedPane`). |

## 2.2 What a switch does

- It takes effect at once on every device and can be reversed at any time.
- **It silently cleans up leftovers** (`ModeSwitchReset`), without asking and without a notice (the owner's decision):
  - every cartridge key and TE mission-file key the Planner wrote that still holds the Planner's value (whatever flight it was for) is cleared;
  - every delivery (nav offset) key is cleared, whoever wrote it;
  - BMS's own copies of Planner lines and PPTs for another flight are cleared;
  - the other mode's cockpit kneeboard halves made for an earlier flight get BMS's original page back;
  - a WDP snapshot of another flight is discarded.
  Values BMS or the pilot changed since are kept. With the "Keep them" choice (below), lines, PPTs and Open 1/2 steerpoints are kept.
- Switching into EZBoards mode opens the Briefing page.
- **Because a switch writes the cartridge**, an accidental tap is costly. In the current app the switch sits above every Mission tab, the Dashboard in flight included; the overhaul moves it to **Plan** only (Brief and Fly show a mode tag that leads to Plan) and keeps a copy in Setup → Preferences (`MissionSourceCard`).

## 2.3 A new mission cleans up too

BMS keeps lines, PPTs, targets and nav offsets in the cartridge until overwritten, so they used to reach the next mission's map. The app clears what the Planner saved for an earlier flight when a new mission begins:
- in EZBoards mode at a PRINT of another flight;
- in WDP mode when another flight is opened or populated.

Nothing is drawn as a leftover and nothing is asked. Each device also starts its view afresh (map selections, measures, the attack pages back to defaults).

**Open mission… asks once** (since 1.4.1, after a pilot's campaign PPTs vanished): the first time the Planner opens another campaign flight, a WDP-style message box asks what to do with lines, PPTs and Open 1/2 steerpoints in the cartridge: **Clear them** or **Keep them** (Keep is the default; × or Escape = nothing cleaned, asked again next time). The answer is kept on the PC for every device; Planner → Options → Settings… shows and changes it, **Ask me again** resets it.

## 2.4 The order of steps

Each tool takes a snapshot when it runs, so order matters. **Weather first, in either mode**; then the cartridge; then PRINT; then the kneeboard makers; then TAKEOFF.

### EZBoards mode

| # | Where | Step |
|---|---|---|
| 0 | App: Plan → Make weather (optional) | Generate a weather map; then in BMS pick it under Map Model and SAVE WTH / save the campaign. |
| 1 | BMS 2D | Pick the flight, plan, set the loadout. |
| 2 | BMS DTC window | Set targets, PPTs, comms; **SAVE**. |
| 3 | BMS | Save the campaign or TE (gives the app the route before 3D). |
| 4 | BMS Briefing screen | **PRINT**. The app updates within a second; EZBoards runs by itself if installed. |
| 5 | App: Plan → Kneeboards | Check the cockpit pages ("In the cockpit" view). **GENERATE NOW** if the DTC was saved again after PRINT. Optionally **Upd Kneeboard** for the app's own pages (Noteboard, target pictures, route map, ground chart) beside EZBoards'. |
| 6 | App: Brief → Briefing, Comms, Weather | Read the mission. |
| 7 | (HTML Briefing tool) | Export, if used. |
| 8 | BMS | **TAKEOFF**. |
| 9 | App: Fly → Dashboard, Map, Taxi, Radio | Ramp start, taxi, fly, recover. |

### WDP mode

| # | Where | Step |
|---|---|---|
| 0 | App: Plan → Make weather (optional) | As above. |
| 1 | App: Plan (mode switch) | Switch to **WDP** once (it stays). |
| 2 | BMS 2D | Open the campaign or TE, pick flight and seat, set the loadout. |
| 3 | BMS DTC window | **SAVE**; save the campaign or TE. |
| 4 | BMS Briefing screen | **PRINT** (recommended: gives BMS's own weather forecast and comm ladder). |
| 5 | App: Plan → Planner → **Open mission…** | Pick the save, then **Pick a flight** (team → package → flight, seat), **Plan this flight**; answer WDP's question "Did you save Precision STPT in the DTC for THIS flight?" (No by default). Possibly the leftovers question. |
| 6 | App: Planner pages | Plan: DataCard, DTC, Attack (Pop-up/HADB/TOSS), Map, Performance. |
| 7 | App: Planner toolbar | **Save to DTC** (writes the cartridge and the save's mission file). |
| 8 | BMS DTC window | **LOAD**, then **SAVE**. Without LOAD, TAKEOFF writes BMS's old copy over the Planner's. |
| 9 | App: Planner toolbar | **Populate from Planner**: Brief, Fly and the VR boards show the flight on every device. |
| 10 | App: Planner toolbar | **Upd Kneeboard**: the DataCard, Coordination Card, Briefing and Weather pages on the cockpit kneeboard. |
| 11 | BMS | **TAKEOFF**; in the cockpit, LOAD on the DTE page. |
| 12 | App: Fly | As in EZBoards mode. |

The Planner's **Steps** button keeps these ten steps beside the page, the current one lit, BMS steps ticked by the pilot, Planner steps worked out from what was done.

**Changed the weather after PRINT?** Save it in BMS, PRINT again (in WDP mode also Open mission… the same flight again), then make the kneeboards again.

---

# Part 3. The new structure at a glance

The overhaul (being built in this worktree; phases 0 to 7 of the plan are in) regroups the app; no feature is removed and no feature screen is rewritten inside.

## 3.1 The rail

On a tablet held sideways, a PC or a browser wider than 600 dp, a **navigation rail** runs down the left edge (76 dp wide). On a phone, a **bottom bar** of six items replaces it.

| Rail entry | What it is for | Pages (in order) |
|---|---|---|
| **Home** | "Am I connected, what state is everything in, what do I do next?" | One page: header, status lamps, Get started / Next step, the three Mission doors, Look up shortcuts, default theater, search, About. |
| **Plan** (Mission group) | Prepare the sortie. | **Planner** (greyed with a lock in EZBoards mode) · **Kneeboards** · link key **Make weather ›**. Above the pages, here only: the **EZBoards / WDP** switch and its source line. |
| **Brief** (Mission group) | Read the sortie. | **Briefing** · **Comms** · **Weather** · **Files** (hideable) · link key **Screenshots ›**. A slim mode tag line leads to Plan. |
| **Fly** (Mission group) | In the cockpit. | **Dashboard** · **Map** · **Taxi** · **Radio** (shown while the PC has a debug log, or always by choice) · **AWACS** (opt-in). A slim mode tag line leads to Plan. |
| **Command** | Edit campaigns and TEs. PC only, and only while the window reads BMS on that PC. | Its own workspace (Map, Units, ATO, Objectives, Teams, Campaign, Pilots, Stats, Checks, Files). |
| **Reference** | Look things up, no PC needed. | **Airfields** · **Map** · **Threats** · **Arsenal** · **Cockpit** (HOTAS F-16, HOTAS F-15C, Checklists, Comms & Brevity, HARM & RWR, Encyclopedia, Tools, Bullseye Trainer, Favorites), the theater picker beside them, a search key. |
| **Setup** | Set the program up. | **Connection** · **Falcon BMS** (with **BMS config ›** when opted in) · **Preferences** · **Help** (guides, **About ›**). |

Plan, Brief and Fly are drawn as one bracketed group labelled **MISSION** on the rail. Underneath they are one route and one set of eleven pages; a rail press on a group opens the page last used in it.

Also on the rail:
- **Rail shortcuts** (opt-in per device, Setup → Preferences): small buttons under the sections for Field (the Taxi page at the mission's field), Map, Dash, Brief, Comms, Radio, Wx, Boards, Wind (the wind triangle). None until chosen.
- **PC only, at the top or foot of the rail**: **Full screen** (F11, borderless, on the monitor the window is on), **pin** (keep the window on top), **Server** (switch to the server page).

## 3.2 Chrome above a Mission page

| Row | Plan | Brief, Fly |
|---|---|---|
| Status strip | The group's name (PLAN), a link lamp and word (LINKED, CONNECTING, NO LINK), BMS state (running, in 3D), the zulu clock. A tap on the lamp opens Setup → Connection. On the PC: pin, full screen, server buttons. | The same, titled BRIEF or FLY. |
| Mode row | The **EZBoards | WDP** switch and the source line ("From BMS briefing · printed 22:40", "From the Planner · populated 22:51"), populate errors in red. | A slim line: the mode as a tag and the source line; a tap opens Plan. |
| Page keys | PLANNER, KNEEBOARDS, then MAKE WEATHER ›. | BRIEFING, COMMS, WEATHER, FILES, then SCREENSHOTS ›; or DASHBOARD, MAP, TAXI, RADIO, AWACS. |

Some pages hide all chrome when asked: the Planner's **Full window**, the Dashboard's **focus**, the **MFD full page**, PC full screen.

## 3.3 Things that appear over every page

| Element | What it is |
|---|---|
| **Kneeboard busy pill** | A small amber pill at the top centre while EZBoards runs on the PC or this device's Upd Kneeboard prints ("kneeboard being made"). |
| **Update badge** | A small round icon at the top right while a newer version is out; opens About. |
| **Radio strip** | The last 1 to 6 radio calls, one line each, under every Mission page except Radio (off by default, per device). A tap opens Radio. |
| **No live picture notice** | On the maps when the Tacview stream is off or no traffic yet, naming the cfg line and a **Setup** button. |

## 3.4 The look

"Panel": a night-lit instrument panel. Olive-black ground (`#0B0E0C`), flat square plates with hairline edges (3-4 dp radius, no shadows, no gradients), engraved condensed capitals (Barlow / Barlow Condensed) for legends, lamps for state in the cockpit's colour code (green go, amber caution/selected, red warning, cyan advisory). Selection is a lit legend and a thin amber bar. One primary action per screen as a filled amber key. The maps keep their own inks; the Planner keeps WDP's look; kneeboards and VR boards keep their paper skins.

---

# Part 4. The complete inventory

Every user-facing function of BMS Companion 1.4.5, grouped by the new sections. Each row says what it does, where its data comes from, whether it writes into the BMS installation, and when it is used.

**Legend for the "When" column.**
- Phases: **a** first-time setup · **b** at the desk before the mission (2D, planning, weather, kneeboards) · **c** the briefing just before entering 3D · **d** in the cockpit on the ground (ramp, taxi) · **e** in flight · **f** recovery and landing · **g** after the mission · **h** reference study, unrelated to a mission.
- Frequency: **every** mission, **most**, **some**, **rare**, **once**.
- Criticality: **!!!** the pilot is stuck or makes a wrong move without it · **!!** important · **!** nice to have.

**Legend for the "Hands" column.**
- **DESK**: at the desk with mouse and keyboard, or a tablet held in both hands; minutes of attention, dense is fine.
- **KNEE**: a tablet or phone in the cockpit, one finger, a few seconds; big targets, high contrast.
- **HOTAS**: both hands on stick and throttle; glance only, nothing pressed (or one tap with the autopilot on).
- **2ND**: the PC window on a second monitor; mouse reachable, eyes mostly on the sim.
- **VR**: inside the headset; an OKB board, turned by a bound button only, no pointer (unless the opt-in pen).

**Legend for "BMS files".** **R** = reads only. **W** = writes into the BMS install (which file). **—** = nothing from BMS.

## 4.1 Everywhere: navigation, status and global helpers

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Rail / bottom bar | Switches sections (Part 3.1). | — | — | all phases, constant | all |
| MISSION bracket on the rail | Groups Plan, Brief, Fly; a press opens the page last used in that group. | Device prefs (`mission_last_<group>`) | — | b-f, constant | all |
| Rail shortcuts | Up to nine small buttons (Field, Map, Dash, Brief, Comms, Radio, Wx, Boards, Wind) under the rail's sections, chosen per device. Requested by a pilot (Sonetsu) who wanted the home-plate ground chart and the wind triangle one press away. | Device prefs | — | d-f, often for those who use them; !! | KNEE, 2ND |
| Link lamp and word | LINKED / CONNECTING / NO LINK / NOT SET UP; a tap opens Setup → Connection. | `MissionLink.state` | — | a, b-f glance; !!! when red | all |
| BMS state, zulu clock | Whether BMS runs and is in 3D; the sim's zulu time. | Shared memory | R | c-f glance | all |
| Kneeboard busy pill | Amber pill while EZBoards or Upd Kneeboard is making pages. | PC status | — | b, c; ! | DESK, KNEE |
| Update badge and dot | Shows a newer release exists; opens About. | GitHub release list, checked once quietly at start | — | any, rare | DESK |
| Radio strip | The last N calls under every Mission page (off/1/2/3/4/6 lines, per device). | Debug log via the PC | R | d-f, constant for those who use it; !! | KNEE, 2ND |
| No live picture notice | On the maps when the Tacview stream is unreachable: names `set g_bTacviewRealTime 1` and has **Setup**. | PC Tacview state | R | a, d; !! (first flights) | KNEE, 2ND |
| Keyboard lift | The on-screen keyboard never resizes the app; a focused field is lifted above it. | — | — | any typing on a tablet | KNEE, DESK |
| Mission sync | The Mission section continues where the pilot left off on another device: settings, the Planner's work on a flight, navigation (taken only when a device becomes active), never over a box being typed. The Dashboard layout and display settings stay per device. | PC store `mission-sync.json`, `planner-state.json` | — | b-f, invisible, constant; !! | all |
| PC window: full screen (F11), pin, Ctrl+ / Ctrl− / Ctrl 0 zoom, Escape | Borderless full screen on the window's monitor; keep on top; zoom the whole UI; Escape closes an open Planner window first, then leaves full screen. | — | — | d-f for 2ND set-ups; !! | 2ND |
| Tray icon | Open, switch faces (server/full app), browser access on/off, exit; closing the window can keep serving from the tray. | — | — | a, rare | DESK |

## 4.2 Home (the ready room)

What it is: the first page. It reads the link and BMS state, says what to do next and opens the rest. Built from the plan's phase 5.

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Header | "FALCON BMS / BMS COMPANION", version, BMS version, theater count; the update badge at the right. | App | — | any | all |
| Status board | Lamps with a legend and a word: **PC link** (LINKED / THIS PC / CONNECTING / NO LINK / NOT SET UP), **Falcon BMS** (IN 3D / RUNNING / NOT RUNNING / NOT FOUND), **Theater**, **Mode** (EZBOARDS / WDP), **Briefing** (PRINTED hh:mm / NOT PRINTED; in WDP mode POPULATED / NOT POPULATED), **Cartridge** (SAVED / NOT SAVED), **Live feed** (ON · n contacts / WAITING / OFF), **Kneeboards** (MADE / MAKING… / FAILED / READY / PAUSED / NOT SET UP). Each lamp taps through to where it is fixed (a Setup page, Brief, Plan). Four per row on a tablet, two on a phone. | PC `/api/info` | R | a, b, c: the pre-flight glance; !! | DESK, KNEE |
| Get started | While never linked: three numbered lines with lamps that turn green by themselves: 1 run BMS Companion on the BMS PC, 2 connect this device (the page's one primary key: **CONNECT THIS DEVICE**, or on the PC **CHOOSE WHERE BMS RUNS**), 3 in BMS open the briefing and press PRINT. On the BMS PC's own window line 1 reads "This PC reads Falcon BMS" and is green. | Link state | — | a, once; !!! | DESK |
| Next step | One sentence and at most one key, first match wins: BMS not found → **FALCON BMS SETTINGS**; WDP mode not populated → **OPEN THE PLANNER**; EZBoards mode not printed → "press PRINT" with **HOW ›** to Help; in 3D → **OPEN THE DASHBOARD**; else "Mission ready: <flight · mission>. Read the briefing, then check the kneeboards." → **READ THE BRIEFING**. A detail line: mode, printed time or populated line. | PC info, mission | R | b, c, every mission; !! | DESK, KNEE |
| Mission doors | PLAN, BRIEF, FLY, each a plate with its pages as small keys that jump straight to a page. | — | — | b-f | all |
| Look up | Reference shortcuts: Airfields (runways · ILS · TACAN), Threat Guide (SAM · AAA · fighters · ships), Aircraft, Checklists, F-16 HOTAS, Tools, HARM & RWR (ALIC codes · RWR symbols), Encyclopedia (TacRef database), Favorites. | — | — | h, e; ! | all |
| Default theater | Which theater Reference opens on. | Device prefs | — | a, h | DESK |
| Search everything | Finds anything in the reference: airfields, aircraft, stores, threats, encyclopedia, checklists, brevity. Searching "microwave", "galley", "popcorn"… shows a hidden easter egg (the MWO-16 galley microwave as an RWR emitter, opening a working microwave). | Bundled data | — | h, e; !! | all |
| About row | Opens About (version, update, credits, photo credits). | — | — | rare | DESK |
| Data credit line | "Data extracted from your Falcon BMS 4.38.2 install… Not affiliated with BMS." | — | — | — | — |

## 4.3 Plan

### 4.3.1 The mode switch (top of Plan)

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| **EZBoards / WDP** switch | Chooses the Mission source for every device (Part 2). Switching cleans leftovers silently. | PC setting | **W**: cartridge, TE mission files, kneeboard pages (cleanup) | a, b; once per pilot or per evening style; !!! (wrong mode = wrong mission everywhere) | DESK |
| Source line | Names where the Mission section's data comes from and as of when; populate errors in red. | PC | R | b, c glance | DESK, KNEE |

### 4.3.2 The Planner (WDP for Falcon BMS)

What it is: a port of Falcas's **Weapon Delivery Planner** to BMS 4.38.2, inside the app, on every platform. Its pages are drawn from WDP's own Windows Forms layouts, scaled whole (never reflowed or scrolled), in WDP's grey look with Arial type. Its calculations (attack geometry, ballistics, engine tables) are Falcas's; its data (airports, runways, ILS, TACAN, HARM, PPT types, aircraft, stores, racks) is BMS 4.38.2's. WDP's bugs are fixed with evidence. It works in WDP mode only, and on a phone, tablet or browser only while linked to the PC (`PlannerNotLinked` explains otherwise).

**The Planner's own shell** (ours, not WDP's): row A is the page tabs and the actions; row B the identity strip. With a mouse every tab and action is always in view; names shorten, then become icons, as the window narrows; under 600 dp a page list and a ⋮ menu.

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Page tabs | **Map**, **DTC**, **DataCard** (with WDP's Briefing / DataCard / Coordination Card pages), **Performance**, **Attack** (Pop-up, HADB, TOSS on a slim vertical rail with small drawings of each delivery), **ATO Targets**. | — | — | b | DESK |
| **Open mission…** | The campaign browser: every theater's saves, current theater first, newest first, a sort switch, *Show BMS's own missions*, campaign starts greyed with the reason, **Recent** (last five, on every device). | PC `/api/campaign/files` | R saves | b, every WDP mission; !!! | DESK |
| **Pick a flight** | Team → package → flight tree (a package under every team with a flight in it), **Find package**, Expand/Collapse, **ATO Target List**, seat chips, the steerpoint-source line, the chosen flight's details; **Plan this flight**, then WDP's Precision STPT question (Yes/No). | PC `/api/campaign/ato`, `/flight` | R | b, every WDP mission; !!! | DESK |
| Identity strip (row B) | theater › file or BMS briefing › package › flight › seat · steerpoint sources; ends in the amber **Change flight ▾** (added after a pilot could not find how to change flight); notice chips; "Mission: populated 22:51" / "not populated yet"; "WDP by Falcas". | Planner state | — | b, glance | DESK |
| **Save to DTC** | Writes the cartridge (only the changed keys) and, with a save open, the save's own mission file's targets, lines and PPTs; shows the count of unsaved edits. Menu: **Re-read DTC from BMS**, **Save to DTC and populate**. Asks before zeroing a placed point. | DTC page state | **W** `User\Config\<callsign>.ini`, `<save>.ini` (no backup, as WDP) | b, every WDP mission; !!! | DESK |
| **Populate from Planner** | Takes the snapshot that fills Brief, Fly and the VR boards in WDP mode. With unsaved edits: "Save to DTC and populate" / "Populate without them" / "Cancel". | Planner flight, cartridge, save | R (snapshot kept in `%APPDATA%`) | b, every WDP mission; !!! | DESK |
| **Upd Kneeboard** | Writes cockpit kneeboard pages (4.3.4). | — | **W** kneeboard `.dds` | b, every WDP mission; !!! | DESK |
| **Steps** | The evening in ten lines (In BMS / Planner), the current one lit; BMS lines are the pilot's ticks, Planner lines worked out (flight open, edits saved, populated, kneeboard written). A panel beside the page on a wide screen (closed until opened), a sheet otherwise. A Planner line rings its toolbar button. | Planner state, synced | — | b; first missions !!, later ! | DESK |
| **Guide** | The Planner's own paged guide: the evening in nine steps, *Weather first*, a card per page, phone/browser, multiplayer, "If something is missing", word list, Falcas's credit; "Go there" buttons. Opens by itself the first time. Readable without the PC. | Static text | — | a, b first times; !! | DESK |
| **Options** | **Settings…** (WDP's Settings window: folders, Show tooltips, the leftovers answer, Auto load last mission), **F-15 SIT lines…**, **About WDP (Falcas)**. | — | — | rare | DESK |
| **F-15 SIT lines…** | For the F-15C: name, colour (BMS's 12 MFD colours), dash and show/hide the four steerpoint lines on the SIT display, and up to seven own lines of up to 30 points, filled from tanker/AWACS tracks, CAP/station boxes or a steerpoint line. Saved into the cartridge. | Cartridge `[F15_SIT_LINES]` | **W** cartridge | b, F-15C pilots, some; ! | DESK |
| **Full window** | Hides the app's chrome and rail around the Planner. | — | — | b | DESK |
| Tooltips | WDP's own tooltips, after 0.5 s under the mouse, a long press by finger; off in Settings. | — | — | b | DESK |
| Leftovers question | The once-asked **Clear them / Keep them** box (Part 2.3). | PC setting | **W** with Clear | b, once; !! | DESK |
| Locked pane | In EZBoards mode the Planner tab is greyed with a lock and a pane explaining WDP mode, with the switch. | — | — | b | DESK |
| Not linked pane | On a device not linked: not set up / connecting / lost / PC without BMS. | — | — | a, b | DESK |

**The Planner's pages.**

| Page | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| **Map** (our page, in WDP's MAP tab place) | The cartridge as the HSD will show it (unsaved edits too) beside what the mission knows and the cartridge lacks: tanker/AWACS tracks, stations, the mission's threats (or every spotted SAM with **All known SAMs**), fields, package points. Tap or right-click anything for a card: **Add as PPT…**, add as a line, a steerpoint, **Add to Open bank…** (STPT 81-99 with slot and type), **Put on DataCard as Tanker 1 / Tanker 2 / AWACS / JSTARS**; move and take out. **HSD preview** (north up, centred on a steerpoint, HSD ranges and colours). A **Map options** panel in WDP's order (Map, Airfields & navaids, Flight plan, Package, SAMs & intel, Tools, Lines), a readout strip (X/Y, lat/long, ground, variation, cursor bullseye), hover box, Measure, Fit, Auto PPT, Clear PPT, Clear Lines, Change Area, **Save Map** (JPEG). WDP's own look is an option. | Save (spotted sites, tracks, bullseye), cartridge, PC map intel and variation | R; edits go through Save to DTC | b, most WDP missions; !! | DESK |
| **DTC** | All sixteen cartridge tabs (STPT, Targets, Lines, PPT, Open 1, Open 2, RADIO/NAV, SYSTEMS, HARM, MAIN, EWS…), each with WDP's Change window; **Clear All** asks before wiping placed points. On nine tabs **From mission…** fills the tab from what the app knows (tracks as lines, spotted air defences as PPTs, the flight plan, targets, comm plan, TACAN, ILS, laser codes, HARM tables), asking before replacing. WDP's own Save DTC and Open/Save Callsign.ini buttons stay in place. | Cartridge, mission facts | **W** on Save | b, every WDP mission; !!! | DESK |
| **DataCard** (Briefing · DataCard · Coordination Card) | WDP's mission card: airbases (TACAN, elevation, runway into the wind, ILS, tower), flight and package, flight plan with times, headings, distances, speeds, fuel, targets, tankers and AWACS, Link 16, comm card, ATIS, take-off figures, codewords, timing, Bingo/Joker. Without a printed briefing, situation, intel, ROE and emergency procedures are worded from the save as BMS words them; the Briefing page's prose word-wraps as typed. **Reload WX** reads a weather file. The card never leaves the planned flight: the package's other flights are greyed, the own callsign opens the Loadout window, **Different Flight** opens Pick a flight. **Get DTC File**, **Save DTC**, the "Callsign.ini saved" lamp, **Load/Save DataCard** (WDP's `.bdc`). A **Map** button over its small map chooses WDP's white map or a map style. | Save, printed briefing, `.twx`, cartridge, Performance | R; file buttons write the Planner's own folder | b, every WDP mission; !!! | DESK |
| **Attack: Pop-up, HADB, TOSS** | WDP's attack planning: **TGT STPT**, **IP STPT** (VIP mode), pull-up point, offset aim points, VRP/VIP figures to type into the DED, a target-in-HUD check, the map round the target; target elevation from BMS's height map (with airbase levelling), every ELEV typeable and marked; **IP STPT at the VRP** creates a steerpoint there after a question, with a notice when it no longer matches. Save to DTC on an attack page also fills the DataCard's Delivery block. The current attack is drawn the same way on every map. | Save, cartridge, PC ground heights | **W** nav offsets on Save | b, strike missions; !!! for those | DESK |
| **Performance** + **Loadout window** | Take-off, climb, cruise, refusal figures from WDP's engine tables with BMS's pylons, racks and the mission's weather. Loadout: grouped store list with search, store-then-station or station-then-store, **Mirror**, totals, **Cancel/Apply**; free hardpoints first (1, 9, 2, 8, 3, 7, 4, 6, 5). Its OK fills the DataCard's Config rows. | Bundled racks, BMS data | R | b, some; !! | DESK |
| **ATO Targets** | WDP's ATO Target List as a page: every target the side's flights are tasked against, Units and Objectives, twelve sortable columns, Nr and TARGET frozen when scrolling sideways. | Save | R | b, some; ! | DESK |
| File windows | WDP's Open/Save dialogs (DataCard, Callsign.ini, codewords, timing, DTC backups, PPT files, pictures): Windows' own dialog on the PC window; elsewhere a folder browser of the PC drawn by the app. Files in `User\BMS Companion Planner` laid out like WDP's folder; DataCards folder movable. | PC files | **W** in the Planner's own folder | b, rare; ! | DESK |
| By finger | Each page fitted whole, pinch/double-tap zoom; a text box edits in a bar docked on the keyboard (name, value, −/+, **Next**, **Done**, ×); small controls open a sheet; a long press is the right-click; a tap in a gap goes to the nearest control within 48 dp. | — | — | b on a tablet | DESK |

### 4.3.3 Kneeboards (the page)

What it is: one page that first shows the kneeboards for this mission, then the tools that make them. Pilots asked for viewing first (1.4.1).

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| **Kneeboards for this mission** → **In the cockpit** view (default) | What BMS will show in 3D, read from the page files: each page as its two halves (left/right knee) with who wrote each half (BMS, EZBoards, HTML Briefing, WDP, this app), what kind of page, file time; **this mission** (green) or **earlier mission** (greyed). BMS's own pages on both knees folded. An **F-16 / F-15C** switch. Polled every 4 s while shown. | PC `/api/kbprint/state` | R | b, c, every mission; !! ("is my kneeboard right?") | DESK, KNEE |
| Kneeboard viewer | A tap opens a half large: zoom, pan, swipe or ← → through the halves in cockpit order, Escape closes. | Page files | R | c; ! | DESK, KNEE |
| **HTML Briefing** view | The pages UOAF's tool exported, with the "printed since" line. | html_brief export | R | c; some | DESK |
| **EZBoards tables** view | What EZBoards' `xbrief.exe` read from the briefing and cartridge, as tables. | EZBoards | R | c; rare | DESK |
| **EZBoards card** (Making the kneeboards) | **GENERATE NOW** (runs EZBoards hidden on the PC), the switch *Generate kneeboards automatically when the briefing is printed* (on by default), the last run and its log. In WDP mode greyed with the reason and **Open the Planner** beside it. | EZBoards folder | **W** (EZBoards writes pages) | b, every EZBoards mission; !! | DESK |
| **Upd Kneeboard** card | Opens Upd Kneeboard over this page (both modes). In EZBoards mode greyed until EZBoards has made its pages for this PRINT. **Edit notes** opens the Noteboard editor alone. | — | — | b | DESK |
| **HTML Briefing** run | **Run HTML Briefing** opens UOAF's tool on the PC; greyed in WDP mode (it writes pages 1-3). | Tool folder | (the tool writes) | b, some | DESK |
| **VR boards** (PC only) | The list of VR boards: kind per board, **Configure** (options per kind), **Copy address**, **Copy every address**, PEN choice (with the opt-in). | PC settings `Boards` | — | a, b; VR pilots !!! | DESK |
| Which kneeboard is which | A folded explanation of the three writers and the order of steps, worded for the mode. | Static | — | a; ! | DESK |

### 4.3.4 Upd Kneeboard (the window)

What it is: WDP's kneeboard printer, extended. It writes the cockpit kneeboard's page files directly (no backup, as WDP), each in its own format, never creating a missing file. Opens over the Planner (WDP mode), over Plan → Kneeboards (either mode), or over the chart viewer (Add to kneeboard).

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Page table | The sixteen page files, each half's owner (from the file itself) and planned kind; a half's menu picks a kind; in EZBoards mode EZBoards' halves are locked ("EZBoards' page · EZBoards writes it at every PRINT"). | Page files, EZBoards config | R | b | DESK |
| **F-16 / F-15C** switch | Each aircraft its own plan; follows the mission's aircraft until chosen by hand. F-15C = right halves only. | — | — | b | DESK |
| **Mission set** | Lays the default for the mode: WDP mode = Briefing + Weather (page 1), DataCard (page 2), Coordination Card (page 3); EZBoards mode = Noteboard + Target pictures, then Route map + departure ground chart, on the first two pages EZBoards does not claim. | — | — | b | DESK |
| Page kinds | Briefing, Weather, DataCard L/R, Coordination L/R, Target list L/R, Attack profile, Airport Schedule (WDP mode only); Route map and Route map dark (following the pilot's map style and layers), Weather map, Departure/Arrival/Alternate ground charts, Target pictures (up to four a half, with a picker), Radio presets, Chart (an instrument chart page), Noteboard 1/2, Picture, Blank, Test. | Planner, mission, PC renders | — | b | DESK |
| **Browse picture…** / **Picture…** | A picture of the pilot's own on a half: Open picture on the PC, then a chooser (**← Insert left** / **Insert right →**, page number, Another picture…, Cancel). The PC draws it from the file. | PC files | R | b, some | DESK |
| Target picker | Ticks up to four of the mission's targets for a Target pictures half; **Add…** from the whole catalogue. | PC target list | R | b | DESK |
| Chart chooser | From the chart viewer's **Add to kneeboard**: the chart page fitted to a half, insert left/right. | Bundled charts | — | b, some | DESK |
| **Print** | "Print 5 pages": writes each chosen page file; the half not printed stays exactly as it was; a half that cannot be drawn is refused with a sentence. | — | **W** `KoreaObj\7982-7997.dds` / `1403-1418.dds` | b, every WDP mission, some EZBoards missions; !!! | DESK |
| **Put BMS's page back** | Restores BMS's shipped page for a selected file. | BMS Docs backups | **W** | rare | DESK |
| Plan kept | Kept between launches, per mode and per aircraft, and shared through the PC (a pilot's own choice beats a device's default; **Use this device's plan** when they conflict). | PC planner state | — | — | — |

### 4.3.5 The Noteboard

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| **Noteboard 1, Noteboard 2** | Pages of the pilot's own, built from blocks like a small Dashboard: **Notes** (free text), **Laser codes** (TGP and LST filled from the cartridge, more rows), **Figures** (joker, bingo, push time…), **Comms** and **Steerpoints** (filled from the mission at draw time), **Fuel plan**. | PC `notes.json` | R cartridge | b; some, !! for those | DESK |
| Editor | Blocks added, moved, removed; the page drawn beside (on a phone Edit/Preview take turns). Opened from Plan → Kneeboards → **Edit notes**, from a Noteboard half, or **Edit notes…** under its preview. | — | — | b | DESK |
| **Keep for the next mission** | Carries notes to the next mission that has none. | PC | — | b | DESK |
| Output | Printed by Upd Kneeboard, or shown on a VR **Notes** board. | — | — | d-f via board | VR |

### 4.3.6 Make weather › (link key)

Opens Brief → Weather on its **Make weather** page (4.4.3): making weather is preparation, while the Weather page itself opens on reading.

## 4.4 Brief

### 4.4.1 Briefing

What it is: the mission as a page of plates (masonry): in EZBoards mode BMS's printed briefing, in WDP mode the populated flight.

| Plate | What it shows | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| **Target pictures** | The flight's enemy targets and the briefed threat systems as battalions, drawn by the PC from BMS's own 3D models in a black-and-white targeting-pod look, two views each. A red × per entry removes it (remembered per mission on every device), **Add** from the catalogue, **Reload**. Never on a paper board. | PC renders, save | R | c, most; !! | DESK, KNEE |
| Mission | Callsign, task, package, TOT, mission context. | Briefing / snapshot | R | c, every; !!! | DESK, KNEE |
| Airbases | Departure, recovery, alternate with TACAN, tower, ILS, runways. | Briefing + bundled/live stations | R | c, d, f; !!! | DESK, KNEE |
| Flight plan | Every steerpoint: action, time, TOS, distance, heading, altitude, formation, bullseye, comments; word-wrapped, never cut. | Briefing / save | R | c, e; !!! | DESK, KNEE |
| Targets (DTC) | The cartridge's target steerpoints. | Cartridge | R | c; !! | DESK |
| Package and roster | Every flight of the package; the pilot's flight marked YOU. | Briefing | R | c; !! (multiplayer) | DESK |
| **Loadout** | Per jet, with each F-16's drag index and load as the Planner's Performance counts them. | Briefing + racks | R | c; ! | DESK |
| Threats | The briefed threat analysis, each linked to the Threat Guide. | Briefing | R | c; !! | DESK |
| Tankers and support | Tankers with TACAN and UHF, AWACS, JSTARS, station from the briefing's words. | Briefing, save tracks | R | c, e; !! | DESK, KNEE |
| Weather | BMS's forecast for take-off, target, landing worded as BMS prints it; a **Sun & Moon** line; in 3D the sun's elevation; **MAP ›** to Mission weather. | Briefing or `.twx` | R | c; !! | DESK |
| ROE, emergency procedures | The briefing's own texts. | Briefing | R | c; ! | DESK |
| **Fuel plan** | Minimum fuel at each steerpoint, Bingo, Joker, playtime over target; **VMC/IMC**; tap a row to put Bingo there; settings fold (burn rates, allowances); in 3D ON PLAN / AT JOKER / AT BINGO / BELOW MINIMUM; **Fill Bingo/Joker on the DataCard** when the Planner has the flight. Method from an ex-F-4 pilot's rule of thumb. | Merged steerpoints, aircraft fuel data | R | c, e; !! | DESK, KNEE |

### 4.4.2 Comms

| Element | What it shows | Source | When | Hands |
|---|---|---|---|---|
| Comm ladder | Agencies and frequencies grouped, the tuned UHF highlighted. | Briefing, shared memory | c, d-f; !!! | KNEE, 2ND |
| Tankers and support | TACAN (and the channel to tie on; * = BMS's default 92Y, 126Y, 125Y…), UHF with preset, location, briefing notes. | Briefing | c, e; !! | KNEE |
| DTC presets | UHF/VHF presets from the cartridge. | Cartridge | c; !! | KNEE |
| IFF, Link 16 | The cartridge's IFF and Link 16 settings. | Cartridge | c; ! | DESK |

### 4.4.3 Weather

Two pages, switched at its top (remembered per device): **Mission weather** (read) and **Make weather** (write).

**Mission weather** (read only).

| Element | What it does | Source | When | Hands |
|---|---|---|---|---|
| Map Model view | The save's weather map, or with MAPS AUTO UPDATE the update maps through the flight on a **time line** marking SAVE, T/O, TGT, LDG. | Save's `.fmap` and update maps | c; some | DESK |
| Probabilistic / Deterministic view | The weather type over the whole theater as a wash, the four types' table and their chances. | `.twx` | c; some | DESK |
| Fills | One at a time: Weather type (default), Cloud coverage, Cloud base, Cloud size, Towering cumulus, Precipitation, Shower, Fog altitude, Visibility, Pressure, Wind speed, Temperature; each a colour ramp with a labelled scale bar (after Weather Commander and Windy). | — | c | DESK |
| Overlays | Wind barbs at any of ten levels, isobars, cloud circles (station pie charts), Smooth. | — | c | DESK |
| Vertical profile | A strip under the map along the route (or a **Draw line** of the pilot's): weather type, fog, cloud base, precipitation, the ground, the planned altitude; tap or drag for a cursor. | PC ground heights | c; ! | DESK |
| **Sun & Moon** | Sunrise, sunset, civil twilight, moonrise, moonset, phase with a drawn moon, for BMS's sky date at the take-off field; also one line on the Briefing's Weather card. | `.twx`, weather.ini | c; ! (night missions !!) | DESK |
| Cell tap | The weather column at a cell. | — | c | DESK |

**Make weather** (the generator; writes).

| Element | What it does | BMS files | When | Hands |
|---|---|---|---|---|
| Theater selector | Per theater settings (switching never lays one theater's weather over another). | — | b | DESK |
| **Back up this theater and enable** | Nothing written before this; the update maps a series replaces are copied first into `Campaign\BMS Companion Backup` with a README. | **W** backup | b, once per theater | DESK |
| Presets and parameters | Clear high pressure, Summer fair, Frontal day, Low cloud and drizzle, Afternoon storms, Winter, Desert haze; or the model's parameters, type weights and seed (WeatherGen's model: moving highs and lows, types by pressure, veering wind, fronts). A dense settings panel with folding sections, hairline rules, no cards. | — | b | DESK |
| Preview map | Colour cells by type, pressure, temperature; overlay wind, cloud, visibility; **Step**, **Animate**; tap a cell or type an airfield for its forecast. | — | b | DESK |
| Override regions | Long-press to place a storm region, drag, fade in and out; Shift/Ctrl-click (by finger **Select several**) to change several. | — | b | DESK |
| **Save map**, **Save series**, **Mission clock** | Writes `BMSC <name>.fmap`; a series writes an update map per step, starting at the mission's own hour. **Open** beside a written map restores its settings. | **W** new `.fmap` maps | b, some; !! for weather makers | DESK |
| In BMS steps | The Save panel ends with the steps that make a mission fly the map (Map Model, pick it, MAPS AUTO UPDATE, SAVE WTH, save). | — | b | DESK |
| Restore line | One line with **Restore them**, shown only if a pre-1.3.8 version edited BMS's own four maps; **Refresh the backup** after a BMS update. | **W** | rare | DESK |

### 4.4.4 Files

| Element | What it does | Source | When | Hands |
|---|---|---|---|---|
| **Open file…** and start places | Opens a file of the BMS PC: Windows' dialog on the PC window, a folder browser elsewhere; places BMS folder, Documents, Desktop, Downloads. | PC files, read only | b, c, g; some | DESK |
| Sub-tabs | Up to 12 open files, remembered on every device. | — | — | DESK |
| Text and logs | Find, A−/A+, wrap; a long log shows its end (2 MB cut). | — | g (logs), b (mission notes) | DESK |
| HTML | Laid out as blocks the app draws (no script); relative links open as sub-tabs, web links in the browser; **Open in browser** on the PC. | — | b | DESK |
| Pictures, PDFs | Zoom and pan; a PDF page turns with a swipe when fitted. Used for squadron briefing packs, BMS manuals, charts. | — | b, c, e (a PDF on the knee) | DESK, KNEE |

### 4.4.5 Screenshots › (link key; was the Media section)

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Grid | BMS screenshots grouped by day, new ones within seconds. | `User\Pictures` | R | g; some | DESK |
| Viewer | Zoom, ‹ › previous/next. | — | — | g | DESK |
| Select, download, share, delete | Long-press or **Select** to pick several; Android: Share, Download to this device; browser: Download, Share; PC client: Download to this PC, Copy image, Save a copy…; BMS PC: Copy image, Save a copy…, open folder. Delete moves to the Recycle Bin on the PC. | — | **W** (Recycle Bin) | g | DESK |

## 4.5 Fly

### 4.5.1 Dashboard

What it is: the pilot's own pages of cards. **Five pages** per screen shape (phone and wide layouts kept apart), switched by small numbered buttons; each device keeps its own Dashboard (it does not sync, by the owner's choice). Defaults: page 1 map and picture, page 2 MFDs, page 3 flight data, pages 4 and 5 free. **Customize Dashboard** adds cards, moves them, sets each width S / M / L (one column, two thirds, full width), removes them, or lays a preset (**Pilot**, **Cockpit**, **Navigator**, **Pre-flight**, **In flight**); **Done customizing**. A focus mode hides the chrome above it.

| Card | What it shows | Source | When | Hands |
|---|---|---|---|---|
| Live map | The Mission map in small (route, threat rings, AWACS picture); its layer bar starts folded. | Mission, shared memory, Tacview | d-f; !!! | KNEE, 2ND, HOTAS glance |
| Ownship | Altitude, speed, heading, fuel (totalizer), bullseye (magnetic by default), TACAN, UHF. | Shared memory | e; !! | HOTAS glance |
| RWR | The threat scope with launch and lock warnings, symbols as the scope draws them. | Shared memory | e; !! | HOTAS glance |
| DED | The Data Entry Display as text, highlighted cells in inverse video; the PFL under it while it shows a fault. | Shared memory | d, e; ! | 2ND |
| MFDs | Both MFD bezels with live pictures and working buttons (4.5.2). | RTT export, OSB memory, key file | d, e; !! for 2ND/touch-screen users | 2ND, KNEE |
| Picture | Hostile contacts nearest first with BRAA (only with hostile contacts opted in; otherwise says so). | Tacview | e; ! | KNEE |
| Fuel | Fuel against bingo, endurance, fuel needed to get home. | Shared memory | e, f; !! | HOTAS glance |
| Time & TOT | Zulu time and countdowns to take-off, push, TOT. | Shared memory, briefing | d, e; !! | HOTAS glance |
| Bullseye | Your bullseye position and the nearest bandit's. | Shared memory, Tacview | e; ! | glance |
| Threat rings | Pre-planned threats: range and whether you are inside. | Mission, cartridge | e; !! | glance |
| Steerpoints | Flight plan with bearing and range. | Mission, shared memory | e; !! | glance |
| Mission | Callsign, task, T/O, push, TOT. | Briefing | c-e; ! | glance |
| Airbases | Home, recovery, alternate: TACAN, approach, tower, ILS. | Briefing + stations | d, f; !!! | KNEE |
| Comm ladder | Frequencies, the tuned one highlighted. | Briefing, shared memory | d-f; !!! | KNEE |
| Weather | Cloud, visibility, wind, temperature at take-off, target, landing; QNH in WDP mode; **MAP ›**. | Briefing / `.twx` | c, f; ! | KNEE |
| Tankers & support | Tankers with TACAN and UHF, AWACS, JSTARS, airborne position from bullseye. | Briefing, save | e; !! | KNEE |
| Radio presets | The DTC's UHF/VHF presets. | Cartridge | d-f; !! | KNEE |
| Kneeboards | The cockpit kneeboard pages as BMS shows them, one page at a time, page numbers coloured this/earlier mission; a tap opens the viewer. | Page files | c, e; ! | KNEE |
| DTC settings | The cartridge's laser codes, bingo, ALOW, MSL floor, EWS programs. | Cartridge | c, e; !! | KNEE |
| Fuel plan | Bingo, Joker, playtime, the minimum fuel at each steerpoint; in 3D ON PLAN / AT JOKER / AT BINGO / BELOW MINIMUM. | Mission, shared memory | e; !! | glance |

### 4.5.2 Live MFDs and the MFD full page

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| MFD card glass | The live MFD pictures (5 to 30 fps, an unchanged display not resent). Says one state at a time when there is no picture: not linked → no BMS → not in 3D → export off / restart → no MFDs → dark → live. | RTT shared memory | R | d, e | 2ND, KNEE |
| 20 OSB buttons | Press BMS's own key for that OSB (injected keystrokes). The cap sinks; no flash (pilots asked to remove it). Without a picture, BMS's legends are drawn on the glass. | Key file named by the pilot file | R | d, e; !! | 2ND, KNEE |
| BRT / GAIN rockers | Held while pressed (4.38.2 rockers are press-and-hold); a tap is one step. An unbound half is faded and names the callback to bind; SYM and CON have no BMS command and are inactive. | Key file | R | e | 2ND |
| Arrangement chip | Auto / Side by side / Stacked. | Device pref | — | — | DESK |
| ⛶ full page | The MFDs alone on the whole screen (Mission header, tab strip and rail step aside); Back, Escape or its Dashboard button leave. | — | — | d, e | 2ND, KNEE |
| Elevation warning | If BMS runs as administrator and the app does not, Windows drops the key presses; the card says so. | PC | — | a; !!! when it happens | DESK |
| Setup card **Cockpit displays (MFDs)** | Guide, **Live picture** switch, frame rate. | — | — | a | DESK |

### 4.5.3 Map (the Mission map)

What it is: the mission picture over the theater, the same picture the VR map board and the Planner's Map page draw.

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Route and steerpoints | The route before 3D (from the believed mission file or the save) and in 3D (shared memory); after the first landing thin and dashed. | Mission file / save / shared memory | R | b-f; !!! | all |
| Tanker, AWACS, JSTARS tracks | The box about the leg each holds on, solid, labelled; own side only; never the transit. Stations from the briefing's words as rings. | Save, briefing | R | c, e; !! | all |
| Mission threats | The sites the printed briefing's threat analysis names, placed in the save (or, in WDP mode without a print, the spotted sites whose ring reaches within 3 nm of the route), ringed in one red; friendly SAMs blue; plus the cartridge's PPTs. Unspotted enemy sites never leave the PC (no cheating). | Briefing, save, cartridge | R | c, e; !!! | all |
| Airfields | The flight's own (take-off, landing, alternate) labelled "HOME RKSO"; **All airfields** shows the rest. Zoomed in, each field is drawn as its ground diagram. | Bundled | — | e, f | all |
| Bullseye, DTC lines, the current attack | The bullseye; the cartridge's four lines; the attack the Planner last changed (profile, VRP/VIP, offset points). | Cartridge, Planner | R | e; !! | all |
| Your jet and live traffic | In 3D, the jet (size, shape Jet/Arrow/Dot/Classic, colour, default white with black outline) and traffic: **Friendlies** (own side, neutral, your flight) and **Hostiles** (only with the opt-in), two separate switches; wingmen marked. | Shared memory, Tacview | R | d-f; !!! | all |
| Tap card | Anything tapped: BRAA, bullseye, aspect; a contact's details. | — | — | e | KNEE, 2ND |
| **Airfield card** | A tap on a field (symbol, label, or its diagram): name, role, ICAO, FROM YOU / BULLS, the Info box (coordinates as BMS shows them, elevation, runways, every frequency), the flight's steerpoints there, a ground chart thumbnail when wide, **Airfield page ›**. Floats at bottom left on a wide screen; a sheet on a phone. | Bundled + live stations | R | e, f; !! (divert) | KNEE, 2ND |
| **Layers bar** (left edge) | Flush bar with sections **Map** (style), **On the map** (Route and steerpoints, SAMs and threat rings, Tanker and AWACS, All airfields, Labels, Sun, Lines, Attack profile), **Traffic** (Friendlies, Hostiles), **Your jet** (Follow, Show my jet, Jet look, Ownship box); MAG/TRUE buttons; lit amber while on; scrolls; folds to a handle (open on tablet/PC, folded on a phone). | Prefs, synced | — | b, e; ! | DESK, KNEE |
| Map styles | Relief, Satellite (BMS's photoreal textures), Dark, Chart, Topographic (contours labelled in feet); **BMS GNC chart**, **BMS hillshade**, **BMS elevation** (BMS 4.38.2's moving-map pictures, while the PC has them); **BMS chart** (BMS's own 2D campaign map). All styles line up exactly. | Bundled z2-z4; PC renders deeper | R | any | all |
| Deep zoom | To about 0.5 m a pixel, drawn by the PC from BMS's own terrain and textures on demand; no internet, no disk cache; without the PC the bundled levels enlarged. | PC `/api/maptile` | R | e, f (close to a field) | all |
| Label size | 100-200 % per device (LABEL SIZE in the map's menu), for small screens and VR passthrough. | Device pref | — | a; ! | KNEE |
| Landmarks | Borders, provinces, towns (Towns → Mission rings the target town amber; Cities; Off). | Natural Earth (bundled) | — | — | — |
| Bearings MAG / TRUE | Bullseye and BRA figures magnetic by default (as the HSD and FCR show them), true by choice. | Jet's variation / BMS's MagVarMap | R | e; !! | — |
| Sun | In 3D a small sun 70 dp from the jet toward the sun's azimuth with its elevation ("SUN 34°"). | Shared memory | R | e; ! | — |
| Zoom | + / − (48 dp by finger), pinch, double tap, wheel (×1.12 a notch, gliding); north up only; covers its box. | — | — | — | all |

### 4.5.4 Taxi

What it is: the ground chart of the field the jet is on (or the mission's departure), with the taxi route and clearance. 1,968 airfields across all theaters, drawn by the app from BMS's own airfield data and the field's 3D model.

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Chart | Pavement (from the field's own 3D model where it tiles), runways with numbers and true headings ("09L 084°T"), taxiways with letters where BMS places its signs, hold-short points, buildings, control towers (violet, TWR), arresting cables (amber across the strip, CABLE), every parking spot with BMS Ground's number (circle = small stand, square = no size limit, red = alert cell, domed bay = under a shelter or hangar). | Bundled | — | d, f; !!! | KNEE, 2ND, VR (board) |
| Runway pills | **RWY 09L** etc.: the runway in use. BMS parks the jet on the half of the ramp nearest the active runway, so the spot usually decides it. | Shared memory, radio | R | d; !!! | KNEE |
| **Taxi out** / **Taxi in** | Out: from the parking spot to the runway. In: from the runway landed on to the spot Ground gave, in the reciprocal end's network (the numbering Ground uses after landing). | Bundled routing | — | d, f; !!! | KNEE |
| Spot picker and list | Pick the parking spot on the chart or in the list; the list keys the spot shapes. | — | — | d, f | KNEE |
| Clearance | "Taxi to runway 09L via A. Hold short runway 09L.", the route drawn, a turn at each junction, the length of each leg. BMS radios only letters; the turn-by-turn wording is the app's. | — | — | d, f; !! | KNEE |
| Radio automation | With the debug log: Ground's and Tower's calls select the runway (taxi out, line up, takeoff) and, after landing, Taxi in on the runway cleared to land with Ground's spot; a pilot's pick afterwards wins. | Debug log | R | d, f; !! | HOTAS (no touch needed) |
| Turn, North up, Night chart, My jet, **Aa** | The chart turns (fit to page, by 90°), **North up** puts it back; a dark look for night; the jet drawn on the chart; **Aa** steps the label size. | Prefs | — | d | KNEE |
| Cards sheet | Stacked (tablet upright, phone): the chart takes the page, the cards sit in a sheet under it, dragged or tapped, folding to a handle. Side by side when wider than tall. | — | — | d | KNEE |
| **Airfield info** fold | The airfield's Info box under the cards: coordinates, elevation, runways, every frequency. | Bundled + live stations | R | d, f; !! | KNEE |
| Carriers | Nineteen ships from BMS's own 3D models (outline, angled deck, wires, catapults, lifts, island, hull number); with ACMI on, the jet at its place on the deck following the ship. No runway pills, no route. | Bundled + Tacview | R | d, f (carrier ops) | KNEE |
| No other aircraft | Ground charts deliberately draw no other traffic (unreadable and imprecise). | — | — | — | — |

### 4.5.5 Radio

| Element | What it does | Source | BMS files | When | Hands |
|---|---|---|---|---|---|
| Call list | Every radio call of the session (up to 2,000), newest at the bottom, followed unless scrolled up; sim time; parties worked out from BMS's own CommFile order; coloured as BMS's subtitles (tower green, flight red, standard blue). | Debug log | R | d-f; !! | KNEE, 2ND |
| Group chips | ATC, AWACS, Tanker, My flight, Flights, Other. | — | — | e | KNEE |
| Search | Over the calls. | — | — | g | DESK |
| Strip chooser | Radio strip lines (off/1/2/3/4/6). | Device pref | — | a | DESK |
| Off state | One line saying what to switch on (debug mode, Display Radio Subtitles). The tab shows by itself while the PC has a log, or always by choice. | — | — | a | — |

### 4.5.6 AWACS (opt-in)

What it is: a GCI console for a human controller in multiplayer, or a pilot who wants the picture. Turned on per device in Setup → Preferences → Opt-in features.

| Panel | What it does | When | Hands |
|---|---|---|---|
| Picture | Picture call, hostile groups, friendlies with fuel. | e | DESK (controller) |
| Contact | Details, bullseye and BRAA calls. | e | DESK |
| Control | The flight controlled: threats with BRAA, aspect, closure, merge time, intercept vectors, nearest field and fuel. | e | DESK |
| Measure | Bearing and range A to B, closure, intercept, fuel. | e | DESK |
| Calc | Time and fuel for a distance, bullseye to BRAA, time to merge. | e | DESK |
| Layers | Filters (friendlies, hostiles), altitude band, vector length, group radius, commit range. | e | DESK |
| Alerts | Merges, commit range, radar spikes, missiles, low fuel. | e | DESK |

Hostile contacts follow the PC-wide opt-in; without it the page shows friendlies only, with a note.

## 4.6 Command (PC window only)

What it is: a campaign editor for `.cam`, `.tac`, `.trn` saves and the theater's campaign database files, replacing the unmaintained Mission Commander. PC only, and only while the window reads BMS on that PC. A desk workspace with its own dense look (no cards: folds, tables, inspectors), approved separately by the owner.

| Element | What it does | BMS files | When | Hands |
|---|---|---|---|---|
| Toolbar | **Open…** (every theater's campaign folder, starts and BMS's own files marked, recent files, Windows' dialog, drag-and-drop), **Save as…**, **Overwrite…** (asks), **Undo**, **Redo**, **Reload**; Ctrl+O/S/Z/Y. | R / **W** | b, g; campaign makers | DESK |
| Identity line | Theater › file · version · kind · edits; "BMS's own"; **Edit BMS's campaign start** / **Restore BMS's original**; **This file is mine** / **Not mine after all**. | — | — | DESK |
| Page strip | **Map**, **Units**, **ATO**, **Objectives**, **Teams**, **Campaign**, **Pilots**, **Stats**, **Checks**, **Files**. | — | — | DESK |
| Layers panel (left) | Layers and filters with their legend (BMS's icons or the app's symbols), **Fewer symbols when zoomed out**; folds and resizes. | — | — | DESK |
| Map (centre) | Every side: objectives by type and owner, front lines, links, air-defence rings, squadrons, flights, packages, ground units, routes, task forces; BMS chart style; tools **Select S, Area A, Move M, Clone C, Link + L, Link − K, Owner O, Ruler R, Assign G**; **Find**; **Save picture…**; right-click menus per kind. Team flags beside team names. | R | — | DESK |
| Inspector (right) | Whatever is selected: flights (callsign, mission, **Aircraft type**, seats and pilots, laser code, fuel, skins, waypoints with times recalculated, loadouts per hardpoint), packages, squadrons (base, roster, 48 pilots, stores), battalions, brigades, task forces (orders, **Halt**, NoPlan, Set by HQ, Advanced), objectives (deltas in a save; the whole record in a start). | — | — | DESK |
| Drawer | The page's table (sortable, frozen key columns, scroll bars), resizable. | — | — | DESK |
| Units page | **Add…** (squadron at an airbase or carrier, flight, battalion, brigade, task force), clone, delete; bulk (resupply all, full rosters, reset spotting, a team's units to another, every unit of a class to another, air defences on every objective of a type, **Hold air defence and artillery where they are**); **Export CSV…**. | — | — | DESK |
| Teams page | Stance matrix, name, colour, flag, motto, experience, priorities, actions, air tasking requests, airbase schedules, add a team. | — | — | DESK |
| Campaign page | Header fields, clock, campaign period, bullseye, TE settings; **Shift Times** with the d/h/min picker (Later/Earlier, presets, "Shift 2 h 25 min later", clock before → after); occupation map painted; events; POL. | — | — | DESK |
| Pilots, Stats, Checks | Pilot and callsign usage; stats per team and type; one report with **Fix** and **Fix all**. | — | — | DESK |
| Files page | The theater's database files as tables (`Stations+Ils.dat` with out-of-band frequencies in red and ILS slots named by runway end, `RadioMap.dat`, `TePlanes.lst`, `TeUnits.lst`, `TeNavalUnits.lst`, `InvalidAcTypes.XML`, `MissionData_*.xml`, `CampObjData.XML`); **Save**, **Read again**, **Add row**, **Delete row**, **Restore BMS's original**. | **W** with backup | rare | DESK |
| Saving rules | Save as a copy by default (`<name> (edited)`); Overwrite asks and only for the pilot's own save; BMS's own files only as a copy; every file verified before it replaces the old; BMS's files copied once into `Campaign\BMS Companion Backup\Command\` with a README. | **W** | — | — |

## 4.7 Reference

What it is: everything a pilot looks up, bundled in the app (works with no PC), for every theater. A **theater picker** beside the page keys chooses which theater's data every page shows (imported theaters marked with a small green arrow). A search key opens global search.

### 4.7.1 Airfields

| Element | What it does | Source | When | Hands |
|---|---|---|---|---|
| List | Every field of the theater, a pinned search (name or ICAO), A-Z scrubber; sub-tabs **Navaids** and **Radio**. On a wide screen the list folds away once a field is picked; back brings it. | Bundled | h, b, f (divert); !! | DESK, KNEE |
| Field page: ground chart | The chart as a recognisable thumbnail; a tap opens the full chart (the same page as Fly → Taxi). | Bundled | b, d; !! | KNEE |
| **Info** box | Under the chart: coordinates as BMS shows them (LAT, LNG, for typing into the DED), elevation; one line per runway (length in feet bold, metres, width); every frequency in divert order (Approach, TACAN, Tower with its VHF, Ground, ILS, ATIS, Base Ops, LSO). Tap any figure to copy. Live from the PC's `Stations+Ils.dat` when linked. | Bundled + live | f (divert), b; !!! | KNEE |
| Runways, ILS, ATC patterns, nearest diverts, navaids | Cards on the field page; runway-end cards with cable distances. | Bundled | b, h | DESK |
| Instrument charts | The approach/departure plates of theaters that ship them (Korea AIP, Balkans, Hellas, Israel); the chart viewer: swipe pages when fitted, pinch/drag zoomed; **Add to kneeboard**. | Bundled PDFs as pictures | b, f; !! | KNEE |

### 4.7.2 Map

The theater map with its airfields, every map style, deep zoom from the PC; a search with suggestions (↓ ↑ Enter Escape) that flies to the pick (an airfield close enough for its diagram). Phases h, b.

### 4.7.3 Threats

| Element | What it does | When | Hands |
|---|---|---|---|
| List | SAMs, AAA, radars, MANPADS, aircraft, AAMs, ships; each with both RWR symbols (ALR-56M green, ALR-93 cyan; alternating symbols flash). | h, c, e (mid-mission lookup); !! | KNEE |
| Threat page | RWR symbols as the scope draws them, HARM/ALIC codes, engagement envelopes, **ECM programs** (the system's radars, their bands per mode, the ALQ-131/184 program covering them), **In-game pictures** (battalion and ships drawn by the PC, folded until opened), a credited photograph where a free one exists, the TacRef text. | h, c | DESK, KNEE |
| Range chart | Threat ranges compared. | h | DESK |

### 4.7.4 Arsenal

Every flyable aircraft type and every store. Aircraft: per-theater variants (drop-down), specs, station-by-station loadouts with rack capacity. Stores: picture, Tactical reference, General info, **Carried by** (one row per family, opening to variants), Data, other TacRef sections. Phases h, b.

### 4.7.5 Cockpit (the handbook; a Reference page in the overhaul)

| Item | What it is | When | Hands |
|---|---|---|---|
| **F-16 HOTAS** | Stick and throttle illustrations; tap a switch for what it does in each mode, including 4.38.2's targeting pod functions. | h, a; !! for learners | DESK |
| **F-15C HOTAS** | The same for the F-15C. | h | DESK |
| **Checklists** | Normal and emergency, with check-off and **Previous / Next**; one Starting Engine checklist for F-16 blocks 40/42/50/52; a warning and caution light index with first actions (F-16 and F-15C). | d (ramp start), e/f (emergency); !! | KNEE |
| **Comms & Brevity** | Tabs: Brevity, CAS / 9-Line, ATC, Tanker, AWACS, Radio calls, NATO, IFF, Glossary; search abbreviations; CAS flow, authentication, AI commands. | h, e; ! | KNEE |
| **HARM & RWR** | Tabs: ALIC codes, HARM modes, RWR emitters, RWR symbols (each modifier drawn), RWR controls; a row opens its threat. | h, e (mid-mission lookup); !! | KNEE |
| **Encyclopedia** | BMS's TacRef database browsed. | h | DESK |
| **Tools** | Calculators that need no PC: Bearing & distance between airfields, Descent planner (glidepath), **Wind triangle** (heading to fly, wind correction, ground speed, head/cross components; ICP-key input opt-in), Turn performance, Fuel & bingo, Unit converter, Speed TAS / Mach / CAS (ISA). | b, e (wind triangle in flight); ! | KNEE, DESK |
| **Bullseye Trainer** | An SA game: five modes (Plot the call, Call your bullseye, BRAA from bullseye, Clock & reciprocal drill, Theater map), three levels (Rookie, Wingman, Flight Lead), an ICP-style keypad, scores and grades. | h | DESK, KNEE |
| **Favorites** | Bookmarks (a star on detail pages). | h, e | all |

## 4.8 Setup

What it is: setting the program up, in four pages (built from the plan's phase 6). It opens on Connection while not linked, else on the page used last.

| Page | Cards (PC window) | Cards (Android) | Cards (browser) |
|---|---|---|---|
| **Connection** | Where BMS runs (**This PC** / **On another PC**), PC status, remote connection (a client's link), **Connect your devices** (browser address with QR code, Android and laptop steps, **Browser access** on/off, **Allow through Windows Firewall**, connected devices) | Connection (**Find BMS PC**, address and port, **Connect**), status | "Connected through a browser" |
| **Falcon BMS** | **BMS config ›** entry (opt-in), **Falcon BMS installs**, **Setup checklist** (live checks with a fix button each: BMS found, network, briefing export, DTC, live data, AWACS feed, EZBoards, .NET 8), **Falcon BMS settings** (EZBoards folder and generate on PRINT, Tacview host/port/password, BMS folder, screenshots folder, network port, **Edit Falcon BMS User.cfg**, ACMI recordings count/size and **Clear (to Recycle Bin)**), **Theaters** (import), **Cockpit displays (MFDs)**, **Radio log & automatic taxi** | installs, Theaters, MFDs, Radio log | the same as Android |
| **Preferences** | **Mission source** (the mode switch), **Mission pages** (Show the Files page, Shortcuts on the rail), **Opt-in features**, **Graphics** (renderer, Go easy on this machine), **Start-up and closing** (Start with Windows, Start minimized, keep running in the tray) | Mission source, Mission pages, Opt-ins | Mission source, Opt-ins |
| **Help** | **About and updates** entry, guide steps 1-11 | About, steps 1-9 | About, steps 1-5 |

### 4.8.1 The opt-in features card

| Switch | Kept for | What it turns on | Why it is opt-in |
|---|---|---|---|
| **Show the AWACS page** | this device | Fly → AWACS | Few pilots control. |
| **Show the Config section** | this device | Setup → Falcon BMS → BMS config › | A wrong setting can stop BMS starting. |
| **Show hostile contacts (live)** | every device (PC) | Enemy aircraft, ships, ground units, live SAMs from the Tacview feed on maps, Picture card, AWACS, VR boards | So the app is not a cheat (multiplayer servers). |
| **Pen on the VR boards (experimental)** | every device | A pen button on each VR board for OKB's drawing | Untested in a headset; OKB experimental API. |
| **ICP keys for the wind triangle** | every device | Assigned keyboard keys or controller buttons type into the wind triangle; **Assign keys…** | BMS sees the same presses (they also type into the DED). |

### 4.8.2 Other Setup cards worth naming

| Card | What it does | BMS files | When |
|---|---|---|---|
| **Falcon BMS installs** | Every install on the PC (registry) plus added folders; one click makes one active (every device follows; the Planner goes back to the briefing, unsaved Planner edits dropped); rename, remove from list. For pilots with two BMS versions side by side. | R | a, rare |
| **Theaters** | Every theater of the PC's BMS: NOT IN THE APP → **Import**; IMPORTED (date, size) → **Import again**, **Remove**, **Save log…**; CHANGED SINCE; NOT INSTALLED; BMS IS ON IT; georeference verified / fitted / unverified ("borders left out"). A progress bar with stage, share, time so far and left, **Cancel**. Any device asks, the PC builds; seconds on a known terrain, minutes on a new one. | R (writes only `%LOCALAPPDATA%`) | a, rare |
| **Radio log & automatic taxi** | Debug log status (off / waiting / live), the two BMS switches to set, the radio strip lines, the Radio tab always shown, **Delete old debug logs** (off by default; keep last N sessions or days; to the Recycle Bin; **Delete old logs now**). | **W** (Recycle Bin, opt-in) | a |
| **Mission pages** | Show the Files page; Shortcuts on the rail (Field, Map, Dash, Brief, Comms, Radio, Wx, Boards, Wind). | — | a |

### 4.8.3 BMS config › (the Config section, opt-in)

BMS's own `.cfg` settings (273 options of 4.38.2's stock file, grouped, described in BMS's own words). **Click to Back Up and Enable** copies `Falcon BMS User.cfg` once into `User\Config\BackUp`; three profiles (1 = a copy of the original, 2 and 3 empty = defaults); pick **User** or **VR** file and a profile; switches, lists, boxes; search by name or meaning; the settings the file holds listed first and marked, everything else dim at its default; the ⋯ menu makes a profile active, copies one into another, or restores the original. The Launcher's own block is carried across untouched. **W** with backup. Phases a, rare. DESK.

### 4.8.4 About and updates

Version; **Download** (release notes of every version between, rate and time left, checksum check, resumable) and **Install** (Windows: the MSI replaces the program; Android: the APK); credits (Falcas for WDP, WeatherGen, Natural Earth, OurAirports, flag-icons, each photograph's author and licence). The app checks GitHub once, quietly, at start. Phases g/a, rare.

## 4.9 The PC program itself

| Element | What it does | When |
|---|---|---|
| **Server page** | The light face: status tiles (BMS running/3D/theater, AWACS feed, briefing, connected devices), **Open the full app**, Connect your devices (QR), Falcon BMS installs, Setup checklist, Falcon BMS settings, Is Falcon BMS on another PC?, Activity (devices seen, recent log), Start-up and closing, Graphics. Unchanged in structure by the overhaul (takes the palette). | a; then left running |
| One copy only | A second start brings the running window forward (also from the tray). | — |
| Start-up | Start with Windows (per user), Start minimized (on the taskbar without focus), `--tray`. | a |
| Graphics | Renderer Automatic (Direct3D) / OpenGL / Software (restart), **Go easy on this machine** (one live reading a second). For older Intel HD graphics. | a, rare |
| Prerequisites | First-run check for .NET 8, WebView2, OpenKneeboard with links to the makers' pages; shown once per version, then only while something is missing. | a |
| Port | 47474 (TCP: API, browser version, VR boards), 47475 (UDP discovery); never moves by itself, because every OKB address depends on it. | a |
| Error log | `%APPDATA%\BMS Companion\error.log`. | g (reporting) |

## 4.10 VR boards and the browser kneeboard layout

What it is: the browser version doubling as an OpenKneeboard Web Dashboard, laid out for a board a few hundred points wide, drawn as **paper** (day, or night). Each board is its own address `http://localhost:47474/kneeboard/<n>`, one OKB tab each, configured on the PC (Plan → Kneeboards → VR boards). The server titles each tab ("BMS KB 2 (Live map)"). No controls: OKB's bound next/previous page buttons turn pages; the pages are laid as a ring so a button always has somewhere to go; a faint page counter in a corner and a fading bubble say what the turn did.

| Board kind | What it shows | Pages / turning | Configure | When |
|---|---|---|---|---|
| **Live map** | The Mission map, following the jet. | Pages are zoom steps. | Layers, jet look (size preset or dp, shape, colour), all airfields. | e; !!! for VR |
| **Briefing** | The whole briefing packed onto a sheet or two (measured, set down a print size to fit). | 2 | — | c, e |
| **Flight plan** | Steerpoints with time, heading, distance, altitude. | 2 | — | e |
| **Comms ladder** | Agencies, callsigns, preset channels. | 2 | — | d-f |
| **Tankers & AWACS** | Who is on station, with TACAN and frequencies. | 1 | — | e |
| **Mission threats** | Every threat the briefing names. | 3 | — | c, e |
| **HARM / ALIC codes** | The ALIC table, for typing into the HARM. | 1 | — | e |
| **Ground chart** | One page per runway of departure, arrival, alternate (each once, departure first; a field the jet stands on first), turned to fill the page; no route. | up to 16 | Fields (dep/arr/alt), day/night chart. | d, f; !!! |
| **Live taxi** | Wherever the jet actually is (nearest charted field within 2 nm under 150 kt), heading up; carriers through the feed. | Pages are zoom steps. | Day/night. | d, f; !!! |
| **Instrument charts** | Plates of the briefed fields. | up to 60 | Fields. | f |
| **Hostile picture** | The AWACS picture, nearest first (with the opt-in). | 1 | — | e |
| **HTML Briefing kneeboards** | html_brief's exported pages. | 12 | — | c, e |
| **Notes** | The pilot's Noteboard, refreshed every 4 s. | 2 | Board 1, 2 or both. | d-f |
| **Cockpit kneeboard pages** | Every cockpit kneeboard half BMS will show, whoever wrote it (BMS originals left out), following changes. Replaced a pilot's script that split the DDS pages for OKB. | 32 | — | d-f |

Other board behaviours:
- **☰ menu** on a board: **Print size** (laid out at a few hundred points whatever the pixel size), **Board shape** (OKB reshapes the tab to the pixel size asked).
- **Pen** (opt-in, OKB 1.9+): a pen button at bottom left hands the VR cursor or a tablet pen to OKB's drawing; the next page turn ends drawing and still turns the page; a board can be set to always draw (PEN on its row). Not yet tried in a headset.
- **`/kneeboard`** without a number is the whole app in a board layout: an auto-hiding ☰ for sections and Mission pages, a ⋯ for the page's options, paper with a night button. Its ☰ still lists Mission, Reference, Cockpit (the overhaul leaves boards unchanged).
- The boards follow the Mission section's mode and the hostile-contacts setting. There is no MFD board (in VR the cockpit's own MFDs are in front of the pilot).

## 4.11 Behaviours a pilot notices without pressing anything

| Behaviour | What the pilot sees | Phases |
|---|---|---|
| A new mission starts clean | At a PRINT of another flight (EZBoards) or another flight opened/populated (WDP), the Planner's earlier lines, PPTs, targets and nav offsets vanish from the cartridge; maps lose selections and measures; attack pages reset. Silent. | b |
| A mode switch cleans | The same, plus the other mode's kneeboard halves for an earlier flight back to BMS's originals. Silent. | b |
| An install switch | Every device follows; the Planner returns to the briefing, unsaved Planner edits dropped. | rare |
| An imported theater appears | In every theater picker with a green arrow; Android copies it from the PC. | rare |
| Live frequencies | An edited `Stations+Ils.dat` frequency shows as edited everywhere while linked. | b, f |
| Sync | Changing something on the PC shows on the tablet; navigation is taken only when a device becomes active. | constant |
| Screen awake | Android keeps the screen on while the Mission section is open. | d-f |

## 4.12 Everything the app writes into the BMS installation

| Feature | Writes | Safeguard |
|---|---|---|
| Config (opt-in) | `User\Config\Falcon BMS User.cfg` / `VR.cfg` and profiles | Off until enabled; original copied once to `BackUp\` with a README; restore in the ⋯ menu. |
| Make weather | New `BMSC <name>.fmap` maps; update maps for a series | BMS's four maps never changed; replaced update maps backed up with a README. |
| Planner: Save to DTC, F-15 SIT lines | Cartridge `User\Config\<callsign>.ini`; the save's mission file `<save>.ini` | As WDP: directly, no backup, only the changed keys; never creates a missing mission file; never a campaign start. |
| Upd Kneeboard | Cockpit page files `7982-7997.dds`, `1403-1418.dds` | Format kept, untouched half kept, no file created; **Put BMS's page back**. |
| Planner file windows | `User\BMS Companion Planner\…` (DataCards, codewords, backups, pictures) | Only WDP's file types; Replace asked. |
| New mission / mode switch / Open mission with Clear | Removes leftovers from cartridge and mission files; restores BMS kneeboard halves | Values changed since are kept; "Keep them" keeps lines/PPTs. |
| EZBoards (EZBoards mode) | Its claimed kneeboard pages | EZBoards' own behaviour. |
| Command | `.cam`/`.tac`/`.trn`, campaign database files | Copy by default, Overwrite asks, verified writes, BMS files backed up once with a README, restore. |
| Screenshots, ACMI, old debug logs | Deletions | To the Recycle Bin. |
| Never | Everything else; WDP's own folder; theater import (only reads); Populate (snapshot in `%APPDATA%`). | — |

Every write goes through a temp file and an atomic move and never throws: a refusal comes back as a sentence on the page.


# Part 5. When each function is used

This part reorganises Part 4 by time. A pilot's evening runs through eight phases; each has its own device, its own hand state and its own tolerance for density.

## 5.1 The phases at a glance

| Phase | Typical length | Where the pilot is | Device in hand | Hands | Tolerance for density | What goes wrong if the app is slow or unclear |
|---|---|---|---|---|---|---|
| (a) Setup | Once, 10-30 min; again after an update or a new PC | At the desk, BMS not running or in 2D | The PC window; then each device once | DESK, both hands free | High: reads every word | The pilot gives up and leaves a forum post ("nothing shows"). |
| (b) Desk preparation | 10-60 min per mission | At the desk, BMS in 2D (campaign or TE screens) | PC window beside BMS, or a second monitor; sometimes a tablet on the desk | DESK, mouse and keyboard | Highest: dense tables are welcome | Errors land in the cockpit (wrong cartridge, missing kneeboard pages). |
| (c) Briefing | 5-15 min | At the desk or already seated, BMS in 2D after PRINT | Tablet or PC; VR pilots before putting the headset on | DESK or KNEE | High: reads paragraphs | Pilot flies without knowing threats or frequencies. |
| (d) Ground and taxi | 5-20 min | In the 3D cockpit, on the ramp | Tablet on the knee or on a stand; VR board; second monitor | KNEE, one hand free; VR page turns | Medium: one chart, one route, big figures | Taxi to the wrong runway; ATC calls missed. |
| (e) Flight | 30-120 min | In the cockpit, hands on HOTAS | Tablet glanced at; VR boards; MFDs on a touch screen | HOTAS; a glance of 1-2 s; one finger when the autopilot is on | Lowest: one figure per glance | Lost situational awareness; fuel or threat missed. |
| (f) Recovery | 10-20 min | Returning, approach, landing, taxi in | As (d) | HOTAS then KNEE | Low, then medium on the ground | Divert data not found; taxi-in spot unknown. |
| (g) After the flight | 5-15 min | Back in 2D or out of BMS | PC window | DESK | High | Little, except clean-up and reporting. |
| (h) Reference, any time | Seconds to an hour | Anywhere: on the sofa, at work, mid-mission | Phone, tablet, browser | Any | Varies | A lookup mid-mission must take under 10 s. |

## 5.2 Phase by function matrix

Legend: ● main use, ○ occasional use, blank none. The "Device" column is the typical device in that phase (P = PC window, T = tablet, Ph = phone, B = browser, V = VR board).

| Function | a | b | c | d | e | f | g | h | Device |
|---|---|---|---|---|---|---|---|---|---|
| Home (status lamps, next step) | ● | ● | ○ | ○ | | | ○ | | P, T |
| Setup → Connection | ● | | | | | | | | P, T, Ph |
| Setup → Falcon BMS (checklist, settings) | ● | ○ | | | | | ○ | | P |
| Setup → Preferences, opt-ins | ● | | | | | | | | all |
| Setup → Help, About, updates | ● | | | | | | ○ | | all |
| Mode switch | ○ | ● | | | | | | | P, T |
| Planner (all pages) | | ● | | | | | | | P (mouse); T possible |
| Open mission… / Pick a flight | | ● | | | | | | | P |
| Save to DTC | | ● | | | | | | | P |
| Populate from Planner | | ● | | | | | | | P |
| Upd Kneeboard | | ● | ○ | | | | | | P, T |
| Noteboard editor | | ● | ○ | | | | | | P, T |
| Kneeboards page (viewing) | | ○ | ● | ○ | | | | | T, P |
| EZBoards generate | | ● | | | | | | | P (by itself on PRINT) |
| VR boards configuration | ● | ○ | | | | | | | P |
| Make weather | | ● | | | | | | | P |
| Briefing page | | ○ | ● | ○ | ○ | | | | T, P |
| Fuel plan | | ● | ● | | ● | ● | | | T |
| Target pictures | | ○ | ● | | | | | | T |
| Comms page | | | ● | ● | ● | ● | | | T, V |
| Weather → Mission weather | | ● | ● | | | ○ | | | T, P |
| Files tab | | ○ | ○ | | | | ● | | P, T |
| Screenshots (Media) | | | | | | | ● | | P, T |
| Dashboard | | | ○ | ● | ● | ● | | | T, second monitor |
| Live MFDs / MFD full page | | | | ● | ● | ● | | | T (touch), second monitor |
| DED / PFL card | | | | ● | ○ | | | | T |
| Map (Mission map) | | ○ | ● | ● | ● | ● | | | T, V |
| Airfield card | | | | | ○ | ● | | | T |
| Taxi | | ○ | | ● | | ● | | | T, V |
| Radio page / strip | | | | ● | ● | ● | ○ | | T |
| AWACS (opt-in) | | | | | ● | | | | P or T (controller) |
| Command | | ● | | | | | ● | | P only |
| Reference → Airfields | | ● | | ○ | ○ | ● | | ● | all |
| Reference → Map | | ○ | | | | | | ● | all |
| Reference → Threats | | ○ | ● | | ● | | | ● | all |
| Reference → Arsenal | | ○ | | | | | | ● | all |
| Reference → Cockpit (HOTAS, checklists) | ○ | | | ● | ○ | ● | | ● | T, Ph |
| Reference → Cockpit → Comms & Brevity | | | ○ | | ● | | | ● | T |
| Reference → Cockpit → HARM & RWR | | | ○ | | ● | | | ● | T |
| Reference → Cockpit → Tools (wind triangle etc.) | | ● | | | ● | | | ● | T |
| Bullseye Trainer | | | | | | | | ● | Ph, T |
| Global search | | ○ | ○ | | ● | | | ● | all |
| Theater import | ● | | | | | | | | P (any device asks) |
| Installs switch | ○ | ○ | | | | | | | P |
| Config section (opt-in) | ● | | | | | | ○ | | P |
| Server page | ● | | | | | | ○ | | P |
| VR boards (in use) | | | ○ | ● | ● | ● | | | V |

## 5.3 Each phase in detail

### (a) Setup

- **When:** first install; after an update; a new device; a new PC; a second BMS install; a theater add-on installed.
- **Device:** the PC window first (it is the only device that can be set up without a link). Then the phone or tablet, once, to link (QR code or Find BMS PC). VR pilots then configure boards on the PC and paste addresses into OpenKneeboard.
- **What the pilot needs:** a single list of what is missing and the button that fixes each item; reassurance that nothing in BMS is changed; the address for each other device.
- **Today:** Setup is spread over the server page, Setup → Connection, Setup → Falcon BMS and a checklist. The overhaul's Home has a **Get started** block and status lamps that open the right card.
- **Frequency:** once; criticality very high (a failed setup is a lost user).
- **Hand state:** DESK, full attention.

### (b) Desk preparation

- **When:** after choosing a mission in BMS's 2D screens and before entering 3D. It is where most of the pilot's time in the app is spent in WDP mode.
- **Device:** the PC window, often on a second monitor next to BMS's 2D screens; Alt-Tab between them otherwise. Some pilots plan on a tablet with a finger.
- **The order (both modes):** weather chosen and saved in BMS → DTC SAVE in BMS and save → PRINT in BMS → (WDP mode: Open mission… → plan → Save to DTC → LOAD + SAVE in BMS's DTC window → Populate from Planner) → Upd Kneeboard → (html_brief) → TAKEOFF.
- **What the pilot needs:** to know which step is next and which are done; dense tables; nothing that moves while typing; a clear "saved" state for the cartridge.
- **Functions:** Planner (all pages), Steps panel, Make weather, Kneeboards (Upd Kneeboard, EZBoards, VR boards), Command for campaign makers, Reference for target/threat study.
- **Hand state:** DESK; mouse and keyboard; pixel-dense WDP pages accepted (the pilots know WDP).

### (c) Briefing

- **When:** after PRINT (EZBoards mode) or Populate (WDP mode), before TAKEOFF; often while BMS loads the 3D world (that load takes one to three minutes, and many pilots read the briefing then).
- **Device:** tablet (couch-style reading), PC window; VR pilots read before the headset goes on, or through VR boards afterwards.
- **What the pilot needs:** the whole mission in reading order: situation, package, steerpoints, threats with pictures, weather, comms, fuel plan, loadout and drag.
- **Functions:** Brief → Briefing, Comms, Weather; target pictures; Kneeboards (to check what will be in the cockpit).
- **Hand state:** DESK or KNEE; reading.

### (d) Ground and taxi

- **When:** in 3D, from spawn on the ramp to line-up. Cold start takes 5-15 minutes, a hot start less.
- **Device:** a tablet on the knee or on a stand beside the seat; a second monitor; VR boards.
- **What the pilot needs:** the ground chart with the route from the jet to the runway, the clearance in words, the runway in use, the frequencies (Ground, Tower), a checklist, the cartridge loaded correctly (DTC card).
- **Functions:** Fly → Taxi (with radio automation), Dashboard (Comm ladder, Airbases, DED, MFDs for the ramp start), Reference → Cockpit → Checklists, Radio strip.
- **Hand state:** KNEE, one hand often on the mouse in the cockpit or on the throttle; VR pilots turn pages with a bound button. The tablet is a few feet away: large targets matter.

### (e) Flight

- **When:** take-off to the start of recovery.
- **Device:** a tablet glanced at; a second monitor; VR boards; MFDs on a touch screen beside the main monitor (a whole user group exists for this: home-cockpit builders).
- **What the pilot needs:** one figure per glance (bullseye, fuel state against bingo, time to TOT, next steerpoint), the map with the jet and threats, the radio, the live MFDs.
- **Functions:** Fly → Dashboard, Map, Radio, AWACS (controller); Reference lookups (RWR symbol, HARM code, brevity term) while the autopilot holds; Tools → wind triangle.
- **Hand state:** HOTAS. A 1-2 s glance. A tap only when the autopilot is on, or during a lull. VR: page turns only, no pointer (OKB has no mouse in game unless the pen opt-in is on).
- **Density:** lowest. Glanceable. Nothing should need reading of a sentence.

### (f) Recovery

- **When:** egress, approach, landing, taxi in, shutdown.
- **What the pilot needs:** the recovery field's frequencies, ILS, TACAN, runway, the divert's data if the weather is bad or the field is lost, the taxi-in route to the spot Ground gave.
- **Functions:** Map → Airfield card (divert), Dashboard → Airbases, Fuel plan (BELOW MINIMUM), Reference → Airfields → Info box (coordinates to type into the DED), Taxi → Taxi in (automatic after the landing clearance with the log on).
- **Hand state:** HOTAS through the approach, then KNEE on the ground.

### (g) After the flight

- **When:** after the debrief in BMS or when BMS is closed.
- **What the pilot does:** looks at screenshots (Media), reads logs and debriefs in the Files tab, clears ACMI recordings, updates the app, edits the campaign in Command, deletes old debug logs.
- **Hand state:** DESK.

### (h) Reference any time

- **When:** independent of a mission: learning a system, preparing a campaign, curiosity, on the phone away from the PC. Also mid-mission lookups (an RWR symbol seen, a HARM code needed, a brevity term heard).
- **What the pilot needs:** fast search; offline use (the phone app works without a PC); the theater picker obvious.
- **Hand state:** any. Mid-mission lookups are from the tablet with one finger during a lull: search must find "SA-6" or "Straight Flush" or "Bogey dope" in one field.

## 5.4 Devices and how they are held

| Set-up | Device | Placement | Input | What it is best at | Phases |
|---|---|---|---|---|---|
| Single monitor, no tablet | PC window, Alt-Tab | Behind BMS | Mouse, keyboard | Planning, Setup, Command | a, b, g |
| Two monitors | PC window on the second monitor | Beside BMS, always visible | Mouse when hands leave HOTAS | Everything; Dashboard and map in flight | a-g |
| Touch screen beside the main monitor (home cockpit) | PC window full screen (F11) or browser | Fixed, below or beside | Finger | MFD full page, Dashboard | d-f |
| Tablet on the knee | Android app or browser (iPad) | Strapped to the thigh or on a stand | One finger | Taxi, map, briefing, comms, checklists | c-f, h |
| Phone | Android app or browser | In the hand or on a holder | Thumb | Reference, quick looks, setup | a, h |
| VR headset with OpenKneeboard | VR boards (`/kneeboard/<n>`) | Floating kneeboard | Bound HOTAS buttons for next/previous page and next/previous tab; optionally a VR pointer with the pen opt-in | Map, taxi chart, briefing, comms ladder, notes, cockpit pages | d-f |
| Second PC (LAN) | PC window in "On another PC" mode | Anywhere | Mouse | Planning away from the sim PC; an AWACS controller's station | b, e |
| Browser on any device | Browser version | Anywhere on the LAN | Mouse or finger | The same as the app | all |


# Part 6. Scenario walkthroughs

Each scenario is a real kind of evening. The tables name every screen in the new structure, in order. **Friction today** is what a pilot meets in the app as it stands in this worktree (the overhaul's phases 0-7 in); where the overhaul already removed a friction, the row says so. **What a pilot wants** is the outcome, not a design.

## 6.1 A first-time PC user

*A pilot who flies on one PC with one monitor read about the app on the forum. BMS 4.38.2 is installed in the default place. He has never run it.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Download the MSI from the GitHub release page. | Outside the app | Windows SmartScreen and some antivirus programs (Norton reported "IDP.Generic") flag the unsigned new executable. | To trust it: a signed program, or a sentence on the download page saying what to expect. |
| 2 | Install. Windows asks for administrator consent (the program is installed per machine). | Installer | Installer titles say "BMS Companion 1.4.5"; nothing to choose. | Nothing more. |
| 3 | First start. A **Prerequisites** check lists .NET 8 (for EZBoards' tools), WebView2 and OpenKneeboard with links to their makers. | PC window, first-run card | Three prerequisites for features he may never use look like errors. | To know which are needed for what, and that he can skip them. |
| 4 | The window opens on Home: status lamps (PC link green "This PC", Falcon BMS found / not running, Theater, Mode EZBOARDS, Briefing none, Cartridge, Live feed off, Kneeboards). **Get started** block. | **Home** | Built in the overhaul (phase 5). Before it, Home was a page of reference tiles that knew nothing of the state. | One glance: what works, what is missing, the one thing to do next. |
| 5 | **Get started** points to the Setup checklist. | Home → **Setup → Falcon BMS** | The checklist is long; each line has its own fix button or a sentence. Some fixes are in BMS (switch ACMI recording on, debug log for the radio), which the app can only describe. | The lines in the order they matter; which ones are optional. |
| 6 | Switch on the Tacview real-time telemetry in BMS for live traffic (and press F in 3D for ACMI recording). | BMS (outside the app) | A pilot on the forum saw "no live picture" with ACMI on and solved it only by redoing Setup's ACMI part; the map's empty state does not point at the exact card. | The map's empty state naming the missing switch and opening its card. |
| 7 | Optionally point Setup at EZBoards' folder and keep **Generate on PRINT** on. | Setup → Falcon BMS → Falcon BMS settings | EZBoards is a separate download; the app only runs it. | Plain words: what EZBoards is and that the app works without it. |
| 8 | Start BMS, open a campaign or TE, PRINT the briefing on BMS's Briefing screen. | BMS 2D | Nothing in BMS says the app is listening. | Home's Briefing lamp turning green and Next step changing to "Read the briefing". |
| 9 | Read it. | **Brief → Briefing** | The briefing page is long; first-timers do not know about the Fuel plan or Target pictures cards further down. | A page that reads top to bottom like the printed briefing, with the extras findable. |
| 10 | Enter 3D, look at the map and the Dashboard on the second half of his screen or Alt-Tab. | **Fly → Map**, **Fly → Dashboard** | On one monitor Alt-Tab out of BMS is the only way; full screen is per window. Many pilots then add a tablet (6.2). | A Dashboard that reads in a two-second glance. |
| 11 | Leave it running. Optionally **Start with Windows**, **Start minimized**. | Setup → Preferences → Start-up and closing; or the server page | The server page (light face) and the full app are two faces of one window; first users do not know which to keep. | One clear statement: the program must run while you fly; the window can be closed to the tray. |

## 6.2 Linking a tablet or a phone

*Same pilot, an Android tablet and an iPad in the house. The PC program is running.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | On the PC, open the device instructions: browser address with a **QR code**, Android steps. | **Setup → Connection** → Connect your devices (also on the server page) | The LAN address shown depends on the network adapter; a VPN or a virtual adapter can show the wrong one. | One QR code that works. |
| 2 | **Allow through Windows Firewall** if devices do not see the PC. | Setup → Connection | Windows asks the first time the program listens; a "Public" network profile blocks it silently. The app's button adds the rule. | The app to say "a device tried and was blocked" rather than nothing. |
| 3a | Android: install the APK from the release page (allow installs from the browser). | Outside the app | Sideloading is unfamiliar to some; no Play Store. | Clear steps. |
| 3b | Android: open the app. Home's PC link lamp is off; Get started says connect. | **Home** | Built in the overhaul. Before it, the first screen offered no Connect at all. | A Connect button on the first screen. |
| 4 | **Find BMS PC** (UDP discovery on port 47475) or type the address and port 47474, **Connect**. | **Setup → Connection** | Discovery fails across subnets, guest Wi-Fi or a mesh with client isolation; then the address must be typed. | Discovery that works, or an exact sentence why not. |
| 5 | Linked: the lamp turns green, Home shows the PC's state. Everything the PC knows now shows on the tablet; the Mission section syncs by last change. | Home | A pilot does not expect the Planner and Upd Kneeboard plans to follow him from PC to tablet; they do, which surprises in a good way. | Nothing; just consistency. |
| 6 | iPad: open the QR code's address in Safari (18.2 or newer for WebAssembly GC). Add to Home Screen for a full-screen app. | Browser version | An older iPad shows a message that the browser is too old. Browser access can be turned off on the PC. | The same app as on Android; two-finger pinch works on maps (fixed in 1.4.x). |
| 7 | Choose per-device things: label size, own-jet look, radio strip lines, rail shortcuts, Dashboard layout. | Fly → Map's menu, Setup → Preferences, Fly → Dashboard → Customize | These are spread over several places, and some sync to every device while others are the device's own; the app marks this only on the opt-in card. | To know what changes only this tablet. |

## 6.3 An EZBoards-mode campaign mission, PRINT to landing

*A campaign pilot on Korea. He uses EZBoards for the cockpit kneeboard and a tablet on the knee. No Planner.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | In BMS's campaign 2D: pick the mission from the ATO, look at weather, load the cartridge in BMS's DTC window, **SAVE**, PRINT the briefing. | BMS 2D | The order matters (weather and save before PRINT) and is only written in the guide. | A reminder of the order, at the right moment. |
| 2 | EZBoards runs by itself on PRINT. The amber **kneeboard pill** shows at the top of every page while it works. | Any page | Added in 1.4.5 at a pilot's request. | — |
| 3 | Home: Briefing lamp green ("printed 22:40"), Kneeboards lamp, Next step "Read the briefing". | **Home** | Built in the overhaul. | — |
| 4 | Read the mission: situation, package, flight plan (rows wrap), threats, airbases, loadout with drag index, Fuel plan with Bingo/Joker, Target pictures from BMS's models (✕ to remove one), weather with sun and moon. | **Brief → Briefing** | Long; the Target pictures card asks the PC to draw pictures (a second). On a phone everything is one column. | Sections he can fold and that stay folded. |
| 5 | Check the comms: presets, ladder, TACANs, tankers. | **Brief → Comms** | — | — |
| 6 | Look at the weather over the route: the mission map with fills (type, clouds, wind…), the vertical profile along the route. | **Brief → Weather** (Mission weather) | Rich but dense; the legend's sentences fold on a phone. | The one or two things that matter (ceiling at the landing field, winds at altitude) at a glance. |
| 7 | Look at the cockpit kneeboard pages EZBoards wrote (page 1 on a stock install), and optionally add his own with **Upd Kneeboard** (default in EZBoards mode: Noteboard + Target pictures, Route map + departure chart, on pages 2 and 3). | **Plan → Kneeboards** | In EZBoards mode a reading pilot goes to *Plan* to see his kneeboard; the page puts viewing first, making below. Upd Kneeboard is greyed until EZBoards has made its pages for this PRINT. | To see the cockpit pages near the briefing. |
| 8 | Click **TAKEOFF** in BMS. While the 3D world loads, read again. | BMS | — | — |
| 9 | On the ramp: the ground chart with the jet on its spot, runway in use, **Taxi out** route, clearance in words, Ground and Tower frequencies in **Airfield info**. With the debug log on, Ground's taxi call selects the runway by itself. | **Fly → Taxi** | On an iPad mini read through VR passthrough the labels were too small (fixed by Label size and **Aa**). The chart's turn and zoom buttons can cover the far runway's plates on a phone. | The route and the hold-short, big. |
| 10 | Ramp start: the checklist; the DED and MFDs on the tablet. | **Reference → Cockpit → Checklists**; **Fly → Dashboard** | The checklist is in Reference, the DED in Fly: two sections in the same minute. Rail shortcuts can be set for it. | The checklist reachable from Fly in one tap. |
| 11 | Take-off, climb, push. Glance at the Dashboard: ownship box, fuel, time to TOT, next steerpoint, threat rings. | **Fly → Dashboard** | The Dashboard is the pilot's own and must be laid out once (presets help). | Glanceable figures. |
| 12 | The map: route, tanker track, threat rings, the jet, friendlies (hostiles only if opted in). | **Fly → Map** | The side bar of layers takes width on a phone (folded there by default). | The map uncluttered by default. |
| 13 | Radio calls in the strip under the page; the Radio page for history. | **Fly** (strip), **Fly → Radio** | Needs BMS's debug mode and Display Radio Subtitles; without them the page is one line of instructions. | — |
| 14 | Target: Fuel plan says ON PLAN / AT JOKER. | Dashboard's Fuel plan card | — | — |
| 15 | Recovery: tap the home field on the map: its card with ILS, TACAN, tower, runways. Weather is bad: tap the alternate's card, or **Reference → Airfields → Info** for the DED coordinates. | **Fly → Map** airfield card; **Reference → Airfields** | A divert under pressure means leaving Fly for Reference unless the card has it (it does, since 1.4.0). | Divert data in one tap from the map. |
| 16 | Landing; the Tower's clearance names the runway; after the roll-out Ground's taxi-back selects **Taxi in** with the spot number. | **Fly → Taxi** | Works only with the log on; BMS gives a spot only when called from the runway end (otherwise "taxi to the ramp, welcome back"). | — |
| 17 | After the flight: screenshots taken in 3D; the debrief file. | **Brief → Screenshots ›**; **Brief → Files** | Screenshots under "Brief" is an odd place for an after-flight job (it was a rail entry). | — |

## 6.4 A WDP-mode strike: plan in the Planner, then fly it

*A pilot who used Falcas's WDP for years. Korea campaign, a strike flight of two F-16CMs with GBUs on a bridge. PC with two monitors, tablet in the cockpit.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | In BMS: weather chosen and saved, cartridge **SAVE**, the campaign saved, PRINT. | BMS 2D | The Planner reads the saved files: unsaved BMS changes are invisible to it. The order is in the Steps panel and the Guide. | — |
| 2 | Switch the mission source to **WDP**. Silent: the Planner's leftovers in the cartridge go. | **Plan** (switch above the pages); also Setup → Preferences | The overhaul moved the switch from every Mission tab to Plan only (it was one stray tap away on the Dashboard). Nothing confirms it. | The switch where planning happens; no surprise clean-ups in flight. |
| 3 | Open the Planner. The **Steps** panel lists the evening in ten lines (BMS steps are his ticks). | **Plan → Planner** → Steps | Steps is closed until opened; it rings the toolbar button for the next step. | — |
| 4 | **Open mission…**: theaters, newest saves, his save; then **Pick a flight**: team → package → flight, seat. First time: the leftovers question (**Clear them** / **Keep them**). Then WDP's own question: "Did you save Precision STPT in the DTC for THIS flight?" | Planner windows | Two questions in a row the first time; the leftovers one is asked once and remembered. A pilot could not find how to change flight until **Change flight ▾** was added to the identity strip. | To land on his flight with one decision. |
| 5 | DataCard: the card fills from the save and briefing; type codewords, timing, bingo (or **Fill Bingo/Joker** from the fuel plan). | Planner → DataCard | WDP's 1,000-control page, pixel faithful; small on a tablet (pinch to zoom; a finger's edit bar). | It to be WDP. |
| 6 | Performance: loadout (store picker), drag and weight, take-off and landing figures. | Planner → Performance | A pilot stopped using it when three Mk-84s went on one TER (fixed: free hardpoints first). | Figures he trusts. |
| 7 | DTC page: STPT, Targets, Lines, PPT, Open 1/2, RADIO/NAV, SYSTEMS (laser, bingo, EWS), HARM; **From mission…** on nine tabs puts known things in. | Planner → DTC | Dense; Clear All asks before wiping placed points (after a pilot lost Recon targets). | — |
| 8 | Map page: the cartridge as the HSD will show it, the mission's threats, tracks, one tap to make a PPT or line; **Add to Open bank…**. | Planner → Map | Its own options panel (WDP's MAP tab). | — |
| 9 | Attack: Pop-up (or HADB / TOSS) on the bridge; ELEV from BMS's terrain; **IP STPT at the VRP**. | Planner → Attack rail | The three attack pages sit on a slim vertical rail beside the page. | — |
| 10 | **Save to DTC** (the toolbar shows the count of unsaved edits). Writes the cartridge and the save's mission file. | Planner toolbar | The cartridge is now changed on disk, but BMS's DTC window must LOAD it and SAVE again; the app cannot see BMS's memory. | Unmissable instructions for the in-BMS part. |
| 11 | In BMS's DTC window: **LOAD**, then **SAVE**. | BMS 2D | Forgetting it means the jet flies without the plan. Steps has it as a tick. | — |
| 12 | **Populate from Planner**: the Mission section now shows this flight (briefing, route, tracks, threats, weather). "Save to DTC and populate" if edits are unsaved. | Planner toolbar | Not populated, every Brief and Fly page says **Not populated** with the button. | — |
| 13 | **Upd Kneeboard**: Mission set in WDP mode is Briefing + Weather, DataCard L + R, Coordination L + R on pages 1-3; Print. | Planner toolbar (also Plan → Kneeboards) | The table of sixteen page files with owners is dense; a Picture or Chart half needs a chooser. | — |
| 14 | Check the pages as BMS will show them. | **Plan → Kneeboards** (In the cockpit) | — | — |
| 15 | TAKEOFF in BMS. In flight the Map draws the current attack (VRP, VIP, offsets, profile) and the route; the DED card shows the Planner's targets. | **Fly → Map**, **Fly → Dashboard** | The attack drawn is "the one last changed", which surprises when a pilot looked at another attack page last. | — |
| 16 | Next mission: Open mission… of another flight cleans lines, PPTs and Open 1/2 steerpoints if he chose **Clear**; a PRINT of another flight cleans the Planner's earlier writes. | Planner; silent | Silent by the owner's decision; "Ask me again" in the Planner's Settings. | — |

## 6.5 A VR pilot with OpenKneeboard

*A pilot in a headset. OpenKneeboard (OKB) installed on the BMS PC, its next/previous page and tab bound to HOTAS buttons. No tablet.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | On the PC (headset off): add boards, pick each board's kind and options (**Configure**), **Copy every address**. | **Plan → Kneeboards** → VR boards | VR boards configuration sits at the foot of a long page under Plan; VR pilots set it once. | Set once, forgotten. |
| 2 | In OKB: one Web Dashboard tab per address (`http://localhost:47474/kneeboard/<n>`). The server titles each tab ("BMS KB 2 (Live map)"). | OKB settings | Up to 1.4.2 LAN addresses broke when DHCP changed them; now localhost. Many tabs to add by hand. | One address for all boards would be easier, but OKB needs one tab per page set. |
| 3 | Optionally: ☰ on a board → **Print size**, **Board shape** (OKB reshapes the tab). | A board in a desktop browser, or the PC's preview | — | — |
| 4 | Plan the mission at the desk (6.3 or 6.4), then headset on, TAKEOFF. | — | — | — |
| 5 | Ramp: tab to **Ground chart** (one page per runway of the briefed fields) or **Live taxi** (wherever the jet is, heading up, pages = zoom steps). | VR | Without a pointer, the route cannot be picked on the board; it shows the field and the jet. The Taxi page's choice on a tablet is published to the board. | The taxi route on the board. |
| 6 | Tab to **Comms ladder**, **Notes** (his Noteboard), **Cockpit kneeboard pages** (every page BMS shows, without moving his head to the leg). | VR | Cockpit pages board added in 1.4.5 (pilots used a script before). | — |
| 7 | In flight: **Live map**, page turns zoom in and out; **Mission threats**; **Tankers & AWACS**; **HARM / ALIC**. | VR | Layers of a board are set only on the PC; nothing can be toggled in the headset. Page turns go round a ring, so a button always has somewhere to go. | — |
| 8 | With the pen opt-in: the pen button at a board's bottom left, draw with the VR cursor or a tablet pen; the next page turn ends drawing. | VR | Untested in a headset; OKB's experimental API. | — |
| 9 | Some VR pilots use a phone or iPad mini through passthrough instead (Quest 3 hand tracking): **Label size** for the map and taxi chart. | Fly → Map, Taxi | Small screens read through passthrough need large labels. | — |

## 6.6 A multiplayer flight lead

*Four-ship on a squadron's server. Each pilot runs BMS and BMS Companion on his own PC. Hostile contacts must stay off (the server's fairness rule).*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Confirm hostile contacts are off (default). | **Setup → Preferences → Opt-in features** | One PC-wide switch, off by default since 1.3.8. The briefing's threats, PPTs and own cockpit data stay. | Certainty he is not cheating. |
| 2 | The lead plans the package in the Planner (6.4), possibly in WDP mode while the wingmen use EZBoards mode. | Plan → Planner | Each app reads only its own PC's BMS; nothing travels between pilots' PCs. | — |
| 3 | Share the plan: **Save DataCard** (`.bdc`, WDP's format), `Codewords.ini`, `PackageTiming.ini`, the DTC tab backups (`.ews`, `.pth`…), personal PPTs (`.ppi`); sent over Discord or a shared folder; wingmen **Load DataCard** and load the backups. | Planner file windows; outside the app | Manual exchange, as with WDP. | A way to hand the flight's plan to the flight. |
| 4 | Each wingman Saves to DTC on his own PC and LOAD/SAVEs in BMS. | Each PC | — | — |
| 5 | Brief the flight on voice comms from **Brief → Briefing**, the DataCard on the kneeboard, the Coordination card, the Noteboard (laser codes, figures). | Brief; Plan → Kneeboards | — | — |
| 6 | In flight: the Map shows friendlies (own side, wingmen marked); radio log names his flight's calls (**My flight** chip). | Fly → Map, Radio | — | — |
| 7 | AI wingmen or humans: Comms & Brevity for AI commands and brevity words. | Reference → Cockpit → Comms & Brevity | — | — |

## 6.7 An AWACS or GCI controller

*A squadron member who controls rather than flies, on a PC (or a laptop linked to the BMS PC) running BMS in the server or as an observer, with the Tacview stream on.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Turn on **Show the AWACS page** (this device) and, if the server allows, **Show hostile contacts** (every device). | **Setup → Preferences → Opt-in features** | The two switches have different scopes; the card marks THIS DEVICE / EVERY DEVICE. | — |
| 2 | Open the console. | **Fly → AWACS** | It sits under Fly though he does not fly; there is no section for a controller. | — |
| 3 | **Layers**: friendlies and hostiles, altitude band, vector length, group radius, commit range. | AWACS → Layers | Dense; designed for a mouse on a desk. | Mouse-dense is right here. |
| 4 | **Picture**: the picture call worded; groups; friendlies with fuel. | AWACS → Picture | Text to read aloud on voice comms; the app has no voice. | — |
| 5 | Select a fighter: **Control**: threats with BRAA, aspect, closure, merge time, intercept vectors, nearest field and fuel. | AWACS → Control | — | — |
| 6 | **Measure**, **Calc**, **Alerts** (merges, commit range, spikes, missiles, low fuel). | AWACS | — | — |
| 7 | Bearings magnetic by default (as the jet's displays); true on choice. | AWACS, map | Pilots found the bullseye figures did not match the jet's until 1.4.3 made them magnetic. | — |
| 8 | Alternatively the **Hostile picture** VR board or the Dashboard's **Picture** card for a pilot who wants the picture himself. | Fly → Dashboard; VR | — | — |


## 6.8 Making weather for a TE

*A pilot building a Tactical Engagement on the Balkans for his squadron's night: a front coming through in the afternoon, low cloud at the target.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Open the generator. | **Plan → Make weather ›** (opens Brief → Weather on its Make weather page) | A link in Plan to a page that lives under Brief; the Weather page has a read page and a write page under one key. | One place for "make", one for "read", each obvious. |
| 2 | Pick the theater (Balkans). Settings are kept per theater. | Make weather → theater selector | Before 1.3.8 one set for all theaters made a switch look like it did nothing; fixed. | — |
| 3 | **Back up this theater and enable** (once per theater). | Make weather | One more button before anything happens; explained in a sentence. | — |
| 4 | Pick a preset (Frontal day), adjust the model: pressure systems, fronts, type weights; set the seed. | Make weather → panels | A desk tool with its own dense look (folding panels, hairline rules, no cards), deliberately different from the rest of the app. | Mouse-dense is right here. |
| 5 | Place an override region at the target: long-press, drag, fade; Shift-click to select several. | Preview map | Long-press and modifier clicks are hidden gestures; on a finger device **Select several**. | — |
| 6 | **Step** / **Animate** the preview; tap a cell or type an airfield for its forecast. | Preview map | — | — |
| 7 | **Mission clock**: the series starts at the TE's own clock (the save open in the Planner, else the printed briefing's, else typed). **Save series** writes an update map per step; or **Save map** for one. | Save panel | The pilot must know the TE's start time; for a new TE there is no save yet, so it is typed. | — |
| 8 | In BMS's TE editor: Weather → **Map Model**, pick the written map, **MAPS AUTO UPDATE** on for a series (off for one map), **SAVE WTH**, save the TE. | BMS 2D (the Save panel lists these steps) | Nothing the app writes changes the mission until these steps are done in BMS; the app cannot do them. A pilot who skips them thinks the generator failed. | The app to confirm afterwards that the TE flies the map. |
| 9 | PRINT, then check: the mission's weather over the theater with the time line and the profile along the route; the Briefing's weather block. | **Brief → Weather** (Mission weather), **Brief → Briefing** | This is the confirmation step 8 lacks: if the map shows, BMS took it. | — |
| 10 | Weeks later: **Open** beside a written map loads its settings again. | Make weather | — | — |

## 6.9 Editing a campaign in Command

*A campaign maker who used Mission Commander for years, on the BMS PC. He wants a Korea campaign that starts 2 h 25 min later, one flight flying F-15Es instead of F-16s, and a SAM battalion moved.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Open the section. | Rail → **Command** (PC window, BMS on this PC) | Absent on a phone, a browser and a PC linked to another PC; the page says why when it is open then. | — |
| 2 | **Open…**: every theater's campaign folder, starts and BMS's own files marked, recent files. First open of a theater folder backs BMS's files up once into `Campaign\BMS Companion Backup\Command\` with a README. | Command toolbar | The first open writes a backup folder; the identity strip says "BMS's own" for shipped files. | Reassurance that nothing of BMS is lost. |
| 3 | The identity strip: theater › file · version · kind · edits; a file wrongly taken for BMS's by its dates: **This file is mine**. | Command | The "whose file" logic is invisible unless it says no. | — |
| 4 | **Campaign** page → **Shift Times**: Later +, 0 d 2 h 25 min, "Shift 2 h 25 min later", clock 06:00 → 08:25. | Command → Campaign | Before 1.4.5 one typed value ("+2h"); a video showed two shifts in a row. Fixed. | — |
| 5 | **Units** or **ATO**: the flight; its inspector's **Aircraft type** lists every allied squadron with a flyable type ("F-15E — 336th TFS at Osan"). The flight moves there; the loadout is cleared. | Command → Units, flight inspector | In BMS a flight's aircraft is its squadron's; the line was hidden behind "fly for another squadron…" until 1.4.5. | — |
| 6 | Map: select the battalion, **Move** tool (M), drop it; **Orders** fold; or **Assign** (G) to an objective. | Command → Map | Tool letters instead of modifier keys; Mission Commander users expect different gestures. | — |
| 7 | Objectives: in a played save only what BMS records (owner, supply, buildings). Adding or moving objectives needs the start: **Open its start: <start>**, then **Edit BMS's campaign start**. | Command → Objectives | The two models (save vs start) are BMS's, explained in one line; still surprising. | — |
| 8 | Squadron stores set to 0 come back after a while. | Command → squadron inspector | The campaign's supply cycle refills them; the app does not say so (a pilot's report; a one-line note is proposed). | To be told. |
| 9 | **Checks**: one report with **Fix** per finding and **Fix all**. | Command → Checks | — | — |
| 10 | **Save as…** (default `<name> (edited)`), or **Overwrite…** (asks; only his own save; refused if changed on disk). | Command toolbar | Fear from Mission Commander that a copy loses Link 16: it does not (the `.l16.txtpb` is copied and keyed by flight number). | — |
| 11 | Load the copy in BMS and fly it. | BMS | — | — |
| 12 | Edit `Stations+Ils.dat` for a frequency change; out-of-band frequencies are red. Save with backup; every device's Info box shows the edit while linked. | Command → **Files** | — | — |

## 6.10 Importing a theater the app does not ship

*A pilot installs a new theater add-on that the app's bundled data does not cover, or a newer version of a theater than the bundled one.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Install the add-on in BMS. Fly it in BMS once if he wants. | Outside the app | The app's Reference has no data for it; the Mission section still works on it (live data, briefing) but maps, ground charts and airfield data are missing. A newer-theater line appears in the Planner. | The app to notice and offer the import. |
| 2 | Open the Theaters card: every theater of the PC's BMS with its state: **NOT IN THE APP**, **IMPORTED**, **CHANGED SINCE**, **NOT INSTALLED**, **BMS IS ON IT**. | **Setup → Falcon BMS → Theaters** (any device asks; the PC builds) | Under Setup, not where the missing data is noticed (Reference's theater picker). | A pointer from where he noticed it. |
| 3 | **Import**: a progress bar with stage (Theater, Airports, Ground charts, Map pictures, Borders and places, Aircraft weapons and pictures), share, time so far and left, **Cancel**. Seconds on a known terrain; minutes when its terrain is new (map pictures drawn from BMS's terrain). | Setup → Theaters | — | — |
| 4 | The result's georeference: **verified** (its airfields match the real ones), **fitted** (a grid fitted for the borders), **unverified** (towns only, no borders; "borders left out"). | Theaters card | The words need explaining; a pilot reads "unverified" as broken. | One sentence: what he will see and not see. |
| 5 | The theater appears in every theater picker with a small **green arrow**; Reference, maps, ground charts and the Planner use it; Android copies it from the PC. | Reference picker; everywhere | The bundled data always wins where both exist. | — |
| 6 | After the add-on updates: **CHANGED SINCE** → **Import again**; **Remove**; **Save log…** (a zip of what it read, for a bug report; never into the BMS folder). | Theaters card | — | — |

## 6.11 Looking up an RWR symbol or a HARM code mid-mission

*In flight on Korea, autopilot on, an unfamiliar "15" on the RWR. The pilot has a tablet on the knee and wants the threat and the ALIC code for the HARM table.*

| # | Step | Where | Friction today | What a pilot wants |
|---|---|---|---|---|
| 1 | Leave the Dashboard. | Fly → Dashboard | Ten seconds is the budget; every extra tap is altitude or awareness lost. | — |
| 2a | Search: type "15". | Home's search or the search key on Reference's bar | Search is on Home and in Reference, not in Fly; two taps to reach it. Rail shortcuts do not include Threats or search. | Search one tap from any Fly page. |
| 2b | Or browse: Reference → Cockpit → **HARM & RWR** → **RWR symbols** or **RWR emitters**. | **Reference → Cockpit → HARM & RWR** | Reference opens on Airfields; Cockpit is the fifth key; HARM & RWR a card inside it; then a tab. Four or five taps. | — |
| 3 | The emitter row opens its threat: symbols on both RWRs as the scope draws them (alternating symbols flash), HARM/ALIC code, ranges, ECM program, the system's radars. | **Reference → Threats** → threat page | The theater picker must be on the mission's theater; it is a separate setting from the Mission section's theater. | The mission's theater by default while flying. |
| 4 | Type the ALIC code into the HARM; go back to the Dashboard. | Rail → Fly (remembers the Dashboard) | Back from Reference to Fly is a rail press; the Dashboard page and scroll are kept. | — |
| 5 | Or, before the flight: the **Mission threats** card/board and the **HARM / ALIC** VR board give the same at a page turn. | Brief → Briefing (threats), VR boards | Prepared pilots do not need the lookup. | — |
| 6 | A brevity word heard ("Bogey dope", "Spike"): the same path through **Comms & Brevity**, or search. | Reference → Cockpit → Comms & Brevity | As above. | — |

# Part 7. What pilots have reported

Collected from the forum thread, a user's video walkthrough, the owner's own use and the plan's audit, to December 2026. **State** is as of this worktree.

## 7.1 From pilots (forum and video)

| # | Who (forum name) | What they said, in short | What it says about the UI | State |
|---|---|---|---|---|
| 1 | wrongway, Grimberno | No easy way to change flight in the Planner; the way existed (Open mission → Find package) but nothing showed it. | **Discoverability**: an identity strip that could be pressed did not look pressable. | **Change flight ▾** added to the Planner's second row. |
| 2 | Mike 0 | Map and taxi text too small on an iPad mini on the kneeboard, read through Quest 3 passthrough. | Small screens in odd viewing conditions; labels must scale. | **Label size** 100-200 %, **Aa** on the taxi chart. |
| 3 | Sonetsu | Wants shortcuts on the rail (home-plate ground chart, wind triangle), a persistent radio log at the bottom, a "generating kneeboard" indicator, frequencies and true headings on the ground chart, ICP keypad input for the wind triangle with assignable keys. | In flight, the pilot wants **one tap** to the two or three pages he uses, and **passive** status (radio, kneeboard). He had modified his own copy to get it. | Rail shortcuts, radio strip, busy pill, true headings, ICP keys (opt-in) done. Frequencies were already in the Taxi page's Airfield info fold, which he had not found. |
| 4 | Veg, janjan, Fisu | Wanted the cockpit kneeboard pages (EZBoards, WDP pages) inside OpenKneeboard; used a separate script. | VR pilots need everything on boards; the app had the pages but not as a board. | **Cockpit kneeboard pages** VR board. |
| 5 | Nobody (with oakdesign's demo) | Draw on the VR boards with a pen; switch between drawing and using the board. | VR has no pointer; interaction is page turns. | Pen opt-in; untested in a headset. |
| 6 | Magic49th | Fuel plan showed 10,700 lb for a clean F-16CJ-50 in the Balkans (7,162). | Trust in figures: one wrong number undoes a feature. | Fixed (theater variant). |
| 7 | GP1508 | Performance page put three Mk-84s on one TER; stopped using it. Wants the app to read BMS's own database (an edited approach frequency for Gimpo/Seoul). Divert in an emergency: EOR coordinates to type into the DED and the right frequency. | Trust; **live data over bundled data**; divert under pressure. | Fixed placement; frequencies now live from `Stations+Ils.dat`. |
| 8 | jenqyuan | Map said "no live picture" although ACMI was on; it was his setup. | Empty states must name the exact cause and the card that fixes it. | Solved on his side; a clearer sentence is still open. |
| 9 | MikeLima72 | Norton quarantined the executable. | First impression; trust before the first start. | Code signing is the owner's decision. |
| 10 | Wildhog_47th | Squadron stores set to 0 came back. | Command: say what BMS's engine will do after an edit. | Not changed; a one-line note proposed. |
| 11 | Video walkthrough (Command) | Could not shift times by 2 h 25 min in one step; could not find how to change one flight's aircraft; worried Save as a copy loses Link 16. | Command's typed fields and hidden options; habits from Mission Commander. | Shift picker; **Aircraft type** line; Link 16 kept (no change). |
| 12 | POLARIS1 | Is everything compatible with 4.38.2? | Pilots need to know the app follows the current BMS. | Checked across sections. |
| 13 | An earlier pilot (1.3.8 tablet report) | The Planner's windows were cards inside cards; too much chrome on a tablet. | Content first on a tablet. | Windows made content first (slim title bar, one tool row, hairline rows). |
| 14 | A pilot (1.4.2) | Could not find his own jet on the map; later even "Small" too big zoomed out. | Own jet must stand out at any zoom. | White, outlined, size slider, four shapes. |
| 15 | Pilots (1.4.3) | Bullseye figures did not match the jet's. | The app's numbers must match the cockpit's. | Magnetic by default. |
| 16 | A pilot (1.4.1) | The Kneeboards page opened on the explanation; the pages were a scroll away. | Viewing before making. | Viewing first. |
| 17 | A pilot (1.4.1) | Campaign PPTs vanished at every Open mission… | Silent automatic clean-up of the pilot's own work is dangerous. | Asked once (Clear / Keep). |
| 18 | A pilot (1.4.2) | Planned on the PC, then flew with a tablet that asked for everything again. | State must follow the pilot between devices. | Planning kept by the PC; whole Mission section syncs. |
| 19 | A pilot (1.4.2) | Crash choosing the EZBoards folder. | — | Fixed (Windows' own dialogs). |
| 20 | A pilot (1.4.4) | Could not find how to change flight (same as 1). | — | — |
| 21 | Pilots (1.4.4) | The chip row across the top of the Mission map hid half its chips on a phone. | Controls must not hide each other on a phone. | A left layers bar, folded on a phone. |

## 7.2 From the overhaul plan's audit (the state before the overhaul)

| # | Finding | Overhaul's answer |
|---|---|---|
| 1 | Eleven peer Mission tabs mixing preparing, reading and flying; the strip scrolled sideways, hiding Planner and Files on a phone. | Plan / Brief / Fly, five or fewer keys each. |
| 2 | Three rows of chrome above every Mission page. | Status strip + mode row + keys; the mode row is a slim line on Brief and Fly. Merging it into the header is a later phase. |
| 3 | The mode switch, which silently cleans the cartridge, on every tab including the Dashboard in flight. | Only in Plan (and Setup → Preferences). |
| 4 | Home a second navigation repeating Reference and Cockpit; Encyclopedia reachable only from Home. | Home is the ready room; Cockpit under Reference. |
| 5 | Home did not know the app's state. | Status lamps and Next step. |
| 6 | Reference and Cockpit two rail entries for one idea. | One Reference with a Cockpit page. |
| 7 | Setup one long scroll of 15 cards and 11 guide steps, laid out by window width. | Four pages. |
| 8 | Settings in three places (Setup, server page, the Planner's own Settings). | Setup and server page share cards; the Planner keeps its own (WDP's). |
| 9 | Media and Config rail entries for rare pages; a phone's bottom bar carried 7-8 items. | Screenshots under Brief, Config under Setup; six items. |
| 10 | Old wording ("Setup → Mission pages", "the Boards tab") in guides and texts. | A wording sweep is a later phase. |
| 11 | Visual noise: an accent colour per card title, tinted gradients, every chip/tab/button a rounded outlined pill; nothing read as primary. | "Panel": flat plates, lit legends, one amber primary key. |
| 12 | `TextFaint` too dim (3.5:1). | Raised. |

## 7.3 Recurring themes

1. **Discoverability of things that exist.** Change flight, frequencies on the Taxi page, a flight's aircraft type in Command, the radio log's requirements: each was there and was not found. Pilots read the screen, not the guide.
2. **One tap in flight.** The in-flight pilot wants the two or three pages he uses within reach (rail shortcuts were a pilot's own modification), and passive information (radio strip, busy pill) rather than pages to visit.
3. **Readability on small or distant screens.** iPad mini, passthrough, VR, a tablet a metre away.
4. **Trust in the figures.** Fuel, loadouts, frequencies, bearings: one wrong figure and the feature is abandoned. Live BMS data is preferred over bundled data.
5. **Silent automation must be safe.** Clean-ups that removed the pilot's own work became a question; the mode switch moved away from the cockpit pages.
6. **VR is page turns only.** No pointer; everything on a board must be reachable by next/previous page and tab.
7. **Empty states must name the cause and the fix.** "No live picture" without the card that fixes it led to a forum thread.
8. **State follows the pilot across devices.**

# Part 8. Design constraints

## 8.1 Hard constraints (the owner's rules)

| # | Constraint | Why |
|---|---|---|
| 1 | **No feature is removed.** Every function in Part 4 keeps a home; the plan's section 6 maps each old place to its new one. | Pilots rely on all of them; the overhaul regroups only. |
| 2 | **The Planner stays a pixel-faithful port of WDP**, inside untouched: its pages, windows, layout read out of WDP's designer code, WDP's own type (Arial, hinted), WDP's colours where they mean something. Only the shell around it (toolbar, windows' frames) is the app's. | Pilots know WDP; every comparison check runs against Falcas's program; the guide quotes its buttons. |
| 3 | **Maps and charts are drawn by the app** with their own inks (map styles, ground charts, carrier decks, weather fills, attack drawing, own jet, SAM red). The overhaul's palette does not recolour them. | They match BMS's own data and the cockpit's colour sense; they are verified by renders. |
| 4 | **Paper skins for kneeboards and VR boards** (day and night paper, the board with spiral and rim) stay; printed pages (Upd Kneeboard) are WDP's greys and paper. | Read in the cockpit and in a headset; printed into BMS's DDS pages. |
| 5 | **One UI for three platforms** (Android, the PC window, the browser) from the same Kotlin/Compose screens; the browser has a limited font (no emoji; a symbols fallback). | One codebase; any design must be buildable once. |
| 6 | **Phones must stay usable.** Layouts adapt at 600 dp (medium) and 840 dp (wide). Six bottom-bar items at most. | Many pilots look things up on a phone. |
| 7 | **The owner's style**: muted, professional, military; no card look; thin selection bars; nothing childish or colourful; labels optically centred (capitals centred on the button's middle); no emoji anywhere. | The owner rejected an earlier full redesign (November) as too loud; the "Panel" direction was approved. |
| 8 | **Only the latest BMS (4.38.2)**; no fallbacks for older versions in the UI either. | Owner's rule. |
| 9 | **The BMS install is read only except where a feature must write**, and then safely (backup rule, or WDP's way for the Planner). A design must never make a write easier to trigger by accident. | Pilots' installs are precious; the mode switch's move away from Fly is an example. |
| 10 | **No personal data** in screenshots or docs (callsigns, user names, LAN addresses). | The repo is public. |
| 11 | **Command keeps its own dense look** (approved separately). | A desk editor, not a cockpit page. |
| 12 | **The server page stays** as the PC's light face; its structure is unchanged by the overhaul. | A pilot leaves it running beside BMS. |

## 8.2 Technical constraints worth knowing

| Constraint | Effect on design |
|---|---|
| The PC window draws with Skia on the CPU on older Intel graphics. | Avoid per-frame effects (blur, dashes, large shadows); maps already cache layers. |
| A 120 Hz tablet has 8 ms a frame. | Maps and the Planner are profiled; any new chrome over a map must be cheap. |
| The on-screen keyboard never resizes the app (a lift instead). | No layout that relies on the page shrinking. |
| The browser on an iPad sends touches through a fix; Safari 18.2+ only. | Gestures must stay simple: tap, drag, pinch. |
| VR boards have no pointer; OKB pages are page turns; page count is published to OKB. | Board designs must be page based. |
| Each device keeps some prefs (hardware, Dashboard, label size) and syncs the rest. | A setting's scope should be visible where it is set. |
| Navigation-compose: one navigate per tap; no transitions between sections. | No animated section changes. |
| Text measured for WDP pages uses Arial metrics; the app's theme text style breaks WDP's small type. | The overhaul's fonts (Barlow) never reach inside the Planner. |
| Strings quoted by checks (the Guide's button names). | Renaming a Planner button is a code change in several places. |

## 8.3 What the overhaul has already decided

- Rail: Home, Plan, Brief, Fly (bracketed MISSION), Command (PC), Reference, Setup.
- "Panel" design system: palette, Barlow / Barlow Condensed, 3-4 dp plates, lamps, amber primary key, thin amber selection bar.
- Mode switch only in Plan and Setup.
- Cockpit (HOTAS, Checklists, Comms & Brevity, HARM & RWR, Encyclopedia, Tools, Bullseye Trainer, Favorites) under Reference.
- Screenshots under Brief, Config under Setup → Falcon BMS.
- Setup in four pages.
- Later phases (not built): B612 Mono for figures, one row of chrome on Brief and Fly, a wording sweep, per-page empty states with a lamp and the next press, a "?" on the status strip to the page's guide step, the server page as a view of Home's status board, a drawn icon set, Command's widgets aligned.

# Part 9. What to look at in the review

Questions a pilot would ask of the new structure, in order of the evening.

## 9.1 Setup and first use
1. Does Home tell a first-time user, in one glance, what is working and what to do next, on a phone and on the PC?
2. Is the line between "the PC program" (server page, tray, start-up) and "the app" clear?
3. Are optional prerequisites (EZBoards, OpenKneeboard, .NET 8, the debug log) presented as optional?
4. Is each Setup card's scope (this device / every device) visible?

## 9.2 Desk preparation
5. In WDP mode, is the order of steps (half in BMS, half in the app) visible at the moment it matters, outside the Planner's Steps panel too?
6. Plan holds Planner and Kneeboards; Make weather lives under Brief → Weather with a link from Plan. Is that split understood?
7. Is the mode switch in Plan discoverable for a pilot who wants WDP mode, and safe for one who does not?
8. Is "Not populated" in Brief and Fly a clear next step rather than an error?

## 9.3 Briefing
9. In EZBoards mode a reading pilot goes to Brief for the briefing and to Plan for the kneeboard pages. Is that natural?
10. Are the Briefing page's rich cards (Fuel plan, Target pictures, Loadout drag) findable on a phone?

## 9.4 Ground, flight and recovery
11. Can a pilot reach Taxi, Map, Dashboard and a checklist each in one tap from Fly, on a phone, a tablet and the PC?
12. Are the Dashboard's figures readable in a two-second glance at arm's length? Is the selection state (thin amber bar) visible in a dark cockpit room?
13. Divert: from the map's airfield card, are the frequencies and coordinates reachable without leaving Fly?
14. Mid-mission lookups (Part 6.11): how many taps from Fly to an RWR symbol, a HARM code, a brevity word? Should search be reachable from Fly?
15. Is the mode tag on Brief and Fly informative without inviting a tap in flight?
16. Do the status strip's lamps (link, BMS, clock) read at a glance, and do they say when the live feed or the debug log is missing?

## 9.5 VR
17. Nothing in the overhaul reaches the boards (paper skins). Is the board configuration on Plan → Kneeboards easy to find for a VR pilot who never uses Plan otherwise?

## 9.6 After and any time
18. Screenshots under Brief: is an after-flight job findable there?
19. Reference with five keys (Airfields, Map, Threats, Arsenal, Cockpit) and a theater picker: is the theater picker's relation to the mission's theater clear?
20. Command, Config, imports, installs: rare tasks; are they found when needed without crowding the frequent ones?

## 9.7 Look
21. Does "Panel" stay muted and military on every page, with one primary action per screen, and labels optically centred?
22. Where the app's chrome meets the Planner (WDP), maps (own inks) and paper boards, do the seams look intentional?
23. Contrast of faint text and lamps for night use; colour never the only carrier of meaning (lamps also have words).

# Appendix A. What exists on which platform

| Function | Android app | PC window, "This PC" | PC window linked to another PC | Browser | VR board (`/kneeboard/<n>`) |
|---|---|---|---|---|---|
| Home, Reference (all of it), Tools, Bullseye Trainer | yes (no PC needed) | yes | yes | yes | no |
| Plan, Brief, Fly (every Mission page) | yes, when linked | yes | yes | yes | the board kinds only |
| Planner | yes (finger layout) | yes (Windows' own file dialogs) | yes (the app's file window) | yes (finger or mouse) | no |
| Command | no | yes | no | no | no |
| Server page, tray, Start with Windows, graphics renderer | no | yes | yes | no | no |
| VR boards configuration | no | yes | yes (the other PC's boards) | no | — |
| Live MFDs with buttons | yes | yes (wrapped in-process, no encoding) | yes | yes | no |
| Find BMS PC (discovery) | yes | yes (On another PC) | — | no (same origin) | — |
| Screenshots: share / save a copy / delete | share sheet | Save a copy, Recycle Bin delete | as left | download | no |
| Updates in the app | APK download and install | MSI download and install | as left | none (served by the PC) | none |
| Theater import | asks the PC; copies the result | builds | shows its own PC's imports | asks the PC | — |
| Keeps the screen awake in the Mission section | yes | — | — | no | — |
| ICP keys for the wind triangle | from the PC's inputs | yes | yes | yes | no |
| Full screen | immersive | F11 borderless on the window's monitor | F11 | browser's own | — |

# Appendix B. How each section adapts to the screen

| Section | Phone (under 600 dp) | Tablet upright (600-839 dp) | Tablet sideways, PC, wide browser (840 dp and over) |
|---|---|---|---|
| Rail | Bottom bar of six | Rail (76 dp) | Rail; PC adds full screen, pin, server |
| Home | One column: lamps, next step, doors, shortcuts | Two columns | Status board beside doors and shortcuts |
| Plan → Planner | One row (page list, flight, Save to DTC, Steps, ⋮); windows take the whole box; pinch zoom on pages | Two rows: tabs; identity and actions; footer band under the page | Full toolbar; every tab and action always in view; Steps as a side panel |
| Plan → Kneeboards | One column | One column | Wider viewer grid |
| Brief → Briefing | One column of cards | Masonry | Masonry, several columns |
| Brief → Weather | Map with chips on one line that scrolls; profile folded | Map and legend | Map, legend, profile open |
| Fly → Dashboard | Narrow layout (its own five pages) | Wide layout | Wide layout |
| Fly → Map | Layers bar folded to a handle; airfield card as a sheet of up to 62 % | Bar open | Bar open; airfield card floating at bottom left |
| Fly → Taxi | Stacked: chart over a dragged sheet of cards | Stacked or side by side (side by side whenever wider than tall) | Side by side |
| Fly → AWACS | Panels one at a time | Side panel | Side panel |
| Reference → Airfields | List, then field page | List beside field | List folds away once a field is picked |
| Reference → Threats, Arsenal | List, then detail | List beside detail | List beside detail |
| Setup | Four pages, one column | One column | Two columns |
| Command | — | — | Layers, map, inspector, drawer; panes fold or narrow in a smaller window |
