// SA-03A Roche's ring and flash in the land's sky (2.0.1), all made by code, our own art:
//   textures/roche/ring.png   512x128  the ring's band: round it from left to right (it repeats, no seam), across it from top to
//                                      bottom (the inner edge at the top). Pale ice in bands with one dark gap, as Saturn's; the
//                                      alpha is how much of the sky a spot covers.
//   textures/roche/flash.png  256x256  the break-up's flash, the star it is at first, and (its middle slice) the jets: one soft
//                                      light. Was piece.png, 32 pixels stretched past 60 degrees of sky: visible squares.
// Both are filtered smoothly (their .png.mcmeta, written here too).
// Run: node art/make_roche_ring.js   (Node 22+, no npm packages)
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');

const OUT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'shooting_star_addition', 'textures', 'roche');

function png(name, w, h, pixel) { // pixel(x, y) -> [r, g, b, a] (0-255)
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
  fs.writeFileSync(path.join(OUT, name), Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]));
  fs.writeFileSync(path.join(OUT, name + '.mcmeta'), '{\n  "texture": {\n    "blur": true\n  }\n}\n');
  console.log('wrote', name);
}

function hash(x, y) {
  let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
const clamp = v => Math.max(0, Math.min(1, v));
const smooth = v => { const k = clamp(v); return k * k * (3 - 2 * k); };
// smooth noise that repeats every `period` cells along x
function noise(x, y, period, salt) {
  const xi = Math.floor(x), yi = Math.floor(y), u = smooth(x - xi), v = smooth(y - yi);
  const at = (i, j) => hash(((i % period) + period) % period + salt * 1000, j);
  const a = at(xi, yi) + (at(xi + 1, yi) - at(xi, yi)) * u, b = at(xi, yi + 1) + (at(xi + 1, yi + 1) - at(xi, yi + 1)) * u;
  return a + (b - a) * v;
}

// ---- the band: how dense it is from its inner edge (0) to its outer one (1). KEEP IN STEP with RocheRingBand.PROFILE, which
// the Sun's light through it follows. ----
const PROFILE = [[0, 0], [0.05, 0.22], [0.12, 0.34], [0.22, 0.42], [0.26, 0.8], [0.36, 1], [0.43, 0.8], [0.5, 1], [0.58, 0.94],
  [0.63, 0.86], [0.65, 0.07], [0.69, 0.05], [0.71, 0.7], [0.8, 0.76], [0.855, 0.62], [0.87, 0.2], [0.885, 0.58], [0.95, 0.4], [1, 0]];
function density(v) {
  for (let i = 1; i < PROFILE.length; i++) if (v <= PROFILE[i][0]) {
    const [v0, d0] = PROFILE[i - 1], [v1, d1] = PROFILE[i];
    return d0 + (d1 - d0) * (v - v0) / (v1 - v0);
  }
  return 0;
}
const W = 512, H = 128;
png('ring.png', W, H, (x, y) => {
  const v = (y + 0.5) / H, u = x / W;
  // thin ringlets all round it, and longer and shorter clumps along them (each ringlet its own), so it is not a flat stripe
  const ringlet = 0.86 + 0.28 * (hash(y, 7) - 0.5) + 0.2 * (noise(y / 5, 3, 1000, 2) - 0.5);
  const clump = 0.9 + 0.22 * (noise(u * 16, y / 3, 16, 3) - 0.5) + 0.16 * (noise(u * 64, y / 2, 64, 4) - 0.5);
  const a = clamp(density(v) * ringlet * clump * 1.08);
  // blue-white ice, some ringlets greyer with rock
  const rock = clamp(noise(y / 9, 11, 1000, 5) * 1.6 - 0.7);
  const light = 0.93 + 0.12 * (noise(u * 32, y / 4, 32, 6) - 0.5);
  const c = [0.88, 0.95, 1.0].map((k, i) => k + ([0.8, 0.79, 0.8][i] - k) * rock * 0.8);
  // (the sky's own rows at both edges: nothing at all, or the texture's wrap would draw a line there)
  return [255 * clamp(c[0] * light), 255 * clamp(c[1] * light), 255 * clamp(c[2] * light), y === 0 || y === H - 1 ? 0 : 255 * a];
});

// ---- the flash: a hot middle, a wide soft glow, nothing at its edge; the last bit shaken so no steps show in a dark sky ----
png('flash.png', 256, 256, (x, y) => {
  const d = Math.hypot(x + 0.5 - 128, y + 0.5 - 128) / 128;
  const a = clamp(Math.pow(clamp(1 - d), 2.3) + 0.6 * Math.exp(-Math.pow(d / 0.15, 2)));
  return [255, 255, 255, d >= 1 ? 0 : 255 * a + (a < 0.999 ? hash(x, y) - 0.5 : 0)];
});
