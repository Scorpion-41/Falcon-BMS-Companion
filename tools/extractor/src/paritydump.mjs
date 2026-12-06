/**
 * The extractor's per-theater results as plain JSON files, for comparing the PC program's Kotlin port of it
 * (`desktop/.../importer/ex/`, `--importparity`) with this one, file by file (`paritycompare.mjs`).
 *
 *   BMS_ROOT="G:/Falcon BMS 4.38" node src/paritydump.mjs <outDir> [theater ids, comma separated]
 *
 * Writes `<outDir>/<theater id>/`:
 * - `theater.json`  loadTheaters' record (folders relative to the BMS root, forward slashes)
 * - `airports.json` { airports, navaids, places } exactly as main.mjs's airport set
 * - `radio.json`    buildAirports' radio list
 * - `ppt.json`      readPptTable's { file, rows }, or null
 * - `entry.json`    the theater's index.json fields this part of the extractor makes (main.mjs)
 * - `geo.json`      buildAirports' internal `geo` (what airfields.mjs is handed) and `elevations`, Maps as [key, value] pairs
 * - `db.json`       loadDb's tables as counts and hashes, its racks, AcTypes and every aircraft's .txtpb figures
 * - `terrain.json`  terrainInfo, readTheaterTxt, points projected (makeProjector, georefProjector), heights sampled, levelling zones
 * Read only: nothing is written under the BMS folder. Changes no other module's behaviour.
 */
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { loadTheaters, readPptTable } from './theaters.mjs';
import { theaterProjection, readTheaterTxt, makeProjector, georefProjector } from './projection.mjs';
import { heightmapSamples } from './heightmap.mjs';
import { terrainSampler } from './elevation.mjs';
import { levelling } from './tld.mjs';
import { buildAirports } from './airports.mjs';
import { loadDb, ctName, tacrefHomeDb, wclassName, readAcdata, listAcdataFiles } from './db.mjs';
import { terrainInfo } from './terrain.mjs';
import { wdpTerrain } from './wdpterrain.mjs';
import { slug, BMS_ROOT } from './util.mjs';

const outDir = process.argv[2];
if (!outDir) { console.error('usage: node src/paritydump.mjs <outDir> [ids]'); process.exit(2); }
const only = process.argv[3] ? new Set(process.argv[3].split(',')) : null;
const DATA_DIR = path.join(process.env.BMS_ROOT || 'G:/Falcon BMS 4.38', 'Data');
const hash = (o) => crypto.createHash('sha1').update(JSON.stringify(o)).digest('hex').slice(0, 10);
const rel = (p) => (p ? path.relative(path.join(BMS_ROOT), p).split(path.sep).join('/') : p ?? null);
const write = (dir, name, obj) => fs.writeFileSync(path.join(dir, name), JSON.stringify(obj, null, 1));

/** main.mjs's per-theater index fields (no ground charts, no aircraft: those are other parts). */
function entryOf(th, ah, rh, airportCount, radioCount, ph, maps) {
  const ti = terrainInfo(th);
  let mapFile = null;
  if (ti) {
    if (!maps.has(ti.bil)) maps.set(ti.bil, { id: slug(path.basename(path.dirname(ti.dir))), file: `maps/${slug(path.basename(path.dirname(ti.dir)))}/relief.webp`, info: ti });
    mapFile = maps.get(ti.bil).file;
  }
  const ownAddon = th.tdf.match(/^(Add-On [^\\/]+)/i)?.[1]?.toLowerCase();
  const terrRel = path.relative(DATA_DIR, th.terrainDir).split(path.sep).join('/').toLowerCase();
  const primary = !th.addon ? true : !!ownAddon && terrRel.startsWith(ownAddon + '/');
  const wt = wdpTerrain(th);
  return {
    id: th.id, name: th.name, desc: th.desc, addon: th.addon, sizeFt: ti?.sizeFt ?? 3358700, map: mapFile, mapId: mapFile?.split('/')[1] ?? null,
    airportSet: ah, radioSet: rh, airportCount,
    primary, mapGroup: ti ? ti.bil : th.id,
    projection: theaterProjection(th.terrainDir),
    pptSet: ph, radioCount,
    ...(wt ? { wdpTerrain: wt } : {}),
  };
}

/** main.mjs's grouping and Planner readiness, with no ground charts known (airfieldSet null for every theater). */
function group(index) {
  for (const t of index) {
    const main = index.find((m) => m.primary && m.mapGroup === t.mapGroup) || (t.mapGroup && index.find((m) => m.primary && m.id === 'korea-kto'));
    t.mainTheater = t.primary ? t.id : main?.id ?? t.id;
  }
  for (const t of index) {
    if (t.primary) t.includes = index.filter((o) => !o.primary && o.mainTheater === t.id).map((o) => o.name);
    delete t.mapGroup;
  }
  for (const t of index) {
    const missing = [];
    if (!t.airportCount) missing.push('airports');
    if (!t.radioCount) missing.push('radio');
    if (!t.airfieldSet) missing.push('airfields');
    if (!t.mapId) missing.push('map');
    if (!t.projection) missing.push('projection');
    if (!t.pptSet) missing.push('ppt');
    t.planner = { ok: missing.length === 0, missing };
    delete t.radioCount;
  }
}

const table = (arr) => ({ count: arr.filter(Boolean).length, length: arr.length, hash: hash(arr) });
const setsOut = (o) => JSON.parse(JSON.stringify(o, (k, v) => (v instanceof Set ? [...v] : v)));

function dbDump(db) {
  const tables = {};
  for (const k of ['ct', 'vcd', 'wcd', 'wld', 'acd', 'swd', 'rcd', 'fcd', 'ocd', 'ssd', 'ucd']) tables[k] = table(db[k]);
  const acdata = {};
  for (const n of db.acTypes) if (n && !(n in acdata)) acdata[n] = readAcdata(db, n);
  const home = tacrefHomeDb(db);
  const ctNames = [];
  for (let i = 0; i < Math.min(db.ct.length, 400); i++) ctNames.push(ctName(db, i));
  return {
    files: { bmsRack: rel(db.files.bmsRack), tacref: rel(db.files.tacref), tacrefObjects: rel(db.files.tacrefObjects) },
    tables, racks: setsOut(db.racks), acdataDir: rel(db.acdataDir), acTypes: db.acTypes,
    tacref: { count: db.tacref.size, hash: hash([...db.tacref.entries()]), first: [...db.tacref.values()].slice(0, 3) },
    tacrefOwn: db.tacrefOwn, acdata, acdataFiles: listAcdataFiles(db), ctNames,
    wclass: [0, 3, 10, 11, '7', -1].map(wclassName),
    tacrefHome: home ? { ct: table(home.ct), vcd: table(home.vcd), wcd: table(home.wcd), tacref: home.tacref.size, acTypes: home.acTypes.length } : null,
  };
}

/** The terrain readers' answers on a few points (the maps and borders build on them). */
function terrainDump(th, mapId) {
  const ti = terrainInfo(th);
  const t = readTheaterTxt(th.terrainDir);
  const pts = [];
  if (t?.centerLat != null) for (const dl of [-2, 0, 1.5]) for (const dn of [-2.5, 0, 2]) pts.push([t.centerLat + dl, t.centerLon + dn]);
  const proj = t ? makeProjector(t) : null;
  const geo = mapId ? georefProjector(mapId) : null;
  let hs = null;
  try { hs = heightmapSamples(th.terrainDir); } catch { hs = null; }
  const sampler = terrainSampler(th);
  const side = ti?.sizeFt ?? 0;
  const heights = [];
  for (const f of [0.1, 0.33, 0.5, 0.71, 0.9]) heights.push(sampler ? sampler.at(side * f, side * (1 - f * 0.8)) : null);
  sampler?.close();
  const lev = levelling(th);
  return {
    info: ti ? { dir: rel(ti.dir), bil: rel(ti.bil), legacyBil: ti.legacyBil, l2: rel(ti.l2), o2: rel(ti.o2), n: ti.n, sizeFt: ti.sizeFt, sizeFtY: ti.sizeFtY } : null,
    theaterTxt: t ? { ...t, dir: rel(t.dir) } : null,
    projected: proj ? pts.map(([a, b]) => proj(a, b)) : null,
    georef: geo ? pts.map(([a, b]) => geo(a, b)) : null,
    heightmapSamples: hs, heights,
    levelling: lev ? { dir: rel(lev.dir), zones: lev.zones.length, ids: lev.zones.slice(0, 30).map((z) => z.id), levels: lev.zones.slice(0, 30).map((z) => z.level) } : null,
  };
}

const theaters = loadTheaters();
const maps = new Map();
const index = [];
const per = [];
for (const th of theaters) {
  const wanted = !only || only.has(th.id);
  // the light fields every theater needs for the grouping; the airports only where dumped (they name the sets)
  const res = wanted ? buildAirports(th) : null;
  const aset = res ? { airports: res.airports, navaids: res.navaids, places: res.places } : null;
  const ppt = readPptTable(th);
  const ph = ppt?.rows.length ? 'pp-' + hash(ppt.rows) : null;
  const e = entryOf(th, aset ? 'ap-' + hash(aset) : null, res ? 'rm-' + hash(res.radio) : null, res ? res.airports.length : 0, res ? res.radio.length : 0, ph, maps);
  index.push(e);
  if (wanted) per.push({ th, res, aset, ppt, e });
}
group(index);
for (const { th, res, aset, ppt, e } of per) {
  const dir = path.join(outDir, th.id);
  fs.mkdirSync(dir, { recursive: true });
  const thOut = {};
  for (const [k, v] of Object.entries(th)) thOut[k] = typeof v === 'string' && /Dir$/.test(k) ? rel(v) : v;
  write(dir, 'theater.json', thOut);
  write(dir, 'airports.json', aset);
  write(dir, 'radio.json', res.radio);
  write(dir, 'ppt.json', ppt ?? null);
  write(dir, 'entry.json', e);
  write(dir, 'geo.json', { geo: [...res.geo.entries()], elevations: [...res.elevations.entries()] });
  write(dir, 'db.json', dbDump(loadDb(th)));
  write(dir, 'terrain.json', terrainDump(th, e.mapId));
  console.log(`${th.id}: ${res.airports.length} airports, ${res.navaids.length} navaids, ${res.places.length} places, ${res.radio.length} radio, ${ppt?.rows.length ?? '-'} ppt`);
}
