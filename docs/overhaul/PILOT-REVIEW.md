# BMS Companion overhaul: the pilot's review

Written 2026-12-06 against commit `8b881b3a` (phases 0–7b).
It answers `PILOT-BRIEF.md` and replaces the "later phases" list of `OVERHAUL-PLAN.md`.

**What this review is based on.**
- The 30 pictures in `docs/overhaul/shots/phase7/`.
- 31 more rendered tonight with `--docshots`: the Mission map (PC, phone), Taxi (PC, tablet, phone), Radio, Kneeboards in both modes on three sizes, the kneeboard viewer, the locked Planner, Not populated, the Planner's DataCard and Map pages, Threats, Arsenal, Checklists, HARM & RWR, Tools, Search, Config, Command, Setup → Help. About two thirds of them were looked at one by one; Arsenal and the tablet variants were not.
- The shell code: `AppRoot.kt`, `Home.kt`, `MissionTabs.kt`, `MissionSource.kt`, `Components.kt`, `Theme.kt`, `ReferenceScreen.kt`, `SetupScreen.kt`.

**What was not seen, so is not judged from a picture.**
- The server page, the tray, a VR board in a headset, Brief → Weather, Files with a file open, AWACS, the MFD card with a live picture, and any page with BMS in 3D (the copy used for the shots has no running BMS; every live card reads "Not in 3D").
- Findings on those come from the brief and the code, and say so.

**The verdict in five lines.**
- The structure (Home, Plan / Brief / Fly, Reference, Setup) is right and should stay.
- The palette is right: muted, olive-black, brass. Change almost nothing in it.
- The build still spends too much of every screen on chrome: four rows before a Mission page starts, five before a Planner page.
- Brass is used for three things at once (selection, section headings, caution lamps), so the selection bar does not stand out.
- Four things are in the wrong place for the hour they are used: the cockpit pages (Plan, read at briefing time), Make weather (a link that jumps sections), VR board setup (foot of a daily page) and Screenshots (under Brief).

---

## 1. The pilot's walkthrough

Each walk is written from the seat. "Saw" is what the build shows. "Wished" is what section 3 turns into a change.

### 1.1 First start on the PC (brief 6.1, phase a)

| Step | Saw | Got in the way | Wished |
|---|---|---|---|
| Window opens on Home | A status board of eight lamps, Get started with three numbered lines, the three Mission doors, a search field, nine reference tiles. | The header spends 120 px on "FALCON BMS / BMS COMPANION / Version 1.4.5 · BMS 4.38 · 6 theaters · 20 incl. add-ons". "6 theaters · 20 incl. add-ons" means nothing to me. | One title row like every other section. |
| Read the lamps | PC LINK says NOT SET UP. Step 1 below it is green and says "This PC reads Falcon BMS". | The two contradict each other. I cannot tell whether I am connected. | On the BMS PC's own window, never "not set up": it either reads BMS here or I chose another PC. |
| Read Get started | Step 2 "Choose where Falcon BMS runs" with the one brass key. | Good. It is the only brass thing in the block. | Nothing. |
| Start BMS, PRINT | Briefing lamp turns green, "Next step: Mission ready: Cyborg1 · OCA STRIKE. Read the briefing, then check the kneeboards." | Works. But FALCON BMS shows an amber lamp for NOT RUNNING and LIVE FEED an amber WAITING. Amber tells me something is wrong; nothing is. | Amber only when I have to act. |
| Look for "what else must I do" | KNEEBOARDS says NOT SET UP in grey. | I do not know that EZBoards is optional, nor that the lamp is about EZBoards. | "EZBOARDS · OPTIONAL · NOT INSTALLED". |
| Leave it running | Rail foot: "Server". Header of Plan/Brief/Fly: pin, full screen, server again. | Full screen and Server appear twice on the same screen (rail and header). I still do not know what "Server" does. | One set of window keys, named. |

### 1.2 Linking a tablet and a phone (6.2, phase a)

| Step | Saw | Got in the way | Wished |
|---|---|---|---|
| Phone, first start | Eight grey lamps with dashes, then Get started. | A full screen of dashes before the one thing I must do. On a phone the Connect key is below the fold of my thumb. | While never linked, Get started first, the lamps after it. |
| Connect | Setup → Connection. | Fine. | Nothing. |
| Linked | Home fills. | The phone bar (PC window at phone width) carries seven items; "Command" and "Reference" touch each other. | Labels that fit: condensed capitals. |
| Per-device settings | Label size in the map's menu, radio strip on the Radio page, shortcuts in Setup → Preferences, Dashboard in Customize. | I cannot tell what follows me to the PC. Only the opt-in card says THIS DEVICE / EVERY DEVICE. | The same two tags on every setting that has a scope. |

### 1.3 An EZBoards-mode campaign mission (6.3, phases b–g)

| Step | Saw | Got in the way | Wished |
|---|---|---|---|
| After PRINT, Home | "Read the briefing". | The order of the evening (weather saved → DTC SAVE → save → PRINT → kneeboards → TAKEOFF) is nowhere on Home. It is written on Plan → Kneeboards as three long paragraphs and in Help. | The sortie as a short live list on Home, the current line lit. |
| Brief → Briefing | Mission, DTC settings, Package left; Airbases, Flight plan right. Dense, calm, readable. The best page in the build. | "Target area: 5 nm south of T�osan-up City": a broken character. "HOME PLATE Osan ATIS": the field's name is wrong. One wrong figure and I stop trusting the page. | Both fixed before anything cosmetic. |
| Same page, top | Four rows before the mission starts: BRIEF + lamp, "BMS not running · Balkans", "EZBOARDS MODE From BMS briefing · printed 1 Nov 11:56 · bms", the page keys. On a phone a fifth: "SCREENSHOTS ›" alone on its own line. | 148 px of 1000 on the PC, 330 of 1704 on the phone, before one word of the briefing. "· bms" at the end of the source line is noise. | One bar. |
| Check the cockpit pages | They are under Plan → Kneeboards. | I am reading, not planning. I left Brief to see what will be on my knee. | The cockpit pages as a Brief page. |
| Plan → Kneeboards | "Falcon BMS is set to the theater "Balkans", which its theater list does not name." Then MAKING THE KNEEBOARDS, three numbered paragraphs, GENERATE NOW, Upd Kneeboard, HTML Briefing, VR boards in three numbered sub-sections. | The error sentence does not say what to do. The page is five phone screens long. Key legends are in three styles: "UPD KNEEBOARD" in the body face, "Open the Planner" in sentence case, "GENERATE NOW" in capitals. | An error with its fix; the how-to folded once it has worked; one key style. |
| TAKEOFF, ramp: Fly → Taxi | Chart, RWY 25 / RWY 07, Taxi out / Taxi in, Night chart, My jet, the clearance, Airfield info. On the PC this is excellent. | On the phone seven outlined keys in two rows sit above the chart, and eight chart keys (N, turn, turn, Aa, +, −, fit) cover the runway 25 end, its "246°T" and four spots. | Fewer keys on the chart by finger; the choice keys in one row. |
| Ramp start: checklist | Reference → Handbook → Checklists. | Three taps and a section change. Then: four rows read "Emergency Procedures - Engine Malfunctions…", identical, cut off. I cannot tell them apart. "1 sections". | The rows named by what differs. A way to the checklists from Fly. |
| Airborne: Fly → Dashboard | Page numbers 1–5, CUSTOMIZE DASHBOARD and a focus key, then a sentence "Page 4 of 5 · 5 cards · choose which ones, how wide and in what order", then the cards. | Three rows of dashboard furniture under four rows of Mission chrome. On the phone the first figure starts at 560 px of 1704. The sentence is about editing; I am flying. | Page numbers and the two keys in one row; the sentence only while editing. |
| Dashboard, not yet in 3D | OWNSHIP "Not in 3D", RWR "Not in 3D", DED "Not in 3D", FUEL "Not in 3D". | The same sentence four times. | One line for the page. |
| Fly → Map | The map, and a layers bar in which nine of ten items are framed in brass with a brass tint. | A wall of brass boxes beside the map. The one item that is off (All airfields) is the quiet one; the eye goes to the frames, not the map. | A lamp and a label per layer, no frames. |
| A stray thumb in flight | The whole mode line under the header is a tap target that opens Plan. | One brush of the thumb and I am out of Fly, on the page with the mode switch. | In Fly it is a tag, not a door. |
| Divert | Tap the field on the map: the card. | Works (not rendered tonight; from the code). | Nothing. |
| After landing | Screenshots are a link on Brief. | I looked under Fly, then Setup. | A place that says "after the flight". |

### 1.4 A WDP-mode strike (6.4, phases b–f)

| Step | Saw | Got in the way | Wished |
|---|---|---|---|
| Plan, switch to WDP | "● EZBoards | WDP" with a thin underline, the source line beside it. | The switch looks exactly like a pair of page tabs. It clears things in my cartridge and says so nowhere near the key. | A switch that looks like a switch and takes two deliberate presses. |
| Planner locked (before switching) | A lock, "The Planner works in WDP mode", two paragraphs, "Switch to WDP mode". | Clear. The second paragraph is small faint text and is the one that matters ("clears the Planner's leftovers"). | Same words, the consequence at body size. |
| Planner open | PLAN bar, "BMS not running · Balkans", mode row, page keys, the Planner's tab row, the identity row. Then the DataCard. | Six rows, 265 px of 1000, above a page that is fitted whole. Every row makes the DataCard's type smaller. "not populated yet" is said three times on one screen (source line, identity row, and Home). | Three rows. Each fact once. |
| Planner tabs | "Briefing DataCard Coordination Card Map DTC Performance Attack ATO Targets" as filled grey pills, the selected one tinted brass. | Selection is a fill here and a bar everywhere else. | The bar. |
| Save to DTC → LOAD in BMS | The Steps panel has it, closed until opened. | The single most forgotten step of the evening (LOAD, then SAVE, in BMS) is visible only if I opened Steps. | After Save to DTC, the next line on Home and on the Plan bar reads "In BMS: DTC → LOAD, then SAVE". |
| Populate | Brief and Fly show "Not populated yet" with three numbered lines and the key. | Good words. The key is a cyan rounded box with a subtitle: the only rounded, filled, coloured object in the app. | The same key as every other key. |
| Upd Kneeboard | From the toolbar ("Upd KB") or Plan → Kneeboards. | Fine. | Nothing. |
| Fly | As 1.3. | As 1.3. | As 1.3. |

### 1.5 A VR pilot (6.5)

| Step | Saw | Got in the way | Wished |
|---|---|---|---|
| Set the boards up | Plan → Kneeboards, scroll past the viewer, EZBoards, Upd Kneeboard and HTML Briefing to "VR BOARDS FOR OPENKNEEBOARD", itself three numbered sub-sections. | A set-once job at the foot of a page I otherwise never open. | Setup → VR boards. One line on Plan → Kneeboards that points there. |
| Board's ☰ | Mission, Reference, Cockpit. | Old names. | Mission, Reference, Handbook. |
| In the headset | Not seen. | From the brief: no route on the Ground chart board. | Later: the Taxi page's published route drawn on the Ground chart board too. |

### 1.6 A multiplayer flight lead (6.6)

- Hostile contacts off: Setup → Preferences → Opt-in features. Found in two taps; the tag EVERY DEVICE is clear.
- Wished: Home's status board to show it. A lead wants to see "HOSTILES · OFF" before the flight without opening Setup.
- Sharing the plan stays manual (as WDP). No change proposed tonight.

### 1.7 An AWACS controller (6.7)

- Fly → AWACS for someone who does not fly. Acceptable: it is the live group, and the page is opt-in.
- Wished: while the AWACS page is on, the rail shortcut list offers "AWACS" so the controller's station is one press from anywhere.

### 1.8 Making weather for a TE (6.8)

- Plan shows "MAKE WEATHER ›". Pressing it lights **Brief** on the rail and shows the Weather page's second page.
- I pressed a key in Plan and the section under my hand changed. To come back I must find a two-way switch at the top of Brief → Weather.
- Wished: Make weather is a Plan page. Brief → Weather only reads.

### 1.9 Command (6.9)

- The Open list is good: campaign start / BMS's own in a quiet blue-grey, my files without a tag.
- The toolbar keys and page strip follow their own look; that was approved and is right for a desk tool.
- Got in the way: the page strip's selected page ("Map") is only bolder, with no bar. Everywhere else selection is the brass bar.
- Wished: the brass bar under the selected Command page; nothing else.

### 1.10 Importing a theater (6.10)

- Noticed in Reference (the picker lacks my theater); fixed in Setup → Falcon BMS → Theaters.
- Wished: the theater picker's list ends with "Import a theater ›".

### 1.11 An RWR symbol mid-mission (6.11)

| Step | Saw | Got in the way |
|---|---|---|
| Leave the Dashboard | No search on any Fly page. | Rail → Reference (opens on Airfields) → search icon → type. Three taps before a letter. |
| Search opens | Fourteen quick-search tags, each about 11 dp tall. | Too small for a finger. No tiles for the things I need in flight (HARM & RWR, Brevity, Checklists). |
| Result | Not rendered. | Reference is on **Korea KTO** while BMS is on **Balkans** (both visible in tonight's shots). I would be reading another theater's airfields. |

Wished: a search key on the Mission bar; the search page opening with six large handbook tiles; Reference following BMS's theater unless I pin another.

### 1.12 Debrief (phase g)

- Screenshots: a link key on Brief. Files: a Brief page. The radio log: Fly → Radio. ACMI clear: Setup → Falcon BMS. Four places.
- Wished: when BMS has left 3D, Home's sortie list ends with a line "After the flight" carrying Screenshots, Radio log and Files as three keys.

---

## 2. Findings across the app

### 2.1 Information architecture and naming

Keep: Home · Plan · Brief · Fly · (Command) · Reference · Setup, and the MISSION bracket.

Change the pages inside them so each sits where it is used.

| Section | Pages now | Pages proposed | Why |
|---|---|---|---|
| Plan | Planner · Kneeboards · Make weather › (link into Brief) | **Planner · Kneeboards · Weather maker** | Making is planning. No key may change the section under the hand. |
| Brief | Briefing · Comms · Weather · Files · Screenshots › | **Briefing · Comms · Weather · Cockpit pages · Files** | The kneeboard is read at briefing time. Weather only reads. Screenshots become a place inside Files and a key on Home after the flight. |
| Fly | Dashboard · Map · Taxi · Radio · AWACS | unchanged, plus a **search key** on the bar | One tap to a lookup. |
| Reference | Airfields · Map · Threats · Arsenal · Cockpit | Airfields · Map · Threats · Arsenal · **Handbook** | "Cockpit" now means three things (this page, "In the cockpit" view, the cockpit kneeboard). |
| Setup | Connection · Falcon BMS · Preferences · Help | Connection · Falcon BMS · **VR boards** (PC) · Preferences · Help | Set-once work belongs in Setup. |

Answers to the brief's questions on structure:
- Q6 (weather split): not understood as built. Fixed by the table above.
- Q9 (kneeboards under Plan): not natural for reading. Fixed by "Cockpit pages" in Brief; Plan → Kneeboards keeps the same view at its top for checking after a print.
- Q17 (VR setup): hard to find. Moved.
- Q18 (Screenshots): not findable. Moved.
- Q19 (theater): unclear, and wrong in the shots. Reference follows BMS's theater.

### 2.2 Workflow and the next step

- Home's "Next step" is one sentence. The evening is a sequence of eight to ten steps, half of them in BMS. Show the sequence.
- **The sortie list** replaces Next step: one line per step, a lamp, the step's name, its state in a few words, and a key on the current line only.
- Lines the app can see are worked out; lines only BMS knows are stated as an instruction and are never ticked by the app.

EZBoards mode:

| # | Line | Known from | State words |
|---|---|---|---|
| 1 | Weather chosen and saved in BMS | not known | "IN BMS" (instruction only) |
| 2 | DTC saved | `briefing.dtcModified` | SAVED 22:31 / NOT SAVED |
| 3 | Briefing printed | `briefing.available` | PRINTED 22:40 / PRESS PRINT |
| 4 | DTC saved after PRINT | `dtcModified` later than the print | shown only then: "CARTRIDGE CHANGED · RUN EZBOARDS AGAIN" |
| 5 | Kneeboards | `ezBoards` | MADE 22:40 / MAKING / FAILED / OPTIONAL |
| 6 | Read the briefing | — | key: READ THE BRIEFING |
| 7 | TAKEOFF | `bms.flying` | IN 3D → key: OPEN THE DASHBOARD |

WDP mode: the ten lines of `PlannerSteps` as they are (its `Facts` already work them out), shown read-only on Home with the same lamps; the current line's key opens the Planner on that step.

- The same current line, shortened, shows at the right of the Plan bar ("NEXT: IN BMS · DTC LOAD, THEN SAVE"). This answers Q5.
- Q8: "Not populated yet" reads as a next step. Keep the words; restyle the key.
- Q7: the mode switch is discoverable in Plan. It is not safe: see 2.3.

### 2.3 Every section and page

**Home**
- Header: one row, "HOME" as the title, version at the right. Remove the theater counts.
- Search: first thing under the header on every size. It is the page's most used control in flight.
- Status board: order by the evening (PC LINK, FALCON BMS, THEATER, SOURCE, then CARTRIDGE, BRIEFING, KNEEBOARDS, LIVE TRAFFIC). On the PC add VR BOARDS and HOSTILES.
- Lamp discipline: green = ready, grey = idle or optional, amber = you must act, red = failed.
  "NOT RUNNING" and "WAITING" become grey. "NOT PRINTED" stays amber only while BMS runs.
- Never linked on a phone: Get started above the lamps.
- The three doors repeat the rail one thumb-width away. Replace them with one row "GO TO" of page keys on phones (where the bar has no page keys) and remove them at 840 dp and over.
- The space freed holds the **flight strip**: callsign, task, aircraft, T/O, PUSH, TOT, home plate, from the briefing.
- Reference tiles: keep nine, in the Handbook's names.

**Plan**
- The mode switch moves onto the page-key row, at its right end, labelled SOURCE, and looks like a two-position switch (2.6).
- Two presses to switch: the first turns the other position into "SWITCH TO PLANNER · CLEARS PLANNER LEFTOVERS · PRESS AGAIN" for four seconds. Nothing is asked in a dialog; a stray press does nothing. This is the owner's call: the brief says silent was his decision, and this keeps it silent while making it deliberate.
- Planner shell: tabs take the brass bar; "Mission: not populated yet" leaves the identity row (the source line says it).
- Kneeboards: the how-to ("Before the mission starts", three paragraphs) folds shut once EZBoards has run successfully; "Which kneeboard is which" stays folded.
- Weather maker: the generator, unchanged inside.

**Brief**
- Briefing: fix the two data faults first (2.11). Add a slim contents row under the keys on phones only: MISSION · PLAN · THREATS · FUEL · TARGETS · WEATHER, each scrolling to its heading. This answers Q10.
- Cockpit pages: `KneeboardViewSection` alone, full height.
- Files: its start places gain "Screenshots".

**Fly**
- One bar (2.4). The mode is a tag at the bar's right end and is not a tap target in Fly.
- Dashboard: page numbers at the left, an edit pencil and the focus key at the right, all in one row; the sentence only while editing; one "NOT IN 3D" line for the page instead of one per card.
- Map: layers bar without frames (2.6). "Full map ›" and "MAP ›" become the same link style.
- Taxi by finger: the chart keeps N, fit and Aa; turn left/right and + / − go behind one "⋯" key (pinch and twist already do both). Field, runway and out/in become one row: a field picker, a two-position RWY, a two-position OUT / IN. Night chart and My jet move into the "⋯" key.
- Radio: the strip chooser moves to the page's foot; the search and the chips are what the page is for.

**Reference**
- Follows BMS's theater while linked; the picker shows "BALKANS · BMS" and offers "Pin another theater". Unlinked, the device's last choice.
- Sub-tabs (Airfields / Navaids / Radio; ALIC codes / HARM modes / …) use the same small key style as chips (2.6).
- List rows: selection is the brass bar alone; remove the row fill. In Threats the side colour bar moves from the row's left edge to a 2 dp underline of the RWR badge pair, so a row never has two bars.
- Airfield filters: the chip row is cut by the A–Z scrubber ("Highwa"). Let the row scroll under a 24 dp fade and end before the scrubber.
- Checklists: group by the part before " - " ("EMERGENCY PROCEDURES" as a heading), list the part after it, add "(1 of 4)" where four share a name, and say "1 section".
- Info box rows: ruled rows, no filled plates.

**Setup**
- VR boards page (PC window; on other devices one sentence saying where it is set).
- Scope tags THIS DEVICE / EVERY DEVICE on every card that has a scope, not only opt-ins. This answers Q4.
- Checklist lines carry REQUIRED or OPTIONAL. This answers Q3.
- Switches: a small square two-position switch (2.6) instead of Material's large pill.
- Config: the BACK UP AND ENABLE key is 1,460 px wide. Cap keys at 320 dp.

**Command**
- Brass bar under the selected page. Nothing else.

### 2.4 Chrome: one Mission bar

Now, above a Brief or Fly page, on the PC:

```
BRIEF  ■ LINKED  THIS PC                                   [pin] [full] [server]
BMS not running · Balkans
■ EZBOARDS MODE   From BMS briefing · printed 1 Nov 11:56 · bms
[▤ BRIEFING] [🎧 COMMS] [☁ WEATHER] [▭ FILES]   SCREENSHOTS ›
────────────────────────────────────────────────────────────────
```

Proposed, 44 dp, one row at 840 dp and over:

```
BRIEF │ BRIEFING  COMMS  WEATHER  COCKPIT PAGES  FILES        ■ BMS 2D  ■ LINK  EZB  04:12Z  [⌕]
───────═════════─────────────────────────────────────────────────────────────────────────────────
```

- Left: the group's name, a hairline, the page keys as legends without icons. Selected: brighter legend and the 2 dp brass bar on the rule.
- Right: two lamps with a word each (BMS: OFF / 2D / 3D; LINK), the source tag (EZB or WDP, three letters, with the full source line under the mouse and on Home), the zulu clock while in 3D, the search key.
- The window keys (pin, full screen, server) are on the rail only.
- Under 840 dp: two rows. Row 1: group name, lamps, tag, clock, search. Row 2: page keys, evenly spaced, scrolling only if they cannot fit.
- The Plan bar is the same row; its right end carries the SOURCE switch instead of the tag, and the next-step words.
- Saved: 104 px of 1000 on the PC; 190 of 1704 on the phone. In the Planner the DataCard gains about 12 % in size.
- Q15 and Q16: the tag informs and does not invite; the lamps read at a glance. A missing live feed or debug log is said where it matters (Map notice, Radio page), not in the bar.

### 2.5 Wording

Rules:
- A key is a verb or a place in capitals: OPEN, SAVE, PRINT. A link is sentence case and ends in ›.
- One name per thing, everywhere.
- A state is one to three words. A reason is one sentence. A fix is a key.
- No sentence explains the interface ("choose which ones, how wide and in what order").

| Where | Now | Proposed |
|---|---|---|
| Reference page, rail-wide | Cockpit | Handbook |
| Home tile | Threat Guide | Threats |
| Home tile | Aircraft | Arsenal |
| Home / status / Setup / map notice | Live feed · AWACS feed · live picture | Live traffic (one name; "from BMS's ACMI stream" as the reason line) |
| Home lamp | Mode: EZBOARDS / WDP | Source: BMS BRIEFING / PLANNER |
| Mode switch | EZBoards \| WDP | SOURCE: BMS BRIEFING \| PLANNER (the words "EZBoards mode" and "WDP mode" stay in the explaining sentence and in the Guide) |
| Mission bar tag | EZBOARDS MODE / WDP MODE | EZB / WDP |
| Home lamp | Kneeboards: NOT SET UP | EZBoards: NOT INSTALLED · OPTIONAL |
| Home lamp | PC link: NOT SET UP (on the BMS PC) | PC link: THIS PC |
| Mission status | NOT CONNECTED (strip) / NOT SET UP (Home) | NOT LINKED in both |
| Home lamp | Falcon BMS: NOT RUNNING (amber) | Falcon BMS: OFF (grey) |
| Home lamp | Live feed: WAITING | Live traffic: STANDBY |
| Home header | Version 1.4.5 · BMS 4.38 · 6 theaters · 20 incl. add-ons | 1.4.5 · for Falcon BMS 4.38.2 |
| Home | Next step | Sortie |
| Home | Default theater | Reference theater: Follow BMS / pinned name |
| Source line | From BMS briefing · printed 1 Nov 11:56 · bms | BMS briefing · printed 11:56 (install named only as "install: <name>", only with two or more) |
| Kneeboards heading | BMS KNEEBOARDS | EZBOARDS |
| Kneeboards key | GENERATE NOW | RUN EZBOARDS |
| Kneeboards heading | YOUR PAGES ON THE COCKPIT KNEEBOARD | KNEEBOARD PRINTER |
| Kneeboards key | UPD KNEEBOARD | OPEN THE PRINTER (the window keeps its title "Upd Kneeboard"; the Planner toolbar keeps "Upd Kneeboard") |
| Kneeboards key | EDIT NOTES | NOTEBOARD |
| Kneeboards heading | KNEEBOARDS FOR THIS MISSION | COCKPIT PAGES |
| Kneeboards heading | BEFORE THE MISSION STARTS | HOW IT WORKS |
| Kneeboards error | Falcon BMS is set to the theater "Balkans", which its theater list does not name. | Cannot find the cockpit pages: theater "Balkans" is not in this install's theater list. CHECK THE BMS FOLDER › |
| Kneeboards note | Use it after the DTC was saved again, or if the kneeboards were not produced on their own — the briefing was printed before BMS Companion was running, or the print went unnoticed. | Run it after saving the DTC again, or if PRINT did not start it. |
| Dashboard key | CUSTOMIZE DASHBOARD / DONE CUSTOMIZING | EDIT / DONE |
| Dashboard line | Page 4 of 5 · 5 cards · choose which ones, how wide and in what order | (removed; while editing: "Page 4 · add, move, resize or remove cards") |
| Dashboard empty | AN EMPTY PAGE · Press Customize Dashboard to put the cards you want on this page. | PAGE 4 IS EMPTY · ADD CARDS |
| Dashboard cards | Not in 3D (per card) | — per figure; one line for the page: NOT IN 3D · live figures start at TAKEOFF |
| Briefing heading note | tap to show on map | Select a row to show it on the map |
| Briefing foot note | Save the DTC in BMS (or enter 3D) to get steerpoint positions on the map. | No steerpoint positions yet. Save the DTC in BMS, or enter 3D. |
| DTC settings note | Laser, bingo, ALOW, MSL floor, TACAN and ILS are keys WDP writes: BMS 4.38 reading them is not tested. | Written by the Planner. Not confirmed that BMS 4.38.2 reads them. |
| Not populated | Populate from Planner / Open your flight in the Planner first | OPEN THE PLANNER (when no flight is open) · POPULATE (when one is) |
| Not populated | Want BMS's printed briefing instead? Switch to EZBoards mode | To follow BMS's printed briefing instead, change the source in Plan › |
| Planner locked | The Planner works in WDP mode | The Planner needs the Planner source (WDP mode) |
| Planner locked key | Switch to WDP mode | USE THE PLANNER AS SOURCE |
| Radio | Last calls under every Mission page | Radio strip under Mission pages: OFF 1 2 3 4 6 lines |
| Taxi | Night chart / My jet | NIGHT / MY JET (toggles with a lamp) |
| Taxi | Pick the runway in use above, and the chart draws the way to it. | Select the runway in use. |
| Taxi | No live position yet: BMS is not in 3D. Pick your spot below and the chart works the same. | Not in 3D. Select your spot to plan the route. |
| Checklists | 1 sections · 86 items | 1 section · 86 items |
| Setup card | Opt-in features · Off until you turn them on. | Optional features |
| Setup card | Mission pages | Pages and shortcuts |
| Setup subtitle | BMS Companion 1.4.5 · this device and the PC that reads Falcon BMS | (removed) |
| Config | Don't use this unless you know what you are doing. | These are Falcon BMS's own settings. A wrong value can stop BMS from starting. Your original file is kept in BackUp. |
| Config path | the full path twice | once, under the heading, shortened from the BMS folder |
| About | Could not check for updates: This build cannot reach GitHub. | Update check failed: GitHub could not be reached. |
| Rail foot (PC) | Server | Server page |
| Rail top (PC) | Full screen | Full screen (F11 under the mouse) |
| VR board ☰ | Cockpit | Handbook |
| Search | Everything in the app | Reference, handbook and airfields |

### 2.6 Components: what each control looks like

One vocabulary, five controls. Brass means selected or primary and nothing else.

| Control | Use | Look |
|---|---|---|
| **Page key** | Pages of a section | Legend in condensed capitals, no icon, no box. Selected: `Text` colour, 2 dp brass bar on the rule beneath. |
| **Option key** (today's chip, sub-tab, Planner tab, taxi pill) | One of several | The page key at 13 sp: no box. Selected: brass bar beneath. Groups are separated by 16 dp of space, items by 12 dp. |
| **Toggle** (map layers, Night, My jet) | On or off | A lamp and a label, no frame. On: filled `Text`-coloured lamp, `Text` label. Off: hollow lamp, `TextDim` label. |
| **Switch** (Setup, Source) | A setting with consequence | Two labelled positions in one 1 dp `OutlineStrong` frame, 28 dp high; the active position carries the brass bar beneath and `Text`; the other `TextDim`. No sliding thumb. |
| **Key** | An action | 3 dp, 1 dp `OutlineStrong`, condensed capitals. Primary: brass edge and brass legend, one per screen. Maximum width 320 dp. |

Consequences:
- `HudChip` restyled once changes every chip row in the app: Airfield kinds, Threat filters, Radio groups, HARM filters, Taxi pills, Dashboard presets.
- `barButton` / `BarToggle` restyled once changes the Mission map's bar.
- The cyan rounded Populate box, the WDP-paused box and the Config warning box lose their frames and fills: a lamp, a heading, a sentence, a key.
- Section headings lose the coloured tick: legend in `TextDim`, hairline beneath. The tick is a thin vertical brass bar, which is what selection looks like on the rail and in lists.

### 2.7 Icons

- Page keys carry no icons. The legend is the control; the phone already drops them.
- Icons stay on the rail, on tiles, and on keys that have no room for a word.
- No icon is used for two things.

| Where | Now (Material) | Proposed | Why |
|---|---|---|---|
| Rail: Brief | `Description` | `Article` | `Description` was also the Briefing page key. |
| Rail: Fly | `Flight` | `Flight` (keep) | Then free the plane everywhere else. |
| Home tile: Airfields | `Flight` | `FlightLand` | As Reference's own key. |
| Home tile: Arsenal | `Flight` | `Inventory2` | A plane is Fly. |
| Reference key: Arsenal | `RocketLaunch` | `Inventory2` | The launch rocket is playful. |
| Setup key: Falcon BMS | `Flight` | `Memory` | The sim, not a flight. |
| Handbook: F-16 HOTAS | `Gamepad` | `ControlCamera` | A gamepad is the one "gamey" mark in the app. |
| Handbook: F-15C HOTAS | sliders | `ControlCamera` | Same thing, same icon; the title tells them apart. |
| Handbook: HARM & RWR | `Warning` | `Radar` | A warning triangle reads as an error. |
| Reference key: Threats | `TrackChanges` | keep | — |
| Reference key: Handbook | `Speed` | `MenuBook` (and the rail's Reference becomes `LocalLibrary`) | A handbook is a book; a gauge is not. |
| Rail: Server | `Dns` | keep, label "Server page" | — |
| Rail: pin (moved from header) | `PushPin` | keep | — |
| Dashboard edit | pencil + words | pencil alone, "Edit" under the mouse | Room. |
| Map layers handle | stacked layers + chevron | keep | — |

A drawn icon set stays a later phase.

### 2.8 Type

Keep Barlow, Barlow Semi Condensed and Barlow Condensed. They carry the look and read well at arm's length.

Changes:

| Item | Now | Proposed | Why |
|---|---|---|---|
| `bodyLarge` tracking | 0.3 sp | 0.1 sp | Body text is visibly spaced out, most on the phone. |
| `bodyMedium`, `bodySmall` tracking | Material's default (0.25 and 0.4 sp: never overridden) | 0 and 0.1 sp | Same. This is the looseness seen in every paragraph. |
| `bodyLarge` line height | 24 | 22 | Step paragraphs on Kneeboards and Help run long. |
| Rail and bar labels | Barlow 11.5 sp, sentence case | Barlow Condensed 600, 12 sp, capitals, tracking 0.8 | Seven fit a phone bar; the rail reads as engraved legends like the rest. |
| Keys | three styles (`UPD KNEEBOARD` body face, `Open the Planner`, `GENERATE NOW`) | `labelLarge` capitals through `KeyButton` / `KeyOutlinedButton` only | One key. |
| Sub-tabs | Semi Condensed, sentence case | Option key (2.6) | One tab. |
| Figures | platform monospace with a slashed zero | keep tonight; B612 Mono later | The DED card's 26 columns need checking first. |
| Smallest text | 10.5 sp (rail MISSION), 11.5 sp (source line) | 12 sp floor in app chrome | Readers of 50 and over at arm's length. |
| **Fly text size** (new, per device) | — | 100 / 125 / 150 %, applied to Fly's cards through `LocalDensity`, as VR boards already do | Q12: a tablet a metre away. Set once; THIS DEVICE. |

Scale otherwise as built.

### 2.9 Palette

Keep the built palette. It is the right one: `Bg #0F110F`, `Surface #171A17`, `Surface2 #1E221E`, `Surface3 #272C27`, `Outline #343A33`, `OutlineStrong #656D62`, `Text #DCDED5`, `TextDim #A0A598`, `TextFaint #80867A`, brass `#C8A24E`, green `#86A872`, cyan `#7BA3AE`, red `#D06C58`, blue `#7F95B5`.

Three changes:

| Token | Now | Proposed | Why |
|---|---|---|---|
| `Caution` (new) | uses `Amber #C8A24E` | `#C98A45` | A caution lamp and the selection bar are the same brass today. Caution moves toward orange; brass is left to selection and the primary key. Used by `Lamp` call sites that mean "act" and by warning text. |
| `Amber` (rename in comments only: "brass") | `#C8A24E` | unchanged | — |
| Frequency and time figures | `Amber` | `Text` for values, brass only for the one tuned or current | On Comms every figure is brass, so the tuned preset cannot stand out. |

Rules to enforce in the sweep:
- Section headings: no hue.
- WDP's cyan: a lamp and a three-letter tag only; never a fill, never a key.
- Red: failures and hostile only.

### 2.10 Alignment and spacing

Seen in the shots; each is a small fix.

| Where | Fault | Fix |
|---|---|---|
| Rail, PC | The sections are centred in the height: 160 px of nothing between Full screen and Home; on the tall tablet Home starts at 800 px. | Top-aligned under the window keys by mouse. Centred only when `Platform.touchFirst`. |
| Rail and header, PC | Full screen and Server on both. | Header trio removed; pin joins the rail's top group. |
| Home, PC | The Brief door's fourth chip ("FILES") wraps alone to a second line. | Doors removed at this width (2.3). |
| Home, PC | The right column starts beside Next step, not beside Status; the two columns' first headings are 185 px apart. | Search above both columns; columns start on one line. |
| Mission header | Lamp, LINKED and THIS PC sit on the title's cap height, not its baseline. | Baseline-align the row (`alignByBaseline`). |
| Page keys, phone | Four keys spread to equal quarters, then "SCREENSHOTS ›" alone at the right on its own row. | Link keys gone (2.1); five keys share the row. |
| Reference bar | The theater picker's box is 52 px high beside 40 px keys; the search icon floats with no frame. | Picker 40 dp high, one line ("THEATER  Balkans · BMS ▾"); search as an icon key with the same frame. |
| Airfields | Sub-tab rule stops at 745 px while the list is 500 px and the bar above runs full width. | The rule spans the list pane only. |
| Threats | Two filter rows of boxes plus three link keys above the search. | Links (HARM & RWR, Encyclopedia, Range chart) move to the right of the search as text links; filters become option keys. |
| Info box | Rows are filled plates with rounded ends. | Ruled rows (`ruledRow`). |
| Kneeboards | Mode tag "EZBOARDS MODE" boxed at the right of a heading. | Removed; the bar says it. |
| Tools | Folded headings have ticks in brass, green, red and blue. | No ticks. |
| Search | Quick-search tags 22 px high. | Option keys, 36 dp by mouse, 44 by finger. |
| Dashboard, phone | CUSTOMIZE row right-aligned under the page numbers. | One row (2.3). |
| Setup → Preferences | Switch thumbs are the brightest objects on the page. | Two-position switch (2.6). |
| Config | A 1,460 px key. | 320 dp cap, left-aligned. |
| Optical centring | Not measured tonight. The Planner's toolbar centres the capitals themselves (`capsCentred`); the app's keys appear to centre the line box, which sits capitals a pixel low at 125 %. | Check at 1.25× and, if so, use `capsCentred` in `KeyButton`, `KeyOutlinedButton`, `PageKeyCell` and the option key. |

### 2.11 Faults in the data shown (found while reviewing; fix first)

| Where | Fault | Likely cause |
|---|---|---|
| Brief → Briefing → Target area | "T�osan-up City" | `briefing.txt` read as UTF-8; BMS writes the Windows code page. |
| Brief → Briefing → Airbases | "HOME PLATE Osan ATIS" | The airbase name taken from the first comm line of the field. |
| Reference | Theater "Korea KTO" while BMS is on Balkans | The device's default theater never follows BMS. |
| Plan → Kneeboards | "theater list does not name" Balkans, on a Balkans mission | Possibly only the test copy; confirm on a real install. |
| Checklists | "1 sections" | Plural. |

### 2.12 Density per device

| Device | Now | Proposed |
|---|---|---|
| Phone | Chrome 330 px of 1704 on Mission pages; body text loosely tracked. | Two-row bar (140 px); tighter tracking; Get started first when unlinked. |
| Tablet upright | Rail centred low; Kneeboards one column, very long. | Rail centred (touch) is right here; Kneeboards how-to folded. |
| Tablet sideways, in the cockpit | Same type size as at the desk. | Fly text size 125 % suggested the first time Fly opens on a touch device. |
| PC at the desk | Good density on Comms, Briefing, Taxi. Planner squeezed by chrome. | One bar; three rows above a Planner page. |
| Second monitor in flight | Dashboard furniture above the cards. | One row; F11 and focus as now. |

### 2.13 Touch targets

| Control | Now | Proposed |
|---|---|---|
| "LINKED" word (opens Setup) | The word only, 12 sp high | The lamp-and-word pair in a 44 dp cell |
| Mode line in Fly | The whole row | Not a target in Fly; in Brief the tag only |
| Dashboard page numbers | About 48 × 48 dp | Keep |
| Quick-search tags | About 11 dp high | 44 dp by finger |
| Taxi chart keys, phone | Eight 34 dp keys over the chart | Four 46 dp keys in one column; the rest behind "⋯" |
| Option keys (chips) by finger | 30 dp high | 44 dp cell, 13 sp legend |
| Home lamps | Each cell is a target (good) | Keep; show a › at the cell's right on hover and by finger |
| Favorite star | 24 dp glyph | 44 dp cell |

### 2.14 Accessibility

- Contrast: `TextFaint #80867A` on `Bg` is about 4.9:1. Keep it for notes of 12 sp and over only; it is used at 10.5 sp on the rail.
- Colour alone: lamps always have a word. Keep. The Threats side bar (red / blue) has no word in the list; the OPFOR / BLUEFOR tag is only on the detail page. Add "OPFOR" / "BLUFOR" to the row's second line.
- Lamp shapes: on = filled square, off = hollow square. Add: failed = a filled square with a 1 dp red ring and the word in red, so red-green confusion never hides a failure.
- Focus: keyboard focus on the PC shows nothing on page keys and option keys. Add a 1 dp `Text` outline on focus.
- Motion: none added.
- Language: the wording table removes idiom ("went unnoticed", "works the same") for non-native readers.

### 2.15 Empty and error states

One pattern, already built as `PaneEmpty`; use it everywhere, left-aligned in a 480 dp column at one third of the height.

| Page | Now | Proposed |
|---|---|---|
| Cockpit pages, theater not found | One grey sentence | STATE: CANNOT FIND THE COCKPIT PAGES · reason · key CHECK THE BMS FOLDER › (Setup → Falcon BMS) |
| Kneeboard viewer, same | A blank page with the sentence | The same pane |
| Map, no live traffic (brief 7.1 #8) | A notice naming the cfg line, key Setup | Three lamps in the notice: "Telemetry in the cfg: ON/OFF", "BMS in 3D: YES/NO", "ACMI recording (F): UNKNOWN until contacts arrive". Key opens Setup → Falcon BMS scrolled to the Live traffic line. |
| Radio, no log | One line | Two lamps: "Debug mode: log found / not found", "Display Radio Subtitles: cannot be read; tick it in BMS". |
| Dashboard not in 3D | Per card | One line (2.5) |
| About, no update check | Red sentence | Grey sentence, key CHECK AGAIN. Red is for failures that matter. |
| Not populated | Good | Flat key; when no flight is open the key is OPEN THE PLANNER |
| Planner locked | Good | Consequence sentence at body size |
| Search, nothing typed | Fourteen tags | Six handbook tiles (Checklists, HARM & RWR, Comms & Brevity, Tools, Airfields, Threats), then recent searches |

### 2.16 The PC window and server page

Not rendered tonight; from the brief and `PcScreens.kt`.

- Window keys: one group at the rail's top: Full screen, Pin, Server page. Under the mouse each says what it does and its key (F11).
- The rail's foot is then free for the update badge, which today floats over the top-right corner of every page.
- Server page: show Home's status board (`StatusBoard` made public) in place of its status tiles, so one PC has one status surface. Its cards take the flat headings and keys by the sweep.
- Q2 (program versus app): one sentence at the top of the server page and on Setup → Connection: "This program must run while you fly. Closing the window keeps it running in the tray."
- Title bar: "BMS Companion 1.4.5" plus the open section, so a second-monitor pilot can tell windows apart in Alt-Tab.

### 2.17 VR

- Boards keep their paper. Nothing in this review touches a board's drawing.
- Setup → VR boards (2.1). On Plan → Kneeboards one line remains: "VR boards: 5 set up · Setup › VR boards".
- ☰: Handbook.
- Home (PC): a VR BOARDS lamp: "5 · LOCALHOST" / "NONE".
- Later: the route on the Ground chart board; a headset test of the pen.

---

## 3. The change list

Effort is for one engineer who knows the file. "Shots" are `--docshots` names; `groups`, `refpages`, `taxi`, `map-live`, `phone-map`, `phone-dash`, `kneeboards-all`, `wdp`, `planner:DATACARD`, `route:<route>` exist today.

Every change must still pass `./gradlew :desktop:compileKotlin :web:compileKotlinWasmJs` and, where a Planner button's name is touched, `--planneroutcome guide` and `--planneroutcome shell`.

### P1: tonight (16 items, about 8 h 20 min)

| # | Pilot problem | Change | Files and functions | Min | Verify |
|---|---|---|---|---|---|
| 1 | A broken character and a wrong home plate in the briefing; trust. | Read `briefing.txt` in the Windows code page when it is not valid UTF-8. Take the airbase name from the briefing's airbase line, not its first comm row. | `desktop/.../bridge/BmsFiles.kt` (briefing parser); the Airbases plate in `MissionBriefing.kt` | 30 | `briefing`: "T'osan-up", "Osan AB"; `--selftest`; `--samebrieftest` |
| 2 | Four rows of chrome before a Mission page. | One Mission bar (2.4): group name, page keys, lamps, source tag, clock, search key. Two rows under 840 dp. Sub-line "BMS not running · Balkans" becomes the BMS lamp's word. | `MissionTabs.kt` `MissionStatus`, `MissionTabStrip`; `MissionSource.kt` `MissionSourceBar`; the three `MissionScreen.kt` copies (app, desktop override, web override) | 90 | `groups`, `planner:DATACARD` (DataCard larger), `phone-map` |
| 3 | A stray tap in flight opens Plan. | In Fly the source tag has no click. In Brief only the tag. | `MissionSource.kt` `MissionSourceBar` (with #2) | 5 | Click test by hand; `groups` |
| 4 | Window keys twice; rail floats. | Remove pin / full screen / server from the Mission header; add pin to `railTop`. Rail top-aligned unless `Platform.touchFirst`. | desktop `overrides/.../MissionScreen.kt`; desktop `Main.kt` (`railTop`); `AppRoot.kt` (rail `Arrangement.Center`) | 25 | `home`, `groups` at PC and tablet |
| 5 | Section headings look selected; a rainbow of ticks. | Section headings: no tick, legend `TextDim`, hairline. `accent` ignored on screen skins. | `Components.kt` `SectionCard`, `CollapsibleCard`, `quietAccent` | 15 | Every shot; `route:tools` |
| 6 | Boxes everywhere; selection as a fill. | `HudChip` becomes the option key (2.6). `ListRow` selected: bar only, no fill. Planner shell tabs: bar, no pill. | `Components.kt` `HudChip`, `ListRow`; `WdpScreen.kt` shell tab drawing; `TaxiView.kt` `TaxiPill` | 45 | `refpages`, `threats`, `radio`, `taxi`, `planner:MAP`; `--planneroutcome shell` |
| 7 | A wall of brass beside the map. | Layers bar toggles: lamp and label, no frame, no tint. Style and Jet look keep a quiet frame. MAG / TRUE as a two-position switch. | `MissionMap.kt` `barButton`, `BarToggle`, `BearingRow` | 30 | `map-live`, `phone-map` |
| 8 | Loose body text. | Tracking and line height (2.8). | `Theme.kt` typography block | 10 | `groups-phone`, `setup` |
| 9 | Rail labels do not fit a phone bar. | Rail and bar labels in Barlow Condensed capitals 12 sp. | `AppRoot.kt` `RailItem`, `BarItem` | 10 | `home-phone` (seven items, none touching) |
| 10 | Make weather jumps sections. | `MissionTab.WXMAKE` ("Weather maker") appended to the enum and to `MissionGroup.PLAN`; it shows the generator. Brief → Weather shows Mission weather only. `LinkKey` for Make weather removed. | `MissionTabs.kt` (`MissionTab`, `MissionGroup`, `MissionTabStrip`, `MissionTabContent`); `WeatherEditor.kt` `WeatherEditorPane(env, page)`; `MissionPrefs.NAV_KEYS` unaffected (name-based) | 35 | `groups`; `--wxrender`; `--wxviewrender` |
| 11 | Kneeboard read from Plan. | `MissionTab.COCKPIT` ("Cockpit pages") appended, in `MissionGroup.BRIEF`: `KneeboardViewSection` alone. Plan → Kneeboards keeps its own copy at the top. | `MissionTabs.kt`; `KneeboardViewer.kt`; `MissionBoards.kt` `MissionBoardsPane` | 30 | `kneeboards-all`; new shot `brief-cockpit` |
| 12 | Screenshots under Brief. | Remove the link key. Files' start places gain "Screenshots". Home's sortie list gains "After the flight" (with #14). The `media` route's owner stays Mission. | `MissionTabs.kt` `MissionTabStrip`; `MissionFiles.kt` start page | 15 | `files`; `route:media` |
| 13 | Reference on the wrong theater. | Pref `theater_follow` (device, default on): while linked, Reference uses BMS's theater id; the picker shows "· BMS" and "Pin another theater". Home's "Default theater" row becomes this choice. Add the key to `MissionPrefs` exclusions. | `Repo` (three copies: the theater getter); `Airports.kt` `TheaterPicker`; `ReferenceScreen.kt` `ReferenceBar`; `Home.kt`; `MissionSync.kt` `MissionPrefs` | 40 | `refpages` on the Balkans copy shows Balkans |
| 14 | The order of the evening is not on Home. | The sortie list (2.2) replaces `NextStep`. WDP mode reads `PlannerSteps.Facts`. Lamp colours by the discipline in 2.3. Fix the PC's NOT SET UP contradiction. | `Home.kt` `NextStep`, `statusCells`, `GetStarted`; `PlannerSteps.kt` (expose the facts read-only) | 70 | `home`, `home-unlinked`; `wdp`; by hand with BMS: PRINT lights line 3 |
| 15 | No lookup from Fly. | A search key on the Mission bar (with #2) opening `search`. The empty search page shows six handbook tiles at finger size. Rail shortcuts gain Checklists, Threats, Search and (when on) AWACS. | `MissionTabs.kt`; `Browse.kt` `SearchScreen`; `RailShortcuts.kt` | 30 | `route:search`; `setup-prefs` |
| 16 | Four identical checklist rows. | Group by the prefix before " - "; number repeats; singular "section". | `Cockpit.kt` `ChecklistsScreen` | 20 | `route:checklists` |

### P2: should (18 items, about 9 h 50 min)

| # | Pilot problem | Change | Files and functions | Min | Verify |
|---|---|---|---|---|---|
| 17 | VR setup hidden. | `SetupPage.VR` (PC only) hosting `vrBoardsPane`; one pointer line on Plan → Kneeboards. | `SetupScreen.kt`; `MissionBoards.kt`; desktop `MissionVrBoards.kt` (unchanged inside) | 25 | `route:setup`, `kneeboards-all` |
| 18 | Home wastes its top; search is low. | One-row header; search first; flight strip; doors removed at 840 dp and over, one GO TO row below. Get started above the lamps when never linked on a phone. | `Home.kt` `HomeHeader`, `HomeScreen`, `Doors`, `LookUp` | 45 | `home` on three sizes |
| 19 | Dashboard furniture. | One row: numbers, pencil, focus. Sentence only while editing. One NOT IN 3D line. | `MissionDashboard.kt` `MissionDashboardPane`, `PageButtons`; each live card's "Not in 3D" text in `MissionFlight.kt` | 35 | `groups-fly`, `phone-dash`, `dash` |
| 20 | Taxi keys cover the chart on a phone. | By finger under 600 dp: N, fit, Aa and "⋯" (turns, + / −, Night, My jet). One row above: field, RWY switch, OUT / IN switch. | `TaxiView.kt` `ZoomButtons`, `zoomColumn`, the pill row in `TaxiView` | 45 | `taxi` phone; `--taxirender` |
| 21 | The mode switch looks like tabs and is one press. | Two-position switch labelled SOURCE at the right of Plan's key row; press twice within 4 s. Same control on Setup → Preferences. | `MissionSource.kt` `ModeSwitch`, `ModeSwitching`, `MissionSourceCard` | 35 | `groups-plan`, `setup-prefs`; `--missiontest` part 9 unchanged |
| 22 | Mixed key styles; a cyan rounded box. | Every action through `KeyButton` / `KeyOutlinedButton`; Populate, WDP-paused and Config warning flattened; keys capped at 320 dp; `capsCentred` in both keys. | `Components.kt`; `MissionSource.kt` `PopulateButton`, `PlainButton`; `MissionBoards.kt` `WdpPausedBox`, `EzGenerateCard`; `ConfigScreen.kt` | 45 | `wdp`, `kneeboards-all`, `route:config` |
| 23 | Wording. | The table in 2.5, except Planner toolbar names. | The files of each row; `MissionModels.kt` `MissionMode` words | 60 | Grep for each old string; `--planneroutcome guide` |
| 24 | Caution and selection share one brass. | `Hud.Caution #C98A45`; used by caution lamps and warning text. | `Theme.kt` (`HudSkin`, both screen skins); `Home.kt`; `MissionTabs.kt`; `MissionBoards.kt` | 25 | `home`, `kneeboards-all` |
| 25 | Every frequency is brass. | Values in `Text`; brass only for the tuned preset and the current steerpoint. | `MissionComms.kt`; `MissionSupport.kt`; `MissionDashboard.kt` Time & TOT | 25 | `comms` |
| 26 | Icons: duplicates and two childish ones. | The table in 2.7; page keys lose icons. | `ReferenceScreen.kt` `ReferenceTab`; `SetupScreen.kt` `SetupPage`; `MissionTabs.kt` `MissionTab` (icons stay in the enum for shortcuts); `Home.kt`; `Cockpit.kt`; `Components.kt` `PageKeyCell` | 30 | `refpages`, `home`, `setup` |
| 27 | Scope of a setting unknown. | THIS DEVICE / EVERY DEVICE tag on each Setup card heading and on Label size, Radio strip, Dashboard edit. | `OptInSettings.kt` (the tag, made shared); `MissionSetup.kt` copies; `MissionRadio.kt`; `MapBase.kt` label-size row | 30 | `setup-prefs` |
| 28 | Optional things look like faults. | REQUIRED / OPTIONAL on Setup checklist lines; Home's EZBoards lamp wording. | desktop `PcCards.kt` (checklist), `Home.kt` | 20 | `route:setup` on the PC |
| 29 | "No live picture" without the cause. | Three-lamp notice (2.15); key opens Setup → Falcon BMS at the Live traffic line. | `MissionTabs.kt` `AcmiCenterNotice`; `SetupNav` (an anchor) | 30 | `map-live` with the feed off |
| 30 | Reference bar and list alignment. | Picker 40 dp, one line; search as a framed key; chip row ends before the scrubber; Threats links beside the search; OPFOR / BLUFOR word in rows; Info rows ruled. | `ReferenceScreen.kt` `ReferenceBar`, `SearchKey`; `Airports.kt`; `Threats.kt`; `DivertBlock.kt` | 40 | `refpages`, `threats`; `--divertrender` (box heights) |
| 31 | Kneeboards page too long. | "How it works" folded after a successful run (`open_kb_howto`); the EZBOARDS MODE tag removed. | `MissionBoards.kt` `EzGenerateCard` | 15 | `kneeboards-all` |
| 32 | Setup switches shout. | Two-position switch (2.6) replacing `Switch` on screen skins. | `Components.kt` (new `PanelSwitch`); call sites in `OptInSettings.kt`, `MissionTabs.kt` `TabsCard`, `MissionSetup.kt` copies, `PcCards.kt` | 40 | `setup-prefs` |
| 33 | Arm's-length reading in the cockpit. | Fly text size 100 / 125 / 150 %, per device, on Fly's panes through `LocalDensity`; in the Dashboard's edit row. Excluded from sync. | `MissionTabs.kt` `MissionTabContent`; `MissionDashboard.kt`; `MissionSync.kt` `MissionPrefs` | 35 | `phone-dash`, `groups-fly` at 125 % |
| 34 | Command's selected page has no bar. | Brass bar under the selected page of the strip. | desktop `ui/command/CommandScreen.kt` (page strip) | 10 | `route:command`; `--cmdrender` |

### P3: later (10 items)

| # | Change | Why later | Min |
|---|---|---|---|
| 35 | Server page shows Home's status board; the program-versus-app sentence; window title names the section. | Not rendered tonight; `PcScreens.kt` behaviour. | 60 |
| 36 | Briefing contents row on phones (jump to Fuel plan, Target pictures, Threats). | Needs scroll anchors in the masonry. | 45 |
| 37 | "Import a theater ›" at the foot of every theater picker. | Small, but three pickers. | 20 |
| 38 | Keyboard focus outline on keys (PC). | Needs a pass over every custom clickable. | 60 |
| 39 | VR: the Taxi page's published route on the Ground chart board. | Board drawing; needs a headset check. | 90 |
| 40 | VR board ☰ renamed (Handbook); Home VR BOARDS and HOSTILES lamps. | Board code is frozen tonight. | 20 |
| 41 | B612 Mono for figures. | DED card and tables at every size first. | 90 |
| 42 | A drawn icon set for the rail. | Design work. | — |
| 43 | Command: a one-line note that the campaign refills squadron stores (brief 7.1 #10). | Command's own review. | 10 |
| 44 | Update badge to the rail's foot on wide screens. | Cosmetic. | 15 |

**Order tonight.** 1 (data), then 2 + 3 + 4 + 15's key (one pass over the Mission chrome), 5 + 6 + 7 + 8 + 9 (the look, five small edits in three files), 10 + 11 + 12 (the pages), 13, 14, 16. Then P2 in the order listed.

---

## 4. No-feature-lost check

Each structural change, what moved, and where every function it touched now lives.

| Change | Function | Before | After | Still reachable by |
|---|---|---|---|---|
| #2 One bar | Link state and tap to Setup | Status strip lamp and word | Bar's LINK lamp cell | Same tap; Home lamp |
| | BMS state | Sub-line | Bar's BMS lamp word (OFF / 2D / 3D) | Home lamp |
| | Theater name | Sub-line | Home lamp; Reference picker | — |
| | "AWACS feed n" | Sub-line | Home's Live traffic lamp; Map notice | — |
| | Zulu clock | Strip, in 3D | Bar, in 3D | — |
| | Source line and populate errors | Mode row | Plan bar in full; Brief/Fly: under the mouse on the tag and on Home; a populate error shows as a red line under the bar on every group, as now | — |
| | Offline reason | Sub-line in red | A red line under the bar | — |
| #3 Tag not a door in Fly | Open Plan from Fly | Tap the mode line | Rail → Plan (one press) | — |
| #4 Window keys | Pin | Mission header | Rail top | Tray; unchanged shortcut |
| | Full screen | Rail and header | Rail; F11 | — |
| | Server page | Rail and header | Rail foot; tray | — |
| | On a page with no rail (full screen, focus, MFD full page) | Header keys were hidden there too | Escape / F11 as now | — |
| #6 Option keys | Every chip's function | `HudChip` | Same call sites, new drawing | — |
| #7 Layers bar | Every layer, style, jet look, MAG/TRUE, fold | Framed buttons | Same items, lamp and label | Kneeboard ⋯ menu unchanged |
| #10 Weather maker | The generator, its restore line, per-theater settings | Brief → Weather, second page; link from Plan | Plan → Weather maker | `MissionTabRequest` to `WXMAKE`; rail shortcut Wx opens Brief → Weather (reading) |
| | Mission weather | Brief → Weather, first page | Brief → Weather | MAP › on the Weather cards |
| | `weather_tab_page` pref | Chose the page | Read once to pick the tab on first run, then unused | — |
| #11 Cockpit pages | In the cockpit / HTML Briefing / EZBoards tables views, F-16 / F-15C switch, viewer | Plan → Kneeboards top | Brief → Cockpit pages **and** Plan → Kneeboards top | Dashboard's Kneeboards card; rail shortcut Boards |
| #12 Screenshots | Grid, viewer, select, share, download, delete | Brief link key | Files → Screenshots place; Home "After the flight"; route `media` unchanged | `?route=media` |
| #13 Theater follows BMS | Choose any theater for Reference | Picker; Home's Default theater | Picker with "Pin another theater"; Home row | Unlinked devices: as before |
| #14 Sortie list | Next-step keys (BMS settings, Open the Planner, How ›, Open the Dashboard, Read the briefing) | One at a time | Each on its own line of the list | Lamps still open their fix |
| #15 Search key | Global search | Home; Reference bar | Also the Mission bar | — |
| | Rail shortcuts | Nine | Twelve (thirteen with AWACS) | Setup → Preferences |
| #17 VR boards | Board list, Configure, Copy address, Copy every address, Preview, PEN | Plan → Kneeboards foot | Setup → VR boards | Pointer line on Plan → Kneeboards |
| #18 Home | Doors' page jumps | Three door plates with chips | GO TO row (phones); rail and bar keys (wide) | — |
| | About row, data credit | Home foot | Unchanged | Setup → Help |
| #19 Dashboard | Customize, presets, S/M/L, five pages, focus | Two rows and a sentence | One row; the same edit mode | — |
| #20 Taxi keys | Turn left / right, + / −, Night chart, My jet | On the chart / in the pill rows | Behind "⋯" by finger under 600 dp; unchanged elsewhere | Pinch, twist; N corner |
| #21 Source switch | Switch mode from Plan and Setup | One press | Two presses within 4 s | Planner locked pane's key (also two presses) |
| #26 Icons | — | — | Drawing only | — |
| #32 Switches | Every setting | Material switch | Two-position switch | — |
| Rename Cockpit → Handbook | Every handbook page | Reference → Cockpit | Reference → Handbook; routes unchanged (`cockpit`, `hotas/…`, `checklists`, `comms`, `harm`, `tools`, `bullseye`, `favorites`, `galley`) | Home tiles; search |

Not changed by anything above: the Planner's pages and windows, every map's drawing, paper skins, VR board drawing, Command's workspace, the server page's structure, every route, every pref except the two added (`theater_follow`, Fly text size) and the one retired in use (`weather_tab_page`).
