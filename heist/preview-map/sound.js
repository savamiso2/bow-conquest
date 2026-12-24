// 音は CC0 の録音を使う（snd/、出典は snd/CREDITS.md）。電子音・曲・合成した合図は使わない。
(function (root) {
'use strict';
let C, out, dry, wet, amb, hits, map, shift = 0, on = true, vol = .8, base = 'snd/', ready = null;
const live = {}, last = {}, loops = {}, R = (a, b) => a + Math.random() * (b - a), now = () => C.currentTime;
function init(ctx) {
  C = ctx || new (root.AudioContext || root.webkitAudioContext)();
  const lim = C.createDynamicsCompressor(); lim.threshold.value = -10; lim.ratio.value = 4; lim.attack.value = .006; lim.release.value = .18;
  out = C.createGain(); out.gain.value = vol; const pre = C.createGain(); pre.gain.value = 1.7; out.connect(pre).connect(lim).connect(C.destination);
  dry = C.createGain(); dry.connect(out); wet = C.createGain(); wet.gain.value = .5; amb = C.createGain(); amb.connect(out);
  // 石の広間の響き。録音に薄く足すだけ
  const n = C.sampleRate * 2.2 | 0, ir = C.createBuffer(2, n, C.sampleRate);
  for (let ch = 0; ch < 2; ch++) { const d = ir.getChannelData(ch); let a = 0, b = 0; for (let i = 0; i < n; i++) { const t = i / C.sampleRate, k = .42 * Math.exp(-t * 1.9) + .03; a += ((Math.random() * 2 - 1) - a) * k; b += (a - b) * Math.min(1, k * 1.8); d[i] = b * Math.exp(-t * 3.1) * Math.min(1, Math.max(0, (t - .012) / .03)); } }
  const cv = C.createConvolver(); cv.buffer = ir; const hp = C.createBiquadFilter(); hp.type = 'highpass'; hp.frequency.value = 180; wet.connect(hp).connect(cv).connect(out);
}
const decode = b => new Promise((ok, ng) => { const p = C.decodeAudioData(b, ok, ng); if (p && p.catch) p.catch(ng); });
const get = async n => decode(await (await fetch(base + n)).arrayBuffer());
async function load() {
  map = await (await fetch(base + 'hits.json')).json(); hits = await get('hits.mp3');
  const d = hits.getChannelData(0); let i = 0; while (i < hits.sampleRate * .3 && Math.abs(d[i]) < .4) i++; shift = i / hits.sampleRate - .1; if (Math.abs(shift) > .15) shift = 0; // 圧縮で付く頭の空白を測る
}
/** 録音を1つ鳴らす。同じ物が続かないように選び、高さと強さを少しだけ変える。 */
function hit(name, g = 1, o = {}) {
  const l = map && map[name]; if (!l) return; let k = Math.random() * l.length | 0; if (l.length > 1 && k === last[name]) k = (k + 1) % l.length; if (o.i !== undefined) k = o.i; last[name] = k;
  const [at, len] = l[k], t = now() + (o.t || 0), s = C.createBufferSource(), a = C.createGain(), rate = (o.r || 1) * R(.96, 1.04), dur = Math.min(len, o.len || 99); s.buffer = hits; s.playbackRate.value = rate; a.gain.value = g * R(.88, 1.08);
  let e = s; if (o.lp || o.hp) { const f = C.createBiquadFilter(); f.type = o.lp ? 'lowpass' : 'highpass'; f.frequency.value = o.lp || o.hp; f.Q.value = .5; e.connect(f); e = f; } e.connect(a); let z = a; if (C.createStereoPanner && o.pan) { z = C.createStereoPanner(); z.pan.value = o.pan; a.connect(z); } z.connect(dry); if (o.w !== 0) { const w = C.createGain(); w.gain.value = o.w === undefined ? .25 : o.w; z.connect(w).connect(wet); }
  if (o.len && o.len < len) { a.gain.setValueAtTime(a.gain.value, t + dur / rate * .7); a.gain.linearRampToValueAtTime(0, t + dur / rate); } s.start(t, Math.max(0, at + shift), dur);
}
const KIND = { wood: ['plank', 'woodL', 'woodH'], metal: ['plateL', 'plateM', 'plateH'], stone: ['mine', 'mine', 'soft'], pot: ['porcelain', 'glassL', 'glassH'] };
const FX = {
  step(o) { const g = (o.g || 1) * .34, m = o.mat; if (m === 'water') { hit('swim', g * .8, { len: .6, r: R(.9, 1.15), w: .2 }); return; } if (m === 'metal') { hit('step_stone', g, { w: .2 }); hit('hitMetal', g * .10, { lp: 2600, w: .3 }); return; } if (m === 'coin') { hit('step_stone', g * .6); hit('coins', g * .8, { r: R(.9, 1.1), len: .3 }); return; } const n = m === 'wood' || m === 'grass' || m === 'gravel' || m === 'cloth' ? m : 'stone'; hit('step_' + n, g * (n === 'grass' ? .8 : 1), { w: n === 'stone' ? .22 : .1 }); },
  land(o) { const g = Math.min(1, .25 + (o.v || 1) * .05); hit('soft', g * .6, { lp: 1400 }); hit('step_stone', g * .6, { r: .85 }); hit('cloth', g * .3); },
  splash() { hit('splash', .7, { i: 0, w: .4 }); hit('splash', .35, { t: .12, i: 1, r: .8 }); },
  draw() { hit('leather', .28, { r: .8, w: .08 }); hit('creak', .13, { t: .10, r: .62, lp: 1800, w: .1 }); hit('creak', .10, { t: .48, r: .7, lp: 1700, w: .1 }); },
  shoot(o) { const p = o.p === undefined ? 1 : o.p; hit('string', .55 + .35 * p, { r: .92, w: .22 }); hit('woodL', .16, { r: .7, lp: 1500, w: .1 }); hit('air', .13 * p, { t: .02, r: .8, len: .35, w: .3 }); },
  reload() { hit('belt', .30, { w: .08 }); hit('leather', .24, { t: .28, w: .08 }); hit('woodL', .10, { t: .52, r: 1.35, w: .08 }); },
  arrowHit(o) { const g = o.g || 1, c = { pan: o.pan }; if (o.mat === 'wood') { hit('plank', .55 * g, { ...c, r: 1.15 }); hit('woodL', .4 * g, { ...c, r: 1.2 }); } else { hit('mine', .45 * g, { ...c, r: 1.25, w: .4 }); hit('woodL', .28 * g, { ...c, r: 1.5 }); } },
  lootHit(o) { const k = KIND[o.k] || KIND.metal; hit(k[1], .5, { pan: o.pan, w: .3 }); hit('plank', .3, { pan: o.pan, r: 1.25 }); },
  grab(o) { hit('cloth', .34, { w: .08 }); hit('dropL', .22, { t: .05, r: 1.1, w: .08 }); },
  drop(o) { hit('place', .45, { r: .8, w: .15 }); hit('cloth', .16, { t: .02 }); },
  throw() { hit('swing', .45, { w: .15 }); hit('cloth', .3); },
  bump(o) { const k = KIND[o.k] || KIND.stone, v = Math.min(1, .3 + (o.v || 1) * .09), heavy = Math.min(1, (o.m || 3) / 8), c = { pan: o.pan }; hit(k[heavy > .6 ? 2 : heavy > .3 ? 1 : 0], v * .75, { ...c, r: 1.12 - heavy * .3, w: .35 }); hit('soft', v * (.25 + heavy * .5), { ...c, r: 1 - heavy * .25, lp: 1000 }); if (o.crack) { hit(o.k === 'wood' ? 'crackW' : 'glassL', .4, { ...c, t: .015, len: .5, r: .85 }); } },
  break(o) { hit('soft', .8, { r: .8, lp: 900 }); if (o.k === 'wood') { hit('crackW', .8, { w: .4 }); hit('plank', .6, { t: .10 }); hit('woodL', .35, { t: .28 }); hit('woodL', .25, { t: .45, r: .9 }); } else if (o.k === 'metal') { hit('plateH', .7, { r: .85 }); hit('chain', .35, { t: .1 }); hit('plateL', .35, { t: .24 }); hit('coins', .4, { t: .3 }); } else { hit('glassH', .65, { r: .72 }); hit('porcelain', .5, { t: .05, r: .9 }); hit('rubble', .28, { len: 1.6, hp: 300 }); hit('porcelain', .22, { t: .32 }); hit('glassL', .16, { t: .5, r: .8 }); } },
  bank() { hit('woodH', .55, { r: .8 }); hit('coins', .8, { t: .08, i: 0 }); hit('coins', .55, { t: .34, i: 1 }); hit('latch', .3, { t: .72, r: .85 }); },
  gate() { hit('slam', .42, { r: .7, w: .6 }); for (let i = 0; i < 7; i++) hit('chain', .22, { t: .25 + i * .24 + R(0, .05), r: .7, w: .45 }); hit('grind', .3, { t: .5, r: .5, lp: 2200, w: .5 }); hit('rubble', .3, { t: .3, r: .7, lp: 700, w: .4, len: 3 }); hit('slam', .6, { t: 2.1, r: .6, w: .7 }); },
  bell() { hit('bell', .6, { i: 0, r: .42, w: .8 }); hit('metalH', .12, { r: .5, lp: 1200, w: .5 }); },
  idol() { hit('idol', .2, { r: R(.9, 1), w: .3 }); },
  roundEnd() { hit('drum', .9, { i: 0, r: .8, w: .5 }); hit('drum', .9, { t: .42, i: 1, r: .8, w: .5 }); hit('bell', .5, { t: .84, i: 0, r: .5, w: .8 }); hit('drum', 1, { t: .84, i: 0, r: .7, w: .5 }); },
  down() { hit('punch', .8); hit('gasp', .4, { t: .06, r: .9 }); hit('soft', .6, { t: .45, r: .8, lp: 900 }); hit('heart', .8, { t: 1.1, w: 0 }); hit('heart', .55, { t: 2.2, w: 0 }); },
  revive() { hit('breath', .45, { r: 1.1, len: 1.6, w: .4 }); hit('cloth', .4, { t: .5 }); hit('step_stone', .3, { t: .8 }); },
  ui() { hit('page', .10, { w: 0 }); }, select() { hit('latch', .20, { w: .05 }); },
  drip() { hit('drip', R(.3, .7), { pan: R(-.8, .8), r: R(.8, 1.3), w: 1 }); },
  far() { const p = R(-.8, .8); [() => hit('rubble', .10, { pan: p, r: .7, lp: 600, len: 2.5, w: 1 }), () => hit('grind', .07, { pan: p, r: .5, lp: 900, w: 1 }), () => hit('chain', .05, { pan: p, r: .7, lp: 1500, w: 1 })][Math.random() * 3 | 0](); },
};
const LIST = [['環境', [['drip', '水のしずく'], ['bell', '鐘楼の鐘']]], ['足音', [['step', '石', { mat: 'stone', g: 1.7 }], ['step', '木', { mat: 'wood', g: 1.7 }], ['step', '苔', { mat: 'grass', g: 1.7 }], ['step', '砂利', { mat: 'gravel', g: 1.7 }], ['step', '金貨', { mat: 'coin', g: 1.7 }], ['step', '水', { mat: 'water', g: 1.7 }]]],
  ['弓', [['draw', '引く'], ['shoot', '放つ'], ['arrowHit', '石に刺さる', {}], ['arrowHit', '木に刺さる', { mat: 'wood' }], ['lootHit', '戦利品に当たる', {}], ['reload', 'リロード']]],
  ['運搬', [['grab', '掴む'], ['drop', '降ろす'], ['throw', '投げる'], ['bump', '壺をぶつける', { v: 3, m: 2, k: 'pot' }], ['bump', '樽をぶつける', { v: 4, m: 3, k: 'wood' }], ['bump', '金庫をぶつける', { v: 6, m: 9, k: 'metal' }], ['break', '壺が割れる', { k: 'pot' }], ['break', '木が割れる', { k: 'wood' }], ['break', '金属が壊れる', { k: 'metal' }], ['idol', '聖像の鈴']]],
  ['試合', [['gate', '搬入口が動く'], ['bank', '搬入できた'], ['roundEnd', 'ラウンド終了'], ['down', '倒れた'], ['revive', '復活']]]];

/** 環境音。つなぎ目が分からないよう、重ねながら次を流す。 */
async function loop(key, file, f, g, rate = 1) {
  const a = C.createGain(), fl = C.createBiquadFilter(), p = C.createStereoPanner ? C.createStereoPanner() : C.createGain(); a.gain.value = g; fl.type = 'lowpass'; fl.frequency.value = f; fl.connect(a).connect(p).connect(amb); live[key] = { g: a.gain, f: fl.frequency, p: p.pan };
  const buf = await (loops[file] = loops[file] || get(file + '.mp3')), X = 2.5, D = buf.duration / rate; let t = now(), first = true;
  const more = () => { while (t < now() + 6) { const s = C.createBufferSource(), e = C.createGain(), off = first ? R(0, buf.duration * .5) : 0, d = D - off / rate; first = false; s.buffer = buf; s.playbackRate.value = rate; e.gain.setValueAtTime(0, t); e.gain.linearRampToValueAtTime(1, t + X); e.gain.setValueAtTime(1, t + d - X); e.gain.linearRampToValueAtTime(0, t + d); s.connect(e).connect(fl); s.start(t, off); s.stop(t + d); t += d - X; } }; more(); return setInterval(more, 2000);
}
function ambience() { const l = [loop('room', 'room', 500, .30), loop('wind', 'gust', 900, .5), loop('fall', 'stream', 1500, 0, .72), loop('fallHi', 'stream', 9000, 0, .9), loop('river', 'stream', 5000, 0), loop('fire', 'fire', 9000, 0), loop('drips', 'drip', 9000, .10)];
  setInterval(() => { if (on && C.state === 'running' && Math.random() < .28) FX.drip(); }, 1700); setInterval(() => { if (on && C.state === 'running' && Math.random() < .3) FX.far(); }, 9000); return Promise.all(l); }
root.BowSound = {
  LIST, get ready() { return !!C && C.state === 'running' && !!hits; },
  start() { if (!C) { init(); ready = load().then(ambience).catch(e => console.warn('音を読み込めませんでした', e)); } if (C.state !== 'running') C.resume(); return ready; },
  play(n, o = {}) { if (C && on && hits && C.state === 'running') FX[n](o); },
  volume(v) { vol = v; if (out) out.gain.setTargetAtTime(on ? v : 0, now(), .05); }, mute(m) { on = !m; if (out) out.gain.setTargetAtTime(on ? vol : 0, now(), .05); }, get muted() { return !on; },
  /** 聞いている場所に合わせて環境音を変える。 */
  place({ fall, fallPan, river, fire, deep, wet: under }) { if (!live.drips) return; const t = now(), s = (p, v) => p && p.setTargetAtTime(v, t, .4); s(live.fall.g, fall * 2.2); s(live.fallHi.g, fall * fall * .8); s(live.fall.p, fallPan); s(live.fallHi.p, fallPan); s(live.river.g, river * .38); s(live.fire.g, fire * .55); s(live.wind.g, deep ? .10 : .5); s(live.room.g, deep ? .5 : .3); s(live.drips.g, deep ? .35 : .10); s(live.room.f, under ? 160 : 500); s(live.river.f, under ? 400 : 5000); s(live.fall.f, under ? 250 : 1500); s(wet.gain, deep ? .8 : .5); },
  pause() { if (C) C.suspend(); },
  async _test(ctx, b) { init(ctx); base = b || base; await load(); return { FX, ambience, live }; },
};
})(window);
