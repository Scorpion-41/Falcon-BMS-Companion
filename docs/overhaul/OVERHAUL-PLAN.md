# BMS Companion overhaul plan

Written 2026-12-06 from the code as it stands in the working tree (1.4.4 plus the uncommitted 1.4.5 work).
Paths are relative to the repo root; `A/` stands for `app/src/main/java/com/bmscompanion/app/`.

**The plan in five sentences.**
The Mission section's eleven tabs become three rail sections that follow a sortie: **Plan**, **Brief**, **Fly**.
Cockpit merges into Reference, and Media and Config move under the sections they serve, so the rail drops from eight entries to six (seven on the PC, with Command).
Home stops being a tile menu and becomes a ready room: status lamps, the one next step, and three doors.
Setup's single scroll of about 25 cards becomes four pages.
The look changes from rounded navy cards to a night-lit instrument panel: olive-black ground, square plates, engraved condensed legends, lamps for state.

Nothing is removed. No feature screen is rewritten: the Planner pages, the Taxi charts, the maps and the Command editor are untouched inside.

---

## 1. Audit

### 1.1 What lives where today

| Place | What it holds | Code |
|---|---|---|
| **Rail / bottom bar** (8 entries: Home, Mission, Command*, Reference, Cockpit, Media, Setup, Config*) | Section switching, rail shortcuts, PC window controls (Full screen, Server) | `A/ui/AppRoot.kt` (`allTabs`, `tabOwner`, `onTab`), `A/ui/RailShortcuts.kt` |
| **Home** | Hero picture, search-everything, default theater, "Live mission" door, six Reference tiles, six Cockpit tiles, About row, data credit | `A/ui/screens/Browse.kt` (`HomeScreen`, `TileGrid`, `cockpitTiles`) |
| **Mission** chrome | Header (title, link lamp, BMS state, zulu; PC adds pin, full screen, server), source bar (EZBoards / WDP switch and source line), tab strip | three `MissionScreen.kt` copies, `MissionTabs.kt` (`MissionStatus`, `MissionTabStrip`), `MissionSource.kt` (`MissionSourceBar`) |
| **Mission** tabs (up to 11) | Dashboard, Map, Taxi, AWACS*, Briefing, Comms, Radio*, Kneeboards, Weather, Planner, Files* | `MissionTabs.kt` (`MissionTab`, `MissionTabContent`) |
| Kneeboards page | Viewing (cockpit pages, HTML Briefing, EZBoards tables), EZBoards generate, Upd Kneeboard, Noteboard, HTML Briefing run, VR boards (PC), "which kneeboard" explainer | `MissionBoards.kt`, `KneeboardViewer.kt`, `MissionBoardsUpd.kt`, desktop `MissionVrBoards.kt` |
| Weather page | Mission weather (read only) and Make weather (writes `.fmap`) | `editor/WeatherEditor.kt`, `MissionWeatherView.kt` |
| Planner | WDP pages (Map, DTC, DataCard, Performance, Attack, ATO Targets) and its own toolbar | `wdp/WdpScreen.kt` and the rest of `wdp/` |
| **Command** (PC) | Campaign editor | `desktop/.../ui/command/` |
| **Reference** | Airfields (with Navaids, Radio), Map, Threats, Arsenal, theater picker | `ReferenceScreen.kt`, `Airports.kt`, `Threats.kt`, `Arsenal.kt` |
| **Cockpit** | HOTAS F-16 and F-15C, Checklists, Comms & Brevity, Bullseye Trainer, Tools, HARM & RWR, Favorites | `Browse.kt` (`CockpitHubScreen`), `Cockpit.kt`, `Hotas.kt`, `Tools.kt`, `Bullseye.kt` |
| Only from Home | Encyclopedia, global Search, About | `Browse.kt`, `About.kt` |
| **Media** | BMS screenshots: grid, viewer, share, delete | `Media.kt` |
| **Setup** | 9 to 15 cards and 5 to 11 guide steps in one scroll | three `MissionSetup.kt` copies, `SetupScreen.kt`, `PcCards.kt` |
| **Config*** | Falcon BMS `.cfg` editor | `ConfigScreen.kt` |
| PC **server page** | Status tiles, connect devices and QR, checklist, BMS settings, activity, start-up, update | `desktop/.../ui/PcScreens.kt`, `PcCards.kt` |
| Browser `/kneeboard` | VR boards and the board layout | `A/ui/Kneeboard.kt`, `A/ui/board/VrBoard.kt` |

\* shown only on the PC, by opt-in, or while its data exists.

### 1.2 Main flows today

| Flow | Steps today | Where it hurts |
|---|---|---|
| First start on the PC | Server page or app → Home (tiles) → nothing says what to do → Setup, one long scroll | Home says nothing about state. The checklist is the fifth card of Setup. |
| Link a tablet | Install APK → Home → "Live mission" → empty Mission, "NOT CONNECTED" → tap the lamp or find Setup, the seventh rail entry → Find BMS PC | The first screen does not offer Connect. |
| Fly in EZBoards mode | PRINT in BMS → Mission → Briefing (tab 4 or 5) → Kneeboards (tab 7 or 8) → Dashboard, Map, Taxi in flight | Pre-flight and in-flight pages are interleaved in one scrolling strip. |
| Plan in WDP mode | Mission → switch the mode in the source bar → Planner (tab 10, greyed until then) → Open mission… → Save to DTC → Populate → Upd Kneeboard → Dashboard | The mode switch sits on every tab but matters only for planning. The Planner is the tenth tab. |
| Kneeboards and VR | Mission → Kneeboards: viewing, three makers, VR boards and an explainer on one page | Long page, but ordered. Left as it is. |
| Reference lookup | Home tile or Reference → page. HOTAS and checklists are another rail entry. Encyclopedia is reachable only from Home. | Two rail entries for "things I look up", plus a third way in. |
| Campaign editor | Rail → Command | Fine. |

### 1.3 Confusion points and redundancies

1. **Eleven peer tabs.** `MissionTab` mixes three jobs: preparing (Planner, Kneeboards, Make weather), reading (Briefing, Comms, Weather, Files) and flying (Dashboard, Map, Taxi, Radio, AWACS). `MissionTabStrip` scrolls sideways, so on a phone Planner and Files are off screen.
2. **Three rows of chrome** above every Mission page: header, `MissionSourceBar`, `MissionTabStrip`.
3. **The mode switch is on every tab.** `ModeSwitch` clears Planner leftovers silently (`ModeSwitchReset`). An action with that consequence is one stray tap away on the Dashboard in flight.
4. **Home is a second navigation.** `HomeScreen` repeats Reference and Cockpit as tiles, and `CockpitHubScreen` repeats six of them again. HARM & RWR and Favorites appear on both hubs. Encyclopedia has no home in the rail at all.
5. **Home does not know the app's state.** It never reads `MissionLink`. A new user sees the same page linked or not.
6. **Reference and Cockpit are one idea in two rail entries.** Both are lookup material that is not about the current flight.
7. **Setup is one scroll.** The desktop `MissionSetupPane` holds 15 cards and 11 guide steps in a two-column `Masonry`. Where a card lands depends on the window width.
8. **Settings are in three places:** Setup cards, the PC server page (`ServerScreen` repeats several cards), and the Planner's Options → Settings. The last is the Planner's own and stays.
9. **Media and Config are rail entries** for rarely used pages. A phone's bottom bar carries seven or eight items.
10. **"Setup" was a Mission tab once.** Texts still say "Setup → Mission pages" and "the Boards tab". They stay true enough after this plan; a wording sweep is listed for later.
11. **Visual noise.** Every card title has its own accent colour (`SectionCard(accent =)`), tiles have tinted gradients, and chips, tabs and buttons all look like rounded outlined pills, so nothing reads as the primary action.
12. **`TextFaint` is too dim.** It measures 3.5:1 on `Surface`, below the 4.5:1 that small text needs, and it is used for 11 and 12 sp notes.

---

## 2. Information architecture

### 2.1 Sections

| # | Section | Name on the rail | What it is for |
|---|---|---|---|
| 1 | Home | **Home** | Am I connected, what is the state, what do I do next |
| 2 | Mission › Plan | **Plan** | Prepare the sortie: the Planner, the kneeboards |
| 3 | Mission › Brief | **Brief** | Read the sortie: briefing, comms, weather, files |
| 4 | Mission › Fly | **Fly** | In the cockpit: dashboard, map, taxi, radio |
| 5 | Command (PC only) | **Command** | Edit campaigns and TEs |
| 6 | Reference | **Reference** | Look things up: airfields, threats, arsenal, cockpit handbook |
| 7 | Setup | **Setup** | Connection, Falcon BMS, preferences, help |

Plan, Brief and Fly are drawn as one bracketed group labelled **MISSION** on the rail. They share one route (`Routes.MISSION`) and one `MissionTab` enum, so the Mission section's state, MissionSync and every existing "Mission → …" sentence keep working.

A phone's bottom bar has six items: Home, Plan, Brief, Fly, Reference, Setup.

### 2.2 Every feature's home

| Section | Pages (in order) | Cross-links in |
|---|---|---|
| **Home** | Status lamps · Next step · Plan, Brief, Fly doors · Search everything · Default theater · Reference shortcuts · About and update | — |
| **Plan** | **Planner** (greyed in EZBoards mode, as now) · **Kneeboards** · link key **Make weather ›** | Home door, Brief and Fly's mode tag, `NotPopulatedPane`, Steps |
| | Above the pages, here only: the **EZBoards / WDP switch** and its source line | Setup › Preferences keeps `MissionSourceCard` |
| **Brief** | **Briefing** · **Comms** · **Weather** · **Files*** · link key **Screenshots ›** (the Media screen) | Home door, Dashboard cards' "MAP ›" |
| **Fly** | **Dashboard** · **Map** · **Taxi** · **Radio*** · **AWACS*** | Home door, rail shortcuts, Briefing's "show on map" |
| **Command** | Unchanged | — |
| **Reference** | **Airfields** · **Map** · **Threats** · **Arsenal** · **Cockpit** (HOTAS F-16, HOTAS F-15C, Checklists, Comms & Brevity, HARM & RWR, Encyclopedia, Tools, Bullseye Trainer, Favorites) | Home shortcuts, global search, `m/…` links from Mission |
| **Setup** | **Connection** · **Falcon BMS** (with **BMS config ›** when opted in) · **Preferences** · **Help** (guides, **About ›**) | Link lamp everywhere, Home's next step |

### 2.3 Reasoning and tradeoffs

- **Why split Mission by phase.** A pilot's question is "what am I doing now", and the three answers need different pages. Each strip then holds two to five pages and never scrolls.
- **Why one route underneath.** A real three-way split would mean hoisting `MissionTabContent`'s shared state, changing MissionSync's navigation keys and rewriting three `MissionScreen` copies. Grouping one enum gives the same result on screen with edits in two shared files.
- **Why the mode switch moves to Plan.** The mode answers "how do I prepare this mission". Brief and Fly show the mode as a tag that leads to Plan. The cost is one extra tap to switch from the Dashboard, which is the point.
- **Why Weather is in Brief.** It opens on Mission weather, which is read. Make weather keeps its switch on that page and gets a link key in Plan. One page cannot be in two groups without a new enum entry, and the enum is persisted by name.
- **Why Kneeboards is in Plan** although it opens on viewing: its makers are the reason to go there before a flight. In flight the Dashboard's kneeboard card and the VR boards do the viewing. The page's own order (viewing first) stays, as pilots asked for it.
- **Why Files and Screenshots are in Brief.** Both are material held on the BMS PC that a pilot reads or looks at outside the cockpit. Screenshots is the weakest fit in the plan. The alternative was a seventh rail entry for one page.
- **Why Cockpit becomes a Reference page** and not the other way round: Reference already has the page bar and the theater picker, and `CockpitHubScreen` is a tile grid that drops in as a fifth page.
- **Why the names Reference and Setup stay.** Guides, forum posts and many in-app sentences use them, and "SETUP" in running text also means BMS's own screen. Renaming buys little and risks a wide string sweep.
- **Why Command stays its own section.** It edits files, shows every side, and is PC only.

---

## 3. Workflow

### 3.1 First time

| Stage | What the user sees | Built from |
|---|---|---|
| **Onboarding** | Home shows **Get started** with three numbered lines: 1 Run BMS Companion on the PC that runs Falcon BMS, 2 Connect this device, 3 In BMS open the briefing and press PRINT. Each line carries a lamp that turns green by itself. Line 2 has the page's one primary button. On the BMS PC's own window line 2 reads "This PC reads Falcon BMS" and is green from the start. | `MissionLink.state`, `info.bms`, `info.briefing.available` |
| **Core task** | Once linked and printed, the panel becomes **Next step**: "CYBORG1 · OCA Strike · printed 11:56 — Read the briefing". The three doors are lit. | `info.briefing`, `info.mission` |
| **Results** | Brief → Briefing. In BMS's cockpit, Fly → Dashboard. | — |
| **Advanced** | Plan → the mode switch explains WDP mode in the Planner's locked pane, as today. Opt-ins sit in Setup › Preferences. Command is on the PC rail. | `PlannerLockedPane`, `OptInCard` |

### 3.2 Where actions and help sit

- **One primary action per screen**: a filled amber key. Home's next step, `NotPopulatedPane`'s Populate, `PlannerLockedPane`'s switch, Setup › Connection's Find BMS PC. Everything else is an outlined key.
- **Page actions** sit at the right end of the page strip (link keys) or in the page's own header. Section-level actions never sit inside a card.
- **Status** is always a lamp plus a word, top left of the section: LINKED, BMS IN 3D. A tap on the link lamp opens Setup › Connection.
- **Notes** are one line under the thing they explain, in `TextDim`. Longer text folds (`CollapsibleCard`) or lives in Setup › Help.
- **Help** has three homes: Setup › Help for the guides, the Planner's Guide button for the Planner, and one-line empty states that name the next press.
- **Dangerous or rare things** stay off until asked for (`OptInCard`): AWACS, Config, hostile contacts, VR pen, ICP keys.

### 3.3 Progressive disclosure

1. Home shows state and one step.
2. A door opens a section with two to five pages.
3. A page shows its content. Options fold or sit in the page's own bar, as the Map's side bar does.
4. Opt-ins and the PC's settings are in Setup.

### 3.4 Before and after

| Flow | Before | After |
|---|---|---|
| Link a tablet | Home → guess → Mission → empty → Setup (7th entry) → Find | Home → **Connect this device** → Find |
| Read the briefing | Mission → 5th tab of 10 | **Brief** (opens on Briefing) |
| In flight | Mission → Dashboard, with 10 tabs and the mode switch above it | **Fly**: 4 or 5 keys, no mode switch |
| WDP planning | Mission → switch → 10th tab | **Plan** → switch there → Planner is the first key |
| Make kneeboards | Mission → 8th tab | **Plan** → Kneeboards |
| HOTAS or a checklist | Rail → Cockpit | **Reference** → Cockpit |
| Encyclopedia | Home tile only | **Reference** → Cockpit → Encyclopedia, or Home search |
| Screenshots | Rail → Media | **Brief** → Screenshots › |
| BMS config | Rail → Config (after opt-in) | **Setup** → Falcon BMS → BMS config › |
| Find a setting | Setup, scroll about 25 cards | **Setup** → one of four pages |

---

## 4. Design system: "Panel"

**The idea.** The app is drawn as a night-lit instrument panel, not as a web dashboard.
The ground is the near-black of a cockpit under green flood lighting. Surfaces are flat plates with hairline edges. Legends are engraved condensed capitals. State is shown by lamps in the cockpit's own colour code: green go, amber caution or selected, red warning, cyan advisory.
The Mission map's side bar (1.4.4, `MapSideBar`: framed buttons, a lamp and a label, lit amber while on) already speaks this language. This plan extends it to the whole app.

How it differs from the two earlier looks:

| | Current | Rejected, 2 Nov | Panel |
|---|---|---|---|
| Ground | Navy black `#0A0F14` | Neutral graphite | Olive black `#0B0E0C` |
| Accents | Five hues, one per card | One green | The five hues kept, each with one meaning |
| Type | Roboto | IBM Plex, sentence case | Barlow, with Barlow Condensed capitals for legends |
| Shape | 10 to 16 dp rounded cards and pills | — | 3 and 4 dp plates and keys |
| Selection | Filled amber pill | — | Lit legend and an amber bar |
| Planner pages | WDP's own | Restyled dark | Untouched |

### 4.1 Palette

The screen skin in `A/ui/theme/Theme.kt`. The paper skins (`Paper`, `PaperNight`) and `HudOnLight` do not change.
**The maps keep today's inks**: the present `HudDark` values are kept as `MapDark` and used while `HudSkin.mapPass` is set, so no map symbol, label or ring changes colour.

| Token | Now | Panel | Used for | Contrast on `Surface` |
|---|---|---|---|---|
| `Bg` | `#0A0F14` | `#0B0E0C` | App ground, rail | — |
| `Surface` | `#111820` | `#131815` | Plates (cards, bars) | — |
| `Surface2` | `#16202A` | `#1B221D` | Inset fields, selected rows, keys | — |
| `Surface3` | `#1D2935` | `#252E28` | Pressed, hover, tag fills | — |
| `Outline` | `#2A3947` | `#38463D` | Hairlines, plate edges (decorative) | 1.8 |
| `OutlineStrong` (new) | — | `#5E6E63` | Edges of keys, fields, switches | about 3.3 (verify) |
| `Text` | `#E6EDF3` | `#ECEEE6` | Body, legends | 15.3 |
| `TextDim` | `#93A4B4` | `#A7B2A9` | Secondary text, idle keys | 8.2 |
| `TextFaint` | `#5E7082` | `#78867D` | Notes, disabled | 4.7 (was 3.5) |
| `Amber` | `#FFB547` | `#FFB21A` | Selected, primary key, caution | 10.0 |
| `Green` | `#5BE38A` | `#5FE38C` | OK, linked, live | 11.0 |
| `Cyan` | `#56C8F5` | `#5CCFE6` | Information, links, WDP mode | 9.9 |
| `Red` | `#FF5A5F` | `#FF645C` | Warning, hostile, error | 6.2 |
| `Blue` | `#4F8DFF` | `#74A2FF` | Friendly, secondary category | 7.1 |
| `Magenta` | `#E07BFF` | `#DB8FF2` | Tertiary category | 7.9 |
| `OnAccent` (new) | `#231500` | `#1A1200` | Legend on a filled amber key | 10.3 on `Amber` |

Rules:
- Text of 13 sp or less uses `Text`, `TextDim` or a hue. `TextFaint` is for notes of 12 sp and up on `Bg` or `Surface` only.
- A hue is never the only signal: a lamp always has a word beside it.
- Fills behind coloured text are that hue at 12 to 16 % alpha over `Surface`.
- Card titles stop choosing arbitrary accents (4.6).

### 4.2 Type

The fonts are already in the repo, under the SIL Open Font Licence: `bms2d/src/main/resources/fonts/` holds Barlow, Barlow Semi Condensed and Barlow Condensed with `OFL-Barlow.txt`.

| Role | Face | Weights | Where |
|---|---|---|---|
| Text | **Barlow** | 400, 500, 600 | Body and every `Text` without a style. Metrics are close to Roboto's, so the hundreds of fixed `fontSize` uses hold. |
| Titles | **Barlow Semi Condensed** | 600 | `titleLarge`, `titleMedium`, `titleSmall`, `headline*` |
| Legends | **Barlow Condensed** | 500, 600 | Capitals with tracking: section legends, page keys, rail labels, tags, button labels |
| Figures | Platform monospace tonight; **B612 Mono** in phase 9 | 400, 700 | Frequencies, times, coordinates, DED. B612 is the face Airbus commissioned for cockpit displays (OFL). |

The Planner's forms keep WDP's Arial (`WdpType`).

Scale, in sp (size / line height):

| Style | Value |
|---|---|
| `displaySmall` | Barlow Condensed 600, 32 / 36, capitals, tracking 0.5 |
| `headlineMedium` | Semi Condensed 600, 26 / 30 |
| `headlineSmall` | Semi Condensed 600, 22 / 26 |
| `titleLarge` | Semi Condensed 600, 20 / 24 |
| `titleMedium` | Semi Condensed 600, 17 / 22 |
| `titleSmall` | Semi Condensed 600, 15 / 20 |
| `bodyLarge` | Barlow 400, 16 / 24 (line height unchanged from today) |
| `bodyMedium` | Barlow 400, 14.5 / 20 |
| `bodySmall` | Barlow 400, 12.5 / 16 |
| `labelLarge` | Barlow Condensed 600, 15 / 20, tracking 0.6 |
| `labelMedium` | Barlow 500, 12.5 / 16 |
| `labelSmall` | Barlow Condensed 500, 12 / 16, tracking 0.8 |
| `LocalExtra.overline` | Barlow Condensed 600, 12.5, tracking 1.3, capitals |
| `LocalExtra.legend` (new) | Barlow Condensed 600, 14, tracking 0.9, capitals |
| `LocalExtra.mono`, `monoSmall` | Unchanged sizes, family `Mono` |

The families have no 700. `FontWeight.Bold` resolves to 600, which is intended.

Wasm has only the fonts it is given. The web entry point fetches the font files before the app is shown, as it already does for `SymbolsFallback.ttf`. That is about 0.8 MB, once, from the LAN.
One risk to check in the browser: glyphs Barlow lacks (▶ ✓ ☰ ▾) must still fall back to the symbols font. If they come out as boxes, leave `HudFonts.text` unset on the web only; the palette, shapes and layout still change there.

### 4.3 Shape, borders, elevation

| Element | Radius | Edge |
|---|---|---|
| Plate (card, sheet, dialog) | 4 dp | 1 dp `Outline` |
| Key (button, tab, chip, field) | 3 dp | 1 dp `OutlineStrong` idle; 1 dp `Amber` at 70 % when lit |
| Tag | 2 dp | None; a 14 % fill |
| Lamp | 8 × 8 dp, 2 dp radius | A ring of the same colour at 25 %, 2 dp out, while on |
| Thumbnail, picture | 2 dp | 1 dp `Outline` |

There are no shadows and no gradients. Depth comes from the three surface steps. A dialog or sheet is `Surface2` over a 60 % black scrim.

### 4.4 Spacing

A 4 dp grid: 4, 8, 12, 16, 24, 32.
- Page padding: 12 on a phone, 16 on a tablet or PC.
- Plate padding: 14.
- Gap between plates: 10.
- Key height: 36 by mouse, 44 by finger (`Platform.touchFirst`).
- Row height: at least 44 for anything tappable.

### 4.5 Icons

Keep `androidx.compose.material.icons` (filled). They are bundled on all three platforms, and a new icon set tonight is risk without payoff.
What changes is how they are used: 20 dp in keys and 22 dp on the rail, tinted `TextDim` when idle and the legend's colour when lit, never inside a coloured circle or a gradient tile.
Section icons: Home `Home`, Plan `EditNote`, Brief `Description`, Fly `Flight`, Command `Flag`, Reference `MenuBook`, Setup `Settings`.

### 4.6 Components

| Component | Panel style | Where to change |
|---|---|---|
| **Plate** (`SectionCard`, `CollapsibleCard`) | `Surface`, 4 dp, 1 dp `Outline`. Header row: an 8 dp lamp-square in the accent, the title as `LocalExtra.legend` in `Text`, the trailing slot, then a full-width 1 dp `Outline` rule. Body padding 14. The `accent` parameter now colours only the square, so the 100-odd call sites keep compiling and the page stops looking like a rainbow. Paper branch untouched. | `A/ui/components/Components.kt` |
| **Filled key** (primary) | `Amber` fill, `OnAccent` legend in Barlow Condensed 600 capitals, 3 dp | new `KeyButton` in `Components.kt`; `PaneEmpty`'s action |
| **Outlined key** | Transparent, 1 dp `OutlineStrong`, legend `Text`; hover `Surface3` | new `KeyOutlinedButton` |
| **Chip** (`HudChip`) | 3 dp. Idle: no fill, `OutlineStrong` edge, `TextDim`. Selected: `Amber` 14 % fill, amber edge and legend. | `Components.kt` |
| **Page key** (Mission strip, Reference bar, Setup pages) | 40 dp high, legend in capitals, icon 18 dp. Selected: `Text`-coloured legend, amber icon and a 2 dp amber bar along the bottom, `Surface2` fill. Idle: `TextDim`, no edge. Locked: `TextFaint` and a lock. The keys share one plate, divided by hairlines, like a row of OSBs. | new `PageKeys` in `Components.kt`; used by `MissionTabStrip`, `ReferenceBar`, `SetupScreen` |
| **Rail** | 76 dp wide, `Bg`. Item: icon 22 dp over a legend of 11.5 sp. Selected: amber icon and legend, a 3 dp amber bar at the rail's outer edge, `Surface2` plate. Plan, Brief and Fly sit in a 1 dp `Outline` bracket with the legend MISSION set into its top edge. | `A/ui/AppRoot.kt` |
| **Bottom bar** (phone) | 56 dp, `Surface`, a 1 dp rule on top, six items. Selected: amber, with a 2 dp bar on the top edge. | `AppRoot.kt` |
| **Top bar** (`BmsTopBar`) | A 52 dp row on `Bg`: back arrow, title as `titleLarge` in capitals, subtitle in `TextDim` 12.5 sp, actions, a 1 dp rule under it | `Components.kt` |
| **Mission status strip** (`MissionStatus`) | The group's name (PLAN, BRIEF, FLY) as the title, then lamp and word, then the status line | `MissionTabs.kt` |
| **List row** (`ListRow`) | Selected: a 3 dp amber bar at the left and `Surface2`; the title stays `Text` | `Components.kt` |
| **Group header** (`GroupHeader`) | Legend in `TextDim`, the count in mono, a rule under it | `Components.kt` |
| **Empty state** (`EmptyState`, `PaneEmpty`) | A centred plate of at most 440 dp: a grey lamp and a legend ("NO BRIEFING YET"), one sentence in `TextDim`, at most one filled key | `Components.kt`, `MissionTabs.kt` |
| **Search field** | `Surface2`, 3 dp, `OutlineStrong`; the focus edge is amber | `Components.kt` (`SearchInput`) |
| **Switch, checkbox, slider** | Material 3, coloured by the scheme: amber when on, `OutlineStrong` track | `schemeFor` in `Theme.kt` |

### 4.7 Accessibility

- All text pairs meet WCAG AA (table in 4.1). `TextFaint` rises from 3.5 to 4.7.
- Key and field edges are about 3:1 (`OutlineStrong`); verify the exact figure when the token is added.
- Tap targets are at least 44 dp by finger. The rail and bottom-bar items are 56 dp or more.
- Selection never relies on colour alone: a bar and a brighter legend accompany it.
- The link state is a lamp and a word.

### 4.8 Screen layouts

Widths: phone under 600 dp, tablet 600 to 839, wide (tablet sideways, PC, browser) 840 and up, by the existing `isMedium()` and `isWide()`.

**Home**
- Phone: one column. A header band of 72 dp ("BMS COMPANION", version, BMS version). Six status lamps in a 3 × 2 grid. The Next step plate. The three doors stacked, each a 64 dp row listing its pages. Search. Theater. Reference shortcuts as a row that scrolls sideways. About.
- Tablet: lamps in one row of six. Doors three across.
- Wide: content held to 1,100 dp. The left 60 % holds Next step and the doors. The right 40 % holds search, theater, Reference shortcuts and About.

**Plan**
- Chrome: the status strip, the mode row (switch and source line), then the page keys PLANNER, KNEEBOARDS and the link key MAKE WEATHER ›.
- Planner: its own shell as today (`WdpScreen.kt`). Its Full window button still hides the chrome (`WdpFocus`).
- Kneeboards: unchanged inside, viewing first.
- Phone: the page keys share the width; the link key goes under them.

**Brief**
- Chrome: the status strip, a slim mode line (the tag and the source line; a tap opens Plan), then the page keys BRIEFING, COMMS, WEATHER, FILES and the link key SCREENSHOTS ›.
- Pages unchanged inside: Briefing's masonry of plates, Comms, the two-page Weather, Files' sub-tabs.

**Fly**
- Chrome: the status strip, the slim mode line, then DASHBOARD, MAP, TAXI, RADIO, AWACS.
- Dashboard, Map and Taxi unchanged inside. Dashboard focus and the MFD full page still drop all chrome.
- Phone: five keys share the width, legends only (no icons), so nothing scrolls.

**Command** (PC): unchanged. It takes the palette and fonts through `Hud` and `MaterialTheme`. Check its dense tables once in Barlow.

**Reference**
- The bar: AIRFIELDS, MAP, THREATS, ARSENAL, COCKPIT as page keys, the theater picker beside them from 720 dp and under them below that, and a search icon that opens global search.
- The Cockpit page is the present tile grid as flat plates: icon at the left in `TextDim`, title, one line. Three across on a tablet, up to six wide, two on a phone.
- Detail screens are unchanged.

**Setup**
- `BmsTopBar`, then page keys CONNECTION, FALCON BMS, PREFERENCES, HELP. It opens on Connection while not linked, else on the page used last.
- Each page is the existing `Masonry` holding only its cards. A phone gets one column.

**PC server page**: unchanged in structure. It takes the palette and fonts.

**VR boards and the browser kneeboard**: unchanged (paper skins).

---

## 5. Implementation plan

Ranked by impact over risk. Phases 0 to 8 are tonight's scope. Each phase compiles on its own, so stop after any of them and still have a build.

After every phase run:

```
./gradlew :desktop:compileKotlin :web:compileKotlinWasmJs :app:compileDebugKotlin
```

Rules for the engineer:
- Work in the worktree only. Do not commit to `main`, and do not touch `docs/screenshots`.
- Do not edit `wdp/` beyond the two lines in phase 1, nor `ui/board/`, `Kneeboard.kt`, the map drawing files or `desktop/.../ui/command/`.
- No `LifecycleResumeEffect` in shared code. No Java 21 collection methods. Use `kotlin.*` only in shared files.
- Never copy a `Hud` colour into a top-level `val` or a `remember`.
- Edit files with the Edit tool or node, never PowerShell `Set-Content` (it mangles "·", "…" and "✓").

### Phase 0 — worktree and a build that installs beside the current one (15 min)

The working tree holds uncommitted 1.4.5 work, so branch from a snapshot of it, not from `HEAD`:

```
cd "/c/Projects/Falcon BMS Companion"
cp .git/index .git/overhaul-index
GIT_INDEX_FILE=.git/overhaul-index git add -A
TREE=$(GIT_INDEX_FILE=.git/overhaul-index git write-tree)
C=$(git commit-tree $TREE -p HEAD -m "snapshot: working tree before the overhaul")
git update-ref refs/checkpoints/2026-12-06-overhaul-base $C
git worktree add /c/Projects/bmsc-overhaul -b overhaul $C
rm .git/overhaul-index
cp local.properties /c/Projects/bmsc-overhaul/
```

A path without spaces also avoids the gradlew-from-bash problem.

- `app/build.gradle.kts`, `defaultConfig`: add `applicationIdSuffix = ".overhaul"`.
- `app/src/main/res/values/strings.xml`: `app_name` → `BMS Companion (overhaul)`. Both APKs then install side by side.
- `desktop/.../Main.kt`: append " — overhaul preview" to the window title.
- PC: ship the **portable zip only**, to `dist/overhaul/`. Do not install an MSI: it has the same UpgradeCode and would replace the installed copy.
- Both PC copies share `%APPDATA%\BMS Companion`, the port and the single-instance lock. The owner exits the current copy from the tray before starting the other. Say so in the hand-over note. The prefs this plan adds are additive, so the current build is unaffected by them.

### Phase 1 — palette and fonts (45 min; highest impact, low risk)

**`A/ui/theme/Theme.kt`**
1. `Skin`: add `outlineStrong: Color` and `onAccent: Color`. Fill them in all four skins: `Paper` `#8C8168` / `#FFFFFF`, `PaperNight` `#6A6252` / `#15120B`, `HudOnLight` `#69707A` / `#FFFFFF`.
2. Rename the present `HudDark` to `MapDark` with its values unchanged (`outlineStrong = #3E5163`, `onAccent = #231500`). Add `PanelDark` with the values of 4.1.
3. `HudSkin.current`: `mapPass -> if (mapLight) HudOnLight else MapDark`; `!board -> PanelDark`.
4. `Hud`: add `OutlineStrong` and `OnAccent` getters.
5. `schemeFor`, dark branch: `onPrimary = s.onAccent`, `outline = s.outlineStrong`, `outlineVariant = s.outline`.
6. Fonts:
   ```kotlin
   /** Set by each platform's entry point before the first composition; null = the platform's default face. */
   object HudFonts {
       var text: FontFamily? by mutableStateOf(null)
       var title: FontFamily? by mutableStateOf(null)
       var legend: FontFamily? by mutableStateOf(null)
       var mono: FontFamily? by mutableStateOf(null)
   }
   val Mono: FontFamily get() = HudFonts.mono ?: FontFamily.Monospace
   ```
   (`val Mono = FontFamily.Monospace` becomes that getter.)
7. Replace the private `typography` and `defaultExtra` vals with functions `screenTypography(text, title, legend)` and `screenExtra(legend)` that build the scale of 4.2. `ExtraStyles` gains `legend: TextStyle`; `paperExtra` gets `legend = overline`.
   In `BmsTheme`: `val typo = remember(board, HudFonts.text, HudFonts.title, HudFonts.legend) { … }`, and the same for the extra styles. Paper typography is unchanged.
   Every style of the screen typography must set `fontFamily` (text, title or legend), or `Text` without a style falls back to Roboto.
8. Add `shapes = Shapes(extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(3.dp), medium = RoundedCornerShape(4.dp), large = RoundedCornerShape(4.dp), extraLarge = RoundedCornerShape(6.dp))` to `MaterialTheme(...)` when not on a board. This squares menus, dialogs, chips and text fields.

**Font files.** Copy from `bms2d/src/main/resources/fonts/` to `app/src/main/assets/fonts/`: `Barlow-Regular`, `Barlow-Medium`, `Barlow-SemiBold`, `BarlowSemiCondensed-SemiBold`, `BarlowCondensed-Medium`, `BarlowCondensed-SemiBold` (all `.ttf`) and `OFL-Barlow.txt`.
That folder is Android's assets, is on the desktop classpath (`resources.srcDir("../app/src/main/assets")`), and should be served to the browser at `/assets/fonts/…`. Confirm the browser path first; if it is not served, copy the files to `web/src/wasmJsMain/resources/fonts/` and fetch `/fonts/…`.

**Entry points**
- `A/MainActivity.kt`, before `setContent`: build the families with `androidx.compose.ui.text.font.Font("fonts/Barlow-Regular.ttf", assets, FontWeight.Normal)` and so on, and set `HudFonts.text`, `title`, `legend`.
- `desktop/.../Main.kt`, in `main` beside the `WdpType` lines and before `SelfTest.run` (so the headless renders show the new look): `androidx.compose.ui.text.platform.Font(resource = "fonts/Barlow-Regular.ttf", weight = FontWeight.Normal)` and so on.
- `web/.../Main.kt`: beside `loadFallbackFont`, add `loadHudFonts()`. It fetches the six files with `httpBytes`, builds `FontFamily(Font("Barlow", bytes, FontWeight.Normal), …)` and sets `HudFonts`. Run it inside the same `LaunchedEffect`, before `ready = true`, under one `withTimeoutOrNull(6_000)`. A file that fails leaves that family null.

**Keep the Planner's type.** In `A/ui/screens/wdp/WdpForm.kt`:
- `wdpTextStyle()` (about line 2461): `fontFamily = WdpType.face ?: FontFamily.Default`, in place of `?: s.fontFamily`.
- The `LocalTextStyle.current.copy(` at about line 948 (`LocalWdpContent`): add `fontFamily = WdpType.face ?: FontFamily.Default`.
- Check `shellType` in `WdpScreen.kt`. If it copies `LocalTextStyle`, it takes Barlow. That is wanted for the shell (the toolbar is ours and measures its own words), but run `--planneroutcome shell <outDir>` to confirm the toolbar still fits.

Check: `--docshots <copy> <out> planner:DATACARD` and compare with a render from before. The page must be pixel-equal inside the form.

### Phase 2 — shared components (45 min; high impact, low risk)

All in **`A/ui/components/Components.kt`**. Signatures do not change.

1. `SectionCard`, screen branch: the plate of 4.6. Replace the 3 × 14 accent bar with an 8 dp square (`RoundedCornerShape(2.dp)`) in `accent`. Title: `LocalExtra.current.legend`, colour `Hud.Text`. After the header: a 1 dp `Hud.Outline` box in place of the 12 dp spacer, then 10 dp. Shape `RoundedCornerShape(4.dp)`, border `Hud.Outline` at full alpha, padding 14.
2. `CollapsibleCard`: the same plate and square. Title `titleSmall`. When open, a rule under the header.
3. `HudChip`: `shape = RoundedCornerShape(3.dp)`, `containerColor = Color.Transparent` on screen, `labelColor = Hud.TextDim`, `borderColor = Hud.OutlineStrong`, selected fill `Hud.Amber` at 14 %.
4. `BmsTopBar`: replace `TopAppBar` with a `Column { Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp)) { … }; rule }`. Back `IconButton` when `onBack != null`, else a 12 dp spacer. Title `titleLarge` in capitals (`uppercase(Locale.US)`) with the subtitle under it, `weight(1f)`. Then `actions()`. AppRoot already pads for the status bar. On paper keep the title's case.
5. `ListRow`: selected = `Hud.Surface2` background with `drawBehind` painting a 3 dp amber bar at the left. Title colour `Hud.Text`.
6. `GroupHeader`: colour `Hud.TextDim`; add a 1 dp rule under it.
7. `EmptyState`: the centred plate of 4.6 (a grey lamp, the text as body in `TextDim`).
8. `SearchInput`: container `Hud.Surface2`, shape 3 dp, idle edge `OutlineStrong`, focus edge `Amber`.
9. `Thumb`: 2 dp radius.
10. New, at the end of the file:
    - `Lamp(color: Color, on: Boolean = true, modifier)`: the 8 dp lamp of 4.3 (`Hud.TextFaint`, no ring, when off).
    - `KeyButton(onClick, modifier, enabled, colors, contentPadding, content)` and `KeyOutlinedButton(…)`: thin wrappers over Material 3 `Button` and `OutlinedButton` with `shape = RoundedCornerShape(3.dp)`. Keep the Material parameter names and order so call sites can switch by a rename. The content is wrapped in `ProvideTextStyle(MaterialTheme.typography.labelLarge)`.
    - `PageKeys(items: List<PageKey>, modifier, equalWidths: Boolean, trailing: @Composable RowScope.() -> Unit = {})`, with `class PageKey(val label: String, val icon: ImageVector?, val selected: Boolean, val locked: Boolean = false, val onClick: () -> Unit)`. One `Surface` plate holding a `Row`; each key 40 dp high (44 with `Platform.touchFirst`); a 1 dp `Outline` divider between keys; the selected key drawn as 4.6. `equalWidths` gives each key `weight(1f)`; otherwise keys wrap their content and the row scrolls sideways as a fallback. Legends are `maxLines = 1, softWrap = false`.

**`A/ui/screens/mission/MissionTabs.kt`**: `PaneEmpty` uses the same plate; its action becomes `KeyButton`.

### Phase 3 — the three Mission sections (90 min; highest impact, medium risk)

**`A/ui/screens/mission/MissionTabs.kt`**

1. After `enum class MissionTab`:
   ```kotlin
   /** The three parts of a sortie the rail shows. A grouping of [MissionTab] only: one route, one enum, one saved tab. */
   enum class MissionGroup(val label: String, val icon: ImageVector, val all: List<MissionTab>) {
       PLAN("Plan", Icons.Default.EditNote, listOf(MissionTab.PLANNER, MissionTab.BOARDS)),
       BRIEF("Brief", Icons.Default.Description, listOf(MissionTab.BRIEF, MissionTab.COMMS, MissionTab.WEATHER, MissionTab.FILES)),
       FLY("Fly", Icons.Default.Flight, listOf(MissionTab.DASH, MissionTab.MAP, MissionTab.TAXI, MissionTab.RADIO, MissionTab.AWACS));

       /** The pages shown now (AWACS, Radio and Files follow their prefs). */
       val tabs: List<MissionTab> get() = all.filter { it in missionTabs }

       companion object { fun of(t: MissionTab): MissionGroup = entries.first { t in it.all } }
   }
   ```
   Every `MissionTab` must be in exactly one group. Add a `require` in a `--selftest` line if cheap.
2. `MissionNav`, so the rail can see and set the open page:
   ```kotlin
   object MissionNav {
       private val holder = mutableStateOf(MissionTab.DASH)
       private var loaded = false

       /** The open Mission page; read once from the prefs, as rememberMissionTab did. */
       fun state(): MutableState<MissionTab> {
           if (!loaded) {
               loaded = true
               // the body of the old rememberMissionTab initialiser, the kneeboard rule included
           }
           return holder
       }

       val group: MissionGroup get() = MissionGroup.of(state().value)

       /** A rail press on a group: the page used last in it, else its first. */
       fun openGroup(g: MissionGroup, wdp: Boolean) {
           val last = Repo.getString("mission_last_" + g.name)
               ?.let { s -> MissionTab.entries.firstOrNull { it.name == s } }
               ?.takeIf { it in g.tabs }
           val t = last
               ?: if (g == MissionGroup.PLAN && !wdp) MissionTab.BOARDS else g.tabs.first()
           state().value = t
           saveMissionTab(t)
       }

       /** Set by AppRoot: opens a route from a link key (Screenshots). */
       var openRoute: ((String) -> Unit)? = null
   }
   ```
3. `rememberMissionTab()` becomes `= remember { MissionNav.state() }`. The three `MissionScreen` copies keep `var tab by rememberMissionTab()` unchanged.
4. `saveMissionTab(t)`: also `Repo.putString("mission_last_" + MissionGroup.of(t).name, t.name)`.
5. `MissionTabStrip(tab, onTab)`: rewrite the body.
   ```kotlin
   val g = MissionGroup.of(tab)
   val phone = !isMedium()
   val keys = g.tabs.map { t ->
       PageKey(
           t.label.uppercase(Locale.US), if (phone) null else t.icon, t == tab,
           locked = t == MissionTab.PLANNER && plannerLocked,
       ) { onTab(t) }
   }
   // link keys: PLAN "MAKE WEATHER ›"  -> WeatherTabPage.show(false); onTab(MissionTab.WEATHER)
   //            BRIEF "SCREENSHOTS ›"  -> MissionNav.openRoute?.invoke(Routes.MEDIA)
   ```
   Lay out as `PageKeys(keys, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), equalWidths = phone) { links }`. On a phone the link key goes on a line of its own under the keys, right-aligned, in `TextDim`.
6. `MissionStatus`: the title `Text("MISSION", …)` becomes `Text(MissionNav.group.label.uppercase(Locale.US), style = titleLarge, …)`. Replace the round dot with `Lamp(dot)`.
7. `missionViewTabs`, `kneeboardMissionTabs` and `MissionTabContent` are unchanged. `MissionTabRequest`, `RailShortcuts`, `showOnMap` and `NotPopulatedPane`'s "Open the Planner" keep working: they set a tab, and the group follows from it.

**`A/ui/screens/mission/MissionSource.kt`**

8. `MissionSourceBar`: after the existing early returns, branch on `MissionNav.group`.
   - `PLAN`: today's body.
   - Otherwise: one slim row (`padding(start = 12.dp, end = 10.dp, bottom = 2.dp)`): `ModeTag(src.mode)`, 8 dp, the source line in 11.5 sp `TextDim` on one line. The whole row is clickable → `MissionNav.openGroup(MissionGroup.PLAN, src.wdp)`. Keep the red error line under it.
9. Restyle `ModeSwitch`'s shape to 3 dp. Do not change its words.

**`A/data/mission/MissionSync.kt`**: add `mission_last_` (prefix) and `setup_page` to the `MissionPrefs` exclusion list. They are each device's own.

**`A/ui/AppRoot.kt`**

10. Replace `Tab` and `allTabs`:
    ```kotlin
    private data class Tab(
        val key: String, val route: String, val label: String, val icon: ImageVector,
        val group: MissionGroup? = null,
    )

    private val allTabs = listOf(
        Tab("home", Routes.HOME, "Home", Icons.Default.Home),
        Tab("plan", Routes.MISSION, "Plan", MissionGroup.PLAN.icon, MissionGroup.PLAN),
        Tab("brief", Routes.MISSION, "Brief", MissionGroup.BRIEF.icon, MissionGroup.BRIEF),
        Tab("fly", Routes.MISSION, "Fly", MissionGroup.FLY.icon, MissionGroup.FLY),
        Tab("command", Routes.COMMAND, "Command", Icons.Default.Flag),
        Tab("reference", Routes.REFERENCE, "Reference", Icons.Default.MenuBook),
        Tab("setup", Routes.SETUP, "Setup", Icons.Default.Settings),
    )
    ```
    The `tabs` filter keeps only the Command rule (Config and Media are no longer entries).
11. `tabOwner`: `hotas`, `checklists`, `checklist`, `comms`, `bullseye`, `tools`, `cockpit`, `favorites`, `search`, `galley` → `Routes.REFERENCE`; `media` → `Routes.MISSION`; `config`, `about` → `Routes.SETUP`.
12. Current section:
    ```kotlin
    val ownerRoute = allTabs.firstOrNull { it.route == head }?.route ?: tabOwner[head] ?: Routes.HOME
    // the Media screen belongs to Brief whatever page Mission was on
    val missionGroup = if (head == "media") MissionGroup.BRIEF else MissionNav.group
    val currentKey = if (ownerRoute == Routes.MISSION) missionGroup.name.lowercase()
                     else tabs.first { it.route == ownerRoute }.key
    ```
    `MissionNav.group` reads Compose state, so the rail follows a page change made inside Mission.
13. `onTab` keeps its three branches but takes the `Tab`:
    - Compare `t.key == currentKey` where it compared routes.
    - For a Mission tab that is not current, call `MissionNav.openGroup(t.group!!, info.wdpMode)` first. Collect `MissionLink.info` in `AppRoot` for that.
    - When moving between two Mission groups (`ownerRoute == Routes.MISSION` and `head == Routes.MISSION`), call `openGroup` and do not navigate. From a sub-route (`m/…`, `media`), call `openGroup`, then `nav.popBackStack(Routes.MISSION, false)`.
    - Keep **one navigate per press** (the gotcha in CLAUDE.md).
14. `MissionSyncWatcher(ownerRoute == Routes.MISSION) { onTab(allTabs.first { it.key == currentKey … }) }`: keep its meaning, "open the Mission section". Navigate to `Routes.MISSION` without calling `openGroup`, because the sync has already requested its page.
15. `SideEffect { MissionNav.openRoute = { nav.go(it) } }`.
16. `kneeSections`: build from a fixed legacy list so VR boards do not change: `Tab("mission", Routes.MISSION, "Mission", Icons.Default.MyLocation)`, Reference, and `Tab("cockpit", Routes.COCKPIT, "Cockpit", Icons.Default.Speed)`. `current` for `KneeboardFrame` is the owner route as before. Keep `composable(Routes.COCKPIT)`, `Routes.MEDIA` and `Routes.CONFIG` registered.
17. Replace `NavigationRail` and `NavigationRailItem` with a plain `Column(Modifier.width(76.dp).fillMaxHeight().background(Hud.Bg))`. Keep the `railTop` and `railBottom` slots, the centred scrolling column and `RailShortcutItems`. A private `RailItem(tab, selected, onClick)` draws 4.6's rail item. Draw the three Mission tabs inside one `Column` with `border(1.dp, Hud.Outline, RoundedCornerShape(4.dp))` and a small "MISSION" legend (10.5 sp, `TextFaint`) above it.
18. Replace `NavigationBar` with a `Row` of `weight(1f)` items, 56 dp plus the bottom inset (`windowInsetsPadding(noKeyboard.only(Horizontal + Bottom))`), styled as 4.6. Command is PC only and the PC is never under 600 dp wide in practice. If it is, the row still fits seven items at 51 dp each.

**The three `MissionScreen.kt` copies**: no change is needed. If time allows, a cosmetic one: the desktop copy's three `IconButton`s tinted as rail icons.

Checks: `--docshots <copy> <out> dash map brief boards planner:DTC`, rapid rail clicks in the browser build (the NavBackStackEntry gotcha), `--syncstatetest out.txt` (navigation on activation still works), `--planneroutcome shell`.

### Phase 4 — Reference takes Cockpit; Media and Config move (30 min; medium impact, low risk)

**`A/ui/screens/ReferenceScreen.kt`**
- `ReferenceTab`: add `COCKPIT("cockpit", "Cockpit", Icons.Default.Speed)` last.
- `ReferenceScreen`: `ReferenceTab.COCKPIT -> CockpitPage(nav)`.
- `ReferenceBar`: draw the five with `PageKeys` (equal widths under 720 dp, the theater picker under them; one row with the picker from 720 dp). Add a search `IconButton` → `nav.go(Routes.search())`. The bar needs `nav`: pass an `onSearch` lambda.

**`A/ui/screens/Browse.kt`**
- Extract the tile grid of `CockpitHubScreen` into `@Composable fun CockpitPage(nav)`: `cockpitTiles(best)` plus HARM & RWR, Encyclopedia (`Routes.ENCY`), Favorites. `CockpitHubScreen` stays, as `BmsTopBar` + `CockpitPage`, for the kneeboard and old links.
- `TileGrid`: the flat plate of 4.8. `Surface`, 4 dp, 1 dp `Outline`, height 84 dp, a `Row` with the icon (22 dp, `t.color`) at the left and the title and subtitle to its right. No gradient.

**`A/ui/screens/Media.kt`**: give `MediaScreen`'s top bar a back arrow (`onBack = { nav.popBackStack() }`) when it is not a rail section, which is now always. Title "Screenshots".

**Config**: no change to `ConfigScreen` except a back arrow in its header if it has none. Its entry point comes in phase 6.

### Phase 5 — Home becomes the ready room (60 min; high impact, low risk: one function)

**`A/ui/screens/Browse.kt`**, `HomeScreen`: rewrite the body.

```kotlin
// keep the link polled while Home shows (Media.kt's KeepPolling pattern; DisposableEffect, not LifecycleResumeEffect)
DisposableEffect(Unit) { MissionLink.acquire(); onDispose { MissionLink.release() } }
val state by MissionLink.state.collectAsState()
val info by MissionLink.info.collectAsState()
```

Blocks, top to bottom, inside `ContentColumn(maxWidth = 1100.dp)`:

1. **Header band**, 72 dp: "FALCON BMS" overline in `Green`, "BMS COMPANION" as `displaySmall`, then version · BMS version · theater count (the present third line). No picture. The `UpdateBadge` sits at the right.
2. **`StatusBoard`** (new private composable): six `StatusLamp(legend, word, color, onClick)` cells in a `SectionCard` without a title. Three per row under 600 dp, six in a row above.

   | Legend | Word and colour | Tap |
   |---|---|---|
   | PC LINK | `Online` → "LINKED" green · `Connecting` → amber · `Offline` → "NO LINK" red · `Idle` → "NOT SET UP" off | Setup |
   | FALCON BMS | `bms.flying` → "IN 3D" green · `running` → "RUNNING" green · `installed` → "NOT RUNNING" amber · else "NOT FOUND" red | Setup |
   | BRIEFING | `briefing.available` → "PRINTED " + (`generated` or "") green · else "NOT PRINTED" amber. In WDP mode: "POPULATED" green or "NOT POPULATED" amber, from `mission.populated` | Brief |
   | CARTRIDGE | `briefing.dtcModified > 0` → "SAVED" green · else "NOT SAVED" off | Plan |
   | LIVE FEED | `tacview.connected` → "ON · n" green · `enabled` → "WAITING" amber · else "OFF" off | Setup |
   | KNEEBOARDS | `ezBoards.running` → "MAKING…" amber · `lastRun?.ok == true` → "MADE" green · `ezBoards.configured` → "READY" off · else "NOT SET UP" off. Check `EzRun`'s field names. | Plan, on Kneeboards |

   When `info == null`, every cell but PC LINK is off with "—".
3. **`NextStep`** (new): a plate with the legend NEXT STEP, one sentence and at most one `KeyButton`. First match wins:

   | Condition | Sentence | Key |
   |---|---|---|
   | `state` is `Idle` | "Connect this device to BMS Companion on the PC that runs Falcon BMS." On the PC: "Choose where Falcon BMS runs." | OPEN SETUP |
   | `Offline` | `state.reason` | OPEN SETUP |
   | `Connecting` | "Connecting to " + `MissionLink.host` | — |
   | `!info.bms.installed` | "The PC has not found Falcon BMS." | FALCON BMS SETTINGS |
   | WDP mode, `mission.populated == null` | "WDP mode: open your mission in the Planner, then Populate." | OPEN THE PLANNER |
   | EZBoards mode, `!briefing.available` | "In Falcon BMS, open the mission's briefing and press PRINT." | — (an outlined HOW › → Setup, Help) |
   | `info.bms.flying` | "You are in the cockpit." | OPEN THE DASHBOARD |
   | else | "Mission ready" + (`bms.callsign`, if any) + ". Read the briefing, then check the kneeboards." | READ THE BRIEFING |

   While `Idle` and never linked (`MissionLink.host == null`), show the **Get started** panel of 3.1 above it: three numbered lines with lamps.
4. **Doors**: three plates in a row (stacked on a phone), each `clickable` → `openMission(group)`. A legend with the group's icon (PLAN, BRIEF, FLY), one line ("Planner · Kneeboards", "Briefing · Comms · Weather · Files", "Dashboard · Map · Taxi · Radio"), and under it the pages as small text keys that jump straight to that page (`MissionTabRequest.open(tab); nav.go(Routes.MISSION)`). `openMission(g)` = `MissionNav.openGroup(g, info.wdpMode); nav.go(Routes.MISSION)`.
5. **Search** row (the present one, restyled as a `Surface2` field) and the **Default theater** row (unchanged).
6. **Reference shortcuts**: one row of small flat tiles that scrolls sideways: Airfields, Threats, Arsenal, Checklists, F-16 HOTAS, Tools, Favorites. Use the present `HubTile` data with `openAt`.
7. The **About** row (unchanged logic, plate style) and the data credit line.

`HubTile`, `cockpitTiles` and `TileGrid` stay; the Cockpit page uses them.

### Phase 6 — Setup in four pages (45 min; medium impact, low risk, three files)

**`A/ui/screens/SetupScreen.kt`**

```kotlin
enum class SetupPage(val label: String, val icon: ImageVector) {
    CONNECTION("Connection", Icons.Default.Wifi),
    BMS("Falcon BMS", Icons.Default.Flight),
    PREFS("Preferences", Icons.Default.Tune),
    HELP("Help", Icons.Default.HelpOutline),
}

object SetupNav {
    var page by mutableStateOf(
        SetupPage.entries.firstOrNull { it.name == Repo.getString("setup_page") } ?: SetupPage.CONNECTION
    )
    fun open(p: SetupPage) { page = p; Repo.putString("setup_page", p.name) }
}
```

`SetupScreen`: `BmsTopBar`, then `PageKeys` over `SetupPage.entries` (equal widths on a phone), then `MissionSetupPane(onConnected, SetupNav.page)`.
On first composition, if the link is not `Online`, show CONNECTION.

Two shared cards, defined here, for the entries that lost their rail place:
- `ConfigEntryCard(nav)`: shown on BMS only while `MissionTabPrefs.showConfig`. A plate "BMS CONFIG", one line ("Falcon BMS's own .cfg files, with a backup first"), and the key OPEN BMS CONFIG → `Routes.CONFIG`.
- `AboutEntryCard(nav)`: on HELP. Version, `UpdateDot`, and the key ABOUT AND UPDATES → `Routes.ABOUT`.

They need `nav`. Either pass it into the pane, or draw them in `SetupScreen` above the pane's scroll. The simpler way is to hold them in `SetupExtras.bms` and `SetupExtras.help` (composable lambdas set by `SetupScreen`) and call them from the panes at the top of their page.

**The three `MissionSetup.kt` copies**: the signature becomes `MissionSetupPane(onConnected: () -> Unit, page: SetupPage = SetupPage.CONNECTION)`. Wrap the existing calls, with no other change inside the cards:

| Page | Desktop | Android | Browser |
|---|---|---|---|
| CONNECTION | `DataSourceCard`, `PcStatusCard`, `RemoteConnectionCard` (remote), `ConnectDevicesCard` | `ConnectionCard`, `StatusCard` | The "Connected through a browser" card |
| BMS | `SetupExtras.bms`, `BmsInstallsCard`, `SetupChecklistCard` (local), `BmsSettingsCard` (local), `TheaterImportCard`, `MfdSetupCard`, `RadioLogCard` | `SetupExtras.bms`, `BmsInstallsCard`, `TheaterImportCard`, `MfdSetupCard`, `RadioLogCard` | The same as Android |
| PREFS | `MissionSourceCard`, `TabsCard`, `OptInCard`, `GraphicsCard`, `StartupCard` | `MissionSourceCard`, `TabsCard`, `OptInCard` | `MissionSourceCard`, `OptInCard` |
| HELP | `SetupExtras.help`, `GuideStep` 1 to 11 | `SetupExtras.help`, `GuideStep` 1 to 9 | `SetupExtras.help`, `GuideStep` 1 to 5 |

`GuideStep` in each copy: restyle as a plate with the number in a lamp-square. Six small private functions; change only the container.

Where the lamps and buttons send the user: Home's PC LINK → `SetupNav.open(CONNECTION)`; FALCON BMS and LIVE FEED → `BMS`; HOW › → `HELP`. `MissionStatus`'s `onSetup` → CONNECTION.

### Phase 7 — shape sweep and keys (30 min; visual consistency, scripted)

Run a node script over `A/ui/**` and `desktop/src/main/kotlin/**`, **excluding** `ui/screens/wdp/`, `ui/board/`, `ui/Kneeboard.kt`, `ui/components/AirfieldChart.kt`, `AirfieldDiagrams.kt`, `MapBase.kt`, `OwnJet.kt`, `RwrBadge.kt`, `ui/screens/Galley.kt`, `ui/screens/Bullseye.kt`, `ui/screens/mission/MissionMfd.kt`, `MissionFlight.kt` and `desktop/.../ui/command/`:

| Find | Replace with |
|---|---|
| `RoundedCornerShape(16.dp)`, `(14.dp)`, `(12.dp)` | `RoundedCornerShape(4.dp)` |
| `RoundedCornerShape(11.dp)`, `(10.dp)`, `(9.dp)`, `(8.dp)` | `RoundedCornerShape(3.dp)` |
| 7 dp and below | Left alone |
| `\bButton(` (the Material 3 call, not `fun`) | `com.bmscompanion.app.ui.components.KeyButton(` |
| `\bOutlinedButton(` | `com.bmscompanion.app.ui.components.KeyOutlinedButton(` |

That is about 300 radius edits and about 120 button edits.
`\b` keeps `IconButton`, `ActionButton`, `PopulateButton` and `RadioButton` out. Check the diff for `Button(` inside strings and comments, and compile.
A call that passes `shape =` already keeps its own.

### Phase 8 — verify and build (45 min)

1. Compile all three targets. Run `tools/check-apk-compat.ps1` on the APK.
2. Headless renders with a scratch `APPDATA` pointed at a copy of a BMS folder (never the install):
   `--docshots <copy> <out> <shots>` for Home, each Mission page, `planner:DTC`, `planner:DATACARD`, `route:reference` and `route:setup`. Take the Mission shot names from `DocShotsRender.kt`; the ones written in this plan's other phases are placeholders. Look at each picture.
3. `--planneroutcome shell <out>` and `--planneroutcome guide <out>`: the toolbar fits and the Guide's names hold. `--syncstatetest`. `--zoomtest` is not needed.
4. Browser: `rm -rf web/build/compileSync web/build/dist web/build/kotlin-webpack` before the build (the stale bundle gotcha). Then a headless Edge screenshot of `/?route=mission` and `/`. Look for boxes in place of ▶ ✓ ☰ (4.2's risk). Also open `/kneeboard/1` and confirm that the paper board is unchanged.
5. Phone layout: `--docshots` phone shots, or the emulator at 360 × 800. The six-item bottom bar and the five Fly keys must fit without clipping.
6. Build `assembleRelease` → `dist/overhaul/BMS-Companion-overhaul.apk`, and the portable zip → `dist/overhaul/`.
7. Add a short "Overhaul preview" section to the worktree's `CLAUDE.md`: `MissionGroup`, `MissionNav`, `HudFonts`, `SetupPage`, `PageKeys`, the `MapDark` rule.

### Later phases (not tonight)

| Phase | What | Why later |
|---|---|---|
| 9 | **B612 Mono** for `HudFonts.mono` (the files are on Google Fonts, `ofl/b612mono`; add the OFL text; credit on About) | Its advance width differs from Consolas and Droid Sans Mono. The DED card (26 columns) and the briefing tables need a look at every size first. |
| 10 | Merge the mode line into the header row of the three `MissionScreen` copies, for one row of chrome on Brief and Fly | Three platform files; cosmetic gain |
| 11 | Wording sweep: "Mission → Kneeboards" → "Plan → Kneeboards", "the Boards tab", "Setup → Mission pages" → "Setup → Preferences". Covers the guide steps, `PlannerGuideText.kt` (`GuideOutcome.kt`'s `NAMES`), the PDF guide and the README. | Strings quoted by checks and docs. The owner's rule is no docs until asked. |
| 12 | Per-page empty states with a lamp and the next press (Comms, Radio, Files, Taxi with no field) | Many small edits inside feature files |
| 13 | A "?" key on the Mission status strip that opens Setup › Help at that page's guide step | Needs anchors in three guide copies |
| 14 | The PC server page as a view of Home's status board, so there is one status surface | Changes `PcScreens.kt` behaviour |
| 15 | An icon set drawn for the app (rail and page keys) | Design work, not code |
| 16 | The Command section's own widgets (`CommandWidgets.kt`) aligned to the 3 dp keys | Its own look was approved separately |

---

## 6. Nothing removed: old place → new place

| Feature | Old place | New place |
|---|---|---|
| Search everything (and the galley easter egg) | Home | Home; the search icon on Reference's bar |
| Default theater picker | Home; Reference bar | The same |
| "Live mission" door | Home | Home's three doors and Next step |
| Update badge, dot and corner icon | Home, About row, top-right corner | The same; also Setup › Help |
| About (version, updates, credits, photo credits) | Home row | Home row; Setup › Help › About and updates |
| Mission link status, zulu | Mission header | The status strip of Plan, Brief and Fly; Home's status board |
| EZBoards / WDP switch | Every Mission tab; Setup card | Plan (above its pages); Setup › Preferences; a tag on Brief and Fly that leads to Plan |
| Source line, populate errors | Source bar | Plan in full; a slim line on Brief and Fly |
| Dashboard (cards, five pages, presets, focus, MFDs and full page, DED/PFL, RWR, flight tiles, picture, kneeboard card, fuel plan card, weather card, support) | Mission → Dashboard | Fly → Dashboard |
| Mission map (side bar, styles, BMS moving maps and chart, label size, airfield card, own jet, MAG/TRUE, sun, traffic and hostiles, SAMs) | Mission → Map | Fly → Map |
| Taxi (ground chart, routes, radio automation, Info box, turn, day/night, carrier decks) | Mission → Taxi | Fly → Taxi |
| Radio page and the radio strip under every page | Mission → Radio | Fly → Radio; the strip unchanged |
| AWACS page (opt-in) | Mission → AWACS | Fly → AWACS |
| Briefing (mission, airbases, flight plan, DTC settings, loadout and drag, fuel plan, target pictures, weather with sun and moon, support) | Mission → Briefing | Brief → Briefing |
| Comms (presets, ladder, TACAN, tankers) | Mission → Comms | Brief → Comms |
| Mission weather (fills, profile, time line) | Mission → Weather | Brief → Weather |
| Make weather (generator, restore line) | Mission → Weather → Make weather | Brief → Weather → Make weather; link key in Plan |
| Files (text, HTML, pictures, PDF) | Mission → Files | Brief → Files |
| Kneeboards viewing (cockpit pages, HTML Briefing, EZBoards tables, viewer) | Mission → Kneeboards | Plan → Kneeboards (same page); Dashboard card |
| EZBoards generate, auto on PRINT | Mission → Kneeboards | Plan → Kneeboards |
| Upd Kneeboard, Noteboard editor, chart to kneeboard | Mission → Kneeboards; Planner toolbar; chart viewer | Plan → Kneeboards; Planner toolbar; chart viewer |
| HTML Briefing run | Mission → Kneeboards | Plan → Kneeboards |
| VR boards configuration (PC) | Mission → Kneeboards | Plan → Kneeboards |
| "Which kneeboard is which" | Mission → Kneeboards | Plan → Kneeboards |
| Planner: Map, DTC, DataCard, Performance, Attack (Pop-up, HADB, TOSS), ATO Targets; Open mission, Pick a flight, Save to DTC, Populate, Upd Kneeboard, Steps, Guide, Options, Full window; file windows | Mission → Planner | Plan → Planner, untouched inside |
| Planner locked pane, Not populated pane | Mission | Plan → Planner; Brief and Fly pages |
| Kneeboard busy pill, ACMI reminders | Over every page; map | The same |
| Rail shortcuts | Rail; chosen in Setup | Rail; chosen in Setup › Preferences |
| Command (campaign editor) | Rail (PC) | Rail (PC), unchanged |
| Airfields (list, Navaids, Radio, detail, Info box, charts, ground chart) | Reference → Airfields | The same |
| Reference map and its search | Reference → Map | The same |
| Threats (detail, ECM, RWR, in-game pictures) | Reference → Threats | The same |
| Arsenal (aircraft, stores, variants, carried by) | Reference → Arsenal | The same |
| HARM & RWR | Home tile; Cockpit hub | Reference → Cockpit; Home search |
| Encyclopedia | Home tile | Reference → Cockpit; Home search |
| Favorites | Home tile; Cockpit hub | Reference → Cockpit; Home shortcut |
| HOTAS F-16 and F-15C | Cockpit; Home | Reference → Cockpit; Home shortcut |
| Checklists | Cockpit; Home | Reference → Cockpit; Home shortcut |
| Comms & Brevity | Cockpit; Home | Reference → Cockpit |
| Bullseye Trainer | Cockpit; Home | Reference → Cockpit |
| Tools (wind triangle, ICP keypad, calculators) | Cockpit; Home; rail shortcut | Reference → Cockpit; Home shortcut; rail shortcut |
| Media (screenshots: grid, viewer, share, delete) | Rail → Media | Brief → Screenshots › |
| Config (BMS `.cfg` editor, opt-in) | Rail → Config | Setup › Falcon BMS → BMS config › |
| Where BMS runs, PC status, remote connection, connect devices and QR, firewall | Setup | Setup › Connection |
| BMS installs, checklist, BMS settings (folders, feed, EZBoards, ACMI), theaters import, MFD export, radio log | Setup | Setup › Falcon BMS |
| Mission source card, Mission pages (Files switch), opt-ins (AWACS, Config, hostiles, VR pen, ICP keys), graphics, start-up | Setup | Setup › Preferences |
| Guides and troubleshooting, error log | Setup | Setup › Help |
| PC server page, tray, F11, pin, UI zoom, start minimized | PC window | Unchanged |
| VR boards (`/kneeboard/<n>`), the browser kneeboard layout, paper skins | Browser | Unchanged; the ☰ still lists Mission, Reference, Cockpit |
| MissionSync and Planner sync between devices | Infrastructure | Unchanged; two new device-only prefs excluded |
| Routes and deep links (`--route`, `?route=`, `m/…`) | `AppRoot` | All kept registered |
