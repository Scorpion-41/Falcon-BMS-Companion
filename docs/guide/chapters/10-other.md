# Falcon BMS settings, theaters, updates and the PC program {#other}

This chapter gathers what sets up Falcon BMS and the program around it: BMS's own settings files, several installs, theaters the app does not ship, updates, and the PC program itself. Most of it is on Setup → [[FALCON BMS]].

## Config: Falcon BMS's own settings {#config}

Falcon BMS keeps several hundred settings in a text file its own screens never show. The Config section lists all of them (the options of the stock `Falcon BMS.cfg`, grouped and described in BMS's own words), says what each one does, and writes only the ones you change.

1. Turn it on: Setup → [[PREFERENCES]] → [[OPTIONAL FEATURES]] → [[Show the Config section]]. Setup → [[FALCON BMS]] then starts with the [[BMS CONFIG]] card, on the PC, in the browser and on a tablet alike.
2. Press [[OPEN BMS CONFIG ›]], then [[BACK UP AND ENABLE]]. Your `Falcon BMS User.cfg` is copied into a `BackUp` folder beside it, once and never replaced.
3. Three profiles are laid down at the same time: **Profile 1** is a copy of what you had; **2** and **3** start empty, which means every setting at its Falcon BMS default.
4. Pick a file (**User**, or **VR** if you fly in a headset) and a profile, and change what you like: switches, lists of named choices, boxes for the rest. When you edit a profile BMS does not read, [[USE THIS PROFILE]] makes it the one BMS reads.
5. Search by name or by what a setting does. The settings your file holds are listed first and marked; everything else is dim at its default. A setting changed moves up into the first list, because a setting left at its default is not written at all.
6. The **⋯** menu makes a profile the one BMS reads, copies one profile into another, or restores a profile from the original backup.

> WRITES: Config writes `User\Config\Falcon BMS User.cfg` (or `VR.cfg`) and its profiles. The lines the Falcon BMS Launcher writes at the end of the file are carried across untouched, and new lines go above them. Nothing outside `User\Config` is written, and no file is written over in place: the new one is written beside it and moved across.

> CAUTION: These are Falcon BMS's own settings, and a wrong one can stop BMS starting. That is what the backup is for: copy `BackUp\` back by hand, or use the ⋯ menu to return to your original file.

![BMS config](images/route-config.jpg)

## ACMI recordings {#acmi}

Flying with the live traffic on means BMS is recording to `User\Acmi`, which grows by a file a flight. On the PC, Setup → [[FALCON BMS]] → [[FALCON BMS SETTINGS]] (and the server page) shows the count and the size, and [[CLEAR (TO RECYCLE BIN)]] empties it. BMS's own `.vhs` training tapes are left alone.

## Several Falcon BMS installs {#installs}

The [[FALCON BMS INSTALLS]] card (on the server page, and on Setup → [[FALCON BMS]] of every device) lists every Falcon BMS install on the PC, found from Windows' registry, plus any folder you add.

1. Open Setup → [[FALCON BMS]] → [[FALCON BMS INSTALLS]].
2. To add a folder Windows does not know, press [[ADD FOLDER…]] and choose it. Added folders can be renamed and taken out of the list; nothing on disk is touched.
3. Click an install to make it the active one (it is marked [[IN USE]]). Every device follows: the Planner goes back to the briefing, unsaved Planner edits are dropped, and the new install's cartridge is read.

> NOTE: Only the current Falcon BMS version is supported. Another version's folder can be listed and chosen, but features that do not work with it fail as they would with a wrong folder.

## Importing a theater {#theaters}

The app ships the data of every theater Falcon BMS {{bms}} ships, and of the main add-ons. A theater it does not carry (a community theater, or an add-on released after this version) can be imported from your own installation with one press. The PC does the work; any device can ask.

1. Open Setup → [[FALCON BMS]] → [[THEATERS]], right under [[FALCON BMS INSTALLS]]. Every theater of the PC's Falcon BMS is listed; one the app does not ship is marked [[NOT IN THE APP]], and the one BMS is set to [[BMS IS ON IT]].
2. Press [[IMPORT]] on its row. A bar shows the stage, the share done, the time so far and the time left; [[CANCEL]] stops it.
3. When it is done the row says [[IMPORTED]], with the date and the size. The theater is now in the theater pickers, the mission pages, the Planner, the weather maker and Reference, on every device, with a small green arrow beside its name.

What an import builds, from the theater's own files: the airports with their runways, navaids, ILS, TACAN and radios, the PPT types, every ground chart, the borders, provinces and towns, the Reference section's aircraft, stores and encyclopedia entries with their pictures, and the map in all five styles. A theater that flies a terrain the app already knows (Korea's, for example) uses that terrain's maps, and its row says so: it imports in seconds. A theater with a terrain of its own takes a few minutes.

**Where the theater lies on the globe.** Before drawing borders, the importer compares the theater's airfields with real airports (a public-domain list inside the program; no internet is used). **Verified**: the terrain's own projection fits them. **Fitted**: a grid fitted to the airfields carries the borders. **Unverified**: nothing matches, so the map has towns but no borders, and the row says [[borders left out]].

![Setup → Falcon BMS: your installs, and the Theaters section with a theater to import](images/setup-theaters.jpg)

| Row | What it offers |
|---|---|
| [[NOT IN THE APP]] | [[IMPORT]] |
| [[IMPORTED]] | [[IMPORT AGAIN]], [[REMOVE]], [[SAVE LOG…]] |
| [[CHANGED SINCE]] | the theater's files changed after the import: [[IMPORT AGAIN]] |
| [[NOT INSTALLED]] | listed by BMS, but its folder is missing |

> NOTE: The import reads the Falcon BMS folder and writes nothing there. The data is kept in `%LOCALAPPDATA%\BMS Companion\Theaters`, built apart and swapped in only when it is complete, so an import cut off by a crash, a closed program or a restart leaves the previous import as it was; what it left half done is put right at the next start. [[REMOVE]] deletes the import and nothing else.

> NOTE: Not imported: instrument charts, reference photographs and the hand-made tables (threat guide, HOTAS, checklists, carrier deck drawings beyond the ship classes the app knows). The data the app ships always wins: if a later version ships a theater you imported, the shipped one is used.

> TIP: A theater that imports poorly (a wrong chart, a misplaced border)? Press [[SAVE LOG…]] on its row: it writes a zip of the import's log and the small files it read. Attach it to a report (chapter {{chap:troubleshooting}}), after a look through it.

## About and updates {#updates}

The app checks GitHub once, quietly, when it starts. If there is something newer, a small round icon with the update arrow appears at the top right of every page, and a dot on the About entries.

The **About** page holds the version, the update, the credits (with every photograph's author and licence) and the links. It is opened from Setup → [[HELP]] → [[ABOUT AND UPDATES]], from **About BMS Companion** at the foot of the Home page, and from the update icon. Its first card is the update:

1. Open About.
2. Press the download key ([[DOWNLOAD]] with the version and its size). [[WHAT'S NEW]] shows the release notes of every version between yours and the newest; the download shows its rate and time left, and is checked against the checksum the release publishes. An interrupted download is resumed.
3. Press the install key ([[INSTALL]] with the version, then NOW). Your settings are kept.

What happens on the PC depends on how you run the program:

- **Installed with the MSI:** BMS Companion closes, the installer replaces it in the folder it is in, and it starts again. Windows asks for consent once.
- **The portable zip:** the new version is unpacked beside the old one in the same folder, checked, and put in its place; then it starts. Files you added to the folder stay. If the change cannot be completed, the old version is put back and the next start says so.
- **A folder the program cannot write to:** the update is downloaded and the card shows the steps to put it in place by hand.

On Android the APK is installed. The browser version is updated with the PC.

> NOTE: Version 1.5.0 always ran the Windows installer. Coming from the 1.5.0 zip, unzip this version over your copy by hand once.

[[CHECK AGAIN]] asks GitHub again, and [[RELEASES PAGE]] opens the list of every version. On the PC's server page a card names the new version and offers [[DOWNLOAD AND INSTALL]] directly.

![Setup → Help: About, with the update check](images/setup-about.jpg)

## The PC program {#pcprogram}

**One window, two faces**, remembered between runs: the light **server page**, or the **full app** with every section. [[Open the full app]] on the server page and the server key at the foot of the navigation rail (tooltip [[Server page]]) switch between them; in a window too narrow for the rail, the ⋮ key at the end of the bottom bar holds full screen, keep on top and the server page.

- **Borderless full screen**: F11, or the button at the top of the rail, fills the monitor the window is on. Esc or F11 leaves it; in the Planner, Esc first closes an open window. The pin keeps the window on top.
- **Only one copy runs**: opening it again brings the running window forward, also from the tray.
- **Tray icon**: open, switch faces, browser access on or off, exit. Closing the window keeps the program serving in the tray, unless you switched that off.
- **Exit**: ends the program. It is on the rail under the server key, in the ⋮ menu of a narrow window, on the server page and on the [[START-UP AND CLOSING]] card. It asks first when devices are connected or Falcon BMS is running.
- **Zoom and text size**: the mouse wheel zooms maps and charts; Ctrl +, Ctrl − and Ctrl 0 change the text size ({{ref:display}}).

### Start-up and closing

The [[START-UP AND CLOSING]] card (server page, and Setup → [[PREFERENCES]] on the PC) has Keep running in the tray when the window is closed, [[Start with Windows]], [[Start minimized]] and [[Close when I enter 3D]], these three off by default, and [[EXIT]]. Start with Windows registers the program for your Windows user; Task Manager → Startup apps can turn it off too, and the switch shows that. A shortcut set to run minimized also opens the window minimized on the taskbar. Close when I enter 3D is for flying with the printed kneeboards alone: the program ends ten seconds after you enter the cockpit. It stays open while a tablet, phone, browser or VR board is connected, or while the Planner has changes that are not saved.

### Graphics {#graphics}

On older graphics hardware without a Direct3D 12 driver, every frame is drawn on the processor and the window can be slow. The [[GRAPHICS]] card (server page, and Setup → [[PREFERENCES]] on the PC) has two settings for that:

| Setting | What it does |
|---|---|
| Renderer: Automatic | Direct3D; the right choice for recent hardware, and the default |
| Renderer: OpenGL | the one to try on an older Intel HD, or anything without Direct3D 12 |
| Renderer: Software | drawn entirely on the processor; slowest, but works everywhere |
| [[Go easy on this machine]] | reads the jet once a second instead of four times, which is what drives the redrawing |

The renderer takes effect the next time the program starts; "Go easy" at once.

## Android and the browser

- The same screens run on every device, laid out for its width: phones get a bottom bar and single-column pages, tablets and PCs a navigation rail and side-by-side cards.
- **Android**: Reference with its Handbook, and every ground chart, work without a link; the screen stays on while a mission page is open.
- **Browser**: the whole app runs in the browser as WebAssembly; the PC only sends data. It needs Safari 18.2+, Chrome or Edge 119+, or Firefox 120+; older browsers show a message instead.
- **Look and text size** are set on each device by itself: Setup → [[DISPLAY]] ({{ref:display}}).
- **By finger**, maps zoom with two fingers and a double tap, and the on-screen keyboard never resizes the app.
