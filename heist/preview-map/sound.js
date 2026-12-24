// 音はすべてその場で合成する（録音素材なし）。
(function (root) {
'use strict';
let C, out, dry, wet, amb, mus, noise, on = true, vol = .8, musicOn = true, timers = [];
const live = {};
const now = () => C.currentTime;
function init(ctx) {
  C = ctx || new (root.AudioContext || root.webkitAudioContext)();
  const comp = C.createDynamicsCompressor(); comp.threshold.value = -16; comp.ratio.value = 5; comp.attack.value = .004; comp.release.value = .22;
  out = C.createGain(); out.gain.value = vol; out.connect(comp).connect(C.destination);
  dry = C.createGain(); dry.gain.value = 2.3; dry.connect(out); wet = C.createGain(); wet.gain.value = .9;
  const ir = C.createBuffer(2, C.sampleRate * 3.2, C.sampleRate); // 洞窟の残響
  for (let ch = 0; ch < 2; ch++) { const d = ir.getChannelData(ch); let lp = 0; for (let i = 0; i < d.length; i++) { const t = i / C.sampleRate, k = Math.max(.05, .55 - t * .17); lp += ((Math.random() * 2 - 1) - lp) * k; d[i] = lp * Math.exp(-t * 1.9) * (t < .018 ? t / .018 : 1); } for (const [t, g] of [[.031, .8], [.057, .6], [.092, .5], [.141, .35]]) d[Math.floor((t + ch * .006) * C.sampleRate)] += g; }
  const cv = C.createConvolver(); cv.buffer = ir; const hp = C.createBiquadFilter(); hp.type = 'highpass'; hp.frequency.value = 140; wet.connect(hp).connect(cv).connect(out);
  amb = C.createGain(); amb.gain.value = .5; amb.connect(out); mus = C.createGain(); mus.gain.value = musicOn ? .8 : 0; mus.connect(out); mus.connect(wet);
  noise = C.createBuffer(1, C.sampleRate * 4, C.sampleRate); const n = noise.getChannelData(0); for (let i = 0; i < n.length; i++) n[i] = Math.random() * 2 - 1;
  return C;
}
/** 音の出口。pan は左右、send は残響の量。 */
function bus(g = 1, pan = 0, send = .3) { const a = C.createGain(); a.gain.value = g; let e = a; if (C.createStereoPanner) { e = C.createStereoPanner(); e.pan.value = Math.max(-1, Math.min(1, pan)); a.connect(e); } e.connect(dry); const s = C.createGain(); s.gain.value = send; e.connect(s).connect(wet); return a; }
function tone(to, t, f0, f1, dur, g, type = 'sine', att = .003) { const o = C.createOscillator(), a = C.createGain(); o.type = type; o.frequency.setValueAtTime(f0, t); if (f1 !== f0) o.frequency.exponentialRampToValueAtTime(Math.max(12, f1), t + dur * .8); a.gain.setValueAtTime(0, t); a.gain.linearRampToValueAtTime(g, t + att); a.gain.exponentialRampToValueAtTime(.0001, t + dur); o.connect(a).connect(to); o.start(t); o.stop(t + dur + .02); }
function hiss(to, t, dur, g, type, f0, f1, q = 1, att = .002) { const s = C.createBufferSource(), f = C.createBiquadFilter(), a = C.createGain(); s.buffer = noise; f.type = type; f.Q.value = q; f.frequency.setValueAtTime(f0, t); if (f1) f.frequency.exponentialRampToValueAtTime(f1, t + dur); a.gain.setValueAtTime(0, t); a.gain.linearRampToValueAtTime(g, t + att); a.gain.exponentialRampToValueAtTime(.0001, t + dur); s.connect(f).connect(a).connect(to); s.start(t, Math.random() * 3); s.stop(t + dur + .02); }
const R = (a, b) => a + Math.random() * (b - a);
const bellPart = (b, t, f, g, d) => [[1, 1], [2.01, .6], [2.76, .5], [3.9, .28], [5.4, .22], [.5, .6]].forEach(([k, a]) => tone(b, t, f * k, f * k, d / Math.sqrt(k + .3), g * a));
const FX = {
  step(o) { const b = bus((o.g || 1) * .5, R(-.12, .12), .16), t = now(), m = o.mat || 'stone';
    if (m === 'wood') { tone(b, t, R(150, 190), 80, .11, .5); hiss(b, t, .05, .25, 'bandpass', R(500, 800), 0, 2); if (Math.random() < .12) tone(b, t + .03, R(300, 360), R(250, 290), .16, .05, 'sawtooth', .04); }
    else if (m === 'grass') { hiss(b, t, .11, .32, 'bandpass', R(1500, 2300), 700, .8, .015); tone(b, t, 90, 50, .07, .3); }
    else if (m === 'gravel') { for (let i = 0; i < 5; i++) hiss(b, t + R(0, .08), .035, .32, 'bandpass', R(1500, 4200), 0, 2.5); }
    else if (m === 'metal') { hiss(b, t, .05, .25, 'highpass', 2600); tone(b, t, R(820, 900), 800, .12, .09, 'triangle'); tone(b, t, 120, 60, .08, .4); }
    else if (m === 'coin') { for (let i = 0; i < 5; i++) tone(b, t + R(0, .1), R(2600, 5200), 2600, .12, .10, 'triangle'); hiss(b, t, .09, .2, 'highpass', 3500); }
    else if (m === 'cloth') { hiss(b, t, .09, .25, 'lowpass', 900, 300); tone(b, t, 80, 50, .07, .35); }
    else if (m === 'water') { hiss(b, t, .22, .5, 'bandpass', R(500, 900), 1700, 1.2, .03); tone(b, t + .03, R(300, 400), 700, .1, .08); }
    else { hiss(b, t, .045, .42, 'bandpass', R(1100, 1700), 600, 1.3); tone(b, t, R(105, 130), 55, .075, .6); hiss(b, t + .035, .05, .10, 'highpass', 3200); } },
  land(o) { const b = bus(Math.min(1, .3 + (o.v || 1) * .1), 0, .3), t = now(); tone(b, t, 95, 38, .2, .9); hiss(b, t, .1, .35, 'lowpass', 1200, 200); },
  splash() { const b = bus(.7, 0, .5), t = now(); hiss(b, t, .55, .6, 'bandpass', 420, 2300, .8, .03); tone(b, t, 180, 70, .25, .5); for (let i = 0; i < 5; i++) tone(b, t + .15 + R(0, .4), R(400, 900), R(900, 1500), .07, .07); },
  draw() { const b = bus(.4, .15, .1), t = now(); for (let i = 0; i < 9; i++) hiss(b, t + i * .075 + R(0, .02), .05, .12 + i * .012, 'bandpass', 420 + i * 45, 0, 9); tone(b, t, 90, 145, .8, .07, 'sawtooth', .3); },
  shoot(o) { const p = o.p === undefined ? 1 : o.p, b = bus(.75, .08, .35), t = now(); tone(b, t, 190 + 60 * p, 85, .22, .55, 'triangle'); tone(b, t, 410 + 90 * p, 260, .12, .18, 'sawtooth'); hiss(b, t, .28, .4 * p + .1, 'bandpass', 2600, 700, 1.1, .008); tone(b, t, 70, 45, .1, .7); },
  reload() { const b = bus(.45, .2, .12), t = now(); [0, .22, .4, .56].forEach(k => { hiss(b, t + k, .09, .2, 'bandpass', R(1800, 2800), 1200, 2, .02); tone(b, t + k + .06, R(620, 760), 420, .05, .15, 'triangle'); }); },
  arrowHit(o) { const b = bus((o.g || 1) * .7, o.pan || 0, .4), t = now(); if (o.mat === 'wood') { tone(b, t, 260, 110, .13, .8); tone(b, t + .01, 95, 88, .22, .22, 'triangle'); hiss(b, t, .04, .5, 'bandpass', 1300); } else { hiss(b, t, .05, .6, 'highpass', 2400); tone(b, t, R(1300, 1700), 900, .08, .2, 'triangle'); tone(b, t, 160, 70, .08, .5); } },
  lootHit(o) { const b = bus(.85, o.pan || 0, .35), t = now(); tone(b, t, 320, 120, .14, .7); hiss(b, t, .07, .5, 'bandpass', 1900, 800); [0, .02, .05].forEach(k => tone(b, t + k, R(1800, 3200), 1500, .12, .1, 'triangle')); },
  grab() { const b = bus(.6, 0, .15), t = now(); hiss(b, t, .12, .3, 'bandpass', 700, 1500, 1, .03); tone(b, t + .04, 130, 200, .13, .4); tone(b, t + .1, 520, 780, .12, .12, 'triangle'); },
  drop() { const b = bus(.45, 0, .15), t = now(); tone(b, t, 220, 120, .12, .35); hiss(b, t, .1, .2, 'bandpass', 1300, 500, 1, .02); },
  throw() { const b = bus(.6, 0, .2), t = now(); hiss(b, t, .3, .5, 'bandpass', 400, 1400, .9, .08); },
  bump(o) { const m = Math.min(1.3, (o.m || 3) / 6), b = bus(Math.min(1, .35 + (o.v || 1) * .12), o.pan || 0, .45), t = now(); tone(b, t, 150 - m * 60, 40, .22 + m * .12, .95); hiss(b, t, .12, .45, 'lowpass', 1600, 250); if (o.crack) for (let i = 0; i < 7; i++) hiss(b, t + .02 + R(0, .16), .03, .5, 'highpass', R(2000, 5200)); },
  break() { const b = bus(.95, 0, .6), t = now(); tone(b, t, 120, 32, .4, 1); hiss(b, t, .3, .9, 'highpass', 1500); for (let i = 0; i < 18; i++) { const k = t + .03 + Math.pow(Math.random(), 1.6) * .8; tone(b, k, R(1500, 5200), R(1200, 3500), .1, .13, 'triangle'); hiss(b, k, .03, .2, 'highpass', 3500); } },
  coin() { const b = bus(.45, 0, .3), t = now(); [1319, 1976].forEach((f, i) => { tone(b, t + i * .06, f, f, .35, .3, 'triangle'); tone(b, t + i * .06, f * 2.4, f * 2.4, .14, .08); }); },
  bank() { const b = bus(.7, 0, .6), t = now(); [587, 740, 880, 1175].forEach((f, i) => { tone(b, t + i * .085, f, f, .7, .26, 'triangle'); tone(b, t + i * .085, f * 2, f * 2, .4, .08); }); for (let i = 0; i < 12; i++) tone(b, t + .25 + i * .045 + R(0, .03), R(2600, 5200), 2800, .1, .10, 'triangle'); tone(b, t, 98, 73, .7, .7); },
  gate() { const b = bus(.75, 0, .9), t = now(); [[0, 98], [0, 147], [.75, 110], [.75, 165]].forEach(([k, f]) => { [1, 2, 3, 4].forEach(h => { const o = C.createOscillator(), a = C.createGain(); o.type = 'sawtooth'; o.frequency.setValueAtTime(f * h * .985, t + k); o.frequency.linearRampToValueAtTime(f * h, t + k + .14); a.gain.setValueAtTime(0, t + k); a.gain.linearRampToValueAtTime(.14 / h, t + k + .12); a.gain.setValueAtTime(.14 / h, t + k + .5 + k * .6); a.gain.linearRampToValueAtTime(0, t + k + .95 + k); o.connect(a).connect(b); o.start(t + k); o.stop(t + k + 2.2); }); }); hiss(b, t + .5, 2.2, .5, 'lowpass', 120, 260, 1, .6); for (let i = 0; i < 6; i++) tone(b, t + .7 + i * .26, 60, 38, .2, .5); },
  bell() { const b = bus(.6, 0, 1), t = now(); bellPart(b, t, 196, .34, 5.5); hiss(b, t, .05, .3, 'bandpass', 2300); },
  idol() { const b = bus(.32, 0, .6), t = now(); bellPart(b, t, R(1480, 1560), .22, .9); },
  roundEnd() { const b = bus(.7, 0, .8), t = now(); [[0, 293.7], [.18, 440], [.36, 587.3], [.62, 880]].forEach(([k, f]) => { tone(b, t + k, f, f, 1.6, .26, 'triangle', .01); tone(b, t + k, f / 2, f / 2, 1.8, .2, 'sine', .02); }); bellPart(b, t + .62, 293.7, .12, 3.5); },
  down() { const b = bus(.8, 0, .8), t = now(); tone(b, t, 220, 55, 1.3, .6, 'triangle', .02); tone(b, t, 233, 52, 1.5, .3, 'sawtooth', .05); [0, .9, 1.8].forEach(k => { tone(b, t + .7 + k, 62, 40, .16, .9); tone(b, t + .92 + k, 56, 38, .16, .6); }); },
  revive() { const b = bus(.6, 0, .9), t = now(); [440, 554, 659, 880, 1109].forEach((f, i) => tone(b, t + i * .07, f, f, 1.1, .16, 'sine', .04)); hiss(b, t, .9, .12, 'bandpass', 900, 5200, 2, .4); },
  ui() { const b = bus(.28, 0, .06), t = now(); tone(b, t, 880, 1250, .05, .4, 'triangle'); hiss(b, t, .02, .2, 'highpass', 4000); },
  select() { const b = bus(.32, 0, .2), t = now(); tone(b, t, 660, 660, .09, .4, 'triangle'); tone(b, t + .07, 990, 990, .16, .4, 'triangle'); },
  drip() { const b = bus(R(.08, .22), R(-.9, .9), 1), t = now(), f = R(700, 1500); tone(b, t, f, f * 1.9, .06, .7); if (Math.random() < .4) tone(b, t + .09, f * 1.3, f * 2.2, .05, .4); },
};
const LIST = [['環境', [['drip', '水のしずく'], ['bell', '鐘楼の鐘']]], ['足音', [['step', '石', { mat: 'stone', g: 1.6 }], ['step', '木', { mat: 'wood', g: 1.6 }], ['step', '苔', { mat: 'grass', g: 1.6 }], ['step', '砂利', { mat: 'gravel', g: 1.6 }], ['step', '金貨', { mat: 'coin', g: 1.6 }], ['step', '水', { mat: 'water', g: 1.4 }]]],
  ['弓', [['draw', '引く'], ['shoot', '放つ'], ['arrowHit', '石に刺さる', {}], ['arrowHit', '木に刺さる', { mat: 'wood' }], ['lootHit', '戦利品に当たる', {}], ['reload', 'リロード']]],
  ['運搬', [['grab', '掴む'], ['drop', '降ろす'], ['throw', '投げる'], ['bump', 'ぶつける（軽い）', { v: 3, m: 2 }], ['bump', 'ぶつける（重い・ひび）', { v: 7, m: 9, crack: 1 }], ['break', '割れる'], ['idol', '聖像の鈴']]],
  ['試合', [['gate', '搬入口が動く'], ['bank', '搬入できた'], ['roundEnd', 'ラウンド終了'], ['down', '倒れた'], ['revive', '復活'], ['select', '決定']]]];

function loop(key, type, f, q, g) { const s = C.createBufferSource(), fl = C.createBiquadFilter(), a = C.createGain(), p = C.createStereoPanner ? C.createStereoPanner() : C.createGain(); s.buffer = noise; s.loop = true; fl.type = type; fl.frequency.value = f; fl.Q.value = q; a.gain.value = g; s.connect(fl).connect(a).connect(p).connect(amb); const w = C.createGain(); w.gain.value = .25; p.connect(w).connect(wet); s.start(0, Math.random() * 3); return live[key] = { g: a.gain, f: fl.frequency, p: p.pan }; }
function ambience() {
  loop('wind', 'bandpass', 260, 1.4, .10); loop('air', 'lowpass', 110, .7, .42); loop('fall', 'lowpass', 900, .5, 0); loop('fallHi', 'bandpass', 2600, .6, 0); loop('river', 'bandpass', 620, .8, 0); loop('fire', 'lowpass', 420, .8, 0);
  const lfo = C.createOscillator(), lg = C.createGain(); lfo.frequency.value = .07; lg.gain.value = 120; lfo.connect(lg).connect(live.wind.f); lfo.start();
  for (const [f, g] of [[48.9, .10], [73.6, .06], [97.6, .03]]) { const o = C.createOscillator(), a = C.createGain(), l = C.createOscillator(), k = C.createGain(); o.frequency.value = f; a.gain.value = g; l.frequency.value = .05 + f / 900; k.gain.value = g * .6; l.connect(k).connect(a.gain); o.connect(a).connect(amb); o.start(); l.start(); }
  timers.push(setInterval(() => { if (on && C.state === 'running' && Math.random() < .5) FX.drip({}); }, 900));
  timers.push(setInterval(() => { if (!on || C.state !== 'running') return; const f = live.fireK || 0; if (f > .05 && Math.random() < f * .8) { const b = bus(f * .3, R(-.4, .4), .1); hiss(b, now(), .02 + Math.random() * .03, .5, 'highpass', R(1400, 4000)); } }, 130));
}
/** 曲: ニ短調の静かな撥弦と持続音。毎小節その場で選ぶので同じ繰り返しにならない。 */
const CH = [[146.8, 220, 349.2], [116.5, 233.1, 349.2], [98, 196, 293.7], [110, 220, 329.6], [146.8, 293.7, 440], [87.3, 174.6, 261.6], [116.5, 174.6, 293.7], [110, 164.8, 277.2]];
const SC = [293.7, 349.2, 392, 440, 466.2, 587.3, 698.5, 784, 880];
let bar = 0, last = 4, next = 0;
function pluck(t, f, g) { const b = C.createGain(); b.gain.value = g; b.connect(mus); tone(b, t, f, f, 2.4, .32, 'triangle', .004); tone(b, t, f * 2.003, f * 2.003, 1.1, .10, 'sine', .003); tone(b, t, f * 3.01, f * 3.01, .4, .05, 'sine', .002); hiss(b, t, .02, .12, 'bandpass', f * 4, 0, 2); }
function music() { const BAR = 4.8; next = now() + .3; const go = () => { while (next < now() + 1.2) { const c = CH[bar % 8], dens = [.35, .5, .6, .45][(bar >> 2) % 4]; c.forEach((f, i) => { [-1.2, 1.4].forEach(d => { const o = C.createOscillator(), a = C.createGain(), l = C.createBiquadFilter(); o.type = 'sawtooth'; o.frequency.value = f; o.detune.value = d * 4; l.type = 'lowpass'; l.frequency.setValueAtTime(240, next); l.frequency.linearRampToValueAtTime(620, next + 2.4); l.frequency.linearRampToValueAtTime(240, next + BAR + .8); a.gain.setValueAtTime(0, next); a.gain.linearRampToValueAtTime(.045 / (i * .4 + 1), next + 1.6); a.gain.linearRampToValueAtTime(0, next + BAR + 1.1); o.connect(l).connect(a).connect(mus); o.start(next); o.stop(next + BAR + 1.2); }); });
    pluck(next, c[0], .5); for (let i = 1; i < 8; i++) if (Math.random() < dens) { last = Math.max(0, Math.min(SC.length - 1, last + Math.floor(R(-2, 3)))); pluck(next + i * BAR / 8 + R(0, .015), SC[last], R(.22, .42)); } bar++; next += BAR; } }; go(); timers.push(setInterval(go, 400)); }
const api = {
  LIST, FX, get ready() { return !!C && C.state === 'running'; },
  start() { if (!C) { init(); ambience(); music(); } if (C.state !== 'running') C.resume(); },
  play(n, o = {}) { if (C && on && C.state === 'running') FX[n](o); },
  volume(v) { vol = v; if (out) out.gain.setTargetAtTime(on ? v : 0, now(), .05); }, mute(m) { on = !m; if (out) out.gain.setTargetAtTime(on ? vol : 0, now(), .05); }, music(v) { musicOn = v; if (mus) mus.gain.setTargetAtTime(v ? .8 : 0, now(), .3); }, get muted() { return !on; }, get musicOn() { return musicOn; },
  /** 聞いている場所に合わせて環境音を変える。 */
  place({ fall, fallPan, river, fire, deep, wet: under }) { if (!C) return; const t = now(), s = (p, v) => p && p.setTargetAtTime(v, t, .35); s(live.fall.g, fall * .75); s(live.fallHi.g, fall * fall * .16); s(live.fall.p, fallPan); s(live.fallHi.p, fallPan); s(live.river.g, river * .11); s(live.fire.g, fire * .20); live.fireK = fire; s(live.wind.g, deep ? .02 : .10); s(live.air.f, under ? 60 : deep ? 170 : 110); s(wet.gain, deep ? 1.3 : .9); },
  _test(ctx) { init(ctx); return { FX, ambience, music, dry }; }, pause() { if (C) C.suspend(); }, stopTimers() { timers.forEach(clearInterval); timers = []; },
};
root.BowSound = api;
})(window);
