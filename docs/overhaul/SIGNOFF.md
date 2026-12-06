# BMS Companion overhaul: sign-off review

Written 2026-12-06 against branch `overhaul`, HEAD `ce4f2d02`, after streams E1–E4 were merged.

## Verdict

**Not signed off yet. Eleven must-fix items, all small, then it ships.**

- The structure, the Mission bar, Home's sortie list, the palette and the switches are right and should not change again.
- One item looks like a functional regression: the Planner's DataCard is no longer fitted whole (M1).
- Words in several places still send the pilot to pages that have moved (M2).
- Six surfaces were missed by the look sweep and still show boxes, fills and sentence-case keys (M3–M7).
- Four are the alignment and clipping faults the owner specifically asked about (M8–M11).

## What this review is based on

- 95 of the 100 pictures in `scratchpad\overhaul\qa1\`, opened one by one.
- Not opened: `fuel-dash-pc`, `kneeboards-ezboards-tablet`, `kneeboards-tables-phone`, `mission-briefing`, `setup-help-tablet`. Each is a size variant of a screen that was opened at another size.
- Five Planner pages rendered again into `scratchpad\overhaul\qa2\` (`planner:DATACARD`, `DTC`, `PERFORMANCE`, `MAP`, `POPUP`). Four were opened; `planner-performance` was not.
- The 1.4.5 DataCard in `docs/screenshots/planner-datacard.jpg`, for M1.

## Not seen, so not judged

| What | Why | What to do before release |
|---|---|---|
| The cockpit pages themselves (In the cockpit, the viewer, EZBoards tables) | The test copy answers "Theater "Balkans" is not in this install's theater list" on every such shot. | Render `kneeboards-all brief-cockpit` on a copy whose `theater.lst` names its theater. Check the half-page captions, owner tags and the F-16 / F-15C switch. |
| Planner pages in `qa1` | `planner-guide` runs first and leaves the Guide open over `planner-datacard`, `-dtc`, `-map`, `-performance`. | In `DocShotsRender.kt`, close the Guide (`PlannerWindows`) after the `planner-guide` shot. |
| Brief → Weather | No shot in the set. | Render `route:` or tab shot of `MissionTab.WEATHER` at PC and phone. |
| Live states (3D, live traffic, radio live, MFD glass) | No running BMS. | Owner's flight test. |
| Server page, tray, a board in a headset | Not rendered. | Owner's test. |

## What is now good

- **Mission bar.** One row on the PC, two on a phone. Group, pages, lamps, source tag, search. The Planner has three rows above its page.
- **Home.** Search first, flight strip, status in evening order, the sortie list with one brass key on the current line, "After the flight" with Screenshots, Files, ACMI.
- **Pages in the right place.** Weather maker in Plan, Cockpit pages in Brief, VR boards in Setup, Screenshots in Files.
- **Reference follows BMS.** "Balkans · BMS" everywhere, with FOLLOW BMS / PINNED on Home.
- **Map layers bar.** Lamp and label, no frames. The map is the brightest thing on the page again.
- **Setup.** Scope tags, REQUIRED / OPTIONAL, OFF / ON panel switches, short phone tab names (LINK, BMS, VR, PREFS, HELP).
- **Data faults fixed.** "T'osan-up", "HOME PLATE Osan", checklists grouped, "1 section".
- **Caution is distinct.** The orange lamp reads apart from the brass bar.
- **Phone.** Seven bar items fit. Taxi by finger has four 46 dp chart keys.

---

## MUST-FIX (would not ship)

### M1. Planner pages are not fitted whole

- **Shot:** `qa2/planner-datacard.png` (1600 × 1000).
- **Saw:** the DataCard runs off the bottom of the window. Row 24 is half cut, the "OPS" line is cut, the card's bottom edge is not drawn. In 1.4.5 the whole card shows with a margin under it (`docs/screenshots/planner-datacard.jpg`).
- **Also:** `qa2/planner-popup.png` ends flush at the window edge with no bottom margin.
- **Why it matters:** "a page is fitted whole and never scrolls" is a rule of the Planner. The rows below the fold cannot be reached.
- **Likely cause (not confirmed):** the page is scaled to its width only, as if the height it is given were unbounded.
- **Where to look:**
  - `app/.../ui/screens/mission/MissionTabs.kt` `MissionTabContent`: anything the overhaul wrapped round the pane (the Fly text size density wrapper, the radio strip, the NOT IN 3D line) must hand the Planner a bounded height.
  - `app/.../ui/screens/wdp/WdpScreen.kt` `WdpPlanner`, the `BoxWithConstraints` at line 1403 and the `WdpFormView` call at 1416.
  - `app/.../ui/screens/wdp/WdpForm.kt` `WdpFormView` (scale from the room).
- **Verify:** `planner:DATACARD` at PC: row 25 and the card's bottom edge inside the window. Then `--planneroutcome shell` and `--wdprender`.
- **Check in the same shot:** the DataCard's map box is black with the word "Map". It may be a capture that came before the tiles; confirm it draws.

### M2. Words still point to pages that moved

A pilot who follows these lands on nothing.

| Where shown | Text now | Change to | File |
|---|---|---|---|
| Home, under the Reference tiles | "…is on Reference › Cockpit." | "…is on Reference › Handbook." | `app/.../ui/screens/Home.kt:702` |
| Setup → Connection, VR kneeboard | "Set them up in the app: Mission → Kneeboards" | "Set them up in Setup › VR boards" | `desktop/.../ui/PcCards.kt:403` |
| Setup → Falcon BMS, HTML Briefing tool | "Run it from Mission → Kneeboards → HTML Briefing kneeboard." | "Run it from Plan › Kneeboards › HTML Briefing." | `desktop/.../ui/PcCards.kt:674` |
| Setup checklist line 7 and its not-set note | "its pages show in Briefing" | "its pages show in Brief › Cockpit pages" | `desktop/.../ui/PcCards.kt:512`, `:694` |
| Not populated pane | "(the Planner or Mission → Kneeboards)" | "(Plan › Planner)" | `app/.../ui/screens/mission/MissionSource.kt:327` |
| Planner guide, Start here | "A switch at the top of the Mission section (and in Setup)" | "The SOURCE switch on the Plan bar (and in Setup › Preferences)" | `app/.../ui/screens/wdp/PlannerGuideText.kt:46` |
| Planner guide, six places | "Mission → Kneeboards" | "Plan › Kneeboards" | `PlannerGuideText.kt:534`, `:536`, `:566` and three more |
| VR Cockpit pages board | "(the Planner, or Mission → Kneeboards)" | "(the Planner, or Plan › Kneeboards)" | `app/.../ui/board/VrBoard.kt:1930` |

- Also grep `KbPrintModels.kt` (2), `MissionTabs.kt` (1), `KneeboardMorePages.kt` (3), `MissionVrBoards.kt` (1) for `Mission → `. Some are comments; fix the ones a pilot reads.
- Update `desktop/.../bridge/GuideOutcome.kt` `NAMES` / `OLD_NAMES` with the same strings.
- **Verify:** `grep -rn "Mission → \|Reference › Cockpit" app desktop` shows comments only. `--planneroutcome guide`. Shots `home`, `setup`.

### M3. The cockpit view chips are boxes with a fill

- **Shots:** `brief-cockpit-pc`, `brief-cockpit-phone`, `group-plan-*`, `kneeboards-*`.
- **Saw:** "In the cockpit | HTML Briefing" in sentence case. The selected one has a raised grey fill and a brass frame. It is the first control on Brief → Cockpit pages.
- **Change:** draw them with `OptionKey` (capitals, no box, brass bar under the selected). Keep the probe names `Kneeboards/ViewTab/<v>`.
- **File:** `app/.../ui/screens/mission/KneeboardViewer.kt` `ViewChips` (line 393).
- **Same shots:** the COCKPIT PAGES heading on Plan → Kneeboards still has a green tick. Remove the accent there (`KneeboardViewSection`, line 330).
- **Verify:** `brief-cockpit`, `kneeboards-all`.

### M4. Arsenal: a rounded brass pill and filled station keys

- **Shot:** `reference-arsenal`.
- **Saw:** "Stations | Matrix" is Material's rounded segmented button with a brass fill. It is the only pill left in the app. The station keys (1 wingtip, 2…) are filled boxes, the selected one with a brass frame and tint. "All theaters ▾" is a filled grey chip.
- **Change:**
  - Stations / Matrix: `PanelSwitch`-style two positions, or two `OptionKey`s.
  - Station keys: 1 dp `OutlineStrong` frame, no fill; selected = brass bar under the key.
  - "All theaters": the outlined picker used for the theater on the Reference bar.
- **File:** `app/.../ui/screens/Arsenal.kt` `LoadoutSection` (line 436, `SingleChoiceSegmentedButtonRow`), `StationStrip`, the theater filter at line 158.
- **Verify:** `reference-arsenal`, `--arsenalrender`.

### M5. Setup → Connection: two cards, selection by frame and fill

- **Shots:** `setup-connection-pc`, `-phone`, `-tablet`.
- **Saw:** "On this PC" and "On another PC" are two framed plates. The selected one has a brass frame and a lighter fill. It is the card look, on the first page of Setup.
- **Change:** two ruled rows (icon, title, sentence). Selected: 2 dp brass bar at the row's left edge and `Text` colour; the other `TextDim`. No frame, no fill.
- **File:** `desktop/.../ui/PcCards.kt` `SourceChoice` (line 347).
- **Same page:**
  - A stray "Starting…" sits under CONNECT YOUR DEVICES while the status above already says "reading Falcon BMS on this PC". Show it only while the server is starting.
  - The four device icons are cyan, green, orange and brass. Make them `TextDim`.
- **Verify:** `setup` at three sizes.

### M6. Setup → VR boards kept the old look

- **Shots:** `setup-vr-pc`, `-phone`, `-tablet`.
- **Saw:**
  - Each board is a framed, filled card.
  - Keys are filled, sentence case, with brass icons: "Copy address", "Preview", "Configure", "Remove", "Add a board", "Rebuild pages", "Preview board 1 here", "Copy every address".
  - The three status bullets are round green dots. Every other lamp in the app is square.
  - "Daylight paper | Night" and the print sizes are boxed chips with a fill.
- **Change (drawing only, nothing inside moves):**
  - Board rows: `ruledRow`, no frame, no fill.
  - `PcButton` draws as `KeyOutlinedButton` (capitals, no fill, icon `TextDim`). REMOVE in `Hud.Red` text only if you want it marked; no fill either way.
  - Bullets: `Lamp`.
  - Light and print size: `OptionKey`.
- **File:** `desktop/src/main/kotlin/overrides/ui/screens/mission/MissionVrBoards.kt` `PcButton` (line 500), the board row, the "how the boards read" chips.
- **Verify:** `setup` (VR page) at three sizes.

### M7. Files page and sub-tabs use their own key styles

- **Shots:** `mission-files-start`, `-txt`, `-html`, `-pdf`, `phone-files-pdf`; `ref-airfields-*`, `reference-arsenal`, `route-harm`.
- **Saw, Files:** "Open file…", "Reload", "A−", "A+", "Wrap", "End", "‹ Previous", "Next ›", "Falcon BMS folder", "Documents"… are bold sentence-case keys in the body face. "Wrap" and "Falcon BMS folder" show "on" by a brass frame.
- **Saw, sub-tabs:** "Airfields | Navaids | Radio", "Aircraft | Weapons & Stores", "ALIC codes | HARM modes | …" are Material tabs in sentence case at 17 sp with a thick brass bar. They are larger and heavier than the page keys above them, so the second level outranks the first.
- **Change:**
  - Files: every action through `KeyOutlinedButton` (capitals). "Wrap" becomes a toggle: lamp and label. The start places: plain keys, none brass.
  - Sub-tabs: a row of `OptionKey`s, as the kind filters right under them already are. One helper, used five times.
- **Files:**
  - `app/.../ui/screens/mission/MissionFiles.kt` (line 179 "Open file…", line 295 `SmallButton("Reload")`, the start page, the PDF pager).
  - `app/.../ui/screens/mission/MissionDashboard.kt` `SmallButton` (line 635): restyle once.
  - `TabRow` at `Airports.kt:253`, `Arsenal.kt:134`, `Hotas.kt:150`; `ScrollableTabRow` at `Cockpit.kt:499` and `:630`.
- **Verify:** `files`, `refpages`, `route:harm`, `route:hotas/f16`.

### M8. Fuel plan: the Bingo row's number sits on the brass bar

- **Shots:** `group-fly-*`, `fuel-dash-*`, `fuel-briefing-*`.
- **Saw:** in row 7 the "7" touches the bar ("|7"). Every other number has clear space.
- **Change:** start the number column 8 dp in from the row's left edge on every row, so the bar has its own gutter.
- **File:** `app/.../ui/screens/mission/MissionFuelPlan.kt`, the table row near line 386.
- **Verify:** `fuel` at phone and PC, zoomed on row 7.

### M9. Fly text 125 % on a phone squashes the focus key

- **Shot:** `fly-text-125-phone`.
- **Saw:** page numbers, EDIT and the focus key do not fit one row. The focus key is 53 px wide and 100 px tall, its icon stretched against the frame.
- **Change:** give both keys a fixed minimum size and let the page numbers take what is left (36 dp cells at this width), or drop EDIT's word and keep the pencil under 360 dp of row.
- **File:** `app/.../ui/screens/mission/MissionDashboard.kt` `MissionDashboardPane` header row and `PageButtons` (line 442).
- **Verify:** `fly-text` phone: focus key square, nothing cut. Also at 150 %.

### M10. Taxi by finger: the chart keys still cover a runway end

- **Shot:** `mission-taxi-phone-finger`.
- **Saw:** the chart is fitted to the whole box. The "07" plate is half under the "⋯" key and "066°T" is cut by the box's bottom edge.
- **Change:** when the key column is drawn over the chart, fit the field to the box less the column (right inset = key width + 12 dp) and 16 dp at the bottom.
- **Files:** `app/.../ui/screens/TaxiView.kt` `ZoomButtons` (line 618) and the chart call; `app/.../ui/components/AirfieldChart.kt` `fitTo` (line 262) takes the inset.
- **Verify:** `taxi` phone by finger: both runway plates and both headings clear of the keys. `--taxirender`.

### M11. Briefing on a phone cuts the alternate

- **Shots:** `group-brief-phone`, `phone-briefing`.
- **Saw:** "ALTERNATE Pyeongtaek AAF (RKSG), 17 nm southwest of Y…". The bearing and distance to the divert is the part that is cut.
- **Change:** let the value wrap to a second line (no `maxLines = 1`), label top-aligned.
- **File:** `app/.../ui/screens/mission/MissionBriefing.kt`, the Airbases plate.
- **Verify:** `phone-briefing`.

---

## SHOULD-FIX

Ranked. Each is under an hour.

### S1. Brass is still used for links and folds

Brass must mean "selected" or "the one primary key".

| Shot | Saw | File |
|---|---|---|
| `group-plan-tablet` | "VR BOARDS: 5 SET UP · SETUP › VR BOARDS" in brass capitals; reads as a heading | `MissionBoards.kt:116` |
| `reference-threats` | "HARM & RWR  ENCYCLOPEDIA  RANGE CHART" in brass | `Threats.kt:140` (`TextLink`) |
| `fuel-*` | "▸ Settings" in brass sentence case | `MissionFuelPlan.kt:432` |
| `mission-dash-preflight` | "Full map ›" brass text beside "MAP ›" in a box | `MissionDashboard.kt:665`, `SmallLink` (`:778`); `MissionWeatherView.kt:148` |
| `mission-wdp-notpopulated` | "To follow BMS's printed briefing instead…" in brass | `MissionSource.kt` |

- **Change:** one link style: `TextDim`, sentence case, ends in "›", `Text` under the mouse. Folds use the section heading with a chevron, as Tools does.
- **Verify:** `kneeboards-all`, `threats`, `fuel`, `dash`, `wdp`.

### S2. Hues left on labels and headings

| Shot | Saw | File |
|---|---|---|
| `fuel-briefing-pc` | Loadout flight names in green; "Drag index 209 · load 9,251 lb" in caution orange (it is no caution) | `MissionBriefing.kt:395` and the Loadout card |
| `mission-taxi-pc`, `ref-airfields-pc` | Info box labels in green, cyan and brass (LAT, 07/25, APPROACH, TACAN…) | `DivertBlock.kt` `FieldTable` (line 318) |
| `mission-comms`, `fuel-briefing-pc` | Role words Tanker green, AWACS cyan, ECM brass | `MissionSupport.kt` |
| `fuel-briefing-pc` | "Reload" and "+ Add" in cyan; Reload in a rounded key | `TargetPicturesCard.kt:208` |

- **Change:** `TextDim` for all of them. Reload and Add through `KeyOutlinedButton`.
- **Verify:** `briefing`, `taxi`, `comms`; `--divertrender` (box heights unchanged).

### S3. Every steerpoint number is brass

- **Shots:** `group-brief-pc`, `dash-idle-pc`, `mission-map-live`.
- **Change:** numbers in `TextDim`; brass only for the current steerpoint in 3D.
- **Files:** `MissionBriefing.kt` (Flight plan), `MissionDashboard.kt` (Steerpoints card), `MissionMap.kt` (list).

### S4. Lamps that break the lamp rules

| Shot | Saw | Change | File |
|---|---|---|---|
| `mission-radio` | A round orange dot and "WAITING" while BMS is off | Square `Lamp`, grey, "STANDBY". Orange only when BMS runs and no log is found. | `MissionRadio.kt:120` |
| `setup-prefs-*` | The source line's lamp is brass | Green when a briefing is printed, grey otherwise | `MissionSource.kt` `MissionSourceCard` |
| `qa2/planner-map` | Round radio dots in Map options; square lamps on the Fly map's bar | Square lamp and label | `WdpMapOptions.kt` |

### S5. Three kinds of zoom key

- **Shots:** `mission-map-live` (dark rounded pair), `mission-taxi-pc` (outlined squares), `mission-files-pdf` (grey filled squares, the "+" brass on a tinted fill).
- **Change:** the Taxi page's outlined square key everywhere. The viewer's hint line loses its filled pill: `TextDim` text on a 60 % `Bg` strip.
- **Files:** `MapBase.kt` `MapZoomButtons` (line 911); both `Charts.kt` `ZoomableBitmap` (app 293, desktop 298; hint at desktop 382).
- **Also:** in the Taxi keys "+" and "−" are drawn thin and small beside the icons. Use `Icons.Default.Add` / `Remove` at the icons' size (`TaxiView.kt` `ZoomButtons`).

### S6. Weather maker

- **Shot:** `plan-wxmaker`.
- **Saw:**
  - Selected chips ("Type", "None", "inHg", "BMS 2D") are brass-filled boxes.
  - The legend's swatches are pure green, yellow and red, brighter than anything else in the app and unlike the map's own tints.
  - The theater picker has a brass frame and reads "Korea KTO" while BMS and Reference are on Balkans.
- **Change:**
  - `EditorChip` selected: brass bar, no fill (`EditorWidgets.kt:126`).
  - Legend swatches from `WxRamps.typeColor` (`WeatherGenMap.kt`).
  - Picker: plain frame. Open on BMS's theater when it has a campaign folder. **Verify on a real install first:** the test copy's theater list lacks Balkans, which may be the whole cause.
- **Verify:** `wxmaker`, `--wxrender`.

### S7. ATO Targets: the brightest red in the app

- **Shot:** `planner-ato`.
- **Saw:** "TOT has passed" and the TOT cells are saturated red fills; "Flight is airborne" a light blue fill.
- **Change:** keep both meanings; use `Hud.Red` and `Hud.Blue` at about 35 % over the row, text in `Text`. The two key chips the same.
- **File:** `AtoTargetListWindow.kt` (`AtoTargetList.PASSED`, `KeyChip` at line 188).
- **Verify:** `planner-ato`; `--atotargettest` unchanged.

### S8. Home's flight strip

- **Shots:** `home-pc`, `home-unlinked-pc`.
- **Saw:** TASK reads "Destroy Radar P-37or other faci…" with 370 px free at its right. The strip also shows a flight while every lamp below is a dash and PC LINK says STARTING.
- **Change:** TASK takes the row's spare width (`weight(1f)`), wrapping to two lines on a phone. Hide the strip until the link is up.
- **File:** `Home.kt` `FlightStrip` (line 222).

### S9. Threat rows carry two bars

- **Shot:** `reference-threats`.
- **Saw:** a red side bar on every row and the brass selection bar beside it. The row now says OPFOR in words.
- **Change:** drop the side bar from the list rows.
- **File:** `Threats.kt`, the list row.

### S10. Command

- **Shot:** `route-command`.
- **Saw:** the selected theater row has a brass tint fill. The page strip's selected page has a pale underline, not brass.
- **Change:** theater row: brass bar at the left, no fill. Page strip: 2 dp brass bar.
- **File:** `desktop/.../ui/command/CommandScreen.kt` `PageStrip` (line 380) and the Open list's theater column.
- **Verify:** `route:command`, `--cmdrender`.

### S11. Dashboard out of 3D

- **Shots:** `dash-idle-phone`, `fly-text-125-phone`.
- **Saw:** OWNSHIP, RWR and DED each show a heading, a rule and a lone "—". On a phone that is 440 px of nothing under the NOT IN 3D line.
- **Change:** out of 3D a live card with no figure draws its heading row only.
- **Files:** `MissionDashboard.kt`, `MissionFlight.kt`.
- **Also:** the Map page's Ownship box still says "Not in 3D" in words (`mission-map-live`). Use the same rule.

### S12. Words cut where there is room to fix them

| Shot | Saw | Change | File |
|---|---|---|---|
| `qa2/planner-map` | Style "Topograp…" | "Topo" in this segment row | `WdpMapOptions.kt` |
| `ref-cockpit-phone` | "Calculators & convert…", "ALIC codes · RWR sym…" | "Calculators", "ALIC · RWR symbols" | `Browse.kt:154`, `:342`; `Home.kt:694` |
| `home-phone` | Search hint ends "ICAO, T…" | "Search aircraft, SAMs, ICAO, TACAN…" | `Home.kt` |

### S13. Small alignment and spacing

| Shot | Saw | Change | File |
|---|---|---|---|
| `group-plan-pc` | "MAKING THE KNEEBOARDS" starts 4 dp right of every other heading | Remove `padding(start = 4.dp)` | `MissionBoards.kt:98` |
| `ref-airfields-pc` | The sub-tab rule runs to 745 px over a 480 px list | Goes away with M7; else clip to the list pane | `Airports.kt:253` |
| `mission-taxi-phone` | The sheet handle's chevron is cyan | `TextDim` | `TaxiView.kt` `TaxiSheet` |
| `route-tools` | From / To are Material filled fields with rounded tops; the swap icon is brass | Outlined 3 dp fields; icon `TextDim` | `Tools.kt` |
| `planner-ato` | "Mission: not populated yet" in row B repeats the Plan bar's source line 90 px above it | Drop it from row B while the Plan bar shows the source line | `WdpScreen.kt:905–913` |
| `route-media` | The empty state prints the whole temp path on one centred line | Path on its own line, middle-ellipsized | `Media.kt` |

### S14. The render harness

- `planner-guide` leaves the Guide open over the Planner shots that follow. Close it after the shot.
- The copy used for the shots has no theater list entry for its theater, so no cockpit page is ever drawn.
- **File:** `desktop/.../bridge/DocShotsRender.kt` (lines 322–331).

---

## Order of work

1. M1 (find the cause first; it may be one line).
2. M2 (words; one grep-driven pass).
3. M3, M4, M5, M6, M7 (the look; five files, drawing only).
4. M8, M9, M10, M11 (alignment and clipping).
5. Render `groups refpages files taxi fuel fly-text setup kneeboards-all brief-cockpit planner:DATACARD` and look at each at zoom.
6. S1–S4 if the night allows; the rest can follow the release.

Every change must still pass `./gradlew :desktop:compileKotlin :web:compileKotlinWasmJs`, and `--planneroutcome guide` and `shell` after M1, M2 and M3.

## No-feature-lost check for these fixes

- M1–M11 and S1–S14 change drawing, fit and words only.
- No route, pref, probe name or page moves.
- Probe names to keep: `Kneeboards/ViewTab/<v>` (M3), every `plannerProbe` in the Files and VR pages (M6, M7).
