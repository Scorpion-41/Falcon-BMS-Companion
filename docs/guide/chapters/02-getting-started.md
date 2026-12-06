# Getting started

## Which files you need

Every release has three files. Falcon BMS runs on a Windows PC, so the BMS PC always gets BMS Companion for Windows: it reads the sim and serves every other device.

| Your setup | On the BMS PC | On the other device | How to connect |
|---|---|---|---|
| One PC only (second monitor, or beside a windowed sim) | `BMS-Companion-PC.msi` | none | [[Open the full app]] on the server page. F11 for borderless full screen. |
| PC and an Android phone or tablet | `BMS-Companion-PC.msi` | `BMS-Companion.apk` | In the app: Setup → [[Find BMS PC]]. |
| PC and an iPhone or iPad | `BMS-Companion-PC.msi`, with [[Browser access]] on | nothing | Scan the QR code on the server page, or open its address in Safari 18.2 or newer. |
| PC and any browser (Mac, Linux, Chromebook, a TV) | `BMS-Companion-PC.msi`, with [[Browser access]] on | nothing | Open the address shown on the server page. |
| Two PCs (the BMS PC and a laptop with the full app) | `BMS-Companion-PC.msi` | `BMS-Companion-PC.msi` | On the laptop: [[Open the full app]] → Setup → [[On another PC]] → [[Find BMS PC]]. |
| VR with OpenKneeboard | `BMS-Companion-PC.msi` | nothing | One Web Dashboard tab per board ({{ref:vr}}). |
| Reference only, no PC | none | `BMS-Companion.apk` | Nothing: the reference and every ground chart work offline. |

The MSI and the zip contain the same program. The MSI installs it with Start menu and desktop shortcuts and updates in place; the zip is portable: unzip it anywhere and run `BMS Companion.exe`. Pick one.

## What else you may need

BMS Companion itself needs nothing installed: the Windows package brings its own Java runtime, and the browser version runs in a browser you already have. Some features lean on other programs. The program checks for them on first run, names what is missing and opens the maker's own page; nothing is downloaded on your behalf.

| Program | Needed for |
|---|---|
| Falcon BMS {{bms}} | everything: the app reads your install |
| Windows 10 or 11, 64-bit | the PC program |
| Edge or Chrome 119+, Firefox 120+, Safari 18.2+ | the browser version (it needs WebAssembly GC) |
| Android 8 or newer | the Android app |
| EZBoards (optional, by Logic, from the Falcon BMS forum) | generating the cockpit kneeboards at PRINT in EZBoards mode |
| .NET 8 runtime (optional) | EZBoards |
| OpenKneeboard (optional) | the VR kneeboards |
| Microsoft Edge WebView2 runtime (optional) | OpenKneeboard's web tabs; Windows 11 has it |
| HTML Briefing (optional, UOAF's tool) | showing the kneeboard pages it exports |

## Installing on the BMS PC

1. Download `BMS-Companion-PC.msi` from the project's GitHub Releases page and run it, or unzip `BMS-Companion-PC.zip` anywhere and run `BMS Companion.exe`.
2. The installer is not code-signed, so Windows SmartScreen may ask you to confirm: [[More info]] → [[Run anyway]]. Installing asks for consent once, as installers do.
3. The first start opens the **server page**. It already reads Falcon BMS and serves your devices.
4. When Windows asks whether the program may use networks, allow **private networks**, or press [[Allow through Windows Firewall]] on the server page (one administrator prompt; it adds rules for TCP 47474 and UDP 47475, limited to your local subnet). If only this PC uses BMS Companion, you can skip this.
5. Flying with the app on this PC too? Press [[Open the full app]]. The window becomes the full app; its [[Server]] button at the foot of the navigation rail turns it back. The program starts the way you used it last.

> NOTE: Updating over an installed copy keeps everything you set up: the settings in `%APPDATA%\BMS Companion`, Dashboard layouts, favourites, VR boards and folders. Run the new installer, or use About → [[Download]] → [[Install]] in the app ({{ref:updates}}).

![The full app's Home page on the PC](images/home.jpg)

### The server page

The server page is one light page for a PC that serves your devices. The full app is not loaded, so it uses little memory.

| Part | What it does |
|---|---|
| Status tiles | Falcon BMS (running, in 3D, theater), the AWACS feed, the briefing, connected devices. |
| [[Open the full app]] | Turns the window into the full app (and back with [[Server]]). |
| [[Connect your devices]] | The browser address with a QR code, what Android devices and laptops need, [[Browser access]] on or off, the firewall button, connected devices. |
| [[Falcon BMS installs]] | Every Falcon BMS install on this PC; one click switches which one is read ({{ref:installs}}). |
| Setup checklist | Live checks with a fix button for each step: BMS found, network, briefing export, DTC, live data, AWACS feed, EZBoards and the .NET 8 runtime. |
| [[Falcon BMS settings]] | EZBoards folder and generation on PRINT, the Tacview stream (host, port, password), the BMS folder and screenshots folder, network port, [[Edit Falcon BMS User.cfg]], ACMI recordings. |
| [[Is Falcon BMS on another PC?]] | Turns this PC into a client of another BMS PC. |
| [[Activity]] | Devices seen in the last two minutes, and the recent log. |
| [[Start-up and closing]] | Keep running in the tray when the window closes, [[Start with Windows]], [[Start minimized]]. |
| [[Graphics]] | The renderer and [[Go easy on this machine]], for older graphics hardware ({{ref:graphics}}). |

The same settings are in the full app's **Setup** section.

## Configuring Falcon BMS

Four settings in Falcon BMS feed the live Mission section. The setup checklist on the server page shows which are still missing.

### The printed briefing

1. In the BMS Launcher, open **Config → General → Briefing / Debriefing**.
2. Tick **Briefing Output to File** (it enables the PRINT button) and untick **HTML Briefings** (BMS Companion and EZBoards read the text file). **Append New Briefings** is optional.
3. For every mission: finish planning in BMS, open the Briefing screen and press **PRINT**. The app updates within about a second.

> CAUTION: Leave HTML Briefings unticked. Turning it on costs you the text briefing that EZBoards and BMS Companion both read. UOAF's HTML Briefing tool does not need it.

### The cartridge (DTC)

On BMS's DTC screen set your targets, PPTs and comm plan, then press **SAVE**. This writes `User\Config\<callsign>.ini`. The route before 3D needs nothing extra: after PRINT the app takes it from the mission file BMS writes beside the save, or from the save itself, once it matches your briefing.

### Live traffic (the AWACS picture)

BMS has a built-in Tacview real-time telemetry server; the Tacview program itself is not needed.

1. Add these two lines to `User\Config\Falcon BMS User.cfg` (the checklist's [[Edit Falcon BMS User.cfg]] opens it, or use the Config section, chapter 8):

```
set g_bTacviewRealTime 1
set g_bTacviewAcmi 1
```

2. In 3D, start ACMI recording with the recording key (by default **F**). The stream runs only while ACMI recording is on.
3. In multiplayer the host decides whether the stream is allowed.

> NOTE: Hostile contacts from this feed are hidden by default, so the app is not a cheat. Setup → [[Opt-in features]] → [[Show hostile contacts (live)]] shows them on every device. The briefing's threats and your PPT rings are always shown, since they come from the briefing and the cartridge.

### Live MFDs

In the Falcon BMS Launcher's main page set **Export RTT Textures → Enable**, then launch BMS. The MFD card's glass says what it is still waiting for ({{ref:mfd}}).

### Optional: debug log for the Radio tab

Turn on debug mode in the BMS Launcher (or the Alternative Launcher) and tick **Display Radio Subtitles** in BMS (SETUP → SIMULATION). The Radio tab and the automatic taxi selection then follow BMS's radio calls ({{ref:radio}}).

## Linking an Android phone or tablet

1. Install `BMS-Companion.apk` on the device (allow installing unknown apps).
2. Put the device on the same network as the BMS PC. Guest Wi-Fi usually isolates devices and does not work.
3. Open the **Setup** section and tap [[Find BMS PC]]. One PC found means it connects at once.
4. If nothing is found (some routers block broadcasts), enter the address shown on the server page and port 47474, then [[Connect]].

The header dot turns green (LINKED). The app polls only while the Mission section is open, and keeps the screen awake while it is.

## iPhone, iPad and other browsers

1. On the BMS PC keep [[Browser access]] on (the default) and press [[Allow through Windows Firewall]] once.
2. On the device, scan the QR code on the server page with the camera, or open the address it shows, such as `http://<pc-address>:47474`.
3. On iPhone or iPad, **Share → Add to Home Screen** gives a full-screen icon. In Chrome on Android: menu → **Add to Home screen**.

The page loads the whole app into the browser (about 16 MB the first time, then cached). Scrolling, zooming and typing run on the device; the PC only sends the mission data and the bundled BMS data. Each browser keeps its own device settings. Adding `?route=mission` to the address opens the Mission section directly.

## A laptop or second PC as a client

1. On the BMS PC run BMS Companion and allow it through the firewall.
2. On the laptop install BMS Companion. Press [[Open the full app]], open **Setup** and choose [[On another PC]] (or use [[Is Falcon BMS on another PC?]] on its server page).
3. [[Find BMS PC]], or enter the BMS PC's address and port 47474, then [[Connect]].

The client runs the complete app in its own window; only the mission data comes from the BMS PC.

## The Setup section

Setup is a section of its own in the navigation rail, on every device. It holds what sets the program up rather than what belongs to a mission:

- the connection to the BMS PC and its guides;
- [[Mission source]]: the [[EZBoards]] | [[WDP]] switch ({{ref:modes}});
- [[Opt-in features]]: everything the app does only when you ask for it ({{ref:optins}});
- [[Mission pages]]: [[Show the Files page]] and [[Shortcuts on the rail]] (Field, Map, Dash, Brief, Comms, Radio, Wx, Boards, Wind: small buttons under the rail's sections, none until you tick them, each device its own; Field opens the Taxi page at the mission's field, Wind the wind triangle);
- [[Theaters]]: every theater of your Falcon BMS, and [[Import]] for one the app does not ship ({{ref:theaters}});
- [[Cockpit displays (MFDs)]]: the MFD guide, the live picture switch and its rate;
- [[Radio log & automatic taxi]]: the debug log status, the radio strip (the last calls under every Mission page, off or 1 to 6 lines) and the clean-up of old logs;
- [[Falcon BMS installs]];
- on the PC also the server page's cards: setup checklist, devices, Falcon BMS settings, start-up and closing, and [[Graphics]].

![The Setup section](images/setup.jpg)

### Opt-in features {#optins}

Every switch for something the app does not do until asked is on one card, [[Opt-in features]]. Each row says whether it is **this device**'s own or kept on the PC for **every device** (those need the link to the PC to change).

| Switch | Kept for | What it turns on |
|---|---|---|
| [[Show the AWACS page]] | this device | the GCI console tab ({{ref:awacs}}) |
| [[Show the Config section]] | this device | Falcon BMS's own settings files ({{ref:config}}) |
| [[Show hostile contacts (live)]] | every device | the enemy from the live feed, on the maps, the Picture card, the AWACS page and the VR boards |
| [[Pen on the VR boards (experimental)]] | every device | a pen button on each VR board for drawing in OpenKneeboard ({{ref:vr}}) |
| [[ICP keys for the wind triangle]] | every device | your ICP keypad, or any keys and joystick buttons, typing into the wind triangle ({{ref:tools}}); [[Assign keys…]] chooses them |

## Ports and network

| Port | Protocol | Used for |
|---|---|---|
| 47474 | TCP (HTTP) | the API for devices, the browser version, the bundled data and the VR boards |
| 47475 | UDP | discovery: [[Find BMS PC]] |
| 42674 | TCP, on the BMS PC itself | BMS's Tacview real-time server, read by BMS Companion |

The port can be changed in [[Falcon BMS settings]]; the devices must then use the same one. The program never moves to another port by itself, because every address pasted into OpenKneeboard depends on it: after an update it keeps retrying the configured port for a minute.

> TIP: Only one copy of the program runs. Opening it again (Start menu, desktop icon) brings the running window forward, also when it is hidden in the tray. The tray icon's menu has Open BMS Companion, Server page, Full app, Browser access and Exit.
