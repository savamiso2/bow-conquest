"""「ラウンド1〜3」とカウントダウンの数字。ロゴと同じ描き方。python3 rounds.py で out/ に書き出す。"""
import os
from final import *
CREAM = ["#ffffff", "#fff3d0", "#f0cf8c", "#b8701c", "#743f14"]
DIGIT = {
 1: [(270,32),(289,16),(303,15),(305,110),(285,112),(284,44),(273,51)],
 2: [(264,27),(273,17),(301,15),(310,24),(309,56),(287,89),(287,92),(311,91),(312,110),(262,112),(261,92),(290,52),(290,35),(281,35),(280,47),(263,48)],
 3: [(264,18),(305,15),(311,21),(309,52),(302,61),(311,70),(310,101),(301,110),(264,113),(262,95),(290,93),(291,72),(272,73),(271,55),(289,52),(290,34),(264,36)],
 4: [(281,15),(304,14),(305,67),(315,67),(316,85),(305,86),(306,110),(286,111),(285,87),(260,88),(258,71),(275,69),(285,68),(285,42),(275,69),(258,71)],
 5: [(265,18),(308,15),(309,33),(283,35),(283,50),(302,49),(311,58),(310,100),(300,110),(263,113),(261,95),(290,93),(291,68),(264,69)],
}
KANA = [
 [[(20,31),(56,28),(57,41),(21,44)], [(12,53),(61,49),(64,52),(62,74),(45,104),(29,111),(21,98),(36,89),(47,68),(13,68)]],
 [[(97,18),(111,17),(112,34),(98,35)], [(68,36),(136,31),(139,34),(137,68),(119,99),(98,109),(90,96),(109,87),(122,65),(123,46),(83,49),(84,69),(70,71)]],
 [[(147,36),(160,31),(173,46),(161,55)], [(185,38),(200,43),(193,75),(173,98),(151,107),(145,93),(164,84),(178,66)]],
 [[(206,22),(221,20),(222,49),(249,63),(243,79),(222,69),(224,108),(208,111)]],
]
CAVE = [(82,47),(124,44),(122,66),(108,88),(90,92),(80,82)]

def draw(L, groups, cave=None, shine=0):
    """groups=[(字の多角形のリスト, 色)]"""
    ms = [(L.mask(p), c) for p, c in groups]
    al = np.logical_or.reduce([m for m, _ in ms]); b = extrude(al, 0, 6)
    cv = L.mask([cave]) if cave else np.zeros_like(al)
    L.put(shrink(grow(b | cv, 6), 2), INK)
    spec = [(shine,22),(shine+27,5)] if shine else [(54,12),(70,4),(140,14),(158,4),(232,12),(248,4),(334,13),(351,4)]
    for m, c in ms:
        L.put(extrude(m,0,6) & ~al, c[4]); L.put(extrude(m,0,3) & ~al, c[3])
        L.put(m, c[1]); L.put(m & ~sh(m,0,-4), c[2])
        L.put(m & bands(L.w, L.h, spec) & sh(m,0,-4), c[0]); L.put(m & ~sh(m,0,1), c[0])
    L.put(cv & ~al, INK)

def small_eyes(L, look, lid):
    for x in (86, 104):
        if lid == 2: L.put(L.mask([box(x+1,62,x+15,64)]), "#e8c88a"); continue
        w = L.mask([[(x,56),(x+15,54),(x+15,63),(x+11,69),(x+4,69),(x,65)]])
        L.put(w, "#fff8dc"); L.put(w & ~sh(w,0,-1), "#e8c88a")
        px = x+(8 if look > 0 else 2)
        L.put(L.mask([box(px,54,px+6,63)]) & w, INK); L.put(L.mask([box(px+3,56,px+5,58)]), "#ffffff")

def round_(n, look=1, lid=0, shine=0, thief=True):
    L = Logo(320, 132)
    draw(L, [(p, G) for p in KANA] + [([DIGIT[n]], CREAM)], CAVE, shine)
    if thief: small_eyes(L, look, lid)
    gem(L, 236, 29, 10, RUBY); gem(L, 252, 24, 10, SAPH)
    return L.image()

def count(n):
    L = Logo(80, 112)
    k = .92; xs = [x for x, _ in DIGIT[n]]; cx = (min(xs)+max(xs))/2
    draw(L, [([[(40+(x-cx)*k, 54+(y-64)*k) for x, y in DIGIT[n]]], G)], shine=70)
    return L.image()

RF = [("dark",dict(thief=False),6),("left",dict(look=-1),6),("blink",dict(lid=2),2),("main",dict(),18)] + \
     [(f"shine{i+1}",dict(shine=70+i*70),1) for i in range(5)] + [("hold",dict(),10)]
if __name__ == "__main__":
    os.makedirs("out/round_frames", exist_ok=True)
    for n in (1,2,3):
        round_(n).save(f"out/round{n}.png")
        for i,(a,k,t) in enumerate(RF): round_(n,**k).save(f"out/round_frames/r{n}_{i:02d}_{a}.png")
    for n in DIGIT: count(n).save(f"out/count{n}.png")
    open("out/round_frames/timing.txt","w").write("# コマ名 表示tick(1tick=50ms)\n"+"".join(f"{i:02d}_{a} {t}\n" for i,(a,_,t) in enumerate(RF)))
