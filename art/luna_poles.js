// 2.0.0 (Adam, 2026-11-28: Luna "looks kinda ugly", a starburst where the texture pinches at its pole): Luna's sphere
// maps an equirectangular texture, so near its poles a whole row of pixels is squeezed into a tiny ring and its detail
// fans out into a starburst. This blurs each row of surface.png and seams.png along its length by how much that row is
// squeezed (1 / cos(latitude) - 1, a few pixels at 60 degrees, the whole row at the pole), so the poles go smooth and
// the rest stays as it was. Run after art/make_textures.py (which makes both): node art/luna_poles.js
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');

const DIR = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'shooting_star_addition', 'textures', 'luna');

function readPng(file) {
  const buf = fs.readFileSync(file);
  let pos = 8, w = 0, h = 0, type = 0;
  const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos), kind = buf.toString('ascii', pos + 4, pos + 8);
    const data = buf.subarray(pos + 8, pos + 8 + len);
    if (kind === 'IHDR') {
      w = data.readUInt32BE(0); h = data.readUInt32BE(4);
      if (data[8] !== 8 || data[12] !== 0) throw new Error(file + ': only 8-bit, non-interlaced');
      type = data[9];
    } else if (kind === 'IDAT') idat.push(data);
    pos += 12 + len;
  }
  const ch = type === 6 ? 4 : type === 2 ? 3 : 0;
  if (!ch) throw new Error(file + ': only RGB or RGBA');
  const raw = zlib.inflateSync(Buffer.concat(idat)), stride = w * ch, out = new Uint8Array(h * stride);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)], line = raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1));
    for (let i = 0; i < stride; i++) {
      const a = i >= ch ? out[y * stride + i - ch] : 0, b = y > 0 ? out[(y - 1) * stride + i] : 0;
      const c = i >= ch && y > 0 ? out[(y - 1) * stride + i - ch] : 0;
      let p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
      const paeth = pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
      const pred = [0, a, b, (a + b) >> 1, paeth][f];
      out[y * stride + i] = (line[i] + pred) & 255;
    }
  }
  return {w, h, ch, type, px: out};
}

function writePng(file, img) {
  const {w, h, ch, type, px} = img, stride = w * ch, raw = Buffer.alloc(h * (stride + 1));
  for (let y = 0; y < h; y++) { raw[y * (stride + 1)] = 0; Buffer.from(px.subarray(y * stride, (y + 1) * stride)).copy(raw, y * (stride + 1) + 1); }
  const crcTable = []; for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; crcTable[n] = c >>> 0; }
  const crc = b => { let c = 0xFFFFFFFF; for (const x of b) c = crcTable[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };
  const chunk = (kind, data) => { const l = Buffer.alloc(4); l.writeUInt32BE(data.length); const kd = Buffer.concat([Buffer.from(kind), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(kd)); return Buffer.concat([l, kd, c]); };
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = type;
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, {level: 9})), chunk('IEND', Buffer.alloc(0))]));
}

function smoothPoles(file) {
  const img = readPng(file), {w, h, ch, px} = img, stride = w * ch, out = new Uint8Array(px);
  for (let y = 0; y < h; y++) {
    const lat = Math.abs((0.5 - (y + 0.5) / h) * Math.PI);
    const r = Math.min(w / 2, Math.round((1 / Math.max(1e-3, Math.cos(lat)) - 1) * 3.5));
    if (r < 1) continue;
    for (let x = 0; x < w; x++) {
      for (let c = 0; c < ch; c++) {
        let sum = 0;
        for (let k = -r; k <= r; k++) sum += px[y * stride + ((x + k + w) % w) * ch + c];
        out[y * stride + x * ch + c] = Math.round(sum / (2 * r + 1));
      }
    }
  }
  img.px = out;
  writePng(file, img);
  console.log('smoothed the poles of', path.basename(file));
}

for (const name of ['surface.png', 'seams.png']) smoothPoles(path.join(DIR, name));
