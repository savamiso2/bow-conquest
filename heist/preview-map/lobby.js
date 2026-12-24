// BowHeist のロビー「宝物殿の広間」。map.js と同じ部品・同じ点対称の置き方で、同じマス目の真ん中に組む。
// 中心は (88, 56)。立つ高さは 12。赤の床は西（x が小さい側）、青の床は東。入った人は北側に出て、中央の像を正面に見る。
(function (root) {
'use strict';
const M = typeof module !== 'undefined' ? require('./map.js') : root.BowMap;
const { W, D, H, CX, CZ, B, ids, meta, get, hash, raw, put, box, clear, aged } = M;
const F = 11, R = 27, PAD = 19; // 床のブロックの高さ、広間の半径、チームの床までの距離
/** 戦利品の見本の台。中心からの角度（北の弧に10、南の弧に10）。 */
const STANDS = [];
for (let s = 0; s < 2; s++) for (let i = 0; i < 10; i++) STANDS.push((s ? 90 : -90) + (i - 4.5) * 11.4);

function build(progress = () => {}) {
  ids.fill(0); meta.fill(0);
  for (const l of [M.loot, M.pads, M.places, M.falls, M.shafts]) l.length = 0;
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
    const dx = x - CX, dz = z - CZ, r = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
    if (r > R + 3) continue;
    const sect = Math.abs(((a / (Math.PI / 8) + .5) % 1 + 1) % 1 - .5);  // 16等分。0 が区切りの真ん中
    const nearSide = Math.min(Math.abs(a), Math.PI - Math.abs(a)); // 東西の軸からの角度
    // 床
    for (let y = 6; y < F; y++) raw(x, y, z, B.deep);
    raw(x, F, z, r > 25 ? B.smooth : r > 24 ? B.trim : r > 17.4 ? (hash(x, 1, z) > .8 ? B.paveOld : B.pave) : r > 16.4 ? B.trim
      : r > 9.2 ? ((Math.floor(r / 1.8) + Math.floor((a + Math.PI) / (Math.PI / 12))) % 2 ? B.mosaic : B.smooth) : r > 8.2 ? B.carved : B.smooth);
    // 像のまわりの水。底に金貨
    if (r > 5.4 && r <= 8.2) { raw(x, F, z, B.water); raw(x, F - 1, z, hash(x, 2, z) < .35 ? B.gold : B.tileB); }
    // 像の台座（3段。登れない高さ）
    if (r <= 5.4) raw(x, 12, z, r > 4.6 ? B.limeSlab : B.smooth);
    if (r <= 4.3) { raw(x, 12, z, B.carved); raw(x, 13, z, B.column); raw(x, 14, z, r > 3.3 ? B.trim : B.smooth); }
    if (r <= 3.3) raw(x, 15, z, B.gold);
    // 外の壁: 16の区切りごとにアーチのくぼみ
    if (r > R - 1.6) for (let y = 12; y <= 27; y++) {
      const niche = r <= R + .4 && sect < .33 && y < 20 + (sect < .22 ? 1 : 0) + (sect < .1 ? 1 : 0);
      if (!niche) raw(x, y, z, y === 12 || y === 23 ? B.carved : y === 24 || y === 27 ? B.trim : r > R + .4 && y < 22 ? B.crypt : aged(x, y, z));
    }
    // 丸天井。真ん中は空が見える穴
    for (let y = 28; y < H - 2; y++) {
      const rr = (R + 1) * Math.sqrt(Math.max(0, 1 - Math.pow((y - 27) / 18, 2)));
      const inner = (R - 1) * Math.sqrt(Math.max(0, 1 - Math.pow((y - 26.4) / 17, 2)));
      if (r > 7.5 && r <= rr + .6 && r > inner - .6) raw(x, y, z, r < 9 ? B.trim : sect > .43 ? B.trim : y % 4 === 0 ? B.carved : aged(x, y, z));
    }
  }
  progress(.2);
  // 列柱16本（くぼみの間）と、柱の上のはり
  for (let i = 0; i < 8; i++) {
    const a = (i + .5) * Math.PI / 8 + Math.PI / 2, px = Math.round(CX + Math.cos(a) * 24.2 - .5), pz = Math.round(CZ + Math.sin(a) * 24.2 - .5);
    for (let y = 12; y <= 27; y++) for (let k = 0; k < 4; k++) put(px + (k & 1), y, pz + (k >> 1), y === 12 || y === 22 || y === 27 ? 'carved' : 'column');
  }
  // 床の敷物: 入口から像へ、像から赤と青へ
  for (let z = 57; z <= 77; z++) for (let x = 86; x <= 89; x++) if (Math.hypot(x - CX, z - CZ) > 9) put(x, F, z, x === 86 || x === 89 ? 'trim' : 'clothW');
  for (let x = 72; x <= 79; x++) for (let z = 54; z <= 57; z++) if (Math.hypot(x - CX, z - CZ) > 9) put(x, F, z, z === 54 || z === 57 ? 'trim' : 'clothA');

  // チームの床（1段高い舞台と門）
  const cx = 88 - PAD; // 舞台の真ん中 = 角
  for (let x = cx - 4; x <= cx + 3; x++) for (let z = 52; z <= 59; z++) {
    const rim = x < cx - 3 || x > cx + 2 || z < 53 || z > 58;
    put(x, 12, z, rim ? 'smooth' : x === cx - 3 || x === cx + 2 || z === 53 || z === 58 ? 'trim' : 'clothA');
  }
  for (let z = 52; z <= 59; z++) put(cx + 4, 12, z, 'limeStair', 2);
  for (let x = cx - 4; x <= cx + 3; x++) { put(x, 12, 51, 'limeStair', 1); put(x, 12, 60, 'limeStair', 3); }
  for (const z of [51, 60]) { box(cx - 5, 12, z, cx - 5, 18, z, 'column'); put(cx - 5, 12, z, 'carved'); put(cx - 5, 19, z, 'carved'); put(cx - 5, 20, z, 'fireA'); }
  for (let z = 50; z <= 61; z++) for (let k = 0; k < 2; k++) { put(cx - 5 - k, 21, z, 'trim'); put(cx - 5 - k, 22, z, z % 2 ? 'tileA' : 0); }
  for (let z = 52; z <= 59; z++) for (let y = 12; y <= 20; y++) put(cx - 6, y, z, y === 12 || y === 20 ? 'trim' : z < 54 || z > 57 ? 'tileA' : 'clothA');
  for (const z of [52, 53, 58, 59]) for (const y of [18, 17, 16]) put(cx - 5, y, z, 'bannerA', 0);
  for (const z of [51, 60]) { put(cx + 4, 12, z, 'carved'); put(cx + 4, 13, z, 'rail'); put(cx + 4, 14, z, 'lampA'); }

  // 東西の舞台と見本の台の間（4か所）: 植え込みと大きなきのこ
  for (const s of [-1, 1]) {
    const gx = Math.round(88 - 20.5 * Math.cos(.56)), gz = Math.round(56 + s * 20.5 * Math.sin(.56)) - (s < 0 ? 1 : 0);
    for (let x = gx - 4; x <= gx + 4; x++) for (let z = gz - 4; z <= gz + 4; z++) {
      const d = Math.hypot(x - gx, z - gz), o = get(x, 12, z);
      if (o !== 0 || d > 3.4) continue;
      put(x, 12, z, d > 2.5 ? 'smooth' : 'moss');
      if (d <= 2.5) { const h = hash(x, 4, z); if (h < .3) put(x, 13, z, 'fern'); else if (h < .6) put(x, 13, z, 'flowerA'); }
    }
    for (let y = 13; y <= 18; y++) put(gx, y, gz, 'stem');
    for (let x = -3; x <= 3; x++) for (let z = -3; z <= 3; z++) for (let k = 0; k < 3; k++) { const d = Math.hypot(x, z) + k * 1.1; if (d <= 3.2 && (k > 0 || d > 2)) put(gx + x, 18 + k, gz + z, 'capA'); }
  }

  // 見本の台
  for (const deg of STANDS) {
    const a = deg * Math.PI / 180, x = Math.floor(88 + Math.cos(a) * 21), z = Math.floor(56 + Math.sin(a) * 21);
    raw(x, 12, z, B.carved);
  }
  // 吊り灯り
  for (let i = 0; i < 6; i++) {
    const a = (i + .5) * Math.PI / 6 + Math.PI / 2, x = Math.floor(88 + Math.cos(a) * 13), z = Math.floor(56 + Math.sin(a) * 13);
    let y = H - 1; while (y > 20 && get(x, y, z) === 0) y--;
    for (y--; y >= 24; y--) put(x, y, z, 'chain');
    put(x, 23, z, 'lampA');
  }
  // 壁のくぼみの灯りと、つた
  for (let i = 0; i < 8; i++) {
    const a = i * Math.PI / 8 + Math.PI / 2, x = Math.floor(88 + Math.cos(a) * 26.4), z = Math.floor(56 + Math.sin(a) * 26.4);
    if (get(x, 12, z) === 0) { put(x, 12, z, 'carved'); put(x, 13, z, 'fireA'); }
  }
  for (let z = 26; z < 86; z++) for (let x = 58; x < 88; x++) for (let f = 0; f < 4; f++) {
    if (hash(x, f, z) > .2 || get(x, 26, z) !== 0 || get(x + M.DX[f], 26, z + M.DZ[f]) === 0 || Math.hypot(x - CX, z - CZ) < 20) continue;
    for (let y = 26, n = 2 + Math.floor(hash(z, 1, x) * 7); n > 0 && get(x, y, z) === 0 && get(x + M.DX[f], y, z + M.DZ[f]) !== 0; n--, y--) put(x, y, z, 'vine', f);
    break;
  }
  M.falls.push({ x: -400, z: -400, w: 1, y0: 0, y1: 1 }); // 滝なし
  M.shafts.push([87.5, 55.5, 6.5, 14]);
  M.places.push({ name: 'ロビー', note: '', x: 88, y: 12, z: 39.5, yaw: 180, pitch: 8, lx: 88, ly: 20, lz: 56 });
  // ブラウザで見る時の置き物（プラグインは STANDS から自分で並べる）
  M.pads.push({ team: 'red', x: 88 - PAD, y: 13, z: 56, name: '赤' }, { team: 'blue', x: 88 + PAD, y: 13, z: 56, name: '青' });
  const Z = ['own', 'mid', 'center'];
  STANDS.forEach((deg, i) => { const a = deg * Math.PI / 180; const p = { x: Math.floor(88 + Math.cos(a) * 21) + .5, y: 13, z: Math.floor(56 + Math.sin(a) * 21) + .5, zone: Z[i % 3], yaw: 0 }; M.loot.push(p, p); });
  M.loot.push({ x: 88, y: 16, z: 56, zone: 'top', yaw: 0 });
  progress(.5);
  return M;
}
const api = { build, STANDS, PAD, R };
if (typeof module !== 'undefined') module.exports = api; else { root.BowLobby = api; M.build = build; }
})(typeof window !== 'undefined' ? window : globalThis);
