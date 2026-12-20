// JuMBO's wind (2026-12-03, the rework; Adam: "the particles feel vanilla"): our own soft dust puffs for the wind, the
// tornadoes, steam and spray, and a plain white texture for JuMBO's frozen day/night line in the sky. Run with node.
//   textures/particle/jumbo_dust_0..3.png  32x32  soft, ragged, white (tinted in game)
//   textures/jumbo/white.png               4x4    plain white
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const RES = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'shooting_star_addition');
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
function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function vnoise(x, y, s) {
  const xi = Math.floor(x), yi = Math.floor(y), xf = x - xi, yf = y - yi, u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf);
  const a = hash(xi, yi, s), b = hash(xi + 1, yi, s), c = hash(xi, yi + 1, s), d = hash(xi + 1, yi + 1, s);
  return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
}
const fbm = (x, y, s) => vnoise(x, y, s) * 0.5 + vnoise(x * 2, y * 2, s + 1) * 0.3 + vnoise(x * 4, y * 4, s + 2) * 0.2;
fs.mkdirSync(path.join(RES, 'textures', 'particle'), { recursive: true });
for (let k = 0; k < 4; k++) {
  png(path.join(RES, 'textures', 'particle', `jumbo_dust_${k}.png`), 32, 32, (x, y) => {
    const dx = (x + 0.5) / 16 - 1, dy = (y + 0.5) / 16 - 1, d = Math.hypot(dx, dy);
    // (test 48: a hard round edge read as separate blobs) a soft fall-off, frayed by noise, so puffs melt into a haze
    const n = fbm(x / 7 + k * 3.1, y / 7 + k * 1.7, 9 + k);
    const a = Math.exp(-d * d * 3.0) * (0.25 + 0.75 * n) * (0.5 + 0.5 * fbm(x / 3, y / 3, 30 + k)) * (1 - Math.min(1, Math.max(0, (d - 0.8) / 0.2)));
    const tone = 215 + Math.round(40 * fbm(x / 5, y / 5, 50 + k));
    return [tone, tone, tone, Math.round(255 * Math.min(1, a * 1.25))];
  });
}
png(path.join(RES, 'textures', 'jumbo', 'white.png'), 4, 4, () => [255, 255, 255, 255]);
fs.mkdirSync(path.join(RES, 'particles'), { recursive: true });
fs.writeFileSync(path.join(RES, 'particles', 'jumbo_dust.json'), JSON.stringify({ textures: [0, 1, 2, 3].map(k => `shooting_star_addition:jumbo_dust_${k}`) }, null, 2) + '\n');
console.log('ok');
