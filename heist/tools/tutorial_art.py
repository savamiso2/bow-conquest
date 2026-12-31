"""チュートリアルの看板（操作の絵と、手描きの短い名前）。build_pack.py から呼ばれる。単体で動かすと /tmp/tut/boards.png に並べて書き出す。"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "title"))
from kit import *
from final import G, INK, RUBY
from events import paint

NS = "bowheist"
W, H = 104, 104
# ひらがな。1字は 100x100 のマス。画ごとに通る点を並べる（なめらかにつなぐ）。("d", x, y) は濁点
KANA = {
 "つ": [[(4,38),(36,24),(68,20),(92,38),(86,66),(54,86),(32,88)]],
 "っ": [[(18,58),(42,48),(66,46),(82,60),(76,80),(54,92),(38,94)]],
 "か": [[(6,36),(40,30),(62,30),(68,48),(62,80),(50,92),(38,84)], [(40,6),(32,46),(10,90)], [(76,20),(88,34),(95,54)]],
 "む": [[(6,28),(34,30),(62,24)], [(32,6),(32,36),(32,58),(18,68),(10,54),(24,44),(34,58),(32,78),(44,90),(72,90),(84,80),(82,62)], [(74,22),(86,30),(93,42)]],
 "お": [[(6,30),(34,30),(60,24)], [(32,6),(32,50),(32,88),(16,84),(10,70),(34,54),(66,48),(88,60),(84,82),(58,90)], [(72,14),(84,22),(92,34)]],
 "く": [[(74,6),(50,28),(24,50),(50,70),(78,94)]],
 "の": [[(52,18),(46,52),(30,80),(12,72),(10,48),(28,22),(58,14),(86,32),(88,60),(70,84),(54,90)]],
 "は": [[(16,10),(10,48),(16,90)], [(36,32),(64,32),(94,28)], [(66,8),(68,48),(68,84),(48,92),(36,80),(52,68),(74,72),(94,88)]],
 "す": [[(4,26),(50,24),(96,20)], [(58,4),(58,36),(56,58),(40,62),(34,48),(48,38),(62,50),(60,74),(38,96)]],
 "な": [[(6,30),(30,28),(54,22)], [(32,6),(24,38),(8,64)], [(72,18),(84,26),(94,38)], [(64,42),(66,64),(66,84),(46,94),(32,82),(48,70),(72,76),(90,90)]],
 "け": [[(16,10),(10,48),(16,90)], [(36,34),(64,34),(94,30)], [(70,8),(72,44),(66,74),(48,94)]],
 "る": [[(20,12),(48,12),(74,8),(48,34),(16,62),(48,46),(80,50),(88,72),(68,92),(44,90),(40,76),(56,74),(66,88)]],
 "う": [[(32,8),(50,12),(68,18)], [(14,42),(44,32),(72,34),(82,54),(66,80),(40,96)]],
 "こ": [[(18,20),(48,18),(80,18),(70,28)], [(18,62),(18,82),(48,88),(88,84)]],
 "め": [[(22,16),(30,48),(46,78)], [(66,8),(56,46),(34,78),(12,78),(10,56),(32,32),(64,28),(90,46),(86,74),(62,92)]],
 "え": [[(32,6),(48,10),(66,14)], [(14,36),(46,34),(74,30),(48,58),(10,94),(38,68),(52,70),(58,90),(90,90)]],
 "あ": [[(12,24),(44,24),(80,18)], [(42,6),(38,46),(44,82)], [(68,36),(54,66),(28,88),(10,76),(22,54),(56,44),(86,56),(84,80),(58,94)]],
 "た": [[(6,28),(32,28),(60,22)], [(34,6),(24,50),(8,92)], [(54,48),(72,46),(90,44)], [(52,72),(56,88),(74,92),(94,88)]],
 "ま": [[(10,24),(48,24),(88,20)], [(16,48),(48,48),(84,44)], [(52,4),(52,48),(52,82),(32,94),(14,82),(32,68),(60,74),(88,90)]],
 "ふ": [[(36,4),(50,10),(66,16)], [(56,28),(42,44),(58,62),(56,86),(38,94),(26,86)], [(20,56),(14,72),(2,86)], [(78,54),(88,66),(98,82)]],
 "ろ": [[(18,12),(48,12),(76,8),(48,36),(14,66),(50,46),(82,54),(86,76),(64,92),(42,94)]],
}
KANA["げ"] = KANA["け"] + ["d"]; KANA["ば"] = KANA["は"] + ["d"]; KANA["が"] = KANA["か"] + ["d"]


def smooth(p, n=6):
    """通る点をなめらかにつなぐ（Catmull-Rom、尖った角はそのまま近くを通る）。"""
    q = [p[0]] + p + [p[-1]]; out = []
    for i in range(1, len(q) - 2):
        for k in range(n):
            t = k / n
            out.append(tuple(.5 * (2*q[i][j] + (q[i+1][j]-q[i-1][j])*t + (2*q[i-1][j]-5*q[i][j]+4*q[i+1][j]-q[i+2][j])*t*t + (3*q[i][j]-q[i-1][j]-3*q[i+1][j]+q[i+2][j])*t**3) for j in (0, 1)))
    return out + [p[-1]]


def kana(L, text, cy, size, gap=1):
    """真ん中揃えの1行。画は入りが太く、少し右上がり。"""
    m = np.zeros((L.h, L.w), bool)
    x0 = L.w/2 - (len(text)*(size+gap)-gap)/2
    for i, c in enumerate(text):
        def tf(u, v, ox=x0+i*(size+gap), oy=cy-size/2):
            X, Y = ox + u*size/100, oy + v*size/100
            return X + (cy - Y)*.08, Y - (X - L.w/2)*.05
        polys = []
        for s in KANA[c]:
            if s == "d":
                for dx in (0, 17): polys.append([(76+dx, 0), (86+dx, -3), (93+dx, 14), (84+dx, 17)])
                continue
            pts = smooth(s); n = len(pts)
            for k, (a, b) in enumerate(zip(pts, pts[1:])):
                wide = 17 - 4*k/n
                d = math.hypot(b[0]-a[0], b[1]-a[1]) or 1; px, py = -(b[1]-a[1])/d*wide/2, (b[0]-a[0])/d*wide/2
                polys.append([(a[0]+px,a[1]+py), (b[0]+px,b[1]+py), (b[0]-px,b[1]-py), (a[0]-px,a[1]-py)])
                polys.append([(a[0]+wide/2*math.cos(t*math.pi/4), a[1]+wide/2*math.sin(t*math.pi/4)) for t in range(8)])
        m |= L.mask(polys, tf)
    return m


BONE, DUSK, DARK = "#f4e8cc", "#c9b088", "#8a6e4c"


def plate(L):
    """革の板。"""
    L.put(L.mask([box(0, 0, W, H)]), "#4a3040"); L.put(L.mask([box(6, 6, W-6, 8)]), "#6b4a5a"); L.put(L.mask([box(6, 66, W-6, H)]), "#2e1c28")


def frame(L):
    """金のふち。はみ出した所を隠すので、最後に描く。"""
    inner = L.mask([box(6, 6, W-6, H-6)]); L.put(~inner, INK)
    L.put(L.mask([box(2, 2, W-2, H-2)]) & ~L.mask([box(4, 4, W-4, H-4)]), G[3]); L.put(L.mask([box(2, 2, W-2, 4)]), G[1])
    for x in (9, W-12):
        for y in (9,): L.put(L.mask([box(x, y, x+3, y+3)]), G[1])


def solid(L, m, c, d):
    L.put(grow(m, 2), INK); L.put(m, c); L.put(m & ~sh(m, 0, -3), d)


def mouse(L, x, y, on=None):
    """on: left / right / wheel を金色に。"""
    body = L.mask([[(x+8,y),(x+28,y),(x+36,y+8),(x+36,y+34),(x+27,y+46),(x+9,y+46),(x,y+34),(x,y+8)]])
    solid(L, body, BONE, DUSK)
    top = L.mask([box(x, y, x+36, y+20)]) & body
    for side, b in (("left", box(x, y, x+17, y+20)), ("right", box(x+19, y, x+36, y+20))):
        if on == side:
            m = L.mask([b]) & body; L.put(m, RUBY[1]); L.put(m & ~sh(m, 0, -3), RUBY[2]); L.put(m & ~sh(m, 0, 2), RUBY[0])
    L.put(L.mask([box(x, y+20, x+36, y+22), box(x+17, y, x+19, y+20)]) & body, INK)
    L.put(L.mask([box(x+13, y+4, x+23, y+18)]), INK); c = RUBY if on == "wheel" else [DUSK, DUSK, DARK]
    L.put(L.mask([box(x+15, y+6, x+21, y+16)]), c[1]); L.put(L.mask([box(x+15, y+12, x+21, y+16)]), c[2])


def tip(L, a, b, w=6, c=G):
    """a から b への矢印。"""
    d = math.hypot(b[0]-a[0], b[1]-a[1]); ux, uy = (b[0]-a[0])/d, (b[1]-a[1])/d; px, py = -uy, ux; n = (b[0]-ux*w*1.3, b[1]-uy*w*1.3)
    m = L.mask([[(a[0]+px*w/3,a[1]+py*w/3),(n[0]+px*w/3,n[1]+py*w/3),(n[0]-px*w/3,n[1]-py*w/3),(a[0]-px*w/3,a[1]-py*w/3)]]) | L.mask([[(n[0]+px*w,n[1]+py*w), b, (n[0]-px*w,n[1]-py*w)]])
    L.put(grow(m, 2), INK); L.put(m, c[1])


def key(L, x, y, w, h, on=True):
    c = RUBY if on else ["", BONE, DUSK]
    L.put(L.mask([box(x-2, y-2, x+w+2, y+h+4)]), INK); L.put(L.mask([box(x, y, x+w, y+h+2)]), c[2]); L.put(L.mask([box(x, y, x+w, y+h-1)]), c[1])


def pot(L, cx, cy, k=1.0):
    P = lambda *p: [(cx+a*k, cy+b*k) for a, b in p]
    m = L.mask([P((-6,-14),(6,-14),(6,-10),(5,-7),(12,-1),(12,7),(6,14),(-6,14),(-12,7),(-12,-1),(-5,-7),(-6,-10))])
    solid(L, m, "#d8794a", "#9a4630"); L.put(L.mask([P((-12,1),(12,1),(12,5),(-12,5))]) & m, G[1]); L.put(L.mask([P((-9,-2),(-5,-5),(-5,0),(-9,0))]) & m, "#f7b080")


def face(L, x, y, s=26):
    b = lambda a, c, d, e: L.mask([box(x+a*s/8, y+c*s/8, x+d*s/8, y+e*s/8)])
    L.put(grow(b(0,0,8,8), 2), INK); L.put(b(0,0,8,8), "#d9a07a"); L.put(b(0,0,8,2)|b(0,2,1,3)|b(7,2,8,3), "#4a2c1c"); L.put(b(1,4,3,5)|b(5,4,7,5), "#ffffff"); L.put(b(2,4,3,5)|b(5,4,6,5), "#3a4ab0"); L.put(b(2.6,6,5.4,7), "#8a4a38")


def bow(L, x, y):
    pts = smooth([(x,y),(x+15,y+9),(x+19,y+22),(x+15,y+35),(x,y+44)]); m = np.zeros((L.h, L.w), bool)
    for a, b in zip(pts, pts[1:]):
        d = math.hypot(b[0]-a[0], b[1]-a[1]) or 1; px, py = -(b[1]-a[1])/d*2.6, (b[0]-a[0])/d*2.6
        m |= L.mask([[(a[0]+px,a[1]+py),(b[0]+px,b[1]+py),(b[0]-px,b[1]-py),(a[0]-px,a[1]-py)]])
    s = L.mask([[(x,y),(x+2,y),(x-8,y+22),(x+2,y+44),(x,y+44),(x-11,y+22)]])
    L.put(grow(m, 2) | grow(s, 1), INK); L.put(s, "#ffffff"); L.put(m, "#b8703a"); L.put(m & ~sh(m, -2, 0), "#e0a060")
    shaft(L, x-9, y+22, 32)


def shaft(L, x, y, n, c=None):
    c = c or ["#ffffff", "#d8dce8"]
    s = L.mask([box(x, y-1, x+n, y+2)]); t = L.mask([[(x+n-1,y-5),(x+n+9,y+.5),(x+n-1,y+6)]]); f = L.mask([[(x-3,y-5),(x+6,y-5),(x+9,y),(x+6,y+6),(x-3,y+6),(x,y)]])
    L.put(grow(s | t | f, 2), INK); L.put(s, "#c08a50"); L.put(t, c[1]); L.put(f, RUBY[1] if c[0] == "#ffffff" else c[1])


def grab(L):
    mouse(L, 14, 14, "left"); m = np.zeros((L.h, L.w), bool)
    pts = smooth([(52,40),(60,30),(68,34),(74,38)], 8)
    for a in pts: m |= L.mask([box(a[0]-1.5, a[1]-1.5, a[0]+2.5, a[1]+2.5)])
    L.put(grow(m, 2), INK); L.put(m, "#8ff0d8"); pot(L, 79, 38, 1.1)

def reel(L):
    mouse(L, 14, 14, "wheel"); pot(L, 82, 26, .75); pot(L, 64, 48, .95); tip(L, (62,30), (71,17), 5); tip(L, (88,42), (79,55), 5)

def put(L):
    key(L, 11, 40, 21, 14); tip(L, (21.5,52), (21.5,42), 5, [0, BONE]); mouse(L, 38, 14, "left"); pot(L, 85, 42, .7); tip(L, (85,14), (85,28), 5)
    L.put(L.mask([box(76, 54, 95, 57)]), G[3])

def throw(L):
    mouse(L, 14, 14, "right"); m = np.zeros((L.h, L.w), bool)
    for a in smooth([(56,54),(62,30),(74,22)], 5)[::2]: m |= L.mask([box(a[0]-2, a[1]-2, a[0]+2, a[1]+2)])
    L.put(grow(m, 1), INK); L.put(m, G[1]); pot(L, 82, 32, .95)

def shoot(L):
    mouse(L, 11, 14, "right"); bow(L, 63, 15)

def reload(L):
    key(L, 16, 20, 30, 30); L.put(L.mask([box(25,26,30,46), box(25,26,39,31), box(25,34,37,39)]), "#ffffff")
    for y in (22, 36, 50): shaft(L, 60, y, 24)

def swap(L):
    mouse(L, 12, 14, "wheel")
    for y, c in ((19, ["", "#f04a48"]), (31, ["", "#58a8f8"]), (43, ["", "#6fdc6a"]), (55, ["", "#c88cf4"])): shaft(L, 62, y, 22, c)

def tuck(L):
    key(L, 12, 28, 34, 22); tip(L, (29,46), (29,31), 7, [0, BONE]); tip(L, (52,39), (64,39), 5); face(L, 67, 26)

def roll(L):
    for x, y in ((27,14),(12,34),(27,34),(42,34)): key(L, x, y, 12, 13)
    face(L, 72, 28, 22); L.put(L.mask([box(68, 55, 96, 58)]), G[3]); tip(L, (72,18), (92,18), 5)

def revive(L):
    face(L, 14, 26, 24); tip(L, (44,38), (57,38), 6)
    L.put(L.mask([box(62, 54, 98, 60)]), INK); L.put(L.mask([box(64, 54, 96, 58)]), "#58a8f8")
    body = L.mask([box(74,28,87,43), box(69,28,73,42), box(88,28,92,42), box(75,43,80,54), box(81,43,86,54)]); L.put(grow(body, 2), INK); L.put(body, "#38b0b0"); L.put(body & L.mask([box(60,43,99,54)]), "#3a4ab0"); face(L, 73, 13, 14)


PANELS = [("grab", "つかむ", 27), ("reel", "のばす", 27), ("put", "おく", 27), ("throw", "なげる", 27), ("shoot", "うつ", 27), ("reload", "こめる", 27), ("swap", "かえる", 27),
          ("tuck", "あたま", 27), ("roll", "ころがる", 20), ("revive", "ふっかつ", 21)]


def panel(name, text, size):
    L = Logo(W, H); plate(L); globals()[name](L)
    paint(L, [(kana(L, text, 79, size), G, 1)], deep=2); frame(L)
    im = L.image().convert("RGBA").crop((0, 0, W, H)); return im


def build(pack):
    a = os.path.join(pack, "assets", NS); prov = []
    for i, p in enumerate(PANELS):
        f = os.path.join(a, "textures", "font", "tutorial", p[0] + ".png"); os.makedirs(os.path.dirname(f), exist_ok=True); panel(*p).save(f)
        prov.append({"type": "bitmap", "file": f"{NS}:font/tutorial/{p[0]}.png", "height": H, "ascent": H, "chars": [chr(0xE000 + i)]})
    json.dump({"providers": prov}, open(os.path.join(a, "font", "tutorial.json"), "w"), indent=1)
    # メニュー（game/Menu.java）の上に出すロゴ。2枚に分け、行の上端から下へ 80px
    logo = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "hud", "title", "logo_main.png")).convert("RGBA"); half = logo.width // 2; prov = []
    for i in range(2):
        c = logo.crop((i*half, 0, i*half + half, logo.height)); c.putpixel((half - 1, 0), (0, 0, 0, 1)); c.save(os.path.join(a, "textures", "font", f"menu_logo_{i}.png"))
        prov.append({"type": "bitmap", "file": f"{NS}:font/menu_logo_{i}.png", "height": logo.height // 2, "ascent": 7, "chars": [chr(0xE000 + i)]})
    prov.append({"type": "space", "advances": {"\uE002": -1}})
    json.dump({"providers": prov}, open(os.path.join(a, "font", "menu.json"), "w"), indent=1)


if __name__ == "__main__":
    os.makedirs("/tmp/tut", exist_ok=True)
    s = Image.new("RGBA", (5*(W+6), 2*(H+6)), "#7d8a6a")
    for i, p in enumerate(PANELS): s.alpha_composite(panel(*p), (3 + i % 5*(W+6), 3 + i//5*(H+6)))
    s.resize((s.width*3, s.height*3), Image.NEAREST).save("/tmp/tut/boards.png")
