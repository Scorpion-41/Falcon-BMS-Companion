// Theater discovery: theater.lst + .tdf files → resolved data directories.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { DATA, readText, resolveCI, slug, exists, findFileCI } from './util.mjs';

function parseTdf(file) {
  const out = {};
  for (const raw of (readText(file, 'latin1') || '').split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
    const m = line.match(/^(\S+)\s*(.*)$/);
    if (m) out[m[1].toLowerCase()] = m[2].trim();
  }
  return out;
}

/**
 * The theaters in the order `index.json` ships them, new ones after, whatever order the install's `theater.lst` is in:
 * an add-on's installer may re-sort that file, and the order decides which variant is picked first, the
 * encyclopedia's suffixes and the theater list.
 */
function shippedOrder(theaters) {
  const file = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../..', 'app/src/main/assets/data/index.json');
  let ids = [];
  try { ids = JSON.parse(fs.readFileSync(file, 'utf8')).theaters.map((t) => t.id); } catch { /* a first run: the file's own order */ }
  const at = (t) => { const i = ids.indexOf(t.id); return i < 0 ? ids.length : i; };
  return theaters.map((t, i) => [t, i]).sort((a, b) => at(a[0]) - at(b[0]) || a[1] - b[1]).map(([t]) => t);
}

/** Returns theaters with absolute, case-resolved directories. */
export function loadTheaters() {
  const lst = readText(path.join(DATA, 'TerrData/TheaterDefinition/theater.lst'), 'latin1');
  const theaters = [];
  for (const raw of lst.split(/\r?\n/)) {
    const rel = raw.trim();
    if (!rel || rel.startsWith('#')) continue;
    const tdfPath = resolveCI(DATA, rel);
    if (!exists(tdfPath)) { console.warn('missing tdf', rel); continue; }
    const t = parseTdf(tdfPath);
    const dir = (key, def) => resolveCI(DATA, t[key] || def);
    const terrainDir = dir('terraindir', 'Terrdata/korea');
    const th = {
      id: slug(t.name || path.basename(rel, '.tdf')),
      name: (t.name || path.basename(rel, '.tdf')).trim(),
      desc: (t.desc || '').replace(/\s*-?\s*WARNING:.*$/i, '').trim(),
      tdf: rel,
      addon: /^add-on/i.test(rel),
      campaignDir: dir('campaigndir', 'Campaign'),
      terrainDir,
      // whether the definition names its terrain at all (Weapon Delivery Planner's default differs from BMS's)
      tdfTerrainDir: !!t.terraindir,
      terrDataDir: path.dirname(terrainDir), // holds TacRefDB.xml and ATC/
      objectDir: dir('objectdir', 'Terrdata/objects'),
      data3dDir: dir('3ddatadir', 'Terrdata/objects'),
      simDir: dir('simdatadir', 'Sim'),
      artDir: dir('artdir', 'Art'),
      magDecl: Number(t.magneticdeclination || 0),
      minTacan: Number(t.mintacan || 1),
    };
    // Korea TvT has no terraindir: it falls back to default Korea terrain.
    theaters.push(th);
  }
  return shippedOrder(theaters);
}

/**
 * The theater's PPT type table, `Campaign/Ppt.ini`: one line per type, `<code> <radius ft> <name>` (e.g.
 * `SA2 164055.124511719 SA-2`, `AWC 0.1 AWACS`), which is the list BMS's DTC offers for a pre-planned threat and
 * the radius it draws when the cartridge gives none. Every campaign folder has its own (the Korea 2012 pack has one
 * per campaign), so it is read from the definition's `campaigndir`. Rows are kept in the file's order and as the
 * file has them, repeats and "---" separator rows included (Hellas's list is sectioned with them), because that is
 * the order the pilot sees in BMS. Null when the file is missing.
 */
export function readPptTable(th) {
  const file = findFileCI(th.campaignDir, 'Ppt.ini');
  if (!file) return null;
  const rows = [];
  for (const raw of (readText(file, 'latin1') || '').split(/\r?\n/)) {
    const m = raw.trim().match(/^(\S+)\s+([-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?)(?:\s+(.*))?$/);
    if (!m) { if (raw.trim()) console.warn(`ppt: ${file}: "${raw.trim()}" is not <code> <radius> <name>; left out`); continue; }
    rows.push({ code: m[1], radiusFt: Number(m[2]), name: (m[3] || '').trim() });
  }
  return { file: path.relative(DATA, file).split(path.sep).join('/'), rows };
}

if (process.argv[1] && process.argv[1].endsWith('theaters.mjs')) {
  for (const t of loadTheaters()) {
    console.log(t.id, '|', t.name);
    for (const k of ['campaignDir', 'terrainDir', 'terrDataDir', 'objectDir', 'data3dDir', 'simDir']) {
      console.log('   ', k, fs.existsSync(t[k]) ? 'OK ' : 'MISSING', t[k]);
    }
  }
}
