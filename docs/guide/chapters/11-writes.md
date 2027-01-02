# What the app writes into the BMS folder {#writes}

BMS Companion reads the Falcon BMS install. It writes only where a feature must, each time on a press of the relevant button (or, for the briefing pages, at a PRINT, and for the clean-ups, at a new mission or a switch of source), and every write follows the same rules:

- **written to a temporary file first and then swapped in**, so a failure never leaves a half-written file;
- **a refused write is explained**: when Windows refuses it (a read-only folder, a file another program holds), the page says why in a sentence, and nothing is left half done;
- **BMS's campaign starts** (Save0, Save1 and so on, Te_New, Instant) are never opened or written outside the Command section.

## Two families of writers

**Backed-up writers** (Config, Weather, the Command section): off until you switch them on; a one-time copy of every original is kept **inside the BMS folder** beside the files, with a plain-English README saying how to restore it by hand without this program; each has its own restore button. Because the copies live in the BMS folder, they survive an app update, a reinstall or a new PC.

**Direct writers** (Save to DTC, the briefing pages, the Kneeboard printer, the file buttons, the clean-ups): written the way WDP writes them, directly and with no backup, but still to a temporary file first and then swapped in. Only the keys or pages you changed are touched, and every edit is derived from the file as it is on disk, so edits never compound.

## The full list

| Feature | Writes | Safeguard and how to go back |
|---|---|---|
| BMS config (Setup → Falcon BMS) | `User\Config\Falcon BMS User.cfg` / `VR.cfg` and their profiles | off until enabled ([[BACK UP AND ENABLE]]); the original copied once into `User\Config\BackUp` with a README; the ⋯ menu restores it |
| Weather maker (Plan) | new `BMSC <name>.fmap` maps, and update maps for a series | off until [[BACK UP THIS THEATER AND ENABLE]]; BMS's ready-made maps never changed; replaced update maps copied first into `Campaign\BMS Companion Backup`; [[Remove]] and [[RESTORE UPDATE MAPS (n)]] on the page |
| Planner: Save to DTC | your cartridge `User\Config\<callsign>.ini`, and with a save open its own mission file `<save>.ini`; when the flight is in two saves, both of them | as WDP: directly, no backup, only the changed keys; a mission file that does not exist is never created |
| Planner: the cartridge ledger | `User\BMS Companion Planner\Ledger\<callsign>.json`, written at every Save to DTC: what the Planner wrote, for which flight, so a new mission can clear only that | BMS Companion's own file; nothing of BMS's is in it |
| Planner: F-15 SIT lines | the F-15 SIT lines section of your cartridge | as Save to DTC |
| Briefing pages at PRINT (BMS briefing mode) | page 1 of the cockpit kneeboard, or the page you chose; on the F-15C that page and the next, right half only | the switch [[Make the pages when you press PRINT]]; each file keeps its format, no file created; when the pages move, the old one gets BMS's own picture back; [[Put BMS's page back]] in the printer |
| Kneeboard printer (Upd Kneeboard) | the chosen cockpit kneeboard page files (`7982-7997.dds`, F-15C `1403-1418.dds`) | each file keeps its format and the half not printed; no file created; [[Put BMS's page back]] restores BMS's original |
| Planner: file buttons | WDP's own files (DataCards, codewords, timing, DTC backups, PPT files, pictures) in `User\BMS Companion Planner`, or where you save | only WDP's file types; an existing file only after Replace |
| New mission, source switch | removes from the cartridge and mission files what the Planner saved for an earlier flight, if unchanged since; a switch of source also puts BMS's own pictures back over the kneeboard pages the other mode made for an earlier flight | values BMS or you changed since are kept; [[Keep them]] keeps lines, PPTs and Open 1/2 steerpoints |
| Open mission… with [[Clear them]] | removes every line, PPT and Open 1/2 steerpoint from the cartridge and the campaign mission file BMS's LOAD reads | your choice, asked once; never BMS's route, a precision target, a weapon target or a TE's |
| Command section | `.cam`, `.tac`, `.trn` saves, the theater's campaign database files and its `.pak` file | Save as a copy by default, Overwrite asks; BMS's files only as a copy (except a start under Edit BMS's campaign start); copied once into `Campaign\BMS Companion Backup\Command` with a README; [[Restore BMS's original]]; every file verified before it replaces the old one |
| Screenshots, ACMI, debug logs | moves deleted screenshots (Brief → Files → Screenshots), cleared ACMI recordings and, when enabled, old debug logs to the Recycle Bin | recoverable from the Recycle Bin |

The kneeboard pages are in the folder the aircraft's own pilot model reads: `KoreaObj` in the theater's 3D data. In Israel, OFM KTO and the six Korea 2012 theaters some aircraft read Korea's folder instead, so both are written.

## What is never written

- Everything else in the BMS folder, including BMS's own weather maps, the campaign starts outside the Command section, the Launcher's own lines in the cfg files, and the HTML Briefing tool's folder.
- WDP's own program folder. The Planner keeps its files in `User\BMS Companion Planner`, laid out like WDP's.
- **Importing a theater** ({{ref:theaters}}) only reads the BMS folder; the imported data is kept in `%LOCALAPPDATA%\BMS Companion\Theaters`.
- **Populate from Planner** writes nothing into BMS: its snapshot is kept in BMS Companion's own settings on the PC (`%APPDATA%\BMS Companion`).
