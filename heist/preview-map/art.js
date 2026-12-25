// ブロックのテクスチャ（16×16 のドット絵）。全部この場で描く。バニラの絵は使っていない。
(function (root) {
'use strict';
const P = { // 暗い → 明るい
  lime: ['#5b4a3c', '#86705a', '#ab9270', '#c9b18a', '#e2cfa6', '#f4e8c8'],
  rock: ['#172229', '#25343b', '#34474d', '#465b5e', '#5d7371', '#7c908a'],
  deep: ['#11191f', '#1b272f', '#273740', '#354850', '#465b62', '#5b7276'],
  moss: ['#1a2f27', '#284434', '#3b5f41', '#567d4e', '#7a9c5f', '#a5bd7c'],
  dirt: ['#2a1f1b', '#413029', '#5a4537', '#745b47', '#8d735a', '#a78d70'],
  pave: ['#4b453f', '#6b6259', '#8a7f70', '#a59985', '#bdb29b', '#d6ccb4'],
  gold: ['#5a3010', '#93591a', '#cf8f26', '#f2be45', '#ffe27d', '#fff8d2'],
  tileA: ['#3d1618', '#682424', '#943a2f', '#b9553f', '#d67a56', '#eda678'],
  tileB: ['#0d2a35', '#174653', '#256672', '#3b878d', '#62a9a6', '#94cbbf'],
  wood: ['#2a1a14', '#432b1f', '#62412c', '#80593b', '#9d744d', '#bb9365'],
  red: ['#4b0f1c', '#7a1a28', '#a92a33', '#cf4540', '#ea6d55', '#f7a47e'],
  blue: ['#111f4e', '#1c347c', '#2a50ad', '#4073d4', '#6a9bee', '#a2c5fa'],
  white: ['#6e6152', '#978a76', '#bcae95', '#d9cdb3', '#efe6d0', '#fffaec'],
  iron: ['#20262b', '#363f45', '#525d62', '#737f82', '#99a4a4', '#c6cfcb'],
  crypt: ['#13141d', '#20222f', '#303345', '#43485d', '#5b6078', '#7b8197'],
  capA: ['#6c1f16', '#a5371c', '#dc5f27', '#f88f3a', '#ffbd63', '#ffe6a6'],
  capB: ['#0a3f4d', '#0f6a76', '#1a9a9d', '#3bc6bb', '#7fe6d2', '#cffaec'],
  bone: ['#6f6450', '#978a6e', '#bfb292', '#d9cfae', '#ebe3c8', '#faf5e2'],
  copper: ['#1d3f38', '#2d5f52', '#437f6c', '#649d83', '#c98a5c', '#eab07c'],
  ame: ['#2b1650', '#4a2a86', '#6d43b8', '#9468dc', '#bd97f2', '#ecdcff'],
  quartz: ['#8b8290', '#b3abb5', '#cfc9d0', '#e2dde1', '#f0edef', '#ffffff'],
  dark: ['#150d0a', '#251712', '#38241b', '#4b3225', '#614331', '#7b5840'],
  water: ['#0b3a45', '#115261', '#1b6e7c', '#2f9298', '#66bdb5', '#c4efe0'],
};
const rgb = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
let seed = 1;
const rnd = () => { seed = Math.imul(seed ^ (seed >>> 15), 2246822519) + 0x9e3779b9 | 0; let t = seed ^ (seed >>> 13); t = Math.imul(t, 3266489917); return ((t ^ (t >>> 16)) >>> 0) / 4294967296; };
/** 1枚ぶんの小さなキャンバス。色は [ランプ名, 段] で置く。 */
function tex(draw) {
  const d = new Uint8Array(1024);
  const t = {
    d, p(x, y, r, i, a = 255) { x = (x % 16 + 16) % 16; y = (y % 16 + 16) % 16; const c = rgb(P[r][Math.max(0, Math.min(5, Math.round(i)))]), k = (y * 16 + x) * 4; d[k] = c[0]; d[k + 1] = c[1]; d[k + 2] = c[2]; d[k + 3] = a; },
    r(x, y, w, h, r, i, a) { for (let b = 0; b < h; b++) for (let c = 0; c < w; c++) t.p(x + c, y + b, r, i, a); },
    /** 斑のある下地。濃さは細かい点と大きめの塊を混ぜる。 */
    base(r, mid, amt = 1) { const blot = Array.from({ length: 7 }, () => [rnd() * 16, rnd() * 16, 1.6 + rnd() * 2.4, rnd() < .5 ? -1 : 1]);
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { let v = 0; for (const [a, b, s, g] of blot) { const dx = Math.min(Math.abs(x - a), 16 - Math.abs(x - a)), dy = Math.min(Math.abs(y - b), 16 - Math.abs(y - b)); if (Math.hypot(dx, dy) < s) v += g * .6; } const n = rnd(); t.p(x, y, r, mid + (v + (n < .14 ? -1 : n > .88 ? 1 : 0)) * amt); } },
    /** 面取りした石ひとつ。左上が明るく右下が暗い。 */
    stone(x, y, w, h, r, m) { for (let b = 0; b < h; b++) for (let a = 0; a < w; a++) { const n = rnd(); let v = m + (n < .12 ? -1 : n > .92 ? 1 : 0); if (b === 0) v = m + 1; else if (a === 0) v = m + .6; if (b === h - 1) v = m - 1; else if (a === w - 1) v = m - .7; t.p(x + a, y + b, r, v); } },
  };
  draw(t); return d;
}
const bricks = (t, r, m, seam = 0) => { t.r(0, 0, 16, 16, r, seam); t.stone(0, 0, 9, 4, r, m); t.stone(10, 0, 5, 4, r, m - .4); t.stone(-4, 5, 7, 5, r, m); t.stone(4, 5, 7, 5, r, m + .5); t.stone(0, 11, 6, 4, r, m - .3); t.stone(7, 11, 8, 4, r, m); };
const creep = (t, n) => { for (let i = 0; i < n; i++) { let x = Math.floor(rnd() * 16), y = Math.floor(rnd() * 16); for (let k = 0; k < 7; k++) { t.p(x, y, 'moss', 2 + rnd() * 2.4); x += Math.floor(rnd() * 3) - 1; y += Math.floor(rnd() * 3) - 1; } } };
const crack = (t, r) => { let x = 4, y = 0; while (y < 15) { t.p(x, y, r, 0); if (rnd() < .5) t.p(x + 1, y, r, 5); y++; if (rnd() < .6) x += rnd() < .7 ? 1 : -1; if (y === 7) { t.p(x + 2, y, r, 0); t.p(x + 3, y - 1, r, 0); t.p(x + 4, y - 1, r, 0); } } };
const cloth = (t, r) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) t.p(x, y, r, 2.6 + ((x + y) % 2 ? .5 : -.2) + (x % 5 === 0 ? -.8 : 0) + (rnd() < .08 ? 1 : 0)); };
const roof = (t, r) => { t.r(0, 0, 16, 16, r, 0); for (let j = 0; j < 4; j++) for (let i = -1; i < 4; i++) { const x = i * 5 + (j % 2 ? 2 : 0) + (i > 2 ? 1 : 0), y = j * 4, m = 2 + rnd() * 1.4; for (let b = 0; b < 4; b++) for (let a = 0; a < 5; a++) if (!(b === 3 && (a === 0 || a === 4))) t.p(x + a, y + b, r, b === 0 ? 0 : a === 0 ? m - 1 : a === 1 ? m + 1 : b === 3 ? m + .8 : m); } };
const cap = (t, r) => { t.base(r, 2); for (const [x, y, s] of [[3, 3, 2], [11, 5, 3], [5, 11, 3], [13, 13, 2]]) for (let b = -s; b <= s; b++) for (let a = -s; a <= s; a++) if (Math.hypot(a, b) < s - .3) t.p(x + a, y + b, r, Math.hypot(a, b) < s - 1.3 ? 5 : 4); };
const lamp = (t, r) => { t.r(0, 0, 16, 16, r, 4); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 11)); t.p(x, y, r, d < 1.6 ? 5 : d < 3 ? 5 : 4); } t.r(0, 7, 16, 1, 'iron', 1); t.r(0, 9, 16, 1, 'iron', 2); t.r(0, 15, 16, 1, 'iron', 1); t.r(5, 9, 1, 7, 'iron', 1); t.r(10, 9, 1, 7, 'iron', 1); t.r(0, 0, 16, 7, 'iron', 2); t.r(5, 5, 6, 6, 'iron', 2); t.r(6, 6, 4, 4, 'iron', 3); };
const glow = (t, r) => { t.stone(0, 0, 16, 16, 'crypt', 2); t.r(2, 2, 12, 12, r, 3); for (let y = 2; y < 14; y++) for (let x = 2; x < 14; x++) { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)); t.p(x, y, r, d < 2 ? 5 : d < 4 ? 4.5 : 3.6); } t.r(2, 7, 12, 1, 'gold', 1); t.r(7, 2, 1, 12, 'gold', 1); };
const banner = (t, r) => { t.r(0, 0, 16, 16, r, 2, 255); for (let y = 0; y < 16; y++) for (let x = 1; x < 15; x++) t.p(x, y, r, x === 1 || x === 14 ? 1 : 2.4 + Math.sin(x * 1.1) * .7); t.r(0, 0, 1, 16, r, 0, 0); t.r(15, 0, 1, 16, r, 0, 0); t.r(2, 0, 1, 16, 'gold', 3); t.r(13, 0, 1, 16, 'gold', 2); for (let k = 0; k < 4; k++) { t.p(7 - k, 4 + k, 'gold', 4); t.p(8 + k, 4 + k, 'gold', 3); t.p(7 - k, 11 - k, 'gold', 3); t.p(8 + k, 11 - k, 'gold', 2); } t.r(7, 7, 2, 2, 'gold', 5); };
const plant = (t, f) => { t.d.fill(0); f(t); };
const flower = (t, r) => plant(t, t => { t.r(7, 7, 1, 9, 'moss', 2); t.r(8, 10, 2, 1, 'moss', 3); t.r(5, 12, 2, 1, 'moss', 3); t.p(10, 9, 'moss', 4); t.r(6, 3, 3, 4, r, 3); t.r(5, 4, 5, 2, r, 4); t.r(7, 4, 1, 2, r, 5); t.p(4, 11, r, 4); t.p(11, 8, r, 5); });
const pad = (t, r) => { t.r(0, 0, 16, 16, 'gold', 1); t.r(1, 1, 14, 14, r, 1); t.r(2, 2, 12, 12, r, 2); for (let k = 0; k < 6; k++) { t.r(7 - k, 4 + k, 2, 2, r, 4); t.r(7 + k, 4 + k, 2, 2, r, 4); } t.r(0, 0, 16, 1, 'gold', 4); t.r(0, 0, 1, 16, 'gold', 3); };
const T = {
  rock: t => { t.base('rock', 2.3); for (let i = 0; i < 4; i++) { const x = Math.floor(rnd() * 16), y = Math.floor(rnd() * 16), w = 3 + Math.floor(rnd() * 4); t.r(x, y, w, 1, 'rock', 4); t.r(x, y + 1, w + 1, 1, 'rock', 1); } },
  deep: t => { t.base('deep', 2); for (let i = 0; i < 5; i++) { const y = i * 3 + 1, x = Math.floor(rnd() * 16); t.r(x, y, 5 + rnd() * 5 | 0, 1, 'deep', 1); t.r(x + 2, y + 1, 4, 1, 'deep', 3); } },
  moss: t => { t.base('moss', 2.4); for (let i = 0; i < 16; i++) { const x = rnd() * 16 | 0, y = rnd() * 16 | 0; t.p(x, y, 'moss', 4); t.p(x, y + 1, 'moss', 1); } },
  mossSide: t => { t.base('rock', 2.2); for (let x = 0; x < 16; x++) { const h = 3 + (rnd() * 4 | 0); for (let y = 0; y < h; y++) t.p(x, y, 'moss', y === 0 ? 4 : y === h - 1 ? 1 : 2.6); } },
  dirt: t => { t.base('dirt', 2.2); for (let i = 0; i < 5; i++) t.stone(rnd() * 16 | 0, rnd() * 16 | 0, 2, 2, 'dirt', 4); },
  gravel: t => { t.r(0, 0, 16, 16, 'rock', 1); for (let i = 0; i < 26; i++) t.stone(rnd() * 16 | 0, rnd() * 16 | 0, 2 + (rnd() * 2 | 0), 2 + (rnd() * 2 | 0), rnd() < .35 ? 'pave' : 'rock', 2 + rnd() * 2); },
  lime: t => bricks(t, 'lime', 3), limeCrack: t => { bricks(t, 'lime', 2.8); crack(t, 'lime'); }, limeMoss: t => { bricks(t, 'lime', 2.5); creep(t, 9); },
  smooth: t => { t.base('lime', 3.6, .55); t.r(0, 0, 16, 1, 'lime', 5); t.r(0, 0, 1, 16, 'lime', 4.4); t.r(0, 15, 16, 1, 'lime', 1.6); t.r(15, 0, 1, 16, 'lime', 2); },
  carved: t => { t.base('lime', 3.4, .5); t.r(0, 0, 16, 2, 'lime', 4.6); t.r(0, 2, 16, 1, 'lime', 1); t.r(0, 13, 16, 1, 'lime', 1); t.r(0, 14, 16, 2, 'lime', 2.6); for (let i = 0; i < 2; i++) { const x = i * 8; t.r(x + 1, 4, 6, 1, 'lime', 1); t.r(x + 1, 4, 1, 7, 'lime', 1); t.r(x + 6, 4, 1, 5, 'lime', 1); t.r(x + 3, 8, 4, 1, 'lime', 1); t.r(x + 3, 6, 1, 3, 'lime', 1); t.r(x + 2, 5, 4, 1, 'lime', 5); t.r(x + 1, 11, 7, 1, 'lime', 1); } },
  column: t => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) t.p(x, y, 'lime', [2.3, 3.3, 4.2, 3.6][x % 4] + (rnd() < .06 ? -.8 : 0)); },
  pave: t => { t.r(0, 0, 16, 16, 'pave', 1); t.stone(0, 0, 10, 9, 'pave', 3); t.stone(11, 0, 4, 9, 'pave', 2.6); t.stone(0, 10, 5, 5, 'pave', 2.7); t.stone(6, 10, 9, 5, 'pave', 3.3); },
  paveOld: t => { t.r(0, 0, 16, 16, 'pave', .8); t.stone(0, 0, 7, 7, 'pave', 2.6); t.stone(8, 0, 7, 4, 'pave', 3); t.stone(8, 5, 7, 6, 'pave', 2.4); t.stone(0, 8, 7, 7, 'pave', 3); t.stone(8, 12, 7, 3, 'pave', 2.7); crack(t, 'pave'); creep(t, 3); },
  mosaic: t => { t.r(0, 0, 16, 16, 'lime', 1.4); for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) { const d = Math.abs(x - 3.5) + Math.abs(y - 3.5); const r = d < 1.5 ? 'gold' : d < 2.5 ? 'tileB' : d > 6.5 ? 'tileA' : 'lime', m = r === 'lime' ? 3.2 : r === 'gold' ? 2.6 : 2; t.p(x * 2, y * 2, r, m + .8); t.p(x * 2 + 1, y * 2, r, m + .3 * rnd()); t.p(x * 2, y * 2 + 1, r, m); t.p(x * 2 + 1, y * 2 + 1, r, m - 1); } },
  trim: t => { t.stone(0, 0, 16, 16, 'crypt', 2); t.r(0, 1, 16, 1, 'gold', 4); t.r(0, 2, 16, 1, 'gold', 2); t.r(0, 14, 16, 1, 'gold', 3); t.r(0, 13, 16, 1, 'gold', 1); for (let k = 0; k < 5; k++) { t.p(7 - k, 4 + k, 'gold', 4); t.p(8 + k, 4 + k, 'gold', 3); t.p(3 + k, 8 + Math.min(k, 3), 'gold', 3); t.p(12 - k, 8 + Math.min(k, 3), 'gold', 2); } t.r(7, 7, 2, 2, 'gold', 5); },
  gold: t => { t.stone(0, 0, 16, 16, 'gold', 3); t.r(2, 2, 12, 1, 'gold', 5); t.r(2, 2, 1, 11, 'gold', 4); t.r(2, 13, 12, 1, 'gold', 1); t.r(13, 3, 1, 11, 'gold', 1); for (let k = 0; k < 5; k++) t.p(5 + k, 9 - k, 'gold', 5); },
  coins: t => { t.r(0, 0, 16, 16, 'gold', 1); for (let i = 0; i < 24; i++) { const x = rnd() * 16 | 0, y = rnd() * 16 | 0; t.r(x, y, 4, 3, 'gold', 2); t.r(x, y, 4, 1, 'gold', 4); t.p(x + 1, y + 1, 'gold', 5); t.r(x, y + 2, 4, 1, 'gold', 0); } },
  tileA: t => roof(t, 'tileA'), tileB: t => roof(t, 'tileB'),
  wood: t => { for (let j = 0; j < 4; j++) { const m = 2.4 + rnd(); for (let y = 0; y < 4; y++) for (let x = 0; x < 16; x++) t.p(x, j * 4 + y, 'wood', y === 3 ? .9 : y === 0 ? m + .7 : m + (rnd() < .2 ? -.8 : 0)); const e = (j * 7 + 3) % 16; t.r(e, j * 4, 1, 4, 'wood', .4); t.p(e + 1, j * 4 + 1, 'iron', 4); t.p(e - 2, j * 4 + 1, 'iron', 3); } },
  log: t => { for (let x = 0; x < 16; x++) { const m = [1, 2, 3, 2.4, 1.4][x % 5]; for (let y = 0; y < 16; y++) t.p(x, y, 'wood', m + (rnd() < .16 ? -1 : 0)); } },
  logTop: t => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)); t.p(x, y, 'wood', d > 7 ? 1 : (d | 0) % 2 ? 4 : 3); } },
  clothA: t => cloth(t, 'red'), clothB: t => cloth(t, 'blue'), clothW: t => { t.base('white', 3.6, .5); for (let i = 0; i < 6; i++) t.r(rnd() * 16 | 0, rnd() * 16 | 0, 4, 1, 'white', 2.6); },
  shelf: t => { t.r(0, 0, 16, 16, 'wood', 0); for (const y0 of [0, 8]) { t.r(0, y0, 16, 1, 'wood', 3.6); let x = 1; while (x < 15) { const w = 1 + (rnd() * 2 | 0), h = 4 + (rnd() * 3 | 0), r = ['red', 'blue', 'moss', 'gold', 'white', 'tileB'][rnd() * 6 | 0]; for (let a = 0; a < w; a++) for (let b = 0; b < h; b++) t.p(x + a, y0 + 7 - b, r, a === 0 ? 3 : 1.8); t.p(x, y0 + 9 - h, 'gold', 4); x += w + (rnd() < .2 ? 1 : 0); } } },
  crate: t => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) t.p(x, y, 'wood', (x % 5 === 4 ? 1 : 3.2) + (rnd() < .15 ? -.8 : 0)); t.r(0, 0, 16, 2, 'wood', 4.6); t.r(0, 2, 16, 1, 'wood', .4); t.r(0, 14, 16, 2, 'wood', 2); t.r(0, 13, 16, 1, 'wood', .4); for (let k = 0; k < 10; k++) { t.p(3 + k, 3 + k, 'wood', 5); t.p(4 + k, 3 + k, 'wood', 3); t.p(3 + k, 4 + k, 'wood', 1); } for (const [x, y] of [[1, 1], [14, 1], [1, 15], [14, 15]]) t.p(x, y, 'iron', 4); },
  iron: t => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) t.p(x, y, 'iron', [0, 2, 4, 2][x % 4] + (rnd() < .1 ? -1 : 0)); t.r(0, 6, 16, 3, 'iron', 3); t.r(0, 8, 16, 1, 'iron', 1); },
  crypt: t => bricks(t, 'crypt', 2.7), cryptTile: t => { t.r(0, 0, 16, 16, 'crypt', .4); for (const [x, y] of [[0, 0], [8, 0], [0, 8], [8, 8]]) t.stone(x, y, 7, 7, 'crypt', 2.3 + rnd()); },
  glowA: t => glow(t, 'capA'), glowB: t => glow(t, 'capB'), lampA: t => lamp(t, 'capA'), lampB: t => lamp(t, 'capB'), capA: t => cap(t, 'capA'), capB: t => cap(t, 'capB'),
  stem: t => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) t.p(x, y, 'white', [2, 3.4, 4.2, 3][x % 4] + (rnd() < .1 ? -1 : 0)); },
  leaf: t => { t.base('moss', 2.6, 1.2); for (let i = 0; i < 34; i++) { const k = ((rnd() * 16 | 0) * 16 + (rnd() * 16 | 0)) * 4; t.d[k + 3] = 0; } },
  fern: t => plant(t, t => { for (const [x0, dx, h] of [[7, 0, 10], [6, -.55, 8], [9, .55, 9], [5, -1, 5], [10, 1, 6]]) for (let k = 0; k < h; k++) { const x = Math.round(x0 + dx * k), y = 15 - k; t.p(x, y, 'moss', 1.5 + k * .35); if (k > 2 && k % 2) { t.p(x - 1, y, 'moss', 2 + k * .25); t.p(x + 1, y - 1, 'moss', 2.4 + k * .25); } } }),
  flowerA: t => flower(t, 'capA'), flowerB: t => flower(t, 'capB'),
  vine: t => plant(t, t => { for (const x0 of [2, 6, 11, 14]) { let x = x0; for (let y = 0; y < 16; y++) { t.p(x, y, 'moss', 1.4); if (y % 3 === x0 % 3) { t.r(x - 1, y, 3, 2, 'moss', 3); t.p(x, y, 'moss', 4); } } } }),
  bannerA: t => banner(t, 'red'), bannerB: t => banner(t, 'blue'),
  chain: t => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) t.p(x, y, 'iron', y % 4 === 3 ? 0 : x % 2 ? 3 : 2); },
  bone: t => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) t.p(x, y, 'bone', [2.6, 3.4, 4, 3.6][x % 4] + (rnd() < .1 ? -1 : 0)); t.r(0, 0, 16, 1, 'bone', 2); t.r(0, 15, 16, 1, 'bone', 1.6); },
  boneTop: t => { t.base('bone', 3.2); t.r(5, 5, 6, 6, 'bone', 2); t.r(6, 6, 4, 4, 'bone', 1); },
  tuff: t => bricks(t, 'rock', 3), slate: t => { t.r(0, 0, 16, 16, 'deep', 0); for (const [x, y, w, h] of [[0, 0, 7, 5], [8, 0, 7, 7], [0, 6, 7, 9], [8, 8, 7, 4], [8, 13, 7, 2]]) t.stone(x, y, w, h, 'deep', 2.4 + rnd()); },
  copper: t => { t.r(0, 0, 16, 16, 'copper', 0); for (const [x, y] of [[0, 0], [8, 0], [0, 8], [8, 8]]) t.stone(x, y, 7, 7, 'copper', 2.2 + rnd() * .8); for (let i = 0; i < 12; i++) t.p(rnd() * 16 | 0, rnd() * 16 | 0, 'copper', 4); },
  ore: t => { t.base('deep', 2); for (let i = 0; i < 6; i++) { const x = rnd() * 14 | 0, y = rnd() * 14 | 0; t.r(x, y, 3, 2, 'gold', 3); t.p(x, y, 'gold', 5); t.p(x + 2, y + 1, 'gold', 1); } },
  dark: t => { for (let j = 0; j < 4; j++) { const m = 2.4 + rnd(); for (let y = 0; y < 4; y++) for (let x = 0; x < 16; x++) t.p(x, j * 4 + y, 'dark', y === 3 ? .5 : y === 0 ? m + .8 : m + (rnd() < .2 ? -.7 : 0)); } },
  darkLog: t => { for (let x = 0; x < 16; x++) { const m = [1, 2, 3.2, 2.4, 1.4][x % 5]; for (let y = 0; y < 16; y++) t.p(x, y, 'dark', m + (rnd() < .16 ? -1 : 0)); } },
  track: t => { t.d.fill(0); for (let x = 1; x < 16; x += 4) t.r(x, 2, 2, 12, 'dark', 3); t.r(0, 4, 16, 1, 'iron', 4); t.r(0, 5, 16, 1, 'iron', 1); t.r(0, 11, 16, 1, 'iron', 4); t.r(0, 12, 16, 1, 'iron', 1); },
  calcite: t => t.base('quartz', 3.2, .8), quartz: t => bricks(t, 'quartz', 3.6, 1),
  purp: t => { t.r(0, 0, 16, 16, 'ame', 1); for (const [x, y] of [[0, 0], [8, 0], [0, 8], [8, 8]]) t.stone(x, y, 7, 7, 'ame', 2.2 + rnd() * .6); },
  ame: t => { t.base('ame', 1.7, .9); for (let i = 0; i < 6; i++) { const x = rnd() * 16 | 0, y = rnd() * 16 | 0; for (let k = 0; k < 4; k++) t.p(x + k, y - k, 'ame', 3.6); } },
  ameGlow: t => { t.base('ame', 3.4, .7); t.r(4, 4, 8, 8, 'ame', 4.4); },
  cluster: t => plant(t, t => { for (const [x, h, w] of [[7, 13, 3], [3, 8, 2], [11, 9, 2], [1, 4, 2], [13, 5, 2]]) for (let k = 0; k < h; k++) for (let a = 0; a < (k > h - 3 ? 1 : w); a++) t.p(x + a, 15 - k, 'ame', a ? 3 : 4.8); }),
  glass: t => { t.d.fill(0); t.r(0, 0, 16, 1, 'ame', 4); t.r(0, 15, 16, 1, 'ame', 3); t.r(0, 0, 1, 16, 'ame', 4); t.r(15, 0, 1, 16, 'ame', 3); t.r(7, 0, 1, 16, 'ame', 3); t.r(0, 7, 16, 1, 'ame', 3); for (let k = 0; k < 4; k++) { t.p(3 + k, 5 - k, 'quartz', 5); t.p(10 + k, 13 - k, 'quartz', 4); } },
  water: t => t.base('water', 2), padA: t => pad(t, 'red'), padB: t => pad(t, 'blue'),
};
const names = Object.keys(T), layer = {};
function buildAll() {
  const all = new Uint8Array(names.length * 1024);
  names.forEach((n, i) => { layer[n] = i; seed = 0; for (const c of n) seed = Math.imul(seed, 31) + c.charCodeAt(0) | 0; seed ^= 0x5bd1e995; rnd(); all.set(tex(T[n]), i * 1024); });
  return { data: all, count: names.length };
}
function paint(canvas, data, name, scale = 1) { // 一覧に出す見本
  const c = canvas.getContext('2d'), im = new ImageData(new Uint8ClampedArray(data.subarray(layer[name] * 1024, layer[name] * 1024 + 1024)), 16, 16);
  canvas.width = canvas.height = 16; c.putImageData(im, 0, 0);
}
const api = { P, names, layer, buildAll, paint };
if (typeof module !== 'undefined') module.exports = api; else root.BowArt = api;
})(typeof window !== 'undefined' ? window : globalThis);
