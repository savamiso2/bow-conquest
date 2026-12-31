"""「ヨコドリ」決定版。python3 final.py で out/ に書き出す。"""
import os
from kit import *
G = ["#fff6bd", "#ffd94f", "#f0a92c", "#b8701c", "#743f14"]; INK = "#170d12"
RUBY = ["#ffb09a", "#f04a48", "#b8202e", "#7a1024"]; SAPH = ["#c4ecff", "#58a8f8", "#2c64c8", "#1c3a86"]
W, H = 320, 160
HOME = ((231, 30), (252, 25))
_c = {}

class Shifted(Logo):
    """四隅に余白を残すため、全体を左上へ4ドット寄せる"""
    def mask(s, polys, tf=None): return super().mask(polys, lambda x, y: (x-4, y-4))

def gem(L, cx, cy, r, p):
    k = r*.8; o = [(cx,cy-r),(cx+k,cy),(cx,cy+r),(cx-k,cy)]
    L.put(grow(L.mask([o]), 4), INK); L.put(L.mask([o]), p[1])
    for t, c in (((o[2],o[1],(cx,cy)),p[3]), ((o[2],o[3],(cx,cy)),p[2]), ((o[0],o[3],(cx,cy)),p[0])): L.put(L.mask([t]), c)

def eyes(L, xs, y, look, lid, s=1):
    """look: -1左 0正面 1右。lid: 0開く 1半分 2閉じる 3にんまり"""
    for x in xs:
        if lid == 2: L.put(L.mask([box(x+2, y+14, x+24, y+17)]), "#e8c88a"); continue
        if lid == 3:
            a = L.mask([[(x,y+17),(x+13,y+5),(x+26,y+17),(x+21,y+19),(x+13,y+12),(x+5,y+19)]]); L.put(a, "#fff8dc"); continue
        w = L.mask([[(x,y+3),(x+25,y),(x+26,y+13),(x+20,y+22),(x+7,y+22),(x,y+15)]])
        if lid == 1: w &= ~L.mask([box(x-2, y-2, x+30, y+10)])
        L.put(w, "#fff8dc"); L.put(w & ~sh(w,0,-2), "#e8c88a")
        px = x+{-1:3, 0:9, 1:14}[look]
        L.put(L.mask([box(px, y, px+9, y+14)]) & w, INK)
        if lid == 0: L.put(L.mask([box(px+5, y+3, px+8, y+6)]), "#ffffff")

def hands(L, xs, y, up=0):
    for x, t in xs:
        f = L.mask([[(x+2,y+t),(x+5,y+t),(x+7,y+2+t),(x+7,y+12+t),(x+5,y+14+t),(x+2,y+14+t),(x,y+12+t),(x,y+2+t)]])
        L.put(grow(f,1), INK); L.put(f, "#c8323a"); L.put(f & ~sh(f,1,2), "#ff7a63"); L.put(f & ~sh(f,-1,-3), RUBY[3])

def logo(look=1, lid=0, thief=True, gems=HOME, shine=0, grab=True):
    L = Shifted(W, H)
    if not _c:
        _c["p"] = [L.mask(p) for p in (
            [[(16,34),(86,24),(90,28),(94,126),(18,134),(14,130),(13,110),(68,105),(67,90),(26,92),(24,74),(66,71),(65,49),(18,55),(14,51)]],
            [[(100,46),(184,38),(188,42),(190,134),(186,138),(102,132),(98,128),(98,113),(168,115),(167,62),(102,67),(98,63)]],
            [[(196,16),(218,13),(220,54),(256,72),(258,76),(250,95),(221,82),(223,138),(198,144),(196,140)]],
            [[(264,50),(281,46),(283,98),(268,102),(265,99)], [(290,22),(311,17),(313,20),(312,104),(294,136),(268,150),(258,136),(280,120),(291,98)]])]
        _c["cave"] = L.mask([[(98,60),(170,56),(172,118),(98,118)]])
        al = np.logical_or.reduce(_c["p"])
        _c["al"] = al; b = extrude(al,0,7) | _c["cave"]
        _c["out"] = shrink(grow(b, 7), 3) | L.mask([box(30,50,72,108)])  # 細いすき間も黒でふさぐ
    al, cave = _c["al"], _c["cave"]
    L.put(_c["out"], INK)
    for m in _c["p"]:
        e = extrude(m,0,7); L.put(e & ~al, G[4]); L.put(extrude(m,0,3) & ~al, G[3])
        L.put(m, G[1]); L.put(m & ~sh(m,0,-5), G[2])
        b = [(70,14),(90,4),(186,16),(208,4),(290,14),(310,4),(376,12)]
        if shine: b = [(shine,26),(shine+32,6)]
        L.put(m & bands(W,H,b) & sh(m,0,-5), G[0]); L.put(m & ~sh(m,0,2), G[0])
    L.put(cave & ~_c["p"][1], INK)
    if thief: eyes(L, (108,137), 73, look, lid)
    if thief and grab: hands(L, ((103,2),(111,0),(119,1),(143,1),(151,0),(159,2)), 107)
    for g, p in zip(gems or (), (RUBY, SAPH)):
        if g: gem(L, *g, 13, p)
    if not shine: spark(L, 26, 36, 5); spark(L, 302, 108, 4)
    return L.image()

def icon():
    """64x64。サーバー一覧用に「コ」だけを描き直したもの"""
    L = Logo(64, 64)
    m = L.mask([[(5,8),(56,4),(60,8),(60,53),(56,57),(8,54),(4,50),(4,42),(47,43),(46,17),(7,20),(4,17)]])
    cave = L.mask([box(4,14,48,46)]); e = extrude(m,0,4)
    L.put(grow(e|cave, 2), INK); L.put(e, G[4]); L.put(extrude(m,0,2), G[3]); L.put(m, G[1])
    L.put(m & ~sh(m,0,-3), G[2]); L.put(m & bands(64,64,[(32,9),(44,3),(88,9)]) & sh(m,0,-3), G[0]); L.put(m & ~sh(m,0,1), G[0])
    L.put(cave & ~m, INK)
    for x in (8, 27):
        w = L.mask([[(x,23),(x+17,21),(x+17,31),(x+13,36),(x+4,36),(x,32)]])
        L.put(w, "#fff8dc"); L.put(w & ~sh(w,0,-1), "#e8c88a"); L.put(L.mask([box(x+9,21,x+16,31)]) & w, INK); L.put(L.mask([box(x+13,23,x+15,25)]), "#ffffff")
    for x in (7,12,17,31,36,41):
        f = L.mask([box(x,39+(x not in (12,36)),x+4,47+(x not in (12,36)))]); L.put(grow(f,1), INK); L.put(f, "#c8323a"); L.put(f & ~sh(f,1,1), "#ff7a63"); L.put(f & ~sh(f,0,-2), RUBY[3])
    return L.image()

def path(t, a, b=(140, 92), lift=26):
    return (round(a[0]+(b[0]-a[0])*t), round(a[1]+(b[1]-a[1])*t-lift*4*t*(1-t)))

A, B = HOME
# (名前, 絵, 表示するtick)
FRAMES = [
    ("dark",   dict(thief=False), 10),
    ("peek",   dict(look=-1, lid=1, grab=False), 3),
    ("left",   dict(look=-1), 10),
    ("blink",  dict(lid=2), 2),
    ("logo",   dict(), 34),
    ("shine1", dict(shine=60), 1), ("shine2", dict(shine=130), 1), ("shine3", dict(shine=200), 1),
    ("shine4", dict(shine=270), 1), ("shine5", dict(shine=340), 1), ("shine6", dict(shine=410), 1),
    ("hold",   dict(), 12),
    ("steal1", dict(gems=(path(.25,A), B)), 1), ("steal2", dict(gems=(path(.55,A), path(.25,B))), 1),
    ("steal3", dict(gems=(path(.85,A), path(.55,B))), 1), ("steal4", dict(gems=(None, path(.85,B))), 1),
    ("grin",   dict(lid=3, gems=None), 16),
    ("gone",   dict(thief=False, gems=None), 8),
]
if __name__ == "__main__":
    os.makedirs("out/frames", exist_ok=True)
    ims = [(n, logo(**k), t) for n, k, t in FRAMES]
    for i, (n, im, t) in enumerate(ims): im.save(f"out/frames/{i:02d}_{n}.png")
    logo().save("out/logo.png"); icon().save("out/icon64.png")
    with open("out/frames/timing.txt", "w") as f:
        f.write("# コマ名 表示tick(1tick=50ms)\n" + "".join(f"{i:02d}_{n} {t}\n" for i,(n,_,t) in enumerate(ims)))
