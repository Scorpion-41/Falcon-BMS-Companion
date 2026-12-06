/**
 * Compares the extractor's per-theater dump (`paritydump.mjs`) with the PC program's Kotlin port of it
 * (`--importparity`), file by file:
 *
 *   node src/paritycompare.mjs <jsDir> <ktDir> [files, comma separated]
 *
 * Every theater folder of <jsDir> against the same folder of <ktDir>: missing and extra keys (with their JSON paths),
 * array lengths, numbers equal within 1e-6 relative or 0.01 absolute, strings and booleans exact, null against a value
 * a difference. One summary line per theater, the first 20 differences of each, exit 1 on any difference.
 *
 * ALLOW lists the differences that are JavaScript's own quirks rather than the port's (path regex → reason); keep it
 * tiny and explained.
 */
import fs from 'node:fs';
import path from 'node:path';

const [jsDir, ktDir, filesArg] = process.argv.slice(2);
if (!jsDir || !ktDir) { console.error('usage: node src/paritycompare.mjs <jsDir> <ktDir> [files]'); process.exit(2); }
const FILES = filesArg ? filesArg.split(',') : ['theater.json', 'airports.json', 'radio.json', 'ppt.json', 'entry.json', 'geo.json', 'db.json', 'terrain.json'];

/** [file, path regex, why] — a difference whose file and path match is counted apart and does not fail the run. */
const ALLOW = [
];

const close = (a, b) => a === b || (Number.isFinite(a) && Number.isFinite(b) && (Math.abs(a - b) <= 0.01 || Math.abs(a - b) <= 1e-6 * Math.max(Math.abs(a), Math.abs(b))));
const kind = (v) => (v === null ? 'null' : Array.isArray(v) ? 'array' : typeof v);
const show = (v) => { const s = JSON.stringify(v); return s === undefined ? 'undefined' : s.length > 80 ? s.slice(0, 77) + '...' : s; };

function compare(a, b, p, out) {
  const ka = kind(a), kb = kind(b);
  if (ka !== kb) { out.push(`${p}: ${ka} ${show(a)} vs ${kb} ${show(b)}`); return; }
  if (ka === 'array') {
    if (a.length !== b.length) out.push(`${p}: length ${a.length} vs ${b.length}`);
    for (let i = 0; i < Math.min(a.length, b.length); i++) compare(a[i], b[i], `${p}[${i}]`, out);
  } else if (ka === 'object') {
    for (const k of Object.keys(a)) {
      if (!(k in b)) out.push(`${p}.${k}: missing in kt (js ${show(a[k])})`);
      else compare(a[k], b[k], `${p}.${k}`, out);
    }
    for (const k of Object.keys(b)) if (!(k in a)) out.push(`${p}.${k}: extra in kt (${show(b[k])})`);
  } else if (ka === 'number') {
    if (!close(a, b)) out.push(`${p}: ${a} vs ${b}`);
  } else if (a !== b) out.push(`${p}: ${show(a)} vs ${show(b)}`);
}

let failed = false;
const theaters = fs.readdirSync(jsDir, { withFileTypes: true }).filter((d) => d.isDirectory()).map((d) => d.name).sort();
for (const id of theaters) {
  const diffs = [];
  let allowed = 0, files = 0;
  for (const f of FILES) {
    const jf = path.join(jsDir, id, f), kf = path.join(ktDir, id, f);
    if (!fs.existsSync(jf)) continue;
    files++;
    if (!fs.existsSync(kf)) { diffs.push(`${f}: missing in kt`); continue; }
    const out = [];
    compare(JSON.parse(fs.readFileSync(jf, 'utf8')), JSON.parse(fs.readFileSync(kf, 'utf8')), '$', out);
    for (const d of out) {
      if (ALLOW.some(([af, re]) => af === f && re.test(d))) allowed++;
      else diffs.push(`${f} ${d}`);
    }
  }
  if (diffs.length) failed = true;
  console.log(`${diffs.length ? 'DIFF' : 'SAME'} ${id}: ${files} files, ${diffs.length} differences${allowed ? `, ${allowed} allowed` : ''}`);
  for (const d of diffs.slice(0, 20)) console.log(`   ${d}`);
}
for (const id of fs.existsSync(ktDir) ? fs.readdirSync(ktDir, { withFileTypes: true }).filter((d) => d.isDirectory()).map((d) => d.name) : []) {
  if (!theaters.includes(id)) { failed = true; console.log(`DIFF ${id}: only in kt`); }
}
process.exit(failed ? 1 : 0);
