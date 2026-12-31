# Introduction

BMS Companion works beside Falcon BMS {{bms}}. It plans the mission, briefs it, prints it on the cockpit kneeboard and follows it live in flight; it edits campaigns; and it carries an offline reference of every airfield, aircraft, store and threat in the sim.

## One app, three ways to run it

The same screens run on Windows, on Android and in a browser. Only the layout changes with the width of the screen.

| Deliverable | Runs on | What it is |
|---|---|---|
| **BMS Companion for Windows** | the PC that runs Falcon BMS (and, optionally, a laptop) | Reads Falcon BMS, serves every other device over the home network, and is the full app in its own window. Installed with the MSI or run from the portable zip. |
| **BMS Companion for Android** | Android 8 or newer, phones and tablets | The full app. The reference works on its own; the mission pages link to the BMS PC. |
| **The browser version** | iPhone, iPad, Mac, Linux, Chromebook, any current browser | The whole app, loaded from the BMS PC and run in the browser. Nothing to install on the device. |

The PC program reads the sim locally and sends plain data, never screen captures, so it costs nothing in frame rate. Any mix of devices works at the same time: the full app on a second monitor, a tablet on the knee and an iPad for a friend acting as AWACS.


## What is new in {{version}}

BMS Companion now makes the cockpit kneeboard's briefing pages itself, and every device has a look and a text size of its own.

- **Briefing pages without EZBoards.** At every PRINT the PC program makes two pages for the knee: the package and comms, and the steerpoints with fuel, weather and threats. Five designs, light or dark paper, on the page you choose ({{ref:briefpages}}). EZBoards and the .NET runtime are no longer needed.
- **New names for the two modes.** EZBoards mode is now **BMS briefing mode**, and WDP mode is now **Planner mode** ({{ref:modes}}). They work as before.
- **Looks and text size.** Setup → Display offers Dark, Olive, Sand, Light or Follow system, and text from 90 to 150 % ({{ref:display}}). Headings, labels and values are easier to tell apart, and lists and tables shade every second row.
- **Updates install where the program is,** for the installed and the portable copy ({{ref:updates}}), and the program has an **Exit** ({{ref:pcprogram}}).
- **Planner:** DataCard headings true or magnetic, and stores, weights and drag read from your own Falcon BMS (chapter {{chap:planner}}).
- **Command:** MissionData in plain words, team priorities with names, PAKs, squadrons off the map and brigades in bulk (chapter {{chap:command}}).
- **Fly:** the Dashboard names the parking spot you stand on ({{ref:dashboard}}).
- **Theater data** for HTO 1.0.5, Balkans HF1 and the Falklands for Falcon BMS 4.38.2.

The changelog on the project's GitHub page has the full list.

![The Briefing on a phone](images/phone-briefing.jpg)

## Where the 1.4.x pages went {#moved}

Version 1.5 arranged the pages in a new way. Coming from 1.4.x, look here:

{{needspace:60}}
| Before (1.4.x) | Now ({{version}}) |
|---|---|
| Mission tabs Dashboard, Map, Taxi, Radio, AWACS | **Fly** (chapter {{chap:fly}}) |
| Mission tabs Briefing, Comms, Files | **Brief** (chapter {{chap:brief}}) |
| Kneeboards for this mission | Brief → Cockpit pages ({{ref:cockpitpages}}) |
| Mission tabs Planner, Kneeboards (making them) | **Plan** (chapter {{chap:plan}}) |
| Make weather | Plan → Weather maker ({{ref:weathermaker}}) |
| Mission weather | Brief → Weather ({{ref:weather}}) |
| VR boards setup | Setup → VR boards ({{ref:vr}}) |
| Cockpit section | Reference → Handbook ({{ref:handbook}}) |
| Media section | Brief → Files → Screenshots ({{ref:media}}) |
| Config section | Setup → Falcon BMS → BMS config ({{ref:config}}) |
| About | Setup → Help → About and updates, or the update icon ({{ref:updates}}) |
| The AWACS and Config switches | Setup → Preferences → Optional features ({{ref:optins}}) |
| The EZBoards / WDP switch | the [[SOURCE]] switch on the Plan bar: [[BMS BRIEFING]] (BMS briefing mode) or [[PLANNER]] (Planner mode) ({{ref:modes}}) |
| The EZBoards card and its folder | not needed any more: the [[BRIEFING PAGES]] card on Plan → Kneeboards ({{ref:briefpages}}) |

## Where the data comes from

Everything the app shows about the game (airfields, ground charts, aircraft, weapons, threats, maps) is generated from Falcon BMS's own files. The live mission comes from BMS while it runs: its shared memory in 3D, the briefing it prints, the cartridge (DTC) it saves, the campaign save it flies, and its Tacview real-time stream for other aircraft.

The install is read only, except where a feature writes on request. Chapter {{chap:writes}} lists every such feature and its safeguards.

> NOTE: BMS Companion {{version}} supports Falcon BMS {{bms}} only. BMS 4.38.2 and later do not carry campaign saves and TEs over from earlier versions, so start new campaigns and missions after updating BMS.

## How to read this guide

- Chapter {{chap:start}}: installing, setting up Falcon BMS, linking your devices, then the Home page and Setup.
- Chapter {{chap:mission}}: the Mission section as a whole (Plan, Brief and Fly, the mission's source, sync between devices).
- Chapters {{chap:plan}} to {{chap:fly}}: a mission in order: Plan (kneeboards and the weather maker), the Planner, Brief and Fly.
- Chapter {{chap:reference}}: Reference and its Handbook. Chapter {{chap:command}}: the Command section (campaign editor).
- Chapter {{chap:other}}: Falcon BMS's own settings, installs, theaters, updates and the PC program.
- Chapter {{chap:writes}}: everything the app writes into the Falcon BMS folder; then troubleshooting, a glossary and an index.

Most features have numbered steps. The pictures were drawn by the app itself from a test copy of a Falcon BMS folder; a picture may differ slightly from your screen in its data, its size or its theater.

### Conventions

On-screen names are quoted exactly as the app shows them, drawn as a label (or in bold for a section or page named in running text), and a path through the app is written with arrows: Plan → Kneeboards.

| Style | Meaning |
|---|---|
| [[MAKE THE PAGES NOW]], [[Save to DTC]] | A button, page, card, menu entry, switch or other label exactly as the app shows it. |
| `User\Config` | A file, folder or value typed into a file. |
| **Bold** | A term being defined, or a word to stress. |
| Plan → Kneeboards | A path through the app: open Plan on the rail, then its Kneeboards page. |

The app draws its keys, page names and card titles in capitals (for example [[OPEN THE PRINTER]] or [[FALCON BMS INSTALLS]]), and the guide quotes them that way. Switches, menu entries, the Planner's WDP pages and the Command section keep their mixed case, and so do their labels here.

> TIP: A tip box: a shortcut or a better way to do something.

> NOTE: A note box: background that helps to understand a feature.

> CAUTION: A caution box: something that can lead to a wrong result or lost work if it is overlooked.

> WRITES: A writes box: the feature writes into the Falcon BMS folder, or the step cannot be undone. It says what is written and how to go back.

> NOTE: BMS Companion is an unofficial fan project and is not affiliated with Benchmark Sims. The Planner is a port of Weapon Delivery Planner (WDP) by Falcas; its pages, attack geometry, ballistics and performance tables are his work.
