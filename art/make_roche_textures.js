// SA-03A Roche's textures (2.0.0), all made by code, our own art:
//   textures/roche/ice.png     1024x512 the ice world's surface (equirectangular): pale ice, stains, dark cracks
//   textures/roche/cracks.png  1024x512 the same cracks as a glow mask (added on top while they light from inside)
//   textures/roche/relief.png  1024x512 its heights, for light on the ridges in the film (shaders/core/roche_space.fsh)
//   textures/roche/piece.png   32x32    one piece of the stream and ring: a soft point with a bright core
//   textures/block/ring_shard.png 16x16 the Ring Shard block (pixel art: blue-white ice, a dark stone heart)
//   shooting_star_demo .../skill/stellar_remote/roche.png 64x32: the skill's icon in the SA pixel style (a dithered
//   night sky, stars, the ice world on the right coming apart into a stream of pieces that arcs away)
// Run: node art/make_roche_textures.js   (Node 22+, no npm packages)
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets');
const OURS = path.join(RES, 'shooting_star_addition', 'textures');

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

// ---- noise on the sphere (so the map wraps round with no seam) ----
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
function worley(x, y, z) { // F1 and F2 distances to jittered cell points
  const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z);
  let f1 = 9, f2 = 9;
  for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
    const cx = xi + dx, cy = yi + dy, cz = zi + dz;
    const px = cx + hash3(cx, cy, cz), py = cy + hash3(cx + 17, cy, cz), pz = cz + hash3(cx, cy + 31, cz);
    const d = Math.hypot(px - x, py - y, pz - z);
    if (d < f1) { f2 = f1; f1 = d; } else if (d < f2) f2 = d;
  }
  return [f1, f2];
}
function sphere(x, y, w, h) {
  const lon = x / w * Math.PI * 2, lat = (y / h - 0.5) * Math.PI;
  return [Math.cos(lat) * Math.cos(lon), Math.sin(lat), Math.cos(lat) * Math.sin(lon)];
}
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const clamp = v => Math.max(0, Math.min(1, v));

// ---- the ice world ----
// The big cracks run between the cells of worley(p * 5): the film's plates (client/roche/RochePlates) and its shader's close-up
// cracks work out the same cells, so changing that number or hash3 here means changing it there too.
// 2026-12-22: twice as wide and high, and the fine net at least a pixel and a half wide (it was a third of one: broken specks)
const W = 1024, H = 512;
const surface = [], glow = [], relief = [];
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  const [sx, sy, sz] = sphere(x + 0.5, y + 0.5, W, H);
  const n1 = fbm(sx * 3 + 11, sy * 3, sz * 3, 5);
  const n2 = fbm(sx * 5 - 7, sy * 5 + 3, sz * 5, 4);
  const n3 = fbm(sx * 21, sy * 21 + 4, sz * 21, 4);
  const [a1, b1] = worley(sx * 5 + 2, sy * 5, sz * 5);
  const [a2, b2] = worley(sx * 13 - 4, sy * 13, sz * 13);
  const big = b1 - a1, fine = b2 - a2;
  let c = [0.88, 0.93, 0.98].map(v => v * (0.88 + 0.2 * n1) * (0.86 + 0.28 * n3));
  // old grey-blue stains of dust in the ice
  c = mix(c, [0.58, 0.67, 0.77], clamp((n2 - 0.52) * 4) * 0.8);
  // ridges along the big cracks, then the cracks themselves, dark
  c = mix(c, [1.0, 1.0, 1.0], clamp(1 - big / 0.16) * 0.25);
  c = mix(c, [0.2, 0.27, 0.36], clamp(1 - big / 0.055));
  c = mix(c, [0.42, 0.5, 0.6], clamp(1 - fine / 0.12) * 0.5);
  surface.push([c[0] * 255, c[1] * 255, c[2] * 255, 255]);
  const g = Math.max(clamp(1 - big / 0.07), clamp(1 - fine / 0.12) * 0.28);
  glow.push([255 * g, 255 * g, 255 * g, 255]);
  const up = clamp(0.35 + 0.3 * clamp(1 - big / 0.2) - 0.6 * clamp(1 - big / 0.06) + 0.45 * (n3 - 0.5) + 0.25 * (n1 - 0.5)
    - 0.15 * clamp(1 - fine / 0.12));
  relief.push([255 * up, 255 * up, 255 * up, 255]);
}
png(path.join(OURS, 'roche', 'ice.png'), W, H, (x, y) => surface[y * W + x]);
png(path.join(OURS, 'roche', 'cracks.png'), W, H, (x, y) => glow[y * W + x]);
png(path.join(OURS, 'roche', 'relief.png'), W, H, (x, y) => relief[y * W + x]);

// ---- one piece: a soft point with a bright core ----
png(path.join(OURS, 'roche', 'piece.png'), 32, 32, (x, y) => {
  const d = Math.hypot(x + 0.5 - 16, y + 0.5 - 16) / 16;
  const a = clamp(Math.pow(clamp(1 - d), 2.2) + clamp(1 - d / 0.25) * 0.6);
  return [255, 255, 255, 255 * clamp(a)];
});

// ---- the Ring Shard block (16x16) ----
let seed = 303;
function rand() {
  seed = (seed + 0x6D2B79F5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}
const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255];
png(path.join(OURS, 'block', 'ring_shard.png'), 16, 16, (x, y) => {
  const r = Math.hypot(x - 7.5, y - 7.5) + (rand() - 0.5) * 1.4;
  if (r < 2.6) return hex(rand() < 0.3 ? 0x2E3A48 : 0x1E2733);                 // the dark stone heart
  if (r < 3.6) return hex(rand() < 0.5 ? 0x7FD8FF : 0x5BB8F0);                 // its faint light
  const edge = x === 0 || y === 0 || x === 15 || y === 15;
  const crack = (x + y) % 7 === 0 && rand() < 0.5;
  if (crack) return hex(0x8DB3D6);
  if (edge) return hex(rand() < 0.5 ? 0x9CC7EA : 0xA9D2F0);
  const n = rand();
  return hex(n < 0.12 ? 0xFFFFFF : n < 0.5 ? 0xDDEFFB : n < 0.85 ? 0xC8E4F7 : 0xB4D7F2);
});

// ---- the skill icon (64x32, pixel art, the SA style) ----
const IW = 64, IH = 32;
const icon = Array.from({ length: IW * IH }, (_, i) => {
  const x = i % IW, y = Math.floor(i / IW);
  // a dithered dark-blue night sky, darker at the top
  const k = y / IH + (((x + y * 2) % 4) / 4 - 0.4) * 0.12;
  return mix([0x08, 0x10, 0x2C], [0x1A, 0x2A, 0x5E], clamp(k)).concat(255);
});
const put = (x, y, h) => { x = Math.round(x); y = Math.round(y); if (x >= 0 && y >= 0 && x < IW && y < IH) icon[y * IW + x] = hex(h); };
for (let i = 0; i < 14; i++) put(rand() * IW, rand() * IH, rand() < 0.3 ? 0xFFF4C8 : 0xDDE8FF);
// the stream of pieces arcing away to the left and down (the ring forming)
for (let i = 0; i < 60; i++) {
  const t = i / 60;
  const x = 38 - t * 40, y = 13 + t * t * 15 + Math.sin(t * 9) * 0.6;
  const big = t < 0.25 && i % 3 === 0;
  put(x, y, t < 0.35 ? 0xFFFFFF : t < 0.7 ? 0xCFE8FF : 0x8DB8E6);
  if (big) { put(x + 1, y, 0xE4F2FF); put(x, y + 1, 0xA9D2F0); }
  if (i % 4 === 0) put(x + (rand() - 0.5) * 3, y + (rand() - 0.5) * 3, 0x9CC7EA);
}
// the ice world, lit from the upper left, cracked, its near side breaking up
const CX = 47, CY = 14, R = 11;
for (let y = 0; y < IH; y++) for (let x = 0; x < IW; x++) {
  const dx = x - CX, dy = y - CY, d = Math.hypot(dx, dy);
  if (d > R) continue;
  if (dx < -5 && rand() < 0.35) continue; // coming apart on its near side
  const lit = clamp(0.55 - (dx + dy) / (2.2 * R));
  let c = lit > 0.7 ? 0xFFFFFF : lit > 0.45 ? 0xDDEFFB : lit > 0.25 ? 0xA9D2F0 : lit > 0.1 ? 0x6E95BD : 0x3B557A;
  if (d > R - 1) c = lit > 0.3 ? 0xC8E4F7 : 0x2E4466;
  put(x, y, c);
}
for (const [x0, y0, x1, y1] of [[41, 8, 49, 17], [49, 17, 52, 24], [45, 20, 55, 12], [38, 14, 44, 12]]) {
  for (let s = 0; s <= 1; s += 0.08) put(x0 + (x1 - x0) * s, y0 + (y1 - y0) * s, 0x2E4466);
}
for (const [x, y] of [[42, 9], [40, 12], [44, 7]]) put(x, y, 0x7FD8FF); // a crack lighting up
png(path.join(RES, 'shooting_star_demo', 'textures', 'gui', 'sprites', 'skill', 'stellar_remote', 'roche.png'), IW, IH,
  (x, y) => icon[y * IW + x]);
