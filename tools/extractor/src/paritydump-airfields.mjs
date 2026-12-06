/**
 * The extractor's ground charts per theater as the exact files main.mjs and airfieldrun.mjs write, for comparing the
 * PC program's Kotlin port of them (`desktop/.../importer/ex/ExAirfield*.kt`, `--importparity-airfields`) with this
 * one, byte for byte (`paritycompare-airfields.mjs`).
 *
 *   BMS_ROOT="G:/Falcon BMS 4.38" node src/paritydump-airfields.mjs <outDir> [theater ids, comma separated]
 *
 * Writes `<outDir>/<theater id>/`: every `af-<hash>.json` of the theater's fields and its index `ai-<hash>.json`
 * (JSON.stringify, as writeJson writes them), `set.txt` (the index entry's airfieldSet, or "null") and
 * `warnings.txt`. Theaters are built in theater.lst order in one process, as main.mjs builds them (the model caches of
 * pavement.mjs and footprint.mjs are module-level and carry over from one theater to the next).
 * Read only: nothing is written under the BMS folder. Changes no other module's behaviour.
 */
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { loadTheaters } from './theaters.mjs';
import { buildAirports } from './airports.mjs';
import { buildAirfields, groundStats } from './airfields.mjs';
import { stats as pavementStats } from './pavement.mjs';
import { loadDb } from './db.mjs';

const outDir = process.argv[2];
if (!outDir) { console.error('usage: node src/paritydump-airfields.mjs <outDir> [ids]'); process.exit(2); }
const only = process.argv[3] ? new Set(process.argv[3].split(',')) : null;
const hash = (o) => crypto.createHash('sha1').update(JSON.stringify(o)).digest('hex').slice(0, 10);

for (const th of loadTheaters()) {
  if (only && !only.has(th.id)) continue;
  const t0 = Date.now();
  const db = loadDb(th);
  const { airports, geo } = buildAirports(th);
  const { fields, warnings } = await buildAirfields(th, airports, geo, db);
  const dir = path.join(outDir, th.id);
  fs.rmSync(dir, { recursive: true, force: true });
  fs.mkdirSync(dir, { recursive: true });
  const fieldIndex = {};
  for (const f of fields) {
    const fh = 'af-' + hash(f);
    fs.writeFileSync(path.join(dir, fh + '.json'), JSON.stringify(f));
    fieldIndex[f.id] = fh;
  }
  const fih = 'ai-' + hash(fieldIndex);
  if (fields.length) fs.writeFileSync(path.join(dir, fih + '.json'), JSON.stringify(fieldIndex));
  fs.writeFileSync(path.join(dir, 'set.txt'), fields.length ? fih : 'null');
  fs.writeFileSync(path.join(dir, 'warnings.txt'), warnings.join('\n'));
  const ships = fields.filter((f) => f.ship).length;
  console.log(`${th.id}: ${fields.length} of ${airports.length} airports charted, ${ships} ships, ${fih} (${Date.now() - t0} ms)`);
}
const ps = pavementStats, gs = groundStats;
console.log(`pavement: ${ps.withGround} usable surfaces of ${ps.models} models opened (${ps.doesNotTile} did not tile, ${ps.unreadable} would not read)`);
console.log(`control towers: ${gs.towers} placed — ${gs.towerModel} from their model, ${gs.towerBox} from Parent.dat's box, ${gs.towerKind} at a representative size`);
console.log(`arresting cables: ${gs.cables} across ${gs.cableFields} fields' runways (${gs.strayCables} on no runway)`);
