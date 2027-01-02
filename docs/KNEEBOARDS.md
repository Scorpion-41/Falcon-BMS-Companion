# Which kneeboard is which, and in what order to make them

Several different things are called "kneeboard" around Falcon BMS, and only one of them is the one you pull up inside
the cockpit. **BMS Companion makes that one**, and UOAF's HTML Briefing can write the same page files; each takes a
*snapshot* of the mission when it runs, so the order you do things in decides whether your kneeboard shows this flight
or the last one.

Who makes the cockpit pages depends on the Mission section's mode — the **BMS BRIEFING | PLANNER** switch in Plan (and
in Setup):

- **BMS briefing mode** (the default): the Mission section follows BMS's printed briefing, and BMS Companion makes the
  briefing's two pages at every PRINT — see *The briefing pages* below. **Upd Kneeboard** (Mission → Kneeboards) adds
  pages beside them: your **Noteboard** (notes and laser codes), target pictures, the route maps and the ground charts,
  never a page of the Planner's.
- **Planner mode**: the Mission section follows the Planner (Weapon Delivery Planner), and the Planner's **Upd
  Kneeboard** makes the pages. Nothing is made at PRINT, and the PC refuses **MAKE THE PAGES NOW** from any device
  (409), while your settings are kept for when you switch back. **Run HTML Briefing** is refused the same way, because
  html_brief's export writes pages 1-3 over the Planner's; the pages it already exported are still shown, on every
  device and the `EXPORTED` VR board.

Everything else — the VR boards, Map, Taxi, Briefing, Comms, Weather — works the same in both modes; only who writes
the cockpit pages differs.

## The briefing pages (1.5.1)

Two pages, made by the PC program itself, with nothing else to install:

- **Package & comms**, the left knee: the flight's times, the package with each flight's role, aircraft, times,
  intra-flight channel and A/A TACAN, your own flight (pilots, IFF, loadout, what the cartridge sets) and the comm
  ladder;
- **Steerpoints & weather**, the right knee: the flight plan with the minimum fuel at every steerpoint and Bingo and
  Joker, the cartridge's target steerpoints, the weather, the support aircraft and the ground threats the briefing
  names.

Every frequency and channel stands behind its radio's plate: **UHF** a filled one, **VHF** a framed one, so the two
differ without their colour too.

**When they are made**: at every PRINT (the switch *Make the pages when you press PRINT*, on until you turn it off), with
**MAKE THE PAGES NOW**, and again by themselves when a cartridge saved after the PRINT changes what they say, or when
you choose another look or page for the pages of this PRINT — never while you are in 3D, and never over what the Planner,
HTML Briefing or another tool has put on that page since (the card says so; **MAKE THE PAGES NOW** puts them back). A page that would come out the same is not written again.

**How they look** is chosen on Mission → Kneeboards in BMS briefing mode, with pictures of your own two pages in each
design (a sample briefing until the first PRINT); **PREVIEW** opens a design large without choosing it. The choice is
the PC's, so every device shows the same:

| Design | What it is |
|---|---|
| **Classic** (the default) | dark title bars over banded tables, everything in reading order |
| **Line-up card** | ruled boxes with their name up the side, large times, the radios grouped by phase |
| **By airfield** | departure, arrival and alternate side by side, a row per service |
| **Route line** | the route as a line of numbered points, the radios in the order you use them |
| **Plain** | black on white, the most print on the page, the ladder's notes too |

- **Paper**: light or dark. **Dark paper by itself on night missions** (on until you turn it off) takes the dark paper
  when at least half of the flight, take-off to landing, is in the dark: by the sunrise and sunset BMS prints in the
  briefing, else worked out for the take-off field and the mission's date. The page says which it is and why.
- **Kneeboard page**: 1 until you change it, 1 to 16. The F-16's page holds both; the F-15C, whose kneeboard is on the
  right leg only, gets them on that page and the next. Moved to another page, the page they leave gets BMS's own
  picture back (where the theater keeps BMS's originals).

They go into every folder a flyable jet of the theater reads its kneeboard from, F-16 and F-15C pages alike.

## Seeing them: the Kneeboards page

**Mission → Kneeboards** opens on **Kneeboards for this mission**, the kneeboards to look at, and under it **Making the
kneeboards** (the briefing pages in BMS briefing mode, Upd Kneeboard and Edit notes, HTML Briefing, the VR boards, and
this page's explanation, folded at the foot). The top section folds too, and each device remembers it. It has two views:

- **In the cockpit** (the default): what Falcon BMS will show on the kneeboard in 3D, read from the page files
  themselves — whoever wrote them (the briefing pages, Upd Kneeboard with its Noteboard, target pictures, maps and
  charts, html_brief, WDP, another tool, or nothing since BMS shipped them). The theater's pages in BMS's
  order, each page as its two halves side by side, the left knee's and the right knee's, with who made each half, what
  BMS Companion put there, and when the file was written. A page written since this mission began — the PRINT in
  BMS briefing mode; in Planner mode the Planner's open or Populate of the flight — is marked **this mission**; an older one
  **earlier mission**, greyed, because it is still what the cockpit shows. Pages that are BMS's own on both knees (the
  shipped checklists) are folded into one line, **Show pages …**. Where a theater has a `KoreaObj_HiRes` twin of a page,
  the twin is shown, as BMS shows it. A tap opens the half large: zoom and pan, a swipe or ← → through the halves in
  cockpit order (1L, 1R, 2L …), Escape to close. The view follows the files by itself while it is on screen.
- **HTML Briefing**: the document pages html_brief exported, with the line saying when the briefing has been printed
  since. Run HTML Briefing itself is under Making the kneeboards.

The Dashboard's **Kneeboards** card is the same In the cockpit view in small: one page at a time, its two halves, a
row of page numbers (this mission's in green, an earlier mission's in amber; BMS's own pages left out unless that is
all there is), a tap opening the large viewer.

## What they are

| What | Where you see it | What makes it | What it reads |
|---|---|---|---|
| **The cockpit kneeboard** | in the pit, on your knee | the three below | — |
| ‣ The briefing pages (1.5.1) | F-16 page 1, F-15C pages 1 and 2, or the page you choose | BMS Companion, at PRINT, with **MAKE THE PAGES NOW**, and again when a cartridge saved after the PRINT changes what they say (never in 3D), **in BMS briefing mode** | the **printed briefing**, your **cartridge** and the route BMS keeps beside the save |
| ‣ Upd Kneeboard | the pages you choose; by default the **Mission set**, Briefing and Weather on page 1, your DataCard on page 2 and Coordination Card on page 3 in Planner mode; **Browse picture…** puts a picture of your own on any half | the Planner's toolbar **in Planner mode**, and **Mission → Kneeboards → Upd Kneeboard in either mode** (1.4.1; in BMS briefing mode once the briefing pages are made for the PRINT) | in Planner mode what the Planner has open (before the Planner was first shown its pages are filled from BMS's own files, as the Planner fills them); in BMS briefing mode the Mission section's own mission, never the Planner's pages; your **Noteboard** as kept on the PC; the save's flight, the DTC page as it is (saved or not), the attack page; a picture is a `.jpg`, `.png`, `.bmp` or `.dds` on the BMS PC, read again at each print and drawn by the PC from the file |
| ‣ HTML Briefing | pages 1-3, when it exports | UOAF's HTML Briefing tool (a separate download; BMS Companion looks for it in `Tools\html_brief_win`), **in BMS briefing mode** (BMS Companion does not start it in Planner mode) | the **campaign save** (`.cam`) and your **cartridge** — *not* the printed briefing |
| **HTML Briefing pages** | BMS Companion → Kneeboards, the chart viewer, and the `EXPORTED` VR board | the same tool's export | as above |
| **BMS Companion VR boards** | OpenKneeboard, in the headset | this app, as web pages | live data, and the Mission section's mission (so they follow the mode) |
| **BMS Companion pages** | phone, tablet, browser, PC | this app | the same |

**How the cockpit pages work.** Falcon BMS shows the F-16's kneeboard from sixteen texture files, `7982.dds` to
`7997.dds`, in the `KoreaObj` folder the jet's pilot model reads. Most theaters have one such folder, some share
another theater's (EF2000 the Balkans', Korea TvT and Mideast Korea's). **Israel, OFM KTO and the six Korea 2012
theaters have two**: their newer F-16s (F-16CM-50, the ROKAF's…) read Korea's pages, the others (every Israeli F-16,
the F-16AM, F/A-18C, Mirage 2000…) the theater's own. Since 1.5.3 a page is written in both, each file in its own
format; Upd Kneeboard's window names the folders, and the theater one of them is shared with, where the page shows too.
Aircraft whose pilot model has no kneeboard (most F/A-18s, the EA-18G) show none. The left half of each
file is the left knee's page *n*, the right half the right knee's. BMS reads them **as you enter the cockpit**: a page
written while you are in it shows the next time you enter. Whichever tool wrote a page last is what you see. Upd
Kneeboard's window shows who made each page now (BMS, HTML Briefing, WDP, this app or another tool), worked out from
the file itself, and **Put BMS's page back** restores the page BMS ships. **The F-15C** (1.4.2) has its own sixteen files,
`1403.dds` to `1418.dds`, in the same folder; its pilot model carries a kneeboard on the right leg only, so each page
is the right half of its file. Upd Kneeboard's **F-16 | F-15C** switch plans and prints either, each with its own plan.

**None of them keeps a backup of a page** — the pages are made again at will. BMS Companion writes a page beside
itself first and then moves it into place, keeps the file's own format, and leaves the half you did not print exactly
as it was. It never creates a page file that does not exist.

**Which pages Upd Kneeboard uses.** Its window opens on the **Mission set**, laid for the mode the Mission section is
in. In **Planner mode** nothing is made at PRINT, so the Mission set takes the first pages: the Briefing (left knee) and
the Weather (right knee) on page 1, the DataCard on page 2 (both knees) and the Coordination Card on page 3. In **BMS
briefing mode** it leaves the page of the briefing pages alone and takes the next two: your **Noteboard** beside the
**Target pictures** (that half left as it is where the PC can draw none of the mission's targets, so the default never
holds a half it would refuse), then the **Route map** beside the **departure ground chart** — what the briefing pages
do not carry. The **Mission set** button lays the set of the mode you are in. A theater with fewer free pages gets the
first pairs that fit.

**In BMS briefing mode the window offers no page of the Planner's** — not the DataCard, the Coordination Card, the
Planner's Briefing and Weather pages, the target list, the Airport Schedule or the attack profile; they are not in the
menu at all, and the Planner is not touched. What it offers is drawn from the Mission section's own mission (the
printed briefing, the cartridge, BMS's route, the flight's fields): the two briefing pages, the Noteboards, Target
pictures, the two route maps, the departure, arrival and alternate ground charts, a chart, the radio presets, the
weather map, a picture of your own, Blank and Test. **The halves made at every PRINT are left to PRINT**: they show the
page as it is, open no menu and are never printed by this window, whatever a plan says; the window reads the pages again
when they are made while it is open. With *Make the pages when you press PRINT* off, no half is kept for them. **Each mode
keeps its own plan**: a Planner-mode plan (the Planner's pages on pages 1-3) is put aside in BMS briefing mode and comes
back as it was when you switch back.

The window always opens on its page table; a Noteboard's editor opens only when you choose a Noteboard for a half or
press **Edit notes…**. A plan you have not changed is laid again when an earlier version laid it in its older layout
or when its pages move, and the window says so; a plan you changed by hand is kept. **The plan is kept on the device
between launches**, as WDP keeps its kneeboard choices: a picture page you set once is still planned the next day.

**The other pages a half can be** (each half's own menu): the Briefing page and its Weather list, the Target list
(left: the steerpoints and target points; right: the threats, lines and weapon target points), the **Route map** and
the **Route map, dark** (the same map on the dark map style, light inks on a dark page, for a kneeboard in the sun's
glare), the Attack profile, the **Airport Schedule** (the DataCard's Apt Schedule: the flights leaving your field,
earliest first, your own in bold; a save's whole schedule, or with only a printed briefing the save that holds its
flight once found, else the briefing's own package), the departure, arrival and alternate ground charts, and
**Target pictures**: up to four of the mission's targets on a half page, each with its name, its part and how many,
in the two views the Briefing's Target pictures card shows (drawn by the PC from BMS's 3-D models, in the targeting
pod's look). The targets are the card's list, what was removed there left out and what was added there included.
Choosing the kind opens a list of the targets' vehicles, radars and buildings to tick, up to four; a half you have not
chosen for takes the next four in the list's order (the flight's targets, then each threat's launcher and main
radar), so a second Target pictures half carries on where the first stops, and follows the next mission's list. Your
choice is kept with the plan for the mission it was made for. A half is printed only when the PC has drawn every one
of its pictures; otherwise it is left as it is and the window says why.

**The Noteboard** (1.4.1): **Noteboard 1** and **Noteboard 2**, a page each, put together like a small Dashboard of
your own — blocks added, moved up and down and taken out: **Notes** (free text; a board with only an empty block of
notes is a blank page with its title), **Laser codes** (rows of a label and a four-digit code: your TGP and LST codes
filled in from the cartridge's `[Laser]` section where it has them, then #2, a buddy, any row you add), **Figures**
(joker, bingo, push time…), and the briefing's **Comm ladder** and **Steerpoints**, drawn from the mission when the
page is drawn. Choosing a Noteboard for a half opens its editor in place of the page table, with the page beside it as
it will print (on a phone, Edit and Preview take turns); **Edit notes…** under a Noteboard half's preview opens it
again, and **Mission → Kneeboards → Edit notes** opens it on its own, with nothing printed. The notes are kept on the
BMS PC (`%APPDATA%\BMS Companion\notes.json`, never in the BMS folder) for the flight they were written for, so every
device, the print and the VR **Notes** board show the same; **Keep for the next mission** carries them to the next
flight.

**Pictures of your own** (WDP's Browse Picture): **Browse picture…** opens the Open picture window on the BMS PC
(Windows' own on the PC, the PC's folders in a window on a phone or in a browser), then shows the picture as it will
fill a half page, with a page number, **← Insert left**, **Insert right →** and Cancel. A half's own menu has
**Picture…** for the same; a half that had a picture before keeps it when you give it another kind, and its
**Picture…** opens the chooser on that picture again. The picture is stretched over the whole half, as WDP stretches
it, and **the PC draws it from the file itself** at the page's full size (1024 × 2048 on a stock page), so a picture
made at that size keeps every pixel. It is read again when you print: a file moved or unreadable by then leaves its
half as it is, and the window says why. Two things differ from WDP on purpose: the picture covers the whole half
(WDP leaves a rim of one or two pixels of the old page), and what is transparent in it prints white (WDP lets the old
page show through).

What is read: `.jpg`, `.png` and `.bmp`, and a `.dds` in DXT1-DXT5 or any uncompressed layout (32-, 24- and 16-bit
colour, grey, alpha). A CMYK JPEG (the kind printing programs save) is refused with a sentence — save it as an RGB
JPEG or a PNG — and so are a `.dds` with a DirectX 10 header (BC7 and the rest), ATI1/ATI2 (BC4/BC5) or
floating-point pixels. A picture of more than 32 million pixels is read at a fraction of its size.

## The order that matters

**Weather comes first.** If you want weather of your own, choose it *and save it in BMS* before anything below reads
it. BMS flies a weather map the moment you pick it, but PRINT words the weather loaded at that moment, and the
Planner, **Populate from Planner** and **Upd Kneeboard** read the weather file BMS writes when it saves the mission
(`<save>.twx` beside the save, and under Map Model its own copy of the map, `<save>.fmap`). The weather step, in
either mode:

- **BMS Companion → Mission → Weather** (optional): pick the mission's theater, then **Save map** for one weather or
  **Save series** for weather that changes (start it at the mission's own day and hour with **Mission clock**). In
  multiplayer, on the host's PC.
- **In BMS**, with the campaign or TE loaded (a TE must have been saved once, or BMS says SAVE TE FIRST): **Weather**
  → **WEATHER** tab → **Weather Model: Map Model** → click **`BMSC <name>`** → **MAPS AUTO UPDATE** on for a series, off
  for a single map (with it on, BMS's own hourly maps take over within the hour) → **SAVE WTH** in a TE, then save the
  TE; in a campaign, save the campaign. Until then a campaign flies BMS's own four-type weather and reads no map.
  Saving the same map again on the Weather tab does not change a mission that already saved it: pick it and save
  again.

### In BMS briefing mode

1. **Your own weather**, if you want it, chosen and saved in BMS as above.
2. **Plan the mission in BMS** and press **SAVE** in the DTC window. This writes `User\Config\<callsign>.ini`, and
   everything below reads it.
3. **Press PRINT on the BMS briefing screen.** This writes `briefing.txt`, which is what the Mission section reads
   (its WEATHER block is BMS's forecast from the weather now loaded), and BMS Companion makes the briefing pages from
   it. Do this after steps 1 and 2, or the pages carry the old weather.
4. A DTC saved again after PRINT needs nothing pressed: the pages are made again when it changes what they say.
   **MAKE THE PAGES NOW** on Mission → Kneeboards makes them at any time.
5. **Upd Kneeboard** on Mission → Kneeboards (optional): your Noteboard, target pictures, the route map and the ground
   chart on the pages after them.
6. **Export in html_brief**, if you use it — it reads the save and the DTC, so it comes after every save. It writes
   pages 1-3 unless its own settings say otherwise: give it other pages, or move the briefing pages.
7. **Press TAKEOFF in BMS.** BMS Companion's own screens and VR boards follow the jet from here and need nothing
   pressed.

If you change the weather after PRINT, save it in BMS and PRINT again: until then the briefing,
its pages and the Mission section show the old weather while BMS flies the new.

**Coming from a mission planned in Planner mode?** BMS keeps lines, PPTs and nav offsets in the cartridge until something
overwrites them, and html_brief prints what is there. The PC takes out what the Planner saved by itself:
everything at the switch to BMS briefing mode, and what it saved for another flight at the PRINT of a new one (nothing to
press; docs/DATA-STORES.md, "Starting the next mission"). That happens at PRINT, so if the DTC was open in BMS
meanwhile, **LOAD** it before you SAVE it again, so the kneeboards carry only this mission's.

### In Planner mode

1. **Your own weather**, if you want it, chosen and saved in BMS as above.
2. **In BMS**: pick your flight and seat, set the loadout, **SAVE** in the DTC window, **SAVE** the campaign or TE (a
   campaign save writes its weather file again; that is fine).
3. **PRINT** in BMS (recommended): BMS's own forecast for take-off, target and landing, and the comm ladder. The
   Planner's card uses it when it is for the same flight, unless the save's weather file was saved later with other
   weather. BMS 4.38.1's briefing prints no QNH; the card takes it from the save's weather file.
4. **In the Planner**: **Open mission…**, pick your flight, plan, and **Save to DTC**. The card's weather list says
   where its weather comes from and as of when. Whatever the Planner saved into the cartridge for an earlier flight
   is taken out by itself when you open this one.
5. **In BMS**: open the DTC window again, press **LOAD**, then **SAVE**, so BMS's copy of your cartridge is the
   Planner's (without LOAD, TAKEOFF saves BMS's old copy over the Planner's).
6. **Populate from Planner** — the Mission section, and every device and VR board, shows your flight, with the save's
   weather.
7. **Upd Kneeboard** — your cards on the cockpit kneeboard.
8. **Press TAKEOFF in BMS** (the button at the bottom right of the mission screen; its tooltip says Fly), and **LOAD**
   on the DTE page.

The Planner's **Steps** (on its toolbar) keeps these steps beside the page, with the one you are on lit.

html_brief is not started from BMS Companion in Planner mode (its card is not shown and the PC refuses it): by default
it writes pages 1-3, over the Planner's Mission set (pages 1, 2 and 3). If you start it yourself, set it to other pages
in its own settings first; its pages already exported stay readable on the Kneeboards page and the `EXPORTED` board.

If you change the weather after you opened the mission: save it in BMS (SAVE WTH in a TE, the campaign save in a
campaign), PRINT again if you use the briefing, then **Open mission…** the same flight again — the card reads the
save's weather file afresh — and press **Upd Kneeboard** and **Populate from Planner** again. The plan is the weather as saved, at the save's clock:
BMS may still change it before take-off (a campaign's weather type changes by itself as the clock runs, a TE's at its
set times, and a map drifts across the theater).

## Settings, and the one that is not a conflict

- The briefing pages and the whole Mission section need the **plain text** briefing:
  `set g_nPrintToFile 1` and `set g_bBriefHTML 0`. That is what **Setup → step 2** asks for.
- **html_brief does not need `g_bBriefHTML`.** It reads the campaign save directly rather than BMS's briefing
  output, so turning HTML briefings on gains it nothing and costs you the text briefing everything else needs.
  Leave `g_bBriefHTML 0`.
- To see a kneeboard in the cockpit the 3D pilot model must be on (Alt+C, then P). Ctrl+Insert turns the left
  kneeboard's page, Ctrl+PgUp the right one's.

## Picking one

- **"I want a kneeboard in the cockpit, on my knee."** In BMS briefing mode, press PRINT after the DTC save; BMS
  Companion makes the pages. In Planner mode, the Planner's Upd Kneeboard. You can do either from any device.
- **"I fly in VR."** BMS Companion's VR boards through OpenKneeboard: they are live, they follow the jet, and a bound
  button turns the pages. Add the html_brief pages as one more board if you like its layout.
- **"I fly with a tablet beside me."** BMS Companion's own pages. Nothing to generate, nothing to go stale.
- **"I want a PDF to print."** html_brief, last.

Using them together is fine, as long as they are given different pages: in BMS briefing mode Upd Kneeboard keeps clear
of the briefing pages by itself, in Planner mode nothing is made at PRINT, and html_brief's pages are chosen in its own
settings (BMS Companion starts it only in BMS briefing mode). **Another tool that writes the page files at PRINT**
writes over the same page 1: switch *Make the pages when you press PRINT* off, or move the briefing pages to another page.

The page files are shared by both modes, since there is one cockpit. **A switch of mode cleans up after the other
mode** (1.3.8): switching to BMS briefing mode gives every half Upd Kneeboard made for an earlier flight Falcon BMS's own
page back; switching to Planner mode does the same to every briefing page and every half html_brief made for an
earlier flight. Who made a half is read from the file itself (BMS Companion's tag, html_brief's 32-bit layout),
and "earlier" means the file was written before the current flight began (its PRINT, or when it was opened in the
Planner): pages made for the flight you are about to fly stay, whichever mode you switch to. BMS's own page comes
from the copies BMS ships (Korea KTO `Docs\07 Kneeboard Templates\F-16\DDS_Backup`, Hellas, the Balkans) — the whole
file when the other half is BMS's too, else only that half drawn into the file — so a theater without them keeps its
pages (the server page's recent activity says "left: no BMS original to put back"; nothing is shown on the devices).
No page file is ever created, each keeps its format, and the `KoreaObj_HiRes` twin is left as it is. Pages are not
undone (they are BMS's own originals); make them again with MAKE THE PAGES NOW or Upd Kneeboard. A new mission within one mode
leaves the pages alone: the mode's own tool makes them again for it. Where every other kind of mission data lives, what each mode reads and what else a
switch resets is in [DATA-STORES.md](DATA-STORES.md#what-a-switch-resets).
