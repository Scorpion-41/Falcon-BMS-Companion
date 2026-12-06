# Brief: the mission before you step {#brief}

Brief is the mission read before you walk to the jet: [[BRIEFING]], [[COMMS]], [[WEATHER]], [[COCKPIT PAGES]] and [[FILES]]. Every page follows the source the Plan bar is set to ({{ref:modes}}); the Brief bar's [[EZB]] or [[WDP]] tag says which, and a tap on it offers [[OPEN PLAN]] to change it.

## The Briefing {#briefing}

The Briefing page shows the mission: in EZBoards mode BMS's printed briefing, in WDP mode the populated flight.

![The Briefing page](images/mission-briefing.jpg)

- **Target pictures** of the flight's enemy targets and the briefed threat systems, drawn by the PC from BMS's own 3-D models in a targeting-pod look. Each entry has a red × to remove it, [[ADD]] puts another target in, and [[RELOAD]] forgets both. The choice is kept per mission on every device.
- Mission, package and TOT; departure, recovery and alternate with TACAN, tower, ILS and runways ([[Coords & charts ›]] opens the airfield).
- The flight plan with TOS and bullseye, word-wrapped so nothing is cut; select a row to show it on the map.
- DTC targets, the package and roster (your flight marked YOU), the loadout per jet with each F-16's drag index and load, and [[PREVIEW ›]] for the jet in 3D with that loadout ({{ref:hangar}}).
- Threats linked to their Threats page, tankers and support, weather with a Sun & Moon line and [[MAP ›]] to Brief → Weather, ROE and emergency procedures.
- The [[FUEL PLAN]] card ({{ref:fuelplan}}).

In EZBoards mode the page fills within about a second of PRINT on BMS's Briefing screen; SAVE the DTC and save the campaign or TE first ({{ref:printorder}}). In WDP mode it fills when you press [[Populate from Planner]].

## The fuel plan {#fuelplan}

The fuel plan works out the minimum fuel at every steerpoint from the flight plan, with Bingo, Joker and playtime over the target. It is on the Briefing page, as a Dashboard card and as a Noteboard block, in both sources.

How it is worked out:

- burns per nautical mile: 15 lb/nm, 20 lb/nm on a leg at or below 5,000 ft, 10 lb/nm on a leg at or above 25,000 ft, 10 lb/nm for the divert to the alternate;
- the minimum on arrival, worked back from the landing: a reserve of 1,000 lb, the divert, a VMC or IMC allowance for approaches and go-arounds, and the burn along the route;
- before a refuelling steerpoint, enough to come home the way the flight came if the tanker is not there;
- **Bingo** = the minimum at the steerpoint farthest from the recovery, plus 1,000 lb for the mission, rounded up to 100 lb; **Joker** = Bingo + 1,000 lb;
- **playtime** = expected fuel minus the minimum at the target area, in minutes of afterburner and minutes at 350 kt.

1. Open Brief → Briefing (or put the Fuel plan card on a Dashboard page).
2. Choose [[VMC]] or [[IMC]] at the card's top right: the allowance for approaches and go-arounds at the recovery.
3. Check the table: each steerpoint with the distance to go, the minimum, the fuel expected and the margin.
4. To put Bingo at another steerpoint, tap its row; tap it again to go back to the farthest one.
5. Open the settings fold to change any figure (burn rates, allowances, reserves). They are kept on every device.
6. In 3D the card holds the jet's fuel against the minimum where it is: ON PLAN, AT JOKER, AT BINGO or BELOW MINIMUM.

> TIP: With the Planner open on the same flight, [[Fill Bingo/Joker on the DataCard]] types the plan's figures into the DataCard, asking first if you typed other figures there.

![The Fuel plan card on Dashboard page 5 (a page arranged by the pilot)](images/fuel-dash-pc.jpg)

## Comms {#comms}

The Comms page holds the comm ladder, grouped, with the tuned UHF highlighted; tankers and support with TACAN (and the channel to tie on), UHF with its preset, location and the briefing notes; the DTC's UHF/VHF presets, IFF and Link 16.

A TACAN marked * is BMS's default channel: the first tanker 92Y, then 126Y, 125Y and so on. A TACAN in the briefing notes wins.

![The Comms page](images/mission-comms.jpg)

## Weather {#weather}

Brief → [[WEATHER]] is a read-only picture of the weather the mission flies, drawn over the theater with the route and the flight's fields. (Weather maps of your own are made on Plan → Weather maker, {{ref:weathermaker}}.)

- Under **Map Model**: the save's map and, with MAPS AUTO UPDATE on, the update maps through the flight on a time line marking SAVE, T/O, TGT and LDG.
- Under **Probabilistic** or **Deterministic**: the weather type BMS applies to the whole theater, with the four types' table and their chances.
- Fills (one at a time): Weather type (the default), Cloud coverage, Cloud base, Cloud size, Towering cumulus, Precipitation, Shower, Fog altitude, Visibility, Pressure, Wind speed, Temperature, each with a colour scale. Overlays: wind [[Barbs]] at any of ten levels, [[Isobars]], [[Cloud circles]], [[Smooth]].
- A **Vertical profile** strip under the map along the route (or a line you draw with [[Draw line]]): weather type, fog, cloud base, precipitation, the ground and the planned altitude. Tap or drag it to read the figures at a point.
- **Sun & Moon**: sunrise, sunset, civil twilight, moonrise, moonset and the moon's phase for the mission's date at the take-off field.

The Briefing's and Dashboard's Weather cards have [[MAP ›]] to open this page.

![Brief → Weather under Map Model](images/mission-weather.jpg)

![Brief → Weather under the Deterministic model, with Sun & Moon](images/mission-weather-type.jpg)

## Cockpit pages {#cockpitpages}

Brief → [[COCKPIT PAGES]] shows the cockpit kneeboard as BMS will show it in 3D, read from the page files themselves. The same view is the [[COCKPIT PAGES]] fold at the top of Plan → Kneeboards, and the Dashboard's Kneeboards card shows it one page at a time. It has three views:

- **In the cockpit** (the default): each page as its two halves, left knee and right knee, with who made each half (BMS original, EZBoards, BMS Companion, another tool), what BMS Companion put there and when. A page written since this mission began is marked **this mission**; an older one **earlier mission**, greyed, because it is still what the cockpit shows. Pages that are BMS's own on both knees are folded away. An [[F-16]] / [[F-15C]] switch chooses the aircraft. A tap opens the half large: zoom, swipe or arrow keys through the pages, Escape to close.
- **HTML Briefing**: the pages UOAF's tool exported (EZBoards mode).
- **EZBoards tables**: what EZBoards read from the briefing and the cartridge, as tables (EZBoards mode, when there are any).

When the PC cannot find the page files, the view says [[CANNOT FIND THE COCKPIT PAGES]] with [[CHECK THE BMS FOLDER ›]].

![Brief → Cockpit pages, In the cockpit](images/brief-cockpit-pages.jpg)

## Files {#files}

Brief → [[FILES]] opens a file of the BMS PC on any device: text files and logs, HTML pages, pictures and PDFs. It is read only, and opens only those kinds of file, never a program or a script.

1. Open Brief → [[FILES]].
2. Press [[OPEN FILE…]] (Windows' own dialog on the PC's window, a folder browser elsewhere), or one of the start page's places under **Files of the BMS PC**: [[FALCON BMS FOLDER]], [[DOCUMENTS]], [[DESKTOP]], [[DOWNLOADS]], or [[SCREENSHOTS]] (below).
3. Each file opens as a sub-tab (up to 12). Text has find, [[A−]] and [[A+]] and wrapping; a long log shows its end. Pictures and PDF pages zoom and pan; [[‹ PREVIOUS]] and [[NEXT ›]] turn a PDF's pages.
4. A relative link in an HTML page opens the linked file as another sub-tab; a web link opens the browser. On the PC's own window [[OPEN IN BROWSER]] hands an HTML page to Windows.

The page is shown by default; Setup → Preferences → [[PAGES AND SHORTCUTS]] → [[Show the Files page]] hides it.

![Brief → Files with a PDF open](images/mission-files-pdf.jpg)

### Screenshots {#media}

The screenshots you take in Falcon BMS (`User\Pictures`, or the folder `g_sPicturesDirectory` names) are a page of Files: [[SCREENSHOTS]] on the start page, or [[Screenshots ›]] beside [[OPEN FILE…]].

![Brief → Files → Screenshots](images/brief-screenshots.jpg)

1. Open Brief → Files → [[SCREENSHOTS]]. Pictures are grouped by day; new ones appear within a few seconds.
2. Tap a picture to open it: zoom with pinch, scroll or double tap, and ‹ › for the previous and next.
3. Long-press a picture (or press [[SELECT]], then [[ALL]] or [[NONE]]) to pick several, then download or delete them together.
4. Delete moves the screenshots to the Recycle Bin on the BMS PC, so they can be restored there.

| Device | Actions |
|---|---|
| Android | Share, [[Download to this device]] (Pictures/BMS Companion) |
| iPhone, iPad, any browser | [[Download to this device]], Share |
| PC client (laptop) | [[Download to this PC]], [[Copy image]], [[Save a copy…]] |
| The BMS PC itself | [[Copy image]], [[Save a copy…]], open the screenshot folder |

If BMS writes screenshots somewhere unusual, set the screenshots folder in [[FALCON BMS SETTINGS]] (Setup → Falcon BMS on the PC).
