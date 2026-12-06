# Introduction

BMS Companion is a companion for Falcon BMS {{bms}}. It shows the live mission, plans it, prints it on the cockpit kneeboard, edits campaigns and carries an offline reference of every airfield, aircraft, store and threat of the sim, so that the sim never has to be left for a second program.

## One app, three ways to run it

The same screens run in three places. They are built from one code base, so a page looks and works the same everywhere; only the layout adapts to the width of the screen.

| Deliverable | Runs on | What it is |
|---|---|---|
| **BMS Companion for Windows** | the PC that runs Falcon BMS (and, optionally, a laptop) | Reads Falcon BMS, serves every other device over the home network, and is the full app in its own window. Installed with the MSI or run from the portable zip. |
| **BMS Companion for Android** | Android 8 or newer, phones and tablets | The full app. The reference works on its own; the live Mission section links to the BMS PC. |
| **The browser version** | iPhone, iPad, Mac, Linux, Chromebook, any current browser | The whole app, loaded from the BMS PC and run in the browser. Nothing to install on the device. |

The PC program reads the sim locally and sends plain data, never screen captures, so it costs nothing in frame rate. Any mix of devices works at the same time: the full app on a second monitor, a tablet on the knee and an iPad for a friend acting as AWACS.

## Where the data comes from

Everything the app shows about the game (airfields, ground charts, aircraft, weapons, threats, maps) is generated from Falcon BMS's own files. The live mission comes from BMS while it runs: its shared memory in 3D, the briefing it prints, the cartridge (DTC) it saves, the campaign save it flies, and its Tacview real-time stream for other aircraft.

The install is read only, except where a feature writes on request. Chapter {{chap:writes}} lists every such feature and its safeguards.

> NOTE: BMS Companion {{version}} supports Falcon BMS {{bms}} only. BMS 4.38.2 and later do not carry campaign saves and TEs over from earlier versions, so start new campaigns and missions after updating BMS.

## How to read this guide

Chapter 2 sets the program up. Chapters 3 to 7 describe each section of the app as it appears in the navigation rail: Mission, the Planner (a tab of Mission), Reference, Command, and the smaller sections and settings. Chapter 8 sums up what is written into the Falcon BMS folder. Chapters 9 and 10 hold troubleshooting and a glossary, and an index closes the guide.

Most features have numbered steps. The pictures were drawn by the app itself from a test copy of a Falcon BMS folder; a picture may differ slightly from your screen in its data, its size or its theater.

### Conventions

| Style | Meaning |
|---|---|
| [[Save to DTC]] | A button, tab, menu entry, switch or other label exactly as the app shows it. |
| `User\Config` | A file, folder or value typed into a file. |
| **Bold** | A term being defined, or a word to stress. |
| Mission → Planner | A path through the app: open Mission, then Planner. |

> TIP: A green box is a tip: a shortcut or a better way to do something.

> NOTE: A blue box is a note: background that helps to understand a feature.

> CAUTION: An amber box is a caution: something that can lead to a wrong result or lost work if it is overlooked.

> WRITES: A red box is important: the feature writes into the Falcon BMS folder, or the step cannot be undone. It says what is written and how to go back.

> NOTE: BMS Companion is an unofficial fan project and is not affiliated with Benchmark Sims. The Planner is a port of Weapon Delivery Planner (WDP) by Falcas; its pages, attack geometry, ballistics and performance tables are his work.
