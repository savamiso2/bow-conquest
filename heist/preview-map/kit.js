// 2層・3層のマップで共通に使う組み立ての道具。map.js の部品と点対称の置き方（put）の上に作る。
(function (root) {
'use strict';
const M = typeof module !== 'undefined' ? require('./map.js') : root.BowMap;
const { W, D, H, CX, CZ, B, ids, meta, get, hash, noise, raw, put, box, clear, DX, DZ } = M;
const E = 0, S = 1, WE = 2, N = 3;
/** 点対称にした揺らぎ（-1〜1）。 */
const sn = (x, y, z, s) => noise(x / s, y / s, z / s + s * 9) + noise((W - 1 - x) / s, y / s, (D - 1 - z) / s + s * 9) - 1;
const val = (b, x, y, z) => typeof b === 'function' ? b(x, y, z) : b;

function reset() {
  ids.fill(0); meta.fill(0);
  for (const l of [M.loot, M.pads, M.places, M.falls, M.voids, M.shafts]) l.length = 0;
}
/** 床。y はブロックの高さ（立つ高さは y+1）。下を3段埋め、上を head 段あける。 */
function floor(x0, z0, x1, z1, y, b, head = 6, under = 'rock') {
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) { box(x, y - 3, z, x, y - 1, z, under); put(x, y, z, val(b, x, y, z)); clear(x, y + 1, z, x, y + head, z); }
}
/** 階段。(x, z) が一番下の段、dir へ上がる。幅は横へ w。y0 は下の床に立つ高さ。上がった先に立つ高さは y0 + n。 */
function stairs(x, z, dir, w, y0, n, b, under, head = 6) {
  const sx = dir === E || dir === WE ? 0 : 1, sz = 1 - sx;
  for (let i = 0; i < n; i++) for (let k = 0; k < w; k++) {
    const X = x + DX[dir] * i + sx * k, Z = z + DZ[dir] * i + sz * k, y = y0 + i;
    box(X, y0 - 3, Z, X, y - 1, Z, under); put(X, y, Z, b, dir); clear(X, y + 1, Z, X, y + head, Z);
  }
}
/** 搬入口（床に埋めた3×3と、四隅の灯り）。 */
function pad(x, z, y, name, rim = 'smooth') {
  box(x - 1, y - 1, z - 1, x + 3, y - 1, z + 3, rim); box(x, y - 1, z, x + 2, y - 1, z + 2, 'padA'); clear(x - 1, y, z - 1, x + 3, y + 5, z + 3);
  for (const [a, c] of [[-1, -1], [3, -1], [-1, 3], [3, 3]]) { put(x + a, y, z + c, 'trim'); put(x + a, y + 1, z + c, 'lampA'); }
  M.pads.push({ team: 'red', x: x + 1.5, y, z: z + 1.5, name }, { team: 'blue', x: W - x - 1.5, y, z: D - z - 1.5, name });
}
const spot = (x, y, z, zone, group, yaw = 0) => M.loot.push({ x, y, z, zone, group, yaw }, { x: W - x, y, z: D - z, zone, group, yaw: yaw + Math.PI });
const place = (name, note, x, y, z, yaw, pitch, lx, ly, lz) => M.places.push({ name, note, x, y, z, yaw, pitch, lx, ly, lz });
/** 外周と天井は必ず岩でふさぐ。 */
function seal(b) {
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) for (let z = 0; z < D; z++)
    if ((x < 2 || z < 2 || x >= W - 2 || z >= D - 2 || y === 0 || y === H - 1) && !M.blocks[get(x, y, z)].opaque) raw(x, y, z, B[b]);
}
/** 岩の天井から物を下げる。 */
function hang(x, z, len, link, end, from = H - 2) {
  let y = from; while (y > 20 && get(x, y, z) !== 0) y--;
  if (y <= 20) return;
  for (let k = 0; k < len && get(x, y, z) === 0; k++, y--) put(x, y, z, link);
  if (get(x, y, z) === 0) put(x, y, z, end);
}
const api = { E, S, WE, N, sn, val, reset, floor, stairs, pad, spot, place, seal, hang };
if (typeof module !== 'undefined') module.exports = api; else root.BowKit = api;
})(typeof window !== 'undefined' ? window : globalThis);
