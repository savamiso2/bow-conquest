// BowHeist 手作りマップ案「沈んだ宝物都」
// 赤側（x の小さい側）を座標で組み、点対称（180度回転）の位置へ同時に写す。乱数生成ではなく、毎回同じ形になる。
// ブラウザの試作と、あとでプラグインへ移すときの両方で使えるよう、描画とは切り離してある。
(function (root) {
'use strict';
const W = 176, D = 112, H = 48, CX = 87.5, CZ = 55.5, WATER = 8;
const E = 0, S = 1, WE = 2, N = 3; // 向き: 東(+x) 南(+z) 西(-x) 北(-z)。階段は「上っていく向き」
const DX = [1, 0, -1, 0], DZ = [0, 1, 0, -1];

// 形: cube slab topslab stair post fence lantern plant carpet chain vine banner liquid
// tex: [上, 横, 下]。mc は Minecraft で置きかえる時の候補
const DEFS = [
  ['air'],
  ['rock', 'cube', 'rock', { mc: 'tuff', step: 'stone' }],
  ['deep', 'cube', 'deep', { mc: 'deepslate', step: 'stone' }],
  ['moss', 'cube', ['moss', 'mossSide', 'rock'], { mc: 'moss_block', step: 'grass' }],
  ['dirt', 'cube', 'dirt', { mc: 'rooted_dirt', step: 'gravel' }],
  ['gravel', 'cube', 'gravel', { mc: 'gravel', step: 'gravel' }],
  ['lime', 'cube', 'lime', { mc: 'sandstone_bricks', step: 'stone' }],
  ['limeCrack', 'cube', 'limeCrack', { mc: 'end_stone_bricks', step: 'stone' }],
  ['limeMoss', 'cube', 'limeMoss', { mc: 'mossy_cobblestone', step: 'stone' }],
  ['smooth', 'cube', 'smooth', { mc: 'smooth_sandstone', step: 'stone' }],
  ['carved', 'cube', ['smooth', 'carved', 'smooth'], { mc: 'chiseled_sandstone', step: 'stone' }],
  ['column', 'cube', ['smooth', 'column', 'smooth'], { mc: 'quartz_pillar', step: 'stone' }],
  ['pave', 'cube', 'pave', { mc: 'polished_andesite', step: 'stone' }],
  ['paveOld', 'cube', 'paveOld', { mc: 'andesite', step: 'stone' }],
  ['mosaic', 'cube', 'mosaic', { mc: 'polished_diorite', step: 'stone' }],
  ['trim', 'cube', 'trim', { mc: 'gilded_blackstone', step: 'metal' }],
  ['gold', 'cube', 'gold', { mc: 'gold_block', step: 'metal' }],
  ['coins', 'slab', 'coins', { mc: 'raw_gold_block', step: 'coin' }],
  ['tileA', 'cube', 'tileA', { mc: 'red_nether_bricks', step: 'stone' }],
  ['tileB', 'cube', 'tileB', { mc: 'dark_prismarine', step: 'stone' }],
  ['wood', 'cube', 'wood', { mc: 'spruce_planks', step: 'wood' }],
  ['log', 'cube', ['logTop', 'log', 'logTop'], { mc: 'spruce_log', step: 'wood' }],
  ['clothA', 'cube', 'clothA', { mc: 'red_wool', step: 'cloth' }],
  ['clothB', 'cube', 'clothB', { mc: 'blue_wool', step: 'cloth' }],
  ['clothW', 'cube', 'clothW', { mc: 'white_wool', step: 'cloth' }],
  ['shelf', 'cube', ['wood', 'shelf', 'wood'], { mc: 'bookshelf', step: 'wood' }],
  ['crate', 'cube', 'crate', { mc: 'barrel', step: 'wood' }],
  ['iron', 'cube', 'iron', { mc: 'iron_block', step: 'metal' }],
  ['crypt', 'cube', 'crypt', { mc: 'deepslate_bricks', step: 'stone' }],
  ['cryptTile', 'cube', 'cryptTile', { mc: 'deepslate_tiles', step: 'stone' }],
  ['lampA', 'lantern', 'lampA', { mc: 'lantern', light: [0, 15] }],
  ['lampB', 'lantern', 'lampB', { mc: 'soul_lantern', light: [1, 15] }],
  ['fireA', 'cube', 'glowA', { mc: 'shroomlight', light: [0, 15], step: 'stone' }],
  ['fireB', 'cube', 'glowB', { mc: 'sea_lantern', light: [1, 15], step: 'stone' }],
  ['capA', 'cube', 'capA', { mc: 'red_mushroom_block', light: [0, 9], step: 'cloth' }],
  ['capB', 'cube', 'capB', { mc: 'warped_wart_block', light: [1, 9], step: 'cloth' }],
  ['stem', 'cube', 'stem', { mc: 'mushroom_stem', step: 'wood' }],
  ['leaf', 'cube', 'leaf', { mc: 'azalea_leaves', step: 'grass' }],
  ['fern', 'plant', 'fern', { mc: 'fern' }],
  ['flowerA', 'plant', 'flowerA', { mc: 'torchflower', light: [0, 5] }],
  ['flowerB', 'plant', 'flowerB', { mc: 'open_eyeblossom', light: [1, 5] }],
  ['vine', 'vine', 'vine', { mc: 'vine' }],
  ['bannerA', 'banner', 'bannerA', { mc: 'red_banner' }],
  ['bannerB', 'banner', 'bannerB', { mc: 'blue_banner' }],
  ['chain', 'chain', 'chain', { mc: 'chain' }],
  ['fence', 'fence', 'log', { mc: 'spruce_fence', step: 'wood' }],
  ['rail', 'post', 'smooth', { mc: 'sandstone_wall', step: 'stone' }],
  ['water', 'liquid', 'water', { mc: 'water' }],
  ['limeStair', 'stair', 'smooth', { mc: 'sandstone_stairs', step: 'stone' }],
  ['limeSlab', 'slab', 'smooth', { mc: 'sandstone_slab', step: 'stone' }],
  ['tileAStair', 'stair', 'tileA', { mc: 'red_nether_brick_stairs', step: 'stone' }],
  ['tileBStair', 'stair', 'tileB', { mc: 'dark_prismarine_stairs', step: 'stone' }],
  ['woodStair', 'stair', 'wood', { mc: 'spruce_stairs', step: 'wood' }],
  ['woodSlab', 'slab', 'wood', { mc: 'spruce_slab', step: 'wood' }],
  ['woodTop', 'topslab', 'wood', { mc: 'spruce_slab[type=top]', step: 'wood' }],
  ['cryptStair', 'stair', 'crypt', { mc: 'deepslate_brick_stairs', step: 'stone' }],
  ['rug', 'carpet', 'clothA', { mc: 'red_carpet', step: 'cloth' }],
  ['rugB', 'carpet', 'clothB', { mc: 'blue_carpet', step: 'cloth' }],
  ['padA', 'cube', ['padA', 'trim', 'trim'], { mc: 'red_glazed_terracotta', step: 'metal' }],
  ['padB', 'cube', ['padB', 'trim', 'trim'], { mc: 'blue_glazed_terracotta', step: 'metal' }],
  // 2層・3層だけで使う部品
  ['bone', 'cube', ['boneTop', 'bone', 'boneTop'], { step: 'stone' }],
  ['tuff', 'cube', 'tuff', { step: 'stone' }],
  ['tuffStair', 'stair', 'tuff', { step: 'stone' }],
  ['slate', 'cube', 'slate', { step: 'stone' }],
  ['copper', 'cube', 'copper', { step: 'metal' }],
  ['ore', 'cube', 'ore', { step: 'stone' }],
  ['dark', 'cube', 'dark', { step: 'wood' }],
  ['darkLog', 'cube', ['darkLog', 'darkLog', 'darkLog'], { step: 'wood' }],
  ['darkStair', 'stair', 'dark', { step: 'wood' }],
  ['darkSlab', 'slab', 'dark', { step: 'wood' }],
  ['darkFence', 'fence', 'darkLog', { step: 'wood' }],
  ['track', 'carpet', 'track', { step: 'metal' }],
  ['calcite', 'cube', 'calcite', { step: 'stone' }],
  ['quartz', 'cube', 'quartz', { step: 'stone' }],
  ['quartzStair', 'stair', 'quartz', { step: 'stone' }],
  ['quartzSlab', 'slab', 'quartz', { step: 'stone' }],
  ['quartzWall', 'post', 'calcite', { step: 'stone' }],
  ['purp', 'cube', 'purp', { step: 'stone' }],
  ['ame', 'cube', 'ame', { step: 'stone' }],
  ['ameGlow', 'cube', 'ameGlow', { light: [1, 13], step: 'stone' }],
  ['cluster', 'plant', 'cluster', {}],
  ['glass', 'cube', 'glass', { step: 'stone' }],
];
const B = {}, blocks = DEFS.map((d, i) => {
  B[d[0]] = i;
  const t = d[2], o = d[3] || {};
  return { id: i, name: d[0], shape: d[1] || 'none', tex: Array.isArray(t) ? t : [t, t, t], light: o.light, step: o.step || 'stone', mc: o.mc,
    opaque: d[1] === 'cube' && d[0] !== 'leaf' && d[0] !== 'glass' };
});
const swap = blocks.map(b => b.id);
for (const b of blocks) {
  let o = null;
  if (b.name === 'rug') o = 'rugB'; else if (b.name === 'rugB') o = 'rug';
  else if (/^(tile|cloth|lamp|fire|cap|flower|banner|pad)A/.test(b.name)) o = b.name.replace('A', 'B');
  else if (/^(tile|cloth|lamp|fire|cap|flower|banner|pad)B/.test(b.name)) o = b.name.replace('B', 'A');
  if (o && B[o] !== undefined) swap[b.id] = B[o];
}

const ids = new Uint8Array(W * D * H), meta = new Uint8Array(W * D * H);
const idx = (x, y, z) => x + W * (z + D * y);
const inside = (x, y, z) => x >= 0 && y >= 0 && z >= 0 && x < W && y < H && z < D;
const get = (x, y, z) => inside(x, y, z) ? ids[idx(x, y, z)] : (y >= H ? 0 : B.rock);
function raw(x, y, z, b, m) { if (inside(x, y, z)) { const i = idx(x, y, z); ids[i] = b; meta[i] = m || 0; } }
const turns = { stair: 1, vine: 1, banner: 1 };
/** 赤側に置き、点対称の位置にも置く。 */
function put(x, y, z, b, m = 0) {
  if (typeof b === 'string') b = B[b];
  raw(x, y, z, b, m);
  raw(W - 1 - x, y, D - 1 - z, swap[b], turns[blocks[b].shape] ? (m & 4) | ((m & 3) + 2) % 4 : m);
}
function box(x0, y0, z0, x1, y1, z1, b, m) {
  for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) put(x, y, z, typeof b === 'function' ? b(x, y, z) : b, m);
}
const clear = (x0, y0, z0, x1, y1, z1) => box(x0, y0, z0, x1, y1, z1, 0);

// ---- なめらかな揺らぎ（岩肌や苔だけに使う。種は固定）
function hash(x, y, z) { let h = Math.imul(x, 374761393) ^ Math.imul(y, 668265263) ^ Math.imul(z, 2147483647 - 1274126177); h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
const sm = t => t * t * (3 - 2 * t), lerp = (a, b, t) => a + (b - a) * t, clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const step = (a, b, v) => sm(clamp((v - a) / (b - a), 0, 1));
function noise(x, y, z) {
  const X = Math.floor(x), Y = Math.floor(y), Z = Math.floor(z), u = sm(x - X), v = sm(y - Y), w = sm(z - Z);
  const c = (i, j, k) => hash(X + i, Y + j, Z + k);
  return lerp(lerp(lerp(c(0, 0, 0), c(1, 0, 0), u), lerp(c(0, 1, 0), c(1, 1, 0), u), v), lerp(lerp(c(0, 0, 1), c(1, 0, 1), u), lerp(c(0, 1, 1), c(1, 1, 1), u), v), w);
}
/** 点対称にした揺らぎ（-1〜1）。 */
const sn = (x, y, z, s) => noise(x / s, y / s, z / s + s * 9) + noise((W - 1 - x) / s, y / s, (D - 1 - z) / s + s * 9) - 1;
/** 古びた石灰石。下ほど苔、ところどころ欠け。 */
const aged = (x, y, z) => { const r = hash(x, y, z), m = noise(x / 5, y / 5, z / 5); return m > .62 && r < .55 ? B.limeMoss : r > .9 ? B.limeCrack : B.lime; };
const paver = (x, y, z) => { const m = noise(x / 4, 7, z / 4); return m > .66 ? (hash(x, y, z) < .5 ? B.moss : B.paveOld) : hash(x, y, z) > .8 ? B.paveOld : B.pave; };

const loot = [], pads = [], places = [], glows = [], falls = [];
/** 人は通れて戦利品は通れない見えない壁（赤側だけ。青側は点対称）。 */
const voids = [];

function build(progress = () => {}) {
  ids.fill(0); meta.fill(0); loot.length = pads.length = places.length = falls.length = 0;

  // ===== 1. 洞窟 =====
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
    const ex = Math.abs((x - CX) / 87), ez = Math.abs((z - CZ) / 55);
    const e = Math.pow(ex, 3.4) + Math.pow(ez, 3.4) + sn(x, 0, z, 11) * .13;
    const r = Math.hypot(x - CX, z - CZ);
    let top = 45 - 13 * Math.pow(clamp(e, 0, 1), 2) + sn(x, 3, z, 9) * 3.5 + sn(x, 8, z, 4) * 1.6;
    if (sn(x, 30, z, 3) > .52 && r > 24) top -= 4 + 10 * (sn(x, 30, z, 3) - .52) * 3; // つらら石
    let ground = 11 + step(.74, 1.05, e) * 7 + (sn(x, 5, z, 6) > .42 ? 1 : 0);
    // 天井の穴（中央＝大、書庫と庭の上＝小）。ここから昼の光が落ちる
    const small = Math.min(Math.hypot(x - 64, z - 22), Math.hypot(W - 1 - x - 64, D - 1 - z - 22)) < 4.6 + sn(x, 2, z, 3) || Math.min(Math.hypot(x - 45, z - 88), Math.hypot(W - 1 - x - 45, D - 1 - z - 88)) < 3.6 + sn(x, 2, z, 3);
    const hole = small || r < 10 + sn(x, 2, z, 5) * 2.2;
    for (let y = 0; y < H; y++) {
      const wob = e + sn(x, y, z, 7) * .10;
      let b = 0;
      if (wob >= 1) b = 1; else if (y <= ground || y > top) b = 1;
      if (hole && y > 30) b = 0;
      if (b) {
        const n = noise(x / 6, y / 4, z / 6);
        b = y === Math.floor(ground) && wob < 1 ? (n > .42 ? B.moss : n > .3 ? B.gravel : B.rock) : n + (y - 14) * -.012 > .6 ? B.deep : B.rock;
        if (y > 30 && r < 20 && hash(x, y, z) < .5) b = B.moss;
      }
      raw(x, y, z, b);
    }
  }
  progress(.25);

  // ===== 2. 水 =====
  const basin = (x, z, bed) => { for (let y = bed; y < 30; y++) { const i = get(x, y, z); if (y === bed) raw(x, y, z, hash(x, y, z) < .3 ? B.gravel : B.deep); else if (y <= WATER) raw(x, y, z, B.water); else if (i) raw(x, y, z, 0); } };
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
    const r = Math.hypot(x - CX, z - CZ), ax = Math.abs(x - CX), wob = sn(x, 1, z, 5) * 1.5;
    const edge = get(x, 20, z) === 0 || r < 40;
    if (!edge) continue;
    if (r < 26) basin(x, z, 5);
    else if (ax < 12 + wob && z > 5 && z < D - 6) basin(x, z, 5);
  }
  // 南の庭の池（赤側の南＝青側の北）
  for (let z = 70; z < 104; z++) for (let x = 22; x < 78; x++) {
    const d = Math.pow((x - 58) / 21, 2) + Math.pow((z - 88) / 11.5, 2) + sn(x, 2, z, 6) * .28;
    if (d < 1.28 && get(x, 20, z) === 0) {
      const bed = d < 1 ? 5 : d < 1.12 ? 8 : 10;
      for (let y = bed; y < 20; y++) put(x, y, z, y === bed ? (hash(x, y, z) < .5 ? 'gravel' : 'moss') : y <= WATER ? 'water' : 0);
      for (let y = bed - 1; y > bed - 4; y--) put(x, y, z, 'dirt');
    }
  }
  // 堀の岸の石積みと、上がり口
  for (let z = 26; z < 86; z++) for (let x = 55; x < 88; x++) {
    const r = Math.hypot(x - CX, z - CZ);
    if (r >= 26 && r < 27.6 && Math.abs(x - CX) > 13) for (let y = 5; y <= 11; y++) put(x, y, z, y === 11 ? B.smooth : aged(x, y, z));
  }

  // 水から上がる石段（堀の北西・南西。落ちても戻れる）
  for (const z0 of [40, 69]) for (let i = 0; i < 5; i++) for (let z = z0; z < z0 + 3; z++) { const x = 66 - i, y = 8 + i - 1; for (let k = 5; k < Math.min(12, y + 1); k++) put(x, k, z, 'lime'); clear(x, y + 1, z, x, 16, z); if (i > 0 && y < 12) put(x, y, z, 'limeStair', WE); else if (i === 0) { put(x, 7, z, 'smooth'); put(x, 8, z, 'water'); } }

  // ===== 3. 中央：丸い宝物殿 =====
  const F = 13; // 床のブロックの高さ。立つ高さは 14
  for (let z = 36; z < 76; z++) for (let x = 68; x < 108; x++) {
    const dx = x - CX, dz = z - CZ, r = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
    if (r > 17.6) continue;
    const sect = Math.abs(((a / (Math.PI / 6)) % 1 + 1) % 1 - .5); // 30度ごと
    const door = Math.min(Math.abs(dx), Math.abs(dz)) < 3.6;
    // 基礎
    if (r <= 17) for (let y = 5; y < F; y++) raw(x, y, z, r > 15.6 ? aged(x, y, z) : (hash(x, y, z) < .2 ? B.deep : B.rock));
    if (r <= 17) raw(x, F, z, r > 15.9 ? B.smooth : r > 13.6 ? B.pave : Math.abs(r - 12.6) < .55 ? B.trim : Math.abs(r - 8) < .5 ? B.trim : (Math.floor(r) + Math.floor((a + Math.PI) / (Math.PI / 12))) % 2 ? B.mosaic : B.smooth);
    // 外の壁とアーチ
    if (r > 14.6 && r <= 16.1) {
      for (let y = F + 1; y <= 27; y++) {
        const arch = door ? y < 20 + (Math.min(Math.abs(dx), Math.abs(dz)) < 2.6 ? 1 : 0) : (sect < .3 && y > 15 && y < 20) || (sect < .2 && y === 20);
        const up = sect < .28 && y > 22 && y < 26;
        if (!arch && !up) raw(x, y, z, y === 21 ? B.carved : y === 27 ? B.trim : aged(x, y, z));
      }
    }
    // 2階の回廊（立つ高さ 21）
    if (r > 10.4 && r <= 14.6) { raw(x, 20, z, r < 11.4 ? B.trim : B.wood); if (r <= 11.4) raw(x, 21, z, B.rail); }
    // ドーム
    for (let y = 28; y < 38; y++) {
      const rr = Math.sqrt(Math.max(0, 16.2 * 16.2 - Math.pow((y - 27) * 1.35, 2)));
      if (r <= rr && r > rr - 2.1 && r > 7) {
        const broken = sn(x, y, z, 5) > .34 - (y - 28) * .035;
        if (!broken) raw(x, y, z, sect > .44 ? B.trim : y % 3 === 0 ? B.carved : aged(x, y, z));
      }
    }
  }
  // 内側の柱12本
  for (let i = 0; i < 12; i++) {
    const a = (i + .5) * Math.PI / 6, px = Math.round(CX + Math.cos(a) * 10.9 - .5), pz = Math.round(CZ + Math.sin(a) * 10.9 - .5);
    for (let y = F + 1; y <= 27; y++) for (let k = 0; k < 4; k++) raw(px + (k & 1), y, pz + (k >> 1), y === F + 1 || y === 19 || y === 27 ? B.carved : B.column);
  }
  // 中央の壇（3段）
  for (let z = 46; z < 66; z++) for (let x = 78; x < 98; x++) {
    const r = Math.hypot(x - CX, z - CZ);
    if (r < 6.2) raw(x, 14, z, r > 5.2 ? B.limeSlab : B.smooth);
    if (r < 4.4) raw(x, 15, z, r > 3.3 ? B.limeSlab : B.trim);
    if (r > 6.3 && r < 9.5 && hash(x, 3, z) < .13 && Math.min(Math.abs(x - CX), Math.abs(z - CZ)) > 3) put(x, 14, z, 'coins');
  }
  // 回廊へ上がる階段（北西と、点対称の南東）
  for (let i = 0; i < 7; i++) {
    const x = 76 + i, y = 14 + i;
    for (let z = 46; z <= 47; z++) { clear(x, y, z, x, Math.max(20, y), z); put(x, y, z, 'limeStair', E); for (let k = 14; k < y; k++) put(x, k, z, 'smooth'); for (let h = 1; h <= 4; h++) put(x, y + h, z, 0); }
  }
  box(83, 20, 45, 84, 20, 48, 'wood'); clear(83, 21, 46, 84, 23, 47); clear(75, 14, 46, 75, 16, 47);
  for (const [x, z] of [[82, 50], [82, 61]]) { put(x, 26, z, 'chain'); put(x, 25, z, 'chain'); put(x, 24, z, 'chain'); put(x, 23, z, 'lampA'); }
  for (const [x, z] of [[73, 50], [73, 61], [82, 41]]) { put(x, 14, z, 'carved'); put(x, 15, z, 'fireA'); }

  // 大橋（西と東）と、北・南の橋
  for (let x = 60; x <= 72; x++) for (let z = 52; z <= 59; z++) {
    const y = x < 64 ? 11 : x < 68 ? 12 : 13, side = z === 52 || z === 59;
    if (Math.hypot(x - CX, z - CZ) < 16) continue;
    for (let k = 5; k < y; k++) { const ar = Math.hypot(x - 66, (k - 6) * 1.1); if (ar > 4.2 || k > 11) put(x, k, z, aged(x, k, z)); }
    put(x, y, z, side ? 'smooth' : paver(x, y, z));
    clear(x, y + 1, z, x, y + 6, z);
    if (side) { put(x, y + 1, z, 'rail'); if (x % 4 === 0) { put(x, y + 1, z, 'carved'); put(x, y + 2, z, 'rail'); put(x, y + 3, z, 'lampA'); } }
    else if (x === 63 || x === 67) put(x, y + 1, z, 'limeStair', E);
  }

  // ===== 4. 大通り =====
  for (let x = 20; x < 62; x++) for (let z = 51; z <= 60; z++) {
    clear(x, 12, z, x, 19, z);
    box(x, 9, z, x, 10, z, 'rock');
    put(x, 11, z, z === 51 || z === 60 ? 'smooth' : z === 55 || z === 56 ? (x % 6 < 1 ? 'mosaic' : paver(x, 11, z)) : paver(x, 11, z));
  }
  // 折れた列柱
  [[24, 7], [30, 4], [36, 8], [57, 6]].forEach(([x, h]) => [[49, h], [61, h > 6 ? 3 : 7]].forEach(([z, k]) => {
    box(x, 11, z, x + 1, 11, z + 1, 'smooth'); clear(x, 12, z, x + 1, 20, z + 1);
    for (let y = 0; y < k; y++) for (let i = 0; i < 4; i++) if (y < k - 1 || hash(x + i, y, z) < .5) put(x + (i & 1), 12 + y, z + (i >> 1), y === 0 ? 'carved' : 'column');
    if (k >= 7) { box(x, 12 + k, z, x + 1, 12 + k, z + 1, 'carved'); put(x, 13 + k, z, 'lampA'); }
    else { put(x + 2, 12, z, 'column'); }
  }));
  // 広場と噴水（見通しを切る）
  for (let x = 38; x <= 55; x++) for (let z = 45; z <= 66; z++) {
    const r = Math.hypot(x - 46.5, z - 55.5);
    if (r > 10.6) continue;
    clear(x, 12, z, x, 20, z); box(x, 8, z, x, 10, z, 'rock');
    put(x, 11, z, Math.abs(r - 9.8) < .6 ? 'smooth' : Math.abs(r - 6) < .5 ? 'mosaic' : paver(x, 11, z));
    if (r < 4.1) { put(x, 11, z, 'smooth'); put(x, 12, z, r > 3.1 ? 'limeSlab' : 'smooth'); if (r > 1.6 && r <= 3.1) { put(x, 12, z, 'smooth'); } }
  }
  box(45, 13, 54, 48, 13, 57, 'carved'); box(46, 14, 55, 47, 18, 56, 'column'); box(45, 19, 54, 48, 19, 57, 'trim');
  box(46, 20, 55, 47, 20, 56, 'gold'); put(45, 20, 54, 'lampA'); put(48, 20, 57, 'lampA'); put(48, 20, 54, 'lampA'); put(45, 20, 57, 'lampA');
  // 広場の屋台と木箱（しゃがまず隠れられる高さ）
  const crates = (x, z, y = 12) => { put(x, y, z, 'crate'); put(x + 1, y, z, 'crate'); put(x, y + 1, z, 'crate'); put(x, y, z + 1, 'crate'); };
  crates(40, 47); crates(52, 64); crates(29, 52); crates(33, 58); crates(58, 52);
  const stall = (x, z, y, c) => { for (const [a, b] of [[0, 0], [4, 0], [0, 3], [4, 3]]) for (let k = 0; k < 3; k++) put(x + a, y + k, z + b, 'fence'); for (let a = -1; a <= 5; a++) for (let b = -1; b <= 4; b++) put(x + a, y + 3, z + b, (a + 9) % 2 ? c : 'clothW'); put(x + 1, y, z + 1, 'crate'); put(x + 3, y, z + 1, 'crate'); put(x + 2, y + 2, z + 1, 'lampA'); };
  stall(40, 62, 12, 'clothA');

  // ===== 5. 出発地点の砦 =====
  clear(5, 12, 44, 20, 24, 67);
  for (let x = 4; x <= 20; x++) for (let z = 44; z <= 67; z++) {
    box(x, 8, z, x, 10, z, 'rock');
    put(x, 11, z, x === 20 || z < 46 || z > 65 ? 'smooth' : paver(x, 11, z));
    const wall = x === 20 || z === 44 || z === 67 || x === 4;
    if (wall) for (let y = 12; y <= 19; y++) {
      const gate = (x === 20 && z >= 52 && z <= 59 && y < 18 + (z > 53 && z < 58 ? 1 : 0)) || ((z === 44 || z === 67) && x >= 11 && x <= 14 && y < 16);
      if (!gate) put(x, y, z, y === 19 ? ((x + z) % 2 ? 'smooth' : 0) : y === 17 ? 'carved' : aged(x, y, z));
    }
  }
  for (const [x, z] of [[18, 43], [18, 65]]) { for (let y = 11; y <= 24; y++) for (let a = 0; a < 4; a++) for (let b = 0; b < 4; b++) { const e = a === 0 || b === 0 || a === 3 || b === 3; if (e || y === 20) put(x + a, y, z + b, y === 24 ? ((a + b) % 2 ? 'smooth' : 0) : y === 20 || y === 11 ? 'trim' : aged(x + a, y, z + b)); } put(x + 1, 21, z + 1, 'fireA'); put(x + 1, 22, z + 3, 0); put(x + 1, 22, z, 0); put(x + 3, 22, z + 1, 0); put(x, 22, z + 1, 0); }
  for (const z of [48, 50, 61, 63]) for (let y = 0; y < 3; y++) put(21, 16 - y, z, 'bannerA', E | (y === 0 ? 0 : 0));
  for (const z of [49, 53, 58, 62]) for (let y = 0; y < 3; y++) put(5, 16 - y, z, 'bannerA', E);
  box(8, 11, 53, 14, 11, 58, 'trim'); box(9, 11, 54, 13, 11, 57, 'clothA');
  stall(7, 47, 12, 'clothA'); stall(7, 61, 12, 'clothA'); crates(16, 47); crates(16, 63);
  for (const [x, z] of [[17, 51], [17, 60]]) { put(x, 12, z, 'carved'); put(x, 13, z, 'rail'); put(x, 14, z, 'lampA'); }

  // ===== 6. 北の高台：廃れた街（立つ高さ 18） =====
  for (let x = 20; x <= 76; x++) for (let z = 7; z <= 37; z++) {
    if (get(x, 19, z) !== 0 && get(x, 24, z) !== 0 && x < 50) continue;
    const edge = z === 37 || x === 76 || (x === 20);
    for (let y = 9; y <= 17; y++) put(x, y, z, edge ? (y === 17 ? 'smooth' : aged(x, y, z)) : y === 17 ? paver(x, y, z) : 'rock');
    for (let y = 18; y <= 25; y++) if (get(x, y, z)) put(x, y, z, 0);
    if (edge && x > 20) put(x, 18, z, 'rail');
  }
  // 高台の下の壁に、飾りの盲アーチ
  for (let x = 24; x < 74; x += 7) if (!(x > 40 && x < 52)) for (let a = 0; a < 4; a++) for (let y = 12; y < 16; y++) if (y < 15 || (a > 0 && a < 3)) { put(x + a, y, 37, 0); put(x + a, y, 36, 'crypt'); }
  for (let x = 25; x < 74; x += 14) if (!(x > 40 && x < 52)) put(x + 1, 12, 37, 'lampA');
  // 砦から上がる坂（幅5）と、広場から上がる大階段（幅6）
  const stairsE = (x0, z0, z1, y0, n) => { for (let i = 0; i < n; i++) for (let z = z0; z <= z1; z++) { box(x0 + i, 9, z, x0 + i, y0 + i - 1, z, 'lime'); put(x0 + i, y0 + i, z, 'limeStair', E); clear(x0 + i, y0 + i + 1, z, x0 + i, y0 + i + 5, z); } };
  clear(8, 12, 21, 19, 19, 43); for (let x = 7; x <= 19; x++) for (let z = 20; z <= 43; z++) { if (get(x, 11, z)) put(x, 11, z, paver(x, 11, z)); box(x, 9, z, x, 10, z, 'rock'); }
  stairsE(15, 23, 27, 12, 6); for (let i = 0; i < 6; i++) for (const z of [22, 28]) { box(15 + i, 11, z, 15 + i, 12 + i, z, 'smooth'); put(15 + i, 13 + i, z, 'rail'); }
  clear(20, 18, 23, 21, 22, 27);
  for (let i = 0; i < 6; i++) for (let x = 43; x <= 50; x++) { const z = 43 - i, y = 12 + i; box(x, 9, z, x, y - 1, z, 'lime'); if (x === 43 || x === 50) { put(x, y, z, 'smooth'); put(x, y + 1, z, i % 5 === 0 ? 'carved' : 'rail'); if (i % 5 === 0) put(x, y + 2, z, 'lampA'); } else put(x, y, z, 'limeStair', N); clear(x, y + (x === 43 || x === 50 ? 3 : 1), z, x, y + 7, z); }
  clear(44, 18, 37, 49, 22, 37); box(43, 11, 44, 50, 11, 46, paver);
  // 家（壊れた屋根）
  const house = (x0, z0, x1, z1, y, h, door, seed) => {
    for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
      put(x, y - 1, z, 'wood');
      const ex = x === x0 || x === x1, ez = z === z0 || z === z1, cor = ex && ez;
      for (let k = 0; k < h; k++) {
        const win = k === 2 && ((ex && (z - z0) % 4 === 2) || (ez && (x - x0) % 4 === 2));
        const isDoor = door.some(([dx, dz]) => Math.abs(x - dx) <= 1 && Math.abs(z - dz) <= 1 && k < 3) && !cor;
        if (cor) put(x, y + k, z, 'log'); else if ((ex || ez) && !isDoor && !win) put(x, y + k, z, k === h - 1 ? 'wood' : k === 0 ? aged(x, k, z) : 'clothW'); else put(x, y + k, z, 0);
        if (cor && k === h - 1) continue;
      }
      // 切妻屋根
      const half = (z1 - z0) / 2, k = Math.floor(half + 1 - Math.abs(z - (z0 + z1) / 2));
      const hole = noise(x / 3 + seed, 1, z / 3) > .62;
      if (!hole) { put(x, y + h + k - 1, z, Math.abs(z - (z0 + z1) / 2) < 1 ? 'tileA' : 'tileAStair', z < (z0 + z1) / 2 ? S : N); if (ex) for (let j = h; j < h + k - 1; j++) put(x, y + j, z, 'wood'); }
    }
    put(x0 + 2, y + h - 1, z0 + 2, 'lampA');
  };
  house(39, 9, 48, 17, 18, 5, [[44, 17]], 1);
  house(26, 29, 35, 35, 18, 4, [[31, 29]], 5);
  box(41, 18, 10, 45, 18, 10, 'shelf'); put(41, 19, 10, 'shelf'); crates(46, 14, 18); crates(27, 33, 18); put(33, 18, 34, 'crate');
  stall(38, 30, 18, 'clothA'); crates(24, 20, 18); crates(37, 22, 18); crates(48, 27, 18);
  for (const [x, z] of [[24, 22], [34, 26], [43, 21], [50, 29]]) { put(x, 18, z, 'carved'); put(x, 19, z, 'fence'); put(x, 20, z, 'fence'); put(x, 21, z, 'lampA'); }
  // 鐘楼
  for (let y = 18; y <= 34; y++) for (let x = 29; x <= 35; x++) for (let z = 9; z <= 15; z++) {
    const e = x === 29 || x === 35 || z === 9 || z === 15, c = (x === 29 || x === 35) && (z === 9 || z === 15);
    let b = 0;
    if (e) b = y === 27 || y === 33 ? B.trim : aged(x, y, z);
    if (y >= 29 && y <= 32 && !c) b = y === 29 && e ? B.rail : 0;
    if (y < 21 && z === 15 && x >= 31 && x <= 33) b = 0;
    if (e && !c && (y === 23 || y === 24) && (x === 32 || z === 12)) b = 0;
    if (y === 34) b = B.tileA;
    put(x, y, z, b);
  }
  box(30, 35, 10, 34, 35, 14, 'tileA'); box(31, 36, 11, 33, 36, 13, 'tileA'); put(32, 37, 12, 'gold');
  { // 塔の中の回り階段（人だけが上れる幅1）
    const ring = []; for (let i = 30; i <= 33; i++) ring.push([i, 14, E]); for (let i = 14; i >= 11; i--) ring.push([34, i, N]); for (let i = 34; i >= 31; i--) ring.push([i, 10, WE]); for (let i = 10; i <= 13; i++) ring.push([30, i, S]);
    let y = 18, k = 3; while (y < 28) { const [x, z, f] = ring[(k++) % 16]; const corner = (x === 30 || x === 34) && (z === 10 || z === 14); if (corner) put(x, y - 1, z, 'wood'); else put(x, y++, z, 'woodStair', f); }
    for (let x = 30; x <= 34; x++) for (let z = 10; z <= 14; z++) if (!(x === 30 && z < 14)) put(x, 28, z, 'woodSlab'); // 北西の隅は上り口
    put(32, 33, 12, 'chain'); box(31, 31, 11, 33, 32, 13, 'gold'); box(31, 31, 11, 33, 31, 13, 'trim'); put(32, 30, 12, 'chain');
  }

  // ===== 7. 大書庫 =====
  const L = { x0: 52, x1: 74, z0: 10, z1: 34 };
  for (let x = L.x0; x <= L.x1; x++) for (let z = L.z0; z <= L.z1; z++) {
    const ex = x === L.x0 || x === L.x1, ez = z === L.z0 || z === L.z1, but = (ex && (z - L.z0) % 6 === 0) || (ez && (x - L.x0) % 5 === 0);
    put(x, 17, z, ex || ez ? 'smooth' : z >= 20 && z <= 25 ? (z === 20 || z === 25 ? 'trim' : 'mosaic') : 'wood');
    for (let y = 18; y <= 31; y++) {
      let b = 0;
      if (ex || ez) {
        b = but ? (y === 18 || y === 25 || y === 31 ? B.carved : B.column) : y === 25 || y === 31 ? B.carved : aged(x, y, z);
        const door = ex && z >= 20 && z <= 25 && y < 23 + (z > 20 && z < 25 ? 1 : 0), dS = z === L.z1 && x >= 62 && x <= 65 && y < 22;
        if (door || dS) b = 0;
        else if (!but && y > 26 && y < 31 && ((ex && (z - L.z0) % 6 !== 1 && (z - L.z0) % 6 !== 5) || (ez && (x - L.x0) % 5 !== 1 && (x - L.x0) % 5 !== 4))) b = 0;
      }
      put(x, y, z, b);
    }
    // 屋根: 真ん中が高い切妻、東寄りが崩れている
    const k = Math.floor((Math.min(z - L.z0, L.z1 - z)) / 2.4), hole = Math.hypot(x - 64, z - 22) < 5 + noise(x / 2, 3, z / 2) * 2.5;
    if (!hole) { put(x, 32 + k, z, 'tileA'); if (ex) for (let j = 32; j < 32 + k; j++) put(x, j, z, aged(x, j, z)); if ((x - L.x0) % 5 === 0 && k > 0) put(x, 31 + k, z, 'log'); }
    else if (hash(x, 9, z) < .12) put(x, 18, z, 'limeSlab');
  }
  // 中2階（立つ高さ 24）: 北と南の壁ぞい
  for (let x = 53; x <= 73; x++) for (const [za, zb] of [[11, 14], [30, 33]]) for (let z = za; z <= zb; z++) { put(x, 23, z, 'wood'); const inner = z === (za === 11 ? 14 : 30); if (inner) put(x, 24, z, 'fence'); if (inner && (x - 52) % 5 === 0) box(x, 18, z, x, 22, z, 'log'); }
  // 本棚の列（通路は幅3以上）
  for (const x of [56, 60, 67, 71]) for (const [za, zb] of [[13, 17], [28, 31]]) box(x, 18, za, x, 21, zb, (a, y, c) => hash(a, y, c) < .1 ? 0 : B.shelf);
  for (let x = 54; x <= 72; x++) if (!(x > 61 && x < 66)) for (const z of [11, 33]) for (let y = 24; y < 27; y++) if ((x - 52) % 5 && hash(x, y, z) > .15) put(x, y, z === 33 ? 33 : 11, 'shelf');
  for (let i = 0; i < 6; i++) for (let w = 0; w < 2; w++) { const x = 72 - i, z = 15 + w; clear(x, 18, z, x, 27, z); put(x, 18 + i, z, 'woodStair', WE); for (let y = 18; y < 18 + i; y++) put(x, y, z, 'wood'); }
  clear(66, 23, 15, 66, 26, 16); box(63, 23, 13, 66, 23, 16, 'wood'); clear(66, 24, 14, 66, 24, 16); put(63, 24, 14, 'fence'); put(63, 24, 15, 'fence'); put(63, 24, 16, 'fence'); put(64, 24, 16, 'fence'); put(65, 24, 16, 'fence'); clear(64, 24, 14, 65, 24, 15);
  // 西の扉の上をわたる回廊で、北と南の中2階をつなぐ
  for (let z = 15; z <= 29; z++) { put(53, 23, z, 'wood'); put(54, 23, z, 'wood'); put(54, 24, z, 'fence'); clear(53, 24, z, 53, 26, z); }
  clear(53, 24, 14, 53, 26, 14); clear(53, 24, 30, 53, 26, 30);
  for (const x of [57, 70]) { for (let y = 30; y > 26; y--) put(x, y, 22, 'chain'); put(x, 26, 22, 'lampA'); put(x, 31, 22, 'log'); }
  for (const [x, z] of [[54, 19], [54, 26], [72, 19], [72, 26], [58, 12], [68, 32], [62, 32]]) { put(x, 18, z, 'carved'); put(x, 19, z, 'lampA'); }
  box(57, 18, 27, 59, 18, 27, 'woodTop'); put(58, 19, 27, 'lampA');
  // 書庫の南の出口から大通りへ（幅3の階段）
  clear(61, 18, 35, 66, 22, 37); for (let i = 0; i < 6; i++) for (let z = 38; z <= 40; z++) { const x = 61 - i, y = 17 - i; clear(x, 12, z, x, 22, z); box(x, 9, z, x, y - 1, z, 'lime'); put(x, y, z, 'limeStair', E); if (z === 40) { put(x, y + 1, z + 0, 0); } }
  box(62, 9, 38, 66, 17, 40, 'lime'); box(62, 17, 38, 66, 17, 40, 'smooth'); for (let x = 62; x <= 66; x++) put(x, 18, 41 - 1, 'rail'); clear(62, 18, 38, 65, 22, 39); put(66, 18, 38, 'rail'); put(66, 18, 39, 'rail'); put(66, 19, 40, 'lampA');
  clear(52, 12, 38, 55, 17, 45); box(52, 11, 38, 58, 11, 50, paver);

  // ===== 8. 水道橋と、北の水門（赤の北＝青の南） =====
  for (let x = 75; x <= 95; x++) for (let z = 19; z <= 26; z++) {
    const side = z === 19 || z === 26;
    for (let y = 5; y < 17; y++) { const m = ((x - 75) % 10) - 5, open = Math.hypot(m, Math.max(0, y - 11) * 1.0) < 3.6 && y < 16; if (!open && (z < 22 || z > 23 || y > 14)) put(x, y, z, aged(x, y, z)); }
    put(x, 17, z, side ? 'smooth' : paver(x, 17, z)); clear(x, 18, z, x, 25, z); if (side) put(x, 18, z, x % 5 === 0 ? 'carved' : 'rail'); if (side && x % 10 === 0) { put(x, 19, z, 'rail'); put(x, 20, z, 'lampA'); }
  }
  clear(74, 18, 20, 77, 22, 25);
  // 水門の塔（幅広。ここで南へ折れて中央へ下りる）
  for (let z = 27; z <= 39; z++) for (let x = 82; x <= 93; x++) {
    const side = x === 82 || x === 93, y = z < 29 ? 17 : z < 33 ? 17 - (z - 28) : 13;
    for (let k = 5; k < y; k++) { const open = Math.hypot((z - 35) * 1, Math.max(0, k - 9)) < 3 && k < 12; if (!open) put(x, k, z, aged(x, k, z)); }
    if (Math.hypot(x - CX, z - CZ) < 16.2) continue;
    clear(x, y + 1, z, x, 25, z);
    if (z >= 29 && z < 33 && !side) { put(x, y, z, 'lime'); put(x, y + 1, z, 'limeStair', N); } else put(x, y, z, side ? 'smooth' : paver(x, y, z));
    if (side) { box(x, y + 1, z, x, y + (z >= 29 && z < 33 ? 2 : 1), z, 'rail'); if (z === 34 || z === 38) { put(x, y + 1, z, 'carved'); put(x, y + 2, z, 'lampA'); } }
  }
  clear(83, 18, 26, 92, 22, 28);
  for (const x of [80, 94]) for (let y = 17; y <= 29; y++) for (let a = 0; a < 3; a++) for (let c = 0; c < 3; c++) if (y < 27 || (a + c) % 2 === 0) put(x + a - (x === 94 ? 1 : 0), y, 14 + c, y === 26 ? 'trim' : aged(x + a, y, 14 + c));
  for (let x = 78; x <= 97; x++) for (let z = 14; z <= 16; z++) for (let y = 5; y <= 17; y++) if (y > 12 || Math.abs(x - CX) > 4) put(x, y, z, y === 17 ? 'smooth' : aged(x, y, z)); else if (z === 15) put(x, y, z, y <= WATER ? 'water' : y > 9 ? 'iron' : 0);
  clear(84, 18, 17, 91, 21, 19); box(83, 17, 17, 92, 17, 18, paver); for (let x = 78; x <= 97; x++) if (x < 80 || (x > 82 && x < 93)) put(x, 18, 14, 'rail');

  // ===== 9. 南の庭と沈んだ市場 =====
  const pier = (x0, z0, x1, z1) => { for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) { put(x, 11, z, 'wood'); clear(x, 12, z, x, 17, z); if (get(x, 8, z) === B.water && ((x + z * 3) % 7 === 0)) box(x, 5, z, x, 10, z, 'log'); } };
  pier(30, 78, 80, 81); pier(46, 82, 49, 97); pier(60, 82, 63, 94); pier(50, 90, 59, 93); pier(26, 78, 30, 90);
  // 桟橋から南の水門の通りへ上がる（青側の階段の下に合流）
  for (let i = 0; i < 2; i++) for (let z = 78; z <= 81; z++) { put(80 + i, 11 + i, z, 'wood'); put(80 + i, 12 + i, z, 'woodStair', E); clear(80 + i, 13 + i, z, 80 + i, 17 + i, z); }
  for (let z = 78; z <= 81; z++) { box(82, 5, z, 82, 13, z, 'smooth'); clear(82, 14, z, 82, 18, z); }
  for (const [x, z] of [[33, 78], [41, 81], [55, 78], [69, 81], [46, 97], [63, 94], [49, 86]]) { put(x, 12, z, 'fence'); put(x, 13, z, 'fence'); put(x, 14, z, 'lampA'); }
  stall(52, 83, 12, 'clothA'); box(51, 11, 82, 58, 11, 88, 'wood'); clear(51, 12, 82, 51, 14, 88); pier(64, 82, 72, 87); stall(66, 83, 12, 'clothA'); crates(47, 94); crates(61, 91); crates(38, 79); crates(74, 79);
  // 光る大きなきのこ
  const shroom = (x, z, h, r) => { let y = 11; while (y > 4 && !blocks[get(x, y, z)].opaque) y--; for (let k = 1; k <= h; k++) { put(x, y + k, z, 'stem'); if (r > 3) { put(x + 1, y + k, z, 'stem'); put(x, y + k, z + 1, 'stem'); put(x + 1, y + k, z + 1, 'stem'); } }
    for (let a = -r; a <= r; a++) for (let c = -r; c <= r; c++) for (let k = 0; k < 3; k++) { const d = Math.hypot(a, c) + k * 1.4 * (r / 4); if (d <= r + .2 && (k > 0 || d > r - 1.3)) put(x + a, y + h + k, z + c, 'capA'); } };
  shroom(37, 88, 12, 5); shroom(72, 94, 10, 4); shroom(55, 99, 8, 3); shroom(28, 97, 9, 4); shroom(68, 74, 7, 3); shroom(42, 101, 6, 2); shroom(76, 88, 13, 4); shroom(34, 71, 6, 2);
  // 沈んだ像と倒れた柱
  box(56, 6, 95, 65, 7, 96, 'column'); box(40, 6, 85, 41, 9, 86, 'column'); put(40, 10, 85, 'column'); box(66, 6, 90, 68, 9, 92, 'limeMoss');

  // ===== 10. 地下墓地（人だけの近道。幅1の入口で大物は通れない） =====
  const rooms = [[32, 68, 78, 70, 2], [36, 66, 42, 72, 3], [54, 65, 62, 73, 3], [74, 66, 80, 70, 2], [77, 58, 80, 66, 2], [77, 53, 84, 58, 3]];
  for (const [x0, z0, x1, z1, h] of rooms) box(x0 - 1, 1, z0 - 1, x1 + 1, 2 + h, z1 + 1, (x, y, z) => hash(x, y, z) < .25 ? B.cryptTile : B.crypt);
  for (const [x0, z0, x1, z1, h] of rooms) { box(x0, 1, z0, x1, 1, z1, 'cryptTile'); clear(x0, 2, z0, x1, 1 + h, z1); }
  for (const x of [34, 48, 68]) { box(x, 2, 68, x, 3, 70, 'crypt'); clear(x, 2, 69, x, 3, 69); }
  for (const [x, z] of [[37, 67], [41, 71], [55, 66], [61, 72], [75, 67], [78, 60]]) put(x, 2, z, 'lampA');
  for (const [x, z] of [[58, 66], [56, 72], [39, 66]]) { box(x, 2, z, x + 1, 2, z, 'smooth'); }
  box(57, 2, 68, 59, 2, 68, 'carved');
  // 入口: 砦の南から下りる
  for (let i = 0; i < 10; i++) for (let z = 68; z <= 70; z++) { const x = 22 + i, y = 11 - i; box(x, Math.max(1, y - 1), z, x, y, z, 'crypt'); if (y > 1) put(x, y, z, 'cryptStair', WE); clear(x, y + 1, z, x, i > 5 ? y + 3 : 15, z); for (const s of [67, 71]) box(x, Math.max(1, y - 1), s, x, 12, s, aged); }
  box(30, 2, 68, 31, 3, 70, 0); box(30, 1, 68, 31, 1, 70, 'cryptTile'); box(28, 13, 67, 28, 15, 71, 'lime'); box(28, 12, 68, 31, 12, 70, 'smooth'); put(28, 16, 69, 'fireA'); put(27, 13, 67, 'lampA'); put(27, 13, 71, 'lampA');
  // 出口: 宝物殿の床へ上がる幅1の階段（壇の横）
  
  { let x = 78, y = 2; const zz = 61; box(77, 1, 59, 81, 1, 62, 'cryptTile');
    // 折り返し階段: 東へ7段、戻って5段
    clear(78, 2, 61, 86, 4, 61);
    for (let i = 0; i < 6; i++) { put(79 + i, 2 + i, zz, 'cryptStair', E); for (let k = 1; k <= 3; k++) put(79 + i, 2 + i + k, zz, 0); }
    put(85, 7, zz, 'cryptTile'); put(85, 7, zz + 1, 'cryptTile'); clear(85, 8, zz, 85, 10, zz + 1);
    for (let i = 0; i < 6; i++) { put(84 - i, 8 + i, zz + 1, 'cryptStair', WE); for (let k = 1; k <= 3; k++) put(84 - i, 8 + i + k, zz + 1, 0); }
    clear(78, 14, zz + 1, 78, 16, zz + 1); put(80, 14, 63, 'rail'); put(81, 14, 63, 'rail'); put(82, 14, 63, 'rail'); put(83, 14, 63, 'rail'); put(80, 14, 61, 'rail'); put(81, 14, 61, 'rail');
    put(86, 8, 61, 'lampA'); }

  // ===== 11. 搬入口の候補（各チーム3か所） =====
  const pad = (x, z, y, name) => { box(x - 1, y - 1, z - 1, x + 3, y - 1, z + 3, 'smooth'); box(x, y - 1, z, x + 2, y - 1, z + 2, 'padA'); clear(x - 1, y, z - 1, x + 3, y + 4, z + 3); for (const [a, c] of [[-1, -1], [3, -1], [-1, 3], [3, 3]]) { put(x + a, y, z + c, 'trim'); put(x + a, y + 1, z + c, 'lampA'); }
    pads.push({ team: 'red', x: x + 1.5, y, z: z + 1.5, name }, { team: 'blue', x: W - x - 1.5, y, z: D - z - 1.5, name }); };
  pad(22, 14, 18, '鐘楼の下'); pad(27, 84, 12, '市場の桟橋'); pad(37, 67, 12, '広場の南');
  clear(12, 12, 68, 15, 16, 78); for (let z = 67; z < 80; z++) for (let x = 10; x <= 21; x++) if (get(x, 14, z) === 0 || z < 74) { box(x, 9, z, x, 11, z, 'rock'); put(x, 11, z, paver(x, 11, z)); if (get(x, 12, z) && x > 10 && x < 17) clear(x, 12, z, x, 16, z); }
  for (let z = 74; z <= 80; z++) for (let x = 12; x <= 30; x++) { clear(x, 12, z, x, 17, z); box(x, 8, z, x, 10, z, 'rock'); put(x, 11, z, x > 25 && z > 77 ? 'wood' : paver(x, 11, z)); }
  for (let z = 61; z <= 78; z++) for (let x = 43; x <= 46; x++) { if (z > 65) { clear(x, 12, z, x, 16, z); box(x, 6, z, x, 10, z, 'dirt'); put(x, 11, z, paver(x, 11, z)); } }

  // ===== 12. 植物・つた・滝 =====
  const plantable = [B.moss, B.dirt];
  for (let z = 1; z < D - 1; z++) for (let x = 1; x < 88; x++) for (let y = 6; y < 30; y++) {
    if (!plantable.includes(get(x, y, z)) || get(x, y + 1, z) !== 0) continue;
    const h = hash(x, 77, z); if (h < .22) put(x, y + 1, z, 'fern'); else if (h < .27) put(x, y + 1, z, 'flowerA'); else if (h > .985 && y < 14) put(x, y + 1, z, 'leaf');
  }
  for (let z = 2; z < D - 2; z++) for (let x = 2; x < 88; x++) for (let y = 40; y > 13; y--) {
    if (get(x, y, z) !== 0 || hash(x, y * 0 + 5, z) > .16) continue;
    for (let f = 0; f < 4; f++) { const b = get(x + DX[f], y, z + DZ[f]); if ((b === B.limeMoss || (b === B.rock && hash(x, 6, z) < .5)) && hash(x, y, z) < .3) { const len = 2 + Math.floor(hash(z, y, x) * 5); for (let k = 0; k < len && get(x, y - k, z) === 0 && y - k > 12; k++) put(x, y - k, z, 'vine', f); y -= len; break; } }
  }
  // 天井から下がる光る房
  for (let i = 0; i < 90; i++) {
    const x = 6 + Math.floor(hash(i, 1, 2) * 80), z = 6 + Math.floor(hash(i, 5, 9) * 100); let y = H - 1; if (Math.hypot(x - CX, z - CZ) < 22) continue;
    while (y > 24 && get(x, y, z) !== 0) y--; if (y <= 26 || y >= 46 || get(x, y + 1, z) === 0) continue;
    const len = 1 + Math.floor(hash(i, 3, 3) * 5); let k = 0; for (; k < len && get(x, y - k, z) === 0; k++) put(x, y - k, z, 'chain'); if (get(x, y - k, z) === 0) put(x, y - k, z, i % 3 ? 'capA' : 'lampA');
  }
  // 外周は必ず岩でふさぐ（外が見えないように）
  for (let y = 0; y < H; y++) { for (let x = 0; x < W; x++) for (const z of [0, 1, D - 2, D - 1]) if (!blocks[get(x, y, z)].opaque && y < 47) raw(x, y, z, B.rock); for (let z = 0; z < D; z++) for (const x of [0, 1, W - 2, W - 1]) if (!blocks[get(x, y, z)].opaque && y < 47) raw(x, y, z, B.rock); }
  // 滝（水路の奥）
  falls.push({ x: 87.5, z: 6.2, w: 9, y0: 9, y1: 33 }, { x: 87.5, z: D - 6.2, w: 9, y0: 9, y1: 33 });

  // ===== 13. 戦利品の置き場所 =====
  const spot = (x, y, z, zone, yaw = 0) => { loot.push({ x, y, z, zone, yaw }, { x: W - x, y, z: D - z, zone, yaw: yaw + Math.PI }); };
  // 自陣寄り
  spot(31, 18, 32, 'own'); spot(43.5, 18, 13, 'own', 1); spot(26, 12, 56, 'own', .4); spot(35, 12, 80, 'own'); spot(49, 18, 24, 'own', 2);
  // 中間
  spot(58, 18, 18.5, 'mid', .5); spot(64, 18, 23, 'mid'); spot(70, 18, 28, 'mid', 1); spot(64, 18, 31.5, 'mid'); spot(48, 12, 92, 'mid', 2); spot(61.5, 12, 87, 'mid', 1); spot(69, 12, 80, 'mid'); spot(53, 12, 57, 'mid', .7);
  // 中央
  spot(80.5, 14, 52.5, 'center', .6); spot(80.5, 14, 58.5, 'center', 2.4); spot(87, 14, 44, 'center', 0); spot(76, 14, 57, 'center', 1.57); spot(87.9, 18, 22, 'center', 0);
  loot.push({ x: 88, y: 16, z: 56, zone: 'top', yaw: -Math.PI / 2 });

  // ===== 14. 名前のついた場所（見て回る用。視点の位置つき） =====
  const P = (name, note, x, y, z, yaw, pitch, lx, ly, lz) => places.push({ name, note, x, y, z, yaw, pitch, lx, ly, lz });
  P('赤の砦', '赤チームの出発地点。東の大門のほか、北と南にも出口がある', 11.5, 12, 56, -90, 4, 12, 27, 56);
  P('大通り', '一番近いが、両側の高台から見下ろされる道', 24.5, 12, 57.5, -88, -2, 32, 24, 56);
  P('噴水の広場', '見通しを切る噴水。北の大階段で高台へ、南の道で市場へ', 39.5, 12, 60, -128, -6, 47, 25, 56);
  P('廃れた街', '高台の回り道。家と鐘楼で射線が切れる', 22.5, 18, 25, -88, -4, 31, 40, 24);
  P('大書庫', '中間の戦利品が集まる建物。中2階から見下ろせる', 53.6, 18, 23, -90, -10, 63, 38, 22);
  P('水門の橋', '書庫から水路をわたり、中央の北口へ下りる', 77.5, 18, 22.5, -100, 2, 86, 31, 21);
  P('宝物殿', '一番高い戦利品がある中央。2階の回廊は弓に有利', 74.2, 14, 57.5, -84, -16, 88, 41, 56);
  P('沈んだ市場', '桟橋の道。遠回りで足場が狭いが、上から狙われにくい', 33.5, 12, 80, -82, -4, 55, 27, 88);
  P('地下墓地', '人だけが通れる近道。入口が狭く、大物は運べない', 35.5, 2, 69.5, -90, 0, 50, 20, 70);
  P('青の砦', '青チームの出発地点。赤の砦と点対称', 164.5, 12, 56, 90, 4, 164, 27, 56);
  progress(.5);
  return api;
}

/** ブロックの当たり判定（16分の1単位の箱）。 */
const FULL = [[0, 0, 0, 16, 16, 16]];
function shapeBoxes(b, m, x, y, z) {
  switch (blocks[b].shape) {
    case 'cube': return FULL;
    case 'slab': return [[0, 0, 0, 16, 8, 16]];
    case 'topslab': return [[0, 8, 0, 16, 16, 16]];
    case 'carpet': return [[0, 0, 0, 16, 1, 16]];
    case 'post': return [[4, 0, 4, 12, 16, 12]];
    case 'chain': return [[7, 0, 7, 9, 16, 9]];
    case 'lantern': { const up = y !== undefined && [B.chain, B.log, B.wood].includes(get(x, y + 1, z)) && !blocks[get(x, y - 1, z)].opaque; const o = up ? 5 : 0; return [[5, o, 5, 11, o + 7, 11], [6, o + 7, 6, 10, o + 9, 10]]; }
    case 'fence': { const r = [[6, 0, 6, 10, 16, 10]]; if (x === undefined) return r; const c = (dx, dz) => { const n = blocks[get(x + dx, y, z + dz)]; return n.shape === 'fence' || n.opaque; };
      if (c(1, 0)) r.push([10, 6, 7, 16, 9, 9], [10, 12, 7, 16, 15, 9]); if (c(-1, 0)) r.push([0, 6, 7, 6, 9, 9], [0, 12, 7, 6, 15, 9]); if (c(0, 1)) r.push([7, 6, 10, 9, 9, 16], [7, 12, 10, 9, 15, 16]); if (c(0, -1)) r.push([7, 6, 0, 9, 9, 6], [7, 12, 0, 9, 15, 6]); return r; }
    case 'stair': { const f = m & 3, up = m & 4, lo = up ? [0, 8, 0, 16, 16, 16] : [0, 0, 0, 16, 8, 16], a = up ? 0 : 8, c = up ? 8 : 16;
      return [lo, f === 0 ? [8, a, 0, 16, c, 16] : f === 1 ? [0, a, 8, 16, c, 16] : f === 2 ? [0, a, 0, 8, c, 16] : [0, a, 0, 16, c, 8]]; }
    default: return [];
  }
}
const api = { W, D, H, CX, CZ, WATER, B, blocks, ids, meta, idx, get, inside, build, shapeBoxes, loot, pads, places, falls, voids, shafts: [[87.5, 55.5, 9, 14], [64, 22, 4.4, 18], [111, 89, 4.4, 18], [45, 88, 3.4, 9], [130, 23, 3.4, 9]], hash, noise, DX, DZ, swap, raw, put, box, clear, aged, paver };
if (typeof module !== 'undefined') module.exports = api; else root.BowMap = api;
})(typeof window !== 'undefined' ? window : globalThis);
