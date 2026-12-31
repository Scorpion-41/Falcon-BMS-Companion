/**
 * A theater's campaign objectives: CampId, name, class (OCD), and position (north and east, feet).
 *
 * The list is the theater's `CampObjData.XML`, which BMS writes from the campaign start. An add-on can ship another
 * theater's (US Southwest 4.38 ships Korea's, and the importer gave it Korean airbases), so it is checked against the
 * theater's own start, whose `.obj` part is what the sim flies: where fewer than half of the start's airbases and
 * airstrips are in the XML at the same place (1 nm), the start's objectives are used instead, and also where there is
 * no XML. Only a start BMS itself keeps up to date is asked, the first of `STARTS` that can be read: `te_new.tac` is
 * years behind in the Balkans, EF2000, the Falklands and Hellas, and so is Korea's `Save5.cam`.
 */
import path from 'node:path';
import fs from 'node:fs';
import { findFileCI, readText } from './util.mjs';

const STARTS = ['te_new_nt.tac', 'instant.cam', 'save0.cam'];
const SAME_PLACE_FT = 6076;
/** an objective's type in a save is its class table row counted from 100 */
const CT_BASE = 100;
const FEET_PER_CELL = 3279.98;
const TEXT = new TextDecoder('windows-1252');

/** `{ objs: Map campId → { campId, name, ocd, x, y }, source, note, instead }`; `objs` is empty when nothing could be read. */
export function campaignObjects(th, db) {
  const xmlFile = findFileCI(th.campaignDir, 'CampObjData.XML');
  const xml = fromXml(readText(xmlFile ?? ''));
  const start = firstStart(th, db);
  if (!start) return { objs: xml, source: 'CampObjData.XML', note: 'no campaign start to check it against', instead: false };
  let same = 0;
  for (const f of start.fields) {
    const o = xml.get(f.campId);
    if (o && Math.hypot(o.x - f.x, o.y - f.y) <= SAME_PLACE_FT) same++;
  }
  const note = `${same} of the ${start.fields.length} airbases and airstrips of ${start.name} are in CampObjData.XML at the same place`;
  if (same * 2 >= start.fields.length) return { objs: xml, source: 'CampObjData.XML', note, instead: false };
  return { objs: start.objs, source: start.name, note: xmlFile ? note : 'the theater has no CampObjData.XML', instead: true };
}

function fromXml(text) {
  const objs = new Map();
  for (const m of (text ?? '').matchAll(/<CampObj CampId="(\d+)">([\s\S]*?)<\/CampObj>/g)) {
    const g = (t) => (m[2].match(new RegExp(`<${t}>([^<]*)</${t}>`)) || [])[1];
    objs.set(+m[1], { campId: +m[1], name: (g('CampName') || '').trim(), ocd: +g('OcdIndex'), x: +g('PositionX'), y: +g('PositionY') });
  }
  return objs;
}

/** The first start of `STARTS` with a readable `.obj` part that holds an airfield. */
function firstStart(th, db) {
  for (const n of STARTS) {
    const file = findFileCI(th.campaignDir, n);
    if (!file) continue;
    let list = null;
    try { list = objectives(fs.readFileSync(file)); } catch { /* not a file of this kind: the next one */ }
    if (!list) continue;
    const objs = new Map();
    const fields = [];
    for (const o of list.sort((a, b) => a.campId - b.campId)) {
      const c = db.ct[o.type - CT_BASE];
      if (!c || +c.Domain !== 3 || +c.Class !== 4) continue;
      const r = { campId: o.campId, name: o.name, ocd: +c.EntityIdx, x: o.x, y: o.y };
      objs.set(r.campId, r);
      if (+c.Type === 1 || +c.Type === 2) fields.push(r);
    }
    if (fields.length) return { name: path.basename(file), objs, fields };
  }
  return null;
}

/** The objectives of a `.cam`/`.tac`, or null when it has none or its `.obj` part does not walk exactly. */
function objectives(b) {
  let p = b.readInt32LE(0);
  const count = b.readInt32LE(p); p += 4;
  const parts = {};
  for (let i = 0; i < count; i++) {
    const l = b[p++];
    const name = b.toString('latin1', p, p + l).toLowerCase(); p += l;
    parts[name.split('.').pop()] ??= [b.readInt32LE(p), b.readInt32LE(p + 4)]; p += 8;
  }
  if (!parts.obj) return null;
  const ver = parts.ver ? parseInt(b.toString('latin1', parts.ver[0], parts.ver[0] + parts.ver[1]), 10) || 0 : 0;
  const at = parts.obj[0];
  const records = b.readInt16LE(at), size = b.readInt32LE(at + 2);
  if (records <= 0) return null;
  const u = unpack(b.subarray(0, at + parts.obj[1]), at + 10, size);
  if (!u) return null;
  const out = [];
  let q = 0;
  while (out.length < records && q < size) {
    const type = u.readInt16LE(q);
    if (u.readUInt16LE(q + 10) !== type) return null;
    const cx = u.readInt16LE(q + 12), cy = u.readInt16LE(q + 14);
    const campId = u.readInt16LE(q + 29);
    q += 42;
    q += 1 + u[q]; // the buildings' states
    q += 12; // priority, name number, parent, first owner
    q += 1 + u[q] * 16; // links
    q += u[q] ? 33 : 1; // radar
    let x = (cy + 0.5) * FEET_PER_CELL, y = (cx + 0.5) * FEET_PER_CELL;
    if (ver >= 103) { x = mm(u.readDoubleLE(q)); y = mm(u.readDoubleLE(q + 8)); q += 28; }
    let name = '';
    if (ver >= 106) { name = TEXT.decode(u.subarray(q, q + 80)).split('\0')[0].trim(); q += 80; }
    out.push({ campId, type, name, x, y });
  }
  return q === size && out.length === records ? out : null;
}

/** a position as CampObjData.XML gives it, to three decimals */
const mm = (v) => Math.round(v * 1000) / 1000;

/** Falcon's packing: a 4 KB window, 12-bit offsets, 4-bit lengths, flag bits from the lowest, 1 = a plain byte. */
function unpack(src, from, want) {
  const out = Buffer.alloc(want), win = Buffer.alloc(4096);
  let r = from, w = 0, head = 1, bit = 8, flags = 0;
  while (w < want) {
    if (bit === 8) { if (r >= src.length) return null; flags = src[r++]; bit = 0; }
    if ((flags >> bit++) & 1) {
      if (r >= src.length) return null;
      out[w++] = win[head] = src[r++]; head = (head + 1) & 4095;
      continue;
    }
    if (r + 1 >= src.length) return null;
    const a = src[r], at = src[r + 1] | ((a & 0x0f) << 8); r += 2;
    for (let i = 0, n = Math.min((a >> 4) + 2, want - w); i < n; i++) { out[w++] = win[head] = win[(at + i) & 4095]; head = (head + 1) & 4095; }
  }
  return out;
}
