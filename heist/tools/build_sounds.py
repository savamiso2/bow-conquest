#!/usr/bin/env python3
"""preview-map/snd の録音（CC0、出典は同じ所の CREDITS.md）を切り出して重ね、ゲーム用の効果音 heist/sounds/*.ogg を作る。
電子音・音階のあるチャイム・曲は使わない。直したら build_pack.py も回す（sounds.json はそちらが書く）。
要: numpy, ffmpeg（libvorbis）"""
import json, os, random, shutil, subprocess
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SND, OUT, SR = os.path.join(ROOT, "preview-map", "snd"), os.path.join(ROOT, "sounds"), 44100
raw = subprocess.run(["ffmpeg", "-v", "error", "-i", os.path.join(SND, "hits.mp3"), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"], capture_output=True, check=True).stdout
hits = np.frombuffer(raw, np.float32)
shift = int(np.argmax(np.abs(hits[:SR // 3]) > .4)) / SR - .1      # 圧縮で付く頭の空白
bank = json.load(open(os.path.join(SND, "hits.json")))
rnd = random.Random(26)
last = {}


def lowhigh(x, lp, hp):
    if not (lp or hp):
        return x
    f = np.fft.rfftfreq(len(x), 1 / SR)
    k = 1 / np.sqrt(1 + (f / lp) ** 4) if lp else 1 / np.sqrt(1 + (hp / np.maximum(f, 1)) ** 4)
    return np.fft.irfft(np.fft.rfft(x) * k, len(x))


def h(name, g=1, t=0, r=1, len=None, lp=0, hp=0, i=None):
    """録音を1つ置く: g 強さ、t 秒後、r 速さ（低いほど重い音）。"""
    n = bank[name]
    k = i if i is not None else rnd.randrange(n.__len__())
    if i is None and n.__len__() > 1 and last.get(name) == k:
        k = (k + 1) % n.__len__()
    last[name] = k
    at, ln = n[k]
    ln = min(ln, len or 99)
    x = hits[int((at + shift) * SR):int((at + shift + ln) * SR)].astype(float)
    r *= rnd.uniform(.97, 1.03)
    x = np.interp(np.arange(0, x.size - 1, r), np.arange(x.size), x)
    x = lowhigh(x, lp, hp) * g * rnd.uniform(.92, 1.05)
    m = min(x.size, int((.3 * ln if len else .01) * SR))
    x[-m:] *= np.linspace(1, 0, m)
    return t, x


KIND = {"wood": ("plank", "woodL", "woodH"), "metal": ("plateL", "plateM", "plateH"), "stone": ("mine", "mine", "soft"), "pot": ("porcelain", "glassL", "glassH")}
S = {
    # 運ぶ
    "grab": lambda: [h("cloth", .6), h("dropL", .4, .05, 1.1)],
    "release": lambda: [h("place", .7, r=.8), h("cloth", .3, .02)],
    "throw": lambda: [h("swing", .8), h("cloth", .5)],
    "snap": lambda: [h("string", .8, r=.7), h("cloth", .5, .03)],                      # 引っぱりすぎて手が外れた
    "tug": lambda: [h("cloth", .7, r=.8, lp=900), h("leather", .6, .06, .7, lp=900), h("leather", .4, .22, .65, lp=800)],   # 綱引き（きしみは耳ざわりなので使わない）
    "tuck": lambda: [h("cloth", .6, r=1.1, len=.22, lp=1600)],                         # スニークで頭になる・戻る
    "idol": lambda: [h("idol", .6, r=.95)],
    "crack": lambda: [h("glassL", .5, len=.4, r=.85), h("woodL", .3, r=.8)],
    # 搬入
    "bank": lambda: [h("woodH", .7, r=.8), h("coins", .9, .08, i=0), h("coins", .65, .34, i=1), h("latch", .4, .72, .85)],
    "lift": lambda: [h("air", .6, r=.55), h("chain", .35, .05, .8), h("chain", .3, .4, .9)],   # 柱に吸い上げられる
    "coins": lambda: [h("coins", .7, len=.6)],
    "gate": lambda: [h("slam", .6, r=.7)] + [h("chain", .3, .25 + i * .24, .7) for i in range(6)] + [h("grind", .4, .5, .5, lp=2200), h("slam", .8, 1.8, .6)],
    "gate_soon": lambda: [h("chain", .5, i * .3, .75) for i in range(3)] + [h("grind", .35, .3, .5, lp=1800)],
    # 試合
    "round_start": lambda: [h("slam", .7, r=.7), h("drum", .9, .5, .8, i=0), h("drum", .9, .95, .8, i=1)],
    "round_end": lambda: [h("drum", .9, 0, .8, i=0), h("drum", .9, .42, .8, i=1), h("bell", .5, .84, .5, i=0), h("drum", 1, .84, .7, i=0)],
    "down": lambda: [h("punch", .9), h("gasp", .5, .06, .9), h("soft", .7, .45, .8, lp=900), h("heart", .8, 1.1), h("heart", .55, 2.2)],
    "revive": lambda: [h("breath", .8, r=1.1, len=1.6), h("cloth", .6, .5), h("step_stone", .5, .8)],
    "kill": lambda: [h("punch", .9, r=.85), h("drum", .7, .01, 1.15), h("plateH", .4, .05, 1.2, len=.3), h("latch", .55, .3, 1.05)],   # 倒した（最後のカチッは特殊矢が戻った音）
    "headshot": lambda: [h("punch", .8, r=1.2), h("woodL", .5, r=1.3)],
    # 弓と道具
    "reload": lambda: [h("belt", .6), h("leather", .45, .28), h("woodL", .25, .52, 1.35)],
    "reload_done": lambda: [h("latch", .5, r=1.1), h("woodL", .3, .04, 1.3)],
    # ロビーと画面
    "join": lambda: [h("cloth", .6), h("step_stone", .7, .08), h("latch", .35, .16, .9)],
    "count": lambda: [h("woodH", .7, r=1.1)],
    "ui": lambda: [h("page", .5)],
    "select": lambda: [h("latch", .5)],
}
for k, (a, b, c) in KIND.items():
    S["hit_" + k] = lambda b=b: [h(b, .8), h("plank", .4, r=1.25)]
    S["bump_" + k] = lambda a=a, b=b: [h(a, .7), h("soft", .45, lp=1000)]
    S["slam_" + k] = lambda c=c: [h(c, .9, r=.9), h("soft", .7, r=.85, lp=1000)]
S["break_wood"] = lambda: [h("soft", .8, r=.8, lp=900), h("crackW", .9), h("plank", .6, .10), h("woodL", .4, .28), h("woodL", .3, .45, .9)]
S["break_metal"] = lambda: [h("soft", .8, r=.8, lp=900), h("plateH", .8, r=.85), h("chain", .4, .1), h("plateL", .4, .24), h("coins", .5, .3)]
S["break_pot"] = lambda: [h("soft", .6, r=.8, lp=900), h("glassH", .7, r=.72), h("porcelain", .6, .05, .9), h("porcelain", .3, .32), h("glassL", .2, .5, .8)]
S["break_stone"] = lambda: [h("soft", .9, r=.75, lp=900), h("mine", .8, r=.8), h("rubble", .5, .04, len=1.6, hp=200), h("mine", .35, .3)]
ONE = {"round_start", "round_end", "gate", "gate_soon", "revive", "down"}  # めったに鳴らない物は1種類

shutil.rmtree(OUT, ignore_errors=True)
os.makedirs(OUT)
total = 0
for name, make in S.items():
    for v in range(1 if name in ONE else 3):
        parts = make()
        buf = np.zeros(max(int(t * SR) + x.size for t, x in parts) + 200)
        for t, x in parts:
            buf[int(t * SR):int(t * SR) + x.size] += x
        w = int(.06 * SR)
        loud = np.sqrt(np.convolve(buf * buf, np.ones(w) / w, "same").max())
        buf *= min(.2 / loud, 1.6 / np.abs(buf).max())
        buf = np.where(np.abs(buf) > .6, np.sign(buf) * (.6 + .35 * np.tanh((np.abs(buf) - .6) / .35)), buf)
        p = os.path.join(OUT, f"{name}_{v}.ogg")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "3", p], input=buf.astype(np.float32).tobytes(), check=True)
        total += os.path.getsize(p)
print(len(S), "種類", len(os.listdir(OUT)), "個", total // 1024, "KB")
