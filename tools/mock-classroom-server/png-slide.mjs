import zlib from 'node:zlib';

/**
 * Zero-dependency pure-Node 16:9 PNG lecture slide renderer so Android Coil 3
 * renders genuine HTTP PNG slides natively without external image libraries.
 */

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    }
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function pngChunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length, 0);
  const typeBuf = Buffer.from(type, 'ascii');
  const crcBuf = Buffer.alloc(4);
  crcBuf.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([len, typeBuf, data, crcBuf]);
}

// Compact 5x7 uppercase bitmap font for clean ASCII labels on generated slide PNGs
const FONT_5X7 = {
  '0': ['01110', '10001', '10011', '10101', '11001', '10001', '01110'],
  '1': ['00100', '01100', '00100', '00100', '00100', '00100', '01110'],
  '2': ['01110', '10001', '00001', '00010', '00100', '01000', '11111'],
  '3': ['11110', '00001', '00001', '01110', '00001', '00001', '11110'],
  '4': ['00010', '00110', '01010', '10010', '11111', '00010', '00010'],
  '5': ['11111', '10000', '11110', '00001', '00001', '10001', '01110'],
  '6': ['00110', '01000', '10000', '11110', '10001', '10001', '01110'],
  '7': ['11111', '00001', '00010', '00100', '01000', '01000', '01000'],
  '8': ['01110', '10001', '10001', '01110', '10001', '10001', '01110'],
  '9': ['01110', '10001', '10001', '01111', '00001', '00010', '01100'],
  'A': ['01110', '10001', '10001', '11111', '10001', '10001', '10001'],
  'B': ['11110', '10001', '10001', '11110', '10001', '10001', '11110'],
  'C': ['01110', '10001', '10000', '10000', '10000', '10001', '01110'],
  'D': ['11100', '10010', '10001', '10001', '10001', '10010', '11100'],
  'E': ['11111', '10000', '10000', '11110', '10000', '10000', '11111'],
  'F': ['11111', '10000', '10000', '11110', '10000', '10000', '10000'],
  'G': ['01110', '10001', '10000', '10111', '10001', '10001', '01111'],
  'H': ['10001', '10001', '10001', '11111', '10001', '10001', '10001'],
  'I': ['01110', '00100', '00100', '00100', '00100', '00100', '01110'],
  'J': ['00111', '00010', '00010', '00010', '10010', '10010', '01100'],
  'K': ['10001', '10010', '10100', '11000', '10100', '10010', '10001'],
  'L': ['10000', '10000', '10000', '10000', '10000', '10000', '11111'],
  'M': ['10001', '11011', '10101', '10101', '10001', '10001', '10001'],
  'N': ['10001', '11001', '10101', '10011', '10001', '10001', '10001'],
  'O': ['01110', '10001', '10001', '10001', '10001', '10001', '01110'],
  'P': ['11110', '10001', '10001', '11110', '10000', '10000', '10000'],
  'Q': ['01110', '10001', '10001', '10001', '10101', '10010', '01101'],
  'R': ['11110', '10001', '10001', '11110', '10100', '10010', '10001'],
  'S': ['01111', '10000', '10000', '01110', '00001', '00001', '11110'],
  'T': ['11111', '00100', '00100', '00100', '00100', '00100', '00100'],
  'U': ['10001', '10001', '10001', '10001', '10001', '10001', '01110'],
  'V': ['10001', '10001', '10001', '10001', '10001', '01010', '00100'],
  'W': ['10001', '10001', '10001', '10101', '10101', '11011', '10001'],
  'X': ['10001', '10001', '01010', '00100', '01010', '10001', '10001'],
  'Y': ['10001', '10001', '01010', '00100', '00100', '00100', '00100'],
  'Z': ['11111', '00001', '00010', '00100', '01000', '10000', '11111'],
  ':': ['00000', '00100', '00100', '00000', '00100', '00100', '00000'],
  '/': ['00001', '00010', '00010', '00100', '01000', '01000', '10000'],
  '-': ['00000', '00000', '00000', '11111', '00000', '00000', '00000'],
  '.': ['00000', '00000', '00000', '00000', '00000', '01100', '01100'],
  ' ': ['00000', '00000', '00000', '00000', '00000', '00000', '00000'],
};

const pngCache = new Map();

export function renderSlidePng({
  pageIndex,
  totalPages,
  headline,
  subline,
  accentRgb = [37, 85, 212],
  hasProblem = false,
}) {
  const key = `${pageIndex}|${totalPages}|${headline}|${subline}|${accentRgb.join(',')}|${hasProblem}`;
  if (pngCache.has(key)) return pngCache.get(key);

  const width = 960;
  const height = 540;
  const stride = width * 3;
  const raw = Buffer.alloc((stride + 1) * height);

  const [ar, ag, ab] = accentRgb;
  const bgR = 16;
  const bgG = 22;
  const bgB = 36;

  function setPixel(x, y, r, g, b) {
    if (x < 0 || x >= width || y < 0 || y >= height) return;
    const off = y * (stride + 1) + 1 + x * 3;
    raw[off] = r;
    raw[off + 1] = g;
    raw[off + 2] = b;
  }

  function fillRect(x0, y0, w, h, r, g, b) {
    const x1 = Math.min(width, Math.max(0, x0 + w));
    const y1 = Math.min(height, Math.max(0, y0 + h));
    for (let y = Math.max(0, y0); y < y1; y++) {
      let off = y * (stride + 1) + 1 + Math.max(0, x0) * 3;
      for (let x = Math.max(0, x0); x < x1; x++) {
        raw[off++] = r;
        raw[off++] = g;
        raw[off++] = b;
      }
    }
  }

  function drawText(text, startX, startY, scale, r, g, b) {
    const upper = String(text).toUpperCase();
    let cx = startX;
    for (const ch of upper) {
      const glyph = FONT_5X7[ch] || FONT_5X7[' '];
      for (let row = 0; row < 7; row++) {
        for (let col = 0; col < 5; col++) {
          if (glyph[row][col] === '1') {
            fillRect(cx + col * scale, startY + row * scale, scale, scale, r, g, b);
          }
        }
      }
      cx += 6 * scale;
    }
  }

  // Base background + subtle vertical gradient
  for (let y = 0; y < height; y++) {
    raw[y * (stride + 1)] = 0; // filter type None
    const t = y / height;
    const r = Math.round(bgR + (ar - bgR) * 0.14 * (1 - t));
    const g = Math.round(bgG + (ag - bgG) * 0.14 * (1 - t));
    const b = Math.round(bgB + (ab - bgB) * 0.16 * (1 - t));
    let off = y * (stride + 1) + 1;
    for (let x = 0; x < width; x++) {
      raw[off++] = r;
      raw[off++] = g;
      raw[off++] = b;
    }
  }

  // Subtle academic grid lines
  for (let x = 60; x < width; x += 60) {
    fillRect(x, 82, 1, height - 110, 34, 44, 68);
  }
  for (let y = 120; y < height - 30; y += 60) {
    fillRect(40, y, width - 80, 1, 34, 44, 68);
  }

  // Top header bar
  fillRect(0, 0, width, 74, Math.round(ar * 0.45), Math.round(ag * 0.45), Math.round(ab * 0.45));
  fillRect(0, 74, width, 4, ar, ag, ab);

  // Content card
  fillRect(54, 118, width - 108, 356, 24, 33, 52);
  fillRect(54, 118, 10, 356, ar, ag, ab);

  // Decorative diagram bars on right
  const barHeights = [95, 165, 225, 145];
  barHeights.forEach((bh, idx) => {
    const bx = 620 + idx * 58;
    const by = 430 - bh;
    const br = idx === 2 ? ar : Math.round(ar * 0.45 + 30);
    const bg = idx === 2 ? ag : Math.round(ag * 0.45 + 35);
    const bb = idx === 2 ? ab : Math.round(ab * 0.45 + 55);
    fillRect(bx, by, 38, bh, br, bg, bb);
  });

  // Top text & main slide headline
  drawText(`RAINCLASS PRO SIMULATOR   SLIDE ${String(pageIndex).padStart(2, '0')}/${String(totalPages).padStart(2, '0')}`, 36, 26, 3, 240, 246, 255);
  drawText(headline, 92, 174, 6, 248, 251, 255);
  drawText(subline, 92, 244, 3, 178, 198, 232);

  if (hasProblem) {
    fillRect(92, 326, 340, 58, 217, 119, 6);
    drawText('LIVE QUIZ ACTIVE', 112, 345, 3, 255, 255, 255);
  } else {
    fillRect(92, 326, 360, 52, Math.round(ar * 0.7), Math.round(ag * 0.7), Math.round(ab * 0.7));
    drawText('SYNCED VIA WEBSOCKET', 112, 342, 2, 240, 248, 255);
  }

  // Bottom footer progress bar
  const progW = Math.round(((width - 108) * pageIndex) / Math.max(1, totalPages));
  fillRect(54, 496, width - 108, 10, 42, 54, 80);
  fillRect(54, 496, progW, 10, ar, ag, ab);

  // Encode PNG
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = 2; // RGB color type
  ihdr[10] = 0;
  ihdr[11] = 0;
  ihdr[12] = 0;

  const compressed = zlib.deflateSync(raw, { level: 6 });
  const png = Buffer.concat([
    sig,
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', compressed),
    pngChunk('IEND', Buffer.alloc(0)),
  ]);
  pngCache.set(key, png);
  return png;
}
