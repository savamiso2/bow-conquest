// BowHeist 2層目「廃坑の船着き場」
// 掘り抜かれた鉱山の底に湖があり、両端に竜頭のついた大きな船が沈みかけている。いちばん高い戦利品は船の甲板。
//   北（赤から見て）: 高台の選鉱場 → 線路の木橋 → 船の先の高い甲板
//   真ん中: 巻き上げ塔のある広場 → 大桟橋 → 船の真ん中
//   南: 水上の村 → 船腹の大穴 → 船倉
//   人だけの近道: 巻き上げ塔を上がって、湖の上の細い吊り橋
(function (root) {
'use strict';
const node = typeof module !== 'undefined';
const M = node ? require('./map.js') : root.BowMap, K = node ? require('./kit.js') : root.BowKit;
const { W, D, H, CX, CZ, WATER, B, blocks, get, hash, noise, raw, put, box, clear } = M;
const { E, S, WE, N, sn, floor, stairs, pad, spot, place, hang } = K;
const step = (a, b, v) => { const t = Math.max(0, Math.min(1, (v - a) / (b - a))); return t * t * (3 - 2 * t); };

const plank = (x, y, z) => hash(x, y, z) < .04 ? B.wood : B.dark;
const yard = (x, y, z) => { const n = noise(x / 5, 3, z / 5), h = hash(x, y, z); return n > .64 ? B.gravel : h < .16 ? B.paveOld : h < .3 ? B.slate : B.tuff; };
const wall = (x, y, z) => hash(x, y, z) < .16 ? B.slate : B.tuff;
const crates = (x, z, y) => { put(x, y, z, 'crate'); put(x + 1, y, z, 'crate'); put(x, y + 1, z, 'crate'); put(x, y, z + 1, 'crate'); };
const lampPost = (x, y, z, h = 3) => { for (let k = 0; k < h; k++) put(x, y + k, z, 'darkFence'); put(x, y + h, z, 'lampA'); };

function build(progress = () => {}) {
  K.reset();

  // ===== 1. 洞窟。壁ぎわは段々に掘られている =====
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
    const ex = Math.abs((x - CX) / 87), ez = Math.abs((z - CZ) / 55), e = Math.pow(ex, 4) + Math.pow(ez, 4) + sn(x, 0, z, 13) * .12;
    const lake = Math.abs(x - CX) < 25 + sn(x, 1, z, 6) * 3 && ez < .9;
    let top = 45 - 14 * step(.35, 1, e) + sn(x, 3, z, 10) * 4 + sn(x, 8, z, 4) * 1.4;
    if (sn(x, 30, z, 3) > .56) top -= 7 * (sn(x, 30, z, 3) - .5) * 4;
    const bench = Math.floor(step(.62, 1.02, e) * 4.99);
    const ground = 11 + bench * 3;
    for (let y = 0; y < H; y++) {
      let b = e + sn(x, y, z, 7) * .06 >= 1 || y <= ground || y > top ? 1 : 0;
      if (lake && y > 5 && y < 30 && e < .95) b = 0;
      if (b) {
        const n = noise(x / 7, y / 3, z / 7), o = noise(x / 3 + 40, y / 3, z / 3);
        b = o > .8 ? B.ore : n > .56 ? B.deep : n < .27 ? B.slate : B.rock;
        if (y === ground && !lake) b = n > .5 ? B.gravel : n < .3 ? B.dirt : B.rock;
      } else if (lake && y <= WATER) b = B.water;
      raw(x, y, z, b);
      if (lake && y <= 5) raw(x, y, z, hash(x, y, z) < .4 ? B.gravel : B.deep);
    }
  }
  // 南の入り江（水上の村の下）
  for (let z = 72; z < 106; z++) for (let x = 24; x < 70; x++) {
    const d = Math.pow((x - 48) / 23, 4) + Math.pow((z - 89) / 15, 4) + sn(x, 2, z, 5) * .2;
    if (d < 1) { for (let y = 6; y < 24; y++) put(x, y, z, y <= WATER ? 'water' : 0); box(x, 4, z, x, 5, z, hash(x, 4, z) < .4 ? 'gravel' : 'deep'); }
  }
  // 段々の崖に足場とはしご風の柱
  for (let i = 0; i < 26; i++) {
    const x = 24 + i * 2, z = 5 + Math.floor(hash(i, 2, 2) * 2); if (get(x, 24, z) === 0) { let y = 24; while (y > 12 && get(x, y - 1, z) === 0) y--; if (hash(i, 4, 4) < .5) for (let k = 0; k < 6; k++) put(x, y + k, z, 'darkLog'); }
  }
  progress(.3);

  // ===== 2. 沈みかけの大船（南北に長い。両端に竜頭） =====
  const L = 32, half = (z, y) => { const t = Math.abs(z - CZ) / L; return t >= 1 ? 0 : 8.6 * (1 - Math.pow(t, 3.4)) * (.58 + .42 * Math.pow(Math.min(1, Math.max(0, (y - 5) / 9)), .6)); };
  for (let z = 22; z <= 89; z++) for (let x = 77; x <= 98; x++) {
    const ax = Math.abs(x - CX), high = Math.abs(z - CZ) > 15.6, deck = high ? 17 : 14;
    for (let y = 5; y <= deck + 1; y++) {
      const w = half(z, Math.min(y, 14)) + (y > 14 && high ? .6 : 0);
      if (ax > w) continue;
      const rim = w - ax < 1.25 || ax + 1 > half(z - 1, Math.min(y, 14)) || ax + 1 > half(z + 1, Math.min(y, 14));
      let b = 0;
      if (y <= 9) b = y === 9 ? plank(x, y, z) : y === 7 ? B.wood : B.dark;
      else if (rim) b = y === deck + 1 ? B.darkFence : y === 11 && Math.round(Math.abs(z - CZ) + .5) % 7 === 3 ? (x < CX ? B.fireA : B.fireB) : y === 12 || y === deck ? B.darkLog : y === 13 || y === 10 || y === 16 ? B.wood : plank(x, y, z);
      else if (y === deck) b = plank(x, y, z);
      else if (high && Math.abs(Math.abs(z - CZ) - 16) < .6 && y > 9) b = B.dark;
      raw(x, y, z, b);
    }
    if (half(z, 14) >= ax) for (let y = deck + 2; y < 26; y++) raw(x, y, z, 0);
  }
  // 竜骨のそり上がりと、金のたてがみの竜頭
  for (let k = 0; k <= 13; k++) { const z = 25 - Math.round(Math.pow(k, 1.25) * .22); box(86, 9 + k, z, 89, 9 + k, z + 2, k < 8 ? 'dark' : 'darkLog'); }
  for (let k = 0; k < 8; k++) box(86, 21 + k, 20 - (k > 5 ? 1 : 0), 89, 21 + k, 22, k % 2 ? 'dark' : 'darkLog');
  box(85, 28, 15, 90, 31, 21, 'dark'); box(86, 27, 13, 89, 28, 18, 'darkLog'); box(86, 30, 12, 89, 30, 15, 'dark'); clear(86, 29, 12, 89, 29, 15);
  for (const x of [86, 89]) { put(x, 29, 12, 'bone'); put(x, 29, 14, 'bone'); } for (const x of [85, 90]) { put(x, 30, 17, 'fireA'); box(x, 32, 19, x, 34, 20, 'bone'); put(x, 35, 21, 'bone'); }
  for (let k = 0; k < 5; k++) { put(87, 32 - k, 22, 'gold'); put(88, 32 - k, 22, 'gold'); }
  // 帆柱と、やぶれた帆
  for (let y = 15; y <= 41; y++) box(87, y, 46, 88, y, 47, 'darkLog');
  for (const [y, r] of [[25, 11], [35, 8]]) box(87 - r, y, 45, 88 + r, y, 45, 'darkLog');
  for (let y = 26; y < 35; y++) for (let a = -10; a <= 10; a++) {
    const r = 10.5 - (y - 25) * .3, bow = y > 27 && y < 33 && Math.abs(a) < r - 2 ? 43 : 44;
    if (Math.abs(a) > r || noise((a + 40) / 3.2, y / 3.2, 4) > .6) continue;
    put(87 + (a > 0 ? a + 1 : a), y, bow, Math.abs(a) % 6 === 3 ? 'clothA' : 'clothW');
  }
  box(85, 38, 44, 90, 38, 49, 'dark'); for (let x = 85; x <= 90; x++) for (const z of [44, 49]) put(x, 39, z, 'darkFence'); for (let z = 45; z < 49; z++) for (const x of [85, 90]) put(x, 39, z, 'darkFence'); put(86, 39, 45, 'lampA');
  for (const x of [79, 96]) { put(x, 24, 45, 'chain'); put(x, 23, 45, 'chain'); put(x, 22, 45, 'lampA'); }
  // 高い甲板（立つ高さ18）と真ん中の甲板（15）をつなぐ階段
  box(84, 15, 40, 91, 17, 40, 'dark'); clear(85, 18, 38, 90, 23, 41); stairs(85, 43, N, 6, 15, 3, 'darkStair', 'dark', 5); clear(85, 18, 40, 90, 23, 40);
  for (const x of [83, 92]) lampPost(x, 18, 38, 1);
  // 船腹の大穴（南西）と、船倉から甲板への階段
  clear(78, 10, 70, 84, 13, 74); for (let z = 69; z <= 75; z++) if (z % 2) put(81, 14, z, 'dark');
  stairs(83, 66, N, 4, 10, 5, 'darkStair', 'dark', 5); clear(83, 15, 59, 86, 19, 61); for (let z = 62; z <= 66; z++) put(82, 15, z, 'darkFence'), put(87, 15, z, 'darkFence'); box(82, 15, 67, 87, 15, 67, 'darkFence');
  clear(82, 10, 67, 93, 13, 70);
  for (const [x, z] of [[92, 60], [83, 57], [90, 70]]) { put(x, 10, z, 'crate'); put(x, 11, z, 'lampA'); }
  crates(91, 63, 10); box(84, 10, 55, 85, 11, 56, 'crate');
  // 真ん中: 宝を積んだ台
  box(84, 15, 52, 91, 15, 59, 'darkSlab'); box(86, 15, 54, 89, 15, 57, 'trim');
  for (let x = 81; x < 88; x++) for (let z = 49; z < 63; z++) if (get(x, 15, z) === 0 && blocks[get(x, 14, z)].opaque && hash(x, 9, z) < .1) put(x, 15, z, 'coins');
  for (const [x, z] of [[84, 52], [91, 52]]) { put(x, 15, z, 'gold'); put(x, 16, z, 'lampA'); }
  progress(.5);

  // ===== 3. 坑夫の詰所（出発地点。岩をくりぬいた部屋） =====
  box(2, 8, 42, 22, 24, 69, wall); floor(5, 45, 19, 66, 11, yard, 8);
  for (let z = 45; z <= 66; z += 7) { for (const x of [5, 19]) box(x, 12, z, x, 19, z, 'darkLog'); box(5, 19, z, 19, 19, z, 'darkLog'); put(9, 18, z, 'chain'); put(9, 17, z, 'lampA'); put(15, 18, z, 'chain'); put(15, 17, z, 'lampA'); }
  clear(20, 12, 52, 22, 17, 59); floor(20, 52, 23, 59, 11, yard, 6);
  clear(11, 12, 42, 14, 15, 44); clear(11, 12, 67, 14, 15, 69); floor(11, 42, 14, 44, 11, yard, 4); floor(11, 67, 14, 69, 11, yard, 4);
  for (const z of [51, 60]) { box(22, 12, z, 23, 18, z, 'darkLog'); put(23, 15, z === 51 ? 50 : 61, 'bannerA', E); }
  box(22, 18, 51, 23, 18, 60, 'darkLog'); box(23, 14, 49, 23, 16, 49, 'clothA'); box(23, 14, 62, 23, 16, 62, 'clothA');
  for (const z of [48, 63]) for (let y = 14; y < 17; y++) put(5, y, z, 'bannerA', E);
  box(8, 11, 53, 14, 11, 58, 'trim'); box(9, 11, 54, 13, 11, 57, 'clothA'); crates(17, 46, 12); crates(6, 64, 12); box(6, 12, 46, 6, 13, 49, 'shelf');

  // ===== 4. 広場と巻き上げ塔、大桟橋（立つ高さ12） =====
  floor(23, 45, 61, 66, 11, yard, 10);
  for (let x = 24; x < 61; x++) { if (x < 36 || x > 46) { put(x, 12, 61, 'track'); } }
  // 塔: 太い柱4本、中は幅1の回り階段。上から細い吊り橋が船へのびる
  const T = { x0: 37, x1: 45, z0: 51, z1: 59 };
  for (let y = 12; y <= 32; y++) for (const x of [T.x0, T.x1]) for (const z of [T.z0, T.z1]) { put(x, y, z, 'darkLog'); if (y < 15) { put(x + (x === T.x0 ? 1 : -1), y, z, 'darkLog'); put(x, y, z + (z === T.z0 ? 1 : -1), 'darkLog'); } }
  for (const y of [17, 27, 32]) for (let k = 0; k <= 8; k++) for (const [x, z] of [[T.x0 + k, T.z0], [T.x0 + k, T.z1], [T.x0, T.z0 + k], [T.x1, T.z0 + k]]) put(x, y, z, 'darkLog');
  for (let k = 1; k < 8; k++) for (const [x, z] of [[T.x0 + k, T.z0], [T.x0 + k, T.z1], [T.x0, T.z0 + k], [T.x1, T.z0 + k]]) { if (k === 3 || k === 5) for (let y = 12; y < 17; y++) put(x, y, z, 'darkFence'); put(x, 18 + (k > 4 ? 8 - k : k), z, 'darkLog'); }
  box(39, 11, 53, 43, 11, 57, 'dark'); for (let y = 12; y <= 21; y++) box(40, y, 54, 42, y, 56, y % 5 === 2 ? 'copper' : y < 16 ? 'ore' : y === 16 ? 'copper' : 'iron');
  for (let y = 22; y < 33; y++) put(41, y, 55, 'chain');
  { // 塔の中の回り階段（12 → 23）。入口は西
    const ring = []; for (let i = 39; i < 43; i++) ring.push([i, 57, E]); for (let i = 57; i > 53; i--) ring.push([43, i, N]); for (let i = 43; i > 39; i--) ring.push([i, 53, WE]); for (let i = 53; i < 57; i++) ring.push([39, i, S]);
    for (let x = 38; x <= 44; x++) for (let z = 52; z <= 58; z++) if (x === 38 || x === 44 || z === 52 || z === 58) { clear(x, 12, z, x, 16, z); }
    let y = 12, k = 0; while (y < 22) { const [x, z, f] = ring[k++ % 16]; if ((x === 39 || x === 43) && (z === 53 || z === 57)) put(x, y - 1, z, 'dark'); else put(x, y++, z, 'darkStair', f); }
    clear(38, 12, 57, 38, 14, 57); M.voids.push([38, 12, 57], [38, 13, 57], [38, 14, 57]);
    for (let z = 52; z <= 58; z++) if (z !== 57) box(38, 12, z, 38, 14, z, 'darkFence'); for (let x = 39; x <= 44; x++) for (const z of [52, 58]) box(x, 12, z, x, 14, z, 'darkFence'); for (let z = 53; z < 58; z++) box(44, 12, z, 44, 14, z, 'darkFence');
    // 上の踊り場（立つ高さ22）
    for (let x = 38; x <= 44; x++) for (let z = 52; z <= 58; z++) { const [sx, sz] = [x, z]; const hole = ring.some(([a, c], i) => a === sx && c === sz && i >= ((k - 5) % 16 + 16) % 16 && i < ((k - 5) % 16 + 16) % 16 + 5); if (!hole && !(x > 39 && x < 43 && z > 53 && z < 57)) { put(x, 21, z, 'dark'); clear(x, 22, z, x, 25, z); } }
    box(40, 21, 54, 42, 21, 56, 'dark'); clear(40, 22, 54, 42, 25, 56); put(41, 22, 55, 'chain'); for (let j = 23; j < 33; j++) put(41, j, 55, 'chain');
  }
  // 滑車の大車輪
  for (let a = 0; a < 40; a++) { const t = a * Math.PI / 20; put(Math.round(41 + Math.cos(t) * 5), Math.round(36 + Math.sin(t) * 5), 55, 'copper'); if (a % 10 === 0) for (let r = 1; r < 5; r++) put(Math.round(41 + Math.cos(t) * r), Math.round(36 + Math.sin(t) * r), 55, 'darkLog'); }
  put(41, 36, 55, 'trim'); for (const x of [39, 43]) for (let y = 32; y < 37; y++) put(x, y, 56, 'darkLog'); box(37, 32, 55, 45, 32, 56, 'darkLog');
  for (const [x, z] of [[37, 51], [45, 59], [45, 51], [37, 59]]) put(x, 33, z, 'lampA');
  // 吊り橋（幅1、だんだん下る）
  for (let x = 45, y = 21, n = 0; x <= 81; x++) {
    const down = x > 50 && n < 7 && (x - 51) % 4 === 0;
    clear(x, y + 1, 52, x, y + 4, 52);
    if (down) { put(x, y, 52, 'darkStair', WE); y--; n++; } else put(x, y, 52, x % 3 ? 'dark' : 'darkLog');
    if (x % 6 === 0 && x < 78) { put(x, y - 1, 52, 'chain'); put(x, y - 2, 52, 'lampA'); }
  }
  for (const z of [51, 52, 53]) for (let y = 15; y < 19; y++) if (get(77, y, z) === 0) M.voids.push([77, y, z]); // 戦利品は橋へ入れない
  // 大桟橋
  for (let x = 58; x <= 74; x++) for (let z = 53; z <= 60; z++) { put(x, 11, z, z === 53 || z === 60 ? 'darkLog' : plank(x, 11, z)); clear(x, 12, z, x, z === 53 ? 14 : 16, z); if (x % 5 === 0 && (z === 53 || z === 60)) box(x, 5, z, x, 10, z, 'darkLog'); }
  for (const x of [60, 70]) lampPost(x, 12, 60, 2);
  box(75, 5, 54, 81, 11, 59, 'dark'); stairs(75, 54, E, 6, 12, 3, 'darkStair', 'dark', 5); box(78, 14, 54, 81, 14, 59, plank); clear(78, 15, 54, 80, 19, 59);
  // 桟橋の起重機
  box(64, 12, 54, 65, 20, 55, 'darkLog'); box(66, 20, 54, 73, 20, 55, 'dark'); for (let y = 19; y > 16; y--) put(72, y, 55, 'chain'); box(71, 15, 54, 73, 16, 56, 'crate'); clear(71, 12, 54, 73, 14, 56);
  box(52, 12, 56, 54, 13, 58, 'crate'); put(53, 14, 57, 'crate'); crates(30, 48, 12); crates(33, 57, 12); crates(56, 47, 12); crates(26, 64, 12); box(49, 12, 47, 51, 13, 48, 'crate');
  // とまったままの鉱車
  const cart = (x, y, z) => { box(x, y, z, x + 2, y, z + 1, 'copper'); box(x, y + 1, z, x + 2, y + 1, z + 1, 'coins'); };
  cart(31, 12, 61); cart(51, 12, 61);
  for (const [x, z] of [[27, 47], [27, 60], [48, 64], [57, 63], [34, 50]]) lampPost(x, 12, z);

  // ===== 5. 北の高台（立つ高さ18）と選鉱場 =====
  floor(21, 7, 64, 34, 17, yard, 9); for (let x = 21; x <= 64; x++) for (let z = 7; z <= 34; z++) box(x, 9, z, x, 16, z, z > 32 || x > 62 ? wall : 'rock');
  for (let x = 22; x <= 64; x++) if (x % 6 === 0) box(x, 9, 34, x, 17, 34, 'darkLog'), put(x, 14, 35, 'darkLog'); for (let x = 22; x <= 63; x++) if (!(x >= 44 && x <= 49)) put(x, 18, 34, 'darkFence');
  for (let x = 16; x <= 68; x++) for (let z = 2; z <= 6; z++) for (let y = 9; y <= 17; y++) if (get(x, y, z) === 0) put(x, y, z, 'rock'); // 高台の裏のすき間に落ちないように
  // 詰所からの坂と、広場からの大階段
  for (let x = 8; x <= 20; x++) for (let z = 20; z <= 42; z++) if (x < 15 || z < 30) floor(x, z, x, z, 11, yard, 7);
  stairs(15, 22, E, 6, 12, 6, 'tuffStair', wall); for (let x = 15; x <= 20; x++) clear(x, 18, 22, x, 23, 27); clear(20, 18, 21, 22, 23, 28);
  put(9, 12, 32, 'crate'); for (const z of [24, 36]) lampPost(8, 12, z, 2);
  floor(43, 40, 50, 46, 11, yard, 9); stairs(44, 40, N, 6, 12, 6, 'tuffStair', wall); for (const x of [43, 50]) { for (let i = 0; i < 6; i++) { box(x, 9, 40 - i, x, 12 + i, 40 - i, wall); clear(x, 13 + i, 40 - i, x, 22, 40 - i); } lampPost(x, 13, 40, 1); }
  // 選鉱場: 柱の列、溶鉱炉、銅の屋根（一部くずれ）
  const F = { x0: 34, x1: 57, z0: 9, z1: 27 };
  for (let x = F.x0; x <= F.x1; x++) for (let z = F.z0; z <= F.z1; z++) {
    const ex = x === F.x0 || x === F.x1, ez = z === F.z0 || z === F.z1, post = (ex && (z - F.z0) % 6 === 0) || (ez && (x - F.x0) % 6 === 0) || (ez && x === F.x1);
    put(x, 17, z, ex || ez ? 'slate' : z > 18 && z < 23 ? 'tuff' : plank(x, 17, z));
    for (let y = 18; y <= 25; y++) {
      const door = (ex && z >= 18 && z <= 23 && y < 23) || (z === F.z1 && x >= 44 && x <= 48 && y < 22);
      const open = y > 21 && y < 25 && !post;
      put(x, y, z, (ex || ez) && !door ? (post ? 'darkLog' : y === 25 ? 'darkLog' : open ? (hash(x, y, z) < .3 ? 'iron' : 0) : wall(x, y, z)) : 0);
    }
    const k = Math.floor((z - F.z0 < 9.5 ? z - F.z0 : F.z1 - z) / 2), broken = noise(x / 4, 8, z / 4) > .63;
    if (!broken) put(x, 26 + k, z, 'copper'); if ((x - F.x0) % 6 === 0) put(x, 25 + k, z, 'darkLog'); if (ex) for (let y = 26; y < 26 + k; y++) put(x, y, z, 'dark');
  }
  box(51, 18, 10, 55, 27, 14, 'slate'); box(52, 28, 11, 54, 38, 13, 'slate'); clear(52, 18, 14, 54, 20, 14); box(52, 18, 12, 54, 20, 13, 'fireA'); box(51, 21, 14, 55, 21, 14, 'copper'); clear(53, 28, 12, 53, 38, 12);
  box(37, 18, 12, 46, 18, 13, 'dark'); for (let x = 37; x <= 46; x++) put(x, 19, 12, x % 3 ? 'track' : 'ore'); box(37, 18, 24, 41, 19, 24, 'crate'); crates(53, 24, 18); crates(36, 16, 18);
  for (const x of [40, 51]) { put(x, 29, 18, 'chain'); for (let y = 28; y > 24; y--) put(x, y, 18, 'chain'); put(x, 24, 18, 'lampA'); }
  for (const [x, z] of [[35, 11], [56, 17], [43, 26]]) { put(x, 18, z, 'copper'); put(x, 19, z, 'lampA'); }
  // 線路と木橋（船の先の高い甲板へ）
  for (let x = 58; x <= 84; x++) for (let z = 31; z <= 36; z++) {
    if (x < 65 && z > 34) continue;
    if (x > 64) put(x, 17, z, z === 31 || z === 36 ? 'darkLog' : plank(x, 17, z)); clear(x, 18, z, x, 23, z);
    if (x > 64 && x < 82 && (z === 31 || z === 36)) put(x, 18, z, 'darkFence');
    if (x > 64 && x < 81 && x % 5 === 1) { if (z === 31 || z === 36) box(x, 5, z, x, 16, z, 'darkLog'); else put(x, 10 + (z - 31) % 5, z, 'darkLog'); }
  }
  clear(64, 18, 31, 65, 21, 34); floor(58, 30, 64, 34, 17, yard, 6); for (let x = 58; x <= 63; x++) put(x, 18, 34, 'darkFence');
  for (let x = 26; x <= 81; x++) if (get(x, 18, 32) === 0) put(x, 18, 32, 'track');
  cart(61, 18, 31); clear(61, 18, 33, 63, 20, 33); lampPost(68, 18, 36, 2); lampPost(76, 18, 31, 2); lampPost(24, 18, 22); lampPost(31, 18, 29); lampPost(30, 18, 10); lampPost(60, 18, 14); crates(61, 22, 18); crates(29, 24, 18);

  // ===== 6. 南の水上の村（立つ高さ10） =====
  const walk = (x0, z0, x1, z1) => { for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) { put(x, 9, z, plank(x, 9, z)); clear(x, 10, z, x, 15, z); if (get(x, 8, z) === B.water && (x + z * 3) % 7 === 0) box(x, 5, z, x, 8, z, 'darkLog'); } };
  floor(8, 68, 24, 78, 11, yard, 7); floor(11, 67, 14, 69, 11, yard, 4); box(15, 12, 67, 24, 16, 68, wall); lampPost(9, 12, 77, 2); crates(20, 70, 12);
  floor(24, 71, 26, 84, 9, yard, 9); stairs(26, 72, WE, 6, 10, 2, 'tuffStair', wall); clear(23, 12, 72, 24, 17, 77);
  walk(26, 72, 62, 77); walk(27, 78, 31, 100); walk(32, 95, 58, 99); walk(54, 78, 58, 94); walk(59, 82, 66, 86); walk(62, 71, 66, 82); walk(60, 70, 81, 74);
  // 広場から村へ下りる道
  floor(47, 66, 52, 70, 11, yard, 7); stairs(47, 72, N, 6, 10, 2, 'tuffStair', wall); clear(47, 10, 73, 52, 16, 74);
  const hut = (x0, z0, x1, z1, doors, cloth) => {
    walk(x0, z0, x1, z1);
    for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
      const ex = x === x0 || x === x1, ez = z === z0 || z === z1, cor = ex && ez, d = doors.some(([a, c]) => Math.abs(x - a) <= 1 && Math.abs(z - c) <= 1) && !cor;
      for (let y = 10; y <= 13; y++) put(x, y, z, cor ? 'darkLog' : (ex || ez) && !(d && y < 13) && !(y === 12 && (x + z) % 3 === 0) ? 'wood' : 0);
      const k = Math.min(x - x0, x1 - x) >> 1; if (noise(x / 3, 2, z / 3) < .66) put(x, 14 + k, z, cloth); else if (ez) put(x, 14 + k, z, 'darkLog'); if (ez) for (let y = 14; y < 14 + k; y++) put(x, y, z, 'wood');
    }
    for (const [x, z] of [[x0, z0], [x1, z1], [x0, z1], [x1, z0]]) box(x, 5, z, x, 8, z, 'darkLog');
    put(x0 + 1, 13, z0 + 1, 'lampA');
  };
  hut(36, 78, 45, 86, [[40, 78], [45, 82]], 'dark'); hut(40, 87, 50, 94, [[45, 94], [40, 91]], 'clothA'); hut(59, 87, 67, 95, [[63, 87], [59, 90]], 'dark');
  walk(46, 80, 53, 84); walk(32, 89, 39, 93); crates(37, 84, 10); crates(48, 88, 10); crates(65, 93, 10); crates(56, 97, 10); crates(33, 73, 10); crates(64, 79, 10);
  // かたむいた小舟と、干した網
  for (let k = 0; k < 9; k++) { const w = k === 0 || k === 8 ? 0 : 1; box(33 + k, 8, 102 - w, 33 + k, 8, 102 + w, 'dark'); for (const z of [102 - w - 1, 102 + w + 1]) put(33 + k, 9, z, 'wood'); }
  for (const [x, z] of [[26, 72], [38, 77], [54, 77], [62, 70], [72, 74], [31, 95], [54, 99], [66, 86], [27, 100]]) lampPost(x, 10, z, 2);
  for (let k = 0; k < 6; k++) { put(68 + k, 13, 78, 'darkFence'); if (k === 0 || k === 5) box(68 + k, 5, 78, 68 + k, 12, 78, 'darkLog'); else put(68 + k, 12, 78, 'clothW'); }

  // 水から上がる石段（広場の北と南の岸）
  for (const z0 of [47, 63]) { for (let i = 0; i < 4; i++) for (let z = z0; z < z0 + 3; z++) { const x = 66 - i; box(x, 5, z, x, 7 + i, z, wall); put(x, 8 + i, z, 'tuffStair', WE); clear(x, 9 + i, z, x, 16, z); } box(58, 5, z0, 62, 11, z0 + 2, wall); clear(58, 12, z0, 62, 16, z0 + 2); }

  // ===== 7. 搬入口 =====
  pad(25, 13, 18, '選鉱場の前'); pad(28, 84, 10, '水上の村'); pad(38, 63, 12, '巻き上げ塔の南');

  // ===== 8. 飾り: 天井からの鎖・光る苔・草 =====
  for (let i = 0; i < 70; i++) { const x = 6 + Math.floor(hash(i, 1, 2) * 80), z = 6 + Math.floor(hash(i, 5, 9) * 100); if (Math.abs(x - CX) < 14 && Math.abs(z - CZ) < 46) continue; hang(x, z, 2 + Math.floor(hash(i, 3, 3) * 8), 'chain', i % 3 ? 'lampA' : 'crate'); }
  for (let z = 2; z < D - 2; z++) for (let x = 2; x < 88; x++) for (let y = 11; y < 30; y++) if ((get(x, y, z) === B.dirt || get(x, y, z) === B.gravel) && get(x, y + 1, z) === 0 && hash(x, 77, z) < .09) put(x, y + 1, z, hash(x, 3, z) < .4 ? 'flowerA' : 'fern');
  K.seal('deep');

  // ===== 9. 戦利品の置き場所 =====
  spot(28, 18, 20, 'own', 'own1'); spot(46, 18, 30, 'own', 'own2', 2); spot(29, 12, 54, 'own', 'own3', .4); spot(34, 10, 75, 'own', 'own4'); spot(30, 10, 92, 'own', 'own5', 1);
  spot(39, 18, 20.5, 'mid', 'mill', .5); spot(47, 18, 16, 'mid', 'mill'); spot(54, 18, 20, 'mid', 'mill', 1); spot(49, 18, 24, 'mid', 'mill');
  spot(41, 10, 82, 'mid', 'village', 2); spot(45, 10, 90.5, 'mid', 'village', 1); spot(63, 10, 91, 'mid', 'village'); spot(57, 12, 52, 'mid', 'yard', .7);
  spot(82.5, 15, 50, 'center', 'center', .6); spot(82, 15, 56, 'center', 'center', 1.6); spot(88, 18, 35, 'center', 'center'); spot(89, 10, 67, 'center', 'center', 1); spot(68, 12, 57, 'center', 'center');
  M.loot.push({ x: 88, y: 16, z: 56, zone: 'top', group: 'top', yaw: -Math.PI / 2 });

  // ===== 10. 名前のついた場所 =====
  place('坑夫の詰所', '赤チームの出発地点。岩をくりぬいた部屋で、東・北・南に出口がある', 9, 12, 56, -90, 2, 12, 27, 56);
  place('巻き上げ塔', '広場の真ん中で見通しを切る。中の階段で吊り橋へ上がれる（人だけ）', 27, 12, 50, -110, -14, 41, 43, 55);
  place('選鉱場', '高台の建物。溶鉱炉の明かりと、くずれた銅の屋根', 35.6, 18, 21, -90, -6, 46, 34, 18);
  place('線路の木橋', '高台から船の先へわたる高い道', 60, 18, 33, -92, -4, 72, 26, 33);
  place('大桟橋', '船の真ん中へまっすぐ向かう近い道', 56, 12, 57, -90, -10, 66, 25, 57);
  place('竜頭の大船', '一番高い戦利品は甲板の真ん中。船倉からも上がれる', 79.5, 15, 58, -80, -14, 88, 44, 56);
  place('水上の村', '遠回りの低い道。船腹の大穴から船倉へ入れる', 28, 10, 74.5, -120, -4, 44, 20, 86);
  progress(.6);
  return M;
}
if (node) module.exports = { build, M }; else root.BowLayer2 = build;
})(typeof window !== 'undefined' ? window : globalThis);
