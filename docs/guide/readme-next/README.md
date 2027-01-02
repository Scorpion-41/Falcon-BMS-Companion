# Falcon BMS Companion

A companion for **Falcon BMS 4.38.2** on **Windows, Android, and iPhone, iPad or any browser**: the live mission, a mission planner (Weapon Delivery Planner), a campaign editor, ground charts for every airfield, mission weather and a weather generator, VR kneeboards and an offline reference.

Everything it shows about the game is **generated from your Falcon BMS install's own files**. The install is read only, except where a feature writes on request ([what it writes](#what-it-writes-to-the-bms-folder)).

**[Download the latest release](https://github.com/Scorpion-41/Falcon-BMS-Companion/releases/latest)** · **[User guide (PDF)](https://github.com/Scorpion-41/Falcon-BMS-Companion/releases/download/1.5.3/BMS-Companion-User-Guide-1.5.3.pdf)** · [Changelog](CHANGELOG.md)

> **User guide:** a complete guide to every section of the app, with pictures and an index: setting up the PC, linking a tablet or phone, planning, briefing and flying a mission, the Planner, Reference, Command and what the app writes into the BMS folder. **[Download BMS-Companion-User-Guide-1.5.3.pdf](https://github.com/Scorpion-41/Falcon-BMS-Companion/releases/download/1.5.3/BMS-Companion-User-Guide-1.5.3.pdf)**; it is also on every [release page](https://github.com/Scorpion-41/Falcon-BMS-Companion/releases/latest).

> **New in 1.5.3:** the cockpit kneeboard pages show in every flyable aircraft with a kneeboard, in Israel, OFM KTO and the Korea 2012 theaters too.
>
> **New in 1.5.2:** a lighter app. Memory and video memory go back when the window is minimized, in the tray, when you enter 3D and after the Hangar; pages nobody sees no longer ask for data; and the program can close by itself when you enter 3D. A review of the whole program removed many small faults.
>
> **New in 1.5.1:** the app makes the cockpit kneeboard's **briefing pages** itself at every PRINT, in five designs, so EZBoards is no longer needed; **Olive, Sand and Light** looks beside the dark one, clearer headings and tables, and a **text size** for the whole app; updates that install where the program is, the portable copy too; clearer **Command** pages for MissionData, team priorities and PAKs; and the current Hellas, Balkans and Falklands theaters. The [changelog](CHANGELOG.md) has the full list and what to read before updating.

> Unofficial fan project, not affiliated with Benchmark Sims.

<table>
<tr>
<td width="33%"><img src="docs/screenshots/readme/home.jpg" width="100%"><br><b>Home</b>: what BMS is doing, the mission, the theaters</td>
<td width="33%"><img src="docs/screenshots/readme/mission-dashboard.jpg" width="100%"><br><b>Fly → Dashboard</b>: your own cards on five pages, live in 3D</td>
<td width="33%"><img src="docs/screenshots/readme/mission-map.jpg" width="100%"><br><b>Fly → Map</b>: route, tracks, threats, lines, airfield card</td>
</tr>
<tr>
<td><img src="docs/screenshots/readme/taxi.jpg" width="100%"><br><b>Fly → Taxi</b>: every airfield's ground chart, clearance and route</td>
<td><img src="docs/screenshots/readme/mission-briefing.jpg" width="100%"><br><b>Brief → Briefing</b>: the printed briefing, fuel plan, target pictures</td>
<td><img src="docs/screenshots/readme/mission-weather.jpg" width="100%"><br><b>Brief → Weather</b>: the weather the mission flies</td>
</tr>
<tr>
<td><img src="docs/screenshots/readme/cockpit-pages.jpg" width="100%"><br><b>Brief → Cockpit pages</b>: the kneeboard as BMS will show it</td>
<td><img src="docs/screenshots/readme/mission-kneeboards.jpg" width="100%"><br><b>Plan → Kneeboards</b>: the briefing pages in five designs, the Kneeboard printer, the Noteboard</td>
<td><img src="docs/screenshots/readme/weather-generator.jpg" width="100%"><br><b>Plan → Weather maker</b>: weather maps of your own</td>
</tr>
<tr>
<td><img src="docs/screenshots/readme/planner-datacard.jpg" width="100%"><br><b>Planner</b>: Weapon Delivery Planner's DataCard</td>
<td><img src="docs/screenshots/readme/planner-attack.jpg" width="100%"><br><b>Planner</b>: Pop-up, HADB and TOSS attacks</td>
<td><img src="docs/screenshots/readme/planner-upd-kneeboard.jpg" width="100%"><br><b>Kneeboard printer</b>: your pages on the cockpit kneeboard</td>
</tr>
<tr>
<td><img src="docs/screenshots/readme/142-command-map.jpg" width="100%"><br><b>Command</b>: the campaign editor on the PC</td>
<td><img src="docs/screenshots/readme/reference-airfield.jpg" width="100%"><br><b>Reference</b>: airfields, threats, arsenal, offline</td>
<td><img src="docs/screenshots/readme/handbook.jpg" width="100%"><br><b>Handbook</b>: HOTAS, checklists, HARM & RWR, tools</td>
</tr>
<tr>
<td><img src="docs/screenshots/readme/mission-mfds.jpg" width="100%"><br><b>MFDs</b>: BMS's own displays, buttons that press</td>
<td><img src="docs/screenshots/readme/vr-boards.jpg" width="100%"><br><b>VR boards</b> in OpenKneeboard</td>
<td><img src="docs/screenshots/readme/phone.jpg" width="100%"><br><b>Phone</b>: the same app, laid out for its width</td>
</tr>
<tr>
<td><img src="docs/screenshots/readme/briefing-designs.jpg" width="100%"><br><b>Briefing pages</b>: five designs, light or dark paper</td>
<td><img src="docs/screenshots/readme/looks.jpg" width="100%"><br><b>Looks</b>: Dark, Olive, Sand and Light</td>
<td><img src="docs/screenshots/readme/hangar.jpg" width="100%"><br><b>Reference → Hangar</b>: aircraft and loadouts from BMS's own models</td>
</tr>
</table>

All pictures are drawn by the app itself from a test copy of a Falcon BMS folder ([docs/screenshots](docs/screenshots)).

## Download and install

| Your setup | On the BMS PC | On the other device | How to connect |
|---|---|---|---|
| One PC | `BMS-Companion-PC.msi` | none | **Open the full app** on the server page; **F11** for full screen |
| PC + Android phone or tablet | `BMS-Companion-PC.msi` | `BMS-Companion.apk` | **Setup → Connection → Find BMS PC** |
| PC + iPhone, iPad or any browser | `BMS-Companion-PC.msi` (**Browser access** on) | nothing | Scan the QR code on the server page (Safari 18.2+, Chrome/Edge 119+, Firefox 120+) |
| A laptop as a second screen | `BMS-Companion-PC.msi` | `BMS-Companion-PC.msi` | **Setup → Connection → On another PC → Find BMS PC** |
| VR (OpenKneeboard) | `BMS-Companion-PC.msi` | nothing | A Web Dashboard tab per board: `http://localhost:47474/kneeboard/1`, `/2`, … |
| Reference only | none | `BMS-Companion.apk` | nothing: works offline |

- The **MSI** installs per machine; **`BMS-Companion-PC.zip`** is the same program, portable; either is updated from inside the app, in its own folder. Both bring their own Java runtime and the browser version.
- The installer is not code-signed: SmartScreen may ask (**More info → Run anyway**).
- **Quick setup:** in the BMS Launcher tick *Briefing Output to File* and untick *HTML Briefings*; SAVE the DTC and press **PRINT** in BMS. For live traffic add `set g_bTacviewRealTime 1` and `set g_bTacviewAcmi 1` to `Falcon BMS User.cfg` and record ACMI (**F**) in 3D. For live MFDs: Launcher → **Export RTT Textures → Enable**. The server page's checklist shows what is missing; the user guide has every step.
- **Updates** from **Setup → Help → About → Download** in the app, or the update icon in the corner of every page (release notes, checksum check, install).

## Features

<details>
<summary><b>Mission section</b>: Plan, Brief and Fly</summary>

The live part of the app, on every device, as three sections in the order a mission is flown. The **SOURCE** switch on the Plan bar chooses where every mission page gets its data: **BMS briefing** mode (BMS's printed briefing, the default) or **Planner** mode (the flight populated from the Planner). The choice is kept on the PC, so every device shows the same source, and the section follows you between PC, browser and Android.

| Section | Page | What it shows |
|---|---|---|
| **Plan** | **Planner** | Weapon Delivery Planner for BMS 4.38.2 (Planner mode only, below) |
| | **Kneeboards** | The **briefing pages** made at every PRINT (five designs with a large preview, light or dark paper), the **Kneeboard printer**, the **Noteboard** and HTML Briefing |
| | **Weather maker** | A port of WeatherGen that writes `BMSC <name>.fmap` maps beside BMS's own |
| **Brief** | **Briefing** | Target pictures drawn from BMS's 3-D models, bases, flight plan, roster, loadout with drag index, threats, support, weather with Sun & Moon, ROE, the **fuel plan** (Bingo, Joker, playtime) |
| | **Comms** | Comm ladder, tankers and support with TACAN and channels, DTC presets, IFF and Link 16 |
| | **Weather** | The weather the mission flies: fills, wind barbs, vertical profile, Sun & Moon |
| | **Cockpit pages** | The cockpit kneeboard as BMS will show it (F-16 and F-15C), read from the page files |
| | **Files** | Text, logs, HTML, pictures and PDFs on the BMS PC, read only, and your BMS **screenshots** |
| **Fly** | **Dashboard** | Cards on five pages: live map, ownship, RWR, DED with highlighted cells, **MFDs**, picture, fuel, time and TOT, bullseye, threat rings, steerpoints, mission, airbases, the parking spot you stand on, comm ladder, weather, tankers and support, radio presets, kneeboards, DTC settings, **fuel plan** |
| | **Map** | The mission picture before 3D too: route, tanker and AWACS tracks, PPTs and lines, the briefed threats, the flight's fields with their **airfield card**, bullseye, and in 3D your jet and live traffic (hostiles off by default). Layers in a bar down the left edge; magnetic or true bearings |
| | **Taxi** | The ground chart of the field you are on: runway, spot, clearance and route, taxi in after landing; 1,967 charted airfields and nineteen carrier decks |
| | **Radio** | Every radio call from BMS's debug log; Taxi follows Ground and Tower |
| | **AWACS** *(optional)* | A GCI console for a human controller |

<p>
<img src="docs/screenshots/readme/mission-comms.jpg" width="32%">
<img src="docs/screenshots/readme/mission-radio.jpg" width="32%">
<img src="docs/screenshots/readme/mission-fuel-plan.jpg" width="32%">
</p>
</details>

<details>
<summary><b>Planner</b>: WDP for Falcon BMS 4.38.2</summary>

A port of **Falcas's Weapon Delivery Planner** to Falcon BMS 4.38.2, on the PC, Android and in the browser: Plan → Planner, in Planner mode. WDP's pages and controls in their places, BMS 4.38.2's own data in place of WDP's tables, WDP's bugs fixed with their evidence ([docs/WDP-PORT.md](docs/WDP-PORT.md)).

- **Open mission…** and **Pick a flight**: every save of every theater, newest first; BMS's campaign starts are never opened.
- **Briefing · DataCard · Coordination Card** (headings true or magnetic), **Map** (your cartridge as the HSD shows it, one tap to add a track, threat or field), **DTC** (all sixteen tabs, **From mission…**), **Attack** (Pop-up, HADB, TOSS), **Performance** with the Loadout window (stores, weights and drag from your own BMS), **ATO Targets**, **F-15 SIT lines**.
- **Save to DTC** writes your cartridge and the save's mission file, as WDP does; **Populate from Planner** shows the flight in Brief and Fly; **Upd Kneeboard** (the Kneeboard printer) writes the cockpit pages. **Steps** and the **Guide** walk through a mission step by step.

<p>
<img src="docs/screenshots/readme/planner-pick-flight.jpg" width="32%">
<img src="docs/screenshots/readme/planner-map.jpg" width="32%">
<img src="docs/screenshots/readme/planner-ato.jpg" width="32%">
<img src="docs/screenshots/readme/planner-dtc.jpg" width="32%">
<img src="docs/screenshots/readme/planner-toss.jpg" width="32%">
<img src="docs/screenshots/readme/planner-performance.jpg" width="32%">
</p>
</details>

<details>
<summary><b>Reference</b>: Airfields, Map, Threats, Arsenal, Hangar, Handbook</summary>

Offline, on every device. **Airfields**: every field of every theater, its ground chart and **Info** box (coordinates as BMS shows them, runway lengths, every frequency), runways, ILS, ATC patterns, diverts, navaids and instrument charts. **Map**: the theater in Relief, Satellite, Dark, Chart, Topographic and BMS's own styles, down to half a metre a pixel drawn by the PC from BMS's terrain. **Threats**: RWR symbols for both RWRs, HARM/ALIC codes, ECM programs, in-game pictures. **Arsenal**: every flyable aircraft and store with loadouts. **Hangar**: an aircraft in 3D as BMS draws it, its own model and skins with a loadout's pylons, racks and stores on their hardpoints; turn it, zoom, change the loadout on the spot, with the weight, drag and (F-16) the Planner's performance figures beside it. Drawn from your install by the PC; nothing is stored on the device. **Handbook**: HOTAS for the F-16 and F-15C, checklists, comms and brevity, the Bullseye Trainer, HARM & RWR, the tools (wind triangle, fuel and range), the Encyclopedia and your favourites.

<p>
<img src="docs/screenshots/readme/reference-threats.jpg" width="32%">
<img src="docs/screenshots/readme/reference-arsenal.jpg" width="32%">
<img src="docs/screenshots/readme/cockpit-hotas.jpg" width="32%">
<img src="docs/screenshots/readme/harm-alic.jpg" width="32%">
<img src="docs/screenshots/readme/cockpit-checklists.jpg" width="32%">
<img src="docs/screenshots/readme/bullseye-trainer.jpg" width="32%">
</p>
</details>

<details>
<summary><b>Command section</b>: campaigns, TEs and theater data (PC)</summary>

Edits campaigns, TEs and trainings and their theater data: every side on the map with BMS's own 2D chart and icons; flights, packages, squadrons (off-map ones too), ground units and their orders, in bulk if you like; objectives (a campaign start in full); teams and their priorities, PAKs, MissionData in plain words, the campaign header, Shift Times, the territory map; pilots; a **Checks** page with fixes; the theater's database files. **Save as a copy** is the default and Overwrite asks; BMS's own files are only saved as a copy and backed up once into the BMS folder with a README; every file is verified before it replaces the old one; every edit can be undone.

<p>
<img src="docs/screenshots/readme/142-command-units.jpg" width="49%">
<img src="docs/screenshots/readme/142-command-checks.jpg" width="49%">
<img src="docs/screenshots/readme/command-priorities.jpg" width="49%">
<img src="docs/screenshots/readme/command-paks.jpg" width="49%">
</p>
</details>

<details>
<summary><b>VR kneeboards</b>: OpenKneeboard</summary>

Each board is a page the PC serves, one OpenKneeboard Web Dashboard tab each: live map, **Live taxi** (the field you are on, its pages zoom steps), ground charts of the briefed fields, briefing, comms, HARM table, instrument charts, the HTML Briefing export, your Noteboard, the Dashboard. Set them up under **Setup → VR boards** on the PC; bind *next/previous page* in OpenKneeboard, since there is no mouse in VR.
</details>

<details>
<summary><b>BMS Companion for Windows</b>: the PC program</summary>

One window with two faces: the light **server page** (status, connect your devices with a QR code, setup checklist, Falcon BMS settings, several BMS installs) and the **full app**. Borderless full screen (F11), one copy at a time, tray icon and **Exit**, **Start with Windows**, **Start minimized** and **Close when I enter 3D**, a Graphics card for older hardware. Updates install where the program is, for the installed and the portable copy alike. **BMS config** (Setup → Falcon BMS) lists Falcon BMS's own cfg settings with BMS's descriptions and three profiles, after a one-time backup. Your BMS screenshots are on any device under **Brief → Files → Screenshots**.

<p><img src="docs/screenshots/readme/setup.jpg" width="60%"></p>
</details>

<details>
<summary><b>Android and the browser</b></summary>

The same screens on every device, laid out for its width, each device with its own look (Dark, Olive, Sand, Light or the system's) and text size (**Setup → Display**). **Android 8+**: install the APK and **Setup → Connection → Find BMS PC**; the reference and ground charts work offline. **iPhone, iPad, any browser**: open the address on the server page; the whole app runs in the browser as WebAssembly and the PC only sends data (**Share → Add to Home Screen** for an icon). By finger the Planner edits a box in a bar above the keyboard.
</details>

## Requirements

Windows 10/11 64-bit for the PC program; Android 8+; a browser with WebAssembly GC (Safari 18.2+, Chrome/Edge 119+, Firefox 120+). Optional: **OpenKneeboard** with **WebView2**, UOAF's **HTML Briefing**. The first-run card names what is missing and opens the maker's page; nothing is downloaded on your behalf.

## What it writes to the BMS folder

| Feature | Writes | Safeguard |
|---|---|---|
| BMS config | `User\Config\Falcon BMS User.cfg` / `VR.cfg` | off until enabled; original copied once into `User\Config\BackUp` with a README |
| Weather maker | new `BMSC <name>.fmap` maps and update maps | BMS's own maps never changed; replaced update maps backed up in `Campaign\BMS Companion Backup` |
| Planner: Save to DTC | your cartridge `User\Config\<callsign>.ini`, and the mission files of the saves that hold the flight | as WDP: directly, only the changed keys |
| Briefing pages at PRINT | page 1 of the cockpit kneeboard, or the page you choose (F-15C: that page and the next) | a switch on Plan → Kneeboards; format kept; moving the pages puts BMS's own picture back |
| Kneeboard printer (Upd Kneeboard) | the chosen cockpit kneeboard pages (`7982-7997.dds`, F-15C `1403-1418.dds`) | format and the other half kept; **Put BMS's page back** |
| New mission, source switch | removes what the Planner saved for an earlier flight, if unchanged | values BMS or you changed are kept |
| Command section | `.cam`, `.tac`, `.trn` saves, the campaign database files and `<theater>.pak` | Save as a copy by default; BMS's files backed up once with a README; **Restore BMS's original**; verified before replacing |
| Screenshots, ACMI, old debug logs | moved to the Recycle Bin | recoverable |

Every file is written beside itself and moved into place. BMS's campaign starts are never opened or written outside the Command section. [docs/DATA-STORES.md](docs/DATA-STORES.md) has the detail.

## Building from source

JDK 17 (with jpackage), Android SDK (API 35), Node 18+ for the extractor.

```bash
./gradlew installDebug                                           # Android
./gradlew :desktop:run                                           # PC program (builds the browser version too)
powershell -ExecutionPolicy Bypass -File pc/publish-desktop.ps1  # dist/BMS-Companion-PC.msi + .zip
cd tools/extractor && npm install && BMS_ROOT="D:/Falcon BMS 4.38" node src/main.mjs   # bundled data
```

The three apps share one Kotlin/Compose code base (`app/`, `desktop/`, `web/`). [docs/PROTOCOL.md](docs/PROTOCOL.md) is the network API, [docs/DATA-SOURCES.md](docs/DATA-SOURCES.md) where every feature's data comes from, [docs/UPDATING.md](docs/UPDATING.md) the checklist for a new BMS version, and [docs/guide](docs/guide) the user guide's source.

## Credits & licences

- Unofficial fan project, **not affiliated with Benchmark Sims**. Falcon BMS, its data, documentation, TacRef pictures, HOTAS illustrations and airport charts belong to Benchmark Sims and the respective add-on theater teams. This repository contains data extracted from the game install for personal reference use.
- **Weapon Delivery Planner (WDP)** is by **Falcas**. The Planner is a port of Falcas's Weapon Delivery Planner (WDP) to Falcon BMS 4.38.2; its pages, attack geometry, ballistics and performance planning are his work. Falcas is credited on every Planner page, in About and in the Guide; `docs/WDP-PORT.md` records what was ported and every fix.
- **EZBoards** by Logic made the cockpit briefing pages for earlier versions of BMS Companion, up to 1.5.0. It is no longer used; the pages are the app's own designs.
- **HTML Briefing** (`html_brief`) is UOAF's tool, a separate download (not part of Falcon BMS); BMS Companion only starts it and shows the pages it exports.
- **[OpenKneeboard](https://openkneeboard.com/)** is by Fred Emmott. The VR boards are Web Dashboard tabs in it.
- **[WeatherGen](https://candera.github.io/weathergen/)** (Virtual Mission Tools) is by Craig Andera, MIT licence. The weather generator is a port of its model.
- Borders, provinces and country/region names: **[Natural Earth](https://www.naturalearthdata.com)** 1:10m data, public domain.
- Carrier decks are drawn from the ship models Falcon BMS ships, checked against published figures for each real ship.
- Reference photographs: Wikimedia Commons files under public domain, CC0, CC BY or CC BY-SA, each credited under its picture and listed under About → Credits.
- The browser version's symbols font is a subset of **DejaVu Sans** (Bitstream Vera licence, and public-domain DejaVu changes); the licence is beside it in `web/src/wasmJsMain/resources/fonts/SymbolsFallback-LICENSE.txt`.
- Team and country flags in the Command section: **[flag-icons](https://github.com/lipis/flag-icons)**, MIT licence.
- Tacview real-time telemetry is a protocol by Raia Software, implemented natively by BMS.
- App, PC program and browser version: written by **LoneWolf-41** with Claude Code.
