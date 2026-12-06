// OurAirports (public domain, https://ourairports.com/data/) reduced for the PC program's theater importer (after
// 1.4.4): every open airport (no heliports, balloon ports or closed fields) with its latitude and longitude, its codes
// of three or four characters (ICAO, GPS, ident, local) and its names, so an imported theater's grid can be checked
// against the real airports without the internet (the importer's georef check, ExGeoref.kt, as geocheck.mjs does for
// the bundled theaters): by code where BMS gives the field one, else by name (Hellas, Israel and Mideast give none).
// Format: gzip'd text, one line per airport:
//   "<lat>,<lon>,<type>,<codes separated by spaces>,<name>|<municipality>|<keywords>"
// lat/lon with 5 decimals, type L large, M medium, S small, W seaplane base; the names part runs to the line's end
// (it may hold commas; never a line break). A code is listed only on the first airport that has it.
// Usage: node src/airportpack.mjs
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';
import { ROOT_CACHE } from './projection.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '../../../desktop/src/main/resources/importer/airports.csv.gz');
const csv = fs.readFileSync(path.join(ROOT_CACHE, 'airports.csv'), 'utf8').split('\n');
const head = csv[0].split(',').map((s) => s.replace(/"/g, ''));
const col = (n) => head.indexOf(n);
const TYPES = { large_airport: 'L', medium_airport: 'M', small_airport: 'S', seaplane_base: 'W' };
const seen = new Set();
const lines = [];
let codes = 0;
for (const line of csv.slice(1)) {
  const f = line.match(/("([^"]|"")*"|[^,]*)(,|$)/g)?.map((s) => s.replace(/,$/, '').replace(/^"|"$/g, '').replace(/""/g, '"'));
  if (!f || f.length < head.length) continue;
  const type = TYPES[f[col('type')]];
  if (!type) continue;
  const lat = parseFloat(f[col('latitude_deg')]), lon = parseFloat(f[col('longitude_deg')]);
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
  const own = [];
  for (const k of [f[col('icao_code')], f[col('gps_code')], f[col('ident')], f[col('local_code')]]) {
    if (!k || k.length < 3 || k.length > 4 || !/^[A-Z0-9]+$/.test(k) || seen.has(k)) continue;
    seen.add(k); own.push(k);
  }
  codes += own.length;
  const clean = (s) => (s || '').replace(/[|\r\n]+/g, ' ').trim();
  lines.push(`${lat.toFixed(5)},${lon.toFixed(5)},${type},${own.join(' ')},${clean(f[col('name')])}|${clean(f[col('municipality')])}|${clean(f[col('keywords')])}`);
}
const gz = zlib.gzipSync(Buffer.from(lines.join('\n') + '\n'), { level: 9 });
fs.mkdirSync(path.dirname(OUT), { recursive: true });
fs.writeFileSync(OUT, gz);
console.log(`${lines.length} airports, ${codes} codes, ${(gz.length / 1e6).toFixed(2)} MB → ${OUT}`);
