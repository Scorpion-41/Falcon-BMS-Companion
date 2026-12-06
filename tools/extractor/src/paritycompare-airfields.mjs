/**
 * Compares the ground charts of `paritydump-airfields.mjs` (the extractor) with the PC program's Kotlin port
 * (`--importparity-airfields`), theater by theater, and the port's files with the bundled `data/airfields`.
 *
 *   node src/paritycompare-airfields.mjs <jsDir> <ktDir> [--bundled]
 *
 * Per theater: set.txt, warnings.txt and the set of file names; a field whose file differs is paired by its id
 * through the two indexes and its JSON compared value by value, the first differences printed with their paths.
 * `--bundled` also checks every Kotlin file against `app/src/main/assets/data/airfields` byte for byte and each set
 * against `data/index.json`'s airfieldSet. Exit 1 on any difference.
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const [jsDir, ktDir, flag] = process.argv.slice(2);
if (!jsDir || !ktDir) { console.error('usage: node src/paritycompare-airfields.mjs <jsDir> <ktDir> [--bundled]'); process.exit(2); }
const HERE = path.dirname(fileURLToPath(import.meta.url));
const ASSETS = path.join(path.resolve(HERE, '../../..'), 'app/src/main/assets/data');
const MAX_DIFFS = 12;

const read = (f) => (fs.existsSync(f) ? fs.readFileSync(f, 'utf8') : null);
const afs = (dir) => new Set(fs.readdirSync(dir).filter((f) => /^a[fi]-.*\.json$/.test(f)));

function diff(a, b, p, out) {
  if (out.length >= MAX_DIFFS) return;
  if (typeof a !== typeof b || Array.isArray(a) !== Array.isArray(b) || (a === null) !== (b === null)) { out.push(`${p}: ${JSON.stringify(a)?.slice(0, 120)} | ${JSON.stringify(b)?.slice(0, 120)}`); return; }
  if (Array.isArray(a)) {
    if (a.length !== b.length) out.push(`${p}.length: ${a.length} | ${b.length}`);
    for (let i = 0; i < Math.min(a.length, b.length); i++) diff(a[i], b[i], `${p}[${i}]`, out);
  } else if (a && typeof a === 'object') {
    const ka = Object.keys(a), kb = Object.keys(b);
    if (ka.join(',') !== kb.join(',')) out.push(`${p} keys: ${ka.join(',')} | ${kb.join(',')}`);
    for (const k of ka) if (k in b) diff(a[k], b[k], `${p}.${k}`, out);
  } else if (a !== b) out.push(`${p}: ${a} | ${b}`);
}

let bad = 0;
const index = flag === '--bundled' ? JSON.parse(fs.readFileSync(path.join(ASSETS, 'index.json'), 'utf8')) : null;
for (const id of fs.readdirSync(jsDir).filter((d) => fs.statSync(path.join(jsDir, d)).isDirectory())) {
  const jd = path.join(jsDir, id), kd = path.join(ktDir, id);
  if (!fs.existsSync(kd)) { console.log(`${id}: no Kotlin output`); bad++; continue; }
  const lines = [];
  const js = read(path.join(jd, 'set.txt')), kt = read(path.join(kd, 'set.txt'));
  if (js !== kt) lines.push(`set: ${js} | ${kt}`);
  const jw = read(path.join(jd, 'warnings.txt')) ?? '', kw = read(path.join(kd, 'warnings.txt')) ?? '';
  if (jw !== kw) {
    const a = jw.split('\n'), b = kw.split('\n');
    lines.push(`warnings differ (${a.length} | ${b.length})`);
    for (const w of a.filter((x) => !b.includes(x)).slice(0, 5)) lines.push(`  js only: ${w}`);
    for (const w of b.filter((x) => !a.includes(x)).slice(0, 5)) lines.push(`  kt only: ${w}`);
  }
  const ja = afs(jd), ka = afs(kd);
  const onlyJs = [...ja].filter((f) => !ka.has(f)), onlyKt = [...ka].filter((f) => !ja.has(f));
  let same = 0;
  for (const f of ja) if (ka.has(f) && read(path.join(jd, f)) === read(path.join(kd, f))) same++;
  if (onlyJs.length || onlyKt.length) {
    lines.push(`files: ${same} equal, ${onlyJs.length} only js, ${onlyKt.length} only kt`);
    const ji = js && js !== 'null' ? JSON.parse(read(path.join(jd, js + '.json'))) : {};
    const ki = kt && kt !== 'null' ? JSON.parse(read(path.join(kd, kt + '.json'))) : {};
    for (const k of new Set([...Object.keys(ji), ...Object.keys(ki)])) {
      if (ji[k] === ki[k]) continue;
      if (!ji[k] || !ki[k]) { lines.push(`  field ${k}: ${ji[k] ?? 'absent'} | ${ki[k] ?? 'absent'}`); continue; }
      const a = JSON.parse(read(path.join(jd, ji[k] + '.json'))), b = JSON.parse(read(path.join(kd, ki[k] + '.json')));
      const out = [];
      diff(a, b, '', out);
      lines.push(`  field ${k} (${a.name}): ${out.length ? '' : 'equal as JSON, text differs'}`);
      for (const d of out) lines.push(`    ${d}`);
    }
  }
  if (index) {
    const t = index.theaters.find((x) => x.id === id);
    const want = t ? String(t.airfieldSet ?? 'null') : '(not bundled)';
    if (t && want !== kt) lines.push(`bundled airfieldSet ${want} | kt ${kt}`);
    let differ = 0, missing = 0;
    for (const f of ka) {
      const b = read(path.join(ASSETS, 'airfields', f));
      if (b == null) missing++;
      else if (b !== read(path.join(kd, f))) differ++;
    }
    if (t && (differ || missing)) lines.push(`bundled: ${missing} files not bundled, ${differ} differ`);
  }
  if (lines.length) { bad++; console.log(`${id}: DIFFERS`); for (const l of lines) console.log('  ' + l); }
  else console.log(`${id}: equal (${ja.size} files${index ? ', bundled equal' : ''})`);
}
process.exit(bad ? 1 : 0);
