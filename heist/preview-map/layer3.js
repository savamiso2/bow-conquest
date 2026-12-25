// BowHeist 3層目「紫水晶の王墓」
// 巨大な晶洞の中の王の墓。真ん中がいちばん高い段のピラミッドで、頂上の戦利品は段を下ろして運ぶ。
//   北（赤から見て）: 高台の「王たちの間」 → 石の橋 → ピラミッドの3段目
//   真ん中: 参道 → 塔門（左右どちらかを通る） → 沈んだ中庭 → 正面の階段
//   南: 竜の骨の谷 → 中庭の南口
//   人だけの近道: 中庭から盗掘の穴 → 玄室 → 隠し階段で3段目
(function (root) {
'use strict';
const node = typeof module !== 'undefined';
const M = node ? require('./map.js') : root.BowMap, K = node ? require('./kit.js') : root.BowKit;
const { W, D, H, CX, CZ, B, blocks, get, hash, noise, raw, put, box, clear } = M;
const { E, S, WE, N, sn, floor, stairs, pad, spot, place } = K;
const smooth = (a, b, v) => { const t = Math.max(0, Math.min(1, (v - a) / (b - a))); return t * t * (3 - 2 * t); };

// 建物は黒い石、ピラミッドと像だけ白い石にして、真ん中が目に入るようにする
const tile = (x, y, z) => { const h = hash(x, y, z); return h < .22 ? B.crypt : h < .26 ? B.slate : B.cryptTile; };
const ruin = (x, y, z) => { const n = noise(x / 4, y / 4, z / 4), h = hash(x, y, z); return n > .72 ? B.purp : h < .2 ? B.cryptTile : h < .27 ? B.slate : B.crypt; };
const white = (x, y, z) => { const n = noise(x / 4, y / 4, z / 4); return n > .66 ? B.calcite : B.quartz; };
const sand = (x, y, z) => { const n = noise(x / 5, 3, z / 5); return n > .7 ? B.calcite : n < .34 ? B.gravel : hash(x, y, z) < .12 ? B.ame : B.rock; };
const lampPost = (x, y, z, h = 2) => { put(x, y, z, 'purp'); for (let k = 1; k < h; k++) put(x, y + k, z, 'quartzWall'); put(x, y + h, z, 'lampA'); };
/** 斜めにのびる水晶。(ax, az) へかたむく。 */
const crystal = (x, y, z, len, r, ax, az, dir = 1) => {
  for (let k = 0; k < len; k++) {
    const w = k > len - 1 - r * 1.6 ? (len - 1 - k) / 1.6 : r, cx = x + ax * k, cz = z + az * k;
    for (let a = -Math.ceil(r); a <= Math.ceil(r); a++) for (let c = -Math.ceil(r); c <= Math.ceil(r); c++)
      if (Math.abs(a) + Math.abs(c) <= w * 1.25 + .3) put(Math.round(cx + a), y + dir * k, Math.round(cz + c), hash(x + a, k + 9, z + c) < .07 && r >= 1 ? 'ameGlow' : hash(x + a, k, z + c) < .13 ? 'glass' : 'ame');
  }
};
const obelisk = (x, z, y, h) => { box(x - 1, y, z - 1, x + 2, y, z + 2, 'purp'); box(x, y + 1, z, x + 1, y + h, z + 1, (a, b, c) => (b - y) % 5 === 0 ? B.trim : B.quartz); box(x, y + h + 1, z, x + 1, y + h + 1, z + 1, 'gold'); };
/** 座った王の像（向き: 南）。幅7・奥行6・高さ12。 */
const king = (x, y, z, c) => {
  box(x, y, z, x + 6, y, z + 6, 'purp'); box(x, y + 1, z, x + 6, y + 4, z + 2, 'calcite'); box(x, y + 5, z, x + 6, y + 9, z, 'calcite');
  box(x + 1, y + 1, z + 3, x + 2, y + 4, z + 5, 'quartz'); box(x + 4, y + 1, z + 3, x + 5, y + 4, z + 5, 'quartz'); box(x + 1, y + 1, z + 5, x + 5, y + 1, z + 6, 'gold');
  box(x + 1, y + 4, z + 1, x + 5, y + 8, z + 2, 'quartz'); box(x + 2, y + 5, z + 3, x + 4, y + 5, z + 3, 'trim'); box(x + 3, y + 5, z + 3, x + 3, y + 7, z + 3, c);
  for (const a of [0, 6]) { box(x + a, y + 5, z + 1, x + a, y + 7, z + 2, 'quartz'); box(x + a, y + 5, z + 3, x + a, y + 5, z + 5, 'quartz'); }
  box(x + 2, y + 9, z + 1, x + 4, y + 11, z + 3, 'quartz'); put(x + 2, y + 10, z + 3, 'ameGlow'); put(x + 4, y + 10, z + 3, 'ameGlow'); put(x + 3, y + 9, z + 4, 'gold');
  box(x + 1, y + 9, z + 1, x + 1, y + 11, z + 2, c); box(x + 5, y + 9, z + 1, x + 5, y + 11, z + 2, c); box(x + 2, y + 12, z + 1, x + 4, y + 12, z + 3, 'gold'); put(x + 3, y + 13, z + 2, 'gold');
};

function build(progress = () => {}) {
  K.reset();

  // ===== 1. 晶洞。外から 深層岩 → 方解石 → 紫水晶 =====
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
    const ex = Math.abs((x - CX) / 87), ez = Math.abs((z - CZ) / 55), e = Math.pow(ex, 3.6) + Math.pow(ez, 3.6) + sn(x, 0, z, 12) * .1;
    const r = Math.hypot(x - CX, z - CZ);
    const top = 46.5 - 17 * Math.pow(Math.min(1, e), 1.6) + sn(x, 3, z, 9) * 2.4, ground = 11 + smooth(.74, 1.04, e) * 8 + (sn(x, 5, z, 6) > .45 ? 1 : 0);
    for (let y = 0; y < H; y++) {
      const wob = e + sn(x, y, z, 7) * .07;
      let b = wob >= 1 || y <= ground || y > top ? 1 : 0;
      if (b) {
        const dUp = y - top, dSide = (wob - 1) * 40, n = noise(x / 5, y / 5, z / 5);
        if (y > ground + 1 && Math.max(dUp, dSide) < 2.2) b = n > .56 ? (hash(x, y, z) < .05 ? B.ameGlow : B.ame) : n > .47 ? B.calcite : B.deep;
        else if (y > ground + 1 && Math.max(dUp, dSide) < 4) b = n > .56 ? B.calcite : B.deep;
        else b = y >= Math.floor(ground) ? sand(x, y, z) : n > .5 ? B.deep : B.rock;
      }
      raw(x, y, z, b);
    }
  }
  progress(.25);

  // ===== 2. 沈んだ中庭（立つ高さ8） =====
  const court = (x, z, o = 0) => Math.abs(x - CX) <= 29.5 + o && Math.abs(z - CZ) <= 24.5 + o && Math.abs(x - CX) + Math.abs(z - CZ) <= 43 + o * 1.4;
  for (let z = 28; z < 84; z++) for (let x = 54; x < 122; x++) {
    if (court(x, z, 1) && !court(x, z)) { for (let y = 5; y <= 11; y++) raw(x, y, z, y === 11 ? B.trim : y % 3 === 0 ? B.purp : ruin(x, y, z)); }
    if (!court(x, z)) continue;
    const ax = Math.abs(x - CX), az = Math.abs(z - CZ), d = Math.max(ax, az);
    for (let y = 4; y < 8; y++) raw(x, y, z, y === 7 ? (ax < 3 || az < 3 ? white(x, y, z) : Math.abs(d - 21.5) < .6 ? B.trim : (Math.floor(ax / 4) + Math.floor(az / 4)) % 2 ? B.purp : tile(x, y, z)) : B.rock);
    for (let y = 8; y < 34; y++) if (y < 30) raw(x, y, z, 0);
  }

  // ===== 3. ピラミッド（段の上に立つ高さ 11・14・17・20） =====
  const TIERS = [[17, 11], [13, 14], [9, 17], [5, 20]];
  let base = 8;
  for (const [h, top] of TIERS) {
    for (let x = Math.ceil(CX - h); x <= CX + h; x++) for (let z = Math.ceil(CZ - h); z <= CZ + h; z++) {
      const ax = Math.abs(x - CX), az = Math.abs(z - CZ), edge = Math.max(ax, az) > h - 1, cor = Math.min(ax, az) > h - 2;
      for (let y = base; y < top; y++) raw(x, y, z, y === top - 1 ? (edge ? B.trim : white(x, y, z)) : edge ? (cor ? B.purp : white(x, y, z)) : B.rock);
    }
    base = top;
  }
  // 四方の階段（東西は幅8、南北は幅6）
  for (const [h, top] of TIERS) { const y0 = top - 3;
    stairs(Math.ceil(CX - h) - 3, 52, E, 8, y0, 3, 'quartzStair', 'quartz', 5);
    stairs(85, Math.ceil(CZ - h) - 3, S, 6, y0, 3, 'quartzStair', 'quartz', 5); }
  // 段の角の火ばちと水晶
  for (const [h, top] of TIERS.slice(0, 3)) for (const s of [1, -1]) { const x = Math.ceil(CX - h) + 1, z = s > 0 ? Math.ceil(CZ - h) + 1 : Math.floor(CZ + h) - 1; put(x, top, z, 'gold'); put(x, top + 1, z, h === 13 ? 'ameGlow' : 'lampA'); }
  // 頂上の祭壇と、天井から下がる大水晶
  box(84, 20, 52, 91, 20, 59, 'quartzSlab'); box(86, 20, 54, 89, 20, 57, 'trim');
  for (const [x, z] of [[84, 52], [84, 59]]) { box(x, 20, z, x, 24, z, 'quartz'); put(x, 25, z, 'gold'); put(x, 26, z, 'lampA'); put(x, 22, z, 'trim'); }
  for (let y = 31; y < 47; y++) for (let x = 78; x < 98; x++) for (let z = 46; z < 66; z++) {
    const r = Math.max(Math.abs(x - CX), Math.abs(z - CZ), (Math.abs(x - CX) + Math.abs(z - CZ)) * .74), w = Math.min((y - 30) * .62, 5.2 + (y - 38) * .1);
    if (r <= w) raw(x, y, z, hash(Math.min(x, W - 1 - x), y + 50, x < CX ? z : D - 1 - z) < .16 ? B.ameGlow : (x + y + z) % 7 === 0 || hash(Math.min(x, W - 1 - x), y, x < CX ? z : D - 1 - z) < .1 ? B.glass : B.ame);
  }
  for (const [x, z, l, r, a, c] of [[74, 50, 13, 1.6, .15, .1], [80, 68, 11, 1.4, .1, -.12], [70, 60, 9, 1.2, .1, 0], [80, 42, 10, 1.3, .05, .15]]) crystal(x, 46, z, l, r, a, c, -1);
  progress(.45);

  // ===== 4. 玄室と盗掘の穴（人だけの近道） =====
  box(80, 7, 48, 95, 13, 63, (x, y, z) => hash(x, y, z) < .2 ? B.cryptTile : B.crypt);
  box(81, 7, 49, 94, 7, 62, 'cryptTile'); clear(81, 8, 49, 94, 11, 62);
  box(86, 7, 53, 89, 7, 58, 'trim'); box(86, 8, 53, 89, 8, 58, 'gold'); box(87, 9, 54, 88, 9, 57, 'trim');
  for (const [x, z] of [[82, 50], [82, 61], [84, 55]]) { put(x, 8, z, 'purp'); put(x, 9, z, 'lampA'); }
  for (let x = 82; x < 94; x += 3) for (const z of [49]) { box(x, 8, z, x, 11, z, 'purp'); }
  // 穴: 1段目の西の壁の南寄りから、幅1で玄室へ
  box(68, 7, 62, 81, 7, 62, 'cryptTile'); clear(70, 8, 62, 81, 10, 62); for (const y of [8, 9, 10]) M.voids.push([72, y, 62]);
  for (const x of [76, 79]) put(x, 11, 62, 'crypt'); put(71, 11, 62, 'crypt'); put(69, 8, 61, 'gravel'); put(69, 8, 64, 'gravel');
  // 隠し階段: 玄室の南の壁ぞいを東へ上がり、2段目の内側から3段目（17）へ
  { const z = 62; for (let i = 0; i < 9; i++) { const x = 84 + i; put(x, 8 + i, z, 'cryptStair', E); for (let k = 8; k < 8 + i; k++) put(x, k, z, 'crypt'); clear(x, 9 + i, z, x, 11 + i, z); }
    put(93, 16, z, 'trim'); clear(93, 17, z, 93, 19, z); for (const y of [17, 18, 19]) M.voids.push([92, y, z]); }

  // ===== 5. 墓守の間（出発地点） =====
  box(2, 8, 42, 22, 24, 69, ruin); floor(5, 45, 19, 66, 11, tile, 9);
  for (const x of [5, 19]) for (const z of [45, 51, 60, 66]) { box(x, 12, z, x, 20, z, 'purp'); put(x, 16, z, 'trim'); }
  for (const z of [48, 63]) { put(12, 20, z, 'chain'); put(12, 19, z, 'chain'); put(12, 18, z, 'lampA'); for (let y = 15; y < 18; y++) put(5, y, z, 'bannerA', E); }
  clear(20, 12, 52, 22, 17, 59); floor(20, 52, 23, 59, 11, tile, 6);
  clear(11, 12, 42, 14, 15, 44); clear(11, 12, 67, 14, 15, 69); floor(11, 42, 14, 44, 11, tile, 4); floor(11, 67, 14, 69, 11, tile, 4);
  for (const z of [50, 61]) { box(23, 12, z, 23, 20, z, 'purp'); for (let y = 14; y < 17; y++) put(24, y, z, 'bannerA', E); } box(23, 18, 51, 23, 20, 60, 'quartz'); box(23, 21, 49, 23, 21, 62, 'trim'); box(23, 19, 54, 23, 19, 57, 'gold');
  box(8, 11, 53, 14, 11, 58, 'trim'); box(9, 11, 54, 13, 11, 57, 'clothA');
  box(6, 12, 47, 7, 13, 48, 'calcite'); box(6, 12, 63, 7, 13, 64, 'calcite'); put(17, 12, 46, 'gold'); put(17, 13, 46, 'lampA'); put(17, 12, 65, 'gold'); put(17, 13, 65, 'lampA');

  // ===== 6. 参道と塔門（立つ高さ12） =====
  floor(23, 45, 58, 66, 11, (x, y, z) => z > 50 && z < 61 ? (z === 51 || z === 60 ? B.trim : (x + z) % 5 === 0 ? B.purp : white(x, y, z)) : sand(x, y, z), 14);
  for (const x of [27, 34]) for (const z of [48, 62]) obelisk(x, z, 12, x === 27 ? 9 : 12);
  // 塔門: 真ん中はふさがっていて、北と南の口を通る
  for (let x = 42; x <= 46; x++) for (let z = 43; z <= 68; z++) {
    const h = Math.abs(z - 55.5) < 3.6 ? 9 : 14 - (Math.abs(x - 44) > 1 ? 1 : 0), way = (z >= 48 && z <= 51) || (z >= 60 && z <= 63);
    for (let y = 12; y < 12 + h; y++) if (!(way && y < 17)) put(x, y, z, y === 12 + h - 1 ? 'trim' : y === 17 && way ? 'gold' : (y - 12) % 6 === 5 ? 'purp' : ruin(x, y, z));
  }
  for (const s of [41, 47]) { put(s, 12, 55, 'gold'); put(s, 13, 55, 'lampA'); put(s, 12, 56, 'gold'); put(s, 13, 56, 'lampA'); }
  box(42, 16, 54, 42, 19, 57, 'ame'); box(42, 17, 55, 42, 18, 56, 'ameGlow'); box(42, 15, 53, 42, 20, 53, 'gold'); box(42, 15, 58, 42, 20, 58, 'gold');
  // 参道のわきの低い壁（しゃがまず隠れられる）と、横たわる獣の像
  for (const z of [50, 61]) for (const x of [37, 38, 39]) box(x, 12, z, x, 13, z, 'calcite');
  const beast = (x, z) => { box(x, 12, z, x + 5, 12, z + 2, 'purp'); box(x, 13, z, x + 3, 14, z + 2, 'quartz'); box(x + 3, 13, z, x + 5, 13, z, 'quartz'); box(x + 3, 13, z + 2, x + 5, 13, z + 2, 'quartz'); box(x + 3, 15, z, x + 4, 17, z + 2, 'quartz'); box(x + 3, 16, z, x + 3, 17, z + 2, 'clothA'); put(x + 5, 16, z + 1, 'gold'); put(x + 4, 18, z + 1, 'gold'); };
  beast(49, 47); beast(49, 62); beast(29, 52); box(33, 12, 57, 35, 12, 58, 'calcite'); put(34, 13, 57, 'calcite');
  // 中庭へ下りる大階段（幅10）
  stairs(58, 51, WE, 10, 8, 4, 'quartzStair', 'quartz', 12); floor(52, 51, 54, 60, 11, tile, 12); clear(55, 12, 51, 58, 24, 60); clear(59, 8, 51, 61, 24, 60);
  for (const z of [50, 61]) { box(55, 8, z, 58, 12, z, 'quartz'); put(55, 13, z, 'gold'); put(55, 14, z, 'lampA'); clear(56, 13, z, 58, 20, z); }

  // ===== 7. 北の高台「王たちの間」（立つ高さ18） =====
  floor(21, 7, 96, 28, 17, (x, y, z) => z < 9 || z > 26 ? sand(x, y, z) : tile(x, y, z), 9); floor(21, 29, 62, 33, 17, (x, y, z) => sand(x, y, z), 9);
  for (let x = 21; x <= 96; x++) for (let z = 7; z <= 33; z++) { if (x > 62 && z > 28) continue; const rim = z === 33 || (z === 28 && x > 62) || x === 21 || (x === 62 && z > 28) || x === 96; box(x, 9, z, x, 16, z, rim ? ruin : 'rock'); if (rim) put(x, 17, z, 'trim'); }
  for (let x = 22; x <= 61; x++) if (!(x >= 47 && x <= 54)) put(x, 18, 33, 'quartzWall'); for (let x = 63; x < 84; x++) put(x, 18, 28, 'quartzWall');
  // 詰所からの坂、参道からの大階段
  for (let x = 8; x <= 20; x++) for (let z = 20; z <= 42; z++) if (x < 15 || z < 30) floor(x, z, x, z, 11, x > 9 && x < 14 ? tile : sand, 8);
  stairs(15, 22, E, 6, 12, 6, 'quartzStair', 'quartz'); clear(20, 18, 21, 22, 24, 28); lampPost(8, 12, 24); lampPost(8, 12, 36);
  floor(47, 39, 54, 46, 11, tile, 10); stairs(48, 39, N, 6, 12, 6, 'quartzStair', 'quartz', 8); for (const x of [47, 54]) { for (let i = 0; i < 6; i++) { box(x, 9, 39 - i, x, 12 + i, 39 - i, 'purp'); clear(x, 13 + i, 39 - i, x, 24, 39 - i); } put(x, 13, 39, 'gold'); put(x, 14, 39, 'lampA'); }
  // 広間: 太い柱の列と座った王の像。屋根は柱の上だけ残っている
  const F = { x0: 32, x1: 68, z0: 8, z1: 27 };
  for (let x = F.x0; x <= F.x1; x++) for (let z = F.z0; z <= F.z1; z++) {
    const ex = x === F.x0 || x === F.x1, ez = z === F.z0;
    if (z > 15 && z < 20) put(x, 17, z, z === 16 || z === 19 ? 'trim' : 'purp');
    for (let y = 18; y <= 27; y++) { const door = ex && z > 13 && z < 22 && y < 24, low = ex && z > 22 && y > 20; put(x, y, z, (ex || ez) && !door && !low ? (y === 27 || y === 24 ? 'trim' : ruin(x, y, z)) : 0); }
    if (z < 27 && noise(x / 5, 6, z / 5) < .5) { put(x, 28, z, (x - F.x0) % 6 === 0 ? 'trim' : 'quartz'); }
  }
  for (let x = 32; x <= 68; x += 6) for (const z of [26]) { box(x, 18, z, x + 1, 27, z + 1, (a, y) => y === 18 || y === 27 ? B.trim : B.column); }
  for (const x of [38, 56, 62]) box(x, 18, 22, x + 1, 27, 23, (a, y) => y === 18 || y === 27 ? B.trim : B.column);
  king(35, 18, 9, 'clothA'); king(47, 18, 9, 'clothA'); king(59, 18, 9, 'clothA');
  for (const x of [44, 56]) { put(x, 18, 10, 'purp'); put(x, 19, 10, 'fireA'); put(x, 18, 11, 'purp'); put(x, 19, 11, 'lampA'); }
  box(43, 18, 22, 45, 18, 23, 'calcite'); put(44, 19, 22, 'calcite'); box(66, 18, 23, 66, 19, 25, 'calcite'); for (const [x, z] of [[34, 24], [52, 25], [67, 12]]) { put(x, 18, z, 'gold'); put(x, 19, z, 'lampA'); }
  // 橋のたもと → 石の橋（幅8） → 3段目
  for (let z = 25; z <= 43; z++) for (let x = 83; x <= 92; x++) { const side = x === 83 || x === 92, y = z < 43 ? 17 : 16;
    if (z > 28) { for (let k = 8; k < 17; k++) { const m = (z - 29) % 9 - 4; if (Math.hypot(m, Math.max(0, k - 12)) > 3.4 || k > 15) put(x, k, z, ruin(x, k, z)); } }
    if (z < 43) { put(x, y, z, side ? 'trim' : (x + z) % 5 === 0 ? 'purp' : tile(x, y, z)); clear(x, 18, z, x, 26, z); if (side) put(x, 18, z, z % 6 === 0 ? 'purp' : 'quartzWall'); if (side && z % 6 === 0) put(x, 19, z, 'lampA'); } }
  for (let x = 84; x <= 91; x++) { for (let z = 43; z <= 45; z++) { box(x, 14, z, x, 16, z, z === 43 ? 'quartz' : 0); if (z === 43) { put(x, 17, z, 'quartzStair', N); clear(x, 18, z, x, 23, z); } } box(x, 13, 44, x, 16, 47, 'quartz'); clear(x, 17, 44, x, 22, 47); }
  for (const x of [83, 92]) clear(x, 14, 43, x, 22, 46);
  for (const [x, z] of [[72, 11], [79, 11], [72, 24]]) lampPost(x, 18, z); obelisk(76, 15, 18, 8); box(70, 18, 17, 72, 18, 17, 'calcite'); for (const [x, z] of [[24, 23], [24, 31], [42, 30], [58, 30]]) lampPost(x, 18, z); box(33, 18, 30, 36, 19, 30, 'calcite'); box(27, 18, 26, 28, 19, 27, 'calcite');

  // ===== 8. 南の竜の骨の谷（立つ高さ10） =====
  floor(8, 68, 21, 79, 11, sand, 9); floor(11, 67, 14, 69, 11, tile, 4); lampPost(9, 12, 77);
  for (let z = 72; z < 105; z++) for (let x = 20; x < 82; x++) {
    const d = Math.pow((x - 49) / 28, 4) + Math.pow((z - 88) / 14.5, 4) + sn(x, 2, z, 6) * .16; if (d >= 1) continue;
    box(x, 6, z, x, 8, z, 'rock'); put(x, 9, z, sand(x, 9, z)); clear(x, 10, z, x, 27, z);
  }
  floor(22, 73, 25, 78, 9, sand, 11); stairs(23, 73, WE, 6, 10, 2, 'quartzStair', 'quartz', 9);
  // 背骨とあばら。頭は東（中庭の口のほう）を向いている
  for (let x = 30; x <= 63; x++) { const y = 24 - Math.round(Math.pow((x - 47) / 9, 2)); box(x, y, 87, x, y, 88, 'bone'); if (x % 3 === 0) box(x, y + 1, 87, x, y + 2, 88, 'bone');
    if (x % 5 === 1 && x > 32 && x < 62) for (let a = 0; a <= 22; a++) { const t = a / 22 * Math.PI * .56, r = 11 - Math.abs(x - 47) * .22; for (const s of [-1, 1]) { const z = 87.5 + s * (.5 + Math.sin(t) * r), yy = y + 0 - (1 - Math.cos(t)) * (y - 9) * .84; box(x, Math.round(yy), Math.round(z - .5), x, Math.round(yy) - (a > 16 ? 1 : 0), Math.round(z - .5), 'bone'); } } }
  { const x = 65, y = 19; box(x, y, 85, x + 8, y + 5, 90, 'bone'); box(x + 6, y - 1, 86, x + 12, y + 2, 89, 'bone'); box(x + 2, y - 3, 86, x + 11, y - 3, 89, 'bone'); for (const z of [86, 89]) for (const a of [7, 9, 11]) put(x + a, y - 2, z, 'bone'); for (const z of [85, 90]) { box(x + 5, y + 2, z, x + 6, y + 3, z, 'ameGlow'); for (let k = 0; k < 6; k++) put(x + 1 - k, y + 5 + (k >> 1), z, 'bone'); } put(x + 12, y + 3, 87, 'bone'); put(x + 12, y + 3, 88, 'bone');
    box(x, 10, 86, x + 1, y - 1, 87, 'bone'); }
  // 地面の水晶の林（隠れる所）
  for (const [x, z, l, r, a, c] of [[36, 99, 11, 2, .1, -.15], [52, 100, 13, 2.4, -.05, -.2], [33, 78, 7, 1.4, .1, .1], [44, 76, 9, 1.8, 0, .15], [57, 76, 8, 1.5, .1, .1], [73, 97, 10, 2, -.15, -.1], [47, 93, 5, 1.2, .1, 0], [61, 94, 6, 1.3, -.1, 0], [40, 82, 4, 1, 0, 0]]) crystal(x, 9, z, l, r, a, c);
  // 参道から谷へ、谷から中庭へ
  floor(33, 66, 38, 70, 11, sand, 9); stairs(33, 72, N, 6, 10, 2, 'quartzStair', 'quartz', 9); clear(33, 10, 73, 38, 18, 76);
  floor(65, 80, 74, 92, 9, tile, 9); clear(65, 8, 74, 74, 16, 79); for (let x = 66; x <= 73; x++) for (let z = 74; z <= 81; z++) { box(x, 5, z, x, 6, z, 'rock'); put(x, 7, z, tile(x, 7, z)); clear(x, 8, z, x, 17, z); }
  stairs(66, 80, S, 8, 8, 2, 'quartzStair', 'quartz', 9); for (const x of [65, 74]) { box(x, 5, 76, x, 11, 81, 'purp'); put(x, 12, 78, 'gold'); put(x, 13, 78, 'lampA'); }
  // 青の橋のたもとへ上がる階段（中庭を通らない遠回り）
  floor(70, 87, 73, 93, 9, tile, 9); stairs(72, 91, E, 5, 10, 8, 'quartzStair', 'quartz', 8); clear(80, 18, 91, 84, 23, 95);
  for (const [x, z] of [[27, 74], [30, 97], [50, 82], [62, 84], [66, 96], [44, 98]]) lampPost(x, 10, z);
  box(54, 10, 90, 57, 11, 90, 'calcite'); box(38, 10, 90, 38, 11, 93, 'calcite'); box(42, 10, 79, 44, 10, 79, 'calcite');

  for (const [x, z] of [[75, 96], [76, 96], [75, 98], [74, 99]]) for (let y = 10; y < 13; y++) if (get(x, y, z) === 0) put(x, y, z, 'ame'); // 水晶のうらのくぼみ

  // ===== 9. 中庭の飾り =====
  for (const [x, z] of [[62, 43], [62, 68], [76, 34], [97, 34]]) { obelisk(x, z, 8, 9); }
  for (const [x, z, l] of [[68, 40, 6], [66, 70, 5], [61, 48, 4]]) crystal(x, 8, z, l, 1.2, .08, .05);
  for (const [x, z] of [[66, 50], [66, 61], [80, 36], [70, 45], [70, 66]]) lampPost(x, 8, z);
  box(63, 8, 55, 64, 9, 56, 'calcite'); box(67, 8, 37, 69, 8, 37, 'calcite');

  // ===== 10. 搬入口 =====
  pad(25, 13, 18, '王たちの間の前'); pad(27, 86, 10, '竜の骨の谷'); pad(31, 62, 12, '参道のわき');

  // ===== 11. 壁と床の小さな水晶、天井の水晶 =====
  for (let z = 2; z < D - 2; z++) for (let x = 2; x < 88; x++) for (let y = 8; y < 30; y++) if ([B.ame, B.rock, B.gravel, B.calcite].includes(get(x, y, z)) && get(x, y + 1, z) === 0 && hash(x, 77, z) < (get(x, y, z) === B.ame ? .3 : .035)) put(x, y + 1, z, 'cluster');
  for (let i = 0; i < 46; i++) { const x = 8 + Math.floor(hash(i, 1, 2) * 78), z = 6 + Math.floor(hash(i, 5, 9) * 100); if (Math.hypot(x - CX, z - CZ) < 22) continue; let y = H - 2; while (y > 24 && get(x, y, z) !== 0) y--; if (y > 28) crystal(x, y + 1, z, 3 + Math.floor(hash(i, 3, 3) * 6), .6 + hash(i, 4, 4) * 1.1, (hash(i, 6, 1) - .5) * .3, (hash(i, 7, 1) - .5) * .3, -1); }
  K.seal('deep');

  // ===== 12. 戦利品の置き場所 =====
  spot(27, 18, 22, 'own', 'own1'); spot(44, 18, 31, 'own', 'own2', 2); spot(31, 12, 58, 'own', 'own3', .4); spot(31, 10, 82, 'own', 'own4'); spot(35, 10, 95, 'own', 'own5', 1);
  spot(42, 18, 18, 'mid', 'kings', .5); spot(50.5, 18, 20, 'mid', 'kings'); spot(60, 18, 18, 'mid', 'kings', 1); spot(47, 18, 24, 'mid', 'kings');
  spot(47, 10, 88, 'mid', 'bones', 2); spot(57, 10, 87, 'mid', 'bones', 1); spot(64, 10, 90, 'mid', 'bones'); spot(52, 12, 56, 'mid', 'gate', .7);
  spot(73, 11, 48, 'center', 'center', .6); spot(77, 14, 60, 'center', 'center', 2.4); spot(82, 17, 50, 'center', 'center'); spot(80, 18, 20, 'center', 'center', 1); spot(68, 8, 56, 'center', 'center');
  M.loot.push({ x: 88, y: 21, z: 56, zone: 'top', group: 'top', yaw: -Math.PI / 2 });

  // ===== 13. 名前のついた場所 =====
  place('赤の墓守の間', '赤チームの出発地点。東・北・南に出口がある', 9, 12, 56, -90, 2, 12, 27, 56);
  place('参道の塔門', '真ん中はふさがっている。北か南の口を選んで通る', 30, 12, 60, -80, -8, 44, 29, 55);
  place('王たちの間', '高台の広間。柱と座った王の像で射線が切れる', 34, 18, 19, -80, -8, 50, 34, 18);
  place('石の橋', '高台からピラミッドの3段目へ。一番高い道', 87.5, 18, 26, 180, 0, 88, 24, 30);
  place('水晶の祭壇', '一番高い戦利品がある頂上。運び出すには段を下りる', 72, 11, 57, -86, -22, 88, 33, 56);
  place('沈んだ中庭', 'どの道も最後はここに出る。まわりから見下ろされる', 62, 8, 58, -90, -12, 64, 18, 46);
  place('竜の骨の谷', '低くて遠回りの道。あばら骨と水晶のかげを進む', 27, 10, 80, -112, -12, 48, 28, 88);
  progress(.6);
  return M;
}
if (node) module.exports = { build, M }; else root.BowLayer3 = build;
})(typeof window !== 'undefined' ? window : globalThis);
