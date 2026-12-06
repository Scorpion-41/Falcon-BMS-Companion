# Config, Media and the PC program {#other}

## Config: Falcon BMS's own settings {#config}

Falcon BMS keeps several hundred settings in a text file its own screens never show. The Config section lists all of them (the options of the stock `Falcon BMS.cfg`, grouped and described in BMS's own words), says what each one does, and writes only the ones you change.

1. Turn it on: Setup → [[Opt-in features]] → [[Show the Config section]]. It appears as a section of its own, on the PC, in the browser and on a tablet alike.
2. Open **Config** and press [[Click to Back Up and Enable]]. Your `Falcon BMS User.cfg` is copied into a `BackUp` folder beside it, once and never replaced.
3. Three profiles are laid down at the same time: **Profile 1** is a copy of what you had; **2** and **3** start empty, which means every setting at its Falcon BMS default.
4. Pick a file (**User**, or **VR** if you fly in a headset) and a profile, and change what you like: switches, lists of named choices, boxes for the rest.
5. Search by name or by what a setting does. The settings your file holds are listed first and marked; everything else is dim at its default. A setting changed moves up into the first list, because a setting left at its default is not written at all.
6. The **⋯** menu makes a profile the one BMS reads, copies one profile into another, or puts a profile back to your original file.

> WRITES: Config writes `User\Config\Falcon BMS User.cfg` (or `VR.cfg`) and its profiles. The lines the Falcon BMS Launcher writes at the end of the file are carried across untouched, and new lines go above them. Nothing outside `User\Config` is written, and no file is written over in place: the new one is written beside it and moved across.

> CAUTION: These are Falcon BMS's own settings, and a wrong one can stop BMS starting. That is what the backup is for: copy `BackUp\` back by hand, or use the ⋯ menu to return to your original file.

![The Config section](images/route-config.jpg)

## Media: BMS screenshots {#media}

The **Media** section shows the screenshots you take in Falcon BMS (`User\Pictures`, or the folder `g_sPicturesDirectory` names), on any device.

1. Open **Media**. Pictures are grouped by day; new ones appear within a few seconds.
2. Tap a picture to open it: zoom with pinch, scroll or double tap, and ‹ › for the previous and next.
3. Long-press a picture (or press [[Select]]) to pick several, then download or delete them together.
4. Delete moves the screenshots to the Recycle Bin on the BMS PC, so they can be restored there.

| Device | Actions |
|---|---|
| Android | Share, [[Download to this device]] (Pictures/BMS Companion) |
| iPhone, iPad, any browser | [[Download to this device]], Share |
| PC client (laptop) | [[Download to this PC]], [[Copy image]], [[Save a copy…]] |
| The BMS PC itself | [[Copy image]], [[Save a copy…]], open the screenshot folder |

If BMS writes screenshots somewhere unusual, set [[Screenshots folder]] in the Falcon BMS settings.

## Tools {#tools}

[[Tools]] (on the Home page, and the rail's [[Wind]] shortcut) holds flight-planning calculators that work with no PC: bearing and distance between airfields, a descent planner, the **wind triangle**, turn performance, fuel and bingo, a unit converter, and TAS, Mach and CAS.

The wind triangle takes your true airspeed, the course you want over the ground and the wind (the direction it blows from and its speed), and gives the heading to fly, the wind correction, the ground speed and the head- and crosswind components.

**Typing with your ICP keypad.** Turn on Setup → [[Opt-in features]] → [[ICP keys for the wind triangle]], press [[Assign keys…]] and give each key an input: press [[Assign]], then the key on the PC's keyboard or the button on any game controller (a button box, a throttle, a hat direction). Escape cancels. Then, while a wind triangle is on screen on any device:

| ICP key | In the wind triangle |
|---|---|
| 0-9 | types into the marked box; the first digit replaces what it held |
| CLR | takes back what you typed, or empties the box |
| ENTR, DCS down | the next box |
| DCS up | the box before |

The PC reads the assigned keys only while a wind triangle is shown or a key is being assigned.

> CAUTION: Falcon BMS sees the same presses. A key or button bound in BMS also reaches the DED, so pick inputs BMS does not use, or use them with BMS paused or out of 3D. If Falcon BMS runs as administrator, Windows may hide its keyboard from BMS Companion while BMS is in front; joystick buttons are not affected.

## ACMI recordings {#acmi}

Flying with the AWACS picture on means BMS is recording to `User\Acmi`, which grows by a file a flight. The [[Falcon BMS settings]] card shows the count and the size, and [[Clear (to Recycle Bin)]] empties it. BMS's own `.vhs` training tapes are left alone.

## Several Falcon BMS installs {#installs}

The [[Falcon BMS installs]] card (on the server page and on the Setup page of every device) lists every Falcon BMS install on the PC, found from Windows' registry, plus any folder you add.

1. Open Setup → [[Falcon BMS installs]].
2. To add a folder Windows does not know, press [[Add folder…]] and choose it. Added folders can be renamed and taken out of the list; nothing on disk is touched.
3. Click an install to make it the active one. Every device follows: the Planner goes back to the briefing, unsaved Planner edits are dropped, and the new install's cartridge is read.

> NOTE: Only the current Falcon BMS version is supported. Another version's folder can be listed and chosen, but features that do not work with it fail as they would with a wrong folder.

## Importing a theater {#theaters}

The app ships the data of every theater Falcon BMS {{bms}} ships, and of the main add-ons. A theater it does not carry (a community theater, or an add-on released after this version) can be imported from your own installation with one press. The PC does the work; any device can ask.

1. Open Setup → [[Theaters]]. Every theater of the PC's Falcon BMS is listed; one the app does not ship is marked [[NOT IN THE APP]], and the one BMS is set to [[BMS IS ON IT]].
2. Press [[Import]] on its row. A bar shows the stage, the share done, the time so far and the time left; [[Cancel]] stops it.
3. When it is done the row says [[IMPORTED]], with the date and the size. The theater is now in the theater picker, the Mission section, the Planner and Reference, on every device, with a small green arrow beside its name.

What an import builds, from the theater's own files: the airports with their runways, navaids, ILS, TACAN and radios, the PPT types, every ground chart, the borders, provinces and towns, the Reference section's aircraft, stores and encyclopedia entries with their pictures, and the map in all five styles. A theater that flies a terrain the app already knows (Korea's, for example) uses that terrain's maps, and its row says so: it imports in seconds. A theater with a terrain of its own takes a few minutes.

**Where the theater lies on the globe.** Before drawing borders, the importer compares the theater's airfields with real airports (a public-domain list inside the program; no internet is used). **Verified**: the terrain's own projection fits them. **Fitted**: a grid fitted to the airfields carries the borders. **Unverified**: nothing matches, so the map has towns but no borders, and the row says [[borders left out]].

| Row | What it offers |
|---|---|
| [[NOT IN THE APP]] | [[Import]] |
| [[IMPORTED]] | [[Import again]], [[Remove]], [[Save log…]] |
| [[CHANGED SINCE]] | the theater's files changed after the import: [[Import again]] |
| [[NOT INSTALLED]] | listed by BMS, but its folder is missing |

> NOTE: The import reads the Falcon BMS folder and writes nothing there. The data is kept in `%LOCALAPPDATA%\BMS Companion\Theaters`, built apart and swapped in only when it is complete, so an import cut off by a crash, a closed program or a restart leaves the previous import as it was; what it left half done is put right at the next start. [[Remove]] deletes the import and nothing else.

> NOTE: Not imported: instrument charts, reference photographs and the hand-made tables (threat guide, HOTAS, checklists, carrier deck drawings beyond the ship classes the app knows). The data the app ships always wins: if a later version ships a theater you imported, the shipped one is used.

> TIP: A theater that imports poorly (a wrong chart, a misplaced border)? Press [[Save log…]] on its row: it writes a zip of the import's log and the small files it read. Attach it to a report ({{ref:troubleshooting}}), after a look through it.

## Updates {#updates}

The app checks GitHub once, quietly, when it starts. If there is something newer, a small round icon with the update arrow appears at the top right of every page, and a dot on the About card.

1. Open **About** (the icon leads there; its first card is the update).
2. Press [[Download]]. The release notes of every version between yours and the newest are shown; the download shows its rate and time left, and is checked against the checksum the release publishes. An interrupted download is resumed.
3. Press [[Install]]. On Windows the MSI closes BMS Companion, removes the old version and installs the new one; on Android the APK is installed. Your settings are kept.

## The PC program {#pcprogram}

**One window, two faces**, remembered between runs: the light **server page**, or the **full app** with every section. [[Open the full app]] on the server page and the [[Server]] button at the foot of the navigation rail switch between them.

- **Borderless full screen**: F11, or the button at the top of the rail, fills the monitor the window is on. Esc or F11 leaves it; in the Planner, Esc first closes an open window. The pin keeps the window on top.
- **Only one copy runs**: opening it again brings the running window forward, also from the tray.
- **Tray icon**: open, switch faces, browser access on or off, exit. Closing the window can keep the program serving in the tray.
- **Zoom**: mouse-wheel zoom on maps and charts, and Ctrl +, Ctrl − and Ctrl 0 for the whole interface.

### Start-up and closing

The [[Start-up and closing]] card (server page and Setup) has [[Start with Windows]] and [[Start minimized]], both off by default. Start with Windows registers the program for your Windows user; Task Manager → Startup apps can turn it off too, and the switch shows that. A shortcut set to run minimized also opens the window minimized on the taskbar.

### Graphics {#graphics}

Older graphics hardware often has no Direct3D 12 driver, and then every frame is drawn on the processor. The [[Graphics]] card has two levers:

| Setting | What it does |
|---|---|
| Renderer: Automatic | Direct3D; the right choice for recent hardware, and the default |
| Renderer: OpenGL | the one to try on an older Intel HD, or anything without Direct3D 12 |
| Renderer: Software | drawn entirely on the processor; slowest, but works everywhere |
| [[Go easy on this machine]] | reads the jet once a second instead of four times, which is what drives the redrawing |

The renderer takes effect the next time the program starts; "Go easy" at once.

## Android and the browser

- The same screens run on every device, laid out for its width: phones get a bottom bar and single-column pages, tablets and PCs a navigation rail and side-by-side cards.
- **Android**: the Reference, Cockpit and every ground chart work without a link; the screen stays on while the Mission section is open.
- **Browser**: the whole app runs in the browser as WebAssembly; the PC only sends data. It needs Safari 18.2+, Chrome or Edge 119+, or Firefox 120+; older browsers show a message instead.
- **By finger**, maps zoom with two fingers and a double tap, and the on-screen keyboard never resizes the app.

![The Briefing on a phone](images/phone-briefing.jpg)
