// SA-04B Proxima CME's icon (2026-12-17, Fable, task C3), all made by code, our own art:
//   shooting_star_demo .../skill/stellar_remote/proxima_cme.png 64x32: the red star in the corner, the gate in the sky, the
//   pillar coming down from it onto the land, the wall of fire running out either side
// Run: node art/make_cme_icon.js   (Node 22+, no npm packages)
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const FILE = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'shooting_star_demo', 'textures', 'gui', 'sprites', 'skill',
  'stellar_remote', 'proxima_cme.png');
const W = 64, H = 32;
const hex = h => [h >> 16 & 255, h >> 8 & 255, h & 255];
const mix = (a, b, k) => a.map((v, i) => v + (b[i] - v) * Math.max(0, Math.min(1, k)));
let seed = 404;
const rand = () => { seed = Math.imul(seed ^ seed >>> 15, 0x2C1B3C6D) + 0x6D2B79F5 | 0; return ((seed ^ seed >>> 14) >>> 0) / 4294967296; };
// a dusk burnt crimson, dithered, darker at the top
const px = Array.from({ length: W * H }, (_, i) => {
  const x = i % W, y = Math.floor(i / W), k = y / H + (((x + y * 2) % 4) / 4 - 0.4) * 0.12;
  return mix(hex(0x12060F), hex(0x5A1424), k);
});
const put = (x, y, h, a = 1) => { x = Math.round(x); y = Math.round(y); if (x >= 0 && y >= 0 && x < W && y < H) px[y * W + x] = mix(px[y * W + x], hex(h), a); };
for (let i = 0; i < 12; i++) put(rand() * W, rand() * 14, 0xF6C9C0);
// the star, with four rays
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  const d = Math.hypot(x - 9, y - 8);
  if (d < 3.1) put(x, y, d < 1.6 ? 0xFFF2E4 : 0xFF8A5A); else if (d < 6.5) put(x, y, 0xFF4A3A, 0.5 * (1 - (d - 3.1) / 3.4));
}
for (let i = 4; i < 9; i++) for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) put(9 + dx * i, 8 + dy * i, 0xFF8A6A, 1 - (i - 3) / 6);
// the land
const top = x => 27 + Math.round(Math.sin(x * 0.4) * 0.6);
for (let x = 0; x < W; x++) for (let y = top(x); y < H; y++) put(x, y, y === top(x) ? 0x3A1A16 : 0x1C0C0E);
// the pillar: a white core in a red sheath
for (let y = 6; y < 28; y++) { const wide = 2.2 + (y - 6) * 0.09;
  for (let x = -6; x <= 6; x++) { const d = Math.abs(x) / wide; if (d <= 1.35) put(38 + x, y, d < 0.45 ? 0xFFF6EA : d < 0.9 ? 0xFF9A5C : 0xE8323C, d < 0.9 ? 1 : 0.7); } }
// the gate, seen from the side a little: two rings and their panels
for (let i = 0; i < 80; i++) { const a = i / 80 * Math.PI * 2;
  put(38 + Math.cos(a) * 9, 5 + Math.sin(a) * 2.2, 0xFFD2B0); if (i % 5 < 2) put(38 + Math.cos(a) * 13, 5 + Math.sin(a) * 3.4, 0xC4564A); }
// the wall of fire, either side of where it lands
for (let x = 0; x < W; x++) { const d = Math.abs(x - 38); if (d < 5 || d > 22) continue; const tall = 4.5 * (1 - (d - 5) / 20) + (x * 7 % 3) * 0.7;
  for (let i = 0; i < tall; i++) put(x, top(x) - i, i < 1 ? 0xFFE6B0 : i < tall * 0.6 ? 0xFF8A3C : 0xD8343C); }
for (let x = 32; x <= 44; x++) put(x, 27, 0xFFFFFF);
const raw = Buffer.alloc((W * 4 + 1) * H);
px.forEach((p, i) => { const o = Math.floor(i / W) * (W * 4 + 1) + 1 + i % W * 4; p.forEach((v, c) => { raw[o + c] = Math.round(v); }); raw[o + 3] = 255; });
const chunk = (type, data) => { const body = Buffer.concat([Buffer.from(type, 'ascii'), data]), out = Buffer.alloc(body.length + 8);
  out.writeUInt32BE(data.length, 0); body.copy(out, 4); out.writeUInt32BE(zlib.crc32(body), body.length + 4); return out; };
const head = Buffer.alloc(13); head.writeUInt32BE(W, 0); head.writeUInt32BE(H, 4); head[8] = 8; head[9] = 6;
fs.writeFileSync(FILE, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
  chunk('IEND', Buffer.alloc(0))]));
console.log('wrote', FILE);
