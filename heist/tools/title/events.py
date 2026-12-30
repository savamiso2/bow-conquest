"""特殊イベントの見出し（絵 + 名前）。python3 events.py で heist/hud/title/event_*.png に書き出す。"""
import os
from PIL import ImageFont
from final import *
import rounds
JP = "/usr/share/fonts/opentype/ipafont-gothic/ipag.ttf"
RED = ["#ff9a86", "#d8362f", "#9c1f22", "#6b1218", "#43090f"]
ICE = ["#ffffff", "#bfeaff", "#6fb4ea", "#2f64ab", "#1b3a70"]

BOLD = {"電": 1, "重": 1, "無": 1, "停": 2, "宝": 2, "雨": 2, "力": 3}      # 線の多い字は太らせすぎない


def glyphs(L, text, x, y, size, bold, step, tilt=(-4, 3, -3, 4, -2, 3), hop=(0, 5, -2, 4, 0, 3)):
    """字を太らせ、1字ずつ傾けて並べた形。"""
    im = Image.new("L", (L.w, L.h)); f = ImageFont.truetype(JP, size)
    for i, c in enumerate(text):
        g = Image.new("L", (size * 2, size * 2)); ImageDraw.Draw(g).text((size, size), c, font=f, fill=255, anchor="mm", stroke_width=BOLD.get(c, bold))
        g = g.rotate(tilt[i % 6], Image.BICUBIC)
        im.paste(255, (int(x + i * step - size), int(y + hop[i % 6] - size)), g)
    return np.asarray(im) >= 128


def paint(L, groups):
    """rounds.draw と同じ塗り。groups=[(形, 色)]"""
    al = np.logical_or.reduce([m for m, _ in groups]); L.put(shrink(grow(extrude(al, 0, 6), 6), 2), INK)
    for m, c in groups:
        L.put(extrude(m, 0, 6) & ~al, c[4]); L.put(extrude(m, 0, 3) & ~al, c[3])
        L.put(m, c[1]); L.put(m & ~sh(m, 0, -4), c[2])
        L.put(m & bands(L.w, L.h, [(54, 12), (70, 4), (140, 14), (158, 4), (232, 12), (248, 4), (330, 13)]) & sh(m, 0, -4), c[0]); L.put(m & ~sh(m, 0, 1), c[0])


def blackout():
    L = Logo(260, 116)
    bolt = L.mask([[(44, 10), (20, 56), (38, 56), (28, 96), (66, 42), (46, 42), (60, 10)]])
    paint(L, [(bolt, G), (glyphs(L, "停電", 116, 52, 84, 3, 88), rounds.CREAM)])
    return L


def rain():
    L = Logo(320, 116)
    paint(L, [(glyphs(L, "宝の雨", 104, 54, 78, 3, 80), G)])
    for x, y, r, p in ((30, 30, 17, RUBY), (46, 74, 13, SAPH), (22, 78, 9, RUBY)):
        gem(L, x, y, r, p)
        for dx in (-r // 2, r // 2): L.put(L.mask([box(x + dx, y - r - 14, x + dx + 2, y - r - 5)]), "#fff6bd")
    return L


def gravity():
    L = Logo(336, 120)
    ar = [[(x, y + 24), (x + 17, y), (x + 34, y + 24), (x + 24, y + 24), (x + 24, y + 38), (x + 10, y + 38), (x + 10, y + 24)] for x, y in ((14, 12), (22, 58))]
    paint(L, [(L.mask(ar), G), (glyphs(L, "無重力", 112, 56, 82, 3, 84, hop=(4, -6, 6)), ICE)])
    return L


def wanted():
    import sys; sys.path.insert(0, os.path.join(HERE, ".."))
    import menu_art
    L = Logo(350, 120)
    f = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
    global JP; old, JP = JP, f
    paint(L, [(glyphs(L, "WANTED", 122, 58, 46, 2, 39), RED)])
    JP = old
    p = menu_art.poster().resize((88, 104), Image.NEAREST).rotate(5, Image.NEAREST, expand=True)
    im = L.image(); im.alpha_composite(p.crop((2, 2, 94, 112)), (3, 5)); L.px = np.asarray(im).copy()
    return L


HERE = os.path.dirname(os.path.abspath(__file__))
if __name__ == "__main__":
    for n in ("blackout", "rain", "gravity", "wanted"):
        im = globals()[n]().image()
        for x, y in ((0, 0), (im.width - 1, 0), (0, im.height - 1), (im.width - 1, im.height - 1)): im.putpixel((x, y), (0, 0, 0, 0))
        im.save(os.path.join(HERE, "..", "..", "hud", "title", f"event_{n}.png"))
