# The user guide (PDF)

The source of `BMS-Companion-User-Guide-<version>.pdf`, the user guide published beside each release's APK, MSI and zip,
and of the next README's pictures (`readme-next/`, applied at a release: see "The README at a release" below).

| File | What it is |
|---|---|
| `chapters/*.md` | the text, one file per chapter (or part of one), read in file-name order |
| `images/*.jpg` | the guide's pictures (JPEG quality 82, at most 1600 px wide) |
| `images.txt` | where each guide picture comes from, with its crop |
| `readme-images.txt` | the same for the README's pictures (`readme-next/screenshots`, quality 76, at most 960 px wide) |
| `index-terms.txt` | the index: each term and the phrases searched for it |
| `make_composites.py` | puts several pictures into one (the designs, the looks), before `make_images.py` |
| `make_images.py` | turns the app's headless screenshots into `images/` (or, with `--readme`, `readme-next/screenshots`) |
| `build_guide.py` | builds the PDF |

The version and the Falcon BMS version are read from `app/src/main/java/com/bmscompanion/app/AppVersion.kt`, so the
title page, the footer and the file name follow each release.

## Rebuilding

Needs Python 3.10+ with `pip install reportlab pymupdf pillow`, the Windows fonts Calibri, Consolas and Segoe UI Symbol,
and `app/src/main/assets/fonts/BarlowCondensed-SemiBold.ttf` (headings, contents, table heads).

### 1. A copy of a Falcon BMS folder

Every picture is drawn from a **copy**, never the install. The copy needs `Data\TerrData\TheaterDefinition`,
`Data\TerrData\Objects` (the `Falcon4_*.xml` files, `ObjectiveRelatedData`, `TerrainRelatedData`, the kneeboard pages
`KoreaObj\7982-7997.dds` and `1403-1418.dds`), `Data\TerrData\Korea\{NewTerrain,Weather,Terrain}` (the small files),
`Data\Campaign` with a campaign save, its mission file (`<save>.ini`) and `.twx`, the **printed briefing of a flight in
that save** (`User\Briefings\briefing.txt`, pilot names taken out, file time kept) and the cartridge
(`User\Config\<callsign>.ini`), and for the Radio page a debug log with subtitles in `User\Logs`. The newest save in the
copy must be the one holding the briefed flight, or the route is not shown before 3D.

Reach the copy through a path that names no one (a junction such as `C:\Temp\Falcon BMS`), since the Setup and Config
pages show it. Each check below runs with its own scratch `APPDATA` whose `BMS Companion\bridge-settings.json` is
`{"BmsDirOverride": "C:\\Temp\\Falcon BMS"}`.

### 2. The screenshots

Run each check from source (`./gradlew :desktop:run --args="…"`, from PowerShell with `$env:APPDATA` set), or with the
java command line that run uses. Put each check's pictures in a subfolder of one shots folder:

| Subfolder | Check | Notes |
|---|---|---|
| `docshots` | `--docshots <copy> <out> home setup dash-preflight dash-flying dash-map dash-ded fuel map map-live briefing comms radio brief-cockpit wxmaker wx setup-display wdp reference threats arsenal files taxi phone-briefing phone-map phone-dash route:config route:hotas/f16 route:checklists route:harm route:bullseye route:airport/korea-kto/1784 route:groundchart/korea-kto/1784 route:command route:config route:about route:media seg=1` | `pc-app.properties` with `planner_guide_seen=1`, so the Planner's Guide does not cover a page |
| `docshots/setup-bms-pc.png` | `--docshots <copy> <out> setups` with one more theater in the copy: `Korea KTO.tdf` copied as `Korea Custom.tdf`, its `name` changed to match, and its line added to `theater.lst`; put both back afterwards | shows a theater the app offers to import |
| `olive`, `sand`, `light` | `--docshots <copy> <out> home` with `BMSC_LOOK=olive`, `=sand`, `=light` | the looks picture |
| `designs` | `GET /api/pages/preview?design=<classic\|lineup\|airfield\|route\|plain>&side=<L\|R>&dark=<0\|1>&w=1024` of the running program, saved as `<design>-<side>-<dark>.png` | the briefing pages' designs |
| `made` | `python docs/guide/make_composites.py <shots folder>` | from `designs/`, `docshots/` and the looks |
| `gui` | windows of the real program (`--show`, `BMSC_ROUTE=<route>`, the scratch `APPDATA`): `kneeboards.png` (Plan → Kneeboards, the pages made), `dtc-stpt.png` (Planner → DTC → STPT), `carrier-chart.png` (a carrier's ground chart), `about.png` (Setup → Help → About) | a headless check never makes the pages at a PRINT and never reaches GitHub |
| `planner` | `--docshots <copy> <out> planner:DATACARD planner:BRIEFING planner:MAP planner:ATO planner:POPUP planner:TOSS planner:PERFORMANCE` | a separate run with `planner_guide_seen=1`, or the Guide covers every page |
| `mfdrender` | `--mfdrender <out>` | made-up MFD pictures |
| `taxirender` | `--taxirender <out>` | |
| `airfieldcard` | `--airfieldcardrender <out>` | |
| `wxviewrender` | `--wxviewrender <copy> <out>` | |
| `cmdrender` | `--cmdrender <copy> <out>` | |
| `cmdprio` | `BMSC_CMDRENDER_ONLY=priorities` and `=priorities-top`, `--cmdrender <copy> <out>` | the team priorities, MissionData and the PAKs (the copy needs `User\Config`) |
| `notes` | `--planneroutcome notes <out> <copy>` (pictures in `notes/`) | the Noteboard's editor |
| `server` | the server page's window, `BMSC_SHOW_ADDRESS=192.168.1.20` | |
| `print` | `--planneroutcome print <out> <copy>` (pictures in `print/`) | writes kneeboard pages into the copy |
| `browser` | `--planneroutcome browser <out> <copy>` (pictures in `browser/`) | writes a cartridge into the copy |
| `vr` | the PC program started with `--tray`, `BMSC_PORT=47491` and the scratch `APPDATA`, then `msedge --headless=new --window-size=640,1024 --virtual-time-budget=45000 --screenshot=board<n>.png http://127.0.0.1:47491/kneeboard/<n>` for boards 1, 2 and 4 | |
| `hangar` | `--hangarrender <out> <BMS folder>` (`real-f-16cm-52-pc.png`: the PC's real scene of the BMS model) | reads only |

### 3. Look at every picture

No Windows user name, pilot callsign, absolute user path, LAN address or PC name may show. The pilot callsign comes from
the registry and shows on the Planner's DTC page (MAIN tab), so that tab is not used; the Planner's DTC picture is the
STPT tab's, from a copy whose cartridge and callsign name no one. Crop (`images.txt`) or leave out any picture that shows one.

### 4. Build

```
python docs/guide/make_composites.py <shots folder>        # <shots folder>/made
python docs/guide/make_images.py <shots folder>            # docs/guide/images
python docs/guide/make_images.py <shots folder> --readme   # readme-next/screenshots
python docs/guide/build_guide.py                           # dist/BMS-Companion-User-Guide-<version>.pdf
```

`make_images.py <shots folder> [--readme]` reads its manifest (`images.txt`, or `readme-images.txt` with `--readme`):
one line per picture, `<name>.jpg = <source> [crop=l,t,r,b] [blur=l,t,r,b[,radius]] [width=px]`, `a+b+c` for pictures
side by side; a source missing from the shots folder is named and skipped. The manifest is the list of every picture's
source, so a new picture is a line there and a `![Caption](images/<name>.jpg)` in a chapter.

`build_guide.py` builds twice: the first pass finds the pages of each index term, the second prints the index. A
picture a chapter names but `images/` lacks stops the build (each one listed, nothing written); an index term with no
page is listed. `--out` writes elsewhere.

## Writing

- Quote the app's labels exactly, in `[[double brackets]]`: they are drawn as chips. Rename a button in the app and
  rename it here.
- Boxes: `> TIP:`, `> NOTE:`, `> CAUTION:`, `> WRITES:` (brass: the feature writes into the BMS folder).
- Cross-references: give a heading an anchor, `## The Map {#map}`, and write `{{ref:map}}` ("section 3.4", a link) or
  `{{chap:writes}}` (the chapter number; write "chapter {{chap:x}}" for a chapter, since `{{ref:}}` always says "section"). `{{version}}` and `{{bms}}` are the versions from `AppVersion.kt`.
- Steps are numbered lists; pictures are `![Caption](images/name.jpg)` on a line of their own.
- Keep it to what a pilot does and sees: no developer checks, build commands or internals.

## The README at a release
The next README waits in `readme-next/` until the owner publishes a release: `readme-next/README.md` and its pictures in
`readme-next/screenshots/`. At release time:
1. Copy `readme-next/screenshots/*` to `docs/screenshots/readme/` (a folder of its own: the pictures already in
   `docs/screenshots` are the ones the published forum and changelog posts link to, and stay as they are).
2. Copy `readme-next/README.md` over the repo's `README.md` (its pictures already point at `docs/screenshots/readme/`).
3. Check the version line and the "New in" note against the release's CHANGELOG entry.
Never overwrite or delete a file in `docs/screenshots` itself.
