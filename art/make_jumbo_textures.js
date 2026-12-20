// SA-03B JuMBO's textures (2.0.0), all made by code, our own art:
//   textures/jumbo/body.png    512x256  the giant's cloud bands (equirectangular): amber, cream, rust and brown bands with
//                                       turbulent edges and a great storm oval
//   textures/jumbo/frozen.png  512x256  the same, drained to blue-grey (how it looks locked in time)
//   textures/jumbo/storms.png  512x256  where its night side glows and its lightning flashes (a glow mask, added on top)
//   textures/jumbo/moon.png    16x16    one of its small moons: a soft grey disc
//   textures/jumbo/mark.png    16x16    a soft white glow (the frozen ring's clock marks, drawn stretched)
//   shooting_star_demo .../skill/stellar_remote/jumbo.png, jumbo_unpause.png, jumbo_pass.png 64x32: the icons in the SA
//   pixel style (a dithered night sky, stars; the banded giant; the two rows: frozen with a red play sign, and drifting off)
// Run: node art/make_jumbo_textures.js   (Node 22+, no npm packages)
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets');
const OURS = path.join(RES, 'shooting_star_addition', 'textures');
const ICONS = path.join(RES, 'shooting_star_demo', 'textures', 'gui', 'sprites', 'skill', 'stellar_remote');

function png(file, w, h, pixel) { // pixel(x, y) -> [r, g, b, a] (0-255)
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const p = pixel(x, y), o = y * (w * 4 + 1) + 1 + x * 4;
    for (let i = 0; i < 4; i++) raw[o + i] = Math.max(0, Math.min(255, Math.round(p[i])));
  }
  const chunk = (type, data) => {
    const body = Buffer.concat([Buffer.from(type, 'ascii'), data]), out = Buffer.alloc(body.length + 8);
    out.writeUInt32BE(data.length, 0); body.copy(out, 4); out.writeUInt32BE(zlib.crc32(body), body.length + 4);
    return out;
  };
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]));
  console.log('wrote', path.relative(path.join(__dirname, '..'), file));
}

function hash3(x, y, z) {
  let h = (x * 374761393 + y * 668265263 + z * 2147483647) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
function value3(x, y, z) {
  const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z);
  const fx = x - xi, fy = y - yi, fz = z - zi;
  const s = t => t * t * (3 - 2 * t), u = s(fx), v = s(fy), w = s(fz);
  const l = (a, b, t) => a + (b - a) * t;
  const c = (dx, dy, dz) => hash3(xi + dx, yi + dy, zi + dz);
  return l(l(l(c(0, 0, 0), c(1, 0, 0), u), l(c(0, 1, 0), c(1, 1, 0), u), v),
           l(l(c(0, 0, 1), c(1, 0, 1), u), l(c(0, 1, 1), c(1, 1, 1), u), v), w);
}
function fbm(x, y, z, oct) {
  let a = 0.5, f = 1, t = 0, n = 0;
  for (let i = 0; i < oct; i++) { t += a * value3(x * f, y * f, z * f); n += a; a *= 0.5; f *= 2.03; }
  return t / n;
}
function sphere(x, y, w, h) {
  const lon = x / w * Math.PI * 2, lat = (y / h - 0.5) * Math.PI;
  return [Math.cos(lat) * Math.cos(lon), Math.sin(lat), Math.cos(lat) * Math.sin(lon), lat, lon];
}
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const clamp = v => Math.max(0, Math.min(1, v));
const hexc = h => [((h >> 16) & 255) / 255, ((h >> 8) & 255) / 255, (h & 255) / 255];

// ---- the giant's bands ----
const W = 512, H = 256;
const BANDS = [0xE9D6B0, 0xC98A4E, 0xF2E4C8, 0xA8613A, 0xE2B985, 0x7E4A2E, 0xEFD9B4, 0xB8743F, 0xDCC39A, 0x8E5634, 0xF0DEBE];
const body = [], frozen = [], storms = [];
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  const [sx, sy, sz, lat, lon] = sphere(x + 0.5, y + 0.5, W, H);
  // the bands, their edges pulled about by turbulence (stronger near the edges)
  const warp = (fbm(sx * 4 + 3, sy * 4, sz * 4, 5) - 0.5) * 0.35 + (fbm(sx * 11 - 2, sy * 11, sz * 11, 4) - 0.5) * 0.08;
  const b = Math.max(0, Math.min(BANDS.length - 1.001, (Math.sin(lat) * 0.5 + 0.5) * (BANDS.length - 1) + warp * 3.2));
  const i0 = Math.max(0, Math.min(BANDS.length - 1, Math.floor(b))), i1 = Math.min(BANDS.length - 1, i0 + 1);
  const k = b - Math.floor(b);
  let c = mix(hexc(BANDS[i0]), hexc(BANDS[i1]), k * k * (3 - 2 * k));
  // fine streaks along the bands
  c = c.map(v => v * (0.9 + 0.18 * fbm(sx * 2, sy * 40, sz * 2, 3)));
  // the great storm oval, south of the middle, with a darker ring
  const dlat = (lat + 0.38) / 0.09, dlon = Math.atan2(Math.sin(lon - 1.2), Math.cos(lon - 1.2)) / 0.22;
  const oval = Math.hypot(dlat, dlon);
  if (oval < 1.4) {
    const swirl = fbm(sx * 18, sy * 18, sz * 18, 3);
    c = mix(c, oval < 1.0 ? [0.86, 0.42, 0.24].map(v => v * (0.85 + 0.3 * swirl)) : [0.55, 0.32, 0.2], clamp(1.4 - oval) * 1.2);
  }
  // small white storms at the band edges
  const spot = fbm(sx * 26 + 9, sy * 26, sz * 26, 2);
  if (spot > 0.72 && Math.abs(k - 0.5) > 0.32) c = mix(c, [1, 0.98, 0.94], clamp((spot - 0.72) * 6));
  body.push([c[0] * 255, c[1] * 255, c[2] * 255, 255]);
  // locked in time: the colour drained to blue-grey, the light kept
  const l = 0.3 * c[0] + 0.55 * c[1] + 0.15 * c[2];
  const g = [0.64, 0.72, 0.82].map(v => v * (0.35 + 0.85 * l));
  frozen.push([g[0] * 255, g[1] * 255, g[2] * 255, 255]);
  // the storms that glow on its night side: clumps at the band edges, the oval's rim
  const cells = clamp((fbm(sx * 9 - 5, sy * 9, sz * 9, 4) - 0.48) * 4) * (0.4 + 0.6 * clamp(Math.abs(k - 0.5) * 2.4 - 0.4));
  const s = Math.max(cells, clamp(1.0 - Math.abs(oval - 1.15) * 3) * 0.8);
  storms.push([255 * s, 255 * s, 255 * s, 255]);
}
png(path.join(OURS, 'jumbo', 'body.png'), W, H, (x, y) => body[y * W + x]);
png(path.join(OURS, 'jumbo', 'frozen.png'), W, H, (x, y) => frozen[y * W + x]);
png(path.join(OURS, 'jumbo', 'storms.png'), W, H, (x, y) => storms[y * W + x]);

// ---- a small moon: a soft grey disc, a little cratered ----
png(path.join(OURS, 'jumbo', 'moon.png'), 16, 16, (x, y) => {
  const d = Math.hypot(x + 0.5 - 8, y + 0.5 - 8) / 8;
  if (d > 1) return [0, 0, 0, 0];
  const v = 0.75 + 0.25 * hash3(x, y, 7) - (d > 0.8 ? 0.15 : 0);
  return [220 * v, 222 * v, 226 * v, 255 * clamp((1 - d) * 6)];
});

// ---- the frozen ring's clock mark: a soft white glow ----
png(path.join(OURS, 'jumbo', 'mark.png'), 16, 16, (x, y) => {
  const d = Math.hypot(x + 0.5 - 8, y + 0.5 - 8) / 8;
  return [255, 255, 255, 255 * clamp(Math.exp(-d * d * 3.2) * 1.15 - 0.08)];
});

// ---- the icons (64x32, pixel art, the SA style) ----
let seed = 404;
function rand() {
  seed = (seed + 0x6D2B79F5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}
const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255];
const IW = 64, IH = 32;
function icon(file, draw) {
  seed = 404;
  const px = Array.from({ length: IW * IH }, (_, i) => {
    const x = i % IW, y = Math.floor(i / IW);
    const k = y / IH + (((x + y * 2) % 4) / 4 - 0.4) * 0.12;
    return mix([0x08, 0x10, 0x2C], [0x1A, 0x2A, 0x5E], clamp(k)).concat(255);
  });
  const put = (x, y, h) => { x = Math.round(x); y = Math.round(y); if (x >= 0 && y >= 0 && x < IW && y < IH) px[y * IW + x] = hex(h); };
  for (let i = 0; i < 14; i++) put(rand() * IW, rand() * IH, rand() < 0.3 ? 0xFFF4C8 : 0xDDE8FF);
  draw(put);
  png(path.join(ICONS, file), IW, IH, (x, y) => px[y * IW + x]);
}
// the banded giant, lit from the upper left; colours per band from the top down
function giant(put, cx, cy, r, palette, shadow) {
  for (let y = 0; y < IH; y++) for (let x = 0; x < IW; x++) {
    const dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy);
    if (d > r) continue;
    const band = Math.floor(((dy / r) * 0.5 + 0.5) * palette.length + Math.sin(dx * 0.7) * 0.25);
    let c = palette[Math.max(0, Math.min(palette.length - 1, band))];
    const lit = clamp(0.62 - (dx + dy) / (2.3 * r));
    if (lit < 0.18) c = shadow;
    if (d > r - 1) c = lit > 0.3 ? palette[0] : shadow;
    put(x, y, c);
  }
}
const WARM = [0xF2E4C8, 0xC98A4E, 0xE9D6B0, 0xA8613A, 0xE2B985, 0x7E4A2E, 0xEFD9B4];
const COLD = [0xC8D3E0, 0x8C9AAD, 0xB7C3D2, 0x75849A, 0xA8B5C6, 0x5E6C80, 0xC2CDDA];
icon('jumbo.png', put => {
  giant(put, 44, 16, 13, WARM, 0x3A2418);
  put(40, 21, 0xD9683A); put(41, 21, 0xD9683A); put(41, 22, 0xB44E2C); // the storm oval
  for (const [x, y] of [[26, 9], [24, 22], [60, 6], [30, 27]]) { put(x, y, 0xD9DCE2); put(x + 1, y, 0xA9ADB5); } // its moons
  // a tiny Earth below, the wind lines streaking east from it
  put(9, 24, 0x4A8FD8); put(10, 24, 0x3D7A3A); put(9, 25, 0x2E5FA8); put(10, 25, 0x4A8FD8);
  for (let i = 0; i < 6; i++) put(12 + i * 2, 24 - (i % 2), 0x8DB8E6);
});
icon('jumbo_unpause.png', put => {
  giant(put, 44, 16, 13, COLD, 0x2A3442);
  for (const [x, y] of [[26, 9], [24, 22], [60, 6]]) put(x, y, 0xA9B4C4);
  // the red play sign: unpause
  for (let y = 0; y < 13; y++) for (let x = 0; x <= Math.min(y, 12 - y); x++) put(8 + x, 10 + y, x === Math.min(y, 12 - y) || x === 0 ? 0xFF3B3B : 0xC42222);
});
icon('jumbo_pass.png', put => {
  // the giant small and far off, drifting away up to the right, its trail fading
  giant(put, 50, 9, 6, WARM, 0x3A2418);
  for (let i = 0; i < 9; i++) put(42 - i * 3, 13 + i * 1.5, i < 4 ? 0x8DB8E6 : 0x4A6A9A);
  // a red arrow pointing away
  for (let i = 0; i < 12; i++) put(8 + i, 24 - i * 0.5, 0xFF3B3B);
  put(18, 18, 0xFF3B3B); put(17, 17, 0xFF3B3B); put(19, 20, 0xFF3B3B); put(16, 19, 0xFF3B3B);
});

// SA-03's row (2.0.0, one row for both): Roche's cracked ice world on the left, JuMBO's bands on the right
icon('sa03.png', put => {
  const CX = 17, CY = 16, R = 11;
  for (let y = 0; y < IH; y++) for (let x = 0; x < IW; x++) {
    const dx = x - CX, dy = y - CY, d = Math.hypot(dx, dy);
    if (d > R) continue;
    const lit = clamp(0.55 - (dx + dy) / (2.2 * R));
    let c = lit > 0.7 ? 0xFFFFFF : lit > 0.45 ? 0xDDEFFB : lit > 0.25 ? 0xA9D2F0 : lit > 0.1 ? 0x6E95BD : 0x3B557A;
    if (d > R - 1) c = lit > 0.3 ? 0xC8E4F7 : 0x2E4466;
    put(x, y, c);
  }
  for (const [x0, y0, x1, y1] of [[11, 10, 19, 19], [19, 19, 22, 25], [15, 22, 25, 13]]) {
    for (let s = 0; s <= 1; s += 0.08) put(x0 + (x1 - x0) * s, y0 + (y1 - y0) * s, 0x2E4466);
  }
  put(12, 11, 0x7FD8FF); put(14, 9, 0x7FD8FF);
  giant(put, 47, 16, 12, WARM, 0x3A2418);
  for (let y = 5; y < 28; y += 3) put(32, y, 0x8C9AAD);
});
