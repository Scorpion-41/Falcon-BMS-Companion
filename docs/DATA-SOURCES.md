# Where every piece of BMS Companion's data comes from

One row per thing the app shows: the file in the Falcon BMS install it is read out of, the code that reads it, how
we know the reading is right, and what to look at when a new BMS version lands. `docs/UPDATING.md` is the checklist
to *run*; this is the reference for *why each step exists* and where to look when one of them goes wrong.

> Everything here only reads the BMS install. What the app writes into it — Config, Weather, the pilot's cartridge,
> a TE's own mission file, the cockpit kneeboard pages — and the rules each write follows are in `CLAUDE.md`'s ground
> rules; the files each writer touches are named below all the same, because a new BMS version can move them.

Paths are relative to the BMS install unless said otherwise. `<th>` is a theater's own folder, which
`theaters.mjs` resolves from `Data/TerrData/TheaterDefinition/*.tdf` — a theater may point `objectdir` or
`3ddatadir` at **another** theater's data, and add-on campaign packs usually do. Always go through
`th.objectDir` / `th.data3dDir` rather than assuming `Data/TerrData/Objects`. The PC program does the same at run time
in one place, `desktop/.../bridge/Theaters.kt` (below).

---

## Ground charts — the Taxi page, the Airfields chart, the VR runways board

The richest and least documented of the lot, so it gets the most space.

| What | Where it comes from |
|---|---|
| Which fields exist, their position, ICAO, elevation, runway names | `Data/Campaign/<th>/*.obd` + the objects DB — `airports.mjs`; the objectives themselves from the `campaigndir`'s `CampObjData.XML`, unless fewer than half of the airbases and airstrips of the theater's own start (`te_new_nt.tac`, `instant.cam`, `save0.cam`) stand in it at the same place (1 nm): then the start's (`campobjects.mjs`; an add-on may ship another theater's list, as US Southwest does) |
| ‣ elevation | in order: **BMS's terrain levelling** of the field — `<objectdir>/TerrainRelatedData/TLD_<CampId>.TPB` (the objective's CampId in `CampObjData.XML`, five digits, not its OCD), the readable source of the `NewTerrain/HeightMaps/TerrainLevelingData.bin` the sim applies on top of the height map: protocol buffers in text form, one or more `terrain_level_data` zones, each a `terrain_level` in feet and polygons of `terrain_level_point`s (`sim_grid_pos_x` north, `sim_grid_pos_y` east, absolute theater feet), the first at `terrain_leveling_percentage` 100 and blend rings round it (66.7/33.3, 75/50/25, 80/60/40/20 or 50) — the median of the levelled ground under both ends and the middle of every runway rectangle, which for a field inside one zone is its `terrain_level` (`tld.mjs`, `levelledUnder` in `elevation.mjs`); else the field's ATC file (`TerrData/ATC/<field>.dat`, the `#INFO` line) where it has a non-zero one; else BMS's height map (`NewTerrain/HeightMaps/HeightMap.raw`, bilinear where BMS lays it — `heightmap.mjs` `sampleOf`, as `TerrainHeights.kt` reads it; up to 1.3.9 WDP's cell, which moved 55 fallback fields in Israel (36), the Falklands (15) and Hellas (4) by a median 7-12 ft, Megisti/Kastellorizo 552 → 474 ft, its published figure) at the same points, the median. A ship has none. Levelled: Korea 86 of 94 fields, Balkans 109 of 114, Israel 87 of 132, the Falklands 60 of 90, Hellas 51 of 89. Checked: the level equals the ATC figure at 14 of Korea's 21 (Osan 42, Daegu 120, Gunsan 22) and where they differ the level is the ground the sim flies (Pohang: ATC 16, level 75, height map 74); Hellas's height map carries some fields at a wrong height (Graf Ignatievo 190 ft inside the field, 650-680 ft round it, level 679); Hellas's Greek fields still land a median of 1 ft from WDP's own Aegean database (39 matched, all but one within 50 ft). The blend in the rings is not documented: the PC takes a ring of p % as p % of the level and the rest the height map (`TerrainLevelling.kt`, used by `TerrainHeights.kt` and `MapTiles.kt`). On a new BMS, re-run `node src/airportrun.mjs` then `node src/airfieldrun.mjs` (or the whole extractor) and `--tldcheck out.txt <BMS folder>` |
| The field's own authored layout | `<objectdir>/ObjectiveRelatedData/OCD_nnnnn/` (the base theater's `Data/TerrData/Objects` only when the `objectdir` has no such folder, as BMS reads it; never the `3ddatadir`) — `airfields.mjs`, `ocdDir` in `util.mjs` |
| ‣ runway rectangles | the OCD header records of type **8**: four runway-edge points (type 8), one end's pair then the other's. **They are every runway length and width in the app** (1.4.1): `airports.mjs` measures each as the ground chart does (the middle of one end's pair to the middle of the other's; the width across the first pair) and gives it to the airport record's runway (`Runway.lengthFt`/`widthFt`; `stripFor`: the rectangle of its own RunwayNumber lying along the ends' course nearest their centre line, else any such, else the field's only one — a few fields' taxi networks state course 0 or another strip's angle: Novo Mesto, Al-Muzabin, Wujah Al Hajar, Kastoria in Hellas). It is exactly what BMS's own ground charts (`_AGC.png`) print in metres: Osan 2,745 × 45 m = 9,004 × 149 ft, Gunsan 2,749 m = 9,019 ft, Souda 3,350 m = 10,990 ft, Aviano 2,606 m = 8,549 ft, Hatzor 2,417 and 2,479 m = 7,928 and 8,130 ft, Gumi 1,781 × 25 m = 5,840 × 81 ft (`--divertrender` 1b). Up to 1.4.0 the airport record held an estimate between the threshold-light features instead, short by up to 2,800 ft (Souda 8,800, Aviano 6,440, Hatzor 5,950/6,100, Gumi 5,340; in Hellas a median 1,700 ft short), and the Performance page's TODA/LDA and the VR board read it: of the five base theaters' 499 runways that had one, 242 moved by more than 100 ft (Korea 22 of 98, Balkans 39 of 105, Israel 81 of 158, the Falklands 18 of 55, Hellas 82 of 83), and 60 more gained a length they had none of. A field with no rectangle that fits would keep that estimate, marked `lenEst` and shown "≈" (none in 4.38.1); a ship (no features) has neither |
| ‣ one taxi network per runway end | header type **1**, one per end |
| ‣ taxi points | `PHD_nnnnn.XML` / `PDX_nnnnn.XML`. Point types: 1 runway end, 2 taxi start, 3 taxiway, 8 runway edge, 9 runway crossing, 11 parking for a small aircraft, 12 parking with no size limit, 15 runway entry/crossing lane, 21 a point on the runway centreline where an exit lane meets it (not a hold short, which no point marks; `docs/PARKING.md`) |
| ‣ everything standing on the field | `FED_nnnnn.XML` — each record names a feature class (`FeatureCtIdx` → `ct` → `fcd`) and carries its offset and heading |
| ‣ the asphalt | the 3D models the FED records point at (`GraphicsNormal`) — `pavement.mjs`, below |
| ‣ control towers | FED records whose class BMS names a control tower (`CONTROL_TOWER` in `airfields.mjs`) — position and heading exact; the **shape** from the tower's own 3D model, else the box its `Parent.dat` states — `footprint.mjs`, below |
| ‣ arresting cables | FED records of class "Arrestor System 1/2/4/5" — exact positions, given to the runway each lies across (`assignCables`); no source says which kind of gear |

**Four things about that data decide the whole design.** Each was learned the hard way; do not re-derive them.

1. **The point list is a walk of a tree, not a chain.** A side taxiway is its own run whose first point carries
   `RootIdx` back to the point it leaves. Joining the list in order invents edges that cross the field — ten at
   Gunsan, up to 6,000 ft long. Join each run at its root.
2. **Ramp spot numbers are BMS Ground's: a count in storage order.** Ground's "park 04" (call 517) and
   `ATCBrain::GetParkingPtNbr`, read from the sim's own code (`Bin\x64\Falcon BMS.pdb` ships beside the exe),
   count every type 11/12 point of the network from its first point up to the spot, from 00 — the alert cell
   included. See `numberParking`; the app prints it two-digit (`AfSpot.label`). **After landing, Ground counts in
   the taxi-in network**: the reciprocal end's route, whose line-up is where you roll out (landing on Gunsan 36 →
   runway 18's). `taxiInRoute`/`routeShown` in `TaxiRouting.kt` pick it for every page that shows the way in.
   **−1 in `ParkingPointGroup` is not "ungrouped": it is the alert cell**, the red numbers on BMS's own parking
   charts, which Ground never assigns. `AfSpot.q`.
3. **BMS parks you on the half of the ramp nearest the runway in use**, and numbers the ramp separately for each
   end (Gunsan: 69 spots for 18, 77 for 36, only 12 in the same place). So the spot the jet is sitting on tells you
   which runway the field is working — `routeForPosition`.
4. **Parallel runways share a course**, so a route and a runway end must be matched by `RunwayNumber`, not by
   heading. Without it Osan calls both strips 09L, and 52 fields end up with two routes of the same name.

**How we know it is right.** The theaters ship their own parking charts, with a latitude and longitude per spot:

```bash
cd tools/extractor && node src/apcverify.mjs      # prints "every chart agrees, spot for spot"
```

It checks Araxos 36 (24 spots), Souda 11 (24), Tirana 17 (27) and Skopje 16 (28) against
`tools/extractor/charts/*.txt`, matching each printed spot to ours by position. Souda, Tirana and Skopje print
BMS's count exactly. Araxos 36's chart is a drawing numbered another way (breadth first by `ParkingPointGroup`,
−1 last) and differs from the count at six spots, 12-17, which `KNOWN_CHART_NUMBER` lists; any other difference
fails. The count itself was confirmed on Gunsan against the sim's walk (`--taxirender` prints it: landing on 36,
04 and 28). **If a BMS release changes the layout of any of those four fields, update the .txt tables from the new
charts before trusting a failure.**

Those charts also print a **size letter** per spot, and the same run checks it: S (an encircled number) is the
point's own type 11, L (a boxed number) is type 12, and Q (printed red) is `ParkingPointGroup` −1. All 103 spots
agree on the alert cell and 101 of 103 on the size; the two that do not are Araxos 4 and 5, which the data types
small and the chart boxes, and they are named in `KNOWN_SIZE_MISMATCH` rather than papered over.

Where a shipped chart and the field's own points disagree, the points win — Yenihesir's chart is drawn for a
layout the install no longer has.

### The asphalt, out of the 3D models (`bml.mjs`, `pavement.mjs`)

A field's pavement is **not** in its point data and is **not** photoreal terrain imagery: it is a model, placed
once in the FED list. Osan's is a single object called "RKSO Taxiways"; nearly every field names its own the same
way. It carries the aprons, the dispersals and the turnarounds joining the runway ends — none of which any taxi
route describes.

**The model format is decoded**, so the chart is drawn from BMS's own triangles rather than from a reconstruction:
a header, a mesh table, then one vertex array, with each mesh a plain triangle list. The full layout, the tools
for inspecting a model, and the five checks that say a reading is correct are in
**`tools/extractor/bml-format.md`** — read that before touching any of this.

The one check worth repeating here, because it is what makes the difference between a chart and a mess:
**the ground triangles have to tile.** A real surface covers each patch of ground once, so the sum of its triangle
areas is within a few per cent of the area of their union — Osan 0.99, Anshan 0.99, Cheongju 1.01. A model read
the wrong way makes triangles out of vertices that are not neighbours, and those overlap: Gunsan comes out at
1.62 and drawn it is a fan of wedges across the field. `pavement.mjs` throws away anything above 1.25, so a
field whose pavement cannot be trusted falls back to its taxi network instead of being given a wrong picture.
**1,485 of 1,720 fields** have pavement that passes; the rest keep the network drawn at real width.

**A model is known by its file, not its graphics number** (1.4.5, `pavement.mjs` `known`): a theater's own 3D folder may hold another model under a number Korea also uses. Up to 1.4.4 the cache took the first theater's, and many Balkans fields (and a few of Korea TvT's, Hellas's and Israel's) were paved with another field's taxiways, covering 1-34 % of their own taxi routes. The importer's port (`ExPavement`) keys it the same way, and the bundled sets now equal what an import of those theaters makes.

The triangles are rasterised on a 3 ft grid, their union traced with `outline.mjs` and simplified at 9 ft, and
what the app stores is a list of closed rings filled even-odd — a few kilobytes a field, exact edges, crisp at any
zoom. The taxiway centre line drawn over it is BMS's own ground network, which is also what the routing walks.

**`xz` ships with git for Windows** at `Program Files/Git/mingw64/bin/xz.exe`; only a shell started from git
has it on the PATH, so the reader looks there itself and **stops the run** if it cannot find it — an earlier
version failed silently and shipped 1,720 charts with no asphalt on them.

### Control towers and arresting cables (`footprint.mjs`, `airfields.mjs`)

**Control towers** are drawn as the shape they have from above. The FED record gives the position and heading
(exact); the outline comes from the tower's own model: `modelTriangles` in `bml.mjs` reads a building's model mesh
by mesh (its meshes change record size — 36, 40, 32 bytes — and may start a few bytes apart, so each is found where
its own record size lands on unit normals, all of the first 24, and the last must end where the file does), every
triangle standing off the ground is projected straight down, and the union is rasterised at 1 ft and traced. The
part reaching 60 % of the model's height (the shaft and the cab) is kept as well. A reading is believed only when its
extent agrees with the model's `Parent.dat` ("Dimensions = radius xmin xmax ymin ymax zmin zmax", x forward, y right,
z down); otherwise that box is drawn — the right size and heading, a rectangle. In the stock data 1,738 of the 2,278
towers placed across the theaters come from their model and 540 from the box (`airfieldrun.mjs` prints the split;
counted per theater, so a chart several theaters share counts in each).
Watchtowers, water and radio towers and "RKSS Old ATC Part n" (pieces of a terminal) are not control towers.

The names (`CONTROL_TOWER`): "Control Tower" and its numbered copies, "… Ctrl Tower", "… Cntrl Tower", "… ATC", and
(1.4.1) five Balkans/EF2000 names found by looking at every feature name with "tower", "twr", "atc", "ctrl" or
"control" in it across the theaters and at each candidate's model: "Aktion Control Twr", "Banja LukaCtrl Towe",
"Batajnica Cntl Twr1", "Cpdichino Ctrl Twr", "Sigonella Ctrl Twr". Listed by name: "LIBG x Control Twr" (a stair
piece), "LIBG m Control Twr" (a mast), "LIBG Fuel Cntl Twr" (a fuel farm's cab), "Amend Old Cntl Twr" (disused) and
"Control Center" (a flat operations building) are not towers.

**Which towers are the field's**: everything else on a chart is kept within 900 ft of a point of the taxi network, a
runway corner or the asphalt's outline (`NEAR_FIELD_FT`); a control tower is also kept within 1,500 ft of the **edge**
of a runway or of the asphalt (`TOWER_REACH_FT`, 1.4.1). A highway strip is one long rectangle with corners only at
its ends, so measured to corners its tower fell off the chart — Songwhan Highway Strip's stands 210 ft beside the
strip and 1,197 ft from its nearest corner (a pilot's report); Yonghung, Kilchu and Okpyongni likewise. The rule added
27 placements on 26 charts (all four highway strips, Larissa, Andravida, Agrinio, Aktion, Istrana, Kalamata,
Sigonella … and a second tower at As Salihiya/Wadi Abu Rish and a fourth at Seoul).

**A highway strip's tower frequency** is its `Stations+Ils.dat` line, as every field's (`airports.mjs`): the only
source BMS has (ATC files and RadioMap carry none). Checked against the file for all 399 airstrip and highway records
of the 19 theaters: ours matches it everywhere. Korea's 13 highway strips (BMS types them "Airstrip"; some are called
highway strips only in the station file's comments, which `airportKind` now reads too) all have a line **except
Songwhan Highway Strip (925)**, which has none in any Korea-family theater — the line commented "# Songwhan Highway
Strip" is CampId 947's, Sangwon Highwaystrip. Up to 1.4.0 that comment became 947's full name, so the app showed a
northern "Songwhan" with radios beside the real one without; a comment naming another field's objective is no longer
taken as a full name or ICAO source (`namesAnother`). Israel's Al Bir and H3 have theirs (UHF only and VHF only).
Whether the sim answers a tower call at a field with no line is NOT TESTED.

**Which runway end an ILS frequency serves** (`ilsEnds` in `airports.mjs`, 1.4.1). A station line gives four ILS
frequencies and no runway. The sim's own rule, read out of `Falcon BMS.exe` with its pdb: `ATCBrain::ATCBrain` takes
the field's number of runways from its objective class (OCD `DataRate`, held to 2) and files its type 1 point headers,
walked in PHD order, under their `RunwayNumber` — the first as that runway's header 0, a later one as header 1;
`TacanList::TuneILS` takes frequency slot s as runway s / 2's header s % 2; `NavigationSystem::SetIlsData` flies that
header's first point to its next (in 1,475 of BMS's 1,514 type 1 headers that course is the reciprocal of the header's
heading) with the localizer at the **other** header's first point, and names the runway from the other header
(`GetOppositeRunway`). `ATCBrain::FindBestLandingRunway` agrees: landing on runway q's header j asks for slot
2q + (1 − j). So slot 2q is the end of runway q's second header and slot 2q + 1 its first's — the PHD order swapped
within each RunwayNumber, as a pilot reported from Mission Commander's code (Cheongju's one ILS, slot 4, is 24L, not
06R). A runway past `DataRate` serves no slot (Ataturk's 18/36 loses 111.1 and 111.3, Punta Raisi's 02/20 its 110.55: the
sim never tunes them), nor does a runway with one header. Up to 1.4.0 the slots went in PHD order; Daegu, where that was
checked, is right either way (13R and 31L share 108.7).

**Which name an end carries** comes from the field's threshold signs, else the ATC file's QFU for that end. The ATC
entry is the one on the end's runway (`Database Runway "Number"`) whose axis lies along the end's heading
(`atcRunwayFor`); up to 1.4.0 it was the entry at the header's place in PHD order, which the ATC files do not keep, so
121 Balkans ends, 17 Falklands ends and Skopje and Tanagra in Hellas carried their runway's two names the wrong way
round (Aviano's 050° end was "23"), with the other end's ATC pattern and, from 1.4.1's ILS rule, the ILS figure
printed against the wrong number. The ground charts' `fixEndNames` had been repairing the names on the charts only;
`airfieldrun.mjs`'s "disagree with their airport record" list went from 306 fields to 38 (cables and taxi gaps).

**Two slips of single fields, corrected since 1.5.2** (the Kotlin importer does the same). *Corner order:* Sabiha Gokcen's
two rectangles in Hellas start along the side instead of at an end, and read as they stand were runways 152 ft long lying
across their own strips; `endPairs` turns the list by one corner when the strip would be wider than long and more than
2,000 ft wide (a carrier's deck rectangle stays as it is): 06L/24R is 9,803 x 152 ft, 06R/24L 11,614 x 201 ft. *Course 0:*
Korce's and Novo Mesto's taxi networks state 0 for both ends; `courseFor` takes the field's one rectangle's course where it
agrees with the end's name, else the ATC file's axis: 13/31 is 130/310, 05/23 is 052/232.

**Checked** by `node src/ilscheck.mjs` against every frequency-and-runway pair four theater documents print: the KTO
AIP's ILS table (1.2.3), the Hellas and Israel navaid lists (whose ILS 1-4 columns label every slot with its runway) and
the Balkans navaid list. 226 pairs agree (per theater set: KTO 56, Hellas and LHTO 24 each, Israel 24, Balkans and
EF2000 49 each); the 11 that do not are listed as the documents' own slips (`KNOWN_SLIPS`: the AIP's three at Sunan
and a Wonju frequency BMS does not have; Israel's Nevatim, Ramon and Ovda; the Balkans list's Forli, Miramare, Palese
and a Nis ILS BMS does not have). The 1.4.0 sets fail 164 pairs. A live check in the sim (tune the frequency, read the
course and the runway on the HSI) is NOT TESTED. Israel ITO v1.08.2 (December 2026) renamed its list
`BASIC NAVAIDS LIST v1.08.2.pdf` and prints it as pictures with no text layer, so Israel's 24 pairs are no longer
checked on an install of that version (the check says so and goes on; the figures above are v1.08's).

**Arresting cables** are BMS's "Arrestor System" objects (variants 1, 2, 4 and 5; "Arrestor Cable Sign" is the
marker beside one). Each is laid across a runway, its heading across the strip, and goes to the runway it lies
across — within the width plus 60 ft, from 1,500 ft short of one end to 1,500 ft past the other. The distance is
measured along the centre line from each end of the runway rectangle. Coverage: 1,061 cables on 312 fields' runways;
29 lie across no runway BMS models (a closed or unmodelled strip at Tel Nof, Hatzor, Ramat David, Larissa, Nea
Anchialos, Balikesir, Bandirma) and are left off, named in `airfieldrun.mjs`'s report. The distances agree with the
usual placement (most within 1,200-1,800 ft of each threshold). The theaters' AIPs (`Docs/03 KTO Charts/KTO_AIP.pdf`)
carry no arresting gear, and no BMS file says which kind of gear an object is, so the app says "cable".

### Looking at a chart

```bash
cd tools/extractor
node render-debug.mjs korea-kto "Osan AB" C:/temp/osan.png     # pavement, features, runways, centre line
BMSC_ONLY_FIELD="Osan AB" node render-debug.mjs ...            # one field in a second, rather than the theater
BMSC_PAVEMENT_LOG=C:/temp/pave.log node src/airfieldrun.mjs    # what every model was judged to be
```

`render-debug.mjs` prints which reading won and what it scored (`[joined 108] Osan AB: 128 roads …`). **Look at a
chart after any change to `pavement.mjs`.** A number cannot tell you the field looks like an airfield.

### What to check on a new BMS version

- [ ] `node src/airfieldrun.mjs` — rebuilds only the ground charts. Read its two summary lines: the count of
      charts, and the pavement line (how many models were taken, and how many were unreadable or had no vertex
      block). A jump in "unreadable" means the BML header changed.
- [ ] The towers and cables lines of `airfieldrun.mjs`'s summary: a fall in towers "drawn from their model" means
      the building models moved (`modelTriangles`); a rise in cables "on no runway" means the arrestor objects or the
      runway rectangles moved.
- [ ] `node src/apcverify.mjs` — the parking charts, spot for spot.
- [ ] `node render-debug.mjs` on Osan (dense mesh, marker-less model) and Mezze (sparse mesh, marked block).
      Those two between them exercise every path in the extractor.
- [ ] `node bml-rate.mjs korea-kto` — how many models still read. A fall here means the model format moved;
      `bml-why.mjs` says where the reader gives up and `bml-decode.mjs` dumps the bytes.
- [ ] `node bml-tile.mjs korea-kto "Osan AB"` — the tiling ratio must stay near 1.00.

---

## The rest of the app, in brief

| Feature | BMS source | Code | Check |
|---|---|---|---|
| Airfields, navaids, ILS, ATC, radio | `Data/Campaign/<th>/*.obd`, `Stations+Ils`, ATC tables, RadioMap | `airports.mjs`; one set per distinct content (`ap-*`, `rm-*`), **written for every theater**, add-ons included; an ILS frequency's runway end by the sim's own rule (`ilsEnds`, "Which runway end an ILS frequency serves" above) | `node src/geocheck.mjs` (median error under ~1 nm against OurAirports); `node src/plannercheck.mjs` (every set a theater names is shipped); `node src/ilscheck.mjs` (each ILS's runway against the KTO AIP and the Hellas, Israel and Balkans navaid lists) |
| Aircraft, weapons, loadouts | the objects DB, `catalog.mjs` inputs | `db.mjs`, `catalog.mjs` | counts in `index.json` |
| Reference pictures (Encyclopedia, Arsenal, Threats) | the theater's TacRef (`TacRefDB.xml` beside its terrain, else `Data/TerrData`'s): each entry's `PicName`, the file `<artdir>\Art\TacRData\<PicName>.tga`, else `Data\Art\TacRData`'s. An aircraft or store has the picture of the entry whose `ClassTable` is its own class-table row, and nothing else (no family or sibling picture). A theater that borrows another's TacRef (Hellas, LHTO, Hellas WCP, EF2000 BTO, the Korea 2012 six, LKTO, OFMKTO, TvT, KTO 80s) keeps a link only when that row is the same object in the TacRef's own `Objects` (same name), or the object's name is the entry's word for word, or for a store the same designation. A theater's own art that differs from the base theater's under the same name ships as `<name>__<add-on folder>`; a flat-colour placeholder is no picture. A `.tga` is read bottom row first whatever its header's origin bit says, as BMS shows it (`decodeTga`: the 36 of 2,728 pictures that set the bit, all Add-On Israel's 16-bit ones — the IDF A-4s, Kfir, Lavi, the Arab air arms' MiGs — were drawn upside down up to 1.4.2). BMS's own slips, reviewed by eye, are listed in `reference.mjs` (an entry's `PicName` of another type, a row linked to another type's entry, a type's photo showing another air arm), keyed by name and picture so each lapses when BMS changes it. An aircraft still without a picture may take one of the same type family whose markings were identified as its own nation's (`NATION_PICTURES`, matched on the air arm its name names, `NATION_WORDS`; never across nations); three borrowed store links that differ only in name are explicit (`SAME_STORE` in `catalog.mjs`). The threat guide names its entry in `tools/curated/threat_pictures.json` (reviewed: same type and variant, no other nation's markings), shipped as each threat's `tacref` | `reference.mjs`, `catalog.mjs` (`tacrefFor`), `images.mjs`; `node src/referencerun.mjs` rebuilds only these | the run's counts (aircraft, weapons and entries pictured); `img/tacref` names nothing stale; on a new BMS, look at every picture two aircraft share and at every name `withThreatPictures` warns about |
| Theater maps, tiles | `NewTerrain/HeightMaps/HeightMap.raw` (int16 feet, row 0 = north), `NewTerrain/Photoreal/GlobalColorMap.dds` | `maps.mjs`, `heightmap.mjs` | `--maprender <theater> <folder>`; `MAX_Z` must match `MapBase.kt`. Water is **flat areas**, not "height ≤ 0" — land lies below sea level in several theaters. Every pixel samples the terrain where BMS lays it (`heightmap.mjs` `sampleOf`/`textureOf`: metres of 3.28084 ft from the south-west sample's centre, while the map's square counts 3.27998 — the PC's `MapTiles.TerrainFrame`), with the airbases' levelling (`tld.mjs`), so the bundled z4 meets the PC's z5 within a fraction of a pixel (up to 1.3.9 two z4 pixels off at the north-east); compare a bundled z4 tile with `--maptiles <BMS folder> <scratch folder> <id> relief 5` |
| Topographic style (bundled overview, z2, z3) and every style's levels past the bundled ones (z5-z12, topographic z4-z12; 1.4.0) | the same `HeightMap.raw` (32,768² samples, 31.25 m) with BMS's terrain levelling under the airbases laid over it (`TerrainRelatedData/TLD_*.TPB` of the terrain's own theater, as for the field elevation above); for satellite BMS's own photoreal textures: `Photoreal/GlobalColorMap.dds`, `4K/<n>.dds` (64 km cells, 4,096 px DXT1), `16K/<n>.dds` (32 km cells, 8,192 px), `Hires/Day/R<row>_C<col>.dds` (1 km cells, 2,048 px, round the airbases) — `<n>`, `<row>`, `<col>` counted from 1 from the north-west; a missing cell is open sea; the theater's size from `NewTerrain/Theater.txt` | the PC's `MapTiles.kt` at run time (`GET /api/maptile`), and `--maptiles <BMS folder> app/src/main/assets` for the bundled topographic levels | `--maprender <theater> <folder> [xFt,yFt] --bms=<BMS folder>`: the deep views must continue the bundled ones (same ramps and shading as `maps.mjs`'s top level), and the satellite's Hires cells must sit under the airfield diagrams (Osan's runways are `R670_C470`); `--satalign out.txt <BMS folder>` measures it (the terrain is laid in metres of 3.28084 ft from the south-west sample's centre, `MapTiles.Terrain.scale`; each theater's fitted shift must stay within a few tens of feet, 2-25 ft in 4.38.1). On a BMS update with new terrain, re-run `--maptiles` and look at the pictures; a theater whose photoreal grid is not 64 km / 32 km / 1 km cells would need `satellite()` changed. The Falklands (2,048 km, 62.5 m height samples) keeps that grid — 32 × 32 4K cells (names 4-1,007 of 1-1,024; `511.dds` is 4,098 px), 64 × 64 16K, 2,048 × 2,048 Hires whose 16 files are all named `xR…` (switched off, as the theater's own `Hires Swap Files` readme explains) — but its `GlobalColorMap.dds` is 16,384 px DXT1 in **one** mip level (the others: 8,192 px, 14 levels; Balkans, Hellas and Israel BC7, which the PC does not read), so it is read at a stride (the auto levels: 16 / 1.442, the extractor's own); its halo of flat blue round the islands is in that file. Every theater's 4K/16K cells paint the sea BMS draws water over with exact flat navy (4K blocks: Korea 4 %, Israel 9 %, the Falklands 15 %); only in the Falklands is the GlobalColorMap under them another colour (42 a channel apart against Korea's 15), so only there do the fills show it (`FILL_THROUGH`). Mount Pleasant's runways are painted out of the current 4K (791/792, Jan 2026) and 16K (3118/3119) cells; `4K/4K_Original/791.dds` (2021) has them, under the diagram. `--satcheck out.txt <BMS folder>` with `-Xmx512m` draws every terrain's tiles in the program's own heap |
| The ground under a point (attack pages' ELEV, the DataCard's Target Selection, the Map page's readout, Open bank; 1.4.0) | the same `HeightMap.raw` where BMS lays it (`MapTiles.TerrainFrame`, shared with the tiles), bilinear between the four samples round the point, then the terrain levelling (`TLD_*.TPB`) | — (the PC at run time: `TerrainHeights`, `/api/campaign/ground`) | `--elevframe out.txt <a BMS folder> [recording] [theater]`: against the deepest map level on every terrain (median under 1 ft) and a Tacview recording's ground units (BMS's own ground: their altitude less 0.21 m is the bilinear height to 0.01 m for most; WDP's cell missed by a median 40 ft); `--tldcheck` for the levelled fields |
| Borders, provinces, towns | Natural Earth 10m GeoJSON in `cache/ne`, projected with `NewTerrain/Theater.txt` (its false origin taken from the terrain's centre where the string puts that elsewhere, `centred`), or with the fitted grid of `tools/curated/georef.json` for a terrain laid on another georeference (Mideast: sinusoidal, 34 airports to a median 0.9 km); towns are BMS's own objectives | `geo.mjs`, `projection.mjs` | coordinates must be **integers**; one float fails the whole file |
| Instrument charts | `Docs/` PDFs (the theaters' own plates — PNG, and since 4.38.2 their `_AGC`/`_APC`/`_LOC.pdf` twins — only mark a folder as an airport and are not shipped) | `charts.mjs` (needs `cache/pdfbox-app.jar`) | page count and orientation, `PageDirs.java`; after a BMS update `git status app/src/main/assets/charts` shows which charts the update changed |
| Reference photographs (in place of or beside BMS's pictures) | **not BMS** — Wikimedia Commons files, each chosen by hand in `tools/curated/photos.json` (`pic:<BMS picture>` stands in for that picture everywhere; `aircraft:`/`weapon:`/`enc:<key>` and `threat:<id>` give one entry its own). Rule: the exact type and variant the entry names, and for an air arm's aircraft that air arm's markings (the nation of the BMS picture it replaces); checked by the file's title, description and categories and by eye; no look-alike, no watermark, no collage; replaced only where clearly better. Licences: public domain (U.S. government works included), CC0, CC BY, CC BY-SA, read from the file's `extmetadata` at every fetch; anything else is refused | `photos.mjs` (fetch, licence check, 320:151 crop, ≤ 800 px WebP q80 → `img/tacref/ph-*.webp`; credits → `tools/curated/photo_credits.json` and `data/credits/photos.json`), `applyPhotos` in `referencerun.mjs`/`main.mjs` | `node src/photos.mjs` prints each file's licence, author and size and refuses any other licence; on a new BMS, a `pic:` whose BMS picture changed (another subject or nation) must be looked at again; `applyPhotos` warns about a target no entry has |
| Target pictures (Briefing's Target pictures card, the Threats pages, the Add list) | **read by the PC at run time, nothing extracted or shipped**: the theater's class tables (`Falcon4_CT.xml` `GraphicsNormal`, `Falcon4_VCD.xml` name, radar and the weapons it shows on its slots — `WpnOrHpIdx_n` with bit n of `VisibleFlags` — `Falcon4_WCD.xml`, `Falcon4_FCD.xml`, `Falcon4_UCD.xml` for a battalion's vehicles and its `RadarVehicle` slot, `ObjectiveRelatedData/OCD_n/FED_n.XML` for an objective's buildings) and the model `Models/<GraphicsNormal>/Model_0.bml` under the theater's 3-D data folder, its object folder, then `Data/TerrData/Objects`. The `.bml` layout (a node tree: primitives, DOFs, switches, slots) was read out of `Falcon BMS.exe` with its pdb; `tools/extractor/bml-format.md` has it. Drawn at rest as the sim draws it: each DOF at value 0, each switch at the bit of its lowest ordinary branch (inverted switches show the rest), the slots' weapons hung on | `BmlModel.kt`, `Lzma.kt`, `TargetModels.kt`, `TargetRender.kt`, `TargetPictures.kt`; app `TargetPicturesCard.kt` | `--targetrender <a BMS folder> <out folder>` (read only): every theater's vehicles and buildings read (97.7-100 % per theater in 4.38.1, every vehicle category 100 %), the known systems in both views and looks, a briefing's battalion and its time, the threat guide's entries found (88 of 92 ground and naval), the cache. On a new BMS: run it and look at the pictures — a model whose parts float or lie on their side means a new node type or DOF rule (`RTModel::draw`) |
| Threats, HOTAS, checklists | the PDF manuals, by hand (a threat's picture: `threat_pictures.json`, above) | `tools/curated/*.json` | diff the `pdftotext` dump between versions |
| A threat's ECM programs (its Threats page) | which radars: `tools/curated/threat_radars.json` (an air-defence threat → `Falcon4_RCD.xml` names; a system's are its battalion's in `Falcon4_UCD.xml`, each element's vehicle CT → VCD `RadarIdx`, escorts left out; none for MANPADS, optical guns and systems BMS gives no radar). Each radar's band per mode: `Data\Sim\Radar\<name>.dat`, the file being line `RadarDatIdx` of `RadTypes.lst` after its count (the `.dat`'s own `Indx` is wrong for Tombstone), `Bandsearch1-3`, `Bandacuire`, `Bandguide`. Program per band: TO 1F-16CMAM-34-1-1 BMS 2.7.4.1.1 (ALQ-131/184: 1 A-C, 2 D-E, 3 F-G, 4 H-I, 5 J-K; L and M none), the same table as the Threat Guide's RWR coverage page | `tools/extractor/src/ecm.mjs` (`node src/ecm.mjs` rewrites only the threats' `ecm`; main.mjs and referencerun.mjs call it) | the run warns for a radar name BMS no longer has and an air-defence threat missing from the mapping; the bands agree with the Threat Guide's printed "Band (System)" (Fan Song G, Spoon Rest A, Straight Flush G/H/I, MPQ-46 D/I/J …) |
| Live flight data | `Tools/SharedMem/FlightData.h` | `SharedMemory.kt` | `--selftest`; BMS appends fields at the **end** of each struct |
| Briefing, DTC | `briefing.txt` (CRLF), the DTC files. BMS writes `[STPT]`, `[Radio]`, `[COMMS]` Comm1/2, `[EWS]`, `[MFD]`, `[IFF]`, `[HARM]`, `[LINK16]`; WDP and the Planner add `[NAV OFFSETS]`, `[COMMS]` TACAN/ILS, `[Laser]`, `[ICP]` and the EWS program comments. A PPT is `x, y, z, range in feet, code`, the code being the key of the theater's `Ppt.ini`; a range under 100 ft is a marker (AWACS and tanker are 0.1 ft) | `BmsFiles.kt` (`BriefingParser`, `DtcParser`, `PptTable`) | `--selftest`; `--plantest parse <a copy of a BMS folder> [api] out.txt` |
| Text strings | StringData, with a running BMS | `SharedMemory.kt` | `--dumpstrings out.txt` |
| MFD button legends | the `FalconSharedOsbMemoryArea` area (`OSBData` in `FlightData.h`): 20 legends a side, two lines of 7 characters, plus which one is boxed | `SharedMemory.kt` (`Osb`, `readOsb`), `MfdPanel` | `--osbtest out.txt` with BMS in 3D: the legends printed must be the legends on the glass, which is what checks that the ring runs clockwise from the top left |
| The cockpit **displays** — HUD, PFL, DED, RWR, both MFDs, HMS | BMS's render-to-texture export: the `FalconTexturesSharedMemoryArea` mapping, with `RTT_size` and `RTT_area[7][4]` in FlightData2 saying where each display sits in it. The area is a DDS file in memory: "DDS ", a 124-byte header (height, width, row pitch, 32-bit BGRA), the pixels from byte 128 — read out of `Falcon BMS.exe`'s own code, which creates it at `RowPitch * height + 128` bytes. Needs `g_bExportRTTTextures 1` in the BMS config (the Launcher's Export RTT Textures). The same door `Tools/RTTRemote` goes through | `RttTextures.kt` (`shapeOf`), `RttView.kt` | `--rttselftest` proves the reader against textures it publishes itself in BMS's layout (every pixel, at 1024 x 500 to 2048 x 2048 with padded pitches, and the JPEG a phone gets); `--rtttest` dumps what real BMS is publishing, header included. If a BMS update changes the header, `--rtttest`'s "header:" line shows it |
| Weather | `Data/<theater>/Campaign/*.fmap` — a 59x59 grid, 28 four-byte arrays (30 in version 8), field-major. Also the briefing's own weather block. The theaters are the theater definitions' (every `campaigndir`), so the Korea 2012 six and LKTO's `Campaign+` are found, and Hellas, Hellas WCP and LHTO, which ship no ready-made map, get another version 5 map's grid or the built-in 59 x 59. **A save's weather** is its own `<save>.twx` (version 8 in 4.38: model, current type from 0, the four types' tables) and, under Map Model, `<save>.fmap` or the update map at the save's clock — read by the Planner's card and Planner mode's Populate | `Fmap.kt`, `WeatherStore.kt` (`places`, through `Theaters`); briefing in `BmsFiles.kt`; `Twx.kt`, `PcFileRoutes.weather`, `SaveWeather.kt` | `--wxtest <a copy of a Data folder>`, which checks on the bytes that everything written can be undone; `--wdpfilestest` and `--missiontest` read a save's `.twx`. Format, the unidentified arrays and who reads the weather when: `docs/WEATHER.md` |
| AWACS picture, air defences | Tacview real-time telemetry, port 42674 | `TacviewClient.kt` | `--sidetest <recording> <callsign> <secs> out.txt` |
| Who is allied with whom | the campaign save's `.tea` part, from the same save as the planned tracks | `TeamRelations.kt` | `--teamtest`, `--teamfile out.txt <save>…` |
| Planned tanker/AWACS tracks | the newest `.cam`/`.tac` in the current theater's own `campaigndir` (per-part LZSS), its class table through the `objectdir` and its names from the theater's `Strings.txt` — all through `Theaters` | `MissionArchive.kt`, `PlannedRoutes.kt` (`sourceFor`) | `--trackstest`, `--supporttest`, `--basetest`, `--anytype`, `--camsource out.txt <a copy> [callsign]` |
| Radio call text | **nowhere.** BMS assembles calls from `Data/Sounds/CommFile.xml` fragments and draws the subtitles itself; shared memory, the Tacview stream and the logs have nothing | — | the mission log derives events instead |
| Carrier flight decks | **the ship's own BMS 3D model** (`Falcon4_VCD.xml` → `Falcon4_CT.xml` `GraphicsNormal` → `Objects/Models/<gfx>/Model_0.bml`): outline, sponsons and galleries, islands, ski jump, and the paint the model carries (landing-area lines, foul lines, catapult tracks, deflectors, lifts). The objective's deck points are in the model's frame, so nothing is fitted. What the model does not hold — wires on the Nimitz, flush lifts, catapult lengths on the older ships — is placed from a published figure (NAVAIR, Wikipedia, GlobalSecurity, Naval Technology, Navypedia, Navy Lookout) or marked estimated; each deck's `_src` in `carriers.json` says which | `tools/curated/carriers.json` (`decks`, `classes`), `ships.mjs` | `--deckrender <folder>`: every deck drawn; BMS's ramp spots counted on each outline (all on deck but HMS Ocean's, whose objective carries a Tarawa's data); the jet put back on the deck from a ship at other headings. On a new BMS: check each carrier's `GraphicsNormal` still names the same model, and look at the pictures |
| Config options (the Config page) | `User/Config/Falcon BMS.cfg`, the stock file BMS ships with every option at its default and most lines carrying BMS's own comment | `cfgcatalog.mjs` + `tools/curated/cfgnotes.json` | `node src/cfgcatalog.mjs` prints the count, the groups, and any option left without a description |
| The Planner (Weapon Delivery Planner) pages and child windows | **not BMS** — WDP's own designer code (decompiled) and its forms' pictures | `wdplayout.mjs`, `wdpimages.mjs` → `assets/data/wdp/` | `--wdprender <folder>` draws every page; `--wdpclicktest` presses every control |
| The Planner's latitude/longitude (BMS's own) | three figures of the terrain BMS flies the theater on: `NewTerrain/Theater.txt`'s size and centre latitude/longitude and the byte size of `NewTerrain/Heightmaps/HeightMap.raw` (its sample count), as `projection` in `index.json` (`heightmapBytes` beside the centre); WDP's grid over them (feet ÷ 3.28084, the centre's forward projection less half the theater, one heightmap sample north) is the latitude and longitude BMS writes into its ACMI recordings and prints in its AIPs. What WDP itself reads (its own terrain lookup, which finds none for Korea TvT) is `wdpTerrain`, kept for the comparison | `projection.mjs`, `wdpterrain.mjs`, `WdpCoords.kt` (`coordData`, `bmsGrid`), `PopupCoords.kt` | `--acmicoords <recording> out.txt` against BMS's own ACMI (every position within 2 m on the theaters of its terrain; 20 recordings of Korea, Hellas and Israel pass); `--wdppagetest coords <reference>` carries ACMI and AIP samples and checks WDP's own conversion (`tools/wdpref`, harness page `Coords`); `plannercheck.mjs` demands `heightmapBytes` on every 1,024 km theater. The Falklands (2,048 km) keep the projection string until a recording of theirs is checked |
| A theater's projection string | `NewTerrain/Theater.txt`'s `Projection string` (`+proj=tmerc +lon_0 +k +x_0 +y_0`, WGS84) — the one the maps, towns and ground charts are drawn with, **not** the latitude and longitude BMS gives (140-220 m from it on average, up to 290 m: D26 in `WDP-PORT.md`) — as `projection` in `index.json`, with 3.27998 ft per metre (theater x = north). Korea TvT names no `terraindir` and flies `Terrdata/korea`, as BMS does | `projection.mjs` (`theaterProjection`), `TheaterProjection` in `Models.kt` | `plannercheck.mjs` projects each theater's own centre (`Center latitude/longitude`) and demands the middle of the square: 4 to 22 ft off on the 19 theaters of 4.38.1, which is the file rounding its false northing to 10 m |
| PPT types (the DTC's pre-planned threat list and default radii) | each theater's `Campaign/Ppt.ini` (in the definition's `campaigndir`; the Korea 2012 pack has one per campaign): `<code> <radius ft> <name>`, e.g. `SA2 164055.12 SA-2`, `AWC 0.1 AWACS`. Rows kept in file order, repeats and `---` separators included. The PC reads the same file at run time to name a cartridge's PPTs on every device (the theater BMS is on, else `Data/Campaign`) | `theaters.mjs` (`readPptTable`) → `data/ppt/pp-*.json`, `pptSet` in `index.json`, `Repo.pptTable`; at run time `CartridgeStore.pptIni`, `Bridge.withPptNames` | `plannercheck.mjs` (every theater has one, not empty); 8 distinct tables across the 19 theaters in 4.38.1 (Korea TvT ships Balkans' file word for word) |
| The Planner's readiness, per theater | what the rows above produce | `main.mjs` writes `planner: {ok, missing[]}` per theater and `bmsBuild` (the version resource of `Bin/x64/Falcon BMS.exe`) | `node src/plannercheck.mjs` — **a new theater needs no code change**: re-run the extractor and this must pass. It caught the 1.3.7 extractor shipping only the primary theaters' airport sets (8 of 19 theaters named files that were not there) |
| BMS's cartridge defaults (the Planner's Default buttons) | `User/Config/*_Def.ini` (EWS, HARM, IFF, MFD in 4.38.1), read **by the PC at run time**, not extracted: they belong to the pilot's install | `BmsDefaultsFiles.kt`, `GET /api/cfg/defaults` (read only), `BmsDefaults` in `Models.kt` | `--api /api/cfg/defaults` with `BmsDirOverride` pointed at a **copy** holding `User/Config` |

### The Planner's mission, read on the PC at run time

None of this is extracted: it is the pilot's own install and saves, read by the PC program when a device asks.

| What | Where it comes from | Code | Check |
|---|---|---|---|
| **Theaters** — which exist, and where each keeps its campaign, objects, 3D data and cockpit textures | `Data/TerrData/TheaterDefinition/theater.lst` and each `.tdf` (`name`, `campaigndir`, `objectdir`, `3ddatadir`); the current one is the registry's `curTheater`. Names carry trailing spaces, paths differ in case, and several theaters point at another's folders (Korea 2012's campaigns sit two levels down; LKTO has `Campaign` and `Campaign+`) | `Theaters.kt` | `--theatertest out.txt <a copy of a BMS folder>` |
| **Campaign, TE and training saves** (Open mission…) | the `.cam`/`.tac`/`.trn` files directly in each theater's `campaigndir`: the directory at the end, per-part LZSS; `.cmp` (clock, teams, bullseye, `SaveFile` = the name BMS saved it under, 40 bytes at 2030 unpacked), `.uni` (every unit, version 107-110 in 4.38.1), `.obj` (a start's objectives), `.tea`, `.plt`, `.ver`. Record layouts from WDP's `BMSUtils.dll` | `CampaignArchive.kt`, `CampaignFiles.kt`, `CampaignRoutes.kt` | `--camtest out.txt <a copy> [--any-install]`: every unit and objective part walks to its last byte with the header's count, the links hold, 99.5 % of waypoint targets resolve; on the development install 19 theaters, 517 files, 169 starts, 5,562 flights |
| **Names in a save** | the theater's `Strings.txt` (300 + mission, 350 + waypoint action, 400 + task, 2000 + callsign; the id may be followed by a space rather than a tab: "341 RELOCATE"), the class table (`Falcon4_CT.xml` in the `objectdir`, else `Data/TerrData/Objects`), UCD → VCD for aircraft, WCD for weapons | `Theaters.kt` (`strings`, `classFile`), `CampaignArchive.kt` | `--camdump <save> out.txt [BMS folder] [callsign]` |
| **A save's flight as a briefing** (situation, Station/Target Area, ROE, emergency procedures, intel) | the logic of BMS's own briefing scripts, `Data/Campaign/*.b` (Header.b, Situate.b, RoE.b, Emerganc.b, End.b), ported — they are not read at run time — with every word from the theater's `Strings.txt`; the data from the save's `.tea` (from version 102: stances +22, name +453, motto +473, ground action +673, defensive/offensive air action +692/+720), primary objectives (`.pol`), units and the start's objectives. Distances as BMS makes them: between whole grid cells, km / 1.852, cut to whole miles; the alternate is measured from its landing waypoint's cell. Intel is WDP's own lists (every hostile unit in the save), not BMS's threat analysis, which BMS picks along the route when it prints | `CampaignBriefing.kt` | `--camtest` item 10 compares every text with the printed briefing of the same flight (Korea Auto Save, Cyborg6); `--camdump … --card` shows the Planner's Briefing page for a flight with no printed briefing |
| **The route before 3D** | the mission file BMS writes beside the save it flies, `<campaigndir>/<SaveFile>.ini` (`SaveFile` from the header, not the file's `[MISSION] title`), believed only when its rows match the printed briefing (a Nav point prints its waypoint's route action, from the save) and its points equal the briefed flight's cells + ½ to 2 ft; else the printed flight's waypoints in the save itself, when the save provably holds it. One `<name>.ini` serves every save kind of that name, and BMS rewrites it under whatever save is loaded | `MissionDtcFile.kt` | `--plantest route <a copy> out.txt` |
| **The mission's threats on every map** | the printed briefing's Threat Analysis rows ("SA-19 (2K22) missile launchers 2 nm west of Buk-myeon"), placed in the save BMS flies: the battalion BMS words exactly so (nearest city or town, whole cells, as `CampaignBriefing.Places` words it), else the nearest unit of that system within 5 nm of the described point, else the point; without a printed briefing of the flight, the save's sites spotted by the team that controls the flight's whose ring reaches within 3 nm of the route. Rings: the theater's `Ppt.ini`, else the threat reference. An unspotted enemy site never leaves the PC; the Tacview feed's SAMs pass only at a known site | `MissionPicture.kt`, `BriefedThreats.kt`, `MissionGrounds.kt`, `KnownSams.kt` | `--missiontest` part 10, `--mappicturerender <a copy> <out>` |
| **A TE's own mission file** (written by Save to DTC with a TE open: the pilot's own, or one BMS ships, as in WDP) | `<campaigndir>/<TE name>.ini`, the `[STPT]` keys; some TEs have none (then none is made). A file renamed in Explorer keeps its old `SaveFile`, and is not written | `CartridgeStore.kt` (`saveTe`, `CampaignStarts`) | `--tesavetest <a copy of a Data/Campaign> out.txt` |
| **The cockpit kneeboard pages** (Upd Kneeboard) | every folder the theater's pilot models read (`Theaters.kneeboardDirs`, 1.5.3): the model is each cockpit's `cockpitlegsmodel` (`3dCkpit.dat` under the `cockpitdir`); `4387` (newer F-16s) and `4394` (F-15C) name the files by path in `Materials.mtl`, `2015`, `1913` and `4258` by number (`<3ddatadir>/KoreaObj`, else the base theater's); `2405` (most F/A-18s) has no kneeboard. Two folders in Israel, OFM KTO and the Korea 2012 theaters, one elsewhere. The files: `7982.dds`-`7997.dds` (and a `KoreaObj_HiRes` twin where there is one), the left half page n of the left knee, the right half the right knee's. Their layout depends on who wrote them last (BMS ships DXT5 with 12 levels on KTO, DXT1 with 12 on Balkans, one level on Hellas; other tools leave DXT1 without mips, html_brief 32-bit BGRA). BMS's shipped copies, for **Put BMS's page back**: KTO `Docs/07 Kneeboard Templates/F-16/DDS_Backup`, `Add-On Hellas/Docs/03 3d Kneeboard Backup`, `Add-On Balkans/Docs/04 3d Kneeboards Backup/01 F-16`. The briefing pages made at PRINT use the same folder and rules (`PageMaker.kt`; what they say is the printed briefing's, the cartridge's and the fuel plan's) | `KneeboardPrint.kt`, `Dds.kt` | `--ddstest out.txt [<fixture>]` (the codec: every layout read and written), `--kbprinttest <a copy> out.txt` (section 1: the shipped copies found), `--theatertest out.txt <a BMS folder>` (read only: every cockpit of every theater, its pilot model's page files read out of the model itself and all of them among those written) |

### The config catalogue on a new BMS version

The list is **read out of BMS's own file**, not written by hand, so a new version is a re-run rather than an
editing job: `node src/cfgcatalog.mjs` (or the whole extractor) rebuilds `data/cfg/options.json` with whatever
options that version has, at that version's defaults, described in that version's own words.

What is written by hand in `tools/curated/cfgnotes.json` is only what BMS does not say:

- `groups` — a regex per group, matched against the option name, first hit wins. An unmatched option lands in
  "Other", which is the signal that a group is missing.
- `options` — a description for the ~50 lines BMS leaves uncommented, and a `kind` or `group` override.
- `choices` — the named values for options that take one of a set (`0 = off, 1 = …`).
- `extra` — options BMS **reads but does not list** in the stock file. Those are the only ones a new version can
  silently drop; the rest look after themselves.

After a re-run, check the printed line "no description yet: …" is absent — that is the list of options this
version added — and that the group counts have not collapsed into "Other".

---

### The Planner's mission on a new BMS version

- [ ] `--theatertest out.txt <a copy>` — a new theater, or a moved campaign folder, shows here first.
- [ ] `--camsource out.txt <a copy>` — per theater, the save, class table and names the planned tracks now use.
- [ ] `--camtest out.txt <a copy> --any-install` — every [2]-[8] line must still pass. A new save format shows as a
      walk that goes inexact (the `.ver` part says which version; 107-110 in 4.38.1): compare with WDP's newest
      `BMSUtils.dll` and add the version branch in `CampaignArchive` (`core`/`flight`/`pkg`/`squadron`/`waypoint`/
      `walkObjectives`). Print a briefing and save the campaign on the same flight first, so item 10 compares the
      save's texts with a fresh printed briefing; if a text moved, re-read the `.b` scripts and the `Strings.txt` ids above.
- [ ] `--plantest route <a copy> out.txt` — `Auto Save.ini` still equals the briefed flight's cells + ½, and the
      header's `SaveFile` still names it.
- [ ] `--ddstest` on a copy holding the new pages (a new texture layout shows as an unreadable or unwritable line),
      and `--kbprinttest` section 1 (the shipped copies' folders still found).

## A theater imported on the PC (1.4.5)

A theater the app does not ship (a new community theater, an add-on released after the app) is built **on the pilot's
PC, from their own install**, by the **Import** button on the Setup page's **Theaters** card (any device; the PC does the work). The importer is the
extractor ported to Kotlin (`desktop/.../importer/ex/`), so an imported theater gets the same data a bundled one does,
made by the same rules; nothing of the extractor runs (no Node), and nothing is read from the internet.

| Part | Read from | Ported from | Proven by |
|---|---|---|---|
| Theater, airports, navaids, ILS, radios, PPT types, the index entry | the theater definition, campaign folder, object folder, terrain's `Theater.txt` (as the rows above) | `theaters.mjs`, `airports.mjs`, `db.mjs`, `projection.mjs`, `elevation.mjs`, `tld.mjs`, `main.mjs`'s entry (`ExTheaters`, `ExAirports`, `ExDb`, `ExProjection`, `ExIndex`) | `--importparity <BMS> <out>`: every theater's files byte for byte against the extractor's own output (`paritydump.mjs`, `paritycompare.mjs`) |
| Ground charts (`af-*`, `ai-*`) | the objectives' OCD/FED/PHD/PDX, the 3D models, `carriers.json` (shipped inside the program) | `airfields.mjs`, `pavement.mjs`, `outline.mjs`, `footprint.mjs`, `ships.mjs`, `bml.mjs` (`ExAirfields*`, `ExPavement`, `ExOutline`, `ExFootprint`, `ExShips`, `ExBml`) | `--importparity-airfields <BMS> <out>`: all 20 theaters equal to the extractor and to the bundled files (`paritydump-airfields.mjs`, `paritycompare-airfields.mjs --bundled`) |
| Map pictures (five styles, z2-z4; Topographic z2-z3), on a terrain no bundled theater flies | the terrain's height map, levelling and photoreal textures | the PC's own `MapTiles` (`importLevels`), whose top levels already join the bundled ones | the Falklands drawn as if unknown (`BMSC_IMPORT_OWN_TERRAIN=1`): overview and z4 tiles as the bundled ones; 79 s, 289 MB of 512. The 4K cells' sea is drawn as BMS draws it (no fill-through: the share of painted fill does not tell, `--fillmeasure`) |
| Borders, provinces, countries, regions, towns (`data/geo/x-<id>.json`) | Natural Earth 10m, packed into the program (`importer/ne10m.bin.gz`, `nepack.mjs`: lines as Natural Earth's points, polygons simplified at 0.003°, 1e-5° steps); towns are the theater's own objectives | `geo.mjs` (`ExGeo`, `ExGeoPack`) | `--importparity-geo <BMS> <out>`: the six terrains against the bundled files within the pack's tolerance (lines within feet, labels within a label cell) |
| How the theater lies on the globe (`georef`: verified / fitted / unverified) | the theater's airfields against OurAirports' airports, packed into the program (`importer/airports.csv.gz`, `airportpack.mjs`: position, type, codes, names); matched by ICAO, else by name within 150 km (Hellas, Israel and MidEast carry no ICAO codes) | new (`ExGeoref`) | `--importparity-geo`: Korea, Balkans, Hellas, Israel, Falklands **verified** (median 0.3-0.6 km over 30-98 fields); MidEast **fitted** (sinusoidal, 0.58 km on held-out fields, within ~1,000 ft of `georef.json`'s); no matches → **unverified**, towns only |
| Reference catalogue (aircraft, weapons, encyclopedia) and TacRef pictures | the theater's class tables, TacRef and `Art\TacRData` | `catalog.mjs`, `reference.mjs`, `images.mjs` (`ExCatalog*`, `ExReference*`, `ExImages*`) | `--importparity-catalog <BMS> <out>`: each bundled theater's rows built alone and merged back (`ImportedData`) equal the bundled lists |

What an import never has: instrument charts (the PDFs of `Docs`), reference photographs and the curated tables
(threats, HOTAS, checklists, carriers' decks beyond `carriers.json`) — those are the developer's, by hand.

**The log** (`import-log.txt` in the import, and **Save log…** writes a zip of it with the small input files it read —
the definition, `theater.lst`, `Theater.txt`, the campaign tables) says, stage by stage, what was read, what was
missing and every decision with its figures (each matched airfield and its distance, the georef fit, the GlobalColorMap
and the share of fill in its cells). It is what to ask a pilot for when a theater imports poorly: the inputs in it
reproduce most stages without their install.

The data never touches the BMS folder: an import is built in `%LOCALAPPDATA%\BMS Companion\Theaters\<install>\.staging-<id>`
and swapped in whole (the old one kept until the new one is in place). A bundled theater always wins over an import of
the same id, and so does a bundled file of the same name.

## Rules that hold everywhere

- **Verify against something BMS itself produces**, not against a number that looks plausible: the shipped parking
  charts, the ground AI's own network, the known airfield positions, the struct sizes. Every hard bug in this
  repo's history was caught by one of those and would not have been caught by inspection.
- **A silent failure is worse than a loud one.** Anything that can produce empty output — a missing tool, a format
  that changed — must stop the run or print a count, never quietly ship a diagram with nothing on it.
- **Look at the output.** Renderers are checked in (`render-debug.mjs`, `--maprender`) for exactly this reason.
