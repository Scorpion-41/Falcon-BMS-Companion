// Draws the BMS 2D Modernization Mod's icon and installer artwork:
//   bms2d/installer/app.ico     16-256 px, the program's and the installer's icon
//   bms2d/installer/banner.bmp  493x58   top banner of the installer's inner pages
//   bms2d/installer/dialog.bmp  493x312  background of the installer's welcome and finish pages
// WiX writes its own black text over the light parts (banner: x 20-406; dialog: x 180-473), so the artwork keeps to the
// rest. The mark is the Carbon style's: "2D" in a frame of corner brackets, graphite and brass. The output is checked
// in; run again only when the artwork changes:   node bms2d/installer/make-art.mjs
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const sharp = createRequire(path.join(HERE, '../../tools/extractor/'))('sharp');

const BG = '#101214', PANEL = '#171A1D', LINE = '#2A2F35', TEXT = '#E2E5E9', DIM = '#8A929B', BRASS = '#C4A052';

/** The mark in a 100 x 100 box: a graphite tile, brass corner brackets, "2D". */
const mark = (x, y, s) => `
  <g transform="translate(${x} ${y}) scale(${s / 100})">
    <rect x="0" y="0" width="100" height="100" rx="18" fill="${PANEL}"/>
    <rect x="0.5" y="0.5" width="99" height="99" rx="17.5" fill="none" stroke="${LINE}" stroke-width="1"/>
    <path d="M16,34 L16,16 L34,16 M66,16 L84,16 L84,34 M84,66 L84,84 L66,84 M34,84 L16,84 L16,66"
          fill="none" stroke="${BRASS}" stroke-width="7" stroke-linecap="square"/>
    <text x="50" y="64" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="40" font-weight="700"
          fill="${TEXT}" letter-spacing="-1">2D</text>
  </g>`;

const icon = (n) => `<svg xmlns="http://www.w3.org/2000/svg" width="${n}" height="${n}" viewBox="0 0 100 100">${mark(0, 0, 100)}</svg>`;

const dialog = `<svg xmlns="http://www.w3.org/2000/svg" width="493" height="312">
  <rect width="493" height="312" fill="#F4F5F7"/>
  <rect width="176" height="312" fill="${BG}"/>
  ${mark(48, 52, 80)}
  <text x="88" y="178" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="21" font-weight="700" fill="${TEXT}" letter-spacing="1">BMS 2D</text>
  <text x="88" y="200" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="12" font-weight="600" fill="${TEXT}" letter-spacing="1.4">MODERNIZATION MOD</text>
  <rect x="64" y="214" width="48" height="2" fill="${BRASS}"/>
  <text x="88" y="236" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="9.5" font-weight="600" fill="${DIM}" letter-spacing="1.4">FOR FALCON BMS 4.38.2</text>
  <rect x="176" y="0" width="2" height="312" fill="${BRASS}"/>
</svg>`;

const banner = `<svg xmlns="http://www.w3.org/2000/svg" width="493" height="58">
  <rect width="493" height="58" fill="#F4F5F7"/>
  <rect x="410" y="0" width="83" height="56" fill="${BG}"/>
  ${mark(428, 6, 44)}
  <rect x="0" y="56" width="493" height="2" fill="${BRASS}"/>
</svg>`;

function toBmp(rgb, w, h) {
  const rowSize = Math.ceil((w * 3) / 4) * 4;
  const pixels = Buffer.alloc(rowSize * h);
  for (let y = 0; y < h; y++) {
    const src = (h - 1 - y) * w * 3;
    for (let x = 0; x < w; x++) { const s = src + x * 3, d = y * rowSize + x * 3; pixels[d] = rgb[s + 2]; pixels[d + 1] = rgb[s + 1]; pixels[d + 2] = rgb[s]; }
  }
  const header = Buffer.alloc(54);
  header.write('BM', 0, 'latin1'); header.writeUInt32LE(54 + pixels.length, 2); header.writeUInt32LE(54, 10); header.writeUInt32LE(40, 14);
  header.writeInt32LE(w, 18); header.writeInt32LE(h, 22); header.writeUInt16LE(1, 26); header.writeUInt16LE(24, 28);
  header.writeUInt32LE(pixels.length, 34); header.writeInt32LE(3780, 38); header.writeInt32LE(3780, 42);
  return Buffer.concat([header, pixels]);
}

async function bmp(name, svg, w, h) {
  const { data, info } = await sharp(Buffer.from(svg), { density: 96 }).resize(w, h, { fit: 'fill' })
    .flatten({ background: '#ffffff' }).removeAlpha().raw().toBuffer({ resolveWithObject: true });
  if (info.width !== w || info.height !== h) throw new Error(`${name}: ${info.width}x${info.height}`);
  fs.writeFileSync(path.join(HERE, name), toBmp(data, w, h));
  await sharp(Buffer.from(svg), { density: 96 }).resize(w, h, { fit: 'fill' }).png().toFile(path.join(HERE, name.replace('.bmp', '.png')));
  console.log('wrote', name);
}

/** An .ico of PNG images (Windows Vista and later read PNG entries at every size). */
async function ico(name, sizes) {
  const pngs = [];
  for (const n of sizes) pngs.push(await sharp(Buffer.from(icon(n)), { density: Math.max(72, n * 0.96) }).resize(n, n).png().toBuffer());
  const head = Buffer.alloc(6 + 16 * sizes.length);
  head.writeUInt16LE(0, 0); head.writeUInt16LE(1, 2); head.writeUInt16LE(sizes.length, 4);
  let offset = head.length;
  sizes.forEach((n, i) => {
    const e = 6 + i * 16;
    head[e] = n >= 256 ? 0 : n; head[e + 1] = n >= 256 ? 0 : n; head[e + 2] = 0; head[e + 3] = 0;
    head.writeUInt16LE(1, e + 4); head.writeUInt16LE(32, e + 6); head.writeUInt32LE(pngs[i].length, e + 8); head.writeUInt32LE(offset, e + 12);
    offset += pngs[i].length;
  });
  fs.writeFileSync(path.join(HERE, name), Buffer.concat([head, ...pngs]));
  await sharp(Buffer.from(icon(256)), { density: 245 }).resize(256, 256).png().toFile(path.join(HERE, 'app.png'));
  console.log('wrote', name);
}

await ico('app.ico', [16, 20, 24, 32, 40, 48, 64, 128, 256]);
await bmp('dialog.bmp', dialog, 493, 312);
await bmp('banner.bmp', banner, 493, 58);
