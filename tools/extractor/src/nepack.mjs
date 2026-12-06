// Natural Earth 1:10m (public domain) as one compact pack for the PC program's theater importer (after 1.4.4):
// the four layers geo.mjs reads, so an imported theater gets its borders, provinces and country/region labels
// without the internet. Lines are kept at Natural Earth's own points (to 1e-5°, about a metre); the two polygon
// layers, read only to place labels on a 256/512 grid of the theater, are simplified first.
//
// Format (all integers big-endian or varints; coordinates in 1e-5 degrees):
//   "BMSCNE1\n", then per layer: u8 id (1 borders, 2 provinces, 3 countries, 4 regions), varint feature count,
//   per feature: u8 flags (bit 0 disputed), varint name length + UTF-8 name, i32 minLon, minLat, maxLon, maxLat,
//   varint ring count, per ring: varint point count, then zigzag varint deltas of lon, lat (the first from 0, 0).
// Written gzip'd to desktop/src/main/resources/importer/ne10m.bin.gz.
// Usage: node src/nepack.mjs
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';
import { loadGeoJson, geometryLines } from './geodata.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '../../../desktop/src/main/resources/importer/ne10m.bin.gz');

const bytes = [];
const u8 = (v) => bytes.push(v & 0xff);
const i32 = (v) => { u8(v >>> 24); u8(v >>> 16); u8(v >>> 8); u8(v); };
function varint(v) { while (v > 0x7f) { u8((v & 0x7f) | 0x80); v = Math.floor(v / 128); } u8(v); }
const zig = (v) => (v >= 0 ? v * 2 : -v * 2 - 1);
function str(s) { const b = Buffer.from(s || '', 'utf8'); varint(b.length); for (const x of b) u8(x); }

/** Douglas–Peucker on [lon, lat] points, tolerance in degrees. */
function simplify(pts, tol) {
  if (pts.length < 3 || tol <= 0) return pts;
  const keep = new Uint8Array(pts.length); keep[0] = keep[pts.length - 1] = 1;
  const stack = [[0, pts.length - 1]];
  while (stack.length) {
    const [a, b] = stack.pop();
    const [ax, ay] = pts[a], [bx, by] = pts[b];
    const dx = bx - ax, dy = by - ay, len = Math.hypot(dx, dy);
    let best = -1, bi = -1;
    for (let i = a + 1; i < b; i++) {
      // a closed ring starts and ends on one point: measure from it, or nothing but the two ends would be kept
      const d = len === 0 ? Math.hypot(pts[i][0] - ax, pts[i][1] - ay) : Math.abs(dy * (pts[i][0] - ax) - dx * (pts[i][1] - ay)) / len;
      if (d > best) { best = d; bi = i; }
    }
    if (best > tol) { keep[bi] = 1; stack.push([a, bi], [bi, b]); }
  }
  return pts.filter((_, i) => keep[i]);
}

let points = 0;
function layer(id, file, nameOf, flagsOf, tol) {
  const feats = loadGeoJson(file).features;
  u8(id); varint(feats.length);
  for (const f of feats) {
    const rings = geometryLines(f.geometry).map((r) => simplify(r, tol)).filter((r) => r.length >= 2);
    const q = rings.map((r) => r.map(([lon, lat]) => [Math.round(lon * 1e5), Math.round(lat * 1e5)]));
    let x0 = 2e9, y0 = 2e9, x1 = -2e9, y1 = -2e9;
    for (const r of q) for (const [x, y] of r) { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); }
    u8(flagsOf(f.properties)); str(nameOf(f.properties));
    i32(x0); i32(y0); i32(x1); i32(y1);
    varint(q.length);
    for (const r of q) {
      varint(r.length); points += r.length;
      let px = 0, py = 0;
      for (const [x, y] of r) { varint(zig(x - px)); varint(zig(y - py)); px = x; py = y; }
    }
  }
}

for (const c of 'BMSCNE1\n') u8(c.charCodeAt(0));
layer(1, 'ne_10m_admin_0_boundary_lines_land', () => '', (p) => (/disputed|indefinite|line of control|claim/i.test(p.FEATURECLA || '') ? 1 : 0), 0);
layer(2, 'ne_10m_admin_1_states_provinces_lines', () => '', () => 0, 0);
layer(3, 'ne_10m_admin_0_countries', (p) => p.NAME || p.NAME_EN || '', () => 0, 0.003);
layer(4, 'ne_10m_admin_1_states_provinces', (p) => p.name_en || p.name || '', () => 0, 0.003);
const raw = Buffer.from(bytes);
const gz = zlib.gzipSync(raw, { level: 9 });
fs.mkdirSync(path.dirname(OUT), { recursive: true });
fs.writeFileSync(OUT, gz);
console.log(`${points} points, ${(raw.length / 1e6).toFixed(1)} MB raw, ${(gz.length / 1e6).toFixed(2)} MB gzip → ${OUT}`);
