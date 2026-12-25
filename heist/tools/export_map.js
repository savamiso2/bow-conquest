// preview-map/map.js の手作りマップを、バニラのブロックに置きかえてプラグイン用に書き出す。
//   node heist/tools/export_map.js         →  heist/src/main/resources/maps/layer1.map
//   node heist/tools/export_map.js layer2  →  maps/layer2.map （layer3 も同じ）
//   node heist/tools/export_map.js lobby   →  heist/src/main/resources/maps/lobby.map （ブロックだけ）
// 書き出す前に、点対称・到達・出発部屋の閉まりを確かめる。だめなら書き出さずに終わる。
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const M = require('../preview-map/map.js');
const MAP = process.argv[2] || 'layer1', LOBBY = MAP === 'lobby', FIRST = MAP === 'layer1';
(FIRST ? M : require(`../preview-map/${MAP}.js`)).build();
// 出発地点と、準備中に閉じる門（赤側。[x0,y0,z0,x1,y1,z1]）
const START = LOBBY ? [88, 12, 39] : [11, 12, 56];
const GATES = LOBBY ? [] : FIRST ? [[20, 12, 52, 20, 17, 59], [20, 18, 54, 20, 18, 57], [11, 12, 44, 14, 15, 44], [11, 12, 67, 16, 15, 67], [15, 16, 67, 16, 16, 67]]
  : [[20, 12, 52, 20, 17, 59], [11, 12, 44, 14, 15, 44], [11, 12, 67, 14, 15, 67]];
const { W, D, H, B, blocks, get, idx, meta, inside, hash } = M;
const FACE = ['east', 'south', 'west', 'north'], DX = M.DX, DZ = M.DZ;
const fail = [];

// ---- 1. ブロックの置きかえ
const PLAIN = {
  rock: 'tuff', deep: 'deepslate', moss: 'moss_block', dirt: 'rooted_dirt', gravel: 'gravel',
  lime: 'end_stone_bricks', limeCrack: 'cut_sandstone', limeMoss: 'mossy_cobblestone', smooth: 'smooth_sandstone', carved: 'chiseled_sandstone',
  column: 'quartz_pillar', pave: 'polished_andesite', paveOld: 'andesite', mosaic: 'polished_diorite', trim: 'gilded_blackstone', gold: 'gold_block',
  coins: 'waxed_cut_copper_slab', tileA: 'red_nether_bricks', tileB: 'dark_prismarine', wood: 'spruce_planks', log: 'spruce_log',
  clothA: 'red_wool', clothB: 'blue_wool', clothW: 'white_wool', shelf: 'bookshelf', iron: 'iron_bars[east=true,west=true]',
  crypt: 'deepslate_bricks', cryptTile: 'deepslate_tiles', fireA: 'shroomlight', fireB: 'sea_lantern',
  stem: 'mushroom_stem', leaf: 'azalea_leaves[persistent=true]', fern: 'fern', flowerA: 'torchflower', flowerB: 'blue_orchid',
  chain: 'iron_chain', water: 'water', limeSlab: 'smooth_sandstone_slab', woodSlab: 'spruce_slab', woodTop: 'spruce_slab[type=top]',
  bone: 'bone_block', tuff: 'tuff_bricks', slate: 'cobbled_deepslate', copper: 'waxed_weathered_cut_copper', ore: 'deepslate_gold_ore',
  dark: 'dark_oak_planks', darkLog: 'dark_oak_log', darkSlab: 'dark_oak_slab', calcite: 'calcite', quartz: 'quartz_bricks', quartzSlab: 'quartz_slab',
  purp: 'purpur_block', ame: 'amethyst_block', ameGlow: 'pearlescent_froglight', cluster: 'amethyst_cluster[facing=up]', glass: 'purple_stained_glass',
  rug: 'red_carpet', rugB: 'blue_carpet', padA: 'gray_concrete', padB: 'gray_concrete',
};
const STAIR = { limeStair: 'smooth_sandstone_stairs', tileAStair: 'red_nether_brick_stairs', tileBStair: 'dark_prismarine_stairs', woodStair: 'spruce_stairs', cryptStair: 'deepslate_brick_stairs',
  tuffStair: 'tuff_brick_stairs', darkStair: 'dark_oak_stairs', quartzStair: 'quartz_stairs' };
const opaque = (x, y, z) => blocks[get(x, y, z)].opaque;
const name = (x, y, z) => blocks[get(x, y, z)].name;

function state(x, y, z) {
  const n = name(x, y, z), m = meta[idx(x, y, z)], f = FACE[m & 3];
  if (n === 'air') return null;
  if (STAIR[n]) return `${STAIR[n]}[facing=${f},half=${m & 4 ? 'top' : 'bottom'}]`;
  const lit = hash(Math.min(x, W - 1 - x), y, x < W / 2 ? z : D - 1 - z);
  switch (n) {
    // 樽は右クリックで開いてしまい弓が引けないので、触っても何も起きないブロックにする
    case 'crate': return lit < .5 ? 'hay_block' : 'stripped_spruce_log';
    case 'capA': return lit < .22 ? 'shroomlight' : 'nether_wart_block';
    case 'capB': return lit < .22 ? 'sea_lantern' : 'warped_wart_block';
    case 'lampA': case 'lampB': {
      const up = !opaque(x, y - 1, z) && ['chain', 'log', 'wood'].includes(name(x, y + 1, z)) || (get(x, y - 1, z) === 0 && get(x, y + 1, z) !== 0);
      return (n === 'lampA' ? 'lantern' : 'soul_lantern') + `[hanging=${up}]`;
    }
    case 'vine': return `vine[${f}=true]`;
    case 'bannerA': case 'bannerB': return name(x, y + 1, z) === n ? null : (n === 'bannerA' ? 'red' : 'blue') + `_wall_banner[facing=${f}]`;
    case 'fence': case 'darkFence': return (n === 'fence' ? 'spruce' : 'dark_oak') + '_fence[' + [0, 1, 2, 3].map(k => `${FACE[k]}=${blocks[get(x + DX[k], y, z + DZ[k])].shape === 'fence' || opaque(x + DX[k], y, z + DZ[k])}`).join() + ']';
    case 'track': return `rail[shape=${name(x + 1, y, z) === 'track' || name(x - 1, y, z) === 'track' ? 'east_west' : 'north_south'}]`;
    case 'rail': case 'quartzWall': {
      const c = [0, 1, 2, 3].map(k => blocks[get(x + DX[k], y, z + DZ[k])].shape === 'post' || opaque(x + DX[k], y, z + DZ[k]));
      const line = (c[0] && c[2] && !c[1] && !c[3]) || (c[1] && c[3] && !c[0] && !c[2]);
      return `${n === 'rail' ? 'sandstone' : 'diorite'}_wall[${c.map((v, k) => `${FACE[k]}=${v ? 'low' : 'none'}`).join()},up=${!line || get(x, y + 1, z) !== 0}]`;
    }
  }
  if (!PLAIN[n]) throw new Error('置きかえ先がない: ' + n);
  return PLAIN[n];
}

const cell = new Array(W * D * H).fill(null);
// 見えない所（どの空間からも3マス以上離れた岩の中）は置かない。組み立てを速くするため
const near = new Uint8Array(W * D * H);
for (let y = 0; y < H; y++) for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
  if (opaque(x, y, z)) continue;
  for (let b = -2; b <= 2; b++) for (let c = -2; c <= 2; c++) for (let a = -2; a <= 2; a++) if (inside(x + a, y + b, z + c)) near[idx(x + a, y + b, z + c)] = 1;
}
for (let y = 0; y < H; y++) for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) if (near[idx(x, y, z)]) cell[idx(x, y, z)] = state(x, y, z);
const both = (x, y, z, s) => { cell[idx(x, y, z)] = s; cell[idx(W - 1 - x, y, D - 1 - z)] = s; };
const empty = (x, y, z) => get(x, y, z) === 0 && cell[idx(x, y, z)] === null;
// 滝（1層目の水路）
if (FIRST) for (let x = 83; x <= 92; x++) for (let y = 9; y <= 33; y++) if (empty(x, y, 6) && empty(W - 1 - x, y, D - 7)) both(x, y, 6, 'water[level=8]');
// 地下墓地の幅1の口: 人は通れて、戦利品は通れない見えない壁
if (FIRST) for (const x of [34, 48, 68]) for (const y of [2, 3]) both(x, y, 69, 'structure_void');
if (FIRST) for (const z of [61, 62]) for (const y of [8, 9, 10]) if (empty(85, y, z)) both(85, y, z, 'structure_void');
for (const [x, y, z] of M.voids) if (empty(x, y, z)) both(x, y, z, 'structure_void'); else fail.push(`近道の口がふさがっている: ${x},${y},${z}`);

// ---- 2. 到達の確認（プラグインの当たり判定と同じ考え方）
const height = (x, y, z) => {
  const s = blocks[get(x, y, z)].shape;
  return s === 'slab' || s === 'stair' ? .5 : s === 'carpet' ? .07 : ['lantern', 'post', 'fence', 'topslab'].includes(s) ? 1.5 : s === 'cube' ? 1 : 0;
};
const water = (x, y, z) => get(x, y, z) === B.water;
function reach(sx, sy, sz, big, shut) {
  const seen = new Set([idx(sx, sy, sz)]), q = [[sx, sy, sz]], cells = big ? [[0, 0], [1, 0], [0, 1], [1, 1]] : [[0, 0]];
  const blocked = (x, y, z) => (shut && shut.some(g => x >= g[0] && x <= g[3] && y >= g[1] && y <= g[4] && z >= g[2] && z <= g[5])) || (big && cell[idx(x, y, z)] === 'structure_void');
  const ok = (x, y, z) => {
    let sup = false;
    for (const [a, c] of cells) {
      if (!inside(x + a, y, z + c) || height(x + a, y, z + c) > .5 || height(x + a, y + 1, z + c) !== 0 || (big && height(x + a, y + 2, z + c) !== 0) || blocked(x + a, y, z + c)) return false;
      if (water(x + a, y, z + c)) { if (big) return false; sup = true; }
      if (height(x + a, y - 1, z + c) >= 1 || height(x + a, y, z + c) > 0) sup = true;
    }
    return sup;
  };
  for (let i = 0; i < q.length; i++) {
    const [x, y, z] = q[i];
    for (let k = 0; k < 4; k++) for (let dy = 1; dy >= (big ? -1 : -12); dy--) {
      const X = x + DX[k], Y = y + dy, Z = z + DZ[k];
      if (!inside(X, Y, Z) || seen.has(idx(X, Y, Z)) || !ok(X, Y, Z) || (dy > 0 && height(x, y + 2, z) > 0)) continue;
      let open = true;
      for (let j = Y; dy < 0 && j <= y + 1; j++) if (height(X, j, Z) > .5) open = false;
      if (open) { seen.add(idx(X, Y, Z)); q.push([X, Y, Z]); }
    }
    if (!big && water(x, y, z)) for (const dy of [1, -1]) if (inside(x, y + dy, z) && !seen.has(idx(x, y + dy, z)) && ok(x, y + dy, z)) { seen.add(idx(x, y + dy, z)); q.push([x, y + dy, z]); }
  }
  return seen;
}
const touches = (S, p) => { for (let a = -2; a <= 2; a++) for (let c = -2; c <= 2; c++) for (let e = -1; e <= 1; e++) if (S.has(idx(Math.floor(p.x) + a, Math.floor(p.y) + e, Math.floor(p.z) + c))) return true; return false; };
const people = reach(...START, false), carry = reach(...START, true), locked = reach(...START, false, GATES);
for (const p of LOBBY ? [] : [...M.pads, ...M.loot]) if (!touches(people, p) || !touches(carry, p)) fail.push(`運べない場所: ${p.name || p.zone} ${p.x},${p.y},${p.z}`);
if (LOBBY) for (const i of people) { // 像の台に登れず、広間の外へ出られず、両チームの床に行ける
  const r = Math.hypot(i % W - M.CX, Math.floor(i / W) % D - M.CZ);
  if (r < 4 || r > 29) { fail.push(`行けてはいけない場所: ${i % W},${Math.floor(i / (W * D))},${Math.floor(i / W) % D}`); break; }
}
if (LOBBY) for (const x of [69, 106]) if (!people.has(idx(x, 13, 56))) fail.push('チームの床に行けない');
if (!LOBBY) for (const i of locked) { const x = i % W; if (x > 21 || Math.floor(i / W) % D < 43 || Math.floor(i / W) % D > 68) { fail.push(`準備中に出発部屋から出られる ${x},${Math.floor(i / (W * D))},${Math.floor(i / W) % D}`); break; } }
for (const [x0, y0, z0, x1, y1, z1] of GATES) for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) if (get(x, y, z)) fail.push(`門の中にブロック: ${x},${y},${z} ${name(x, y, z)}`);
let odd = 0;
for (let y = 0; y < H; y++) for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) if (M.swap[get(x, y, z)] !== get(W - 1 - x, y, D - 1 - z)) { if (height(x, y, z) !== height(W - 1 - x, y, D - 1 - z)) odd++; }
if (odd && !LOBBY) fail.push('点対称でない場所: ' + odd);

// ---- 3. 暗すぎる足元に、見えない明かりを足す（バニラの明るさで計算。赤青で同じ場所に置く）
const EMIT = { lantern: 15, soul_lantern: 10, shroomlight: 15, sea_lantern: 15, pearlescent_froglight: 15, amethyst_cluster: 5 };
const light = new Uint8Array(W * D * H);
const spread = q => {
  for (let i = 0; i < q.length; i++) {
    const [x, y, z] = q[i], l = light[idx(x, y, z)] - 1;
    if (l > 0) for (const [a, b, c] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) {
      const X = x + a, Y = y + b, Z = z + c;
      if (inside(X, Y, Z) && !opaque(X, Y, Z) && light[idx(X, Y, Z)] < l) { light[idx(X, Y, Z)] = l; q.push([X, Y, Z]); }
    }
  }
};
const src = [];
cell.forEach((s, i) => { const l = s && EMIT[s.split('[')[0]]; if (l) { light[i] = l; src.push([i % W, Math.floor(i / (W * D)), Math.floor(i / W) % D]); } });
spread(src);
let added = 0;
for (const i of [...people].sort((a, b) => a - b)) {
  const x = i % W, z = Math.floor(i / W) % D, y = Math.floor(i / (W * D)), want = y < 9 && get(x, y, z) !== B.water ? 5 : 8;
  if (water(x, y, z)) continue;
  const X = W - 1 - x, Z = D - 1 - z;
  if (Math.min(light[i], light[idx(X, y, Z)]) >= want || !empty(x, y + 1, z) || !empty(X, y + 1, Z)) continue;
  both(x, y + 1, z, 'light[level=11]'); added++;
  light[idx(x, y + 1, z)] = Math.max(light[idx(x, y + 1, z)], 11); light[idx(X, y + 1, Z)] = Math.max(light[idx(X, y + 1, Z)], 11);
  spread([[x, y + 1, z], [X, y + 1, Z]]);
}

if (fail.length) { console.error(fail.join('\n')); process.exit(1); }

// ---- 4. 書き出し（gzip した DataInputStream 形式）
const out = [];
const i32 = v => { const b = Buffer.alloc(4); b.writeInt32BE(v); out.push(b); }, f64 = v => { const b = Buffer.alloc(8); b.writeDoubleBE(v); out.push(b); };
const utf = s => { const t = Buffer.from(s), b = Buffer.alloc(2); b.writeUInt16BE(t.length); out.push(b, t); };
const palette = ['air'], at = new Map([['air', 0]]);
const runs = [];
// ロビーは真ん中の 64×64 だけ
const [X0, Z0, OW, OD] = LOBBY ? [56, 24, 64, 64] : [0, 0, W, D];
const area = LOBBY ? cell.filter((s, i) => { const x = i % W - X0, z = Math.floor(i / W) % D - Z0; return x >= 0 && x < OW && z >= 0 && z < OD; }) : cell;
for (const s of area) { const k = s || 'air'; if (!at.has(k)) { at.set(k, palette.length); palette.push(k); } const v = at.get(k), l = runs[runs.length - 1]; if (l && l[0] === v) l[1]++; else runs.push([v, 1]); }
i32(1); i32(OW); i32(H); i32(OD);
i32(palette.length); palette.forEach(s => utf('minecraft:' + s));
i32(runs.length); runs.forEach(([v, n]) => { i32(v); i32(n); });
if (!LOBBY) {
START.forEach((v, k) => f64(v + (k === 1 ? 0 : .5)));
i32(GATES.length); GATES.forEach(g => g.forEach(i32));
const red = M.pads.filter(p => p.team === 'red');
i32(red.length); red.forEach(p => { utf(p.name); f64(p.x); f64(p.y); f64(p.z); });
// 戦利品: 赤側の半分だけ（青側はプラグインが点対称に置く）。group ごとに出る数の上限がある
const spots = M.loot.filter((p, i) => p.zone === 'top' || i % 2 === 0);
const group = p => p.group ? p.group : p.zone === 'own' ? `own${p.x}` : p.zone === 'mid' ? (p.y > 15 ? 'library' : p.z > 70 ? 'market' : 'plaza') : p.zone;
i32(spots.length); spots.forEach(p => { utf(p.zone); utf(group(p)); f64(p.x); f64(p.y); f64(p.z); });
}
const file = path.join(__dirname, `../src/main/resources/maps/${MAP}.map`);
fs.writeFileSync(file, zlib.gzipSync(Buffer.concat(out), { level: 9 }));
console.log(`${OW}×${OD}×${H} 置くブロック ${cell.filter(Boolean).length} 種類 ${palette.length} 明かり ${added * 2} ${(fs.statSync(file).size / 1024).toFixed(0)}KB`);
