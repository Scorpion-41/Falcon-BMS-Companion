# Getting started {#start}

## Quick start

1. **Install on the BMS PC.** Run `BMS-Companion-PC.msi` (or unzip the portable zip) on the PC that runs Falcon BMS ({{ref:install}}).
2. **Start it.** It opens on the server page and reads Falcon BMS at once. Allow it through the firewall if other devices will link to it.
3. **Link your other devices.** Android: Setup → [[CONNECTION]] → [[FIND BMS PC]]. iPhone, iPad or any browser: scan the server page's QR code. A laptop: install the same MSI and make it a client ({{ref:client}}).
4. **Set Falcon BMS up.** Briefing output to file, the DTC, live traffic, RTT export and, optionally, the debug log ({{ref:bmsconfig}}).
5. **Fly a mission.** In BMS, plan, SAVE the DTC and PRINT the briefing: Brief and Fly fill in on every device (chapter {{chap:mission}}).

## Which files you need

Every release has three files. Falcon BMS runs on a Windows PC, so the BMS PC always gets BMS Companion for Windows: it reads the sim and serves every other device.

| Your setup | On the BMS PC | On the other device | How to connect |
|---|---|---|---|
| One PC only (second monitor, or beside a windowed sim) | `BMS-Companion-PC.msi` | none | [[Open the full app]] on the server page. F11 for borderless full screen. |
| PC and an Android phone or tablet | `BMS-Companion-PC.msi` | `BMS-Companion.apk` | In the app: Setup → [[CONNECTION]] → [[FIND BMS PC]]. |
| PC and an iPhone or iPad | `BMS-Companion-PC.msi`, with Browser access on | nothing | Scan the QR code on the server page, or open its address in Safari 18.2 or newer. |
| PC and any browser (Mac, Linux, Chromebook, a TV) | `BMS-Companion-PC.msi`, with Browser access on | nothing | Open the address shown on the server page. |
| Two PCs (the BMS PC and a laptop with the full app) | `BMS-Companion-PC.msi` | `BMS-Companion-PC.msi` | On the laptop: [[Open the full app]] → Setup → [[CONNECTION]] → [[On another PC (this PC is a client)]] → [[FIND BMS PC]]. |
| VR with OpenKneeboard | `BMS-Companion-PC.msi` | nothing | One Web Dashboard tab per board ({{ref:vr}}). |
| Reference only, no PC | none | `BMS-Companion.apk` | Nothing: the reference, the Handbook and every ground chart work offline. |

The MSI and the zip contain the same program. The MSI installs it with Start menu and desktop shortcuts; the zip is portable: unzip it anywhere and run `BMS Companion.exe`. Pick one. Either is updated from inside the app, in its own folder ({{ref:updates}}).

## What else you may need

BMS Companion itself needs nothing installed: the Windows package brings its own Java runtime, and the browser version runs in a browser you already have. Some features lean on other programs. The program checks for them on first run, names what is missing and opens the maker's own page; nothing is downloaded on your behalf.

| Program | Needed for |
|---|---|
| Falcon BMS {{bms}} | everything: the app reads your install |
| Windows 10 or 11, 64-bit | the PC program |
| Edge or Chrome 119+, Firefox 120+, Safari 18.2+ | the browser version (it needs WebAssembly GC) |
| Android 8 or newer | the Android app |
| OpenKneeboard (optional) | the VR kneeboards |
| Microsoft Edge WebView2 runtime (optional) | OpenKneeboard's web tabs; Windows 11 has it |
| HTML Briefing (optional, UOAF's tool) | showing the kneeboard pages it exports |

## Installing on the BMS PC {#install}

1. Download `BMS-Companion-PC.msi` from the project's GitHub Releases page and run it, or unzip `BMS-Companion-PC.zip` anywhere and run `BMS Companion.exe`.
2. The installer is not code-signed, so Windows SmartScreen may ask you to confirm: [[More info]] → [[Run anyway]]. Installing asks for consent once, as installers do.
3. The first start opens the **server page**. It already reads Falcon BMS and serves your devices.
4. When Windows asks whether the program may use networks, allow **private networks**, or press [[ALLOW THROUGH WINDOWS FIREWALL]] on the server page (one administrator prompt; it adds rules for TCP 47474 and UDP 47475, limited to your local subnet). If only this PC uses BMS Companion, you can skip this.
5. Flying with the app on this PC too? Press [[Open the full app]]. The window becomes the full app; the server key at the foot of the navigation rail (its tooltip says [[Server page]]) turns it back. The program starts the way you used it last.

> NOTE: Updating over an installed copy keeps everything you set up: the settings in `%APPDATA%\BMS Companion`, Dashboard layouts, favourites, VR boards and folders. Run the new installer, or use the update in the app ({{ref:updates}}).

### The server page

The server page is one light page for a PC that serves your devices. The full app is not loaded, so it uses little memory.

![The PC program's server page: status tiles, the devices' address and QR code, and the setup checklist](images/server-page.jpg)

| Part | What it does |
|---|---|
| Status tiles | [[FALCON BMS]] (running, in 3D), [[AWACS FEED]] (the live traffic stream), [[BRIEFING]] (printed or not), [[DEVICES]] (how many are connected). |
| [[Open the full app]] | Turns the window into the full app (and back with the rail's server key). |
| [[WHAT THIS PC NEEDS]] | The other programs some features use, while one is missing ([[GET IT]] opens its page). |
| [[CONNECT YOUR DEVICES]] | The browser address with a QR code, what Android devices and laptops need, the Browser access switch, the firewall key, connected devices. |
| [[FALCON BMS INSTALLS]] | Every Falcon BMS install on this PC; one click switches which one is read ({{ref:installs}}). |
| [[SETUP CHECKLIST]] | Live checks with a fix key for each step: BMS found, network, briefing export, DTC, live data, live traffic, and whether the BMS Launcher has ACMI Recording switched on. |
| [[FALCON BMS SETTINGS]] | The Tacview stream (host, port, password), the BMS folder and screenshots folder, network port, [[EDIT FALCON BMS USER.CFG]], ACMI recordings. |
| [[IS FALCON BMS ON ANOTHER PC?]] | [[USE THIS PC AS A CLIENT]] turns this PC into a client of another BMS PC. |
| [[ACTIVITY]] | Devices seen in the last two minutes, and the recent log. |
| [[GRAPHICS]] | The renderer and [[Go easy on this machine]], for older graphics hardware ({{ref:graphics}}). |
| [[START-UP AND CLOSING]] | Keep running in the tray when the window closes, Start with Windows, Start minimized, Close when I enter 3D, and [[EXIT]] ({{ref:pcprogram}}). |

Its last keys are [[HIDE TO TRAY]] (or [[CLOSE]]), which puts the window away, and [[EXIT]], which ends the program. The same settings are in the full app's **Setup** section ({{ref:setup}}).

## Configuring Falcon BMS {#bmsconfig}

Four settings in Falcon BMS feed the live mission pages. The setup checklist (server page, or Setup → [[FALCON BMS]] on the PC) shows which are still missing.

### The printed briefing

1. In the BMS Launcher, open **Config → General → Briefing / Debriefing**.
2. Tick **Briefing Output to File** (it enables the PRINT button) and untick **HTML Briefings** (BMS Companion reads the text file). **Append New Briefings** is optional.
3. For every mission: finish planning in BMS, open the Briefing screen and press **PRINT**. The app updates within about a second.

> CAUTION: Leave HTML Briefings unticked. Turning it on costs you the text briefing that BMS Companion reads. UOAF's HTML Briefing tool does not need it.

### The cartridge (DTC)

On BMS's DTC screen set your targets, PPTs and comm plan, then press **SAVE**. This writes `User\Config\<callsign>.ini`. The route before 3D needs nothing extra: after PRINT the app takes it from the mission file BMS writes beside the save, or from the save itself, once it matches your briefing.

### Live traffic (the AWACS picture) {#livetraffic}

BMS has a built-in Tacview real-time telemetry server; the Tacview program itself is not needed.

1. Add these two lines to `User\Config\Falcon BMS User.cfg` (the checklist's [[EDIT FALCON BMS USER.CFG]] opens it, or BMS config, {{ref:config}}):

```
set g_bTacviewRealTime 1
set g_bTacviewAcmi 1
```

2. In 3D, start ACMI recording with the recording key (by default **F**), or switch **ACMI Recording** on in the BMS Launcher and it starts by itself. The stream runs only while ACMI recording is on, and each recording stays in `User\Acmi` ({{ref:acmi}}).
3. In multiplayer the host decides whether the stream is allowed.

On a phone, a tablet or a browser, Setup → [[FALCON BMS]] → [[LIVE TRAFFIC]] shows the cfg line, the Launcher's ACMI Recording switch and the stream with a lamp each. The switch's lamp is grey when it is off, not red: the recording key works too.

> NOTE: Enemy contacts from this feed are hidden by default: see [[Show hostile contacts (live)]] under Optional features ({{ref:optins}}).

### Live MFDs {#rtt}

In the Falcon BMS Launcher's main page set **Export RTT Textures → Enable**, then launch BMS. The MFD card's glass says what it is still waiting for ({{ref:mfd}}).

### Optional: debug log for the Radio page {#debuglog}

Turn on debug mode in the BMS Launcher (or the Alternative Launcher) and tick **Display Radio Subtitles** in BMS (SETUP → SIMULATION). The Radio page and the automatic taxi selection then follow BMS's radio calls ({{ref:radio}}).

## Linking an Android phone or tablet {#linking}

1. Install `BMS-Companion.apk` on the device (allow installing unknown apps).
2. Put the device on the same network as the BMS PC. Guest Wi-Fi usually isolates devices and does not work.
3. Open Setup → [[CONNECTION]] and tap [[FIND BMS PC]]. One PC found means it connects at once; with several, tap [[CONNECT ›]] on the one you want.
4. If nothing is found (some routers block broadcasts), enter the address shown on the server page under **PC IP address**, port 47474, then [[CONNECT]].

The link lamp on the mission bar turns green and reads [[LINK]] ({{ref:missionbar}}). The app polls only while a mission page is open, and keeps the screen awake while it is. [[FORGET]] clears the saved address.

## iPhone, iPad and other browsers

1. On the BMS PC keep Browser access on (the default) and press [[ALLOW THROUGH WINDOWS FIREWALL]] once.
2. On the device, scan the QR code on the server page with the camera, or open the address it shows, such as `http://<pc-address>:47474`.
3. On iPhone or iPad, **Share → Add to Home Screen** gives a full-screen icon. In Chrome on Android: menu → **Add to Home screen**.

The page loads the whole app into the browser (about 16 MB the first time, then cached). Scrolling, zooming and typing run on the device; the PC only sends the mission data and the bundled BMS data. Each browser keeps its own device settings. Adding `?route=mission` to the address opens the mission pages directly.

## A laptop or second PC as a client {#client}

1. On the BMS PC run BMS Companion and allow it through the firewall.
2. On the laptop install BMS Companion. Press [[Open the full app]], open Setup → [[CONNECTION]] and under [[WHERE DOES FALCON BMS RUN?]] choose [[On another PC (this PC is a client)]] (or use [[USE THIS PC AS A CLIENT]] on its server page).
3. In [[CONNECT TO THE BMS PC]], press [[FIND BMS PC]], or enter the BMS PC's address and port 47474, then [[CONNECT]].

The client runs the complete app in its own window; only the mission data comes from the BMS PC. Its link lamp reads [[LAN]] instead of [[THIS PC]]. The Command section stays on the BMS PC itself.

## The navigation rail

The rail down the left (a bottom bar on a phone) holds the sections, in this order:

| Entry | What it is |
|---|---|
| **Home** | the situation page ({{ref:home}}) |
| **Plan**, **Brief**, **Fly** | the Mission section, bracketed under **MISSION** (chapter {{chap:mission}}) |
| **Command** | the campaign editor, on the BMS PC's own window only (chapter {{chap:command}}) |
| **Reference** | airfields, the theater map, threats, the arsenal and the Handbook (chapter {{chap:reference}}) |
| **Setup** | connection, Falcon BMS, VR boards, display, preferences and help ({{ref:setup}}) |

On the PC, the rail's top holds full screen and the pin that keeps the window on top, and its foot the server page key and [[EXIT]]. **Rail shortcuts** of your choice sit under the sections (Setup → [[PREFERENCES]] → [[PAGES AND SHORTCUTS]]).

## The Home page {#home}

Home is the first entry of the navigation rail and the page the app opens on.

![The Home page: the SITUATION banner with the theaters on a world map, the search, and the REFERENCE and HANDBOOK modules](images/home.jpg)

| Part | What it shows |
|---|---|
| [[SITUATION]] banner | the Zulu clock, and the round update icon when a newer version is out ({{ref:updates}}) |
| World map | every theater as a point on the globe, the reference theater picked out; under it the Falcon BMS version ({{bms}}), the app's name, its version and how many theaters the app carries, with and without add-ons |
| Search | [[Search aircraft, SAMs, ICAO, TACAN, brevity…]]: one search over the reference, the Handbook and the airfields; results are grouped Aircraft, Threats, Airfields, Stores and HOTAS |
| Reference theater | which theater the Reference pages show: [[FOLLOW BMS]] (the theater Falcon BMS is set to, while linked) or [[PINNED]] (the one you picked), with the theater picker |
| [[GET STARTED]] | three steps, shown only until the device is linked (below) |
| [[REFERENCE]] | Airfields, Threats, Arsenal, HARM & RWR, Encyclopedia and Favorites; [[OPEN ›]] opens the Reference section (chapter {{chap:reference}}) |
| [[HANDBOOK]] | F-16 HOTAS, F-15C HOTAS, Checklists, Comms & Brevity, Bullseye Trainer and Tools; [[OPEN ›]] opens Reference → Handbook ({{ref:handbook}}) |
| Display | the look and text size in use, shown until you have opened Setup → Display once; a tap opens it ({{ref:display}}) |
| About BMS Companion | the version and author; a tap opens the About page with the update ({{ref:updates}}) |

**Get started.** On a device's first start, a compact strip under the search lists the three steps, each with a lamp, and under them the next step's note and its key:

- on the BMS PC: 1. **This PC reads Falcon BMS**; 2. **Falcon BMS found**, with [[FALCON BMS SETTINGS]] when it is not; 3. **PRINT the briefing in BMS**;
- on any other device: 1. **BMS Companion on the BMS PC**; 2. **Link this device** ([[LINK THIS DEVICE]] opens Setup → Connection; on a PC [[CHOOSE WHERE BMS RUNS]]), the note saying why a link failed; 3. **PRINT the briefing in BMS**.

It goes away for good once the device has been linked, or when you press its ✕.

> TIP: A theater picked in Reference pins it. [[FOLLOW BMS]] on the Home page goes back to following Falcon BMS, so Reference opens on the theater you are about to fly.

## The Setup section {#setup}

Setup is a section of its own on every device. It holds what sets the program up rather than what belongs to a mission, on six pages: [[CONNECTION]], [[FALCON BMS]], [[VR BOARDS]] (on the PC only), [[DISPLAY]], [[PREFERENCES]] and [[HELP]] (shorter names on a narrow screen). Each card's heading says whose its settings are: **This device** (kept on the device you are holding) or **Every device** (kept on the PC for all of them, so it needs the link to change).

![The Setup section](images/setup.jpg)

| Page | Cards |
|---|---|
| [[CONNECTION]] | Phone, tablet or browser: [[CONNECTION TO THE BMS PC]] ([[FIND BMS PC]], the address, [[CONNECT]], [[FORGET]]) and [[WHAT THE PC SEES]] (Falcon BMS, theater, briefing, DTC file, live traffic). On the PC: [[WHERE DOES FALCON BMS RUN?]] ([[On this PC]] or [[On another PC (this PC is a client)]], and [[SWITCH TO SERVER MODE]]), [[STATUS]], [[CONNECT TO THE BMS PC]] for a client, and [[CONNECT YOUR DEVICES]] (Browser access, [[TURN ON BROWSER ACCESS]], [[ALLOW THROUGH WINDOWS FIREWALL]]). |
| [[FALCON BMS]] | [[BMS CONFIG]] (only with the Config section turned on: [[OPEN BMS CONFIG ›]], {{ref:config}}), [[FALCON BMS INSTALLS]] ({{ref:installs}}), [[THEATERS]] ({{ref:theaters}}), on the PC [[SETUP CHECKLIST]] and [[FALCON BMS SETTINGS]], elsewhere [[LIVE TRAFFIC]], then [[COCKPIT DISPLAYS (MFDS)]] ({{ref:mfd}}) and [[RADIO LOG & AUTOMATIC TAXI]] ({{ref:radio}}). |
| [[VR BOARDS]] | the VR boards for OpenKneeboard ({{ref:vr}}). PC only. |
| [[DISPLAY]] | the app's look and its text size ({{ref:display}}). |
| [[PREFERENCES]] | [[MISSION SOURCE]] ({{ref:modes}}), [[PAGES AND SHORTCUTS]], [[OPTIONAL FEATURES]] (below); on the PC also [[GRAPHICS]] and [[START-UP AND CLOSING]]. |
| [[HELP]] | [[ABOUT AND UPDATES]] ({{ref:updates}}) and the step-by-step guides for every kind of device. |

**Pages and shortcuts** (this device):

- [[Show the Files page]]: Brief → Files ({{ref:files}}), shown by default.
- [[Shortcuts on the rail]]: small buttons under the rail's sections, none until you tick them: Field (the Taxi page at the mission's field), Map, Dash, Brief, Comms, Radio, Wx (Brief → Weather), Boards (Plan → Kneeboards), Wind (the wind triangle), Pages (Brief → Cockpit pages), Checks (the checklists), Threats, Search, and AWACS while that page is shown.

### Display: the look and the text size {#display}

Setup → [[DISPLAY]] holds both. They belong to the device you are holding.

![Setup → Display](images/setup-display.jpg)

**Appearance.** Press a tile; the app changes at once.

| Look | What it is |
|---|---|
| [[DARK]] | the default |
| [[OLIVE]] | a softer dark, in military green, with a light canvas texture |
| [[SAND]] | a softer light, in tan, with a light linen texture |
| [[LIGHT]] | dark text on a pale ground |
| [[FOLLOW SYSTEM]] | Light or Dark, as Windows, Android or the browser is set |

Ground charts and the Planner's pages follow the look. Map styles, the cockpit displays (MFDs, DED, RWR), target pictures, the VR boards and the printed kneeboards keep their own colours. A ground chart's own day or night choice is kept for each look.

![The same page in Dark, Olive, Sand and Light](images/looks.jpg)

**Text size.** 90, 100, 110, 125 or 150 %, for all text and for the keys that carry a word. Keys that show only a symbol, such as the map's zoom keys, keep their size. On the PC, Ctrl + and Ctrl − change it on any page and Ctrl 0 goes back to 100 %. The Planner's WDP pages always fit the window, so they do not grow. A small screen does not offer the sizes it has no room for.

> NOTE: A larger text size leaves less room, so a page may take the layout of a narrower screen.

### Optional features {#optins}

Every switch for something the app does not do until asked is on one card, Setup → [[PREFERENCES]] → [[OPTIONAL FEATURES]]. Each row says whether it is **This device**'s own or kept on the PC for **Every device** (those need the link to the PC to change).

![Setup → Preferences → Optional features](images/setup-optional.jpg)

| Switch | Kept for | What it turns on |
|---|---|---|
| [[Show the AWACS page]] | this device | the GCI console page under Fly ({{ref:awacs}}) |
| [[Show the Config section]] | this device | Falcon BMS's own settings files, opened from Setup → Falcon BMS ({{ref:config}}) |
| [[Show hostile contacts (live)]] | every device | enemy aircraft, ships and ground units from the live feed, on the maps, the Picture card, the AWACS page and the VR boards. Off by default, so the app is no cheat: while it is off the PC sends them to no device. While Falcon BMS has other pilots online (multiplayer) they are held back even when it is on. The briefing's threats and your PPT rings always show, since they come from the briefing and the cartridge |
| [[Pen on the VR boards (experimental)]] | every device | a pen button on each VR board for drawing in OpenKneeboard ({{ref:vr}}) |
| [[ICP keys for the wind triangle]] | every device | your ICP keypad, or any keys and joystick buttons, typing into the wind triangle ({{ref:tools}}); [[ASSIGN KEYS]] chooses them |

## Ports and network

| Port | Protocol | Used for |
|---|---|---|
| 47474 | TCP (HTTP) | the API for devices, the browser version, the bundled data and the VR boards |
| 47475 | UDP | discovery: [[FIND BMS PC]] |
| 42674 | TCP, on the BMS PC itself | BMS's Tacview real-time server, read by BMS Companion |

The port can be changed in [[FALCON BMS SETTINGS]]; the devices must then use the same one. The program never moves to another port by itself, because every address pasted into OpenKneeboard depends on it: after an update it keeps retrying the configured port for a minute.
