# BMS 2D — a modern look for Falcon BMS 4.38.2's 2D interface

A release of its own, apart from BMS Companion, built in this repository because the knowledge of BMS's files lives
here. Named **BMS 2D Modernization Mod** by the owner.

**Goal:** every 2D screen of Falcon BMS 4.38.2 restyled to a coherent, modern, high-quality look:
- the main menu, Instant Action, Dogfight, TE, Campaign, Logbook, ACMI, Setup, TacRef and Comms;
- the campaign/TE screens, every pop-up and right-click menu;
- the 2D map's background and symbols;
- clearer text in better fonts.

It ships as an **OVGME zip** and an **installer with Enable / Disable**. Only Falcon BMS 4.38.2 is supported (see
CLAUDE.md's ground rules).

## What BMS's 2D engine is (read from the 4.38.2 install and `Falcon BMS.exe`, nothing changed)

- **Data, not code.** Every screen is a text script (`.scf`) listing its controls, placed at fixed pixel positions:
  - windows, buttons, text, edit boxes, lists, tree lists, scroll bars, sliders, pop-up menus, panners and boxes.
  - Pictures come from `.irc` files: `[LOADRES]` bundles (`.idx` + `.rsc`) and `[LOADIMAGE]` TGA files cut by `[ADDIMAGE]`.
  - Fonts are `.bft` files listed in `Fonts\FontRc.irc`.
  - Colours are numbers in the scripts.
  - Behaviour is wired in the exe by control ID, so a script may move, resize and restyle a control but cannot add a function.
- **Two layouts:** the old 1024 × 768 one and the **full-HD 1920 × 1080** one that BMS uses by default (`InternalUIResolutionMode 1`):
  - lists `*_Scf_fhd.lst`, `*_Res_fhd.lst`;
  - scripts under `Data\Art\_FHD\`;
  - bundles `_FHD\*.idx`.
  - There is no higher resolution; a larger monitor gets the 1080 picture scaled by the exe.
- **Inventory** (`bms2d inventory`): 209 scripts, 8,289 pictures in 112 bundles (490 Mpx), 702 TGA files, 23 fonts. The scripts hold:
  - 966 buttons, 219 edit boxes, 217 list boxes, 21 pop-up menus;
  - 1,303 texts drawn at run time;
  - 1,640 colour settings and 2,316 font references.
- **Pixels:**
  - bundles are **RGB555** (15-bit colour, palettes of RGB555 or direct);
  - TGA files are **ARGB1555** (1-bit transparency);
  - so **no smooth transparency and no more than 32 levels a channel**.
- **Fonts:** **one bit a pixel** (no grey levels) — `.bft`.
  - Header: name, height, first/last char, bytes a row, glyph count, kerning count, data size.
  - Glyph records `{0, width, before, after}`.
  - Bitmaps leftmost pixel in bit 0.
- **Button labels are painted into the button pictures** (e.g. `LOADBUT1` 102 × 22), so most button text is artwork,
  not a font.
- **The 2D map** is drawn by the exe:
  - the theater's map picture (`CampMap`, read by BMS Companion's `CampMap2D`);
  - BMS's icons from bundles per team colour (`CampMapIcons`);
  - the filters BMS offers.
- **BMS updates replace these files**, so the package is made for one BMS version and checked again after every BMS update.

## What "high definition" can mean here, and how we get there

The ceiling is the engine: 1920 × 1080, 15-bit colour, 1-bit transparency, 1-bit fonts. Within it:

1. **Every picture drawn new at its exact pixel size**: no scaled-up 1024-era art. It is drawn with Skia at 4× and
   reduced with a good filter.
2. **Smooth edges without alpha:**
   - A control drawn over a known background (almost all of them: every screen has a fixed background picture) is
     composited onto that background before saving. Edges and shadows are then anti-aliased in the file itself.
   - Map symbols, which sit over a moving map, get a dark outline/halo that hides the 1-bit edge.
3. **Gradients without banding:** blue-noise/ordered dithering into RGB555.
4. **Text:**
   - Painted text (buttons, titles, headings) is real anti-aliased typography in the new font, baked into the pictures.
   - Run-time text (lists, edit boxes, briefings) uses new `.bft` fonts rasterised 1-bit from a clean, open-licence
     font with full hinting at each size. Monochrome glyphs are only as good as their hinting, so the font is chosen
     for its hinting at 12-24 px.
   - Candidates (SIL OFL, free to ship): Inter, Roboto Condensed, IBM Plex Sans Condensed, Barlow Semi Condensed.
5. **Colours:** one palette, applied through the scripts' colour numbers and the art together.

## The parts of the work

1. **Readers** (done): bundles, TGA, `.bft`, scripts, inventory, font sheets — `bms2d/src/.../art/Formats.kt`, `Main.kt`.
2. **A screen renderer:** draws any `.scf` screen from the install's own files to a PNG. It needs the controls'
   drawing rules: button states, text alignment flags, colours, list boxes, scroll bars, pop-ups. It is the only way to
   design and check the 209 screens without clicking through BMS by hand, and it renders both the original and ours.
3. **Writers:** `.idx/.rsc` bundles, ARGB1555 TGA, `.bft` fonts, scripts. Each is checked by reading back and against
   the original's layout (same IDs, same sizes where the exe expects them).
4. **The design system:** palette, type scale, button/tab/list/scroll bar/frame/panel styles, icon set, map style. It
   is generated by code from a few parameters, so 8,000 pictures stay consistent.
5. **Screens:**
   - main menu and sub-menus;
   - campaign/TE (map, ATO, OOB, briefing, debrief, Pilot/Logbook, Setup);
   - pop-ups and right-click menus;
   - TacRef, Comms, Dogfight, ACMI.
6. **The 2D map:** a new map picture per theater drawn from BMS's height map and our map data (the Topographic/Chart
   styles of BMS Companion, at the picture's size), and new icons per team in the same frames BMS uses.
   - New layers or functions are not possible without the exe.
   - What the map shows is BMS's own filters, restyled.
7. **Packages:**
   - **OVGME zip:** a folder `BMS 2D <version>\` holding `Data\Art\…` exactly as it lands in the BMS folder, with a README.
   - **Installer:** a small program with Enable / Disable. It follows the backup rule:
     - the originals are copied once into the BMS folder beside them, with a plain-English README;
     - writes are atomic;
     - Disable puts the originals back;
     - it refuses a BMS version other than the one the package was made for.
8. **Checks:**
   - Every written file read back and every screen rendered.
   - The first runs in BMS itself are the owner's (I cannot click through BMS).

## The owner's decisions (2026-11-21)

- **Name:** BMS 2D Modernization Mod.
- **Layout stays BMS's.** Every control keeps BMS's place and size, so a pilot who knows BMS finds everything where
  it was: TAKEOFF bottom right (`SINGLE_FLY_CTRL` at 1740 in `Cp_Tool.scf`), the toolbar's OOB/ATO/Briefing/Loadout/
  Flight plan/DTC/Help along the bottom, the tabs along the top, the main menu's items at their y. Only the look
  changes. A replacement picture keeps its original's size and hot spot.
- **Four styles, all shipped:** Carbon, Gunmetal, Slate, Daylight (darkest to lightest; `bms2d mockups`, pictures in
  `reports\BMS 2D mockups`). Restrained: flat panels, hairlines, small radii, one accent — no glow, neon or
  decorative gradients. It is a military simulator; its users are mostly adults with service backgrounds.
- **Hover and press effects, understated:**
  - BMS has a picture per state: `C_STATE_0`/`1`, `C_STATE_DOWN`, `C_STATE_MOUSE`, `C_STATE_DISABLED`; `[IMAGES]`
    lists normal, pressed, disabled and hover.
  - Hover = a slightly lighter face.
  - Pressed = a darker face with the label in the accent colour and a short accent underline, 1 px down.
  - No animation.
- **Packages:**
  - **One OVGME zip per style, carrying everything** (every replaced file, BMS-derived ones included, as other OVGME mods do).
  - **One installer carrying all four styles:** the pilot picks a style, Enable applies it, the originals are backed up first (backup rule), Disable restores them, and switching style restores then applies.
  - Size: the full-HD art BMS ships is 106 MB, and flat art packs well, so a style should zip to tens of MB. The map pictures per theater are the unknown.

## Corrections found while building the renderer

- Script values are separated by blanks **or commas** (`[SETUP] SINGLE_FLY_CTRL,C_TYPE_NORMAL 1740 5`).
- Pure magenta (RGB555 `0x7C1F`) is BMS's transparent colour in the bundles.
- The full-HD bundles (`art\_fhd\…`) win over the 1024-era bundles of the same picture names.
- Controls with `C_BIT_INVISIBLE` and a `[CLUSTER]` are shown by the exe for one tab (cluster 6100 = Mission Schedule); the renderer draws them when that cluster is asked for (`BMS2D_CLUSTERS`).

## Progress

### 0.1 — first test version (2026-11-21)
`bms2d build bms <out>`: all 23 fonts and the base theater's main menu, in each of the four styles, each style as a
mod folder laid out as BMS's and an OVGME zip (about 10 MB). Built with `BMS2D_BMS` set; copies of the zips in
`dist\BMS 2D Modernization Mod 0.1 test\`.

- **Bundles** (`BundleWriter`): the original `.rsc` is kept whole and the new pixels are appended. A replaced
  entry's record gets the new offset/size and flags = direct RGB555; new pictures are new records. Every other entry
  (sounds, flat data, other pictures) is untouched.
  - Read back by the renderer from the mod laid over the install (`BMS2D_MOD=<style>`), with a button shown under
    the mouse (`BMS2D_HOVER=<control id>`) or pressed (`BMS2D_DOWN`).
- **Fonts** (`FontGen`): every `.bft` keeps its name, height and range (31-255, Windows-1252), rasterised 1-bit with
  full hinting.
  - Sizing: the smaller of the size that takes the original's width on typical text (BMS's boxes are sized for it)
    and the largest that fits the original's baseline and height. Bank Gothic's short, wide capitals made
    capital-height matching far too small.
  - Faces: Zurich/Haettenschweiler → Barlow Condensed SemiBold; Bank Gothic → Barlow SemiBold;
    Arial → Barlow Medium; OCR-A → IBM Plex Mono Medium.
  - `bms2d fontcompare bms <style> out.png` shows each original beside its replacement.
  - Only the base `Data\Art\Fonts` holds fonts, so they apply in every theater.
- **Main menu:**
  - `MAIN_SCRN` (`_FHD\MainBg`): the photo toned, the panel, the group bars, the foot.
  - The eleven `MAIN_*` (`_FHD\Local`), each with `_DN` and `_HV` added.
  - `KoreaKTO`/`KoreaTvT` (`_FHD\Main`).
  - `Main_Win.scf`: states 1/2 → `_DN`, plus `[BUTTONIMAGE] C_STATE_MOUSE <name>_HV` (no inline comments: BMS's parser is not known to take them).
- **Dither** is phased by the picture's screen position, so a picture and the background under it share one pattern.

### Found on the way
- **Add-on theaters carry their own copies of the interface** (`Data\Add-On <x>\Art\…`, read before the base, file
  by file): Balkans, EF2000 BTO, Falklands, Hellas, Hellas WCP, Israel, KTO 80s, LHTO, LKTO (and Art+), OFMKTO, a few
  in Korea 2012/TvT/Mideast.
  - Their `_FHD` art is 100-150 MB each (the Falklands' 646 MB): whole copies of the bundles with the theater's own
    pictures (its name, flags) inside.
  - The mod must restyle each theater's copy from that theater's own file, or its screens keep the old look there.
  - The installer can build those on the pilot's PC (small download). The OVGME zips must carry them finished, so
    their size has to be measured before deciding how to split them.
- The full-HD `_FHD\Main.rsc` alone is 75 MB.

## 2026-11-21: one program instead of zips (the owner's decision)

No OVGME zips. The mod is **one Windows program** (MSI and a portable zip, about 58 MB, mostly the Java runtime and
Skia). It builds the chosen style on the pilot's PC from that PC's own Falcon BMS files, for the base interface
**and every add-on theater's own interface folder** (`Data\<artdir>` from each `.tdf`; 18 of 20 theaters on the
development install have one). The download is small and theaters added later are covered.

- **Engine** (`engine/`):
  - `Install` (the install, its version, its theaters, `uiRoots`; registry detection; "BMS running").
  - `Plan` (every file a style writes, made from the originals; `Fonts`, `MainMenuPart` per interface folder, each
    picture written into the bundle that holds it *for that theater*).
  - `Applier`: backup once into `<BMS>\BMS 2D Modernization Mod\Backup\<same path>` with a README and
    `Backup record.txt`; `state.txt` = style + SHA-256 of each written file; atomic writes; a BMS update detected
    and its file taken as the new original (the old copy in `Older copies\`); never throws.
  - Switching style restores the files the new style does not write. Restore puts back only files still as written.
- **A theater's name picture:** add-ons reuse BMS's picture name (`KoreaKTO`) for their own name, so the base wording
  is used only for pictures in the base bundle; elsewhere the theater definition's name.
- **Window** (`App.kt`): BMS folder (registry or typed), version check (4.38.2 only), the theaters found, four style
  cards with previews (`resources/previews`, made by `bms2d previews bms <scratch>` from each style's real output),
  Apply / Restore / Open backup folder, progress and messages.
- **Checks:**
  - `bms2d applytest copy bms <out>` with `BMS2D_COPY` = a copy of the install (refused on a real one; needs a
    stand-in exe): apply → every file backed up and changed → each theater's main menu drawn → switch style → restore
    → every file byte for byte the original. 44 files over 3 interface folders: ALL PASS.
  - `bms2d uishot <png>` draws the window headless.
- **Packaging:** `./gradlew :bms2d:packageMsi :bms2d:portableZip`; copies in `dist\BMS 2D Modernization Mod <version>\`.
  Modules `java.desktop`, `java.prefs`, `jdk.unsupported`, checked by running the app's jars with only those.

### 0.3.0 (2026-11-21, after the owner's first test of 0.2.0)
- **No vertical group labels** on the main menu (FLY NOW … SETTINGS).
- **The foot is left to BMS:**
  - `LoadMainWindow` (UI_Main.cpp) right-aligns two lines of its own at x 1910 in full-HD: "Private non-commercial
    use only" in red at y 1041 and the version in dark grey (COLORREF 0x403830) at y 1057, both `BANK_GOTHIC_16`.
  - Our own foot texts went (they overlapped). The theater's name stays centred.
  - On a dark foot a light plate (1500-1916, 1034-1077) lets the grey version read.
  - Font sizing: capitals never taller than the original's or 62 % of the height. The Bank Gothic replacement's
    13 px capitals made BMS's two lines, set 16 px apart, touch.
- **Pointer:** the Windows pointer is a resource of the exe. Over a button, a script's `[CURSOR] CRSR_F16_ON` switches
  to BMS's "F16 on" pointer, which was hard to see on the hover pictures, so restyled scripts use `CRSR_F16` there
  (cursor ids: `Data\Art\…\*.id`, `CRSR_F16` 1 … `CRSR_TEXT` 20).
- **Theaters and pictures:**
  - The window lists every interface folder (the base, then each theater's own): a tick to restyle it, and its
    main-menu picture, either the theater's own or one of the pilot's (Windows' Open dialog in a PowerShell process
    of its own, never a modal dialog on the window's thread).
  - The picture covers the photo area 342-1920 × 0-1024, centred and cut to fit.
  - `Applier.Options(roots, pictures)`, kept in Java prefs (`off`, `pictures`).
  - A folder left out of a later Apply is restored.
- **Small backup, under Tools:**
  - The program's folder is `<BMS>\Tools\BMS 2D Modernization Mod\`.
  - A bundle's `.rsc` is backed up as a three-line record `<name>.rsc.original` (length, first 8 bytes, SHA-256):
    the style keeps the original bytes as the new file's start, so restoring cuts it back and puts the header back,
    and the SHA-256 checks the result. Small files are whole copies.
  - Restoring a file deletes its backup; with nothing applied the whole folder goes.
  - A BMS update is detected per written file, and its stale backup is dropped.
  - On the test copy: 666 KB of backup for three interface folders, where 0.2.0 needed about 600 MB.

## 0.4.0: every screen, the 2D map, the installer (2026-11-21)
- **Every 2D screen:** each FHD script is restyled once (`ScreensPart`): its colour tokens through the style's ramp,
  the pointer fix, hover (`C_STATE_MOUSE …_HV`) and pressed (`…_DN`) pictures, every picture it names restyled in its
  own bundle or TGA. Photos are toned; flags, patches, medals, ranks, pilots, team colours and every picture of the 2D
  map (`CS_MAP`, `CAMP_SMAP`, `MAP_SMALL`, `IA_MAP`, `JSTARS_MAP`, `PAK_*`) keep BMS's colours (`Restyler.KEEP_NAMES`).
- **Toolbars:** the big buttons are drawn new (`ToolbarPart`): campaign/TE `TOOL_TAC_*`, `TOOL_CAMP_*`, the commit
  buttons, and the FHD toolbars' `TAKE_OFF_BUTTON_SP/MP` and `HELP_BTN` (Dogfight, Instant Action, campaign select,
  TE load), Commit/Launch in the accent.
- **2D map styles** (`MapPart`): Original, Dark, Muted. A style is a new palette for `BIG_MAP_ID` (16,384² 8-bit, one
  picture, scaled by the exe; there are no levels of detail), appended to the bundle: about 500 bytes, no picture
  written. Dark turns the ground dark and the dark inks light; small labels are softer there. `bms2d mapsample`.
- **Streaming writes:** `Plan.outputs` writes each file into its temp file, so a 256 MB map bundle is never held in
  memory; restore streams the original back the same way.
- **Window:** 2D MAP choice, All / None for the theaters.
- **Installer:** own icon and artwork (`installer/make-art.mjs`), the version in its dialogs, closes a running copy
  and replaces any installed version (`pc/finish-msi.ps1 -App`).
- Apply test on a copy (base, Balkans, Hellas; three applies, restore, screenshots): 41 s, ALL PASS.

## 0.4.1 and 0.5.0 (2026-11-21)
- **0.4.1:** pictures with transparent parts carry BMS's colour-key flag (`0x40000000`, `_RSC_USECOLORKEY_`; without
  it BMS painted the corners magenta — set on 8,739 of its own pictures with magenta); text from Windows' own fonts made
  for one-bit text (Tahoma Bold for Zurich, Haettenschweiler and Bank Gothic, Tahoma for Arial Narrow, Lucida Console
  for OCR; read from the PC, never shipped; the open fonts only where Windows lacks them; `bms2d fontlab`).
- **Each file belongs to one folder** (`Plan.ownerOf`): it is restyled only by its own interface folder, in that
  folder's style, and only when that folder is ticked; a theater without its own copy of a screen shows the base's.
  A hover/pressed line goes into a script only when every folder that loads it (ticked or not) finds the picture in a
  ticked folder's bundle, where it is then made (`ScreensPart.ownBundle`); `ApplyTest.missing` checks every name.
  Files and bundles with nothing to change are not written. The state file follows every write.
- **Choices:** a style per theater, accent (`Looks.ACCENTS`), square/rounded corners (`Theme.radius`), larger text
  (`FontGen` larger), drawn maps keep BMS's lines and names; all in `Applier.Options`, whose `fingerprint` is kept in
  `state.txt` (`settings=`): while nothing changed since the last Apply the main button is **Close and run BMS**
  (the Launcher through Windows' shell).
- **Drawn 2D maps** (`MapGen`, terrain renderer copied from BMS Companion into `terrain/`): Relief, Night relief,
  Chart, Topographic, Satellite, Aeronautical chart, Hillshade, Elevation — each where the theater has the files. Same
  size and 8-bit format as BMS's map; palette entries of BMS's inks (`isInk`) and their pixels kept; the rest median
  cut + ordered dither; streamed into the bundle (`BundleWriter.Indexed`), +256 MB for a 16,384² map, the backup still
  the three-line record. `bms2d mapkinds`.
- **Preview** (`Preview`): one folder planned in memory, scripts and fonts in a temp overlay, pictures handed to the
  renderer from memory (`UiData.patch`); screens Main menu … Logbook and the 2D map. Nothing written to the install.
- **Update check** (`UpdateCheck`): GitHub releases of the repository tagged `2d-v<version>`; the release page offered.
- Checks: `bms2d applytest` (with `BMS2D_TERRAIN_ROOT` = the real install for the drawn map), `bms2d allscreens`
  (every window before/after, `allscreens.txt`), `bms2d previewtest`, `bms2d flags`, `bms2d mappalette`.

## 0.5.1 (2026-11-21): fixes from screenshots taken in BMS itself
- Fonts: every glyph keeps the original's exact width (lines lay out as BMS's), with a one-pixel gap kept between letters. Only Arial 14/16, OCR and Bank Gothic are remade. Bank Gothic is drawn as small capitals at their natural width, narrower than BMS's, so labels clear their values. Zurich, Haettenschweiler and Arial 12 stay BMS's own, because no Windows face fitted to their widths reads as well at one bit a pixel (`bms2d fontsheet`).
- Window backgrounds that were photos (Priorities, Briefing, ATO, OOB, the alert boxes, Data Cartridge …) become the style's panel, with a frame and a title strip from `[DRAGH]` (`Restyler.photoBackground`, `ScreensPart.backgroundsOf`).
- `[DISCOLOR]` maps to a readable muted tone. The pop-up menus' titles are drawn in it and were invisible.
- Main-menu radio buttons keep BMS's state-1 picture, because each sits in its own group and BMS never clears it.
- 2D map: contours spaced for 100 m a pixel; yellow (towns) kept as ink.
- Memory: pictures are read from their own bytes of a `.rsc`, the caches are bounded, and restyled pictures wait in a temporary file (`Spill`). An apply to all 17 folders fits in 2 GB; the app gets `-Xmx3g`.
- Dev: `apply`/`restore` from the command line, `fontsheet`, `fontwidths`, `mappiece`, `piccheck`. ApplyTest reads the real install's originals through its backup.

## 0.5.2 (2026-11-21): every style and every map checked in BMS
- **Daylight became Overcast** (id `4-daylight` kept): BMS's program paints some texts in fixed white or light colours (the ATO, frag-order lines, tree lists), which no script can change, so a light background hides them. Overcast is the lightest style where they read.
- Text colours (`[FGCOLOR]`, `[TEXTCOLOR]`, `[UPCOLOR]` …) map through `Restyler.textColor`: always readable on the panel. Disabled text is halfway between panel and text. In a light style, a button or text that gives no colour gets one (BMS's default is white).
- Drawn 2D maps:
  - BMS's anti-aliased ink edges are recovered, so names keep their full shape.
  - On Relief, Night relief and Satellite, BMS's inks are lightened in place, same hue (`MapGen.lightInk`). Outlines were tried and dropped: they turned the grid and hatching into white noise.
  - The Satellite sea is one colour from the terrain's water mask (`MapTiles.wet`). BMS's photo cells there made a checkerboard.
  - The aeronautical chart keeps none of BMS's marks, because it carries its own names, airspace and grid.
- Dev: the input helper refuses unless BMS is in front. Clicks once landed on the desktop and reached a Recycle Bin "Restore all" confirmation, which was dismissed with No; nothing was restored.

## 0.6.0 (2026-11-22): custom layouts, calmer maps, Take Off
- **Text: the limit is BMS's.** `C_Fontmgr::_Draw16/_Draw32` blit the 1-bit `.bft` glyphs pixel by pixel; there is no grey level and no TrueType path for the 2D screens (ImGui with ProggyClean is used only for subtitles and chat). On a 2560 x 1440 display BMS also stretches its 1920 x 1080 2D screen by 4/3 with a blocky filter, which is most of the "90s" look and the stretched map labels. Bank Gothic is now drawn in normal case at its natural width; the owner disliked the thick first letter of small capitals.
- **Two groups of styles** (`Mockups.THEMES` = BMS layout, `Mockups.CUSTOM` = custom layout, `ALL`). A custom style names a layout (`Theme.layout`): `Layouts` holds the edits, applied by `LayoutPart` after the restyle. Edits move, resize or hide blocks by control name, rename pictures to the layout's own, and add lines (`{bar}`/`{line}` colours). `Shift` moves a window's edge controls. The layout's toolbar pictures come from `ToolbarPart.addLayout` (slim: icon beside name; rail: icon over name).
  - **Command:** a slim 48 px bottom bar; the map is 39 px taller.
  - **Horizon:** the toolbar is a 92 px rail down the right edge (a `[FILL]` face: BMS draws no `[TILE]` taller than the toolbar's own), and the map takes the full height.
  - **A layout is refused** while a theater that loads the same script with bundles of its own is not ticked. Hellas shares the base's campaign toolbar, and its buttons would otherwise be missing.
- **Maps:** drawn ground calmed (`MapGen.calm`: 40 % toward grey, a light chart 25 % darker, dark ones 10 %). Muted lowers the light ground.
- **Removed:** the accent choice and the preview pane. Every toolbar Launch/Commit now reads **Take Off** ("Take Off Online" for multiplayer).
- **Driving BMS:** after launch BMS takes input but may stop presenting frames until its window is minimised and restored (`ShowWindow` 6 then 9).

## 0.7.0 (2026-11-22): BMS Companion's maps, whole-interface custom layouts, labels as BMS's
- **Labels are BMS's own.** Only a button that enters 3D says Take Off: the campaign/TE toolbar's `TOOL_TAC_FLY` (BMS: LAUNCH) and the dogfight's `TOOL_DOG_FIGHT` (BMS: TAKEOFF). Starting or loading a campaign, a TE or a dogfight says what BMS says: Commit, Commit Online, Commit MP (`TOOL_MAIN_*`, `TAKE_OFF_BUTTON_SP/MP`). JSTAR Replay as BMS spells it. `TAKE_OFF_BUTTON_SP` is one picture shared by Instant Action and dogfight play (which enter 3D) and by campaign select and TE load (which do not), so it keeps BMS's word, Commit.
- **2D maps drawn the way BMS Companion draws them.** Nothing of BMS's chart is kept (airways, airspace hatching, flight levels, the grid, its names): the ground is one of BMS Companion's styles and BMS Companion's landmarks go over it (`terrain/MapOverlay.kt`, data `app/src/main/assets/data/geo/<id>.json` copied into the resources at build time by `copyGeo`; `terrain/Geo.kt` reads it). Borders with a casing (disputed dashed), provinces dashed, towns as a dashed ring with the name under it, country and region names; laid out once for the whole picture so no two names overlap (cities, towns, countries, regions, then villages), drawn into each tile with Skia. Sizes are for the picture's own scale (1 = Korea's 205 ft a pixel, where BMS's own names were ~12 px). Names lose Natural Earth's "City"/"Town"/"Village" suffix.
  - Palette: 216 ground colours (median cut of a toned overview, ordered dither) and 40 ink colours (median cut of the pixels the landmarks cover on the busiest tiles, never dithered).
  - Styles: Relief, Topographic, Dark, Satellite (BMS Companion's; its Chart is left out: on the 2D map it looked like Topographic) and BMS's own. The palette styles Dark/Muted, the moving-map pictures (GNC chart, hillshade, elevation) and Night relief are gone. A folder still set to one of them keeps BMS's own map. Ground toned lightly (`MapGen.calm`: colour 85 %, light maps 8 % darker, relief 5 %); the muddy 0.6.0 toning is gone.
  - The program shows a preview card of each (`resources/mappreviews/<id>.png`, made by `bms2d mappreviews`: an 800 x 600 piece round Seoul, halved). Clicking one sets every ticked theater; each theater can still choose its own.
- **Custom layouts rearrange the whole interface** (`Layouts.kt`), three of them:
  - **Command:** the main menu a bar along the top (icon beside name); mode screens below it; the campaign's side panel on the right, the map from the left edge down to a slim bottom toolbar (the TE screen: the same bar and map, its panel stays left).
  - **Horizon:** the main menu a rail down the left (icon over name); the campaign's toolbar a rail down the right edge, the map the full height.
  - **Deck (new):** dark olive with a sand accent; the main menu a dock of tiles along the foot; the campaign's and TE's toolbar a slim bar along the top of the map, under the tabs.
  - Main menu: `Layouts.Nav` (buttons' places and sizes, the photo's area, the menu's panel), drawn by `NavButtons` (icons for every section); `MainMenuPart` places the buttons and draws the background for it.
  - Mode screens (Instant Action, Dogfight, TE and Campaign select): each header window moved and resized to the room the menu leaves (`LayoutPart.Header`: the first tile shows the layout's backdrop, BMS's other decoration in the header hidden, the title centred, the close button at the right end); the windows on it placed anew; the backdrop (`Layouts.Backdrop`, drawn by `ToolbarPart.backdrop`) is the style's ground with a title bar and a card behind each group.
  - The viewer check now covers every picture a layout adds (`Layout.sources`).
- Dev: `bms2d screens <BMS> <out> <style id|original> [Screen_names]` draws whole screens offline (`Preview.SCREENS` now lists every window of each mode screen, over the main menu); `mappreviews`.
- **Checked in BMS 4.38.2** (each layout applied to the real install, every theater ticked, and walked: main menu, Instant Action, Dogfight, TE, Campaign select, a new campaign, Briefing, ATO): Command with Relief, Horizon with Dark, Deck with Topographic.
  - **Campaign select keeps BMS's window places** in every layout (its header and backdrop do change). While bisecting why it sometimes drew nothing, the cause turned out to be BMS not repainting after launch (seen with a BMS-layout style too: minimising and restoring the window brings the screen back; the test scripts now do that before each screenshot). Its windows fit every layout where BMS puts them, so they stay.
  - Deck's dock runs from the left and ends short of x 1440, clear of campaign select's toolbar (1470, 900).
  - The real-install apply needed less memory: each rebuilt bundle is let go as soon as its `.rsc` is written (`Plan.outputs`), and a layout is refused only when a picture it needs sits in an unticked folder's bundle (a folder without the picture at all shows nothing there in BMS either).
- **Hover pictures only on buttons whose label is part of their picture.** On a button whose label BMS draws in a font (`[LABELALL]`, e.g. campaign select's New/Saved/Online, the campaign tabs), BMS drew the label in no colour at all under the pointer once the button had a mouse-over picture, and an explicit `[TEXTCOLOR] C_STATE_MOUSE` did not cure every one (Online). Those buttons keep BMS's behaviour: no hover picture, so their labels are always readable.

## 0.7.1 (2026-11-22): after the owner's first look at 0.7.0
- **Maps carry the border lines alone** (country borders, disputed lines, provinces): no town rings and no names. BMS's 2D map has its own option to show town names. `MapOverlay(names = true)` still lays them out, for a future option. Previews redrawn round the DMZ.
- **BMS's disclaimer plate** (bottom right of the main menu, every style): a little larger than BMS's two lines (1662-1916, 1036-1075) and toned toward the foot, instead of a bright plate 416 px wide.
- **A custom layout no longer refuses.** The folders whose bundles hold the pictures a layout needs are made too (`Plan.alsoMade`), each in its own style choice; one log line says how many, without names. The owner ticked the base interface alone, chose Horizon, and was told it was "not applied to Korea KTO", which is the base itself.
- **The program's window:** the style choices (BMS layout, custom layout, look, 2D map) are one scrolling area, so Apply, Restore and Status always show; the log is a fixed 130 px. The theater list is compact: name and detail on one line, style and map side by side, the menu picture in one line. The base is named "Korea KTO · base interface". **Status** opens a panel listing every interface folder as modified (with its file count) or BMS's own, the applied style and time, and **Restore everything to BMS's original**.

## 0.7.2 (2026-11-22)
- **Benchmark Sims' logo on every style's main menu**, where BMS has it (bottom left of the foot): lifted off BMS's own `MAIN_SCRN` (`MainMenuPart.bmsLogo`: each row's slate measured right of the logo, every pixel's difference from it read as cover, the colour unmixed), so the script, jets and shadow sit on any style's foot.
- **Close and run BMS** starts the Alternative Launcher when it is installed (`Launcher\FalconBMS_Alternative_Launcher.exe`), else BMS's `Launcher.exe`, **as administrator** (`Start-Process -Verb RunAs`). The owner's theater switch crashed BMS's Launcher V3: started without those rights by this button, it could not write the theater into the registry (`RegistryService.WriteString` → `SecurityException`, Windows' Application log). BMS closing after a theater is confirmed in its own Theater screen is BMS's design ("BMS will close when a new Theater is selected and confirmed with OK").

## 0.7.3 (2026-11-22)
- **Only ticked theaters are ever written** (the owner's rule). 0.7.1's `alsoMade` (making unticked theaters that share a custom layout's screens) is gone. When an unticked theater loads those screens with picture files of its own, the custom layout is left out for that folder: BMS's layout in the style's colours, the main menu at BMS's places too (`theme.copy(layout = null)` before `MainMenuPart`). One log line: "Custom layout left out: … Tick All to have the custom layout." The CUSTOM LAYOUT heading says a layout needs every theater sharing the screens ticked.
- **The temporary pictures file is deleted** (`Spill.release`: after every apply, on preview close and at exit, plus a sweep of earlier runs' files when the next starts). Up to 0.7.2 every run left a `bms2d-pictures-*.tmp` of 0.2-2.7 GB in Windows' temp folder (`deleteOnExit` cannot delete a file still open); 53 GB of them were on the owner's PC.
- **Messages:** "Done. Close this program before you start Falcon BMS." after every apply and restore; while Falcon BMS runs (checked every 2 s) a red line says to close it first and Apply/Restore are greyed; while a style is applied, a line under the buttons says to close this program before starting BMS.
- **The Falcon BMS folder:** **Browse…** opens Windows' folder dialog. **Find it** (and the first start) takes the newest install: every `Falcon BMS 4.x` key of both registry views, highest version first (the key's name, then the exe's version).

## 0.7.4 (2026-11-22): after the owner's screenshots of Israel
- **A custom layout is the whole install's or none** (`Plan.installLayout`): every interface folder ticked with the same custom layout, else every folder keeps BMS's layout in its style's colours (one log line). The owner's apply had the layout in Israel and not in the base, or the other way round. Israel has no main-menu script of its own (it loads the base's) but has its own button pictures, so dock-size tiles sat at BMS's column places and overlapped, and moved toolbar buttons pointed at pictures Israel's bundles did not hold.
- **Square corners everywhere** (`Looks.custom` radius 0; the Rounded choice is gone): BMS draws pictures with one bit of transparency, so a rounded corner showed a square of the picture's face.
- **Campaign select has no cards**: every theater lists its own campaigns (Israel six) and frames its own lists; cards measured on Korea's stood beside Israel's.
- **The Benchmark Sims logo is the base interface's** in every theater (an add-on's own main-menu picture has other artwork in that corner).
- **Palettes redone** for every style: neutral surfaces in even lightness steps, one accent each, text at least 7:1 on the panels; Deck is charcoal with a green cast and brass instead of olive drab. Previews redrawn offline (`bms2d screens`; `BMS2D_ROOT=<part of a folder key>` draws a theater's screens with the base's beside them, as an apply makes them).
- **The style list's scroll bar** is a visible 10 dp track, accent under the pointer.

## 0.7.5 (2026-11-22)
- **Icon buttons keep their contrast** (`Restyler.iconColor`, pictures of 64 px and under): brightness spread in a straight line from the style's background to its text, coloured pixels keeping much of their own colour. The ramp had put BMS's map tools (filters, layers, the folder, the hills) on the panel's own steps, nearly invisible.
- **Theaters in families** (`Install.mainOf`: the add-on that owns the terrain a folder's theaters fly on; the base interface for Korea's terrain). The list shows each main theater with its daughters indented under it (Korea: Korea 2012's five, Korea TvT, KTO 80s, the LKTOs, OFM KTO; Balkans: EF2000; Hellas: Hellas WCP, LHTO; Falklands, Israel, MidEast alone). Ticking a daughter ticks its main theater and the base interface (every theater loads the base's screens); unticking a main unticks its daughters, unticking the base unticks all.
- **Close and run BMS** starts `Launcher\FalconBMS.Launcher.exe` (4.38.2's launcher) as administrator, else the Alternative Launcher of an older install, else the root `Launcher.exe`. The owner's PC had no Alternative Launcher any more: its "run as administrator" flag named a file that is gone, while 4.38.2's launcher, started without those rights, crashes on a theater switch (`HKLM\…\Falcon BMS 4.38` is read-only for users). Its own run-as-administrator flag was set for the owner (HKCU AppCompatFlags\Layers, reversible).

## 0.7.6 (2026-11-22): the owner's seven rules for every style
1. **BMS's two lines at the foot's right** (red "Private non-commercial use only", the version in dark grey): no box; the foot turns gradually lighter toward them (1180 → 1650 px, the style's foot to a light shade of its own text colour).
2. **Campaign pictures stay BMS's own** (`CAMP_<name>_NEW`, every theater): kept by name (`Restyler.keepName`), no pressed or hover copy, the script's states left as they are.
3. **Campaign start's window is restyled**: a window background counts as a photo from 100 px tall (it is 110; toolbar strips are under 90). Its Ok button, cut out of the photo (busy 0.20 against 0.01 for an ordinary button), is flattened to the style's raised face with a hairline (`Restyler` `flat`).
4. **Button bevels flattened**: on button-sized pictures (16-64 px tall) the 3-px edge pixels close to the face are drawn as the face; a frame clearly apart from it (campaign select's white frames) stays. The data cartridge's buttons and tabs had thin stray lines.
5. **A left margin in the briefing and the debriefing** (`ScreensPart.margins`, `MARGIN_WINDOWS`): their client area starts at 22 px instead of 8, its right edge where it was.
6. **Input fields**: a `[BOX]`'s outline is the style's line colour (the logbook's password field had a bright frame, its top and bottom reading as two lines).
7. **A title strip ends on the window's own separator line**: the logbook draws one at 51 under a drag height of 47, and the two stood apart.
- **Korea (the base interface) stays ticked while any other theater is** (every theater uses its screens): its tick cannot be cleared alone; only Restore (every theater) gives it back BMS's look (None only clears the ticks, and Apply needs one); its row says why. The list holds the theaters BMS lists as installed (`theater.lst`, each definition and folder present).

## 0.7.7 (2026-11-22)
- **One style for every theater**: the per-theater style choice is gone from the program (the engine keeps `Options.styles` for the developer CLI and the safety test). A theater loads most of its screens from the base, so a style of its own gave two styles in one window (its pictures on the base's panels and text). Each theater keeps its own 2D map and main-menu picture.

## 0.7.8 (2026-11-22): the interface style and the 2D map, each on its own
- **Two pages, each applied and restored by itself**: **Interface style** (the styles, text size, the theaters to restyle and their menu pictures; Apply style, Restore BMS's own interface) and **2D map** (the map styles, each theater's map; Apply maps, Restore BMS's own maps). Each page's tab says what is in place now. Status shows both and still restores everything.
- The two parts write different files: the 2D map lives only in the `CampMap` bundles, which nothing else writes (`Part.of`). `Plan(parts)` makes only the chosen part; `Applier.apply(…, parts)` writes only its files and puts back only that part's files the last apply of it wrote and this one does not; `restore(parts)` the same. `state.txt` keeps the interface (`style`, `settings`, `at`) and the maps (`map`, `mapsettings`, `mapat`) apart; a record from 0.7.7 and earlier is read with its maps split off.
- The map page lists the folders with a 2D map of their own (`MapPart.ownsMap`), each naming the theaters that show the same map (Korea's terrain theaters show the base's). A map no longer depends on a theater being ticked for the style.
- `ApplyTest` 2c2: a map-only apply leaves every interface file and its record; a style-only apply leaves the map; restoring the map leaves the style applied.
- **No theater list on the style page**: the style goes on every installed theater (they all load most of their screens from the base, and a custom layout needs them all). The only per-theater choice left there, the main-menu picture, is one choice for every theater (`menupicture`), or each theater's own.
- **Every style card shows the same page**: the base main menu with the style applied, custom layouts included (their own menu bar, rail or dock), made through the full preview (`bms2d previews`).
- **Text size shows itself**: two cards, Normal and Larger, each the Setup tabs as the mod draws them at that size, pixel for pixel (`resources/textpreviews`). Larger draws BMS's Bank Gothic text (titles, tabs, labels: 87 screens) and OCR text (values, lists: 84 screens) with capitals 12 % taller in the same widths; the condensed fonts stay BMS's; OCR's small sizes, already filling their line, hardly change.
- Developer note: `gradlew :bms2d:run` opens the program; the command line is `:bms2d:bms2d --args="…"` (`bms` = `BMS2D_BMS`).
