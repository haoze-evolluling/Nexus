// Generates the Nexus seal icon set without external image tooling.
// Ink disc, paper ring and a cinnabar seal mark, rendered at each size.
import { deflateSync } from 'node:zlib';
import { writeFileSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const out = join(here, '..', 'src-tauri', 'icons');
mkdirSync(out, { recursive: true });

const INK = [26, 29, 27];
const PAPER = [243, 240, 231];
const SEAL = [158, 58, 44];

function draw(size) {
  const px = new Uint8Array(size * size * 4);
  const c = size / 2;
  const radius = size * 0.46;
  const ring = size * 0.055;
  const seal = size * 0.215;
  const sealHalf = seal / 2;
  const stroke = Math.max(1, size * 0.012);

  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const dx = x + 0.5 - c;
      const dy = y + 0.5 - c;
      const d = Math.hypot(dx, dy);
      let color = null;
      if (d <= radius && d >= radius - ring) {
        color = INK;
      } else if (d < radius - ring) {
        color = PAPER;
      }
      // Cinnabar seal square with a carved "N" of paper.
      if (Math.abs(dx) <= sealHalf && Math.abs(dy) <= sealHalf) {
        color = SEAL;
        const inside = Math.abs(dx) <= sealHalf - stroke && Math.abs(dy) <= sealHalf - stroke;
        if (inside) {
          const ax = dx + sealHalf - stroke * 2.2;
          const ay = dy + sealHalf - stroke * 2.2;
          const w = seal - stroke * 4.4;
          const legW = Math.max(stroke * 1.5, w * 0.16);
          const onLeft = ax >= 0 && ax <= legW && ay >= 0 && ay <= w;
          const onRight = ax >= w - legW && ax <= w && ay >= 0 && ay <= w;
          const onDiag = Math.abs(ax - (w - ay)) <= legW * 0.72 && ay >= 0 && ay <= w && ax >= 0 && ax <= w;
          if (onLeft || onRight || onDiag) color = PAPER;
        }
      }
      const i = (y * size + x) * 4;
      if (!color) {
        px[i + 3] = 0;
        continue;
      }
      // Slight ink wash texture: deterministic grain.
      const grain = ((x * 13 + y * 7 + size) % 11) / 11;
      const shade = color === INK ? 0.92 + grain * 0.08 : 1;
      px[i] = Math.round(color[0] * shade);
      px[i + 1] = Math.round(color[1] * shade);
      px[i + 2] = Math.round(color[2] * shade);
      px[i + 3] = 255;
    }
  }
  return px;
}

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(body));
  return Buffer.concat([len, body, crc]);
}

function png(size) {
  const rgba = draw(size);
  const raw = Buffer.alloc(size * (size * 4 + 1));
  for (let y = 0; y < size; y++) {
    raw[y * (size * 4 + 1)] = 0;
    Buffer.from(rgba.buffer, y * size * 4, size * 4).copy(raw, y * (size * 4 + 1) + 1);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0);
  ihdr.writeUInt32BE(size, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', ihdr),
    chunk('IDAT', deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

for (const [name, size] of [
  ['32x32.png', 32],
  ['128x128.png', 128],
  ['128x128@2x.png', 256],
  ['icon.png', 512],
]) {
  writeFileSync(join(out, name), png(size));
}

const icoPng = png(256);
const header = Buffer.alloc(6);
header.writeUInt16LE(0, 0);
header.writeUInt16LE(1, 2);
header.writeUInt16LE(1, 4);
const entry = Buffer.alloc(16);
entry[0] = 0;
entry[1] = 0;
entry[2] = 0;
entry[3] = 0;
entry.writeUInt16LE(1, 4);
entry.writeUInt16LE(32, 6);
entry.writeUInt32LE(icoPng.length, 8);
entry.writeUInt32LE(22, 12);
writeFileSync(join(out, 'icon.ico'), Buffer.concat([header, entry, icoPng]));
console.log('icons written to', out);
